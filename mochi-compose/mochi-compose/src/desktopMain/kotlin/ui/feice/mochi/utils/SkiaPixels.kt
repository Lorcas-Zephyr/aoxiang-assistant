// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.skiaCanvas
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

internal fun Canvas.writeArgb(pixels: IntArray, width: Int, height: Int) {
    // readPixels 返回未预乘的 ARGB。整块写回，让 Skia 按目标位图的通道顺序和透明度格式转换。
    val bytes = ByteBuffer.allocate(pixels.size * 4).order(ByteOrder.LITTLE_ENDIAN)
    bytes.asIntBuffer().put(pixels)
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL, ColorSpace.sRGB)
    Bitmap().use { buffer ->
        check(buffer.installPixels(info, bytes.array(), width * 4))
        check(skiaCanvas.writePixels(buffer, 0, 0))
    }
}
