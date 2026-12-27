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
 * [MochiEditMenu] 里的一个操作，例如复制或删除。
 *
 * @property label 操作名称，只显示一行，尽量简短。
 * @property icon 名称前的图标，参数是应使用的颜色。
 * @property destructive 是否使用警示色，用于删除等操作。
 * @property enabled 是否可以点击。
 * @property onClick 点击时执行的操作，随后菜单自动关闭。
 */
@Immutable
public class MochiEditMenuItem(
    /** 操作名称，保持在两三个字以内。 */
    public val label: String,
    /** 图标。参数是当前文字颜色，把它用作图标颜色。 */
    public val icon: (@Composable (tint: Color) -> Unit)? = null,
    /** 是否使用警示色，用于删除等操作。 */
    public val destructive: Boolean = false,
    /** 是否可以点击。 */
    public val enabled: Boolean = true,
    /** 选中时执行的操作。 */
    public val onClick: () -> Unit,
)

/**
 * [MochiEditMenu] 的颜色。菜单使用玻璃外观时，底色和文字颜色会按背景自动调整。
 *
 * @property container 菜单底色。
 * @property content 文字和图标的颜色。
 * @property destructive 危险操作的文字颜色。
 * @property highlight 手指所在项的底色。
 * @property divider 操作之间分隔线的颜色。
 * @property shadow 菜单阴影的颜色。
 * @property border 菜单描边的颜色，默认不显示。
 */
@Immutable
public data class MochiEditMenuColors(
    /** 纯色模式下的胶囊实色底色 */
    val container: Color,
    /** 普通操作项的文字与图标颜色 */
    val content: Color,
    /** 破坏性操作项的文字与图标颜色 */
    val destructive: Color,
    /** 按住或滑过操作项时的内缩同心胶囊高亮底色 */
    val highlight: Color,
    /** 相邻操作项之间的内缩细竖向分隔线颜色 */
    val divider: Color,
    /** 纯色胶囊的双层柔和阴影色 */
    val shadow: Color,
    /** 纯色胶囊边缘镜面光泽细描边基准色 */
    val border: Color = Color.Transparent,
)

/** 横向编辑菜单（[MochiEditMenu]）的默认尺寸与配色令牌 */
public object MochiEditMenuDefaults {
    /** 胶囊最小高度（满足舒适触摸热区，大字号下随文字行高自然增高） */
    public val MinHeight: Dp = 46.dp

    /** 单个操作项的水平内边距 */
    public val ItemHorizontalPadding: Dp = 16.dp

    /** 单个操作项的垂直内边距 */
    public val ItemVerticalPadding: Dp = 11.dp

    /** 操作项前置图标的推荐尺寸 */
    public val IconSize: Dp = 17.dp

    /** 操作项图标与文字之间的间距 */
    public val IconSpacing: Dp = 7.dp

    /** 多页分页时左 / 右翻页箭头按钮的宽度 */
    public val ChevronWidth: Dp = 40.dp

    /** 按住或滑选时内缩同心高亮胶囊与外层胶囊边缘的间距 */
    public val HighlightInset: Dp = 4.dp

    /** 相邻操作项之间细竖向分隔线的上下内缩留白 */
    public val DividerVerticalInset: Dp = 11.dp

    /** 胶囊边缘与锚点矩形之间的垂直间距 */
    public val AnchorGap: Dp = 10.dp

    /** 胶囊距窗口安全区域（含状态栏、导航栏与软键盘）的最小边距 */
    public val ScreenMargin: Dp = 12.dp

    /** 可选指向锚点气泡小尖角的高度 */
    public val ArrowHeight: Dp = 6.5.dp

    /** 可选指向锚点气泡小尖角的底边半宽（底边总宽 13dp） */
    public val ArrowHalfWidth: Dp = 6.5.dp

    /** 气泡小尖角与胶囊边缘衔接处的平滑圆角肩部半径 */
    internal val ArrowShoulderFillet: Dp = 3.dp

    /** 长按元素（[mochiEditMenu] / [MochiEditMenuBox]）呼出菜单时的按压缩放比例 */
    public const val AnchorPressScale: Float = 0.97f

    /** 创建编辑菜单的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.surfaceContainerHigh
        } else {
            MochiTheme.colorScheme.surfaceContainerLowest
        },
        content: Color = MochiTheme.colorScheme.onSurface,
        destructive: Color = MochiTheme.colorScheme.error,
        highlight: Color = MochiTheme.colorScheme.onSurface.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.14f else 0.08f),
        divider: Color = MochiTheme.colorScheme.outlineVariant.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.42f else 0.56f),
        shadow: Color = MochiTheme.colorScheme.shadow,
        border: Color = Color.Transparent,
    ): MochiEditMenuColors = remember(container, content, destructive, highlight, divider, shadow, border) {
        MochiEditMenuColors(
            container = container,
            content = content,
            destructive = destructive,
            highlight = highlight,
            divider = divider,
            shadow = shadow,
            border = border,
        )
    }
}
