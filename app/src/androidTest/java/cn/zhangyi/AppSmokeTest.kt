package cn.zhangyi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhangyi.domain.BillView
import cn.zhangyi.domain.Cycle
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Palette
import cn.zhangyi.domain.Values
import cn.zhangyi.ui.MonthFormat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val repository get() = (compose.activity.application as ZhangYiApplication).repository

    @Before fun reset() {
        runBlocking { repository.update { LedgerData() } }
        waitForText("本月支出")
    }

    @Test fun floatingDockOverlaysDashboardAndLeavesAddButtonAboveIt() {
        val dock = compose.onNodeWithText("看板").fetchSemanticsNode().boundsInRoot
        val list = compose.onNode(hasScrollAction()).fetchSemanticsNode().boundsInRoot
        val add = compose.onNodeWithText("新增订单", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        assertTrue(list.bottom > dock.bottom)
        assertTrue(add.bottom < dock.top)
    }

    @Test fun createAndEditStandaloneReminderThenNavigateMainTabs() {
        val name = "界面测试提醒"
        val newName = "已修改的界面提醒"
        compose.onNodeWithText("新增订单", useUnmergedTree = true).performClick()
        compose.onNodeWithText("名称").performTextInput(name)
        compose.onNodeWithText("保存订单").performScrollTo().performClick()

        waitForText("本月支出")
        waitForLedger { it.any { row -> row.values.title == name && row.values.amount == null } }
        openBoardOrder(name)
        compose.onNodeWithText("仅提醒").assertIsDisplayed()
        compose.onNodeWithText("编辑").performClick()
        compose.onNodeWithText("订单名称").performTextReplacement(newName)
        compose.onNodeWithText("保存").performScrollTo().performClick()
        waitForText(newName)
        compose.onNodeWithText(newName).assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performClick()

        compose.waitUntil(15_000) { compose.onNodeWithText("账易").isDisplayed() }
        compose.onNodeWithText("日历").performClick()
        compose.onNodeWithText("回到今天").assertExists()
        compose.onNodeWithText("订阅").performClick()
        compose.onNodeWithText("搜索名称或备注").assertExists()
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithText("导出 JSON 备份").performScrollTo().assertExists()
    }

    @Test fun calendarCreatesOrderForSelectedDate() {
        val selected = YearMonth.now().plusMonths(1).atDay(7)
        val name = "从日历添加的订单"
        compose.onNodeWithText("日历").performClick()
        compose.onNodeWithContentDescription("下个月").performClick()
        compose.onNodeWithContentDescription("$selected，0笔订单").performClick()
        compose.onNodeWithContentDescription("为所选日期新增订单").performClick()

        compose.onNodeWithText("订单日期：$selected").assertExists()
        compose.onNodeWithText("周期").performClick()
        compose.onNodeWithText("首次日期：$selected").assertExists()
        compose.onNodeWithText("单次").performClick()
        compose.onNodeWithText("分类").performScrollTo().performClick()
        waitForText("新建分类…")
        compose.onNodeWithText("新建分类…").performClick()
        waitForText("新分类名称")
        compose.onNodeWithText("新分类名称").performTextInput("日常")
        compose.onNodeWithText("使用新分类").performClick()
        compose.onNodeWithText("名称").performScrollTo().performTextInput(name)
        compose.onNodeWithText("保存订单").performScrollTo().performClick()

        waitForLedger { orders ->
            orders.any { it.values.title == name && it.bill.due == selected.toString() && it.category == "日常" }
        }
        waitForText("订单日历")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(name))
        compose.onNodeWithText(name).assertIsDisplayed()
    }

    @Test fun calendarSwipesMonthsAndMainTabs() {
        val month = YearMonth.now()
        val current = month.format(MonthFormat)
        val next = month.plusMonths(1).format(MonthFormat)
        compose.onNodeWithText("日历").performClick()
        compose.onNodeWithText(current).performTouchInput { swipeLeft() }
        compose.onNodeWithText(next).performTouchInput { swipeRight() }
        compose.onNodeWithText(current).assertExists()
        compose.onNodeWithText("订单日历").performTouchInput { swipeLeft() }
        compose.onNodeWithText("搜索名称或备注").assertExists()
    }

    @Test fun manuallyCalibratedRateIsSavedInSettings() {
        val previous = runBlocking { repository.settings.first() }
        try {
            runBlocking { repository.setPreferences(previous.copy(reportingCurrency = "CNY")) }
            compose.onNodeWithText("设置").performClick()
            compose.onNodeWithText("手动校准汇率").performScrollTo().performClick()
            compose.onNodeWithText("1 USD = 多少 CNY").performTextReplacement("7.23")
            compose.onNodeWithText("保存").performClick()
            compose.waitUntil(15_000) {
                runBlocking { repository.settings.first().exchangeRateOverrides["CNY"] == "7.23" }
            }
        } finally {
            runBlocking { repository.setPreferences(previous) }
        }
    }

    @Test fun customScopeEditsOnlyCheckedPastAndFutureOrders() {
        val today = LocalDate.now()
        val current = today.withDayOfMonth(1)
        val earlier = current.minusMonths(1)
        val later = current.plusMonths(1)
        val note = "只修改勾选的订单"
        val values = Values("界面测试订阅", 3000, color = Palette.colors.first())
        runBlocking { repository.update { Ledger.add(it, values, Cycle(), earlier, true, true, today) } }
        waitForLedger { it.size == 3 }

        openBoardOrder(current.toString())
        compose.onNodeWithText("编辑").performClick()
        compose.onNodeWithText("备注").performTextInput(note)
        compose.onNodeWithText("下一步").performScrollTo().performClick()
        compose.onNodeWithText("逐笔选择").performClick()
        compose.onNodeWithText(earlier.toString()).performScrollTo().performClick()
        compose.onNodeWithText(later.toString()).performScrollTo().performClick()
        compose.onNodeWithText("已选 2 笔").assertIsDisplayed()
        compose.onNodeWithText("保存").performClick()

        waitForLedger { orders ->
            orders.filter { it.values.note == note }.map { it.bill.due }.toSet() == setOf(earlier.toString(), later.toString())
        }
        waitForText("订单详情")
    }

    private fun openBoardOrder(text: String) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).performClick()
        compose.onNodeWithText("订单详情").assertExists()
    }

    private fun waitForText(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForLedger(predicate: (List<BillView>) -> Boolean) {
        compose.waitUntil(15_000) { runBlocking { predicate(Ledger.views(repository.data.first())) } }
    }
}
