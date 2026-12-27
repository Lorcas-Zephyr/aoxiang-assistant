// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll.cresto

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.effect.overscroll.WheelScrollTracker
import ui.feice.mochi.effect.overscroll.isDiscreteWheelScroll
import ui.feice.mochi.effect.overscroll.isPanGestureEvent

internal expect fun CompositionLocalConsumerModifierNode.overscrollRefreshRate(): Float?

/**
 * Adapted from Nevodev/Cresto, Kyant & Nevoit (Apache-2.0).
 * Pinned revision: 74564563a686106d76d7d9a403dd994a4fbcb6a7.
 * Source: glasense-ui/.../interaction/overscroll/OffsetOverscrollEffect.kt;
 * exponential curve from util/ProgressConverter.kt.
 * Changes: package/internal visibility, live parameters, visible-offset observation,
 * measured viewport, observable axis, optional external scope, reset, visible-distance fling handoff
 * and standard Compose placement.
 * Source links, full license and attribution: THIRD_PARTY_NOTICES.md / META-INF/mochi-compose.
 */
internal class OffsetOverscrollEffect(
    private val animationSpec: () -> AnimationSpec<Float>,
    private val maxFraction: () -> Float,
    private val animationScope: (() -> CoroutineScope)? = null,
    private val allowPositiveVertical: () -> Boolean = { true },
    private val onOffsetChanged: (Offset) -> Unit = {},
) : OverscrollEffect {

    private var offset by mutableStateOf(Offset.Zero)
    var viewport by mutableStateOf(Size.Zero)

    /** 与图层完全相同的显示位移，供大标题、刷新和自绘菜单联动。 */
    val visibleOffset: Offset
        get() {
            val distance = when (axis) {
                Axis.Horizontal -> viewport.width
                Axis.Vertical -> viewport.height
                Axis.None -> 0f
            }
            if (distance <= 0f || !distance.isFinite()) return Offset.Zero
            val v = computeOffset(offset.toFloat(), distance)
            return (if (abs(v) < 0.05f) 0f else v).toOffset()
        }

    private fun updateOffset(value: Offset) {
        offset = value
        onOffsetChanged(visibleOffset)
    }

    fun reset() {
        userInputActive = false
        localWheelActive = false
        localDiscreteWheel = false
        wheelSettleJob?.cancel()
        wheelSettleJob = null
        springJob?.cancel()
        springJob = null
        flingToScrollOffset = Offset.Zero
        axis = Axis.None
        updateOffset(Offset.Zero)
    }

    internal fun beginPointerHold() {
        userInputActive = true
        localWheelActive = false
        localDiscreteWheel = false
        wheelSettleJob?.cancel()
        wheelSettleJob = null
        springJob?.cancel()
        springJob = null
    }

    internal fun endPointerHold() {
        userInputActive = false
    }

    // visibleOffset 首次在 None 时返回 0；方向也必须可观察，否则刷新监听没有可追踪的位移依赖。
    private var axis by mutableStateOf(Axis.None)
    private var springJob: Job? = null
    private var wheelSettleJob: Job? = null
    private var userInputActive = false
    private var localWheelActive = false
    private var localDiscreteWheel = false
    internal var flingToScrollOffset = Offset.Zero

    internal val isWheelInput: Boolean
        get() = node.isAttached && (localWheelActive || WheelScrollTracker.wheelActive)

    private val isDiscreteWheelInput: Boolean
        get() = node.isAttached && (localDiscreteWheel || WheelScrollTracker.discreteWheelActive)

    /** 仅在越界位移非零时才挂载硬件图层，静止与正常滚动时零 RenderNode 开销 */
    private val hasVisibleOffset by derivedStateOf { visibleOffset != Offset.Zero }

    override val isInProgress: Boolean = false

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        if (!delta.x.isFinite() || !delta.y.isFinite()) return Offset.Zero
        if ((axis == Axis.None || (offset == Offset.Zero && flingToScrollOffset == Offset.Zero)) && delta != Offset.Zero) {
            axis = if (abs(delta.y) >= abs(delta.x)) Axis.Vertical else Axis.Horizontal
        }

        val discreteWheel = source == NestedScrollSource.UserInput && isDiscreteWheelInput
        val continuousWheel = source == NestedScrollSource.UserInput && !discreteWheel && isWheelInput
        val isUserInput = source == NestedScrollSource.UserInput && !discreteWheel
        if (isUserInput) {
            userInputActive = !continuousWheel
            springJob?.cancel()
            springJob = null
        }
        wheelSettleJob?.cancel()
        wheelSettleJob = null

        var unconsumed = delta + flingToScrollOffset
        flingToScrollOffset = Offset.Zero

        val blockPositiveVertical = axis == Axis.Vertical && !allowPositiveVertical()
        if (blockPositiveVertical && offset.y > 0f) {
            updateOffset(offset.copy(y = 0f))
        }

        if (offset != Offset.Zero) {
            unconsumed -= if (isUserInput) consumeOffsetByHand(unconsumed) else consumeOffset(unconsumed)
            if (unconsumed == Offset.Zero) return delta
        }

        unconsumed -= performScroll(unconsumed)
        // 滚动容器累加位置时会剩下浮点零头，不能算越界，否则列表中间也会进入橡皮筋
        if (abs(unconsumed.x) < ScrollResidue && abs(unconsumed.y) < ScrollResidue) return delta

        if (isUserInput && !(blockPositiveVertical && unconsumed.y > 0f)) {
            unconsumed -= consumeOffset(unconsumed)
        }
        if (continuousWheel && offset != Offset.Zero) {
            scheduleContinuousWheelSettle()
        }

        return delta - unconsumed
    }

    private fun scheduleContinuousWheelSettle() {
        val scope = animationScope?.invoke() ?: if (node.isAttached) node.coroutineScope else null
        if (scope == null) return
        wheelSettleJob = scope.launch {
            delay(ContinuousWheelSettleDelayMs)
            if (!userInputActive && springJob?.isActive != true && offset != Offset.Zero) {
                val start = offset.toFloat()
                if (start != 0f && start.isFinite()) {
                    AnimationState(start, 0f).animateTo(0f, animationSpec()) {
                        updateOffset(offset.copyWith(value))
                    }
                }
                updateOffset(offset.copyWith(0f))
            }
        }
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        userInputActive = false
        wheelSettleJob?.cancel()
        wheelSettleJob = null
        springJob?.cancel()
        springJob = null
        if (isDiscreteWheelInput) {
            performFling(Velocity.Zero)
            if (offset != Offset.Zero) {
                val start = offset.toFloat()
                if (start != 0f && start.isFinite()) {
                    AnimationState(start, 0f).animateTo(0f, animationSpec()) {
                        updateOffset(offset.copyWith(value))
                    }
                }
                updateOffset(Offset.Zero)
            }
            return
        }
        val safeVelocity = Velocity(
            if (velocity.x.isFinite()) velocity.x else 0f,
            if (velocity.y.isFinite()) velocity.y else 0f,
        )
        try {
            if ((axis == Axis.None || offset == Offset.Zero) && safeVelocity != Velocity.Zero) {
                axis = if (abs(safeVelocity.y) >= abs(safeVelocity.x)) Axis.Vertical else Axis.Horizontal
            }
            var unconsumed = safeVelocity

            if (offset != Offset.Zero) {
                val startOffset = offset.toFloat()
                val initialVel = safeVelocity.toFloat()
                val handoffOnZeroCross = initialVel * startOffset < 0f
                val settleJob = CoroutineScope(currentCoroutineContext()).launch {
                    if (handoffOnZeroCross) {
                        AnimationState(startOffset, initialVel)
                            .animateTo(0f, animationSpec()) {
                                unconsumed = unconsumed.copyWith(this.velocity)
                                var unconsumedOffset = value.toOffset() - offset
                                unconsumedOffset -= consumeOffset(unconsumedOffset)
                                if (offset.toFloat() == 0f) {
                                    flingToScrollOffset = unconsumedOffset
                                    cancelAnimation()
                                }
                            }
                    } else {
                        unconsumed = unconsumed.copyWith(0f)
                        AnimationState(startOffset, initialVel)
                            .animateTo(0f, animationSpec()) {
                                updateOffset(offset.copyWith(value))
                            }
                    }
                    if (abs(offset.toFloat()) < 0.5f) {
                        updateOffset(offset.copyWith(0f))
                    }
                }
                springJob = settleJob
                settleJob.join()
                if (springJob === settleJob) springJob = null
                if (offset.toFloat() != 0f) {
                    unconsumed = unconsumed.copyWith(0f)
                }
            }

            unconsumed -= performFling(unconsumed)
            if (userInputActive) return

            val remVel = unconsumed.toFloat().let { if (it.isFinite()) it else 0f }
            val blockPositiveVerticalBounce = axis == Axis.Vertical && !allowPositiveVertical() && remVel > 0f
            if (remVel != 0f && !blockPositiveVerticalBounce) {
                val frameTimeNanos = currentFrameNanos()
                val bounceJob = CoroutineScope(currentCoroutineContext()).launch {
                    if (offset.toFloat() == 0f) {
                        updateOffset(
                            animationSpec().vectorize(Float.VectorConverter).getValueFromNanos(
                                frameTimeNanos,
                                AnimationVector(0f),
                                AnimationVector(0f),
                                AnimationVector(remVel),
                            ).value.toOffset(),
                        )
                    }
                    AnimationState(offset.toFloat(), remVel)
                        .animateTo(0f, animationSpec()) {
                            updateOffset(offset.copyWith(value))
                        }
                    if (abs(offset.toFloat()) < 0.5f) {
                        updateOffset(offset.copyWith(0f))
                    }
                }
                springJob = bounceJob
                bounceJob.join()
                if (springJob === bounceJob) springJob = null
            }
        } finally {
            flingToScrollOffset = Offset.Zero
            if (offset != Offset.Zero && !userInputActive && springJob?.isActive != true) {
                val fallbackScope = animationScope?.invoke() ?: if (node.isAttached) node.coroutineScope else null
                if (fallbackScope != null) {
                    val recoverJob = fallbackScope.launch {
                        val start = offset.toFloat()
                        if (start != 0f && start.isFinite()) {
                            AnimationState(start, 0f).animateTo(0f, animationSpec()) {
                                updateOffset(offset.copyWith(value))
                            }
                        }
                        updateOffset(offset.copyWith(0f))
                    }
                    springJob = recoverJob
                } else {
                    updateOffset(Offset.Zero)
                }
            }
        }
    }

    private fun currentFrameNanos(): Long {
        if (node.isAttached) {
            val hz = runCatching {
                (node as? CompositionLocalConsumerModifierNode)?.overscrollRefreshRate()
            }.getOrNull()
            if (hz != null && hz in 20f..480f) {
                return (1_000_000_000.0 / hz).toLong()
            }
        }
        return DefaultFrameNanos
    }

    // Compose 原生 placement API 替代上游的 SingleLayout helper；物理与曲线不变。
    override val node: Modifier.Node = object :
        Modifier.Node(),
        LayoutModifierNode,
        CompositionLocalConsumerModifierNode,
        PointerInputModifierNode {
        override val shouldAutoInvalidate: Boolean = false

        override fun sharePointerInputWithSiblings(): Boolean = true

        override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
            if (pass != PointerEventPass.Initial) return
            WheelScrollTracker.onPointerEvent(pointerEvent)
            when {
                pointerEvent.type == PointerEventType.Scroll -> {
                    localWheelActive = true
                    localDiscreteWheel = isDiscreteWheelScroll(pointerEvent)
                }

                isPanGestureEvent(pointerEvent) ||
                    (
                        (pointerEvent.type == PointerEventType.Press || pointerEvent.type == PointerEventType.Move) &&
                            pointerEvent.changes.any { it.pressed }
                        ) -> {
                    localWheelActive = false
                    localDiscreteWheel = false
                    wheelSettleJob?.cancel()
                    wheelSettleJob = null
                }
            }
        }

        override fun onCancelPointerInput() {}

        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            val nextViewport = Size(placeable.width.toFloat(), placeable.height.toFloat())
            if (viewport != nextViewport) viewport = nextViewport
            return layout(placeable.width, placeable.height) {
                if (!hasVisibleOffset) {
                    placeable.place(0, 0)
                } else {
                    placeable.placeWithLayer(0, 0) {
                        shape = RectangleShape
                        val translated = visibleOffset
                        translationX = translated.x
                        translationY = translated.y
                    }
                }
            }
        }
    }

    private fun computeOffset(overscrollDistance: Float, maxDistance: Float): Float {
        val progress = (1f - exp(-abs(overscrollDistance / maxDistance * maxFraction()))) * overscrollDistance.sign
        return progress * maxDistance
    }

    /**
     * 手指往回拖时按「看到的位移」一比一收回，再换算回原始位移。原始位移没有上限而看到的位移是饱和的：
     * 在边上多拖一段，原始位移会攒得很大，照原始位移收回的话手指要先把这一截还完内容才动，看起来卡在边上划不动
     * （自绘菜单、普通列表都会）。往外拖仍按原始位移累加（指数阻尼不变）
     */
    private fun consumeOffsetByHand(delta: Offset): Offset {
        val old = offset.toFloat()
        val d = delta.toFloat()
        val distance = when (axis) {
            Axis.Horizontal -> viewport.width
            Axis.Vertical -> viewport.height
            Axis.None -> 0f
        }
        val fraction = maxFraction()
        if (old == 0f || d == 0f || d.sign == old.sign || distance <= 0f || !distance.isFinite() || fraction <= 0f) {
            return consumeOffset(delta)
        }
        val shown = computeOffset(old, distance)
        val next = shown + d
        if (next == 0f || next.sign != shown.sign) {
            updateOffset(offset.copyWith(0f))
            return (-shown).toOffset()
        }
        updateOffset(offset.copyWith(rawOffset(next, distance, fraction)))
        return d.toOffset()
    }

    /** computeOffset 的反函数：|v| = D·(1 − e^(−|r|·f/D)) → |r| = −D/f · ln(1 − |v|/D) */
    private fun rawOffset(shown: Float, distance: Float, fraction: Float): Float =
        -distance / fraction * ln(1f - (abs(shown) / distance).coerceAtMost(0.999f)) * shown.sign

    /** 让显示位移直接等于 [shown]，供自绘菜单把还没放完的回弹接回手指。 */
    internal fun seedVisibleY(shown: Float) {
        val distance = viewport.height
        val fraction = maxFraction()
        if (!shown.isFinite() || distance <= 0f || !distance.isFinite() || fraction <= 0f) return
        axis = Axis.Vertical
        updateOffset(Offset(0f, rawOffset(shown, distance, fraction)))
    }

    private fun consumeOffset(delta: Offset): Offset {
        val oldOffset = offset.toFloat()
        val delta = delta.toFloat()
        val consumed =
            if (oldOffset == 0f || (oldOffset + delta).sign == oldOffset.sign) {
                delta
            } else {
                -oldOffset
            }
        updateOffset(offset.copyWith(oldOffset + consumed))
        return consumed.toOffset()
    }

    private fun Offset.toFloat(): Float = when (axis) {
        Axis.Vertical -> y
        Axis.Horizontal -> x
        Axis.None -> 0f
    }

    private fun Velocity.toFloat(): Float = when (axis) {
        Axis.Vertical -> y
        Axis.Horizontal -> x
        Axis.None -> 0f
    }

    private fun Float.toOffset(): Offset = when (axis) {
        Axis.Vertical -> Offset(0f, this)
        Axis.Horizontal -> Offset(this, 0f)
        Axis.None -> Offset.Zero
    }

    private fun Offset.copyWith(value: Float): Offset = when (axis) {
        Axis.Vertical -> copy(y = value)
        Axis.Horizontal -> copy(x = value)
        Axis.None -> this
    }

    private fun Velocity.copyWith(value: Float): Velocity = when (axis) {
        Axis.Vertical -> copy(y = value)
        Axis.Horizontal -> copy(x = value)
        Axis.None -> this
    }

    private enum class Axis {
        None,
        Vertical,
        Horizontal,
    }

    internal companion object {
        /** 小于它的剩余位移（px）视为浮点误差 */
        private const val ScrollResidue = 0.01f
        private const val DefaultFrameNanos = 1000L * 1_000_000L / 60L
        private const val ContinuousWheelSettleDelayMs = 120L

        val DefaultAnimationSpec = spring(1f, 150f, 0.5f)
    }
}
