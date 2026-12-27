// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class LightboxInterruptionTest {
    @get:Rule val rule = createComposeRule()

    private val clock = BroadcastFrameClock()
    private val period = 16_000_000L
    private var now = 0L

    private fun step(millis: Int = 16) {
        now += millis * 1_000_000L
        clock.sendFrame(now)
    }

    private fun CoroutineScope.start(block: suspend () -> Unit) =
        launch(Dispatchers.Unconfined + clock, start = CoroutineStart.UNDISPATCHED) { block() }

    @Test
    fun slowFirstDrawHoldsTheSourceThenAdvancesAtMostOneFrame() = runBlocking {
        val motion = LightboxMotion(initiallyOpen = false)
        val opening = start { motion.animate(open = true, framePeriod = period, fresh = true) }
        step()
        step(120)
        step()
        assertEquals(0f, motion.value, 0f)
        step(200)
        assertTrue(motion.value > 0f && motion.value < 0.1f)
        val afterStall = motion.value
        opening.cancelAndJoin()
        val reference = LightboxMotion(initiallyOpen = false)
        val regular = start { reference.animate(open = true, framePeriod = period) }
        repeat(2) { step() }
        assertEquals(reference.value, afterStall, 0.0001f)
        regular.cancelAndJoin()
    }

    @Test
    fun reversingTwiceRetainsVelocityUnlessAGestureSuppliesIt() = runBlocking {
        val motion = LightboxMotion(initiallyOpen = false)
        val opening = start { motion.animate(open = true, framePeriod = period) }
        repeat(6) { step() }
        val first = motion.value
        assertTrue(first in 0.1f..0.8f && motion.velocity > 0f)
        opening.cancelAndJoin()
        val closing = start { motion.animate(open = false, framePeriod = period) }
        step()
        assertEquals(first, motion.value, 0f)
        step(4)
        assertTrue(motion.value > first)
        repeat(5) { step() }
        val second = motion.value
        assertTrue(second > 0f && motion.velocity < 0f)
        closing.cancelAndJoin()
        val reopening = start { motion.animate(open = true, framePeriod = period) }
        step()
        assertEquals(second, motion.value, 0f)
        step(4)
        assertTrue(motion.value < second)
        repeat(4) { step() }
        val beforeRelease = motion.value
        assertTrue(motion.velocity > 0f)
        reopening.cancelAndJoin()
        val release = start { motion.animate(open = false, framePeriod = period, releaseVelocity = -2f) }
        step()
        step(4)
        assertTrue(motion.value < beforeRelease)
        repeat(80) { step() }
        assertTrue(release.isCompleted)
        assertEquals(0f, motion.value, 0f)
        assertEquals(0f, motion.velocity, 0f)
    }

    @Test
    fun closingBeforeTheFirstCompositionReturnsTheThumbnail() {
        val state = MochiLightboxState()
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiLightbox(state, backdrop = null) { Box(Modifier.fillMaxSize()) }
            }
        }
        rule.runOnIdle {
            state.open("photo")
            state.dismiss()
        }
        rule.runOnIdle { assertFalse(state.isItemHidden("photo")) }
    }
}
