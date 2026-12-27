// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class GestureReleaseTest {
    @get:Rule val rule = createComposeRule()

    // 只发一次 MOVE。忽略这一帧里合并的三个采样点时，无法从按下和这次移动估出速度。
    @OptIn(ExperimentalTestApi::class)
    private fun TouchInjectionScope.flick(delta: Offset, pause: Boolean = false, origin: Offset = Offset.Zero) {
        // TouchInjectionScope 会把 down、updatePointerTo 转为根坐标。moveWithHistory
        // 的历史点直接交给 InputDispatcher，需显式加上节点在根布局中的位置。
        val start = origin + center
        down(center)
        updatePointerTo(0, center + delta)
        moveWithHistory(
            listOf(-18L, -12L, -6L),
            listOf(start + delta * 0.25f, start + delta * 0.5f, start + delta * 0.75f),
            24L,
        )
        if (pause) advanceEventTime(100L)
        up()
    }

    @Test
    fun cardFlickUsesBatchedMovesButDoesNotFlingAfterAHold() {
        val velocities = mutableListOf<Float>()
        var dismissals = 0
        rule.setContent {
            val scope = rememberCoroutineScope()
            Box(
                Modifier.size(240.dp).testTag("card").pointerInput(Unit) {
                    detectHorizontalDismissOrTap(
                        canSwipe = { true },
                        canRubberBand = { false },
                        reduceMotion = false,
                        currentOffset = { 0f },
                        snapOffset = {},
                        settleBack = { v, _ -> velocities.add(v) },
                        onThresholdChanged = {},
                        onSwipedOut = { _, v, _, _ ->
                            dismissals++
                            velocities.add(v)
                        },
                        onTap = { error("Unexpected tap") },
                        flingVelocityPx = 800f,
                        scope = scope,
                    )
                },
            )
        }
        val card = rule.onNodeWithTag("card")
        card.performTouchInput { flick(Offset(36f, 0f)) }
        card.performTouchInput { flick(Offset(36f, 0f), pause = true) }
        rule.runOnIdle {
            assertEquals(1, dismissals)
            assertEquals(2, velocities.size)
            assertTrue("Expected a fast fling, got $velocities", velocities.first() > 800f)
            assertEquals(0f, velocities.last(), 0.1f)
        }
    }

    @Test
    fun topBannerRegrabContinuesFromVisibleOffsetAndNextFlingFinishes() {
        val drag = Animatable(0f)
        val results = mutableListOf<TopBannerRelease>()
        var touchSlop = 0f
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val scope = rememberCoroutineScope()
            touchSlop = LocalViewConfiguration.current.touchSlop
            Box(
                Modifier.size(240.dp, 80.dp).testTag("banner").pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        results += dragTopBanner(down, scope, drag, false, 24.dp.toPx(), 14.dp, 1.5f) {}
                    }
                },
            )
        }
        rule.mainClock.advanceTimeByFrame()
        val banner = rule.onNodeWithTag("banner")
        banner.performTouchInput { flick(Offset(0f, -36f), pause = true) }
        rule.mainClock.advanceTimeBy(48L)
        val heldAt = rule.runOnIdle {
            assertEquals(TopBannerRelease.Return, results.single())
            assertTrue("Expected rebound, got ${drag.value}", drag.value > -36f && drag.value < 0f)
            drag.value
        }
        banner.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(100L)
        rule.runOnIdle { assertEquals(heldAt, drag.value, 0.1f) }
        banner.performTouchInput {
            // 横幅仅在严格越过触摸阈值后才认作拖动，刚好等于阈值会触发点击。
            moveBy(Offset(0f, touchSlop + 8f))
            advanceEventTime(100L)
            up()
        }
        rule.mainClock.advanceTimeBy(1000L)
        rule.runOnIdle {
            assertEquals(2, results.size)
            assertEquals(TopBannerRelease.Return, results.last())
            assertEquals(0f, drag.value, 0.1f)
            assertFalse(drag.isRunning)
        }
        banner.performTouchInput { flick(Offset(0f, -36f)) }
        rule.mainClock.advanceTimeBy(1200L)
        rule.runOnIdle {
            assertEquals(TopBannerRelease.Dismiss, results.last())
            assertEquals(3, results.size)
            assertTrue("Exit interrupted at ${drag.value}", drag.value < -160f)
            assertFalse(drag.isRunning)
        }
    }

    @Test
    fun sheetUsesTheSlopCrossingMoveAndIgnoresVelocityAfterHoldingStill() {
        lateinit var sheet: MochiSheetState
        val touches = mutableListOf<String>()
        rule.mainClock.autoAdvance = false
        fun renderFrames(count: Int) {
            repeat(count) {
                Snapshot.sendApplyNotifications()
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
            }
        }
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    sheet = rememberMochiSheetState(
                        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
                        initial = MochiSheetDetent.Medium,
                    )
                    Box(Modifier.fillMaxSize().mochiSheetBackdrop(sheet))
                    MochiSheet(sheet) {
                        // 半屏也按全屏高度测量正文。只在可见上部注入，避免触点落在窗口底边。
                        Box(
                            Modifier.size(180.dp).testTag("sheet").pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Final)
                                        val point = event.changes.first()

                                        @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
                                        val history = point.historical.map { it.position.y }
                                        touches.add("${event.type} y=${point.position.y} history=$history consumed=${point.isConsumed}")
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
        renderFrames(4)
        rule.runOnIdle { sheet.show() }
        // 窗口先挂载，下一轮布局才回填高度。逐帧分发 Android 布局和档位监听。
        renderFrames(8)
        rule.runOnIdle {
            assertTrue(sheet.height > 0f)
            assertEquals(sheet.mediumTop, sheet.top.value, 1f)
        }
        val surface = rule.onNodeWithTag("sheet")
        val origin = surface.fetchSemanticsNode().boundsInRoot.topLeft
        val touchArea = surface.fetchSemanticsNode().boundsInWindow
        assertTrue("touch area: $touchArea", touchArea.height > 128f && touchArea.bottom < sheet.height)
        fun awaitRequest(sequence: Int) {
            // 回到原档时 targetDetent 不变。让 snapshotFlow 消费松手请求后再读取实际位置。
            renderFrames(4)
            rule.runOnIdle {
                val info = "events=$touches, visible=${sheet.isVisible} top=${sheet.top.value} target=${sheet.targetDetent}"
                assertEquals(info, sequence, sheet.detentRequestSeq)
                assertFalse(sheet.dragging)
            }
        }
        surface.performTouchInput { flick(Offset(0f, -64f), pause = true, origin = origin) }
        awaitRequest(1)
        rule.runOnIdle {
            assertEquals(MochiSheetDetent.Medium, sheet.targetDetent)
            assertEquals(sheet.mediumTop, sheet.top.value, 1f)
        }
        surface.performTouchInput {
            // 两次独立的按下分属不同手势，第二次移动后仍立即松手。
            advanceEventTime(100L)
            flick(Offset(0f, -64f), origin = origin)
        }
        awaitRequest(2)
        rule.runOnIdle {
            assertEquals(MochiSheetDetent.Large, sheet.targetDetent)
            assertEquals(sheet.largeTop, sheet.top.value, 1f)
            assertFalse(sheet.dragging)
        }
    }
}
