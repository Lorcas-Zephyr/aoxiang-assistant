// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import ui.feice.mochi.utils.writeArgb

@Composable
internal actual fun currentLocale(): Locale = Locale.getDefault()

@Composable
internal actual fun rememberIs24HourFormat(): Boolean {
    val pattern = (currentTimeFormatter() as? SimpleDateFormat)?.toPattern().orEmpty()
    return 'H' in pattern || 'k' in pattern
}

@Composable
internal actual fun currentTimeFormatter(): DateFormat {
    val locale = currentLocale()
    return remember(locale) { DateFormat.getTimeInstance(DateFormat.SHORT, locale) }
}

internal actual fun datePattern(locale: Locale, skeleton: String): String {
    val date = DateFormat.getDateInstance(DateFormat.SHORT, locale)
    val pattern = (date as? SimpleDateFormat)?.toPattern() ?: "y/M/d"
    if (skeleton != "yMMMM") return pattern
    return when (locale.language) {
        "zh", "ja" -> "y年M月"
        "ko" -> "y년 M월"
        else -> if (pattern.indexOf('y') < pattern.indexOf('M')) "yyyy MMMM" else "MMMM yyyy"
    }
}

internal actual fun pickerBitmap(width: Int, height: Int, pixels: IntArray?): ImageBitmap =
    ImageBitmap(width, height).apply { if (pixels != null) writeColors(pixels) }

internal actual fun ImageBitmap.writeColors(pixels: IntArray) {
    Canvas(this).writeArgb(pixels, width, height)
}
