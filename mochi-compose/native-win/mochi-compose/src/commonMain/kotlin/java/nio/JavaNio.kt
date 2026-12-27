// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package java.nio

// 像素搬运用到的 java.nio 子集，只支持小端。

public class ByteOrder private constructor() {
    companion object {
        val LITTLE_ENDIAN: ByteOrder = ByteOrder()
    }
}

public class ByteBuffer private constructor(private val data: ByteArray) {
    private var position = 0

    fun order(@Suppress("UNUSED_PARAMETER") order: ByteOrder): ByteBuffer = this
    fun array(): ByteArray = data

    fun clear() {
        position = 0
    }

    fun flip() {
        position = 0
    }

    fun put(source: ByteArray, offset: Int, length: Int) {
        source.copyInto(data, position, offset, offset + length)
        position += length
    }

    fun putInt(value: Int) {
        for (shift in 0..24 step 8) data[position++] = (value shr shift).toByte()
    }

    fun asIntBuffer(): IntBuffer = IntBuffer(data)

    companion object {
        fun allocate(size: Int): ByteBuffer = ByteBuffer(ByteArray(size))
    }
}

public class IntBuffer(private val data: ByteArray) {
    fun put(source: IntArray) {
        var p = 0
        for (value in source) for (shift in 0..24 step 8) data[p++] = (value shr shift).toByte()
    }

    fun get(target: IntArray, offset: Int, length: Int) {
        for (i in 0 until length) {
            val p = i * 4
            target[offset + i] = (data[p].toInt() and 0xFF) or
                ((data[p + 1].toInt() and 0xFF) shl 8) or
                ((data[p + 2].toInt() and 0xFF) shl 16) or
                ((data[p + 3].toInt() and 0xFF) shl 24)
        }
    }
}
