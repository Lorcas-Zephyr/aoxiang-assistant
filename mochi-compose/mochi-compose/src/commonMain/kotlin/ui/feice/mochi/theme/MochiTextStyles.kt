// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 应用统一使用的文字样式，通过 `MochiTheme.textStyles` 读取。
 *
 * 普通页面通常只需要这几种：[largeTitle] 用于页面大标题，[navTitle] 用于顶栏标题，[body] 用于正文和列表，
 * [subhead] 用于副标题，[footnote] 用于说明。其余从 `display` 到 `label` 的各级与 Material 3 一致。
 *
 * @property displayLarge 最大的展示文字。
 * @property displayMedium 中号展示文字。
 * @property displaySmall 小号展示文字。
 * @property headlineLarge 大号标题。
 * @property headlineMedium 中号标题。
 * @property headlineSmall 小号标题。
 * @property titleLarge 大号小标题。
 * @property titleMedium 中号小标题。
 * @property titleSmall 小号小标题。
 * @property bodyLarge 大号正文。
 * @property bodyMedium 中号正文。
 * @property bodySmall 小号正文。
 * @property labelLarge 大号标签文字。
 * @property labelMedium 中号标签文字。
 * @property labelSmall 小号标签文字。
 * @property largeTitle 页面大标题。
 * @property navTitle 顶栏标题。
 * @property body 正文和列表文字。
 * @property subhead 副标题。
 * @property footnote 分组说明等较小的文字。
 */
@Immutable
public data class MochiTextStyles(
    val displayLarge: TextStyle,
    val displayMedium: TextStyle,
    val displaySmall: TextStyle,
    val headlineLarge: TextStyle,
    val headlineMedium: TextStyle,
    val headlineSmall: TextStyle,
    val titleLarge: TextStyle,
    val titleMedium: TextStyle,
    val titleSmall: TextStyle,
    val bodyLarge: TextStyle,
    val bodyMedium: TextStyle,
    val bodySmall: TextStyle,
    val labelLarge: TextStyle,
    val labelMedium: TextStyle,
    val labelSmall: TextStyle,
    /** 大标题（iOS large title：34 Bold） */
    val largeTitle: TextStyle = DefaultLargeTitle,
    /** 导航栏 / 面板顶栏的小标题（iOS：17 Semibold） */
    val navTitle: TextStyle = DefaultNavTitle,
    /** 列表行的标题和值（iOS body：17） */
    val body: TextStyle = DefaultBody,
    /** 列表行的副标题（iOS subheadline：15） */
    val subhead: TextStyle = DefaultSubhead,
    /** 列表页脚、说明文字（iOS footnote：13） */
    val footnote: TextStyle = DefaultFootnote,
)

private val CenterLineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

// 行高多出来的部分上下平分（默认按字体上下伸比例分，中文字形会偏下一点），
// 这样文字和旁边的图标、开关、对勾的中心在同一条线上。
// 静态列表 / 正文字阶默认用 TextMotion.Static，保留 Skia 整像素字形图集缓存，长列表滚动不反复重建字形纹理；
// 大标题与 display 级动效文字保留 TextMotion.Animated，缩放 / 位移时不抖动
private fun scale(size: Int, line: Int, weight: FontWeight, tracking: TextUnit, motion: TextMotion = TextMotion.Static) = TextStyle(
    textMotion = motion,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking,
    lineHeightStyle = CenterLineHeightStyle,
)

private val DefaultLargeTitle = scale(34, 41, FontWeight.Bold, 0.sp, TextMotion.Animated)
private val DefaultNavTitle = scale(17, 22, FontWeight.SemiBold, 0.sp)
private val DefaultBody = scale(17, 22, FontWeight.Normal, 0.sp)
private val DefaultSubhead = scale(15, 20, FontWeight.Normal, 0.sp)
private val DefaultFootnote = scale(13, 18, FontWeight.Normal, 0.sp)

private val DefaultTextStyles = MochiTextStyles(
    displayLarge = scale(57, 64, FontWeight.Normal, (-0.25).sp, TextMotion.Animated),
    displayMedium = scale(45, 52, FontWeight.Normal, 0.sp, TextMotion.Animated),
    displaySmall = scale(36, 44, FontWeight.Normal, 0.sp, TextMotion.Animated),
    headlineLarge = scale(32, 40, FontWeight.Normal, 0.sp),
    headlineMedium = scale(28, 36, FontWeight.Normal, 0.sp),
    headlineSmall = scale(24, 32, FontWeight.Normal, 0.sp),
    titleLarge = scale(22, 28, FontWeight.Normal, 0.sp),
    titleMedium = scale(16, 24, FontWeight.Medium, 0.15.sp),
    titleSmall = scale(14, 20, FontWeight.Medium, 0.1.sp),
    bodyLarge = scale(16, 24, FontWeight.Normal, 0.5.sp),
    bodyMedium = scale(14, 20, FontWeight.Normal, 0.25.sp),
    bodySmall = scale(12, 16, FontWeight.Normal, 0.4.sp),
    labelLarge = scale(14, 20, FontWeight.Medium, 0.1.sp),
    labelMedium = scale(12, 16, FontWeight.Medium, 0.5.sp),
    labelSmall = scale(11, 16, FontWeight.Medium, 0.5.sp),
)

private val DefaultSerifDisplayTextStyles by lazy(LazyThreadSafetyMode.PUBLICATION) {
    DefaultTextStyles.buildSerifDisplay()
}

private fun MochiTextStyles.buildSerifDisplay(): MochiTextStyles {
    fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif)
    return copy(
        displayLarge = displayLarge.serif(),
        displayMedium = displayMedium.serif(),
        displaySmall = displaySmall.serif(),
        headlineLarge = headlineLarge.serif(),
        headlineMedium = headlineMedium.serif(),
        headlineSmall = headlineSmall.serif(),
        largeTitle = largeTitle.serif(),
        navTitle = navTitle.serif(),
    )
}

/** 把标题换成系统衬线字体，正文、列表和按钮不变。中文使用系统提供的宋体。 */
public fun MochiTextStyles.withSerifDisplay(): MochiTextStyles =
    if (this === DefaultTextStyles) DefaultSerifDisplayTextStyles else buildSerifDisplay()

/** 返回默认的文字样式。需要修改字体时，在它的基础上用 `copy()`。 */
public fun defaultTextStyles(): MochiTextStyles = DefaultTextStyles

/** 返回加粗一级的样式，字号不变，用于小标题和选中项。 */
public fun TextStyle.emphasized(): TextStyle {
    val w = fontWeight ?: FontWeight.Normal
    return copy(fontWeight = if (w.weight >= FontWeight.Medium.weight) FontWeight.SemiBold else FontWeight.Medium)
}

/** 返回粗体版本，用于页面大标题。 */
public fun TextStyle.prominent(): TextStyle = if (fontWeight == FontWeight.Bold) this else copy(fontWeight = FontWeight.Bold)
