// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.sqrt
import kotlinx.coroutines.currentCoroutineContext

/**
 * 一个可以随时打断的动画数值，适合做跟手拖动。拖动时用 [snapTo] 直接移动，松手后用 [animateTo] 继续。
 *
 * 中途改变目标时，会从当前位置和速度接着动，不会顿一下。用 `remember` 保存实例，同一时间只让一处代码驱动它。
 * 系统关闭动画时会立即到达目标值。
 *
 * @param initialValue 初始值。
 */
@Stable
public class MochiSpringState(initialValue: Float) {
    private val motion = Animatable(initialValue.also { require(it.isFinite()) })
    private val mutex = MutatorMutex()

    /** 当前帧的位置，动画中断后保留。 */
    public val value: Float get() = motion.value

    /** 当前动画或最近一次 [snapTo] 的目标位置。 */
    public val targetValue: Float get() = motion.targetValue

    /** 动画是否正在进行。 */
    public val isRunning: Boolean get() = motion.isRunning

    /** 当前速度，单位是每秒变化多少。动画正常结束或调用 [snapTo] 后为 `0f`。 */
    public var velocity: Float by mutableFloatStateOf(0f)
        private set

    /** 停止当前动画，立即跳到 [targetValue]，速度清零。 */
    public suspend fun snapTo(targetValue: Float) {
        require(targetValue.isFinite())
        mutex.mutate {
            motion.snapTo(targetValue)
            velocity = 0f
        }
    }

    /**
     * 从当前位置移动到 [targetValue]，到达后返回。
     *
     * @param targetValue 目标值。
     * @param animationSpec 使用的动画，通常从 [MochiMotionTokens] 里选。
     * @param initialVelocity 起始速度，例如手指松开时的速度。传 `null` 时沿用被打断前的速度。
     */
    public suspend fun animateTo(
        targetValue: Float,
        animationSpec: AnimationSpec<Float> = MochiMotionTokens.Control,
        initialVelocity: Float? = null,
    ) {
        require(targetValue.isFinite())
        if ((currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f) {
            snapTo(targetValue)
            return
        }
        mutex.mutate {
            val speed = (initialVelocity ?: velocity).takeIf { it.isFinite() } ?: 0f
            // Animatable 在协程取消时会清零内部速度。单独保存最后一帧，下一次改目标时交还给弹簧。
            motion.animateTo(targetValue, animationSpec, initialVelocity = speed) {
                this@MochiSpringState.velocity = velocity
            }
            velocity = 0f
        }
    }

    /**
     * 离开 [restValue] 一下再弹回来，用于点击反馈。连续调用时动作会平滑衔接。
     *
     * @param restValue 静止时的值。
     * @param amplitude 离开多远，负数表示朝较小的方向。
     */
    public suspend fun pulse(restValue: Float, amplitude: Float) {
        require(amplitude.isFinite())
        val spring = MochiMotionTokens.bounceSpring
        val z = spring.dampingRatio
        // 欠阻尼解的第一处速度零点。由位移反求初速，不等待压下动画结束。
        val gain = sqrt(spring.stiffness) * exp(z * acos(z) / sqrt(1f - z * z))
        animateTo(restValue, spring, initialVelocity = amplitude * gain)
    }
}
