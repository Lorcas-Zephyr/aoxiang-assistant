// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ln
import ui.feice.mochi.effect.overscroll.cresto.OffsetOverscrollEffect

/**
 * 滚动到尽头后继续拖动时的弹性。
 *
 * @property rubberBand 能拉出多远，数值越小越拉不动。
 * @property stiffness 松手后弹回的速度，数值越大越快。
 * @property dampingRatio 弹回时的稳定程度。`1f` 表示直接停下，更小时会来回晃动。
 */
@Immutable
public data class MochiOverscrollSpec(val rubberBand: Float = 0.65f, val stiffness: Float = 150f, val dampingRatio: Float = 1f)

/** 滚动到尽头时的弹性效果，用 [rememberMochiOverscrollEffect] 创建，传给滚动容器的 `overscrollEffect`。 */
@Stable
public class MochiOverscrollEffect(spec: MochiOverscrollSpec = MochiOverscrollSpec()) : OverscrollEffect {
    /** 弹性的强弱，可以随时修改。 */
    public var spec: MochiOverscrollSpec by mutableStateOf(spec)

    internal var sheetTopHandOff: Boolean = false
    internal var contained: Boolean = false

    private val delegate = OffsetOverscrollEffect(
        animationSpec = { spring(this.spec.dampingRatio, this.spec.stiffness, 0.5f) },
        maxFraction = { this.spec.rubberBand },
        allowPositiveVertical = { !sheetTopHandOff || contained },
    )

    /** 内容当前被拉出多远，单位为像素。可以用来让标题等元素一起变化。 */
    public val offset: Offset get() = delegate.visibleOffset

    /** 越界是不是手指正拖着：松手后的惯性撞到边、回弹都是 false。下拉刷新只认手指拉出来的位移 */
    internal var dragging: Boolean by mutableStateOf(false)
        private set

    // 沿用上游的 false：回弹视觉动画不会让新的点击被当成“仅停止滚动”。
    override val isInProgress: Boolean get() = delegate.isInProgress
    override val node: DelegatableNode get() = delegate.node

    // mochiContainedScroll 挡在外层前面吃掉的剩余：只在自己的滚动、惯性进行中记，交回 Cresto 当成没被消耗，照常回弹
    private var scrolling = false
    private var flinging = false
    private var heldScroll = Offset.Zero
    private var heldFling = Velocity.Zero

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        dragging = source == NestedScrollSource.UserInput && !delegate.isWheelInput
        return delegate.applyToScroll(delta, source) { d ->
            scrolling = true
            heldScroll = Offset.Zero
            val consumed = try {
                performScroll(d)
            } finally {
                scrolling = false
            }
            consumed - heldScroll
        }
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        dragging = false
        delegate.applyToFling(velocity) { v ->
            flinging = true
            heldFling = Velocity.Zero
            val consumed = try {
                performFling(v)
            } finally {
                flinging = false
            }
            consumed - heldFling
        }
    }

    /** [mochiContainedScroll] 挂的连接：吃掉内层滚到头剩下的位移和速度，外层收不到 */
    internal val containment: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (scrolling) heldScroll += available
            return available
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (flinging) heldFling += available
            return available
        }
    }
}

/**
 * 用于页面里的小块滚动区域，让它滚到尽头时只在自己内部回弹，不带动外面的页面。
 *
 * 写在滚动修饰符前面，并把同一个 [effect] 传给滚动容器：
 *
 * ```kotlin
 * val overscroll = rememberMochiOverscrollEffect()
 * LazyColumn(
 *     Modifier.height(320.dp).mochiContainedScroll(overscroll),
 *     overscrollEffect = overscroll,
 * ) { items(messages) { MessageRow(it) } }
 * ```
 *
 * @param effect 与滚动容器相同的弹性效果。
 */
public fun Modifier.mochiContainedScroll(effect: MochiOverscrollEffect): Modifier {
    effect.contained = true
    return nestedScroll(effect.containment)
}

@Immutable
private class SheetBodyOverscrollFactory(val spec: MochiOverscrollSpec) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = MochiOverscrollEffect(spec).apply {
        sheetTopHandOff = true
    }

    override fun equals(other: Any?): Boolean = other is SheetBodyOverscrollFactory && other.spec == spec
    override fun hashCode(): Int = spec.hashCode() * 31 + 1
}

/**
 * 底部面板内部主滚动容器越界工厂：在列表顶部向下拉动或惯性回顶时不累积列表自身的顶部正向橡皮筋偏移，
 * 将顶部下拉余量直接交还给外层 `MochiSheet` 跟手下移，避免长时越界回弹吞噬后续面板下拉手势；
 * 底部上拉越界、横向滚动条带与显式挂载 [mochiContainedScroll] 的局部滚动容器保留完整橡皮筋回弹。
 */
@Composable
internal fun ProvideMochiSheetBodyOverscroll(content: @Composable () -> Unit) {
    val current = LocalOverscrollFactory.current
    val spec = when (current) {
        is MochiOverscrollFactory -> current.spec
        is SheetBodyOverscrollFactory -> current.spec
        else -> null
    }
    if (spec == null) {
        content()
    } else {
        val factory = remember(spec) { SheetBodyOverscrollFactory(spec) }
        CompositionLocalProvider(LocalOverscrollFactory provides factory, content = content)
    }
}

/** 为一部分界面里的所有滚动容器创建弹性效果。通常直接用 [ProvideMochiOverscroll]。 */
@Immutable
public class MochiOverscrollFactory(public val spec: MochiOverscrollSpec = MochiOverscrollSpec()) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = MochiOverscrollEffect(spec)
    override fun equals(other: Any?): Boolean = other is MochiOverscrollFactory && other.spec == spec
    override fun hashCode(): Int = spec.hashCode()
}

/**
 * 让里面所有的列表和滚动容器在尽头处有弹性。通常在应用根部、`MochiTheme` 里面使用一次。
 *
 * @param spec 弹性的强弱。
 * @param content 应用内容。
 */
@Composable
public fun ProvideMochiOverscroll(spec: MochiOverscrollSpec = MochiOverscrollSpec(), content: @Composable () -> Unit) {
    val factory = remember(spec) { MochiOverscrollFactory(spec) }
    CompositionLocalProvider(LocalOverscrollFactory provides factory, content = content)
}

/**
 * 创建并记住单个滚动容器的弹性效果。整个应用统一使用时用 [ProvideMochiOverscroll]。
 *
 * @param spec 弹性的强弱。
 */
@Composable
public fun rememberMochiOverscrollEffect(spec: MochiOverscrollSpec = MochiOverscrollSpec()): MochiOverscrollEffect {
    val effect = remember { MochiOverscrollEffect(spec) }
    effect.spec = spec
    return effect
}

/** 惯性滚动的减速率和 [flingBehavior] 实现。 */
public object MochiScrollDefaults {
    /** 默认自然减速：每毫秒保留 0.998 的速度，与 Normal 一致 */
    public const val DecelerationDefault: Float = 0.998f

    /** 普通滚动的减速程度，松手后滑得较远。 */
    public const val DecelerationNormal: Float = 0.998f

    /** 较快的减速程度，松手后很快停下，适合分页内容。 */
    public const val DecelerationFast: Float = 0.99f

    /**
     * 创建松手后继续滑动的行为，传给滚动容器的 `flingBehavior`。
     *
     * @param decelerationRate 每毫秒保留多少速度，越接近 `1f` 滑得越远。
     */
    @Composable
    public fun flingBehavior(decelerationRate: Float = DecelerationDefault): FlingBehavior {
        val stop = with(LocalDensity.current) { FlingStopVelocity.toPx() }
        return remember(decelerationRate, stop) { MochiFlingBehavior(decelerationRate, stop) }
    }
}

/**
 * 接近静止才结束；默认减速率下剩余路程约 0.5dp，避免在仍明显滑动时突然截断。
 */
internal val FlingStopVelocity = 1.dp

internal class MochiFlingBehavior(
    rate: Float,
    private val stopVelocity: Float,
    private val ignoreWheelVelocity: Boolean = true,
    private val onVelocityChanged: (Float) -> Unit = {},
) : FlingBehavior {
    // exponentialDecay：v(t) = v0·e^(−4.2·m·t)；要 v0·rate^(1000·t)，所以 m = −1000·ln(rate) / 4.2
    private val decay = exponentialDecay<Float>(
        frictionMultiplier = -1000f * ln(rate.coerceIn(0.9f, 0.9999f)) / 4.2f,
        absVelocityThreshold = stopVelocity,
    )

    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if ((ignoreWheelVelocity && WheelScrollTracker.wheelActive) || abs(initialVelocity) <= stopVelocity) {
            onVelocityChanged(0f)
            return 0f
        }
        var left = 0f
        var last = 0f
        onVelocityChanged(initialVelocity)
        try {
            AnimationState(0f, initialVelocity).animateDecay(decay) {
                val d = value - last
                val consumed = scrollBy(d)
                last = value
                onVelocityChanged(velocity)
                // 自然减速完成返回 0；只有真正撞到边缘才返回残速，防止列表停下后又冒出一段回弹。
                if (abs(d - consumed) > 0.5f) {
                    left = velocity
                    cancelAnimation()
                }
            }
        } finally {
            onVelocityChanged(0f)
        }
        return left
    }
}
