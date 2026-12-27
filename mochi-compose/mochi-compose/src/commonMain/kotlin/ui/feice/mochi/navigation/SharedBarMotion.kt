// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.currentCoroutineContext
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.SpringAxis
import ui.feice.mochi.anim.springAxis

/** 只有显影量受 0..1 限制。前后两枚按钮的位移与牵引力可越过静止位。 */
internal class SharedBarPose(val visibility: Float, val outer: Float = visibility, val inner: Float = visibility, val pull: Float = 0f)

/**
 * 每次侧推独享一组弹簧。外侧按钮直接奔向落点，内侧按钮由外侧牵动。
 * 两者的相对位移撑开轮廓，连接部位的形变有自己的惯性。反向只改目标，保留每根弹簧的速度。
 * 一次发布整个状态，纯色绘制和多个玻璃槽位读取同一份快照，绘制次数不会影响积分。
 */
internal class SharedBarMotion(initial: Float) {
    private val mutex = MutatorMutex()
    private val visibility = MochiMotionTokens.Page.springAxis(initial)
    private val outer = MochiMotionTokens.Bounce.springAxis(initial)
    private val inner = MochiMotionTokens.Pop.springAxis(initial)
    private val pull = MochiMotionTokens.PressDown.springAxis(0f)

    var pose by mutableStateOf<SharedBarPose?>(null)
        private set

    private var dragOrigin = initial
    private var dragStart: SharedBarPose? = null

    fun atRest(target: Float): Boolean = visibility.atRest(target) && outer.atRest(target) && inner.atRest(target) && pull.atRest(0f)

    private fun publish() {
        pose = SharedBarPose(visibility.x.coerceIn(0f, 1f), outer.x, inner.x, pull.x)
    }

    private fun reset(p: Float) {
        visibility.snap(p)
        outer.snap(p)
        inner.snap(p)
        pull.snap(0f)
        dragStart = null
        publish()
    }

    suspend fun snapTo(p: Float) = mutex.mutate { reset(p) }

    suspend fun takeOver(page: Float) = mutex.mutate {
        dragStart = pose ?: SharedBarPose(page)
        dragOrigin = page
    }

    // 拖动不再经过一层弹簧。若在回弹途中按住，从按下时的实际形变接手，随剩余距离消解偏移。
    fun dragTo(p: Float) {
        val start = dragStart ?: return
        val remaining = when {
            p < dragOrigin -> p / dragOrigin
            p > dragOrigin -> (1f - p) / (1f - dragOrigin)
            else -> 1f
        }
        visibility.snap(p + (start.visibility - dragOrigin) * remaining)
        outer.snap(p + (start.outer - dragOrigin) * remaining)
        inner.snap(p + (start.inner - dragOrigin) * remaining)
        pull.snap(start.pull * remaining)
        publish()
    }

    fun retarget(target: Float, releaseVelocity: Float = 0f) {
        if (dragStart != null || releaseVelocity != 0f) {
            val v = if (releaseVelocity.isFinite()) releaseVelocity.coerceIn(-MaxBarReleaseVelocity, MaxBarReleaseVelocity) else 0f
            visibility.v = v
            outer.v = v
            inner.v = v
        }
        dragStart = null
        outer.target = target
        visibility.target = target
    }

    fun advance(seconds: Float) {
        // 外部输入可能是 60/120 Hz 或掉帧后的长帧，耦合的三个弹簧也要在每个子步更新受力。
        val steps = ceil(seconds * 480f).toInt().coerceAtLeast(1)
        val dt = seconds / steps
        repeat(steps) {
            visibility.step(dt)
            outer.step(dt)
            inner.target = outer.x
            inner.step(dt)
            pull.target = outer.x - inner.x
            pull.step(dt)
        }
        publish()
    }

    suspend fun animateTo(target: Float, period: Long, releaseVelocity: Float = 0f, durationMultiplier: Float = 1f) = mutex.mutate {
        val durationScale = currentCoroutineContext()[MotionDurationScale]
        val mult = if (durationMultiplier.isFinite()) durationMultiplier.coerceAtLeast(0f) else 1f
        retarget(target, releaseVelocity)
        if (!atRest(target) && (durationScale?.scaleFactor ?: 1f) * mult > 0f) {
            var last = withFrameNanos { it }
            while (!atRest(target)) {
                val now = withFrameNanos { it }
                val scale = (durationScale?.scaleFactor ?: 1f) * mult
                if (scale <= 0f) break
                val dt = (now - last).coerceIn(0L, 2L * period) / 1e9f / scale
                advance(dt.coerceAtMost(1f))
                last = now
            }
        }
        reset(target)
    }
}

private fun SpringAxis.atRest(end: Float): Boolean = abs(x - end) < 0.001f && abs(v) < 0.025f

// 限制高速横扫的初速，让内侧按钮有空间从宿主中分离。
private const val MaxBarReleaseVelocity: Float = 3.8f
