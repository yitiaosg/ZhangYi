package cn.zhangyi.ui.liquid

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance

/** The upstream catalog follows the system theme; ZhangYi follows its own light/dark setting instead. */
@Composable
internal fun isLightLiquidTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f
