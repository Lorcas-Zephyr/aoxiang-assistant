// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import ui.feice.mochi.basic.LocalMochiHostControls
import ui.feice.mochi.basic.MochiHostControls
import ui.feice.mochi.effect.glow.mochiPressIndication

/**
 * Mochi 的主题，所有组件都要放在它里面。通常在应用根部使用一次。
 *
 * ```kotlin
 * val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
 * MochiTheme(controller) { App() }
 * ```
 *
 * @param controller 控制深浅色、主题色和对比度。
 * @param textStyles 文字样式。
 * @param shapes 圆角规格。
 * @param motionScheme 动画。
 * @param systemBarAppearance 是否根据深浅色调整系统状态栏和导航栏的图标颜色。
 * @param pureBlackDark 深色时背景是否使用纯黑，默认使用 [controller] 的设置。
 * @param materials 栏、菜单和面板使用玻璃还是纯色。整套玻璃用 [mochiGlassMaterials] 创建。
 * @param shadows 各种浮层的阴影。
 * @param content 应用内容。
 */
@Composable
public fun MochiTheme(
    controller: ThemeController = remember { ThemeController() },
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    systemBarAppearance: Boolean = true,
    pureBlackDark: Boolean = controller.pureBlackDark,
    materials: MochiMaterials = LocalMochiMaterials.current,
    shadows: MochiShadows = LocalMochiShadows.current,
    content: @Composable () -> Unit,
) {
    MochiTheme(
        colors = animateMochiColorScheme(controller.currentColorScheme().withPureBlackDark(pureBlackDark)),
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        systemBarAppearance = systemBarAppearance,
        pureBlackDark = false,
        materials = materials,
        shadows = shadows,
        content = content,
    )
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiTheme(
    controller: ThemeController = remember { ThemeController() },
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    systemBarAppearance: Boolean = true,
    materials: MochiMaterials = LocalMochiMaterials.current,
    shadows: MochiShadows = LocalMochiShadows.current,
    content: @Composable () -> Unit,
) {
    MochiTheme(
        controller = controller,
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        systemBarAppearance = systemBarAppearance,
        pureBlackDark = controller.pureBlackDark,
        materials = materials,
        shadows = shadows,
        content = content,
    )
}

/**
 * 主题色变化时，让所有颜色平滑过渡。`MochiTheme` 已经自带，只有自己管理配色时才需要。
 *
 * @param target 目标配色。
 * @param animate 是否播放动画。为 `false` 时立即切换。
 */
@Composable
public fun animateMochiColorScheme(target: MochiColorScheme, animate: Boolean = true): MochiColorScheme {
    val state = remember { SchemeTransition(target) }
    LaunchedEffect(target, animate) {
        if (target == state.to && (!animate || !state.progress.isRunning)) return@LaunchedEffect
        if (!animate) {
            state.from = target
            state.to = target
            state.progress.snapTo(1f)
            return@LaunchedEffect
        }
        state.from = state.current()
        state.to = target
        state.progress.snapTo(0f)
        state.progress.animateTo(1f, tween(ColorTransitionMillis, easing = FastOutSlowInEasing))
    }
    return if (animate) state.current() else target
}

@Stable
private class SchemeTransition(initial: MochiColorScheme) {
    var from by mutableStateOf(initial)
    var to by mutableStateOf(initial)
    val progress = Animatable(1f)
    private val interpolator = ColorSchemeInterpolator()

    fun current(): MochiColorScheme = interpolator.at(from, to, progress.value)
}

private const val ColorTransitionMillis = 420

/**
 * 直接使用一套配色的主题，适合已经有自己的配色，或用 [lightColorScheme] 生成配色的应用。
 * 需要跟随系统壁纸和深浅色时，用接收 [ThemeController] 的重载。
 *
 * @param colors 使用的配色。
 * @param textStyles 文字样式。
 * @param shapes 圆角规格。
 * @param motionScheme 动画。
 * @param systemBarAppearance 是否根据深浅色调整系统状态栏和导航栏的图标颜色。
 * @param pureBlackDark 深色时背景是否使用纯黑。
 * @param materials 栏、菜单和面板使用玻璃还是纯色。整套玻璃用 [mochiGlassMaterials] 创建。
 * @param shadows 各种浮层的阴影。
 * @param content 应用内容。
 */
@Composable
public fun MochiTheme(
    colors: MochiColorScheme,
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    systemBarAppearance: Boolean = true,
    pureBlackDark: Boolean = false,
    materials: MochiMaterials = LocalMochiMaterials.current,
    shadows: MochiShadows = LocalMochiShadows.current,
    content: @Composable () -> Unit,
) {
    val resolvedColors = if (pureBlackDark) colors.withPureBlackDark(true) else colors
    MochiWideGamutWindowEffect()
    MochiGraphicsWindowEffect()
    if (systemBarAppearance) MochiSystemBarsEffect(resolvedColors.isDark)
    MochiHostTheme(
        colors = resolvedColors,
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        materials = materials,
        shadows = shadows,
        content = content,
    )
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiTheme(
    colors: MochiColorScheme,
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    systemBarAppearance: Boolean = true,
    materials: MochiMaterials = LocalMochiMaterials.current,
    shadows: MochiShadows = LocalMochiShadows.current,
    content: @Composable () -> Unit,
) {
    MochiTheme(
        colors = colors,
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        systemBarAppearance = systemBarAppearance,
        pureBlackDark = false,
        materials = materials,
        shadows = shadows,
        content = content,
    )
}

/**
 * 在使用其他主题的应用里，让一部分界面使用 Mochi 组件。窗口、系统栏和导航仍由原来的应用管理。
 * 使用 Material 3 的应用，直接用 `mochi-material3` 模块的 `MochiMaterialTheme`。
 *
 * @param colors 使用的配色。
 * @param textStyles 文字样式。
 * @param shapes 圆角规格。
 * @param motionScheme 动画。
 * @param materials 栏、菜单和面板使用玻璃还是纯色。
 * @param shadows 各种浮层的阴影，默认没有阴影。
 * @param controls 用原应用的控件代替 Mochi 的部分控件。传 `null` 时使用 Mochi 的控件。
 * @param contentColor 文字和图标的默认颜色。
 * @param textStyle 默认文字样式。
 * @param content 使用 Mochi 组件的界面。
 */
@Composable
public fun MochiHostTheme(
    colors: MochiColorScheme,
    textStyles: MochiTextStyles,
    shapes: MochiShapes,
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    materials: MochiMaterials = MochiMaterials(scrollEdge = null),
    shadows: MochiShadows = MochiShadows.None,
    controls: MochiHostControls? = null,
    contentColor: Color = colors.onSurface,
    textStyle: TextStyle = textStyles.bodyLarge,
    content: @Composable () -> Unit,
) {
    MochiRendererEffect()
    // 宿主接管控件时沿用宿主自己的按压反馈，只有 Mochi 控件才换成 Mochi 的。
    val defaultIndication = if (controls == null) {
        mochiPressIndication(
            shape = shapes.small,
            overlay = colors.onSurface.copy(alpha = if (colors.isDark) 0.10f else 0.07f),
        )
    } else {
        LocalIndication.current
    }
    CompositionLocalProvider(
        LocalMochiHostControls provides controls,
        LocalMochiColorScheme provides colors,
        LocalMochiTextStyles provides textStyles,
        LocalMochiShapes provides shapes,
        LocalMochiMotionScheme provides motionScheme,
        LocalMochiMaterials provides materials,
        LocalMochiShadows provides shadows,
        LocalIndication provides defaultIndication,
        LocalContentColor provides contentColor,
        LocalTextStyle provides textStyle,
        content = content,
    )
}

/** 读取当前主题令牌。 */
public object MochiTheme {
    /** 当前主题的语义色板，随明暗模式和主题色变化。 */
    public val colorScheme: MochiColorScheme
        @Composable @ReadOnlyComposable
        get() = LocalMochiColorScheme.current

    /** 当前主题的文字样式，包含各级标题、正文和辅助文字。 */
    public val textStyles: MochiTextStyles
        @Composable @ReadOnlyComposable
        get() = LocalMochiTextStyles.current

    /** 当前主题的圆角形状，按容器尺寸分档。 */
    public val shapes: MochiShapes
        @Composable @ReadOnlyComposable
        get() = LocalMochiShapes.current

    /** 当前主题的空间动画、显影动画和菜单动效。 */
    public val motionScheme: MochiMotionScheme
        @Composable @ReadOnlyComposable
        get() = LocalMochiMotionScheme.current

    /** 当前界面的栏、菜单和面板使用的材质。 */
    public val materials: MochiMaterials
        @Composable @ReadOnlyComposable
        get() = LocalMochiMaterials.current

    /** 当前主题用于不同浮起高度的阴影参数。 */
    public val shadows: MochiShadows
        @Composable @ReadOnlyComposable
        get() = LocalMochiShadows.current
}

private val DefaultLightColorScheme by lazy(LazyThreadSafetyMode.PUBLICATION) { lightColorScheme() }

internal val LocalMochiColorScheme = compositionLocalOf { DefaultLightColorScheme }
internal val LocalMochiTextStyles = staticCompositionLocalOf { defaultTextStyles() }
internal val LocalMochiShapes = staticCompositionLocalOf { defaultShapes() }
internal val LocalMochiMotionScheme = staticCompositionLocalOf { defaultMotionScheme() }

/** 子树内文字和图标共享的默认前景色。 */
public val LocalContentColor: ProvidableCompositionLocal<Color> = compositionLocalOf { Color.Black }

/** 子树内文字默认继承的样式。 */
public val LocalTextStyle: ProvidableCompositionLocal<TextStyle> = compositionLocalOf { TextStyle.Default }
