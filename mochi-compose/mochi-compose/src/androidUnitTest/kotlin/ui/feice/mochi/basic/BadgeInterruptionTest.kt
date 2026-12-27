// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class BadgeInterruptionTest {
    @get:Rule val rule = createComposeRule()

    private fun advance(ms: Long) {
        // 手动时钟不会推进 Android 主线程。先提交外部状态，再逐帧完成重组、测量和图层更新。
        rule.runOnIdle { Snapshot.sendApplyNotifications() }
        if (ms >= 1000L) {
            rule.mainClock.advanceTimeBy(ms)
            rule.waitForIdle()
        } else {
            repeat((ms / 16L).toInt()) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
            }
        }
    }

    @Test
    fun replacingTheValueDuringDismissalReturnsToFullSize() {
        var value by mutableStateOf<String?>("1")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    Box { MochiBadge(value) }
                }
            }
        }
        advance(48L)
        val height = rule.onNodeWithText("1").fetchSemanticsNode().boundsInRoot.height
        assertTrue(height > 0f)
        value = null
        advance(64L)
        val shrinking = rule.onNodeWithText("1").fetchSemanticsNode().boundsInRoot.height
        assertTrue("before=$height, shrinking=$shrinking", shrinking > 0f && shrinking < height)
        for (n in 2..7) {
            value = n.toString()
            advance(48L)
        }
        advance(1200L)
        assertEquals(height, rule.onNodeWithText("7").fetchSemanticsNode().boundsInRoot.height, 0.01f)
        value = null
        advance(1200L)
        rule.onNodeWithText("7").assertDoesNotExist()
    }

    @Test
    fun dotChangesSizeContinuouslyAndReduceMotionSettlesIt() {
        var value by mutableStateOf("")
        var reduce by mutableStateOf(false)
        var height = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                    Box { MochiBadge(value, Modifier.onSizeChanged { height = it.height }) }
                }
            }
        }
        advance(48L)
        assertEquals(10, height)
        value = "12"
        advance(96L)
        assertTrue("height=$height", height in 11..17)
        value = ""
        advance(48L)
        reduce = true
        advance(64L)
        assertEquals(10, height)
        value = "99"
        advance(64L)
        assertEquals(18, height)
        rule.onNodeWithText("99").assertExists()
    }
}
