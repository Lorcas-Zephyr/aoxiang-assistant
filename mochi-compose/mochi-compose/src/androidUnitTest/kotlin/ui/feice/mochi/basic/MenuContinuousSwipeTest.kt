// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.menu.DropdownScroller
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.theme.MochiTheme

/** 长选择列表连续滑动：回弹没放完时再滑要立刻跟手，两指交替滑不能丢掉后一根 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h520dp-port-xhdpi")
class MenuContinuousSwipeTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun swipingBackDuringReboundMovesTheListAtOnce() {
        for (bottom in listOf(false, true)) checkRebound(bottom)
    }

    private val controller = MochiController()
    private lateinit var scope: CoroutineScope

    private fun checkRebound(bottom: Boolean) {
        if (!bottom) {
            rule.mainClock.autoAdvance = false
            rule.setContent { scope = rememberCoroutineScope() }
        }
        controller.maxScroll = 2000f
        val scroller = DropdownScroller(controller, scope, Density(2f))
        scroller.viewport = 800f
        scroller.snapTo(if (bottom) 2000f else 0f)
        // towards：离开边缘、回到内容里的方向
        val towards = if (bottom) -1f else 1f
        fun beyond() = if (bottom) controller.scroll - 2000f else -controller.scroll

        rule.runOnUiThread { scroller.fling(-towards * 6000f) }
        rule.mainClock.advanceTimeBy(120)
        val overshoot = beyond()
        assertTrue("甩到边上应当越界，实际 $overshoot", overshoot > 40f)

        rule.runOnUiThread { assertTrue(scroller.stop()) }
        assertEquals("按下那一刻画面不能跳", overshoot, beyond(), 0.5f)
        rule.runOnUiThread { repeat(5) { scroller.dragBy(-towards * 20f) } }
        assertEquals("手指位移全部生效", overshoot - 100f, beyond(), 0.5f)
        rule.mainClock.advanceTimeBy(1500)
        assertEquals("回弹自己收完，手指推进的距离全部留在列表里", -100f, beyond(), 0.5f)

        rule.runOnUiThread { scroller.fling(towards * 3000f) }
        rule.mainClock.advanceTimeBy(200)
        assertTrue(beyond() < -300f)
        rule.runOnUiThread { scroller.stop(hold = false) }
    }

    @Test
    fun pullingFurtherOutKeepsTheRubberBand() {
        rule.mainClock.autoAdvance = false
        rule.setContent { scope = rememberCoroutineScope() }
        controller.maxScroll = 2000f
        val scroller = DropdownScroller(controller, scope, Density(2f))
        scroller.viewport = 800f
        rule.runOnUiThread { scroller.fling(-6000f) }
        rule.mainClock.advanceTimeBy(120)
        val overshoot = -controller.scroll
        rule.runOnUiThread {
            scroller.stop()
            scroller.dragBy(30f)
        }
        val pulled = -controller.scroll - overshoot
        assertTrue("继续往外拉应接着原来的位移受阻尼，实际 $pulled", pulled > 5f && pulled < 30f)
        rule.runOnUiThread { scroller.fling(0f) }
        rule.mainClock.advanceTimeBy(1500)
        assertEquals(0f, controller.scroll, 0.01f)
    }

    @Test
    fun draggingInTheMiddleOfALongListNeverTurnsIntoRubberBand() {
        rule.setContent { scope = rememberCoroutineScope() }
        controller.maxScroll = 6000f
        val scroller = DropdownScroller(controller, scope, Density(2f))
        scroller.viewport = 903.6f
        rule.runOnUiThread {
            scroller.snapTo(0f)
            var expected = 0f
            for (i in 1..60) {
                val step = 90.35999f - (i % 7) * 0.313f
                scroller.dragBy(-step)
                expected += step
                assertEquals("第 $i 下应全部滚动", expected, controller.scroll, 0.05f)
            }
        }
    }

    @Test
    fun secondFingerTakesOverWhenTheFirstLifts() {
        val items = (1..30).map { i -> MochiItem("选项 $i") }.toImmutableList()
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        MochiDropdown(expanded = true, onExpandedChange = {}, items = items, onItemClick = {}) { Text("选择") }
                    }
                }
            }
        }
        rule.onNodeWithText("选项 1").assertIsDisplayed()
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).performTouchInput {
            val start = Offset(centerX, height * 0.8f)
            var held = 0
            down(held, start)
            repeat(6) { round ->
                repeat(5) { moveBy(held, Offset(0f, -height * 0.1f)) }
                if (round < 5) {
                    val next = 1 - held
                    down(next, start)
                    up(held)
                    held = next
                }
            }
            repeat(20) { move(16) }
            up(held)
        }
        rule.waitForIdle()
        assertTrue("交替滑过六次后第一项应已离开", rule.onAllNodes(hasText("选项 1")).fetchSemanticsNodes().isEmpty())
        val shown = (1..30).filter { rule.onAllNodes(hasText("选项 $it")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("六次滑动应接近列表末尾，实际显示 $shown", shown.last() >= 20)
    }
}
