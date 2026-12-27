// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import java.text.DateFormatSymbols
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.stringResource

private val CjkLanguages = setOf("zh", "ja", "ko")

/** 中日韩的习惯：年月日、上午/下午在钟点前面 */
private fun Locale.isCjk(): Boolean = language in CjkLanguages

/**
 * 用滚轮选择时间，适合闹钟和提醒。列表里空间有限时用 [MochiTimeField]，选择时长用 [MochiDurationPicker]。
 *
 * @param time 当前时间。
 * @param onTimeChange 滚轮停下后调用。
 * @param is24Hour 是否使用 24 小时制，默认跟随系统设置。
 * @param minuteInterval 分钟的间隔，例如 `5` 只显示 00、05、10。
 */
@Composable
public fun MochiTimePicker(
    time: MochiTime,
    onTimeChange: (MochiTime) -> Unit,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = rememberIs24HourFormat(),
    minuteInterval: Int = 1,
    colors: MochiWheelPickerColors = MochiWheelPickerDefaults.colors(),
) {
    val locale = currentLocale()
    val step = minuteInterval.coerceIn(1, 30)
    val hours = remember(is24Hour, locale) {
        (if (is24Hour) (0..23).map { "%02d".format(locale, it) } else (1..12).map { it.toString() }).toImmutableList()
    }
    val minutes = remember(step, locale) { (0 until 60 step step).map { "%02d".format(locale, it) }.toImmutableList() }
    val amPm = remember(locale) { DateFormatSymbols.getInstance(locale).amPmStrings.toList().toImmutableList() }
    val current by rememberUpdatedState(time)
    val change by rememberUpdatedState(onTimeChange)
    val hourIndex = if (is24Hour) time.hour else time.hour12 - 1
    val minuteIndex = ((time.minute + step / 2) / step).coerceAtMost(minutes.size - 1)

    MochiWheelPickerGroup(modifier, colors = colors) {
        val amPmColumn: @Composable () -> Unit = {
            if (!is24Hour) {
                MochiWheelPicker(
                    amPm,
                    if (time.isPm) 1 else 0,
                    { i -> change(MochiTime.of12(current.hour12, current.minute, pm = i == 1)) },
                    Modifier.weight(1f),
                    colors = colors,
                )
            }
        }
        if (locale.isCjk()) amPmColumn()
        MochiWheelPicker(
            hours,
            hourIndex,
            { i ->
                val h = if (is24Hour) i else MochiTime.of12(i + 1, 0, current.isPm).hour
                change(MochiTime(h, current.minute))
            },
            Modifier.weight(1f),
            cyclic = true,
            alignment = Alignment.End,
            colors = colors,
        )
        MochiWheelPicker(
            minutes,
            minuteIndex,
            { i -> change(MochiTime(current.hour, i * step)) },
            Modifier.weight(1f),
            cyclic = true,
            alignment = Alignment.Start,
            colors = colors,
        )
        if (!locale.isCjk()) amPmColumn()
    }
}

/**
 * 用滚轮选择年、月、日，适合生日这类离今天较远的日期。需要看到星期或选择一段日期时用 [MochiCalendar]。
 *
 * 顺序跟随系统地区。滚到不存在或超出范围的日期时，会自动回到最近的可选日期。
 *
 * @param date 当前日期。
 * @param onDateChange 滚轮停下后调用。
 * @param min 最早可以选择的日期。
 * @param max 最晚可以选择的日期。
 */
@Composable
public fun MochiDatePicker(
    date: MochiDate,
    onDateChange: (MochiDate) -> Unit,
    modifier: Modifier = Modifier,
    min: MochiDate = MochiDate(1900, 1, 1),
    max: MochiDate = MochiDate(2100, 12, 31),
    colors: MochiWheelPickerColors = MochiWheelPickerDefaults.colors(),
) {
    val loMin = minOf(min, max)
    val hiMax = maxOf(min, max)
    val locale = currentLocale()
    val cjk = locale.isCjk()
    val dayFirst = remember(locale) {
        val pattern = datePattern(locale, "yMd")
        pattern.indexOf('d') < pattern.indexOf('M')
    }
    val years = remember(loMin.year, hiMax.year, cjk) {
        (loMin.year..hiMax.year).map { if (cjk) "${it}年" else it.toString() }.toImmutableList()
    }
    val months = remember(locale) { monthLabels(locale) }
    val days = remember(cjk) { (1..31).map { if (cjk) "${it}日" else it.toString() }.toImmutableList() }
    val current by rememberUpdatedState(date)
    val change by rememberUpdatedState(onDateChange)

    fun commit(year: Int, month: Int, day: Int) {
        val d = MochiDate(year, month, day.coerceAtMost(MochiDate.daysInMonth(year, month)))
        change(d.coerceIn(loMin, hiMax))
    }

    val dim = date.lengthOfMonth
    val minYmd = loMin.year * 10_000 + loMin.month * 100 + loMin.day
    val maxYmd = hiMax.year * 10_000 + hiMax.month * 100 + hiMax.day
    val ymPrefix = date.year * 10_000 + date.month * 100
    val yearIndex = (date.year - loMin.year).coerceIn(0, (years.size - 1).coerceAtLeast(0))
    MochiWheelPickerGroup(modifier, colors = colors) {
        val yearColumn: @Composable () -> Unit = {
            MochiWheelPicker(
                years,
                yearIndex,
                { i -> commit(loMin.year + i, current.month, current.day) },
                Modifier.weight(if (cjk) 1.2f else 1f),
                colors = colors,
            )
        }
        val monthColumn: @Composable () -> Unit = {
            MochiWheelPicker(
                months,
                date.month - 1,
                { i -> commit(current.year, i + 1, current.day) },
                Modifier.weight(if (cjk) 1f else 1.4f),
                cyclic = true,
                disabled = { mIdx ->
                    val m = mIdx + 1
                    (date.year == loMin.year && m < loMin.month) || (date.year == hiMax.year && m > hiMax.month)
                },
                colors = colors,
            )
        }
        val dayColumn: @Composable () -> Unit = {
            MochiWheelPicker(
                days,
                date.day - 1,
                { i -> commit(current.year, current.month, i + 1) },
                Modifier.weight(1f),
                cyclic = true,
                disabled = { dIdx ->
                    val d = dIdx + 1
                    if (d > dim) {
                        true
                    } else {
                        val ymd = ymPrefix + d
                        ymd < minYmd || ymd > maxYmd
                    }
                },
                colors = colors,
            )
        }
        if (cjk) {
            yearColumn()
            monthColumn()
            dayColumn()
        } else {
            if (dayFirst) {
                dayColumn()
                monthColumn()
            } else {
                monthColumn()
                dayColumn()
            }
            yearColumn()
        }
    }
}

private fun monthLabels(locale: Locale): ImmutableList<String> = if (locale.isCjk()) {
    (1..12).map { "${it}月" }.toImmutableList()
} else {
    DateFormatSymbols.getInstance(locale).months.take(12).toImmutableList()
}

/**
 * 用滚轮选择时长，适合倒计时。选择一天里的时刻用 [MochiTimePicker]。
 *
 * @param seconds 当前时长，单位为秒。
 * @param onSecondsChange 滚轮停下后调用，参数是总秒数。
 * @param maxHours 最多可以选择多少小时。
 * @param showSeconds 是否显示秒。
 * @param hourLabel 小时的单位文字。
 * @param minuteLabel 分钟的单位文字。
 * @param secondLabel 秒的单位文字。
 */
@Composable
public fun MochiDurationPicker(
    seconds: Long,
    onSecondsChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    maxHours: Int = 23,
    showSeconds: Boolean = true,
    hourLabel: String = stringResource(MochiString.Hours),
    minuteLabel: String = stringResource(MochiString.Minutes),
    secondLabel: String = stringResource(MochiString.Seconds),
    colors: MochiWheelPickerColors = MochiWheelPickerDefaults.colors(),
) {
    val total = seconds.coerceIn(0L, maxHours * 3600L + 3599L)
    val h = (total / 3600).toInt()
    val m = ((total % 3600) / 60).toInt()
    val s = (total % 60).toInt()
    val hours = remember(maxHours) { (0..maxHours).map { it.toString() }.toImmutableList() }
    val sixty = remember { (0 until 60).map { it.toString() }.toImmutableList() }
    val current by rememberUpdatedState(total)
    val change by rememberUpdatedState(onSecondsChange)
    fun parts(t: Long) = Triple(t / 3600, (t % 3600) / 60, t % 60)

    MochiWheelPickerGroup(modifier, colors = colors) {
        MochiWheelPicker(
            hours,
            h,
            { i ->
                val (_, mm, ss) = parts(current)
                change(i * 3600L + mm * 60 + ss)
            },
            Modifier.weight(1f),
            label = hourLabel,
            colors = colors,
        )
        MochiWheelPicker(
            sixty,
            m,
            { i ->
                val (hh, _, ss) = parts(current)
                change(hh * 3600 + i * 60L + ss)
            },
            Modifier.weight(1f),
            cyclic = true,
            label = minuteLabel,
            colors = colors,
        )
        if (showSeconds) {
            MochiWheelPicker(
                sixty,
                s,
                { i ->
                    val (hh, mm, _) = parts(current)
                    change(hh * 3600 + mm * 60 + i)
                },
                Modifier.weight(1f),
                cyclic = true,
                label = secondLabel,
                colors = colors,
            )
        }
    }
}
