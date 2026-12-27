// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import kotlin.math.abs
import kotlin.math.roundToInt

/** 物理滚轮每格恰好是 `WHEEL_DELTA` 的整数倍，精确触控板送来的是小数。 */
internal actual fun isDiscreteWheelScroll(event: PointerEvent): Boolean {
    if (event.type != PointerEventType.Scroll) return false
    return event.changes.all { change ->
        val d = change.scrollDelta
        abs(d.x - d.x.roundToInt()) <= 0.001f && abs(d.y - d.y.roundToInt()) <= 0.001f
    }
}

internal actual fun isPanGestureEvent(event: PointerEvent): Boolean = event.type == PointerEventType.PanStart ||
    event.type == PointerEventType.PanMove ||
    event.type == PointerEventType.PanEnd
