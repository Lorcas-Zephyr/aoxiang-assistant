// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages.vibrancy

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import ui.feice.mochi.demo.demoPhotoBytes

@Composable
internal fun rememberPhotoDecoder(): PhotoDecoder = PhotoDecoder

internal object PhotoDecoder {
    // 照片原宽只有 1080 像素。保留原图，拖大窗口时无需再解码。
    suspend fun decode(res: Int): ImageBitmap = Image.makeFromEncoded(demoPhotoBytes(res)).use { it.toComposeImageBitmap() }

    suspend fun preview(res: Int, width: Int? = null): ImageBitmap = Data.makeFromBytes(demoPhotoBytes(res)).use { data ->
        Codec.makeFromData(data).use { codec ->
            val w = width ?: (codec.width / 8).coerceAtLeast(1)
            val h = (codec.height * w / codec.width).coerceAtLeast(1)
            ImageBitmap(w, h).also { codec.readPixels(it.asSkiaBitmap()) }
        }
    }
}

internal fun photoBitmap(pixels: IntArray, width: Int, height: Int): ImageBitmap {
    val bytes = ByteBuffer.allocate(pixels.size * 4).order(ByteOrder.LITTLE_ENDIAN)
    bytes.asIntBuffer().put(pixels)
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE, ColorSpace.sRGB)
    val bitmap = Bitmap()
    check(bitmap.installPixels(info, bytes.array(), width * 4))
    return bitmap.setImmutable().asComposeImageBitmap()
}
