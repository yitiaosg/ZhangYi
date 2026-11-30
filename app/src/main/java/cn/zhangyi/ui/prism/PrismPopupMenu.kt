/*
 * Ported to Jetpack Compose from prism_ui by chen08209 (https://github.com/chen08209/prism_ui),
 * revision ace24ee: lib/popup.dart (AnchoredPopupRoute placement and motion, PopupMenu rows,
 * sections, dividers and pressed tint), lib/liquid_glass.dart (menuShadows), lib/surface.dart
 * (floating surface level), lib/divider.dart and lib/icons/glyphs.dart (Glyphs.check).
 *
 * This file is a derivative of prism_ui and is licensed under the GNU General Public License,
 * version 3 (see LICENSES/GPL-3.0.txt). Flutter rendering details that have no Compose
 * counterpart (the liquid glass droplet morph, superellipse corners, remote-key focus) are
 * left out; the measurements, colors and spring constants below come from the source.
 */
package cn.zhangyi.ui.prism

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.EaseOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.platform.LocalDensity

// popup.dart
private val ScreenMargin = 16.dp
private val AnchorOverlap = 8.dp
private val CardInset = 8.dp
private val ItemRadius = 16.dp // AppCorner.md
private val CardRadius = ItemRadius + CardInset
private val DetailGap = 8.dp
private val SubmenuArrowSize = 16.dp
private val ItemPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
private val ItemArrowPadding = PaddingValues(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 8.dp)
private val DividerHeight = CardInset * 2 + 1.dp
private val MenuMinWidth = 160.dp
private val MenuMaxWidth = 280.dp
private const val DefaultMaxVisibleItems = 7
private const val DismissScale = 0.8f
private const val ShrinkMillis = 200
private val OpenContentBlur = 4.dp

// typography.dart: subheadline(15, 20), footnote(13, 18)
private val Subheadline = TextStyle(fontSize = 15.sp, lineHeight = 20.sp)
private val Footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
private val RowExtent = 12.dp + 20.dp + 12.dp

/** prism_ui's PopupMenuSection: sets an item and those after it apart, with an optional title. */
data class PrismMenuSection(val title: String? = null)

/** prism_ui's PopupMenuItem, limited to what ZhangYi uses. */
data class PrismMenuItem(
    val label: String,
    val detail: String? = null,
    val checked: Boolean? = null,
    val section: PrismMenuSection? = null,
    val onPressed: (() -> Unit)?,
)

private val ColorSchemeIsDark: Boolean @Composable get() = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** SurfaceLevel.floatingOf(colorScheme).colorOf(colorScheme) from surface.dart. */
@Composable
private fun floatingSurfaceColor(): Color {
    val colors = MaterialTheme.colorScheme
    return if (ColorSchemeIsDark) colors.surfaceContainerHigh else colors.surfaceBright
}

/**
 * An anchored popup menu laid over the start of its anchor (PopupPlacement.overAnchorStart),
 * opening on prism_ui's measured spring and shrinking to [DismissScale] as it fades.
 */
@Composable
fun PrismPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<PrismMenuItem>,
    modifier: Modifier = Modifier,
    maxVisibleItems: Int = DefaultMaxVisibleItems,
    header: (@Composable () -> Unit)? = null,
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = expanded
    if (!expanded && !state.currentState && state.isIdle) return
    val density = LocalDensity.current
    val safeTop = WindowInsets.safeDrawing.getTop(density)
    val safeBottom = WindowInsets.safeDrawing.getBottom(density)
    val provider = remember(density, safeTop, safeBottom) {
        OverAnchorStartPosition(
            margin = with(density) { ScreenMargin.roundToPx() },
            overlap = with(density) { AnchorOverlap.roundToPx() },
            safeTop = safeTop,
            safeBottom = safeBottom,
        )
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        val transition = rememberTransition(state, label = "prism popup")
        val progress by transition.animateFloat(
            transitionSpec = {
                // _open: SpringDescription.withDampingRatio(mass: 1, stiffness: 400, ratio: 0.754)
                if (targetState) spring(dampingRatio = 0.754f, stiffness = 400f, visibilityThreshold = 0.001f)
                else tween(ShrinkMillis, easing = EaseOut)
            },
            label = "progress",
        ) { if (it) 1f else 0f }
        val opening = transition.targetState
        val dark = ColorSchemeIsDark
        val shadowColor = MaterialTheme.colorScheme.shadow.copy(alpha = 0.118f * if (dark) 1.5f else 1f)
        Box(
            modifier
                .padding(bottom = 8.dp) // room for menuShadows' (0, 8) offset
                .graphicsLayer {
                    val scale = if (opening) lerp(0.5f, 1f, progress) else lerp(DismissScale, 1f, progress)
                    scaleX = scale
                    scaleY = scale
                    alpha = if (opening) (progress * 2f).coerceIn(0f, 1f) else progress
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .widthIn(MenuMinWidth, MenuMaxWidth)
                .fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(CardRadius), ambientColor = shadowColor, spotColor = shadowColor)
                .clip(RoundedCornerShape(CardRadius))
                .background(floatingSurfaceColor())
                .blur(if (opening) OpenContentBlur * (1f - progress).coerceIn(0f, 1f) else 0.dp)
                .padding(CardInset),
        ) {
            Column {
                header?.invoke()
                MenuContent(items, maxVisibleItems, onDismissRequest)
            }
        }
    }
}

@Composable
private fun MenuContent(items: List<PrismMenuItem>, maxVisibleItems: Int, close: () -> Unit) {
    val checked = items.indexOfFirst { it.checked == true }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (checked - maxVisibleItems / 2).coerceAtLeast(0))
    LazyColumn(Modifier.heightIn(max = RowExtent * (maxVisibleItems + 0.5f)), state = list) {
        items.forEachIndexed { index, item ->
            item.section?.let { section ->
                if (index > 0) item(key = "divider-$index") { MenuDivider() }
                section.title?.let { title -> item(key = "title-$index") { SectionTitle(title) } }
            }
            item(key = "row-$index") {
                MenuRow(item) { item.onPressed?.invoke(); close() }
            }
        }
    }
}

@Composable
private fun MenuDivider() {
    Box(Modifier.fillMaxWidth().height(DividerHeight), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)))
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 2.dp).semantics { heading() },
        style = Footnote,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MenuRow(item: PrismMenuItem, onTap: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val enabled = item.onPressed != null
    val foreground = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.3f)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val isChecked = item.checked == true
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ItemRadius))
            .background(
                if (!pressed) Color.Transparent
                else if (ColorSchemeIsDark) Color(0x40CCCCCC) else Color(0x66BCBCBC),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = if (item.checked != null) Role.RadioButton else Role.Button,
                onClick = onTap,
            )
            .semantics(mergeDescendants = true) {}
            .padding(if (isChecked) ItemArrowPadding else ItemPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(DetailGap)) {
            Text(item.label, Modifier.weight(1f, fill = false), style = Subheadline, color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.detail?.let {
                Text(
                    it,
                    style = Subheadline.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.3f),
                    maxLines = 1,
                )
            }
        }
        if (isChecked) {
            Spacer(Modifier.width(8.dp))
            PrismCheckGlyph(foreground, SubmenuArrowSize)
        }
    }
}

/** Glyphs.check: a polyline on prism_ui's 24-unit grid, stroked at Glyph.strokeWidth (1.8). */
@Composable
fun PrismCheckGlyph(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val unit = this.size.minDimension / 24f
        val path = Path().apply {
            moveTo(4.8f * unit, 12.5f * unit)
            lineTo(9.6f * unit, 17.3f * unit)
            lineTo(19.4f * unit, 6.7f * unit)
        }
        drawPath(path, color, style = Stroke(width = 1.8f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** _PopupLayoutDelegate with PopupPlacement.overAnchorStart. */
private class OverAnchorStartPosition(
    private val margin: Int,
    private val overlap: Int,
    private val safeTop: Int,
    private val safeBottom: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val minX = margin
        val maxX = windowSize.width - margin - popupContentSize.width
        val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val minY = safeTop + margin
        val maxY = windowSize.height - safeBottom - margin - popupContentSize.height
        val y = anchorBounds.top - overlap
        return IntOffset(x.coerceIn(minX, maxOf(minX, maxX)), y.coerceIn(minY, maxOf(minY, maxY)))
    }
}
