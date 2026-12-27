// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class MochiTriStateCheckboxTest {
    @get:Rule val rule = createComposeRule()

    private fun showing(state: ToggleableState) = SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    @Test
    fun clickDelegatesTheMixedSelectionToTheCaller() {
        var state by mutableStateOf(ToggleableState.Indeterminate)
        var clicks = 0
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiTriStateCheckbox(state, { clicks++ }, Modifier.testTag("all"))
            }
        }
        val item = rule.onNodeWithTag("all")
        item.assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp)
        item.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
        item.performClick().assert(showing(ToggleableState.Indeterminate))
        rule.runOnIdle { state = ToggleableState.On }
        item.assert(showing(ToggleableState.On)).performTouchInput { click() }
        rule.runOnIdle { state = ToggleableState.Off }
        item.assert(showing(ToggleableState.Off))
        rule.runOnIdle { assertEquals(2, clicks) }
    }

    @Test
    fun disabledAndDisplayOnlyControlsDoNotHandleInput() {
        var clicks = 0
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                Column {
                    MochiTriStateCheckbox(ToggleableState.Indeterminate, { clicks++ }, Modifier.testTag("disabled"), enabled = false)
                    MochiTriStateCheckbox(ToggleableState.On, null, Modifier.testTag("passive"))
                }
            }
        }
        rule.onNodeWithTag("disabled")
            .assertIsNotEnabled()
            .assertHasNoClickAction()
            .assert(showing(ToggleableState.Indeterminate))
            .performTouchInput { click() }
        rule.onNodeWithTag("passive")
            .assertHasNoClickAction()
            .assertWidthIsEqualTo(MochiCheckboxDefaults.Size)
            .assertHeightIsEqualTo(MochiCheckboxDefaults.Size)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
        rule.runOnIdle { assertEquals(0, clicks) }
    }

    @Test
    fun reversingAMarkKeepsTheDiscFullAndReducedMotionSettlesBothSprings() {
        var state by mutableStateOf(ToggleableState.Indeterminate)
        var reduce by mutableStateOf(false)
        lateinit var motion: TriStateCheckMotion
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                motion = rememberTriStateCheckMotion(state)
            }
        }
        advance(2)
        assertEquals(1f, motion.dash.value, 0f)
        state = ToggleableState.On
        advance(6)
        val middle = motion.dash.value
        assertTrue(middle in 0.01f..0.99f)
        assertTrue(motion.dash.velocity < 0f)
        assertEquals(1f, motion.fill.value, 0f)
        state = ToggleableState.Indeterminate
        advance(1)
        assertTrue(motion.dash.value in 0.01f..middle)
        assertTrue(motion.dash.velocity < 0f)
        advance(5)
        assertTrue(motion.dash.velocity > 0f)
        assertEquals(1f, motion.fill.value, 0f)
        state = ToggleableState.Off
        advance(5)
        assertTrue(motion.fill.value in 0.01f..0.99f)
        reduce = true
        advance(2)
        assertEquals(0f, motion.fill.value, 0f)
        assertEquals(0f, motion.fill.velocity, 0f)
        assertEquals(0f, motion.dash.velocity, 0f)
        state = ToggleableState.Indeterminate
        advance(2)
        assertEquals(1f, motion.fill.value, 0f)
        assertEquals(1f, motion.dash.value, 0f)
    }

    @Test
    fun selectingPartOfAnEmptyGroupDrawsTheDashFromTheFirstFrame() {
        var state by mutableStateOf(ToggleableState.Off)
        lateinit var motion: TriStateCheckMotion
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                motion = rememberTriStateCheckMotion(state)
            }
        }
        advance(2)
        state = ToggleableState.Indeterminate
        advance(4)
        assertTrue(motion.fill.value in 0.01f..0.99f)
        assertEquals(1f, motion.dash.value, 0f)
        state = ToggleableState.Off
        advance(4)
        assertTrue(motion.fill.value in 0.01f..0.99f)
        assertEquals(1f, motion.dash.value, 0f)
    }

    private fun advance(frames: Int) {
        rule.runOnIdle { Snapshot.sendApplyNotifications() }
        repeat(frames) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
    }
}
