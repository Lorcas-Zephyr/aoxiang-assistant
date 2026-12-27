// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 与桌面端浮层共用源码，网页没有窗口标题栏，始终为空

package ui.feice.mochi.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import ui.feice.mochi.effect.glass.GlassSource

internal val LocalDesktopWindowGlassSource = staticCompositionLocalOf<GlassSource?> { null }
internal val LocalDesktopModalWindowControls = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }
