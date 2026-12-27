// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.platform.FontLoadResult
import androidx.compose.ui.text.platform.LoadedFont
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalTextApi::class)
class NothingFontsTest {
    @Test
    fun interRegistersEachWeightWithItsVariableAxis() {
        val family = nothingTextStyles().body.fontFamily as FontListFontFamily
        assertEquals((100..900 step 100).toList(), family.map { it.weight.weight })
        for (font in family) {
            val expected = FontVariation.Settings(FontVariation.weight(font.weight.weight))
            assertEquals(expected, (font as LoadedFont).variationSettings)
        }
    }

    @Test
    fun desktopResolvesBundledFonts() {
        val resolver = createFontFamilyResolver()
        val body = nothingTextStyles().body
        val dot = nothingDotTextStyle(body)
        val interFace = resolver.resolve(body.fontFamily, FontWeight.Bold).value as FontLoadResult
        val dotFace = resolver.resolve(dot.fontFamily, FontWeight.Normal).value as FontLoadResult
        assertTrue(checkNotNull(interFace.typeface).familyName.startsWith("Inter"))
        assertTrue(checkNotNull(dotFace.typeface).familyName.startsWith("Ndot"))
    }
}
