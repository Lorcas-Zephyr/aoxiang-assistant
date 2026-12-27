// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/**
 * M3 滑块截图回归：浅色、深色、RTL 与按住各一张，与 src/androidUnitTest/screenshots 里的基准图逐像素比。
 * 有意调整外观后跑 ./gradlew :mochi-material3:recordRoborazziDebug 重录基准，逐张核对差异再提交。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class M3SliderScreenshotTest {
    private companion object {
        // 抗锯齿在不同机器上差一两个像素不算回归
        val Options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f))
    }

    @get:Rule val rule = createComposeRule()

    private fun capture(name: String, dark: Boolean, rtl: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent {
            // 截图基准：在桥外提供减弱值，M3 控件直接到位，不受动画时序影响
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                    MochiMaterialTheme {
                        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            Box(Modifier.background(MochiTheme.colorScheme.surface).padding(16.dp)) { content() }
                        }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/$name-${if (dark) "dark" else "light"}.png", Options)
    }

    @Composable
    private fun Sliders() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            M3Slider(value = 0.6f, onValueChange = {})
            M3Slider(value = 0.5f, onValueChange = {}, steps = 3)
            M3Slider(value = 1f, onValueChange = {})
            M3Slider(value = 0.4f, onValueChange = {}, enabled = false)
            M3RangeSlider(value = 0.25f..0.75f, onValueChange = {})
        }
    }

    @Test fun slidersLight() = capture("m3-sliders", false) { Sliders() }

    @Test fun slidersDark() = capture("m3-sliders", true) { Sliders() }

    @Test fun slidersRtl() = capture("m3-sliders-rtl", false, rtl = true) { Sliders() }

    @Test fun sliderPressed() = capturePressed("m3-slider-pressed")

    @Test fun sliderPressedRtl() = capturePressed("m3-slider-pressed-rtl", rtl = true)

    @Test fun sliderPressedAtTheEnd() = capturePressed("m3-slider-end-pressed", value = 1f)

    /** 按住手柄不放：[value] 为 1 时手柄在轨道右端，触点要落在手柄上。 */
    private fun capturePressed(name: String, rtl: Boolean = false, value: Float = 0.5f) {
        rule.setContent {
            // 截图基准：在桥外提供减弱值，M3 控件直接到位，不受动画时序影响
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    MochiMaterialTheme {
                        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            Box(Modifier.background(MochiTheme.colorScheme.surface).padding(16.dp)) {
                                M3Slider(value = value, onValueChange = {}, modifier = Modifier.testTag("slider"))
                            }
                        }
                    }
                }
            }
        }
        // 按住手柄不放：手柄收窄，浮出值气泡
        rule.onNodeWithTag("slider").performTouchInput {
            down(if (value >= 1f) Offset(right - 1f, center.y) else center)
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/$name-light.png", Options)
        rule.onNodeWithTag("slider").performTouchInput { up() }
    }
}
