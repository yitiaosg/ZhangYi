@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package cn.zhangyi.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.zhangyi.BuildConfig
import cn.zhangyi.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: LedgerViewModel, prefs: Preferences, data: LedgerData, dockClearance: Dp = 0.dp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chooseExport by rememberSaveable { mutableStateOf(false) }
    var calibrate by rememberSaveable { mutableStateOf(false) }
    var exportData by rememberSaveable { mutableStateOf(true) }
    var exportSettings by rememberSaveable { mutableStateOf(true) }
    var preview by remember { mutableStateOf<Backup?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var processing by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            processing = true
            runCatching {
                val text = vm.export(exportData, exportSettings)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)
                        ?.use { it.write(text) } ?: error("无法写入所选文件")
                }
            }.onSuccess { vm.tell("备份已导出，请妥善保管") }
                .onFailure { error = "导出失败：${it.message}" }
            processing = false
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            processing = true
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= BackupCodec.MAX_BYTES) { "备份不能超过32 MiB" }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: error("无法读取所选文件")
                    val decoder = Charsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    BackupCodec.decode(decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString())
                }
            }.onSuccess { preview = it }
                .onFailure { error = "备份校验失败，现有数据未改变。\n${it.message?.take(250)}" }
            processing = false
        }
    }

    Scaffold(topBar = { PageBar("设置") }, contentWindowInsets = PageInsets) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(bottom = dockClearance).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("外观", style = MaterialTheme.typography.titleMedium)
            ChoiceField("主题", prefs.theme, listOf("SYSTEM" to "跟随系统", "LIGHT" to "浅色", "DARK" to "深色")) { theme ->
                vm.updatePreferences { it.copy(theme = theme) }
            }
            SettingsToggle(
                "动态配色",
                if (Build.VERSION.SDK_INT >= 31) "使用系统壁纸的 Material You 颜色" else "Android 12 及以上生效",
                prefs.dynamicColor,
            ) { enabled -> vm.updatePreferences { it.copy(dynamicColor = enabled) } }
            SettingsToggle("按分类分组", "在看板、日历订单列表和订阅中按分类重排，保留原标签颜色", prefs.groupByCategory) { enabled ->
                vm.updatePreferences { it.copy(groupByCategory = enabled) }
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("币种", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                InfoAction("币种设置", "默认币种用于新增订单和订阅。$expenseInfo")
            }
            CurrencyPicker("默认币种", prefs.currency, prefs.recentCurrencies, onSelect = { currency ->
                currency?.let { vm.updatePreferences { current -> current.copy(currency = currency).withRecentCurrency(currency) } }
            })
            CurrencyPicker("月度汇总币种", prefs.reportingCurrency, prefs.recentCurrencies, onSelect = { currency ->
                vm.updatePreferences { current ->
                    val updated = current.copy(reportingCurrency = currency)
                    currency?.let(updated::withRecentCurrency) ?: updated
                }
            }, allowSeparate = true)
            OutlinedButton(onClick = { calibrate = true }, modifier = Modifier.fillMaxWidth()) {
                Text("手动校准汇率", Modifier.weight(1f))
                if (prefs.exchangeRateOverrides.isNotEmpty()) Text("${prefs.exchangeRateOverrides.size} 个币种")
            }
            HorizontalDivider()
            Text("数据与备份", style = MaterialTheme.typography.titleMedium)
            Text("本地账本 · ${data.subscriptions.size}个记录 · ${data.bills.count { !it.retired && !it.paused }}笔订单")
            OutlinedButton(enabled = !processing, onClick = { chooseExport = true }, modifier = Modifier.fillMaxWidth()) {
                Text("导出 JSON 备份")
            }
            OutlinedButton(
                enabled = !processing,
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("导入备份恢复") }
            if (processing) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("正在处理本地文件…")
            }
            HorizontalDivider()
            Text("关于账易", style = MaterialTheme.typography.titleMedium)
            Text("账易 ${BuildConfig.VERSION_NAME}\n离线管理订单和订阅。", style = MaterialTheme.typography.bodyMedium)
            Text("Android 8.0 及以上", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
        }
    }
    if (calibrate) RateCalibrationDialog(prefs, onDismiss = { calibrate = false }) { currency, rate ->
        vm.updatePreferences { current ->
            val rates = if (rate == null) current.exchangeRateOverrides - currency else current.exchangeRateOverrides + (currency to rate)
            current.copy(exchangeRateOverrides = rates).withRecentCurrency(currency)
        }
        calibrate = false
    }
    if (chooseExport) BackupSelectionDialog(
        title = "导出备份",
        details = "JSON 未加密，请将文件保存在可信位置。",
        dataDetail = "订单、订阅、分类和标签颜色",
        hasSettings = true,
        busy = processing,
        confirmLabel = "选择保存位置",
        onDismiss = { chooseExport = false },
        onConfirm = { ledger, settings ->
            exportData = ledger
            exportSettings = settings
            chooseExport = false
            exportLauncher.launch("账易-backup-${LocalDate.now()}.json")
        },
    )
    preview?.let { backup ->
        BackupSelectionDialog(
            title = "恢复备份",
            details = "备份来自账易 ${backup.appVersion}。恢复会替换所选内容。",
            dataDetail = backup.data?.let { "${it.bills.count { bill -> !bill.retired && !bill.paused }} 笔订单及关联订阅" },
            hasSettings = backup.settings != null,
            busy = processing,
            confirmLabel = "恢复所选内容",
            onDismiss = { preview = null },
            onConfirm = { ledger, settings ->
                scope.launch {
                    processing = true
                    val chosen = backup.copy(
                        data = backup.data.takeIf { ledger },
                        settings = backup.settings.takeIf { settings },
                    )
                    if (vm.restore(chosen)) preview = null
                    processing = false
                }
            },
        )
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("操作未完成") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("知道了") } },
        )
    }
}

@Composable
private fun SettingsToggle(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        trailingContent = { LiquidSwitch(checked, onChange, interaction, containerColor = MaterialTheme.colorScheme.background) },
        modifier = Modifier.toggleable(
            checked, interactionSource = interaction, indication = LocalIndication.current,
            role = Role.Switch, onValueChange = onChange,
        ),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun BackupSelectionDialog(
    title: String,
    details: String,
    dataDetail: String?,
    hasSettings: Boolean,
    busy: Boolean,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, Boolean) -> Unit,
) {
    var ledger by rememberSaveable { mutableStateOf(dataDetail != null) }
    var settings by rememberSaveable { mutableStateOf(hasSettings) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(details, Modifier.padding(bottom = 8.dp))
                dataDetail?.let {
                    BackupOption("账本", it, ledger, !busy) { checked -> ledger = checked }
                }
                if (hasSettings) {
                    BackupOption("设置", "主题、分组、币种偏好和手动校准汇率", settings, !busy) { checked -> settings = checked }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(ledger, settings) }, enabled = !busy && (ledger || settings)) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } },
    )
}

@Composable
private fun BackupOption(title: String, detail: String, checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        leadingContent = { Checkbox(checked = checked, onCheckedChange = null, enabled = enabled) },
        modifier = Modifier.toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChecked),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
