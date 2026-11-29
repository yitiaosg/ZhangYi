package cn.zhangyi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.Money

private val currencyNames = mapOf(
    "CNY" to "人民币", "USD" to "美元", "EUR" to "欧元", "GBP" to "英镑", "JPY" to "日元",
    "HKD" to "港元", "TWD" to "新台币", "KRW" to "韩元", "SGD" to "新加坡元",
    "AUD" to "澳元", "CAD" to "加元", "CHF" to "瑞士法郎",
)

private fun currencyLabel(code: String): String = currencyNames[code]?.let { "$code $it" } ?: code

@Composable
fun CurrencyPicker(
    label: String,
    selected: String?,
    recentCurrencies: List<String>,
    onSelect: (String?) -> Unit,
    allowSeparate: Boolean = false,
    unselectedLabel: String = "按原币种汇总",
    availableCurrencies: List<String> = Money.currencies,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    FilledTonalButton(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(selected?.let(::currencyLabel) ?: unselectedLabel, style = MaterialTheme.typography.bodyLarge)
        }
        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
    }
    if (!open) return

    // Grouped menu and checkmark selection are design references from prism_ui.
    var query by rememberSaveable { mutableStateOf("") }
    val keyword = query.trim()
    val recent = recentCurrencies.distinct().filter { it in availableCurrencies && currencyLabel(it).contains(keyword, ignoreCase = true) }
    val other = availableCurrencies.filter { it !in recent && currencyLabel(it).contains(keyword, ignoreCase = true) }
    val showSeparate = allowSeparate && unselectedLabel.contains(keyword, ignoreCase = true)
    val choose: (String?) -> Unit = { code -> open = false; onSelect(code) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text("搜索币种") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 316.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (showSeparate) item {
                        CurrencyOption(unselectedLabel, selected == null) { choose(null) }
                    }
                    if (recent.isNotEmpty()) {
                        item { CurrencySection("最近使用") }
                        items(recent, key = { it }) { code -> CurrencyOption(currencyLabel(code), selected == code) { choose(code) } }
                    }
                    if (other.isNotEmpty()) {
                        if (recent.isNotEmpty()) item { CurrencySection("其他币种") }
                        items(other, key = { it }) { code -> CurrencyOption(currencyLabel(code), selected == code) { choose(code) } }
                    }
                    if (!showSeparate && recent.isEmpty() && other.isEmpty()) {
                        item { Text("没有匹配的币种", Modifier.padding(12.dp)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("取消") } },
    )
}

@Composable
private fun CurrencySection(title: String) {
    Text(
        title, Modifier.padding(start = 14.dp, top = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CurrencyOption(title: String, checked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 47.dp).clip(RoundedCornerShape(14.dp))
            .background(if (checked) colors.secondaryContainer else colors.surfaceContainerLow)
            .selectable(selected = checked, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title, Modifier.weight(1f),
            color = if (checked) colors.onSecondaryContainer else colors.onSurface,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (checked) Icon(Icons.Default.Check, null, tint = colors.onSecondaryContainer)
    }
}
