// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

public actual fun userLocaleTag(): String = browserLanguage()

private fun browserLanguage(): String = js("navigator.language || 'en-US'")

/** 兼容代码以 Win32 的 `LOCALE_*` 常量区分要读的内容，这里换成浏览器的 `Intl`。 */
public actual fun localeInfo(tag: String, type: Int): String = when (type) {
    LocaleInfo.Decimal -> numberPart(tag, "decimal")

    LocaleInfo.Thousand -> numberPart(tag, "group")

    LocaleInfo.ShortDate -> shortDatePattern(tag)

    LocaleInfo.ShortTime -> shortTimePattern(tag)

    LocaleInfo.Am -> dayPeriod(tag, 9)

    LocaleInfo.Pm -> dayPeriod(tag, 21)

    LocaleInfo.FirstDayOfWeek -> firstDayOfWeek(tag).toString()

    in LocaleInfo.AbbreviatedMonday until LocaleInfo.AbbreviatedMonday + 7 ->
        weekdayName(tag, type - LocaleInfo.AbbreviatedMonday)

    in LocaleInfo.January until LocaleInfo.January + 12 -> monthName(tag, "long", type - LocaleInfo.January)

    in AbbreviatedJanuary until AbbreviatedJanuary + 12 -> monthName(tag, "short", type - AbbreviatedJanuary)

    else -> ""
}

private const val AbbreviatedJanuary = 0x44

private fun numberPart(tag: String, part: String): String =
    js("(new Intl.NumberFormat(tag).formatToParts(1234567.8).find(p => p.type === part) || { value: '' }).value")

/** 用一个月、日都是一位数的日期试排，从结果推出格式。 */
private fun shortDatePattern(tag: String): String = js(
    """new Intl.DateTimeFormat(tag, { dateStyle: 'short', timeZone: 'UTC', calendar: 'gregory' })
        .formatToParts(new Date(Date.UTC(2024, 0, 2)))
        .map(p => p.type === 'year' ? (p.value.length === 2 ? 'yy' : 'yyyy')
            : p.type === 'month' ? 'M'.repeat(p.value.length)
            : p.type === 'day' ? 'd'.repeat(p.value.length)
            : p.type === 'literal' ? p.value : '')
        .join('')""",
)

private fun shortTimePattern(tag: String): String = js(
    """(() => {
        const format = new Intl.DateTimeFormat(tag, { timeStyle: 'short', timeZone: 'UTC' });
        const half = format.resolvedOptions().hour12;
        return format.formatToParts(new Date(Date.UTC(2024, 0, 2, 3, 4)))
            .map(p => p.type === 'hour' ? (half ? 'h' : 'H').repeat(p.value.length)
                : p.type === 'minute' ? 'mm'
                : p.type === 'dayPeriod' ? 'a'
                : p.type === 'literal' ? p.value : '')
            .join('');
    })()""",
)

private fun dayPeriod(tag: String, hour: Int): String = js(
    """(new Intl.DateTimeFormat(tag, { hour: 'numeric', hour12: true, timeZone: 'UTC' })
        .formatToParts(new Date(Date.UTC(2024, 0, 2, hour)))
        .find(p => p.type === 'dayPeriod') || { value: '' }).value""",
)

/** 0 表示周一。Firefox 读不到这一项，按最常见的两种情况处理。 */
private fun firstDayOfWeek(tag: String): Int = js(
    """(() => {
        const locale = new Intl.Locale(tag);
        const week = locale.getWeekInfo ? locale.getWeekInfo() : locale.weekInfo;
        if (week) return week.firstDay - 1;
        return /^(en|ja|ko|pt)\b/.test(tag) && !/GB|IE|AU|NZ/.test(tag) ? 6 : 0;
    })()""",
)

private fun weekdayName(tag: String, day: Int): String = js(
    "new Intl.DateTimeFormat(tag, { weekday: 'short', timeZone: 'UTC' }).format(new Date(Date.UTC(2024, 0, 1 + day)))",
)

private fun monthName(tag: String, style: String, month: Int): String = js(
    "new Intl.DateTimeFormat(tag, { month: style, timeZone: 'UTC' }).format(new Date(Date.UTC(2024, month, 1)))",
)

public actual fun localDateTime(): IntArray = IntArray(6, ::localDateField)

private fun localDateField(index: Int): Int = js(
    """(() => {
        const now = new Date();
        return [now.getFullYear(), now.getMonth() + 1, now.getDate(), now.getHours(), now.getMinutes(), now.getSeconds()][index];
    })()""",
)

/** 与屏幕刷新回调使用同一个时钟。 */
public actual fun monotonicNanos(): Long = (performanceNow() * 1_000_000.0).toLong()

private fun performanceNow(): Double = js("performance.now()")

/** Kotlin/Wasm 没有公开按身份取的散列值。调用方都会再比较对象本身，内容相同只会多比一次。 */
public actual fun identityOf(value: Any): Int = value.hashCode()

public actual class WeakRef<T : Any> actual constructor(value: T) {
    private val reference = createWeakRef(value.toJsReference())

    @Suppress("UNCHECKED_CAST")
    actual val value: T? get() = dereference(reference)?.let { (it as JsReference<T>).get() }
}

private fun createWeakRef(value: JsAny): JsAny = js("new WeakRef(value)")

private fun dereference(reference: JsAny): JsAny? = js("reference.deref()")

public actual fun normalizeText(text: String, form: Int): String = when (form) {
    1 -> normalize(text, "NFC")
    2 -> normalize(text, "NFD")
    5 -> normalize(text, "NFKC")
    6 -> normalize(text, "NFKD")
    else -> text
}

private fun normalize(text: String, form: String): String = js("text.normalize(form)")

public actual fun environmentVariable(name: String): String? = null
