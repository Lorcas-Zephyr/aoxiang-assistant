// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.parts.drawG2Capsule
import ui.feice.mochi.basic.parts.drawPillThumb
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.jellyStretch
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * [MochiSlider] 的颜色。
 *
 * @property activeTrack 已填充部分的颜色。
 * @property inactiveTrack 未填充部分的颜色。
 * @property thumb 圆钮的颜色。
 * @property thumbShadow 圆钮阴影的颜色。
 * @property tick 刻度的颜色。
 */
@Immutable
public data class MochiSliderColors(
    val activeTrack: Color,
    val inactiveTrack: Color,
    val thumb: Color,
    val thumbShadow: Color,
    val tick: Color,
)

/** 滑块的拇指尺寸、配色与吸附范围。 */
public object MochiSliderDefaults {
    /** 拇指宽度。刻度和两端都按它内缩半个拇指：第 i 个刻度在 ThumbWidth / 2 + i × (宽 − ThumbWidth) / 格数 */
    public val ThumbWidth: Dp = 38.dp

    /** 创建滑块的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        activeTrack: Color = MochiTheme.colorScheme.primary,
        inactiveTrack: Color = MochiDefaults.controlTrack(),
        thumb: Color = MochiDefaults.sliderThumb(),
        thumbShadow: Color = MochiTheme.colorScheme.shadow,
        tick: Color = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    ): MochiSliderColors = remember(activeTrack, inactiveTrack, thumb, thumbShadow, tick) {
        MochiSliderColors(activeTrack, inactiveTrack, thumb, thumbShadow, tick)
    }

    /** 拖出两端时整条滑块最多被拉长多少 */
    public val MaxStretch: Dp = 10.dp

    /** 离吸附点（detents）多近就吸住，按整条的比例 */
    public const val DetentPull: Float = 0.025f
}

/**
 * 左右拖动来调整一个连续的值，适合音量、亮度这类不需要精确数字的设置。
 * 需要准确的整数时用 [MochiStepper] 或 [MochiIntField]，只有几个固定档位时用 [MochiStepSlider]。
 *
 * 按住滑块任意位置都可以拖动，不会直接跳到手指处。上下滑动时仍然滚动页面。
 *
 * ```kotlin
 * var volume by rememberSaveable { mutableFloatStateOf(0.6f) }
 * MochiSlider(value = volume, onValueChange = { volume = it })
 * ```
 *
 * @param value 当前值，应在 [valueRange] 内。
 * @param onValueChange 拖动时持续调用。
 * @param valueRange 数值范围。
 * @param steps 两端之间的停顿点数量。`0` 表示可以停在任意位置。
 * @param origin 从哪个值开始填充，用于有正负的调节，例如从 0 向两侧填充。传 `null` 时从最小值开始。
 * @param detents 需要特别标出的值，拖到附近会轻轻吸住。只在 [steps] 为 `0` 时有效。
 * @param onValueChangeFinished 手指松开后调用。保存设置等较慢的操作放在这里。
 * @param gel 圆钮移动时拉长的程度。`0f` 表示不变形。
 * @param hapticProfile 到达两端和经过刻度时的震动方式。
 */
@Composable
public fun MochiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    origin: Float? = null,
    detents: List<Float> = emptyList(),
    onValueChangeFinished: (() -> Unit)? = null,
    colors: MochiSliderColors = MochiSliderDefaults.colors(),
    gel: Float = 0.6f,
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    val zeroSpan = valueRange.start.isNaN() || valueRange.endInclusive.isNaN() || valueRange.endInclusive <= valueRange.start
    val safeStart = if (valueRange.start.isNaN()) 0f else valueRange.start
    val safeRange = if (zeroSpan) safeStart..safeStart else valueRange
    val span = if (zeroSpan) 1f else valueRange.endInclusive - valueRange.start
    val cleanValue = when {
        zeroSpan -> safeStart
        value.isNaN() -> safeStart
        else -> value.coerceIn(valueRange.start, valueRange.endInclusive)
    }
    val host = LocalMochiHostControls.current
    if (host != null && origin == null && detents.isEmpty() && !zeroSpan && span.isFinite() &&
        gel == 0.6f && hapticProfile == MochiHapticProfile.IosLike
    ) {
        val defaults = MochiSliderDefaults.colors()
        if (colors.thumbShadow == defaults.thumbShadow) {
            host.Slider(
                value = cleanValue,
                onValueChange = onValueChange,
                modifier = modifier,
                enabled = enabled,
                valueRange = valueRange,
                steps = steps.coerceAtLeast(0),
                onValueChangeFinished = onValueChangeFinished,
                colors = colors.takeUnless { it == defaults },
            )
            return
        }
    }
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = mochiReduceMotion()
    val haptics = rememberMochiHaptics(hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val rawFraction = if (zeroSpan) 0f else (cleanValue - valueRange.start) / span
    val fraction = if (rawFraction.isNaN()) 0f else rawFraction.coerceIn(0f, 1f)
    val state = remember { SliderState(fraction) }
    val currentFraction by rememberUpdatedState(fraction)
    val currentZeroSpan by rememberUpdatedState(zeroSpan)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val range by rememberUpdatedState(valueRange)
    val currentSteps by rememberUpdatedState(steps)
    val originFraction = origin?.takeUnless(Float::isNaN)?.let {
        if (zeroSpan) {
            0f
        } else {
            val of = (it - valueRange.start) / span
            if (of.isNaN()) 0f else of.coerceIn(0f, 1f)
        }
    }
    val currentOrigin by rememberUpdatedState(originFraction)
    val detentFractions = remember(detents, valueRange) {
        if (detents.isEmpty() || zeroSpan) {
            emptyList()
        } else {
            detents.mapNotNull { d ->
                if (d.isNaN()) {
                    null
                } else {
                    val df = (d - valueRange.start) / span
                    if (df.isNaN()) null else df.coerceIn(0f, 1f)
                }
            }
        }
    }
    val currentDetents by rememberUpdatedState(detentFractions)
    val glowSpec = MochiGlowDefaults.spec()
    val currentGlowSpec by rememberUpdatedState(glowSpec)
    val scope = rememberCoroutineScope()
    val shadows = MochiTheme.shadows
    val dark = MochiTheme.colorScheme.isDark

    SideEffect {
        state.targetFraction = fraction
        state.reduceMotion = reduce
        state.glow?.spec = glowSpec
        val pressTarget = if (state.held) 1f else 0f
        val stretchTarget = if (state.dragging) state.over else 0f
        if ((state.pos != fraction || state.press != pressTarget || state.stretch != stretchTarget) && !state.isRunning) {
            state.ensureRunning(scope)
        }
    }

    fun snap(f: Float): Float {
        if (f.isNaN()) return 0f
        val n = currentSteps
        if (n <= 0) return currentDetents.firstOrNull { abs(it - f) < MochiSliderDefaults.DetentPull } ?: f
        val k = n + 1
        return (f * k).roundToInt() / k.toFloat()
    }

    with(density) {
        val thumbW = MochiSliderDefaults.ThumbWidth.toPx()
        val thumbH = 24.dp.toPx()
        val trackH = 6.dp.toPx()
        val maxStretch = MochiSliderDefaults.MaxStretch.toPx()
        androidx.compose.foundation.layout.Box(
            modifier
                .fillMaxWidth()
                // 外观不变，可点区域按 iOS 的 44
                .height(44.dp)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(cleanValue, safeRange, steps.coerceAtLeast(0))
                    if (!enabled || zeroSpan) {
                        disabled()
                    } else {
                        setProgress { v ->
                            val r = range
                            val length = r.endInclusive - r.start
                            if (!v.isFinite() || !length.isFinite() || length <= 0f) return@setProgress false
                            val requested = v.coerceIn(r.start, r.endInclusive)
                            val next = if (currentSteps <= 0 && currentDetents.isEmpty()) {
                                requested
                            } else {
                                (r.start + snap((requested - r.start) / length) * length).coerceIn(r.start, r.endInclusive)
                            }
                            if (cleanValue == next) return@setProgress false
                            currentOnChange(next)
                            currentOnFinished?.invoke()
                            true
                        }
                    }
                }
                .pointerInput(enabled, rtl) {
                    if (!enabled) return@pointerInput
                    val dirSign = if (rtl) -1f else 1f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // 每次手势开始读取最新宽度，避免屏幕旋转或容器缩放后按旧 travel 拖拽失控
                        val travel = (size.width - thumbW).coerceAtLeast(1f)
                        state.held = true
                        state.ensureRunning(scope)
                        val glow = state.obtainGlow(currentGlowSpec, scope)
                        val r = MochiGlowDefaults.radius(Size(thumbW, thumbH), this@pointerInput)
                        scope.launch { glow.press(down.position, r) }
                        var raw = currentFraction
                        var prevClamped = raw.coerceIn(0f, 1f)
                        val initDetents = currentDetents
                        var activeDetentIndex = if (currentSteps <= 0 && initDetents.isNotEmpty()) {
                            initDetents.indices
                                .minByOrNull { abs(initDetents[it] - prevClamped) }
                                ?.takeIf { abs(initDetents[it] - prevClamped) <= MochiSliderDefaults.DetentPull } ?: -1
                        } else {
                            -1
                        }
                        var last = snap(raw)
                        var lastStepIdx = if (currentSteps > 0) (prevClamped * (currentSteps + 1)).roundToInt() else -1
                        var lowBoundaryArmed = last > SliderBoundaryRearmLow
                        var highBoundaryArmed = last < SliderBoundaryRearmHigh
                        var startedDrag = false
                        try {
                            // 任意方向越过触摸阈值、且偏横向（横向位移不小于竖向）就接手，斜着拖也抓得住；
                            // 偏竖向时不消费，交给外面的滚动接手（它一消费，这里就取消）
                            val drag = awaitTouchSlopOrCancellation(down.id) { c, over ->
                                if (abs(over.x) >= abs(over.y)) {
                                    c.consume()
                                    raw += over.x * dirSign / travel
                                }
                            }
                            if (drag != null) {
                                startedDrag = true
                                state.dragging = true
                                fun apply(newRaw: Float) {
                                    raw = newRaw
                                    val c = raw.coerceIn(0f, 1f)
                                    val nextOver = rubberBand((raw - c) * dirSign * travel, size.width.toFloat(), maxStretch)
                                    if (state.over != nextOver) {
                                        state.over = nextOver
                                        state.ensureRunning(scope)
                                    }
                                    if (currentZeroSpan) {
                                        prevClamped = c
                                        return
                                    }
                                    val curRange = range
                                    val badRange = curRange.start.isNaN() ||
                                        curRange.endInclusive.isNaN() ||
                                        curRange.endInclusive <= curRange.start
                                    if (badRange) {
                                        prevClamped = c
                                        return
                                    }

                                    val n = currentSteps
                                    val f: Float
                                    if (n > 0) {
                                        val k = n + 1
                                        val stepIdx = (c * k).roundToInt().coerceIn(0, k)
                                        f = stepIdx / k.toFloat()
                                        if (stepIdx != lastStepIdx) {
                                            lastStepIdx = stepIdx
                                            currentHaptics.tick()
                                        }
                                    } else {
                                        val dets = currentDetents
                                        var detentEventFired = false
                                        if (activeDetentIndex in dets.indices) {
                                            val curDetent = dets[activeDetentIndex]
                                            if (abs(c - curDetent) > SliderDetentPullOut) {
                                                val nextIdx = dets.indices
                                                    .minByOrNull { abs(dets[it] - c) }
                                                    ?.takeIf { abs(dets[it] - c) <= MochiSliderDefaults.DetentPull } ?: -1
                                                activeDetentIndex = nextIdx
                                                if (nextIdx >= 0) {
                                                    val nextVal = dets[nextIdx]
                                                    if (nextVal > 0.001f && nextVal < 0.999f) {
                                                        currentHaptics.tick()
                                                        detentEventFired = true
                                                    }
                                                }
                                            }
                                        } else if (dets.isNotEmpty()) {
                                            val snapIdx = dets.indices
                                                .minByOrNull { abs(dets[it] - c) }
                                                ?.takeIf { abs(dets[it] - c) <= MochiSliderDefaults.DetentPull } ?: -1
                                            if (snapIdx >= 0) {
                                                activeDetentIndex = snapIdx
                                                val dVal = dets[snapIdx]
                                                if (dVal > 0.001f && dVal < 0.999f) {
                                                    currentHaptics.tick()
                                                    detentEventFired = true
                                                }
                                            } else if (dets.any { d -> d > 0.001f && d < 0.999f && (prevClamped - d) * (c - d) < 0f }) {
                                                currentHaptics.tick()
                                                detentEventFired = true
                                            }
                                        }
                                        f = if (activeDetentIndex in dets.indices) dets[activeDetentIndex] else c

                                        if (f > SliderBoundaryRearmLow) lowBoundaryArmed = true
                                        if (f < SliderBoundaryRearmHigh) highBoundaryArmed = true
                                        var boundaryEventFired = false
                                        if (f <= 0f && lowBoundaryArmed) {
                                            lowBoundaryArmed = false
                                            currentHaptics.tick()
                                            boundaryEventFired = true
                                        } else if (f >= 1f && highBoundaryArmed) {
                                            highBoundaryArmed = false
                                            currentHaptics.tick()
                                            boundaryEventFired = true
                                        }

                                        val o = currentOrigin
                                        if (o != null && o > 0.001f && o < 0.999f && !boundaryEventFired && !detentEventFired) {
                                            val crossOrigin = f != last && ((f == o && last != o) || (f - o) * (last - o) < 0f)
                                            if (crossOrigin) {
                                                currentHaptics.tick()
                                            }
                                        }
                                    }

                                    prevClamped = c
                                    if (f != last) {
                                        last = f
                                        currentOnChange(curRange.start + f * (curRange.endInclusive - curRange.start))
                                    }
                                }
                                apply(raw)
                                glow.moveTo(drag.position)
                                // 接手后只看横向位移，手指上下漂移不影响
                                drag(drag.id) { c ->
                                    apply(raw + (c.position.x - c.previousPosition.x) * dirSign / travel)
                                    glow.moveTo(c.position)
                                    c.consume()
                                }
                            }
                        } finally {
                            state.held = false
                            state.dragging = false
                            state.over = 0f
                            state.ensureRunning(scope)
                            glow.markReleased()
                            scope.launch { glow.release() }
                            if (startedDrag) currentOnFinished?.invoke()
                        }
                    }
                }
                .drawBehind {
                    val alpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
                    val travel = (size.width - thumbW).coerceAtLeast(1f)
                    val cy = size.height / 2f
                    val isRtl = layoutDirection == LayoutDirection.Rtl
                    // 拖出两端：整条朝那一侧被拉长（拉长量是平滑过的 stretch）
                    val st = state.stretch
                    val left = thumbW / 2f + if (st < 0f) st else 0f
                    val right = size.width - thumbW / 2f + if (st > 0f) st else 0f
                    val k = state.press
                    val th = trackH * lerp(1f, 1.35f, k)
                    val f = state.pos.coerceIn(0f, 1f)
                    val tx = if (isRtl) right - (right - left) * f else left + (right - left) * f
                    // 轨道铺满整个宽度（两端和上下文字对齐），拇指在两端时正好贴着轨道端点，和 iOS 一样
                    val trackL = left - thumbW / 2f
                    val trackR = right + thumbW / 2f
                    drawG2Capsule(state.obtainInactivePath(), Rect(trackL, cy - th / 2f, trackR, cy + th / 2f), colors.inactiveTrack, alpha)
                    val originX = when {
                        originFraction == null -> 0f
                        isRtl -> right - (right - left) * originFraction
                        else -> left + (right - left) * originFraction
                    }
                    if (originFraction == null) {
                        val activeRect = if (isRtl) {
                            Rect(tx - th / 2f, cy - th / 2f, trackR, cy + th / 2f)
                        } else {
                            Rect(trackL, cy - th / 2f, tx + th / 2f, cy + th / 2f)
                        }
                        drawG2Capsule(state.obtainActivePath(), activeRect, colors.activeTrack, alpha)
                    } else {
                        // 从原点往拇指那边填；原点处画一个小刻度
                        val l = min(originX, tx) - th / 2f
                        val r = max(originX, tx) + th / 2f
                        drawG2Capsule(state.obtainActivePath(), Rect(l, cy - th / 2f, r, cy + th / 2f), colors.activeTrack, alpha)
                    }
                    if (originFraction != null || detentFractions.isNotEmpty()) {
                        val tickHalfW = 1.dp.toPx()
                        val tickHalfH = th / 2f + 3.dp.toPx()
                        val tickSize = Size(tickHalfW * 2f, tickHalfH * 2f)
                        val tickPath = state.obtainTickPath()
                        val y = cy - tickHalfH
                        if (originFraction != null) {
                            drawG2Capsule(tickPath, Offset(originX - tickHalfW, y), tickSize, colors.tick, alpha)
                        }
                        for (i in detentFractions.indices) {
                            val d = detentFractions[i]
                            val dx = if (isRtl) right - (right - left) * d else left + (right - left) * d
                            drawG2Capsule(tickPath, Offset(dx - tickHalfW, y), tickSize, colors.tick, alpha)
                        }
                    }
                    if (steps > 0) {
                        val n = steps + 1
                        for (i in 0..n) {
                            val x = left + (right - left) * i / n
                            drawCircle(colors.tick, 1.5.dp.toPx(), Offset(x, cy), alpha = alpha)
                        }
                    }
                    // 拇指：按下放大；快速拖动沿运动方向拉长；拉出两端时被压扁一点
                    val s = jellyStretch(state.vel * travel / thumbW) * gel
                    val squash = (abs(st) / maxStretch).coerceIn(0f, 1f) * 0.12f
                    val w = thumbW * lerp(1f, 1.2f, k) * (1f + abs(s)) * (1f - squash)
                    val h = thumbH * lerp(1f, 1.25f, k) * jellyCrossScale(abs(s)) * (1f + squash * 0.6f)
                    val rect = Rect(tx - w / 2f, cy - h / 2f, tx + w / 2f, cy + h / 2f)
                    drawPillThumb(
                        rect,
                        colors.thumb.copy(alpha = colors.thumb.alpha * alpha),
                        colors.thumbShadow,
                        k,
                        shadows,
                        state.glow,
                        state.obtainThumbPath(),
                        dark = dark,
                    )
                },
        )
    }
}

/** 拇指显示位置（弹簧跟着值走）、按压程度、两端的拉伸；静止时零常驻协程与 Snapshot Observer */
@Stable
private class SliderState(initial: Float) {
    var pos by mutableFloatStateOf(initial)
        private set
    var vel by mutableFloatStateOf(0f)
        private set
    var press by mutableFloatStateOf(0f)
        private set

    /** 平滑后的两端拉伸（px，负 = 往左） */
    var stretch by mutableFloatStateOf(0f)
        private set
    var targetFraction: Float = initial
    var held = false
    var dragging = false
    var reduceMotion = false
    var glow: MochiGlowState? by mutableStateOf(null)
        private set
    private var tickPathCache: G2PathCache? = null
    private var thumbPathCache: G2PathCache? = null
    private var inactivePathCache: G2PathCache? = null
    private var activePathCache: G2PathCache? = null

    fun obtainGlow(spec: MochiGlowSpec, scope: CoroutineScope): MochiGlowState {
        val existing = glow
        if (existing != null) {
            existing.spec = spec
            return existing
        }
        return MochiGlowState(spec, pointer = null, followScope = scope).also { glow = it }
    }

    fun obtainTickPath(): G2PathCache = tickPathCache ?: G2PathCache().also { tickPathCache = it }

    fun obtainThumbPath(): G2PathCache = thumbPathCache ?: G2PathCache().also { thumbPathCache = it }

    fun obtainInactivePath(): G2PathCache = inactivePathCache ?: G2PathCache().also { inactivePathCache = it }

    fun obtainActivePath(): G2PathCache = activePathCache ?: G2PathCache().also { activePathCache = it }

    /** 手指拉出两端的量（px，过了橡皮筋） */
    var over = 0f

    private var loop: Job? = null
    val isRunning: Boolean get() = loop?.isActive == true

    fun ensureRunning(scope: CoroutineScope) {
        if (loop?.isActive == true) return
        loop = scope.launch { runLoop() }
    }

    private suspend fun runLoop() {
        val spring = MochiFollowSpring(0.2f, 0.82f)
        val pressSpring = MochiFollowSpring(0.24f, 0.7f)
        val stretchSpring = MochiFollowSpring(0.26f, 0.62f)
        spring.snapTo(Offset(pos, 0f))
        pressSpring.snapTo(Offset(press, 0f))
        stretchSpring.snapTo(Offset(stretch, 0f))
        while (true) {
            val t = targetFraction
            val pressTarget = if (held) 1f else 0f
            val stretchTarget = if (dragging) over else 0f
            if (reduceMotion) {
                pos = t
                vel = 0f
                press = pressTarget
                stretch = 0f
                spring.snapTo(Offset(t, 0f))
                pressSpring.snapTo(Offset(press, 0f))
                stretchSpring.snapTo(Offset.Zero)
                break
            }
            if (abs(pos - t) < 0.0002f && abs(spring.velocity.x) < 0.005f &&
                abs(press - pressTarget) < 0.001f && abs(pressSpring.velocity.x) < 0.01f &&
                abs(stretch - stretchTarget) < 0.1f && abs(stretchSpring.velocity.x) < 1f
            ) {
                pos = t
                vel = 0f
                press = pressTarget
                stretch = stretchTarget
                spring.snapTo(Offset(t, 0f))
                pressSpring.snapTo(Offset(pressTarget, 0f))
                stretchSpring.snapTo(Offset(stretchTarget, 0f))
                break
            }
            val dt = spring.awaitFrameDelta()
            // 拖动时拇指几乎贴着值走（只留一点点跟随，给果冻用）
            spring.response = if (dragging) 0.08f else 0.2f
            pos = spring.step(Offset(t, 0f), dt).x
            vel = spring.velocity.x
            press = pressSpring.step(Offset(pressTarget, 0f), dt).x.coerceAtLeast(0f)
            stretch = stretchSpring.step(Offset(stretchTarget, 0f), dt).x
        }
    }
}

private const val SliderDetentPullOut = 0.033f
private const val SliderBoundaryRearmLow = 0.02f
private const val SliderBoundaryRearmHigh = 0.98f
