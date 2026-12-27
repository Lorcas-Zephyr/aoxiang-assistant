// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.metaball

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.SheetSurfaceClipCache
import ui.feice.mochi.basic.menu.PanelClipShapeCache
import ui.feice.mochi.renderHardwareBitmap
import ui.feice.mochi.shape.G2PathCache

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MetaballCornerTest {
    private fun pixels(draw: DrawScope.() -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(520, 200, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(520f, 200f), draw)
        return bitmap
    }

    @Test
    fun menuAndSheetMotionClipsMatchRestingG2Geometry() {
        val menu = PanelClipShapeCache()
        val sheet = SheetSurfaceClipCache()
        fun clip(shape: Shape) = pixels {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawPath((outline as Outline.Generic).path, Color.White)
        }
        for (moving in listOf(false, true, true, false)) {
            val r = if (moving) 48f else 60f
            val rect = Rect(0f, 0f, 520f - r, 200f)
            val expected = pixels { drawPath(G2PathCache().get(rect, r, 1f), Color.White) }
            assertTrue(expected.sameAs(clip(menu.get(rect, r, 1f, fast = moving))))
            assertTrue(expected.sameAs(clip(sheet.get(0f, 0f, rect.right, rect.bottom, r, r, r, r, fast = moving))))
        }
    }

    @Test
    fun formingANeckDoesNotReplaceTheOuterShouldersOfOpaqueCapsules() {
        val a = MochiBlob(Rect(8f, 16f, 258f, 184f), 84f)
        val b = MochiBlob(Rect(262f, 16f, 512f, 184f), 84f)
        val renderer = MochiMetaballRenderer()
        val colors = MochiMetaballColors(Color.White, Color.White, Color.Transparent)
        fun render(fuse: Float) = renderHardwareBitmap(520, 200) { canvas ->
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(canvas), Size(520f, 200f)) {
                drawMochiMetaball(renderer, MochiMetaballFrame(a, b, fuse), colors)
            }
        }
        val separate = render(0f)
        val joined = render(40f)
        assertTrue("The neck must bridge the gap", joined.getPixel(260, 100) != separate.getPixel(260, 100))
        for (x in listOf(0, 392)) {
            val before = Bitmap.createBitmap(separate, x, 0, 128, 200)
            val after = Bitmap.createBitmap(joined, x, 0, 128, 200)
            assertTrue("Fusion changed the outside edge at x=$x", before.sameAs(after))
        }
    }

    @Test
    fun changedGeometryUsesTheSameG2ContourAsTheFirstAndRestingFrames() {
        val a = MochiBlob(Rect(8f, 8f, 240f, 186f), 61f)
        val b = MochiBlob(Rect(266f, 12f, 512f, 180f), 54f)
        val frame = MochiMetaballFrame(a, b, fuse = 0f)
        val cases = listOf(Color.White to Color.Transparent, Color.Transparent to Color.White, Color.White to Color.White)
        for ((left, right) in cases) {
            val renderer = MochiMetaballRenderer()
            val colors = MochiMetaballColors(left, right, Color.Transparent)
            fun render(f: MochiMetaballFrame) = pixels { drawMochiMetaball(renderer, f, colors) }
            fun reference(smoothing: Float) = pixels {
                if (left != Color.Transparent) drawPath(G2PathCache().get(a.rect, a.cornerRadius, smoothing), left)
                if (right != Color.Transparent) drawPath(G2PathCache().get(b.rect, b.cornerRadius, smoothing), right)
            }
            val expected = reference(1f)
            assertFalse("Test geometry must distinguish a circular arc from G2", expected.sameAs(reference(0f)))
            assertTrue(expected.sameAs(render(frame)))
            render(MochiMetaballFrame(MochiBlob(Rect(0f, 0f, 220f, 160f), 20f), b, fuse = 0f))
            assertTrue("Moving contour changed for $colors", expected.sameAs(render(frame)))
            assertTrue(expected.sameAs(render(frame)))
        }
    }
}
