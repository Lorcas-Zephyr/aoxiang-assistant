// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ui.feice.mochi.theme.ColorSchemeMode

class DemoSettingsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun settings(name: String) = DemoSettings(name, temporaryFolder.root.toPath())

    @Test
    fun restartKeepsAppearanceAndRemovesLegacyKeys() {
        settings("appearance").edit().putBoolean("liquidGlass", true).putString("soundVolume", "1").apply()
        val first = DemoAppearance(settings("appearance"))
        assertTrue(first.glass)
        first.serif = true
        first.controller.colorSchemeMode = ColorSchemeMode.Dark
        first.controller.contrastLevel = 0.25
        first.finishOnboarding()
        first.markDirty()
        first.persist()
        val saved = settings("appearance")
        assertFalse(saved.contains("soundVolume"))
        val restored = DemoAppearance(saved)
        assertEquals(first.snapshot(), restored.snapshot())
        assertFalse(restored.onboarding)
    }

    @Test
    fun unavailableWallpaperColorsPreserveShade() {
        for ((old, expected) in listOf(
            ColorSchemeMode.MonetLight to ColorSchemeMode.Light,
            ColorSchemeMode.MonetDark to ColorSchemeMode.Dark,
            ColorSchemeMode.MonetSystem to ColorSchemeMode.System,
        )) {
            settings("appearance").edit().putString("mochiMode", old.name).apply()
            assertEquals(expected, DemoAppearance(settings("appearance")).controller.colorSchemeMode)
        }
    }

    @Test
    fun invalidValuesFallBackWithoutChangingOtherPreferences() {
        settings("language").edit().putString("language", "es").apply()
        settings("appearance").edit().putString("mochiMode", "unknown").putString("mochiSeed", "NaN").apply()
        val appearance = DemoAppearance(settings("appearance"))
        assertEquals(ColorSchemeMode.System, appearance.controller.colorSchemeMode)
        assertEquals("es", settings("language").getString("language", null))
    }
}
