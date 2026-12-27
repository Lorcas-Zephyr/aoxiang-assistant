// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ui.feice.mochi.demo.strings.englishStrings
import ui.feice.mochi.demo.strings.spanishStrings

internal enum class DemoLocale(val tag: String, val nativeName: String) {
    English("en", "English"),
    Spanish("es", "Español"),
    Chinese("zh-CN", "简体中文"),
}

internal object DemoLanguage {
    private lateinit var preferences: DemoSettings
    var locale by mutableStateOf(DemoLocale.English)
        private set

    fun load(settings: DemoSettings, systemLanguage: String?, languageOverride: String?) {
        preferences = settings
        // 截图对照只覆盖本次初始化的语言，不写入用户偏好。
        DemoLocale.entries.firstOrNull { it.tag == languageOverride }?.let {
            locale = it
            return
        }
        val tag = preferences.getString("language", null)
        val systemFallback = when (systemLanguage) {
            "zh" -> DemoLocale.Chinese
            "es" -> DemoLocale.Spanish
            else -> DemoLocale.English
        }
        val previous = if (preferences.contains("english")) {
            if (preferences.getBoolean("english", true)) DemoLocale.English else DemoLocale.Chinese
        } else {
            systemFallback
        }
        locale = DemoLocale.entries.firstOrNull { it.tag == tag } ?: previous
    }

    fun select(value: DemoLocale) {
        preferences.edit().putString("language", value.tag).apply()
        locale = value
    }
}

internal fun tr(chinese: String): String = when (DemoLanguage.locale) {
    DemoLocale.English -> englishStrings[chinese] ?: chinese
    DemoLocale.Spanish -> spanishStrings[chinese] ?: chinese
    DemoLocale.Chinese -> chinese
}

internal fun tr(chinese: String, english: String, spanish: String): String = when (DemoLanguage.locale) {
    DemoLocale.English -> english
    DemoLocale.Spanish -> spanish
    DemoLocale.Chinese -> chinese
}

internal fun searchAliases(chinese: String): List<String> =
    listOfNotNull(chinese, englishStrings[chinese], spanishStrings[chinese]).distinct()
