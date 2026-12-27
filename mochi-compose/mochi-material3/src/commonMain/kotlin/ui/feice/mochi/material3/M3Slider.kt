// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerType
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.effect.content.mochiAxisBlur
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.material3.parts.G2OutlineCache
import ui.feice.mochi.material3.parts.M3EmphasizedAccelerateEasing
import ui.feice.mochi.material3.parts.M3EmphasizedDecelerateEasing
import ui.feice.mochi.material3.parts.m3ReduceMotion
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * Material 3 风格的滑块，用来在一个连续或离散的区间里取值。需要 Material 3 的外观与动效时使用；
 * 不需要 M3 几何与动效时用 [MochiSlider]。取一个区间时用 [M3RangeSlider]。
 *
 * 值由调用方保存。拖动或点按轨道都会调用 [onValueChange]，把新值写回 [value] 后手柄才停在新位置。
 * 点按轨道时手柄带着一点过冲弹簧跳到触点；从手柄起拖时相对跟手不打断微调；从轨道起拖时直接跟到触点。
 * 拖动时手柄一直跟手，松手停在原地，越快越拉长并带一点横向模糊；拖出两端时整条轨道被软软拉走，松手弹回。
 * 按住期间手柄收窄，上方浮出当前值气泡；设了 [steps] 时拖动中照样跟手，松手才跳到最近的刻度。
 * 系统关闭动画时，位移、形变与按压直接到位。
 *
 * ```kotlin
 * var volume by rememberSaveable { mutableStateOf(0.4f) }
 * M3Slider(value = volume, onValueChange = { volume = it })
 * ```
 *
 * @param value 当前值，超出 [valueRange] 时按收进区间后的值显示。
 * @param onValueChange 用户取值时调用，参数是新值。
 * @param modifier Modifier。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param valueRange 取值区间，两端必须是有限数。
 * @param steps 区间内的步进刻度数，`0` 表示连续取值；大于 0 时值始终落在刻度上，拖动中手柄跟手，松手才跳到最近的刻度。
 * @param onValueChangeFinished 一次取值手势（点按或拖动）结束时调用。
 * @param colors 各状态下的配色。
 * @param hapticProfile 越过步进刻度或到达两端时的震动方式。
 */
@Composable
public fun M3Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: M3SliderColors = M3SliderDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    M3SliderImpl(
        value = value,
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
 * Material 3 风格的滑块，用 [M3SliderState] 持有取值。需要 Material 3 的外观与动效时使用；
 * 不需要 M3 几何与动效时用 [MochiSlider]。
 *
 * 状态由 [state] 持有，用户取值写进 [M3SliderState.value]，外部直接改它同样生效。交互与动效与取值重载一致。
 *
 * ```kotlin
 * val state = rememberM3SliderState(value = 0.4f)
 * M3Slider(state = state)
 * ```
 *
 * @param state 滑块状态。
 * @param modifier Modifier。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param onValueChangeFinished 一次取值手势（点按或拖动）结束时调用。
 * @param colors 各状态下的配色。
 * @param hapticProfile 越过步进刻度或到达两端时的震动方式。
 */
@Composable
public fun M3Slider(
    state: M3SliderState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: M3SliderColors = M3SliderDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    M3SliderImpl(
        value = state.value,
        onValueChange = { state.value = it },
        modifier = modifier,
        enabled = enabled,
        valueRange = state.valueRange,
        steps = state.steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        hapticProfile = hapticProfile,
    )
}

/** [M3Slider] 的取值状态：当前值、取值区间与步进刻度数。用 [rememberM3SliderState] 创建。 */
@Stable
public class M3SliderState(value: Float, public val valueRange: ClosedFloatingPointRange<Float>, public val steps: Int) {
    init {
        require(valueRange.endInclusive > valueRange.start) { "valueRange 不能为空区间" }
        require(steps >= 0) { "steps 不能为负数" }
    }

    private val valueState = mutableFloatStateOf(value.coerceIn(valueRange))

    /** 当前值，始终落在 [valueRange] 内。 */
    public var value: Float
        get() = valueState.floatValue
        set(v) {
            valueState.floatValue = v.coerceIn(valueRange)
        }
}

/** 只保存当前值，区间和刻度数由调用处重新传入。 */
private fun sliderStateSaver(valueRange: ClosedFloatingPointRange<Float>, steps: Int): Saver<M3SliderState, Float> =
    Saver(save = { it.value }, restore = { M3SliderState(it, valueRange, steps) })

/**
 * 创建并记住 [M3SliderState]，转屏或进程重建后保留当前值。[valueRange] 或 [steps] 改变时从 [value] 重新开始。
 *
 * @param value 初始值。
 * @param valueRange 取值区间。
 * @param steps 步进刻度数，`0` 表示连续取值。
 */
@Composable
public fun rememberM3SliderState(value: Float = 0f, valueRange: ClosedFloatingPointRange<Float> = 0f..1f, steps: Int = 0): M3SliderState =
    rememberSaveable(
        valueRange.start,
        valueRange.endInclusive,
        steps,
        saver = sliderStateSaver(valueRange, steps),
    ) { M3SliderState(value, valueRange, steps) }

@Composable
private fun M3SliderImpl(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: M3SliderColors = M3SliderDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    // 取值重载的值直接来自调用方：越界的收进区间再用；NaN、空区间没法收，只能报错
    require(value.isFinite()) { "value 必须是有限数" }
    require(valueRange.start.isFinite() && valueRange.endInclusive.isFinite() && valueRange.endInclusive > valueRange.start) {
        "valueRange 必须是两端有限的非空区间"
    }
    require(steps >= 0) { "steps 不能为负数" }
    val clampedValue = value.coerceIn(valueRange)
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = m3ReduceMotion()
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics(hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentValue by rememberUpdatedState(clampedValue)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinish by rememberUpdatedState(onValueChangeFinished)
    val currentReduce by rememberUpdatedState(reduce)
    // pointerInput 只在 key 变化时重启，手势块里拿到的是首次组合时的 lambda：取值区间要经 State 读取才跟得上
    val currentRange by rememberUpdatedState(valueRange)

    val span = valueRange.endInclusive - valueRange.start

    // 位移弹簧：进度 0..1；拖动时 snapTo 跟手，松手/外部写入时弹簧到位
    val position = remember { MochiSpringState((clampedValue - valueRange.start) / span) }
    // 按压：手柄收窄的程度
    val press = remember { MochiSpringState(0f) }
    // 手指按住（含拖动全程）
    var held by remember { mutableStateOf(false) }
    val currentHeld by rememberUpdatedState(held)

    // 轨道实际宽度（像素）：进度与坐标互换算、几何类都靠它
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val geom = remember(density, trackWidthPx) { SliderGeometry(density, trackWidthPx) }

    // 运动模糊速度源：绘制位置的帧间速度（拖动 / 点按 / 外部写入一致生效，手柄停住即归零）
    val handleSpeed = remember(density) { SliderHandleSpeed(density) }
    // 整条轨道的软弹拉伸：被手柄带出去时拉长，回来后再软软晃一下才停
    val jelly = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(reduce, geom) {
        handleSpeed.reset()
        jelly.floatValue = 0f
        if (reduce) return@LaunchedEffect
        val wobble = MochiFollowSpring(SliderJellyResponse, SliderJellyDamping)
        // 只在手柄活动或余晃没停时逐帧计算，静止时没有帧回调
        while (true) {
            snapshotFlow { position.isRunning || held }.first { it }
            var lastP = position.value
            var lastT = withFrameNanos { it }
            wobble.snapTo(Offset(jelly.floatValue, 0f))
            while (true) {
                val now = withFrameNanos { it }
                val p = position.value
                val dt = ((now - lastT) / 1e9f).coerceIn(1e-4f, 0.05f)
                handleSpeed.track(abs(p - lastP) * geom.travel, dt)
                lastP = p
                lastT = now
                val target = geom.stretchFor(p)
                jelly.floatValue = wobble.step(Offset(target, 0f), dt).x
                val settled = target == 0f && abs(jelly.floatValue) < 5e-4f && abs(wobble.velocity.x) < 5e-3f
                if (settled && !position.isRunning && !held) break
            }
            handleSpeed.reset()
            jelly.floatValue = 0f
        }
    }

    // 外部写入：值从别处变化时弹簧滑过去；拖动期间由手势自己驱动，这里不抢
    val targetProgress = (clampedValue - valueRange.start) / span
    LaunchedEffect(targetProgress, reduce) {
        if (!currentHeld && position.targetValue != targetProgress) {
            if (reduce) {
                position.snapTo(targetProgress)
            } else {
                position.animateTo(targetProgress, SliderSlideSpring)
            }
        }
    }
    LaunchedEffect(held, reduce) {
        val target = if (held) 1f else 0f
        if (reduce) press.snapTo(target) else press.animateTo(target, MochiMotionTokens.Settle)
    }

    // 值气泡：按住期间从手柄上方浮出，松手后加速淡出（AndroidView 版 enter 83ms / exit 117ms）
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
        .semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(clampedValue, valueRange, steps)
            if (enabled) {
                setProgress { target ->
                    if (target.isNaN()) {
                        false
                    } else {
                        // 无障碍写入与拖动一样落在刻度上；连续取值时原样写回
                        val snapped = if (steps > 0) {
                            valueRange.start + quantize(((target - valueRange.start) / span).coerceIn(0f, 1f), steps) * span
                        } else {
                            target
                        }
                        currentOnChange(snapped.coerceIn(valueRange))
                        currentOnFinish?.invoke()
                        true
                    }
                }
            } else {
                disabled()
            }
        }
        .then(
            if (enabled) {
                Modifier.m3HandleDrag(
                    rtl = rtl,
                    geom = geom,
                    position = position,
                    steps = steps,
                    scope = scope,
                    haptics = { currentHaptics },
                    currentValue = {
                        val r = currentRange
                        (currentValue - r.start) / (r.endInclusive - r.start)
                    },
                    held = { currentHeld },
                    reduce = { currentReduce },
                    onHeldChange = { held = it },
                    onValue = { p ->
                        val r = currentRange
                        currentOnChange(r.start + p * (r.endInclusive - r.start))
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
                        val anchor = geom.anchor(position.value, rtl)
                        transformOrigin = TransformOrigin(if (size.width == 0f) 0f else anchor / size.width, 0.5f)
                        translationX = geom.pull(geom.overshoot(position.value, rtl))
                        scaleX = 1f + jelly.floatValue
                    }
                    .drawWithCache {
                        val trackHeight = geom.trackHeight
                        val full = trackHeight / 2f
                        val inside = geom.insideCorner
                        val stopRadius = geom.stopSize / 2f
                        onDrawBehind {
                            val p01 = position.value.coerceIn(0f, 1f)
                            val k = press.value.coerceIn(0f, 1f)
                            val handleW = lerp(geom.handleWidth, geom.pressedHandleWidth, k)
                            val gap = geom.gap - (geom.handleWidth - handleW) / 2f
                            val cx = geom.handleCenter(position.value, rtl)
                            // 拉伸时轨道同步变矮，看起来体积不变
                            val th = trackHeight / (1f + jelly.floatValue * SliderJellyCross)
                            val top = (size.height - th) / 2f
                            val radius = th / 2f
                            // 激活段与未激活段在手柄两侧留出间隙，靠手柄一侧用小圆角
                            val activeStart = if (rtl) cx + handleW / 2f + gap else 0f
                            val activeEnd = if (rtl) size.width else cx - handleW / 2f - gap
                            val activeW = activeEnd - activeStart
                            if (activeW > 0f) {
                                translate(activeStart, top) {
                                    drawOutline(
                                        if (rtl) {
                                            activeCache.get(activeW, th, inside, radius)
                                        } else {
                                            activeCache.get(activeW, th, radius, inside)
                                        },
                                        colors.track(enabled, active = true),
                                    )
                                }
                            }
                            val inactiveStart = if (rtl) 0f else cx + handleW / 2f + gap
                            val inactiveEnd = if (rtl) cx - handleW / 2f - gap else size.width
                            val inactiveW = inactiveEnd - inactiveStart
                            if (inactiveW > 0f) {
                                translate(inactiveStart, top) {
                                    drawOutline(
                                        if (rtl) {
                                            inactiveCache.get(inactiveW, th, radius, inside)
                                        } else {
                                            inactiveCache.get(inactiveW, th, inside, radius)
                                        },
                                        colors.track(enabled, active = false),
                                    )
                                }
                            }
                            // 端部停点与步进刻度：手柄靠近时让位，颜色按所在侧分激活与未激活。
                            // 隐藏半径不随按压收窄变化，停在端点的手柄按住时停点不会突然冒出来
                            val cy = size.height / 2f
                            val hideHalf = geom.handleWidth / 2f + geom.gap + stopRadius
                            fun drawStop(x: Float, progress: Float) {
                                if (abs(x - cx) <= hideHalf) return
                                drawCircle(colors.stopIndicator(enabled, progress <= p01), stopRadius, Offset(x, cy))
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
                // 只有手柄参与横向运动模糊，overflow 让出模糊半径
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .mochiAxisBlur(overflow = SliderHandleBlurMax, radiusX = handleSpeed.blurRadius, radiusY = { 0.dp })
                        .drawBehind {
                            val k = press.value.coerceIn(0f, 1f)
                            val stretch = SliderHandleStretch * handleSpeed.rate()
                            val w = lerp(geom.handleWidth, geom.pressedHandleWidth, k) * (1f + stretch)
                            val h = geom.handleHeight * jellyCrossScale(stretch)
                            val cx = geom.handleCenter(position.value, rtl)
                            translate(cx - w / 2f, (size.height - h) / 2f) {
                                drawOutline(handleCache.capsule(w, h), colors.handle(enabled))
                            }
                        },
                )
            }
            // 值气泡：帧动画值都在子树里读，拖动中不带着整个组件重组
            M3SliderValueBubble(
                progress = { position.value },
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

/** 值气泡：不随轨道变形，横向跟着手柄（含越界拉伸），从手柄上方弹出。 */
@Composable
internal fun M3SliderValueBubble(
    progress: () -> Float,
    jelly: () -> Float,
    geom: SliderGeometry,
    rtl: Boolean,
    steps: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    bubble: Animatable<Float, AnimationVector1D>,
    colors: M3SliderColors,
    modifier: Modifier = Modifier,
) {
    val bubbleCache = remember { G2OutlineCache() }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }
    // 气泡藏起来时不跟着手柄逐帧重组：不可见期间文字保持不变
    val span = valueRange.endInclusive - valueRange.start
    val label = remember(steps, valueRange) {
        derivedStateOf {
            if (bubble.value <= 0f) {
                ""
            } else {
                (valueRange.start + quantize(progress().coerceIn(0f, 1f), steps) * span).sliderLabel()
            }
        }
    }
    Box(
        modifier
            .graphicsLayer {
                val bw = bubbleSize.width.toFloat()
                val x = geom.transformedHandleCenter(progress(), jelly(), rtl)
                translationX = (x - bw / 2f).coerceIn(0f, (geom.trackWidth - bw).coerceAtLeast(0f))
                alpha = bubble.value
                val s = SliderBubbleScaleFrom + (1f - SliderBubbleScaleFrom) * bubble.value
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(SliderBubblePivotX, SliderBubblePivotY)
            }
            .onSizeChanged { bubbleSize = it }
            .drawBehind {
                drawOutline(
                    bubbleCache.get(size.width, size.height, M3SliderDefaults.ValueIndicatorCornerRadius.toPx()),
                    colors.valueIndicatorContainer,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label.value,
            style = MochiTheme.textStyles.labelLarge.copy(color = colors.valueIndicatorContent),
            modifier = Modifier.padding(
                horizontal = M3SliderDefaults.ValueIndicatorHorizontalPadding,
                vertical = M3SliderDefaults.ValueIndicatorVerticalPadding,
            ),
        )
    }
}

/**
 * 按住手柄或轨道拖动的手势：手柄上相对跟手、轨道上直接跟到触点、点按轨道弹簧跳过去；
 * 松手不接过手速度，有步进刻度时才弹到最近的刻度；纵向越过阈值或事件被抢时交还外层。
 */
private fun Modifier.m3HandleDrag(
    rtl: Boolean,
    geom: SliderGeometry,
    position: MochiSpringState,
    steps: Int,
    scope: CoroutineScope,
    haptics: () -> MochiHaptics,
    currentValue: () -> Float,
    held: () -> Boolean,
    reduce: () -> Boolean,
    onHeldChange: (Boolean) -> Unit,
    onValue: (Float) -> Unit,
    onFinish: () -> Unit,
): Modifier = pointerInput(rtl, geom, steps) {
    val dirSign = if (rtl) -1f else 1f
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed) return@awaitEachGesture
        val hold = scope.launchHold(down.type) { onHeldChange(true) }
        val slop = viewConfiguration.touchSlop
        val downProgress = (down.position.x / geom.trackWidth).let { if (rtl) 1f - it else it }.coerceIn(0f, 1f)
        val hit = abs(down.position.x - geom.handleCenter(position.value, rtl)) <= geom.hitHalf
        val ticks = SliderTicks(steps)
        var dx = 0f
        var dy = 0f
        var dragged = false
        var canceled = false
        var released = false
        var tapped = false
        var dragBase = position.value
        // 最后一次跟手位置，松手结算读它：snapTo 是异步投递的，position.value 可能还停在上一个事件
        var dragTarget = dragBase
        var lastEmit = currentValue()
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
                        // 手柄上起拖相对跟手，不打断微调；轨道上起拖直接跟到手指当前所在的触点
                        if (hit) {
                            dx -= sign(dx) * slop
                            dragBase = position.value
                        } else {
                            dragBase = downProgress
                        }
                    }
                }
                if (dragged) {
                    // 消耗事件后外层不再响应点击；手柄逐事件跟手，步进刻度留到松手才吸附
                    change.consume()
                    val raw = dragBase + dx / geom.travel
                    val target = if (reduce()) raw.coerceIn(0f, 1f) else geom.dragProgress(raw)
                    dragTarget = target
                    scope.launch { position.snapTo(target) }
                    // 回调值始终落在刻度上
                    val quantized = quantize(target.coerceIn(0f, 1f), steps)
                    val changed = quantized != lastEmit
                    if (ticks.shouldTick(target, changed)) haptics().tick()
                    if (changed) {
                        lastEmit = quantized
                        onValue(quantized)
                    }
                }
            }
        } finally {
            hold?.cancel()
            onHeldChange(false)
            // 手势协程被取消（pointerInput 因宽度/方向/参数变化重启）或事件被抢：
            // 按写回值回弹；scope 不随手势取消，正常松手（released）与点按（未拖动）不进入
            if (dragged && !released) scope.settleSlider(position, currentValue(), reduce)
        }
        when {
            released && !canceled -> {
                // 松手结算：不接过手速度，手柄不会冲过手指停下的位置；
                // 有步进刻度时才弹到最近的刻度，拖出两端的弹回端点
                val target = quantize(dragTarget.coerceIn(0f, 1f), steps)
                if (target != lastEmit) {
                    lastEmit = target
                    onValue(target)
                }
                scope.settleSlider(position, target, reduce)
                onFinish()
                scope.reconcileSlider(position, currentValue, lastEmit, held, reduce)
            }

            tapped && !canceled && !hit -> {
                // 点按轨道：发射新值，手柄弹簧跳到触点
                val target = quantize(downProgress, steps)
                if (target != lastEmit) {
                    if (ticks.shouldTick(target, true)) haptics().tick()
                    lastEmit = target
                    onValue(target)
                }
                scope.settleSlider(position, target, reduce)
                onFinish()
                scope.reconcileSlider(position, currentValue, lastEmit, held, reduce)
            }

            tapped && !canceled -> onFinish()
        }
    }
}

/**
 * 显示按住的反馈。触摸时稍等片刻，手指只是划过滑块去滚动页面时，手柄和气泡就不会闪一下；鼠标按下立即显示。
 */
internal fun CoroutineScope.launchHold(type: PointerType, onHeld: () -> Unit): Job? {
    if (type == PointerType.Mouse) {
        onHeld()
        return null
    }
    return launch {
        val start = withFrameNanos { it }
        while (withFrameNanos { it } - start < SliderHoldDelayNanos) Unit
        onHeld()
    }
}

/** 让手柄弹到目标进度，关闭动画时直接到位。 */
internal fun CoroutineScope.settleSlider(position: MochiSpringState, target: Float, reduce: () -> Boolean) {
    launch {
        if (reduce()) {
            position.snapTo(target)
        } else {
            position.animateTo(target, SliderSlideSpring)
        }
    }
}

/** 乐观结算后的调和：几帧内回调没被写回说明被否决，弹回原值；期间再次按住则取消调和。 */
internal fun CoroutineScope.reconcileSlider(
    position: MochiSpringState,
    writtenBack: () -> Float,
    lastEmit: Float,
    held: () -> Boolean,
    reduce: () -> Boolean,
) {
    launch {
        repeat(SliderPendingWriteBackFrames) { withFrameNanos { } }
        val back = writtenBack()
        if (!held() && back != lastEmit) {
            if (reduce()) {
                position.snapTo(back)
            } else {
                position.animateTo(back, SliderSlideSpring)
            }
        }
    }
}

/**
 * 一次手势里的触感：步进滑块换了刻度才震；连续滑块只在到达两端时各震一次，离开端点后重新待命。
 */
internal class SliderTicks(steps: Int) {
    private val stepped = steps > 0
    private var lowArmed = true
    private var highArmed = true

    /** 手柄走到 [progress]（0..1 内，拖出两端时越界）时是否该震；[valueChanged] 表示发射值变了。 */
    fun shouldTick(progress: Float, valueChanged: Boolean): Boolean {
        if (stepped) return valueChanged
        if (progress.coerceIn(0f, 1f) > SliderEndRearm) lowArmed = true
        if (progress.coerceIn(0f, 1f) < 1f - SliderEndRearm) highArmed = true
        return when {
            progress <= 0f && lowArmed -> {
                lowArmed = false
                true
            }

            progress >= 1f && highArmed -> {
                highArmed = false
                true
            }

            else -> false
        }
    }
}

/** 按密度与实测宽度换算一次的像素几何（16dp 轨道、4×44dp 手柄，中心行程覆盖整条轨道）。 */
internal class SliderGeometry(density: Density, val trackWidth: Float) {
    val trackHeight: Float = with(density) { M3SliderDefaults.TrackHeight.toPx() }
    val handleWidth: Float = with(density) { M3SliderDefaults.HandleWidth.toPx() }
    val pressedHandleWidth: Float = with(density) { M3SliderDefaults.PressedHandleWidth.toPx() }
    val handleHeight: Float = with(density) { M3SliderDefaults.HandleHeight.toPx() }
    val gap: Float = with(density) { M3SliderDefaults.HandleGap.toPx() }
    val insideCorner: Float = with(density) { M3SliderDefaults.TrackInsideCornerRadius.toPx() }
    val stopSize: Float = with(density) { M3SliderDefaults.StopIndicatorSize.toPx() }

    /** 手柄和轨道最多被带出多远。 */
    private val maxPull: Float = with(density) { 14.dp.toPx() }

    /** 手柄越界后先贴近轨道边缘的距离，之后轨道才完全跟上。 */
    private val pullSlack: Float = with(density) { 0.3.dp.toPx() }

    /** 手柄命中窗口的一半：手柄半宽加一侧间隙。 */
    val hitHalf: Float = handleWidth / 2f + gap

    /** 进度 0..1 映射到整条轨道宽度。 */
    val travel: Float get() = trackWidth

    /** 手柄越过终点的距离，带方向（向右为正）。没有越界时为 0。 */
    fun overshoot(progress: Float, rtl: Boolean): Float {
        val over = ((progress - progress.coerceIn(0f, 1f)) * travel).coerceIn(-maxPull, maxPull)
        return if (rtl) -over else over
    }

    /** 轨道被带出的距离。越界的手柄先吃掉一点空隙，再逐渐把轨道带走，起步不会顿一下。 */
    fun pull(over: Float): Float = over * abs(over) / (abs(over) + pullSlack)

    /** 越界时轨道应拉长的比例，不论往哪边都为正。 */
    fun stretchFor(progress: Float): Float = abs(pull(overshoot(progress, false))) * SliderPullStretch / trackWidth

    /** 拉伸的锚点：被拉的那一头跟着手柄走，另一头保持不动。 */
    fun anchor(progress: Float, rtl: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        return trackWidth * (if (rtl) 1f - p else p)
    }

    /** 手柄中心在轨道自身坐标里的位置，轨道的移动和拉伸由外层统一施加。 */
    fun handleCenter(progress: Float, rtl: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        val base = trackWidth * (if (rtl) 1f - p else p)
        val over = overshoot(progress, rtl)
        return base + over - pull(over)
    }

    /** 手柄中心经越界拉伸后的实际屏幕位置（值气泡用，它不随轨道变形）。 */
    fun transformedHandleCenter(progress: Float, jelly: Float, rtl: Boolean): Float {
        val anchor = anchor(progress, rtl)
        val scale = 1f + jelly
        return anchor + (handleCenter(progress, rtl) - anchor) * scale + pull(overshoot(progress, rtl))
    }

    /** 手指拖到的进度换成手柄的进度：两端以内跟手，拖出去后越远越拉不动。 */
    fun dragProgress(raw: Float): Float {
        val inside = raw.coerceIn(0f, 1f)
        return inside + rubberBand((raw - inside) * travel, trackWidth, maxPull) / travel
    }
}

/** 步进量化：刻度把区间分成 steps + 1 等份，进度吸附到最近的一份。 */
internal fun quantize(progress: Float, steps: Int): Float {
    if (steps <= 0) return progress
    val intervals = steps + 1
    return (progress * intervals).roundToInt().coerceIn(0, intervals) / intervals.toFloat()
}

/**
 * 一只手柄的快慢：把绘制位置的帧间速度平滑成 0..1 的速率（0 为静止或低速，1 为最快）。
 * 拉长和运动模糊都由它决定，所以与滑动同时开始、同时停下。
 */
internal class SliderHandleSpeed(density: Density) {
    private val speedPx = mutableFloatStateOf(0f)
    private val minPx = with(density) { SliderRateMinSpeed.toPx() }
    private val fullPx = with(density) { SliderRateFullSpeed.toPx() }

    /** 速率，供绘制阶段逐帧读取。 */
    val rate: () -> Float = {
        val t = ((speedPx.floatValue - minPx) / (fullPx - minPx)).coerceIn(0f, 1f)
        t * t * (3f - 2f * t)
    }

    /** 横向运动模糊半径，供绘制阶段逐帧读取。 */
    val blurRadius: () -> Dp = { SliderHandleBlurMax * rate() }

    /** 手柄停住时清零。 */
    fun reset() {
        speedPx.floatValue = 0f
    }

    /** 逐帧更新：平滑升得快降得更快，与滚动速度模糊同一手感。 */
    fun track(movedPx: Float, dtSeconds: Float) {
        val inst = movedPx / dtSeconds
        val prev = speedPx.floatValue
        val tau = if (inst >= prev) SliderBlurSpeedTauUp else SliderBlurSpeedTauDown
        speedPx.floatValue = prev + (inst - prev) * (1f - exp(-dtSeconds / tau))
    }
}

/** 值气泡的文字：整数不带小数点，否则保留一位；跨零的小数不显示成 `-0.0`。 */
internal fun Float.sliderLabel(): String {
    // 很大的数 Float 会输出科学计数法，这个量级上它本来就只剩整数精度
    if (abs(this) >= 1e7f) return toLong().toString()
    val rounded = round(this)
    if (abs(this - rounded) < 1e-4f) return rounded.toInt().toString()
    val tenths = round(this * 10f) / 10f
    return if (tenths == 0f) "0" else tenths.toString()
}

/** 左右角半径不同的 G2 圆角段轮廓缓存（轨道激活段与未激活段各持有一个）。 */
internal class SegmentOutlineCache {
    private var width = -1f
    private var height = -1f
    private var left = -1f
    private var right = -1f
    private var outline: Outline? = null

    fun get(width: Float, height: Float, leftRadius: Float, rightRadius: Float): Outline {
        val cached = outline
        if (cached != null && width == this.width && height == this.height && leftRadius == left && rightRadius == right) return cached
        val lr = leftRadius.coerceIn(0f, minOf(width, height) / 2f)
        val rr = rightRadius.coerceIn(0f, minOf(width, height) / 2f)
        return MochiContinuity.createRoundedRectangleOutline(Size(width, height), lr, rr, rr, lr).also {
            this.width = width
            this.height = height
            this.left = leftRadius
            this.right = rightRadius
            outline = it
        }
    }
}

/** 值气泡的预留高度：文本行高加垂直内边距。 */
private val BubbleHeight: Dp = 28.dp

/** 组件总高：手柄高度加值气泡的预留高度（气泡底距与气泡高度）。 */
internal val SliderTotalHeight: Dp =
    M3SliderDefaults.HandleHeight + M3SliderDefaults.ValueIndicatorBottomSpace + BubbleHeight

/** 手柄跳到目标位置的弹簧：冲过终点一成多后弹回。只用于点按跳转、松手吸附刻度与外部写入，拖动松手不带过冲。 */
internal val SliderSlideSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.52f, stiffness = MochiMotions.stiffnessFor(0.36f), visibilityThreshold = 0.0005f)

/** 轨道被带出的距离里有多少变成拉长，其余是整体移动。 */
internal const val SliderPullStretch = 0.7f

/** 整条轨道软弹拉伸的快慢（秒）和阻尼，阻尼低所以停下前会多晃一下。 */
internal const val SliderJellyResponse = 0.32f
internal const val SliderJellyDamping = 0.38f

/** 横向拉长时高度收缩的程度，看起来体积不变。 */
internal const val SliderJellyCross = 0.8f

/** 滑得最快时手柄拉长的比例。 */
internal const val SliderHandleStretch = 0.14f

/** 手指按下多久才算按住。 */
internal const val SliderHoldDelayNanos = 100_000_000L

/** 乐观结算后等待回调写回的帧数，超时未写回视为否决。 */
internal const val SliderPendingWriteBackFrames = 8

/** 连续滑块离开端点多远（进度）后，再次到达端点才会重新震动。 */
internal const val SliderEndRearm = 0.001f

/** 手柄横向运动模糊的峰值半径。 */
internal val SliderHandleBlurMax: Dp = 3.dp

/** 低于这个速度（每秒）时手柄不拉长也不模糊。 */
internal val SliderRateMinSpeed: Dp = 24.dp

/** 达到这个速度（每秒）时拉长和模糊最明显。 */
internal val SliderRateFullSpeed: Dp = 240.dp

/** 手柄速度平滑的时间常数：变快时跟踪快。 */
internal const val SliderBlurSpeedTauUp = 0.022f

/** 手柄速度平滑的时间常数：变慢时衰减更快，停下立即清晰。 */
internal const val SliderBlurSpeedTauDown = 0.010f

/** 值气泡弹出与淡出的时长（AndroidView 版滑块标签动画数值）。 */
internal const val SliderBubbleEnterMillis = 83
internal const val SliderBubbleExitMillis = 117

/** 值气泡弹出时的起始缩放与轴心（AndroidView 版标签轴心：底部中心偏下）。 */
internal const val SliderBubbleScaleFrom = 0.6f
internal const val SliderBubblePivotX = 0.5f
internal const val SliderBubblePivotY = 1.2f
