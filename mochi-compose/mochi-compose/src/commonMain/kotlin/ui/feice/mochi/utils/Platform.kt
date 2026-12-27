// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.flow.Flow

internal expect val supportsShaders: Boolean
internal expect val supportsBlur: Boolean
internal expect val supportsBlend: Boolean

internal expect object SystemClock {
    fun uptimeMillis(): Long
}

internal expect class HostView {
    val width: Int
    val height: Int
    val rootView: HostView
}

internal object LocalView {
    val current: HostView
        @Composable get() = currentHostView()
}

@Composable
internal expect fun currentHostView(): HostView
internal expect fun HostView.windowOriginOnScreen(): Offset

@Composable
internal expect fun rememberSafeStatusBarTopPx(): Int

@Composable
internal expect fun rememberSafeNavigationBarBottomPx(): Int

internal class BackEventCompat(val touchX: Float, val touchY: Float, val progress: Float, val swipeEdge: Int) {
    companion object {
        const val EDGE_LEFT = 0
        const val EDGE_RIGHT = 1
    }
}

@Composable
internal expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

@Composable
internal expect fun PredictiveBackHandler(enabled: Boolean, onBack: suspend (Flow<BackEventCompat>) -> Unit)
