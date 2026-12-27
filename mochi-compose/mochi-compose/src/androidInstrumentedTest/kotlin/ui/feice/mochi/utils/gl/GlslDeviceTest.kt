// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.EGL14 as Egl
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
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
import ui.feice.mochi.effect.shadow.DUAL_ROUND_RECT_SHADOW_AGSL
import ui.feice.mochi.effect.shadow.ROUND_RECT_SHADOW_AGSL

@RunWith(AndroidJUnit4::class)
class GlslDeviceTest {
    @After
    fun releaseGl() {
        GlRenderer.release()
    }

    @Test
    fun recompilesAfterRepeatedRelease() {
        GlRenderer.compile(LIQUID_DOWN_AGSL)
        GlRenderer.release()
        GlRenderer.release()
        GlRenderer.compile(LIQUID_DOWN_AGSL)
    }

    @Test
    fun failedShaderFallsBackWithoutLosingTheHostContext() {
        GlLifetime().use { owner ->
            GlContext(owner).current {
                val host = Egl.eglGetCurrentContext()
                val surface = Egl.eglGetCurrentSurface(Egl.EGL_DRAW)
                repeat(2) {
                    assertNull(GlRenderer.render("bad shader", emptyMap(), emptyMap(), 12, 12, 0f, 0f))
                }
                GlRenderer.compile(LIQUID_DOWN_AGSL)
                assertEquals(host, Egl.eglGetCurrentContext())
                assertEquals(surface, Egl.eglGetCurrentSurface(Egl.EGL_DRAW))
            }
        }
    }

    @Test
    fun outputMatchesSoftwareAndKeepsTheDirectCacheSeparate() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val source = """
            half4 main(float2 coord) {
                return coord.x < 10.0 && coord.y < 6.0 ? half4(1, 0, 0, 1) : half4(0);
            }
        """
        fun frame(hardware: Boolean) =
            checkNotNull(GlRenderer.render(source, emptyMap(), emptyMap(), 24, 20, 6f, 2f, hardwareOutput = hardware))
        val hw = frame(true)
        assertSame(hw, frame(true))
        val sw = frame(false)
        val pixels = checkNotNull(hw.copy(Bitmap.Config.ARGB_8888, false))
        try {
            assertEquals(Bitmap.Config.HARDWARE, hw.config)
            assertEquals(Color.RED, sw.getPixel(3, 3))
            assertEquals(Color.TRANSPARENT, sw.getPixel(3, 4))
            assertEquals(Color.TRANSPARENT, sw.getPixel(4, 3))
            assertTrue(pixels.sameAs(sw))
        } finally {
            pixels.recycle()
        }
    }

    @Test
    fun losingTheCurrentContextRebuildsAllObjectsOnTheNextDraw() {
        val lostContext = object : AbstractMap<String, FloatArray>() {
            override val entries: Set<Map.Entry<String, FloatArray>>
                get() {
                    // 只解绑测试线程上当前渲染器的上下文，模拟上传参数时驱动报错。
                    val display = Egl.eglGetCurrentDisplay()
                    assertTrue(Egl.eglMakeCurrent(display, Egl.EGL_NO_SURFACE, Egl.EGL_NO_SURFACE, Egl.EGL_NO_CONTEXT))
                    error("EGL_CONTEXT_LOST")
                }
        }
        checkRecovery(lostContext, restart = false)
    }

    @Test
    fun memoryPressureDropsTheFrameAndAllowsRestart() {
        val oom = object : AbstractMap<String, FloatArray>() {
            override val entries: Set<Map.Entry<String, FloatArray>>
                get() = throw OutOfMemoryError("uniform upload")
        }
        checkRecovery(oom, restart = true)
    }

    private fun checkRecovery(fault: Map<String, FloatArray>, restart: Boolean) {
        val input = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888)
        try {
            input.eraseColor(Color.GREEN)
            fun render(values: Map<String, FloatArray>) =
                GlRenderer.render(GAUSSIAN_BLUR_SOURCE, values, emptyMap(), 12, 12, 0f, 0f, input = input)
            assertNull(render(fault))
            if (restart) GlRenderer.release()
            val result = checkNotNull(render(blurUniforms(0f, horizontal = false, saturation = 1f)))
            try {
                assertEquals(Color.GREEN, result.getPixel(2, 2))
            } finally {
                result.recycle()
            }
        } finally {
            input.recycle()
        }
    }

    @Test
    fun compileAndLinkProgramsOnDriver() {
        listOf(
            EDIT_MENU_LENS_AGSL,
            HIGH_FIELD_AGSL,
            DISPLACEMENT_AGSL,
            REVEAL_HOLE_AGSL,
            LIQUID_COMBINED_AGSL,
            LIQUID_DOWN_AGSL,
            LIQUID_FACE_AGSL,
            LIQUID_FINISH_AGSL,
            LIQUID_SOLID_AGSL,
            MOCHI_AGSL,
            MOCHI_BODY_AGSL,
            MOCHI_FILL_AGSL,
            MOCHI_SINGLE_PASS_AGSL,
            DUAL_ROUND_RECT_SHADOW_AGSL,
            ROUND_RECT_SHADOW_AGSL,
            GAUSSIAN_BLUR_SOURCE,
        ).forEach { GlRenderer.compile(it) }
    }

    @Test
    fun blurReadsCurrentInputAndPreservesTopLeft() {
        val bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        for (color in listOf(Color.RED, Color.BLUE)) {
            bitmap.eraseColor(Color.TRANSPARENT)
            for (x in 0..11) {
                for (y in 0..11) bitmap.setPixel(x, y, color)
            }
            val result = checkNotNull(
                GlRenderer.render(
                    GAUSSIAN_BLUR_SOURCE,
                    blurUniforms(2f, horizontal = true, saturation = 1f),
                    mapOf("uEdge" to 0),
                    24,
                    24,
                    0f,
                    0f,
                    input = bitmap,
                    secondFloats = blurUniforms(2f, horizontal = false, saturation = 1f),
                ),
            )
            assertEquals(color, result.getPixel(0, 0))
            assertTrue(Color.alpha(result.getPixel(12, 5)) in 50..120)
            assertTrue(Color.alpha(result.getPixel(5, 12)) in 50..120)
            assertEquals(Color.TRANSPARENT, result.getPixel(0, 23))
            result.recycle()
        }
        bitmap.recycle()
    }
}
