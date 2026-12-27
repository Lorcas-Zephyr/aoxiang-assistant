// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import android.graphics.Matrix
import android.graphics.PathMeasure
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.capsule.Continuity
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.capsule.path.PathSegment
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class G2CornerAsymmetryTest {
    @Test
    fun rightCapsuleAndSubPixelRightCapsuleAreVerticallySymmetricWithoutDiagonalCut() {
        val width = 310f
        val height = 144f
        val rect = Rect(0f, 0f, width, height)

        val exactCapsuleRight = Path().apply { addG2RoundRect(rect, 24f, 72f, 72f, 24f) }
        val subPixelCapsuleRight = Path().apply { addG2RoundRect(rect, 24f, 71.9f, 71.9f, 24f) }
        val outlineRight = outlineToPath(
            MochiContinuity.createRoundedRectangleOutline(Size(width, height), 24f, 71.9f, 71.9f, 24f),
        )

        for ((label, path) in listOf(
            "exact(24,72,72,24)" to exactCapsuleRight,
            "subPixel(24,71.9,71.9,24)" to subPixelCapsuleRight,
            "outline(24,71.9,71.9,24)" to outlineRight,
        )) {
            assertClosedBoundedSingleContour(label, path, rect)
            assertVerticallySymmetric(label, path, width, height)

            // 右上角与右下角凸包内侧对称采样点（若右上角发生斜切，右上点将落到路径外）
            assertTrue("$label must contain top-right bulge (288, 24)", containsPoint(path, 288f, 24f))
            assertTrue("$label must contain bottom-right bulge (288, 120)", containsPoint(path, 288f, 120f))
            assertTrue("$label must contain top-right bulge (298, 38)", containsPoint(path, 298f, 38f))
            assertTrue("$label must contain bottom-right bulge (298, 106)", containsPoint(path, 298f, 106f))

            // 圆角外侧区域对称位于路径外部
            assertFalse("$label must exclude top-right corner (308, 2)", containsPoint(path, 308f, 2f))
            assertFalse("$label must exclude bottom-right corner (308, 142)", containsPoint(path, 308f, 142f))
            assertEquals(
                "$label containment at (298, 22) and (298, 122) must match",
                containsPoint(path, 298f, 122f),
                containsPoint(path, 298f, 22f),
            )
        }

        // 71.9px 与 72.0px 之间平滑过渡，无任何跳变
        val sampleXs = floatArrayOf(8f, 24f, 80f, 155f, 230f, 265f, 280f, 288f, 298f, 306f)
        for (x in sampleXs) {
            val spanExact = verticalSpanAt(exactCapsuleRight, x, height)
            val spanSub = verticalSpanAt(subPixelCapsuleRight, x, height)
            assertEquals("Top edge continuity at x=$x", spanExact.first, spanSub.first, 0.35f)
            assertEquals("Bottom edge continuity at x=$x", spanExact.second, spanSub.second, 0.35f)
        }
    }

    @Test
    fun leftCapsuleAndRightCapsuleAreExactHorizontalMirrors() {
        val width = 310f
        val height = 144f
        val rect = Rect(0f, 0f, width, height)

        for (pillR in floatArrayOf(72f, 71.9f)) {
            val rightPill = Path().apply { addG2RoundRect(rect, 24f, pillR, pillR, 24f) }
            val leftPill = Path().apply { addG2RoundRect(rect, pillR, 24f, 24f, pillR) }

            assertClosedBoundedSingleContour("leftPill($pillR)", leftPill, rect)
            assertVerticallySymmetric("leftPill($pillR)", leftPill, width, height)

            // 右侧 r=24 角绝无往回折的凹角：右上与右下对称包含近角点 (302, 10) 与 (302, 134)
            assertTrue("leftPill($pillR) must contain (302, 10)", containsPoint(leftPill, 302f, 10f))
            assertTrue("leftPill($pillR) must contain (302, 134)", containsPoint(leftPill, 302f, 134f))
            assertFalse("leftPill($pillR) must exclude (2, 2)", containsPoint(leftPill, 2f, 2f))
            assertFalse("leftPill($pillR) must exclude (2, 142)", containsPoint(leftPill, 2f, 142f))

            assertHorizontallyMirrored("mirror($pillR)", leftPill, rightPill, width, height)
        }
    }

    @Test
    fun verticalOrientationTopAndBottomCapsulesAreExactVerticalMirrors() {
        val width = 144f
        val height = 310f
        val rect = Rect(0f, 0f, width, height)

        for (pillR in floatArrayOf(72f, 71.9f)) {
            val topPill = Path().apply { addG2RoundRect(rect, pillR, pillR, 24f, 24f) }
            val bottomPill = Path().apply { addG2RoundRect(rect, 24f, 24f, pillR, pillR) }

            assertClosedBoundedSingleContour("topPill($pillR)", topPill, rect)
            assertClosedBoundedSingleContour("bottomPill($pillR)", bottomPill, rect)
            assertHorizontallySymmetric("topPill($pillR)", topPill, width, height)
            assertHorizontallySymmetric("bottomPill($pillR)", bottomPill, width, height)
            assertVerticallyMirrored("verticalMirror($pillR)", topPill, bottomPill, width, height)
        }
    }

    @Test
    fun zeroCornersDistinctCornersAndSmoothingRemainSeamlessClosedAndBounded() {
        data class Case(val w: Float, val h: Float, val tl: Float, val tr: Float, val br: Float, val bl: Float)

        val cases = listOf(
            Case(310f, 144f, 0f, 24f, 72f, 0f),
            Case(310f, 144f, 12f, 28f, 56f, 72f),
            Case(310f, 144f, 24f, 24f, 0f, 0f),
            Case(310f, 144f, 0f, 0f, 24f, 24f),
            Case(144f, 310f, 0f, 72f, 24f, 0f),
            Case(144f, 144f, 0f, 72f, 72f, 0f),
            Case(180f, 144f, 16f, 72f, 71.8f, 36f),
        )
        val smoothings = doubleArrayOf(0.0, 0.25, 0.5, 0.75, 1.0)

        for (c in cases) {
            val rect = Rect(0f, 0f, c.w, c.h)
            val label = "(${c.w}x${c.h}: ${c.tl},${c.tr},${c.br},${c.bl})"

            // 6 参数公开接口
            val segments6 = MochiContinuity.createRoundedRectanglePathSegments(
                c.w.toDouble(),
                c.h.toDouble(),
                c.tl.toDouble(),
                c.tr.toDouble(),
                c.br.toDouble(),
                c.bl.toDouble(),
            )
            assertSeamlessSegments("$label[6-arg]", segments6)

            // 7 参数带 smoothing 接口
            for (s in smoothings) {
                val segs = MochiContinuity.createRoundedRectanglePathSegments(
                    c.w.toDouble(),
                    c.h.toDouble(),
                    c.tl.toDouble(),
                    c.tr.toDouble(),
                    c.br.toDouble(),
                    c.bl.toDouble(),
                    s,
                )
                assertSeamlessSegments("$label[s=$s]", segs)
                val smoothPath = segs.toConvexPath()
                assertClosedBoundedSingleContour("$label[s=$s]", smoothPath, rect)
            }

            val path = Path().apply { addG2RoundRect(rect, c.tl, c.tr, c.br, c.bl) }
            assertClosedBoundedSingleContour(label, path, rect)

            // ContinuousRoundedRectangle(..., MochiContinuity) 同样走修复路径
            val shape = ContinuousRoundedRectangle(
                topStart = c.tl.dp,
                topEnd = c.tr.dp,
                bottomEnd = c.br.dp,
                bottomStart = c.bl.dp,
                continuity = MochiContinuity,
            )
            val shapeOutline = shape.createOutline(Size(c.w, c.h), LayoutDirection.Ltr, Density(1f))
            assertClosedBoundedSingleContour("$label[Shape]", outlineToPath(shapeOutline), rect)
        }

        // 验证 (0, 24, 72, 0) 直角顶点紧贴左上与左下角，右上与右下按各自圆角内缩
        val sharpLeft = Path().apply { addG2RoundRect(Rect(0f, 0f, 310f, 144f), 0f, 24f, 72f, 0f) }
        assertTrue("Sharp TL corner must include (0.5, 0.5)", containsPoint(sharpLeft, 0.5f, 0.5f))
        assertTrue("Sharp BL corner must include (0.5, 143.5)", containsPoint(sharpLeft, 0.5f, 143.5f))
        assertFalse("Rounded TR corner must exclude (309.5, 0.5)", containsPoint(sharpLeft, 309.5f, 0.5f))
        assertFalse("Capsule BR corner must exclude (309.5, 143.5)", containsPoint(sharpLeft, 309.5f, 143.5f))
    }

    @Test
    fun equalCornersMatchUpstreamDefaultContinuity() {
        val sizes = listOf(Size(310f, 144f), Size(144f, 310f), Size(144f, 144f))
        val radii = doubleArrayOf(0.0, 8.0, 24.0, 48.0, 71.9, 72.0)

        for (size in sizes) {
            val w = size.width.toDouble()
            val h = size.height.toDouble()
            for (r in radii) {
                val actual = MochiContinuity.createRoundedRectanglePathSegments(w, h, r, r, r, r)
                val expected = Continuity.Default.createRoundedRectanglePathSegments(w, h, r, r, r, r)
                assertEquals("Segment count for ${size.width}x${size.height} r=$r", expected.size, actual.size)
                for (i in expected.indices) {
                    assertEquals("Segment[$i] for ${size.width}x${size.height} r=$r", expected[i], actual[i])
                }
            }
        }
    }

    @Test
    fun dynamicG2RoundedShapeSmoothAcrossFractionalDensityAndMirrorsInRtl() {
        // 模拟非整数密度屏（2.75x）：48.dp 容器测量后可能差 0.25px~0.5px
        val density = Density(2.75f)
        val size = Size(284f, 132.5f)
        val shape = DynamicG2RoundedShape(8.dp, 24.dp, 24.dp, 8.dp)

        val ltrPath = outlineToPath(shape.createOutline(size, LayoutDirection.Ltr, density))
        val rtlPath = outlineToPath(shape.createOutline(size, LayoutDirection.Rtl, density))

        assertClosedBoundedSingleContour("DynamicG2(Ltr)", ltrPath, Rect(0f, 0f, size.width, size.height))
        assertClosedBoundedSingleContour("DynamicG2(Rtl)", rtlPath, Rect(0f, 0f, size.width, size.height))
        assertVerticallySymmetric("DynamicG2(Ltr)", ltrPath, size.width, size.height)
        assertVerticallySymmetric("DynamicG2(Rtl)", rtlPath, size.width, size.height)
        assertHorizontallyMirrored("DynamicG2(Ltr vs Rtl)", rtlPath, ltrPath, size.width, size.height)
    }

    private fun assertSeamlessSegments(label: String, segments: List<PathSegment>) {
        assertFalse("$label segments must not be empty", segments.isEmpty())
        if (segments.first() is PathSegment.Circle) {
            assertEquals(1, segments.size)
            return
        }
        for (i in segments.indices) {
            val cur = segments[i]
            val next = segments[(i + 1) % segments.size]
            val gap = hypot(cur.to.x - next.from.x, cur.to.y - next.from.y)
            assertTrue(
                "$label discontinuity between seg[$i].to=${cur.to} and seg[${(i + 1) % segments.size}].from=${next.from}: gap=$gap",
                gap < 1e-6,
            )
        }
    }

    private fun assertClosedBoundedSingleContour(label: String, path: Path, expectedBounds: Rect) {
        assertFalse("$label path must not be empty", path.isEmpty)
        val bounds = path.getBounds()
        assertEquals("$label bounds.left", expectedBounds.left, bounds.left, 0.05f)
        assertEquals("$label bounds.top", expectedBounds.top, bounds.top, 0.05f)
        assertEquals("$label bounds.right", expectedBounds.right, bounds.right, 0.05f)
        assertEquals("$label bounds.bottom", expectedBounds.bottom, bounds.bottom, 0.05f)

        val measure = PathMeasure(path.asAndroidPath(), false)
        assertTrue("$label contour must be closed", measure.isClosed)
        assertTrue("$label contour length must be > 0", measure.length > 0f)
        val pos = FloatArray(2)
        val tan = FloatArray(2)
        val steps = 32
        for (i in 0..steps) {
            val d = measure.length * i / steps.toFloat()
            assertTrue(measure.getPosTan(d, pos, tan))
            assertTrue("$label finite pos", pos[0].isFinite() && pos[1].isFinite())
            assertTrue("$label finite tan", tan[0].isFinite() && tan[1].isFinite())
        }
        assertFalse("$label must have a single contour", measure.nextContour())
    }

    private fun assertVerticallySymmetric(label: String, path: Path, width: Float, height: Float) {
        val mirrored = mirrorPath(path, sx = 1f, sy = -1f, px = width * 0.5f, py = height * 0.5f)
        assertPathsCoincideVertical("$label(verticalSymmetry)", path, mirrored, width, height)
    }

    private fun assertHorizontallySymmetric(label: String, path: Path, width: Float, height: Float) {
        val mirrored = mirrorPath(path, sx = -1f, sy = 1f, px = width * 0.5f, py = height * 0.5f)
        assertPathsCoincideHorizontal("$label(horizontalSymmetry)", path, mirrored, width, height)
    }

    private fun assertHorizontallyMirrored(label: String, leftPath: Path, rightPath: Path, width: Float, height: Float) {
        val mirroredRight = mirrorPath(rightPath, sx = -1f, sy = 1f, px = width * 0.5f, py = height * 0.5f)
        assertPathsCoincideVertical(label, leftPath, mirroredRight, width, height)
    }

    private fun assertVerticallyMirrored(label: String, topPath: Path, bottomPath: Path, width: Float, height: Float) {
        val mirroredBottom = mirrorPath(bottomPath, sx = 1f, sy = -1f, px = width * 0.5f, py = height * 0.5f)
        assertPathsCoincideHorizontal(label, topPath, mirroredBottom, width, height)
    }

    private fun assertPathsCoincideVertical(label: String, a: Path, b: Path, width: Float, height: Float) {
        val slices = 24
        for (i in 1 until slices) {
            val x = width * i / slices.toFloat()
            val spanA = verticalSpanAt(a, x, height)
            val spanB = verticalSpanAt(b, x, height)
            assertEquals("$label top mismatch at x=$x", spanA.first, spanB.first, 0.15f)
            assertEquals("$label bottom mismatch at x=$x", spanA.second, spanB.second, 0.15f)
        }
    }

    private fun assertPathsCoincideHorizontal(label: String, a: Path, b: Path, width: Float, height: Float) {
        val slices = 24
        for (i in 1 until slices) {
            val y = height * i / slices.toFloat()
            val spanA = horizontalSpanAt(a, y, width)
            val spanB = horizontalSpanAt(b, y, width)
            assertEquals("$label left mismatch at y=$y", spanA.first, spanB.first, 0.15f)
            assertEquals("$label right mismatch at y=$y", spanA.second, spanB.second, 0.15f)
        }
    }

    private fun verticalSpanAt(path: Path, x: Float, height: Float): Pair<Float, Float> {
        val probe = Path().apply { addRect(Rect(x - 0.02f, -1f, x + 0.02f, height + 1f)) }
        val hit = Path().apply { op(path, probe, PathOperation.Intersect) }
        assertFalse("Vertical slice at x=$x must intersect path", hit.isEmpty)
        val b = hit.getBounds()
        return b.top to b.bottom
    }

    private fun horizontalSpanAt(path: Path, y: Float, width: Float): Pair<Float, Float> {
        val probe = Path().apply { addRect(Rect(-1f, y - 0.02f, width + 1f, y + 0.02f)) }
        val hit = Path().apply { op(path, probe, PathOperation.Intersect) }
        assertFalse("Horizontal slice at y=$y must intersect path", hit.isEmpty)
        val b = hit.getBounds()
        return b.left to b.right
    }

    private fun containsPoint(path: Path, x: Float, y: Float): Boolean {
        val probe = Path().apply { addRect(Rect(x - 0.02f, y - 0.02f, x + 0.02f, y + 0.02f)) }
        val hit = Path().apply { op(path, probe, PathOperation.Intersect) }
        return !hit.isEmpty && abs(hit.getBounds().width) > 0.005f && abs(hit.getBounds().height) > 0.005f
    }

    private fun mirrorPath(source: Path, sx: Float, sy: Float, px: Float, py: Float): Path {
        val out = Path()
        val matrix = Matrix().apply { setScale(sx, sy, px, py) }
        source.asAndroidPath().transform(matrix, out.asAndroidPath())
        return out
    }

    private fun outlineToPath(outline: Outline): Path = when (outline) {
        is Outline.Generic -> outline.path
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
    }
}
