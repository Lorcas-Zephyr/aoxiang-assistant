// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * [MochiCardStack] 的卡片表面、后层叠边、分组标题行及按压高光配色。
 *
 * @property containerColor 顶层卡片及展开态各卡片的实色表面底色。
 * @property contentColor 卡片内容的默认前景色。
 * @property backContainerColor 折叠态最深可见后层卡片的表面底色，中间后层在 [containerColor] 与该色之间按层深平滑插值。
 * @property headerTitleColor 展开态顶部分组标题文字颜色。
 * @property collapseContainerColor 展开态顶部右侧「收起」胶囊按钮的背景色。
 * @property collapseContentColor 展开态顶部右侧「收起」胶囊按钮的文字颜色。
 * @property glowColor 按压卡片时的指尖柔光颜色（alpha 表示峰值强度）。
 */
@Immutable
public class MochiCardStackColors(
    /** 卡片底色。 */
    public val containerColor: Color,
    /** 卡片内容的默认颜色。 */
    public val contentColor: Color,
    /** 收起时后面几张卡片的底色。 */
    public val backContainerColor: Color,
    /** 展开后标题的颜色。 */
    public val headerTitleColor: Color,
    /** 收起按钮的底色。 */
    public val collapseContainerColor: Color,
    /** 收起按钮的文字颜色。 */
    public val collapseContentColor: Color,
    /** 按下卡片时高光的颜色。 */
    public val glowColor: Color,
) {
    /** 复制一份配色，只替换传入的几项。 */
    public fun copy(
        containerColor: Color = this.containerColor,
        contentColor: Color = this.contentColor,
        backContainerColor: Color = this.backContainerColor,
        headerTitleColor: Color = this.headerTitleColor,
        collapseContainerColor: Color = this.collapseContainerColor,
        collapseContentColor: Color = this.collapseContentColor,
        glowColor: Color = this.glowColor,
    ): MochiCardStackColors = MochiCardStackColors(
        containerColor = containerColor,
        contentColor = contentColor,
        backContainerColor = backContainerColor,
        headerTitleColor = headerTitleColor,
        collapseContainerColor = collapseContainerColor,
        collapseContentColor = collapseContentColor,
        glowColor = glowColor,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiCardStackColors) return false
        return containerColor == other.containerColor &&
            contentColor == other.contentColor &&
            backContainerColor == other.backContainerColor &&
            headerTitleColor == other.headerTitleColor &&
            collapseContainerColor == other.collapseContainerColor &&
            collapseContentColor == other.collapseContentColor &&
            glowColor == other.glowColor
    }

    override fun hashCode(): Int {
        var result = containerColor.hashCode()
        result = 31 * result + contentColor.hashCode()
        result = 31 * result + backContainerColor.hashCode()
        result = 31 * result + headerTitleColor.hashCode()
        result = 31 * result + collapseContainerColor.hashCode()
        result = 31 * result + collapseContentColor.hashCode()
        result = 31 * result + glowColor.hashCode()
        return result
    }
}

/** [MochiCardStack] 的默认尺寸、滑动距离和配色。 */
public object MochiCardStackDefaults {
    /** 折叠态下顶卡后方最多露出的后层卡片数量（连同顶卡共 3 层可见，更深层隐藏于末层位置且不透明度为 0）。 */
    public const val MaxVisibleBackCards: Int = 2

    /** 收起时后面每一张比前一张缩小的比例。 */
    public const val ScaleStep: Float = 0.05f

    /** 折叠态每往后一层可见卡片的不透明度递减步长（默认 `0f`：可见后层保持不透明，仅通过 [MochiCardStackColors.backContainerColor] 表达层深，避免常驻离屏缓冲）。 */
    public const val BackAlphaStep: Float = 0f

    /** 收起时后面每张卡片露出的默认高度。 */
    public val PeekOffset: Dp = 9.dp

    /** 展开态下相邻两张卡片之间的垂直间距。 */
    public val CardSpacing: Dp = 10.dp

    /** 展开态下顶部分组标题行与首张卡片之间的垂直间距。 */
    public val HeaderSpacing: Dp = 10.dp

    /** 卡片的默认圆角半径。 */
    public val CornerRadius: Dp = 26.dp

    /** 展开态默认「收起」胶囊按钮的视觉高度（触摸热区自动保持不少于 `44.dp`）。 */
    public val CollapseButtonHeight: Dp = 32.dp

    /** 展开态默认「收起」胶囊按钮的内容内边距。 */
    public val CollapseButtonPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 4.dp)

    /** 横向拖动触发卡片或整组移除的位移占宽度比例阈值。 */
    public const val DismissThresholdFraction: Float = 0.36f

    /** 横向快甩触发移除的释放速度阈值（每秒距离）。 */
    public val DismissVelocityThreshold: Dp = 480.dp

    /** 按压卡片时的下沉缩放比例。 */
    public const val PressScale: Float = 0.97f

    /** 按压卡片时的跟手偏移上限。 */
    public val PressFollow: Dp = 3.dp

    /** 创建卡片堆叠的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        containerColor: Color = MochiDefaults.groupedContainer(),
        contentColor: Color = MochiTheme.colorScheme.onSurface,
        backContainerColor: Color = defaultBackContainerColor(containerColor, MochiTheme.colorScheme.isDark),
        headerTitleColor: Color = MochiTheme.colorScheme.onSurface,
        collapseContainerColor: Color = MochiDefaults.fill(),
        collapseContentColor: Color = MochiTheme.colorScheme.onSurface,
        glowColor: Color = Color.White.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.18f else 0.28f),
    ): MochiCardStackColors = remember(
        containerColor,
        contentColor,
        backContainerColor,
        headerTitleColor,
        collapseContainerColor,
        collapseContentColor,
        glowColor,
    ) {
        MochiCardStackColors(
            containerColor = containerColor,
            contentColor = contentColor,
            backContainerColor = backContainerColor,
            headerTitleColor = headerTitleColor,
            collapseContainerColor = collapseContainerColor,
            collapseContentColor = collapseContentColor,
            glowColor = glowColor,
        )
    }
}

private fun defaultBackContainerColor(container: Color, isDark: Boolean): Color {
    if (container.alpha <= 0.01f) return container
    val scrimAlpha = if (isDark) 0.34f else 0.08f
    return Color.Black.copy(alpha = scrimAlpha * container.alpha).compositeOver(container)
}
