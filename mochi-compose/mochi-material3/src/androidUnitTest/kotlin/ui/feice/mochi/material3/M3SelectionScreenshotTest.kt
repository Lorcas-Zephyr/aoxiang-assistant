// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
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
 * M3 选择控件截图回归：浅色、深色各一张，与 src/androidUnitTest/screenshots 里的基准图逐像素比。
 * 有意调整外观后跑 ./gradlew :mochi-material3:recordRoborazziDebug 重录基准，逐张核对差异再提交。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class M3SelectionScreenshotTest {
    // 打勾图标：与 Material 3 的 Icons.Default.Check 同形
    private val CheckIcon: ImageVector by lazy {
        ImageVector.Builder("check", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z").toNodes(),
                fill = SolidColor(Color.Black),
            )
            .build()
    }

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
    private fun Selection() {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3Switch(checked = true, onCheckedChange = {})
                M3Switch(checked = false, onCheckedChange = {})
                M3Switch(checked = true, onCheckedChange = {}, enabled = false)
                M3Switch(checked = false, onCheckedChange = {}, enabled = false)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3Switch(checked = true, onCheckedChange = {}) {
                    Icon(CheckIcon, contentDescription = null, modifier = Modifier.size(M3SwitchDefaults.IconSize))
                }
                M3Switch(checked = false, onCheckedChange = {}) {
                    Icon(CheckIcon, contentDescription = null, modifier = Modifier.size(M3SwitchDefaults.IconSize))
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3Checkbox(checked = true, onCheckedChange = {})
                M3Checkbox(checked = false, onCheckedChange = {})
                M3Checkbox(checked = true, onCheckedChange = {}, enabled = false)
                M3Checkbox(checked = false, onCheckedChange = {}, enabled = false)
                M3TriStateCheckbox(state = ToggleableState.Indeterminate, onClick = {})
                M3TriStateCheckbox(state = ToggleableState.Indeterminate, onClick = {}, enabled = false)
            }
        }
    }

    @Test fun selectionLight() = capture("m3-selection", false) { Selection() }

    @Test fun selectionDark() = capture("m3-selection", true) { Selection() }

    @Test fun selectionRtl() = capture("m3-selection-rtl", false, rtl = true) { Selection() }

    @Test
    fun switchPressed() {
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    MochiMaterialTheme {
                        Box(Modifier.background(MochiTheme.colorScheme.surface).padding(16.dp)) {
                            M3Switch(checked = true, onCheckedChange = {}, modifier = Modifier.testTag("switch"))
                        }
                    }
                }
            }
        }
        // 按住不放：拇指变大，手指处发亮
        rule.onNodeWithTag("switch").performTouchInput { down(center) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/m3-switch-pressed-light.png", Options)
        rule.onNodeWithTag("switch").performTouchInput { up() }
    }
}
