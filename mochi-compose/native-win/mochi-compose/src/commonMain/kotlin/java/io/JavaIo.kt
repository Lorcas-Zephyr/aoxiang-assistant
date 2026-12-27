// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package java.io

public interface Serializable

public class InputStream(private val data: ByteArray) : AutoCloseable {
    private var position = 0

    public fun available(): Int = data.size - position

    public fun read(): Int = if (position < data.size) data[position++].toInt() and 0xFF else -1

    public fun read(target: ByteArray, offset: Int, length: Int): Int {
        val count = minOf(length, available())
        if (count <= 0) return -1
        data.copyInto(target, offset, position, position + count)
        position += count
        return count
    }

    public fun readBytes(): ByteArray = data.copyOfRange(position, data.size).also { position = data.size }

    override fun close() = Unit
}
