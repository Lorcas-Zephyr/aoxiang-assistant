// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * 按钮的外观，按重要程度选择。一页里最重要的操作用 [Filled]，次要操作用 [Tonal]，最不重要的用 [Text]。
 *
 * [ProminentGlass] 和 [Glass] 是玻璃材质，适合放在图片等丰富背景上。当前主题没有启用控件玻璃时，它们分别显示为 [Filled] 和 [Tonal]。其余样式始终是纯色。
 */
public enum class MochiButtonStyle {
    Filled,
    Tonal,
    Outlined,
    Text,
    Glass,
    ProminentGlass,
    ;

    /** 是否为玻璃样式。 */
    public val isGlass: Boolean get() = this == Glass || this == ProminentGlass

    /** 玻璃样式没有玻璃可画时退回的纯色样式；纯色样式就是自己 */
    public val solid: MochiButtonStyle get() = when (this) {
        ProminentGlass -> Filled
        Glass -> Tonal
        else -> this
    }
}

/**
 * 按钮的颜色。通常用 [MochiButtonDefaults.colors] 创建，只改需要的几项。
 *
 * @property container 底色。
 * @property content 文字和图标的颜色。
 * @property outline 描边的颜色。
 * @property pressedContainer 按下时叠在底色上的颜色。
 * @property glow 按下时高光的颜色，透明度决定最大亮度。
 * @property disabledContainer 禁用时的底色。
 * @property disabledContent 禁用时文字和图标的颜色。
 */
@Immutable
public data class MochiButtonColors(
    val container: Color,
    val content: Color,
    val outline: Color,
    val pressedContainer: Color,
    val glow: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
)

/**
 * 按钮被按住时的反应。
 *
 * @property pressScale 按下时放大到多少倍。`1f` 不放大。
 * @property follow 手指移动时，按钮最多跟着偏移多远。
 * @property cancelSlop 手指拖出按钮多远后，松手不再算点击。
 * @property maxGrow 按下时每边最多变大多少，避免很宽的按钮放大过多。
 * @property fuseGroup 在 [MochiButtonGroup] 里，值相同的按钮按下时才会连在一起。`null` 时，底色和文字颜色都相同的按钮相连。
 * @property yieldToScroll 按钮在可滚动内容里时，手指滑动是否优先滚动页面。
 */
@Immutable
public data class MochiButtonBehavior(
    val pressScale: Float = 1.08f,
    val follow: Dp = 4.dp,
    val cancelSlop: Dp = 48.dp,
    /** 按下放大时每边最多长出多少（宽按钮按比例放大会大得很明显、撑出卡片）；Unspecified = 不限 */
    val maxGrow: Dp = 6.dp,
    /**
     * 按钮组里和谁融在一起：同一个 fuseGroup 的按钮之间才连融球颈。null = 自动按「底色 + 文字颜色」判断，
     * 一样的才算同一种（「取消」和「删除」、色调和填充这种意思相反 / 样式不同的按钮不融）
     */
    val fuseGroup: Any? = null,
    /**
     * 设为 true 时，手指移过触摸阈值就取消点击。默认 false 时，父级未接管拖动就允许拖出再拖回。
     * 两种情况下父级都可以接管滚动，接管后按钮立即释放形变。
     */
    val yieldToScroll: Boolean = false,
)

/**
 * [MochiButtonGroup] 里，按下的按钮与旁边按钮相连的效果。
 *
 * @property fuseRadius 相连部分的圆滑程度。`0.dp` 表示不相连。
 * @property reach 两个按钮的间距小于这个值时才会相连。
 * @property attraction 旁边的按钮朝按下的按钮最多移动多远。
 * @property fuseAcrossKinds 不同样式的按钮之间是否也相连。
 */
@Immutable
public data class MochiButtonGroupBehavior(
    val fuseRadius: Dp = 20.dp,
    val reach: Dp = 20.dp,
    val attraction: Dp = 3.dp,
    /** true = 不管是不是同一种按钮都融在一起（旧行为）；默认只有同一种才融，不同种的邻居只往按下的那个靠一点 */
    val fuseAcrossKinds: Boolean = false,
)

/** 文字按钮、图标按钮和按钮组共用的尺寸、配色与交互参数。 */
public object MochiButtonDefaults {
    /** 文字按钮的内边距（默认水平 24dp，受限窄容器内对称让步至最低 12dp） */
    public val ContentPadding: PaddingValues = PaddingValues(
        horizontal = ButtonHorizontalPadding,
        vertical = ButtonVerticalPadding,
    )

    /** 文字按钮的默认高度。 */
    public val Height: Dp = 48.dp

    /** 顶栏按钮的高度，也是图标按钮的直径。 */
    public val BarItemSize: Dp = 44.dp

    /** 顶栏按钮到屏幕左右边缘的距离。 */
    public val BarHorizontalPadding: Dp = 16.dp

    /** 顶栏文字按钮的内边距 */
    public val BarContentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)

    /** 顶栏按钮的默认配色。返回、文字和图标按钮共用，摆在一起颜色一致。 */
    @Composable
    public fun barColors(): MochiButtonColors {
        val cs = MochiTheme.colorScheme
        return remember(cs) {
            // 和分组样式的卡片同色（浅色下是白的）：浮在灰底上看得清，像 iOS 26 顶栏的圆按钮
            // 毛玻璃、渐变模糊、半透明渐隐顶栏上也是不透明的实色，不透出身后的内容
            val container = if (cs.isDark) cs.surfaceContainerHigh else cs.surfaceContainerLowest
            MochiButtonColors(
                container = container,
                content = cs.onSurface,
                outline = Color.Transparent,
                pressedContainer = Color.Transparent,
                glow = Color.White.copy(alpha = if (cs.isDark) 0.16f else 0.3f),
                // 禁用时底色不变、只把图标文字变淡（iOS 栏按钮的做法）：和同一排可用的按钮、搜索框还是同一种底
                disabledContainer = container,
                disabledContent = cs.onSurface.copy(alpha = 0.38f),
            )
        }
    }

    /** 紧凑辅助纯图标按钮尺寸（36dp，外部点击热区仍自动外扩至至少 44dp） */
    public val IconSizeSmall: Dp = 36.dp

    /** 常规纯图标按钮默认尺寸（48dp） */
    public val IconSize: Dp = 48.dp

    /** 悬浮主操作圆形按钮（[MochiFloatingActionButton]）默认尺寸（56dp） */
    public val FloatingActionSize: Dp = 56.dp

    /** 页面单一主操作大圆纯图标按钮尺寸（64dp） */
    public val IconSizeLarge: Dp = 64.dp

    /** 全屏媒体、录音或快门舞台主操作超大圆按钮尺寸（72dp） */
    public val IconSizeHero: Dp = 72.dp

    /** 小号图标按钮里图标的大小，与 [IconSizeSmall] 搭配。 */
    public val IconGlyphSmall: Dp = 18.dp

    /** 普通图标按钮里图标的大小，与 [IconSize] 搭配。 */
    public val IconGlyphMedium: Dp = 22.dp

    /** 悬浮按钮里图标的大小，与 [FloatingActionSize] 搭配。 */
    public val IconGlyphFloating: Dp = 24.dp

    /** 大号图标按钮里图标的大小，与 [IconSizeLarge] 搭配。 */
    public val IconGlyphLarge: Dp = 28.dp

    /** 最大的图标按钮里图标的大小，与 [IconSizeHero] 搭配。 */
    public val IconGlyphHero: Dp = 32.dp

    /** 返回某种按钮样式的默认配色。 */
    @Composable
    public fun colors(style: MochiButtonStyle = MochiButtonStyle.Filled): MochiButtonColors {
        val cs = MochiTheme.colorScheme
        val glowA = if (cs.isDark) 0.16f else 0.3f
        // 玻璃面板里的色调按钮底色半透明，透出面板的玻璃（实色块压在玻璃上很突兀）
        val sheetGlass = ui.feice.mochi.theme.LocalMochiSheetGlass.current
        return remember(style, cs, sheetGlass) {
            when (style) {
                MochiButtonStyle.Filled, MochiButtonStyle.ProminentGlass -> MochiButtonColors(
                    container = cs.primary,
                    content = cs.onPrimary,
                    outline = Color.Transparent,
                    pressedContainer = Color.Transparent,
                    glow = Color.White.copy(alpha = if (cs.isDark) 0.22f else 0.24f),
                    disabledContainer = cs.onSurface.copy(alpha = 0.12f),
                    disabledContent = cs.onSurface.copy(alpha = 0.38f),
                )

                MochiButtonStyle.Tonal, MochiButtonStyle.Glass -> MochiButtonColors(
                    container = if (sheetGlass) cs.secondaryContainer.copy(alpha = SheetGlassContainerAlpha) else cs.secondaryContainer,
                    content = cs.onSecondaryContainer,
                    outline = Color.Transparent,
                    pressedContainer = Color.Transparent,
                    glow = Color.White.copy(alpha = glowA),
                    disabledContainer = cs.onSurface.copy(alpha = 0.12f),
                    disabledContent = cs.onSurface.copy(alpha = 0.38f),
                )

                MochiButtonStyle.Outlined -> MochiButtonColors(
                    container = Color.Transparent,
                    content = cs.primary,
                    outline = cs.outlineVariant,
                    pressedContainer = cs.primary.copy(alpha = 0.10f),
                    glow = cs.primary.copy(alpha = 0.18f),
                    disabledContainer = Color.Transparent,
                    disabledContent = cs.onSurface.copy(alpha = 0.38f),
                )

                MochiButtonStyle.Text -> MochiButtonColors(
                    container = Color.Transparent,
                    content = cs.primary,
                    outline = Color.Transparent,
                    pressedContainer = cs.primary.copy(alpha = 0.10f),
                    glow = cs.primary.copy(alpha = 0.18f),
                    disabledContainer = Color.Transparent,
                    disabledContent = cs.onSurface.copy(alpha = 0.38f),
                )
            }
        }
    }

    /**
     * 返回危险按钮的配色，用于删除、退出登录等难以撤销的操作。把它传给 [MochiButton] 或 [MochiIconButton] 的 `colors`。
     * 对话框和菜单里的危险操作不用它，分别设置 [MochiDialogActionRole.Destructive] 和 [MochiItem.destructive]。
     *
     * 页面上最主要的危险操作用 [MochiButtonStyle.Filled]，红色底最醒目。只是其中一个选项时用其他样式，底色不变，只有文字是红色。
     *
     * ```kotlin
     * MochiButton(onClick = { delete() }, colors = MochiButtonDefaults.destructiveColors()) {
     *     Text("删除照片")
     * }
     * ```
     *
     * @param style 与按钮的 `style` 传同一个值。
     */
    @Composable
    public fun destructiveColors(style: MochiButtonStyle = MochiButtonStyle.Filled): MochiButtonColors {
        val cs = MochiTheme.colorScheme
        val base = colors(style)
        return remember(style, cs, base) {
            when (style) {
                MochiButtonStyle.Filled, MochiButtonStyle.ProminentGlass -> base.copy(container = cs.error, content = cs.onError)

                // 底色与普通按钮相同，只把文字换成红色，不和主操作抢眼
                MochiButtonStyle.Tonal, MochiButtonStyle.Glass -> base.copy(content = cs.error)

                MochiButtonStyle.Outlined, MochiButtonStyle.Text -> base.copy(
                    content = cs.error,
                    pressedContainer = cs.error.copy(alpha = 0.10f),
                    glow = cs.error.copy(alpha = 0.18f),
                )
            }
        }
    }

    /** 创建普通按钮的按压设置。每一项的含义见 [MochiButtonBehavior]。 */
    public fun behavior(
        pressScale: Float = 1.08f,
        follow: Dp = 4.dp,
        cancelSlop: Dp = 48.dp,
        maxGrow: Dp = 6.dp,
        fuseGroup: Any? = null,
        yieldToScroll: Boolean = false,
    ): MochiButtonBehavior = MochiButtonBehavior(pressScale, follow, cancelSlop, maxGrow, fuseGroup, yieldToScroll)

    /** 创建大号主按钮的按压设置，允许的放大和偏移比普通按钮更大。每一项的含义见 [MochiButtonBehavior]。 */
    public fun heroBehavior(
        pressScale: Float = 1.08f,
        follow: Dp = 5.dp,
        cancelSlop: Dp = 56.dp,
        maxGrow: Dp = 8.dp,
        fuseGroup: Any? = null,
        yieldToScroll: Boolean = false,
    ): MochiButtonBehavior = MochiButtonBehavior(pressScale, follow, cancelSlop, maxGrow, fuseGroup, yieldToScroll)

    /**
     * 创建 [MochiButtonGroup] 的设置。
     *
     * @param fuseRadius 两个按钮连接处的圆滑程度。
     * @param reach 多远以内的按钮会相连。
     * @param attraction 相邻按钮最多被拉近多少。
     * @param fuseAcrossKinds 不同分组的按钮是否也可以相连。
     */
    public fun groupBehavior(
        fuseRadius: Dp = 20.dp,
        reach: Dp = 20.dp,
        attraction: Dp = 3.dp,
        fuseAcrossKinds: Boolean = false,
    ): MochiButtonGroupBehavior = MochiButtonGroupBehavior(fuseRadius, reach, attraction, fuseAcrossKinds)
}

/** 玻璃面板里色调按钮、卡片底色的不透明度 */
internal const val SheetGlassContainerAlpha: Float = 0.5f

/** 文字按钮默认水平内边距、窄容器对称让步下限与垂直内边距 */
internal val ButtonHorizontalPadding: Dp = 24.dp
internal val ButtonMinHorizontalPadding: Dp = 12.dp
internal val ButtonVerticalPadding: Dp = 12.dp

/** 按钮内单行文字默认最小字号缩放比例 */
internal const val ButtonTextMinFontScale: Float = 0.80f
