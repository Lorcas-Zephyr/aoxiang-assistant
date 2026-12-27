// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.activity.ComponentActivity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiStyle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

/**
 * 同一个入口先朝上打开、收起，再朝下打开。浮层晚几帧才判定出入口留在原位时，动画也要换到弹簧，
 * 否则面板按分离动画画、进度却走线性时钟，圆角弹簧没启动，停成一个圆。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi")
class DropdownDirectionChangeTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val low = Rect(40f, 1120f, 320f, 1216f)
    private val high = Rect(40f, 120f, 320f, 216f)
    private var expanded by mutableStateOf(false)
    private var anchor by mutableStateOf(low)
    private lateinit var engine: MochiEngine

    /** 真机上浮层所在的 View 要晚几帧才完成布局，测试环境当帧就好，这里补上这段延迟 */
    private var attachDelay = 0

    private fun frame() {
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
    }

    private fun show() {
        val items = persistentListOf(MochiItem("最近编辑"), MochiItem("创建时间"), MochiItem("标题"))
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        val style = mochiStyle(
                            MochiDropdownDefaults.dropdownColors(),
                            MochiDropdownDefaults.behavior(openMode = MochiOpenMode.Detach),
                            MochiDropdownDefaults.physics(),
                            MochiDropdownDefaults.MenuWidth,
                        )
                        val motion = MochiTheme.motionScheme.menu
                        val current = rememberMochiEngine(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = {},
                            style = style,
                            motion = motion,
                            dismissDelayMillis = 0L,
                            anchorSize = { anchor.size },
                        )
                        SideEffect { engine = current }
                        var attached by remember { mutableStateOf(false) }
                        LaunchedEffect(current.overlayVisible) {
                            attached = false
                            if (current.overlayVisible) {
                                repeat(attachDelay) { withFrameNanos {} }
                                attached = true
                            }
                        }
                        if (current.overlayVisible && !attached) return@MochiPageMenuHost
                        current.Overlay(
                            anchorOnScreen = { anchor },
                            trigger = MochiTrigger.Press,
                            items = items,
                            selectedIndex = 0,
                            motion = motion,
                            anchorShape = CircleShape,
                            anchorPadding = MochiDropdownDefaults.ButtonPadding,
                            keepAnchorWhenApart = true,
                        ) { Text("排序") }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun checkOpened(tag: String, upward: Boolean, problems: MutableList<String>) {
        repeat(90) { frame() }
        if (engine.controller.upward != upward) problems += "$tag：方向不对"
        if (!engine.anchorStays) problems += "$tag：应判定入口留在原位"
        val progress = engine.progress.value
        val corners = engine.response.cornerProgress
        if (abs(progress - 1f) > 0.02f) problems += "$tag：面板没有完全展开 $progress"
        if (abs(corners - 1f) > 0.02f) problems += "$tag：圆角没收到位，停成圆 $corners"
    }

    /** 收起；[scroll] 时每帧挪一点锚点，直到浮层收完再多两帧 */
    private fun close(scroll: Boolean) {
        rule.runOnUiThread { expanded = false }
        var left = 200
        var extra = 2
        while (left-- > 0 && extra > 0) {
            if (scroll) rule.runOnUiThread { anchor = anchor.translate(0f, -1f) }
            frame()
            if (!engine.overlayVisible) extra--
        }
    }

    private fun reopenDownAfterUp(delays: List<Int>, scroll: Boolean) {
        val problems = mutableListOf<String>()
        show()
        for (delay in delays) {
            attachDelay = delay
            val tag = "浮层晚 $delay 帧、${if (scroll) "收起时滑动" else "收起时不动"}"
            rule.runOnUiThread {
                anchor = low
                expanded = true
            }
            checkOpened("$tag，朝上", upward = true, problems)
            close(scroll)
            if (engine.anchorDecided) problems += "$tag：收完后留下了上一次的判定"
            rule.runOnUiThread {
                anchor = high
                expanded = true
            }
            checkOpened("$tag，换成朝下", upward = false, problems)
            close(scroll = false)
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun scrollingWhileClosingDoesNotBreakTheNextDirection() = reopenDownAfterUp(listOf(0, 3, 5), scroll = true)

    @Test
    fun changingDirectionWithoutScrollingSettles() = reopenDownAfterUp(listOf(0, 3, 5), scroll = false)

    @Test
    fun aVeryLateOverlayStillSettles() = reopenDownAfterUp(listOf(12), scroll = false)
}
