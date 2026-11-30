package cn.zhangyi

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cn.zhangyi.domain.Cycle
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Palette
import cn.zhangyi.domain.Values
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** Captures the glass controls and swipe transitions so CI can keep them for visual review. */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val repository get() = (compose.activity.application as ZhangYiApplication).repository
    private val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "screens").apply { mkdirs() }

    private fun save(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun captureGlassControlsAndTransitions() {
        val today = LocalDate.now()
        runBlocking {
            repository.update {
                var data = LedgerData()
                listOf("视频会员", "云存储", "音乐", "健身房").forEachIndexed { i, title ->
                    data = Ledger.add(data, Values(title, 1500L + i * 1000, color = Palette.colors[i * 3]), Cycle(), today.minusDays(i.toLong()), true, true, today)
                }
                data
            }
        }
        waitForText("本月支出")
        compose.waitForIdle()
        save("01-dashboard")

        // Hold the 订阅 tab: the indicator should already sit under the finger.
        val subscriptions = compose.onNode(tab("订阅")).fetchSemanticsNode().boundsInRoot.center
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { down(subscriptions) }
        compose.mainClock.advanceTimeBy(500)
        save("02-dock-held-on-subscriptions")
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        waitForText("搜索名称或备注")
        compose.waitForIdle()

        compose.onNode(tab("日历")).performClick()
        waitForText("订单日历")
        compose.waitForIdle()
        save("03-calendar")

        // Halfway through a month swipe and a page swipe.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("monthPager").performTouchInput {
            down(center)
            repeat(8) { moveBy(Offset(-width * 0.05f, 0f)) }
        }
        compose.mainClock.advanceTimeBy(200)
        save("04-month-swipe")
        compose.onNodeWithTag("monthPager").performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        val y = compose.onNodeWithText("订单日历").fetchSemanticsNode().boundsInRoot.center.y
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput {
            down(Offset(width * 0.8f, y))
            repeat(8) { moveBy(Offset(-width * 0.05f, 0f)) }
        }
        compose.mainClock.advanceTimeBy(200)
        save("05-page-swipe")
        compose.onRoot().performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        compose.onNode(tab("设置")).performClick()
        waitForText("导出 JSON 备份")
        compose.waitForIdle()
        save("06-settings")

        // Hold a switch without releasing: the thumb turns into clear glass.
        // The merged row node spans the whole list item; its switch sits 64 dp from the right edge.
        val row = compose.onNodeWithText("按分类分组").fetchSemanticsNode().boundsInRoot
        val inset = with(compose.density) { 64.dp.toPx() }
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { down(Offset(row.right - inset, row.center.y)) }
        compose.mainClock.advanceTimeBy(500)
        save("07-switch-held")
        compose.onRoot().performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }
}
