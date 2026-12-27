// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.basic.parts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import ui.feice.mochi.theme.MochiDefaults

/** 禁用行已把整个行尾作为一层减淡。控件仍按自己的 enabled 处理手势和无障碍状态。 */
internal val LocalDisabledAlphaApplied = compositionLocalOf { false }

@Composable
@ReadOnlyComposable
internal fun controlAlpha(enabled: Boolean): Float = if (enabled || LocalDisabledAlphaApplied.current) 1f else MochiDefaults.DisabledAlpha
