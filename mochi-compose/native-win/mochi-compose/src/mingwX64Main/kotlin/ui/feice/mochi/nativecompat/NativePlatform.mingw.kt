// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

import kotlin.native.identityHashCode
import kotlin.native.ref.WeakReference
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.toKString
import kotlinx.cinterop.toKStringFromUtf16
import kotlinx.cinterop.wcstr
import platform.posix.getenv
import platform.windows.GetLocalTime
import platform.windows.GetLocaleInfoEx
import platform.windows.GetProcAddress
import platform.windows.GetUserDefaultLocaleName
import platform.windows.LoadLibraryW
import platform.windows.SYSTEMTIME
import platform.windows.WCHARVar
import ui.feice.mochi.nativewin.Win32MonotonicClock

private const val MaxLocaleChars = 96

public actual fun userLocaleTag(): String = memScoped {
    val buffer = allocArray<WCHARVar>(MaxLocaleChars)
    if (GetUserDefaultLocaleName(buffer, MaxLocaleChars) > 0) buffer.toKStringFromUtf16() else "en-US"
}

public actual fun localeInfo(tag: String, type: Int): String = memScoped {
    val buffer = allocArray<WCHARVar>(MaxLocaleChars)
    if (GetLocaleInfoEx(tag, type.toUInt(), buffer, MaxLocaleChars) > 0) buffer.toKStringFromUtf16() else ""
}

public actual fun localDateTime(): IntArray = memScoped {
    val now = alloc<SYSTEMTIME>()
    GetLocalTime(now.ptr)
    intArrayOf(now.wYear.toInt(), now.wMonth.toInt(), now.wDay.toInt(), now.wHour.toInt(), now.wMinute.toInt(), now.wSecond.toInt())
}

public actual fun monotonicNanos(): Long = Win32MonotonicClock.nanoTime()

public actual fun identityOf(value: Any): Int = value.identityHashCode()

public actual class WeakRef<T : Any> actual constructor(value: T) {
    private val reference = WeakReference(value)
    actual val value: T? get() = reference.value
}

private typealias NormalizeFn = CPointer<CFunction<(Int, CPointer<WCHARVar>?, Int, CPointer<WCHARVar>?, Int) -> Int>>

// 该接口随系统提供，但 mingw 的默认链接库里没有。
private val normalizeString: NormalizeFn? by lazy {
    LoadLibraryW("normaliz.dll")?.let { GetProcAddress(it, "NormalizeString") }?.reinterpret()
}

public actual fun normalizeText(text: String, form: Int): String {
    val normalize = normalizeString ?: return text
    if (text.isEmpty()) return text
    return memScoped {
        val source = text.wcstr.ptr
        val capacity = normalize(form, source, text.length, null, 0)
        if (capacity <= 0) return text
        val buffer = allocArray<WCHARVar>(capacity + 1)
        val length = normalize(form, source, text.length, buffer, capacity)
        if (length <= 0) return text
        buffer[length] = 0u
        buffer.toKStringFromUtf16()
    }
}

public actual fun environmentVariable(name: String): String? = getenv(name)?.toKString()
