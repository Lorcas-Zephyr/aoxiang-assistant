// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.theme.defaultMotionScheme

class MochiMotionTokensTest {
    @Test
    fun calendarAndHeightChangeOnlyTheThresholdForTheirUnits() {
        val control = MochiMotions.stiffnessFor(0.34f)
        val settle = MochiMotions.stiffnessFor(0.28f)
        assertEquals(spring(0.86f, control, 0.0005f), MochiMotionTokens.Control)
        assertEquals(spring(0.86f, control, 0.003f), MochiMotionTokens.controlSpring(0.003f))
        assertEquals(spring(1f, settle, 0.0005f), MochiMotionTokens.Settle)
        assertEquals(spring(1f, settle, 0.5f), MochiMotionTokens.Settle.forPixels())
    }

    @Test
    fun resetShakeAndMenuIndicatorKeepComposeThresholds() {
        assertEquals(spring<Color>(stiffness = 500f), MochiMotionTokens.controlReset<Color>())
        assertEquals(spring<Float>(1f, 500f), MochiMotionTokens.controlReset<Float>())
        assertEquals(spring<Float>(0.16f, 1100f), MochiMotionTokens.inputShake)
        assertEquals(spring<Float>(0.6f, 800f), defaultMotionScheme().fastSpatial)
    }

    @Test
    fun disclosureReversalRoundsOnlyAfterApplyingBothFractions() {
        assertEquals(tween<Float>(150, easing = FastOutSlowInEasing), MochiMotionTokens.Fade)
        assertEquals(tween<Float>(120, easing = FastOutLinearInEasing), MochiMotionTokens.FadeOut)
        assertEquals(tween<Float>(38, easing = FastOutSlowInEasing), MochiMotionTokens.fadeIn(0.25f))
        assertEquals(tween<Float>(8, easing = FastOutLinearInEasing), MochiMotionTokens.fadeOut(0.25f, 0.25f))
        assertEquals(18, MochiMotionTokens.fadeOut(0.305f, 0.5f).durationMillis)
        assertEquals(0, MochiMotionTokens.fadeIn(0.002f).durationMillis)
        assertEquals(0, MochiMotionTokens.fadeOut(0.7f, 0f).durationMillis)
    }

    @Test
    fun cancelledHighlightKeepsTheSameEasingAsRelease() {
        assertEquals(tween<Float>(350), MochiMotionTokens.highlightFade(released = true))
        assertEquals(tween<Float>(120), MochiMotionTokens.highlightFade(released = false))
        assertEquals(tween<Float>(160), MochiMotionTokens.lineFade)
    }
}
