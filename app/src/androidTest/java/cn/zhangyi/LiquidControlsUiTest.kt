package cn.zhangyi

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhangyi.ui.LiquidSwitch
import cn.zhangyi.ui.LiquidTabBar
import cn.zhangyi.ui.LiquidValueSlider
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class LiquidControlsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun dockSelectsTabsOverRecordedBackdrop() {
        var selected by mutableIntStateOf(0)
        compose.setContent {
            MaterialTheme(lightColorScheme()) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(Color.Magenta))
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        LiquidTabBar(
                            listOf("看板", "日历", "订阅"),
                            listOf(Icons.Outlined.Home, Icons.Outlined.DateRange, Icons.Outlined.Home),
                            selected, backdrop,
                        ) { selected = it }
                    }
                }
            }
        }
        compose.onNodeWithText("看板").assertIsSelected()
        compose.onNodeWithText("日历").performClick()
        compose.waitForIdle()
        assertEquals(1, selected)
        compose.onNodeWithText("日历").assertIsSelected()
        compose.onNodeWithText("看板").performClick()
        compose.waitForIdle()
        assertEquals(0, selected)

        // Pressing another tab and dragging across selects the tab where the finger lifts.
        val first = compose.onNodeWithText("看板").fetchSemanticsNode().boundsInRoot.center
        val last = compose.onNodeWithText("订阅").fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput {
            down(first)
            moveTo(Offset((first.x + last.x) / 2f, first.y))
            moveTo(last)
            up()
        }
        compose.waitForIdle()
        assertEquals(2, selected)
    }

    @Test fun switchTogglesOnTapAndRowTogglesExactlyOnce() {
        var direct by mutableStateOf(false)
        var row by mutableStateOf(false)
        compose.setContent {
            MaterialTheme(lightColorScheme()) {
                Column(Modifier.padding(24.dp)) {
                    Box(Modifier.testTag("direct")) { LiquidSwitch(direct, { direct = it }) }
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        Modifier.fillMaxWidth().testTag("row").toggleable(
                            row, interactionSource = interaction, indication = LocalIndication.current,
                            role = Role.Switch, onValueChange = { row = it },
                        ),
                    ) {
                        Text("行开关")
                        Box(Modifier.align(Alignment.CenterEnd).testTag("rowSwitch")) {
                            LiquidSwitch(row, { row = it }, interaction)
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("direct").performClick()
        compose.waitForIdle()
        assertTrue(direct)
        compose.onNodeWithTag("row").performClick()
        compose.waitForIdle()
        assertTrue(row)
        // Tapping the switch itself inside the row toggles once, not twice.
        compose.onNodeWithTag("rowSwitch", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue(!row)
    }

    @Test fun heldSwitchThumbTurnsIntoClearGlass() {
        compose.setContent {
            MaterialTheme(lightColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color.White).testTag("scene")) {
                    Box(Modifier.align(Alignment.Center).testTag("switch")) {
                        LiquidSwitch(checked = true, onCheckedChange = {}, containerColor = Color.White)
                    }
                }
            }
        }
        compose.waitForIdle()
        val bounds = compose.onNodeWithTag("switch").fetchSemanticsNode().boundsInRoot
        // The checked thumb sits on the right side of the green track.
        val x = (bounds.left + bounds.width * 0.66f).toInt()
        val y = bounds.center.y.toInt()
        fun pixel() = compose.onNodeWithTag("scene").captureToImage().toPixelMap()[x, y]

        val idle = pixel()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("switch").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(600)
        val held = pixel()
        compose.onNodeWithTag("switch").performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        val change = abs(held.red - idle.red) + abs(held.green - idle.green) + abs(held.blue - idle.blue)
        assertTrue("Pressed thumb should reveal the refracted track (idle=$idle held=$held)", change > 0.15f)
    }

    @Test fun sliderDragChangesValue() {
        var value by mutableFloatStateOf(0f)
        compose.setContent {
            MaterialTheme(lightColorScheme()) {
                Box(Modifier.padding(32.dp).testTag("slider")) {
                    LiquidValueSlider(value, { value = it }, -1f..1f)
                }
            }
        }
        compose.onNodeWithTag("slider").performTouchInput { swipeRight(startX = centerX, endX = right - 4f) }
        compose.waitForIdle()
        assertTrue("Dragging right should raise the value, got $value", value > 0.5f)
    }
}
