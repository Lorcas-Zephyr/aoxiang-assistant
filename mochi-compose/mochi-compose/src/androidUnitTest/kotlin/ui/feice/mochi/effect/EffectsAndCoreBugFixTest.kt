// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.CounterWheel
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.effect.content.crossfadeBlurredAlpha
import ui.feice.mochi.effect.content.crossfadeSharpAlpha
import ui.feice.mochi.effect.content.rememberDigitGlyphs
import ui.feice.mochi.effect.glass.MochiGlassGroup
import ui.feice.mochi.effect.glass.MochiGlassGroupState
import ui.feice.mochi.effect.glass.MochiGlassItem
import ui.feice.mochi.effect.glass.mochiGlassItem
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.overscroll.cresto.OffsetOverscrollEffect
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.utils.smoothstep

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EffectsAndCoreBugFixTest {
    @get:Rule val rule = createComposeRule()

    private val eps = 1e-4f

    @Test
    fun smoothstepAndProximityFuseHandleDegenerateAndNegativeRangesWithoutNaN() {
        assertEquals(0f, smoothstep(0f, 10f, Float.NaN), eps)
        assertEquals(0f, smoothstep(Float.NaN, 10f, 5f), eps)
        assertEquals(0f, smoothstep(0f, Float.NaN, 5f), eps)

        // 退化区间 e0 == e1 == 0f：x <= 0f 返回 0f，x > 0f 返回 1f
        assertEquals(0f, smoothstep(0f, 0f, -2f), eps)
        assertEquals(0f, smoothstep(0f, 0f, 0f), eps)
        assertEquals(1f, smoothstep(0f, 0f, 0.5f), eps)

        // 反转区间 e1 < e0：x <= e0 返回 0f，x > e0 返回 1f
        assertEquals(0f, smoothstep(10f, 5f, 8f), eps)
        assertEquals(0f, smoothstep(10f, 5f, 10f), eps)
        assertEquals(1f, smoothstep(10f, 5f, 10.5f), eps)

        val rectA = Rect(0f, 0f, 40f, 40f)
        val rectTouch = Rect(20f, 0f, 60f, 40f)
        val rectFar = Rect(200f, 0f, 240f, 40f)
        assertEquals(0f, proximityFuse(rectA, rectTouch, 0f), eps)
        assertEquals(0f, proximityFuse(rectA, rectFar, 0f), eps)
        assertEquals(0f, proximityFuse(rectA, rectFar, -16f), eps)
        assertEquals(0f, proximityFuse(rectA, rectTouch, -16f), eps)
        assertEquals(0f, proximityFuse(rectA, rectTouch, Float.NaN), eps)
        assertEquals(1f, proximityFuse(rectA, rectTouch, 20f), eps)
        assertEquals(0.5f, proximityFuse(rectA, Rect(50f, 0f, 90f, 40f), 20f), eps)
        assertEquals(0f, proximityFuse(rectA, rectFar, 20f), eps)

        val scrollAtTop = ScrollState(0)
        val scrollMoved = ScrollState(12)
        var topProgress = Float.NaN
        var movedProgress = Float.NaN
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val p0 = MochiScrollEdgeDefaults.progress(scrollAtTop, extent = 0.dp)
                val p1 = MochiScrollEdgeDefaults.progress(scrollMoved, extent = 0.dp)
                topProgress = p0()
                movedProgress = p1()
            }
        }
        rule.runOnIdle {
            assertFalse(topProgress.isNaN())
            assertFalse(movedProgress.isNaN())
            assertEquals(0f, topProgress, eps)
            assertEquals(1f, movedProgress, eps)
        }
    }

    @Test
    fun mochiGlowRebuildsShaderBrushAcrossSameSizedControlsWithoutFreezingColorOrCenter() {
        lateinit var graphicsContext: GraphicsContext
        rule.setContent {
            graphicsContext = LocalGraphicsContext.current
        }
        rule.runOnIdle {
            runBlocking {
                val density = Density(1f)
                val size = IntSize(120, 60)
                val rect = Rect(0f, 0f, 120f, 60f)
                val outline = Outline.Rectangle(rect)
                val redGlow = MochiGlowState(MochiGlowSpec(color = Color(1f, 0f, 0f, 1f)), pointer = null)
                val blueGlow = MochiGlowState(MochiGlowSpec(color = Color(0f, 0f, 1f, 1f)), pointer = null)
                redGlow.snapTo(intensity = 1f, radius = 20f, center = Offset(20f, 30f))
                blueGlow.snapTo(intensity = 1f, radius = 20f, center = Offset(100f, 30f))

                val layerA = graphicsContext.createGraphicsLayer()
                val layerB = graphicsContext.createGraphicsLayer()
                try {
                    layerA.record(density, LayoutDirection.Ltr, size) {
                        drawRect(Color.Black)
                        drawGlow(redGlow, outline, redGlow.center)
                    }
                    layerB.record(density, LayoutDirection.Ltr, size) {
                        drawRect(Color.Black)
                        drawGlow(blueGlow, outline, blueGlow.center)
                    }
                    val bodyA = layerA.toImageBitmap().toPixelMap()
                    val bodyB = layerB.toImageBitmap().toPixelMap()

                    assertTrue("Expected red glow at (20, 30)", bodyA[20, 30].red > 0.15f)
                    assertTrue("Expected no blue at (20, 30)", bodyA[20, 30].blue < 0.02f)
                    // 同尺寸第二控件切换为蓝光且光心移至右侧 (100, 30)：不得复用旧红光 Shader 或冻结在 (20, 30)
                    assertTrue("Expected blue glow at (100, 30), got ${bodyB[100, 30]}", bodyB[100, 30].blue > 0.15f)
                    assertTrue("Expected no stale red at (100, 30), got ${bodyB[100, 30]}", bodyB[100, 30].red < 0.02f)
                    assertTrue("Expected no frozen glow at old center (20, 30), got ${bodyB[20, 30]}", bodyB[20, 30].red < 0.02f)
                } finally {
                    graphicsContext.releaseGraphicsLayer(layerB)
                    graphicsContext.releaseGraphicsLayer(layerA)
                }
            }
        }
    }

    @Test
    fun counterTextShrinkingNegativeAndGroupingCharsDoesNotDecapitateHighOrderExit() {
        var width5 = 0
        var width999 = 0
        var negWidth = 0
        var posWidth = 0
        var groupedWidth = 0
        var negText by mutableStateOf("-10")
        var posText by mutableStateOf("10")
        var groupedText by mutableStateOf("1,000")

        try {
            rule.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        Column {
                            MochiCounterText(text = "5", direction = 0, modifier = Modifier.onSizeChanged { width5 = it.width })
                            MochiCounterText(text = "999", direction = 0, modifier = Modifier.onSizeChanged { width999 = it.width })
                            MochiCounterText(text = negText, direction = -1, modifier = Modifier.onSizeChanged { negWidth = it.width })
                            MochiCounterText(text = posText, direction = -1, modifier = Modifier.onSizeChanged { posWidth = it.width })
                            MochiCounterText(
                                text = groupedText,
                                direction = -1,
                                modifier = Modifier.onSizeChanged { groupedWidth = it.width },
                            )
                        }
                    }
                }
            }
            rule.waitForIdle()
            assertTrue(width5 > 0)
            assertTrue(negWidth > posWidth)
            assertTrue(groupedWidth > width999)

            rule.mainClock.autoAdvance = false
            rule.runOnIdle {
                negText = "5"
                posText = "5"
                groupedText = "999"
            }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(48L)
            rule.waitForIdle()

            // "-10" -> "5"：负号走 MochiBlurCrossfade 平滑收窄（未在首帧瞬切为 0），且十位 '1' 仍在滚轮退场中
            assertTrue("Expected '10' -> '5' still retiring at 48ms ($posWidth vs $width5)", posWidth > width5)
            assertTrue(
                "Expected '-10' -> '5' wider than '10' -> '5' while '-' fades out ($negWidth vs $posWidth)",
                negWidth > posWidth,
            )
            // "1,000" -> "999"：千分位 ',' 不得在首帧触发回收腰斩最高位 '1' 的退场动画
            assertTrue(
                "Expected '1,000' -> '999' high-order slots still retiring at 48ms ($groupedWidth vs $width999)",
                groupedWidth > width999,
            )

            // 退场动画走完后按最高位连续回收完毕，宽度精确落回目标位数
            rule.mainClock.advanceTimeBy(1500L)
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
            assertEquals(width5, negWidth)
            assertEquals(width5, posWidth)
            assertEquals(width999, groupedWidth)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun themeRevealFlushesPendingOnCaptureCancelAndUnbindsViewOnHostDispose() {
        val customScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val revealState = MochiThemeRevealState(customScope)
        var showHost by mutableStateOf(true)

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    if (showHost) {
                        MochiThemeRevealHost(state = revealState, modifier = Modifier.size(160.dp, 120.dp)) {
                            Text("Theme content")
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        assertNotNull(revealState.view)

        var applied = 0
        rule.runOnIdle {
            revealState.frozen = ImageBitmap(16, 16)
            revealState.reveal(Offset(40f, 40f)) { applied++ }
            // 在截屏完成前取消协程作用域：finally / invokeOnCompletion 仍须兜底执行 pending 并清理 frozen
            customScope.cancel()
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(1, applied)
            assertNull(revealState.frozen)
            assertFalse(revealState.isRevealing)
            showHost = false
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertNull(revealState.view)
            assertFalse(revealState.isRevealing)
        }
    }

    @Test
    fun glassGroupInitialPlaceSyncsMetricsAndFallbackBranchRespectsAlpha() {
        var groupAlpha by mutableFloatStateOf(1f)
        lateinit var hostView: View
        lateinit var glassItem: MochiGlassItem
        var boxOrigin = Offset.Zero

        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                hostView = LocalView.current
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        val groupState = remember {
                            MochiGlassGroupState().also { s ->
                                val created = s.item()
                                s.place(created, Offset(60f, 30f), Size(80f, 40f))
                                glassItem = created
                            }
                        }
                        Box(
                            Modifier
                                .size(120.dp, 60.dp)
                                .background(Color.Black)
                                .onGloballyPositioned { boxOrigin = it.positionInRoot() },
                        ) {
                            MochiGlassGroup(
                                state = groupState,
                                modifier = Modifier.fillMaxSize(),
                                material = MochiGlass(),
                                backdrop = null,
                                alpha = { groupAlpha },
                            ) {
                                Box(
                                    Modifier
                                        .mochiGlassItem(groupState, glassItem)
                                        .background(Color.Red),
                                )
                            }
                        }
                    }
                }
            }
            rule.waitForIdle()

            // 首帧挂载即同步 rw / rh / opacity，不等 LaunchedEffect 推进也无首帧空白闪烁
            rule.runOnIdle {
                assertTrue("Expected rw > 0f on initial mount, got ${glassItem.rw}", glassItem.rw > 0f)
                assertTrue("Expected rh > 0f on initial mount, got ${glassItem.rh}", glassItem.rh > 0f)
                assertTrue("Expected opacity > 0f on initial mount, got ${glassItem.opacity}", glassItem.opacity > 0f)
                assertEquals(80f, glassItem.rw, eps)
                assertEquals(40f, glassItem.rh, eps)
                assertEquals(1f, glassItem.opacity, eps)

                val w = hostView.width.coerceAtLeast(120)
                val h = hostView.height.coerceAtLeast(60)
                val visibleBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                hostView.draw(Canvas(visibleBitmap))
                val sampleX = boxOrigin.x.roundToInt() + 60
                val sampleY = boxOrigin.y.roundToInt() + 30
                val visibleSample = visibleBitmap.asImageBitmap().toPixelMap()[sampleX, sampleY]
                assertTrue("Expected visible red item on first frame, got $visibleSample", visibleSample.red > 0.5f)
            }

            // 降级纯色分支切换 alpha = { 0f } 时整组背景与内容完全透明，露出底层纯黑背景
            rule.runOnIdle { groupAlpha = 0f }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            rule.runOnIdle {
                val w = hostView.width.coerceAtLeast(120)
                val h = hostView.height.coerceAtLeast(60)
                val hiddenBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                hostView.draw(Canvas(hiddenBitmap))
                val sampleX = boxOrigin.x.roundToInt() + 60
                val sampleY = boxOrigin.y.roundToInt() + 30
                val centerHidden = hiddenBitmap.asImageBitmap().toPixelMap()[sampleX, sampleY]
                assertEquals("Expected red channel masked by alpha=0", 0f, centerHidden.red, 0.02f)
                assertEquals("Expected green channel masked by alpha=0", 0f, centerHidden.green, 0.02f)
                assertEquals("Expected blue channel masked by alpha=0", 0f, centerHidden.blue, 0.02f)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun overscrollPreservesSubPixelContinuityClearsFlingLeakProtectsUnderdampedBounceAndRebindsAxis() = runBlocking {
        val effect = OffsetOverscrollEffect(
            animationSpec = { spring(dampingRatio = 0.55f, stiffness = 180f, visibilityThreshold = 0.01f) },
            maxFraction = { 0.65f },
        )
        effect.viewport = Size(400f, 800f)

        // 1) 亚像素浮点连续性：不按整像素截断，低于 0.05f 干净收敛归零
        effect.applyToScroll(Offset(0f, 0.02f), NestedScrollSource.UserInput) { Offset.Zero }
        assertEquals(Offset.Zero, effect.visibleOffset)

        effect.reset()
        effect.applyToScroll(Offset(0f, 1.37f), NestedScrollSource.UserInput) { Offset.Zero }
        val subPx = effect.visibleOffset.y
        assertTrue("Expected positive sub-pixel visibleOffset, got $subPx", subPx > 0.05f)
        assertTrue("Expected fractional sub-pixel offset without fastRoundToInt step, got $subPx", abs(subPx - subPx.roundToInt()) > 0.02f)

        // 2) applyToFling 结束时 finally 兜底清零 flingToScrollOffset，低残速未触发滚动时绝不泄漏到下一笔触摸首帧
        effect.reset()
        effect.applyToScroll(Offset(0f, 70f), NestedScrollSource.UserInput) { Offset.Zero }
        assertTrue(effect.visibleOffset.y > 20f)
        val clock1 = ManualOverscrollClock()
        val flingJob1 = launch(clock1, start = CoroutineStart.UNDISPATCHED) {
            effect.applyToFling(Velocity(0f, -150f)) { Velocity.Zero }
        }
        clock1.finish(flingJob1)
        assertEquals(Offset.Zero, effect.flingToScrollOffset)
        var nextTouchScroll = Offset.Zero
        effect.applyToScroll(Offset(0f, -3f), NestedScrollSource.UserInput) {
            nextTouchScroll = it
            it
        }
        assertEquals("Next touch must not jump due to leaked flingToScrollOffset", -3f, nextTouchScroll.y, 1e-4f)

        // 3) 普通拉出松手（initialVel == 0f）配合欠阻尼弹簧（dampingRatio < 1f）：不被过零判断腰斩，自然微幅回弹收敛
        effect.reset()
        effect.applyToScroll(Offset(0f, 120f), NestedScrollSource.UserInput) { Offset.Zero }
        var minY = Float.POSITIVE_INFINITY
        val clock2 = ManualOverscrollClock { minY = minOf(minY, effect.visibleOffset.y) }
        val flingJob2 = launch(clock2, start = CoroutineStart.UNDISPATCHED) {
            effect.applyToFling(Velocity.Zero) { Velocity.Zero }
        }
        clock2.finish(flingJob2)
        assertTrue("Underdamped release bounce should cross zero smoothly instead of being cut off, minY=$minY", minY < -0.5f)
        assertEquals(Offset.Zero, effect.visibleOffset)

        // 4) offset == Offset.Zero 时新滚动允许按当前非零 delta 重判 axis，不被首次微晃永久锁死在错误轴向
        effect.reset()
        effect.applyToScroll(Offset(0f, 2f), NestedScrollSource.UserInput) { it }
        assertEquals(Offset.Zero, effect.visibleOffset)
        effect.applyToScroll(Offset(-60f, 0f), NestedScrollSource.UserInput) { Offset.Zero }
        assertTrue(
            "Horizontal overscroll should rebind axis when offset was Zero, got ${effect.visibleOffset}",
            effect.visibleOffset.x < -10f,
        )
        assertEquals(0f, effect.visibleOffset.y, 0f)
    }

    @Test
    fun glassGroupPopReversalClearsNegativeVelocityAndShrinksSmoothlyToSubPixel() {
        val state = MochiGlassGroupState()
        val item = state.item()
        state.place(item, Offset(100f, 100f), Size(60f, 60f), snap = true)
        assertEquals(60f, item.rw, eps)

        // pop(false) 收缩中途立刻反向 pop(true)：残余负速度被清零，下一帧起绝不继续往小猛拽
        state.pop(item, show = false)
        repeat(6) { state.step(0.016f) }
        assertTrue("Expected item shrinking mid-pop, rw=${item.rw}, v=${item.pw.v}", item.rw < 55f && item.pw.v < -20f)
        val midRw = item.rw

        state.pop(item, show = true)
        assertEquals(0f, item.pw.v, eps)
        assertEquals(0f, item.ph.v, eps)
        state.step(0.016f)
        assertTrue("Expected monotonic growth after pop(true) reversal ($midRw -> ${item.rw})", item.rw >= midRw)

        // 跑完恢复至满尺寸后测试完整 pop(false)：不再在 0.36 * w (21.6px) 处硬切闪灭，连续缩至 <= 1.5px 后才置 visible = false
        repeat(80) { state.step(0.016f) }
        assertEquals(60f, item.rw, 0.2f)

        state.pop(item, show = false)
        var lastVisibleRw = item.rw
        var steps = 0
        while (item.visible && steps < 120) {
            lastVisibleRw = item.rw
            state.step(0.008f)
            steps++
        }
        assertFalse("Expected item to finish hiding", item.visible)
        assertFalse("Expected leaving flag cleared after hide", item.leaving)
        assertTrue("Expected continuous shrink well below old 21.6px cutoff, lastVisibleRw=$lastVisibleRw", lastVisibleRw < 4f)

        // 完全隐藏后再次 pop(true)：从 55% 零初速干净弹起
        state.pop(item, show = true)
        assertTrue(item.visible)
        assertEquals(0f, item.pw.v, eps)
        val startRw = item.rw
        state.step(0.016f)
        assertTrue("Expected immediate upward growth from 55%, $startRw -> ${item.rw}", item.rw > startRw)
    }

    @Test
    fun digitWheelRetireWaitsUntilDigitSinksOutOfVisibleBandOnInterruptedShrink() {
        var showDigit by mutableStateOf(true)
        var wheelWidth = -1
        var retireCalls = 0

        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        val glyphs = rememberDigitGlyphs(MochiTheme.textStyles.bodyLarge)
                        Box(Modifier.onSizeChanged { wheelWidth = it.width }) {
                            CounterWheel(
                                digit = if (showDigit) 1 else null,
                                direction = -1,
                                born = false,
                                glyphs = glyphs,
                                color = Color.Red,
                                onRetire = { retireCalls++ },
                            )
                        }
                    }
                }
            }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()

            // 连按打断：先退场 5 帧（presence 大幅收窄、shift 刚开始下沉），立刻恢复数字 3 帧赋予向上动量，再立刻退场
            rule.runOnIdle { showDigit = false }
            repeat(5) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            rule.runOnIdle { showDigit = true }
            repeat(3) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertEquals(0, retireCalls)

            rule.runOnIdle { showDigit = false }

            // presence 先归零（wheelWidth == 0），此时 shift 仍在行内可见区反向减速下沉，onRetire 绝不能提前触发闪灭；
            // 宽度过渡是 380ms 临界阻尼，窗口要覆盖到它收住
            var sawZeroSlotBeforeRetire = false
            for (step in 0 until 40) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
                if (wheelWidth == 0 && retireCalls == 0) {
                    sawZeroSlotBeforeRetire = true
                    break
                }
            }
            assertTrue(
                "Expected presence width to hit 0 while CounterWheel waits for shift fade-out before retiring",
                sawZeroSlotBeforeRetire,
            )
            assertEquals("onRetire must wait until digit sinks past visible band", 0, retireCalls)

            // 继续推进直至 shift 越过淡出终点，onRetire 正常触发一次完成槽位回收
            repeat(60) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertEquals(1, retireCalls)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun themeRevealCrossfadeMaintainsExactComplementOcclusionAcrossAllProgress() {
        for (step in 0..100) {
            val p = step / 100f
            val a2 = crossfadeSharpAlpha(p)
            val a1 = crossfadeBlurredAlpha(p)
            val totalOcclusion = a2 + a1 * (1f - a2)
            assertEquals("Expected exact (1 - p) total SrcOver occlusion at p=$p", 1f - p, totalOcclusion, 1e-4f)
        }

        val revealState = MochiThemeRevealState(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
        lateinit var hostView: View
        var origin = Offset.Zero

        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                hostView = LocalView.current
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        MochiThemeRevealHost(
                            state = revealState,
                            modifier = Modifier
                                .fillMaxSize()
                                .onGloballyPositioned { origin = it.positionInRoot() },
                        ) {
                            Box(Modifier.fillMaxSize().background(Color.Black))
                        }
                    }
                }
            }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()

            val bw = revealState.bounds.width.roundToInt().coerceAtLeast(64)
            val bh = revealState.bounds.height.roundToInt().coerceAtLeast(64)
            val whiteBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.White.toArgb())
            }.asImageBitmap()

            // p = 0.175f（原公式出现 17% 漏底凹陷的最坏点）：合成亮度必须严格贴合 1 - 0.175 = 0.825，不再跌至 ~0.655
            rule.runOnIdle {
                revealState.frozen = whiteBmp
                revealState.crossfading = true
            }
            runBlocking { revealState.progress.snapTo(0.175f) }
            repeat(2) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
            }
            assertNotNull("frozen screenshot must remain active without abortOnResize", revealState.frozen)

            rule.runOnIdle {
                val safeW = hostView.width.coerceAtLeast(bw)
                val safeH = hostView.height.coerceAtLeast(bh)
                android.media.ImageReader.newInstance(safeW, safeH, android.graphics.PixelFormat.RGBA_8888, 2).use { reader ->
                    val renderer = android.graphics.HardwareRenderer().apply { setSurface(reader.surface) }
                    try {
                        val node = android.graphics.RenderNode("reveal-test").apply { setPosition(0, 0, safeW, safeH) }
                        val rc = node.beginRecording(safeW, safeH)
                        try {
                            hostView.draw(rc)
                        } finally {
                            node.endRecording()
                        }
                        renderer.setContentRoot(node)
                        renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                        reader.acquireNextImage().use { image ->
                            checkNotNull(image)
                            val plane = image.planes[0]
                            val rowPadding = plane.rowStride - plane.pixelStride * safeW
                            val padded = Bitmap.createBitmap(safeW + rowPadding / plane.pixelStride, safeH, Bitmap.Config.ARGB_8888)
                            padded.copyPixelsFromBuffer(plane.buffer)
                            val cx = (origin.x.roundToInt() + bw / 2).coerceIn(0, safeW - 1)
                            val cy = (origin.y.roundToInt() + bh / 2).coerceIn(0, safeH - 1)
                            val sample = padded.asImageBitmap().toPixelMap()[cx, cy]
                            assertTrue(
                                "Expected ~0.825 luminance without 17% dip at p=0.175, got ${sample.red}",
                                sample.red in 0.78f..0.87f,
                            )
                        }
                    } finally {
                        renderer.destroy()
                    }
                }
            }
        } finally {
            revealState.abortOnResize()
            rule.mainClock.autoAdvance = true
        }
    }

    private class ManualOverscrollClock(private val onTick: () -> Unit = {}) : MonotonicFrameClock {
        private var time = 0L
        private val waiters = mutableListOf<CancellableContinuation<Long>>()

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(suspendCancellableCoroutine { waiters += it })

        fun frame() {
            time += 8_333_333L // 120Hz frame step
            val pending = waiters.toList()
            waiters.clear()
            pending.forEach { if (it.isActive) it.resume(time) }
            onTick()
        }

        suspend fun finish(job: Job) {
            repeat(600) {
                if (job.isCompleted) return
                frame()
                yield()
            }
            job.cancelAndJoin()
            error("Overscroll animation did not finish within 600 simulated 120Hz frames")
        }
    }
}
