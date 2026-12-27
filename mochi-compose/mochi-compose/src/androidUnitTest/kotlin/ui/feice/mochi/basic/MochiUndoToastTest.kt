// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class MochiUndoToastTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var state: MochiToastState
    private lateinit var scope: CoroutineScope

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun host() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    state = rememberMochiToastState()
                    scope = rememberCoroutineScope()
                    MochiToastHost(state)
                }
            }
        }
        advance(64L)
    }

    @Test
    fun countdownStopsWhileHeldAndTimeoutReleasesTheNextToast() {
        host()
        rule.runOnIdle {
            state.showUndo("Removed", "Undo", durationMillis = 1200L) { error("unexpected undo") }
            scope.launch { state.enqueue("Next", durationMillis = 5000L) }
        }
        repeat(6) { advance(16L) }
        val undo = rule.onNodeWithText("Undo")
        undo.assertIsDisplayed().assertHasClickAction()
        undo.performTouchInput { down(center) }
        repeat(3) { advance(16L) }
        advance(2000L)
        rule.runOnIdle { assertEquals("Removed", state.current?.title) }
        undo.performTouchInput {
            moveBy(Offset(0f, 24f))
            advanceEventTime(100L)
            up()
        }
        repeat(3) { advance(16L) }
        advance(400L)
        rule.runOnIdle { assertEquals("Removed", state.current?.title) }
        advance(1400L)
        repeat(4) { advance(16L) }
        rule.runOnIdle { assertEquals("Next", state.current?.title) }
    }

    @Test
    fun undoIsNamedAndCanBeDismissedWithoutRunningTheAction() {
        host()
        var count = 0
        rule.runOnIdle {
            state.showUndo("Removed", "Undo") {
                count++
                state.show("Restored")
            }
        }
        repeat(6) { advance(16L) }
        rule.onNodeWithText("Undo").performClick()
        repeat(6) { advance(16L) }
        rule.runOnIdle {
            assertEquals(1, count)
            assertEquals("Restored", state.current?.title)
            state.showUndo("Removed", "Undo") { count++ }
        }
        repeat(6) { advance(16L) }
        rule.onNodeWithText("Undo").performSemanticsAction(SemanticsActions.Dismiss)
        rule.runOnIdle {
            assertEquals(1, count)
            assertNull(state.current)
        }
    }
}
