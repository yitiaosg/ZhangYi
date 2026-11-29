@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package cn.zhangyi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.BillView
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.date
import java.time.LocalDate
import java.time.YearMonth

private val firstCalendarMonth = YearMonth.from(Ledger.earliestDate)
private val lastCalendarMonth = YearMonth.from(Ledger.latestDate)
private val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun CalendarScreen(
    views: List<BillView>,
    today: LocalDate,
    ensureMonth: (YearMonth) -> Unit,
    onBill: (BillView) -> Unit,
    onAdd: (LocalDate) -> Unit,
    groupByCategory: Boolean = false,
    dockClearance: Dp = 0.dp,
) {
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedText by rememberSaveable { mutableStateOf(today.toString()) }
    val month = YearMonth.parse(monthText)
    val selected = date(selectedText)
    LaunchedEffect(month) { ensureMonth(month) }
    val monthly = remember(views, month) { Ledger.month(views, month) }
    val grouped = remember(monthly) { monthly.groupBy { date(it.bill.due) } }
    val daily = grouped[selected].orEmpty()

    fun changeMonth(next: YearMonth) {
        monthText = next.toString()
        selectedText = next.atDay(1).toString()
    }

    Scaffold(
        topBar = {
            PageBar("订单日历", actions = {
                TextButton(onClick = {
                    monthText = YearMonth.from(today).toString()
                    selectedText = today.toString()
                }) { Text("回到今天") }
                InfoAction("日历手势", "在月历网格内左右滑动切换月份。在网格外左右滑动切换底部栏目。")
            })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd(selected) }, modifier = Modifier.padding(bottom = dockClearance)) {
                Icon(Icons.Outlined.Add, contentDescription = "为所选日期新增订单")
            }
        },
        contentWindowInsets = PageInsets
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp + dockClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(Modifier.horizontalPageSwipe { step ->
                    val next = month.plusMonths(step.toLong())
                    if (next in firstCalendarMonth..lastCalendarMonth) changeMonth(next)
                }) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = { changeMonth(month.minusMonths(1)) }, enabled = month > firstCalendarMonth) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "上个月")
                        }
                        Text(month.format(MonthFormat), style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = { changeMonth(month.plusMonths(1)) }, enabled = month < lastCalendarMonth) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "下个月")
                        }
                    }
                    MonthGrid(month, today, selected, grouped) { selectedText = it.toString() }
                }
            }
            item { Text(selected.format(DayFormat), style = MaterialTheme.typography.titleMedium) }
            if (daily.isEmpty()) item { EmptyState("当天没有订单", "选择有颜色标记的日期查看订单。") }
            categoryItems(daily, groupByCategory, { it.bill.id }, { it.category }) { order ->
                BillCard(order, today, { onBill(order) })
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    ordersByDay: Map<LocalDate, List<BillView>>,
    select: (LocalDate) -> Unit
) {
    Row(Modifier.fillMaxWidth()) {
        weekdays.forEach { weekday ->
            Text(
                weekday,
                Modifier.weight(1f).wrapContentWidth(Alignment.CenterHorizontally).padding(vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
    val offset = month.atDay(1).dayOfWeek.value - 1
    val count = ((offset + month.lengthOfMonth() + 6) / 7) * 7
    Column {
        (0 until count step 7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0..6).forEach { weekday ->
                    val number = week + weekday - offset + 1
                    if (number !in 1..month.lengthOfMonth()) {
                        Spacer(Modifier.weight(1f).height(64.dp))
                    } else {
                        val day = month.atDay(number)
                        CalendarDay(
                            day, day == today, day == selected, ordersByDay[day].orEmpty(),
                            modifier = Modifier.weight(1f), onClick = { select(day) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDay(
    day: LocalDate,
    isToday: Boolean,
    selected: Boolean,
    orders: List<BillView>,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val visibleOrders = orders.take(if (orders.size > 3) 2 else 3)
    Column(
        modifier.heightIn(min = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.secondaryContainer else colors.surface)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(vertical = 7.dp)
            .semantics { contentDescription = "$day，${if (isToday) "今天，" else ""}${orders.size}笔订单" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            day.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium,
            color = if (isToday) colors.primary else if (selected) colors.onSecondaryContainer else colors.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            visibleOrders.forEach { ColorDot(it.values.color, Modifier.size(5.dp)) }
        }
        if (orders.size > visibleOrders.size) {
            Text("+${orders.size - visibleOrders.size}", style = MaterialTheme.typography.labelSmall)
        }
    }
}
