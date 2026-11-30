package cn.zhangyi

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhangyi.domain.BillView
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Palette
import cn.zhangyi.domain.Preferences
import cn.zhangyi.domain.Values
import cn.zhangyi.ui.DashboardScreen
import cn.zhangyi.ui.ZhangYiTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun upcomingOrdersSortFirstAndTodayReminderCanBeFoundAndOpened() {
        val today = LocalDate.of(2026, 11, 28)
        var data = LedgerData()
        listOf(
            Triple("历史订单", today.minusMonths(1), ""),
            Triple("今天的提醒", today, "去取书"),
            Triple("明天的订单", today.plusDays(1), ""),
            Triple("后天的订单", today.plusDays(2), ""),
            Triple("下月的订单", today.plusDays(3), ""),
            Triple("以后月份的订单", today.plusMonths(2), "")
        ).forEach { (title, due, note) ->
            data = Ledger.add(data, Values(title, null, note = note, color = Palette.colors.first()), null, due, true, true, today)
        }
        val views = Ledger.views(data)
        val ids = views.associate { it.values.title to it.bill.id }
        var opened: BillView? = null
        val prefs = Preferences(dynamicColor = false)
        compose.setContent {
            ZhangYiTheme(prefs) { DashboardScreen(views, today, {}, { opened = it }, prefs, {}) }
        }
        val list = compose.onNode(hasVerticalScroll())
        fun indexOf(title: String): Int = list.fetchSemanticsNode().config[SemanticsProperties.IndexForKey](ids.getValue(title))

        assertTrue(indexOf("明天的订单") >= 0)
        assertTrue(indexOf("明天的订单") < indexOf("后天的订单"))
        assertTrue(indexOf("后天的订单") < indexOf("今天的提醒"))
        assertTrue(indexOf("今天的提醒") < indexOf("历史订单"))
        assertEquals(-1, indexOf("下月的订单"))
        assertEquals(-1, indexOf("以后月份的订单"))
        compose.onNodeWithText("下月预计支出").assertDoesNotExist()

        list.performScrollToNode(hasText("搜索订单"))
        val search = compose.onNodeWithText("搜索订单")
        search.performTextInput("取书")
        search.performImeAction()
        assertEquals(-1, indexOf("明天的订单"))
        assertTrue(indexOf("今天的提醒") >= 0)
        list.performScrollToNode(hasText("今天的提醒"))
        compose.onNodeWithText("今天的提醒").performClick()
        compose.runOnIdle { assertEquals(ids.getValue("今天的提醒"), opened?.bill?.id) }
    }
}
