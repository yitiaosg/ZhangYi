package cn.zhangyi.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LedgerTest {
    private val today = date("2026-01-01")
    private val values = Values("视频会员", 3000, "CNY", "默认备注", Palette.colors.first())

    private fun ledger(anchor: String = "2026-01-01", fromFirst: Boolean = true, cycle: Cycle = Cycle(), at: LocalDate = today): LedgerData =
        Ledger.generate(Ledger.add(LedgerData(), values, cycle, date(anchor), fromFirst, true, at), date("2026-06-30"))

    private fun bill(data: LedgerData, due: String): Bill = Ledger.views(data).single { it.bill.due == due }.bill
    private fun value(data: LedgerData, due: String): Values = Ledger.values(data, bill(data, due))
    private fun sub(data: LedgerData): String = data.subscriptions.single().id

    private fun expectFailure(action: () -> Unit) {
        try {
            action()
            fail("Should reject invalid input")
        } catch (_: IllegalArgumentException) {
        } catch (_: IllegalStateException) {
        }
    }

    @Test fun monthEndNeverDrifts() {
        val dates = Cycle().dates(date("2026-01-31"), today, date("2026-05-31"))
        assertEquals(listOf("2026-01-31", "2026-02-28", "2026-03-31", "2026-04-30", "2026-05-31"), dates.map { it.toString() })
    }

    @Test fun leapYearRestoresFebruary29() {
        val dates = Cycle(PeriodUnit.YEAR).dates(date("2024-02-29"), date("2024-01-01"), date("2028-12-31"))
        assertEquals(listOf("2024-02-29", "2025-02-28", "2026-02-28", "2027-02-28", "2028-02-29"), dates.map { it.toString() })
    }

    @Test fun quarterAndHalfYearUseOriginalAnchor() {
        assertEquals(date("2027-01-31"), Cycle(PeriodUnit.MONTH, 3).occurrence(date("2026-01-31"), 4))
        assertEquals(date("2027-02-28"), Cycle(PeriodUnit.MONTH, 6).occurrence(date("2024-08-31"), 5))
    }

    @Test fun weeklyCrossesYearAndMonthsByActualDate() {
        val dates = Cycle(PeriodUnit.WEEK).dates(date("2025-12-29"), date("2025-12-01"), date("2026-02-01"))
        assertEquals(listOf("2025-12-29", "2026-01-05", "2026-01-12", "2026-01-19", "2026-01-26"), dates.map { it.toString() })
    }

    @Test fun customPeriodsAndEfficientNextAgree() {
        for (cycle in listOf(Cycle(PeriodUnit.DAY, 10), Cycle(PeriodUnit.WEEK, 3), Cycle(PeriodUnit.MONTH, 5), Cycle(PeriodUnit.YEAR, 2))) {
            val anchor = date("2024-02-29")
            val from = today
            assertEquals(cycle.dates(anchor, from, date("2040-01-01")).first(), cycle.next(anchor, from))
        }
    }

    @Test fun localDateHasNoTimezoneConversion() {
        val before = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Pacific/Kiritimati"))
            val dates = ledger("2025-12-31").bills.map { it.due }
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"))
            assertEquals(dates, ledger("2025-12-31").bills.map { it.due })
        } finally {
            java.util.TimeZone.setDefault(before)
        }
    }

    @Test fun recordingFromTodayKeepsOriginalSchedule() {
        val data = ledger("2025-10-31", fromFirst = false, at = date("2026-02-10"))
        assertEquals("2026-02-28", data.bills.minOf { it.due })
        assertEquals(3000L, value(data, "2026-03-31").amount)
        assertEquals("2025-10-31", ledger("2025-10-31", at = date("2026-02-10")).bills.minOf { it.due })
    }

    @Test fun datesThroughTodayAreArrivedAndStillEditable() {
        val data = ledger("2025-12-01")
        val rows = Ledger.views(data)
        assertTrue(rows[0].hasArrived(today))
        assertTrue(rows[1].hasArrived(today))
        assertFalse(rows[2].hasArrived(today))
        val updated = Ledger.mutate(data, sub(data), OrderScope.ONE, today, rows[0].bill.id, changed = Fields(amount = 1000))
        assertEquals(1000L, value(updated, "2025-12-01").amount)
        assertEquals(values, value(updated, "2026-01-01"))
    }

    @Test fun historicalAnchorSupportsFollowingEditsBeyondForecast() {
        val data = ledger("2025-12-01")
        val selected = bill(data, "2026-01-01")
        val changed = Fields(amount = 4000)
        val updated = Ledger.mutate(data, sub(data), OrderScope.FOLLOWING, date("2026-02-20"), selected.id, changed = changed)
        val extended = Ledger.generate(updated, date("2027-01-31"))
        assertEquals(3000L, value(extended, "2025-12-01").amount)
        assertEquals(4000L, value(extended, "2026-01-01").amount)
        assertEquals(4000L, value(extended, "2027-01-01").amount)
    }

    @Test fun detailedScopeCanClearAmountAndNoteOnDisjointDates() {
        val data = ledger()
        val chosen = setOf(bill(data, "2026-01-01").id, bill(data, "2026-05-01").id)
        val updated = Ledger.mutate(data, sub(data), OrderScope.SELECTED, date("2026-02-01"), selectedIds = chosen, changed = Fields(amountSet = true, noteSet = true))
        assertNull(value(updated, "2026-01-01").amount)
        assertEquals("", value(updated, "2026-05-01").note)
        assertEquals(values, value(updated, "2026-02-01"))
        assertEquals(values, value(updated, "2026-06-01"))
        expectFailure { Ledger.mutate(data, sub(data), OrderScope.SELECTED, today, selectedIds = chosen + "missing", delete = true) }
    }

    @Test fun movingOneOrderAcrossMonthsRetainsIdAndNeverRegeneratesItsOriginalDate() {
        val data = ledger()
        val order = bill(data, "2026-02-01")
        val moved = Ledger.mutate(data, sub(data), OrderScope.ONE, today, order.id, moveDays = 40)
        val extended = Ledger.generate(moved, date("2027-01-31"))
        val updated = bill(extended, "2026-03-13")
        assertEquals(order.id, updated.id)
        assertEquals(order.due, updated.originalDue)
        assertFalse(Ledger.views(extended).any { it.bill.due == order.due })
        assertEquals(listOf("2026-03-01", "2026-03-13"), Ledger.month(Ledger.views(extended), YearMonth.of(2026, 3)).map { it.bill.due })
    }

    @Test fun movingFollowingOrdersShiftsUngeneratedOrdersAndKeepsMonthEndsAnchored() {
        val data = ledger("2026-01-31")
        val order = bill(data, "2026-03-31")
        val moved = Ledger.mutate(data, sub(data), OrderScope.FOLLOWING, today, order.id, moveDays = 2)
        assertEquals(date("2026-06-02"), Ledger.nextOrderDate(moved, sub(data), date("2026-06-01")))
        assertEquals(date("2026-08-02"), Ledger.nextOrderDate(moved, sub(data), date("2026-07-02")))
        val extended = Ledger.generate(moved, date("2026-09-03"))
        assertNotNull(bill(extended, "2026-02-28"))
        assertEquals(order.id, bill(extended, "2026-04-02").id)
        assertNotNull(bill(extended, "2026-09-02"))
        assertEquals(extended, Ledger.generate(extended, date("2026-09-03")))
    }

    @Test fun futureScopeUsesDisplayedDateAfterIndependentMoves() {
        val data = ledger()
        val early = bill(data, "2026-01-01")
        val later = bill(data, "2026-05-01")
        val moved = Ledger.mutate(data, sub(data), OrderScope.ONE, today, early.id, moveDays = 130).let {
            Ledger.mutate(it, sub(it), OrderScope.ONE, today, later.id, moveDays = -122)
        }
        val updated = Ledger.mutate(moved, sub(data), OrderScope.FUTURE, today, changed = Fields(note = "未来", noteSet = true))
        assertEquals("未来", value(updated, "2026-05-11").note)
        assertEquals("默认备注", value(updated, "2025-12-30").note)
        assertEquals("未来", value(updated, "2026-06-01").note)
    }

    @Test fun deletingOneAndThenFutureDoesNotRecreateOrdersAndKeepsToday() {
        val data = ledger("2025-12-01")
        val removed = Ledger.mutate(data, sub(data), OrderScope.ONE, today, bill(data, "2025-12-01").id, delete = true)
        val stopped = Ledger.mutate(removed, sub(data), OrderScope.FUTURE, today, delete = true)
        val extended = Ledger.generate(stopped, date("2028-06-30"))
        assertEquals(listOf("2026-01-01"), Ledger.views(extended).map { it.bill.due })
        assertNull(Ledger.nextOrderDate(extended, sub(data), today))
        assertEquals(1, extended.subscriptions.size)
        assertEquals(LedgerData(), Ledger.mutate(extended, sub(data), OrderScope.ALL, today, delete = true))
    }

    @Test fun standaloneReminderCanBeCreatedFarAheadMovedAndRemoved() {
        val selected = date("2035-03-25")
        val data = Ledger.add(LedgerData(), values.copy(amount = null), null, selected, false, true, today)
        val order = Ledger.views(data).single()
        assertFalse(order.isRecurring)
        assertNull(order.values.amount)
        assertTrue(Ledger.totals(listOf(order)).isEmpty())
        assertEquals(selected, Ledger.nextOrderDate(data, sub(data), today))
        assertEquals(data, Ledger.generate(data, selected.plusYears(1)))
        val moved = Ledger.mutate(data, sub(data), OrderScope.ONE, today, order.bill.id, moveDays = -10)
        assertEquals("2035-03-15", Ledger.views(moved).single().bill.due)
        assertEquals(LedgerData(), Ledger.mutate(moved, sub(data), OrderScope.ONE, today, order.bill.id, delete = true))
    }

    @Test fun subscriptionIdentityAlwaysCoversEveryOrderAndNewOccurrence() {
        val data = ledger()
        val customColor = 0xFF061234.toInt()
        val updated = Ledger.updateIdentity(data, sub(data), "新订阅", customColor)
        val rows = Ledger.views(Ledger.generate(updated, date("2027-01-31")))
        assertTrue(rows.all { it.values.title == "新订阅" && it.values.color == customColor })
        expectFailure { Ledger.mutate(updated, sub(data), OrderScope.ONE, today, rows.first().bill.id, changed = Fields(title = "单期标题")) }
    }

    @Test fun changingCycleKeepsHistoryAndRegeneratesFromEffectiveDate() {
        val data = ledger()
        val changed = Ledger.editSubscription(data, sub(data), Fields(), "CNY", Cycle(PeriodUnit.WEEK, 2), date("2026-03-10"), date("2026-03-01"), true)
        val updated = Ledger.generate(changed, date("2026-06-30"))
        assertEquals(values, value(updated, "2026-02-01"))
        assertNotNull(bill(updated, "2026-03-10"))
        assertNotNull(bill(updated, "2026-03-24"))
        assertFalse(Ledger.views(updated).any { it.bill.due == "2026-03-01" })
        BackupCodec.decode(BackupCodec.encode(updated, Preferences()))
    }

    @Test fun futureSubscriptionCanBeRescheduledBeforeItsOriginalFirstDate() {
        val data = Ledger.add(LedgerData(), values, Cycle(), date("2026-05-01"), false, true, today)
        val changed = Ledger.editSubscription(data, sub(data), Fields(), "CNY", Cycle(), date("2026-03-01"), date("2026-03-01"), true)
        val updated = Ledger.generate(changed, date("2026-06-30"))
        assertEquals("2026-03-01", updated.subscriptions.single().recordFrom)
        assertEquals(values, value(updated, "2026-03-01"))
        BackupCodec.decode(BackupCodec.encode(updated, Preferences()))
    }

    @Test fun stopDateKeepsThatDayAndFindsNoSubsequentOrders() {
        val data = ledger()
        val disabled = Ledger.disable(data, sub(data), date("2026-03-01"))
        val updated = Ledger.generate(disabled, date("2027-12-31"))
        assertNotNull(bill(updated, "2026-03-01"))
        assertFalse(Ledger.views(updated).any { it.bill.due == "2026-04-01" })
        assertNull(Ledger.nextOrderDate(updated, sub(data), date("2026-03-01")))
        val resumed = Ledger.generate(Ledger.disable(updated, sub(data), null), date("2026-04-01"))
        assertNotNull(bill(resumed, "2026-04-01"))
    }

    @Test fun stopAndResumeDoNotRegenerateIndependentlyMovedOrder() {
        val data = ledger()
        val june = bill(data, "2026-06-01")
        val moved = Ledger.mutate(data, sub(data), OrderScope.ONE, today, june.id, moveDays = 30)
        val stopped = Ledger.disable(moved, sub(data), date("2026-06-30"))
        val updated = Ledger.generate(stopped, date("2026-08-31"))
        assertFalse(Ledger.views(updated).any { it.bill.id == june.id })
        val resumed = Ledger.generate(Ledger.disable(updated, sub(data), null), date("2026-08-31"))
        assertEquals("2026-07-01", resumed.bills.single { it.id == june.id }.due)
        assertEquals(2, Ledger.views(resumed).count { it.bill.due == "2026-07-01" })
    }

    @Test fun movingStoppedSubscriptionStillMovesUngeneratedFinalOrder() {
        val data = ledger()
        val stopped = Ledger.disable(data, sub(data), date("2026-08-01"))
        val moved = Ledger.mutate(stopped, sub(data), OrderScope.FUTURE, today, moveDays = 10)
        val updated = Ledger.generate(moved, date("2026-09-30"))
        assertNotNull(bill(updated, "2026-08-11"))
        assertNull(Ledger.nextOrderDate(updated, sub(data), date("2026-08-11")))
        BackupCodec.decode(BackupCodec.encode(updated, Preferences()))
    }

    @Test fun nextOrderRespectsLaterAnchorsAndDeletedForecastRows() {
        val data = Ledger.add(LedgerData(), values, Cycle(), date("2028-01-31"), true, true, today)
        assertEquals("2028-01-31", data.bills.single().due)
        assertEquals(date("2028-01-31"), Ledger.nextOrderDate(data, sub(data), today))
        val generated = Ledger.generate(data, date("2028-01-31"))
        val updated = Ledger.mutate(generated, sub(data), OrderScope.ONE, today, generated.bills.single().id, delete = true)
        assertEquals(date("2028-02-29"), Ledger.nextOrderDate(updated, sub(data), today))
    }

    @Test fun currenciesAreNeverAddedTogetherWithoutConversion() {
        val data = Ledger.add(ledger(), values.copy(title = "USD", currency = "USD", amount = 500), Cycle(), today, true, true, today)
        val totals = Ledger.totals(Ledger.month(Ledger.views(data), YearMonth.from(today)))
        assertEquals(listOf(Totals("CNY", 3000L), Totals("USD", 500L)), totals)
    }

    @Test fun scopedAmountPatchRescalesMinorUnitsAcrossCurrencies() {
        val data = ledger()
        val selected = bill(data, "2026-02-01")
        val mixed = Ledger.mutate(data, sub(data), OrderScope.ONE, today, selected.id, changed = Fields(amount = 30), currency = "JPY")
        val updated = Ledger.mutate(mixed, sub(data), OrderScope.ALL, today, changed = Fields(amount = 1500), amountCurrency = "CNY")
        assertEquals(15L, value(updated, "2026-02-01").amount)
        assertEquals("JPY", value(updated, "2026-02-01").currency)
        assertEquals(1500L, value(updated, "2026-03-01").amount)
        expectFailure { Ledger.mutate(mixed, sub(data), OrderScope.ALL, today, changed = Fields(amount = 1050), amountCurrency = "CNY") }
    }

    @Test fun annualForecastRecordsOneOrderInItsMonth() {
        val data = ledger("2026-02-01", cycle = Cycle(PeriodUnit.YEAR))
        assertTrue(Ledger.month(Ledger.views(data), YearMonth.of(2026, 1)).isEmpty())
        assertEquals(3000L, Ledger.totals(Ledger.month(Ledger.views(data), YearMonth.of(2026, 2))).single().amount)
        assertTrue(Ledger.month(Ledger.views(data), YearMonth.of(2026, 3)).isEmpty())
    }

    @Test fun repeatedRefreshKeepsDistinctSubscriptionsOnSameDay() {
        val data = Ledger.add(ledger(), values.copy(title = "另一笔"), Cycle(), today, true, true, today)
        val once = Ledger.generate(data, date("2027-01-31"))
        var again = once
        repeat(5) { again = Ledger.generate(again, date("2027-01-31")) }
        assertEquals(once, again)
        assertEquals(2, Ledger.views(again).count { it.bill.due == "2026-01-01" })
        assertEquals(again.bills.size, again.bills.map { it.id }.distinct().size)
    }

    @Test fun backupRoundTripIncludesScopeDefaultsMovesRemindersAndSettings() {
        val data = ledger()
        val moved = Ledger.mutate(data, sub(data), OrderScope.FOLLOWING, today, bill(data, "2026-03-01").id, changed = Fields(amountSet = true), moveDays = 4)
        val removed = Ledger.mutate(moved, sub(data), OrderScope.ONE, today, bill(data, "2026-02-01").id, delete = true)
        val withReminder = Ledger.add(removed, values.copy(amount = null), null, today, true, true, today, "日常")
        val prefs = Preferences("DARK", false, "USD", "CNY", listOf("USD", "CNY"), listOf(0xFF432123.toInt()), true, mapOf("CNY" to "7.1"))
        val result = BackupCodec.decode(BackupCodec.encode(withReminder, prefs))
        assertEquals(withReminder, result.data)
        assertEquals(prefs, result.settings)
        val restored = requireNotNull(result.data)
        assertEquals(Ledger.generate(withReminder, date("2027-02-01")), Ledger.generate(restored, date("2027-02-01")))
        assertEquals("日常", Ledger.views(restored).single { !it.isRecurring }.category)
    }

    @Test fun invalidBackupFieldsAndRelationshipsAreRejected() {
        val data = ledger()
        val raw = BackupCodec.encode(data, Preferences())
        expectFailure { BackupCodec.decode("{broken") }
        expectFailure { BackupCodec.decode(raw.replace("\"formatVersion\": 3", "\"formatVersion\": 999")) }
        expectFailure { BackupCodec.decode(raw.replace("  \"formatVersion\": 3,\n", "")) }
        expectFailure { BackupCodec.decode(raw.replace("      \"archived\": false,\n", "")) }
        expectFailure { BackupCodec.decode(BackupCodec.encode(data.copy(bills = data.bills + data.bills.first()), Preferences())) }
        expectFailure { BackupCodec.decode(BackupCodec.encode(data.copy(rules = data.rules.map { it.copy(values = it.values.copy(amount = -1)) }), Preferences())) }
        expectFailure { BackupCodec.decode(BackupCodec.encode(data.copy(subscriptions = emptyList()), Preferences())) }
    }

    @Test fun legacyBackupKeepsOrderSnapshotValuesAndNormalizesIdentity() {
        val legacy = """
            {
              "formatVersion": 1,
              "appVersion": "1.0.0",
              "exportedAt": "2026-01-01T00:00:00Z",
              "data": {
                "subscriptions": [{"id":"s","recordFrom":"2026-01-01","disabledAfter":null,"archived":false,"createdAt":"2026-01-01"}],
                "rules": [{"id":"r","subscriptionId":"s","effectiveFrom":"2026-01-01","values":{"title":"订阅","amount":3000,"currency":"CNY","note":"","color":-1},"cycle":{"unit":"MONTH","every":1},"anchor":"2026-01-01","scheduleId":"p"}],
                "bills": [{"id":"s:p:2026-01-01","subscriptionId":"s","scheduleId":"p","due":"2026-01-01","overrides":{"title":"单期旧名称","amount":2500,"note":"旧备注","noteSet":true,"color":null},"snapshot":{"title":"单期旧名称","amount":2500,"currency":"CNY","note":"旧备注","color":-1},"retired":false}],
                "payments": [{"billId":"s:p:2026-01-01","paidOn":"2026-01-02","actualAmount":2400}]
              },
              "settings": {"theme":"SYSTEM","dynamicColor":true,"currency":"CNY"}
            }
        """.trimIndent()
        val backup = BackupCodec.decode(legacy)
        assertEquals(3, backup.formatVersion)
        assertEquals(Values("订阅", 2400, "CNY", "旧备注", -1), Ledger.views(requireNotNull(backup.data)).single().values)
        assertEquals(backup.data, BackupCodec.decode(BackupCodec.encode(backup.data, backup.settings)).data)
    }

    @Test fun formatTwoBackupsUseExistingLabelsAndBuiltInRates() {
        val backup = BackupCodec.decode("""
            {
              "formatVersion": 2,
              "appVersion": "1.1.1",
              "exportedAt": "2026-11-28T00:00:00Z",
              "data": {
                "subscriptions": [{"id":"s","recordFrom":"2026-01-01","disabledAfter":null,"archived":false,"createdAt":"2026-01-01"}],
                "rules": [{"id":"r","subscriptionId":"s","effectiveFrom":"2026-01-01","values":{"title":"视频","amount":990,"currency":"CNY","note":"","color":-1},"cycle":null,"anchor":"2026-01-01","scheduleId":"p","dayOffset":0,"suppressed":false,"stopOffset":0}],
                "bills": [{"id":"s:p:2026-01-01","subscriptionId":"s","scheduleId":"p","due":"2026-01-01","overrides":{"title":null,"amount":null,"note":"","noteSet":false,"color":null,"amountSet":false,"currency":null},"retired":false,"originalDue":"2026-01-01","paused":false}]
              },
              "settings": {"theme":"DARK","dynamicColor":false,"currency":"CNY","reportingCurrency":null,"recentCurrencies":[],"customLabelColors":[-1]}
            }
        """.trimIndent())
        val item = Ledger.views(requireNotNull(backup.data)).single()
        assertNull(item.category)
        assertEquals(-1, item.values.color)
        assertEquals(Preferences("DARK", false, customLabelColors = listOf(-1)), backup.settings)
    }

    @Test fun moneyUsesExactMinorUnits() {
        assertEquals(101L, Money.parse("1.01", "CNY"))
        assertEquals(1L, Money.parse("1", "JPY"))
        assertEquals(0L, Money.parse("0", "CNY", true))
        assertEquals("1.01", Money.input(101, "CNY"))
        for (text in listOf("0", "-1", "NaN", "1e5", "1,000")) expectFailure { Money.parse(text, "CNY") }
        expectFailure { Money.parse("0.001", "CNY") }
    }

    @Test fun palettePrefersUnusedThenLeastUsedAndNotMostRecent() {
        var data = LedgerData()
        repeat(Palette.colors.size) { index ->
            val chosen = Palette.choose(data, today)
            assertEquals(Palette.colors[index], chosen)
            data = Ledger.add(data, values.copy(color = chosen), Cycle(), today, true, true, today)
        }
        assertEquals(Palette.colors.first(), Palette.choose(data, today))
    }
}
