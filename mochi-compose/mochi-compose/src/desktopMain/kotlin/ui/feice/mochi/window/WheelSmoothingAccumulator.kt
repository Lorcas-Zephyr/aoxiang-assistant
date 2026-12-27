// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import kotlin.math.abs
import kotlin.math.exp

/**
 * 与帧率无关的连续时间指数衰减滚轮平滑累加器（对齐 Windows 原生 WinUI 3 / DirectManipulation 滚轮速度曲线）：
 * - 拨动瞬间（`t = 0ms`）立即输出首帧位移，消除起手死区与输入滞后；
 * - 后续每帧按 `1 - exp(-dt / tauMs)` 指数收敛，连续拨轮时余量直接叠加、速度一阶连续提速；
 * - 反向拨轮立即清空旧方向余量瞬间换向，收尾小于阈值时一次吐清保证总位移严格守恒。
 */
internal class WheelSmoothingAccumulator(
    private val tauMs: Double = DefaultTauMs,
    private val minStopRotation: Double = DefaultMinStopRotation,
) {
    var remainingRotation: Double = 0.0
        private set

    val isActive: Boolean
        get() = abs(remainingRotation) > 0.0

    fun onImpulse(deltaRotation: Double, firstFrameDtMs: Double): Double {
        if (!deltaRotation.isFinite() || deltaRotation == 0.0) return 0.0
        // 反向拨轮立即切断残余位移，换向零粘滞
        if (remainingRotation != 0.0 && remainingRotation * deltaRotation < 0.0) {
            remainingRotation = 0.0
        }
        val wasActive = isActive
        remainingRotation += deltaRotation
        // 静止起手当帧（t = 0ms）立即释放第一拍位移（在高刷屏上亦保底按 14ms 起手步幅输出，避免 165Hz 首帧仅推进 ~14% 造成肉眼迟滞）；
        // 已在运动中则累加目标余量交由下一帧无缝加速
        return if (!wasActive) {
            consumeStep(firstFrameDtMs.coerceIn(InitialKickMinDtMs, MaxDtMs))
        } else {
            0.0
        }
    }

    fun onFrame(dtMs: Double): Double {
        if (!isActive) return 0.0
        return consumeStep(dtMs.coerceIn(MinDtMs, MaxDtMs))
    }

    fun reset() {
        remainingRotation = 0.0
    }

    private fun consumeStep(dtMs: Double): Double {
        val rem = remainingRotation
        if (abs(rem) <= minStopRotation) {
            remainingRotation = 0.0
            return rem
        }
        val factor = (1.0 - exp(-dtMs / tauMs)).coerceIn(0.05, 1.0)
        val step = rem * factor
        val next = rem - step
        return if (abs(next) <= minStopRotation * 0.5) {
            remainingRotation = 0.0
            rem
        } else {
            remainingRotation = next
            step
        }
    }

    companion object {
        const val DefaultTauMs: Double = 34.0
        const val DefaultMinStopRotation: Double = 0.006
        private const val InitialKickMinDtMs: Double = 14.0
        private const val MinDtMs: Double = 2.0
        private const val MaxDtMs: Double = 48.0
    }
}
