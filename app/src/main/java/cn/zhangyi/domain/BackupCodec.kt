package cn.zhangyi.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.time.Instant

object BackupCodec {
    const val MAX_BYTES = 32 * 1024 * 1024
    val json = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = false; isLenient = false; explicitNulls = true }

    fun encode(data: LedgerData?, settings: Preferences?): String {
        require(data != null || settings != null) { "请选择要备份的内容" }
        val text = json.encodeToString(Backup(exportedAt = Instant.now().toString(), data = data, settings = settings))
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "账本超过32 MiB备份上限，无法导出可恢复文件" }
        return text
    }

    private val valuesKeys = setOf("title", "amount", "currency", "note", "color")
    private val fieldsKeys = setOf("title", "amount", "note", "noteSet", "color")
    private val billKeys = setOf("id", "subscriptionId", "scheduleId", "due", "overrides", "retired")
    private val ruleKeys = setOf("id", "subscriptionId", "effectiveFrom", "values", "cycle", "anchor", "scheduleId")
    private val settingKeys = setOf("theme", "dynamicColor", "currency")

    fun decode(text: String): Backup {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "备份不能超过32 MiB" }
        val root = json.parseToJsonElement(text).jsonObject
        expectKeys(root, setOf("formatVersion", "appVersion", "exportedAt", "data", "settings"), "备份头")
        val version = root.getValue("formatVersion").jsonPrimitive.int
        require(version in 1..3) { "备份版本不兼容，仅支持格式1至3" }

        val payload = root.getValue("data").takeUnless { it == JsonNull }?.jsonObject
        val settings = root.getValue("settings").takeUnless { it == JsonNull }
        require(version == 3 || (payload != null && settings != null)) { "旧版备份缺少账本或设置" }
        payload?.let { checkLedgerFields(it, version) }
        if (settings != null) {
            val keys = settingKeys + when (version) {
                1 -> emptySet()
                2 -> setOf("reportingCurrency", "recentCurrencies", "customLabelColors")
                else -> setOf("reportingCurrency", "recentCurrencies", "customLabelColors", "groupByCategory", "exchangeRateOverrides")
            }
            expectKeys(settings, keys, "设置")
        }

        val backup = if (version == 1) decodeLegacy(root, requireNotNull(payload))
        else json.decodeFromJsonElement<Backup>(root).copy(formatVersion = 3)
        validate(backup)
        return backup
    }

    private fun checkLedgerFields(payload: JsonObject, version: Int) {
        val legacy = version == 1
        expectKeys(payload, setOf("subscriptions", "rules", "bills") + if (legacy) setOf("payments") else emptySet(), "账本")
        val rowKeys = setOf("id", "recordFrom", "disabledAfter", "archived", "createdAt") +
            if (version == 3) setOf("category") else emptySet()
        payload.getValue("subscriptions").jsonArray.forEach {
            expectKeys(it, rowKeys, "订阅")
        }
        payload.getValue("rules").jsonArray.forEach {
            expectKeys(it, ruleKeys + if (legacy) emptySet() else setOf("dayOffset", "suppressed", "stopOffset"), "规则")
            expectKeys(it.jsonObject.getValue("values"), valuesKeys, "订单信息")
            val cycle = it.jsonObject.getValue("cycle")
            if (legacy || cycle != JsonNull) expectKeys(cycle, setOf("unit", "every"), "周期")
        }
        payload.getValue("bills").jsonArray.forEach {
            expectKeys(it, billKeys + if (legacy) setOf("snapshot") else setOf("originalDue", "paused"), "订单")
            expectKeys(it.jsonObject.getValue("overrides"), fieldsKeys + if (legacy) emptySet() else setOf("amountSet", "currency"), "单期设置")
            if (legacy) it.jsonObject.getValue("snapshot").takeIf { snapshot -> snapshot != JsonNull }?.let { snapshot ->
                expectKeys(snapshot, valuesKeys, "订单快照")
            }
        }

    }

    private fun expectKeys(element: JsonElement, keys: Set<String>, name: String) {
        require(element.jsonObject.keys == keys) { "${name}字段缺失或不受支持" }
    }

    @Serializable
    internal data class LegacyPayment(val billId: String, val paidOn: String, val actualAmount: Long)

    internal fun legacyBill(row: JsonObject): Pair<Bill, Values?> =
        json.decodeFromJsonElement<Bill>(JsonObject(row - "snapshot")) to
            row["snapshot"]?.takeIf { it != JsonNull }?.let { json.decodeFromJsonElement<Values>(it) }

    private fun decodeLegacy(root: JsonObject, payload: JsonObject): Backup {
        val subscriptions = json.decodeFromJsonElement<List<Subscription>>(payload.getValue("subscriptions"))
        val rules = json.decodeFromJsonElement<List<Rule>>(payload.getValue("rules"))
        val rows = payload.getValue("bills").jsonArray.map { legacyBill(it.jsonObject) }
        val bills = rows.map { it.first }
        val snapshots = rows.mapNotNull { (bill, frozen) -> frozen?.let { bill.id to it } }.toMap()
        val payments = payload.getValue("payments").jsonArray.map {
            expectKeys(it, setOf("billId", "paidOn", "actualAmount"), "旧版付款记录")
            json.decodeFromJsonElement<LegacyPayment>(it)
        }
        require(subscriptions.size <= 10_000 && rules.size <= 100_000 && bills.size <= 250_000 && payments.size <= 250_000) { "数据数量超出安全上限" }
        unique(bills.map { it.id })
        unique(payments.map { it.billId })
        require(snapshots.keys == payments.mapTo(hashSetOf()) { it.billId }) { "旧版付款记录和订单快照不一致" }
        for (payment in payments) {
            validDate(payment.paidOn)
            require(payment.actualAmount in 0..Money.MAX) { "旧版实际金额无效" }
            Ledger.validateValues(snapshots.getValue(payment.billId))
        }

        val data = Ledger.normalizeLegacy(LedgerData(subscriptions, rules, bills), snapshots, payments.associate { it.billId to it.actualAmount })
        return Backup(
            appVersion = root.getValue("appVersion").jsonPrimitive.content,
            exportedAt = root.getValue("exportedAt").jsonPrimitive.content,
            data = data,
            settings = json.decodeFromJsonElement(root.getValue("settings")),
        )
    }

    private fun unique(ids: List<String>) {
        require(ids.size == ids.toSet().size && ids.none { it.isBlank() || it.length > 240 }) { "标识重复或无效" }
    }

    private fun validDate(s: String) = Ledger.requireValidDate(date(s)).also { require(it.toString() == s) { "日期无效" } }

    fun validate(b: Backup) {
        require(b.formatVersion == 3) { "备份版本不兼容" }
        require(b.data != null || b.settings != null) { "备份缺少账本和设置" }
        require(b.appVersion.isNotBlank() && b.appVersion.length < 100)
        Instant.parse(b.exportedAt)
        b.settings?.let(::validateSettings)
        b.data?.let(::validateLedger)
    }

    private fun validateSettings(settings: Preferences) {
        require(settings.theme in listOf("SYSTEM", "LIGHT", "DARK")) { "主题设置无效" }
        require(settings.currency in Money.currencies) { "默认币种无效" }
        require(settings.reportingCurrency == null || settings.reportingCurrency in Money.currencies) { "统计币种无效" }
        val recent = settings.recentCurrencies
        require(recent.distinct().size == recent.size && recent.all { it in Money.currencies }) { "近期币种无效" }
        val colors = settings.customLabelColors
        require(colors.distinct().size == colors.size && colors.all { it ushr 24 == 0xFF }) { "自定义标签颜色无效" }
        require(ExchangeRates.isValidOverrides(settings.exchangeRateOverrides)) { "手动汇率设置无效" }
    }

    private fun validateLedger(d: LedgerData) {
        require(d.subscriptions.size <= 10_000 && d.rules.size <= 100_000 && d.bills.size <= 250_000) { "数据数量超出安全上限" }
        unique(d.subscriptions.map { it.id })
        unique(d.rules.map { it.id })
        unique(d.bills.map { it.id })
        val subs = d.subscriptions.associateBy { it.id }
        val rules = d.rules.groupBy { it.subscriptionId }.mapValues { (_, rows) -> rows.sortedBy { it.effectiveFrom } }
        for (sub in d.subscriptions) {
            validDate(sub.recordFrom)
            validDate(sub.createdAt)
            sub.disabledAfter?.let(::validDate)
            require(Ledger.normalizeCategory(sub.category) == sub.category) { "分类名称无效" }
            val versions = rules[sub.id].orEmpty()
            require(versions.isNotEmpty()) { "订阅缺少默认规则" }
            unique(versions.map { it.effectiveFrom })
            require(versions.first().effectiveFrom <= sub.recordFrom) { "规则未覆盖记录起始日期" }
            require(versions.all { it.values.title == versions.first().values.title && it.values.color == versions.first().values.color }) { "同一订阅的名称和颜色必须一致" }
            // Versions sharing a schedule keep the original recurrence anchor and interval.
            versions.groupBy { it.scheduleId }.forEach { (_, rows) ->
                require(rows.distinctBy { it.anchor to it.cycle }.size == 1) { "同一账期锚点冲突" }
            }
            val segments = versions.mapIndexedNotNull { index, rule ->
                rule.scheduleId.takeIf { index == 0 || versions[index - 1].scheduleId != rule.scheduleId }
            }
            require(segments.distinct().size == segments.size) { "账期版本顺序冲突" }
        }
        for (rule in d.rules) {
            require(rule.subscriptionId in subs) { "规则关联不存在" }
            require(rule.scheduleId.isNotBlank() && rule.scheduleId.length <= 100) { "账期标识无效" }
            validDate(rule.effectiveFrom)
            validDate(rule.anchor)
            require(rule.cycle == null || rule.cycle.every in 1..10000) { "周期必须为1至10000" }
            require(rule.dayOffset in -Ledger.maxDayOffset..Ledger.maxDayOffset) { "周期移动超出支持范围" }
            require(rule.stopOffset in -Ledger.maxDayOffset..Ledger.maxDayOffset) { "周期截止日期超出支持范围" }
            Ledger.validateValues(rule.values)
        }
        for (bill in d.bills) {
            val sub = subs[bill.subscriptionId] ?: error("订单关联不存在")
            validDate(bill.due)
            validDate(bill.originalDue)
            require(bill.originalDue >= sub.recordFrom) { "订单早于记录起始日期" }
            require(!bill.paused || (sub.disabledAfter != null && !bill.retired)) { "暂停订单无效" }
            require(bill.id == "${bill.subscriptionId}:${bill.scheduleId}:${bill.originalDue}") { "订单标识不匹配" }
            require(bill.scheduleId.isNotBlank() && bill.scheduleId.length <= 100) { "账期标识无效" }
            val patch = bill.overrides
            require(patch.title == null && patch.color == null) { "单期订单的名称和颜色继承订阅" }
            require(patch.note.length <= 5000 && (patch.noteSet || patch.note.isEmpty())) { "单期备注无效" }
            val rule = rules.getValue(sub.id).last { it.effectiveFrom <= bill.originalDue }
            Ledger.validateValues(patch.apply(rule.values))
        }
    }
}
