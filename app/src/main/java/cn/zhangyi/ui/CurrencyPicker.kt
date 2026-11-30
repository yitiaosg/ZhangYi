package cn.zhangyi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zhangyi.domain.Money
import cn.zhangyi.ui.prism.PrismMenuItem
import cn.zhangyi.ui.prism.PrismMenuSection
import cn.zhangyi.ui.prism.PrismPopupMenu

private val currencyNames = mapOf(
    "CNY" to "人民币", "USD" to "美元", "EUR" to "欧元", "GBP" to "英镑", "JPY" to "日元",
    "HKD" to "港元", "TWD" to "新台币", "KRW" to "韩元", "SGD" to "新加坡元",
    "AUD" to "澳元", "CAD" to "加元", "CHF" to "瑞士法郎",
)

private fun currencyName(code: String): String? = currencyNames[code]
private fun currencyLabel(code: String): String = currencyName(code)?.let { "$code $it" } ?: code

/** Currency selector that opens prism_ui's anchored popup menu (see ui/prism). */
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
    var query by rememberSaveable { mutableStateOf("") }
    Box {
        FilledTonalButton(
            onClick = { query = ""; open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium)
                Text(selected?.let(::currencyLabel) ?: unselectedLabel, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        val keyword = query.trim()
        fun matches(text: String) = text.contains(keyword, ignoreCase = true)
        val recent = recentCurrencies.distinct().filter { it in availableCurrencies && matches(currencyLabel(it)) }
        val other = availableCurrencies.filter { it !in recent && matches(currencyLabel(it)) }
        val choose: (String?) -> Unit = { code -> open = false; onSelect(code) }
        val items = buildList {
            if (allowSeparate && matches(unselectedLabel)) {
                add(PrismMenuItem(unselectedLabel, checked = selected == null, onPressed = { choose(null) }))
            }
            recent.forEachIndexed { index, code ->
                add(currencyItem(code, selected, if (index == 0) PrismMenuSection("最近使用") else null) { choose(code) })
            }
            other.forEachIndexed { index, code ->
                val section = when {
                    index != 0 -> null
                    recent.isNotEmpty() -> PrismMenuSection("其他币种")
                    isNotEmpty() -> PrismMenuSection()
                    else -> null
                }
                add(currencyItem(code, selected, section) { choose(code) })
            }
            if (isEmpty()) add(PrismMenuItem("没有匹配的币种", onPressed = null))
        }
        PrismPopupMenu(
            expanded = open,
            onDismissRequest = { open = false },
            items = items,
            header = { MenuSearchField(query) { query = it } },
        )
    }
}

private fun currencyItem(code: String, selected: String?, section: PrismMenuSection?, onPressed: () -> Unit) =
    PrismMenuItem(code, detail = currencyName(code), checked = selected == code, section = section, onPressed = onPressed)

/** Capsule search field placed above the menu rows. */
@Composable
private fun MenuSearchField(value: String, onValueChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp).height(40.dp).background(colors.onSurface.copy(alpha = 0.07f), CircleShape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("搜索币种", color = colors.onSurfaceVariant, fontSize = 15.sp)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
