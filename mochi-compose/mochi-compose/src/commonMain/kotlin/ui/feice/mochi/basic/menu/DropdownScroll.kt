// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.overscroll.FlingStopVelocity
import ui.feice.mochi.effect.overscroll.MochiFlingBehavior
import ui.feice.mochi.effect.overscroll.MochiOverscrollSpec
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.cresto.OffsetOverscrollEffect
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.utils.SystemClock

private const val ScrollbarHoldMs = 700L
private val MenuWheelStep = 64.dp

/** 根菜单与子菜单共用滚轮处理，仅消费菜单内实际可滚动的纵向增量。 */
internal fun Modifier.menuWheelScroll(enabled: Boolean, controller: MochiController, scroller: DropdownScroller): Modifier = if (!enabled) {
    this
} else {
    pointerInput(controller, scroller) {
        val stepPx = MenuWheelStep.toPx()
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                if (event.type != PointerEventType.Scroll) continue
                if (controller.maxScroll <= 0f || event.changes.any { it.isConsumed }) continue
                var deltaY = 0f
                for (i in event.changes.indices) {
                    deltaY += event.changes[i].scrollDelta.y
                }
                if (deltaY == 0f || !deltaY.isFinite()) continue
                if (scroller.isMoving || scroller.isOverscrolled) {
                    scroller.stop(hold = false)
                }
                val before = controller.scroll
                scroller.scrollByClamped(deltaY * stepPx)
                if (controller.scroll != before) {
                    controller.pointer?.let(controller::track)
                    for (i in event.changes.indices) {
                        event.changes[i].consume()
                    }
                }
            }
        }
    }
}

/** 根菜单与子菜单共用一个策略。连续滚动只更新截止时间，不逐帧重启协程或重复排队淡出。 */
@Composable
internal fun rememberMenuScrollbarAlpha(controller: MochiController, now: () -> Long = SystemClock::uptimeMillis): State<Float> {
    val alpha = remember(controller) { Animatable(0f) }
    LaunchedEffect(controller, now) {
        var deadline = 0L
        var timer: Job? = null
        snapshotFlow { if (controller.maxScroll > 0f) controller.scroll else null }.collect { scroll ->
            if (scroll == null) {
                timer?.cancel()
                timer = null
                alpha.snapTo(0f)
                return@collect
            }
            deadline = now() + ScrollbarHoldMs
            if (timer != null) return@collect
            // 即使淡出刚刚启动、透明度仍为 1，也要通过 snapTo 中断旧动画。
            alpha.snapTo(1f)
            timer = launch {
                var remaining = ScrollbarHoldMs
                while (remaining > 0L) {
                    val scheduled = deadline
                    delay(remaining)
                    if (scheduled == deadline) break
                    remaining = deadline - now()
                }
                timer = null
                alpha.animateTo(0f, MochiMotionTokens.FadeOut)
            }
        }
    }
    return alpha.asState()
}

/** 自绘菜单把可滚动范围与视觉位移分开，越界物理与普通列表共同使用 Cresto 的实现。 */
internal class DropdownScroller(private val controller: MochiController, private val scope: CoroutineScope, density: Density) {
    private var position = 0f
    private var job: Job? = null
    private var owner = 0
    private var speed = 0f
    private val spec = MochiOverscrollSpec()
    private val stopVelocity = with(density) { FlingStopVelocity.toPx() }

    // 允许低速尾段被点选接管，与惯性自然结束的阈值分开。
    private val tapStopVelocity = with(density) { 60.dp.toPx() }
    private val settleDistance = with(density) { 0.5.dp.toPx() }

    /**
     * 按下时还没放完的回弹（显示位移，px）。它自己继续收回，不占用手指的位移，
     * 所以回弹途中再次滑动时列表立刻跟手，不用先把越界拖回来。
     */
    private var rebound = 0f
    private var reboundJob: Job? = null

    private val effect = OffsetOverscrollEffect(
        animationSpec = { spring(spec.dampingRatio, spec.stiffness, 0.5f) },
        maxFraction = { spec.rubberBand },
        animationScope = { scope },
        onOffsetChanged = { controller.scroll = position - it.y - rebound },
    )

    /** 自绘菜单没有 Compose 滚动节点，由实际面板测量提供视口。 */
    var viewport: Float
        get() = effect.viewport.height
        set(value) {
            effect.viewport = Size(1f, value.coerceAtLeast(1f))
        }

    val isMoving: Boolean get() = job?.isActive == true

    val isOverscrolled: Boolean get() = effect.visibleOffset != Offset.Zero || rebound != 0f

    /** 用户拖动、甩动或滚轮滚动过（[snapTo] 这种程序定位不算），滚动条据此决定是否亮起 */
    var userScrolled: Boolean = false
        private set

    private fun publish() {
        controller.scroll = position - effect.visibleOffset.y - rebound
    }

    private fun clearRebound() {
        reboundJob?.cancel()
        reboundJob = null
        rebound = 0f
    }

    /** 把当前越界从手指手里拿走，独立收回。 */
    private fun releaseRebound() {
        val shown = effect.visibleOffset.y
        if (shown == 0f) return
        val start = shown + rebound
        // 先改 rebound 再清零 effect，中间不会发布一帧跳变的位置
        reboundJob?.cancel()
        rebound = start
        effect.reset()
        reboundJob = scope.launch {
            AnimationState(start).animateTo(0f, spring(spec.dampingRatio, spec.stiffness, 0.5f)) {
                rebound = value
                publish()
            }
            rebound = 0f
            publish()
        }
    }

    /** 贴着同一边继续往外拉：把剩余回弹接回手指，照常按橡皮筋累加。 */
    private fun catchReboundOutward(dy: Float) {
        if (rebound == 0f || rebound * dy <= 0f) return
        val atEdge = if (rebound > 0f) position <= 0f else position >= controller.maxScroll.coerceAtLeast(0f)
        if (!atEdge) return
        val shown = effect.visibleOffset.y + rebound
        clearRebound()
        effect.seedVisibleY(shown)
    }

    private fun consume(delta: Offset): Offset {
        val before = position
        val wanted = position - delta.y
        position = wanted.coerceIn(0f, controller.maxScroll.coerceAtLeast(0f))
        publish()
        // 没碰到边就算全部用掉。相减会剩一点浮点零头，被当成越界后，后面整段拖动都会变成橡皮筋
        return if (position == wanted) delta else Offset(0f, before - position)
    }

    fun snapTo(value: Float) {
        stop(hold = false)
        clearRebound()
        position = value.coerceIn(0f, controller.maxScroll.coerceAtLeast(0f))
        effect.reset()
        publish()
    }

    fun scrollByClamped(delta: Float) {
        if (!delta.isFinite()) return
        userScrolled = true
        clearRebound()
        position = (position + delta).coerceIn(0f, controller.maxScroll.coerceAtLeast(0f))
        effect.reset()
        publish()
    }

    /** 新的按下接住明显运动或仍处于越界偏移；低速尾段结束后不拦截点击。 */
    fun stop(hold: Boolean = true): Boolean {
        val overscrolled = abs(effect.visibleOffset.y + rebound) > settleDistance
        val moving = (isMoving && abs(speed) > tapStopVelocity) || overscrolled
        owner++
        job?.cancel()
        job = null
        if (hold) {
            releaseRebound()
            effect.beginPointerHold()
        } else {
            effect.endPointerHold()
        }
        speed = 0f
        return moving
    }

    fun settle() {
        effect.endPointerHold()
        if (effect.visibleOffset != Offset.Zero) fling(0f)
    }

    fun dragBy(dy: Float) {
        if (!dy.isFinite()) return
        userScrolled = true
        catchReboundOutward(dy)
        effect.applyToScroll(Offset(0f, dy), NestedScrollSource.UserInput, ::consume)
    }

    /** v 是滚动速度（px/s，滚动位置增大为正）；Cresto 使用手指位移的符号。 */
    fun fling(v: Float) {
        val safeV = if (v.isFinite()) v else 0f
        userScrolled = true
        effect.endPointerHold()
        val me = ++owner
        job?.cancel()
        speed = safeV
        val inwardFromOverscroll = effect.visibleOffset.y * safeV > 0f
        job = scope.launch {
            val flingBehavior = MochiFlingBehavior(
                rate = MochiScrollDefaults.DecelerationDefault,
                stopVelocity = stopVelocity,
                ignoreWheelVelocity = false,
            ) {
                // 已取消的旧惯性不能覆盖新手势的速度，低速点击判断必须使用当前实际速度。
                if (owner == me) speed = it
            }
            try {
                if (inwardFromOverscroll) {
                    val scrollScope = object : ScrollScope {
                        override fun scrollBy(pixels: Float): Float {
                            val visY = effect.visibleOffset.y
                            val src = if (visY != 0f && visY * pixels > 0f) {
                                NestedScrollSource.UserInput
                            } else {
                                NestedScrollSource.SideEffect
                            }
                            val delta = -effect.applyToScroll(Offset(0f, -pixels), src, ::consume).y
                            if (src == NestedScrollSource.UserInput) effect.endPointerHold()
                            return delta
                        }
                    }
                    val left = with(flingBehavior) { scrollScope.performFling(safeV) }
                    if (left != 0f || effect.visibleOffset != Offset.Zero) {
                        effect.applyToFling(Velocity(0f, -left)) { Velocity.Zero }
                    }
                } else {
                    effect.applyToFling(Velocity(0f, -safeV)) { available ->
                        val scrollScope = object : ScrollScope {
                            override fun scrollBy(pixels: Float): Float =
                                -effect.applyToScroll(Offset(0f, -pixels), NestedScrollSource.SideEffect, ::consume).y
                        }
                        val left = with(flingBehavior) { scrollScope.performFling(-available.y) }
                        available - Velocity(0f, -left)
                    }
                }
            } finally {
                if (owner == me) speed = 0f
            }
        }
    }
}
