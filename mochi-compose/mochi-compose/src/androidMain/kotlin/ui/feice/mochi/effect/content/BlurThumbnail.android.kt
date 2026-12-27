// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap

internal actual fun scaledThumbnail(source: ImageBitmap, width: Int, height: Int, blur: (IntArray) -> Unit): ImageBitmap {
    val original = source.asAndroidBitmap()
    val software = if (Build.VERSION.SDK_INT >= 26 && original.config == Bitmap.Config.HARDWARE) {
        original.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        original
    }
    val scaled = Bitmap.createScaledBitmap(software, width, height, true)
    if (software !== original && software !== scaled) software.recycle()
    // 同尺寸缩放可能直接返回原图，不能改写或回收调用方持有的位图。
    val work = if (scaled === original || scaled.config != Bitmap.Config.ARGB_8888 || !scaled.isMutable) {
        scaled.copy(Bitmap.Config.ARGB_8888, true).also { if (scaled !== original && scaled !== it) scaled.recycle() }
    } else {
        scaled
    }
    val pixels = IntArray(width * height)
    work.getPixels(pixels, 0, width, 0, 0, width, height)
    blur(pixels)
    work.setPixels(pixels, 0, width, 0, 0, width, height)
    return work.asImageBitmap()
}
