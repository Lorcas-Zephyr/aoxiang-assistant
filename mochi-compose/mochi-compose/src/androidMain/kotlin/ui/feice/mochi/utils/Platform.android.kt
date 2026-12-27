// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal actual val supportsShaders: Boolean get() = Build.VERSION.SDK_INT >= 33 || usesGlsl
internal actual val supportsBlur: Boolean get() = Build.VERSION.SDK_INT >= 31 || needsGlBlur
internal actual val supportsBlend: Boolean get() = Build.VERSION.SDK_INT >= 29

internal actual object SystemClock {
    actual fun uptimeMillis(): Long = android.os.SystemClock.uptimeMillis()
}

internal actual class HostView(val nativeView: View) {
    actual val width: Int get() = nativeView.width
    actual val height: Int get() = nativeView.height
    actual val rootView: HostView get() = HostView(nativeView.rootView)
}

@Composable
internal actual fun currentHostView(): HostView {
    val view = androidx.compose.ui.platform.LocalView.current
    return remember(view) { HostView(view) }
}

internal actual fun HostView.windowOriginOnScreen(): Offset = nativeView.windowOriginOnScreen()

@Composable
internal actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(enabled, onBack)
}

// 各组件在 onBack 内收集转换后的事件。这里再 collect 会重复消费返回手势。
@SuppressLint("NoCollectCallFound")
@Composable
internal actual fun PredictiveBackHandler(enabled: Boolean, onBack: suspend (Flow<BackEventCompat>) -> Unit) {
    androidx.activity.compose.PredictiveBackHandler(enabled) { events ->
        onBack(events.map { BackEventCompat(it.touchX, it.touchY, it.progress, it.swipeEdge) })
    }
}
