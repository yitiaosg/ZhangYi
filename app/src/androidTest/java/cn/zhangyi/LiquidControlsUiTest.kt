package cn.zhangyi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhangyi.ui.LiquidSwitch
import cn.zhangyi.ui.LiquidTabBar
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LiquidControlsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun holdingGlassControlsRevealsMoreBackdropUntilRelease() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Magenta).testTag("scene")) {
                    Box(Modifier.align(Alignment.TopCenter).padding(top = 32.dp)) {
                        Box(Modifier.testTag("switch")) {
                            LiquidSwitch(checked = false, onCheckedChange = {})
                        }
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        LiquidTabBar(listOf("看板", "日历"), listOf(Icons.Outlined.Home, Icons.Outlined.DateRange), 0) {}
                    }
                }
            }
        }

        checkBackdropWhileHeld(compose.onNodeWithTag("switch"), sampleX = 0.78f)
        checkBackdropWhileHeld(compose.onNodeWithText("日历"), sampleX = 0.23f)
    }

    private fun checkBackdropWhileHeld(control: SemanticsNodeInteraction, sampleX: Float) {
        val bounds = control.fetchSemanticsNode().boundsInRoot
        val x = (bounds.left + bounds.width * sampleX).toInt()
        val y = bounds.center.y.toInt()
        fun green() = compose.onNodeWithTag("scene").captureToImage().toPixelMap()[x, y].green

        val idle = green()
        control.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(650)
        val held = green()
        control.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(650)
        assertTrue("Held glass should reveal more of the magenta backdrop", held < idle - 0.15f)
        assertTrue("Released glass should restore its tint", abs(green() - idle) < 0.08f)
    }
}
