@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package cn.zhangyi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.BillView
import cn.zhangyi.domain.ExchangeRates
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.Preferences
import java.text.Collator
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private enum class OrderDateFilter(val label: String) {
    ALL("全部日期"), UPCOMING("日期未到"), ARRIVED("日期已到");

    fun includes(arrived: Boolean): Boolean = when (this) {
        ALL -> true
        UPCOMING -> !arrived
        ARRIVED -> arrived
    }
}

private enum class OrderAmountFilter(val label: String) {
    ALL("全部订单"), WITH_AMOUNT("有金额"), REMINDER("仅提醒");

    fun includes(amount: Long?): Boolean = when (this) {
        ALL -> true
        WITH_AMOUNT -> amount != null
        REMINDER -> amount == null
    }
}

private enum class OrderSort(val label: String) {
    DEFAULT("默认顺序"), DATE_ASC("日期从早到晚"), DATE_DESC("日期从晚到早"),
    AMOUNT_ASC("金额从低到高"), AMOUNT_DESC("金额从高到低"), TITLE("订单名称")
}

private fun List<BillView>.sortOrders(sort: OrderSort, today: LocalDate, comparisonCurrency: String, rates: Map<String, String>): List<BillView> {
    val byDate = compareBy<BillView> { it.bill.due }.thenBy { it.values.title }.thenBy { it.bill.id }
    val byLatestDate = compareByDescending<BillView> { it.bill.due }.then(byDate)
    return when (sort) {
        OrderSort.DEFAULT -> {
            val (arrived, upcoming) = partition { it.hasArrived(today) }
            upcoming.sortedWith(byDate) + arrived.sortedWith(byLatestDate)
        }
        OrderSort.DATE_ASC -> sortedWith(byDate)
        OrderSort.DATE_DESC -> sortedWith(byLatestDate)
        OrderSort.TITLE -> {
            val collator = Collator.getInstance(Locale.CHINA)
            sortedWith(compareBy<BillView, String>(collator) { it.values.title }.then(byDate))
        }
        OrderSort.AMOUNT_ASC, OrderSort.AMOUNT_DESC -> {
            val amounts = associate { view ->
                view.bill.id to view.values.amount?.let { ExchangeRates.convert(it, view.values.currency, comparisonCurrency, rates) }
            }
            val byAmount = if (sort == OrderSort.AMOUNT_ASC) {
                compareBy<BillView> { amounts[it.bill.id] }
            } else {
                compareByDescending<BillView> { amounts[it.bill.id] }
            }
            sortedWith(compareBy<BillView> { amounts[it.bill.id] == null }.then(byAmount).then(byDate))
        }
    }
}

@Composable
fun DashboardScreen(
    views: List<BillView>,
    today: LocalDate,
    onAdd: () -> Unit,
    onBill: (BillView) -> Unit,
    prefs: Preferences,
    onCurrencyUsed: (String) -> Unit,
    dockClearance: Dp = 0.dp,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var dateFilter by rememberSaveable { mutableStateOf(OrderDateFilter.ALL) }
    var amountFilter by rememberSaveable { mutableStateOf(OrderAmountFilter.ALL) }
    var currencyFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(OrderSort.DEFAULT) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val month = YearMonth.from(today)
    val lastDay = month.atEndOfMonth().toString()
    val current = remember(views, month) { Ledger.month(views, month) }
    val filtered = dateFilter != OrderDateFilter.ALL || amountFilter != OrderAmountFilter.ALL || currencyFilter != null
    val comparisonCurrency = prefs.reportingCurrency ?: prefs.currency
    val rates = prefs.exchangeRateOverrides
    val orders = remember(views, today, search, dateFilter, amountFilter, currencyFilter, sort, comparisonCurrency, rates) {
        val keyword = search.trim()
        views.filter { view ->
            val values = view.values
            view.bill.due <= lastDay && dateFilter.includes(view.hasArrived(today)) && amountFilter.includes(values.amount) &&
                (currencyFilter == null || (values.amount != null && values.currency == currencyFilter)) &&
                (keyword.isEmpty() || values.title.contains(keyword, ignoreCase = true) ||
                    values.note.contains(keyword, ignoreCase = true) || view.bill.due.contains(keyword) ||
                    view.category?.contains(keyword, ignoreCase = true) == true ||
                    (values.amount != null && values.currency.contains(keyword, ignoreCase = true)))
        }.sortOrders(sort, today, comparisonCurrency, rates)
    }
    Scaffold(
        topBar = {
            PageBar("账易", actions = {
                InfoAction(
                    "看板说明",
                    "看板显示本月和更早的订单。未来月份的订单可在日历中查看。未到日期的订单默认从早到晚排列，已到日期（含今天）的订单以浅色放在底部，最近的在前。点击任何订单都可以修改或删除。\n\n" +
                        "可以按名称、备注、日期或币种搜索。按金额排序时以汇总币种换算比较，未选择汇总币种时按默认币种比较。"
                )
            })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("新增订单") },
                modifier = Modifier.padding(bottom = dockClearance),
            )
        },
        contentWindowInsets = PageInsets
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp + dockClearance),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text(month.format(MonthFormat), style = MaterialTheme.typography.titleLarge) }
            item { ExpenseSummaryCard("本月支出", current, prefs.reportingCurrency, rates) }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("搜索订单") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) { Icon(Icons.Outlined.Close, "清除搜索") }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filtered,
                        onClick = { filterOpen = true },
                        label = { Text(if (filtered) "已筛选" else "筛选") }
                    )
                    Column {
                        FilterChip(
                            selected = sort != OrderSort.DEFAULT,
                            onClick = { sortOpen = true },
                            label = { Text(if (sort == OrderSort.DEFAULT) "排序" else sort.label) }
                        )
                        DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                            OrderSort.entries.forEach { choice ->
                                DropdownMenuItem(text = { Text(choice.label) }, onClick = {
                                    sort = choice
                                    sortOpen = false
                                })
                            }
                        }
                    }
                }
            }
            if (orders.isEmpty()) {
                item {
                    if (search.isNotBlank() || filtered) {
                        EmptyState("没有匹配的订单", "试试其他关键词或调整筛选条件。")
                    } else {
                        EmptyState("暂无订单", "添加一次性订单或周期订阅。")
                    }
                }
            }
            categoryItems(orders, prefs.groupByCategory, { it.bill.id }, { it.category }) { order ->
                BillCard(order, today, { onBill(order) })
            }
        }
    }
    if (filterOpen) {
        var dateDraft by rememberSaveable { mutableStateOf(dateFilter) }
        var amountDraft by rememberSaveable { mutableStateOf(amountFilter) }
        var currencyDraft by rememberSaveable { mutableStateOf(currencyFilter) }
        AlertDialog(
            onDismissRequest = { filterOpen = false },
            title = { Text("筛选订单") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChoiceField("日期", dateDraft.name, OrderDateFilter.entries.map { it.name to it.label }) {
                        dateDraft = OrderDateFilter.valueOf(it)
                    }
                    ChoiceField("类型", amountDraft.name, OrderAmountFilter.entries.map { it.name to it.label }) {
                        amountDraft = OrderAmountFilter.valueOf(it)
                        if (amountDraft == OrderAmountFilter.REMINDER) currencyDraft = null
                    }
                    if (amountDraft != OrderAmountFilter.REMINDER) {
                        CurrencyPicker(
                            label = "币种",
                            selected = currencyDraft,
                            recentCurrencies = prefs.recentCurrencies,
                            onSelect = { currencyDraft = it },
                            allowSeparate = true,
                            unselectedLabel = "全部币种"
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    dateFilter = dateDraft
                    amountFilter = amountDraft
                    if (currencyFilter != currencyDraft) currencyDraft?.let(onCurrencyUsed)
                    currencyFilter = currencyDraft
                    filterOpen = false
                }) { Text("应用") }
            },
            dismissButton = {
                TextButton(onClick = {
                    dateDraft = OrderDateFilter.ALL
                    amountDraft = OrderAmountFilter.ALL
                    currencyDraft = null
                }) { Text("重置") }
            }
        )
    }
}
