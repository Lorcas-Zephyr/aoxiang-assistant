// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MochiSpringStateTest {
    private val clock = BroadcastFrameClock()
    private var nanos = 0L

    private fun step(millis: Int = 16) {
        nanos += millis * 1_000_000L
        clock.sendFrame(nanos)
    }

    private fun CoroutineScope.start(block: suspend () -> Unit) =
        launch(Dispatchers.Unconfined + clock, start = CoroutineStart.UNDISPATCHED) { block() }

    @Test
    fun cancellingTheOwnerKeepsPositionAndVelocityForTheNextTarget() = runBlocking {
        val state = MochiSpringState(0f)
        val first = start { state.animateTo(1f) }
        repeat(5) { step() }
        val x = state.value
        val v = state.velocity
        assertTrue(x in 0.1f..0.8f && v > 0f)
        first.cancelAndJoin()
        assertEquals(v, state.velocity, 0f)
        val second = start { state.animateTo(0f) }
        step()
        assertEquals(x, state.value, 0.0001f)
        assertEquals(v, state.velocity, 0.001f)
        step(4)
        assertTrue(state.value > x)
        repeat(80) { step() }
        assertTrue(second.isCompleted)
        assertEquals(0f, state.value, 0f)
        assertEquals(0f, state.velocity, 0f)
        assertFalse(state.isRunning)
    }

    @Test
    fun dragTakesOverAndReleaseUsesUnitsPerSecond() = runBlocking {
        val state = MochiSpringState(0f)
        val opening = start { state.animateTo(1f) }
        repeat(4) { step() }
        state.snapTo(0.4f)
        assertTrue(opening.isCancelled)
        assertEquals(0f, state.velocity, 0f)
        val release = start { state.animateTo(0f, initialVelocity = 2f) }
        step()
        step(4)
        assertTrue(state.value > 0.4f)
        release.cancelAndJoin()
        state.snapTo(0f)
        assertEquals(0f, state.value, 0f)
    }

    @Test
    fun pulseHasOneContinuousCompressionAndReboundAtDifferentRefreshRates() = runBlocking {
        for (dt in listOf(8, 11, 16)) {
            val state = MochiSpringState(1f)
            val job = start { state.pulse(1f, -0.2f) }
            var min = 1f
            var max = 1f
            repeat(1000 / dt) {
                step(dt)
                min = minOf(min, state.value)
                max = maxOf(max, state.value)
            }
            assertTrue(job.isCompleted)
            assertEquals(0.8f, min, 0.004f)
            assertTrue(max in 1.01f..1.04f)
            assertEquals(1f, state.value, 0f)
        }
    }

    @Test
    fun zeroScaleNeedsNoFrameClock() = runBlocking {
        val state = MochiSpringState(0f)
        withContext(object : MotionDurationScale {
            override val scaleFactor = 0f
        }) {
            state.animateTo(1f, initialVelocity = 20f)
            state.pulse(1f, -0.5f)
        }
        assertEquals(1f, state.value, 0f)
        assertEquals(0f, state.velocity, 0f)
    }
}
