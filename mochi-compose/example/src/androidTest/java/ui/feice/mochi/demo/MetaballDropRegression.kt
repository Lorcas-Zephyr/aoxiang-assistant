// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import ui.feice.mochi.demo.catalog.catalogSearchTitle

@RunWith(AndroidJUnit4::class)
class MetaballDropRegression {
    @get:Rule(order = 0)
    val language: TestRule = DemoLocaleRule(DemoLocale.English)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun releasingPhotoStartsAbsorptionWhileTheGlowFades() {
        ui.onNodeWithContentDescription(ui.runOnIdle { catalogSearchTitle() }).performClick()
        ui.onNode(hasSetTextAction()).performTextReplacement("metaball")
        ui.onNode(hasText("Metaball Merging") and hasClickAction()).performClick()
        ui.mainClock.advanceTimeBy(1_500)

        val photo = ui.onNodeWithText("IMG_2048", useUnmergedTree = true).assertIsDisplayed()
        val album = ui.onNodeWithText("Photos: 12").assertIsDisplayed()
        val start = photo.fetchSemanticsNode().boundsInRoot
        val target = album.fetchSemanticsNode().boundsInRoot.center
        val root = ui.onRoot()
        ui.mainClock.autoAdvance = false
        root.performTouchInput { down(start.center) }
        ui.mainClock.advanceTimeBy(200)
        root.performTouchInput { moveTo(target) }
        ui.mainClock.advanceTimeByFrame()
        val held = photo.fetchSemanticsNode().boundsInRoot
        assertTrue("The dragged photo must reach the album", (held.center - target).getDistance() < start.height)
        root.performTouchInput { up() }
        ui.mainClock.advanceTimeBy(112)
        val releasing = photo.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Photo still held at full width after release: ${held.width} -> ${releasing.width}",
            releasing.width < held.width * 0.95f,
        )
        ui.mainClock.autoAdvance = true
        ui.onNodeWithText("Photos: 13").assertIsDisplayed()
        ui.onNodeWithText("IMG_2049", useUnmergedTree = true).assertIsDisplayed()
    }
}
