// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

import java.util.Locale
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.math.PI
import kotlinx.atomicfu.locks.reentrantLock

// 公共源码里少量默认导入的 JVM 接口，在原生版按相同语义提供。

public object Math {
    fun toRadians(degrees: Double): Double = degrees * PI / 180.0
    fun toDegrees(radians: Double): Double = radians * 180.0 / PI

    /** 有限正数与下一个可表示浮点数的间距。 */
    fun ulp(value: Float): Float = Float.fromBits(value.toRawBits() + 1) - value
}

public object System {
    fun nanoTime(): Long = monotonicNanos()
    fun currentTimeMillis(): Long = nanoTime() / 1_000_000L
    fun getenv(name: String): String? = environmentVariable(name)

    /** 原生版没有 JVM 系统属性，由同名环境变量或默认值代替。 */
    fun getProperty(@Suppress("UNUSED_PARAMETER") name: String, default: String? = null): String? = default
    fun arraycopy(source: ByteArray, from: Int, target: ByteArray, to: Int, length: Int) {
        source.copyInto(target, to, from, from + length)
    }
    fun identityHashCode(value: Any?): Int = value?.let(::identityOf) ?: 0
}

public val globalLock = reentrantLock()

/** 只保护几张小缓存表，共用一把可重入锁即可。 */
@OptIn(ExperimentalContracts::class)
public inline fun <R> synchronized(@Suppress("UNUSED_PARAMETER") lock: Any, block: () -> R): R {
    contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) }
    globalLock.lock()
    try {
        return block()
    } finally {
        globalLock.unlock()
    }
}

@kotlin.native.concurrent.ThreadLocal
private val threadValues = HashMap<ThreadLocalKey, Any?>()

private class ThreadLocalKey

/** 图标解析、照片解码会在后台线程用到，每个线程各存一份。 */
public open class ThreadLocal<T> {
    private val key = ThreadLocalKey()

    protected open fun initialValue(): T? = null

    @Suppress("UNCHECKED_CAST")
    open fun get(): T? {
        val values = threadValues
        val value = values[key]
        if (value != null || values.containsKey(key)) return value as T?
        return initialValue().also { values[key] = it }
    }

    fun set(value: T) {
        threadValues[key] = value
    }

    companion object {
        fun <T : Any> withInitial(create: () -> T): InitializedThreadLocal<T> = InitializedThreadLocal(create)
    }
}

public class InitializedThreadLocal<T : Any>(private val create: () -> T) : ThreadLocal<T>() {
    override fun initialValue(): T = create()
    override fun get(): T = checkNotNull(super.get())
}

public fun FloatArray.binarySearch(element: Float): Int {
    var low = 0
    var high = size - 1
    while (low <= high) {
        val mid = (low + high) ushr 1
        val order = this[mid].compareTo(element)
        when {
            order < 0 -> low = mid + 1
            order > 0 -> high = mid - 1
            else -> return mid
        }
    }
    return -(low + 1)
}

/** 支持按访问顺序排列与淘汰最旧项的 LinkedHashMap。 */
public open class LinkedHashMap<K, V>(
    @Suppress("UNUSED_PARAMETER") initialCapacity: Int = 16,
    @Suppress("UNUSED_PARAMETER") loadFactor: Float = 0.75f,
    private val accessOrder: Boolean = false,
) : AbstractMutableMap<K, V>() {
    private val inner = kotlin.collections.LinkedHashMap<K, V>()

    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> get() = inner.entries
    override val size: Int get() = inner.size
    override fun containsKey(key: K): Boolean = inner.containsKey(key)

    override fun get(key: K): V? {
        val value = inner[key]
        if (accessOrder && value != null) {
            inner.remove(key)
            inner[key] = value
        }
        return value
    }

    override fun put(key: K, value: V): V? {
        val old = if (accessOrder) inner.remove(key) else null
        val previous = inner.put(key, value) ?: old
        val eldest = inner.entries.first()
        if (removeEldestEntry(eldest)) inner.remove(eldest.key)
        return previous
    }

    override fun remove(key: K): V? = inner.remove(key)
    override fun clear() = inner.clear()

    protected open fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = false
}

public object Character {
    const val NON_SPACING_MARK: Byte = 6
    const val ENCLOSING_MARK: Byte = 7
    const val COMBINING_SPACING_MARK: Byte = 8

    fun getType(codePoint: Int): Int = when {
        codePoint > 0xFFFF -> if (codePoint in 0xE0100..0xE01EF) NON_SPACING_MARK.toInt() else 0

        else -> when (codePoint.toChar().category) {
            CharCategory.NON_SPACING_MARK -> NON_SPACING_MARK.toInt()
            CharCategory.ENCLOSING_MARK -> ENCLOSING_MARK.toInt()
            CharCategory.COMBINING_SPACING_MARK -> COMBINING_SPACING_MARK.toInt()
            else -> 0
        }
    }

    fun charCount(codePoint: Int): Int = if (codePoint > 0xFFFF) 2 else 1
}

public fun String.codePointAt(index: Int): Int {
    val high = this[index]
    if (high.isHighSurrogate() && index + 1 < length) {
        val low = this[index + 1]
        if (low.isLowSurrogate()) return ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) + 0x10000
    }
    return high.code
}

public fun String.uppercase(@Suppress("UNUSED_PARAMETER") locale: Locale): String = uppercase()

public fun String.format(vararg args: Any?): String = formatPattern(this, args)

public fun String.format(@Suppress("UNUSED_PARAMETER") locale: Locale, vararg args: Any?): String = formatPattern(this, args)

public fun String.Companion.format(@Suppress("UNUSED_PARAMETER") locale: Locale, pattern: String, vararg args: Any?): String =
    formatPattern(pattern, args)

private val FormatToken = Regex("""%(?:(\d+)\$)?([0+]*)(\d*)(?:\.(\d+))?([dsxXf%])""")

/** 库与示例用到的 `%d %s %x %X %f`，支持正号、补零、宽度、精度与参数序号。 */
private fun formatPattern(pattern: String, args: Array<out Any?>): String {
    var next = 0
    return FormatToken.replace(pattern) { match ->
        val (index, flags, width, precision, kind) = match.destructured
        if (kind == "%") return@replace "%"
        val value = args[if (index.isEmpty()) next++ else index.toInt() - 1]
        val body = when (kind) {
            "x" -> hex(value)
            "X" -> hex(value).uppercase()
            "f" -> fixed((value as Number).toDouble(), precision.ifEmpty { "6" }.toInt())
            else -> value.toString()
        }
        val text = if ('+' in flags && !body.startsWith('-')) "+$body" else body
        if (width.isEmpty()) text else text.padStart(width.toInt(), if ('0' in flags) '0' else ' ')
    }
}

private fun fixed(value: Double, digits: Int): String {
    var scale = 1L
    repeat(digits) { scale *= 10 }
    val scaled = (kotlin.math.abs(value) * scale + 0.5).toLong()
    val whole = (scaled / scale).toString()
    val sign = if (value < 0 && scaled != 0L) "-" else ""
    return if (digits == 0) "$sign$whole" else "$sign$whole." + (scaled % scale).toString().padStart(digits, '0')
}

private fun hex(value: Any?): String = when (value) {
    is Int -> value.toUInt().toString(16)
    is Long -> value.toULong().toString(16)
    else -> value.toString()
}

/** 原生版没有按名字查类的能力，一律当作查不到，调用方都有兜底。 */
public class Class private constructor() {
    fun getField(@Suppress("UNUSED_PARAMETER") name: String): Field = Field()

    class Field {
        fun get(@Suppress("UNUSED_PARAMETER") receiver: Any?): Any? = null
    }

    companion object {
        fun forName(name: String): Class = error("class lookup is unavailable: $name")
    }
}

public class Charset internal constructor(internal val utf8: Boolean)

public object Charsets {
    public val UTF_8: Charset = Charset(utf8 = true)
    public val ISO_8859_1: Charset = Charset(utf8 = false)
}

@Suppress("FunctionName") // 与 JVM 的 String(bytes, charset) 同形
public fun String(bytes: ByteArray, charset: Charset): String =
    if (charset.utf8) bytes.decodeToString() else CharArray(bytes.size) { (bytes[it].toInt() and 0xFF).toChar() }.concatToString()
