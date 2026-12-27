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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/**
 * 环形进度，适合下载、上传等能显示进度的小控件，中间可以放停止按钮或百分比。
 * 横向空间充足时用 [MochiProgressBar]，表示温度、湿度等数值时用 [MochiGauge]。
 *
 * @param progress 完成的比例，范围 `0f` 到 `1f`。传 `null` 表示进度未知，圆弧会持续转动。
 * @param size 圆环直径。
 * @param strokeWidth 圆环粗细。
 * @param color 已完成部分的颜色。
 * @param trackColor 未完成部分的颜色。
 * @param sweep 圆环的总角度。小于 `360f` 时底部留出开口。
 * @param content 圆环中间的内容。
 */
@Composable
public fun MochiProgressRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    size: Dp = MochiProgressDefaults.RingSize,
    strokeWidth: Dp = MochiProgressDefaults.RingStrokeWidth,
    color: Color = MochiTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha),
    sweep: Float = 360f,
    content: (@Composable () -> Unit)? = null,
) {
    val indeterminate = progress == null
    val reduce = mochiReduceMotion()
    val cleanProgress = progress?.takeUnless(Float::isNaN)?.coerceIn(0f, 1f) ?: 0f
    val pState = animateFloatAsState(cleanProgress, if (reduce) snap() else MochiMotionTokens.Page, label = "ring")
    val angle = if (indeterminate && !reduce) {
        val spin = rememberInfiniteTransition(label = "ring-spin")
        spin.animateFloat(0f, 360f, RingSpinSpec, label = "angle")
    } else {
        null
    }
    MochiProgressRing(
        progress = { pState.value },
        modifier = modifier
            .size(size)
            .semantics {
                progressBarRangeInfo = if (indeterminate) {
                    ProgressBarRangeInfo.Indeterminate
                } else {
                    ProgressBarRangeInfo(cleanProgress, 0f..1f)
                }
            },
        color = color,
        strokeWidth = strokeWidth,
        trackColor = trackColor,
        sweep = sweep,
        rotation = if (indeterminate) ({ angle?.value ?: 0f }) else null,
        content = content,
    )
}

// 已有时钟的进度只在绘制时读取。倒计时和按住暂停无需再套一次进度弹簧。
@Composable
internal fun MochiProgressRing(
    progress: () -> Float,
    color: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    trackColor: Color = color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha),
    sweep: Float = 360f,
    rotation: (() -> Float)? = null,
    content: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier.drawWithCache {
            val sw = strokeWidth.toPx()
            val d = (this.size.minDimension - sw).coerceAtLeast(0f)
            val topLeft = Offset((this.size.width - d) / 2f, (this.size.height - d) / 2f)
            val arcSize = Size(d, d)
            val stroke = Stroke(sw, cap = StrokeCap.Round)
            // 开口朝下：起点在左下，顺时针绕过顶上到右下
            val start = if (sweep >= 360f) -90f else 90f + (360f - sweep) / 2f
            onDrawBehind {
                if (d <= 0f) return@onDrawBehind
                drawArc(trackColor, start, sweep, false, topLeft, arcSize, style = stroke)
                if (rotation != null) {
                    // 不确定进度：四分之一圈的弧一直绕着转；关掉动画时停在顶上
                    drawArc(color, rotation() - 90f, 90f, false, topLeft, arcSize, style = stroke)
                } else {
                    val p = progress()
                    if (p > 0f) {
                        drawArc(color, start, sweep * p.coerceIn(0f, 1f), false, topLeft, arcSize, style = stroke)
                    }
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) { content?.invoke() }
}

private val RingSpinSpec = infiniteRepeatable<Float>(tween(900, easing = LinearEasing), RepeatMode.Restart)
