// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface

private val sharedBoundsPaint = Paint()
private val sharedBoundsRect = Rect()

internal actual fun measureCapHeight(typeface: Any, em: Float): Float = synchronized(sharedBoundsPaint) {
    sharedBoundsPaint.typeface = typeface as? Typeface
    sharedBoundsPaint.textSize = em
    sharedBoundsPaint.getTextBounds("H", 0, 1, sharedBoundsRect)
    sharedBoundsPaint.typeface = null
    if (sharedBoundsRect.height() > 0) -sharedBoundsRect.top.toFloat() else em * 0.7f
}
