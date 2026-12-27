// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiSurfaceTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun passiveSurfaceProvidesPairedOrExplicitColorWithoutClick() {
        val colors = darkColorScheme()
        var inherited = Color.Unspecified
        var explicit = Color.Unspecified
        var custom = Color.Unspecified
        rule.setContent {
            MochiTheme(colors = colors, systemBarAppearance = false) {
                Column {
                    MochiSurface(Modifier.testTag("passive"), color = colors.primary) {
                        inherited = LocalContentColor.current
                        Text("A")
                    }
                    MochiSurface(color = colors.primary, contentColor = Color.Magenta) {
                        explicit = LocalContentColor.current
                    }
                    CompositionLocalProvider(LocalContentColor provides Color.Green) {
                        MochiSurface(color = Color.Transparent) { custom = LocalContentColor.current }
                    }
                }
            }
        }
        rule.onNodeWithTag("passive").assertHasNoClickAction()
        rule.runOnIdle {
            assertEquals(colors.onPrimary, inherited)
            assertEquals(Color.Magenta, explicit)
            assertEquals(Color.Green, custom)
        }
    }

    @Test
    fun clickableSurfaceHasMinimumSizeAndRespectsDisabledState() {
        var enabled by mutableStateOf(true)
        var count = 0
        var measured = IntSize.Zero
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MochiSurface(
                    modifier = Modifier.testTag("target").onSizeChanged { measured = it },
                    enabled = enabled,
                    onClick = { count++ },
                ) {}
            }
        }
        val target = rule.onNodeWithTag("target")
        target.performTouchInput { click() }
        rule.runOnIdle {
            assertEquals(IntSize(44, 44), measured)
            assertEquals(1, count)
            enabled = false
        }
        target.assertIsNotEnabled().performTouchInput { click() }
        rule.runOnIdle { assertEquals(1, count) }
    }

    @Test
    fun dividersUseOnePhysicalPixelUnlessGivenThickness() {
        var horizontal = IntSize.Zero
        var vertical = IntSize.Zero
        var custom = IntSize.Zero
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                Box(Modifier.size(80.dp, 40.dp)) {
                    MochiHorizontalDivider(Modifier.onSizeChanged { horizontal = it })
                    MochiVerticalDivider(Modifier.onSizeChanged { vertical = it })
                    MochiVerticalDivider(Modifier.onSizeChanged { custom = it }, thickness = 3.dp)
                }
            }
        }
        rule.runOnIdle {
            assertEquals(IntSize(160, 1), horizontal)
            assertEquals(IntSize(1, 80), vertical)
            assertEquals(IntSize(6, 80), custom)
        }
    }
}
