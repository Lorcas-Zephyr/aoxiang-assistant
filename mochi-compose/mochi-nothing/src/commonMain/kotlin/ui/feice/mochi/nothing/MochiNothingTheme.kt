// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMotionScheme
import ui.feice.mochi.theme.MochiShapes
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.defaultMotionScheme
import ui.feice.mochi.theme.defaultShapes
import ui.feice.mochi.theme.defaultTextStyles

private val SolidNothingMaterials = MochiMaterials()

/**
 * Nothing 风格的主题：黑白灰配色，用红色表示选中。代替 `MochiTheme` 放在应用根部，组件用法不变。
 * 文字默认与 Mochi 相同，需要 Nothing 风格的标题时，给 [textStyles] 传 [nothingTextStyles]。
 *
 * @param isDark 是否为深色。
 * @param pureBlackDark 深色时背景是否使用纯黑。为 `false` 时使用深灰。
 * @param textStyles 文字样式。
 * @param shapes 圆角规格。
 * @param motionScheme 动画。
 * @param materials 栏、菜单和面板使用玻璃还是纯色，默认为纯色。
 * @param content 应用内容。
 */
@Composable
public fun MochiNothingTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    pureBlackDark: Boolean = false,
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    materials: MochiMaterials = SolidNothingMaterials,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMochiControlPalette provides nothingControlPalette(isDark)) {
        MochiTheme(
            colors = animateMochiColorScheme(nothingColorScheme(isDark, pureBlackDark = pureBlackDark)),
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
public fun MochiNothingTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    materials: MochiMaterials = SolidNothingMaterials,
    content: @Composable () -> Unit,
) {
    MochiNothingTheme(
        isDark = isDark,
        pureBlackDark = false,
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        materials = materials,
        content = content,
    )
}
