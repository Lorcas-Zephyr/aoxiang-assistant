// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class MochiLoadMoreDesktopTest {
    @Test
    fun listShorterThanViewportLoadsOncePerIdle() = harness(count = 2) {
        pump(10)
        assertEquals("不满一屏应自动加载，停在空闲时也只加载一次", 1, calls)

        state = MochiLoadMoreState.Loading
        pump(10)
        assertEquals("正在加载时不能重复请求", 1, calls)

        count = 4
        state = MochiLoadMoreState.Idle
        pump(10)
        assertEquals("仍不满一屏，应接着加载", 2, calls)
    }

    @Test
    fun longListLoadsOnlyNearEnd() = harness(count = 50) {
        pump(10)
        assertEquals("停在顶部时不加载", 0, calls)

        list.requestScrollToItem(50)
        pump(10)
        assertEquals(1, calls)

        list.requestScrollToItem(0)
        pump(10)
        list.requestScrollToItem(50)
        pump(10)
        assertEquals("同一次空闲里来回滑动不重复加载", 1, calls)
    }

    @Test
    fun appendedPageDoesNotLoadAgainOrMoveList() = harness(count = 50) {
        list.requestScrollToItem(50)
        pump(10)
        assertEquals(1, calls)
        state = MochiLoadMoreState.Loading
        pump(40)
        val firstIndex = list.firstVisibleItemIndex
        val firstOffset = list.firstVisibleItemScrollOffset

        // 新内容和空闲状态同时到：重新排版前的旧位置仍在底部，不能据此再请求
        count = 100
        state = MochiLoadMoreState.Idle
        repeat(60) {
            pump(1)
            assertEquals("第 $it 帧", firstIndex, list.firstVisibleItemIndex)
            assertEquals("第 $it 帧", firstOffset, list.firstVisibleItemScrollOffset)
        }
        assertEquals("离底部还远，不应再加载", 1, calls)

        list.requestScrollToItem(100)
        pump(10)
        assertEquals("滑到新的底部，应再次加载", 2, calls)
    }

    @Test
    fun failureWaitsForRetryAndEndNeverLoads() = harness(count = 2) {
        pump(10)
        state = MochiLoadMoreState.Loading
        pump(10)
        state = MochiLoadMoreState.Failed("网络已断开")
        pump(120)
        assertEquals("失败后不自动重试", 1, calls)

        assertTrue(retryClick()!!.invoke())
        assertEquals("点重试才再次请求", 2, calls)

        state = MochiLoadMoreState.Loading
        pump(5)
        state = MochiLoadMoreState.End
        pump(120)
        count = 3
        pump(10)
        assertEquals("全部加载完后不再请求", 2, calls)
    }

    @Test
    fun changedCountLoadsAgainEvenIfLoadingWasNeverObserved() = harness(count = 2) {
        pump(10)
        assertEquals(1, calls)
        // 缓存命中时，加载中和空闲在同一帧内完成
        count = 3
        pump(10)
        assertEquals(2, calls)
        pump(10)
        assertEquals(2, calls)
    }

    @Test
    fun heightStaysTheSameInEveryStateAndFrame() {
        for (fontScale in listOf(1f, 2f)) {
            for (width in listOf(240, 480)) {
                harness(count = 0, auto = false, fontScale = fontScale, width = width) {
                    pump(2)
                    val height = row().size.height
                    val states = listOf(
                        MochiLoadMoreState.Loading,
                        MochiLoadMoreState.Failed("断网"),
                        MochiLoadMoreState.Loading,
                        MochiLoadMoreState.Failed("服务器暂时没有响应，请检查网络连接后再试一次，或者过几分钟回来看看。".repeat(3)),
                        MochiLoadMoreState.Loading,
                        MochiLoadMoreState.End,
                        MochiLoadMoreState.Idle,
                    )
                    for (next in states) {
                        state = next
                        repeat(70) {
                            pump(1)
                            assertEquals("字号 $fontScale，宽 $width，$next 第 $it 帧", height, row().size.height)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun fastLoadNeverShowsSpinner() = harness(count = 0, auto = false) {
        pump(2)
        state = MochiLoadMoreState.Loading
        repeat(12) {
            pump(1)
            assertFalse("200ms 内不应出现转圈", hasSpinner())
        }
        state = MochiLoadMoreState.Idle
        repeat(60) {
            pump(1)
            assertFalse("已经加载完，不应再出现转圈", hasSpinner())
        }
    }

    @Test
    fun shownSpinnerStaysLongEnoughToRead() = harness(count = 0, auto = false) {
        pump(2)
        state = MochiLoadMoreState.Loading
        pump(25)
        assertTrue("加载较久时应出现转圈", hasSpinner())
        state = MochiLoadMoreState.End
        pump(12)
        assertTrue("刚出现的转圈不应马上消失", hasSpinner())
        pump(60)
        assertFalse(hasSpinner())
    }

    @Test
    fun retryShowsSpinnerAtOnceAndLeavingButtonIgnoresTaps() = harness(count = 0, auto = false) {
        state = MochiLoadMoreState.Failed("网络已断开")
        pump(60)
        val click = retryClick()!!
        click()
        assertEquals(1, calls)
        state = MochiLoadMoreState.Loading
        pump(4)
        assertTrue("点了重试应马上转圈", hasSpinner())
        assertNull("退场中的重试按钮不应留在读屏里", retryClick())
        click()
        assertEquals("退场中的按钮不能再请求", 1, calls)
    }

    @Test
    fun onlyFailureIsAnnounced() = harness(count = 0, auto = false) {
        pump(2)
        assertNull(row().config.getOrNull(SemanticsProperties.LiveRegion))
        state = MochiLoadMoreState.Failed("网络已断开")
        pump(60)
        assertEquals(LiveRegionMode.Polite, row().config.getOrNull(SemanticsProperties.LiveRegion))
        assertNotNull(findNode { node -> node.hasText("网络已断开") })
        state = MochiLoadMoreState.Loading
        pump(60)
        assertNull(row().config.getOrNull(SemanticsProperties.LiveRegion))
    }

    private fun harness(count: Int, auto: Boolean = true, fontScale: Float = 1f, width: Int = 360, block: Harness.() -> Unit) {
        val harness = Harness(count, auto, fontScale, width)
        try {
            harness.block()
        } finally {
            harness.scene.close()
        }
    }

    /** [auto] 为 false 时不接自动加载，只看这一行自己。 */
    private class Harness(initialCount: Int, auto: Boolean, fontScale: Float, width: Int) {
        var count by mutableIntStateOf(initialCount)
        var state by mutableStateOf<MochiLoadMoreState>(MochiLoadMoreState.Idle)
        var calls = 0
        val list = LazyListState()
        private var frame = 0L

        val scene = ImageComposeScene(width, height = 400, density = Density(1f, fontScale)) {
            MochiTheme(systemBarAppearance = false) {
                if (auto) MochiLoadMoreEffect(list, state, onLoadMore = { calls++ })
                LazyColumn(Modifier.fillMaxWidth().height(400.dp), state = list) {
                    items(count, key = { it }) { Box(Modifier.fillMaxWidth().height(50.dp)) }
                    item(key = "load-more") {
                        MochiLoadMore(state, onLoadMore = { calls++ }, retryText = Retry, modifier = Modifier.testTag(RowTag))
                    }
                }
            }
        }

        fun pump(frames: Int) = repeat(frames) {
            Snapshot.sendApplyNotifications()
            scene.render(frame++ * FrameNanos).close()
        }

        fun row(): SemanticsNode = findNode { it.config.getOrNull(SemanticsProperties.TestTag) == RowTag }!!

        fun hasSpinner(): Boolean = findNode { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) != null } != null

        fun SemanticsNode.hasText(text: String): Boolean = config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true

        /** 重试按钮的点击动作，按钮不在读屏里时为 null。 */
        fun retryClick(): (() -> Boolean)? {
            var node = findNode { it.hasText(Retry) }
            while (node != null) {
                node.config.getOrNull(SemanticsActions.OnClick)?.action?.let { return it }
                node = node.parent
            }
            return null
        }

        fun findNode(match: (SemanticsNode) -> Boolean): SemanticsNode? {
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque(listOf(owner.rootSemanticsNode))
                while (queue.isNotEmpty()) {
                    val node = queue.removeFirst()
                    if (match(node)) return node
                    queue.addAll(node.children)
                }
            }
            return null
        }
    }

    private companion object {
        const val RowTag = "loadMore"
        const val Retry = "重试"
        const val FrameNanos = 16_666_667L
    }
}
