// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
@OptIn(ExperimentalTestApi::class)
class MochiHoldButtonKeyTest {
    @get:Rule val rule = createComposeRule()
    private val button get() = rule.onNodeWithTag("hold")
    private val requester = FocusRequester()
    private val otherRequester = FocusRequester()
    private var enabled by mutableStateOf(true)
    private var windowFocused by mutableStateOf(true)
    private var confirms = 0

    private fun advance(millis: Long) {
        rule.runOnIdle { Snapshot.sendApplyNotifications() }
        rule.mainClock.advanceTimeBy(millis)
        rule.waitForIdle()
    }

    private fun content(reduceMotion: Boolean = false) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val host = LocalWindowInfo.current
            val window = remember(host) {
                object : WindowInfo by host {
                    override val isWindowFocused: Boolean get() = windowFocused
                }
            }
            CompositionLocalProvider(LocalWindowInfo provides window, LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(systemBarAppearance = false) {
                    Column {
                        MochiHoldButton(
                            onConfirm = { confirms++ },
                            modifier = Modifier.testTag("hold").focusRequester(requester),
                            enabled = enabled,
                            holdMillis = 400,
                        ) { Text("Delete") }
                        Box(Modifier.size(16.dp).focusRequester(otherRequester).focusable())
                    }
                }
            }
        }
        advance(32L)
        rule.runOnIdle { requester.requestFocus() }
        button.assertIsFocused()
    }

    @Test
    fun enterAndSpaceEachNeedAContinuousHoldEvenWithMotionDisabled() {
        content(reduceMotion = true)
        for (key in listOf(Key.Enter, Key.Spacebar, Key.NumPadEnter)) {
            button.performKeyInput { keyDown(key) }
            advance(320L)
            button.performKeyInput { keyUp(key) }
        }
        advance(512L)
        assertEquals(0, confirms)
        button.performKeyInput { keyDown(Key.Enter) }
        advance(448L)
        assertEquals(1, confirms)
        button.performKeyInput { keyUp(Key.Enter) }
        // 第二次按下仍在第一次确认后的 250ms 停顿内。旧复位任务不能打断新计时。
        advance(32L)
        button.performKeyInput { keyDown(Key.Spacebar) }
        advance(320L)
        assertEquals(1, confirms)
        advance(160L)
        assertEquals(2, confirms)
        button.performKeyInput { keyUp(Key.Spacebar) }
    }

    @Test
    fun keyRepeatsAndOverlappingKeysDoNotRestartTheTimer() {
        content()
        button.performKeyInput { keyDown(Key.NumPadEnter) }
        advance(208L)
        button.performKeyInput {
            advanceEventTime(1200L)
            keyDown(Key.Spacebar)
        }
        advance(240L)
        assertEquals(1, confirms)
        button.performKeyInput {
            keyUp(Key.NumPadEnter)
            advanceEventTime(1200L)
        }
        advance(800L)
        button.performKeyInput { keyUp(Key.Spacebar) }
        assertEquals(1, confirms)
    }

    @Test
    fun focusLossWindowDeactivationAndDisablingCancelPendingConfirmation() {
        content()
        button.performKeyInput { keyDown(Key.Spacebar) }
        advance(192L)
        rule.runOnIdle { otherRequester.requestFocus() }
        advance(512L)
        button.assertIsNotFocused()
        button.performKeyInput { keyUp(Key.Spacebar) }
        assertEquals(0, confirms)

        rule.runOnIdle { requester.requestFocus() }
        button.performKeyInput { keyDown(Key.Enter) }
        advance(192L)
        rule.runOnIdle { windowFocused = false }
        advance(512L)
        button.performKeyInput { keyUp(Key.Enter) }
        assertEquals(0, confirms)

        rule.runOnIdle { windowFocused = true }
        advance(32L)
        button.assertIsFocused()
        button.performKeyInput { keyDown(Key.Spacebar) }
        advance(192L)
        rule.runOnIdle { enabled = false }
        advance(512L)
        button.assertIsNotEnabled()
        button.performKeyInput { keyUp(Key.Spacebar) }
        assertEquals(0, confirms)
    }

    @Test
    fun touchAndKeyboardShareOneHoldAndAccessibilityStillConfirmsDirectly() {
        content()
        button.performTouchInput { down(center) }
        advance(160L)
        button.performKeyInput { keyDown(Key.Enter) }
        advance(320L)
        assertEquals(1, confirms)
        button.performTouchInput { up() }
        advance(720L)
        button.performKeyInput { keyUp(Key.Enter) }
        assertEquals(1, confirms)
        button.performSemanticsAction(SemanticsActions.OnLongClick)
        rule.runOnIdle { assertEquals(2, confirms) }
    }
}
