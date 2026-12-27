// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package java.text

import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
import ui.feice.mochi.nativecompat.LocaleInfo
import ui.feice.mochi.nativecompat.codePointAt
import ui.feice.mochi.nativecompat.localeInfo
import ui.feice.mochi.nativecompat.normalizeText

// 公共源码用到的 java.text 子集，文案与格式来自系统区域设置。

public class DateFormatSymbols private constructor(locale: Locale) {
    val months: Array<String> = Array(13) { if (it < 12) localeInfo(locale.tag, LocaleInfo.January + it) else "" }

    /** 下标 1 为周日。 */
    val shortWeekdays: Array<String> = Array(8) {
        if (it == 0) "" else localeInfo(locale.tag, LocaleInfo.AbbreviatedMonday + (it + 5) % 7)
    }
    val amPmStrings: Array<String> = arrayOf(
        localeInfo(locale.tag, LocaleInfo.Am).ifEmpty { "AM" },
        localeInfo(locale.tag, LocaleInfo.Pm).ifEmpty { "PM" },
    )

    companion object {
        fun getInstance(locale: Locale): DateFormatSymbols = DateFormatSymbols(locale)
    }
}

public abstract class DateFormat {
    /** 这里只有公历，设置后不影响结果。 */
    var calendar: Calendar? = null

    abstract fun format(date: Date): String

    companion object {
        const val MEDIUM = 2
        const val SHORT = 3

        fun getDateInstance(style: Int, locale: Locale): DateFormat {
            val short = localeInfo(locale.tag, LocaleInfo.ShortDate).ifEmpty { "yyyy/M/d" }
            val pattern = if (style == SHORT) {
                short
            } else {
                // 系统没有「中等」长度的日期格式。
                when (locale.language) {
                    "zh", "ja" -> "y年M月d日"
                    "ko" -> "y년 M월 d일"
                    "en" -> if (short.startsWith('d')) "d MMM y" else "MMM d, y"
                    else -> short
                }
            }
            return SimpleDateFormat(pattern, locale)
        }

        fun getTimeInstance(@Suppress("UNUSED_PARAMETER") style: Int, locale: Locale): DateFormat =
            SimpleDateFormat(localeInfo(locale.tag, LocaleInfo.ShortTime).ifEmpty { "H:mm" }.replace(Regex("t+"), "a"), locale)
    }
}

public class SimpleDateFormat(private val pattern: String, private val locale: Locale) : DateFormat() {
    private val symbols by lazy { DateFormatSymbols.getInstance(locale) }

    fun toPattern(): String = pattern

    override fun format(date: Date): String = buildString {
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            if (c == '\'') {
                val end = pattern.indexOf('\'', i + 1).let { if (it < 0) pattern.length else it }
                append(if (end == i + 1) "'" else pattern.substring(i + 1, end))
                i = end + 1
                continue
            }
            var n = 1
            while (i + n < pattern.length && pattern[i + n] == c) n++
            when (c) {
                'y' -> append(if (n == 2) (date.year % 100).pad(2) else date.year.pad(n))

                'M', 'L' -> when {
                    n <= 2 -> append((date.month + 1).pad(n))
                    n == 3 -> append(localeInfo(locale.tag, AbbreviatedJanuary + date.month))
                    else -> append(symbols.months[date.month])
                }

                'd' -> append(date.day.pad(n))

                'H' -> append(date.hour.pad(n))

                'h' -> append(((date.hour + 11) % 12 + 1).pad(n))

                'm' -> append(date.minute.pad(n))

                's' -> append(date.second.pad(n))

                'a' -> append(symbols.amPmStrings[if (date.hour < 12) 0 else 1])

                else -> append(pattern, i, i + n)
            }
            i += n
        }
    }

    private fun Int.pad(width: Int): String = toString().padStart(width, '0')

    private companion object {
        const val AbbreviatedJanuary = 0x44
    }
}

public class NumberFormat private constructor(private val locale: Locale, private val showCurrency: Boolean) {
    public var minimumFractionDigits: Int = 0
    public var maximumFractionDigits: Int = 3
    public var currency: Currency? = null
    private val decimal = localeInfo(locale.tag, LocaleInfo.Decimal).ifEmpty { "." }
    private val thousand = localeInfo(locale.tag, LocaleInfo.Thousand)

    public fun format(value: Number): String {
        val text = formatNumber(value.toDouble())
        if (!showCurrency) return text
        val code = currency?.currencyCode.orEmpty()
        return when (locale.language) {
            "zh" -> (if (code == "CNY") "¥" else code) + text
            "en" -> (if (code == "CNY") "CN¥" else code) + text
            else -> "$text\u00A0$code"
        }
    }

    private fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        val scale = 10.0.pow(maximumFractionDigits)
        val scaled = (abs(value) * scale).roundToLong()
        val whole = (scaled / scale.toLong()).toString()
        var fraction = (scaled % scale.toLong()).toString().padStart(maximumFractionDigits, '0').take(maximumFractionDigits)
        while (fraction.length > minimumFractionDigits && fraction.endsWith('0')) fraction = fraction.dropLast(1)
        return buildString {
            if (value < 0 && scaled != 0L) append('-')
            whole.forEachIndexed { index, c ->
                if (index > 0 && (whole.length - index) % 3 == 0) append(thousand)
                append(c)
            }
            if (fraction.isNotEmpty()) append(decimal).append(fraction)
        }
    }

    public companion object {
        public fun getNumberInstance(): NumberFormat = NumberFormat(Locale.getDefault(), showCurrency = false)
        public fun getIntegerInstance(): NumberFormat = getNumberInstance().apply { maximumFractionDigits = 0 }
        public fun getCurrencyInstance(locale: Locale): NumberFormat = NumberFormat(locale, showCurrency = true)
    }
}

public object Normalizer {
    public enum class Form(internal val id: Int) { NFC(1), NFD(2), NFKC(5), NFKD(6) }

    public fun normalize(text: String, form: Form): String = normalizeText(text, form.id)
}

/** 按码点切分；组合符号、连接符与旗帜由调用方再合并。 */
public class BreakIterator private constructor() {
    private var text = ""
    private var position = 0

    fun setText(value: String) {
        text = value
        position = 0
    }

    fun first(): Int {
        position = 0
        return 0
    }

    fun next(): Int {
        if (position >= text.length) return DONE
        position += if (text.codePointAt(position) > 0xFFFF) 2 else 1
        return position
    }

    companion object {
        const val DONE = -1
        fun getCharacterInstance(@Suppress("UNUSED_PARAMETER") locale: Locale): BreakIterator = BreakIterator()
    }
}
