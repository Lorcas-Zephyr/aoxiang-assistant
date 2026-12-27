// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.opengl.GLES30 as Gl
import androidx.annotation.RequiresApi

/**
 * 小图层先让 GLES 写入像素缓冲，栅栏已完成才映射。连续三次未就绪后，本上下文直接用硬件窗口。
 * 缓冲随非共享上下文销毁。每张交给显示列表的位图独立持有像素。
 */
internal class GlPixelPack {
    private var misses = 0
    private var buffer = 0
    private var capacity = 0
    var enabled = true
        private set

    @RequiresApi(29)
    fun tryRead(width: Int, height: Int): Bitmap? {
        checkGl()
        val size = width * height * 4
        if (buffer == 0) buffer = IntArray(1).also { Gl.glGenBuffers(1, it, 0) }[0]
        enabled = false
        if (buffer == 0) return null
        Gl.glBindBuffer(Gl.GL_PIXEL_PACK_BUFFER, buffer)
        try {
            if (capacity < size) {
                Gl.glBufferData(Gl.GL_PIXEL_PACK_BUFFER, size, null, Gl.GL_STREAM_READ)
                capacity = size
            }
            Gl.glReadPixels(0, 0, width, height, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, 0)
            when (Gl.glGetError()) {
                Gl.GL_NO_ERROR -> Unit
                Gl.GL_OUT_OF_MEMORY -> throw OutOfMemoryError("GLES pixel pack")
                else -> return null
            }
            val fence = Gl.glFenceSync(Gl.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
            if (fence == 0L) return null
            val bitmap: Bitmap
            val status = try {
                Gl.glFlush()
                // 让分配工作与 GPU 传输重叠，查询栅栏时不等待。
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                Gl.glClientWaitSync(fence, 0, 0L)
            } finally {
                Gl.glDeleteSync(fence)
            }
            if (status != Gl.GL_ALREADY_SIGNALED && status != Gl.GL_CONDITION_SATISFIED) {
                bitmap.recycle()
                enabled = status == Gl.GL_TIMEOUT_EXPIRED && ++misses < 3
                // 未完成的存储仍归 GPU 所有。再次提交时分配新存储。
                capacity = 0
                return null
            }
            misses = 0
            val bytes = Gl.glMapBufferRange(Gl.GL_PIXEL_PACK_BUFFER, 0, size, Gl.GL_MAP_READ_BIT)
            if (bytes == null) {
                bitmap.recycle()
                return null
            }
            try {
                bitmap.copyPixelsFromBuffer(bytes)
            } finally {
                enabled = Gl.glUnmapBuffer(Gl.GL_PIXEL_PACK_BUFFER)
            }
            if (!enabled) bitmap.recycle()
            return bitmap.takeIf { enabled }
        } finally {
            Gl.glBindBuffer(Gl.GL_PIXEL_PACK_BUFFER, 0)
        }
    }
}
