// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import java.awt.Cursor
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MochiWindowGesturesTest {
    private val workArea = Rectangle(-1537, 35, 1537, 801)

    @Test
    fun halvesCoverTheWorkAreaOnAnOffsetDisplay() {
        val left = checkNotNull(workArea.dockAt(Point(-1537, 400)))
        val right = checkNotNull(workArea.dockAt(Point(-1, 400)))
        assertEquals(workArea, left.union(right))
        assertEquals(left.x + left.width, right.x)
    }

    @Test
    fun cornersRespectTaskbarInsets() {
        assertEquals(Rectangle(-1537, 35, 768, 400), workArea.dockAt(Point(-1536, 36)))
        assertEquals(Rectangle(-769, 435, 769, 401), workArea.dockAt(Point(-1, 835)))
    }

    @Test
    fun movingInsideTheScreenDoesNotResize() {
        assertNull(workArea.dockAt(Point(-960, 240)))
    }

    @Test
    fun dragRestoreKeepsProportionalHorizontalAnchor() {
        val offset = dragRestoreOffset(cursorX = 960, windowX = 0, beforeWidth = 1920, restoredWidth = 420, titleY = 24)
        assertEquals(Point(210, 24), offset)
    }

    @Test
    fun resizeBoundsClampsToMinimumSizeWithoutDriftingOppositeEdges() {
        val start = Rectangle(100, 200, 420, 840)
        val min = Dimension(320, 400)
        assertEquals(
            Rectangle(200, 640, 320, 400),
            resizeBounds(start, min, dx = 500, dy = 700, cursor = Cursor.NW_RESIZE_CURSOR),
        )
        assertEquals(
            Rectangle(100, 200, 500, 900),
            resizeBounds(start, min, dx = 80, dy = 60, cursor = Cursor.SE_RESIZE_CURSOR),
        )
        assertEquals(
            Rectangle(70, 200, 450, 400),
            resizeBounds(start, min, dx = -30, dy = -600, cursor = Cursor.SW_RESIZE_CURSOR),
        )
    }

    @Test
    fun clampFloatingWindowLocationPreventsDraggingTitleBarAboveWorkAreaAcrossMonitorsAndScales() {
        assertEquals(
            Point(-1200, 35),
            clampFloatingWindowLocation(x = -1200, y = -40, windowWidth = 420, workArea = workArea),
        )
        val primary150 = Rectangle(0, 0, 1280, 680)
        assertEquals(
            Point(240, 0),
            clampFloatingWindowLocation(x = 240, y = -120, windowWidth = 420, workArea = primary150),
        )
        assertEquals(
            Point(-324, 60),
            clampFloatingWindowLocation(x = -900, y = 60, windowWidth = 420, workArea = primary150),
        )
    }
}
