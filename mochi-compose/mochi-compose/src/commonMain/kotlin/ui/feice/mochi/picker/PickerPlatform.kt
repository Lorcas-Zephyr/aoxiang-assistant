// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import java.text.DateFormat
import java.util.Locale

@Composable
internal expect fun currentLocale(): Locale

@Composable
internal expect fun rememberIs24HourFormat(): Boolean

@Composable
internal expect fun currentTimeFormatter(): DateFormat

internal expect fun datePattern(locale: Locale, skeleton: String): String

internal expect fun pickerBitmap(width: Int, height: Int, pixels: IntArray? = null): ImageBitmap

internal expect fun ImageBitmap.writeColors(pixels: IntArray)
