package cn.zhangyi.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

object Ledger {
    internal val earliestDate = LocalDate.of(1900, 1, 1)
    internal val latestDate = LocalDate.of(2400, 12, 31)
    internal val maxDayOffset = ChronoUnit.DAYS.between(earliestDate, latestDate)

    fun rules(data: LedgerData, subId: String): List<Rule> =
        data.rules.filter { it.subscriptionId == subId }.sortedBy { it.effectiveFrom }

    private fun ruleAt(versions: List<Rule>, due: String): Rule =
        versions.lastOrNull { it.effectiveFrom <= due } ?: versions.firstOrNull() ?: error("订单缺少适用规则")

    fun ruleAt(data: LedgerData, subId: String, due: String): Rule = ruleAt(rules(data, subId), due)

    fun defaultValues(data: LedgerData, bill: Bill): Values = ruleAt(data, bill.subscriptionId, bill.originalDue).values

    fun values(data: LedgerData, bill: Bill): Values = bill.overrides.apply(defaultValues(data, bill))

    fun views(data: LedgerData): List<BillView> {
        val versions = data.rules.groupBy { it.subscriptionId }.mapValues { (_, rows) -> rows.sortedBy { it.effectiveFrom } }
        val categories = data.subscriptions.associate { it.id to it.category }
        return data.bills.filterNot { it.retired || it.paused }.map { bill ->
            val rule = ruleAt(versions.getValue(bill.subscriptionId), bill.originalDue)
            BillView(bill, bill.overrides.apply(rule.values), rule.cycle != null, categories[bill.subscriptionId])
        }.sortedWith(compareBy({ it.bill.due }, { it.values.title }, { it.bill.id }))
    }

    fun totals(bills: List<BillView>): List<Totals> =
        bills.filter { it.values.amount != null }.groupBy { it.values.currency }.toSortedMap().map { (currency, rows) ->
            Totals(currency, rows.fold(0L) { sum, row -> Math.addExact(sum, checkNotNull(row.values.amount)) })
        }

    fun month(bills: List<BillView>, month: YearMonth): List<BillView> =
        bills.filter { YearMonth.from(date(it.bill.due)) == month }

    private data class ScheduleWindow(val rule: Rule, val from: LocalDate, val through: LocalDate)

    // Rule dates and IDs follow the original recurrence. Offsets change displayed dates without changing identity.
    private fun windows(sub: Subscription, versions: List<Rule>): List<ScheduleWindow> =
        versions.mapIndexed { index, rule ->
            ScheduleWindow(
                rule,
                maxOf(date(sub.recordFrom), date(rule.effectiveFrom)),
                versions.getOrNull(index + 1)?.let { date(it.effectiveFrom).minusDays(1) } ?: latestDate,
            )
        }

    private fun billId(rule: Rule, originalDue: LocalDate): String = "${rule.subscriptionId}:${rule.scheduleId}:$originalDue"

    private fun plannedBounds(sub: Subscription, window: ScheduleWindow, from: LocalDate, through: LocalDate): Pair<LocalDate, LocalDate> {
        val offset = window.rule.dayOffset
        val nominalEnd = sub.disabledAfter?.let { date(it).minusDays(window.rule.stopOffset) } ?: latestDate
        val end = minOf(through, latestDate).minusDays(offset)
        return maxOf(window.from, maxOf(from, earliestDate).minusDays(offset)) to minOf(window.through, end, nominalEnd)
    }

    fun generate(data: LedgerData, through: LocalDate): LedgerData {
        val existing = data.bills.associateByTo(linkedMapOf()) { it.id }
        val allRules = data.rules.groupBy { it.subscriptionId }
        for (sub in data.subscriptions) {
            val versions = allRules[sub.id].orEmpty().sortedBy { it.effectiveFrom }
            for (window in windows(sub, versions)) {
                val rule = window.rule
                if (rule.suppressed) continue
                val (from, end) = plannedBounds(sub, window, earliestDate, through)
                if (from > end) continue
                val anchor = date(rule.anchor)
                val occurrences = rule.cycle?.dates(anchor, from, end) ?: listOf(anchor).filter { it in from..end }
                for (original in occurrences) {
                    val id = billId(rule, original)
                    if (id !in existing) {
                        existing[id] = plannedBill(rule, original)
                        require(existing.size <= 250_000) { "订单数量超出安全上限" }
                    }
                }
            }
        }
        return if (existing.size == data.bills.size) data else data.copy(bills = existing.values.toList())
    }

    private fun plannedBill(rule: Rule, original: LocalDate) = Bill(
        billId(rule, original), rule.subscriptionId, rule.scheduleId, original.plusDays(rule.dayOffset).toString(),
        originalDue = original.toString(),
    )

    fun nextOrderDate(data: LedgerData, subId: String, after: LocalDate): LocalDate? =
        nextOrder(data, subId, after)?.bill?.due?.let(::date)

    fun nextOrder(data: LedgerData, subId: String, after: LocalDate): BillView? {
        if (after >= latestDate) return null
        val sub = data.subscriptions.single { it.id == subId }
        val existing = data.bills.filter { it.subscriptionId == subId }.associateBy { it.id }
        val versions = rules(data, subId)
        var next = existing.values.asSequence().filterNot { it.retired || it.paused }.filter { date(it.due) > after }.minByOrNull { it.due }
        for (window in windows(sub, versions)) {
            val rule = window.rule
            if (rule.suppressed) continue
            val (from, through) = plannedBounds(sub, window, after.plusDays(1), next?.let { date(it.due).minusDays(1) } ?: latestDate)
            if (from > through) continue
            val anchor = date(rule.anchor)
            var original = rule.cycle?.next(anchor, from) ?: anchor
            while (original in from..through) {
                if (billId(rule, original) !in existing) {
                    next = plannedBill(rule, original)
                    break
                }
                original = rule.cycle?.next(anchor, original.plusDays(1)) ?: break
            }
        }
        return next?.let { bill ->
            val rule = ruleAt(versions, bill.originalDue)
            BillView(bill, bill.overrides.apply(rule.values), rule.cycle != null, sub.category)
        }
    }

    fun add(data: LedgerData, values: Values, cycle: Cycle?, anchor: LocalDate, fromFirst: Boolean, enabled: Boolean, today: LocalDate, category: String? = null): LedgerData {
        validateValues(values)
        requireValidDate(anchor)
        require(cycle == null || cycle.every in 1..10000) { "周期必须为1至10000" }
        val start = if (cycle == null || fromFirst) anchor else maxOf(anchor, today)
        val sub = Subscription(recordFrom = start.toString(), disabledAfter = if (enabled || cycle == null) null else today.toString(), category = normalizeCategory(category))
        val rule = Rule(subscriptionId = sub.id, effectiveFrom = start.toString(), values = values, cycle = cycle, anchor = anchor.toString())
        val updated = data.copy(subscriptions = data.subscriptions + sub, rules = data.rules + rule)
        if (cycle == null) {
            require(data.bills.size < 250_000) { "订单数量超出安全上限" }
            return updated.copy(bills = data.bills + Bill(billId(rule, anchor), sub.id, rule.scheduleId, anchor.toString()))
        }
        val generated = generate(updated, YearMonth.from(today).plusMonths(1).atEndOfMonth())
        return materializeNext(generated, sub.id, start.minusDays(1))
    }

    private fun materializeNext(data: LedgerData, subId: String, after: LocalDate): LedgerData {
        val first = nextOrder(data, subId, after)?.bill ?: return data
        if (data.bills.any { it.id == first.id }) return data
        require(data.bills.size < 250_000) { "订单数量超出安全上限" }
        return data.copy(bills = data.bills + first)
    }

    private fun scopeStart(scope: OrderScope, today: LocalDate, anchor: Bill?): LocalDate? = when (scope) {
        OrderScope.FOLLOWING -> date(requireNotNull(anchor) { "订单已不存在" }.due)
        OrderScope.FUTURE -> today.plusDays(1)
        OrderScope.ALL -> earliestDate
        OrderScope.ONE, OrderScope.SELECTED -> null
    }

    private fun targets(orders: List<BillView>, scope: OrderScope, start: LocalDate?, billId: String?, selectedIds: Set<String>): List<BillView> =
        orders.filter { order ->
            when (scope) {
                OrderScope.ONE -> order.bill.id == billId
                OrderScope.SELECTED -> order.bill.id in selectedIds
                else -> date(order.bill.due) >= checkNotNull(start)
            }
        }

    fun targets(
        data: LedgerData,
        subId: String,
        scope: OrderScope,
        today: LocalDate,
        billId: String? = null,
        selectedIds: Set<String> = emptySet(),
    ): List<BillView> {
        val orders = views(data.copy(bills = data.bills.filter { it.subscriptionId == subId }))
        return targets(orders, scope, scopeStart(scope, today, orders.find { it.bill.id == billId }?.bill), billId, selectedIds)
    }

    fun mutate(
        data: LedgerData,
        subId: String,
        scope: OrderScope,
        today: LocalDate,
        billId: String? = null,
        selectedIds: Set<String> = emptySet(),
        changed: Fields = Fields(),
        currency: String? = null,
        moveDays: Long = 0,
        delete: Boolean = false,
        amountCurrency: String? = null,
    ): LedgerData {
        val sub = data.subscriptions.single { it.id == subId }
        require(changed.title == null && changed.color == null) { "同一订阅的名称和颜色统一修改" }
        require(moveDays in -maxDayOffset..maxDayOffset) { "移动日期超出范围" }
        (currency ?: changed.currency)?.let { require(it in Money.currencies) { "不支持的币种" } }
        amountCurrency?.let { require(it in Money.currencies) { "不支持的币种" } }
        if (delete && scope == OrderScope.ALL) return delete(data, subId)

        val orders = views(data.copy(bills = data.bills.filter { it.subscriptionId == subId }))
        val start = scopeStart(scope, today, orders.find { it.bill.id == billId }?.bill)
        val affected = targets(orders, scope, start, billId, selectedIds)
        val affectedIds = affected.mapTo(hashSetOf()) { it.bill.id }
        require(scope != OrderScope.ONE || affected.isNotEmpty()) { "订单已不存在" }
        require(scope != OrderScope.SELECTED || (affected.isNotEmpty() && affectedIds == selectedIds)) { "请重新选择要操作的订单" }

        val versions = rules(data, subId)
        if (delete && affected.isNotEmpty() && affected.size == orders.size && versions.all { it.cycle == null }) return delete(data, subId)

        fun patch(values: Values): Values {
            val updated = changed.apply(values).let { if (currency == null) it else it.copy(currency = currency) }
            val amount = changed.amount
            if (amount == null || amountCurrency == null || amountCurrency == updated.currency) return updated.also(::validateValues)
            val scaled = BigDecimal.valueOf(amount, Money.digits(amountCurrency)).movePointRight(Money.digits(updated.currency))
            val minor = try { scaled.longValueExact() } catch (_: ArithmeticException) {
                throw IllegalArgumentException("${updated.currency} 无法精确表示输入金额")
            }
            return updated.copy(amount = minor).also(::validateValues)
        }

        val updatedVersions = if (start == null) versions else windows(sub, versions).flatMap { window ->
            val rule = window.rule
            val threshold = start.minusDays(rule.dayOffset)
            if (rule.suppressed || threshold > window.through) listOf(rule)
            else {
                val updated = if (delete) rule.copy(suppressed = true) else rule.copy(
                    values = patch(rule.values),
                    dayOffset = Math.addExact(rule.dayOffset, moveDays).also {
                        require(it in -maxDayOffset..maxDayOffset) { "移动日期超出范围" }
                    },
                )
                if (updated == rule || threshold <= window.from) listOf(updated)
                else listOf(rule, updated.copy(id = newId(), effectiveFrom = threshold.toString()))
            }
        }
        val bills = data.bills.map { order ->
            if (order.subscriptionId != subId || order.retired) return@map order
            val prior = order.overrides.apply(ruleAt(versions, order.originalDue).values)
            val applies = order.id in affectedIds || (order.paused && start != null && date(order.due) >= start)
            if (applies && delete) return@map order.copy(retired = true, paused = false, overrides = Fields())
            val due = if (applies && moveDays != 0L) requireValidDate(date(order.due).plusDays(moveDays)).toString() else order.due
            val updated = if (applies) patch(prior) else prior
            order.copy(due = due, overrides = Fields.diff(ruleAt(updatedVersions, order.originalDue).values, updated))
        }
        val allRules = if (updatedVersions == versions) data.rules else data.rules.filterNot { it.subscriptionId == subId } + updatedVersions
        return data.copy(rules = allRules, bills = bills)
    }

    fun updateIdentity(data: LedgerData, subId: String, title: String, color: Int): LedgerData {
        val first = rules(data, subId).first()
        validateValues(first.values.copy(title = title, color = color))
        return data.copy(
            rules = data.rules.map { if (it.subscriptionId == subId) it.copy(values = it.values.copy(title = title, color = color)) else it },
            bills = data.bills.map { if (it.subscriptionId == subId) it.copy(overrides = it.overrides.copy(title = null, color = null)) else it },
        )
    }

    fun setCategory(data: LedgerData, subId: String, category: String?): LedgerData {
        val name = normalizeCategory(category)
        return data.copy(subscriptions = data.subscriptions.map {
            if (it.id == subId) it.copy(category = name) else it
        })
    }

    fun normalizeCategory(category: String?): String? = category?.trim()?.takeIf { it.isNotEmpty() }?.also {
        require(it.length <= 40 && it.none(Char::isISOControl)) { "分类名称最多40字，且必须为单行" }
    }

    fun editSubscription(data: LedgerData, subId: String, changed: Fields, currency: String, cycle: Cycle?, anchor: LocalDate, effective: LocalDate, changeSchedule: Boolean): LedgerData {
        requireValidDate(anchor)
        requireValidDate(effective)
        require(cycle == null || cycle.every in 1..10000) { "周期必须为1至10000" }
        val prior = ruleAt(data, subId, effective.toString()).values
        var next = if (changed.title != null || changed.color != null) updateIdentity(data, subId, changed.title ?: prior.title, changed.color ?: prior.color) else data
        val patch = changed.copy(title = null, color = null)
        if (!changeSchedule) return mutate(next, subId, OrderScope.FUTURE, effective.minusDays(1), changed = patch, currency = currency)

        val end = effective.toString()
        val rule = ruleAt(next, subId, end)
        val values = patch.apply(rule.values).copy(currency = currency).also(::validateValues)
        val newRule = Rule(subscriptionId = subId, effectiveFrom = end, values = values, cycle = cycle, anchor = anchor.toString())
        next = next.copy(
            subscriptions = next.subscriptions.map { if (it.id == subId) it.copy(recordFrom = minOf(it.recordFrom, end)) else it },
            rules = next.rules.filterNot { it.subscriptionId == subId && it.effectiveFrom >= end } + newRule,
            bills = next.bills.map { bill ->
                if (bill.subscriptionId != subId || bill.retired) bill
                else if (bill.due >= end) bill.copy(retired = true, paused = false, overrides = Fields())
                else if (bill.originalDue >= end) bill.copy(overrides = Fields.diff(values, values(next, bill)))
                else bill
            },
        )
        return materializeNext(next, subId, effective.minusDays(1))
    }

    fun disable(data: LedgerData, subId: String, after: LocalDate?): LedgerData {
        after?.let(::requireValidDate)
        return data.copy(
            subscriptions = data.subscriptions.map { if (it.id == subId) it.copy(disabledAfter = after?.toString()) else it },
            rules = data.rules.map { if (it.subscriptionId == subId) it.copy(stopOffset = if (after == null) 0 else it.dayOffset) else it },
            bills = data.bills.map { bill ->
                if (bill.subscriptionId == subId && !bill.retired) bill.copy(paused = after != null && date(bill.due) > after) else bill
            },
        )
    }

    fun archive(data: LedgerData, subId: String, value: Boolean): LedgerData =
        data.copy(subscriptions = data.subscriptions.map { if (it.id == subId) it.copy(archived = value) else it })

    fun delete(data: LedgerData, subId: String): LedgerData = data.copy(
        subscriptions = data.subscriptions.filterNot { it.id == subId },
        rules = data.rules.filterNot { it.subscriptionId == subId },
        bills = data.bills.filterNot { it.subscriptionId == subId },
    )

    internal fun requireValidDate(value: LocalDate): LocalDate =
        value.also { require(it in earliestDate..latestDate) { "日期必须在1900年至2400年之间" } }

    fun validateValues(v: Values) {
        require(v.title.isNotBlank() && v.title.length <= 120) { "名称必填，最多120字" }
        require(v.amount == null || v.amount in 0..Money.MAX) { "金额必须不小于0且不超过安全上限" }
        require(v.currency in Money.currencies) { "不支持的币种" }
        require(v.note.length <= 5000) { "备注最多5000字" }
        require(v.color ushr 24 == 0xFF) { "无效标签颜色" }
    }

    internal fun normalizeLegacy(data: LedgerData, snapshots: Map<String, Values>, paidAmounts: Map<String, Long>): LedgerData {
        val versions = data.rules.groupBy { it.subscriptionId }.mapValues { (_, rows) -> rows.sortedBy { it.effectiveFrom } }
        val updated = data.copy(
            rules = data.rules.map { rule ->
                val identity = versions.getValue(rule.subscriptionId).last().values
                rule.copy(values = rule.values.copy(title = identity.title, color = identity.color))
            },
        )
        val existing = data.bills.associateByTo(linkedMapOf()) { it.id }
        for (bill in data.bills) {
            val rule = ruleAt(versions.getValue(bill.subscriptionId), bill.originalDue)
            val identity = versions.getValue(bill.subscriptionId).last().values
            val old = snapshots[bill.id]?.let { it.copy(amount = paidAmounts.getValue(bill.id)) } ?: bill.overrides.apply(rule.values)
            val values = old.copy(title = identity.title, color = identity.color)
            existing[bill.id] = bill.copy(overrides = Fields.diff(rule.values.copy(title = identity.title, color = identity.color), values))
            // Legacy schedule edits skipped dates already recorded under an older schedule.
            if (bill.id in snapshots && !bill.retired && rule.scheduleId != bill.scheduleId) {
                val original = date(bill.originalDue)
                val id = billId(rule, original)
                if (rule.cycle?.next(date(rule.anchor), original) == original && id !in existing) {
                    existing[id] = Bill(id, bill.subscriptionId, rule.scheduleId, bill.due, retired = true)
                }
            }
        }
        return updated.copy(bills = existing.values.toList())
    }
}
