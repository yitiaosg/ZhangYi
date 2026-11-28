package cn.zhangyi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.BillView
import cn.zhangyi.domain.Money
import cn.zhangyi.domain.OrderScope
import cn.zhangyi.domain.date
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun ScopeDialog(
    title: String,
    orders: List<BillView>,
    today: LocalDate,
    busy: Boolean,
    onDismiss: () -> Unit,
    onApply: (OrderScope, Set<String>) -> Unit,
    orderId: String? = null,
    confirmLabel: String = "应用",
    onLoadMonth: ((YearMonth) -> Unit)? = null,
    destructive: Boolean = false,
    hasFutureOrders: Boolean = true,
) {
    val options = if (orderId == null) {
        listOf(OrderScope.FUTURE to "仅未来订单", OrderScope.ALL to "整个订阅", OrderScope.SELECTED to "逐笔选择")
    } else {
        listOf(
            OrderScope.ONE to "仅此订单",
            OrderScope.FOLLOWING to "此单及之后的订单",
            OrderScope.ALL to "整个订阅",
            OrderScope.SELECTED to "逐笔选择",
        )
    }
    var scope by rememberSaveable(orderId) { mutableStateOf(options.first().first) }
    var choosing by rememberSaveable(orderId) { mutableStateOf(false) }
    var selectedIds by rememberSaveable(orderId) { mutableStateOf<List<String>>(emptyList()) }
    val available = remember(orders) { orders.mapTo(HashSet()) { it.bill.id } }
    val selected = remember(selectedIds, available) { selectedIds.filterTo(LinkedHashSet()) { it in available } }
    val dismiss = { if (!busy) { if (choosing) choosing = false else onDismiss() } }

    AlertDialog(
        onDismissRequest = dismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (choosing) "选择订单" else title, Modifier.weight(1f))
                val details = if (orderId == null) {
                    "“仅未来订单”包括设备当前日期之后的订单。“整个订阅”也包括历史订单。逐笔选择可同时勾选过去和未来的订单。"
                } else {
                    "“此单及之后”以当前订单为起点，包含之后生成的订单。“整个订阅”也包括更早的订单。逐笔选择可同时勾选过去和未来的订单。"
                }
                InfoAction("应用范围", details)
            }
        },
        text = {
            if (choosing) {
                OrderChecklist(orders, selected, today, busy, onLoadMonth) { id, checked ->
                    selectedIds = (if (checked) selected + id else selected - id).toList()
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    options.forEach { (option, label) ->
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(label) },
                            supportingContent = when {
                                option == OrderScope.FUTURE && !hasFutureOrders -> ({ Text("暂无未来订单") })
                                option == OrderScope.SELECTED && selected.isNotEmpty() -> ({ Text("已选 ${selected.size} 笔") })
                                else -> null
                            },
                            leadingContent = { RadioButton(selected = scope == option, onClick = null) },
                            modifier = Modifier.selectable(
                                selected = scope == option,
                                enabled = !busy,
                                role = Role.RadioButton,
                                onClick = {
                                    scope = option
                                    choosing = option == OrderScope.SELECTED
                                },
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && when (scope) {
                    OrderScope.FUTURE -> hasFutureOrders
                    OrderScope.SELECTED -> selected.isNotEmpty()
                    else -> true
                },
                colors = if (destructive) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors(),
                onClick = { onApply(scope, if (scope == OrderScope.SELECTED) selected else emptySet()) },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = dismiss) { Text(if (choosing) "上一步" else "取消") } },
    )
}

@Composable
private fun OrderChecklist(
    orders: List<BillView>,
    selected: Set<String>,
    today: LocalDate,
    busy: Boolean,
    onLoadMonth: ((YearMonth) -> Unit)?,
    onChecked: (String, Boolean) -> Unit,
) {
    var dateFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val month = dateFilter?.let { YearMonth.from(date(it)) }
    val visible = remember(orders, month) {
        orders.asSequence()
            .filter { month == null || YearMonth.from(date(it.bill.due)) == month }
            .sortedByDescending { it.bill.due }
            .toList()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onLoadMonth != null) {
            DateField("定位月份", dateFilter?.let(::date) ?: today, { day ->
                dateFilter = day.toString()
                onLoadMonth(YearMonth.from(day))
            })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("已选 ${selected.size} 笔", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            if (month != null) {
                TextButton(onClick = { dateFilter = null }) { Text("查看所有日期") }
            }
        }
        if (visible.isEmpty()) {
            Text("此范围暂无订单", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(Modifier.heightIn(max = 260.dp)) {
                items(visible, key = { it.bill.id }) { order ->
                    val checked = order.bill.id in selected
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(order.bill.due) },
                        supportingContent = {
                            Column {
                                val amount = order.values.amount?.let { Money.format(it, order.values.currency) } ?: "仅提醒"
                                val original = order.bill.originalDue
                                Text(if (original == order.bill.due) amount else "$amount · 原日期 $original")
                                if (order.values.note.isNotBlank()) {
                                    Text(order.values.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        },
                        leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                        modifier = Modifier.toggleable(
                            value = checked,
                            enabled = !busy,
                            role = Role.Checkbox,
                            onValueChange = { onChecked(order.bill.id, it) },
                        ),
                    )
                }
            }
        }
    }
}
