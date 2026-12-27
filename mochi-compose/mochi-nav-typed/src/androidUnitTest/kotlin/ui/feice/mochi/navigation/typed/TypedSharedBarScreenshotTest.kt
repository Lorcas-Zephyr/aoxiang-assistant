// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@Serializable
private object ShotHomeKey

@Serializable
private data class ShotDetailKey(val id: Long)

/**
 * 类型化导航下 IosPush 与共享顶栏的截图测试：两侧页面用同一 navId 注册顶栏按钮。
 * 落定态与基准图比；转场逐帧只录制不比对（起步帧数随环境热机程度漂移），
 * 输出 build/outputs/typed-motion/ 供肉眼检查滑移与顶栏变形。
 */
@RunWith(org.robolectric.RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class TypedSharedBarScreenshotTest {
    private companion object {
        // 允许 0.5% 的像素不同：抗锯齿差一两个像素不算回归
        val Options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f))
    }

    @get:Rule val rule = createComposeRule()

    private fun setContent(nav: (MochiTypedNavigator) -> Unit) {
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val navigator = rememberMochiTypedNavigator(ShotHomeKey)
                nav(navigator)
                MochiTypedNavHost(navigator) {
                    entry<ShotHomeKey> {
                        MochiCompactTitleScaffold(
                            title = "Home",
                            actions = {
                                MochiBarIconButton(onClick = {}, navId = "demo.search", contentKey = "search") { Text("S") }
                            },
                        ) { Text("home body") }
                    }
                    entry<ShotDetailKey> { key ->
                        MochiCompactTitleScaffold(
                            title = "Detail ${key.id}",
                            navigationIcon = { MochiBackButton() },
                            actions = {
                                MochiBarIconButton(onClick = {}, navId = "demo.search", contentKey = "search") { Text("S") }
                            },
                        ) { Text("detail body") }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun iosPushSettledShowsSharedBar() {
        lateinit var nav: MochiTypedNavigator
        setContent { nav = it }
        rule.runOnIdle { nav.push(ShotDetailKey(7L)) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/typed-ios-push-settled.png", Options)
    }

    /** 逐帧调试用，没有基准图：只在录制模式下跑，verify 跳过 */
    @Test
    fun iosPushMidTransitionFrames() {
        org.junit.Assume.assumeFalse(System.getProperty("roborazzi.test.verify") == "true")
        lateinit var nav: MochiTypedNavigator
        setContent { nav = it }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { nav.push(ShotDetailKey(7L)) }
        for (i in 0 until 40) {
            rule.mainClock.advanceTimeBy(16)
            if (i % 5 == 0) {
                rule.onRoot().captureRoboImage("build/outputs/typed-motion/%03d.png".format(i))
            }
        }
    }
}
