// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import kotlin.math.min
import kotlin.math.roundToInt

internal data class GridSlot(val source: Int, val span: Int, val bounds: IntRect)

internal data class GridPlan(val cells: List<GridSlot>, val height: Int) {
    // 按起拖前的格子命中。让位中的卡片不会反过来把静止的手指挤到另一个目标。
    fun destination(point: Offset): Int = cells.minBy { cell ->
        val b = cell.bounds
        val dx = point.x - point.x.coerceIn(b.left.toFloat(), b.right.toFloat())
        val dy = point.y - point.y.coerceIn(b.top.toFloat(), b.bottom.toFloat())
        dx * dx + dy * dy
    }.source
}

/** 保持阅读顺序。剩余列放不下整张卡时换行，不用后面的窄卡填前面的空位。 */
internal data class GridMetrics(val width: Int, val minimum: Int, val rowHeight: Int, val gap: Int, val rtl: Boolean) {
    val columns = ((width + gap) / (minimum + gap)).coerceAtLeast(1)
    val pitch = (width + gap).toFloat() / columns

    fun plan(spans: List<Int>, from: Int = -1, to: Int = from, resized: Int? = null): GridPlan {
        val order = spans.indices.toMutableList()
        if (from != to) order.add(to, order.removeAt(from))
        var row = 0
        var column = 0
        val cells = order.map { source ->
            val span = (if (source == from) resized ?: spans[source] else spans[source]).coerceIn(1, columns)
            if (column + span > columns) {
                row++
                column = 0
            }
            val start = (column * pitch).roundToInt()
            val end = ((column + span) * pitch).roundToInt() - gap
            val top = row * (rowHeight + gap)
            val left = if (rtl) width - end else start
            val right = if (rtl) width - start else end
            column += span
            GridSlot(source, span, IntRect(left, top, right, top + rowHeight))
        }
        return GridPlan(cells, cells.lastOrNull()?.bounds?.bottom ?: 0)
    }

    fun resize(original: Int, dx: Float): Int {
        val columnsMoved = (if (rtl) -dx else dx) / pitch
        return (original + columnsMoved.roundToInt()).coerceIn(1, columns)
    }
}

internal fun gridEdgeSpeed(y: Float, top: Float, bottom: Float, edge: Float, maxSpeed: Float): Float {
    val zone = min(edge, (bottom - top) / 2)
    if (zone <= 0f) return 0f
    val forward = (1f - (bottom - y) / zone).coerceIn(0f, 1f)
    val back = (1f - (y - top) / zone).coerceIn(0f, 1f)
    return (forward * forward - back * back) * maxSpeed
}
