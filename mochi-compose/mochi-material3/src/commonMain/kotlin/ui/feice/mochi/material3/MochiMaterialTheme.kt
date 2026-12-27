// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.material3.parts.LocalM3OuterReduceMotion
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiShadows

private val SolidMaterials = MochiMaterials(scrollEdge = null)
private val ControlShadows = MochiShadows()

/**
 * 把当前 Material 3 主题的配色转换成 Mochi 配色。使用 [MochiMaterialTheme] 时会自动转换。
 *
 * @param dark 当前是否为深色，默认根据背景和文字的明暗判断。
 */
@Composable
public fun materialMochiColorScheme(dark: Boolean = MaterialTheme.colorScheme.isDarkScheme): MochiColorScheme {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme, dark) { scheme.mochiColors(dark) }
}

/**
 * 在 Material 3 应用里使用 Mochi 组件，自动沿用当前的颜色、文字和圆角。可以只包住一个控件，也可以包住整个页面。
 *
 * ```kotlin
 * MaterialTheme {
 *     MochiMaterialTheme { MochiSwitch(checked, { checked = it }) }
 * }
 * ```
 *
 * @param dark 当前是否为深色，默认根据背景和文字的明暗判断。
 * @param materials 栏、菜单和面板使用玻璃还是纯色，默认为纯色。
 * @param useMochiControls 是否使用 Mochi 的控件外观、动画和阴影。为 `false` 时部分控件使用 Material 3 的样式。
 * @param content 使用 Mochi 组件的界面。
 */
@Composable
public fun MochiMaterialTheme(
    dark: Boolean = MaterialTheme.colorScheme.isDarkScheme,
    materials: MochiMaterials = SolidMaterials,
    useMochiControls: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val shapes = MaterialTheme.shapes
    val palette = remember(scheme) {
        MochiControlPalette(
            thumb = scheme.onPrimary,
            inactiveTrack = scheme.surfaceContainerHighest,
            sliderThumb = scheme.primary,
            listChevron = scheme.onSurfaceVariant,
            switchTrack = scheme.primary,
            fill = scheme.surfaceContainerHighest,
            listDivider = scheme.outlineVariant,
            tabSelected = scheme.onSecondaryContainer,
        )
    }
    // 桥外的减弱值（应用设置或系统），供 M3 控件使用；嵌套桥时沿用外层已捕获的值，不被外层强制值污染
    val outerReduce = LocalM3OuterReduceMotion.current ?: mochiReduceMotion()
    CompositionLocalProvider(
        LocalMochiControlPalette provides palette,
        LocalM3OuterReduceMotion provides outerReduce,
        LocalMochiReduceMotion provides if (useMochiControls) LocalMochiReduceMotion.current else true,
    ) {
        MochiHostTheme(
            colors = materialMochiColorScheme(dark),
            textStyles = remember(type) { type.mochiTextStyles() },
            shapes = remember(shapes) { shapes.mochiShapes() },
            materials = materials,
            shadows = if (useMochiControls) ControlShadows else MochiShadows.None,
            controls = if (useMochiControls) null else MaterialControls,
            contentColor = LocalContentColor.current,
            textStyle = LocalTextStyle.current,
            content = content,
        )
    }
}
