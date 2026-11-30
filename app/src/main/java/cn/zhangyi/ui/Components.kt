@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package cn.zhangyi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.*
import cn.zhangyi.ui.prism.PrismMenuItem
import cn.zhangyi.ui.prism.PrismPopupMenu
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

val MonthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)
val DayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)
val PageInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@Composable
fun PageBar(title: String, back: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(title = { Text(title) }, navigationIcon = { if (back != null) IconButton(onClick = back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } }, actions = actions)
}
@Composable
fun EmptyState(title: String, detail: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.AutoMirrored.Outlined.List, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) FilledTonalButton(onClick = onAction) { Text(action) }
    }
}
@Composable
fun ColorDot(color: Int, modifier: Modifier = Modifier) { Box(modifier.size(10.dp).background(Color(color), CircleShape)) }

@Composable
fun BillCard(view: BillView, today: LocalDate, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val arrived = view.hasArrived(today)
    val titleColor = if (arrived) colors.onSurfaceVariant else colors.onSurface
    val container = if (arrived) colors.surfaceContainerLow else colors.surfaceContainerHigh
    val labelColor = if (arrived) lerp(Color(view.values.color), container, 0.28f).toArgb() else view.values.color
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = container),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorDot(labelColor)
                Text(view.values.title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(view.bill.due, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Text(
                    view.values.amount?.let { Money.format(it, view.values.currency) } ?: "仅提醒",
                    style = MaterialTheme.typography.bodyMedium,
                    color = titleColor,
                    fontWeight = if (view.values.amount != null) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun DateField(label: String, value: LocalDate, onChange: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Icon(Icons.Outlined.DateRange, null)
        Spacer(Modifier.width(12.dp))
        Text("$label：$value", Modifier.weight(1f))
    }
    if (open) {
        // Material date picker values are UTC midnight; convert explicitly to calendar dates.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = value.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = Ledger.earliestDate.year..Ledger.latestDate.year
        )
        DatePickerDialog(onDismissRequest = { open = false }, confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }; open = false }, enabled = state.selectedDateMillis != null) { Text("确定") }
        }, dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } }) { DatePicker(state = state) }
    }
}

@Composable
fun ChoiceField(label: String, value: String, options: List<Pair<String, String>>, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = options.firstOrNull { it.first == value }?.second ?: value, onValueChange = {}, readOnly = true,
            label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth(),
        )
        // The read-only field only displays the choice; this layer opens prism_ui's popup menu.
        Box(Modifier.matchParentSize().clickable(role = Role.DropdownList, onClickLabel = label) { expanded = true })
        PrismPopupMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = options.map { (key, text) -> PrismMenuItem(text, checked = key == value, onPressed = { onChange(key) }) },
        )
    }
}
@Composable
fun ConfirmDialog(title: String, message: String, confirm: String = "确定", onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(message, Modifier.verticalScroll(rememberScrollState())) }, confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}
