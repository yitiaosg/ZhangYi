package cn.zhangyi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.BillView
import cn.zhangyi.domain.Fields
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Money
import cn.zhangyi.domain.OrderScope
import cn.zhangyi.domain.Preferences
import cn.zhangyi.domain.date
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

@Composable
fun BillDetail(
    views: List<BillView>,
    id: String,
    today: LocalDate,
    busy: Boolean,
    back: () -> Unit,
    edit: (String) -> Unit,
    openSubscription: (String) -> Unit,
    onLoadMonth: (YearMonth) -> Unit,
    change: ChangeAction,
) {
    val view = views.firstOrNull { it.bill.id == id }
    var deleting by rememberSaveable(id) { mutableStateOf(false) }

    Scaffold(
        topBar = {
            PageBar("订单详情", back, actions = {
                if (view?.isRecurring == true) {
                    InfoAction("周期订单", "编辑日期、金额、备注或删除时，可选择应用范围。订单名称和标签颜色可在订阅详情里统一修改。")
                }
                if (view != null) TextButton(onClick = { edit(id) }, enabled = !busy) { Text("编辑") }
            })
        },
        contentWindowInsets = PageInsets,
    ) { padding ->
        if (view == null) {
            Box(Modifier.padding(padding)) { EmptyState("订单已不存在", "", "返回", back) }
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ColorDot(view.values.color)
                    Text(view.values.title, style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    view.values.amount?.let { Money.format(it, view.values.currency) } ?: "仅提醒",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(view.bill.due, style = MaterialTheme.typography.bodyLarge)
                view.category?.let {
                    Text("分类 · $it", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (view.values.note.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("备注", style = MaterialTheme.typography.titleSmall)
                        Text(view.values.note, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (view.isRecurring) {
                        FilledTonalButton(onClick = { openSubscription(view.bill.subscriptionId) }) { Text("查看订阅") }
                    }
                    TextButton(
                        onClick = { deleting = true },
                        enabled = !busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("删除订单") }
                }
            }
        }
    }

    if (deleting && view != null) {
        val deleteOrders: (OrderScope, Set<String>) -> Unit = { scope, selected ->
            change("订单已删除", {
                deleting = false
                if (scope != OrderScope.SELECTED || id in selected) back()
            }) {
                Ledger.mutate(it, view.bill.subscriptionId, scope, today, billId = id, selectedIds = selected, delete = true)
            }
        }
        if (view.isRecurring) {
            val orders = remember(views, view.bill.subscriptionId) { views.filter { it.bill.subscriptionId == view.bill.subscriptionId } }
            ScopeDialog(
                title = "删除订单",
                orders = orders,
                today = today,
                busy = busy,
                onDismiss = { deleting = false },
                onApply = deleteOrders,
                orderId = id,
                confirmLabel = "删除",
                onLoadMonth = onLoadMonth,
                destructive = true,
            )
        } else {
            AlertDialog(
                onDismissRequest = { if (!busy) deleting = false },
                title = { Text("删除订单？") },
                text = { Text("${view.values.title} · ${view.bill.due}") },
                confirmButton = {
                    TextButton(
                        onClick = { deleteOrders(OrderScope.ONE, emptySet()) },
                        enabled = !busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("删除") }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { deleting = false }) { Text("取消") } },
            )
        }
    }
}

@Composable
fun BillEditScreen(
    data: LedgerData,
    views: List<BillView>,
    id: String,
    prefs: Preferences,
    today: LocalDate,
    busy: Boolean,
    back: () -> Unit,
    onLoadMonth: (YearMonth) -> Unit,
    onLabelColorUsed: (Int) -> Unit,
    change: ChangeAction,
) {
    val view = views.firstOrNull { it.bill.id == id }
    if (view == null) {
        Scaffold(topBar = { PageBar("编辑订单", back) }, contentWindowInsets = PageInsets) { padding ->
            Box(Modifier.padding(padding)) { EmptyState("订单已不存在", "", "返回", back) }
        }
        return
    }

    val initial = remember(id) { view.values }
    val initialDue = remember(id) { view.bill.due }
    val initialCategory = remember(id) { view.category }
    val initialAmount = initial.amount?.let { Money.input(it, initial.currency) }.orEmpty()
    var title by rememberSaveable(id) { mutableStateOf(initial.title) }
    var amount by rememberSaveable(id) { mutableStateOf(initialAmount) }
    var due by rememberSaveable(id) { mutableStateOf(initialDue) }
    var note by rememberSaveable(id) { mutableStateOf(initial.note) }
    var color by rememberSaveable(id) { mutableIntStateOf(initial.color) }
    var category by rememberSaveable(id) { mutableStateOf(initialCategory) }
    var error by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var choosingScope by rememberSaveable(id) { mutableStateOf(false) }
    var exit by rememberSaveable(id) { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    val dirty = title != initial.title || amount != initialAmount || due != initialDue || note != initial.note || color != initial.color || category != initialCategory
    val requestBack = { if (!busy) { if (dirty) exit = true else back() } }
    BackHandler(dirty || busy, requestBack)

    fun validatedChanges() = runCatching {
        val updated = initial.copy(
            title = title.trim(),
            amount = amount.takeIf { it.isNotBlank() }?.let { Money.parse(it, initial.currency, allowZero = true) },
            note = note,
            color = color,
        )
        Ledger.validateValues(updated)
        require(updated != initial || due != initialDue || category != initialCategory) { "请先修改订单内容" }
        updated
    }

    fun save(scope: OrderScope, selected: Set<String>) {
        validatedChanges().onSuccess { updated ->
            val orderChanges = Fields(
                amount = updated.amount.takeIf { updated.amount != initial.amount },
                amountSet = updated.amount != initial.amount,
                note = updated.note.takeIf { it != initial.note }.orEmpty(),
                noteSet = updated.note != initial.note,
            )
            val moveDays = ChronoUnit.DAYS.between(date(initialDue), date(due))
            change("订单修改已保存", back) { ledger ->
                val edited = if (orderChanges.any || moveDays != 0L) {
                    Ledger.mutate(
                        ledger, view.bill.subscriptionId, scope, today,
                        billId = id, selectedIds = selected, changed = orderChanges,
                        moveDays = moveDays, amountCurrency = initial.currency,
                    )
                } else ledger
                val identity = if (!view.isRecurring && (updated.title != initial.title || updated.color != initial.color)) {
                    Ledger.updateIdentity(edited, view.bill.subscriptionId, updated.title, updated.color)
                } else edited
                if (!view.isRecurring && category != initialCategory) Ledger.setCategory(identity, view.bill.subscriptionId, category)
                else identity
            }
        }.onFailure { error = it.message ?: "请检查输入" }
    }

    Scaffold(
        topBar = {
            PageBar("编辑订单", requestBack, actions = {
                val details = if (view.isRecurring) {
                    "金额留空时，订单仅用于提醒。移动多笔订单时，每笔订单按相同天数前移或后移。名称和标签颜色可在订阅详情里统一修改。"
                } else "金额留空时，订单仅用于提醒。"
                InfoAction("编辑订单", details)
            })
        },
        contentWindowInsets = PageInsets,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (view.isRecurring) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ColorDot(initial.color)
                    Text(initial.title, style = MaterialTheme.typography.titleLarge)
                }
            } else {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("订单名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            DateField("订单日期", date(due), { due = it.toString(); error = null })
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it; error = null },
                label = { Text("金额（${initial.currency}，选填）") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it; error = null },
                label = { Text("备注") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!view.isRecurring) {
                CategoryField(category, data.categoryNames()) { category = it }
                LabelColorPicker(
                    selected = color,
                    onChange = { color = it },
                    customColors = prefs.customLabelColors + ledgerLabelColors(data),
                    onCustomColorAdded = onLabelColorUsed,
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(
                enabled = dirty && !busy,
                onClick = {
                    focus.clearFocus()
                    if (view.isRecurring) {
                        validatedChanges().onSuccess { choosingScope = true }.onFailure { error = it.message ?: "请检查输入" }
                    } else save(OrderScope.ONE, emptySet())
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(if (view.isRecurring) "下一步" else "保存") }
        }
    }

    if (choosingScope) {
        val orders = remember(views, view.bill.subscriptionId) { views.filter { it.bill.subscriptionId == view.bill.subscriptionId } }
        ScopeDialog(
            title = "应用修改",
            orders = orders,
            today = today,
            busy = busy,
            onDismiss = { choosingScope = false },
            onApply = ::save,
            orderId = id,
            confirmLabel = "保存",
            onLoadMonth = onLoadMonth,
        )
    }
    if (exit) {
        ConfirmDialog("放弃未保存的修改？", "本次输入将不会保存。", "放弃修改", { exit = false }, back)
    }
}
