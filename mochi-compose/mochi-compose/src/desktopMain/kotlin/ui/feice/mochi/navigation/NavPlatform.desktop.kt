// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

@Composable
internal actual fun rememberHostBackAction(): () -> Unit {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return {}
    val input = remember(dispatcher) { DirectNavigationEventInput() }
    DisposableEffect(dispatcher, input) {
        dispatcher.addInput(input)
        onDispose { dispatcher.removeInput(input) }
    }
    return remember(input) { input::backCompleted }
}

@Composable
internal actual fun rememberImeVisibility(): () -> Boolean {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    return remember(ime, density) { { ime.getBottom(density) > 0 } }
}

@Composable
internal actual fun rememberPlatformScreenCorners(): MochiScreenCorners = MochiScreenCorners.None

internal actual fun platformDefaultPageTransition(): MochiPageTransition = MochiPageTransition.IosPush

internal actual val platformUsesSlideFallbackCorner: Boolean = false

@Composable
internal actual fun sidebarNavigationBars(): WindowInsets = WindowInsets.navigationBars

// Skiko 提供窗口边距，系统栏显隐由宿主管理。
@Composable
internal actual fun HideNavBarWhileOpen(state: MochiSidebarState) = Unit
