// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.picker.CalendarMark
import ui.feice.mochi.picker.RangeSegment
import ui.feice.mochi.picker.rememberCalendarBands
import ui.feice.mochi.picker.rememberCalendarMark
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class GestureInterruptionTest {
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
    fun passingThroughTheSameStepAgainBeforeRecompositionEmitsBothChanges() {
        val changes = mutableListOf<Int>()
        var value by mutableIntStateOf(0)
        var rtl by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    MochiStepSlider(
                        value = value,
                        onValueChange = {
                            value = it
                            changes.add(it)
                        },
                        count = 5,
                        modifier = Modifier.testTag("slider"),
                    )
                }
            }
        }
        for (rightToLeft in listOf(false, true)) {
            rtl = rightToLeft
            advance(64L)
            changes.clear()
            rule.onNodeWithTag("slider").performTouchInput {
                val origin = Offset(if (rightToLeft) width - centerY else centerY, centerY)
                down(origin)
                moveTo(center)
                moveTo(origin)
                up()
            }
            advance(64L)
            assertEquals(listOf(2, 0), changes)
            assertEquals(0, value)
        }
    }

    @Test
    fun cardStackReversesFromMeasuredHeightAndSettlesWhenMotionIsDisabled() {
        var expanded by mutableStateOf(false)
        var reduce by mutableStateOf(false)
        var height = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                    Box {
                        MochiCardStack(
                            items = persistentListOf(1, 2, 3),
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            modifier = Modifier.onSizeChanged { height = it.height },
                        ) { Box(Modifier.height(64.dp)) }
                    }
                }
            }
        }
        advance(64L)
        val closed = height
        assertTrue(closed > 0)
        expanded = true
        advance(96L)
        val opening = height
        assertTrue(opening > closed)
        expanded = false
        advance(32L)
        assertTrue(height >= opening)
        repeat(4) {
            expanded = !expanded
            advance(48L)
            assertTrue(height > closed)
        }
        reduce = true
        advance(64L)
        assertEquals(closed, height)
        expanded = true
        advance(64L)
        assertTrue(height > opening)
    }

    @Test
    fun calendarKeepsCommonWeeksAndReversesTheOutgoingWeekWithoutABlankFrame() {
        val common = RangeSegment(1, 0, 6, false, false)
        val first = RangeSegment(2, 0, 2, false, true)
        val second = RangeSegment(2, 0, 5, false, true)
        var end by mutableStateOf(first)
        var reduce by mutableStateOf(false)
        lateinit var bands: Map<RangeSegment, MochiSpringState>
        lateinit var mark: CalendarMark
        rule.mainClock.autoAdvance = false
        rule.setContent {
            bands = rememberCalendarBands(listOf(common, end), reduce)
            mark = rememberCalendarMark(
                target = Offset(end.endCol + 0.5f, 2.5f),
                enter = MochiMotionTokens.Pop,
                exit = MochiMotionTokens.Settle,
                reduce = reduce,
            )
            Box(Modifier.height(44.dp))
        }
        advance(48L)
        end = second
        advance(96L)
        assertEquals(1f, bands.getValue(common).value, 0f)
        assertTrue(bands.getValue(first).value in 0.01f..0.99f)
        assertTrue(bands.getValue(second).value in 0.01f..0.99f)
        assertTrue(mark.center.x in 2.51f..5.49f)
        end = first
        advance(32L)
        assertTrue(bands.getValue(first).value > 0f)
        assertTrue(bands.getValue(second).value > 0f)
        reduce = true
        advance(48L)
        assertEquals(setOf(common, first), bands.keys)
        assertEquals(1f, bands.getValue(first).value, 0f)
        assertEquals(Offset(2.5f, 2.5f), mark.center)
    }

    @Test
    fun repeatedErrorsContinueTheShakeAndClearingStopsIt() {
        var trigger by mutableStateOf<String?>(null)
        lateinit var offset: MochiSpringState
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                offset = rememberMochiShake(trigger)
                Box(Modifier.height(44.dp))
            }
        }
        advance(48L)
        trigger = "first"
        advance(48L)
        assertTrue(offset.value > 0f)
        trigger = "second"
        advance(16L)
        assertTrue(offset.value > 0f)
        trigger = null
        advance(48L)
        assertEquals(0f, offset.value, 0f)
        assertEquals(0f, offset.velocity, 0f)
    }
}
