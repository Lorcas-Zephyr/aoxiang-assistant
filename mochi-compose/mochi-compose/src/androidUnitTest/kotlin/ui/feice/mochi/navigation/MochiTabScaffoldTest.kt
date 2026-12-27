// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w900dp-h480dp-land-mdpi")
class MochiTabScaffoldTest {
    @get:Rule val rule = createComposeRule()

    private val tabs = persistentListOf(MochiTabItem("One") {}, MochiTabItem("Two") {})

    @Test
    fun parentWidthChoosesNavigationAndRetainsBothScrollPositions() {
        var width by mutableStateOf(600.dp)
        val selections = mutableListOf<Int>()
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    val insets = WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures)
                    val container = Modifier.size(width, 320.dp).consumeWindowInsets(insets)
                    MochiTabScaffold(tabs, container, onSelect = { selections.add(it) }) { page ->
                        val list = rememberLazyListState()
                        MochiTabReselectHandler { list.scrollToItem(0) }
                        LazyColumn(Modifier.fillMaxSize().testTag("list$page"), state = list) {
                            items(50) { Text("$page/$it", Modifier.height(48.dp)) }
                        }
                    }
                }
            }
        }

        rule.onNodeWithTag("list0").assertWidthIsEqualTo(600.dp - MochiNavigationRailDefaults.Width).performScrollToIndex(10)
        rule.onNodeWithText("Two").performClick().assertIsSelected()
        rule.onNodeWithTag("list1").performScrollToIndex(20)
        rule.runOnIdle { width = 599.dp }
        rule.onNodeWithTag("list1").assertWidthIsEqualTo(599.dp)
        rule.onNodeWithText("1/20").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        rule.runOnIdle { width = 840.dp }
        rule.onNodeWithText("Two").assertIsSelected()
        rule.onNodeWithText("1/20").assertIsDisplayed()
        rule.onNodeWithText("One").performClick()
        rule.onNodeWithText("0/10").assertIsDisplayed()
        rule.onNodeWithText("One").performClick()
        rule.onNodeWithText("0/0").assertIsDisplayed()
        rule.runOnIdle { assertEquals(listOf(1, 0), selections) }
    }

    @Test
    fun onlyBottomBarReservesAnInset() {
        var adaptive by mutableStateOf(false)
        var inset = 0.dp
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                val insets = WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures)
                val container = Modifier.size(840.dp, 320.dp).consumeWindowInsets(insets)
                MochiTabScaffold(tabs, adaptiveNavigation = adaptive, modifier = container) {
                    val bottom = LocalMochiBottomBarInset.current
                    SideEffect { inset = bottom }
                    Box(Modifier.fillMaxSize().testTag("body"))
                }
            }
        }
        rule.onNodeWithTag("body").assertWidthIsEqualTo(840.dp)
        rule.runOnIdle {
            assertTrue(inset > 0.dp)
            adaptive = true
        }
        rule.onNodeWithTag("body").assertWidthIsEqualTo(840.dp - MochiNavigationRailDefaults.Width)
        rule.runOnIdle { assertEquals(0.dp, inset) }
    }

    @Test
    fun shortRailKeepsSelectedTabVisibleOnResize() {
        var height by mutableStateOf(300.dp)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiNavigationRail(tabs, selectedIndex = 1, onSelect = {}, modifier = Modifier.height(height))
            }
        }
        rule.onNodeWithText("Two").assertIsDisplayed()
        rule.runOnIdle { height = 64.dp }
        rule.onNodeWithText("Two").assertIsDisplayed().assertIsSelected()
    }
}
