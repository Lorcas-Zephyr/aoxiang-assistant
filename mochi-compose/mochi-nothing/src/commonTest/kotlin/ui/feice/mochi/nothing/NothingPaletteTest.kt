// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.defaultTextStyles

class NothingPaletteTest {
    @Test
    fun knobsContrastWithRedActiveAndNeutralInactiveTracks() {
        val palette = nothingControlPalette(true)
        for (track in listOf(nothingColorScheme(true).primary, palette.inactiveTrack)) {
            val a = track.luminance() + 0.05f
            val b = palette.thumb.luminance() + 0.05f
            assertTrue("Knob disappears into its track", maxOf(a, b) / minOf(a, b) >= 3f)
        }
        val knob = palette.sliderThumb.luminance() + 0.05f
        val surface = nothingColorScheme(true).surfaceContainer.luminance() + 0.05f
        assertTrue("Slider silhouette disappears into the card", maxOf(knob, surface) / minOf(knob, surface) >= 3f)
    }

    @Test
    fun typographyDoesNotResizeTheExistingTypeScale() {
        val base = defaultTextStyles()
        val themed = nothingTextStyles(base)
        val before = listOf(base.largeTitle, base.navTitle, base.body, base.subhead, base.footnote, base.displayLarge)
        val after = listOf(themed.largeTitle, themed.navTitle, themed.body, themed.subhead, themed.footnote, themed.displayLarge)
        before.zip(after).forEach { (a, b) ->
            assertEquals(a.fontSize, b.fontSize)
            assertEquals(a.lineHeight, b.lineHeight)
            assertEquals(a.fontWeight, b.fontWeight)
            assertEquals(a.letterSpacing, b.letterSpacing)
        }
    }

    @Test
    fun serifTitlesAndDotLabelsKeepTheirFontRoles() {
        val themed = nothingTextStyles()
        assertEquals(FontFamily.Serif, themed.largeTitle.fontFamily)
        assertEquals(FontFamily.Serif, themed.navTitle.fontFamily)
        val sans = nothingTextStyles(serifDisplay = false)
        assertEquals(themed.body.fontFamily, sans.largeTitle.fontFamily)
        assertEquals(themed.body.fontFamily, sans.navTitle.fontFamily)
        val dot = nothingDotTextStyle(themed.body)
        assertEquals(FontSynthesis.None, dot.fontSynthesis)
        assertTrue(dot.fontFamily != themed.body.fontFamily)
    }

    @Test
    fun foregroundsRemainReadableOnTheirSurfaces() {
        for (dark in listOf(false, true)) {
            val c = nothingColorScheme(dark)
            val chevron = nothingControlPalette(dark).listChevron
            assertEquals("Dot chevrons must not inherit translucent line-icon tint", 1f, chevron.alpha, 0f)
            val pairs = listOf(
                chevron to c.surfaceContainer,
                c.onBackground to c.background, c.onSurface to c.surface,
                c.onSurfaceVariant to c.surface, c.onPrimary to c.primary,
                c.onPrimaryContainer to c.primaryContainer, c.onSecondary to c.secondary,
                c.onSecondaryContainer to c.secondaryContainer, c.onTertiary to c.tertiary,
                c.onTertiaryContainer to c.tertiaryContainer, c.onError to c.error,
                c.onErrorContainer to c.errorContainer, c.inverseOnSurface to c.inverseSurface,
            )
            for ((foreground, background) in pairs) {
                val a = foreground.luminance() + 0.05f
                val b = background.luminance() + 0.05f
                assertTrue("Insufficient contrast: dark=$dark $foreground/$background", maxOf(a, b) / minOf(a, b) >= 4.5f)
            }
        }
    }

    @Test
    fun primaryActionsUseRedWhileGroupedSurfacesStayNeutral() {
        val light = nothingColorScheme(false)
        val dark = nothingColorScheme(true)
        val pureBlack = nothingColorScheme(isDark = true, pureBlackDark = true)
        assertEquals(Color(0xFFF2F2F2), light.background)
        assertEquals(Color.White, light.surfaceContainerLowest)
        assertEquals(Color(0xFF131313), dark.background)
        assertEquals(Color(0xFF0D0D0D), dark.surfaceContainerLowest)
        assertEquals(Color(0xFF212121), dark.surfaceContainer)
        assertTrue(dark.surfaceContainerLowest.luminance() < dark.background.luminance())
        assertTrue(dark.background.luminance() < dark.surfaceContainerLow.luminance())
        assertTrue(dark.surfaceContainerLow.luminance() < dark.surfaceContainer.luminance())
        assertTrue(dark.surfaceContainer.luminance() < dark.surfaceContainerHigh.luminance())
        assertTrue(dark.surfaceContainerHigh.luminance() < dark.surfaceContainerHighest.luminance())

        assertEquals(Color.Black, pureBlack.background)
        assertEquals(Color.Black, pureBlack.surface)
        assertEquals(Color.Black, pureBlack.surfaceContainerLowest)
        assertEquals(dark.surfaceContainer, pureBlack.surfaceContainer)
        assertEquals(dark.surfaceContainerHigh, pureBlack.surfaceContainerHigh)

        for (scheme in listOf(light, dark, pureBlack)) {
            assertTrue("Primary emphasis must be visibly red", scheme.primary.red > scheme.primary.green * 2f)
            for (color in listOf(
                scheme.background,
                scheme.secondary,
                scheme.surfaceVariant,
                scheme.surfaceContainer,
                scheme.primaryContainer,
                scheme.secondaryContainer,
                scheme.tertiaryContainer,
            )) {
                assertEquals(color.red, color.green, 0.0001f)
                assertEquals(color.green, color.blue, 0.0001f)
            }
        }
    }
}
