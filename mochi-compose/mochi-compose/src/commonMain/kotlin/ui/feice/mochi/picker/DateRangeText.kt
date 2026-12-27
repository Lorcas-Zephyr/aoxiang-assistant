// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** 起止日期之间的连接号。胶囊按它把文字拆成起点和终点，各自过渡 */
internal const val DateRangeSeparator = " – "

/** 日期格式里的一段：[field] 是 `y`、`M`、`d` 这类字段，连接文字为 null */
private class PatternPart(val text: String, val field: Char?)

/**
 * 按 [pattern]（系统的中等长度日期格式）拼出一段日期。
 *
 * 今年的日期不写年份，同一年的年份只写一次。月份是单词的语言里，同一个月只写一次月份（`Dec 24 – 28`）；
 * 月份是数字时两端都写，免得单独的数字分不清是几月几日。起止是同一天时只写一个日期。
 */
internal fun dateRangeFormatter(pattern: String, locale: Locale, currentYear: Int): (MochiDate, MochiDate) -> String {
    val full = parsePattern(pattern).without('G')
    val yearAt = full.indexOfFirst { it.field == 'y' }
    val monthAt = full.indexOfFirst { it.field.isMonth() }
    val dayAt = full.indexOfFirst { it.field == 'd' }
    val yearFirst = yearAt < dayAt
    val monthFirst = monthAt < dayAt
    val monthIsWord = monthAt >= 0 && full[monthAt].text.length >= 3
    // 有的地区默认不用公历，这里固定用公历
    val calendar = Calendar.getInstance(Locale.ROOT)
    val formats = HashMap<Pair<Boolean, Boolean>, SimpleDateFormat>()

    fun text(date: MochiDate, year: Boolean, month: Boolean = true): String {
        val format = formats.getOrPut(year to month) {
            var parts = full
            if (!year) parts = parts.without('y')
            if (!month) parts = parts.without(full[monthAt].field)
            SimpleDateFormat(parts.joinToString("") { it.text }, locale).also { it.calendar = Calendar.getInstance(Locale.ROOT) }
        }
        calendar.clear()
        calendar.set(date.year, date.month - 1, date.day)
        return format.format(calendar.time)
    }

    return { start, end ->
        val startYear = start.year != currentYear
        val endYear = end.year != currentYear
        if (start == end) {
            text(start, startYear)
        } else {
            val sameYear = start.year == end.year
            val sharedMonth = monthIsWord && sameYear && start.month == end.month
            val from = text(start, year = startYear && (!sameYear || yearFirst), month = !sharedMonth || monthFirst)
            val to = text(end, year = endYear && (!sameYear || !yearFirst), month = !sharedMonth || !monthFirst)
            from + DateRangeSeparator + to
        }
    }
}

private fun Char?.isMonth(): Boolean = this == 'M' || this == 'L'

/** 拆成字段和连接文字。引号里的原样保留，拼回去仍是有效的格式 */
private fun parsePattern(pattern: String): List<PatternPart> {
    val parts = mutableListOf<PatternPart>()
    var i = 0
    while (i < pattern.length) {
        val c = pattern[i]
        val from = i
        when {
            c == '\'' -> {
                val close = pattern.indexOf('\'', i + 1)
                i = if (close < 0) pattern.length else close + 1
                parts += PatternPart(pattern.substring(from, i), null)
            }

            c in 'a'..'z' || c in 'A'..'Z' -> {
                while (i < pattern.length && pattern[i] == c) i++
                parts += PatternPart(pattern.substring(from, i), c)
            }

            else -> {
                i++
                parts += PatternPart(c.toString(), null)
            }
        }
    }
    return parts
}

/** 去掉一个字段和它的连接文字。去掉末尾字段时留下序号点，`24.12.2026` 变成 `24.12.` */
private fun List<PatternPart>.without(field: Char?): List<PatternPart> {
    val at = indexOfFirst { it.field != null && it.field == field }
    if (at < 0) return this
    val next = (at + 1 until size).firstOrNull { this[it].field != null }
    if (next != null) return take(at) + drop(next)
    val previous = (at - 1 downTo 0).firstOrNull { this[it].field != null } ?: return this
    val dot = this[previous + 1].takeIf { it.field == null && it.text == "." }
    return take(previous + 1) + listOfNotNull(dot)
}
