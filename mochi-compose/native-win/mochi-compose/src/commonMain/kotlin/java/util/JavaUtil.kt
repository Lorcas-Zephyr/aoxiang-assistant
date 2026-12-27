// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package java.util

import ui.feice.mochi.nativecompat.LocaleInfo
import ui.feice.mochi.nativecompat.WeakRef
import ui.feice.mochi.nativecompat.identityOf
import ui.feice.mochi.nativecompat.localDateTime
import ui.feice.mochi.nativecompat.localeInfo
import ui.feice.mochi.nativecompat.synchronized
import ui.feice.mochi.nativecompat.userLocaleTag

// 公共源码用到的 java.util 子集。

public data class Locale(val tag: String) {
    val language: String get() = tag.substringBefore('-')
    fun toLanguageTag(): String = tag

    companion object {
        val ROOT: Locale = Locale("")
        val US: Locale = Locale("en-US")
        private var selected: Locale? = null

        fun getDefault(): Locale = selected ?: Locale(userLocaleTag()).also { selected = it }
        fun setDefault(locale: Locale) {
            selected = locale
        }
        fun forLanguageTag(tag: String): Locale = Locale(tag)
    }
}

/** 不带时区的本地日期时间，只用来格式化。 */
public class Date(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int, val second: Int)

public class Calendar private constructor(private val locale: Locale) {
    private val fields = IntArray(FieldCount)

    val time: Date
        get() = Date(fields[YEAR], fields[MONTH], fields[DAY_OF_MONTH], fields[HOUR_OF_DAY], fields[MINUTE], fields[SECOND])

    /** Win32 以 0 表示周一，`Calendar` 以 1 表示周日。 */
    val firstDayOfWeek: Int
        get() = ((localeInfo(locale.tag, LocaleInfo.FirstDayOfWeek).toIntOrNull() ?: 6) + 1) % 7 + 1

    fun get(field: Int): Int = fields[field]

    fun clear() {
        fields.fill(0)
        fields[YEAR] = 1970
        fields[DAY_OF_MONTH] = 1
    }

    fun set(year: Int, month: Int, day: Int) {
        fields[YEAR] = year
        fields[MONTH] = month
        fields[DAY_OF_MONTH] = day
    }

    fun set(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int) {
        set(year, month, day)
        fields[HOUR_OF_DAY] = hour
        fields[MINUTE] = minute
        fields[SECOND] = second
    }

    companion object {
        const val YEAR = 0
        const val MONTH = 1
        const val DAY_OF_MONTH = 2
        const val HOUR_OF_DAY = 3
        const val MINUTE = 4
        const val SECOND = 5
        private const val FieldCount = 6

        const val SUNDAY = 1
        const val MONDAY = 2
        const val TUESDAY = 3
        const val WEDNESDAY = 4
        const val THURSDAY = 5
        const val FRIDAY = 6
        const val SATURDAY = 7

        fun getInstance(locale: Locale = Locale.getDefault()): Calendar = Calendar(locale).apply {
            val now = localDateTime()
            set(now[0], now[1] - 1, now[2], now[3], now[4], now[5])
        }
    }
}

public typealias LinkedHashMap<K, V> = ui.feice.mochi.nativecompat.LinkedHashMap<K, V>

/** 键按对象身份比较。 */
private class IdentityKey(val value: Any) {
    override fun hashCode(): Int = identityOf(value)
    override fun equals(other: Any?): Boolean = other is IdentityKey && other.value === value
}

public class IdentityHashMap<K : Any, V> {
    private val inner = HashMap<IdentityKey, V>()

    operator fun get(key: K): V? = inner[IdentityKey(key)]
    operator fun set(key: K, value: V) {
        inner[IdentityKey(key)] = value
    }
    fun remove(key: K): V? = inner.remove(IdentityKey(key))
    fun containsKey(key: K): Boolean = inner.containsKey(IdentityKey(key))
    fun getValue(key: K): V = inner.getValue(IdentityKey(key))
    fun getOrPut(key: K, create: () -> V): V = inner.getOrPut(IdentityKey(key), create)
    val values: MutableCollection<V> get() = inner.values
    val size: Int get() = inner.size
    fun isEmpty(): Boolean = inner.isEmpty()
}

/** 弱键表：键被回收后，对应项在表长到上次清理后的两倍时一并清掉。 */
public class WeakHashMap<K : Any, V> {
    private class Entry<K : Any, V>(val key: WeakRef<K>, var value: V)

    private val buckets = HashMap<Int, MutableList<Entry<K, V>>>()
    private var count = 0
    private var purgeAt = 64

    private fun find(key: K): Entry<K, V>? = buckets[identityOf(key)]?.firstOrNull { it.key.value === key }

    operator fun get(key: K): V? = find(key)?.value
    fun containsKey(key: K): Boolean = find(key) != null

    operator fun set(key: K, value: V) {
        find(key)?.let {
            it.value = value
            return
        }
        if (count >= purgeAt) purge()
        buckets.getOrPut(identityOf(key)) { ArrayList(1) }.add(Entry(WeakRef(key), value))
        count++
    }

    fun getOrPut(key: K, create: () -> V): V = find(key)?.value ?: create().also { set(key, it) }

    fun remove(key: K): V? {
        val bucket = buckets[identityOf(key)] ?: return null
        val entry = bucket.firstOrNull { it.key.value === key } ?: return null
        bucket.remove(entry)
        count--
        return entry.value
    }

    private fun purge() {
        val iterator = buckets.values.iterator()
        count = 0
        while (iterator.hasNext()) {
            val bucket = iterator.next()
            bucket.removeAll { it.key.value == null }
            if (bucket.isEmpty()) iterator.remove() else count += bucket.size
        }
        purgeAt = (count * 2).coerceAtLeast(64)
    }
}

public class WeakSet<T : Any>(private val map: WeakHashMap<T, Boolean>) {
    fun add(value: T) {
        map[value] = true
    }
    fun contains(value: T): Boolean = map.containsKey(value)
}

public object Arrays {
    fun sort(array: LongArray, from: Int, to: Int) = array.sort(from, to)
}

public object Collections {
    fun <T : Any> newSetFromMap(map: WeakHashMap<T, Boolean>): WeakSet<T> = WeakSet(map)
    fun <T : Any> synchronizedSet(set: WeakSet<T>): WeakSet<T> = set
    fun <K, V> synchronizedMap(map: MutableMap<K, V>): MutableMap<K, V> = SynchronizedMap(map)
}

private class SynchronizedMap<K, V>(private val inner: MutableMap<K, V>) : MutableMap<K, V> by inner {
    override fun get(key: K): V? = synchronized(inner) { inner[key] }
    override fun put(key: K, value: V): V? = synchronized(inner) { inner.put(key, value) }
    override fun remove(key: K): V? = synchronized(inner) { inner.remove(key) }
    override fun containsKey(key: K): Boolean = synchronized(inner) { inner.containsKey(key) }
    override fun clear() = synchronized(inner) { inner.clear() }
}

public class Currency private constructor(public val currencyCode: String) {
    public companion object {
        public fun getInstance(code: String): Currency = Currency(code)
    }
}
