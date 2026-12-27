// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditableGridLayoutTest {
    private val grid = GridMetrics(width = 324, minimum = 100, rowHeight = 80, gap = 12, rtl = false)

    @Test
    fun wholeCardsWrapAndResizingMovesLaterCardsWithoutChangingSourceData() {
        val spans = listOf(2, 2, 1)
        val initial = grid.plan(spans)
        assertEquals(3, grid.columns)
        assertEquals(172, initial.height)
        assertEquals(0, initial.cells[0].bounds.top)
        assertEquals(92, initial.cells[1].bounds.top)
        assertEquals(224, initial.cells[2].bounds.left)
        assertEquals(324, initial.cells[2].bounds.right)
        val larger = grid.plan(spans, from = 1, resized = 3)
        assertEquals(184, larger.cells[2].bounds.top)
        assertEquals(264, larger.height)
        assertEquals(listOf(2, 2, 1), spans)
        assertEquals(0, grid.plan(emptyList()).height)
    }

    @Test
    fun collisionUsesInitialSlotsAndMirrorsHorizontalDragInRtl() {
        val spans = listOf(1, 2, 1, 1)
        val origin = grid.plan(spans)
        assertEquals(1, origin.destination(Offset(260f, 20f)))
        val preview = grid.plan(spans, from = 0, to = 1)
        assertEquals(listOf(1, 0, 2, 3), preview.cells.map { it.source })
        assertEquals(0, preview.cells[0].bounds.left)
        assertEquals(224, preview.cells[1].bounds.left)
        val rtl = grid.copy(rtl = true)
        assertEquals(0, rtl.plan(spans).destination(Offset(260f, 20f)))
        assertEquals(2, rtl.resize(1, -75f))
        assertEquals(1, grid.resize(1, -75f))
        assertEquals(3, grid.resize(1, 1000f))
        assertEquals(1, grid.resize(1, 40f))
    }

    @Test
    fun adaptingColumnsClampsOnlyTheVisibleSpanAndNeverOverlapsNeighbors() {
        val spans = listOf(4, 1, 2, 3, 1, 2, 1)
        for (width in 75..720 step 7) {
            val metrics = grid.copy(width = width)
            val narrow = metrics.plan(spans)
            assertEquals(minOf(4, metrics.columns), narrow.cells.first().span)
            for (from in spans.indices) {
                for (to in spans.indices) {
                    val cells = metrics.plan(spans, from, to).cells
                    assertEquals(from, cells[to].source)
                    cells.forEachIndexed { index, cell ->
                        val b = cell.bounds
                        assertTrue(b.left >= 0 && b.right <= width && b.width > 0)
                        for (i in 0 until index) {
                            val before = cells[i].bounds
                            assertTrue(before.bottom + grid.gap <= b.top || before.right + grid.gap <= b.left)
                        }
                    }
                }
            }
        }
        assertEquals(4, spans.first())
    }

    @Test
    fun edgeSpeedIsSymmetricAndLimitedToTheVisibleViewport() {
        fun rate(y: Float) = gridEdgeSpeed(y, 120f, 220f, 60f, 400f)
        assertEquals(0f, rate(170f), 0f)
        assertEquals(-400f, rate(100f), 0f)
        assertEquals(400f, rate(260f), 0f)
        assertEquals(-rate(135f), rate(205f), 0.01f)
        assertTrue(rate(205f) in 0f..400f)
        assertEquals(0f, gridEdgeSpeed(0f, 0f, 0f, 50f, 100f), 0f)
    }
}
