// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SteppedBlurTest {
    @Test
    fun invalidRadiusSkipsBothRecordingAndEffectLookup() {
        for (radius in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -1f, 0f)) {
            assertEquals(0f, scaledBlurRadius(radius), 0f)
            assertEquals(-1, steppedBlurLevel(radius))
            assertNull(mochiCachedBlur(radius))
        }
    }

    @Test
    fun levelUsesScaledThresholdAndClampsOnlyAtTheLastStep() {
        val previous = MochiGraphics.level
        try {
            MochiGraphics.level = MochiGraphicsLevel.High
            assertEquals(-1, steppedBlurLevel(0.74f))
            assertEquals(0, steppedBlurLevel(0.75f))
            assertEquals(1, steppedBlurLevel(1.5f))
            assertEquals(MaxBlurLevel, steppedBlurLevel(1000f))
            MochiGraphics.level = MochiGraphicsLevel.Extra
            assertEquals(0, steppedBlurLevel(0.5f))
            assertEquals(2, steppedBlurLevel(1.5f))
        } finally {
            MochiGraphics.level = previous
        }
    }
}
