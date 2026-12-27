// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asSkiaBitmap
import java.io.InputStream

internal object DesktopIconAssets : IconAssets {
    override fun open(path: String): InputStream =
        checkNotNull(javaClass.classLoader.getResourceAsStream(path)) { "找不到 mochi-icons 资源 $path" }
}

@Composable
internal actual fun currentIconAssets(): IconAssets = DesktopIconAssets

@Composable
internal actual fun isIconDebuggable(): Boolean = false

internal actual class CentroidMask actual constructor(size: Int) {
    private val image = ImageBitmap(size, size, ImageBitmapConfig.Alpha8)
    private val bitmap = image.asSkiaBitmap()
    actual val canvas: Canvas = Canvas(image)
    actual val rowBytes: Int = bitmap.rowBytes

    actual fun clear() {
        bitmap.erase(0)
    }

    actual fun readAlpha(): ByteArray = checkNotNull(bitmap.readPixels(bitmap.imageInfo, rowBytes, 0, 0))
}
