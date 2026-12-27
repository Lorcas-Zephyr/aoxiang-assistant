// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicons

@SdkSuppress(minSdkVersion = 26)
class IconVariantMotionRegression {
    @get:Rule
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun settledIconRedrawsWhenReducedMotionSkipsAnimation() {
        val filled = mutableStateOf(false)
        ui.activityRule.scenario.onActivity { activity ->
            val outline = requireNotNull(MochiIonicons.vector(activity, "heart", MochiIconStyle.Outline))
            val solid = requireNotNull(MochiIonicons.vector(activity, "heart", MochiIconStyle.Filled))
            activity.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    MochiMorphIcon(
                        if (filled.value) solid else outline,
                        modifier = Modifier.testTag("heart").background(Color.White),
                        tint = Color.Black,
                        size = 84.dp,
                    )
                }
            }
        }
        assertTrue(centerBrightness() > 0.9f)
        ui.runOnIdle { filled.value = true }
        assertTrue(centerBrightness() < 0.1f)
        ui.runOnIdle { filled.value = false }
        assertTrue(centerBrightness() > 0.9f)
    }

    private fun centerBrightness(): Float {
        val pixels = ui.onNodeWithTag("heart").captureToImage().toPixelMap()
        return pixels[pixels.width / 2, pixels.height / 2].red
    }
}
