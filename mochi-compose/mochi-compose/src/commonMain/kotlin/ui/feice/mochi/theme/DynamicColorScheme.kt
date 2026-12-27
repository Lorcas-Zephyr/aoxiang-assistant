// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable

/**
 * 从系统壁纸取色生成配色。需要 Android 12 或以上，其他情况返回默认配色。
 * 希望指定主题色或对比度时，用 [ThemeController]。
 *
 * @param dark 是否为深色。
 * @param pureBlackDark 深色时是否使用纯黑背景，适合 OLED 屏幕。
 */
@Composable
public fun dynamicMochiColorScheme(dark: Boolean = isSystemInDarkTheme(), pureBlackDark: Boolean = false): MochiColorScheme =
    (platformDynamicColors(dark) ?: if (dark) darkColorScheme() else lightColorScheme())
        .withPureBlackDark(pureBlackDark)

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun dynamicMochiColorScheme(dark: Boolean = isSystemInDarkTheme()): MochiColorScheme =
    dynamicMochiColorScheme(dark = dark, pureBlackDark = false)

@Composable
internal expect fun platformDynamicColors(dark: Boolean): MochiColorScheme?
