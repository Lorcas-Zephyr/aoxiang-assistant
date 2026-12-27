// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NavigationControlsTest {
    @get:Rule
    val ui = createComposeRule()

    @Test
    fun radioDelegatesSelectionAndAvoidsDuplicateTargets() {
        var count = 0
        ui.setContent {
            MochiTheme {
                Column {
                    MochiRadioButton(false, { count++ }, Modifier.testTag("choice"))
                    MochiRadioButton(true, null, Modifier.testTag("passive"))
                    MochiRadioButton(true, { count++ }, Modifier.testTag("disabled"), enabled = false)
                }
            }
        }
        ui.onNodeWithTag("choice").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .performClick().assertIsNotSelected()
        ui.onNodeWithTag("passive").assertHasNoClickAction()
        ui.onNodeWithTag("disabled").assertIsNotEnabled().assertIsSelected()
        ui.runOnIdle { assertEquals(1, count) }
    }

    @Test
    fun tabSelectionFollowsOwner() {
        var index by mutableIntStateOf(0)
        ui.setContent {
            MochiTheme {
                MochiTabRow(persistentListOf("one", "two"), index, { index = it })
            }
        }
        ui.onNodeWithText("one").assertIsSelected()
        ui.onNodeWithText("two").performClick().assertIsSelected()
        ui.onNodeWithText("one").assertIsNotSelected()
    }

    @Test
    fun scrollingTabsRevealExternalSelection() {
        var index by mutableIntStateOf(0)
        val titles = List(24) { "Page $it" }.toImmutableList()
        ui.setContent {
            MochiTheme {
                MochiTabRow(titles, index, { index = it }, Modifier.width(180.dp), scrollable = true)
            }
        }
        ui.runOnIdle { index = 23 }
        ui.onNodeWithText("Page 23").assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun iconOnlyRailRetainsLabelsAndTracksSelection() {
        var index by mutableIntStateOf(0)
        val tabs = List(12) { MochiTabItem("Section $it") {} }.toImmutableList()
        ui.setContent {
            MochiTheme {
                MochiNavigationRail(
                    tabs,
                    index,
                    { index = it },
                    Modifier.height(170.dp),
                    behavior = MochiTabBarDefaults.iconOnlyBehavior(),
                )
            }
        }
        ui.onNodeWithContentDescription("Section 1").performClick().assertIsSelected()
        ui.runOnIdle { index = 11 }
        ui.onNodeWithContentDescription("Section 11").assertIsDisplayed().assertIsSelected()
    }
}
