// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.material3.ColorScheme
import ui.feice.mochi.theme.MochiColorScheme

/**
 * 把 Material 3 配色转换成 Mochi 配色。在界面里读取当前主题时，用 [materialMochiColorScheme]。
 *
 * @param dark 是否为深色。
 */
public fun ColorScheme.toMochiColorScheme(dark: Boolean = isDarkScheme): MochiColorScheme = mochiColors(dark)
