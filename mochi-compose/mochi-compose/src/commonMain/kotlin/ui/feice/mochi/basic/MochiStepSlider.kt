// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.parts.ControlSmoothing
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * [MochiStepSlider] 的颜色。
 *
 * @property container 背景的颜色。
 * @property fill 已选部分的颜色。
 * @property thumb 圆钮的颜色。
 * @property tick 未选部分里圆点的颜色。
 * @property tickOnFill 已选部分里圆点的颜色。
 */
@Immutable
public data class MochiStepSliderColors(
    /** 外面的白色胶囊 */
    val container: Color,
    /** 从左边铺到拇指的那段 */
    val fill: Color,
    /** 拇指（外面一圈是 [fill]） */
    val thumb: Color,
    /** 还没到的刻度点 */
    val tick: Color,
    /** 已经铺过的刻度点（在 [fill] 上） */
    val tickOnFill: Color,
)

/** 离散档位滑块各层胶囊的尺寸和配色。 */
public object MochiStepSliderDefaults {
    /** 控件的默认高度。 */
    public val Height: Dp = 56.dp

    /** 背景边缘到里面填充部分的距离。 */
    public val Padding: Dp = 8.dp

    /** 拇指外面那圈 [MochiStepSliderColors.fill] 的宽度 */
    public val ThumbRing: Dp = 4.dp

    /** 创建分档滑块的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = MochiDefaults.groupedContainer(),
        fill: Color = MochiTheme.colorScheme.primary,
        thumb: Color = Color.White,
        tick: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.18f),
        tickOnFill: Color = Color.White.copy(alpha = 0.28f),
    ): MochiStepSliderColors = remember(container, fill, thumb, tick, tickOnFill) {
        MochiStepSliderColors(container, fill, thumb, tick, tickOnFill)
    }
}

/**
 * 在几个有高低顺序的档位里选一个，例如画质或字号。每一档显示一个圆点，拖到新档位会立即切换。
 * 档位需要用文字区分时用 [MochiSegmentedControl]，连续的值用 [MochiSlider]。
 *
 * @param value 当前档位，从 0 开始，小于 [count]。
 * @param onValueChange 换到新档位时调用。
 * @param count 档位数量，至少为 2。
 */
@Composable
public fun MochiStepSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    count: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiStepSliderColors = MochiStepSliderDefaults.colors(),
) {
    val n = count.coerceAtLeast(2)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val motion = remember { StepSliderMotion(value.coerceIn(0, n - 1).toFloat()) }
    val press = remember { MochiSpringState(0f) }
    val reduce = mochiReduceMotion()
    var pressed by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    LaunchedEffect(value, n, motion.gesture, reduce) {
        motion.settle(value.coerceIn(0, n - 1).toFloat(), reduce)
    }
    LaunchedEffect(pressed, reduce) {
        when {
            reduce -> press.snapTo(0f)
            pressed -> press.animateTo(1f, MochiMotionTokens.PressDown)
            press.value != 0f || press.velocity != 0f -> press.animateTo(0f, MochiMotionTokens.PressRelease)
        }
    }
    val containerPath = remember { G2PathCache() }
    val fillPath = remember { G2PathCache() }
    Box(
        modifier
            .fillMaxWidth()
            .height(MochiStepSliderDefaults.Height)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0, n - 1).toFloat(), 0f..(n - 1).toFloat(), n - 2)
                if (enabled) {
                    setProgress { target ->
                        if (!target.isNaN()) {
                            val next = target.roundToInt().coerceIn(0, n - 1)
                            if (next != current) currentHaptics.tick()
                            change(next)
                        }
                        true
                    }
                }
            }
            .then(
                if (!enabled) {
                    Modifier
                } else {
                    Modifier.pointerInput(n, rtl) {
                        val pad = MochiStepSliderDefaults.Padding.toPx()
                        fun fraction(x: Float): Float {
                            val h = size.height - pad * 2f
                            val travel = (size.width - pad * 2f - h).coerceAtLeast(1f)
                            val localX = if (rtl) size.width - x else x
                            return ((localX - pad - h / 2f) / travel * (n - 1)).coerceIn(0f, (n - 1).toFloat())
                        }
                        val tracker = VelocityTracker()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            tracker.resetTracking()
                            tracker.addPointerInputChange(down)
                            pressed = true
                            var claimed = false
                            var released = false
                            var lastPos = down.position
                            var lastStep = current.coerceIn(0, n - 1)
                            try {
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                    lastPos = c.position
                                    tracker.addPointerInputChange(c)
                                    if (!c.pressed) {
                                        released = !c.isConsumed
                                        if (released) c.consume()
                                        break
                                    }
                                    if (!claimed) {
                                        if (c.isConsumed) break
                                        val dx = c.position.x - down.position.x
                                        val dy = c.position.y - down.position.y
                                        if (abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) {
                                            // 纵向滑动让给外层列表，不误改档位
                                            break
                                        }
                                        if (abs(dx) > viewConfiguration.touchSlop) {
                                            claimed = true
                                        }
                                    }
                                    if (claimed) {
                                        val f = fraction(c.position.x)
                                        motion.dragTo(f)
                                        val near = f.roundToInt().coerceIn(0, n - 1)
                                        if (near != lastStep) {
                                            lastStep = near
                                            currentHaptics.tick()
                                            change(near)
                                        }
                                        c.consume()
                                    }
                                }
                            } finally {
                                pressed = false
                                if (claimed) {
                                    val travel = (size.width - size.height).coerceAtLeast(1)
                                    val speed = if (released) tracker.calculateVelocity().x else 0f
                                    motion.release(speed * (n - 1) / travel * if (rtl) -1f else 1f)
                                }
                            }
                            if (released && !claimed) {
                                val target = fraction(lastPos.x).roundToInt().coerceIn(0, n - 1)
                                if (target != current) {
                                    currentHaptics.tick()
                                    change(target)
                                }
                            }
                        }
                    }
                },
            )
            .drawBehind {
                val alpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
                val pad = MochiStepSliderDefaults.Padding.toPx()
                val ring = MochiStepSliderDefaults.ThumbRing.toPx()
                val h = (size.height - pad * 2f).coerceAtLeast(0f)
                if (h <= 0f) return@drawBehind
                val travel = (size.width - pad * 2f - h).coerceAtLeast(1f)
                val isRtl = layoutDirection == LayoutDirection.Rtl
                fun cx(i: Float): Float {
                    val off = pad + h / 2f + travel * i / (n - 1)
                    return if (isRtl) size.width - off else off
                }
                // 外层实色胶囊（正文轨道容器默认无外阴影）
                val outer = Rect(0f, 0f, size.width, size.height)
                val outerPath = containerPath.get(outer, size.height / 2f, ControlSmoothing)
                drawPath(outerPath, colors.container, alpha = alpha)
                // 刻度点
                val dot = h * 0.11f
                val p = motion.value
                val thumbX = cx(p.coerceIn(0f, (n - 1).toFloat()))
                for (i in 0 until n) {
                    drawCircle(colors.tick, dot, Offset(cx(i.toFloat()), size.height / 2f), alpha = alpha)
                }
                // 主色段：从起点铺到拇指外沿，拖出两端时不超出
                val fill = if (isRtl) {
                    Rect(thumbX - h / 2f, pad, size.width - pad, pad + h)
                } else {
                    Rect(pad, pad, thumbX + h / 2f, pad + h)
                }
                drawPath(fillPath.get(fill, h / 2f, ControlSmoothing), colors.fill, alpha = alpha)
                // 拇指
                val r = (h / 2f - ring) * (1f + 0.06f * press.value)
                // 铺过的点画在主色上（被拇指盖住的不画）
                for (i in 0 until n) {
                    val x = cx(i.toFloat())
                    val covered = if (isRtl) x > thumbX + r + dot else x < thumbX - r - dot
                    if (covered) drawCircle(colors.tickOnFill, dot, Offset(x, size.height / 2f), alpha = alpha)
                }
                drawCircle(colors.thumb, r, Offset(thumbX, size.height / 2f), alpha = alpha)
            },
    )
}

// 吸附到档：带一点回弹（约 4%）
private val SnapSpring = spring<Float>(dampingRatio = 0.62f, stiffness = 420f, visibilityThreshold = 0.001f)

/** 位置只由一次收敛协程写入。拖动时直接画手指位置，松手再把最后一点和速度一起交给弹簧。 */
internal class StepSliderMotion(initial: Float) {
    private val position = MochiSpringState(initial)
    private var drag by mutableFloatStateOf(Float.NaN)
    private var dragging = false
    private var releaseSpeed = 0f

    // 一次分发里可能同时按下、移动和抬起。即使档位没变也要触发松手吸附。
    var gesture by mutableIntStateOf(0)
        private set

    val value: Float get() = if (drag.isNaN()) position.value else drag

    fun dragTo(step: Float) {
        if (!dragging) {
            dragging = true
            gesture++
        }
        drag = step
    }

    fun release(stepsPerSecond: Float) {
        dragging = false
        // 限制高速甩动的动能，按当前弹簧的刚度折算，避免越过相邻档位。
        val limit = sqrt(SnapSpring.stiffness)
        releaseSpeed = stepsPerSecond.coerceIn(-limit, limit)
        gesture++
    }

    suspend fun settle(target: Float, reduce: Boolean) {
        if (dragging) return
        val start = drag
        when {
            reduce -> {
                position.snapTo(target)
                drag = Float.NaN
            }

            !start.isNaN() -> {
                position.snapTo(start)
                drag = Float.NaN
                position.animateTo(target, SnapSpring, initialVelocity = releaseSpeed)
            }

            position.value != target || position.velocity != 0f -> position.animateTo(target, SnapSpring)
        }
    }
}
