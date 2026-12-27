// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.hct.Hct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MochiColorSchemeTest {
    @Test fun lstarMatchesMaterialKolorHctTone() {
        val samples = intArrayOf(
            0xFF000000.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF2B6A5A.toInt(),
            0xFFD71921.toInt(),
            0xFF0088FF.toInt(),
            0xFF49454F.toInt(),
            0xFFCAC4D0.toInt(),
            0xFFF2F2F7.toInt(),
        )
        for (argb in samples) {
            val expected = Hct.fromInt(argb).tone
            val actual = lstarFromArgb(argb)
            assertEquals("Mismatch for ${Integer.toHexString(argb)}", expected, actual, 1e-6)
        }
    }

    @Test fun interpolatorMatchesDirectLerpAndShortCircuitsEndpoints() {
        val from = lightColorScheme(Color(0xFF2B6A5A), PaletteStyle.TonalSpot)
        val to = darkColorScheme(Color(0xFF0088FF), PaletteStyle.Vibrant)
        val interp = ColorSchemeInterpolator()

        assertSame(to, interp.at(from, to, 1f))
        assertEquals(from.copy(isDark = to.isDark), interp.at(from, to, 0f))

        for (t in floatArrayOf(0.15f, 0.5f, 0.85f)) {
            val expected = lerp(from, to, t)
            val actual = interp.at(from, to, t)
            assertEquals("Mismatch at t=$t", expected, actual)
            assertSame("Repeated read at same t should return cached instance", actual, interp.at(from, to, t))
        }
    }

    @Test fun defaultThemeTokensReuseImmutableSingletons() {
        assertSame(defaultTextStyles(), defaultTextStyles())
        assertSame(defaultTextStyles().withSerifDisplay(), defaultTextStyles().withSerifDisplay())
        assertSame(defaultShapes(), defaultShapes())
        assertSame(defaultMotionScheme(), defaultMotionScheme())
    }

    @Test fun boundedSchemeCacheHandlesContinuousSweep() {
        for (step in 0..96) {
            val scheme = lightColorScheme(Color(0xFF102000L or step.toLong()), PaletteStyle.TonalSpot, contrastLevel = (step - 48) / 48.0)
            assertEquals(false, scheme.isDark)
        }
    }

    @Test fun darkColorSchemeDefaultsToMd3SurfaceHierarchyAndSupportsPureBlack() {
        val defaultDark = darkColorScheme()
        assertNotEquals(Color.Black, defaultDark.background)
        assertNotEquals(Color.Black, defaultDark.surface)
        assertTrue(defaultDark.surfaceContainerLowest.luminance() < defaultDark.background.luminance())
        assertTrue(defaultDark.background.luminance() < defaultDark.surfaceContainerLow.luminance())
        assertTrue(defaultDark.surfaceContainerLow.luminance() < defaultDark.surfaceContainer.luminance())
        assertTrue(defaultDark.surfaceContainer.luminance() < defaultDark.surfaceContainerHigh.luminance())
        assertTrue(defaultDark.surfaceContainerHigh.luminance() < defaultDark.surfaceContainerHighest.luminance())
        assertTrue(defaultDark.surfaceContainerHighest.luminance() < defaultDark.surfaceBright.luminance())

        val pureBlack = darkColorScheme(pureBlackDark = true)
        assertEquals(Color.Black, pureBlack.background)
        assertEquals(Color.Black, pureBlack.surface)
        assertEquals(Color.Black, pureBlack.surfaceDim)
        assertEquals(Color.Black, pureBlack.surfaceContainerLowest)
        assertEquals(defaultDark.surfaceContainerLow, pureBlack.surfaceContainerLow)
        assertEquals(defaultDark.surfaceContainer, pureBlack.surfaceContainer)
        assertEquals(defaultDark.surfaceContainerHigh, pureBlack.surfaceContainerHigh)
        assertEquals(defaultDark.surfaceContainerHighest, pureBlack.surfaceContainerHighest)
    }
}
