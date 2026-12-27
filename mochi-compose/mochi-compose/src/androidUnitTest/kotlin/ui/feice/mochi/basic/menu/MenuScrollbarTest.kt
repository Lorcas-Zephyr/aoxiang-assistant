// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.runtime.State
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.gesture.MochiController

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MenuScrollbarTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun longPickerFlingCrossesEitherEdgeAndASecondTouchCanTakeOver() {
        val clock = rule.mainClock
        clock.autoAdvance = false
        val controller = MochiController().apply { maxScroll = 1200f }
        lateinit var scroller: DropdownScroller
        rule.setContent {
            scroller = DropdownScroller(controller, rememberCoroutineScope(), Density(1f)).apply { viewport = 400f }
        }
        for (direction in listOf(1f, -1f)) {
            val edge = if (direction > 0f) 0f else controller.maxScroll
            rule.runOnIdle {
                scroller.snapTo(edge)
                scroller.dragBy(120f * direction)
                assertTrue(scroller.isOverscrolled)
                scroller.fling(600f * direction)
            }
            clock.advanceTimeBy(400L)
            rule.runOnIdle {
                assertTrue((controller.scroll - edge) * direction > 60f)
                assertTrue(!scroller.isOverscrolled)
                assertTrue(scroller.stop())
                val before = controller.scroll
                scroller.dragBy(24f * direction)
                assertEquals(before - 24f * direction, controller.scroll, 0.01f)
                scroller.settle()
            }
        }
    }

    @Test
    fun scrollBurstExtendsOneTimeoutAndInterruptsFade() {
        val clock = rule.mainClock
        clock.autoAdvance = false
        val controller = MochiController()
        lateinit var alpha: State<Float>
        fun update(block: () -> Unit) {
            rule.runOnIdle {
                block()
                Snapshot.sendApplyNotifications()
            }
        }
        rule.setContent {
            alpha = rememberMenuScrollbarAlpha(controller) { clock.currentTime }
        }
        clock.advanceTimeByFrame()
        assertEquals(0f, alpha.value, 0f)
        update { controller.maxScroll = 500f }
        clock.advanceTimeByFrame()
        assertEquals(1f, alpha.value, 0f)
        repeat(10) {
            update { controller.scroll += 10f }
            clock.advanceTimeBy(48)
        }
        clock.advanceTimeBy(600)
        assertEquals(1f, alpha.value, 0f)
        clock.advanceTimeBy(112)
        assertTrue("Expected a single fade after the last scroll, got ${alpha.value}", alpha.value > 0f && alpha.value < 1f)
        update { controller.scroll += 10f }
        clock.advanceTimeByFrame()
        assertEquals(1f, alpha.value, 0f)
        clock.advanceTimeBy(900)
        assertEquals(0f, alpha.value, 0f)
        update { controller.scroll += 10f }
        clock.advanceTimeByFrame()
        assertEquals(1f, alpha.value, 0f)
        update { controller.maxScroll = 0f }
        clock.advanceTimeByFrame()
        assertEquals(0f, alpha.value, 0f)
    }
}
