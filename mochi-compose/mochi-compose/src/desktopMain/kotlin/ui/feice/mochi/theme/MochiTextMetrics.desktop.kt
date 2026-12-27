// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.ui.text.platform.FontLoadResult
import org.jetbrains.skia.Font

internal actual fun measureCapHeight(typeface: Any, em: Float): Float {
    val face = (typeface as? FontLoadResult)?.typeface ?: return em * 0.7f
    return Font(face, em).use { font ->
        font.metrics.capHeight.takeIf { it > 0f } ?: em * 0.7f
    }
}
