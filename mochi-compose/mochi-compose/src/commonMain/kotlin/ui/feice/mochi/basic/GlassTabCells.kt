// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.shape.G2PathCache

/** 按 [left] / [width] 把各项排在底栏里（宽度可以每帧变，只重新布局）；每项是 [GlassTabCell] */
@Composable
internal fun GlassCells(
    items: ImmutableList<MochiTabItem>,
    tint: () -> Color,
    behavior: MochiTabBarBehavior,
    textOnly: Boolean,
    inline: Boolean,
    extras: FloatArray,
    colors: MochiTabBarColors,
    left: (Int) -> Float,
    width: (Int) -> Float,
    selectedness: (Int) -> Float,
    cellModifier: (Int) -> Modifier,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            items.forEachIndexed { i, item ->
                GlassTabCell(
                    item,
                    tint,
                    behavior,
                    textOnly,
                    inline,
                    extras[i],
                    { width(i) },
                    { selectedness(i) },
                    colors,
                    cellModifier(i),
                )
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val h = constraints.maxHeight
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val placeables = measurables.mapIndexed { i, m ->
            m.measure(Constraints.fixed(width(i).roundToInt().coerceAtLeast(0), h.coerceAtLeast(0)))
        }
        layout(constraints.maxWidth, h) {
            placeables.forEachIndexed { i, p ->
                val lx = left(i).roundToInt()
                val x = if (isRtl) constraints.maxWidth - lx - p.width else lx
                p.place(x, 0)
            }
        }
    }
}

@Composable
private fun GlassTabCell(
    item: MochiTabItem,
    tint: () -> Color,
    behavior: MochiTabBarBehavior,
    textOnly: Boolean,
    inline: Boolean,
    extra: Float,
    width: () -> Float,
    selectedness: () -> Float,
    colors: MochiTabBarColors,
    modifier: Modifier = Modifier,
) {
    val labelStyle = rememberTabLabelStyle(inline, textOnly = textOnly)
    if (textOnly) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BasicText(
                item.label,
                style = labelStyle,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
            MochiBadge(item.badge, badgeAnchor(item.badge), colors.badge, colors.onBadge)
        }
    } else {
        val icon = @Composable {
            Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                // iOS 26 玻璃底栏的图标选中、未选中都是实心的（SF Symbols 的 .fill），只靠颜色和选中块区分
                (item.selectedIcon ?: item.icon)(tint())
                MochiBadge(item.badge, badgeAnchor(item.badge), colors.badge, colors.onBadge)
            }
        }
        if (inline) {
            // 图标 + 右边的标签，整体在格子里居中；没选中时标签宽度是 0、图标居中
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                InlineTabCell(width = width, selectedness = selectedness, extra = extra, icon = icon) {
                    BasicText(
                        item.label,
                        style = labelStyle,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }
            }
        } else {
            // 只在选中时显示标签：没选中的图标在整格里居中，选中时往上让出标签的位置、标签模糊淡入（同纯色标签栏）
            val shift = if (behavior.showLabels && behavior.selectedLabelOnly) LabelShift else 0.dp
            val currentSelectedness by rememberUpdatedState(selectedness)
            val settledVisible by remember(shift) {
                derivedStateOf { shift <= 0.dp || currentSelectedness() >= 0.999f }
            }
            val settledHidden by remember(shift) {
                derivedStateOf { shift > 0.dp && currentSelectedness() <= 0.001f }
            }
            Column(
                modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (shift <= 0.dp || settledVisible) {
                    icon()
                } else if (settledHidden) {
                    Box(Modifier.offset(y = shift)) { icon() }
                } else {
                    Box(Modifier.graphicsLayer { translationY = shift.toPx() * (1f - currentSelectedness()) }) { icon() }
                }
                if (behavior.showLabels) {
                    val labelModifier = when {
                        shift <= 0.dp || settledVisible -> Modifier

                        settledHidden -> Modifier.drawWithContent {}

                        else ->
                            Modifier
                                .graphicsLayer {
                                    val s = currentSelectedness()
                                    mochiBlurAlpha(labelAlpha(s), labelBlur(s))
                                    translationY = shift.toPx() * (1f - s)
                                }
                                .mochiBlur { labelBlur(currentSelectedness()) }
                    }
                    BasicText(
                        item.label,
                        style = labelStyle,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                        modifier = labelModifier,
                    )
                }
            }
        }
    }
}

/**
 * 按压与透镜运动状态。
 *
 * 采用单槽帧驱动二阶弹簧解析积分（而非每次手势移动重新 `launch { Animatable.animateTo(...) }`）：
 * 在 120Hz/240Hz 触摸下，`Choreographer` 的输入阶段先于动画阶段执行，逐事件重启 `Animatable` 会导致每帧抢占
 * `mutatorMutex` 并把动画重置回首帧起点而黏滞；单槽帧循环仅更新连续目标并完整保留瞬时速度，零协程分配、零跟手迟滞。
 *
 * 弹簧参数（response 秒 / dampingRatio）：
 * - 按压进度 p：按下 0.20 / 0.88，松手 0.26 / 0.92
 * - 玻璃泡横纵外扩：按下 0.26 / 0.74（干脆饱满微弹），松手 0.26 / 0.92
 * - 玻璃泡位置：点选跳去手指下 0.40 / 0.85；手指拖动紧致跟手 0.10 / 0.86（首尾带 tanh 橡皮筋越界）；松手收敛回整数项 0.40 / 0.85
 * - 整条底栏：按下放大 0.30 / 0.64，拖动牵引 0.18 / 0.86，松手回正 0.44 / 0.63
 * - 玻璃泡拉伸：由玻璃泡瞬时移速驱动的欠阻尼弹簧 0.60 / 0.21
 * - 光斑：按下淡入 0.20 / 0.82；拖动放大到 2 倍 0.50 / 1.0、中心跟手 0.10 / 0.86；松手放大到 4 倍 0.63 / 0.90、淡出 0.65 / 0.87
 */
@Stable
internal class GlassTabState(private val scope: CoroutineScope, initial: Float) {
    private var posTarget = initial
    private var posVel = 0f
    private var posResp = PositionResponse
    private var posDamp = PositionDamping

    private var pressTarget = 0f
    private var pressVel = 0f
    private var pressResp = PressInResponse
    private var pressDamp = PressInDamping

    private var growTarget = 0f
    private var growVel = 0f
    private var growResp = GrowInResponse
    private var growDamp = GrowInDamping

    private var barTarget = 0f
    private var barVel = 0f
    private var barResp = BarInResponse
    private var barDamp = BarInDamping

    private var panTarget = 0f
    private var panVel = 0f
    private var panResp = PanInResponse
    private var panDamp = PanInDamping

    private var glowTarget = 0f
    private var glowVel = 0f
    private var glowResp = GlowInResponse
    private var glowDamp = GlowInDamping

    private var glowScaleTarget = 1f
    private var glowScaleVel = 0f
    private var glowScaleResp = GlowDragResponse
    private var glowScaleDamp = GlowDragDamping

    private var glowXTarget = 0f
    private var glowXVel = 0f

    private var stretchVel = 0f
    private var dragGlowStarted = false
    private var motionJob: Job? = null
    private val stepOut = FloatArray(2)

    var last = 0f
    var reduceMotion = false

    /** 一项有多宽（dp），把玻璃泡速度换成 dp/s */
    var unitDp = 1f
    var held by mutableStateOf(false)
        private set

    /** 拉伸量：被「玻璃泡速度（千 dp/s）」驱动 */
    var stretch by mutableFloatStateOf(0f)
        private set

    var value by mutableFloatStateOf(initial)
        private set
    var target by mutableFloatStateOf(initial)
        private set
    var pressProgress by mutableFloatStateOf(0f)
        private set
    var growProgress by mutableFloatStateOf(0f)
        private set
    var barProgress by mutableFloatStateOf(0f)
        private set
    var panValue by mutableFloatStateOf(0f)
        private set

    /** 光斑：强度、放大倍数、中心（底栏里的 x，px） */
    var glowProgress by mutableFloatStateOf(0f)
        private set
    var glowScale by mutableFloatStateOf(1f)
        private set
    var glowX by mutableFloatStateOf(0f)
        private set

    /** 当前玻璃泡横向运动速度（项 / 秒） */
    val velocity: Float get() = posVel

    fun press(index: Float, x: Float) {
        held = true
        dragGlowStarted = false
        val damped = dampEdgeIndex(index, last)
        target = damped
        posTarget = damped
        glowX = x
        glowXTarget = x
        glowXVel = 0f
        glowScale = 1f
        glowScaleTarget = 1f
        glowScaleVel = 0f
        if (reduceMotion) {
            cancelMotion()
            value = damped
            posVel = 0f
            pressProgress = 1f
            pressTarget = 1f
            pressVel = 0f
            growProgress = 1f
            growTarget = 1f
            growVel = 0f
            barProgress = 1f
            barTarget = 1f
            barVel = 0f
            panValue = 0f
            panTarget = 0f
            panVel = 0f
            glowProgress = 1f
            glowTarget = 1f
            glowVel = 0f
            stretch = 0f
            stretchVel = 0f
            return
        }
        glowTarget = 1f
        glowResp = GlowInResponse
        glowDamp = GlowInDamping
        pressTarget = 1f
        pressResp = PressInResponse
        pressDamp = PressInDamping
        growTarget = 1f
        growResp = GrowInResponse
        growDamp = GrowInDamping
        barTarget = 1f
        barResp = BarInResponse
        barDamp = BarInDamping
        panTarget = 0f
        panResp = PanInResponse
        panDamp = PanInDamping
        posResp = PositionResponse
        posDamp = PositionDamping
        ensureMotionLoop()
    }

    /** 拖动：玻璃泡紧致跟手（首尾带橡皮筋阻尼）；[dx] 是从按下处算起的横向距离（px） */
    fun drag(index: Float, dx: Float, x: Float) {
        val damped = dampEdgeIndex(index, last)
        target = damped
        posTarget = damped
        glowXTarget = x
        if (reduceMotion) {
            cancelMotion()
            value = damped
            posVel = 0f
            glowX = x
            glowXVel = 0f
            panValue = 0f
            panTarget = 0f
            panVel = 0f
            stretch = 0f
            stretchVel = 0f
            return
        }
        posResp = FollowResponse
        posDamp = FollowDamping
        if (!dragGlowStarted) {
            dragGlowStarted = true
            glowScaleTarget = 2f
            glowScaleResp = GlowDragResponse
            glowScaleDamp = GlowDragDamping
        }
        panTarget = dx
        panResp = PanInResponse
        panDamp = PanInDamping
        ensureMotionLoop()
    }

    /** 松手：严格收敛回 [0, last] 内的整数项，同时缩回玻璃泡 */
    fun release(index: Float) {
        held = false
        dragGlowStarted = false
        val maxIndex = last.roundToInt().coerceAtLeast(0)
        val settled = index.roundToInt().coerceIn(0, maxIndex).toFloat()
        target = settled
        posTarget = settled
        if (reduceMotion) {
            cancelMotion()
            value = settled
            posVel = 0f
            pressProgress = 0f
            pressTarget = 0f
            pressVel = 0f
            growProgress = 0f
            growTarget = 0f
            growVel = 0f
            barProgress = 0f
            barTarget = 0f
            barVel = 0f
            panValue = 0f
            panTarget = 0f
            panVel = 0f
            glowProgress = 0f
            glowTarget = 0f
            glowVel = 0f
            glowScale = 1f
            glowScaleTarget = 1f
            glowScaleVel = 0f
            stretch = 0f
            stretchVel = 0f
            return
        }
        pressTarget = 0f
        pressResp = PressOutResponse
        pressDamp = PressOutDamping
        growTarget = 0f
        growResp = PressOutResponse
        growDamp = PressOutDamping
        barTarget = 0f
        barResp = BarOutResponse
        barDamp = BarOutDamping
        panTarget = 0f
        panResp = BarOutResponse
        panDamp = BarOutDamping
        glowTarget = 0f
        glowResp = GlowOutResponse
        glowDamp = GlowOutDamping
        glowScaleTarget = 4f
        glowScaleResp = GlowSizeOutResponse
        glowScaleDamp = GlowSizeOutDamping
        posResp = PositionResponse
        posDamp = PositionDamping
        ensureMotionLoop()
    }

    /**
     * 不按下，直接滑过去。[velocity]（项 / 秒）不为 null 时从这个速度出发（左右拖页面松手，接着页面的速度走）。
     *
     * 横向是透镜的原生值 0.4 / 0.85（欠阻尼），页面是临界阻尼的 MochiMotionTokens.Page（0.42 / 1）：两者同时起步、
     * 时长相近，透镜到位时那一点过冲是原生的，保留，不为了和页面一致改成临界阻尼
     */
    fun slideTo(index: Float, velocity: Float? = null) {
        val clamped = index.coerceIn(0f, last.coerceAtLeast(0f))
        target = clamped
        posTarget = clamped
        if (reduceMotion) {
            cancelMotion()
            value = clamped
            posVel = 0f
            stretch = 0f
            stretchVel = 0f
            return
        }
        if (velocity != null) posVel = velocity
        posResp = PositionResponse
        posDamp = PositionDamping
        ensureMotionLoop()
    }

    /** 左右拖页面时跟着拖动进度平滑跟随，不鼓起 */
    fun follow(index: Float) {
        val damped = dampEdgeIndex(index, last)
        target = damped
        posTarget = damped
        if (reduceMotion) {
            cancelMotion()
            value = damped
            posVel = 0f
            stretch = 0f
            stretchVel = 0f
            return
        }
        posResp = PageFollowResponse
        posDamp = FollowDamping
        ensureMotionLoop()
    }

    private fun cancelMotion() {
        motionJob?.cancel()
        motionJob = null
    }

    private fun ensureMotionLoop() {
        if (motionJob?.isActive == true) return
        var launched: Job? = null
        launched = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                var prevNanos = withFrameNanos { it }
                var idleHoldFrames = 0
                while (!reduceMotion) {
                    val now = withFrameNanos { it }
                    val dt = ((now - prevNanos) / 1e9f).coerceIn(1e-4f, 0.05f)
                    prevNanos = now
                    if (stepFrame(dt)) {
                        idleHoldFrames = 0
                    } else if (!held || ++idleHoldFrames >= MaxIdleHoldFrames) {
                        break
                    }
                }
            } finally {
                if (motionJob === launched) motionJob = null
            }
        }
        if (launched.isActive) motionJob = launched
    }

    private fun stepFrame(dt: Float): Boolean {
        val prevPos = value
        var active = false

        if (stepSpring(value, posVel, posTarget, posResp, posDamp, dt, UnitThreshold, stepOut)) active = true
        if (value != stepOut[0]) value = stepOut[0]
        posVel = stepOut[1]

        if (stepSpring(pressProgress, pressVel, pressTarget, pressResp, pressDamp, dt, UnitThreshold, stepOut)) active = true
        if (pressProgress != stepOut[0]) pressProgress = stepOut[0]
        pressVel = stepOut[1]

        if (stepSpring(growProgress, growVel, growTarget, growResp, growDamp, dt, UnitThreshold, stepOut)) active = true
        if (growProgress != stepOut[0]) growProgress = stepOut[0]
        growVel = stepOut[1]

        if (stepSpring(barProgress, barVel, barTarget, barResp, barDamp, dt, UnitThreshold, stepOut)) active = true
        if (barProgress != stepOut[0]) barProgress = stepOut[0]
        barVel = stepOut[1]

        if (stepSpring(panValue, panVel, panTarget, panResp, panDamp, dt, PixelThreshold, stepOut)) active = true
        if (panValue != stepOut[0]) panValue = stepOut[0]
        panVel = stepOut[1]

        if (stepSpring(glowProgress, glowVel, glowTarget, glowResp, glowDamp, dt, UnitThreshold, stepOut)) active = true
        if (glowProgress != stepOut[0]) glowProgress = stepOut[0]
        glowVel = stepOut[1]

        if (stepSpring(glowScale, glowScaleVel, glowScaleTarget, glowScaleResp, glowScaleDamp, dt, UnitThreshold, stepOut)) active = true
        if (glowScale != stepOut[0]) glowScale = stepOut[0]
        glowScaleVel = stepOut[1]

        if (stepSpring(glowX, glowXVel, glowXTarget, FollowResponse, FollowDamping, dt, PixelThreshold, stepOut)) active = true
        if (glowX != stepOut[0]) glowX = stepOut[0]
        glowXVel = stepOut[1]

        val speed = abs(value - prevPos) * unitDp / dt / 1000f
        val stretchResp = if (!held && speed < 0.02f) StretchSettleResponse else StretchResponse
        val stretchDamp = if (!held && speed < 0.02f) StretchSettleDamping else StretchDamping
        if (stepSpring(stretch, stretchVel, speed, stretchResp, stretchDamp, dt, StretchThreshold, stepOut) || speed > 1e-3f) {
            active = true
        }
        if (stretch != stepOut[0]) stretch = stepOut[0]
        stretchVel = stepOut[1]

        return active
    }
}

/** 二阶谐振子闭合解析步进（质量 1），返回是否仍在运动，收敛时精确吸附到 [target] */
private fun stepSpring(
    current: Float,
    velocity: Float,
    target: Float,
    response: Float,
    dampingRatio: Float,
    dt: Float,
    threshold: Float,
    out: FloatArray,
): Boolean {
    val x0 = current - target
    if (x0 == 0f && velocity == 0f) {
        out[0] = target
        out[1] = 0f
        return false
    }
    val omega = 2f * PI.toFloat() / response
    val nextX: Float
    val nextV: Float
    if (dampingRatio < 0.9999f) {
        val zeta = dampingRatio.coerceAtLeast(0f)
        val omegaD = omega * sqrt(1f - zeta * zeta)
        val b = (velocity + zeta * omega * x0) / omegaD
        val env = exp(-zeta * omega * dt)
        val angle = omegaD * dt
        val c = cos(angle)
        val s = sin(angle)
        nextX = target + env * (x0 * c + b * s)
        nextV = env * ((b * omegaD - zeta * omega * x0) * c - (x0 * omegaD + zeta * omega * b) * s)
    } else {
        val b = velocity + omega * x0
        val env = exp(-omega * dt)
        val term = x0 + b * dt
        nextX = target + env * term
        nextV = env * (b - omega * term)
    }
    if (abs(nextX - target) <= threshold && abs(nextV) <= threshold * omega) {
        out[0] = target
        out[1] = 0f
        return false
    }
    out[0] = nextX
    out[1] = nextV
    return true
}

private const val UnitThreshold = 0.0005f
private const val PixelThreshold = 0.05f
private const val StretchThreshold = 0.0001f
private const val MaxIdleHoldFrames = 6

private const val PositionResponse = 0.40f
private const val PositionDamping = 0.85f
private const val FollowResponse = 0.10f
private const val FollowDamping = 0.86f
private const val PageFollowResponse = 0.16f

private const val PressInResponse = 0.20f
private const val PressInDamping = 0.88f
private const val PressOutResponse = 0.26f
private const val PressOutDamping = 0.92f
private const val GrowInResponse = 0.26f
private const val GrowInDamping = 0.74f

private const val BarInResponse = 0.30f
private const val BarInDamping = 0.64f
private const val BarOutResponse = 0.44f
private const val BarOutDamping = 0.63f
private const val PanInResponse = 0.18f
private const val PanInDamping = 0.86f

private const val GlowInResponse = 0.20f
private const val GlowInDamping = 0.82f
private const val GlowDragResponse = 0.50f
private const val GlowDragDamping = 1.0f
private const val GlowOutResponse = 0.65f
private const val GlowOutDamping = 0.87f
private const val GlowSizeOutResponse = 0.63f
private const val GlowSizeOutDamping = 0.90f

private const val StretchResponse = 0.60f
private const val StretchSettleResponse = 0.24f
private const val StretchSettleDamping = 0.85f

/** 按下时聚焦于当前玻璃泡内的标签放大比例（1 + 0.22p × focus），未选中邻居保持 1.0 稳定锚定 */
internal const val IconPressScale = 0.22f

/** 缓存一条平移过的连续曲率胶囊路径：尺寸和位置都没变时直接返回同一个 [Path]，零数组分配 */
internal class CapsuleClip {
    private val cache = G2PathCache()

    fun get(w: Float, h: Float, x: Float, y: Float): Path {
        val safeW = w.coerceAtLeast(0f)
        val safeH = h.coerceAtLeast(0f)
        return cache.get(Rect(x, y, x + safeW, y + safeH), minOf(safeW, safeH) / 2f, 1f)
    }
}
