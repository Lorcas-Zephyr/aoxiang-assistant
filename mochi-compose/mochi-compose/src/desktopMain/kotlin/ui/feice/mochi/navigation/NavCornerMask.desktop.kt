// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path

internal actual fun rasterizeCornerMask(width: Int, height: Int, path: Path): ImageBitmap {
    val mask = ImageBitmap(width, height, ImageBitmapConfig.Alpha8)
    Canvas(mask).drawPath(
        path,
        Paint().apply {
            isAntiAlias = true
            color = Color.White
        },
    )
    return mask
}
