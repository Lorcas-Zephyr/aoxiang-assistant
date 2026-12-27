// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/** 工具提示的实色背景和文字颜色。 */
@Immutable
public data class MochiTooltipColors(
    /** 提示背景。 */
    val container: Color,
    /** 提示文字。 */
    val content: Color,
)

/** [MochiTooltip] 的尺寸与配色。 */
public object MochiTooltipDefaults {
    /** 含内边距的提示最大宽度。 */
    public val MaxWidth: Dp = 280.dp

    /** 锚点与提示之间的距离。 */
    public val Gap: Dp = 6.dp

    /** 窗口边缘的预留空间。 */
    public val WindowMargin: Dp = 8.dp

    /** 文字左右两侧的留白。 */
    public val HorizontalPadding: Dp = 12.dp

    /** 文字上下两侧的留白。 */
    public val VerticalPadding: Dp = 8.dp

    /** 创建工具提示的配色，默认与页面形成较强对比。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.inverseSurface,
        content: Color = MochiTheme.colorScheme.inverseOnSurface,
    ): MochiTooltipColors = remember(container, content) { MochiTooltipColors(container, content) }
}
