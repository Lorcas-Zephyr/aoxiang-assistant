// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class MochiTooltipTest {
    @get:Rule val rule = createComposeRule()

    private val viewport = MutableInteractionSource()
    private val enabled = mutableStateOf(true)
    private val attached = mutableStateOf(true)
    private var taps = 0

    private fun showAnchor() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(
                    Modifier.fillMaxSize().testTag("viewport").hoverable(viewport),
                    contentAlignment = Alignment.Center,
                ) {
                    if (attached.value) {
                        MochiTooltip("Add a copy", enabled = enabled.value) {
                            MochiIconButton(onClick = { taps++ }, modifier = Modifier.testTag("button")) { Text("+") }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(48L)
    }

    @Test
    fun longPressShowsTheLabelWithoutTriggeringTheButton() {
        showAnchor()
        // Foundation 将锚点语义合并到提示节点，事件仍需从实际按钮的中心发出。
        val button = rule.onNodeWithTag("button", useUnmergedTree = true)
        button.performTouchInput { click() }
        rule.mainClock.advanceTimeBy(64L)
        rule.onNodeWithText("Add a copy").assertDoesNotExist()
        rule.runOnIdle { assertEquals(1, taps) }
        button.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(800L)
        rule.onNodeWithText("Add a copy").assertExists()
        button.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(2000L)
        rule.onNodeWithText("Add a copy").assertDoesNotExist()
        rule.runOnIdle { assertEquals(1, taps) }
    }

    @Test
    fun disablingTheTooltipDismissesItAndLeavesTheButtonActive() {
        showAnchor()
        val longPress = SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
        rule.onNode(longPress).performSemanticsAction(SemanticsActions.OnLongClick)
        rule.mainClock.advanceTimeBy(64L)
        rule.onNodeWithText("Add a copy").assertExists()
        rule.runOnIdle { enabled.value = false }
        rule.mainClock.advanceTimeBy(64L)
        rule.onNode(longPress).assertDoesNotExist()
        rule.onNodeWithText("Add a copy").assertDoesNotExist()
        rule.onNodeWithTag("button", useUnmergedTree = true).performTouchInput { click() }
        rule.runOnIdle { assertEquals(1, taps) }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun mouseExitAndAnchorDisposalDismissTheTooltip() {
        showAnchor()
        val window = rule.onNodeWithTag("viewport")
        window.performMouseInput {
            enter(Offset(8f, center.y))
            moveTo(center)
        }
        rule.mainClock.advanceTimeBy(64L)
        rule.onNodeWithText("Add a copy").assertExists()
        // 弹层加入后第一帧可能只派发 Move。连续移动直到指针越过锚点，仍留在宿主窗口内。
        window.performMouseInput {
            moveTo(Offset(80f, center.y))
            moveTo(Offset(8f, center.y))
        }
        rule.runOnIdle { Snapshot.sendApplyNotifications() }
        rule.mainClock.advanceTimeBy(128L)
        rule.onNodeWithText("Add a copy").assertDoesNotExist()
        window.performMouseInput { moveTo(center) }
        rule.mainClock.advanceTimeBy(64L)
        rule.onNodeWithText("Add a copy").assertExists()
        rule.runOnIdle {
            attached.value = false
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeBy(64L)
        rule.onNodeWithText("Add a copy").assertDoesNotExist()
    }

    @Test
    fun positionFlipsBelowAndClampsBothWindowEdges() {
        val position = TooltipPosition(gap = 6, margin = 8)
        fun locate(anchor: IntRect, width: Int = 100) =
            position.calculatePosition(anchor, IntSize(300, 200), LayoutDirection.Rtl, IntSize(width, 40))

        assertEquals(IntOffset(100, 54), locate(IntRect(130, 100, 170, 140)))
        assertEquals(IntOffset(8, 46), locate(IntRect(0, 0, 40, 40)))
        assertEquals(IntOffset(192, 114), locate(IntRect(260, 160, 300, 200)))
        assertEquals(IntOffset(2, 46), locate(IntRect(0, 0, 40, 40), width = 296))
        assertEquals(IntOffset(0, 46), locate(IntRect(0, 0, 40, 40), width = 310))
    }
}
