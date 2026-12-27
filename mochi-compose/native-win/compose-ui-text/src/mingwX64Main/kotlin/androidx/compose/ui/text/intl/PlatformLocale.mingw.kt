// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package androidx.compose.ui.text.intl

import androidx.compose.runtime.Immutable
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import platform.windows.GetUserDefaultLocaleName
import platform.windows.LOCALE_NAME_MAX_LENGTH
import platform.windows.WCHARVar

class PlatformLocale internal constructor(val languageTag: String, val language: String, val script: String, val region: String) {
    companion object {
        fun fromTag(rawTag: String): PlatformLocale {
            val normalized = rawTag.trim().replace('_', '-').ifEmpty { "en-US" }
            val parts = normalized.split('-').filter { it.isNotEmpty() }
            val lang = parts.getOrNull(0)?.lowercase().orEmpty().ifEmpty { "en" }
            var script = ""
            var region = ""
            var idx = 1
            if (idx < parts.size && parts[idx].length == 4 && parts[idx].all { it.isLetter() }) {
                script = parts[idx].lowercase().replaceFirstChar { it.titlecase() }
                idx++
            }
            if (idx < parts.size && (parts[idx].length == 2 || (parts[idx].length == 3 && parts[idx].all { it.isDigit() }))) {
                region = parts[idx].uppercase()
            }
            val canonical = buildString {
                append(lang)
                if (script.isNotEmpty()) append('-').append(script)
                if (region.isNotEmpty()) append('-').append(region)
            }
            return PlatformLocale(
                languageTag = canonical,
                language = lang,
                script = script,
                region = region,
            )
        }

        fun systemDefault(): PlatformLocale = memScoped {
            val buf = allocArray<WCHARVar>(LOCALE_NAME_MAX_LENGTH)
            val len = GetUserDefaultLocaleName(buf, LOCALE_NAME_MAX_LENGTH)
            val tag = if (len > 0) buf.toKString() else "en-US"
            fromTag(tag)
        }
    }
}

internal actual fun createPlatformLocaleDelegate(): PlatformLocaleDelegate = object : PlatformLocaleDelegate {
    override val current: LocaleList
        get() = LocaleList(listOf(Locale(PlatformLocale.systemDefault())))
}

@Immutable
actual class Locale internal constructor(internal val platformLocale: PlatformLocale) {
    actual constructor(languageTag: String) : this(PlatformLocale.fromTag(languageTag))

    actual val language: String
        get() = platformLocale.language

    actual val script: String
        get() = platformLocale.script

    actual val region: String
        get() = platformLocale.region

    actual fun toLanguageTag(): String = platformLocale.languageTag

    actual override operator fun equals(other: Any?): Boolean {
        if (other !is Locale) return false
        if (this === other) return true
        return toLanguageTag() == other.toLanguageTag()
    }

    actual override fun hashCode(): Int = toLanguageTag().hashCode()

    actual override fun toString(): String = toLanguageTag()

    actual companion object {
        actual val current: Locale
            get() = platformLocaleDelegate.current[0]
    }
}

private val rtlLanguages = setOf("ar", "fa", "he", "iw", "ji", "ps", "sd", "ug", "ur", "yi")

internal actual fun Locale.isRtl(): Boolean = script.equals("Arab", ignoreCase = true) ||
    script.equals("Hebr", ignoreCase = true) ||
    language.lowercase() in rtlLanguages
