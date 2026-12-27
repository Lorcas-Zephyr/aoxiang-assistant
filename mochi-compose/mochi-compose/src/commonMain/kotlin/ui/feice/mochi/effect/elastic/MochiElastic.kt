// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.elastic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion

/*
 * 形变（iOS 式弹性）：
 * - 橡皮筋：拖出边界时越远越拉不动（UIScrollView 公式），元素被拉过去并朝手指那侧拉长
 * - 跟手弹簧：每帧积分同一根弹簧，目标每帧都在变也连续跟手（不会像「目标一变就重启动画」那样卡住）
 * - 果冻：按速度沿运动方向拉长、横向收窄，回弹时速度反向就自然变成压扁
 */

// ───────────────────────── 橡皮筋 ─────────────────────────

/**
 * 把手指拖出边界的距离换算成元素实际移动的距离：刚拖出时几乎跟手，越远越拉不动。
 *
 * @param overshoot 超出边界的距离，可以为负数。
 * @param dimension 元素在这个方向上的尺寸。
 * @param max 最多移动多远，只会接近、不会达到。
 */
public fun rubberBand(overshoot: Float, dimension: Float, max: Float): Float {
    if (max <= 0f || dimension <= 0f || overshoot == 0f) return 0f
    val f = (1f - 1f / (abs(overshoot) * 0.55f / dimension + 1f)) * dimension
    return sign(overshoot) * f / (1f + f / max)
}

/**
 * 计算手指在 [bounds] 外时，元素应该被拉动多少。手指在里面或已经松开时返回 0。
 *
 * @param pointer 手指位置，与 [bounds] 使用相同的坐标。没有手指时传 `null`。
 * @param bounds 元素的范围。
 * @param max 每个方向最多移动多远。
 */
public fun rubberBandPull(pointer: Offset?, bounds: Rect, max: Float): Offset {
    if (pointer == null || bounds == Rect.Zero) return Offset.Zero
    val dx = when {
        pointer.x < bounds.left -> pointer.x - bounds.left
        pointer.x > bounds.right -> pointer.x - bounds.right
        else -> 0f
    }
    val dy = when {
        pointer.y < bounds.top -> pointer.y - bounds.top
        pointer.y > bounds.bottom -> pointer.y - bounds.bottom
        else -> 0f
    }
    return Offset(rubberBand(dx, bounds.width, max), rubberBand(dy, bounds.height, max))
}

/** 返回元素被拉动后的位置和大小：整体朝拉动方向移动并拉长，另一个方向略微变窄。 */
public fun Rect.rubberStretched(pull: Offset): Rect {
    var l = left + pull.x * 0.6f
    var r = right + pull.x * 0.6f
    var t = top + pull.y * 0.6f
    var b = bottom + pull.y * 0.6f
    if (pull.x > 0f) r += pull.x * 0.4f else l += pull.x * 0.4f
    if (pull.y > 0f) b += pull.y * 0.4f else t += pull.y * 0.4f
    val nx = abs(pull.y) * 0.08f
    val ny = abs(pull.x) * 0.08f
    return Rect(l + nx, t + ny, r - nx, b - ny)
}

// ───────────────────────── 跟手弹簧 ─────────────────────────

/**
 * 让一个点平滑跟随不断变化的位置，例如手指。位置和速度始终连续。
 *
 * @property response 跟上目标的快慢，单位为秒，越小越快。
 * @property dampingRatio 回弹程度。`1f` 不回弹，越小回弹越明显。
 */
@Stable
public class MochiFollowSpring(public var response: Float, public var dampingRatio: Float) {
    /** 最近一次积分或 [snapTo] 后的二维位置。 */
    public var value: Offset = Offset.Zero
        private set

    /** 当前速度，两个分量均以每秒位移计。 */
    public var velocity: Offset = Offset.Zero
        private set
    private var lastNanos = 0L

    /**
     * 立即跳到指定位置，不播放动画。
     *
     * @param v 目标位置。
     * @param resetClock 是否重新开始计时。停了一段时间后再继续跟随时传 `true`。
     */
    public fun snapTo(v: Offset, resetClock: Boolean = true) {
        value = v
        velocity = Offset.Zero
        if (resetClock) lastNanos = 0L
    }

    /** 接手手势速度，保留当前位移和时间基准。 */
    internal fun inheritVelocity(value: Offset) {
        if (value.x.isFinite() && value.y.isFinite()) velocity = value
    }

    /** 往 target 积分 dt 秒 */
    public fun step(target: Offset, dt: Float): Offset {
        val omega = (2f * PI.toFloat()) / response
        val zeta = dampingRatio
        var x = value
        var v = velocity
        val steps = (dt / (1f / 240f)).toInt().coerceAtLeast(1)
        val h = dt / steps
        repeat(steps) {
            val a = (target - x) * (omega * omega) - v * (2f * zeta * omega)
            v += a * h
            x += v * h
        }
        value = x
        velocity = v
        return x
    }

    /** 等下一帧，返回距上一帧的秒数（第一帧按 120Hz 算，最长按 20Hz 截断） */
    public suspend fun awaitFrameDelta(): Float = withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 120f else ((now - lastNanos) / 1e9f).coerceIn(0f, 1f / 20f)
        lastNanos = now
        dt
    }

    /** 等下一帧并往 target 积分一帧 */
    public suspend fun stepFrame(target: Offset): Offset = step(target, awaitFrameDelta())
}

// ───────────────────────── 橡皮筋状态 ─────────────────────────

/**
 * 让元素在手指拖出边界时跟着被拉动，松手后弹回。用 [rememberMochiRubberBandState] 创建，
 * 再把 [pull] 交给 [mochiRubberBand]。
 */
@Stable
public class MochiRubberBandState internal constructor(
    maxPull: Float,
    private val pointer: () -> Offset?,
    private val bounds: () -> Rect,
    private val adjust: (Offset) -> Offset,
    private val scope: CoroutineScope? = null,
) {
    /** 最多拉动多远，单位为像素。 */
    public var maxPull: Float by mutableStateOf(maxPull)

    /** 当前拉动的距离，单位为像素。 */
    public var pull: Offset by mutableStateOf(Offset.Zero)
        private set

    internal var reduceMotion: Boolean by mutableStateOf(false)

    private var job: Job? = null

    /** 手指位置对应的目标拉动量 */
    public val target: Offset get() = if (reduceMotion) Offset.Zero else adjust(rubberBandPull(pointer(), bounds(), maxPull))

    /** 惰性启动弹簧回弹协程：仅在拖出边界时运行，回正收敛后退出，静止态 0 协程、0 ApplyObserver */
    internal fun ensureRunning() {
        if (job?.isActive == true) return
        val s = scope ?: return
        var launched: Job? = null
        launched = s.launch {
            try {
                runUntilSettled()
            } finally {
                if (job === launched) job = null
            }
        }
        job = launched
    }

    private suspend fun runUntilSettled() {
        val spring = MochiFollowSpring(0.24f, 0.86f)
        spring.snapTo(pull)
        while (true) {
            if (reduceMotion || (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f) {
                spring.snapTo(Offset.Zero)
                pull = Offset.Zero
                return
            }
            val dt = spring.awaitFrameDelta()
            val t = target
            val back = t == Offset.Zero
            spring.response = if (back) 0.36f else 0.24f
            spring.dampingRatio = if (back) 0.7f else 0.86f
            val x = spring.step(t, dt)
            if ((x - t).getDistance() < 0.3f && spring.velocity.getDistance() < 5f) {
                if (back) {
                    spring.snapTo(Offset.Zero)
                    pull = Offset.Zero
                    return
                }
                spring.snapTo(t)
                pull = t
                snapshotFlow { target != t || reduceMotion }.first { it }
                continue
            }
            pull = x
        }
    }
}

/**
 * 创建并记住拖出边界时的弹性状态。[pointer] 和 [bounds] 必须使用相同的坐标，例如都用屏幕坐标。
 *
 * @param pointer 返回手指位置，没有按下时返回 `null`。
 * @param bounds 返回元素的范围。
 * @param maxPull 最多拉动多远。
 * @param adjust 对拉动距离再做调整，例如减小某个方向。
 */
@Composable
public fun rememberMochiRubberBandState(
    pointer: () -> Offset?,
    bounds: () -> Rect,
    maxPull: Dp = 72.dp,
    adjust: (Offset) -> Offset = { it },
): MochiRubberBandState {
    val max = with(LocalDensity.current) { maxPull.toPx() }
    val reduce = mochiReduceMotion()
    val scope = rememberCoroutineScope()
    val state = remember(scope) { MochiRubberBandState(max, pointer, bounds, adjust, scope) }
    state.maxPull = max
    state.reduceMotion = reduce
    val active by remember(state) { derivedStateOf { state.target != Offset.Zero || state.pull != Offset.Zero } }
    if (active) {
        SideEffect { state.ensureRunning() }
    }
    return state
}

/**
 * 让元素跟着 [state] 移动并拉长。
 *
 * @param state 用 [rememberMochiRubberBandState] 创建的状态。
 */
public fun Modifier.mochiRubberBand(state: MochiRubberBandState): Modifier = this then RubberBandElement(state)

private data class RubberBandElement(val state: MochiRubberBandState) : ModifierNodeElement<RubberBandNode>() {
    override fun create(): RubberBandNode = RubberBandNode(state)

    override fun update(node: RubberBandNode) {
        node.state = state
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiRubberBand"
    }
}

private class RubberBandNode(var state: MochiRubberBandState) :
    Modifier.Node(),
    LayoutModifierNode {
    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        val p = state.pull
        val w = size.width
        val h = size.height
        if (p == Offset.Zero || w <= 0f || h <= 0f) {
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
        } else {
            val r = Rect(0f, 0f, w, h).rubberStretched(p)
            transformOrigin = TransformOrigin(0f, 0f)
            translationX = r.left
            translationY = r.top
            scaleX = r.width / w
            scaleY = r.height / h
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        return layout(p.width, p.height) {
            if (state.pull == Offset.Zero || p.width <= 0 || p.height <= 0) {
                p.place(0, 0)
            } else {
                p.placeWithLayer(0, 0, layerBlock = layerBlock)
            }
        }
    }
}

// ───────────────────────── 果冻 ─────────────────────────

/** 按速度（单位：每秒移动「自身尺寸」的倍数）算拉伸量：正 = 沿运动方向拉长，负 = 压扁，已限幅 */
public fun jellyStretch(velocity: Float): Float = (velocity * 0.045f).coerceIn(-0.10f, 0.16f)

/** 元素沿一个方向拉长时，计算另一个方向应缩到多少，让整体看起来体积不变。 */
public fun jellyCrossScale(stretch: Float): Float = 1f / (1f + stretch * 0.6f)

/**
 * 让移动中的元素沿移动方向拉长，速度越快越明显。
 *
 * @param velocity 返回当前速度，单位为每秒移动自身长度的倍数，可以逐帧变化。
 * @param gel 拉长的程度。`0f` 表示不变形。
 * @param vertical 是否沿竖直方向移动。
 * @param origin 变形的中心点。
 */
public fun Modifier.mochiJelly(
    velocity: () -> Float,
    gel: Float = 0.6f,
    vertical: Boolean = true,
    origin: TransformOrigin = TransformOrigin.Center,
): Modifier = this then JellyElement(velocity, gel, vertical, origin)

private data class JellyElement(val velocity: () -> Float, val gel: Float, val vertical: Boolean, val origin: TransformOrigin) :
    ModifierNodeElement<JellyNode>() {
    override fun create(): JellyNode = JellyNode(velocity, gel, vertical, origin)

    override fun update(node: JellyNode) {
        node.velocity = velocity
        node.gel = gel
        node.vertical = vertical
        node.origin = origin
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiJelly"
        properties["gel"] = gel
        properties["vertical"] = vertical
    }
}

private class JellyNode(var velocity: () -> Float, var gel: Float, var vertical: Boolean, var origin: TransformOrigin) :
    Modifier.Node(),
    LayoutModifierNode {
    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        val s = if (gel == 0f) 0f else jellyStretch(velocity()) * gel
        transformOrigin = origin
        if (vertical) {
            scaleY = 1f + s
            scaleX = jellyCrossScale(s)
        } else {
            scaleX = 1f + s
            scaleY = jellyCrossScale(s)
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        return layout(p.width, p.height) {
            val s = if (gel == 0f) 0f else jellyStretch(velocity()) * gel
            if (abs(s) < 1e-4f) {
                p.place(0, 0)
            } else {
                p.placeWithLayer(0, 0, layerBlock = layerBlock)
            }
        }
    }
}
