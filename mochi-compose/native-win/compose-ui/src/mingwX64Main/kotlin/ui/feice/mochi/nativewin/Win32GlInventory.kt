// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativewin

import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import platform.opengl32.GL_TEXTURE_2D
import platform.opengl32.GL_TEXTURE_HEIGHT
import platform.opengl32.GL_TEXTURE_WIDTH
import platform.opengl32.glBindTexture
import platform.opengl32.glGetTexLevelParameteriv
import platform.opengl32.glIsTexture

private const val ScanLimit = 20_000u
private const val GlArrayBuffer = 0x8892u
private const val GlBufferSize = 0x8764u

/** 排查显存占用：列出当前上下文里还活着的纹理与缓冲。会改动绑定状态，调用后要让 Skia 重置状态。 */
internal fun glInventory(): String = memScoped {
    val value = alloc<IntVar>()
    val textures = HashMap<String, Int>()
    var textureBytes = 0L
    for (id in 1u..ScanLimit) {
        if (glIsTexture(id).toInt() == 0) continue
        glBindTexture(GL_TEXTURE_2D.toUInt(), id)
        glGetTexLevelParameteriv(GL_TEXTURE_2D.toUInt(), 0, GL_TEXTURE_WIDTH.toUInt(), value.ptr)
        val width = value.value
        glGetTexLevelParameteriv(GL_TEXTURE_2D.toUInt(), 0, GL_TEXTURE_HEIGHT.toUInt(), value.ptr)
        textures["${width}x${value.value}"] = (textures["${width}x${value.value}"] ?: 0) + 1
        textureBytes += width.toLong() * value.value * 4
    }
    val isBuffer = wglGetProcAddress("glIsBuffer")?.reinterpret<CFunction<(UInt) -> UByte>>()
    val bind = wglGetProcAddress("glBindBuffer")?.reinterpret<CFunction<(UInt, UInt) -> Unit>>()
    val query = wglGetProcAddress("glGetBufferParameteriv")?.reinterpret<CFunction<(UInt, UInt, CPointer<IntVar>?) -> Unit>>()
    var buffers = 0
    var bufferBytes = 0L
    if (isBuffer != null && bind != null && query != null) {
        for (id in 1u..ScanLimit) {
            if (isBuffer(id).toInt() == 0) continue
            bind(GlArrayBuffer, id)
            query(GlArrayBuffer, GlBufferSize, value.ptr)
            buffers++
            bufferBytes += value.value
        }
    }
    "textures=${textures.values.sum()} ${textureBytes shr 20}MB ${textures.entries.sortedByDescending {
        it.value
    }.take(24).joinToString { "${it.key}*${it.value}" }} " +
        "buffers=$buffers ${bufferBytes shr 20}MB"
}
