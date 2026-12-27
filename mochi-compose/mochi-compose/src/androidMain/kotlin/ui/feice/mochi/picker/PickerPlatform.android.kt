// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import android.graphics.Bitmap
import android.text.format.DateFormat as AndroidDateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.ConfigurationCompat
import java.text.DateFormat
import java.util.Locale

@Composable
internal actual fun currentLocale(): Locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

@Composable
internal actual fun rememberIs24HourFormat(): Boolean {
    val context = LocalContext.current
    return remember(context, LocalConfiguration.current) { AndroidDateFormat.is24HourFormat(context) }
}

@Composable
internal actual fun currentTimeFormatter(): DateFormat {
    val context = LocalContext.current
    return remember(context, LocalConfiguration.current, rememberIs24HourFormat()) { AndroidDateFormat.getTimeFormat(context) }
}

internal actual fun datePattern(locale: Locale, skeleton: String): String = AndroidDateFormat.getBestDateTimePattern(locale, skeleton)

internal actual fun pickerBitmap(width: Int, height: Int, pixels: IntArray?): ImageBitmap {
    val config = Bitmap.Config.ARGB_8888
    return if (pixels == null) {
        Bitmap.createBitmap(width, height, config).asImageBitmap()
    } else {
        Bitmap.createBitmap(pixels, width, height, config).asImageBitmap()
    }
}

internal actual fun ImageBitmap.writeColors(pixels: IntArray) {
    asAndroidBitmap().setPixels(pixels, 0, width, 0, 0, width, height)
}
