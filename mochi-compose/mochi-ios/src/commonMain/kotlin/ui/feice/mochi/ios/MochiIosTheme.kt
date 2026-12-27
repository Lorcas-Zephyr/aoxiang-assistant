// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.ios

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMotionScheme
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiShapes
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.defaultMotionScheme
import ui.feice.mochi.theme.defaultShapes
import ui.feice.mochi.theme.defaultTextStyles
import ui.feice.mochi.theme.mochiGlassMaterials

/**
 * iOS 风格的主题，使用 iOS 系统颜色和玻璃栏。代替 `MochiTheme` 放在应用根部，组件用法不变。
 *
 * @param isDark 是否为深色。
 * @param highContrast 是否使用高对比度颜色。
 * @param pureBlackDark 深色时背景是否使用纯黑。为 `false` 时使用深灰。
 * @param textStyles 文字样式。
 * @param shapes 圆角规格。
 * @param motionScheme 动画。
 * @param glass 栏、菜单和面板是否使用玻璃。
 * @param blur 内容滚到顶栏后面时是否模糊。
 * @param glassMaterial 使用哪种玻璃。
 * @param materials 分别指定各处的材质。设置后不再使用上面三项。
 * @param content 应用内容。
 */
@Composable
public fun MochiIosTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    pureBlackDark: Boolean = true,
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    glass: Boolean = true,
    blur: Boolean = true,
    glassMaterial: MochiGlass = MochiGlassDefaults.Regular,
    materials: MochiMaterials = iosMaterials(glass = glass, blur = blur, glassMaterial = glassMaterial),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalMochiControlPalette provides iosControlPalette(isDark, highContrast),
        LocalIosPalette provides IosPalette.of(isDark, highContrast, pureBlackDark = pureBlackDark),
    ) {
        MochiTheme(
            colors = animateMochiColorScheme(iosColorScheme(isDark, highContrast, pureBlackDark = pureBlackDark)),
            textStyles = textStyles,
            shapes = shapes,
            motionScheme = motionScheme,
            materials = materials,
            content = content,
        )
    }
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiIosTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    glass: Boolean = true,
    blur: Boolean = true,
    glassMaterial: MochiGlass = MochiGlassDefaults.Regular,
    materials: MochiMaterials = iosMaterials(glass = glass, blur = blur, glassMaterial = glassMaterial),
    content: @Composable () -> Unit,
) {
    MochiIosTheme(
        isDark = isDark,
        highContrast = highContrast,
        pureBlackDark = true,
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        glass = glass,
        blur = blur,
        glassMaterial = glassMaterial,
        materials = materials,
        content = content,
    )
}

/**
 * 创建 iOS 风格的材质，玻璃和顶栏模糊可以分别开关。传给任何主题的 `materials` 都可以使用。
 *
 * @param glass 栏、菜单和面板是否使用玻璃。
 * @param blur 内容滚到顶栏后面时是否模糊。
 * @param glassMaterial 使用哪种玻璃。
 */
public fun iosMaterials(
    glass: Boolean = true,
    blur: Boolean = true,
    glassMaterial: MochiGlass = MochiGlassDefaults.Regular,
): MochiMaterials {
    if (glassMaterial === MochiGlassDefaults.Regular) {
        return when {
            glass && blur -> MaterialsGlassBlur
            glass -> MaterialsGlassNoBlur
            blur -> MaterialsSolidBlur
            else -> MaterialsSolidNoBlur
        }
    }
    val edge = if (blur) MochiScrollEdge.Default else null
    return if (glass) mochiGlassMaterials(glassMaterial, scrollEdge = edge) else MochiMaterials(scrollEdge = edge)
}

private val MaterialsGlassBlur = mochiGlassMaterials(MochiGlassDefaults.Regular, scrollEdge = MochiScrollEdge.Default)
private val MaterialsGlassNoBlur = mochiGlassMaterials(MochiGlassDefaults.Regular, scrollEdge = null)
private val MaterialsSolidBlur = MochiMaterials(scrollEdge = MochiScrollEdge.Default)
private val MaterialsSolidNoBlur = MochiMaterials(scrollEdge = null)
