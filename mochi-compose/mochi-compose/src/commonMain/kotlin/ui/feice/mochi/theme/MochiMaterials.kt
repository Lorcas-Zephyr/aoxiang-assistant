// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // Deliberate theme token, alongside LocalMochiColorScheme.

package ui.feice.mochi.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 决定栏、菜单和面板使用纯色还是玻璃。默认全部为纯色，整套玻璃用 [mochiGlassMaterials] 创建。
 * 正文里的卡片始终为实色，正文按钮由 `MochiButtonStyle` 决定。
 *
 * 自己排布页面时，玻璃需要知道背后的内容，见 [ui.feice.mochi.effect.glass.MochiBackdrop]。页面骨架和 `MochiNavHost` 已经接好。
 *
 * @property bar 标签栏等浮动栏。
 * @property scrollEdge 内容滚到顶栏后面时的效果。传 `null` 时顶栏不模糊。
 * @property control 栏里的按钮和搜索框。传 `null` 时与 [bar] 相同。
 * @property menu 下拉菜单和弹出层。传 `null` 时与 [bar] 相同。
 * @property alert 对话框。传 `null` 时与 [menu] 相同。
 * @property sheet 底部面板。传 `null` 时与 [bar] 相同。
 */
@Immutable
public data class MochiMaterials(
    val bar: MochiGlass? = null,
    val scrollEdge: MochiScrollEdge? = MochiScrollEdge.Default,
    val control: MochiGlass? = null,
    val menu: MochiGlass? = null,
    val alert: MochiGlass? = null,
    val sheet: MochiGlass? = null,
) {
    /** 按上面的回退顺序取到的各处材质 */
    val controlGlass: MochiGlass? get() = control ?: bar
    val menuGlass: MochiGlass? get() = menu ?: bar
    val alertGlass: MochiGlass? get() = alert ?: menuGlass
    val sheetGlass: MochiGlass? get() = sheet ?: bar

    /** 任何一处是玻璃 */
    val anyGlass: Boolean get() = bar != null || control != null || menu != null || alert != null || sheet != null
}

internal val DefaultMaterials: MochiMaterials = MochiMaterials()

/** 当前主题的材质；默认全部纯色。外观模块（比如 mochi-ios）在根部提供。 */
public val LocalMochiMaterials: androidx.compose.runtime.ProvidableCompositionLocal<MochiMaterials> =
    staticCompositionLocalOf { DefaultMaterials }

/**
 * 只为一部分界面更换材质，其他主题设置不变。例如包含网页的页面不使用玻璃：
 * `MochiMaterialsScope(MochiMaterials()) { WebPage() }`
 *
 * @param materials 这部分界面使用的材质。
 * @param content 界面内容。
 */
@Composable
public fun MochiMaterialsScope(materials: MochiMaterials, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMochiMaterials provides materials, content = content)
}

/**
 * 内容滚到顶栏后面时，顶栏的显示方式：
 *
 * - [MochiTopBarStyle.GradientBlur]：模糊从上到下逐渐减弱，没有明显边界。
 * - [MochiTopBarStyle.Frosted]：整条均匀模糊，下方有一条细线。
 * - [MochiTopBarStyle.SolidFade]：使用页面底色，下边缘逐渐变透明。
 * - [MochiTopBarStyle.TranslucentFade]：使用半透明底色，从上到下逐渐变透明。
 *
 * 前两种需要 Android 12，更早的版本改用 [MochiTopBarStyle.SolidFade]。
 */
public enum class MochiTopBarStyle {
    GradientBlur,
    Frosted,
    SolidFade,
    TranslucentFade,
    ;

    /** 这种样式要不要模糊栏下面的内容 */
    public val blurs: Boolean get() = this == GradientBlur || this == Frosted
}

/**
 * 内容滚到顶栏后面时的效果设置。底栏只使用 [softnessBottom] 和 [insetBottom]，不会模糊。
 *
 * @property blur 模糊程度，只用于两种模糊样式。
 * @property fill 浅色时叠加的页面底色的不透明度。
 * @property fillDark 深色时叠加的页面底色的不透明度。
 * @property style 顶栏样式。
 * @property extent 渐隐样式向下延伸的长度。
 * @property softness 渐变模糊边缘的柔和程度。
 * @property inset 渐变模糊的边缘向顶栏内收多少。
 * @property softnessBottom 底栏边缘的柔和程度。
 * @property insetBottom 底栏的边缘向内收多少，负数为向外延伸。
 */
@Immutable
public data class MochiScrollEdge(
    val blur: Dp = 22.dp,
    val fill: Float = 0.68f,
    val fillDark: Float = 0.64f,
    val style: MochiTopBarStyle = MochiTopBarStyle.Frosted,
    val extent: Dp = 20.dp,
    val softness: Dp = 21.5.dp,
    val inset: Dp = 3.dp,
    val softnessBottom: Dp = 28.dp,
    val insetBottom: Dp = (-1).dp,
) {
    /** 按栏样式选择滚动边缘的模糊和填充参数。 */
    public companion object {
        /** 所有外观默认用的这一套 */
        public val Default: MochiScrollEdge = MochiScrollEdge()

        /**
         * 按样式取一套合适的参数：渐变模糊走多级各向同性高斯金字塔连续变半径模糊、底色更淡（浅色 55% / 深色 50%，
         * 柔和过渡带 28.dp，越往下越清楚），半透明渐隐的起点底色比毛玻璃实一点（没有模糊帮忙，从栏外侧边缘单段纯线性渐隐成透明）
         */
        public fun of(style: MochiTopBarStyle): MochiScrollEdge = when (style) {
            // 渐变模糊：多级各向同性高斯金字塔变半径模糊、顶部柔和度 28dp、50% 线在栏下沿往上 3dp；
            // 底部柔和度 28dp、往外 1dp、不模糊；页面底色填充调淡至浅色 55% / 深色 50%，消除顶栏上半段平顶浓雾
            MochiTopBarStyle.GradientBlur -> MochiScrollEdge(
                blur = 8.dp, fill = 0.86f, fillDark = 0.82f, style = style, extent = 24.dp,
                softness = 28.dp, inset = 1.dp, softnessBottom = 28.dp, insetBottom = (-1).dp,
            )

            MochiTopBarStyle.Frosted -> Default

            MochiTopBarStyle.SolidFade -> MochiScrollEdge(style = style, extent = 16.dp)

            MochiTopBarStyle.TranslucentFade -> MochiScrollEdge(fill = 0.86f, fillDark = 0.8f, style = style, extent = 20.dp)
        }
    }
}
