package cn.zhangyi.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal fun Modifier.horizontalPageSwipe(onPage: (Int) -> Unit): Modifier = composed {
    val callback by rememberUpdatedState(onPage)
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    pointerInput(direction) {
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = {
                if (abs(dragged) >= 44.dp.toPx()) callback(if (dragged < 0f) direction else -direction)
            },
        ) { _, change -> dragged += change }
    }
}
