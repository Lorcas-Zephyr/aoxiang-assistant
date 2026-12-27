// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap

/** 阴影和融球在滚动时只改变图层位置。局部坐标、着色器和参数不变时复用原图。 */
internal class GlDirectCache {
    private class Entry(val bitmap: Bitmap, val bytes: Int = bitmap.byteCount)
    private val entries = LinkedHashMap<GlDirectKey, Entry>(32, 0.75f, true)
    private var bytes = 0

    operator fun get(key: GlDirectKey): Bitmap? = entries[key]?.bitmap?.takeUnless { it.isRecycled }

    operator fun set(key: GlDirectKey, bitmap: Bitmap) {
        val previous = entries.put(key, Entry(bitmap))
        bytes += bitmap.byteCount - (previous?.bytes ?: 0)
        val iterator = entries.values.iterator()
        while (bytes > Limit || entries.size > 32) {
            // 显示列表仍可能持有位图，不能在淘汰时 recycle。
            bytes -= iterator.next().bytes
            iterator.remove()
        }
    }

    companion object {
        const val Limit = 4 * 1024 * 1024
    }
}

internal class GlDirectKey(
    private val source: String,
    private val width: Int,
    private val height: Int,
    private val left: Float,
    private val top: Float,
    floats: Map<String, FloatArray>,
    ints: Map<String, Int>,
    private val hardwareOutput: Boolean = false,
    private val allowPixelPack: Boolean = false,
) {
    private val values = floats.mapValues { it.value.copyOf() }
    private val integers = ints.toMap()

    override fun hashCode(): Int {
        var result = ((source.hashCode() * 31 + width) * 31 + height) * 31 + integers.hashCode()
        for ((name, array) in values) result += name.hashCode() xor array.contentHashCode()
        return result
    }

    override fun equals(other: Any?): Boolean = other is GlDirectKey &&
        hardwareOutput == other.hardwareOutput && allowPixelPack == other.allowPixelPack &&
        source == other.source && width == other.width && height == other.height &&
        left == other.left && top == other.top && integers == other.integers &&
        values.size == other.values.size &&
        values.all { (name, array) -> array.contentEquals(other.values[name]) }
}
