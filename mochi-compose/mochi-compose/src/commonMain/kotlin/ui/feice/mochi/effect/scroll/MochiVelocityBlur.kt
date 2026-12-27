// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.scroll

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.effect.content.AxisBlurNode
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.smoothstep

/** 速度感应运动模糊默认参数。 */
public object MochiVelocityBlurDefaults {
    /** 高速滚动时的最大单轴模糊半径。 */
    public val MaxBlur: Dp = 6.dp

    /** 慢速跟手阅读不触发模糊的速度死区（每秒 dp）。 */
    public val DeadZoneVelocity: Dp = 650.dp

    /** 达到满档运动模糊的速度（每秒 dp）。 */
    public val FullBlurVelocity: Dp = 3600.dp
}

/**
 * 列表速度感应运动模糊：快速甩动超过死区时沿滚动轴施加动态模糊，手指按停或减速立即恢复清晰。
 *
 * @param state 懒加载列表滚动状态
 * @param orientation 滚动轴向
 * @param enabled 是否启用运动模糊
 * @param maxBlur 峰值模糊半径
 * @param deadZoneVelocity 触发模糊的最小线速度（每秒 dp）
 * @param fullBlurVelocity 达到最大模糊半径的线速度（每秒 dp）
 */
public fun Modifier.mochiVelocityBlur(
    state: LazyListState,
    orientation: Orientation = Orientation.Vertical,
    enabled: Boolean = true,
    maxBlur: Dp = MochiVelocityBlurDefaults.MaxBlur,
    deadZoneVelocity: Dp = MochiVelocityBlurDefaults.DeadZoneVelocity,
    fullBlurVelocity: Dp = MochiVelocityBlurDefaults.FullBlurVelocity,
): Modifier = this then LazyVelocityBlurElement(state, orientation, enabled, maxBlur, deadZoneVelocity, fullBlurVelocity)

/**
 * 用于 `verticalScroll` 和 `horizontalScroll`，滚得越快内容越模糊，停下后恢复清晰。
 *
 * @param state 容器的滚动状态。
 * @param orientation 滚动方向。
 * @param enabled 是否启用。
 * @param maxBlur 最大模糊半径。
 * @param deadZoneVelocity 每秒移动低于这个距离时不模糊。
 * @param fullBlurVelocity 每秒移动达到这个距离时使用最大模糊。
 */
public fun Modifier.mochiVelocityBlur(
    state: ScrollState,
    orientation: Orientation = Orientation.Vertical,
    enabled: Boolean = true,
    maxBlur: Dp = MochiVelocityBlurDefaults.MaxBlur,
    deadZoneVelocity: Dp = MochiVelocityBlurDefaults.DeadZoneVelocity,
    fullBlurVelocity: Dp = MochiVelocityBlurDefaults.FullBlurVelocity,
): Modifier = this then ScrollVelocityBlurElement(state, orientation, enabled, maxBlur, deadZoneVelocity, fullBlurVelocity)

/**
 * 根据传入的速度让内容模糊，用于自定义的拖动和动画。
 *
 * @param velocityPxPerSec 返回当前速度，单位为每秒像素数，可以逐帧变化。
 * @param enabled 是否启用。
 * @param maxBlur 最大模糊半径。
 * @param deadZoneVelocity 每秒移动低于这个距离时不模糊。
 * @param fullBlurVelocity 每秒移动达到这个距离时使用最大模糊。
 */
public fun Modifier.mochiVelocityBlur(
    velocityPxPerSec: () -> Offset,
    enabled: Boolean = true,
    maxBlur: Dp = MochiVelocityBlurDefaults.MaxBlur,
    deadZoneVelocity: Dp = MochiVelocityBlurDefaults.DeadZoneVelocity,
    fullBlurVelocity: Dp = MochiVelocityBlurDefaults.FullBlurVelocity,
): Modifier = this then DirectVelocityBlurElement(velocityPxPerSec, enabled, maxBlur, deadZoneVelocity, fullBlurVelocity)

private fun mapVelocityToBlur(speedPx: Float, density: Float, maxBlur: Dp, deadZone: Dp, fullVelocity: Dp): Dp {
    val deadPx = deadZone.value * density
    val fullPx = (fullVelocity.value * density).coerceAtLeast(deadPx + 1f)
    if (speedPx <= deadPx) return 0.dp
    val t = smoothstep(deadPx, fullPx, speedPx)
    return maxBlur * t
}

private data class DirectVelocityBlurElement(
    val velocityPxPerSec: () -> Offset,
    val enabled: Boolean,
    val maxBlur: Dp,
    val deadZone: Dp,
    val fullVelocity: Dp,
) : ModifierNodeElement<DirectVelocityBlurNode>() {
    override fun create(): DirectVelocityBlurNode = DirectVelocityBlurNode(velocityPxPerSec, enabled, maxBlur, deadZone, fullVelocity)

    override fun update(node: DirectVelocityBlurNode) {
        node.velocityPxPerSec = velocityPxPerSec
        node.enabled = enabled
        node.maxBlur = maxBlur
        node.deadZone = deadZone
        node.fullVelocity = fullVelocity
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiVelocityBlur"
        properties["enabled"] = enabled
        properties["maxBlur"] = maxBlur
    }
}

private class DirectVelocityBlurNode(
    var velocityPxPerSec: () -> Offset,
    var enabled: Boolean,
    var maxBlur: Dp,
    var deadZone: Dp,
    var fullVelocity: Dp,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {
    private var reduceMotion: Boolean = false

    init {
        delegate(AxisBlurNode(::rx, ::ry, 0.dp))
    }

    override fun onAttach() {
        syncReduceMotion()
    }

    override fun onObservedReadsChanged() {
        syncReduceMotion()
    }

    private fun syncReduceMotion() {
        observeReads {
            reduceMotion = isReduceMotion()
        }
    }

    private fun rx(): Dp = axisBlur(horizontal = true)
    private fun ry(): Dp = axisBlur(horizontal = false)

    private fun axisBlur(horizontal: Boolean): Dp {
        if (!enabled || reduceMotion || !MochiGraphics.blur) return 0.dp
        val v = velocityPxPerSec()
        val s = abs(if (horizontal) v.x else v.y)
        if (!s.isFinite() || s <= 0f) return 0.dp
        return mapVelocityToBlur(s, requireDensity().density, maxBlur, deadZone, fullVelocity)
    }
}

private data class LazyVelocityBlurElement(
    val state: LazyListState,
    val orientation: Orientation,
    val enabled: Boolean,
    val maxBlur: Dp,
    val deadZone: Dp,
    val fullVelocity: Dp,
) : ModifierNodeElement<LazyVelocityBlurNode>() {
    override fun create(): LazyVelocityBlurNode = LazyVelocityBlurNode(state, orientation, enabled, maxBlur, deadZone, fullVelocity)

    override fun update(node: LazyVelocityBlurNode) {
        val stateChanged = node.state !== state
        node.state = state
        node.orientation = orientation
        node.enabled = enabled
        node.maxBlur = maxBlur
        node.deadZone = deadZone
        node.fullVelocity = fullVelocity
        if (stateChanged) node.restartTracking()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiVelocityBlur"
        properties["orientation"] = orientation
        properties["enabled"] = enabled
        properties["maxBlur"] = maxBlur
    }
}

private class LazyVelocityBlurNode(
    var state: LazyListState,
    var orientation: Orientation,
    var enabled: Boolean,
    var maxBlur: Dp,
    var deadZone: Dp,
    var fullVelocity: Dp,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {
    private val smoothedSpeedPx = mutableFloatStateOf(0f)
    private var reduceMotion: Boolean = false
    private var job: Job? = null

    init {
        delegate(AxisBlurNode(::rx, ::ry, 0.dp))
    }

    override fun onAttach() {
        syncReduceMotion()
        restartTracking()
    }

    override fun onDetach() {
        job?.cancel()
        job = null
        smoothedSpeedPx.floatValue = 0f
    }

    override fun onObservedReadsChanged() {
        syncReduceMotion()
    }

    private fun syncReduceMotion() {
        observeReads {
            reduceMotion = isReduceMotion()
        }
        if (reduceMotion) smoothedSpeedPx.floatValue = 0f
    }

    fun restartTracking() {
        job?.cancel()
        smoothedSpeedPx.floatValue = 0f
        if (!isAttached) return
        val targetState = state
        job = coroutineScope.launch {
            snapshotFlow { targetState.isScrollInProgress }.collectLatest { scrolling ->
                if (!scrolling) {
                    smoothedSpeedPx.floatValue = 0f
                    return@collectLatest
                }
                var prevIndex = targetState.firstVisibleItemIndex
                var prevOffset = targetState.firstVisibleItemScrollOffset
                var lastNanos = 0L
                var zeroFrames = 0
                while (true) {
                    val now = withFrameNanos { it }
                    if (!enabled || reduceMotion || !MochiGraphics.blur) {
                        smoothedSpeedPx.floatValue = 0f
                        lastNanos = now
                        prevIndex = targetState.firstVisibleItemIndex
                        prevOffset = targetState.firstVisibleItemScrollOffset
                        continue
                    }
                    val curIndex = targetState.firstVisibleItemIndex
                    val curOffset = targetState.firstVisibleItemScrollOffset
                    if (lastNanos != 0L) {
                        val dt = ((now - lastNanos) / 1e9f).coerceIn(1e-4f, 0.05f)
                        val deltaPx = estimateLazyDeltaPx(targetState, prevIndex, prevOffset, curIndex, curOffset)
                        if (deltaPx < 0.5f) {
                            zeroFrames++
                            if (zeroFrames >= 2) {
                                smoothedSpeedPx.floatValue = 0f
                            } else {
                                smoothedSpeedPx.floatValue *= exp(-dt / TauDownSeconds)
                            }
                        } else {
                            zeroFrames = 0
                            val instSpeed = deltaPx / dt
                            val prev = smoothedSpeedPx.floatValue
                            val tau = if (instSpeed >= prev) TauUpSeconds else TauDownSeconds
                            val alpha = 1f - exp(-dt / tau)
                            smoothedSpeedPx.floatValue = prev + (instSpeed - prev) * alpha
                        }
                    }
                    lastNanos = now
                    prevIndex = curIndex
                    prevOffset = curOffset
                }
            }
        }
    }

    private fun rx(): Dp = if (orientation == Orientation.Horizontal) currentBlur() else 0.dp
    private fun ry(): Dp = if (orientation == Orientation.Vertical) currentBlur() else 0.dp

    private fun currentBlur(): Dp {
        if (!enabled || reduceMotion || !MochiGraphics.blur) return 0.dp
        return mapVelocityToBlur(smoothedSpeedPx.floatValue, requireDensity().density, maxBlur, deadZone, fullVelocity)
    }
}

private fun estimateLazyDeltaPx(state: LazyListState, prevIndex: Int, prevOffset: Int, curIndex: Int, curOffset: Int): Float {
    if (curIndex == prevIndex) return abs(curOffset - prevOffset).toFloat()
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return 0f
    val prevItemNow = visible.firstOrNull { it.index == prevIndex }
    if (prevItemNow != null) {
        // prevIndex 先前处于 -prevOffset，现在处于 prevItemNow.offset
        return abs(prevItemNow.offset - (-prevOffset)).toFloat()
    }
    val avgSpan = (visible.sumOf { it.size }.toFloat() / visible.size + info.mainAxisItemSpacing).coerceAtLeast(1f)
    return abs((curIndex - prevIndex) * avgSpan + (curOffset - prevOffset))
}

private data class ScrollVelocityBlurElement(
    val state: ScrollState,
    val orientation: Orientation,
    val enabled: Boolean,
    val maxBlur: Dp,
    val deadZone: Dp,
    val fullVelocity: Dp,
) : ModifierNodeElement<ScrollVelocityBlurNode>() {
    override fun create(): ScrollVelocityBlurNode = ScrollVelocityBlurNode(state, orientation, enabled, maxBlur, deadZone, fullVelocity)

    override fun update(node: ScrollVelocityBlurNode) {
        val stateChanged = node.state !== state
        node.state = state
        node.orientation = orientation
        node.enabled = enabled
        node.maxBlur = maxBlur
        node.deadZone = deadZone
        node.fullVelocity = fullVelocity
        if (stateChanged) node.restartTracking()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiVelocityBlur"
        properties["orientation"] = orientation
        properties["enabled"] = enabled
        properties["maxBlur"] = maxBlur
    }
}

private class ScrollVelocityBlurNode(
    var state: ScrollState,
    var orientation: Orientation,
    var enabled: Boolean,
    var maxBlur: Dp,
    var deadZone: Dp,
    var fullVelocity: Dp,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {
    private val smoothedSpeedPx = mutableFloatStateOf(0f)
    private var reduceMotion: Boolean = false
    private var job: Job? = null

    init {
        delegate(AxisBlurNode(::rx, ::ry, 0.dp))
    }

    override fun onAttach() {
        syncReduceMotion()
        restartTracking()
    }

    override fun onDetach() {
        job?.cancel()
        job = null
        smoothedSpeedPx.floatValue = 0f
    }

    override fun onObservedReadsChanged() {
        syncReduceMotion()
    }

    private fun syncReduceMotion() {
        observeReads {
            reduceMotion = isReduceMotion()
        }
        if (reduceMotion) smoothedSpeedPx.floatValue = 0f
    }

    fun restartTracking() {
        job?.cancel()
        smoothedSpeedPx.floatValue = 0f
        if (!isAttached) return
        val targetState = state
        job = coroutineScope.launch {
            snapshotFlow { targetState.isScrollInProgress }.collectLatest { scrolling ->
                if (!scrolling) {
                    smoothedSpeedPx.floatValue = 0f
                    return@collectLatest
                }
                var prevValue = targetState.value
                var lastNanos = 0L
                var zeroFrames = 0
                while (true) {
                    val now = withFrameNanos { it }
                    val curValue = targetState.value
                    if (!enabled || reduceMotion || !MochiGraphics.blur) {
                        smoothedSpeedPx.floatValue = 0f
                    } else if (lastNanos != 0L) {
                        val dt = ((now - lastNanos) / 1e9f).coerceIn(1e-4f, 0.05f)
                        val delta = abs(curValue - prevValue).toFloat()
                        if (delta < 0.5f) {
                            zeroFrames++
                            if (zeroFrames >= 2) {
                                smoothedSpeedPx.floatValue = 0f
                            } else {
                                smoothedSpeedPx.floatValue *= exp(-dt / TauDownSeconds)
                            }
                        } else {
                            zeroFrames = 0
                            val instSpeed = delta / dt
                            val prev = smoothedSpeedPx.floatValue
                            val tau = if (instSpeed >= prev) TauUpSeconds else TauDownSeconds
                            val alpha = 1f - exp(-dt / tau)
                            smoothedSpeedPx.floatValue = prev + (instSpeed - prev) * alpha
                        }
                    }
                    lastNanos = now
                    prevValue = curValue
                }
            }
        }
    }

    private fun rx(): Dp = if (orientation == Orientation.Horizontal) currentBlur() else 0.dp
    private fun ry(): Dp = if (orientation == Orientation.Vertical) currentBlur() else 0.dp

    private fun currentBlur(): Dp {
        if (!enabled || reduceMotion || !MochiGraphics.blur) return 0.dp
        return mapVelocityToBlur(smoothedSpeedPx.floatValue, requireDensity().density, maxBlur, deadZone, fullVelocity)
    }
}

private const val TauUpSeconds = 0.022f
private const val TauDownSeconds = 0.010f
