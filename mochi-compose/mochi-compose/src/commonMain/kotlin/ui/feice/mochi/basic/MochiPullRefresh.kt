// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.overscroll.MochiOverscrollEffect
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.smoothstep

/**
 * 下拉刷新的状态，用 [rememberMochiRefreshState] 创建。
 *
 * 使用 [MochiLargeTitleScaffold] 或 [ui.feice.mochi.navigation.MochiCompactTitleScaffold] 时，直接传 `onRefresh` 即可，不需要自己处理。
 * 自定义页面里，滚动容器使用同一个越界效果，内容加上 [mochiRefreshHold]，再放一个 [MochiRefreshIndicator]。
 */
@Stable
public class MochiRefreshState internal constructor(
    private val overscroll: MochiOverscrollEffect,
    internal val triggerPx: Float,
    private val holdPx: Float,
    internal val rearmPx: Float,
) {
    /** 正在刷新（onRefresh 还没返回） */
    public var isRefreshing: Boolean by mutableStateOf(false)
        internal set

    /** 刷新中「停住」的程度：1 = 内容停在转圈下面，结束时弹簧收回 0 */
    internal val holding = Animatable(0f)

    internal val isUserPulling: Boolean get() = overscroll.dragging

    /** 还没刷新时拉了多少（0..1），辐条按它一根根显出来 */
    public fun pullFraction(): Float = (overscroll.offset.y / triggerPx).coerceIn(0f, 1f)

    /** 刷新期间内容需要额外下移的距离，单位为像素。 */
    public fun hold(): Float {
        val hv = holding.value
        if (hv <= 0f) return 0f
        return (holdPx - overscroll.offset.y.coerceAtLeast(0f)).coerceAtLeast(0f) * hv
    }

    /** 转圈图标所在空隙的高度，单位为像素。 */
    public fun gap(): Float = overscroll.offset.y.coerceAtLeast(0f) + hold()
}

/** 下拉刷新的默认距离和图标尺寸。 */
public object MochiRefreshDefaults {
    /** 拉到这么远开始刷新 */
    public val Trigger: Dp = 96.dp

    /** 刷新中内容停在这个高度 */
    public val Hold: Dp = 56.dp

    /** 收回到这么近以内才能再次触发 */
    public val Rearm: Dp = 16.dp

    /** 转圈图标的边长。 */
    public val IndicatorSize: Dp = 24.dp
}

/**
 * 创建自定义页面使用的下拉刷新状态。拉过一定距离就开始刷新，不需要等手指松开。
 *
 * 内容是懒加载列表时必须传 [listState]，否则刷新后新加的内容会停在屏幕上方，看起来像没有更新。
 *
 * @param overscroll 与滚动容器相同的越界效果。
 * @param listState 懒加载列表的滚动状态。
 * @param onRefresh 执行刷新，返回后转圈结束，所以要在返回前更新好数据。传 `null` 时不能下拉刷新。
 */
@Composable
public fun rememberMochiRefreshState(
    overscroll: MochiOverscrollEffect,
    listState: LazyListState? = null,
    onRefresh: (suspend () -> Unit)?,
): MochiRefreshState {
    val density = LocalDensity.current
    val state = remember(overscroll, density) {
        with(density) {
            MochiRefreshState(
                overscroll,
                triggerPx = MochiRefreshDefaults.Trigger.toPx(),
                holdPx = MochiRefreshDefaults.Hold.toPx(),
                rearmPx = MochiRefreshDefaults.Rearm.toPx(),
            )
        }
    }
    if (onRefresh == null && !state.isRefreshing && state.holding.value == 0f) return state
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentListState by rememberUpdatedState(listState)
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val scope = rememberCoroutineScope()
    LaunchedEffect(state) {
        var armed = true
        var generation = 0
        var refreshJob: Job? = null
        snapshotFlow { overscroll.offset.y to overscroll.dragging }.collect { (y, dragging) ->
            // 收回到一小段以内、或上一次下拉已松手后才能再次触发，免得刷新刚结束、手还拉着又触发一次
            if (!dragging) {
                armed = true
            } else if (y < state.rearmPx) {
                armed = true
            }
            // 只认手指拉过阈值：快速一甩撞到顶的回弹位移再大也不触发（iOS 也是这样）
            val refresh = currentOnRefresh
            if (refresh != null && armed && !state.isRefreshing && dragging && state.pullFraction() >= 1f) {
                armed = false
                val token = ++generation
                refreshJob?.cancel()
                state.isRefreshing = true
                currentHaptics.threshold()
                refreshJob = scope.launch {
                    try {
                        try {
                            state.holding.snapTo(1f)
                            refresh()
                            // 还在顶上：钉住第 0 项，最前面插进来的新内容才看得见（下一次排版生效，不跳）
                            currentListState?.let {
                                if (it.firstVisibleItemIndex == 0 &&
                                    it.firstVisibleItemScrollOffset == 0
                                ) {
                                    it.requestScrollToItem(0)
                                }
                            }
                        } finally {
                            if (generation == token) {
                                state.isRefreshing = false
                            }
                        }
                        if (generation == token) {
                            state.holding.animateTo(0f, MochiMotionTokens.Page)
                        }
                    } finally {
                        if (generation == token) {
                            state.isRefreshing = false
                            if (state.holding.value != 0f) {
                                withContext(NonCancellable) { state.holding.snapTo(0f) }
                            }
                        }
                    }
                }
            }
        }
    }
    return state
}

/** 刷新期间让内容往下移，为转圈图标留出位置。加在滚动内容上。 */
public fun Modifier.mochiRefreshHold(state: MochiRefreshState): Modifier = layout { m, c ->
    val p = m.measure(c)
    val h = state.hold().roundToInt()
    layout(p.width, p.height + h) { p.place(0, h) }
}

/**
 * 下拉刷新的转圈图标，随下拉距离逐渐出现，刷新时转动。放在滚动内容的顶边位置。
 *
 * @param state 与滚动内容相同的刷新状态。
 * @param color 图标颜色。
 */
@Composable
public fun MochiRefreshIndicator(
    state: MochiRefreshState,
    modifier: Modifier = Modifier,
    color: Color = MochiProgressDefaults.activityColor(),
) {
    val active by remember(state) { derivedStateOf { state.isRefreshing || state.gap() > 0.5f } }
    if (!active) return
    val spinning by remember(state) {
        derivedStateOf { state.isRefreshing || (!state.isUserPulling && state.holding.value > 0.001f) }
    }
    MochiActivityIndicator(
        modifier.graphicsLayer {
            val gap = state.gap()
            translationY = gap / 2f - MochiRefreshDefaults.IndicatorSize.toPx() / 2f
            alpha = smoothstep(8.dp.toPx(), 28.dp.toPx(), gap)
        },
        size = MochiRefreshDefaults.IndicatorSize,
        color = color,
        reveal = if (spinning) null else ({ max(state.pullFraction(), state.holding.value) }),
    )
}
