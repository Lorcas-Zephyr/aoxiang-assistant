// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 玻璃的样式。标准最通透；厚实更不透明，适合有较多文字的菜单和对话框；毛玻璃只有模糊，没有明显折射。 */
public enum class MochiGlassStyle {
    /** 标准玻璃，边缘有明显折射，用于栏和栏里的按钮。 */
    Regular,

    /** 厚实玻璃，透出的背景更少，文字更清楚，用于菜单和对话框。 */
    Thick,

    /** 毛玻璃，只有模糊，边缘没有明显折射。 */
    Frosted,
}

/**
 * 玻璃材质的设置，用于栏、菜单和面板。通常用 [mochiGlassMaterials] 一次设置整套，再传给 `MochiTheme`。
 *
 * Android 13 及以上有完整效果。Android 10 到 12 默认显示毛玻璃，可以用 [MochiGraphics.legacyFullLiquidGlass]
 * 开启折射。更早的版本显示 [fallback] 的纯色。绘制方法移植自 liquid.refract.im，许可见 THIRD_PARTY_NOTICES。
 *
 * @property style 标准、厚实或毛玻璃。
 * @property tint 叠加的颜色，用透明度控制深浅。传 `null` 时不染色。
 * @property adaptive 是否根据背后内容的明暗切换玻璃和文字的深浅。
 * @property spacing 几块玻璃相距多近时开始融合。
 * @property fallback 无法显示玻璃时使用的纯色。传 `null` 时自动选择。
 */
@Immutable
public data class MochiGlass(
    val style: MochiGlassStyle = MochiGlassStyle.Regular,
    val tint: Color? = null,
    val adaptive: Boolean = true,
    val spacing: Dp = 8.dp,
    val fallback: Color? = null,
) {
    /** 返回无法显示玻璃时使用的纯色。 */
    public fun fallbackColor(dark: Boolean): Color = fallback ?: when {
        style == MochiGlassStyle.Thick -> if (dark) Color(0xF02C2C2E) else Color(0xF2F5F5F7)
        style == MochiGlassStyle.Frosted -> if (dark) Color(0xCC252528) else Color(0xD6FCFCFE)
        dark -> Color(0xE62C2C2E)
        else -> Color(0xEBF5F5F7)
    }
}

/**
 * 内置档位：两种样式，加上系统蓝染色。深色玻璃不用染色，跟着主题的深色走。
 */
public object MochiGlassDefaults {
    /** 标准玻璃（栏、菜单、面板、弹窗、栏里的控件） */
    public val Regular: MochiGlass = MochiGlass()

    /** 厚实玻璃（选择列表、警告框） */
    public val Thick: MochiGlass = MochiGlass(style = MochiGlassStyle.Thick)

    /** 系统蓝染色的标准玻璃（强调按钮） */
    public val TintedBlue: MochiGlass = MochiGlass(tint = Color(0xFF0A84FF))
}

/**
 * 创建整套玻璃材质，传给 `MochiTheme` 的 `materials` 后，栏、菜单、对话框和面板都会使用玻璃。
 *
 * ```kotlin
 * MochiTheme(materials = mochiGlassMaterials()) { App() }
 * ```
 *
 * @param glass 栏、按钮和面板使用的玻璃。
 * @param menu 菜单和对话框使用的玻璃，默认更厚实，方便阅读。
 * @param scrollEdge 内容滚到顶栏后面时的效果。
 */
public fun mochiGlassMaterials(
    glass: MochiGlass = MochiGlassDefaults.Regular,
    menu: MochiGlass = if (glass.style == MochiGlassStyle.Frosted) glass else MochiGlassDefaults.Thick,
    scrollEdge: MochiScrollEdge? = MochiScrollEdge.Default,
): MochiMaterials = MochiMaterials(
    bar = glass,
    scrollEdge = scrollEdge,
    control = glass,
    menu = menu,
    alert = menu,
    sheet = glass,
)
