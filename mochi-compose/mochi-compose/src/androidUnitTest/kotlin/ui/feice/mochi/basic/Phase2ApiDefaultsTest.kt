// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.list.LocalListRowGeometry
import ui.feice.mochi.list.MochiListIconTile
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Phase2ApiDefaultsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun pageAndButtonTokens_exposeExpectedDimensions() {
        assertEquals(16.dp, MochiDefaults.PageHorizontalPadding)
        assertEquals(28.dp, MochiDefaults.SectionSpacing)
        assertEquals(36.dp, MochiDefaults.StageSpacing)

        assertEquals(36.dp, MochiButtonDefaults.IconSizeSmall)
        assertEquals(48.dp, MochiButtonDefaults.IconSize)
        assertEquals(56.dp, MochiButtonDefaults.FloatingActionSize)
        assertEquals(64.dp, MochiButtonDefaults.IconSizeLarge)
        assertEquals(72.dp, MochiButtonDefaults.IconSizeHero)

        assertEquals(18.dp, MochiButtonDefaults.IconGlyphSmall)
        assertEquals(22.dp, MochiButtonDefaults.IconGlyphMedium)
        assertEquals(24.dp, MochiButtonDefaults.IconGlyphFloating)
        assertEquals(28.dp, MochiButtonDefaults.IconGlyphLarge)
        assertEquals(32.dp, MochiButtonDefaults.IconGlyphHero)

        val hero = MochiButtonDefaults.heroBehavior()
        assertEquals(8.dp, hero.maxGrow)
        assertEquals(5.dp, hero.follow)
        assertEquals(56.dp, hero.cancelSlop)
    }

    @Test
    fun heroAndFloatingButtons_renderExpectedSizesAndExpandSmallIconTouchTarget() {
        var smallClicks = 0
        var heroClicks = 0
        var fabClicks = 0
        var smallSize = IntSize.Zero
        var heroSize = IntSize.Zero
        var fabSize = IntSize.Zero

        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiToolbarScaffold(
                        toolbar = {
                            MochiFloatingActionButton(
                                onClick = { fabClicks++ },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .onGloballyPositioned { fabSize = it.size }
                                    .testTag("fab"),
                            ) {
                                Spacer(Modifier.size(MochiButtonDefaults.IconGlyphFloating))
                            }
                        },
                        modifier = Modifier.size(320.dp, 320.dp),
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(MochiDefaults.PageHorizontalPadding),
                        ) {
                            Box(Modifier.size(80.dp), contentAlignment = Alignment.Center) {
                                MochiIconButton(
                                    onClick = { smallClicks++ },
                                    size = MochiButtonDefaults.IconSizeSmall,
                                    modifier = Modifier
                                        .onGloballyPositioned { smallSize = it.size }
                                        .testTag("smallIcon"),
                                ) {
                                    Spacer(Modifier.size(MochiButtonDefaults.IconGlyphSmall))
                                }
                            }
                            MochiHeroIconButton(
                                onClick = { heroClicks++ },
                                modifier = Modifier
                                    .onGloballyPositioned { heroSize = it.size }
                                    .testTag("heroIcon"),
                            ) {
                                Spacer(Modifier.size(MochiButtonDefaults.IconGlyphLarge))
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        assertEquals(IntSize(36, 36), smallSize)
        assertEquals(IntSize(64, 64), heroSize)
        assertEquals(IntSize(56, 56), fabSize)

        // Tap 3px outside the 36x36 visual bounds (within the 44x44 expanded touch target).
        rule.onNodeWithTag("smallIcon").performTouchInput { click(Offset(-3f, 18f)) }
        rule.onNodeWithTag("heroIcon").performTouchInput { click() }
        rule.onNodeWithTag("fab").performTouchInput { click() }
        rule.waitForIdle()

        assertEquals(1, smallClicks)
        assertEquals(1, heroClicks)
        assertEquals(1, fabClicks)
    }

    @Test
    fun listRows_defaultToSymbolLeadingAndSupportIconTileHelper() {
        var defaultRowInset = 0.dp
        var pickerRowInset = 0.dp
        var tileRowInset = 0.dp
        var defaultLeadingTint = Color.Unspecified
        var tileContentTint = Color.Unspecified
        val scheme = lightColorScheme()

        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                MochiTheme(colors = scheme, systemBarAppearance = false) {
                    MochiListSection(Modifier.width(320.dp), animateHeight = false) {
                        MochiSwipeRow(actions = listOf(MochiSwipeAction("Delete", Color.Red, {}))) {
                            val info = LocalListRowGeometry.current
                            MochiListRow(
                                title = "Default Symbol",
                                leading = {
                                    defaultLeadingTint = LocalContentColor.current
                                    Spacer(Modifier.size(20.dp))
                                },
                            )
                            defaultRowInset = info?.inset ?: 0.dp
                        }
                        MochiSwipeRow(actions = listOf(MochiSwipeAction("Delete", Color.Red, {}))) {
                            val info = LocalListRowGeometry.current
                            MochiListPickerRow(
                                title = "Picker Symbol",
                                options = persistentListOf("A", "B"),
                                selectedIndex = 0,
                                onSelect = {},
                                leading = { Spacer(Modifier.size(20.dp)) },
                            )
                            pickerRowInset = info?.inset ?: 0.dp
                        }
                        MochiSwipeRow(actions = listOf(MochiSwipeAction("Delete", Color.Red, {}))) {
                            val info = LocalListRowGeometry.current
                            MochiListRow(
                                title = "Explicit Tile",
                                leadingStyle = MochiListLeadingStyle.Tile,
                                leading = {
                                    MochiListIconTile(containerColor = scheme.primary) {
                                        tileContentTint = LocalContentColor.current
                                        Spacer(Modifier.size(18.dp))
                                    }
                                },
                            )
                            tileRowInset = info?.inset ?: 0.dp
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        // Symbol: 16dp row padding + 24dp symbol slot + 16dp gap = 56dp
        assertEquals(56.dp, defaultRowInset)
        assertEquals(56.dp, pickerRowInset)
        assertEquals(scheme.primary, defaultLeadingTint)
        // Tile: 16dp row padding + 28dp tile + 15dp gap = 59dp
        assertEquals(59.dp, tileRowInset)
        assertEquals(Color.White, tileContentTint)
    }
}
