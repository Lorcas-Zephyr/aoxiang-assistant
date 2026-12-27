// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MaterialTokensTest {
    @Test
    fun preservesHostOverridesWhenDynamicPaletteChangesWithoutChangingPrimary() {
        val host = lightColorScheme(
            primary = Color(0xFF276749),
            onPrimaryContainer = Color(0xFF003428),
            surfaceTint = Color(0xFF985C36),
            surfaceContainerLow = Color(0xFFF1E5CB),
            onSurfaceVariant = Color(0xFF573F1A),
            outlineVariant = Color(0xFF968575),
            scrim = Color(0xCC071224),
        )
        val before = host.mochiColors(dark = false)
        assertFalse(before.isDark)
        assertEquals(host.primary, before.primary)
        assertEquals(host.onPrimaryContainer, before.onPrimaryContainer)
        assertEquals(host.surfaceTint, before.surfaceTint)
        assertEquals(host.surfaceContainerLow, before.surfaceContainerLow)
        assertEquals(host.onSurfaceVariant, before.onSurfaceVariant)
        assertEquals(host.outlineVariant, before.outlineVariant)
        assertEquals(host.scrim, before.scrim)
        assertEquals(host.scrim, before.shadow)

        val updated = host.copy(
            secondary = Color(0xFF993542),
            surfaceContainerLow = Color(0xFFFCEAEA),
            surfaceContainerHighest = Color(0xFFE2D5D7),
        )
        val after = updated.mochiColors(dark = false)
        assertEquals(
            before.copy(
                secondary = updated.secondary,
                surfaceContainerLow = updated.surfaceContainerLow,
                surfaceContainerHighest = updated.surfaceContainerHighest,
            ),
            after,
        )
    }

    @Test
    fun explicitDarkFlagDoesNotRecolorTheScheme() {
        val host = darkColorScheme()
        val colors = host.mochiColors(dark = true)
        assertTrue(colors.isDark)
        assertEquals(host.surface, colors.surface)
        assertEquals(host.onSurface, colors.onSurface)
        assertEquals(colors.copy(isDark = false), host.mochiColors(dark = false))
    }

    @Test
    fun preservesTypographyAndUsesHostStylesForMochiRoles() {
        val custom = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 19.sp,
            lineHeight = 27.sp,
            letterSpacing = 0.4.sp,
        )
        val host = Typography(
            headlineLarge = custom.copy(fontSize = 33.sp),
            titleMedium = custom.copy(fontFamily = FontFamily.Serif),
            bodyLarge = custom,
            bodyMedium = custom.copy(fontSize = 15.sp),
            bodySmall = custom.copy(fontSize = 13.sp),
            labelSmall = custom.copy(fontSize = 10.sp),
        )
        val styles = host.mochiTextStyles()
        assertEquals(host.displayLarge, styles.displayLarge)
        assertEquals(host.displayMedium, styles.displayMedium)
        assertEquals(host.displaySmall, styles.displaySmall)
        assertEquals(host.headlineLarge, styles.headlineLarge)
        assertEquals(host.headlineMedium, styles.headlineMedium)
        assertEquals(host.headlineSmall, styles.headlineSmall)
        assertEquals(host.titleLarge, styles.titleLarge)
        assertEquals(host.titleMedium, styles.titleMedium)
        assertEquals(host.titleSmall, styles.titleSmall)
        assertEquals(host.bodyLarge, styles.bodyLarge)
        assertEquals(host.bodyMedium, styles.bodyMedium)
        assertEquals(host.bodySmall, styles.bodySmall)
        assertEquals(host.labelLarge, styles.labelLarge)
        assertEquals(host.labelMedium, styles.labelMedium)
        assertEquals(host.labelSmall, styles.labelSmall)
        assertEquals(host.headlineLarge, styles.largeTitle)
        assertEquals(host.titleMedium, styles.navTitle)
        assertEquals(host.bodyLarge, styles.body)
        assertEquals(host.bodyMedium, styles.subhead)
        assertEquals(host.bodySmall, styles.footnote)
    }

    @Test
    fun reusesHostShapesIncludingCutAndAsymmetricCorners() {
        val host = Shapes(
            extraSmall = CutCornerShape(2.dp),
            small = RoundedCornerShape(6.dp),
            medium = CutCornerShape(11.dp),
            large = RoundedCornerShape(topStart = 23.dp, bottomEnd = 17.dp),
            extraLarge = CutCornerShape(31.dp),
        )
        val shapes = host.mochiShapes()
        assertSame(host.extraSmall, shapes.extraSmall)
        assertSame(host.small, shapes.small)
        assertSame(host.medium, shapes.medium)
        assertSame(host.large, shapes.large)
        assertSame(host.large, shapes.largeIncreased)
        assertSame(host.extraLarge, shapes.extraLarge)
        assertSame(host.extraLarge, shapes.extraLargeIncreased)
        assertSame(host.extraLarge, shapes.extraExtraLarge)
        assertSame(CircleShape, shapes.full)
    }
}
