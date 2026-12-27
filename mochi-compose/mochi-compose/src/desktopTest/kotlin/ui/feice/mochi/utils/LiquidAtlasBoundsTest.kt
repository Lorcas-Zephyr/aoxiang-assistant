// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.junit.Assert.assertEquals
import org.junit.Test

class LiquidAtlasBoundsTest {
    @Test
    fun clippedSheetStillSamplesSecondAtlasRow() {
        val atlas = LiquidAtlasBounds().apply {
            update("uBackSize", floatArrayOf(160f, 96f))
            update("uMaxLod", floatArrayOf(2f))
            update("uFinishW", floatArrayOf(240f))
            update("uFinishH", floatArrayOf(180f))
        }
        val source = "uniform shader child; half4 main(float2 p) { return child.eval(float2(75.5, 123.5)); }"
        val filter = RuntimeEffect.makeForShader(source).use { effect ->
            RuntimeShaderBuilder(effect).use { builder ->
                atlas.input().use { ImageFilter.makeRuntimeShader(builder, "child", it) }
            }
        }
        filter.use {
            assertEquals(Color.RED, sample(filter, 240, 180))
            assertEquals(Color.RED, sample(filter, 240, 60))
            assertEquals(Color.RED, sample(filter, 60, 60, left = 165f))
        }
    }

    private fun sample(filter: ImageFilter, width: Int, height: Int, left: Float = 0f): Int = Bitmap().use { bitmap ->
        check(bitmap.allocN32Pixels(width, height))
        Canvas(bitmap).use { canvas ->
            canvas.clear(Color.BLUE)
            canvas.translate(-left, 0f)
            Paint().use { paint ->
                paint.imageFilter = filter
                canvas.saveLayer(0f, 0f, 240f, 180f, paint)
                paint.imageFilter = null
                paint.color = Color.RED
                // 第一级缩小图在原图下方，隔 2px。面板只露出顶部时，整块红色都在视口外。
                canvas.drawRect(0f, 98f, 80f, 146f, paint)
                canvas.restore()
            }
        }
        bitmap.getColor(20, 20)
    }
}
