// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class MochiMarqueeTextTest {
    @OptIn(ExperimentalTestApi::class)
    @get:Rule
    val rule = createComposeRule(
        effectContext = object : MotionDurationScale {
            override val scaleFactor = 1f
        },
    )

    private val longName = "Moonrise over the lake and the old harbour.wav"
    private val range = SemanticsProperties.HorizontalScrollAxisRange
    private val scrolls = SemanticsMatcher.keyIsDefined(range)

    private fun updateAndAdvance(millis: Long, update: () -> Unit) {
        // 手动时钟只驱动 Compose。先让主线程收到状态变化，再为替换图层留出首帧测量。
        rule.runOnIdle {
            update()
            Snapshot.sendApplyNotifications()
        }
        val deadline = rule.mainClock.currentTime + millis
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(deadline - rule.mainClock.currentTime)
        rule.waitForIdle()
    }

    @Test
    fun onePassReturnsToTheStartAndStops() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiMarqueeText(longName, Modifier.width(96.dp), style = TextStyle(fontSize = 18.sp), velocity = 240.dp, pauseMillis = 16)
            }
        }
        rule.mainClock.advanceTimeBy(64)
        val axis = rule.onNode(scrolls, useUnmergedTree = true).fetchSemanticsNode().config[range]
        rule.mainClock.advanceTimeBy(224)
        assertTrue(axis.value() > 0 && axis.value() < axis.maxValue())
        rule.mainClock.advanceTimeBy((axis.maxValue() * 2000f / 240f).toLong() + 600)
        assertEquals(0f, axis.value(), 0f)
        rule.mainClock.advanceTimeBy(480)
        assertEquals(0f, axis.value(), 0f)
    }

    @Test
    fun narrowingTheViewportOnTheReturnTripKeepsMovingTowardTheStart() {
        var width by mutableStateOf(96.dp)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiMarqueeText(longName, Modifier.width(width), style = TextStyle(fontSize = 18.sp), velocity = 240.dp, pauseMillis = 0)
            }
        }
        rule.mainClock.advanceTimeBy(64)
        val axis = rule.onNode(scrolls, useUnmergedTree = true).fetchSemanticsNode().config[range]
        val oldEnd = axis.maxValue()
        rule.mainClock.advanceTimeBy((oldEnd * 1000f / 240f).toLong() + 192)
        val before = axis.value()
        assertTrue(before > 0 && before < oldEnd)
        updateAndAdvance(64) { width = 64.dp }
        rule.mainClock.advanceTimeBy(160)
        assertTrue(axis.maxValue() > oldEnd)
        assertTrue(axis.value() < before)
    }

    @Test
    fun motionCanBeDisabledAndTextReplacedMidScroll() {
        var name by mutableStateOf(longName)
        var reduce by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                MochiMarqueeText(name, Modifier.width(96.dp), style = TextStyle(fontSize = 18.sp), pauseMillis = 0)
            }
        }
        rule.mainClock.advanceTimeBy(320)
        assertTrue(rule.onNode(scrolls, useUnmergedTree = true).fetchSemanticsNode().config[range].value() > 0)
        updateAndAdvance(64) { reduce = true }
        rule.onNode(scrolls, useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText(longName).assertExists()
        updateAndAdvance(1000) {
            reduce = false
            name = "a\nb"
        }
        rule.onNodeWithText("a b").assertExists()
        rule.onNodeWithText(longName).assertDoesNotExist()
        assertEquals(0f, rule.onNode(scrolls, useUnmergedTree = true).fetchSemanticsNode().config[range].maxValue(), 0f)
    }
}
