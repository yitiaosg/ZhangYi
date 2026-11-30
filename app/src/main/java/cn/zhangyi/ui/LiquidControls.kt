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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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

/** True when the current Material scheme is light; picks the alpha of glass tints. */
@Composable
private fun lightScheme(): Boolean = MaterialTheme.colorScheme.surface.luminance() > 0.5f

/**
 * Floating dock. [backdrop] must record the page content drawn beneath the dock. [position] is the
 * continuous page position (for example a pager's current page plus its offset), which the glass
 * indicator follows while no finger is on the bar.
 */
@Composable
internal fun LiquidTabBar(
    labels: List<String>,
    icons: List<ImageVector>,
    selected: Int,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    position: (() -> Float)? = null,
    onSelect: (Int) -> Unit,
) {
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val selectedIndex = remember { { current } }
    val colors = MaterialTheme.colorScheme
    val light = lightScheme()
    LiquidBottomTabs(
        selectedTabIndex = selectedIndex,
        onTabSelected = { select(it) },
        backdrop = backdrop,
        tabsCount = labels.size,
        accentColor = colors.primary,
        containerColor = lerp(colors.surface, colors.primaryContainer, 0.35f).copy(alpha = if (light) 0.5f else 0.45f),
        indicatorColor = colors.primary.copy(alpha = if (light) 0.14f else 0.22f),
        position = position,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            LiquidBottomTab(onClick = { select(index) }, selected = index == selected) {
                Icon(icons[index], contentDescription = null, modifier = Modifier.size(24.dp), tint = colors.onSurface)
                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurface, maxLines = 1)
            }
        }
    }
}

/**
 * iOS-style Liquid Glass switch in the theme's primary color. It always handles its own touches.
 * Inside a toggleable row, pass the row's [interaction]: a press on the row then also shows the
 * glass, and the row keeps the switch semantics.
 */
@Composable
internal fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    interaction: MutableInteractionSource? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    val current by rememberUpdatedState(checked)
    val change by rememberUpdatedState(onCheckedChange)
    val rowPressed = interaction?.collectIsPressedAsState()
    val backdrop = rememberCanvasBackdrop { drawRect(containerColor) }
    LiquidToggle(
        selected = remember { { current } },
        onSelect = { value -> change(value) },
        backdrop = backdrop,
        accentColor = MaterialTheme.colorScheme.primary,
        trackColor = trackColor(),
        modifier = Modifier.padding(vertical = 10.dp),
        pressed = rowPressed?.let { state -> remember(state) { { state.value } } },
        standalone = interaction == null,
    )
}

@Composable
private fun trackColor(): Color =
    MaterialTheme.colorScheme.onSurface.copy(alpha = if (lightScheme()) 0.16f else 0.32f)

/** Liquid Glass slider in the theme's primary color, drawing its thumb over [containerColor]. */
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
        accentColor = MaterialTheme.colorScheme.primary,
        trackColor = trackColor(),
        modifier = modifier.height(40.dp),
    )
}
