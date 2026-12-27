// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.parts.ControlSmoothing
import ui.feice.mochi.basic.parts.drawG2Capsule
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.theme.MochiTheme

/**
 * 转圈图标，表示正在处理，但不知道还要多久。知道进度时用 [MochiProgressBar] 或 [MochiProgressRing]。
 *
 * @param size 图标边长。
 * @param color 图标颜色。
 * @param reveal 传入后图标停止转动，并按返回值显示一部分，范围 `0f` 到 `1f`。用于下拉刷新时跟随手指逐渐出现。
 */
@Composable
public fun MochiActivityIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = MochiProgressDefaults.activityColor(),
    reveal: (() -> Float)? = null,
) {
    val reduce = mochiReduceMotion()
    val phase = if (reveal == null && !reduce) {
        val transition = rememberInfiniteTransition(label = "activity")
        transition.animateFloat(0f, 1f, ActivityCycleSpec, label = "phase")
    } else {
        null
    }
    Spacer(
        modifier
            .size(size)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            .drawWithCache {
                val r = this.size.minDimension / 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val pivot = Offset(cx, cy)
                val spokePath = if (r > 0f) {
                    val length = r * 0.6f
                    val width = r * 0.25f
                    val rect = Rect(cx + r - length, cy - width / 2f, cx + r, cy + width / 2f)
                    Path().apply { addG2RoundRect(rect, minOf(rect.width, rect.height) / 2f, ControlSmoothing) }
                } else {
                    null
                }
                onDrawBehind {
                    val path = spokePath ?: return@onDrawBehind
                    val shown = reveal?.invoke()?.let { (it.takeUnless(Float::isNaN)?.coerceIn(0f, 1f) ?: 0f) * Spokes }?.toInt()
                    val p = phase?.value ?: 0f
                    for (k in 0 until Spokes) {
                        if (shown != null && k >= shown) break
                        // 第 k 根从顶上顺时针数；亮光顺时针走，所以后一根比前一根晚 1/8 周期
                        val a = if (shown != null) RevealAlpha else spokeAlpha((p - k.toFloat() / Spokes + 1f) % 1f)
                        rotate(-90f + k * 360f / Spokes, pivot) {
                            drawPath(path, color, alpha = a)
                        }
                    }
                }
            },
    )
}

/** 一根辐条在周期内 t（0..1）时的亮度：0→10% 亮起，10%→50% 暗回，之后保持 [RestAlpha] */
private fun spokeAlpha(t: Float): Float = when {
    t < 0.1f -> RestAlpha + (1f - RestAlpha) * (t / 0.1f)
    t < 0.5f -> 1f - (1f - RestAlpha) * ((t - 0.1f) / 0.4f)
    else -> RestAlpha
}

private const val Spokes = 8
private const val CycleMillis = 1000
private const val RestAlpha = 0.3f
private const val RevealAlpha = 0.55f
private val ActivityCycleSpec = infiniteRepeatable<Float>(tween(CycleMillis, easing = LinearEasing), RepeatMode.Restart)

/** 加载与进度指示的默认值 */
public object MochiProgressDefaults {
    /** 水平进度条的高度。 */
    public val BarHeight: Dp = 6.dp

    /** 进度环的默认直径。 */
    public val RingSize: Dp = 28.dp

    /** 进度环的默认线宽。 */
    public val RingStrokeWidth: Dp = 3.dp

    /** 进度条、环形进度轨道相对进度色的透明度 */
    public const val TrackAlpha: Float = 0.3f

    /** 转圈图标的默认颜色。 */
    @Composable
    public fun activityColor(): Color =
        if (MochiTheme.colorScheme.isDark) Color.White.copy(alpha = 0.8f) else Color.Black.copy(alpha = 0.6f)
}

/**
 * 横向进度条，表示任务已经完成多少，例如下载或上传。不知道进度时用不带 `progress` 参数的重载。
 * 表示容量、温度等数值时用 [MochiLinearGauge]。
 *
 * @param progress 完成的比例，范围 `0f` 到 `1f`。
 * @param color 已完成部分的颜色。
 * @param trackColor 未完成部分的颜色。
 * @param height 进度条粗细。
 */
@Composable
public fun MochiProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MochiTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha),
    height: Dp = MochiProgressDefaults.BarHeight,
) {
    val cleanProgress = progress.takeUnless(Float::isNaN)?.coerceIn(0f, 1f) ?: 0f
    val pState = animateFloatAsState(cleanProgress, if (mochiReduceMotion()) snap() else MochiMotionTokens.Page, label = "progress")
    val bar = remember { G2PathCache() }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(cleanProgress, 0f..1f) }
            .drawWithCache {
                val h = this.size.height
                val totalW = this.size.width
                val trackPath = if (totalW > 0f && h > 0f) {
                    Path().apply { addG2RoundRect(Rect(Offset.Zero, this@drawWithCache.size), minOf(totalW, h) / 2f, ControlSmoothing) }
                } else {
                    null
                }
                onDrawBehind {
                    if (trackPath != null) drawPath(trackPath, trackColor)
                    val p = pState.value
                    if (p > 0f && totalW > 0f) {
                        // 进度很小时也保持胶囊形（至少一个圆那么宽，不超过整条宽）
                        val w = (totalW * p.coerceIn(0f, 1f)).coerceAtLeast(minOf(h, totalW)).coerceAtMost(totalW)
                        val left = if (layoutDirection == LayoutDirection.Rtl) totalW - w else 0f
                        drawG2Capsule(bar, Rect(left, 0f, left + w, h), color)
                    }
                }
            },
    )
}

/**
 * 没有具体进度的横条，表示任务正在进行。能算出进度时用带 `progress` 参数的重载。
 *
 * @param color 移动部分的颜色。
 * @param trackColor 背景横条的颜色。
 * @param height 进度条粗细。
 */
@Composable
public fun MochiProgressBar(
    modifier: Modifier = Modifier,
    color: Color = MochiTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha),
    height: Dp = MochiProgressDefaults.BarHeight,
) {
    MochiWavyProgressBar(
        progress = null,
        modifier = modifier,
        color = color,
        trackColor = trackColor,
        strokeWidth = height,
        amplitude = 0.dp,
        gap = 0.dp,
    )
}
