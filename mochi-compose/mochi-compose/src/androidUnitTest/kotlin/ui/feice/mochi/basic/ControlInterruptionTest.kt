// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ui.feice.mochi.navigation.MochiSidebarState

@RunWith(RobolectricTestRunner::class)
class ControlInterruptionTest {
    private val clock = BroadcastFrameClock()
    private var nanos = 0L

    private fun frame(ms: Int = 16) {
        nanos += ms * 1_000_000L
        clock.sendFrame(nanos)
    }

    private fun CoroutineScope.start(block: suspend () -> Unit) =
        launch(Dispatchers.Unconfined + clock, start = CoroutineStart.UNDISPATCHED) { block() }

    @Test
    fun sidebarToggleCarriesMotionButSettlingAndGestureTakeoverClearIt() = runBlocking {
        val state = MochiSidebarState(false)
        state.scope = CoroutineScope(coroutineContext + Dispatchers.Unconfined + clock)
        state.open()
        repeat(5) { frame() }
        val start = state.progress
        val velocity = state.anim.velocity
        assertTrue(start in 0.01f..0.95f && velocity > 0f)
        state.toggle()
        frame()
        assertEquals(start, state.progress, 0.0001f)
        assertEquals(velocity, state.anim.velocity, 0.001f)
        frame(4)
        assertTrue(state.progress > start)
        state.toggle()
        repeat(80) { frame() }
        assertTrue(state.isOpen)
        assertEquals(1f, state.progress, 0f)
        assertEquals(0f, state.anim.velocity, 0f)

        // 最后一次 move 比跟手协程先到，松手后必须从最后的进度接着走。
        state.settle(open = false, velocity = 1.5f, start = 0.42f)
        frame()
        assertEquals(0.42f, state.progress, 0.0001f)
        assertEquals(1.5f, state.anim.velocity, 0.001f)
        repeat(80) { frame() }
        assertFalse(state.isOpen)
        assertEquals(0f, state.progress, 0f)
        assertEquals(0f, state.anim.velocity, 0f)
    }

    @Test
    fun sliderChangesDirectionWithoutResettingSpeedAndReleasesFromTheFinger() = runBlocking {
        val slider = StepSliderMotion(0f)
        val forward = start { slider.settle(4f, false) }
        repeat(4) { frame() }
        val current = slider.value
        forward.cancelAndJoin()
        val reverse = start { slider.settle(0f, false) }
        frame()
        assertEquals(current, slider.value, 0.0001f)
        frame(4)
        assertTrue(slider.value > current)
        reverse.cancelAndJoin()
        slider.dragTo(2.4f)
        slider.settle(2f, false)
        assertEquals(2.4f, slider.value, 0f)
        val dragging = slider.gesture
        slider.release(5f)
        assertTrue(slider.gesture != dragging)
        val settle = start { slider.settle(2f, false) }
        frame()
        assertEquals(2.4f, slider.value, 0.0001f)
        frame(4)
        assertTrue(slider.value > 2.4f)
        repeat(80) { frame() }
        assertTrue(settle.isCompleted)
        assertEquals(2f, slider.value, 0f)
    }

    @Test
    fun sliderCancelledDragAndReducedMotionCannotLeaveAStaleRelease() = runBlocking {
        val slider = StepSliderMotion(2f)
        slider.dragTo(2.3f)
        slider.release(0f)
        val cancel = start { slider.settle(2f, false) }
        frame()
        frame()
        assertTrue(slider.value < 2.3f)
        cancel.cancelAndJoin()
        slider.dragTo(0.2f)
        slider.release(-5f)
        slider.settle(0f, true)
        assertEquals(0f, slider.value, 0f)
        val resume = start { slider.settle(1f, false) }
        frame()
        frame(4)
        assertTrue(slider.value > 0f)
        repeat(80) { frame() }
        assertTrue(resume.isCompleted)
        assertEquals(1f, slider.value, 0f)
    }

    @Test
    fun reopeningNearTheEndDoesNotExtrapolatePastTheAnchorScale() {
        val close = DialogMotionSegment.OpenDefault.reverseTo(nextClosing = true, currentProgress = 1.02f)
        val scale = close.enterScale(0.998f)
        val reopen = close.reverseTo(nextClosing = false, currentProgress = 0.998f)
        assertEquals(scale, reopen.enterScale(0.998f), 0.0001f)
        assertEquals(scale, reopen.enterScale(0.98f), 0.0001f)
        assertEquals(1f, reopen.enterScale(1f), 0.0001f)
    }
}
