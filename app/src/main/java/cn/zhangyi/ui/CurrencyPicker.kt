package cn.zhangyi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.Money

private val currencyNames = mapOf(
    "CNY" to "人民币",
    "USD" to "美元",
    "EUR" to "欧元",
    "GBP" to "英镑",
    "JPY" to "日元",
    "HKD" to "港元",
    "TWD" to "新台币",
    "KRW" to "韩元",
    "SGD" to "新加坡元",
    "AUD" to "澳元",
    "CAD" to "加元",
    "CHF" to "瑞士法郎"
)

private fun currencyLabel(code: String): String = currencyNames[code]?.let { "$code $it" } ?: code

@Composable
fun CurrencyPicker(
    label: String,
    selected: String?,
    recentCurrencies: List<String>,
    onSelect: (String?) -> Unit,
    allowSeparate: Boolean = false,
    unselectedLabel: String = "按原币种汇总"
) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(selected?.let(::currencyLabel) ?: unselectedLabel, style = MaterialTheme.typography.bodyLarge)
        }
        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
    }
    if (open) {
        val ordered = (recentCurrencies.filter { it in Money.currencies } + Money.currencies).distinct()
        val options: List<String?> = if (allowSeparate) listOf(null) + ordered else ordered
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp).selectableGroup()) {
                    items(options, key = { it.orEmpty() }) { code ->
                        val checked = code == selected
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                selected = checked,
                                role = Role.RadioButton,
                                onClick = {
                                    open = false
                                    onSelect(code)
                                }
                            ).padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = checked, onClick = null)
                            Text(code?.let(::currencyLabel) ?: unselectedLabel, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("取消") } }
        )
    }
}
