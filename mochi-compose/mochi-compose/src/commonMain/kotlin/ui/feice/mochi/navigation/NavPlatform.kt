// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** 桌面窗口外壳（标题栏或一体式顶栏）已统一接管页面返回按钮时为 `true`，供页面内 [MochiBackButton] 自动隐藏避免双返回键。 */
internal val LocalMochiWindowHandlesBack: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

@Composable
internal expect fun rememberHostBackAction(): () -> Unit

@Composable
internal expect fun rememberImeVisibility(): () -> Boolean

@Composable
internal expect fun rememberPlatformScreenCorners(): MochiScreenCorners

internal expect fun platformDefaultPageTransition(): MochiPageTransition

internal expect val platformUsesSlideFallbackCorner: Boolean

@Composable
internal expect fun sidebarNavigationBars(): WindowInsets

@Composable
internal expect fun HideNavBarWhileOpen(state: MochiSidebarState)
