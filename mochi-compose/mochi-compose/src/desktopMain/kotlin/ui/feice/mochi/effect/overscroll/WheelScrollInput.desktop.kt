// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import java.awt.event.MouseWheelEvent
import kotlin.math.abs
import kotlin.math.roundToInt
import ui.feice.mochi.window.SmoothedDiscreteMouseWheelEvent

internal enum class WheelInputKind {
    DiscreteMouse,
    Trackpad,
}

/**
 * 区分桌面端物理鼠标离散滚轮与 Windows 精确触控板（Precision Touchpad）高频 `WM_MOUSEWHEEL` 连续流：
 * - [SmoothedDiscreteMouseWheelEvent] 始终归类为离散鼠标滚轮（到边界即停、不拉橡皮筋、不触发触摸惯性）；
 * - 精确触控板发送带小数 `preciseWheelRotation` 的高频事件流，一旦进入连续触控板流窗口（[TrackpadStreamWindowMs]），
 *   即使中途某一帧累计 `WHEEL_DELTA` 恰好凑成 `120` 整数倍（`precise == 1.0`），仍保持为 [WheelInputKind.Trackpad]，
 *   避免滑行中途单帧跳变为离散滚轮而打断跟手滚动或越界回弹。
 */
internal object DesktopWheelClassifier {
    private const val FractionEpsilon = 0.001
    private const val TrackpadStreamWindowMs = 140L

    @Volatile
    private var inTrackpadStream = false

    @Volatile
    private var lastTrackpadEventMillis = 0L

    fun classifyMouseWheel(awt: MouseWheelEvent): WheelInputKind {
        if (awt is SmoothedDiscreteMouseWheelEvent) {
            return WheelInputKind.DiscreteMouse
        }
        val precise = awt.preciseWheelRotation
        val nearestInt = precise.roundToInt().toDouble()
        val hasFraction = abs(precise - nearestInt) > FractionEpsilon ||
            (awt.wheelRotation == 0 && abs(precise) > 1e-5)
        val eventTime = awt.`when`

        if (hasFraction) {
            inTrackpadStream = true
            lastTrackpadEventMillis = eventTime
            return WheelInputKind.Trackpad
        }

        val dt = eventTime - lastTrackpadEventMillis
        if (inTrackpadStream && dt in 0L..TrackpadStreamWindowMs && abs(precise) <= 2.0) {
            lastTrackpadEventMillis = eventTime
            return WheelInputKind.Trackpad
        }

        inTrackpadStream = false
        return WheelInputKind.DiscreteMouse
    }

    internal fun resetForTest() {
        inTrackpadStream = false
        lastTrackpadEventMillis = 0L
    }
}

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun isDiscreteWheelScroll(event: PointerEvent): Boolean {
    if (event.type != PointerEventType.Scroll) return false
    val awt = event.awtEventOrNull
    if (awt is MouseWheelEvent) {
        return DesktopWheelClassifier.classifyMouseWheel(awt) == WheelInputKind.DiscreteMouse
    }
    if (event.changes.isEmpty()) return true
    return event.changes.all { change ->
        val d = change.scrollDelta
        abs(d.x - d.x.roundToInt()) <= 0.001f && abs(d.y - d.y.roundToInt()) <= 0.001f
    }
}

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun isPanGestureEvent(event: PointerEvent): Boolean = event.type == PointerEventType.PanStart ||
    event.type == PointerEventType.PanMove ||
    event.type == PointerEventType.PanEnd
