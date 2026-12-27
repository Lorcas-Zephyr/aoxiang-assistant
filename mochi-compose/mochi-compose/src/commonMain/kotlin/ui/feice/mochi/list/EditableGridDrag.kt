// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.utils.MochiHaptics

/** 每次松手从最后一帧的手指位置起步，之后的目标变化沿用这对弹簧。 */
internal class GridFlight(point: Offset, var release: Velocity? = null) {
    val x = MochiSpringState(point.x)
    val y = MochiSpringState(point.y)
}

internal class GridCardMotion(slot: GridSlot) {
    var flight by mutableStateOf(GridFlight(Offset(slot.bounds.left.toFloat(), slot.bounds.top.toFloat())))
    val width = MochiSpringState(slot.bounds.width.toFloat())
    val lift = MochiSpringState(0f)
    val position get() = Offset(flight.x.value, flight.y.value)
}

internal class GridDrag(val cell: GridSlot, val motion: GridCardMotion, val resizing: Boolean, private val down: Offset) {
    private val origin = motion.position
    var pointer by mutableStateOf(down)
    val delta get() = pointer - down
    val location get() = origin + delta
    var destination by mutableIntStateOf(cell.source)
    var span by mutableIntStateOf(cell.span)
}

internal class GridSession(val metrics: GridMetrics, val spans: List<Int>) {
    val initial = metrics.plan(spans)
    val cards = mutableMapOf<Int, GridCardMotion>()
    var coordinates: LayoutCoordinates? = null
    var drag by mutableStateOf<GridDrag?>(null)

    fun preview(): GridPlan {
        val active = drag ?: return initial
        return metrics.plan(spans, active.cell.source, active.destination, active.span)
    }

    fun hit(point: Offset): GridSlot? {
        // 交换落位途中两张卡可能重叠。先命中仍浮起的卡，同层按最后绘制的优先。
        var underneath: GridSlot? = null
        for (cell in initial.cells.asReversed()) {
            val card = cards[cell.source] ?: continue
            val local = point - card.position
            if (local.x < 0f || local.x >= card.width.value || local.y < 0f || local.y >= metrics.rowHeight) continue
            if (card.lift.value > 0f) return cell
            if (underneath == null) underneath = cell
        }
        return underneath
    }

    fun update(point: Offset, haptics: MochiHaptics) {
        val active = drag ?: return
        active.pointer = point
        if (active.resizing) {
            val span = metrics.resize(active.cell.span, active.delta.x)
            if (span != active.span) {
                active.span = span
                haptics.tick()
            }
        } else {
            val to = initial.destination(point)
            if (active.destination != to) {
                active.destination = to
                haptics.tick()
            }
        }
    }

    fun finish(speed: Velocity) {
        val active = drag ?: return
        if (!active.resizing) active.motion.flight = GridFlight(active.location, speed)
        drag = null
    }

    suspend fun autoScroll(parent: ScrollableState, edge: Float, speed: Float, haptics: MochiHaptics) {
        val active = drag ?: return
        if (active.resizing) return
        var last = withFrameNanos { it }
        while (drag === active) {
            val now = withFrameNanos { it }
            val seconds = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            if (active.delta == Offset.Zero) continue
            val layout = coordinates?.takeIf { it.isAttached } ?: continue
            val visible = layout.boundsInWindow()
            val origin = layout.localToWindow(Offset.Zero).y
            val rate = gridEdgeSpeed(active.pointer.y, visible.top - origin, visible.bottom - origin, edge, speed)
            if (rate == 0f) continue
            val consumed = parent.scrollBy(rate * seconds)
            if (drag === active && consumed != 0f) {
                update(active.pointer + Offset(0f, consumed), haptics)
            }
        }
    }
}

internal suspend fun PointerInputScope.gridGestures(
    session: GridSession,
    resizable: Boolean,
    haptics: MochiHaptics,
    move: (Int, Int) -> Unit,
    resize: (Int, Int) -> Unit,
) {
    val handle = MochiEditableGridDefaults.HandleSize.toPx()
    val metrics = session.metrics
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val cell = session.hit(down.position) ?: return@awaitEachGesture
        val card = session.cards[cell.source] ?: return@awaitEachGesture
        val local = down.position - card.position
        val end = if (metrics.rtl) local.x else card.width.value - local.x
        val resizing = resizable && metrics.columns > 1 && end <= handle && metrics.rowHeight - local.y <= handle
        val slop = viewConfiguration.touchSlop
        if (resizing) {
            down.consume()
        } else {
            // 先把普通点击和上下滚动留给卡片及其父级。
            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val ch = event.changes.singleOrNull() ?: break
                    if (ch.id != down.id || !ch.pressed || (ch.previousPressed && ch.isConsumed)) break
                    if ((ch.position - down.position).getDistance() > slop) break
                }
                true
            }
            if (cancelled != null) return@awaitEachGesture
            haptics.longPress()
        }
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(down)
        val active = GridDrag(cell, card, resizing, down.position)
        session.drag = active
        var commit = false
        var moved = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.singleOrNull() ?: break
                if (change.id != down.id || change.isConsumed) break
                tracker.addPointerInputChange(change)
                val delta = change.position - down.position
                if (resizing && !moved && abs(delta.y) > slop && abs(delta.y) > abs(delta.x)) break
                if (delta.getDistance() > slop) moved = true
                change.consume()
                if (moved || !resizing) session.update(change.position, haptics)
                if (!change.pressed) {
                    commit = true
                    break
                }
            }
        } finally {
            session.finish(if (commit && moved) tracker.calculateVelocity() else Velocity.Zero)
        }
        if (!commit) return@awaitEachGesture
        if (resizing) {
            val next = if (moved) active.span else cell.span % metrics.columns + 1
            if (!moved) haptics.tick()
            if (next != cell.span) resize(cell.source, next)
        } else if (active.destination != cell.source) {
            move(cell.source, active.destination)
        }
    }
}
