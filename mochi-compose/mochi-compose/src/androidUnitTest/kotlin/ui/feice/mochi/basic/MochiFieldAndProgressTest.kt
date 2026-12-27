// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class MochiFieldAndProgressTest {
    @OptIn(ExperimentalTestApi::class)
    @get:Rule
    val rule = createComposeRule(
        effectContext = object : MotionDurationScale {
            override val scaleFactor = 1f
        },
    )

    @Test
    fun iconSlotsKeepTheErrorOnTheEditableNodeUntilItIsCleared() {
        val error = mutableStateOf<String?>("Missing @")
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiTextField(
                    value = "name",
                    onValueChange = {},
                    error = error.value,
                    supportingText = "Email address",
                    leading = { Spacer(Modifier.size(20.dp).testTag("leading")) },
                    trailing = { Spacer(Modifier.size(20.dp).testTag("trailing")) },
                )
            }
        }
        val input = rule.onNode(hasSetTextAction(), useUnmergedTree = true)
        assertEquals("Missing @", input.fetchSemanticsNode().config[SemanticsProperties.Error])
        rule.onNodeWithTag("leading", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("trailing", useUnmergedTree = true).assertExists()
        rule.runOnIdle { error.value = null }
        assertFalse(input.fetchSemanticsNode().config.contains(SemanticsProperties.Error))
    }

    @Test
    fun clearingAnErrorCancelsTheShakeAtTheOriginalPosition() {
        val trigger = mutableStateOf<String?>(null)
        val reduce = mutableStateOf(false)
        lateinit var offset: () -> Float
        var applied: String? = null
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduce.value) {
                val shake = rememberMochiShake(trigger.value)
                val current = trigger.value
                SideEffect {
                    applied = current
                    offset = { shake.value }
                }
                Spacer(Modifier.size(44.dp))
            }
        }
        rule.mainClock.advanceTimeBy(32L)
        rule.runOnIdle {
            trigger.value = "Invalid"
            Snapshot.sendApplyNotifications()
        }
        // 等首个非零位移再撤销，避免把固定时刻当作动画已经起步。
        rule.mainClock.advanceTimeBy(32L)
        rule.runOnIdle { assertEquals("Invalid", applied) }
        rule.mainClock.advanceTimeUntil(timeoutMillis = 500L) { offset() != 0f }
        rule.runOnIdle {
            assertTrue(offset() != 0f)
            trigger.value = null
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeBy(32L)
        rule.runOnIdle {
            assertEquals(0f, offset(), 0f)
            reduce.value = true
            trigger.value = "Invalid"
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeBy(64L)
        rule.runOnIdle { assertEquals(0f, offset(), 0f) }
    }

    @Test
    fun barAndRingDistinguishUnknownTotalsFromZeroWithReducedMotion() {
        val progress = mutableStateOf<Float?>(null)
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    Column {
                        val current = progress.value
                        if (current == null) {
                            MochiProgressBar(modifier = Modifier.testTag("bar"))
                        } else {
                            MochiProgressBar(current, Modifier.testTag("bar"))
                        }
                        MochiProgressRing(current, Modifier.testTag("ring"))
                    }
                }
            }
        }
        val bar = rule.onNodeWithTag("bar")
        val ring = rule.onNodeWithTag("ring")
        val key = SemanticsProperties.ProgressBarRangeInfo
        fun assertRanges(expected: ProgressBarRangeInfo) {
            assertEquals(expected, bar.fetchSemanticsNode().config[key])
            assertEquals(expected, ring.fetchSemanticsNode().config[key])
        }
        bar.assertHeightIsEqualTo(MochiProgressDefaults.BarHeight)
        ring.assertHeightIsEqualTo(MochiProgressDefaults.RingSize)
        assertRanges(ProgressBarRangeInfo.Indeterminate)
        rule.runOnIdle { progress.value = Float.NaN }
        assertRanges(ProgressBarRangeInfo(0f, 0f..1f))
        rule.runOnIdle { progress.value = 0.5f }
        assertRanges(ProgressBarRangeInfo(0.5f, 0f..1f))
        rule.runOnIdle { progress.value = 2f }
        assertRanges(ProgressBarRangeInfo(1f, 0f..1f))
    }
}
