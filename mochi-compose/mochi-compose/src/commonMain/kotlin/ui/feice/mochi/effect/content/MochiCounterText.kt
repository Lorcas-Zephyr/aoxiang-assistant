// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextMotion
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle

/**
 * 会滚动变化的数字，适合价格、计数和统计。每一位分别滚到新数字，数字变大向上滚，变小向下滚。
 * 已经自己格式化好的文字，用带 `direction` 参数的重载。
 *
 * @param value 当前数值。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param transition 单位、逗号等非数字部分变化时的过渡。
 * @param format 把数值转成显示的文字，例如加上千位分隔或单位。
 */
@Composable
public fun MochiCounterText(
    value: Long,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    transition: MochiBlurTransition = MochiBlurTransitions.Counter,
    format: (Long) -> String = { it.toString() },
) {
    val last = remember { LongRef(value) }
    // 方向只在值变的那次组合里算（和上一次的值比绝对值：−5 变 −6 也是往前滚）
    val direction = remember(value) {
        val d = abs(value).compareTo(abs(last.v))
        last.v = value
        d
    }
    MochiCounterText(format(value), direction, modifier, color, style, transition)
}

/**
 * 会滚动变化的数字文字，适合时长、百分比和带小数的价格。
 *
 * @param text 格式化好的文字，里面的数字会滚动，其他部分使用过渡动画。
 * @param direction 滚动方向：`1` 向上，`-1` 向下，`0` 选择距离较近的方向。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param transition 非数字部分变化时的过渡。
 */
@Composable
public fun MochiCounterText(
    text: String,
    direction: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    transition: MochiBlurTransition = MochiBlurTransitions.Counter,
) {
    val digits = remember(style) {
        style.merge(TextStyle(fontFeatureSettings = "tnum", textMotion = style.textMotion ?: TextMotion.Animated))
    }
    val ink = when {
        color != Color.Unspecified -> color
        digits.color != Color.Unspecified -> digits.color
        else -> LocalContentColor.current
    }
    val glyphs = rememberDigitGlyphs(digits)
    val reduceMotion = mochiReduceMotion()
    // 位数变少时先保留空位让高位平滑沉下或模糊收窄；通过 retired 仅从最高位连续回收已完成退场的槽位，绝不因低位先退完而腰斩高位退场
    var slotCount by remember { mutableIntStateOf(text.length) }
    val retired = remember { HashSet<Int>() }
    val currentTextLength by rememberUpdatedState(text.length)
    if (reduceMotion) {
        slotCount = text.length
    } else if (text.length > slotCount) {
        slotCount = text.length
    }
    val currentSlotCount = slotCount
    // 第一次组合时已经在的位直接停在位上；之后才出现的位从下面升上来
    val first = remember { BoolRef(true) }
    SideEffect {
        first.v = false
        if (reduceMotion) {
            retired.clear()
        } else {
            retired.removeAll { it < text.length || it >= currentSlotCount }
        }
    }
    val retireSlot: (Int) -> Unit = { index ->
        val targetLen = currentTextLength
        if (index >= targetLen && slotCount > targetLen) {
            retired.add(index)
            var next = slotCount
            while (next > targetLen && retired.remove(next - 1)) {
                next--
            }
            slotCount = next
        }
    }
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }, verticalAlignment = Alignment.CenterVertically) {
        for (i in slotCount - 1 downTo 0) {
            val ch = text.getOrNull(text.length - 1 - i)
            key(i) {
                val lastChar = remember { CharRef(ch) }
                if (ch != null) {
                    SideEffect { lastChar.v = ch }
                }
                val useWheel = if (ch != null) {
                    ch in '0'..'9'
                } else {
                    lastChar.v?.let { it in '0'..'9' } == true
                }
                val slotTarget: Any = when {
                    useWheel -> WheelSlot
                    ch != null -> ch
                    else -> EmptySlot
                }
                // 原为数字的空位留在滚轮里沉下退场；原为非数字字符（负号、千分位等）切向 EmptySlot 走模糊交叉淡出收窄
                MochiBlurCrossfade(slotTarget, transition = transition, direction = direction) { c ->
                    when {
                        c === WheelSlot -> CounterWheel(
                            digit = if (useWheel) ch?.minus('0') else null,
                            direction = direction,
                            born = !first.v && !reduceMotion,
                            glyphs = glyphs,
                            color = ink,
                            onRetire = {
                                if (ch == null && useWheel) retireSlot(i)
                            },
                        )

                        c === EmptySlot -> EmptyRetireSlot(
                            active = ch == null && !useWheel,
                            height = glyphs.height,
                            transition = transition,
                            onRetire = { retireSlot(i) },
                        )

                        else -> Text(c.toString(), color = color, style = digits, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyRetireSlot(active: Boolean, height: Int, transition: MochiBlurTransition, onRetire: () -> Unit) {
    val currentOnRetire by rememberUpdatedState(onRetire)
    val reduceMotion = mochiReduceMotion()
    if (active) {
        LaunchedEffect(transition, reduceMotion) {
            if (!reduceMotion) {
                coroutineScope {
                    launch { Animatable(1f).animateTo(0f, transition.exit) }
                    launch { Animatable(0f).animateTo(1f, transition.enter) }
                }
            }
            currentOnRetire()
        }
    }
    Layout(Modifier) { _, constraints ->
        layout(
            0.coerceIn(constraints.minWidth, constraints.maxWidth),
            height.coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {}
    }
}

/** 这一位现在是滚轮（数字或数字退场空位） */
private object WheelSlot

/** 非数字字符退场时的空占位 */
private object EmptySlot

private class LongRef(var v: Long)

private class BoolRef(var v: Boolean)

private class CharRef(var v: Char?)
