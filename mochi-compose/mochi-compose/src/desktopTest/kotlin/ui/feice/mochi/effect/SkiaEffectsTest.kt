// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.skiaImageFilter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.EDIT_MENU_LENS_AGSL
import ui.feice.mochi.basic.HIGH_FIELD_AGSL
import ui.feice.mochi.basic.menu.DISPLACEMENT_AGSL
import ui.feice.mochi.effect.content.REVEAL_HOLE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FACE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FINISH_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_SOLID_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_BODY_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_FILL_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_SINGLE_PASS_AGSL
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballRenderer
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.shadow.DUAL_ROUND_RECT_SHADOW_AGSL
import ui.feice.mochi.effect.shadow.ROUND_RECT_SHADOW_AGSL
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.saturatedBlur

class SkiaEffectsTest {
    @Test
    fun sharedProgramsCompileOnSkia() {
        for (source in listOf(
            LIQUID_DOWN_AGSL,
            LIQUID_FACE_AGSL,
            LIQUID_FINISH_AGSL,
            LIQUID_COMBINED_AGSL,
            LIQUID_SOLID_AGSL,
            MOCHI_AGSL,
            MOCHI_BODY_AGSL,
            MOCHI_FILL_AGSL,
            MOCHI_SINGLE_PASS_AGSL,
            EDIT_MENU_LENS_AGSL,
            DISPLACEMENT_AGSL,
            HIGH_FIELD_AGSL,
            ROUND_RECT_SHADOW_AGSL,
            DUAL_ROUND_RECT_SHADOW_AGSL,
            REVEAL_HOLE_AGSL,
        )) {
            val program = MochiRuntimeShader(source)
            if ("uniform shader content;" in source) {
                program.renderEffect("content")
            }
        }
        saturatedBlur(3f, 4f, 1.28f)
    }

    @Test
    fun glassDownsampleReadsAdjacentPixels() {
        val program = MochiRuntimeShader(LIQUID_DOWN_AGSL)
        program.setFloatUniform("uValid", 23.5f, 23.5f)
        val image = ImageBitmap(24, 24)
        val blur = program.renderEffect("content")
        org.jetbrains.skia.Canvas(image.asSkiaBitmap()).use { canvas ->
            org.jetbrains.skia.Paint().use { paint ->
                paint.color = org.jetbrains.skia.Color.RED
                paint.imageFilter = blur.skiaImageFilter
                canvas.drawRect(org.jetbrains.skia.Rect.makeXYWH(5f, 5f, 12f, 12f), paint)
            }
        }
        val pixels = image.toPixelMap()
        assertTrue(pixels[10, 10].alpha > 0.99f)
        assertTrue(pixels[5, 10].alpha in 0.5f..0.95f)
        assertTrue(pixels[0, 0].alpha == 0f)
    }

    @Test
    fun metaballJoinsAndUpdatesColorBetweenFrames() {
        assertTrue(MochiGraphics.shaders)
        val renderer = MochiMetaballRenderer()
        val frame = MochiMetaballFrame(
            MochiBlob(Rect(4f, 4f, 44f, 44f), 20f),
            MochiBlob(Rect(48f, 4f, 88f, 44f), 20f),
            fuse = 24f,
        )
        for (color in listOf(Color.Red, Color.Blue)) {
            val image = ImageBitmap(92, 48)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(92f, 48f)) {
                drawMochiMetaball(renderer, frame, MochiMetaballColors(color, color, Color.Transparent))
            }
            val pixels = image.toPixelMap()
            assertTrue(pixels[0, 0].alpha < 0.01f)
            assertTrue(pixels[46, 24].alpha > 0.8f)
            assertTrue(pixels[24, 24] == color)
        }
    }
}
