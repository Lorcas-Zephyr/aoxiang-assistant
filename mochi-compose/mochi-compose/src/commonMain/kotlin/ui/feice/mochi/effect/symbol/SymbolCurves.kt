// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.symbol

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.effect.symbol.MochiSymbolEffectDefaults as D

private const val TwoPi = (2.0 * PI).toFloat()

/** 阻尼弹簧在 t 时刻离目标的位移：a = 初始位移，b 由初速度定（见 [SymbolSpring.retarget]） */
private fun springOffset(t: Float, a: Float, b: Float, omega: Float, zeta: Float, omegaD: Float): Float {
    val e = exp(-zeta * omega * t)
    return if (zeta < 1f) e * (a * cos(omegaD * t) + b * sin(omegaD * t)) else e * (a + b * t)
}

private fun dampedOmega(omega: Float, zeta: Float): Float = if (zeta < 1f) omega * sqrt(1f - zeta * zeta) else 0f

/**
 * 一串首尾相接的弹簧：每段从上一段的峰值（速度为 0 的那一刻）出发弹向自己的目标，最后一段弹到停稳。
 * 速度处处连续，所以「先压、再弹起、再落回」这种多段动作没有折角。全部是解析解，按时间直接求值、不积分。
 *
 * @param segments 每段三个数：目标、response（秒）、阻尼比（前几段必须 < 1，才有峰值）
 * @param eps 最后一段余振小于它就算停稳
 */
internal class SpringChain(start: Float, segments: FloatArray, eps: Float) {
    private val n = segments.size / 3
    private val targets = FloatArray(n)
    private val offsets = FloatArray(n)
    private val bs = FloatArray(n)
    private val omegas = FloatArray(n)
    private val zetas = FloatArray(n)
    private val omegaDs = FloatArray(n)
    private val starts = FloatArray(n)

    /** 整串的时长（秒） */
    val duration: Float

    init {
        var from = start
        var t = 0f
        var total = 0f
        for (i in 0 until n) {
            val target = segments[i * 3]
            val omega = TwoPi / segments[i * 3 + 1]
            val zeta = segments[i * 3 + 2]
            val omegaD = dampedOmega(omega, zeta)
            val a = from - target
            targets[i] = target
            offsets[i] = a
            bs[i] = if (zeta < 1f) zeta * omega * a / omegaD else omega * a
            omegas[i] = omega
            zetas[i] = zeta
            omegaDs[i] = omegaD
            starts[i] = t
            if (i < n - 1) {
                val peak = (PI / omegaD).toFloat()
                from = target + springOffset(peak, a, bs[i], omega, zeta, omegaD)
                t += peak
            } else {
                val k = if (zeta < 1f) 1f / sqrt(1f - zeta * zeta) else 2f
                val settle = if (abs(a) * k <= eps) 0f else ln(abs(a) * k / eps) / (zeta * omega)
                total = t + settle
            }
        }
        duration = total
    }

    fun value(t: Float): Float {
        var i = n - 1
        while (i > 0 && t < starts[i]) i--
        val lt = (t - starts[i]).coerceAtLeast(0f)
        return targets[i] + springOffset(lt, offsets[i], bs[i], omegas[i], zetas[i], omegaDs[i])
    }
}

/**
 * 可以随时改目标的弹簧（状态效果开 / 关的强度用）：改目标时从当前位置和速度接着走，不跳。
 * 时间由调用方给（秒），解析求值、不积分，和帧率无关。
 */
internal class SymbolSpring {
    private var target = 0f
    private var a = 0f
    private var b = 0f
    private var t0 = 0f
    private var omega = 1f
    private var zeta = 1f
    private var omegaD = 0f

    fun snap(value: Float) {
        target = value
        a = 0f
        b = 0f
    }

    fun retarget(newTarget: Float, now: Float, responseSeconds: Float, damping: Float) {
        val x = value(now)
        val v = velocity(now)
        target = newTarget
        t0 = now
        omega = TwoPi / responseSeconds
        zeta = damping
        omegaD = dampedOmega(omega, zeta)
        a = x - newTarget
        b = if (zeta < 1f) (v + zeta * omega * a) / omegaD else v + omega * a
    }

    fun value(now: Float): Float = target + springOffset((now - t0).coerceAtLeast(0f), a, b, omega, zeta, omegaD)

    private fun velocity(now: Float): Float {
        val t = (now - t0).coerceAtLeast(0f)
        val e = exp(-zeta * omega * t)
        return if (zeta < 1f) {
            val c = cos(omegaD * t)
            val s = sin(omegaD * t)
            e * ((-zeta * omega * a + omegaD * b) * c + (-zeta * omega * b - omegaD * a) * s)
        } else {
            e * (b - omega * (a + b * t))
        }
    }

    fun settled(now: Float): Boolean = abs(value(now) - target) < 0.001f && abs(velocity(now)) < 0.01f

    val goal: Float get() = target
}

/** 预先算好的几条曲线（近似 iOS 观感，见 [MochiSymbolEffectDefaults]） */
internal object SymbolCurves {
    /** 压扁 → 弹起到 Peak → 落回 1 */
    val BounceUp = SpringChain(
        1f,
        floatArrayOf(D.BounceUpSquash, 0.1f, 0.8f, D.BounceUpPeak, 0.3f, 0.75f, 1f, 0.34f, 0.55f),
        0.002f,
    )

    /** 压到 Depth（约 75ms）→ 按 MochiMotionTokens.Bounce（0.34s / 0.55）弹回 */
    val BounceDown = SpringChain(1f, floatArrayOf(D.BounceDownDepth, 0.08f, 0.85f, 1f, 0.34f, 0.55f), 0.002f)

    /** 0 → 1 圈，带约 1.5% 的过冲 */
    val Rotate = SpringChain(0f, floatArrayOf(1f, D.RotateResponseMillis / 1000f, 0.8f), 0.001f)

    /** 强调放大：到 ScaleUp 的峰值后弹回 1 */
    val EmphasisUp = SpringChain(1f, floatArrayOf(D.ScaleUp, 0.3f, 0.7f, 1f, 0.36f, 0.78f), 0.002f)

    /** 强调缩小 */
    val EmphasisDown = SpringChain(1f, floatArrayOf(D.ScaleDown, 0.3f, 0.7f, 1f, 0.36f, 0.78f), 0.002f)

    /** 状态缩放：进入用 Pop 档的手感（0.36s / 0.78），退出临界阻尼 */
    const val ScaleInResponse = 0.36f
    const val ScaleInDamping = 0.78f
    const val ScaleOutResponse = 0.3f

    /** 脉冲 / 呼吸的强度：开始时临界阻尼淡入，结束时稍慢一点回到静止 */
    const val FadeInResponse = 0.28f
    const val FadeOutResponse = 0.4f

    /** 状态旋转：起转的加速时间常数（秒）和停转时至少要留出的减速角度（转速的这个比例，秒） */
    const val SpinRamp = 0.15f
    const val MinStopSeconds = 0.15f
}

/** 0 → 1 → 0 的余弦起伏，u 为一个周期里的进度 */
internal fun cosBump(u: Float): Float = 0.5f - 0.5f * cos(TwoPi * u)

/** 第一峰约 0.78，用它归一到 1 */
private const val WiggleNorm = 1.285f

/** 晃动波形（u ∈ 0..1）：两个来回，(1−u)² 衰减；开头 8% 渐入，结尾位移和速度都归零 */
internal fun wiggleWave(u: Float): Float {
    if (u <= 0f || u >= 1f) return 0f
    val rise = if (u < 0.08f) {
        val k = 1f - u / 0.08f
        1f - k * k
    } else {
        1f
    }
    val decay = (1f - u) * (1f - u)
    return sin(2f * TwoPi * u) * decay * rise * WiggleNorm
}

/** 一帧的图层变换：位移按内容宽高的比例 */
internal class SymbolFrame {
    var scaleX = 1f
    var scaleY = 1f
    var tx = 0f
    var ty = 0f
    var rotation = 0f
    var alpha = 1f

    fun reset() {
        scaleX = 1f
        scaleY = 1f
        tx = 0f
        ty = 0f
        rotation = 0f
        alpha = 1f
    }

    private fun scale(s: Float) {
        scaleX = s
        scaleY = s
    }

    /** 离静止有多远（0 = 完全静止）：重复触发时用来判断能不能直接从头开始而看不出跳 */
    fun deviation(): Float {
        val r = abs(rotation) % 360f
        val rot = minOf(r, 360f - r) / 90f
        return maxOf(maxOf(abs(scaleX - 1f), abs(scaleY - 1f), abs(tx)), maxOf(abs(ty), abs(1f - alpha), rot))
    }

    /** 减弱动态效果时的离散效果：只有一次透明度起伏 */
    fun dip(local: Float, period: Float) {
        reset()
        alpha = 1f - D.ReducedDip * sin(PI.toFloat() * (local / period).coerceIn(0f, 1f))
    }

    fun discrete(effect: MochiDiscreteSymbolEffect, local: Float, rtl: Boolean) {
        reset()
        when (effect) {
            is MochiSymbolEffect.Bounce -> if (effect.direction == MochiSymbolBounceDirection.Up) {
                val s = SymbolCurves.BounceUp.value(local)
                scale(s)
                ty = -max(0f, s - 1f) * D.BounceLift
            } else {
                val s = SymbolCurves.BounceDown.value(local)
                scale(s)
                ty = max(0f, 1f - s) * D.BounceSink
            }

            is MochiSymbolEffect.Wiggle -> {
                val w = wiggleWave(local / (D.WiggleDurationMillis / 1000f))
                when (effect.direction) {
                    MochiSymbolWiggleDirection.Left -> tx = -w * D.WiggleOffset
                    MochiSymbolWiggleDirection.Right -> tx = w * D.WiggleOffset
                    MochiSymbolWiggleDirection.Forward -> tx = (if (rtl) -w else w) * D.WiggleOffset
                    MochiSymbolWiggleDirection.Backward -> tx = (if (rtl) w else -w) * D.WiggleOffset
                    MochiSymbolWiggleDirection.Up -> ty = -w * D.WiggleOffset
                    MochiSymbolWiggleDirection.Down -> ty = w * D.WiggleOffset
                    MochiSymbolWiggleDirection.Clockwise -> rotation = w * D.WiggleAngle
                    MochiSymbolWiggleDirection.CounterClockwise -> rotation = -w * D.WiggleAngle
                }
            }

            is MochiSymbolEffect.Rotate -> {
                val sign = if (effect.direction == MochiSymbolRotateDirection.Clockwise) 1f else -1f
                rotation = sign * 360f * SymbolCurves.Rotate.value(local)
            }

            is MochiSymbolEffect.Scale -> scale(
                if (effect.direction == MochiSymbolScaleDirection.Up) {
                    SymbolCurves.EmphasisUp.value(local)
                } else {
                    SymbolCurves.EmphasisDown.value(local)
                },
            )

            MochiSymbolEffect.Pulse -> alpha = 1f - (1f - D.PulseMinAlpha) * cosBump(local / (D.PulsePeriodMillis / 1000f))

            is MochiSymbolEffect.Breathe -> {
                val f = cosBump(local / (D.BreathePeriodMillis / 1000f))
                scale(1f + (D.BreatheScale - 1f) * f)
                if (effect.pulse) alpha = 1f - (1f - D.BreatheMinAlpha) * f
            }
        }
    }

    /**
     * 状态效果：[amount] 是开 / 关的强度（弹簧，缩放可以略过冲），[phase] 是开着期间走过的时间（秒，已乘速度），
     * [spin] 是旋转角度（度）。
     */
    fun indefinite(effect: MochiIndefiniteSymbolEffect, amount: Float, phase: Float, spin: Float, reduced: Boolean) {
        reset()
        val k = amount.coerceIn(0f, 1f)
        when (effect) {
            is MochiSymbolEffect.Rotate -> if (reduced) {
                alpha = 1f - (1f - D.PulseMinAlpha) * cosBump(phase / (D.PulsePeriodMillis / 1000f)) * k
            } else {
                rotation = if (effect.direction == MochiSymbolRotateDirection.Clockwise) spin else -spin
            }

            is MochiSymbolEffect.Scale -> {
                val target = if (effect.direction == MochiSymbolScaleDirection.Up) D.ScaleUp else D.ScaleDown
                scale(1f + (target - 1f) * amount)
            }

            MochiSymbolEffect.Pulse -> alpha = 1f - (1f - D.PulseMinAlpha) * cosBump(phase / (D.PulsePeriodMillis / 1000f)) * k

            is MochiSymbolEffect.Breathe -> {
                val f = cosBump(phase / (D.BreathePeriodMillis / 1000f)) * k
                if (!reduced) scale(1f + (D.BreatheScale - 1f) * f)
                if (effect.pulse || reduced) alpha = 1f - (1f - D.BreatheMinAlpha) * f
            }
        }
    }
}

/** 离散效果一遍的时长（秒，原速） */
internal fun discretePeriod(effect: MochiDiscreteSymbolEffect): Float = when (effect) {
    is MochiSymbolEffect.Bounce -> if (effect.direction == MochiSymbolBounceDirection.Up) {
        SymbolCurves.BounceUp.duration
    } else {
        SymbolCurves.BounceDown.duration
    }

    is MochiSymbolEffect.Wiggle -> D.WiggleDurationMillis / 1000f

    is MochiSymbolEffect.Rotate -> SymbolCurves.Rotate.duration

    is MochiSymbolEffect.Scale -> if (effect.direction == MochiSymbolScaleDirection.Up) {
        SymbolCurves.EmphasisUp.duration
    } else {
        SymbolCurves.EmphasisDown.duration
    }

    MochiSymbolEffect.Pulse -> D.PulsePeriodMillis / 1000f

    is MochiSymbolEffect.Breathe -> D.BreathePeriodMillis / 1000f
}

/** 状态效果开着时是否需要每帧走（缩放到位后就不用了） */
internal fun MochiIndefiniteSymbolEffect.isContinuous(): Boolean = this !is MochiSymbolEffect.Scale
