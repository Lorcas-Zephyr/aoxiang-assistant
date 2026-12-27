// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.shape.mochiConcentricOutline
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiIcon
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 用减号和加号按钮调整一个整数，适合份数、人数这类范围不大的值。
 * 范围很大时用 [MochiIntField] 直接输入，连续变化的值用 [MochiSlider]。
 *
 * 数值由调用方保存，在 [onValueChange] 里更新。长按按钮会连续加减，越按越快。
 * 到达 [range] 两端时，对应的按钮自动禁用。
 *
 * ```kotlin
 * var guests by rememberSaveable { mutableIntStateOf(2) }
 * MochiStepper(value = guests, onValueChange = { guests = it }, range = 1..8)
 * ```
 *
 * @param value 当前值。
 * @param onValueChange 每次加减后调用，参数是新值。
 * @param range 允许的范围，包含两端。
 * @param step 每次加减多少。
 * @param showValue 是否在按钮左侧显示当前值。值已经显示在别处时传 `false`。
 * @param format 把数值转成显示的文字，例如加上单位。
 */
@Composable
public fun MochiStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    range: IntRange = 0..Int.MAX_VALUE,
    step: Int = 1,
    showValue: Boolean = true,
    format: (Long) -> String = { it.toString() },
) {
    val current by rememberUpdatedState(value)
    val onChange by rememberUpdatedState(onValueChange)
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    fun bump(sign: Int): Boolean {
        if (range.isEmpty() || step <= 0) return false
        val next = (current.toLong() + sign.toLong() * step).coerceIn(range.first.toLong(), range.last.toLong()).toInt()
        if (next == current) return false
        currentHaptics.tick()
        onChange(next)
        return true
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showValue) {
            MochiCounterText(value.toLong(), style = MochiTheme.textStyles.body, format = format)
            Spacer(Modifier.width(12.dp))
        }
        // Measure the whole stepper as one centered unit; the group only publishes its outline
        // for the horizontal inset and must not move independently of the counter.
        MochiButtonGroup(modifier = Modifier.mochiConcentricOutline(), spacing = 2.dp) {
            StepperHalf(enabled && !range.isEmpty() && value > range.first, { bump(-1) }, plus = false)
            StepperHalf(enabled && !range.isEmpty() && value < range.last, { bump(1) }, plus = true)
        }
    }
}

@Composable
private fun StepperHalf(enabled: Boolean, bump: () -> Boolean, plus: Boolean) {
    val scope = rememberCoroutineScope()
    val currentBump by rememberUpdatedState(bump)
    // 按住连发时，松手那一下的 onClick 不再多加一次
    val held = remember { BooleanArray(1) }
    MochiButtonImpl(
        onClick = { if (!held[0]) currentBump() },
        modifier = Modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                // 只旁观、不消费：按钮自己的按压、放大、高光照常；yieldToScroll = true 让按钮不吞微抖移动事件
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                held[0] = false
                val job = scope.launch {
                    delay(RepeatDelay)
                    held[0] = true
                    var interval = RepeatStart
                    while (true) {
                        if (!currentBump()) break
                        delay(interval.toLong())
                        interval = max(RepeatMin, interval * 0.86f)
                    }
                }
                try {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if ((ch.position - down.position).getDistance() > slop) break
                        // 外层列表真正接管滚动（在 Main 消费了移动）时立即停止连发
                        val final = awaitPointerEvent(PointerEventPass.Final)
                        val finalChange = final.changes.firstOrNull { it.id == down.id } ?: break
                        if (!finalChange.pressed || finalChange.isConsumed) break
                    }
                } finally {
                    // 到达边界变灰会重启 pointerInput，不能把 composition scope 中的连发留在后台。
                    job.cancel()
                }
            }
        },
        enabled = enabled,
        style = MochiButtonStyle.Tonal,
        contentPadding = PaddingValues(0.dp),
        minHeight = 34.dp,
        behavior = MochiButtonDefaults.behavior(maxGrow = 3.dp, yieldToScroll = true),
        playTapHaptic = false,
    ) {
        val tint = LocalContentColor.current
        MochiIcon(if (plus) "control.plus" else "control.minus", Modifier.size(width = 46.dp, height = 34.dp), tint = tint) { slot ->
            Spacer(
                slot.drawBehind {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = 6.5.dp.toPx()
                    val w = 1.8.dp.toPx()
                    drawLine(tint, c - Offset(r, 0f), c + Offset(r, 0f), w, StrokeCap.Round)
                    if (plus) drawLine(tint, c - Offset(0f, r), c + Offset(0f, r), w, StrokeCap.Round)
                },
            )
        }
    }
}

/** 按住多久开始连发（ms） */
private const val RepeatDelay = 500L

/** 连发的起始间隔和最短间隔（ms），每一下间隔 × 0.86 */
private const val RepeatStart = 180f
private const val RepeatMin = 40f
