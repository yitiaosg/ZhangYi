@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package cn.zhangyi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.*
import java.math.BigDecimal
import java.time.LocalDate

internal data class SubscriptionSummary(
    val subscription: Subscription,
    val rule: Rule,
    val nextDate: LocalDate?,
    val referenceDate: LocalDate,
    val values: Values
)

internal fun subscriptionSummary(
    data: LedgerData,
    sub: Subscription,
    orders: List<BillView>,
    today: LocalDate
): SubscriptionSummary {
    val nextOrder = Ledger.nextOrder(data, sub.id, today)
    val nextDate = nextOrder?.let { date(it.bill.due) }
    val referenceOrder = nextOrder ?: orders.maxByOrNull { it.bill.due }
    val refDate = referenceOrder?.let { date(it.bill.due) } ?: today
    val rule = Ledger.ruleAt(data, sub.id, referenceOrder?.bill?.originalDue ?: today.toString())
    return SubscriptionSummary(sub, rule, nextDate, refDate, referenceOrder?.values ?: rule.values)
}

private enum class SubscriptionSort(val label: String) {
    DATE("最近订单"), NAME("名称"), AMOUNT_HIGH("金额从高到低"), AMOUNT_LOW("金额从低到高")
}

private enum class SubscriptionVisibility(val label: String) {
    ALL("全部"), UPCOMING("有后续订单"), ENDED("已结束"), ARCHIVED("已归档")
}

@Composable
fun SubscriptionsScreen(
    data: LedgerData,
    views: List<BillView>,
    today: LocalDate,
    prefs: Preferences,
    onAdd: () -> Unit,
    onDetail: (String) -> Unit,
    dockClearance: Dp = 0.dp,
) {
    val comparisonCurrency = prefs.reportingCurrency ?: prefs.currency
    var search by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SubscriptionSort.DATE) }
    var state by rememberSaveable { mutableStateOf(SubscriptionVisibility.ALL) }
    var minimum by rememberSaveable { mutableStateOf("") }
    var maximum by rememberSaveable { mutableStateOf("") }
    var filterCurrency by rememberSaveable { mutableStateOf(comparisonCurrency) }
    var remindersOnly by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    val activeMinimum = minimum.takeIf { filterCurrency == comparisonCurrency }.orEmpty()
    val activeMaximum = maximum.takeIf { filterCurrency == comparisonCurrency }.orEmpty()
    val hasFilters = activeMinimum.isNotEmpty() || activeMaximum.isNotEmpty() || remindersOnly ||
        state != SubscriptionVisibility.ALL
    val ordersBySubscription = remember(views) { views.groupBy { it.bill.subscriptionId } }
    val summaries = remember(data, ordersBySubscription, today) {
        val rules = data.rules.groupBy { it.subscriptionId }
        val bills = data.bills.groupBy { it.subscriptionId }
        data.subscriptions.mapNotNull { sub ->
            val versions = rules[sub.id].orEmpty()
            if (versions.none { it.cycle != null }) return@mapNotNull null
            val subscriptionData = LedgerData(
                subscriptions = listOf(sub),
                rules = versions,
                bills = bills[sub.id].orEmpty()
            )
            subscriptionSummary(subscriptionData, sub, ordersBySubscription[sub.id].orEmpty(), today)
        }
    }
    val minimumAmount = readFilterAmount(activeMinimum, comparisonCurrency)
    val maximumAmount = readFilterAmount(activeMaximum, comparisonCurrency)
    val results = remember(
        summaries, ordersBySubscription, search, sort, state, minimumAmount, maximumAmount,
        remindersOnly, comparisonCurrency, prefs.exchangeRateOverrides
    ) {
        val normalized = summaries.associate { item ->
            item.subscription.id to item.values.amount?.let {
                ExchangeRates.convert(it, item.values.currency, comparisonCurrency, prefs.exchangeRateOverrides)
            }
        }
        val byAmount = compareBy<SubscriptionSummary> { normalized[it.subscription.id] == null }
        val secondary: Comparator<SubscriptionSummary> = when (sort) {
            SubscriptionSort.DATE -> compareBy { it.nextDate ?: it.referenceDate }
            SubscriptionSort.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.values.title }
            SubscriptionSort.AMOUNT_HIGH -> byAmount.thenByDescending { normalized[it.subscription.id] }
            SubscriptionSort.AMOUNT_LOW -> byAmount.thenBy { normalized[it.subscription.id] }
        }
        val keyword = search.trim()
        summaries.filter { item ->
            val matchesState = when (state) {
                SubscriptionVisibility.ALL -> true
                SubscriptionVisibility.UPCOMING -> item.nextDate != null
                SubscriptionVisibility.ENDED -> item.nextDate == null
                SubscriptionVisibility.ARCHIVED -> item.subscription.archived
            }
            val matchesKeyword = keyword.isEmpty() || item.values.title.contains(keyword, ignoreCase = true) ||
                item.values.note.contains(keyword, ignoreCase = true) ||
                item.subscription.category?.contains(keyword, ignoreCase = true) == true ||
                ordersBySubscription[item.subscription.id].orEmpty().any { it.values.note.contains(keyword, ignoreCase = true) }
            val converted = normalized[item.subscription.id]
            val matchesAmount = when {
                remindersOnly -> item.values.amount == null
                minimumAmount == null && maximumAmount == null -> true
                converted == null -> false
                else -> (minimumAmount == null || converted >= minimumAmount) &&
                    (maximumAmount == null || converted <= maximumAmount)
            }
            matchesState && matchesKeyword && matchesAmount
        }.sortedWith(
            compareBy<SubscriptionSummary> { it.nextDate == null }
                .then(secondary)
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.values.title }
                .thenBy { it.subscription.id }
        )
    }

    Scaffold(
        topBar = {
            PageBar("订阅", actions = {
                InfoAction(
                    "订阅列表",
                    "订阅按设备日期判断是否还有后续订单。已结束的订阅以浅色排在列表或分类底部，仍可打开和修改。按金额筛选或排序时，使用下一笔订单的金额，已结束时使用最后一笔，并按当前汇率换算为 $comparisonCurrency。"
                )
            })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                text = { Text("新增订阅") },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                modifier = Modifier.padding(bottom = dockClearance),
            )
        },
        contentWindowInsets = PageInsets
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp + dockClearance),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("搜索名称或备注") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                FlowRow(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = hasFilters,
                        onClick = { showFilters = true },
                        label = { Text(if (hasFilters) "筛选已启用" else "筛选") }
                    )
                    Box {
                        FilterChip(
                            selected = showSort,
                            onClick = { showSort = true },
                            label = { Text("排序 · ${sort.label}") },
                            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null) }
                        )
                        DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                            SubscriptionSort.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = {
                                    sort = option
                                    showSort = false
                                })
                            }
                        }
                    }
                }
            }
            if (results.isEmpty()) item {
                if (search.isNotBlank() || hasFilters) {
                    EmptyState("没有匹配的订阅", "试试其他关键词或筛选条件。")
                } else {
                    EmptyState("暂无订阅", "新增周期订单后，可在这里管理订阅。")
                }
            }
            categoryItems(results, prefs.groupByCategory, { it.subscription.id }, { it.subscription.category }) { item ->
                SubscriptionCard(item) { onDetail(item.subscription.id) }
            }
        }
    }
    if (showFilters) {
        SubscriptionFilterDialog(
            currency = comparisonCurrency,
            initialState = state,
            initialMinimum = activeMinimum,
            initialMaximum = activeMaximum,
            initialRemindersOnly = remindersOnly,
            onDismiss = { showFilters = false },
            onApply = { newState, newMinimum, newMaximum, newRemindersOnly ->
                state = newState
                minimum = newMinimum
                maximum = newMaximum
                filterCurrency = comparisonCurrency
                remindersOnly = newRemindersOnly
                showFilters = false
            }
        )
    }
}

@Composable
private fun SubscriptionCard(item: SubscriptionSummary, onClick: () -> Unit) {
    val theme = MaterialTheme.colorScheme
    val ended = item.nextDate == null
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (ended) theme.surfaceContainerLow else theme.surface,
            contentColor = if (ended) theme.onSurfaceVariant else theme.onSurface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorDot(item.values.color, Modifier.alpha(if (ended) 0.55f else 1f))
                Text(item.values.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (item.subscription.archived) Text("已归档", style = MaterialTheme.typography.labelMedium)
            }
            val amount = item.values.amount?.let { Money.format(it, item.values.currency) } ?: "提醒"
            val cycle = item.rule.cycle?.label()
            Text(listOfNotNull(amount, cycle).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
            Text(
                item.nextDate?.let { "下次订单 $it" } ?: "已结束",
                style = MaterialTheme.typography.bodyMedium,
                color = theme.onSurfaceVariant
            )
        }
    }
}

private fun readFilterAmount(text: String, currency: String): BigDecimal? =
    text.takeIf(String::isNotBlank)?.let {
        runCatching { BigDecimal.valueOf(Money.parse(it, currency, allowZero = true), Money.digits(currency)) }.getOrNull()
    }

@Composable
private fun SubscriptionFilterDialog(
    currency: String,
    initialState: SubscriptionVisibility,
    initialMinimum: String,
    initialMaximum: String,
    initialRemindersOnly: Boolean,
    onDismiss: () -> Unit,
    onApply: (SubscriptionVisibility, String, String, Boolean) -> Unit
) {
    var state by rememberSaveable { mutableStateOf(initialState) }
    var minimum by rememberSaveable { mutableStateOf(initialMinimum) }
    var maximum by rememberSaveable { mutableStateOf(initialMaximum) }
    var remindersOnly by rememberSaveable { mutableStateOf(initialRemindersOnly) }
    val minAmount = readFilterAmount(minimum, currency)
    val maxAmount = readFilterAmount(maximum, currency)
    val minInvalid = minimum.isNotBlank() && minAmount == null
    val maxInvalid = maximum.isNotBlank() && maxAmount == null
    val invalidRange = minAmount != null && maxAmount != null && minAmount > maxAmount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("筛选订阅") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChoiceField(
                    "订阅状态",
                    state.name,
                    SubscriptionVisibility.entries.map { it.name to it.label }
                ) { state = SubscriptionVisibility.valueOf(it) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("仅无金额提醒", Modifier.weight(1f))
                    LiquidSwitch(
                        checked = remindersOnly,
                        onCheckedChange = { remindersOnly = it },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                }
                if (!remindersOnly) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minimum,
                            onValueChange = { minimum = it },
                            label = { Text("最低金额（$currency）") },
                            singleLine = true,
                            isError = minInvalid || invalidRange,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = maximum,
                            onValueChange = { maximum = it },
                            label = { Text("最高金额（$currency）") },
                            singleLine = true,
                            isError = maxInvalid || invalidRange,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (minInvalid || maxInvalid || invalidRange) {
                            Text(
                                if (invalidRange) "最低金额不能高于最高金额" else "请输入有效的 $currency 金额",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(state, minimum.trim().takeUnless { remindersOnly }.orEmpty(),
                        maximum.trim().takeUnless { remindersOnly }.orEmpty(), remindersOnly)
                },
                enabled = remindersOnly || !(minInvalid || maxInvalid || invalidRange)
            ) { Text("应用") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(SubscriptionVisibility.ALL, "", "", false) }) { Text("清除筛选") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
