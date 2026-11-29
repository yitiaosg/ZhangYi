package cn.zhangyi.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.zhangyi.domain.BackupCodec
import cn.zhangyi.domain.ExchangeRates
import cn.zhangyi.domain.Money
import cn.zhangyi.domain.Preferences
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class PreferenceStore(context: Context) {
    private val store = context.settingsDataStore
    private val theme = stringPreferencesKey("theme")
    private val dynamic = booleanPreferencesKey("dynamic_color")
    private val currency = stringPreferencesKey("currency")
    private val reportingCurrency = stringPreferencesKey("reporting_currency")
    private val recentCurrencies = stringPreferencesKey("recent_currencies")
    private val customLabelColors = stringPreferencesKey("custom_label_colors")
    private val groupByCategory = booleanPreferencesKey("group_by_category")
    private val exchangeRateOverrides = stringPreferencesKey("exchange_rate_overrides")

    val flow = store.data.map { saved ->
        Preferences(
            theme = saved[theme] ?: "SYSTEM",
            dynamicColor = saved[dynamic] ?: true,
            currency = saved[currency] ?: "CNY",
            reportingCurrency = saved[reportingCurrency]?.takeIf { it in Money.currencies },
            recentCurrencies = saved[recentCurrencies]?.split(',')?.filter { it in Money.currencies }?.distinct()
                ?: listOfNotNull(saved[currency]?.takeIf { it in Money.currencies }),
            customLabelColors = saved[customLabelColors].orEmpty().split(',').mapNotNull(String::toIntOrNull).distinct(),
            groupByCategory = saved[groupByCategory] ?: false,
            exchangeRateOverrides = saved[exchangeRateOverrides]?.let { raw ->
                runCatching { BackupCodec.json.decodeFromString<Map<String, String>>(raw) }.getOrNull()
                    ?.takeIf(ExchangeRates::isValidOverrides)
            }.orEmpty()
        )
    }

    suspend fun write(p: Preferences) {
        store.edit { saved ->
            saved[theme] = p.theme
            saved[dynamic] = p.dynamicColor
            saved[currency] = p.currency
            if (p.reportingCurrency == null) saved.remove(reportingCurrency)
            else saved[reportingCurrency] = p.reportingCurrency
            saved[recentCurrencies] = p.recentCurrencies.joinToString(",")
            saved[customLabelColors] = p.customLabelColors.joinToString(",")
            saved[groupByCategory] = p.groupByCategory
            saved[exchangeRateOverrides] = BackupCodec.json.encodeToString(p.exchangeRateOverrides)
        }
    }
}
