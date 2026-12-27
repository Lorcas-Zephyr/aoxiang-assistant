// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlCaptureTest {
    @get:Rule val rule = createComposeRule()

    private fun withLayer(check: (GraphicsLayer) -> Unit) {
        lateinit var context: GraphicsContext
        rule.setContent { context = LocalGraphicsContext.current }
        rule.runOnIdle {
            val layer = context.createGraphicsLayer()
            try {
                check(layer)
            } finally {
                GlRenderer.release()
                context.releaseGraphicsLayer(layer)
            }
        }
    }

    @Test
    fun samplesCurrentFrameAcrossResizeAndRelease() {
        withLayer { layer ->
            assertTrue(GlRenderer.supported())
            val sizes = listOf(32, 64, 24, 24, 24, 48)
            for ((index, size) in sizes.withIndex()) {
                if (index == 4) {
                    GlRenderer.release()
                    GlRenderer.release()
                }
                val color = if (index % 2 == 0) Color.Red else Color.Blue
                layer.record(Density(1f), LayoutDirection.Ltr, IntSize(size, size)) {
                    drawRect(color, size = Size(size * 0.5f, size * 0.5f))
                }
                val result = checkNotNull(renderGlBlur(layer, 1f, 1f, 1f, TileMode.Clamp))
                try {
                    assertEquals("frame $index", color.toArgb(), result.getPixel(4, 4))
                    assertEquals(0, result.getPixel(size - 4, 4))
                    assertEquals(0, result.getPixel(4, size - 4))
                } finally {
                    result.recycle()
                }
            }
        }
    }

    @Test
    fun sharedFrostRefreshesAfterSourceChangeAndRelease() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        withLayer { layer ->
            fun draw(color: Color) {
                layer.record(Density(1f), LayoutDirection.Ltr, IntSize(64, 64)) { drawRect(color) }
            }
            fun blur(epoch: Int) = checkNotNull(GlRenderer.frosted(layer, 2f, epoch, hardware = false))
            draw(Color.Red)
            val first = blur(1)
            assertSame(first, blur(1))
            draw(Color.Blue)
            assertEquals(Color.Blue.toArgb(), blur(2).getPixel(32, 32))
            GlRenderer.release()
            draw(Color.Green)
            assertEquals(Color.Green.toArgb(), blur(2).getPixel(32, 32))
            assertEquals(Color.Red.toArgb(), first.getPixel(32, 32))
        }
    }

    @Test
    fun pixelPackOrHardwareFallbackKeepsTheCurrentFrame() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        withLayer { layer ->
            for ((index, w) in listOf(48, 128, 32, 32, 48).withIndex()) {
                val color = if (index % 2 == 0) Color.Blue else Color.Red
                layer.record(Density(1f), LayoutDirection.Ltr, IntSize(w, 64)) {
                    drawRect(color, size = Size(w * 0.5f, 32f))
                }
                val frame = checkNotNull(
                    renderGlBlur(layer, 1f, 1f, 1f, TileMode.Clamp, hardwareOutput = true, allowPixelPack = true),
                )
                try {
                    Log.i("MochiGL", "Pixel pack frame $index: ${frame.config}")
                    val pixels = checkNotNull(frame.copy(Bitmap.Config.ARGB_8888, false))
                    try {
                        assertEquals(color.toArgb(), pixels.getPixel(4, 4))
                        assertEquals(0, pixels.getPixel(w - 4, 4))
                        assertEquals(0, pixels.getPixel(4, 60))
                    } finally {
                        pixels.recycle()
                    }
                } finally {
                    frame.recycle()
                }
            }
        }
    }

    @Test
    fun hardwareFramesKeepTheirPixelsAfterReuseEvictionAndStop() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val frames = mutableListOf<Bitmap>()
        try {
            withLayer { layer ->
                val sizes = listOf(32, 32, 32, 32, 36, 40, 44, 48, 52, 56, 32)
                for ((index, w) in sizes.withIndex()) {
                    val color = if (index % 2 == 0) Color.Red else Color.Blue
                    layer.record(Density(1f), LayoutDirection.Ltr, IntSize(w, 48)) {
                        drawRect(color, size = Size(w * 0.5f, 24f))
                    }
                    val frame = checkNotNull(renderGlBlur(layer, 1f, 1f, 1f, TileMode.Clamp, hardwareOutput = true))
                    frames.add(frame)
                    assertEquals(Bitmap.Config.HARDWARE, frame.config)
                    assertEquals(w, frame.width)
                }
            }
            // 显示列表可能在渲染器释放之后才真正消费这一帧。
            for ((index, frame) in frames.withIndex()) {
                val pixels = checkNotNull(frame.copy(Bitmap.Config.ARGB_8888, false))
                try {
                    val expected = if (index % 2 == 0) Color.Red else Color.Blue
                    assertEquals("frame $index", expected.toArgb(), pixels.getPixel(5, 5))
                    assertEquals(0, pixels.getPixel(frame.width - 5, 5))
                    assertEquals(0, pixels.getPixel(5, 42))
                } finally {
                    pixels.recycle()
                }
            }
        } finally {
            frames.forEach { it.recycle() }
        }
    }

    @Test
    fun compareHardwareBitmapOnSoftwareAndHardwareCanvas() {
        assumeTrue(Build.VERSION.SDK_INT >= 26)
        withLayer { layer ->
            val ref = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            ref.eraseColor(Color.Green.toArgb())
            val bitmap = checkNotNull(ref.copy(Bitmap.Config.HARDWARE, false))
            ref.recycle()
            try {
                layer.record(Density(1f), LayoutDirection.Ltr, IntSize(32, 32)) {
                    drawImage(bitmap.asImageBitmap())
                }
                val software = runCatching { layer.softwareCopy() }
                val failure = software.exceptionOrNull()
                if (failure != null) {
                    Log.i("MochiGL", "SDK ${Build.VERSION.SDK_INT}, software canvas: $failure")
                    assertTrue(failure is RuntimeException && failure.message.orEmpty().contains("hardware", ignoreCase = true))
                } else {
                    val copy = software.getOrThrow()
                    val pixel = copy.getPixel(16, 16)
                    copy.recycle()
                    Log.i("MochiGL", "SDK ${Build.VERSION.SDK_INT}, software canvas: 0x${pixel.toUInt().toString(16)}")
                    assertEquals(Color.Green.toArgb(), pixel)
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    val result = checkNotNull(renderGlBlur(layer, 1f, 1f, 1f, TileMode.Clamp))
                    try {
                        assertEquals(Color.Green.toArgb(), result.getPixel(16, 16))
                    } finally {
                        result.recycle()
                    }
                }
            } finally {
                bitmap.recycle()
            }
        }
    }
}
