// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.symbol

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.effect.symbol.MochiSymbolEffectDefaults as D

/**
 * 在 [trigger] 变化时让图标播放一次动画，例如收到新消息时晃动铃铛。
 * 需要在某个状态期间持续播放时，用带 `isActive` 参数的重载。
 *
 * ```kotlin
 * MochiSymbol(
 *     bell,
 *     contentDescription = "通知",
 *     modifier = Modifier.mochiSymbolEffect(
 *         MochiSymbolEffect.Wiggle(),
 *         trigger = unreadCount.takeIf { it > 0 },
 *         transformOrigin = TransformOrigin(0.5f, 0.1f),
 *     ),
 * )
 * ```
 *
 * @param effect 要播放的动画。
 * @param trigger 变成新的值时播放。`null`、`false` 和第一次显示时不播放。
 * @param options 播放次数和速度。
 * @param transformOrigin 缩放和旋转的中心点。
 */
public fun Modifier.mochiSymbolEffect(
    effect: MochiDiscreteSymbolEffect,
    trigger: Any?,
    options: MochiSymbolEffectOptions = MochiSymbolEffectOptions.Default,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
): Modifier = this then SymbolEffectElement(effect, true, trigger, false, options, transformOrigin)

/**
 * 在 [isActive] 为 `true` 期间持续播放动画，例如正在录音。变为 `false` 后平滑停下。
 *
 * @param effect 要播放的动画。
 * @param isActive 是否正在进行，由真实状态决定。
 * @param options 播放速度。
 * @param transformOrigin 缩放和旋转的中心点。
 */
public fun Modifier.mochiSymbolEffect(
    effect: MochiIndefiniteSymbolEffect,
    isActive: Boolean,
    options: MochiSymbolEffectOptions = MochiSymbolEffectOptions.Default,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
): Modifier = this then SymbolEffectElement(effect, false, null, isActive, options, transformOrigin)

private class SymbolEffectElement(
    val effect: MochiSymbolEffect,
    val discrete: Boolean,
    val trigger: Any?,
    val isActive: Boolean,
    val options: MochiSymbolEffectOptions,
    val origin: TransformOrigin,
) : ModifierNodeElement<SymbolEffectNode>() {
    override fun create(): SymbolEffectNode = SymbolEffectNode(effect, discrete, trigger, isActive, options, origin)

    override fun update(node: SymbolEffectNode) {
        node.update(effect, discrete, trigger, isActive, options, origin)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiSymbolEffect"
        properties["effect"] = effect
        properties["trigger"] = trigger
        properties["isActive"] = isActive
        properties["options"] = options
    }

    override fun equals(other: Any?): Boolean = other is SymbolEffectElement &&
        other.effect == effect &&
        other.discrete == discrete &&
        other.trigger == trigger &&
        other.isActive == isActive &&
        other.options == options &&
        other.origin == origin

    override fun hashCode(): Int {
        var h = effect.hashCode()
        h = h * 31 + discrete.hashCode()
        h = h * 31 + trigger.hashCode()
        h = h * 31 + isActive.hashCode()
        h = h * 31 + options.hashCode()
        return h * 31 + origin.hashCode()
    }
}

private class SymbolEffectNode(
    private var effect: MochiSymbolEffect,
    private var discrete: Boolean,
    private var lastTrigger: Any?,
    private var wantActive: Boolean,
    private var options: MochiSymbolEffectOptions,
    origin: TransformOrigin,
) : Modifier.Node(),
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode {
    private var origin by mutableStateOf(origin)
    private val frame = SymbolFrame()
    private val probe = SymbolFrame()

    /** 只在开始 / 结束时切换：静止时不挂图层 */
    private var layered by mutableStateOf(false)
    private var loop: Job? = null

    /** 每次开新循环加一，旧循环取消后迟到的收尾不会把新一轮的状态清掉 */
    private var generation = 0
    private var rtl = false
    private var reduced = false

    // 离散
    private var playing: MochiDiscreteSymbolEffect? = null
    private var period = 1f
    private var time by mutableFloatStateOf(0f)
    private var end = 0f

    // 状态
    private var clock = 0f
    private val amountSpring = SymbolSpring()
    private var amount by mutableFloatStateOf(0f)
    private var phase by mutableFloatStateOf(0f)
    private var spin by mutableFloatStateOf(0f)
    private var spinVelocity = 0f
    private var stopping = false
    private var stopFrom = 0f
    private var stopDistance = 0f
    private var stopDuration = 0f
    private var stopElapsed = 0f

    private val speed: Float get() = options.speed.coerceAtLeast(0.01f)

    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        val f = frame
        if (discrete) {
            val e = playing
            val t = time
            if (e == null) {
                f.reset()
            } else {
                val local = t - floor(t / period) * period
                if (reduced) f.dip(local, period) else f.discrete(e, local, rtl)
            }
        } else {
            val e = effect as? MochiIndefiniteSymbolEffect
            if (e == null) f.reset() else f.indefinite(e, amount, phase, spin, reduced)
        }
        scaleX = f.scaleX
        scaleY = f.scaleY
        translationX = f.tx * size.width
        translationY = f.ty * size.height
        rotationZ = f.rotation
        alpha = f.alpha.coerceIn(0f, 1f)
        transformOrigin = origin
    }

    fun update(
        effect: MochiSymbolEffect,
        discrete: Boolean,
        trigger: Any?,
        isActive: Boolean,
        options: MochiSymbolEffectOptions,
        origin: TransformOrigin,
    ) {
        val prevEffect = this.effect
        this.effect = effect
        this.options = options
        this.origin = origin
        if (discrete != this.discrete) {
            // 调用处在两个重载之间换了：前一种的进度作废
            stopLoop()
            this.discrete = discrete
            lastTrigger = trigger
            wantActive = false
        }
        if (discrete) {
            onTrigger(trigger)
        } else {
            if (prevEffect != effect && effect !is MochiSymbolEffect.Rotate) {
                stopping = false
                spin = 0f
                spinVelocity = 0f
            }
            if (isActive == wantActive && prevEffect != effect && isAttached && (wantActive || layered)) {
                onIndefiniteEffectChanged(prevEffect, effect)
            } else {
                setActive(isActive)
            }
        }
    }

    private fun onIndefiniteEffectChanged(prev: MochiSymbolEffect, next: MochiSymbolEffect) {
        if (!wantActive || next !is MochiIndefiniteSymbolEffect) return
        reduced = isReduceMotion()
        if (next is MochiSymbolEffect.Scale) {
            val prevScale = if (prev is MochiSymbolEffect.Scale) {
                val prevTarget = if (prev.direction == MochiSymbolScaleDirection.Up) D.ScaleUp else D.ScaleDown
                1f + (prevTarget - 1f) * amount
            } else {
                1f
            }
            val nextTarget = if (next.direction == MochiSymbolScaleDirection.Up) D.ScaleUp else D.ScaleDown
            amountSpring.snap((prevScale - 1f) / (nextTarget - 1f))
            if (reduced) {
                amountSpring.snap(1f)
            } else {
                amountSpring.retarget(1f, clock, SymbolCurves.ScaleInResponse, SymbolCurves.ScaleInDamping)
            }
        } else {
            if (prev is MochiSymbolEffect.Scale) {
                amountSpring.snap(0f)
                phase = 0f
            }
            amountSpring.retarget(1f, clock, SymbolCurves.FadeInResponse, 1f)
        }
        amount = amountSpring.value(clock)
        layered = true
        startLoop()
    }

    override fun onAttach() {
        if (!discrete && wantActive) {
            wantActive = false
            setActive(true)
        }
    }

    override fun onDetach() {
        // coroutineScope 随节点取消，循环的 finally 会收尾；这里先让状态回到静止，复用时从头开始
        stopLoop()
    }

    private fun stopLoop() {
        loop?.cancel()
        loop = null
        generation++
        resetAll()
    }

    private fun resetAll() {
        playing = null
        time = 0f
        end = 0f
        clock = 0f
        amountSpring.snap(0f)
        amount = 0f
        phase = 0f
        spin = 0f
        spinVelocity = 0f
        stopping = false
        layered = false
    }

    private fun onTrigger(t: Any?) {
        if (t == lastTrigger) return
        lastTrigger = t
        if (t == null || t == false || !isAttached) return
        val e = effect as? MochiDiscreteSymbolEffect ?: return
        val reduce = isReduceMotion()
        val cycles = options.repeatCount.coerceAtLeast(1)
        val running = loop?.isActive == true && playing != null
        if (running && playing == e && reduced == reduce) {
            val idx = floor(time / period)
            val local = time - idx * period
            if (reduce) probe.dip(local, period) else probe.discrete(e, local, rtl)
            if (probe.deviation() < RestartDeviation) {
                // 这一遍已经回到静止附近：直接从头再来，看不出跳
                time = 0f
                end = cycles * period
            } else {
                // 正在动作中途：排在这一遍之后，最多再播 cycles 遍
                end = max(end, (idx + 1f + cycles) * period)
            }
            return
        }
        playing = e
        reduced = reduce
        period = if (reduce) D.ReducedDipMillis / 1000f else discretePeriod(e)
        time = 0f
        end = cycles * period
        layered = true
        startLoop()
    }

    private fun setActive(active: Boolean) {
        val was = wantActive
        wantActive = active
        if (!isAttached || discrete || active == was) return
        val e = effect as? MochiIndefiniteSymbolEffect ?: return
        val running = loop?.isActive == true || layered
        if (active) {
            if (!running) {
                reduced = isReduceMotion()
                clock = 0f
                phase = 0f
                spin = 0f
                spinVelocity = 0f
                amountSpring.snap(0f)
            }
            if (stopping) {
                // 减速停转途中又开了：从当前转速接着加速，不顿一下
                val u = (stopElapsed / stopDuration).coerceIn(0f, 1f)
                spinVelocity = 2f * stopDistance / stopDuration * (1f - u)
                stopping = false
            }
            if (e is MochiSymbolEffect.Scale) {
                if (reduced) {
                    amountSpring.snap(
                        1f,
                    )
                } else {
                    amountSpring.retarget(1f, clock, SymbolCurves.ScaleInResponse, SymbolCurves.ScaleInDamping)
                }
            } else {
                amountSpring.retarget(1f, clock, SymbolCurves.FadeInResponse, 1f)
            }
        } else {
            if (e is MochiSymbolEffect.Scale) {
                if (reduced) amountSpring.snap(0f) else amountSpring.retarget(0f, clock, SymbolCurves.ScaleOutResponse, 1f)
            } else {
                amountSpring.retarget(0f, clock, SymbolCurves.FadeOutResponse, 1f)
            }
            if (e is MochiSymbolEffect.Rotate && !reduced) beginStop()
        }
        amount = amountSpring.value(clock)
        layered = true
        startLoop()
    }

    /** 停转：转完当前这圈，用二次缓出减速，起始转速和当前一致；剩下的角度太少就多转一圈，免得急刹 */
    private fun beginStop() {
        val full = 360f / (D.RotatePeriodMillis / 1000f)
        val s = (spin % 360f + 360f) % 360f
        stopFrom = s
        stopElapsed = 0f
        stopping = true
        if (spinVelocity < full * SlowSpin && s < 45f) {
            // 刚起转就关了：不再硬转一整圈，直接缓回原角度
            stopDistance = -s
            stopDuration = SymbolCurves.MinStopSeconds * 2f
            return
        }
        val v = max(spinVelocity, full * SlowSpin)
        var d = 360f - s
        if (d < v * SymbolCurves.MinStopSeconds * 2f) d += 360f
        stopDistance = d
        stopDuration = 2f * d / v
    }

    private fun keepRunning(): Boolean = if (discrete) {
        playing != null && time < end
    } else {
        val e = effect as? MochiIndefiniteSymbolEffect
        val continuous = wantActive && e != null && e.isContinuous()
        continuous || stopping || !amountSpring.settled(clock)
    }

    private fun step(dt: Float) {
        val sdt = dt * speed
        if (discrete) {
            time = minOf(end, time + sdt)
            return
        }
        clock += dt
        amount = amountSpring.value(clock)
        phase += sdt
        val e = effect
        if (e is MochiSymbolEffect.Rotate && !reduced) {
            if (stopping) {
                stopElapsed += sdt
                val u = (stopElapsed / stopDuration).coerceIn(0f, 1f)
                val k = 1f - u
                spin = (stopFrom + stopDistance * (1f - k * k)) % 360f
                if (u >= 1f) {
                    stopping = false
                    spin = 0f
                    spinVelocity = 0f
                }
            } else if (wantActive) {
                val target = 360f / (D.RotatePeriodMillis / 1000f)
                spinVelocity += (target - spinVelocity) * (1f - exp(-sdt / SymbolCurves.SpinRamp))
                spin = (spin + spinVelocity * sdt) % 360f
            }
        }
    }

    private fun startLoop() {
        if (loop?.isActive == true) return
        val gen = ++generation
        loop = coroutineScope.launch {
            var last = -1L
            try {
                while (keepRunning()) {
                    withFrameNanos { now ->
                        val dt = if (last < 0L) 0f else ((now - last) / 1_000_000_000f).coerceIn(0f, MaxFrameStep)
                        last = now
                        step(dt)
                    }
                }
            } finally {
                if (generation == gen) settle()
            }
        }
    }

    /** 循环结束：离散效果和关掉的状态效果回到静止、拿掉图层；开着的缩放停在目标大小（图层留着） */
    private fun settle() {
        loop = null
        if (!discrete && wantActive && effect is MochiSymbolEffect.Scale) {
            amount = amountSpring.goal
            return
        }
        resetAll()
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        rtl = layoutDirection == LayoutDirection.Rtl
        val p = measurable.measure(constraints)
        return layout(p.width, p.height) {
            if (layered) p.placeWithLayer(0, 0, layerBlock = layerBlock) else p.place(0, 0)
        }
    }
}

/** 重复触发时，离静止小于这个程度就直接从头再来（缩放 2%、位移 2%、角度约 2°、透明度 2%） */
private const val RestartDeviation = 0.02f

/** 停转时转速低于满速的这个比例算「刚起转」 */
private const val SlowSpin = 0.35f

/** 单帧最多推进的时间（秒）：卡了一下之后不一下子跳到末尾 */
private const val MaxFrameStep = 0.1f
