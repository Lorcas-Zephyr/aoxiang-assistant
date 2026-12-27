// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import java.nio.file.Files
import java.nio.file.Path
import kotlin.streams.asSequence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiEditMenuDefaults
import ui.feice.mochi.basic.MochiReactionBarDefaults
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.basic.MochiTabBarDefaults

class MochiShadowAuditDesktopTest {
    private fun combinedAlpha(ambient: Float, key: Float): Float = 1f - (1f - ambient) * (1f - key)

    @Test
    fun shadowTokens_respectLightDarkCeilingsAndNoneZeroesAllTiers() {
        val shadows = MochiShadows()
        val tiers = listOf(
            "contact" to shadows.contact,
            "contactPressed" to shadows.contactPressed,
            "low" to shadows.low,
            "raised" to shadows.raised,
            "lifted" to shadows.lifted,
            "floating" to shadows.floating,
            "rest" to shadows.rest,
        )
        for ((name, level) in tiers) {
            val lightPeak = combinedAlpha(level.ambientAlpha, level.keyAlpha)
            val darkPeak = combinedAlpha(level.ambientAlphaDark, level.keyAlphaDark)
            assertTrue("$name light peak ($lightPeak) exceeds 0.11 ceiling", lightPeak <= 0.11f)
            assertTrue("$name dark peak ($darkPeak) exceeds 0.20 ceiling", darkPeak <= 0.20f)
            assertTrue("$name keyAlpha (${level.keyAlpha}) must not rely on implicit <1 shadow color multiplier", level.keyAlpha <= 0.06f)
            assertTrue("$name keyAlphaDark (${level.keyAlphaDark}) must stay diffuse", level.keyAlphaDark <= 0.08f)
        }
        // Floating overlays spread wider and keep a softer contact edge than the raised bar benchmark.
        assertTrue(shadows.floating.ambientBlur >= shadows.raised.ambientBlur)
        assertTrue(shadows.floating.keyAlpha <= shadows.raised.keyAlpha)
        assertTrue(shadows.floating.keyAlphaDark <= shadows.raised.keyAlphaDark)

        val density = Density(2f)
        val none = MochiShadows.None
        for (dark in listOf(false, true)) {
            for (level in listOf(none.contact, none.contactPressed, none.low, none.raised, none.lifted, none.floating, none.rest)) {
                val resolved = level.resolve(density, dark)
                assertEquals(0f, resolved.ambientAlpha, 0f)
                assertEquals(0f, resolved.keyAlpha, 0f)
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun selectedIndicatorsAndBorders_followUnifiedThemeDefaults() {
        val customAccent = Color(0xFFD71921)
        val scene = ImageComposeScene(width = 64, height = 64) {
            MochiTheme(systemBarAppearance = false) {
                val cs = MochiTheme.colorScheme
                assertEquals(cs.secondaryContainer, MochiDefaults.selectedIndicator())
                assertEquals(cs.onSecondaryContainer, MochiDefaults.selectedContent(glass = false))
                assertEquals(cs.primary, MochiDefaults.selectedContent(glass = true))

                val tabColors = MochiTabBarDefaults.colors()
                val dropdownColors = MochiDropdownDefaults.dropdownColors()
                val reactionColors = MochiReactionBarDefaults.colors()
                val editMenuColors = MochiEditMenuDefaults.colors()
                val segmentedColors = MochiSegmentedDefaults.colors()
                val switchColors = MochiSwitchDefaults.colors()
                val sliderColors = MochiSliderDefaults.colors()

                assertEquals(cs.secondaryContainer, tabColors.indicator)
                assertEquals(cs.secondaryContainer, dropdownColors.selectedColor)
                assertEquals(cs.secondaryContainer, reactionColors.selectedContainer)
                assertEquals(cs.onSecondaryContainer, dropdownColors.selectedContentColor)
                assertEquals(cs.onSecondaryContainer, reactionColors.selectedContent)

                assertEquals(Color.Transparent, reactionColors.border)
                assertEquals(Color.Transparent, editMenuColors.border)
                assertEquals(Color.Transparent, segmentedColors.shadow)
                assertEquals(cs.shadow, switchColors.thumbShadow)
                assertEquals(cs.shadow, sliderColors.thumbShadow)

                CompositionLocalProvider(
                    LocalMochiControlPalette provides MochiControlPalette(thumb = Color.White, tabSelected = customAccent),
                ) {
                    assertEquals(customAccent, MochiDefaults.selectedContent(glass = false))
                    assertEquals(customAccent, MochiDefaults.selectedContent(glass = true))
                    assertEquals(customAccent, MochiTabBarDefaults.colors().selectedContent)
                    assertEquals(customAccent, MochiDropdownDefaults.dropdownColors().selectedContentColor)
                    assertEquals(customAccent, MochiReactionBarDefaults.colors().selectedContent)
                }
            }
        }
        try {
            scene.render().close()
        } finally {
            scene.close()
        }
    }

    @Test
    fun commonMainSourceTree_obeysShadowAndBorderWhitelists() {
        val commonRoot = sequenceOf(
            Path.of("src/commonMain/kotlin"),
            Path.of("mochi-compose/src/commonMain/kotlin"),
        ).first { Files.isDirectory(it) }

        val shadowAllowlist = setOf(
            "MochiShadow.kt",
            "MochiMetaball.kt",
            "MetaballShaders.kt",
            "MochiTabBar.kt",
            "TabBarAccessory.kt",
            "RailInteraction.kt",
            "MochiSidebar.kt",
            "MochiFloatingActionButton.kt",
            "DropdownOverlay.kt",
            "MenuSubmenu.kt",
            "MochiPopover.kt",
            "EditMenuMorph.kt",
            "MochiRadialMenu.kt",
            "MochiReactionBar.kt",
            "ContextMenuPreview.kt",
            "MochiDialog.kt",
            "MochiNotification.kt",
            "MochiToast.kt",
            "MochiFocusLens.kt",
            "MochiIndexBar.kt",
            "MochiThumb.kt",
            "MochiSwitch.kt",
            "MochiIntensitySlider.kt",
            "ColorPickerParts.kt",
            "MochiEditableGrid.kt",
            "MochiReorder.kt",
        )
        val borderAllowlist = setOf(
            "MochiBorder.kt",
            "MochiBarButtons.kt",
            "MochiMorphBox.kt",
            "MochiSelectFrame.kt",
            "MochiAvatar.kt",
            "MochiColorPicker.kt",
            "ColorPickerParts.kt",
        )

        val shadowDrawCall = Regex("""\b(drawMochiShadow|drawRoundRectShadow)\s*\(""")
        val hardcodedMetaballCtor = Regex("""(?<!fun\s)(?<!class\s)\bMochiMetaballShadow\s*\(""")
        val hardcodedLevelCtor = Regex("""(?<!class\s)\bMochiShadowLevel\s*\(""")
        val shadowElevationAssign = Regex("""\bshadowElevation\s*=\s*([^\s;,)}]+)""")
        val modifierShadowCall = Regex("""\.\s*(shadow|dropShadow)\s*\(""")
        val borderCall = Regex("""\.\s*(mochiBorder|border)\s*\(""")

        val violations = mutableListOf<String>()
        Files.walk(commonRoot).use { stream ->
            for (file in stream.asSequence().filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }) {
                val name = file.fileName.toString()
                val rel = commonRoot.relativize(file).toString().replace('\\', '/')
                val inGlassPkg = rel.startsWith("ui/feice/mochi/effect/glass/")
                val lines = Files.readAllLines(file)
                lines.forEachIndexed { idx, rawLine ->
                    val line = rawLine.trim()
                    if (line.startsWith("//") || line.startsWith("*")) return@forEachIndexed
                    val lineNo = idx + 1
                    if (shadowDrawCall.containsMatchIn(line) && !inGlassPkg && name !in shadowAllowlist) {
                        violations += "$rel:$lineNo unauthorized shadow draw call: $line"
                    }
                    if (name == "MochiIntensitySlider.kt" && line.contains("drawRoundRectShadow(")) {
                        violations += "$rel:$lineNo bypassed MochiTheme.shadows via drawRoundRectShadow"
                    }
                    if (hardcodedMetaballCtor.containsMatchIn(line) && name != "MochiShadows.kt" && name != "MochiMetaball.kt") {
                        violations += "$rel:$lineNo hardcoded MochiMetaballShadow constructor: $line"
                    }
                    if (hardcodedLevelCtor.containsMatchIn(line) && name != "MochiShadows.kt") {
                        violations += "$rel:$lineNo hardcoded MochiShadowLevel constructor: $line"
                    }
                    val elevValue = shadowElevationAssign.find(line)?.groupValues?.get(1)
                    if (elevValue != null && elevValue !in setOf("0", "0f", "0.0f")) {
                        violations += "$rel:$lineNo non-zero shadowElevation: $line"
                    }
                    if (modifierShadowCall.containsMatchIn(line) && !rel.startsWith("ui/feice/mochi/navigation/SharedBarFrame.kt")) {
                        violations += "$rel:$lineNo Modifier.shadow/dropShadow call: $line"
                    }
                    if (borderCall.containsMatchIn(line) && name !in borderAllowlist) {
                        violations += "$rel:$lineNo unauthorized decorative border call: $line"
                    }
                }
            }
        }
        assertTrue("Shadow/border audit violations:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
