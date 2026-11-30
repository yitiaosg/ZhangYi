package cn.zhangyi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.ExchangeRates
import cn.zhangyi.domain.Money
import cn.zhangyi.domain.Preferences
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.exp
import kotlin.math.ln

@Composable
internal fun RateCalibrationDialog(
    prefs: Preferences,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
) {
    var currency by rememberSaveable { mutableStateOf(prefs.reportingCurrency?.takeUnless { it == "USD" } ?: "CNY") }
    val reference = ExchangeRates.defaultUnitsPerUsd(currency)
    val saved = prefs.exchangeRateOverrides[currency]
    var input by rememberSaveable(currency) { mutableStateOf(saved ?: reference.toPlainString()) }
    val result = runCatching { ExchangeRates.parseUnitsPerUsd(input) }
    val rate = result.getOrNull()
    val logReference = ln(reference.toDouble()).toFloat()
    val sliderSpan = ln(4.0).toFloat()
    val sliderRange = (logReference - sliderSpan)..(logReference + sliderSpan)
    val sliderValue = rate?.let { ln(it.toDouble()).toFloat() } ?: logReference
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动校准汇率") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CurrencyPicker(
                    "校准币种", currency, prefs.recentCurrencies,
                    onSelect = { it?.let { selected -> currency = selected } },
                    availableCurrencies = Money.currencies.filterNot { it == "USD" },
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("1 USD = 多少 $currency") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = result.isFailure,
                    supportingText = { Text(result.exceptionOrNull()?.message ?: "内置参考 ${reference.toPlainString()}") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("÷4", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LiquidValueSlider(
                        value = sliderValue.coerceIn(sliderRange),
                        valueRange = sliderRange,
                        onValueChange = {
                            input = BigDecimal.valueOf(exp(it.toDouble())).setScale(8, RoundingMode.HALF_UP)
                                .stripTrailingZeros().toPlainString()
                        },
                        modifier = Modifier.weight(1f).testTag("rateSlider"),
                    )
                    Text("×4", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(
                    enabled = input != reference.toPlainString() || saved != null,
                    onClick = { input = reference.toPlainString() },
                ) { Text("填入内置汇率") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = rate != null,
                onClick = {
                    val edited = checkNotNull(rate)
                    onSave(currency, edited.takeUnless { it.compareTo(reference) == 0 }?.toPlainString())
                },
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
