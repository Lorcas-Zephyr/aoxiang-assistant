// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import android.R.color as SystemColor
import android.content.res.Resources
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class DynamicColorSchemeTest {
    @get:Rule val rule = createComposeRule()

    @Test
    @Config(sdk = [28])
    fun preAndroid12UsesDefaultColors() {
        rule.setContent {
            assertEquals(lightColorScheme(), dynamicMochiColorScheme(dark = false))
            assertEquals(darkColorScheme(), dynamicMochiColorScheme(dark = true))
        }
    }

    @Test
    @Config(sdk = [31])
    fun readsAllFiveAndroid12Palettes() {
        rule.setContent {
            val resources = LocalResources.current
            val light = dynamicMochiColorScheme(dark = false)
            val dark = dynamicMochiColorScheme(dark = true)
            assertEquals(resources.color(SystemColor.system_accent1_600), light.primary)
            assertEquals(resources.color(SystemColor.system_accent2_100), light.secondaryContainer)
            assertEquals(resources.color(SystemColor.system_accent3_200), dark.tertiary)
            assertEquals(resources.color(SystemColor.system_neutral1_100), dark.onSurface)
            assertEquals(resources.color(SystemColor.system_neutral2_200), dark.onSurfaceVariant)
            assertEquals(dark.primary, light.inversePrimary)
            assertEquals(darkColorScheme().error, dark.error)
            assertNotEquals(Color.Black, dark.background)
            assertTrue(dark.surfaceContainerLowest.luminance() < dark.background.luminance())
            assertTrue(dark.background.luminance() < dark.surfaceContainerLow.luminance())
            assertTrue(dark.surfaceContainerLow.luminance() < dark.surfaceContainer.luminance())
            assertTrue(dark.surfaceContainer.luminance() < dark.surfaceContainerHigh.luminance())
            assertTrue(dark.surfaceContainerHigh.luminance() < dark.surfaceContainerHighest.luminance())

            val pureBlack = dynamicMochiColorScheme(dark = true, pureBlackDark = true)
            assertEquals(Color.Black, pureBlack.background)
            assertEquals(Color.Black, pureBlack.surface)
            assertEquals(dark.surfaceContainer, pureBlack.surfaceContainer)
        }
    }

    @Test
    @Config(sdk = [35])
    fun semanticColorsFollowBrightnessChanges() {
        val dark = mutableStateOf(false)
        lateinit var observed: MochiColorScheme
        lateinit var resources: Resources
        rule.setContent {
            resources = LocalResources.current
            observed = dynamicMochiColorScheme(dark = dark.value)
        }
        rule.runOnIdle {
            assertEquals(resources.color(SystemColor.system_primary_light), observed.primary)
            assertEquals(resources.color(SystemColor.system_surface_container_low_light), observed.surfaceContainerLow)
            assertEquals(resources.color(SystemColor.system_primary_dark), observed.inversePrimary)
            dark.value = true
        }
        rule.runOnIdle {
            assertEquals(true, observed.isDark)
            assertEquals(resources.color(SystemColor.system_primary_dark), observed.primary)
            assertEquals(resources.color(SystemColor.system_on_surface_dark), observed.onSurface)
            assertEquals(resources.color(SystemColor.system_error_container_dark), observed.errorContainer)
            assertEquals(resources.color(SystemColor.system_outline_variant_dark), observed.outlineVariant)
        }
    }

    private fun Resources.color(id: Int): Color = Color(getColor(id, null))
}
