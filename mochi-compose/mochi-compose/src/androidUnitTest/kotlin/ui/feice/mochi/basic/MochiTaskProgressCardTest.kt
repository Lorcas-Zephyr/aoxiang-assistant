// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class MochiTaskProgressCardTest {
    @get:Rule val rule = createComposeRule()

    private fun checkRange(expected: ProgressBarRangeInfo) {
        val property = SemanticsProperties.ProgressBarRangeInfo
        val node = rule.onNode(SemanticsMatcher.keyIsDefined(property), useUnmergedTree = true)
        assertEquals(expected, node.fetchSemanticsNode().config[property])
    }

    @Test
    fun unknownProgressIsDifferentFromZeroAndCompletionIsNeverRoundedUp() {
        var value by mutableStateOf<Float?>(null)
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    MochiTaskProgressCard("Backup", value)
                }
            }
        }
        checkRange(ProgressBarRangeInfo.Indeterminate)
        rule.onNodeWithText("0%").assertDoesNotExist()
        rule.runOnIdle { value = Float.NaN }
        checkRange(ProgressBarRangeInfo(0f, 0f..1f))
        rule.onNodeWithText("0%").assertExists()
        rule.runOnIdle { value = 0.999f }
        rule.onNodeWithText("99%").assertExists()
        rule.runOnIdle { value = 1.1f }
        checkRange(ProgressBarRangeInfo(1f, 0f..1f))
        rule.onNodeWithText("100%").assertExists()
    }

    @Test
    fun cancellingAndRetryingBeforeThePreviousBarLeavesKeepsOneTask() {
        var value by mutableStateOf<Float?>(null)
        value = 0.5f
        var calls = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTaskProgressCard("Recording", value, status = "Sending", rate = if (value == null) null else "2 MB/s") {
                        MochiButton(onClick = { calls++ }) { Text("Cancel") }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(64)
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(1, calls)
        repeat(4) {
            value = null
            rule.mainClock.advanceTimeBy(64)
            value = 0.25f
            rule.mainClock.advanceTimeBy(64)
        }
        rule.mainClock.advanceTimeBy(1200)
        checkRange(ProgressBarRangeInfo(0.25f, 0f..1f))
        rule.onNodeWithText("25%").assertExists()
        rule.onNodeWithText("2 MB/s").assertExists()
        rule.onNodeWithText("Recording").assertExists()
    }
}
