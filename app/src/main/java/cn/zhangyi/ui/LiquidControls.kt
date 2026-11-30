package cn.zhangyi.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cn.zhangyi.ui.liquid.LiquidBottomTab
import cn.zhangyi.ui.liquid.LiquidBottomTabs
import cn.zhangyi.ui.liquid.LiquidSlider
import cn.zhangyi.ui.liquid.LiquidToggle
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

/*
 * Thin adapters between ZhangYi screens and the AndroidLiquidGlass catalog components in
 * `ui/liquid` (LiquidBottomTabs, LiquidToggle, LiquidSlider), which render through the
 * io.github.kyant0:backdrop library.
 */

/** Floating dock. [backdrop] must record the page content drawn beneath the dock. */
@Composable
internal fun LiquidTabBar(
    labels: List<String>,
    icons: List<ImageVector>,
    selected: Int,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val selectedIndex = remember { { current } }
    val contentColor = MaterialTheme.colorScheme.onSurface
    LiquidBottomTabs(
        selectedTabIndex = selectedIndex,
        onTabSelected = { select(it) },
        backdrop = backdrop,
        tabsCount = labels.size,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            LiquidBottomTab(onClick = { select(index) }, selected = index == selected) {
                Icon(icons[index], contentDescription = null, modifier = Modifier.size(24.dp), tint = contentColor)
                Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor, maxLines = 1)
            }
        }
    }
}

/**
 * iOS-style Liquid Glass switch. With [onCheckedChange] `null`, the enclosing row handles the
 * toggle and [interaction] only drives the glass press effect.
 */
@Composable
internal fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    val current by rememberUpdatedState(checked)
    val change by rememberUpdatedState(onCheckedChange)
    val pressed by interaction.collectIsPressedAsState()
    val backdrop = rememberCanvasBackdrop { drawRect(containerColor) }
    LiquidToggle(
        selected = remember { { current } },
        onSelect = { value -> change?.invoke(value) },
        backdrop = backdrop,
        modifier = Modifier.padding(vertical = 10.dp),
        pressed = if (onCheckedChange == null) remember { { pressed } } else null,
    )
}

/** Liquid Glass slider that draws its thumb over [containerColor]. */
@Composable
internal fun LiquidValueSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    LiquidSlider(
        value = remember { { current } },
        onValueChange = { change(it) },
        valueRange = valueRange,
        visibilityThreshold = (valueRange.endInclusive - valueRange.start) / 1000f,
        backdrop = rememberCanvasBackdrop { drawRect(containerColor) },
        modifier = modifier.height(40.dp),
    )
}
