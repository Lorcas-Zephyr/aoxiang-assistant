// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.nio.ByteBuffer

internal fun Context.iconAssets(): IconAssets = IconAssets { path -> applicationContext.assets.open(path) }

@Composable
internal actual fun currentIconAssets(): IconAssets {
    val context = LocalContext.current
    return remember(context) { context.iconAssets() }
}

@Composable
internal actual fun isIconDebuggable(): Boolean = LocalContext.current.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

internal actual class CentroidMask actual constructor(size: Int) {
    private val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ALPHA_8)
    private val buffer = ByteBuffer.allocate(bitmap.byteCount)
    actual val canvas: Canvas = Canvas(bitmap.asImageBitmap())
    actual val rowBytes: Int = bitmap.rowBytes

    actual fun clear() {
        bitmap.eraseColor(0)
    }

    actual fun readAlpha(): ByteArray {
        buffer.rewind()
        bitmap.copyPixelsToBuffer(buffer)
        return buffer.array()
    }
}
