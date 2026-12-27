// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

internal actual class FlyTexture actual constructor(actual val image: ImageBitmap) {
    private val bitmap = image.asAndroidBitmap()

    actual fun drawMesh(canvas: Canvas, verts: FloatArray, paint: Paint) {
        canvas.nativeCanvas.drawBitmapMesh(bitmap, FlyMeshCols, FlyMeshRows, verts, 0, null, 0, paint.asFrameworkPaint())
    }
}

internal actual fun blurFlyText(image: ImageBitmap, color: Color, sw: Int, sh: Int, radius: Float): ImageBitmap {
    val sharp = image.asAndroidBitmap()
    val small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(small).apply {
        scale(sw / image.width.toFloat(), sh / image.height.toFloat())
        drawBitmap(sharp, 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    }
    val offset = IntArray(2)
    val mask = small.extractAlpha(
        android.graphics.Paint().apply {
            maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
        },
        offset,
    )
    small.recycle()
    val blurred = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
    // 遮罩里已经带了字的透明度，上色时用不透明的同色，免得透明度乘两遍
    val ink = android.graphics.Paint().apply { this.color = color.copy(alpha = 1f).toArgb() }
    android.graphics.Canvas(blurred).drawBitmap(mask, offset[0].toFloat(), offset[1].toFloat(), ink)
    mask.recycle()
    return blurred.asImageBitmap()
}
