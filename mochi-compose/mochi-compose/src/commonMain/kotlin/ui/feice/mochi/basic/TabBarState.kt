// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 包内部传递，不对外公开

package ui.feice.mochi.basic

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.utils.MochiHaptics

/**
 * 标签页和标签栏共用的时钟（设计规范「编排」：同一次变化同一个时钟、手势松手接速度）。[ui.feice.mochi.navigation.MochiTabScaffold]
 * 提供给自己的标签栏，页面转场写、标签栏读：
 * - 选中项变了，页面要先预热几帧（新页第一次绘制）才开始动；选中块等页面真正起步（[started]）再出发，两者同起同停
 * - 左右拖页面时选中块跟着拖动进度走（[swipe]），松手接着页面的速度（[handoff]）走到目标
 *
 * 单独用的 [MochiTabBar] 没有它，照旧跟着 selectedIndex 立刻走。
 */
@Stable
internal class TabBarLink(initial: Int) {
    var pageFocus by mutableStateOf<((Int) -> Float)?>(null)

    private val startedState = mutableIntStateOf(initial)
    private val pendingState = mutableIntStateOf(-1)
    private val swipeState = mutableFloatStateOf(Float.NaN)
    private val wakeListeners = ArrayList<() -> Unit>(2)

    /** 页面已经开始动向的那一页（预热结束、真正起步时才更新） */
    var started: Int
        get() = startedState.intValue
        set(value) {
            if (startedState.intValue != value) {
                startedState.intValue = value
                notifyWake()
            }
        }

    /** 选中项已经变了、页面还在预热的那一页；-1 = 没有 */
    var pending: Int
        get() = pendingState.intValue
        set(value) {
            if (pendingState.intValue != value) {
                pendingState.intValue = value
                notifyWake()
            }
        }

    /** 左右拖页面时选中块该在的位置（以「第几项」为单位，拖出两端已经过橡皮筋）；NaN = 没在拖 */
    var swipe: Float
        get() = swipeState.floatValue
        set(value) {
            if (swipeState.floatValue.toRawBits() != value.toRawBits()) {
                swipeState.floatValue = value
                notifyWake()
            }
        }

    // 布局切换期间两个栏可能同时在场。每个观察者在拖动结束时各读一次。
    var handoff: Float = 0f
        private set

    fun handOff(velocity: Float) {
        handoff = if (velocity.isFinite()) velocity else 0f
    }

    /** 标签栏此刻该指向的那一项：页面起步之前仍指着旧的一项 */
    fun shown(n: Int): Int = started.coerceIn(0, (n - 1).coerceAtLeast(0))

    internal fun bind(onWake: () -> Unit): () -> Unit {
        wakeListeners.add(onWake)
        return { wakeListeners.remove(onWake) }
    }

    private fun notifyWake() {
        for (i in 0 until wakeListeners.size) {
            wakeListeners[i]()
        }
    }
}

/** [ui.feice.mochi.navigation.MochiTabScaffold] 给自己的标签栏的 [TabBarLink]；别处是 null */
internal val LocalTabBarLink = staticCompositionLocalOf<TabBarLink?> { null }

/**
 * 横排选中标签（`iconOnlyBehavior(selectedLabelOnly = true)`）的连续焦点权重：
 * - 全程由选中指示块自身实时位置 `pos` 连续驱动，保证格子宽度、文字显隐与选中胶囊在按下、预热、松手与回弹期间同源同步，
 *   消除松手瞬间切回页面进度导致的旧标签文字闪回、胶囊错位与二次模糊淡出；
 * - 非相邻点选或程序跳页（`|to - from| > 1`）期间仅在起止两端 `(from, to)` 间按 `pos` 线性交接，被跨过的中间标签全程保持 `0f` 不撑开；
 * - 手指越过阈值在栏上连续滑选（`scrubbing`）或左右跟手横滑页面（`swiping`）时切换为邻近透镜，使滑过的中间标签自然展开；
 * - 半途改点第三项或转入滑选时捕获切换点残差并随 `pos` 移动平滑衰减至 `0`，保证任意打断序列下零单帧跳变。
 */
@Stable
internal class TabInlineFocus(initial: Int) {
    private var fromIndex = initial
    private var toIndex = initial
    private var scrubbing = false
    private var residualOriginPos = Float.NaN
    private var residuals = FloatArray(0)

    private fun rawWeight(index: Int, clampedPos: Float, count: Int, useLens: Boolean): Float {
        if (count <= 0 || index !in 0 until count) return 0f
        if (useLens) return (1f - abs(clampedPos - index)).coerceIn(0f, 1f)
        val maxIdx = count - 1
        val a = fromIndex.coerceIn(0, maxIdx)
        val b = toIndex.coerceIn(0, maxIdx)
        if (abs(b - a) <= 1) return (1f - abs(clampedPos - index)).coerceIn(0f, 1f)
        val u = ((clampedPos - a) / (b - a).toFloat()).coerceIn(0f, 1f)
        return when (index) {
            b -> u
            a -> 1f - u
            else -> 0f
        }
    }

    fun select(index: Int, pos: Float, count: Int, swiping: Boolean = false): Float {
        if (count <= 0 || index !in 0 until count) return 0f
        val clamped = pos.coerceIn(0f, (count - 1).toFloat())
        val useLens = scrubbing || swiping
        val base = rawWeight(index, clamped, count, useLens)
        val origin = residualOriginPos
        if (origin.isNaN() || residuals.isEmpty()) return base
        val decay = (1f - abs(clamped - origin) / ResidualDecaySpan).coerceIn(0f, 1f)
        if (decay <= 0f) return base
        var sum = 0f
        var picked = 0f
        for (i in 0 until count) {
            val ri = if (i < residuals.size) residuals[i] else 0f
            val v = (rawWeight(i, clamped, count, useLens) + ri * decay).coerceIn(0f, 1f)
            sum += v
            if (i == index) picked = v
        }
        return if (sum > 1e-4f) picked / sum else base
    }

    private fun captureResidualsBeforeChange(pos: Float, count: Int, swiping: Boolean, mutate: () -> Unit) {
        if (count <= 0) {
            mutate()
            return
        }
        val clamped = pos.coerceIn(0f, (count - 1).toFloat())
        val prev = FloatArray(count) { select(it, clamped, count, swiping) }
        mutate()
        val useLens = scrubbing || swiping
        var maxDiff = 0f
        for (i in 0 until count) {
            val d = abs(prev[i] - rawWeight(i, clamped, count, useLens))
            if (d > maxDiff) maxDiff = d
        }
        if (maxDiff <= 1e-4f) {
            residualOriginPos = Float.NaN
        } else {
            if (residuals.size < count) residuals = FloatArray(count)
            for (i in 0 until count) {
                residuals[i] = prev[i] - rawWeight(i, clamped, count, useLens)
            }
            residualOriginPos = clamped
        }
    }

    fun retarget(target: Int, pos: Float, count: Int, swiping: Boolean = false) {
        if (count <= 0) return
        val t = target.coerceIn(0, count - 1)
        if (!scrubbing && t == toIndex) return
        val clamped = pos.coerceIn(0f, (count - 1).toFloat())
        val nearest = clamped.roundToInt().coerceIn(0, count - 1)
        val atRestAtNearest = abs(clamped - nearest) <= 0.02f
        captureResidualsBeforeChange(clamped, count, swiping) {
            scrubbing = false
            when {
                atRestAtNearest -> {
                    fromIndex = nearest
                    toIndex = t
                }

                t == fromIndex -> {
                    fromIndex = toIndex
                    toIndex = t
                }

                else -> {
                    fromIndex = nearest
                    toIndex = t
                }
            }
        }
    }

    fun beginScrub(pos: Float, count: Int, swiping: Boolean = false) {
        if (scrubbing) return
        captureResidualsBeforeChange(pos, count, swiping) {
            scrubbing = true
            val near = pos.roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))
            fromIndex = near
            toIndex = near
        }
    }

    fun onPageSwipe(pos: Float, count: Int) {
        if (count <= 0) return
        val near = pos.roundToInt().coerceIn(0, count - 1)
        scrubbing = false
        fromIndex = near
        toIndex = near
        residualOriginPos = Float.NaN
    }

    fun endGesture(target: Int, pos: Float, count: Int, swiping: Boolean = false) {
        if (count <= 0) return
        val t = target.coerceIn(0, count - 1)
        if (scrubbing) {
            captureResidualsBeforeChange(pos, count, swiping) {
                scrubbing = false
                fromIndex = pos.roundToInt().coerceIn(0, count - 1)
                toIndex = t
            }
        } else {
            retarget(t, pos, count, swiping)
        }
    }

    private companion object {
        const val ResidualDecaySpan = 0.6f
    }
}

/** 选中块的位置（以「第几项」为单位，可以是小数）、拖在后面的水滴、底栏的跟手位移，和它们的弹簧 */
@Stable
internal class TabBarState(initial: Float) {
    private val wakeChannel = Channel<Unit>(Channel.CONFLATED)
    private val heldState = mutableStateOf(false)

    var pos by mutableFloatStateOf(initial)
        private set

    /** 每秒移动几项（≈ 每秒移动几个自身宽度，给果冻用） */
    var vel by mutableFloatStateOf(0f)
        private set

    /** 拖在选中块后面的水滴（以「第几项」为单位） */
    var tail by mutableFloatStateOf(initial)
        private set

    // Bound visual separation smoothly, without snapping or resetting the follower's velocity
    // when a fast tap skips several items. All droplet/neck geometry reads this same position.
    val dropletPosition: Float get() = pos + rubberBand(tail - pos, 1f, 0.5f)

    /** 底栏（连同选中块、图标）被手指带着的位移（px） */
    var offset by mutableStateOf(Offset.Zero)
        private set

    var held: Boolean
        get() = heldState.value
        set(value) {
            if (heldState.value != value) {
                heldState.value = value
                wake()
            }
        }

    /** 手指位置（以「第几项」为单位，没截断） */
    var finger by mutableFloatStateOf(initial)

    /** 手指相对按下点的位移（px），每帧在循环里读 */
    var drag: Offset = Offset.Zero

    /** 仅当手势超过 touchSlop 进入拖动滑选时为 true，避免跨项点击期间连续震动 */
    var dragging: Boolean = false

    var reduceMotion: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            wake()
        }

    /** 松手后、新的 selectedIndex 传进来之前，先往这里去（不然会先被拉回旧位置一帧） */
    private var settle: Int? = null
    private var settleFrames = 0

    internal fun wake() {
        wakeChannel.trySend(Unit)
    }

    fun release(target: Int?) {
        heldState.value = false
        dragging = false
        drag = Offset.Zero
        settle = target
        settleFrames = 6
        wake()
    }

    private fun target(n: Int, selected: Int, link: TabBarLink?): Float {
        if (held) {
            val c = finger.coerceIn(0f, n - 1f)
            return c + rubberBand(finger - c, 1f, 0.35f)
        }
        val s = settle
        if (s != null) {
            when {
                s == selected -> settle = null

                // 页面还在预热、没起步：继续停在松手的那一项，不倒数（不然预热久一点会先被拉回旧位置）
                link != null && link.pending == s -> return s.toFloat()

                settleFrames-- <= 0 -> settle = null

                else -> return s.toFloat()
            }
        }
        // 左右拖页面：跟着页面的拖动进度
        val w = link?.swipe ?: Float.NaN
        if (!w.isNaN()) return w
        return selected.toFloat()
    }

    private fun atRest(t: Float, a: MochiFollowSpring, b: MochiFollowSpring, o: MochiFollowSpring, swiping: Boolean): Boolean = !held &&
        !swiping &&
        settle == null &&
        abs(pos - t) < 0.001f &&
        abs(a.velocity.x) < 0.01f &&
        abs(tail - t) < 0.001f &&
        abs(b.velocity.x) < 0.01f &&
        o.value.getDistance() < 0.1f &&
        o.velocity.getDistance() < 1f

    /**
     * 逐帧推进选中块、水滴和底栏位移。[selected] 是标签栏该指向的那一项（在 [ui.feice.mochi.navigation.MochiTabScaffold] 里
     * 是页面已经起步的那一项，见 [TabBarLink]）。
     *
     * 选中块平时 0.42 / 0.72（欠阻尼），页面是临界阻尼的 [ui.feice.mochi.anim.MochiMotionTokens.Page]（0.42 / 1）：
     * 同时起步、时长相近，选中块到位时带一点过冲是选中块自己的果冻感，保留，不为了和页面一致改成临界阻尼。
     */
    suspend fun run(n: Int, selected: () -> Int, haptics: MochiHaptics, bar: Size, maxShift: Offset, link: TabBarLink? = null) {
        run(n, selected, { haptics.tick() }, { bar }, maxShift, link)
    }

    suspend fun run(n: Int, selected: () -> Int, haptics: MochiHaptics, bar: () -> Size, maxShift: Offset, link: TabBarLink? = null) {
        run(n, selected, { haptics.tick() }, bar, maxShift, link)
    }

    suspend fun run(n: Int, selected: () -> Int, onTick: () -> Unit, bar: () -> Size, maxShift: Offset, link: TabBarLink? = null) {
        val spring = MochiFollowSpring(0.42f, 0.72f)
        // 水滴只稍慢于选中块；拖动时更紧，松手仍沿同一弹簧连续追上。
        val tailSpring = MochiFollowSpring(0.24f, 0.9f)
        // 底栏位移：松手带一点果冻回弹
        val shift = MochiFollowSpring(0.3f, 0.62f)
        spring.snapTo(Offset(pos, 0f))
        tailSpring.snapTo(Offset(tail, 0f))
        shift.snapTo(offset)
        var wasSwiping = false
        var nearest = selected()
        val unbind = link?.bind(::wake)
        try {
            while (true) {
                val t = target(n, selected(), link)
                // 拖动中跟随页面，松手时接收页面按项数换算的速度。
                val swiping = link != null && !link.swipe.isNaN()
                if (wasSwiping && !swiping && !held && link != null) {
                    spring.inheritVelocity(Offset(link.handoff, 0f))
                }
                wasSwiping = swiping
                if (reduceMotion) {
                    pos = t
                    tail = t
                    vel = 0f
                    offset = Offset.Zero
                    spring.snapTo(Offset(t, 0f))
                    tailSpring.snapTo(Offset(t, 0f))
                    shift.snapTo(Offset.Zero)
                    val k = pos.roundToInt().coerceIn(0, (n - 1).coerceAtLeast(0))
                    if (held && dragging && k != nearest) onTick()
                    nearest = k
                    if (!held && !swiping && settle == null) {
                        wakeChannel.receive()
                    } else {
                        spring.awaitFrameDelta()
                    }
                    continue
                }
                if (atRest(t, spring, tailSpring, shift, swiping)) {
                    pos = t
                    tail = t
                    vel = 0f
                    offset = Offset.Zero
                    spring.snapTo(Offset(t, 0f))
                    tailSpring.snapTo(Offset(t, 0f))
                    shift.snapTo(Offset.Zero)
                    wakeChannel.receive()
                    continue
                }
                val dt = spring.awaitFrameDelta()
                // 挂起等帧期间可能发生了按下、移动或释放事件，唤醒后必须立即重读本帧最新目标，杜绝首帧沿旧目标反向拖拽
                val liveTarget = target(n, selected(), link)
                val liveSwiping = link != null && !link.swipe.isNaN()
                if (wasSwiping && !liveSwiping && !held && link != null) {
                    spring.inheritVelocity(Offset(link.handoff, 0f))
                }
                wasSwiping = liveSwiping
                // 按住标签栏、拖页面时都是跟手的紧弹簧
                val follow = held || liveSwiping
                spring.response = if (follow) 0.22f else 0.42f
                spring.dampingRatio = if (follow) 0.86f else 0.72f
                pos = spring.step(Offset(liveTarget, 0f), dt).x
                vel = spring.velocity.x
                tailSpring.response = if (follow) 0.16f else 0.24f
                tail = tailSpring.step(Offset(pos, 0f), dt).x
                val d = drag
                val barSize = bar()
                val shiftTarget = if (held) {
                    Offset(
                        rubberBand(d.x, barSize.width.coerceAtLeast(1f), maxShift.x),
                        rubberBand(d.y, (barSize.height * 4f).coerceAtLeast(1f), maxShift.y),
                    )
                } else {
                    Offset.Zero
                }
                offset = shift.step(shiftTarget, dt)
                val k = pos.roundToInt().coerceIn(0, n - 1)
                if (held && dragging && k != nearest) onTick()
                nearest = k
            }
        } finally {
            unbind?.invoke()
        }
    }
}

internal fun Rect.scaleAround(sx: Float, sy: Float): Rect {
    val c = center
    val hw = width * sx / 2f
    val hh = height * sy / 2f
    return Rect(c.x - hw, c.y - hh, c.x + hw, c.y + hh)
}
