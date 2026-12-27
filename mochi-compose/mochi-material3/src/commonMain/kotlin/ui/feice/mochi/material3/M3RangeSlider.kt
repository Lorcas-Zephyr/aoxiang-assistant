// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.effect.content.mochiAxisBlur
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.material3.parts.G2OutlineCache
import ui.feice.mochi.material3.parts.M3EmphasizedAccelerateEasing
import ui.feice.mochi.material3.parts.M3EmphasizedDecelerateEasing
import ui.feice.mochi.material3.parts.m3ReduceMotion
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * Material 3 风格的范围滑块，用两个手柄在一个区间里圈出一段范围。需要 Material 3 的外观与动效时使用；
 * 取单个值时用 [M3Slider]。
 *
 * 范围由调用方保存。拖动或点按轨道都会调用 [onValueChange]，把新值写回 [value] 后手柄才停在新位置。
 * 点按轨道时较近的手柄带着一点过冲弹簧跳到触点；两个手柄相互阻挡不能交叉，可以贴在一起表示等值范围。
 * 拖动时手柄一直跟手，松手停在原地，越快越拉长并带一点横向模糊；拖出两端时整条轨道被软软拉走，松手弹回。
 * 按住的手柄收窄，上方浮出它的当前值气泡；设了 [steps] 时拖动中照样跟手，松手才跳到最近的刻度。
 * 系统关闭动画时，位移、形变与按压直接到位。
 *
 * ```kotlin
 * var priceStart by rememberSaveable { mutableFloatStateOf(20f) }
 * var priceEnd by rememberSaveable { mutableFloatStateOf(80f) }
 * M3RangeSlider(
 *     value = priceStart..priceEnd,
 *     onValueChange = {
 *         priceStart = it.start
 *         priceEnd = it.endInclusive
 *     },
 *     valueRange = 0f..100f,
 * )
 * ```
 *
 * @param value 当前范围，两个端点都应是有限数；超出 [valueRange] 的端点按收进区间后的值绘制，起点大于终点时两端对调。
 * @param onValueChange 用户调整时调用，参数是新范围，起点不会超过终点。
 * @param modifier Modifier。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param valueRange 取值区间，两端必须是有限数。
 * @param steps 区间内的步进刻度数，`0` 表示连续取值；大于 0 时值始终落在刻度上，拖动中手柄跟手，松手才跳到最近的刻度。
 * @param onValueChangeFinished 一次取值手势（点按或拖动）结束时调用。
 * @param colors 各状态下的配色。
 * @param hapticProfile 越过步进刻度或到达两端时的震动方式。
 */
@Composable
public fun M3RangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: M3SliderColors = M3SliderDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    M3RangeSliderImpl(
        activeStart = value.start,
        activeEnd = value.endInclusive,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        hapticProfile = hapticProfile,
    )
}

/**
 * Material 3 风格的范围滑块，用 [M3RangeSliderState] 持有范围。需要 Material 3 的外观与动效时使用；
 * 取单个值时用 [M3Slider]。
 *
 * 状态由 [state] 持有，用户调整写进 [M3RangeSliderState.activeStart] 与 [M3RangeSliderState.activeEnd]，
 * 外部直接改它们同样生效。交互与动效与取值重载一致。
 *
 * ```kotlin
 * val state = rememberM3RangeSliderState(activeStart = 20f, activeEnd = 80f, valueRange = 0f..100f)
 * M3RangeSlider(state = state)
 * ```
 *
 * @param state 范围滑块状态。
 * @param modifier Modifier。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param onValueChangeFinished 一次取值手势（点按或拖动）结束时调用。
 * @param colors 各状态下的配色。
 * @param hapticProfile 越过步进刻度或到达两端时的震动方式。
 */
@Composable
public fun M3RangeSlider(
    state: M3RangeSliderState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: M3SliderColors = M3SliderDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    M3RangeSliderImpl(
        activeStart = state.activeStart,
        activeEnd = state.activeEnd,
        onValueChange = {
            state.activeStart = it.start
            state.activeEnd = it.endInclusive
        },
        modifier = modifier,
        enabled = enabled,
        valueRange = state.valueRange,
        steps = state.steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        hapticProfile = hapticProfile,
    )
}

/** [M3RangeSlider] 的范围状态：两个端点、取值区间与步进刻度数。用 [rememberM3RangeSliderState] 创建。 */
@Stable
public class M3RangeSliderState(
    activeStart: Float,
    activeEnd: Float,
    public val valueRange: ClosedFloatingPointRange<Float>,
    public val steps: Int,
) {
    init {
        require(valueRange.endInclusive > valueRange.start) { "valueRange 不能为空区间" }
        require(steps >= 0) { "steps 不能为负数" }
        require(activeStart <= activeEnd) { "activeStart 不能大于 activeEnd" }
    }

    private val startState = mutableFloatStateOf(activeStart.coerceIn(valueRange))
    private val endState = mutableFloatStateOf(activeEnd.coerceIn(valueRange))

    /** 范围起点，始终落在 [valueRange] 内且不超过 [activeEnd]。 */
    public var activeStart: Float
        get() = startState.floatValue
        set(v) {
            startState.floatValue = v.coerceIn(valueRange.start, endState.floatValue)
        }

    /** 范围终点，始终落在 [valueRange] 内且不低于 [activeStart]。 */
    public var activeEnd: Float
        get() = endState.floatValue
        set(v) {
            endState.floatValue = v.coerceIn(startState.floatValue, valueRange.endInclusive)
        }

    /** 当前范围。 */
    public val range: ClosedFloatingPointRange<Float> get() = activeStart..activeEnd
}

/** 只保存两个端点，区间和刻度数由调用处重新传入。 */
private fun rangeSliderStateSaver(valueRange: ClosedFloatingPointRange<Float>, steps: Int): Saver<M3RangeSliderState, List<Float>> = Saver(
    save = { listOf(it.activeStart, it.activeEnd) },
    restore = { M3RangeSliderState(it[0], it[1], valueRange, steps) },
)

/**
 * 创建并记住 [M3RangeSliderState]，转屏或进程重建后保留当前范围。[valueRange] 或 [steps] 改变时从初始范围重新开始。
 *
 * @param activeStart 初始范围起点。
 * @param activeEnd 初始范围终点。
 * @param valueRange 取值区间。
 * @param steps 步进刻度数，`0` 表示连续取值。
 */
@Composable
public fun rememberM3RangeSliderState(
    activeStart: Float = 0f,
    activeEnd: Float = 1f,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
): M3RangeSliderState = rememberSaveable(
    valueRange.start,
    valueRange.endInclusive,
    steps,
    saver = rangeSliderStateSaver(valueRange, steps),
) { M3RangeSliderState(activeStart, activeEnd, valueRange, steps) }

@Composable
private fun M3RangeSliderImpl(
    activeStart: Float,
    activeEnd: Float,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: M3SliderColors = M3SliderDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    // 取值重载的端点直接来自调用方：先收进区间再排好序。进度换算回值会有浮点误差，
    // 起点手柄贴住终点手柄时可能差一个最小刻度，不能因此抛异常
    require(activeStart.isFinite() && activeEnd.isFinite()) { "范围的两个端点必须是有限数" }
    require(valueRange.start.isFinite() && valueRange.endInclusive.isFinite() && valueRange.endInclusive > valueRange.start) {
        "valueRange 必须是两端有限的非空区间"
    }
    require(steps >= 0) { "steps 不能为负数" }
    val span = valueRange.endInclusive - valueRange.start
    val startValue = minOf(activeStart, activeEnd).coerceIn(valueRange)
    val endValue = maxOf(activeStart, activeEnd).coerceIn(valueRange)
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = m3ReduceMotion()
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics(hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentStart by rememberUpdatedState(startValue)
    val currentEnd by rememberUpdatedState(endValue)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinish by rememberUpdatedState(onValueChangeFinished)
    val currentReduce by rememberUpdatedState(reduce)
    // pointerInput 只在 key 变化时重启，手势块里拿到的是首次组合时的 lambda：取值区间要经 State 读取才跟得上
    val currentRange by rememberUpdatedState(valueRange)

    // 两个手柄的位移弹簧：进度 0..1；拖动时 snapTo 跟手，松手/外部写入时弹簧到位
    val startPosition = remember { MochiSpringState((startValue - valueRange.start) / span) }
    val endPosition = remember { MochiSpringState((endValue - valueRange.start) / span) }
    // 按压：活动手柄收窄的程度
    val press = remember { MochiSpringState(0f) }
    // 正在被触摸的手柄：0 为起点手柄，1 为终点手柄
    var activeHandle by remember { mutableIntStateOf(0) }
    // 手指按住（含拖动全程）
    var held by remember { mutableStateOf(false) }
    val currentHeld by rememberUpdatedState(held)

    // 轨道实际宽度（像素）：进度与坐标互换算、几何类都靠它
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val geom = remember(density, trackWidthPx) { SliderGeometry(density, trackWidthPx) }

    // 每只手柄各自的运动模糊速度源：只量自己的帧间速度，拖动一只时另一只保持清晰
    val startSpeed = remember(density) { SliderHandleSpeed(density) }
    val endSpeed = remember(density) { SliderHandleSpeed(density) }
    // 参与绘制与气泡跟随的位置：弹簧过冲越过对方的手柄贴在对方上
    val shownStart = { shownSliderPosition(startPosition, endPosition, isStart = true) }
    val shownEnd = { shownSliderPosition(endPosition, startPosition, isStart = false) }
    // 活动手柄：越界拉伸与值气泡都跟着它
    val activePosition = { if (activeHandle == 0) shownStart() else shownEnd() }
    // 整条轨道的软弹拉伸：被手柄带出去时拉长，回来后再软软晃一下才停
    val jelly = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(reduce, geom) {
        startSpeed.reset()
        endSpeed.reset()
        jelly.floatValue = 0f
        if (reduce) return@LaunchedEffect
        val wobble = MochiFollowSpring(SliderJellyResponse, SliderJellyDamping)
        // 只在手柄活动或余晃没停时逐帧计算，静止时没有帧回调
        while (true) {
            snapshotFlow { startPosition.isRunning || endPosition.isRunning || held }.first { it }
            var lastStart = shownStart()
            var lastEnd = shownEnd()
            var lastT = withFrameNanos { it }
            wobble.snapTo(Offset(jelly.floatValue, 0f))
            while (true) {
                val now = withFrameNanos { it }
                val s = startPosition.value
                val e = endPosition.value
                val dt = ((now - lastT) / 1e9f).coerceIn(1e-4f, 0.05f)
                // 速度按显示位置算：弹簧过冲被另一只手柄挡住的那只看着没动，不该模糊
                val shownS = shownStart()
                val shownE = shownEnd()
                startSpeed.track(abs(shownS - lastStart) * geom.travel, dt)
                endSpeed.track(abs(shownE - lastEnd) * geom.travel, dt)
                lastStart = shownS
                lastEnd = shownE
                lastT = now
                val target = maxOf(geom.stretchFor(s), geom.stretchFor(e))
                jelly.floatValue = wobble.step(Offset(target, 0f), dt).x
                val settled = target == 0f && abs(jelly.floatValue) < 5e-4f && abs(wobble.velocity.x) < 5e-3f
                if (settled && !startPosition.isRunning && !endPosition.isRunning && !held) break
            }
            startSpeed.reset()
            endSpeed.reset()
            jelly.floatValue = 0f
        }
    }

    // 外部写入：值从别处变化时弹簧滑过去；拖动期间由手势自己驱动，这里不抢
    val startProgress = (startValue - valueRange.start) / span
    val endProgress = (endValue - valueRange.start) / span
    LaunchedEffect(startProgress, reduce) {
        if (!currentHeld && startPosition.targetValue != startProgress) {
            if (reduce) startPosition.snapTo(startProgress) else startPosition.animateTo(startProgress, SliderSlideSpring)
        }
    }
    LaunchedEffect(endProgress, reduce) {
        if (!currentHeld && endPosition.targetValue != endProgress) {
            if (reduce) endPosition.snapTo(endProgress) else endPosition.animateTo(endProgress, SliderSlideSpring)
        }
    }
    LaunchedEffect(held, reduce) {
        val target = if (held) 1f else 0f
        if (reduce) press.snapTo(target) else press.animateTo(target, MochiMotionTokens.Settle)
    }

    // 值气泡：按住期间从活动手柄上方浮出，松手后加速淡出（AndroidView 版 enter 83ms / exit 117ms）
    val bubble = remember { Animatable(0f) }
    LaunchedEffect(held, reduce) {
        if (held) {
            if (reduce) bubble.snapTo(1f) else bubble.animateTo(1f, tween(SliderBubbleEnterMillis, easing = M3EmphasizedDecelerateEasing))
        } else {
            if (reduce) bubble.snapTo(0f) else bubble.animateTo(0f, tween(SliderBubbleExitMillis, easing = M3EmphasizedAccelerateEasing))
        }
    }

    val input = Modifier
        .fillMaxWidth()
        .height(SliderTotalHeight)
        .onSizeChanged { trackWidthPx = it.width.toFloat() }
        .then(
            if (enabled) {
                Modifier.m3RangeHandleDrag(
                    rtl = rtl,
                    geom = geom,
                    startPosition = startPosition,
                    endPosition = endPosition,
                    steps = steps,
                    scope = scope,
                    haptics = { currentHaptics },
                    currentValues = {
                        val r = currentRange
                        val s = r.endInclusive - r.start
                        (currentStart - r.start) / s to (currentEnd - r.start) / s
                    },
                    activeHandle = { activeHandle },
                    onActiveHandle = { activeHandle = it },
                    held = { currentHeld },
                    reduce = { currentReduce },
                    onHeldChange = { held = it },
                    onValue = { handle, progress ->
                        val r = currentRange
                        val v = r.start + progress * (r.endInclusive - r.start)
                        // 夹在另一个端点的当前值以内：进度换算回值有浮点误差，发射的范围不能颠倒
                        if (handle == 0) {
                            currentOnChange(v.coerceAtMost(currentEnd)..currentEnd)
                        } else {
                            currentOnChange(currentStart..v.coerceAtLeast(currentStart))
                        }
                    },
                    onFinish = { currentOnFinish?.invoke() },
                )
            } else {
                Modifier
            },
        )

    // 内嵌的 Mochi 效果（按压反馈等）与组件本体读同一个减弱值
    CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
        Box(modifier.then(input)) {
            val activeCache = remember { SegmentOutlineCache() }
            val inactiveCache = remember { SegmentOutlineCache() }
            val handleCache = remember { G2OutlineCache() }
            // 轨道层：轨道、停点与手柄是同一块软的东西，一起移动和拉长
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(M3SliderDefaults.HandleHeight)
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        val active = activePosition()
                        val anchor = geom.anchor(active, rtl)
                        transformOrigin = TransformOrigin(if (size.width == 0f) 0f else anchor / size.width, 0.5f)
                        translationX = geom.pull(geom.overshoot(active, rtl))
                        scaleX = 1f + jelly.floatValue
                    }
                    .drawWithCache {
                        val trackHeight = geom.trackHeight
                        val inside = geom.insideCorner
                        val stopRadius = geom.stopSize / 2f
                        onDrawBehind {
                            val k = press.value.coerceIn(0f, 1f)
                            // 只有活动手柄收窄，间隙跟着各自的手柄缩
                            val activeW = lerp(geom.handleWidth, geom.pressedHandleWidth, k)
                            val startW = if (activeHandle == 0) activeW else geom.handleWidth
                            val endW = if (activeHandle == 1) activeW else geom.handleWidth
                            val startCx = geom.handleCenter(shownStart(), rtl)
                            val endCx = geom.handleCenter(shownEnd(), rtl)
                            val lo = minOf(startCx, endCx)
                            val hi = maxOf(startCx, endCx)
                            val loW = if (startCx <= endCx) startW else endW
                            val hiW = if (startCx <= endCx) endW else startW
                            fun gapFor(handleW: Float) = geom.gap - (geom.handleWidth - handleW) / 2f
                            // 拉伸时轨道同步变矮，看起来体积不变
                            val th = trackHeight / (1f + jelly.floatValue * SliderJellyCross)
                            val top = (size.height - th) / 2f
                            val radius = th / 2f
                            // 激活段在两手柄之间，靠手柄一侧用小圆角；两段未激活段在两侧
                            val leftW = lo - loW / 2f - gapFor(loW)
                            if (leftW > 0f) {
                                translate(0f, top) {
                                    drawOutline(inactiveCache.get(leftW, th, radius, inside), colors.track(enabled, active = false))
                                }
                            }
                            val activeStartX = lo + loW / 2f + gapFor(loW)
                            val activeEndX = hi - hiW / 2f - gapFor(hiW)
                            val midW = activeEndX - activeStartX
                            if (midW > 0f) {
                                translate(activeStartX, top) {
                                    drawOutline(activeCache.get(midW, th, inside, inside), colors.track(enabled, active = true))
                                }
                            }
                            val rightStart = hi + hiW / 2f + gapFor(hiW)
                            val rightW = size.width - rightStart
                            if (rightW > 0f) {
                                translate(rightStart, top) {
                                    drawOutline(inactiveCache.get(rightW, th, inside, radius), colors.track(enabled, active = false))
                                }
                            }
                            // 端部停点与步进刻度：手柄靠近时让位，颜色按是否在两手柄之间分激活与未激活。
                            // 隐藏半径不随按压收窄变化，停在端点的手柄按住时停点不会突然冒出来
                            val cy = size.height / 2f
                            val loP = shownStart().coerceIn(0f, 1f)
                            val hiP = shownEnd().coerceIn(0f, 1f)
                            val hideHalf = geom.handleWidth / 2f + geom.gap + stopRadius
                            fun drawStop(x: Float, progress: Float) {
                                if (abs(x - startCx) <= hideHalf || abs(x - endCx) <= hideHalf) return
                                drawCircle(colors.stopIndicator(enabled, progress in loP..hiP), stopRadius, Offset(x, cy))
                            }
                            // 进度是值语义不随 RTL 镜像：起点停点恒为 0、终点恒为 1，只镜像横坐标
                            drawStop(if (rtl) size.width - radius else radius, 0f)
                            drawStop(if (rtl) radius else size.width - radius, 1f)
                            if (steps > 0) {
                                for (i in 1..steps) {
                                    val tp = i.toFloat() / (steps + 1)
                                    val tx = lerp(radius, size.width - radius, if (rtl) 1f - tp else tp)
                                    drawStop(tx, tp)
                                }
                            }
                        }
                    },
            ) {
                // 两只手柄各占一层：运动模糊只作用于自己，拖动一只时另一只保持清晰。
                // 参数依次是进度、按压收窄程度与各自的快慢；拉长跟着快慢走。
                // 重合时活动手柄画在上面，否则收窄的它会被另一只整个盖住
                val drawHandle: DrawScope.(Float, Float, Float) -> Unit = { progress, pressed, rate ->
                    val stretch = SliderHandleStretch * rate
                    val w = lerp(geom.handleWidth, geom.pressedHandleWidth, pressed.coerceIn(0f, 1f)) * (1f + stretch)
                    val h = geom.handleHeight * jellyCrossScale(stretch)
                    val cx = geom.handleCenter(progress, rtl)
                    translate(cx - w / 2f, (size.height - h) / 2f) {
                        drawOutline(handleCache.capsule(w, h), colors.handle(enabled))
                    }
                }
                Spacer(
                    Modifier
                        .zIndex(if (activeHandle == 0) 1f else 0f)
                        .fillMaxSize()
                        .mochiAxisBlur(overflow = SliderHandleBlurMax, radiusX = startSpeed.blurRadius, radiusY = { 0.dp })
                        .drawBehind {
                            drawHandle(shownStart(), if (activeHandle == 0) press.value else 0f, startSpeed.rate())
                        },
                )
                Spacer(
                    Modifier
                        .zIndex(if (activeHandle == 1) 1f else 0f)
                        .fillMaxSize()
                        .mochiAxisBlur(overflow = SliderHandleBlurMax, radiusX = endSpeed.blurRadius, radiusY = { 0.dp })
                        .drawBehind {
                            drawHandle(shownEnd(), if (activeHandle == 1) press.value else 0f, endSpeed.rate())
                        },
                )
            }
            // 两只手柄各自的无障碍节点：屏幕阅读器分别读取与调整起点、终点
            RangeHandleSemantics(
                center = { geom.handleCenter(shownStart(), rtl) },
                value = startValue,
                allowed = valueRange.start..endValue,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                geom = geom,
                onChange = {
                    currentOnChange(it.coerceAtMost(currentEnd)..currentEnd)
                    currentOnFinish?.invoke()
                },
            )
            RangeHandleSemantics(
                center = { geom.handleCenter(shownEnd(), rtl) },
                value = endValue,
                allowed = startValue..valueRange.endInclusive,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                geom = geom,
                onChange = {
                    currentOnChange(currentStart..it.coerceAtLeast(currentStart))
                    currentOnFinish?.invoke()
                },
            )
            // 值气泡：帧动画值都在子树里读，拖动中不带着整个组件重组
            M3SliderValueBubble(
                progress = activePosition,
                jelly = { jelly.floatValue },
                geom = geom,
                rtl = rtl,
                steps = steps,
                valueRange = valueRange,
                bubble = bubble,
                colors = colors,
                // 气泡始终从左缘定位，RTL 下不能跟着 TopStart 跑到右缘
                modifier = Modifier.align(AbsoluteAlignment.TopLeft),
            )
        }
    }
}

/**
 * 范围滑块一只手柄的无障碍节点：跟着手柄走，不响应触摸。向屏幕阅读器报告这只手柄的值与可调区间，
 * [SetProgress][androidx.compose.ui.semantics.setProgress] 写入的值吸附刻度并夹在 [allowed] 内。
 */
@Composable
private fun BoxScope.RangeHandleSemantics(
    center: () -> Float,
    value: Float,
    allowed: ClosedFloatingPointRange<Float>,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    geom: SliderGeometry,
    onChange: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val span = valueRange.endInclusive - valueRange.start
    Box(
        Modifier
            .align(AbsoluteAlignment.BottomLeft)
            .offset { IntOffset((center() - geom.hitHalf).roundToInt(), 0) }
            .size(with(density) { (geom.hitHalf * 2).toDp() }, M3SliderDefaults.HandleHeight)
            .semantics {
                if (!enabled) disabled()
                progressBarRangeInfo = ProgressBarRangeInfo(value, allowed, steps)
                setProgress { target ->
                    if (target.isNaN()) {
                        false
                    } else {
                        val snapped = if (steps > 0) {
                            valueRange.start + quantize(((target - valueRange.start) / span).coerceIn(0f, 1f), steps) * span
                        } else {
                            target
                        }
                        val resolved = snapped.coerceIn(allowed)
                        if (resolved == value) {
                            false
                        } else {
                            onChange(resolved)
                            true
                        }
                    }
                }
            },
    )
}

/**
 * 按住手柄或轨道拖动的手势：就近拾取手柄、重合时按拖动方向定夺、被另一个手柄阻挡不交叉；
 * 其余行为与单值滑块一致（跟手、点按跳点、松手不接过手速度、步进刻度松手才吸附、纵向交还）。
 */
private fun Modifier.m3RangeHandleDrag(
    rtl: Boolean,
    geom: SliderGeometry,
    startPosition: MochiSpringState,
    endPosition: MochiSpringState,
    steps: Int,
    scope: CoroutineScope,
    haptics: () -> MochiHaptics,
    currentValues: () -> Pair<Float, Float>,
    activeHandle: () -> Int,
    onActiveHandle: (Int) -> Unit,
    held: () -> Boolean,
    reduce: () -> Boolean,
    onHeldChange: (Boolean) -> Unit,
    onValue: (Int, Float) -> Unit,
    onFinish: () -> Unit,
): Modifier = pointerInput(rtl, geom, steps) {
    val dirSign = if (rtl) -1f else 1f
    // 拾取与阻挡都按夹好的位置算：弹簧过冲的手柄不会把另一只的允许范围挤出 0..1
    val shownStart = { shownSliderPosition(startPosition, endPosition, isStart = true) }
    val shownEnd = { shownSliderPosition(endPosition, startPosition, isStart = false) }
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed) return@awaitEachGesture
        val hold = scope.launchHold(down.type) { onHeldChange(true) }
        val slop = viewConfiguration.touchSlop
        val downProgress = (down.position.x / geom.trackWidth).let { if (rtl) 1f - it else it }.coerceIn(0f, 1f)
        // 就近拾取：两侧距离差不超过阈值时先不定，等拖动方向定夺
        val startDist = abs(down.position.x - geom.handleCenter(shownStart(), rtl))
        val endDist = abs(down.position.x - geom.handleCenter(shownEnd(), rtl))
        var pick = if (abs(startDist - endDist) <= slop) {
            -1
        } else if (startDist < endDist) {
            0
        } else {
            1
        }
        // 已定的手柄立即接管按压收窄与气泡，不用等拖动
        if (pick >= 0) onActiveHandle(pick)
        val ticks = SliderTicks(steps)
        var dx = 0f
        var dy = 0f
        var dragged = false
        var canceled = false
        var released = false
        var tapped = false
        var dragBase = 0f
        var lastEmit = if (pick == 0) currentValues().first else currentValues().second
        // 最后一次跟手位置，松手结算读它：snapTo 是异步投递的，手柄位置可能还停在上一个事件
        var dragTarget = 0f
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) {
                    canceled = true
                    break
                }
                if (!change.pressed) {
                    // 抬起：已在拖动则消费并结算；从未拖动则是点按
                    if (dragged) {
                        change.consume()
                        released = true
                    } else {
                        tapped = true
                    }
                    break
                }
                val delta = change.positionChange()
                dx += delta.x * dirSign
                dy += delta.y
                if (!dragged) {
                    // 纵向意图明确时不拦截，让滚动容器接管
                    if (abs(dy) > slop && abs(dy) > abs(dx)) {
                        canceled = true
                        break
                    }
                    if (abs(dx) > slop) {
                        dragged = true
                        hold?.cancel()
                        onHeldChange(true)
                        // 重合的手柄按拖动方向定夺：往前拖取前侧手柄
                        if (pick < 0) {
                            pick = if (dx > 0f) 1 else 0
                            onActiveHandle(pick)
                            lastEmit = if (pick == 0) currentValues().first else currentValues().second
                        }
                        val position = if (pick == 0) startPosition else endPosition
                        val other = (if (pick == 0) shownEnd() else shownStart()).coerceIn(0f, 1f)
                        val cx = geom.handleCenter(if (pick == 0) shownStart() else shownEnd(), rtl)
                        // 按在手柄命中窗口内相对跟手；在轨道上起拖直接跟到手指当前所在的触点（先收进允许范围）
                        dragBase = if (abs(down.position.x - cx) <= geom.hitHalf) {
                            dx -= sign(dx) * slop
                            position.value
                        } else {
                            downProgress.coerceIn(if (pick == 0) 0f..other else other..1f)
                        }
                        dragTarget = dragBase
                    }
                }
                if (dragged) {
                    // 消耗事件后外层不再响应点击；手柄逐事件跟手，步进刻度留到松手才吸附
                    change.consume()
                    val position = if (pick == 0) startPosition else endPosition
                    val other = (if (pick == 0) shownEnd() else shownStart()).coerceIn(0f, 1f)
                    val allowed = if (pick == 0) 0f..other else other..1f
                    // 只有另一手柄一侧是硬阻挡，两端放行给橡皮筋拉整块轨道
                    val raw = if (pick == 0) {
                        (dragBase + dx / geom.travel).coerceAtMost(other)
                    } else {
                        (dragBase + dx / geom.travel).coerceAtLeast(other)
                    }
                    val target = if (reduce()) raw.coerceIn(0f, 1f) else geom.dragProgress(raw)
                    dragTarget = target
                    scope.launch { position.snapTo(target) }
                    // 回调值始终落在刻度上并收进允许范围：另一手柄停在非刻度值时不能量化到它对面
                    val quantized = quantize(target.coerceIn(0f, 1f), steps).coerceIn(allowed)
                    val changed = quantized != lastEmit
                    if (ticks.shouldTick(target, changed)) haptics().tick()
                    if (changed) {
                        lastEmit = quantized
                        onValue(pick, quantized)
                    }
                }
            }
        } finally {
            hold?.cancel()
            onHeldChange(false)
            // 手势协程被取消（pointerInput 因宽度/方向/参数变化重启）或事件被抢：
            // 按写回值回弹；scope 不随手势取消，正常松手（released）与点按（未拖动）不进入
            if (dragged && !released) {
                scope.settleSlider(
                    if (pick == 0) startPosition else endPosition,
                    if (pick == 0) currentValues().first else currentValues().second,
                    reduce,
                )
            }
        }
        // 点按且手柄重合时按触点偏向定夺，等距取起点手柄
        if (tapped && pick < 0) {
            pick = if (startDist <= endDist) 0 else 1
            onActiveHandle(pick)
        }
        val position = if (pick == 0) startPosition else endPosition

        // 另一只手柄当前所在的进度（收在 0..1 内），即被抓手柄不能越过的那一侧
        fun otherLimit() = (if (pick == 0) shownEnd() else shownStart()).coerceIn(0f, 1f)
        fun writtenBack() = if (pick == 0) currentValues().first else currentValues().second
        val tapHit = abs(down.position.x - geom.handleCenter(if (pick == 0) shownStart() else shownEnd(), rtl)) <= geom.hitHalf
        when {
            released && !canceled -> {
                // 松手结算：不接过手速度，手柄不会冲过手指停下的位置；有步进刻度时才弹到最近的刻度，
                // 拖出两端的弹回端点
                val other = otherLimit()
                val allowed = if (pick == 0) 0f..other else other..1f
                val target = quantize(dragTarget.coerceIn(0f, 1f), steps).coerceIn(allowed)
                if (target != lastEmit) {
                    lastEmit = target
                    onValue(pick, target)
                }
                scope.settleSlider(position, target, reduce)
                onFinish()
                scope.reconcileSlider(position, { writtenBack() }, lastEmit, held, reduce)
            }

            tapped && !canceled && !tapHit -> {
                // 点按轨道（未点中手柄）：就近手柄发射新值并弹簧跳到触点（先收进允许范围）
                val other = otherLimit()
                val allowed = if (pick == 0) 0f..other else other..1f
                val target = quantize(downProgress, steps).coerceIn(allowed)
                if (target != lastEmit) {
                    if (ticks.shouldTick(target, true)) haptics().tick()
                    lastEmit = target
                    onValue(pick, target)
                }
                scope.settleSlider(position, target, reduce)
                onFinish()
                scope.reconcileSlider(position, { writtenBack() }, lastEmit, held, reduce)
            }

            tapped && !canceled -> onFinish()
        }
    }
}

/**
 * 手柄参与拾取、阻挡、绘制与气泡跟随的位置。弹簧过冲会让一只手柄短暂越过另一只，
 * 越过的一方贴在对方上，看起来是被挡住而不是穿过去；各自的目标值标明它归属哪一侧。
 */
private fun shownSliderPosition(position: MochiSpringState, other: MochiSpringState, isStart: Boolean): Float {
    val v = position.value
    val o = other.value
    return if (isStart) {
        v.coerceAtMost(maxOf(o, position.targetValue))
    } else {
        v.coerceAtLeast(minOf(o, position.targetValue))
    }
}
