// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package androidx.compose.ui.text.platform

import androidx.compose.ui.text.PlatformStringDelegate
import androidx.compose.ui.text.intl.Locale
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import platform.windows.LCMAP_LINGUISTIC_CASING
import platform.windows.LCMAP_LOWERCASE
import platform.windows.LCMAP_UPPERCASE
import platform.windows.LCMapStringEx
import platform.windows.WCHARVar

internal class Win32StringDelegate : PlatformStringDelegate {
    private fun mapCase(input: String, locale: Locale, flags: UInt, fallback: () -> String): String {
        if (input.isEmpty()) return input
        return memScoped {
            val localeTag = locale.toLanguageTag()
            val needed = LCMapStringEx(localeTag, flags, input, -1, null, 0, null, null, 0)
            if (needed <= 0) return@memScoped fallback()
            val outBuf = allocArray<WCHARVar>(needed + 1)
            val written = LCMapStringEx(localeTag, flags, input, -1, outBuf, needed, null, null, 0)
            if (written <= 0) fallback() else outBuf.toKString()
        }
    }

    override fun toUpperCase(string: String, locale: Locale): String =
        mapCase(string, locale, (LCMAP_UPPERCASE or LCMAP_LINGUISTIC_CASING).toUInt()) { string.uppercase() }

    override fun toLowerCase(string: String, locale: Locale): String =
        mapCase(string, locale, (LCMAP_LOWERCASE or LCMAP_LINGUISTIC_CASING).toUInt()) { string.lowercase() }

    override fun capitalize(string: String, locale: Locale): String {
        if (string.isEmpty()) return string
        val first = string.substring(0, 1)
        return toUpperCase(first, locale) + string.substring(1)
    }

    override fun decapitalize(string: String, locale: Locale): String {
        if (string.isEmpty()) return string
        val first = string.substring(0, 1)
        return toLowerCase(first, locale) + string.substring(1)
    }
}

@Suppress("FunctionName", "ktlint:standard:function-naming")
internal actual fun ActualStringDelegate(): PlatformStringDelegate = Win32StringDelegate()
