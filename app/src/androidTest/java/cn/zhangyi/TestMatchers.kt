package cn.zhangyi

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText

/** A vertically scrolling list; horizontal pagers also expose scroll actions. */
fun hasVerticalScroll(): SemanticsMatcher =
    hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

/** A dock tab; page titles such as 订阅 and 设置 share its text. */
fun tab(label: String): SemanticsMatcher =
    hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
