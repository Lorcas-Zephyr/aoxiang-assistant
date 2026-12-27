// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

internal class DemoLocaleRule(private val initialLocale: DemoLocale, private val listView: Boolean? = null) : ExternalResource() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val appearance = instrumentation.targetContext.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val flags = listOf("onboarded", "hideNotice")
    private val language = instrumentation.targetContext.getSharedPreferences("demo_language", Context.MODE_PRIVATE)
    private val catalog = instrumentation.targetContext.getSharedPreferences("demo_catalog", Context.MODE_PRIVATE)
    private var previousTag: String? = null
    private var previousEnglish: Boolean? = null
    private var previousListView: Boolean? = null
    private var previousSeenVersion: String? = null
    private lateinit var previousFlags: Map<String, Boolean?>

    override fun before() {
        val context = instrumentation.targetContext
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        previousSeenVersion = catalog.getString("whats_new_seen", null)
        val catalogSettings = catalog.edit().putString("whats_new_seen", version)
        listView?.let {
            previousListView = if (catalog.contains("list_view")) catalog.getBoolean("list_view", false) else null
            catalogSettings.putBoolean("list_view", it)
        }
        catalogSettings.commit()
        previousTag = language.getString("language", null)
        previousEnglish = if (language.contains("english")) language.getBoolean("english", true) else null
        previousFlags = flags.associateWith { if (appearance.contains(it)) appearance.getBoolean(it, false) else null }
        appearance.edit().putBoolean("onboarded", true).putBoolean("hideNotice", true).commit()
        instrumentation.runOnMainSync {
            DemoLanguage.initialize(instrumentation.targetContext)
            DemoLanguage.select(initialLocale)
        }
    }

    override fun after() {
        val catalogSettings = catalog.edit().putString("whats_new_seen", previousSeenVersion)
        if (listView != null) {
            previousListView?.let { catalogSettings.putBoolean("list_view", it) } ?: catalogSettings.remove("list_view")
        }
        catalogSettings.commit()
        val settings = language.edit().putString("language", previousTag)
        previousEnglish?.let { settings.putBoolean("english", it) } ?: settings.remove("english")
        settings.commit()
        instrumentation.runOnMainSync { DemoLanguage.initialize(instrumentation.targetContext) }
        val edit = appearance.edit()
        for ((key, value) in previousFlags) {
            if (value == null) edit.remove(key) else edit.putBoolean(key, value)
        }
        edit.commit()
    }
}
