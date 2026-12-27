// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.theme.LocalTextStyle

/**
 * 放不下时自动横向滚动的单行文字，适合歌名、文件名这类不想截断的标题。放得下时保持静止。
 * 滚到末尾停一下，再回到开头。所在的容器需要限制宽度，例如给它加 `Modifier.weight(1f)`。
 *
 * @param text 要显示的文字。
 * @param enabled 是否允许滚动。为 `false` 时放不下的部分显示省略号，系统减弱动态效果时也一样。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param iterations 往返滚动几次。`0` 表示不滚动。
 * @param velocity 每秒移动的距离。
 * @param pauseMillis 在两端停留多久，单位为毫秒。
 * @param fadeLength 两侧淡出的宽度，只在那一侧还有文字没显示时出现。
 */
@Composable
public fun MochiMarqueeText(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    iterations: Int = MochiMarqueeTextDefaults.Iterations,
    velocity: Dp = MochiMarqueeTextDefaults.Velocity,
    pauseMillis: Int = MochiMarqueeTextDefaults.PauseMillis,
    fadeLength: Dp = MochiMarqueeTextDefaults.FadeLength,
) {
    require(iterations >= 0 && pauseMillis >= 0)
    require(velocity.value.isFinite() && velocity > 0.dp)
    require(fadeLength.value.isFinite() && fadeLength >= 0.dp)
    val moving = enabled && iterations > 0 && !mochiReduceMotion()
    val line = remember(text) { text.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ') }
    val speed = with(LocalDensity.current) { velocity.toPx() }
    MochiBlurCrossfade(line to moving, modifier, contentAlignment = Alignment.CenterStart) { (label, scrollable) ->
        if (scrollable) {
            // 阅读位置属于当前文本。换文案时让旧文本在原位置退场，新文本从开头显示。
            val scroll = remember { ScrollState(0) }
            LaunchedEffect(scroll, iterations, speed, pauseMillis) {
                var returning = false
                var completed = 0
                snapshotFlow { scroll.maxValue }.collectLatest { end ->
                    if (end <= 0 || end == Int.MAX_VALUE) {
                        returning = false
                        return@collectLatest
                    }
                    // 调整窗口大小时延续当前方向，不重新计次，也不在半途停顿。
                    while (completed < iterations) {
                        if (!returning) {
                            if (scroll.value == 0) delay(pauseMillis.toLong())
                            scroll.readTo(end, speed)
                            returning = true
                            delay(pauseMillis.toLong())
                        }
                        scroll.readTo(0, speed)
                        returning = false
                        completed++
                    }
                }
            }
            Text(
                label,
                Modifier.mochiScrollFadeMask(scroll, fadeLength, vertical = false).horizontalScroll(scroll, enabled = false),
                color = color,
                style = style,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            Text(label, color = color, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

private suspend fun ScrollState.readTo(target: Int, pixelsPerSecond: Float) {
    val distance = abs(target - value)
    if (distance == 0) return
    // 阅读速度按剩余距离计算，宽度变化时保留当前位置。
    val duration = (distance * 1000f / pixelsPerSecond).roundToInt().coerceAtLeast(1)
    animateScrollTo(target, tween(duration, easing = LinearEasing))
}
