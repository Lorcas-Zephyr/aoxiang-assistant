// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.Locale

internal fun DemoLanguage.initialize(languageOverride: String? = null) {
    load(DemoSettings("demo_language"), Locale.getDefault().language, languageOverride)
    // 日期、时间和库内文案从 JVM 默认区域读取语言。
    Locale.setDefault(Locale.forLanguageTag(locale.tag))
}

@Composable
internal fun rememberLanguageSelection(): (DemoLocale) -> Unit = remember {
    { language ->
        Locale.setDefault(Locale.forLanguageTag(language.tag))
        DemoLanguage.select(language)
    }
}

internal fun dayCount(days: Int): String = if (days == 1) tr("1 天", "1 day", "1 día") else tr("$days 天", "$days days", "$days días")

internal fun deletionCount(count: Int): String =
    if (count == 1) tr("已删除 1 次", "Deleted once", "Una eliminación") else tr("已删除 $count 次", "Deleted $count times", "$count eliminaciones")
