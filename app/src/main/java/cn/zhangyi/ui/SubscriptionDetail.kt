@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package cn.zhangyi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private enum class SubscriptionEdit(val title: String, val confirmation: String) {
    IDENTITY("修改名称和标签", "已更新订阅"),
    AMOUNT("修改金额", "已更新金额"),
    NOTE("修改备注", "已更新备注"),
    MOVE("移动订单", "已移动订单"),
    DELETE("删除订单", "已删除订单")
}

private data class PendingSubscriptionEdit(
    val fields: Fields = Fields(),
    val currency: String? = null,
    val moveDays: Long = 0
)

@Composable
fun SubscriptionDetail(
    data: LedgerData,
    views: List<BillView>,
    id: String,
    today: LocalDate,
    prefs: Preferences,
    busy: Boolean,
    back: () -> Unit,
    editSchedule: (String) -> Unit,
    onBill: (BillView) -> Unit,
    onLoadMonth: (YearMonth) -> Unit,
    onCurrencyUsed: (String) -> Unit,
    onLabelColorAdded: (Int) -> Unit,
    change: ChangeAction
) {
    val sub = data.subscriptions.firstOrNull { it.id == id }
    val orders = remember(views, id) { views.filter { it.bill.subscriptionId == id } }
    val summary = remember(data, sub, orders, today) { sub?.let { subscriptionSummary(data, it, orders, today) } }
    var showMenu by remember { mutableStateOf(false) }
    var edit by rememberSaveable(id) { mutableStateOf<SubscriptionEdit?>(null) }
    var showFuture by rememberSaveable(id) { mutableStateOf(summary?.nextDate != null) }

    Scaffold(
        topBar = {
            PageBar("订阅详情", back, actions = {
                if (summary != null) {
                    InfoAction(
                        "订阅管理",
                        "修改金额、备注、日期或删除时，默认应用到设备日期之后的订单。也可应用到整个订阅，或勾选任意历史和未来订单。移动多笔订单时，每笔都会按同样的天数移动。名称和颜色标签统一用于整个订阅。"
                    )
                }
            })
        },
        contentWindowInsets = PageInsets
    ) { padding ->
        if (summary == null || sub == null) {
            Box(Modifier.padding(padding)) {
                EmptyState("订阅已不存在", "相关记录可能已被删除。", "返回", back)
            }
        } else {
            val bills = remember(orders, today, showFuture) {
                if (showFuture) orders.filter { !it.hasArrived(today) }.sortedBy { it.bill.due }
                else orders.filter { it.hasArrived(today) }.sortedByDescending { it.bill.due }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    SubscriptionHeader(summary)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box {
                            FilledTonalButton(onClick = { showMenu = true }, enabled = !busy) { Text("修改订阅") }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                SubscriptionEdit.entries.filter { it != SubscriptionEdit.DELETE }.forEach { action ->
                                    DropdownMenuItem(
                                        text = { Text(action.title) },
                                        onClick = {
                                            showMenu = false
                                            edit = action
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("周期设置") },
                                    onClick = {
                                        showMenu = false
                                        editSchedule(id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (sub.archived) "取消归档" else "归档") },
                                    onClick = {
                                        showMenu = false
                                        val archived = !sub.archived
                                        change(if (archived) "已归档" else "已取消归档", {}) {
                                            Ledger.archive(it, id, archived)
                                        }
                                    }
                                )
                            }
                        }
                        TextButton(
                            onClick = { edit = SubscriptionEdit.DELETE },
                            enabled = !busy,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text("删除") }
                    }
                }
                item { HorizontalDivider() }
                item {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = showFuture,
                            onClick = { showFuture = true },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("未来订单") }
                        SegmentedButton(
                            selected = !showFuture,
                            onClick = { showFuture = false },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("历史订单") }
                    }
                }
                if (bills.isEmpty()) item {
                    val next = summary.nextDate
                    when {
                        showFuture && next != null -> EmptyState(
                            "下次订单 $next",
                            "打开后可操作这笔订单。",
                            "查看下次订单",
                            { onLoadMonth(YearMonth.from(next)) }
                        )
                        showFuture -> EmptyState("暂无未来订单", "可以切换到历史订单。")
                        else -> EmptyState("暂无历史订单", "已到日期的订单会显示在这里。")
                    }
                }
                items(bills, key = { it.bill.id }) { bill ->
                    BillCard(bill, today, { onBill(bill) })
                }
            }
        }
    }

    if (summary == null) return
    when (val action = edit) {
        null -> Unit
        SubscriptionEdit.IDENTITY -> SubscriptionIdentityDialog(
            values = summary.values,
            initialCategory = summary.subscription.category,
            categories = data.categoryNames(),
            colors = (prefs.customLabelColors + ledgerLabelColors(data)).distinct(),
            onCustomColorAdded = onLabelColorAdded,
            busy = busy,
            onDismiss = { edit = null },
            onSave = { title, color, category ->
                change(action.confirmation, { edit = null }) {
                    Ledger.setCategory(Ledger.updateIdentity(it, id, title, color), id, category)
                }
            }
        )
        else -> SubscriptionOrderDialog(
            action = action,
            summary = summary,
            orders = orders,
            recentCurrencies = prefs.recentCurrencies,
            today = today,
            busy = busy,
            onLoadMonth = onLoadMonth,
            onCurrencyUsed = onCurrencyUsed,
            onDismiss = { edit = null },
            onApply = { scope, selected, mutation ->
                val deleting = action == SubscriptionEdit.DELETE
                val message = if (deleting && scope == OrderScope.ALL) "已删除订阅" else action.confirmation
                change(message, {
                    edit = null
                    if (deleting && scope == OrderScope.ALL) back()
                }) {
                    Ledger.mutate(
                        data = it,
                        subId = id,
                        scope = scope,
                        today = today,
                        selectedIds = selected,
                        changed = mutation.fields,
                        currency = mutation.currency,
                        moveDays = mutation.moveDays,
                        delete = deleting
                    )
                }
            }
        )
    }
}

@Composable
private fun SubscriptionHeader(summary: SubscriptionSummary) {
    val values = summary.values
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ColorDot(values.color)
            Text(values.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            if (summary.subscription.archived) Text("已归档", style = MaterialTheme.typography.labelMedium)
        }
        val amount = values.amount?.let { Money.format(it, values.currency) } ?: "提醒"
        Text(listOfNotNull(amount, summary.rule.cycle?.label()).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
        summary.subscription.category?.let {
            Text("分类 · $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            summary.nextDate?.let { "下次订单 $it" } ?: "已结束",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (values.note.isNotBlank()) {
            Text(values.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SubscriptionIdentityDialog(
    values: Values,
    initialCategory: String?,
    categories: List<String>,
    colors: List<Int>,
    onCustomColorAdded: (Int) -> Unit,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Int, String?) -> Unit
) {
    var title by rememberSaveable { mutableStateOf(values.title) }
    var color by rememberSaveable { mutableIntStateOf(values.color) }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    val validTitle = title.isNotBlank() && title.trim().length <= 120
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("名称和标签", Modifier.weight(1f))
                InfoAction("应用范围", "订阅名称、分类和标签颜色会更新到历史及未来的全部订单。")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("名称") },
                    singleLine = true,
                    isError = !validTitle,
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryField(category, categories) { category = it }
                LabelColorPicker(
                    selected = color,
                    onChange = { color = it },
                    customColors = colors,
                    onCustomColorAdded = onCustomColorAdded
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), color, category) },
                enabled = !busy && validTitle && (title.trim() != values.title || color != values.color || category != initialCategory)
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } }
    )
}

@Composable
private fun SubscriptionOrderDialog(
    action: SubscriptionEdit,
    summary: SubscriptionSummary,
    orders: List<BillView>,
    recentCurrencies: List<String>,
    today: LocalDate,
    busy: Boolean,
    onLoadMonth: (YearMonth) -> Unit,
    onCurrencyUsed: (String) -> Unit,
    onDismiss: () -> Unit,
    onApply: (OrderScope, Set<String>, PendingSubscriptionEdit) -> Unit
) {
    val values = summary.values
    val referenceText = rememberSaveable(action) { summary.referenceDate.toString() }
    val reference = date(referenceText)
    var amount by rememberSaveable(action) {
        mutableStateOf(values.amount?.let { Money.input(it, values.currency) }.orEmpty())
    }
    var currency by rememberSaveable(action) { mutableStateOf(values.currency) }
    var note by rememberSaveable(action) { mutableStateOf(values.note) }
    var newDateText by rememberSaveable(action) { mutableStateOf(referenceText) }
    var choosingScope by rememberSaveable(action) { mutableStateOf(false) }
    val newDate = date(newDateText)
    val parsedAmount = amount.takeIf { it.isNotBlank() }?.let {
        runCatching { Money.parse(it, currency, allowZero = true) }
    }
    val amountError = parsedAmount?.exceptionOrNull()?.message
    val delete = action == SubscriptionEdit.DELETE

    if (choosingScope || delete) {
        val mutation = when (action) {
            SubscriptionEdit.AMOUNT -> PendingSubscriptionEdit(
                fields = Fields(amount = parsedAmount?.getOrNull(), amountSet = true),
                currency = currency.takeIf { amount.isNotBlank() }
            )
            SubscriptionEdit.NOTE -> PendingSubscriptionEdit(fields = Fields(note = note, noteSet = true))
            SubscriptionEdit.MOVE -> PendingSubscriptionEdit(moveDays = ChronoUnit.DAYS.between(reference, newDate))
            else -> PendingSubscriptionEdit()
        }
        ScopeDialog(
            title = if (delete) "删除订阅订单" else "应用范围",
            orders = orders,
            today = today,
            busy = busy,
            onDismiss = { if (delete) onDismiss() else choosingScope = false },
            onApply = { scope, selected -> onApply(scope, selected, mutation) },
            confirmLabel = if (delete) "删除" else "保存",
            onLoadMonth = onLoadMonth,
            destructive = delete,
            hasFutureOrders = summary.nextDate != null
        )
        return
    }

    val valid = when (action) {
        SubscriptionEdit.AMOUNT -> amountError == null
        SubscriptionEdit.NOTE -> note.length <= 5000
        SubscriptionEdit.MOVE -> newDate != reference
        else -> false
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(action.title, Modifier.weight(1f))
                when (action) {
                    SubscriptionEdit.AMOUNT -> InfoAction("金额", "金额留空时，所选订单会作为提醒保留。")
                    SubscriptionEdit.MOVE -> InfoAction(
                        "移动订阅订单",
                        "以 $reference 为基准计算天数差，选中的每笔订单都会移动相同的天数。"
                    )
                    else -> Unit
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (action) {
                    SubscriptionEdit.AMOUNT -> {
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = it },
                            label = { Text("金额（可空）") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            isError = amountError != null,
                            supportingText = if (amountError != null) ({ Text(amountError) }) else null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        CurrencyPicker(
                            label = "币种",
                            selected = currency,
                            recentCurrencies = recentCurrencies,
                            onSelect = { selected ->
                                if (selected != null) {
                                    currency = selected
                                    onCurrencyUsed(selected)
                                }
                            }
                        )
                    }
                    SubscriptionEdit.NOTE -> OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("备注") },
                        minLines = 3,
                        maxLines = 5,
                        isError = note.length > 5000,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SubscriptionEdit.MOVE -> DateField(
                        label = "目标日期",
                        value = newDate,
                        onChange = { newDateText = it.toString() }
                    )
                    else -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { choosingScope = true }, enabled = !busy && valid) { Text("选择范围") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } }
    )
}
