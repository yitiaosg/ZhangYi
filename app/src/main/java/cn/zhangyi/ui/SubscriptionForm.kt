@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package cn.zhangyi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.Cycle
import cn.zhangyi.domain.Fields
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Money
import cn.zhangyi.domain.Palette
import cn.zhangyi.domain.PeriodUnit
import cn.zhangyi.domain.Preferences
import cn.zhangyi.domain.Values
import cn.zhangyi.domain.date
import java.time.LocalDate

typealias ChangeAction = (String, () -> Unit, (LedgerData) -> LedgerData) -> Unit

private val cyclePresets = listOf(
    Cycle(PeriodUnit.WEEK) to "每周",
    Cycle(PeriodUnit.MONTH) to "每月",
    Cycle(PeriodUnit.MONTH, 3) to "每季度",
    Cycle(PeriodUnit.MONTH, 6) to "每半年",
    Cycle(PeriodUnit.YEAR) to "每年"
)

private val cycleSaver = Saver<Cycle, String>(
    save = { "${it.unit.name}:${it.every}" },
    restore = { saved ->
        val (unit, every) = saved.split(':')
        Cycle(PeriodUnit.valueOf(unit), every.toInt())
    }
)

@Composable
fun SubscriptionForm(
    data: LedgerData,
    prefs: Preferences,
    id: String?,
    today: LocalDate,
    busy: Boolean,
    back: () -> Unit,
    change: ChangeAction,
    onCurrencyUsed: (String) -> Unit = {},
    startRecurring: Boolean = false,
    startDate: LocalDate = today,
    onLabelColorAdded: (Int) -> Unit = {}
) {
    if (id == null) {
        CreateOrderForm(data, prefs, today, busy, back, change, onCurrencyUsed, startRecurring, startDate, onLabelColorAdded)
    } else {
        EditScheduleForm(data, id, today, busy, back, change)
    }
}

@Composable
private fun CreateOrderForm(
    data: LedgerData,
    prefs: Preferences,
    today: LocalDate,
    busy: Boolean,
    back: () -> Unit,
    change: ChangeAction,
    onCurrencyUsed: (String) -> Unit,
    startRecurring: Boolean,
    startDate: LocalDate,
    onLabelColorAdded: (Int) -> Unit
) {
    val initialCurrency = rememberSaveable { prefs.currency }
    val initialColor = rememberSaveable { Palette.choose(data, today) }
    val initialDate = rememberSaveable { startDate.toString() }
    var recurring by rememberSaveable { mutableStateOf(startRecurring) }
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf(initialCurrency) }
    var note by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var color by rememberSaveable { mutableIntStateOf(initialColor) }
    var cycle by rememberCycle(Cycle())
    var anchorText by rememberSaveable { mutableStateOf(initialDate) }
    var fromFirst by rememberSaveable { mutableStateOf(true) }
    var hasEnd by rememberSaveable { mutableStateOf(false) }
    var endText by rememberSaveable { mutableStateOf(initialDate) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val anchor = date(anchorText)
    val end = date(endText).takeIf { recurring && hasEnd }
    val dirty = recurring != startRecurring || title.isNotBlank() || amount.isNotBlank() ||
        currency != initialCurrency || note.isNotBlank() || color != initialColor ||
        anchorText != initialDate || cycle != Cycle() || !fromFirst || hasEnd || category != null
    val requestBack = rememberFormBack(dirty, back)

    fun save() {
        val values = runCatching {
            require(title.isNotBlank()) { "请输入名称" }
            if (recurring) require(cycle.every in 1..10000) { "周期须为 1 至 10000 个单位" }
            val recordFrom = if (fromFirst) anchor else maxOf(anchor, today)
            require(end == null || end >= recordFrom) { "结束日期不能早于开始记录日期" }
            val parsedAmount = amount.takeIf { it.isNotBlank() }?.let { Money.parse(it, currency, allowZero = true) }
            Values(title.trim(), parsedAmount, currency, note, color).also(Ledger::validateValues)
        }.getOrElse {
            error = it.message ?: "请检查输入"
            return
        }
        change(if (recurring) "订阅已创建" else "订单已创建", back) { ledger ->
            val created = Ledger.add(
                ledger, values, cycle.takeIf { recurring }, anchor, !recurring || fromFirst, true, today, category
            )
            if (end == null) created else Ledger.disable(created, created.subscriptions.last().id, end)
        }
    }

    FormPage(
        if (recurring) "新增订阅" else "新增订单",
        requestBack,
        "单次订单只记一次。周期订单按设定的间隔生成，可指定结束日期。金额留空的订单会显示在看板和日历中，不计入月支出。"
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !recurring,
                onClick = { recurring = false; error = null },
                shape = SegmentedButtonDefaults.itemShape(0, 2)
            ) { Text("单次") }
            SegmentedButton(
                selected = recurring,
                onClick = { recurring = true; error = null },
                shape = SegmentedButtonDefaults.itemShape(1, 2)
            ) { Text("周期") }
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it; error = null },
            label = { Text("名称") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it; error = null },
            label = { Text("金额（可选）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (amount.isNotBlank()) {
            CurrencyPicker("币种", currency, prefs.recentCurrencies, onSelect = { selected ->
                if (selected != null) {
                    currency = selected
                    error = null
                    onCurrencyUsed(selected)
                }
            })
        }
        if (recurring) CycleField(cycle) { cycle = it; error = null }
        DateField(if (recurring) "首次日期" else "订单日期", anchor, {
            anchorText = it.toString()
            error = null
        })
        if (recurring && anchor < today) {
            ChoiceField(
                "开始记录",
                if (fromFirst) "first" else "today",
                listOf("first" to "从首次日期起", "today" to "从今天起")
            ) {
                fromFirst = it == "first"
                error = null
            }
        }
        if (recurring) {
            EndDateField(hasEnd, date(endText), {
                hasEnd = it
                if (it && date(endText) < anchor) endText = anchor.toString()
                error = null
            }, { endText = it.toString(); error = null })
        }
        CategoryField(category, data.categoryNames()) { category = it }
        LabelColorPicker(
            color,
            { color = it },
            prefs.customLabelColors + ledgerLabelColors(data),
            onLabelColorAdded
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it; error = null },
            label = { Text("备注（可选）") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = ::save, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(if (recurring) "保存订阅" else "保存订单")
        }
    }
}

@Composable
private fun EditScheduleForm(
    data: LedgerData,
    id: String,
    today: LocalDate,
    busy: Boolean,
    back: () -> Unit,
    change: ChangeAction
) {
    val sub = data.subscriptions.firstOrNull { it.id == id }
    val initial = remember(id) { sub?.let { Ledger.ruleAt(data, id, today.toString()) } }
    val initialCycle = initial?.cycle
    if (sub == null || initial == null || initialCycle == null) {
        Scaffold(topBar = { PageBar("订阅周期", back) }, contentWindowInsets = PageInsets) { padding ->
            Box(Modifier.padding(padding)) { EmptyState("此订阅没有可编辑的周期", "", "返回", back) }
        }
        return
    }

    var cycle by rememberCycle(initialCycle)
    var anchorText by rememberSaveable(id) { mutableStateOf(initial.anchor) }
    var effectiveText by rememberSaveable(id) { mutableStateOf(minOf(today.plusDays(1), Ledger.latestDate).toString()) }
    val initialEnd = sub.disabledAfter
    var hasEnd by rememberSaveable(id) { mutableStateOf(initialEnd != null) }
    var endText by rememberSaveable(id) { mutableStateOf(initialEnd ?: today.toString()) }
    var error by rememberSaveable(id) { mutableStateOf<String?>(null) }
    val scheduleChanged = cycle != initialCycle || anchorText != initial.anchor
    val end = date(endText).takeIf { hasEnd }
    val endChanged = end?.toString() != initialEnd
    val dirty = scheduleChanged || endChanged
    val requestBack = rememberFormBack(dirty, back)

    fun save() {
        val effective = date(effectiveText)
        error = when {
            cycle.every !in 1..10000 -> "周期须为 1 至 10000 个单位"
            scheduleChanged && effective < today -> "生效日期不能早于今天"
            endChanged && end != null && end < today -> "新的结束日期不能早于今天"
            else -> null
        }
        if (error != null) return
        change("订阅周期已更新", back) { ledger ->
            val scheduled = if (scheduleChanged) {
                val currency = Ledger.ruleAt(ledger, id, effectiveText).values.currency
                Ledger.editSubscription(ledger, id, Fields(), currency, cycle, date(anchorText), effective, true)
            } else ledger
            if (endChanged) Ledger.disable(scheduled, id, end) else scheduled
        }
    }

    FormPage(
        "订阅周期",
        requestBack,
        "周期从生效日期开始重排。结束日期当天仍可生成订单。要移动指定订单，请在订单详情中选择操作范围。"
    ) {
        CycleField(cycle) { cycle = it; error = null }
        DateField("周期锚点", date(anchorText), { anchorText = it.toString(); error = null })
        if (scheduleChanged) DateField("生效日期", date(effectiveText), { effectiveText = it.toString(); error = null })
        EndDateField(hasEnd, date(endText), {
            hasEnd = it
            if (it && date(endText) < today && endText != initialEnd) endText = today.toString()
            error = null
        }, { endText = it.toString(); error = null })
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = ::save, enabled = dirty && !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("保存周期")
        }
    }
}

@Composable
private fun rememberCycle(initial: Cycle): MutableState<Cycle> =
    rememberSaveable(initial, stateSaver = cycleSaver) { mutableStateOf(initial) }

@Composable
private fun CycleField(cycle: Cycle, onChange: (Cycle) -> Unit) {
    val options = cyclePresets.mapIndexed { i, (_, label) -> i.toString() to label } + ("custom" to "自定义")
    val matched = cyclePresets.indexOfFirst { it.first == cycle }
    var customSelected by rememberSaveable { mutableStateOf(matched == -1) }
    var countText by rememberSaveable { mutableStateOf(cycle.every.toString()) }
    ChoiceField("周期", if (customSelected) "custom" else matched.toString(), options) { key ->
        customSelected = key == "custom"
        if (!customSelected) {
            val next = cyclePresets[key.toInt()].first
            countText = next.every.toString()
            onChange(next)
        }
    }
    if (customSelected) {
        OutlinedTextField(
            value = countText,
            onValueChange = { text ->
                if (text.length <= 5 && text.all { it in '0'..'9' }) {
                    countText = text
                    onChange(cycle.copy(every = text.toIntOrNull() ?: 0))
                }
            },
            label = { Text("间隔数") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        ChoiceField("周期单位", cycle.unit.name, listOf("DAY" to "天", "WEEK" to "周", "MONTH" to "月", "YEAR" to "年")) {
            onChange(cycle.copy(unit = PeriodUnit.valueOf(it)))
        }
    }
}

@Composable
private fun EndDateField(enabled: Boolean, value: LocalDate, onToggle: (Boolean) -> Unit, onChange: (LocalDate) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    ListItem(
        headlineContent = { Text("设置结束日期") },
        trailingContent = { LiquidSwitch(checked = enabled, onCheckedChange = onToggle, interaction = interaction) },
        modifier = Modifier.toggleable(
            enabled, interactionSource = interaction, indication = LocalIndication.current,
            role = Role.Switch, onValueChange = onToggle,
        ),
    )
    if (enabled) DateField("结束日期", value, onChange)
}

@Composable
private fun FormPage(title: String, back: () -> Unit, explanation: String, content: @Composable () -> Unit) {
    Scaffold(topBar = {
        PageBar(title, back) {
            InfoAction("订单设置说明", explanation)
        }
    }, contentWindowInsets = PageInsets) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) { content() }
    }
}

@Composable
private fun rememberFormBack(dirty: Boolean, back: () -> Unit): () -> Unit {
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val requestBack = { if (dirty) confirmExit = true else back() }
    BackHandler(dirty, requestBack)
    if (confirmExit) ConfirmDialog("放弃未保存的修改？", "退出后，本次输入不会保存。", "放弃修改", { confirmExit = false }, back)
    return requestBack
}
