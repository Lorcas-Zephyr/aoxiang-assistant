// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap

internal actual fun rasterizeCornerMask(width: Int, height: Int, path: Path): ImageBitmap {
    // 使用 3 参数 Bitmap.createBitmap(..., ALPHA_8)，避免 Compose ImageBitmap 传入非空 SRGB ColorSpace 导致底层返回 null NPE
    val androidBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    Canvas(androidBitmap).drawPath(path.asAndroidPath(), MaskFillPaint)
    return androidBitmap.asImageBitmap()
}

private val MaskFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = Color.WHITE
}
