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

/**
 * 图片查看器配色。
 *
 * @property frostedScrimColor 启用背景毛玻璃时的遮罩色
 * @property fallbackScrimColor 无模糊时的遮罩色
 * @property chromeContainerColor 顶部关闭按钮底色
 * @property chromeContentColor 顶栏按钮与底栏图注文字色
 */
@Immutable
public data class MochiLightboxColors(
    /** 背景有模糊效果时遮罩的颜色。 */
    public val frostedScrimColor: Color,
    /** 设备不支持模糊时遮罩的颜色。 */
    public val fallbackScrimColor: Color,
    /** 关闭按钮等控件的底色。 */
    public val chromeContainerColor: Color,
    /** 关闭按钮等控件的图标和文字颜色。 */
    public val chromeContentColor: Color,
)

/** 拖拽归位模糊图片查看器默认参数。 */
public object MochiLightboxDefaults {
    /** 全屏背景毛玻璃高斯半径。 */
    public val BlurRadius: Dp = 24.dp

    /** 拖拽松手触发归位关闭的纵向位移阈值。 */
    public val DismissDragThreshold: Dp = 104.dp

    /** 轻甩松手触发关闭的纵向速度阈值。 */
    public val DismissVelocityThreshold: Dp = 880.dp

    /** 双击放大的目标倍率。 */
    public const val DoubleTapZoom: Float = 2.2f

    /** 创建图片查看器的配色，默认使用深色背景突出图片。 */
    @Composable
    public fun colors(
        frostedScrimColor: Color = Color(0xFF0E1015).copy(
            alpha = if (MochiTheme.colorScheme.isDark) 0.72f else 0.56f,
        ),
        fallbackScrimColor: Color = Color(0xFF0E1015).copy(alpha = 0.92f),
        chromeContainerColor: Color = Color.White.copy(alpha = 0.16f),
        chromeContentColor: Color = Color.White,
    ): MochiLightboxColors = remember(frostedScrimColor, fallbackScrimColor, chromeContainerColor, chromeContentColor) {
        MochiLightboxColors(frostedScrimColor, fallbackScrimColor, chromeContainerColor, chromeContentColor)
    }
}
