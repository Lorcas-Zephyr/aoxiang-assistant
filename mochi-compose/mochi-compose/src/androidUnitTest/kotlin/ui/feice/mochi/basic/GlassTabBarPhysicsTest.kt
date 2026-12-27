// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.unit.dp
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassTabBarPhysicsTest {
    @Test
    fun pressRapidlyExpandsLensAndReleaseSettlesToZero() = runBlocking {
        val clock = TestFrameClock()
        val scope = CoroutineScope(SupervisorJob() + coroutineContext[ContinuationInterceptor]!! + clock)
        try {
            val state = GlassTabState(scope, initial = 1f).apply {
                last = 3f
                unitDp = 88f
            }

            state.press(index = 1f, x = 140f)
            assertEquals("单槽帧循环最多只应注册 1 个帧回调", 1, clock.activeWaiters)

            // 推进 120ms：按压进度与外扩进度应已迅速爬升至饱满区间（告别旧版 600ms 弹簧的迟缓）
            clock.advanceMillis(120L)
            assertTrue("120ms 时 pressProgress 应迅速爬升 (> 0.80), 实际=${state.pressProgress}", state.pressProgress > 0.80f)
            assertTrue("120ms 时 growProgress 应迅速鼓起 (> 0.78), 实际=${state.growProgress}", state.growProgress > 0.78f)

            // 推进到 200ms：完全饱满张开（grow 0.74 阻尼允许轻微液态回弹过冲 > 1.0）
            clock.advanceMillis(80L)
            assertTrue("200ms 时 pressProgress 应接近 1.0, 实际=${state.pressProgress}", state.pressProgress > 0.96f)
            assertTrue("200ms 时 growProgress 应饱满到位 (>= 0.98), 实际=${state.growProgress}", state.growProgress >= 0.98f)

            // 松手后推进收敛：各项进度精确归零，且后台帧循环自动休眠退出
            state.release(index = 1f)
            clock.advanceMillis(1100L)
            assertEquals(0f, state.pressProgress, 0f)
            assertEquals(0f, state.growProgress, 0f)
            assertEquals(0f, state.barProgress, 0f)
            assertEquals(0f, state.panValue, 0f)
            assertEquals(0f, state.glowProgress, 0f)
            assertEquals(1f, state.value, 0f)
            assertEquals("收敛静止后不应残留挂起的帧回调", 0, clock.activeWaiters)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun edgePressAndDragAppliesBoundedRubberBandAndReleasesToExactEndpoint() = runBlocking {
        val clock = TestFrameClock()
        val scope = CoroutineScope(SupervisorJob() + coroutineContext[ContinuationInterceptor]!! + clock)
        try {
            val last = 3f
            val state = GlassTabState(scope, initial = 0f).apply {
                this.last = last
                unitDp = 88f
            }

            // 首项左外侧按压拖动（index = -0.4f）：产生平滑负向越界，不硬卡在 0f，且严格有界
            state.press(index = 0f, x = 44f)
            clock.advanceMillis(24L)
            state.drag(index = -0.4f, dx = -36f, x = 8f)
            clock.advanceMillis(180L)
            assertTrue("左外侧拖动应产生负向橡皮筋越界 (< -0.08f), 实际=${state.value}", state.value < -0.08f)
            assertTrue(
                "左外侧越界必须受 MaxEdgeOverdrag 约束, 实际=${state.value}",
                state.value >= -MaxEdgeOverdrag - 0.05f,
            )

            // 继续大幅拖出左外侧（index = -2.5f）：依然严格收敛在橡皮筋软上限内
            state.drag(index = -2.5f, dx = -220f, x = -176f)
            clock.advanceMillis(180L)
            assertTrue("大幅左拉越界应接近软上限, 实际=${state.value}", state.value < -0.18f)
            assertTrue(
                "大幅左拉越界仍不得突破下界, 实际=${state.value}",
                state.value >= -MaxEdgeOverdrag - 0.05f,
            )

            // 松手后精确回到首项 0f
            state.release(index = -0.4f)
            clock.advanceMillis(850L)
            assertEquals(0f, state.value, 0f)
            assertEquals(0f, state.target, 0f)

            // 切换到末项后测试右外侧按压拖动（index = last + 0.4f）
            state.slideTo(last)
            clock.advanceMillis(850L)
            assertEquals(last, state.value, 0f)

            state.press(index = last, x = 300f)
            clock.advanceMillis(24L)
            state.drag(index = last + 0.4f, dx = 36f, x = 336f)
            clock.advanceMillis(180L)
            assertTrue("右外侧拖动应产生正向橡皮筋越界 (> last + 0.08f), 实际=${state.value}", state.value > last + 0.08f)
            assertTrue(
                "右外侧越界必须受 MaxEdgeOverdrag 约束, 实际=${state.value}",
                state.value <= last + MaxEdgeOverdrag + 0.05f,
            )

            // 松手后精确回到末项 last
            state.release(index = last + 0.4f)
            clock.advanceMillis(850L)
            assertEquals(last, state.value, 0f)
            assertEquals(last, state.target, 0f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun rapidHighFrequencyDragTracksMonotonicallyWithoutDroppingVelocity() = runBlocking {
        val clock = TestFrameClock()
        val scope = CoroutineScope(SupervisorJob() + coroutineContext[ContinuationInterceptor]!! + clock)
        try {
            val state = GlassTabState(scope, initial = 0f).apply {
                last = 3f
                unitDp = 90f
            }

            state.press(index = 0f, x = 45f)
            clock.stepMillis(0L)

            // 模拟 240Hz 触摸采样在 120Hz 帧率下连续拖动：每帧动画前连续喂入 2 次 drag 更新
            // （旧版每次 drag 重启 Animatable 会在 Choreographer 输入→动画周期中被反复重置卡死在 0f）
            var previousValue = state.value
            val totalFrames = 24
            for (frame in 1..totalFrames) {
                val subA = (frame * 2 - 1) / (totalFrames * 2f) * 2.4f
                val subB = (frame * 2) / (totalFrames * 2f) * 2.4f
                state.drag(index = subA, dx = subA * 90f, x = 45f + subA * 90f)
                state.drag(index = subB, dx = subB * 90f, x = 45f + subB * 90f)
                assertEquals("高频连续 drag 不得并发派生多个帧协程", 1, clock.activeWaiters)

                clock.stepMillis(8L)
                assertTrue(
                    "第 $frame 帧位置应单调递增跟手: prev=$previousValue, cur=${state.value}",
                    state.value >= previousValue,
                )
                assertTrue("连续正向拖动期间速度必须保持正向连续: vel=${state.velocity}", state.velocity > 0f)
                previousValue = state.value
            }

            // 24 × 8ms = 192ms 紧致跟手后，玻璃泡应已紧贴手指末端位置，而非滞留在起点附近
            assertTrue("192ms 连续拖动至 2.4 后位置应紧跟手指 (> 1.85), 实际=${state.value}", state.value > 1.85f)
            assertTrue("运动速度应驱动液态拉伸 stretch > 0, 实际=${state.stretch}", state.stretch > 0f)

            state.release(index = 2.4f)
            clock.advanceMillis(900L)
            assertEquals(2f, state.value, 0f)
            assertEquals(0f, state.stretch, 0f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun metricsAndDampingHelpersPreserveConcentricityOutsetMarginAndReduceMotion() = runBlocking {
        // 严格同心胶囊外扩契约：横纵外扩均为 13dp，顶、底与首末外侧悬出底栏的间距完全一致（13dp − 4dp = 9dp）
        assertEquals(13.dp, LensGrowX)
        assertEquals(13.dp, LensGrowY)
        assertEquals(13.dp, LensGrow)
        assertEquals(LensGrowX - BarInset, LensGrowY - BarInset)

        // 1:1 对齐 Kyant LiquidBottomTabs 的凸透镜参数，且最小向内采样深度 u_min < 外悬量（留足 > 2dp 同心背景环余量）
        assertEquals(10.dp, LensRefractionHeight)
        assertEquals(14.dp, LensRefractionAmount)
        assertEquals(8.dp, LensInnerShadow)
        val rh = LensRefractionHeight.value.toDouble()
        val ra = LensRefractionAmount.value.toDouble()
        val uMinDp = rh + ra - hypot(rh, ra)
        val overhangDp = (LensGrow - BarInset).value.toDouble()
        assertEquals(6.80, uMinDp, 0.01)
        assertEquals(9.0, overhangDp, 1e-4)
        assertTrue(
            "凸透镜最小采样深度 ($uMinDp dp) 必须小于外悬量 ($overhangDp dp) 且留有 >2dp 余量以同心露出页面背景",
            overhangDp - uMinDp > 2.0,
        )

        // 极端快速滑选（u = ±10f）下横纵拉伸缩放严格为正且受限于 [0.80f, 1.20f]
        assertEquals(1f, lensStretchScaleX(0f), 0f)
        assertEquals(1f, lensStretchScaleY(0f), 0f)
        assertEquals(1f + LensStretchX * 0.5f, lensStretchScaleX(0.5f), 1e-6f)
        assertEquals(1f - LensStretchY * 0.5f, lensStretchScaleY(0.5f), 1e-6f)
        for (u in listOf(-10f, -3.5f, -2f, 2f, 3.5f, 10f)) {
            val sx = lensStretchScaleX(u)
            val sy = lensStretchScaleY(u)
            assertTrue("u=$u 时 lensStretchScaleX ($sx) 必须为正且在 [0.80, 1.20] 内", sx > 0f && sx in 0.80f..1.20f)
            assertTrue("u=$u 时 lensStretchScaleY ($sy) 必须为正且在 [0.80, 1.20] 内", sy > 0f && sy in 0.80f..1.20f)
        }
        assertEquals(1.20f, lensStretchScaleX(10f), 1e-6f)
        assertEquals(0.80f, lensStretchScaleY(10f), 1e-6f)
        assertEquals(0.80f, lensStretchScaleX(-10f), 1e-6f)
        assertEquals(1.20f, lensStretchScaleY(-10f), 1e-6f)

        // 最坏边缘越界 + 横向外扩仍留有充足离屏采样余量，不被裁切
        val worstProtrusionDp = (LensGrowX - BarInset).value + MaxEdgeOverdrag * 92f
        assertTrue("SampleMargin (${SampleMargin.value}dp) 必须包住边缘越界探出量 ($worstProtrusionDp dp)", SampleMargin.value > worstProtrusionDp)
        assertTrue(IconPressScale >= 0.20f)

        // 底栏阻尼牵引奇对称、单调且有界
        val shiftSmall = barDragShiftPx(panPx = 40f, spanPx = 140f, maxShiftPx = 5f)
        val shiftLarge = barDragShiftPx(panPx = 400f, spanPx = 140f, maxShiftPx = 5f)
        assertTrue(shiftSmall > 0f && shiftLarge > shiftSmall && shiftLarge < 5f)
        assertEquals(-shiftSmall, barDragShiftPx(panPx = -40f, spanPx = 140f, maxShiftPx = 5f), 1e-6f)

        // reduceMotion 开启时同步到位、不挂起动画协程
        val clock = TestFrameClock()
        val scope = CoroutineScope(Job() + coroutineContext[ContinuationInterceptor]!! + clock)
        try {
            val state = GlassTabState(scope, initial = 0f).apply {
                last = 2f
                reduceMotion = true
            }
            state.press(index = 0f, x = 20f)
            assertEquals(1f, state.pressProgress, 0f)
            assertEquals(1f, state.growProgress, 0f)
            assertEquals(0f, state.value, 0f)
            assertEquals(0, clock.activeWaiters)

            state.drag(index = -0.5f, dx = -30f, x = -10f)
            assertTrue(state.value < 0f && state.value >= -MaxEdgeOverdrag)
            assertEquals(0, clock.activeWaiters)

            state.release(index = -0.5f)
            assertEquals(0f, state.pressProgress, 0f)
            assertEquals(0f, state.growProgress, 0f)
            assertEquals(0f, state.value, 0f)
            assertEquals(0, clock.activeWaiters)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initialPressSnapsOffCenterTouchToDiscreteTabCenter() {
        // 模拟横排标签首项（宽 100px，左内边距 4px）及后续等宽项（宽 70px）：点在首项左侧图标（x=19px -> raw=-0.35f）仍严格居中于 0
        fun inlineIndexAt(x: Float): Float {
            val widths = floatArrayOf(100f, 70f, 70f, 70f)
            var left = 4f
            for (i in widths.indices) {
                val w = widths[i]
                if (x < left + w || i == widths.lastIndex) return i + (x - left) / w - 0.5f
                left += w
            }
            return 3f
        }

        val tracker = TabDragTracker(dragSlopPx = 12f, handoffSpanPx = 48f)

        // 点在首项左侧图标处（raw = -0.35f）与右侧文字处（raw = +0.35f），初始按下皆严格居中于 0f
        assertEquals(0, tracker.onDown(x = 19f, count = 4, indexAt = ::inlineIndexAt))
        assertEquals(0f, tracker.currentIndex, 0f)
        assertFalse(tracker.dragging)

        // 阈值内手指微颤（±11px <= 12px）绝不触发偏心移动，保持首项左、上、下同心等距
        assertFalse(tracker.onMove(x = 9f, indexAt = ::inlineIndexAt))
        assertFalse(tracker.onMove(x = 30f, indexAt = ::inlineIndexAt))
        assertFalse(tracker.dragging)
        assertEquals(0f, tracker.currentIndex, 0f)
        assertEquals(0f, tracker.effectiveDragDx(30f), 0f)

        assertEquals(0, tracker.onDown(x = 89f, count = 4, indexAt = ::inlineIndexAt))
        assertEquals(0f, tracker.currentIndex, 0f)

        // 首尾 4dp 外侧镶边以及中间任意格偏心点击均吸附至对应离散格 0..count-1
        assertEquals(0, snapPressTabIndex(-0.55f, count = 4))
        assertEquals(2, snapPressTabIndex(1.62f, count = 4))
        assertEquals(3, snapPressTabIndex(3.55f, count = 4))
    }

    @Test
    fun dragHandoffAfterSlopIsContinuousMonotonicAndReachesRubberBand() {
        // 4 个等宽 80px 标签，左内边距 4px：x=16px 对应首项偏左 raw = -0.35f
        fun indexAt(x: Float): Float = (x - 4f) / 80f - 0.5f

        val slopPx = 12f
        val handoffPx = 48f

        // 场景 A：点在首项偏左（raw=-0.35f）后继续向左拉出底栏边缘 -> 越过阈值瞬间零位置跳变，随后平滑进入有界负向橡皮筋
        val leftTracker = TabDragTracker(dragSlopPx = slopPx, handoffSpanPx = handoffPx)
        assertEquals(0, leftTracker.onDown(x = 16f, count = 4, indexAt = ::indexAt))
        assertTrue(leftTracker.onMove(x = 3f, indexAt = ::indexAt))
        assertTrue(
            "刚越过阈值 1px 时不得从 0f 突跳到 -0.35f: actual=${leftTracker.currentIndex}",
            leftTracker.currentIndex > -0.05f && leftTracker.currentIndex < 0f,
        )
        var prevLeft = leftTracker.currentIndex
        var curX = 3f
        while (curX > -60f) {
            curX -= 6f
            assertTrue(leftTracker.onMove(x = curX, indexAt = ::indexAt))
            assertTrue("向左拖动应严格单调递减: prev=$prevLeft, cur=${leftTracker.currentIndex}", leftTracker.currentIndex < prevLeft)
            prevLeft = leftTracker.currentIndex
        }
        assertEquals("超过追赶跨度后应精确锁定手指原始坐标", indexAt(curX), leftTracker.currentIndex, 1e-4f)
        val dampedLeft = dampEdgeIndex(leftTracker.currentIndex, last = 3f)
        assertTrue(dampedLeft < -0.15f && dampedLeft >= -MaxEdgeOverdrag)

        // 场景 B：点在首项偏左（raw=-0.35f）后向右拖往后续标签 -> 全程单调正向递增（绝不因 raw<0 而逆向往左退），追平后 1:1 跟手
        val rightTracker = TabDragTracker(dragSlopPx = slopPx, handoffSpanPx = handoffPx)
        assertEquals(0, rightTracker.onDown(x = 16f, count = 4, indexAt = ::indexAt))
        var prevRight = rightTracker.currentIndex
        var rx = 29f
        var lastRx = rx
        while (rx <= 220f) {
            assertTrue(rightTracker.onMove(x = rx, indexAt = ::indexAt))
            if (rx == 29f) {
                assertTrue("刚越过阈值向右拖时不得产生跳变: actual=${rightTracker.currentIndex}", abs(rightTracker.currentIndex) < 0.02f)
            }
            assertTrue("向右拖动期间绝不可逆向后退: prev=$prevRight, cur=${rightTracker.currentIndex}", rightTracker.currentIndex >= prevRight)
            prevRight = rightTracker.currentIndex
            lastRx = rx
            rx += 8f
        }
        assertEquals("跨格向右拖动后应与手指精确重合", indexAt(lastRx), rightTracker.currentIndex, 1e-4f)

        // 已追平锁定后，反向往回拖过初始按下点（x=16px）仍保持 1:1 连续跟手，不重新吸附跳变
        assertTrue(rightTracker.onMove(x = 16f, indexAt = ::indexAt))
        assertEquals(indexAt(16f), rightTracker.currentIndex, 1e-4f)
        assertTrue(rightTracker.onMove(x = 300f, indexAt = ::indexAt))
        val dampedRight = dampEdgeIndex(rightTracker.currentIndex, last = 3f)
        assertTrue(dampedRight > 3f && dampedRight <= 3f + MaxEdgeOverdrag)
    }

    @Test
    fun settledNeverFlipsPrematurelyDuringUnderdampedOvershootPressBounceOrWarmup() = runBlocking {
        val clock = TestFrameClock()
        val scope = CoroutineScope(SupervisorJob() + coroutineContext[ContinuationInterceptor]!! + clock)
        try {
            val state = GlassTabState(scope, initial = 0f).apply {
                last = 3f
                unitDp = 88f
            }
            assertTrue("初始完全静止态应满足 settled", isGlassTabSettled(state, targetIndex = 0))

            // 1. 欠阻尼滑行 + 手势交接高速过冲（velocity = 14f）：越过 target=2 的瞬间速度与拉伸非零，绝不可单帧误翻回 true 再跌回 false
            state.slideTo(2f, velocity = 14f)
            assertFalse(isGlassTabSettled(state, targetIndex = 2))
            var maxPos = state.value
            var prevSettled = false
            var falseToTrueCount = 0
            var trueToFalseCount = 0
            repeat(250) {
                clock.stepMillis(4L)
                if (state.value > maxPos) maxPos = state.value
                val curSettled = isGlassTabSettled(state, targetIndex = 2)
                if (!prevSettled && curSettled) falseToTrueCount++
                if (prevSettled && !curSettled) trueToFalseCount++
                prevSettled = curSettled
            }
            assertTrue("高速交接滑行应产生真实欠阻尼过冲 (> 2.01f), 实际峰值=$maxPos", maxPos > 2.01f)
            assertEquals("过冲收敛全程 settled 只能从 false 翻为 true 唯一 1 次", 1, falseToTrueCount)
            assertEquals("过冲期间 settled 绝不可发生 true -> false 反复闪烁", 0, trueToFalseCount)
            assertTrue(prevSettled)

            // 2. 按住拖动松手回弹（barProgress 0.44s/0.63 与 stretch 0.60s/0.21 欠阻尼振荡）：未彻底停稳前不提前切 settled
            state.press(index = 2f, x = 220f)
            clock.advanceMillis(64L, frameMillis = 8L)
            state.drag(index = 1.15f, dx = -75f, x = 145f)
            clock.advanceMillis(48L, frameMillis = 8L)
            state.release(index = 1.15f)
            prevSettled = isGlassTabSettled(state, targetIndex = 1)
            assertFalse(prevSettled)
            falseToTrueCount = 0
            trueToFalseCount = 0
            repeat(280) {
                clock.stepMillis(4L)
                val curSettled = isGlassTabSettled(state, targetIndex = 1)
                if (!prevSettled && curSettled) falseToTrueCount++
                if (prevSettled && !curSettled) trueToFalseCount++
                prevSettled = curSettled
            }
            assertEquals("松手回弹全程 settled 只能最终收敛翻转 1 次", 1, falseToTrueCount)
            assertEquals("底栏缩放与拉伸振荡未停稳前不得发生 true -> false 回跳", 0, trueToFalseCount)
            assertTrue(prevSettled)

            // 3. TabBarLink 页面预热与左右拖页跟随一致性：预热期保持指向 started 旧项，拖页期间强制非 settled
            val link = TabBarLink(initial = 1)
            link.pending = 3
            assertEquals(1, link.shown(4))
            assertTrue("页面预热尚未起步时应按 link.shown 稳定停留在原项", isGlassTabSettled(state, targetIndex = link.shown(4)))
            assertFalse("左右滑页跟手期间 swiping=true 不可进入 settled 快路径", isGlassTabSettled(state, targetIndex = 1, swiping = true))
            link.started = 3
            link.pending = -1
            assertFalse("页面真正起步切换目标后立即退出 settled", isGlassTabSettled(state, targetIndex = link.shown(4)))
        } finally {
            scope.cancel()
        }
    }

    private class TestFrameClock : MonotonicFrameClock {
        private var nowNanos = 0L
        private val waiters = ArrayList<CancellableContinuation<Long>>()

        val activeWaiters: Int
            get() = waiters.count { it.isActive }

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(suspendCancellableCoroutine { waiters.add(it) })

        suspend fun stepMillis(deltaMillis: Long) {
            nowNanos += deltaMillis * 1_000_000L
            val snapshot = waiters.toList()
            waiters.clear()
            for (continuation in snapshot) {
                if (continuation.isActive) continuation.resume(nowNanos)
            }
            yield()
        }

        suspend fun advanceMillis(totalMillis: Long, frameMillis: Long = 8L) {
            var elapsed = 0L
            while (elapsed < totalMillis) {
                val step = minOf(frameMillis, totalMillis - elapsed)
                stepMillis(step)
                elapsed += step
            }
        }
    }
}
