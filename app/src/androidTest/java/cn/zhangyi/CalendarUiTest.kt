package cn.zhangyi

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhangyi.domain.*
import cn.zhangyi.ui.CalendarScreen
import cn.zhangyi.ui.ZhangYiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class CalendarUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun crowdedDayHasBoundedMarkersAndEveryBillAtLargeFontInDarkTheme() {
        val today = LocalDate.now()
        var d = LedgerData()
        repeat(5) { i -> d = Ledger.add(d, Values("同日$i", 1000 + i.toLong(), color = Palette.colors[i]), Cycle(), today, true, true, today) }
        val views = Ledger.views(d)
        var opened: BillView? = null
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                ZhangYiTheme(Preferences("DARK", false)) { CalendarScreen(views, today, {}, { opened = it }, {}) }
            }
        }
        compose.onNodeWithText("+3").assertExists()
        compose.onNodeWithText("当月支出").assertDoesNotExist()
        compose.onNodeWithContentDescription("$today，今天，5笔订单").performClick()
        compose.onNode(hasVerticalScroll()).performScrollToNode(hasText("同日4"))
        compose.onNodeWithText("同日4").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("同日4", opened?.values?.title) }
    }
}
