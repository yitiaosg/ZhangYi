/*
 * Refraction shader adapted from AndroidLiquidGlass, copyright 2025 Kyant.
 * Licensed under the Apache License, Version 2.0.
 * https://github.com/Kyant0/AndroidLiquidGlass/blob/eb4a0ea2e17542ea28c2e71088f7dd9acf77aad5/backdrop/src/commonMain/kotlin/com/kyant/backdrop/internal/Shaders.kt
 */
package cn.zhangyi.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

@Composable
internal fun LiquidTabBar(labels: List<String>, icons: List<ImageVector>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember(labels.size) { List(labels.size) { MutableInteractionSource() } }
    val pressed = interactions.map { it.collectIsPressedAsState().value }.any { it }
    val press by glassPressProgress(pressed)
    val position by animateFloatAsState(
        selected.toFloat(),
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "栏目位置",
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .shadow(7.dp, CircleShape).clip(CircleShape).height(60.dp).selectableGroup(),
        contentAlignment = Alignment.CenterStart,
    ) {
        GlassSurface(
            Modifier.matchParentSize(),
            lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.18f),
            colors.surfaceContainer,
            opacity = lerp(0.91f, 0.37f, press),
        )
        val width = (maxWidth - 8.dp) / labels.size
        GlassSurface(
            Modifier.padding(start = 4.dp).offset {
                IntOffset((width * position.coerceIn(0f, labels.lastIndex.toFloat())).roundToPx(), 0)
            }
                .size(width, 50.dp),
            lerp(colors.primaryContainer, colors.surface, 0.24f),
            colors.primaryContainer,
            opacity = lerp(0.94f, 0.47f, press),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            labels.forEachIndexed { index, label ->
                val active = selected == index
                val tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f).height(60.dp).clip(CircleShape).selectable(
                        selected = active,
                        interactionSource = interactions[index],
                        indication = LocalIndication.current,
                        role = Role.Tab,
                        onClick = { onSelect(index) },
                    ),
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icons[index], contentDescription = null, modifier = Modifier.size(21.dp), tint = tint)
                    Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val colors = MaterialTheme.colorScheme
    val pressed by interaction.collectIsPressedAsState()
    val press by glassPressProgress(pressed)
    val fraction by animateFloatAsState(
        if (checked) 1f else 0f,
        spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "开关位置",
    )
    Box(
        Modifier.size(58.dp, 48.dp).then(
            if (onCheckedChange == null) Modifier
            else Modifier.toggleable(
                checked,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        ),
        contentAlignment = Alignment.CenterStart,
    ) {
        GlassSurface(
            Modifier.size(58.dp, 29.dp),
            lerp(colors.surfaceContainerHighest, colors.primary, fraction),
            lerp(colors.surfaceContainerHigh, colors.primary, fraction),
            opacity = lerp(1f, 0.38f, press),
        )
        GlassSurface(
            Modifier.offset { IntOffset((3.dp + 25.dp * fraction).roundToPx(), 0) }
                .size(27.dp, 23.dp).shadow(2.dp, CircleShape),
            lerp(colors.surface, Color.White, 0.8f),
            lerp(colors.surface, Color.White, 0.57f),
            opacity = lerp(1f, 0.68f, press),
        )
    }
}

@Composable
private fun glassPressProgress(pressed: Boolean): State<Float> =
    animateFloatAsState(
        if (pressed) 1f else 0f,
        tween(durationMillis = if (pressed) 150 else 210),
        label = "玻璃按压",
    )

@Composable
private fun GlassSurface(modifier: Modifier, top: Color, bottom: Color, opacity: Float) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val hardware = LocalView.current.isHardwareAccelerated
    val effect = remember(size, hardware) {
        if (Build.VERSION.SDK_INT >= 33 && hardware && size.width > 0 && size.height > 0) {
            runCatching { capsuleRefraction(size) }.getOrNull()
        } else null
    }
    Box(
        modifier.clip(CircleShape).onSizeChanged { size = it }
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), bottom.copy(alpha = 0.34f))), CircleShape)
    ) {
        Box(
            Modifier.matchParentSize().graphicsLayer { renderEffect = effect }
                .background(Brush.linearGradient(listOf(top, lerp(top, bottom, 0.28f), bottom).map {
                    it.copy(alpha = it.alpha * opacity)
                })),
        )
    }
}

@RequiresApi(33)
private fun capsuleRefraction(size: IntSize): RenderEffect {
    val radius = minOf(size.width, size.height) / 2f
    val shader = RuntimeShader(CapsuleRefraction).apply {
        setFloatUniform("size", size.width.toFloat(), size.height.toFloat())
        setFloatUniform("radius", radius)
        setFloatUniform("refractionHeight", radius * 0.55f)
        setFloatUniform("refractionAmount", -radius * 0.65f)
    }
    return android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}

// Adapted to a uniform radius, with the gradient guarded at the exact center.
private const val CapsuleRefraction = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float refractionHeight;
uniform float refractionAmount;

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    return outside + min(max(cornerCoord.x, cornerCoord.y), 0.0);
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        float2 corner = max(cornerCoord, 0.0);
        return sign(coord) * corner / max(length(corner), 0.0001);
    }
    float gradX = step(cornerCoord.y, cornerCoord.x);
    return sign(coord) * float2(gradX, 1.0 - gradX);
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    float distance = circleMap(1.0 + min(sd, 0.0) / refractionHeight) * refractionAmount;
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, radius);
    return content.eval(clamp(coord + distance * grad, float2(0.0), size - float2(0.5)));
}
"""
