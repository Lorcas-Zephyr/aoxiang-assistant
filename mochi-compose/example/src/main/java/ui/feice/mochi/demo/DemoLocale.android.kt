// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.core.os.ConfigurationCompat
import java.util.Locale

internal fun DemoLanguage.initialize(context: Context, languageOverride: String? = null) {
    load(
        context.getSharedPreferences("demo_language", Context.MODE_PRIVATE),
        ConfigurationCompat.getLocales(context.resources.configuration)[0]?.language,
        languageOverride,
    )
}

internal fun DemoLanguage.localizedContext(base: Context): Context {
    initialize(base)
    val config = Configuration(base.resources.configuration)
    config.setLocale(Locale.forLanguageTag(locale.tag))
    return base.createConfigurationContext(config)
}

@Composable
internal fun rememberLanguageSelection(): (DemoLocale) -> Unit {
    val activity = LocalActivity.current
    return remember(activity) {
        { language ->
            DemoLanguage.select(language)
            activity?.recreate()
        }
    }
}

@Composable
internal fun dayCount(days: Int): String = pluralStringResource(R.plurals.demo_days, days, days)

@Composable
internal fun deletionCount(count: Int): String = pluralStringResource(R.plurals.demo_deletions, count, count)
