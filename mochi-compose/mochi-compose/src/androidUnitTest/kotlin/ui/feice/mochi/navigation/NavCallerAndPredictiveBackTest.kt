// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RecordingCanvas
import android.graphics.RenderNode
import android.media.ImageReader
import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class NavCallerAndPredictiveBackTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun revealFrameClampsBottomUndershootAndComputesPageAlphaInZeroToPointThree() {
        val cardBounds = Rect(24f, 180f, 336f, 280f) // width = 312, height = 100
        val pageSize = Size(360f, 800f)
        val snap = NavCallerSnapshot(
            initialBounds = cardBounds,
            cornerRadiusPx = 26f,
            backgroundColor = Color.White,
        )

        // 起点与终点精确对齐源卡片与整屏
        assertEquals(cardBounds, snap.revealFrame(pageSize, moveProgress = 0f, scaleProgress = 0f, clipProgress = 0f))
        assertEquals(
            Rect(0f, 0f, 360f, 800f),
            snap.revealFrame(pageSize, moveProgress = 1f, scaleProgress = 1f, clipProgress = 1f),
        )

        // 对齐 0.3.0 源卡片退出与目标页进入时间窗，且在交接边界严格错峰零重叠
        assertEquals(1f, navCallerSourceAlpha(0f), 1e-4f)
        assertEquals(0f, navCallerPageAlpha(-0.08f), 1e-4f)
        assertEquals(0f, navCallerPageAlpha(0f), 1e-4f)
        assertEquals(0f, navCallerPageAlpha(CallerRevealSwitch), 1e-4f)
        assertEquals(0f, navCallerSourceAlpha(CallerRevealSwitch), 1e-4f)
        assertEquals(0.5f, navCallerPageAlpha(0.37f), 1e-4f)
        assertEquals(1f, navCallerPageAlpha(0.50f), 1e-4f)
        assertEquals(1f, navCallerPageAlpha(0.85f), 1e-4f)
        assertEquals(0f, navCallerSourceAlpha(0.14f, wide = true, heightRatio = 0.14f), 1e-4f)
        assertEquals(0f, navCallerPageAlpha(0.15f, wide = true), 1e-4f)
        assertEquals(1f, navCallerPageAlpha(0.60f, wide = true), 1e-4f)

        // 退场弹簧微回弹 (move < 0, scale < 0) 时，revealFrame 底边受 clip >= 0 约束绝不反掀削短卡片
        val undershootAtAnchor = snap.revealFrame(
            pageSize = pageSize,
            moveProgress = 0f,
            scaleProgress = -0.05f,
            clipProgress = -0.05f,
        )
        assertTrue(undershootAtAnchor.width < cardBounds.width)
        assertEquals(cardBounds.top, undershootAtAnchor.top, 1e-3f)
        assertEquals(cardBounds.bottom, undershootAtAnchor.bottom, 1e-3f)

        val undershootMoving = snap.revealFrame(
            pageSize = pageSize,
            moveProgress = -0.04f,
            scaleProgress = -0.04f,
            clipProgress = -0.02f,
        )
        assertTrue(undershootMoving.top > cardBounds.top)
        assertEquals(cardBounds.height, undershootMoving.height, 1e-3f)
        assertTrue(undershootMoving.bottom >= cardBounds.bottom)
    }

    @Test
    fun beginReturnAndResumeOpenMaintainZeroPositionJumpWhenTargetMoves() {
        var liveRect = Rect(20f, 200f, 340f, 300f)
        val snap = NavCallerSnapshot(
            initialBounds = liveRect,
            cornerRadiusPx = 24f,
            backgroundColor = Color.White,
            liveBoundsOverride = { liveRect },
        )

        // 打开至 0.6 时底层列表已滚动 +90px，调用 beginReturn 起步必须零跳变，终点精确收敛到新锚点
        val posBeforeReturn = snap.animatedPosition(0.6f)
        liveRect = Rect(20f, 290f, 340f, 390f)
        snap.beginReturn(0.6f, posBeforeReturn)

        val posAtReturnStart = snap.animatedPosition(0.6f)
        assertEquals(posBeforeReturn.x, posAtReturnStart.x, 1e-3f)
        assertEquals(posBeforeReturn.y, posAtReturnStart.y, 1e-3f)

        val posAtReturnEnd = snap.animatedPosition(0f)
        assertEquals(20f, posAtReturnEnd.x, 1e-3f)
        assertEquals(290f, posAtReturnEnd.y, 1e-3f)

        // 缩回中途 (p = 0.35) 底层列表再次滚动 +40px 后用户点击卡片掉头重开，起步零跳变且终点精确回到 (0, 0)
        liveRect = Rect(20f, 330f, 340f, 430f)
        val posBeforeReopen = snap.animatedPosition(0.35f)
        snap.resumeOpen(0.35f)

        val posAtReopenStart = snap.animatedPosition(0.35f)
        assertEquals(posBeforeReopen.x, posAtReopenStart.x, 1e-3f)
        assertEquals(posBeforeReopen.y, posAtReopenStart.y, 1e-3f)

        val posAtFullOpen = snap.animatedPosition(1f)
        assertEquals(0f, posAtFullOpen.x, 1e-3f)
        assertEquals(0f, posAtFullOpen.y, 1e-3f)
    }

    @Test
    fun presentationSolves2DAffineFollowMatrixAccurately() {
        var currentMatrix = Matrix().apply {
            translate(24f, 420f)
        }
        val liveRect = Rect(24f, 420f, 336f, 520f)
        val snap = NavCallerSnapshot(
            initialBounds = liveRect,
            cornerRadiusPx = 24f,
            backgroundColor = Color.White,
            liveBoundsOverride = { liveRect },
            liveTransformOverride = { out ->
                for (i in out.values.indices) out.values[i] = currentMatrix.values[i]
                true
            },
        )

        snap.followCaller(scaleProgress = 0.15f, clipProgress = 0.15f, hostSize = Size(360f, 800f))
        assertTrue(snap.followsCaller)

        // 模拟底层列表同时发生滚动平移、弹性越界非均匀拉伸与轻微旋转
        val initialInverse = Matrix(currentMatrix.values.copyOf()).also { it.invert() }
        val updated = Matrix().apply {
            translate(36f, 372f)
            rotateZ(12.5f)
            scale(1.04f, 1.16f)
        }
        currentMatrix = updated

        val queryPoint = Offset(28f, 410f)
        val expectedOrigin = updated.map(initialInverse.map(queryPoint))
        val pres = checkNotNull(snap.presentation(queryPoint))

        assertEquals(expectedOrigin.x, pres.position.x, 1e-2f)
        assertEquals(expectedOrigin.y, pres.position.y, 1e-2f)
        assertEquals(1.04f, pres.scaleX, 1e-3f)
        assertEquals(1.16f, pres.scaleY, 1e-3f)
        assertEquals(12.5f, pres.rotationZ, 1e-2f)
    }

    @Test
    fun concurrentCardOpenPreservesExitingCardAndCachesG2CornerMasks() = runBlocking {
        val maskA = NavCornerMaskCache.obtain(26f, 320f, 120f)
        val maskB = NavCornerMaskCache.obtain(26f, 320f, 120f)
        assertNotNull(maskA)
        assertEquals(ImageBitmapConfig.Alpha8, maskA!!.config)
        assertSame(maskA, maskB)

        val nav = MochiNavigator("home", restored = null, nextId = 0)
        val geo = NavGeometry(nav).apply {
            size = Size(360f, 800f)
            spec = MochiNavSpec(
                open = MochiMotionTokens.Page,
                close = MochiMotionTokens.Page,
                cancel = MochiMotionTokens.Page,
                sourceScrim = Color.Black.copy(alpha = 0.5f),
            )
        }
        val home = nav.entries.single()

        nav.push("detailA", from = "card-a")
        val entryA = nav.entries.last()
        entryA.progress.snapTo(0.6f)
        entryA.move.snapTo(0.6f)
        assertTrue(nav.pop())
        assertTrue(entryA.closing)

        // 在旧卡片 A 缩回中途立即打开新卡片 B：旧卡片 A 不被暴力删除，两者共享真实父页面 home
        nav.push("detailB", from = "card-b")
        val entryB = nav.entries.last()
        assertEquals(3, nav.entries.size)
        assertTrue(entryA in nav.entries)
        assertTrue(entryA.closing)
        assertFalse(entryB.closing)
        assertSame(home, nav.under(entryA))
        assertSame(home, nav.under(entryB))
        assertNull(nav.above(entryA))

        // 验证压暗绘制：当新卡片 B 压暗度 (0.8) 超过旧卡片 A (0.6) 时，新压暗层位于 A 之上且旧层残差归零不叠加死黑
        entryB.progress.snapTo(0.8f)
        entryB.move.snapTo(0.8f)
        val androidBmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val bmp = androidBmp.asImageBitmap()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bmp), Size(16f, 16f)) {
            drawRect(Color.White)
            geo.drawSourceScrimUnder(entryA, this)
            geo.drawSourceScrimUnder(entryB, this)
        }
        // 白色底盖上单层 0.5 * 0.8 = 0.4 黑幕后，通道亮度约为 1.0 * (1 - 0.4) = 0.6（若双重叠加会跌至 0.42）
        val redChannel = ((androidBmp.getPixel(8, 8) ushr 16) and 0xFF) / 255f
        assertEquals(0.6f, redChannel, 0.03f)
    }

    @Test
    fun predictiveBackLeftEdgeTracksSourceContainer1To1AndRestoresOnCancel() {
        lateinit var nav: MochiNavigator
        lateinit var dispatcher: OnBackPressedDispatcher
        var hostWidthPx = 0f

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                nav = rememberMochiNavigator("home")
                Box(Modifier.fillMaxSize().onSizeChanged { hostWidthPx = it.width.toFloat() }) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        if (route == "home") {
                            Box(Modifier.fillMaxSize().background(Color.White)) {
                                Box(
                                    Modifier
                                        .padding(24.dp)
                                        .size(140.dp, 96.dp)
                                        .mochiNavSource("card-1", 24.dp, Color.LightGray)
                                        .background(Color.LightGray),
                                )
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(Color.Cyan)) {
                                Text("Detail Page")
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        // 打开来源卡片页并等待展开动画完全停稳在 1.0f
        rule.runOnIdle { nav.push("detail", from = "card-1") }
        rule.waitForIdle()
        val detail = nav.entries.last()
        rule.runOnIdle {
            assertEquals("detail", nav.current)
            assertEquals(1f, detail.progress.value, 1e-3f)
            assertEquals(1f, detail.move.value, 1e-3f)
        }

        // 左边缘预测性返回拖动至 50% 屏宽：按 v0.3.0 曲线直接 1:1 写入 back 通道（无 32ms 微弹簧与双曲阻尼滞后）
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT))
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.runOnIdle {
            assertTrue(detail.backActive)
        }

        rule.runOnIdle {
            dispatcher.dispatchOnBackProgressed(BackEventCompat(hostWidthPx * 0.5f, 300f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(0.5f, detail.back.value, 1e-4f)
            assertEquals(1f, detail.progress.value, 1e-4f)
            assertEquals(1f, detail.move.value, 1e-4f)
            assertNull(detail.callerSideExit)
        }

        // 往左滑回至 20% 屏宽：back 1:1 精确回退至 0.2f
        rule.runOnIdle {
            dispatcher.dispatchOnBackProgressed(BackEventCompat(hostWidthPx * 0.2f, 300f, 0.2f, BackEventCompat.EDGE_LEFT))
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(0.2f, detail.back.value, 1e-4f)
        }

        // 取消返回手势：沿 spec.cancel 平滑恢复至 back = 0f 整屏静止态
        rule.runOnIdle {
            dispatcher.dispatchOnBackCancelled()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertFalse(detail.backActive)
            assertEquals("detail", nav.current)
            assertEquals(0f, detail.back.value, 1e-3f)
            assertEquals(1f, detail.progress.value, 1e-3f)
            assertEquals(1f, detail.move.value, 1e-3f)
        }
    }

    @Test
    fun predictiveBackRightEdgePreviewsAndPopsCleanlyOnCommit() {
        lateinit var nav: MochiNavigator
        lateinit var dispatcher: OnBackPressedDispatcher
        var hostWidthPx = 0f

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                nav = rememberMochiNavigator("home")
                Box(Modifier.fillMaxSize().onSizeChanged { hostWidthPx = it.width.toFloat() }) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        if (route == "home") {
                            Box(Modifier.fillMaxSize().background(Color.White)) {
                                Box(
                                    Modifier
                                        .padding(24.dp)
                                        .size(140.dp, 96.dp)
                                        .mochiNavSource("card-1", 24.dp, Color.LightGray)
                                        .background(Color.LightGray),
                                )
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(Color.Cyan)) {
                                Text("Detail Page")
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        rule.runOnIdle { nav.push("detail", from = "card-1") }
        rule.waitForIdle()
        val detail = nav.entries.last()

        // 右边缘滑动同样按 v0.3.0 实时触发预测性返回预览（back = 0.6f, backEdge = EDGE_RIGHT）
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(hostWidthPx, 300f, 0f, BackEventCompat.EDGE_RIGHT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(hostWidthPx * 0.4f, 300f, 0.6f, BackEventCompat.EDGE_RIGHT))
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.runOnIdle {
            assertTrue(detail.backActive)
            assertTrue(detail.inTransition)
            assertEquals(BackEventCompat.EDGE_RIGHT, detail.backEdge)
            assertEquals(0.6f, detail.back.value, 1e-4f)
        }

        // 右边缘取消：弹回整屏静止态
        rule.runOnIdle {
            dispatcher.dispatchOnBackCancelled()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("detail", nav.current)
            assertFalse(detail.backActive)
            assertEquals(0f, detail.back.value, 1e-3f)
            assertEquals(1f, detail.progress.value, 1e-4f)
        }

        // 右边缘再次滑动并松手确认返回：正常调用 navigator.pop() 执行退出动画返回上一页
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(hostWidthPx, 300f, 0f, BackEventCompat.EDGE_RIGHT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(hostWidthPx * 0.35f, 300f, 0.65f, BackEventCompat.EDGE_RIGHT))
            dispatcher.onBackPressed()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("home", nav.current)
            assertEquals(listOf("home"), nav.backStack)
        }
    }

    @Test
    fun sourceCardInnerIconAndHiddenBottomBarNeverVanishDuringOpenAndClose() {
        lateinit var nav: MochiNavigator
        lateinit var dispatcher: OnBackPressedDispatcher
        lateinit var hostView: View
        var hostWidthPx = 0f

        rule.setContent {
            hostView = LocalView.current
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                nav = rememberMochiNavigator("home")
                Box(Modifier.size(320.dp, 560.dp).onSizeChanged { hostWidthPx = it.width.toFloat() }) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        if (route == "home") {
                            Box(Modifier.fillMaxSize().background(Color.White)) {
                                // 来源卡片：内嵌 mochiPressDeform 子层 + 鲜明红色图标块
                                Box(
                                    Modifier
                                        .padding(start = 24.dp, top = 48.dp)
                                        .size(160.dp, 96.dp)
                                        .mochiNavSource("card-icon", 20.dp, Color(0xFFE8E8E8))
                                        .testTag("press-card")
                                        .mochiPressDeform()
                                        .clickable { nav.push("detail", from = "card-icon") }
                                        .background(Color(0xFFE8E8E8)),
                                ) {
                                    Box(
                                        Modifier
                                            .padding(16.dp)
                                            .size(44.dp)
                                            .background(Color(0xFFFF0000)),
                                    )
                                }
                                // 底部栏：同时挂载 mochiHideWhenCovered 与 mochiNavOccluder，画鲜明蓝色块
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .mochiHideWhenCovered()
                                        .mochiNavOccluder()
                                        .background(Color(0xFF0055FF)),
                                )
                            }
                        } else {
                            // 目标详情页（无红无蓝，保证红/蓝像素只能来自源卡片内部图标与底栏）
                            Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F2)))
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        // 1. 真实点击触发 mochiPressDeform (placeWithLayer) 并推入详情页
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("press-card").performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val detail = nav.entries.last()

        // 推进至打开初段 (moveProgress < 0.25f，目标页尚未完全遮盖源卡片快照且底栏尚未完全滑出视口)
        var guard = 0
        while (detail.move.value < 0.08f && guard++ < 15) {
            rule.mainClock.advanceTimeByFrame()
        }
        assertTrue("打开初段进度应在显影窗口内: move=${detail.move.value}", detail.move.value in 0.05f..0.28f)
        val openEarlyBmp = captureViewBitmap(hostView)
        assertTrue("打开初段源卡片内部红色图标绝不能消失", countRedIconPixels(openEarlyBmp) > 20)
        assertTrue("打开初段底栏在滑出视口前必须可见", countBlueBarPixels(openEarlyBmp) > 50)

        // 继续推进到打开中段 (0.28f < clip < 0.50f，底栏仍在滑出途中)
        while (effectiveClip(detail) < 0.30f && guard++ < 30) {
            rule.mainClock.advanceTimeByFrame()
        }
        if (effectiveClip(detail) < 0.52f) {
            val openMidBmp = captureViewBitmap(hostView)
            assertTrue("打开中段底栏在完全滑出前不能提前蒸发", countBlueBarPixels(openMidBmp) > 20)
        }

        // 2. 放行时钟让打开动画及 PressDeform (~180ms 子 OwnedLayer 销毁切回 place) 彻底结束
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()

        // 3. 预测性返回拉回至底栏露出区间 (clip < 0.52f)：验证返回期间 carriedBars 代画底栏绝不隐身
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 280f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(hostWidthPx * 0.95f, 280f, 0.95f, BackEventCompat.EDGE_LEFT))
        }
        rule.mainClock.advanceTimeBy(80)
        rule.waitForIdle()
        val home = nav.entries.first()
        assertTrue("跟手拉到底时 cover 应小于 HideDoneAt (0.6)", nav.coverOf(home) < HideDoneAt)
        val swipeBackBmp = captureViewBitmap(hostView)
        assertTrue("预测性返回期间底栏必须随进度滑回可见，绝不隐身", countBlueBarPixels(swipeBackBmp) > 30)

        // 4. 松手提交关闭，推进到回退末段显影区 (0.03f < moveProgress <= 0.15f)：
        // 验证 PressDeform 子层销毁后 NavSourceNode 已重录完整图层，卡片内部红色图标绝不清空！
        rule.runOnIdle {
            dispatcher.onBackPressed()
        }
        guard = 0
        while (detail.move.value > 0.15f && guard++ < 60) {
            rule.mainClock.advanceTimeByFrame()
        }
        assertTrue("关闭回退应进入源卡片显影区间: move=${detail.move.value}", detail.move.value in 0.02f..0.16f)
        val closingBmp = captureViewBitmap(hostView)
        assertTrue("PressDeform 回弹销毁子层后，关闭回退阶段卡片内红色图标必须完整保留", countRedIconPixels(closingBmp) > 20)
        assertTrue("关闭回退阶段底栏必须持续可见", countBlueBarPixels(closingBmp) > 50)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    @Test
    fun sharedElementFlightNeverDropsFrameWhenSingleSideReadyOrTargetUnplaced() {
        lateinit var nav: MochiNavigator
        lateinit var hostView: View
        var showTargetShared by mutableStateOf(true)

        rule.setContent {
            hostView = LocalView.current
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                nav = rememberMochiNavigator("home")
                Box(Modifier.size(320.dp, 560.dp)) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        if (route == "home") {
                            Box(Modifier.fillMaxSize().background(Color.White)) {
                                Box(
                                    Modifier
                                        .padding(24.dp)
                                        .size(150.dp, 96.dp)
                                        .mochiNavSource("card-shared", 20.dp, Color(0xFFEAEAEA))
                                        .background(Color(0xFFEAEAEA)),
                                ) {
                                    Box(
                                        Modifier
                                            .padding(16.dp)
                                            .size(48.dp)
                                            .mochiNavSharedElement("cover")
                                            .background(Color(0xFF00CC44)),
                                    )
                                }
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(Color(0xFFF4F4F4))) {
                                if (showTargetShared) {
                                    Box(
                                        Modifier
                                            .padding(top = 64.dp, start = 40.dp)
                                            .size(96.dp)
                                            .mochiNavSharedElement("cover")
                                            .background(Color(0xFF00CC44)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        // 0. 模拟实机首页已正常绘制上屏
        assertTrue("初始首页共享绿色封面必须可见", countGreenSharedPixels(captureViewBitmap(hostView)) > 20)

        // 1. 打开首帧与起飞初帧：即使目标端刚挂载或单边就绪，共享绿色封面全程不丢帧
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { nav.push("detail", from = "card-shared") }
        repeat(4) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            val bmp = captureViewBitmap(hostView)
            val green = countGreenSharedPixels(bmp)
            assertTrue(
                "打开第 ${it + 1} 帧共享绿色封面像素绝不能丢失 (green=$green, handles=${nav.sharedHandles.size}, " +
                    "aLayer=${nav.sharedHandles.firstOrNull()?.layer != null}, bLayer=${nav.sharedHandles.lastOrNull()?.layer != null}, " +
                    "move=${nav.entries.last().move.value})",
                green > 20,
            )
        }

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        // 2. 详情页完全打开静止后触发返回首帧：底层卡片刚唤醒阶段共享绿色封面不闪烁不丢失
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { assertTrue(nav.pop()) }
        repeat(4) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            val bmp = captureViewBitmap(hostView)
            val green = countGreenSharedPixels(bmp)
            assertTrue("返回第 ${it + 1} 帧共享绿色封面像素绝不能丢失 (green=$green)", green > 20)
        }

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        // 3. 重新打开详情页，模拟详情页将共享元素滚出视口卸载 (showTargetShared = false)，随后返回：
        // 来源卡片必须立即重录未挖空的完整图层，缩回阶段绿色图标在容器卡片上完整呈现（不出现空洞卡片）
        rule.runOnIdle { nav.push("detail", from = "card-shared") }
        rule.waitForIdle()

        rule.runOnIdle { showTargetShared = false }
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        val detail = nav.entries.last()
        rule.runOnIdle { assertTrue(nav.pop()) }
        rule.waitForIdle()
        var guard = 0
        while (detail.move.value > 0.15f && guard++ < 60) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        assertTrue("应进入源卡片回退显影区间: move=${detail.move.value}", detail.move.value in 0.02f..0.16f)
        val unplacedReturnBmp = captureViewBitmap(hostView)
        assertTrue(
            "目标端共享元素滚出视口后返回，源卡片快照必须已重录完整绿色图标而非挖空空洞",
            countGreenSharedPixels(unplacedReturnBmp) > 20,
        )

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    @Test
    fun cornerMaskCacheReusesSingleCanonicalTextureAcrossDynamicRadii() {
        NavCornerMaskCache.clearForTest()
        assertEquals(0, NavCornerMaskCache.cachedCount)

        val androidBmp = Bitmap.createBitmap(360, 800, Bitmap.Config.ARGB_8888)
        val imageBmp = androidBmp.asImageBitmap()
        val bounds = Rect(0f, 0f, 360f, 800f)

        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(imageBmp), bounds.size) {
            drawRect(Color.White)
            for (i in 0 until 40) {
                val r = 8f + i * 2f // 8f..86f <= 90f（全程处于标准 G2 区间 tW == 1, tH == 1）
                drawG2CornerMasks(bounds, r, r, r, r)
            }
        }

        assertEquals(
            "40 个动态像素半径在标准区间内必须复用唯一 1 张基准 G2 遮罩纹理",
            1,
            NavCornerMaskCache.cachedCount,
        )
    }

    @Test
    fun glassTabBarNeverFlickersOrDropsAcrossSourceSharedElementOpenPredictiveBackAndClose() {
        lateinit var nav: MochiNavigator
        lateinit var dispatcher: OnBackPressedDispatcher
        lateinit var hostView: View
        var hostWidthPx = 0f
        var densityPx = 1f

        rule.setContent {
            hostView = LocalView.current
            densityPx = LocalDensity.current.density
            MochiTheme(
                colors = lightColorScheme(),
                systemBarAppearance = false,
                materials = mochiGlassMaterials(),
            ) {
                dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                nav = rememberMochiNavigator("home")
                val tabs = remember {
                    persistentListOf(
                        MochiTabItem("首页") { tint ->
                            Box(Modifier.size(20.dp).background(tint))
                        },
                        MochiTabItem("纯玻璃采样区") {
                            // 右半侧留空不放前景图标，专门暴露纯净液态玻璃表面用于逐帧亮度与模糊连续性校验
                            Box(Modifier.size(1.dp))
                        },
                    )
                }
                Box(Modifier.size(320.dp, 560.dp).onSizeChanged { hostWidthPx = it.width.toFloat() }) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        if (route == "home") {
                            MochiTabScaffold(
                                items = tabs,
                                colors = MochiTabBarDefaults.colors(selectedContent = Color(0xFF0055FF)),
                                behavior = MochiTabBarDefaults.iconOnlyBehavior(),
                                background = Color(0xFFF6F2EA),
                            ) {
                                Box(Modifier.fillMaxSize().background(Color(0xFFF6F2EA))) {
                                    Box(
                                        Modifier
                                            .padding(start = 24.dp, top = 48.dp)
                                            .size(160.dp, 96.dp)
                                            .mochiNavSource("card-glass", 24.dp, Color.White)
                                            .testTag("glass-source-card")
                                            .clickable { nav.push("detail", from = "card-glass") }
                                            .background(Color.White),
                                    ) {
                                        Box(
                                            Modifier
                                                .padding(16.dp)
                                                .size(48.dp)
                                                .mochiNavSharedElement("hero")
                                                .background(Color(0xFF00CC44)),
                                        )
                                    }
                                    // 底栏背后铺设高频黑白相间横纹：真实液态玻璃会将其平滑模糊为均匀高亮度；
                                    // 一旦发生 1 帧丢层或半透明 coverFade 凹陷，原始高对比横纹将立刻刺穿暴漏
                                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                                        repeat(14) { idx ->
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .background(if (idx % 2 == 0) Color(0xFF1F2937) else Color.White),
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(Color(0xFFF2F4F7))) {
                                Box(
                                    Modifier
                                        .padding(top = 64.dp, start = 40.dp)
                                        .size(96.dp)
                                        .mochiNavSharedElement("hero")
                                        .background(Color(0xFF00CC44)),
                                )
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val w = hostView.width
        val h = hostView.height
        HardwareCaptureSession(w, h).use { hw ->
            // 预热首帧背板与共享金字塔烘焙后采集静止基准帧
            hw.capture(hostView)
            rule.waitForIdle()
            val restBmp = hw.capture(hostView)
            val home = nav.entries.first()
            val hideHandle = nav.hiddenHandles.single { it.entry === home }

            val restBlueCount = countBlueBarPixels(restBmp)
            assertTrue("静止态玻璃底栏蓝色选中图标必须清晰可见 (actual=$restBlueCount)", restBlueCount >= 30)
            val restIconCenterY = blueBarCentroidY(restBmp).roundToInt()
            val sampleX = (w * (190f / 320f)).roundToInt().coerceIn(0, w - 1)
            val outsideX = (12f * densityPx).roundToInt().coerceIn(0, w - 1)
            val halfSpan = (9f * densityPx).roundToInt().coerceAtLeast(4)
            val iconHalfPx = (12f * densityPx).roundToInt().coerceAtLeast(6)

            val rawBgContrast = verticalLumaRange(restBmp, outsideX, restIconCenterY - halfSpan, restIconCenterY + halfSpan)
            val restGlassContrast = verticalLumaRange(restBmp, sampleX, restIconCenterY - halfSpan, restIconCenterY + halfSpan)
            val restGlassLuma = verticalMeanLuma(restBmp, sampleX, restIconCenterY - halfSpan, restIconCenterY + halfSpan)
            assertTrue("底栏外原始黑白条纹应具高对比度 (> 0.60), actual=$rawBgContrast", rawBgContrast > 0.60f)
            assertTrue("静止态液态玻璃内部必须将背景条纹平滑模糊 (< 0.30), actual=$restGlassContrast", restGlassContrast < 0.30f)

            fun verifyVisibleGlassBarFrame(bmp: Bitmap, phase: String, detail: MochiNavEntry) {
                val dy = nav.hideOffset(hideHandle)
                val shiftedY = (restIconCenterY + dy).roundToInt()
                assertTrue("$phase 共享元素绿色像素绝不能丢帧", countGreenSharedPixels(bmp) > 20)
                if (shiftedY + maxOf(iconHalfPx, halfSpan) < h - 4) {
                    val blueInBand = countBluePixelsInBand(bmp, shiftedY - iconHalfPx - 6, shiftedY + iconHalfPx + 6)
                    assertTrue(
                        "$phase 底栏未滑出屏幕前绝不可发生 1 帧消失 (dy=$dy, cover=${nav.coverOf(home)}, blue=$blueInBand)",
                        blueInBand >= restBlueCount / 2,
                    )
                    // 源卡片展开到底栏高度之前，校验纯玻璃采样列既不刺穿暴露高频条纹、也不发生 coverFade 21% 不透明度凹陷
                    val cardReachedBar = effectiveClip(detail) > 0.62f
                    if (!cardReachedBar) {
                        val contrast = verticalLumaRange(bmp, sampleX, shiftedY - halfSpan, shiftedY + halfSpan)
                        val measuredLuma = verticalMeanLuma(bmp, sampleX, shiftedY - halfSpan, shiftedY + halfSpan)
                        val scrimAlpha = 0.36f * navUnderDim(effectiveClip(detail), detail.back.value)
                        val unattenuatedLuma = measuredLuma / (1f - scrimAlpha).coerceAtLeast(0.2f)
                        assertTrue(
                            "$phase 玻璃平滑模糊不可退化或丢层刺穿条纹 (contrast=$contrast, cover=${nav.coverOf(home)})",
                            contrast < 0.32f,
                        )
                        assertTrue(
                            "$phase 玻璃还原压暗后亮度必须保持连续无凹陷 (rest=$restGlassLuma, cur=$unattenuatedLuma, cover=${nav.coverOf(home)})",
                            abs(unattenuatedLuma - restGlassLuma) < 0.08f,
                        )
                    }
                }
            }

            // 1. 点击来源卡片触发 Open：逐帧验证首帧零分辨率跳变，且滑出全程无中段凹陷或丢帧
            rule.mainClock.autoAdvance = false
            rule.onNodeWithTag("glass-source-card").performClick()
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            val detail = nav.entries.last()
            val openFrame1Bmp = hw.capture(hostView)
            assertEquals("Open 首帧底栏蓝色图标像素数不得跳变", restBlueCount.toFloat(), countBlueBarPixels(openFrame1Bmp).toFloat(), 4f)
            if (nav.hideOffset(hideHandle) < 0.5f && effectiveClip(detail) < 0.005f) {
                val frame1MaxDiff = maxColumnChannelDiff(
                    restBmp,
                    openFrame1Bmp,
                    sampleX,
                    restIconCenterY - halfSpan,
                    restIconCenterY + halfSpan,
                )
                assertTrue("Open 首帧玻璃表面不得因全局 GlassMotion 发生 4 倍降分辨率跳变 (maxDiff=$frame1MaxDiff)", frame1MaxDiff <= 4)
            }
            verifyVisibleGlassBarFrame(openFrame1Bmp, "Open[1]", detail)

            var frameIdx = 1
            while (nav.isTransitioning && frameIdx < 80) {
                frameIdx++
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                val bmp = hw.capture(hostView)
                verifyVisibleGlassBarFrame(bmp, "Open[$frameIdx]", detail)
            }
            assertFalse("Open 动画应在有限帧内平稳收敛", nav.isTransitioning)

            // 2. 详情页完全静止态确认后，发起左边缘 Predictive Back 跟手往返多帧（滑出露底栏 -> 往回推 -> 再滑出）
            val forwardProgresses = floatArrayOf(0.15f, 0.35f, 0.55f, 0.78f, 0.95f)
            val reverseProgresses = floatArrayOf(0.70f, 0.45f, 0.25f, 0.85f)
            rule.runOnIdle {
                dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 280f, 0f, BackEventCompat.EDGE_LEFT))
                dispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 280f, 0f, BackEventCompat.EDGE_LEFT))
            }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            var sawBarDuringBack = false
            for (step in (forwardProgresses + reverseProgresses).withIndex()) {
                val p = step.value
                rule.runOnIdle {
                    dispatcher.dispatchOnBackProgressed(BackEventCompat(hostWidthPx * p, 280f, p, BackEventCompat.EDGE_LEFT))
                }
                repeat(2) { sub ->
                    rule.mainClock.advanceTimeByFrame()
                    rule.waitForIdle()
                    val bmp = hw.capture(hostView)
                    if (nav.hideOffset(hideHandle) < hideHandle.height + hideHandle.below - 2f) {
                        sawBarDuringBack = true
                    }
                    verifyVisibleGlassBarFrame(bmp, "PredictiveBack[${step.index}.$sub p=$p]", detail)
                }
            }
            assertTrue("预测性返回拉回期间底栏必须已滑入可见视口并完成像素校验", sawBarDuringBack)

            // 3. Cancel 取消预测性返回：逐帧滑回 1.0f 全屏静止态
            rule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
            var cancelFrame = 0
            while (nav.isTransitioning && cancelFrame < 60) {
                cancelFrame++
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                val bmp = hw.capture(hostView)
                verifyVisibleGlassBarFrame(bmp, "CancelRestore[$cancelFrame]", detail)
            }
            assertFalse("Cancel 恢复应在有限帧内平稳收敛", nav.isTransitioning)

            // 4. 标准 pop() Close 全程逐帧回退 + 落地帧零跳变验收
            rule.runOnIdle { assertTrue(nav.pop()) }
            var closeFrame = 0
            var sawBarDuringClose = false
            while (nav.isTransitioning && closeFrame < 90) {
                closeFrame++
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                val bmp = hw.capture(hostView)
                if (detail in nav.entries) {
                    if ((restIconCenterY + nav.hideOffset(hideHandle)).roundToInt() + iconHalfPx < h - 4) {
                        sawBarDuringClose = true
                    }
                    verifyVisibleGlassBarFrame(bmp, "Close[$closeFrame]", detail)
                }
            }
            assertTrue("Close 回退期间底栏必须持续可见", sawBarDuringClose)
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()

            val landingBmp = hw.capture(hostView)
            assertEquals("home", nav.current)
            assertEquals("落地帧底栏蓝色图标像素数必须精确复原", restBlueCount.toFloat(), countBlueBarPixels(landingBmp).toFloat(), 4f)
            val landingDiff = maxColumnChannelDiff(
                restBmp,
                landingBmp,
                sampleX,
                restIconCenterY - halfSpan,
                restIconCenterY + halfSpan,
            )
            assertTrue("Close 落地帧切回原位绘制时玻璃表面不得发生分辨率或亮度跳变 (maxDiff=$landingDiff)", landingDiff <= 4)
        }
    }

    @Test
    fun interruptedOpenClearsSteadyVelocitySoDelayedPopNeverLungesForward() {
        lateinit var nav: MochiNavigator
        lateinit var dispatcher: OnBackPressedDispatcher
        var hostWidthPx = 0f

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                nav = rememberMochiNavigator("home")
                Box(Modifier.size(320.dp, 560.dp).onSizeChanged { hostWidthPx = it.width.toFloat() }) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        if (route == "home") {
                            Box(Modifier.fillMaxSize().background(Color.White)) {
                                Box(
                                    Modifier
                                        .padding(24.dp)
                                        .size(140.dp, 96.dp)
                                        .mochiNavSource("card-vel", 24.dp, Color.LightGray)
                                        .background(Color.LightGray),
                                )
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(Color.Cyan))
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        // 1. 来源卡片页在打开高速上升中段 (0.25..0.80) 被预测性返回打断并取消
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { nav.push("detail", from = "card-vel") }
        var guard = 0
        while (nav.entries.last().progress.value < 0.30f && guard++ < 30) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        val detail = nav.entries.last()
        assertTrue("应在打开动画中段高速上升期打断: progress=${detail.progress.value}", detail.progress.value in 0.25f..0.85f)

        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 280f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 280f, 0f, BackEventCompat.EDGE_LEFT))
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.runOnIdle {
            dispatcher.dispatchOnBackProgressed(BackEventCompat(hostWidthPx * 0.25f, 280f, 0.25f, BackEventCompat.EDGE_LEFT))
        }
        rule.mainClock.advanceTimeBy(48)
        rule.waitForIdle()
        rule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        // 让取消恢复动画彻底停稳在 1.0f 并静置一段时间
        var restoreGuard = 0
        while (nav.isTransitioning && restoreGuard++ < 80) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(1f, detail.progress.value, 1e-4f)
        assertEquals(0f, detail.steadyVel[0], 0f)
        assertEquals(0f, detail.steadyVel[1], 0f)
        assertEquals(0f, detail.steadyVel[2], 0f)

        // 2. 随后发起正常 pop()：必须从 1.0f 直接单调向 0f 收缩，绝不可因残留正向 steadyVel 反向冲出 > 1.0f
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { assertTrue(nav.pop()) }
        var prevP = detail.progress.value
        repeat(6) { step ->
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            assertTrue("pop 第 ${step + 1} 帧不得反向冲出 > 1.0f: actual=${detail.progress.value}", detail.progress.value <= 1.0001f)
            assertTrue("pop 前段应单调向 0f 收缩: prev=$prevP, cur=${detail.progress.value}", detail.progress.value <= prevP + 1e-4f)
            prevP = detail.progress.value
        }
        assertTrue("pop 启动数帧后进度应已实质下降: actual=$prevP", prevP < 0.98f)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private fun captureViewBitmap(view: View): Bitmap {
        val w = view.width.coerceAtLeast(1)
        val h = view.height.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        return bitmap
    }

    private fun countRedIconPixels(bitmap: Bitmap): Int {
        var count = 0
        for (y in 0 until bitmap.height step 2) {
            for (x in 0 until bitmap.width step 2) {
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (r - g > 60 && r - b > 60) count++
            }
        }
        return count
    }

    private fun countBlueBarPixels(bitmap: Bitmap): Int {
        var count = 0
        val startY = (bitmap.height * 0.75f).toInt()
        for (y in startY until bitmap.height step 2) {
            for (x in 0 until bitmap.width step 2) {
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (b - r > 80 && b - g > 50) count++
            }
        }
        return count
    }

    private fun countGreenSharedPixels(bitmap: Bitmap): Int {
        var count = 0
        for (y in 0 until bitmap.height step 2) {
            for (x in 0 until bitmap.width step 2) {
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (g - r > 45 && g - b > 35) count++
            }
        }
        return count
    }

    private fun countBluePixelsInBand(bitmap: Bitmap, yTop: Int, yBottom: Int): Int {
        val startY = yTop.coerceIn(0, bitmap.height)
        val endY = yBottom.coerceIn(startY, bitmap.height)
        var count = 0
        for (y in startY until endY step 2) {
            for (x in 0 until bitmap.width step 2) {
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (b - r > 80 && b - g > 50) count++
            }
        }
        return count
    }

    private fun blueBarCentroidY(bitmap: Bitmap): Float {
        val startY = (bitmap.height * 0.70f).toInt()
        var sumY = 0L
        var count = 0L
        for (y in startY until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (b - r > 80 && b - g > 50) {
                    sumY += y
                    count++
                }
            }
        }
        check(count > 0L) { "Expected blue tab icon pixels in bottom bar" }
        return sumY.toFloat() / count.toFloat()
    }

    private fun pixelLuma(px: Int): Float {
        val r = ((px ushr 16) and 0xFF) / 255f
        val g = ((px ushr 8) and 0xFF) / 255f
        val b = (px and 0xFF) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun verticalLumaRange(bitmap: Bitmap, x: Int, y0: Int, y1: Int): Float {
        val start = y0.coerceIn(0, bitmap.height - 1)
        val end = y1.coerceIn(start, bitmap.height - 1)
        var minL = 1f
        var maxL = 0f
        for (y in start..end) {
            val l = pixelLuma(bitmap.getPixel(x, y))
            if (l < minL) minL = l
            if (l > maxL) maxL = l
        }
        return (maxL - minL).coerceAtLeast(0f)
    }

    private fun verticalMeanLuma(bitmap: Bitmap, x: Int, y0: Int, y1: Int): Float {
        val start = y0.coerceIn(0, bitmap.height - 1)
        val end = y1.coerceIn(start, bitmap.height - 1)
        var sum = 0f
        var n = 0
        for (y in start..end) {
            sum += pixelLuma(bitmap.getPixel(x, y))
            n++
        }
        return if (n > 0) sum / n else 0f
    }

    private fun maxColumnChannelDiff(a: Bitmap, b: Bitmap, x: Int, y0: Int, y1: Int): Int {
        val start = y0.coerceIn(0, minOf(a.height, b.height) - 1)
        val end = y1.coerceIn(start, minOf(a.height, b.height) - 1)
        var maxDiff = 0
        for (y in start..end) {
            val pa = a.getPixel(x, y)
            val pb = b.getPixel(x, y)
            val dr = abs(((pa ushr 16) and 0xFF) - ((pb ushr 16) and 0xFF))
            val dg = abs(((pa ushr 8) and 0xFF) - ((pb ushr 8) and 0xFF))
            val db = abs((pa and 0xFF) - (pb and 0xFF))
            maxDiff = maxOf(maxDiff, dr, dg, db)
        }
        return maxDiff
    }

    private class HardwareCaptureSession(private val w: Int, private val h: Int) : AutoCloseable {
        private val reader = ImageReader.newInstance(w.coerceAtLeast(1), h.coerceAtLeast(1), PixelFormat.RGBA_8888, 3)
        private val renderer = HardwareRenderer().apply {
            setSurface(reader.surface)
        }
        private val node = RenderNode("nav-glass-test").apply {
            setPosition(0, 0, w.coerceAtLeast(1), h.coerceAtLeast(1))
        }

        fun capture(view: View): Bitmap {
            val safeW = w.coerceAtLeast(1)
            val safeH = h.coerceAtLeast(1)
            val rc: RecordingCanvas = node.beginRecording(safeW, safeH)
            try {
                view.draw(rc)
            } finally {
                node.endRecording()
            }
            renderer.setContentRoot(node)
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            reader.acquireNextImage().use { image ->
                checkNotNull(image) { "HardwareRenderer produced no image" }
                val plane = image.planes[0]
                val rowPadding = plane.rowStride - plane.pixelStride * safeW
                val padded = Bitmap.createBitmap(safeW + rowPadding / plane.pixelStride, safeH, Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(plane.buffer)
                return if (padded.width == safeW) padded else Bitmap.createBitmap(padded, 0, 0, safeW, safeH)
            }
        }

        override fun close() {
            renderer.destroy()
            reader.close()
        }
    }
}
