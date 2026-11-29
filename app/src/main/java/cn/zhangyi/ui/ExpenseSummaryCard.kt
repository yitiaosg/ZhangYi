package cn.zhangyi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.BillView
import cn.zhangyi.domain.ExchangeRates
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.Money

internal val expenseInfo = "月度支出按订单日期归入相应月份，汇总设有金额的订单。" +
    "汇总币种在设置中选择。默认使用美联储 H.10 ${ExchangeRates.snapshotDate} 的离线参考汇率。手动校准后优先使用你保存的汇率。"

@Composable
fun ExpenseSummaryCard(
    title: String,
    views: List<BillView>,
    reportingCurrency: String?,
    rates: Map<String, String>,
) {
    val totals = remember(views) { Ledger.totals(views) }
    val converted = remember(totals, reportingCurrency, rates) {
        reportingCurrency?.let { ExchangeRates.total(totals, it, rates) }
    }
    val totalStyle = MaterialTheme.typography.headlineMedium
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                InfoAction("月度支出", expenseInfo)
            }
            when {
                totals.isEmpty() -> Text("暂无金额", color = MaterialTheme.colorScheme.onSurfaceVariant)
                converted != null -> {
                    val prefix = if (totals.any { it.currency != reportingCurrency }) "≈ " else ""
                    Text("$prefix$reportingCurrency ${converted.toPlainString()}", style = totalStyle, fontWeight = FontWeight.SemiBold)
                }
                else -> {
                    if (reportingCurrency != null) Text("部分币种缺少参考汇率", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    totals.forEach { Text(Money.format(it.amount, it.currency), style = totalStyle, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}
