// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 日志区域的底色和文字颜色。 */
@Immutable
public data class MochiLogViewColors(val container: Color, val content: Color)

/** [MochiLogView] 的默认样式。 */
public object MochiLogViewDefaults {
    /** 在纵向滚动页面中也能独立滚动的最大高度。 */
    public val MaxHeight: Dp = 320.dp

    /** 文字与可滚动区域边界的距离。 */
    public val ContentPadding: PaddingValues = PaddingValues(16.dp)

    /** 日志的默认文字样式，使用小号等宽字体。 */
    @Composable
    public fun textStyle(): TextStyle {
        val style = MochiTheme.textStyles.bodySmall
        return remember(style) { style.copy(fontFamily = FontFamily.Monospace) }
    }

    /** 创建日志的配色，默认使用卡片底色和正文颜色。 */
    @Composable
    public fun colors(
        container: Color = MochiDefaults.groupedContainer(),
        content: Color = MochiTheme.colorScheme.onSurface,
    ): MochiLogViewColors = remember(container, content) { MochiLogViewColors(container, content) }
}
