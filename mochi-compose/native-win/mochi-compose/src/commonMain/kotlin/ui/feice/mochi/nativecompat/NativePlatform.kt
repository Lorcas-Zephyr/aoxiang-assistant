// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

public expect fun userLocaleTag(): String

/** 读取系统区域设置；`type` 是 Win32 的 `LOCALE_*` 常量。 */
public expect fun localeInfo(tag: String, type: Int): String

/** 本地时间：年、月（从 1 起）、日、时、分、秒。 */
public expect fun localDateTime(): IntArray

public expect fun monotonicNanos(): Long

/** 按 Unicode 规范化；[form] 是 Win32 `NORM_FORM` 的取值。 */
public expect fun normalizeText(text: String, form: Int): String

public expect fun environmentVariable(name: String): String?

public expect fun identityOf(value: Any): Int

public expect class WeakRef<T : Any>(value: T) {
    val value: T?
}

public object LocaleInfo {
    const val Decimal = 0x0E
    const val Thousand = 0x0F
    const val ShortDate = 0x1F
    const val Am = 0x28
    const val Pm = 0x29
    const val AbbreviatedMonday = 0x31
    const val January = 0x38
    const val ShortTime = 0x79
    const val FirstDayOfWeek = 0x100C
}
