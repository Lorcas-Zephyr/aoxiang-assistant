// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.LocalMochiColorScheme
import ui.feice.mochi.theme.LocalMochiShadows
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 管理长按拖动排序，用 [rememberMochiReorderState] 创建，再给每一行加上 [mochiReorderable]。
 * 用在 [MochiListCard] 里时，把 `showDividers` 设为 `!state.isDragging`，拖动时会更整洁。
 */
@Stable
public class MochiReorderState internal constructor() {
    internal var onMove: (Int, Int) -> Unit = { _, _ -> }

    /** 各行在父布局里的位置（key → 顶部 / 高度 / 下标） */
    internal val geoms = HashMap<Any, RowGeom>()

    internal var haptics: MochiHaptics? = null

    /** 正在拖动的行的标识，没有拖动时为 `null`。 */
    public var draggingKey: Any? by mutableStateOf(null)
        private set

    /** 有没有行正在被拖（或刚松手、正在落位） */
    public val isDragging: Boolean get() = draggingKey != null || settleKey != null

    internal var dragDy by mutableFloatStateOf(0f)
    internal var from = -1
    private var cachedGap = 0f

    /** 此刻拖到了第几个位置 */
    internal var hover by mutableIntStateOf(-1)

    /** 松手后落位的那一行：画面从「手指放下的位置」平滑回到新位置 */
    internal var settleKey: Any? by mutableStateOf(null)
    internal var settle = Animatable(0f)
    internal var settleLift = Animatable(0f)
    private var settleJob: Job? = null

    /** 浮起程度 0..1 */
    internal var lift = Animatable(0f)

    /** 每次松手 +1：别的行的让位偏移在这一帧直接归零（布局已经换了顺序，偏移由新位置接上） */
    internal var epoch by mutableIntStateOf(0)

    internal fun start(key: Any) {
        if (draggingKey != null) return
        val g = geoms[key] ?: return
        val resumingSettlingRow = settleKey == key
        val initialLift = if (resumingSettlingRow) settleLift.value else 0f
        val initialDy = if (resumingSettlingRow) settle.value else 0f
        settleJob?.cancel()
        settleJob = null
        settleKey = null
        lift = Animatable(initialLift)
        draggingKey = key
        from = g.index
        hover = g.index
        dragDy = initialDy
        cachedGap = computeGap(g)
    }

    /** 拖动中的行在松手前被卸载或复用时同步复位状态，避免 coroutineScope 已取消导致 release() 永不执行 */
    internal fun cancelDrag(key: Any) {
        if (draggingKey != key) return
        draggingKey = null
        settleJob?.cancel()
        settleJob = null
        settleKey = null
        from = -1
        hover = -1
        dragDy = 0f
        cachedGap = 0f
        lift = Animatable(0f)
        settleLift = Animatable(0f)
        epoch++
    }

    /** 拖动时更新落点；落点变了返回 true（轻震一下） */
    internal fun drag(dy: Float): Boolean {
        val key = draggingKey ?: return false
        val me = geoms[key] ?: return false
        dragDy += dy
        val center = me.top + me.height / 2f + dragDy
        var j = from
        for (g in geoms.values) {
            if (g.index > from && center > g.top + g.height / 2f) j = maxOf(j, g.index)
            if (g.index < from && center < g.top + g.height / 2f) j = minOf(j, g.index)
        }
        if (j == hover) return false
        hover = j
        return true
    }

    /** 下标为 index 的那一行此刻该让开多少 */
    internal fun shiftOf(index: Int): Float {
        val key = draggingKey ?: return 0f
        if (index == from) return 0f
        val me = geoms[key] ?: return 0f
        val step = me.height + cachedGap
        return when {
            hover > from && index in (from + 1)..hover -> -step
            hover < from && index in hover until from -> step
            else -> 0f
        }
    }

    /** 行与行之间的间距（拖动开始时计算一次并缓存，避免每次 hover 变更对所有行做 O(N^2) 扫描） */
    private fun computeGap(me: RowGeom): Float {
        var next: RowGeom? = null
        var prev: RowGeom? = null
        for (g in geoms.values) {
            if (g.index == from + 1) {
                next = g
                break
            }
            if (g.index == from - 1) prev = g
        }
        if (next != null) return (next.top - (me.top + me.height)).coerceAtLeast(0f)
        if (prev != null) return (me.top - (prev.top + prev.height)).coerceAtLeast(0f)
        return 0f
    }

    internal suspend fun release() {
        val key = draggingKey ?: return
        val me = geoms[key]
        val to = hover
        val releasedLift = lift.value
        lift = Animatable(0f)
        if (me != null && to >= 0) {
            // 新位置的顶部：往下挪 = 目标行的底边 − 自己的高度；往上挪 = 目标行的顶部
            val target = geoms.values.firstOrNull { it.index == to }
            val newTop = when {
                target == null || to == from -> me.top
                to > from -> target.top + target.height - me.height
                else -> target.top
            }
            settle = Animatable(me.top + dragDy - newTop)
            settleLift = Animatable(releasedLift)
            settleKey = key
            draggingKey = null
            epoch++
            if (to != from) onMove(from, to)
        } else {
            draggingKey = null
            hover = -1
            dragDy = 0f
            cachedGap = 0f
            return
        }
        hover = -1
        dragDy = 0f
        cachedGap = 0f
        val s = settle
        val sl = settleLift
        val spring = MochiMotionTokens.Control
        try {
            kotlinx.coroutines.coroutineScope {
                settleJob = coroutineContext[Job]
                launch { sl.animateTo(0f, MochiMotionTokens.Settle) }
                s.animateTo(0f, spring)
            }
        } finally {
            if (settleKey == key) {
                settleKey = null
                settleJob = null
            }
        }
    }
}

internal class RowGeom(var top: Float, var height: Float, var index: Int)

/**
 * 创建并记住排序状态。
 *
 * @param onMove 松手后调用，把第 `from` 项移到 `to` 的位置。
 */
@Composable
public fun rememberMochiReorderState(onMove: (from: Int, to: Int) -> Unit): MochiReorderState {
    val state = remember { MochiReorderState() }
    state.haptics = rememberMochiHaptics()
    val current by rememberUpdatedState(onMove)
    state.onMove = { a, b -> current(a, b) }
    return state
}

/**
 * 让一行可以长按拖动排序。所有行必须在同一个 `Column` 里，不支持懒加载列表。
 *
 * ```kotlin
 * val reorder = rememberMochiReorderState { from, to -> tasks.add(to, tasks.removeAt(from)) }
 * MochiListCard(showDividers = !reorder.isDragging) {
 *     tasks.forEachIndexed { index, task ->
 *         key(task.id) {
 *             MochiListRow(task.name, modifier = Modifier.mochiReorderable(reorder, task.id, index, cardColor))
 *         }
 *     }
 * }
 * ```
 *
 * @param state 所有行共用的排序状态。
 * @param key 这一行的标识，应跟随数据，不要使用序号。
 * @param index 这一行当前的序号。
 * @param liftedColor 拖动时这一行的底色，应与卡片底色相同。
 */
public fun Modifier.mochiReorderable(state: MochiReorderState, key: Any, index: Int, liftedColor: Color): Modifier =
    this then ReorderElement(state, key, index, liftedColor)

private class ReorderElement(val state: MochiReorderState, val key: Any, val index: Int, val liftedColor: Color) :
    ModifierNodeElement<ReorderNode>() {
    override fun create(): ReorderNode = ReorderNode(state, key, index, liftedColor)

    override fun update(node: ReorderNode) {
        val oldState = node.state
        val oldKey = node.key
        val oldIndex = node.index
        val identityChanged = oldState !== state || oldKey != key
        if (identityChanged) {
            if (oldState.draggingKey == oldKey) {
                oldState.cancelDrag(oldKey)
            }
            if (oldState.geoms[oldKey]?.index == oldIndex) {
                oldState.geoms.remove(oldKey)
            }
        }
        node.state = state
        node.key = key
        node.index = index
        node.liftedColor = liftedColor
        val existing = state.geoms[key]
        if (existing != null) {
            existing.index = index
        } else if (identityChanged && node.hasPlaced) {
            state.geoms[key] = RowGeom(node.lastTop, node.lastHeight, index)
        }
    }

    override fun equals(other: Any?): Boolean =
        other is ReorderElement && other.state === state && other.key == key && other.index == index && other.liftedColor == liftedColor

    override fun hashCode(): Int {
        var result = state.hashCode()
        result = 31 * result + key.hashCode()
        result = 31 * result + index
        result = 31 * result + liftedColor.hashCode()
        return result
    }
}

private class ReorderNode(initialState: MochiReorderState, var key: Any, initialIndex: Int, var liftedColor: Color) :
    DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode,
    DrawModifierNode,
    LayoutAwareModifierNode {
    var state by mutableStateOf(initialState)
    var index by mutableIntStateOf(initialIndex)
    var hasPlaced = false
    var lastTop = 0f
    var lastHeight = 0f

    /** 让位的偏移（别的行被拖着经过时） */
    private val shift = Animatable(0f)
    private val liftedPath = G2PathCache()
    private var shiftEpoch = 0
    private var shiftJob: Job? = null
    private var shiftActive by mutableStateOf(false)

    override fun ContentDrawScope.draw() {
        val lifting = state.draggingKey == key
        val settling = state.settleKey == key
        if (lifting || settling) {
            val l = (if (lifting) state.lift.value else state.settleLift.value).coerceIn(0f, 1f)
            val r = 12.dp.toPx()
            val rect = Rect(0f, 0f, size.width, size.height)
            if (l > 0.001f) {
                val cs = currentValueOf(LocalMochiColorScheme)
                val shadows = currentValueOf(LocalMochiShadows)
                drawMochiShadow(
                    rect = rect,
                    cornerRadius = r,
                    shadow = shadows.raised.resolve(this, cs.isDark, l),
                    color = cs.shadow,
                    opaqueInterior = liftedColor.alpha >= 1f,
                )
            }
            drawPath(liftedPath.get(rect, r, 1f), liftedColor)
        }
        drawContent()
    }

    override fun onAttach() {
        coroutineScope.launch {
            snapshotFlow { state.epoch to state.shiftOf(index) }.collect { (ep, target) ->
                if (ep != shiftEpoch) {
                    // 松手那一帧：顺序已经换了，偏移直接归零
                    shiftEpoch = ep
                    shiftJob?.cancel()
                    shiftJob = null
                    shift.snapTo(0f)
                    shiftActive = false
                } else {
                    shiftJob?.cancel()
                    if (target != 0f || shift.value != 0f) {
                        shiftActive = true
                        shiftJob = launch {
                            shift.animateTo(target, MochiMotionTokens.Control)
                            if (target == 0f) shiftActive = false
                        }
                    } else {
                        shiftJob = null
                        shiftActive = false
                    }
                }
            }
        }
    }

    override fun onDetach() {
        shiftJob?.cancel()
        shiftJob = null
        if (state.draggingKey == key) {
            state.cancelDrag(key)
        } else if (state.settleKey == key) {
            state.settleKey = null
        }
        if (state.geoms[key]?.index == index) state.geoms.remove(key)
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        val parent = coordinates.parentLayoutCoordinates ?: return
        val top = parent.localPositionOf(coordinates, Offset.Zero).y
        val height = coordinates.size.height.toFloat()
        hasPlaced = true
        lastTop = top
        lastHeight = height
        val g = state.geoms[key]
        if (g == null) {
            state.geoms[key] = RowGeom(top, height, index)
        } else {
            g.top = top
            g.height = height
            g.index = index
        }
    }

    init {
        delegate(
            SuspendingPointerInputModifierNode {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (down.isConsumed || state.draggingKey != null) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    // 等长按：期间手指挪远了、移动被子控件/外层滚动消费了或松开了就不算
                    // 超时 = 按住没动够久，算长按（返回 null）；中途挪远了、松开了返回 false
                    val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var gone = false
                        while (!gone) {
                            val ev = awaitPointerEvent(PointerEventPass.Final)
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            gone = ch == null ||
                                !ch.pressed ||
                                (ch.previousPressed && ch.isConsumed) ||
                                (ch.position - down.position).getDistance() > slop
                        }
                        false
                    }
                    if (cancelled != null || state.draggingKey != null) return@awaitEachGesture
                    state.start(key)
                    if (state.draggingKey != key) return@awaitEachGesture
                    state.haptics?.longPress()
                    val currentLift = state.lift
                    val liftJob = coroutineScope.launch { currentLift.animateTo(1f, MochiMotionTokens.Control) }
                    var completed = false
                    try {
                        while (true) {
                            // 拖起来以后整个手势归排序：先于行自己的点按 / 高亮拿到事件并消费掉
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                if (!ch.isConsumed) {
                                    ch.consume()
                                    completed = true
                                }
                                break
                            }
                            val dy = ch.position.y - ch.previousPosition.y
                            ch.consume()
                            if (abs(dy) > 0f && state.drag(dy)) state.haptics?.tick()
                        }
                    } finally {
                        if (state.draggingKey == key) {
                            if (completed && isAttached) {
                                coroutineScope.launch { state.release() }
                            } else {
                                liftJob.cancel()
                                state.cancelDrag(key)
                            }
                        }
                    }
                }
            },
        )
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        return layout(p.width, p.height) {
            val active = state.draggingKey == key || state.settleKey == key
            // 静止态零硬件层：未拖动、未落位、未让位时直接 place(0, 0)
            if (!active && !shiftActive) {
                p.place(0, 0)
            } else {
                p.placeWithLayer(0, 0, zIndex = if (active) 1f else 0f) {
                    val lifting = state.draggingKey == key
                    val settling = state.settleKey == key
                    translationY = when {
                        lifting -> state.dragDy
                        settling -> state.settle.value
                        state.epoch != shiftEpoch -> 0f
                        else -> shift.value
                    }
                    val l = when {
                        lifting -> state.lift.value
                        settling -> state.settleLift.value
                        else -> 0f
                    }
                    val s = 1f + 0.03f * l
                    scaleX = s
                    scaleY = s
                    clip = false
                }
            }
        }
    }
}
