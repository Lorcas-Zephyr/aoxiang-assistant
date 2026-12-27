// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * 配色模式。
 * - System / Light / Dark：用 [ThemeController.keyColor] 生成的静态配色（跟随系统 / 固定浅 / 固定深）
 * - MonetSystem / MonetLight / MonetDark：Android 12+ 取系统壁纸主色当种子（Monet），更老的系统退回 keyColor
 */
public enum class ColorSchemeMode { System, Light, Dark, MonetSystem, MonetLight, MonetDark }

/** 这个模式此刻是不是深色：跟随系统的两种看 [systemDark]（`isSystemInDarkTheme()`） */
public fun ColorSchemeMode.isDark(systemDark: Boolean): Boolean = when (this) {
    ColorSchemeMode.Light, ColorSchemeMode.MonetLight -> false
    ColorSchemeMode.Dark, ColorSchemeMode.MonetDark -> true
    ColorSchemeMode.System, ColorSchemeMode.MonetSystem -> systemDark
}

/**
 * 控制应用的深浅色、主题色和对比度。修改属性后，界面会自动更新。
 *
 * ```kotlin
 * val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
 * MochiTheme(controller) { App() }
 * ```
 *
 * 需要在重启后保留设置时，由应用保存这些值，并在创建时传入。
 */
@Stable
public class ThemeController(
    colorSchemeMode: ColorSchemeMode = ColorSchemeMode.MonetSystem,
    keyColor: Color = DefaultKeyColor,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    contrastLevel: Double = 0.0,
    pureBlackDark: Boolean = false,
) {
    @Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
    public constructor(
        colorSchemeMode: ColorSchemeMode = ColorSchemeMode.MonetSystem,
        keyColor: Color = DefaultKeyColor,
        paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
        contrastLevel: Double = 0.0,
    ) : this(
        colorSchemeMode = colorSchemeMode,
        keyColor = keyColor,
        paletteStyle = paletteStyle,
        contrastLevel = contrastLevel,
        pureBlackDark = false,
    )

    /** 控制明暗模式，以及是否优先使用系统壁纸色。 */
    public var colorSchemeMode: ColorSchemeMode by mutableStateOf(colorSchemeMode)

    /** 静态配色的种子色。系统不提供壁纸色时也使用此值。 */
    public var keyColor: Color by mutableStateOf(keyColor)

    /** 从种子色生成各组色阶时使用的算法。 */
    public var paletteStyle: PaletteStyle by mutableStateOf(paletteStyle)

    /** 生成色板时的对比度调整值，0 表示默认对比度。 */
    public var contrastLevel: Double by mutableStateOf(contrastLevel)

    /** 深色模式下是否将页面画布与最深背景设为纯黑（容器与浮层仍保留色调分层）。 */
    public var pureBlackDark: Boolean by mutableStateOf(pureBlackDark)

    /** 返回当前使用的配色。 */
    @Composable
    public fun currentColorScheme(): MochiColorScheme {
        val systemDark = isSystemInDarkTheme()
        val mode = colorSchemeMode
        val dark = when (mode) {
            ColorSchemeMode.System, ColorSchemeMode.MonetSystem -> systemDark
            ColorSchemeMode.Light, ColorSchemeMode.MonetLight -> false
            ColorSchemeMode.Dark, ColorSchemeMode.MonetDark -> true
        }
        return colorScheme(dark, pureBlackDark)
    }

    /**
     * 用当前的主题色生成指定深浅的配色，适合在设置页预览深色和浅色效果。
     *
     * @param isDark 是否为深色。
     * @param pureBlackDark 深色时背景是否使用纯黑。
     */
    @Composable
    public fun colorScheme(isDark: Boolean, pureBlackDark: Boolean = this.pureBlackDark): MochiColorScheme {
        val mode = colorSchemeMode
        val monet = mode == ColorSchemeMode.MonetSystem || mode == ColorSchemeMode.MonetLight || mode == ColorSchemeMode.MonetDark
        val seed = if (monet) systemSeedColor() ?: keyColor else keyColor
        val style = paletteStyle
        val contrast = contrastLevel
        return remember(seed, isDark, style, contrast, pureBlackDark) {
            generateColorScheme(seed, isDark, style, contrast).withPureBlackDark(pureBlackDark)
        }
    }

    @Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
    @Composable
    public fun colorScheme(isDark: Boolean): MochiColorScheme = colorScheme(isDark, pureBlackDark = this.pureBlackDark)
}

/** 无系统壁纸色时由 [ThemeController] 使用应用种子色。 */
@Composable
internal expect fun systemSeedColor(): Color?
