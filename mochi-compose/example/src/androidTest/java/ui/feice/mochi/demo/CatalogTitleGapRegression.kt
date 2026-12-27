// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogTitleGapRegression {
    @get:Rule(order = 0)
    val language: TestRule = DemoLocaleRule(DemoLocale.English, listView = false)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun expandedTitlesClearTheTopControlsInGridAndList() {
        assertTitleGap("Components")
        ui.onNodeWithContentDescription("Effects").performClick()
        ui.mainClock.advanceTimeBy(1_500)
        assertTitleGap("Effects")
        catalogControl().performClick()
        ui.onNode(hasText("List") and hasClickAction()).performClick()
        ui.mainClock.advanceTimeBy(1_500)
        assertTitleGap("Effects")
    }

    private fun catalogControl(): SemanticsNodeInteraction {
        val matches = ui.onAllNodesWithContentDescription("Catalog view")
        val index = matches.fetchSemanticsNodes().indices.single { matches[it].isDisplayed() }
        return matches[index]
    }

    private fun assertTitleGap(title: String) {
        val scrollable = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        val heading = ui.onNode(hasText(title) and hasAnyAncestor(scrollable), useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val controls = catalogControl().fetchSemanticsNode().boundsInRoot
        val gap = heading.top - controls.bottom
        assertTrue("$title starts only ${gap}px below the catalog controls", gap >= with(ui.density) { 12.dp.toPx() } - 1f)
    }
}
