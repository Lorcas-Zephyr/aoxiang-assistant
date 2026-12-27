// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiCarousel
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class DesktopWheelOverscrollTest {
    @After
    fun tearDown() {
        WheelScrollTracker.resetForTest()
    }

    @Test
    fun discreteMouseWheelStopsAtBoundsAndDoesNotTriggerTouchFlingOvershoot() {
        lateinit var overscroll: MochiOverscrollEffect
        val listState = LazyListState()

        val scene = ImageComposeScene(width = 400, height = 400, density = Density(1f)) {
            MochiTheme(systemBarAppearance = false) {
                ProvideMochiOverscroll {
                    overscroll = rememberMochiOverscrollEffect()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        overscrollEffect = overscroll,
                        flingBehavior = MochiScrollDefaults.flingBehavior(),
                    ) {
                        items(16) { idx ->
                            Box(Modifier.fillMaxWidth().height(50.dp)) { Text("行 $idx") }
                        }
                    }
                }
            }
        }
        try {
            var nowMs = 0L
            fun stepFrame(deltaMs: Long = 16L) {
                nowMs += deltaMs
                Snapshot.sendApplyNotifications()
                scene.render(nowMs * 1_000_000L).close()
            }

            stepFrame(0L)
            stepFrame()

            val center = Offset(200f, 200f)
            // 1. 先向下滚离顶部，再连续向上拨离散滚轮冲向顶部边界：撞边瞬间与静止后均不产生橡皮筋越界，也不置 dragging
            scene.sendPointerEvent(
                eventType = PointerEventType.Scroll,
                position = center,
                scrollDelta = Offset(0f, 1f),
                timeMillis = nowMs + 8L,
                type = PointerType.Mouse,
            )
            repeat(6) { stepFrame() }
            assertTrue(listState.canScrollBackward)

            repeat(4) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = center,
                    scrollDelta = Offset(0f, -1f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Mouse,
                )
                stepFrame()
                assertEquals("冲向顶部边界时离散滚轮不应越界", 0f, overscroll.offset.y, 0.01f)
                assertFalse(overscroll.dragging)
            }
            repeat(10) {
                stepFrame()
                assertEquals(0f, overscroll.offset.y, 0.01f)
            }
            assertEquals(0, listState.firstVisibleItemIndex)
            assertEquals(0, listState.firstVisibleItemScrollOffset)

            // 2. 从顶部拨相当于 Windows 单格（3 行 = 3 单位，400px 视口约 60px）的离散滚轮，且伴随鼠标悬停微移：
            // 动画结束后必须停在系统步长附近，不得触发 MochiFlingBehavior 触摸惯性继续滑出数百像素
            scene.sendPointerEvent(
                eventType = PointerEventType.Scroll,
                position = center,
                scrollDelta = Offset(0f, 3f),
                timeMillis = nowMs + 8L,
                type = PointerType.Mouse,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Move,
                position = center + Offset(3f, 1f),
                timeMillis = nowMs + 12L,
                type = PointerType.Mouse,
            )
            repeat(45) {
                stepFrame()
                assertEquals(0f, overscroll.offset.y, 0.01f)
            }
            val totalScrolledPx = listState.firstVisibleItemIndex * 50 + listState.firstVisibleItemScrollOffset
            assertTrue("单格 3 行滚轮应停在系统步长附近而不继续惯性滑行，实际=$totalScrolledPx", totalScrolledPx in 45..95)

            // 3. 连续向下拨滚轮直到底部边界并继续拨动：全程不得拉出底部橡皮筋，也不得由 applyToFling 触发撞边回弹
            repeat(20) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = center,
                    scrollDelta = Offset(0f, 3f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Mouse,
                )
                stepFrame()
                assertEquals("到底部时离散滚轮不应越界", 0f, overscroll.offset.y, 0.01f)
            }
            repeat(20) {
                stepFrame()
                assertEquals(0f, overscroll.offset.y, 0.01f)
            }
            assertFalse(listState.canScrollForward)
        } finally {
            scene.close()
        }
    }

    @Test
    fun touchDragAndContinuousTrackpadRetainElasticOverscrollAndSettleBack() {
        lateinit var overscroll: MochiOverscrollEffect
        val listState = LazyListState()

        val scene = ImageComposeScene(width = 400, height = 400, density = Density(1f)) {
            MochiTheme(systemBarAppearance = false) {
                overscroll = rememberMochiOverscrollEffect()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    overscrollEffect = overscroll,
                    flingBehavior = MochiScrollDefaults.flingBehavior(),
                ) {
                    items(15) { idx ->
                        Box(Modifier.fillMaxWidth().height(50.dp)) { Text("项 $idx") }
                    }
                }
            }
        }
        try {
            var nowMs = 0L
            fun stepFrame(deltaMs: Long = 16L) {
                nowMs += deltaMs
                Snapshot.sendApplyNotifications()
                scene.render(nowMs * 1_000_000L).close()
            }

            stepFrame(0L)
            stepFrame()
            val center = Offset(200f, 180f)

            // 1. 触控板双指连续滚动（PanStart -> PanMove -> PanEnd）在列表顶部下拉时保留橡皮筋越界，结束手势后自动回弹归零
            val trackpadPointers = listOf(
                ComposeScenePointer(
                    id = PointerId(0L),
                    position = center,
                    pressed = false,
                    type = PointerType.Mouse,
                ),
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.PanStart,
                pointers = trackpadPointers,
                timeMillis = nowMs + 8L,
                panGestureOffset = Offset.Zero,
            )
            stepFrame()

            repeat(4) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.PanMove,
                    pointers = trackpadPointers,
                    timeMillis = nowMs + 8L,
                    panGestureOffset = Offset(0f, -35f),
                )
                stepFrame()
            }
            assertTrue("触控板双指连续滚动在顶部应保留橡皮筋拉伸，实际=${overscroll.offset.y}", overscroll.offset.y > 5f)

            scene.sendPointerEvent(
                eventType = PointerEventType.PanEnd,
                pointers = trackpadPointers,
                timeMillis = nowMs + 8L,
                panGestureOffset = Offset.Zero,
            )
            repeat(55) { stepFrame() }
            assertEquals("触控板结束手势后橡皮筋应自动回弹至 0", 0f, overscroll.offset.y, 0.5f)

            // 2. 触摸拖拽下拉在顶部保留橡皮筋越界并置 dragging = true，松手回弹
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = center,
                timeMillis = nowMs + 8L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            stepFrame()
            repeat(4) { i ->
                scene.sendPointerEvent(
                    eventType = PointerEventType.Move,
                    position = center + Offset(0f, (i + 1) * 30f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = true),
                )
                stepFrame()
            }
            assertTrue("触摸下拉应产生橡皮筋位移", overscroll.offset.y > 5f)
            assertTrue("触摸下拉应标记 dragging", overscroll.dragging)

            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = center + Offset(0f, 120f),
                timeMillis = nowMs + 8L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            repeat(55) { stepFrame() }
            assertEquals("触摸松手后应回弹至 0", 0f, overscroll.offset.y, 0.5f)
        } finally {
            scene.close()
        }
    }

    @Test
    fun mouseWheelInsideMediumSheetScrollsBodyWithoutDraggingOrDismissingSheet() {
        lateinit var sheetState: MochiSheetState
        lateinit var bodyScroll: ScrollState

        val scene = ImageComposeScene(width = 520, height = 560, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        sheetState = rememberMochiSheetState(
                            detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
                            initial = MochiSheetDetent.Medium,
                        )
                        bodyScroll = rememberScrollState()
                        Box(Modifier.fillMaxSize())
                        MochiSheet(sheetState) {
                            MochiSheetScaffold(
                                header = { MochiSheetHeader("详情面板") },
                                scrollState = bodyScroll,
                            ) {
                                repeat(20) { i ->
                                    Box(Modifier.fillMaxWidth().height(48.dp)) { Text("面板内容 $i") }
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var nowMs = 0L
            fun stepFrame(deltaMs: Long = 16L) {
                nowMs += deltaMs
                Snapshot.sendApplyNotifications()
                scene.render(nowMs * 1_000_000L).close()
            }

            stepFrame(0L)
            sheetState.show()
            repeat(6) { stepFrame() }

            val initialTop = sheetState.top.value
            assertTrue("Medium 档位应位于半屏 (top > 0)", initialTop > 50f)
            val inSheetPoint = Offset(260f, 450f)

            // 向下拨滚轮：应直接滚动面板正文，而不是把面板卡在半屏与全屏之间
            repeat(2) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = inSheetPoint,
                    scrollDelta = Offset(0f, 1f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Mouse,
                )
                repeat(8) { stepFrame() }
            }
            assertTrue("面板内滚轮应推进正文滚动", bodyScroll.value > 0)
            assertEquals("滚轮不应拖动面板档位", initialTop, sheetState.top.value, 0.5f)
            assertFalse(sheetState.dragging)

            // 向上拨滚轮滚回顶部并继续向上拨：不应将面板往下拽或误关闭
            repeat(6) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = inSheetPoint,
                    scrollDelta = Offset(0f, -1f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Mouse,
                )
                repeat(6) { stepFrame() }
            }
            assertEquals(0, bodyScroll.value)
            assertEquals("滚到顶继续向上滚轮不应把面板往下拉", initialTop, sheetState.top.value, 0.5f)
            assertTrue(sheetState.requested)
            assertFalse(sheetState.dragging)
        } finally {
            scene.close()
        }
    }

    @Test
    fun carouselAtFirstPageDoesNotRubberBandOnDiscreteMouseWheel() {
        val scene = ImageComposeScene(width = 420, height = 260, density = Density(1f)) {
            MochiTheme(systemBarAppearance = false) {
                ProvideMochiOverscroll {
                    MochiCarousel(
                        pageCount = 3,
                        height = 180.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                        Box(Modifier.fillMaxSize().testTag("card_$page")) { Text("卡片 $page") }
                    }
                }
            }
        }
        try {
            var nowMs = 0L
            fun stepFrame(deltaMs: Long = 16L) {
                nowMs += deltaMs
                Snapshot.sendApplyNotifications()
                scene.render(nowMs * 1_000_000L).close()
            }

            fun findByTag(tag: String): SemanticsNode? {
                for (owner in scene.semanticsOwners) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(owner.unmergedRootSemanticsNode)
                    while (queue.isNotEmpty()) {
                        val node = queue.removeFirst()
                        if (node.config.getOrNull(SemanticsProperties.TestTag) == tag) return node
                        queue.addAll(node.children)
                    }
                }
                return null
            }

            stepFrame(0L)
            stepFrame()
            val card0Before = findByTag("card_0")
            assertNotNull(card0Before)
            val restLeft = card0Before!!.boundsInWindow.left

            // 先微移离开左边界，再连续朝左边界拨离散横向滚轮冲向首张卡片边界：全程卡片左缘不得超过静止位置（不拉出橡皮筋）
            scene.sendPointerEvent(
                eventType = PointerEventType.Scroll,
                position = Offset(210f, 100f),
                scrollDelta = Offset(1f, 0f),
                timeMillis = nowMs + 8L,
                type = PointerType.Mouse,
            )
            stepFrame()
            repeat(6) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = Offset(210f, 100f),
                    scrollDelta = Offset(-1f, 0f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Mouse,
                )
                stepFrame()
                val currentLeft = findByTag("card_0")!!.boundsInWindow.left
                assertTrue("冲回首页边界时离散滚轮不应向右拉出橡皮筋: rest=$restLeft cur=$currentLeft", currentLeft <= restLeft + 0.5f)
            }
            repeat(20) { stepFrame() }
            assertEquals(restLeft, findByTag("card_0")!!.boundsInWindow.left, 0.5f)
        } finally {
            scene.close()
        }
    }
}
