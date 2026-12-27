// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType

/**
 * 浏览器不说明滚动来自滚轮还是触控板。滚轮一格的 `wheelDelta` 是 120 的整数倍，触控板连续滚动时很少凑整，
 * 刚收到过触控板事件的 140 毫秒内都按触控板算。
 */
private object WheelKind {
    init {
        watchWheel()
    }

    val discrete: Boolean get() = lastWheelIsDiscrete()
}

private fun watchWheel() {
    js(
        """{
            let trackpadAt = -1000;
            window.addEventListener('wheel', event => {
                const delta = event.wheelDeltaY || event.wheelDeltaX || 0;
                const notch = event.deltaMode !== 0 || (delta !== 0 && delta % 120 === 0);
                if (!notch) trackpadAt = event.timeStamp;
                globalThis.mochiDiscreteWheel = notch && event.timeStamp - trackpadAt > 140;
            }, { capture: true, passive: true });
        }""",
    )
}

private fun lastWheelIsDiscrete(): Boolean = js("globalThis.mochiDiscreteWheel !== false")

internal actual fun isDiscreteWheelScroll(event: PointerEvent): Boolean = event.type == PointerEventType.Scroll && WheelKind.discrete

internal actual fun isPanGestureEvent(event: PointerEvent): Boolean = event.type == PointerEventType.PanStart ||
    event.type == PointerEventType.PanMove ||
    event.type == PointerEventType.PanEnd
