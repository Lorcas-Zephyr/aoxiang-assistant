// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages.vibrancy

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalResources

@Composable
internal fun rememberPhotoDecoder(): PhotoDecoder {
    val resources = LocalResources.current
    val width = resources.displayMetrics.widthPixels.coerceAtLeast(1)
    return remember(resources, width) { PhotoDecoder(resources, width) }
}

internal class PhotoDecoder(private val resources: Resources, private val targetWidth: Int) {
    fun decode(@DrawableRes res: Int): ImageBitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, res, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetWidth) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeResource(resources, res, opts).asImageBitmap()
    }

    fun preview(@DrawableRes res: Int, width: Int? = null): ImageBitmap {
        val src = BitmapFactory.decodeResource(resources, res, BitmapFactory.Options().apply { inSampleSize = 8 })
        if (width == null) return src.asImageBitmap()
        val height = (src.height * width / src.width).coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, width, height, true)
        if (scaled !== src) src.recycle()
        return scaled.asImageBitmap()
    }
}

internal fun photoBitmap(pixels: IntArray, width: Int, height: Int): ImageBitmap =
    Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
