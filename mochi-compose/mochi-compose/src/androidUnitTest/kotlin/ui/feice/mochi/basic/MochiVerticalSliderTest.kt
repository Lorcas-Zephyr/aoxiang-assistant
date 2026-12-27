// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiVerticalSliderTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun upRaisesAndDownLowersEvenInRtl() {
        val volume = mutableFloatStateOf(0.5f)
        var finished = 0
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MochiVerticalSlider(
                        volume.floatValue,
                        { volume.floatValue = it },
                        Modifier.testTag("volume").height(220.dp),
                        onValueChangeFinished = { finished++ },
                    )
                }
            }
        }
        val node = rule.onNodeWithTag("volume")
        node.assertHeightIsEqualTo(220.dp).assertWidthIsEqualTo(44.dp)
        node.performTouchInput { swipe(center, Offset(center.x, height * 0.15f), 240) }
        val raised = rule.runOnIdle { volume.floatValue }
        assertTrue(raised > 0.6f)
        node.performTouchInput { swipe(center, Offset(center.x, height * 0.85f), 240) }
        rule.runOnIdle {
            assertTrue(volume.floatValue < raised)
            assertEquals(2, finished)
        }
    }

    @Test
    fun accessibilityUsesTheSameStepsAndRange() {
        val value = mutableFloatStateOf(0f)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiVerticalSlider(value.floatValue, { value.floatValue = it }, Modifier.testTag("gain"), valueRange = -2f..2f, steps = 3)
            }
        }
        val node = rule.onNodeWithTag("gain")
        node.performSemanticsAction(SemanticsActions.SetProgress) { it(1.15f) }
        rule.runOnIdle { assertEquals(1f, value.floatValue, 0.001f) }
        node.performSemanticsAction(SemanticsActions.SetProgress) { it(-5f) }
        rule.runOnIdle { assertEquals(-2f, value.floatValue, 0.001f) }
    }

    @Test
    fun disabledSliderIgnoresDrags() {
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiVerticalSlider(0.5f, { error("disabled") }, Modifier.testTag("quiet"), enabled = false)
            }
        }
        rule.onNodeWithTag("quiet").assertIsNotEnabled().performTouchInput {
            swipe(center, Offset(center.x, height * 0.1f), 180)
        }
    }
}
