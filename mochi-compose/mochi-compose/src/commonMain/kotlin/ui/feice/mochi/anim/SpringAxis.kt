// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt

/** 供同一帧内需要互相牵引的轴使用。角频率取自同一个 Compose 弹簧档位。 */
internal fun FiniteAnimationSpec<Float>.springAxis(initial: Float): SpringAxis {
    require(this is SpringSpec<Float>) { "A physical axis needs a spatial spring" }
    return SpringAxis(sqrt(stiffness), dampingRatio, initial)
}

/** 半隐式欧拉积分，子步长不超过 4ms。只在帧回调推进，绘制只读位置。 */
internal class SpringAxis(var omega: Float, var zeta: Float, initial: Float = 0f) {
    // 大坐标下，末段每个 4ms 子步的位移可能小于 Float 的半个 ULP。
    // 跨帧保留积分精度，否则位置会卡住，残余速度持续唤醒玻璃组。
    private var position = initial.toDouble()
    private var velocity = 0.0

    var x: Float
        get() = position.toFloat()
        set(value) {
            position = value.toDouble()
        }
    var v: Float
        get() = velocity.toFloat()
        set(value) {
            velocity = value.toDouble()
        }
    var target: Float = initial

    fun step(dt: Float) {
        if (dt == 0f || (position == target.toDouble() && velocity == 0.0)) return
        val k = omega * omega
        val c = 2f * zeta * omega
        val n = max(1, ceil(dt / 0.004f).toInt())
        val h = dt / n
        repeat(n) {
            velocity += (-k * (position - target) - c * velocity) * h
            position += velocity * h
        }
        if (settled) snap(target)
    }

    fun snap(value: Float) {
        x = value
        target = value
        v = 0f
    }

    val settled: Boolean get() = abs(position - target) < 1e-3 && abs(velocity) < 1e-3
}
