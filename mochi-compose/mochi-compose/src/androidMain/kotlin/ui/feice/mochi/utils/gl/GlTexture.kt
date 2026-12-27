// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.opengl.GLES30 as Gl
import android.opengl.GLUtils
import java.nio.ByteBuffer

internal fun createTexture(target: Int): Int {
    val id = IntArray(1)
    Gl.glGenTextures(1, id, 0)
    Gl.glBindTexture(target, id[0])
    Gl.glTexParameteri(target, Gl.GL_TEXTURE_MIN_FILTER, Gl.GL_LINEAR)
    Gl.glTexParameteri(target, Gl.GL_TEXTURE_MAG_FILTER, Gl.GL_LINEAR)
    Gl.glTexParameteri(target, Gl.GL_TEXTURE_WRAP_S, Gl.GL_CLAMP_TO_EDGE)
    Gl.glTexParameteri(target, Gl.GL_TEXTURE_WRAP_T, Gl.GL_CLAMP_TO_EDGE)
    return id[0]
}

/** 纹理和 FBO 都属于同一非共享 EGL 上下文，销毁上下文时一并释放。 */
internal class GlTexture {
    private val texture = createTexture(Gl.GL_TEXTURE_2D)
    private val framebuffer = IntArray(1).also { Gl.glGenFramebuffers(1, it, 0) }[0]
    var width = 0
        private set
    var height = 0
        private set

    fun allocate(w: Int, h: Int) {
        if (w == width && h == height) return
        check(w > 0 && h > 0)
        bind()
        Gl.glTexImage2D(Gl.GL_TEXTURE_2D, 0, Gl.GL_RGBA8, w, h, 0, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, null as ByteBuffer?)
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, framebuffer)
        Gl.glFramebufferTexture2D(Gl.GL_FRAMEBUFFER, Gl.GL_COLOR_ATTACHMENT0, Gl.GL_TEXTURE_2D, texture, 0)
        check(Gl.glCheckFramebufferStatus(Gl.GL_FRAMEBUFFER) == Gl.GL_FRAMEBUFFER_COMPLETE) { "FBO ${w}x$h" }
        width = w
        height = h
    }

    fun upload(bitmap: Bitmap) {
        val convert = bitmap.config != Bitmap.Config.ARGB_8888
        val rgba = if (convert) checkNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, false)) else bitmap
        try {
            allocate(rgba.width, rgba.height)
            bind()
            GLUtils.texSubImage2D(Gl.GL_TEXTURE_2D, 0, 0, 0, rgba)
        } finally {
            if (convert) rgba.recycle()
        }
    }

    fun bind() {
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, texture)
    }

    // 最后一步只读回指定矩形，不作为下一级纹理。切换阴影尺寸时复用现有目标。
    fun outputTarget(w: Int, h: Int) {
        if (w > width || h > height) allocate(w, h)
        target(w = w, h = h)
    }

    fun target(x: Int = 0, y: Int = 0, w: Int = width, h: Int = height) {
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, framebuffer)
        Gl.glViewport(x, y, w, h)
    }

    fun halve(src: GlTexture, x: Int, y: Int, w: Int, h: Int) {
        Gl.glBindFramebuffer(Gl.GL_READ_FRAMEBUFFER, src.framebuffer)
        Gl.glBindFramebuffer(Gl.GL_DRAW_FRAMEBUFFER, framebuffer)
        Gl.glBlitFramebuffer(x, y, x + 2 * w, y + 2 * h, 0, 0, w, h, Gl.GL_COLOR_BUFFER_BIT, Gl.GL_LINEAR)
    }
}

internal fun GlProgram.draw(input: GlTexture?, left: Float, top: Float, windowHeight: Int = 0) {
    Gl.glUniform2f(location("mochiOrigin"), left, top)
    Gl.glUniform1f(location("mochiWindowHeight"), windowHeight.toFloat())
    if (input == null) {
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, 0)
    } else {
        input.bind()
        Gl.glUniform1i(location("mochiInput"), 0)
        Gl.glUniform2f(location("mochiSize"), input.width.toFloat(), input.height.toFloat())
    }
    Gl.glDrawArrays(Gl.GL_TRIANGLES, 0, 3)
}
