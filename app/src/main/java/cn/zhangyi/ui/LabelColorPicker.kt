package cn.zhangyi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Palette
import java.util.Locale

fun ledgerLabelColors(data: LedgerData): List<Int> = data.rules
    .asReversed()
    .map { it.values.color }
    .filter { it !in Palette.colors }
    .distinct()

private fun labelHex(color: Int): String = (color and 0xFFFFFF).toString(16)
    .padStart(6, '0').uppercase(Locale.ROOT)

private val hueSpectrum = Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) })

@Composable
fun LabelColorPicker(
    selected: Int,
    onChange: (Int) -> Unit,
    customColors: List<Int> = emptyList(),
    onCustomColorAdded: (Int) -> Unit = {}
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var customizing by rememberSaveable { mutableStateOf(false) }
    val outline = MaterialTheme.colorScheme.outlineVariant
    OutlinedButton(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth().height(56.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(24.dp).background(Color(selected), CircleShape).border(1.dp, outline, CircleShape))
            Text("标签颜色", Modifier.weight(1f))
            Text("#${labelHex(selected)}", style = MaterialTheme.typography.labelMedium)
        }
    }

    if (!open) return
    val dismiss = {
        open = false
        customizing = false
    }
    if (customizing) {
        CustomLabelColorDialog(selected, { customizing = false }) { color ->
            if (color !in Palette.colors) onCustomColorAdded(color)
            onChange(color)
            dismiss()
        }
    } else {
        val saved = (customColors + selected).distinct().filter { it !in Palette.colors }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("标签颜色") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ColorSwatches(Palette.colors, selected) {
                        onChange(it)
                        dismiss()
                    }
                    if (saved.isNotEmpty()) {
                        Text("自定颜色", style = MaterialTheme.typography.labelLarge)
                        ColorSwatches(saved, selected) {
                            onChange(it)
                            dismiss()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { customizing = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("添加颜色")
                }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text("取消") } }
        )
    }
}

@Composable
private fun ColorSwatches(colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        colors.forEach { argb ->
            val color = Color(argb)
            IconToggleButton(
                checked = argb == selected,
                onCheckedChange = { onSelect(argb) },
                modifier = Modifier.semantics { contentDescription = "颜色 #${labelHex(argb)}" }
            ) {
                Box(
                    Modifier.size(34.dp).background(color, CircleShape).border(1.dp, outline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (argb == selected) {
                        Icon(Icons.Filled.Check, null, tint = if (color.luminance() > 0.35f) Color.Black else Color.White)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomLabelColorDialog(initial: Int, back: () -> Unit, onSelect: (Int) -> Unit) {
    val initialHsv = FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) }
    var hue by rememberSaveable(initial) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by rememberSaveable(initial) { mutableFloatStateOf(initialHsv[1]) }
    var value by rememberSaveable(initial) { mutableFloatStateOf(initialHsv[2]) }
    var hex by rememberSaveable(initial) { mutableStateOf(labelHex(initial)) }
    val hexColor = hex.takeIf { it.length == 6 }?.toIntOrNull(16)?.or(0xFF000000.toInt())
    val color = Color.hsv(hue, saturation, value)

    AlertDialog(
        onDismissRequest = back,
        title = { Text("自定标签颜色") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SaturationValuePicker(hue, saturation, value) { nextSaturation, nextValue ->
                    saturation = nextSaturation
                    value = nextValue
                    hex = labelHex(Color.hsv(hue, nextSaturation, nextValue).toArgb())
                }
                Slider(
                    value = hue,
                    onValueChange = { hue = it; hex = labelHex(Color.hsv(it, saturation, value).toArgb()) },
                    valueRange = 0f..359.99f,
                    colors = SliderDefaults.colors(thumbColor = Color.hsv(hue, 1f, 1f)),
                    track = {
                        Box(Modifier.fillMaxWidth().height(10.dp).background(hueSpectrum, CircleShape))
                    },
                    modifier = Modifier.semantics { contentDescription = "色相" }
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val shape = RoundedCornerShape(12.dp)
                    Box(Modifier.size(48.dp).background(color, shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { input ->
                            val clean = input.trim().removePrefix("#").uppercase(Locale.ROOT)
                            if (clean.length <= 6 && clean.all { it in "0123456789ABCDEF" }) {
                                hex = clean
                                if (clean.length == 6) {
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(clean.toInt(16) or 0xFF000000.toInt(), hsv)
                                    if (hsv[1] > 0) hue = hsv[0]
                                    saturation = hsv[1]
                                    value = hsv[2]
                                }
                            }
                        },
                        label = { Text("十六进制颜色") },
                        prefix = { Text("#") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { hexColor?.let(onSelect) }, enabled = hexColor != null) { Text("使用颜色") }
        },
        dismissButton = { TextButton(onClick = back) { Text("返回") } }
    )
}

@Composable
private fun SaturationValuePicker(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val fullHue = Color.hsv(hue, 1f, 1f)
    Box(
        Modifier.fillMaxWidth().height(136.dp).clip(shape)
            .background(Brush.horizontalGradient(listOf(Color.White, fullHue)))
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            .pointerInput(hue) {
                fun select(position: Offset) {
                    onChange(
                        (position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                        (1f - position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    )
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    select(down.position)
                    down.consume()
                    drag(down.id) { change ->
                        select(change.position)
                        change.consume()
                    }
                }
            }
            .semantics { contentDescription = "饱和度和亮度" }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = 8.dp.toPx()
            val center = Offset(size.width * saturation, size.height * (1f - value))
            drawCircle(Color.Black.copy(alpha = 0.68f), radius + 1.dp.toPx(), center, style = Stroke(2.dp.toPx()))
            drawCircle(Color.White, radius, center, style = Stroke(2.dp.toPx()))
        }
    }
}
