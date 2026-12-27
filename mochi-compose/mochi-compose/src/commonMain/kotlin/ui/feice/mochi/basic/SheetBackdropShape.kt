// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.shape.buildConvexPathInto

private class ReusableSheetBackdropShape : Shape {
    private val path = Path()
    private var lastSize = Size.Unspecified
    private var cachedOutline: Outline? = null
    private var tl = 0f
    private var tr = 0f
    private var br = 0f
    private var bl = 0f
    private var progress = 1f
    var version: Int = 0
        private set

    fun update(nextVersion: Int, topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float, p: Float) {
        version = nextVersion
        tl = topLeft
        tr = topRight
        br = bottomRight
        bl = bottomLeft
        progress = p
        cachedOutline = null
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val existing = cachedOutline
        if (existing != null && size == lastSize) return existing
        lastSize = size
        path.rewind()
        if (size.width > 0f && size.height > 0f) {
            val half = min(size.width, size.height) * 0.5f
            val rtl = tl.coerceIn(0f, half)
            val rtr = tr.coerceIn(0f, half)
            val rbr = br.coerceIn(0f, half)
            val rbl = bl.coerceIn(0f, half)
            if (rtl <= 0f && rtr <= 0f && rbr <= 0f && rbl <= 0f) {
                path.addRect(Rect(0f, 0f, size.width, size.height))
            } else {
                MochiContinuity.createRoundedRectanglePathSegments(
                    size.width.toDouble(),
                    size.height.toDouble(),
                    rtl.toDouble(),
                    rtr.toDouble(),
                    rbr.toDouble(),
                    rbl.toDouble(),
                    progress.coerceIn(0f, 1f).toDouble(),
                ).buildConvexPathInto(path, 0f, 0f)
            }
        }
        return Outline.Generic(path).also { cachedOutline = it }
    }

    override fun equals(other: Any?): Boolean = other is ReusableSheetBackdropShape && other.version == version

    override fun hashCode(): Int = version
}

private class ReusableSheetSurfaceClipShape : Shape {
    private val path = Path()
    private var outline: Outline = Outline.Generic(path)
    var version: Int = 0
        private set

    fun update(nextVersion: Int, rect: Rect, topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float) {
        version = nextVersion
        path.rewind()
        path.addG2RoundRect(rect, topLeft, topRight, bottomRight, bottomLeft)
        outline = Outline.Generic(path)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = outline

    override fun equals(other: Any?): Boolean = other is ReusableSheetSurfaceClipShape && other.version == version

    override fun hashCode(): Int = version
}

internal class SheetBackdropShapeCache {
    private val slotA = ReusableSheetBackdropShape()
    private val slotB = ReusableSheetBackdropShape()
    private var activeSlot: ReusableSheetBackdropShape? = null
    private var version = 0
    private var lastTl = -1f
    private var lastTr = -1f
    private var lastBr = -1f
    private var lastBl = -1f
    private var lastProgress = Float.NaN

    fun get(topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float, progress: Float, fast: Boolean): Shape {
        val qTl = if (fast) (topLeft * 4f).roundToInt() * 0.25f else topLeft
        val qTr = if (fast) (topRight * 4f).roundToInt() * 0.25f else topRight
        val qBr = if (fast) (bottomRight * 4f).roundToInt() * 0.25f else bottomRight
        val qBl = if (fast) (bottomLeft * 4f).roundToInt() * 0.25f else bottomLeft
        val qP = if (fast) (progress * 200f).roundToInt() * 0.005f else progress
        val prev = activeSlot
        if (prev != null &&
            qTl == lastTl &&
            qTr == lastTr &&
            qBr == lastBr &&
            qBl == lastBl &&
            qP == lastProgress
        ) {
            return prev
        }
        lastTl = qTl
        lastTr = qTr
        lastBr = qBr
        lastBl = qBl
        lastProgress = qP
        val next = if (prev === slotA) slotB else slotA
        next.update(++version, qTl, qTr, qBr, qBl, qP)
        activeSlot = next
        return next
    }
}

internal class SheetSurfaceClipCache {
    private val slotA = ReusableSheetSurfaceClipShape()
    private val slotB = ReusableSheetSurfaceClipShape()
    private var activeSlot: ReusableSheetSurfaceClipShape? = null
    private var version = 0
    private var lastLeft = Float.NaN
    private var lastTop = Float.NaN
    private var lastRight = Float.NaN
    private var lastBottom = Float.NaN
    private var lastTl = -1f
    private var lastTr = -1f
    private var lastBr = -1f
    private var lastBl = -1f

    fun get(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        topLeft: Float,
        topRight: Float,
        bottomRight: Float,
        bottomLeft: Float,
        fast: Boolean,
    ): Shape {
        val qLeft = if (fast) (left * 4f).roundToInt() * 0.25f else left
        val qTop = if (fast) (top * 4f).roundToInt() * 0.25f else top
        val qRight = if (fast) (right * 4f).roundToInt() * 0.25f else right
        val qBottom = if (fast) (bottom * 4f).roundToInt() * 0.25f else bottom
        val qTl = if (fast) (topLeft * 4f).roundToInt() * 0.25f else topLeft
        val qTr = if (fast) (topRight * 4f).roundToInt() * 0.25f else topRight
        val qBr = if (fast) (bottomRight * 4f).roundToInt() * 0.25f else bottomRight
        val qBl = if (fast) (bottomLeft * 4f).roundToInt() * 0.25f else bottomLeft
        val prev = activeSlot
        if (prev != null &&
            qLeft == lastLeft &&
            qTop == lastTop &&
            qRight == lastRight &&
            qBottom == lastBottom &&
            qTl == lastTl &&
            qTr == lastTr &&
            qBr == lastBr &&
            qBl == lastBl
        ) {
            return prev
        }
        lastLeft = qLeft
        lastTop = qTop
        lastRight = qRight
        lastBottom = qBottom
        lastTl = qTl
        lastTr = qTr
        lastBr = qBr
        lastBl = qBl
        val next = if (prev === slotA) slotB else slotA
        next.update(++version, Rect(qLeft, qTop, qRight, qBottom), qTl, qTr, qBr, qBl)
        activeSlot = next
        return next
    }
}
