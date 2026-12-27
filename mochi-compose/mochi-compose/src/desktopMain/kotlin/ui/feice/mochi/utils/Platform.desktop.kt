// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 桌面窗口脚手架向同模块浮层传递一体式标题栏顶部安全高度

package ui.feice.mochi.utils

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val LocalDesktopTitleBarInsetPx = staticCompositionLocalOf { 0 }

internal actual val supportsShaders: Boolean = true
internal actual val supportsBlur: Boolean = true
internal actual val supportsBlend: Boolean = true

internal actual object SystemClock {
    actual fun uptimeMillis(): Long = System.nanoTime() / 1_000_000L
}

internal actual class HostView(val window: WindowInfo) {
    actual val width: Int get() = window.containerSize.width
    actual val height: Int get() = window.containerSize.height
    actual val rootView: HostView get() = this
}

@Composable
internal actual fun currentHostView(): HostView {
    val window = LocalWindowInfo.current
    return remember(window) { HostView(window) }
}

internal actual fun HostView.windowOriginOnScreen(): Offset = Offset.Zero

@Composable
internal actual fun rememberSafeStatusBarTopPx(): Int = maxOf(
    WindowInsets.safeDrawing.getTop(LocalDensity.current),
    LocalDesktopTitleBarInsetPx.current,
)

@Composable
internal actual fun rememberSafeNavigationBarBottomPx(): Int = WindowInsets.safeDrawing.getBottom(LocalDensity.current)

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    androidx.compose.ui.backhandler.BackHandler(enabled, onBack)
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal actual fun PredictiveBackHandler(enabled: Boolean, onBack: suspend (Flow<BackEventCompat>) -> Unit) {
    androidx.compose.ui.backhandler.PredictiveBackHandler(enabled) { events ->
        onBack(events.map { BackEventCompat(it.touchX, it.touchY, it.progress, it.swipeEdge) })
    }
}
