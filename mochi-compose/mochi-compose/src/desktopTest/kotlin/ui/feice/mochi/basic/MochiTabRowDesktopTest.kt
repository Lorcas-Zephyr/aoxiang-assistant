// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiTabRowDesktopTest {
    private val three = persistentListOf("A", "B", "C")
    private val many = List(12) { "Page $it" }.toImmutableList()

    @Test
    fun underlineSlidesAsOneLineAndStopsUnderTheNewTab() {
        var index by mutableIntStateOf(0)
        TabScene(300, content = { MochiTabRow(three, index, { index = it }, colors = testColors()) }).use { scene ->
            assertEquals(50f, scene.settle().center, 1f)
            index = 2
            val frames = List(60) { scene.line() }
            assertTrue("下划线应逐帧向右移动", frames.zipWithNext().all { (a, b) -> b.center >= a.center - 0.5f })
            assertTrue("途中应位于两个标签之间", frames.count { it.center in 60f..240f } >= 4)
            assertEquals(250f, frames.last().center, 1f)
            // 标签宽 100，直线部分占 0.64，两端圆头各 1.5
            assertEquals(67f, frames.last().width, 2f)
        }
    }

    @Test
    fun reversingMidwayKeepsPositionAndVelocity() {
        var index by mutableIntStateOf(0)
        TabScene(300, content = { MochiTabRow(three, index, { index = it }, colors = testColors()) }).use { scene ->
            scene.settle()
            index = 2
            var turn = scene.line()
            while (turn.center < 90f) turn = scene.line()
            index = 0
            val frames = listOf(turn) + List(60) { scene.line() }
            assertTrue("反向时不能跳变", frames.zipWithNext().all { (a, b) -> abs(b.center - a.center) < 45f })
            assertTrue("应带着原来的速度再走一段", frames.maxOf { it.center } > turn.center + 1f)
            assertEquals(50f, frames.last().center, 1f)
        }
    }

    @Test
    fun reducedMotionMovesUnderlineAtOnce() {
        var index by mutableIntStateOf(0)
        TabScene(300, reduceMotion = true, content = { MochiTabRow(three, index, { index = it }, colors = testColors()) }).use { scene ->
            scene.settle()
            index = 2
            val centers = List(6) { scene.line().center }
            assertTrue("不应出现中间位置: $centers", centers.none { it in 60f..240f })
            assertEquals(250f, centers.last(), 1f)
        }
    }

    @Test
    fun halfwayBetweenPagesUnderlineIsExactlyInTheMiddle() {
        lateinit var pager: PagerState
        lateinit var scope: CoroutineScope
        val content = @Composable {
            PagerTabs(three, scrollable = false) { state, coroutineScope ->
                pager = state
                scope = coroutineScope
            }
        }
        TabScene(300, content = content).use { scene ->
            scene.settle()
            scope.launch { pager.scrollToPage(0, 0.5f) }
            scene.line()
            assertEquals(100f, scene.line().center, 1f)
        }
    }

    @Test
    fun tappingAFarTabSlidesWithoutJumping() {
        lateinit var pager: PagerState
        val tabs = List(6) { "$it" }.toImmutableList()
        TabScene(300, content = { PagerTabs(tabs, false) { state, _ -> pager = state } }).use { scene ->
            val start = scene.settle()
            scene.click(Offset(275f, 20f))
            val frames = listOf(start) + List(90) { scene.line() }
            assertTrue(
                "下划线不能跳过一段: ${frames.map { it.center }}",
                frames.zipWithNext().all { (a, b) -> b.center - a.center in -0.5f..45f },
            )
            assertEquals(275f, frames.last().center, 1f)
            assertEquals(5, pager.currentPage)
        }
    }

    @Test
    fun rightToLeftStartsOnTheRight() {
        var index by mutableIntStateOf(0)
        TabScene(
            300,
            direction = LayoutDirection.Rtl,
            content = { MochiTabRow(three, index, { index = it }, colors = testColors()) },
        ).use { scene ->
            assertEquals(250f, scene.settle().center, 1f)
            index = 2
            assertEquals(50f, scene.settle().center, 1f)
        }
    }

    @Test
    fun rightToLeftScrollingRowRevealsSelection() {
        TabScene(
            200,
            direction = LayoutDirection.Rtl,
            content = { MochiTabRow(many, 11, {}, scrollable = true, colors = testColors()) },
        ).use { scene ->
            val line = scene.settle()
            assertEquals(scene.textCenter("Page 11"), line.center, 1.5f)
        }
    }

    @Test
    fun offscreenTabScrollsInFrameByFrame() {
        var index by mutableIntStateOf(0)
        TabScene(
            200,
            content = { MochiTabRow(many, index, { index = it }, scrollable = true, colors = testColors()) },
        ).use { scene ->
            scene.settle()
            val start = scene.textCenter("Page 11")
            assertTrue("目标标签起初应在屏幕外", start > 200f)
            index = 11
            val positions = listOf(start) + List(90) {
                scene.lines()
                scene.textCenter("Page 11")
            }
            val travel = start - positions.last()
            assertTrue("应分多帧滚入: $positions", positions.distinctBy { it.roundToInt() }.size >= 6)
            assertTrue("不能一帧跳到: $positions", positions.zipWithNext().maxOf { (a, b) -> a - b } < travel / 2f)
            val end = positions.last()
            assertTrue("最后应在可见范围内", end in 0f..200f)
            assertEquals(end, scene.line().center, 1.5f)
        }
    }

    @Test
    fun firstFrameAlreadyShowsTheSelectedTab() {
        TabScene(200, content = { MochiTabRow(many, 6, {}, scrollable = true, colors = testColors()) }).use { scene ->
            val line = scene.line()
            assertEquals(100f, line.center, 1.5f)
            assertEquals(scene.textCenter("Page 6"), line.center, 1.5f)
        }
    }

    @Test
    fun scrollingRowFollowsThePager() {
        lateinit var pager: PagerState
        lateinit var scope: CoroutineScope
        val content = @Composable {
            PagerTabs(many, scrollable = true) { state, coroutineScope ->
                pager = state
                scope = coroutineScope
            }
        }
        TabScene(200, content = content).use { scene ->
            scene.settle()
            var last = scene.textCenter("Page 11")
            for (step in 1..44) {
                val position = step / 4f
                val page = position.roundToInt()
                scope.launch { pager.scrollToPage(page, position - page) }
                scene.lines()
                scene.lines()
                val line = scene.line()
                assertTrue("第 $position 页时下划线应完整可见", line.left > 0 && line.right < 199)
                val now = scene.textCenter("Page 11")
                assertTrue("标签行应一直朝同一方向滚动", now <= last + 1f)
                last = now
            }
            assertTrue(last in 0f..200f)
        }
    }

    @Test
    fun emptyTabsAndInvalidIndexDrawNoUnderline() {
        var tabs by mutableStateOf<ImmutableList<String>>(persistentListOf())
        var index by mutableIntStateOf(0)
        for (scrollable in listOf(false, true)) {
            tabs = persistentListOf()
            index = 0
            TabScene(300, content = { MochiTabRow(tabs, index, {}, scrollable = scrollable, colors = testColors()) }).use { scene ->
                repeat(3) { assertTrue(scene.lines().isEmpty()) }
                tabs = three
                scene.settle()
                index = 9
                repeat(60) { scene.lines() }
                assertTrue(scene.lines().isEmpty())
                index = -1
                repeat(3) { assertTrue(scene.lines().isEmpty()) }
            }
        }
    }

    @Test
    fun removingTabsKeepsUnderlineOnTheSelection() {
        var tabs by mutableStateOf<ImmutableList<String>>(persistentListOf("A", "B", "C", "D", "E"))
        var index by mutableIntStateOf(4)
        TabScene(300, content = { MochiTabRow(tabs, index, {}, colors = testColors()) }).use { scene ->
            assertEquals(270f, scene.settle().center, 1f)
            tabs = persistentListOf("A", "B")
            index = 1
            assertEquals(225f, scene.settle().center, 1f)
        }
    }

    @Composable
    private fun testColors() = MochiTabBarDefaults.colors().copy(selectedContent = Color.Red, content = Color.Black)

    @Composable
    private fun PagerTabs(tabs: ImmutableList<String>, scrollable: Boolean, onReady: (PagerState, CoroutineScope) -> Unit) {
        val pager = rememberPagerState { tabs.size }
        onReady(pager, rememberCoroutineScope())
        Column {
            MochiTabRow(pager, tabs, scrollable = scrollable, colors = testColors())
            HorizontalPager(pager) { Box(Modifier.fillMaxSize()) }
        }
    }

    /** 一段连续的下划线像素，两端都包含在内。 */
    private data class Line(val left: Int, val right: Int) {
        val center: Float get() = (left + right + 1) / 2f
        val width: Float get() = (right - left + 1).toFloat()
    }

    private class TabScene(
        private val width: Int,
        direction: LayoutDirection = LayoutDirection.Ltr,
        reduceMotion: Boolean = false,
        content: @Composable () -> Unit,
    ) : AutoCloseable {
        private var clock = 0L
        private val scene = ImageComposeScene(
            width = width,
            height = 80,
            density = Density(1f),
            layoutDirection = direction,
        ) {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White)) { content() }
                }
            }
        }

        /** 推进一帧，返回这一帧里的每段下划线。 */
        fun lines(): List<Line> {
            clock += 16_000_000L
            Snapshot.sendApplyNotifications()
            val pixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val lines = mutableListOf<Line>()
            var start = -1
            for (x in 0..width) {
                val color = if (x < width) pixels[x, UnderlineRow] else Color.White
                val red = color.red > 0.8f && color.green < 0.5f
                if (red && start < 0) start = x
                if (!red && start >= 0) {
                    lines += Line(start, x - 1)
                    start = -1
                }
            }
            return lines
        }

        fun line(): Line {
            val lines = lines()
            assertEquals("同一时刻只能有一条下划线: $lines", 1, lines.size)
            return lines.single()
        }

        fun settle(): Line {
            repeat(60) { lines() }
            return line()
        }

        fun click(position: Offset) {
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = position,
                timeMillis = clock / 1_000_000L,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            lines()
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = position,
                timeMillis = clock / 1_000_000L,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
        }

        fun textCenter(text: String): Float {
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val node = queue.removeFirst()
                    if (node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true) {
                        return node.positionInWindow.x + node.size.width / 2f
                    }
                    queue.addAll(node.children)
                }
            }
            throw AssertionError("找不到标签 $text")
        }

        override fun close() = scene.close()
    }

    private companion object {
        /** 标签行高 44，下划线占最下面 3 个像素。 */
        const val UnderlineRow = 42
    }
}
