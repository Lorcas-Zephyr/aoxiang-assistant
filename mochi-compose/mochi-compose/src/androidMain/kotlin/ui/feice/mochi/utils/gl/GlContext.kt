// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.opengl.EGL14 as Egl
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Build
import java.io.Closeable

/** 创建途中失败也按相反顺序释放已取得的资源。 */
internal class GlLifetime : Closeable {
    private val cleanup = ArrayDeque<() -> Unit>()

    fun onClose(action: () -> Unit) {
        cleanup.addLast(action)
    }

    override fun close() {
        var failure: Throwable? = null
        while (cleanup.isNotEmpty()) {
            try {
                cleanup.removeLast().invoke()
            } catch (e: Throwable) {
                if (failure == null) failure = e else failure.addSuppressed(e)
            }
        }
        failure?.let { throw it }
    }
}

/** EGL 绑定属于线程。借用调用线程绘制，结束后恢复宿主原来的读写目标。 */
internal class GlContext(lifetime: GlLifetime) {
    val display = Egl.eglGetDisplay(Egl.EGL_DEFAULT_DISPLAY).also { display ->
        check(display != Egl.EGL_NO_DISPLAY && Egl.eglInitialize(display, IntArray(1), 0, IntArray(1), 0))
        lifetime.onClose { Egl.eglTerminate(display) }
    }
    val config = checkNotNull((if (Build.VERSION.SDK_INT >= 29) chooseConfig(window = true) else null) ?: chooseConfig(window = false))
    private val context = Egl.eglCreateContext(
        display,
        config,
        Egl.EGL_NO_CONTEXT,
        intArrayOf(Egl.EGL_CONTEXT_CLIENT_VERSION, 3, Egl.EGL_NONE),
        0,
    ).also { context ->
        check(context != Egl.EGL_NO_CONTEXT) { "EGL ES 3: ${Egl.eglGetError()}" }
        lifetime.onClose { Egl.eglDestroyContext(display, context) }
    }
    private val surface = Egl.eglCreatePbufferSurface(
        display,
        config,
        intArrayOf(Egl.EGL_WIDTH, 1, Egl.EGL_HEIGHT, 1, Egl.EGL_NONE),
        0,
    ).also { surface ->
        check(surface != Egl.EGL_NO_SURFACE) { "EGL pbuffer: ${Egl.eglGetError()}" }
        lifetime.onClose { Egl.eglDestroySurface(display, surface) }
    }

    private fun chooseConfig(window: Boolean): EGLConfig? {
        val attrs = if (window) {
            intArrayOf(
                Egl.EGL_RENDERABLE_TYPE,
                EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                Egl.EGL_SURFACE_TYPE,
                Egl.EGL_PBUFFER_BIT or Egl.EGL_WINDOW_BIT,
                Egl.EGL_RED_SIZE,
                8,
                Egl.EGL_GREEN_SIZE,
                8,
                Egl.EGL_BLUE_SIZE,
                8,
                Egl.EGL_ALPHA_SIZE,
                8,
                Egl.EGL_NONE,
            )
        } else {
            intArrayOf(
                Egl.EGL_RENDERABLE_TYPE,
                EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                Egl.EGL_SURFACE_TYPE,
                Egl.EGL_PBUFFER_BIT,
                Egl.EGL_NONE,
            )
        }
        val out = arrayOfNulls<EGLConfig>(1)
        check(Egl.eglChooseConfig(display, attrs, 0, out, 0, 1, IntArray(1), 0))
        return out[0]
    }

    fun <T> current(target: EGLSurface? = null, block: () -> T): T {
        val prev = Egl.eglGetCurrentContext()
        val prevDisplay = Egl.eglGetCurrentDisplay()
        val prevDraw = Egl.eglGetCurrentSurface(Egl.EGL_DRAW)
        val prevRead = Egl.eglGetCurrentSurface(Egl.EGL_READ)
        val next = target ?: surface
        check(Egl.eglMakeCurrent(display, next, next, context)) { "eglMakeCurrent: ${Egl.eglGetError()}" }
        return try {
            block()
        } finally {
            if (prev == Egl.EGL_NO_CONTEXT) {
                Egl.eglMakeCurrent(display, Egl.EGL_NO_SURFACE, Egl.EGL_NO_SURFACE, Egl.EGL_NO_CONTEXT)
            } else {
                Egl.eglMakeCurrent(prevDisplay, prevDraw, prevRead, prev)
            }
        }
    }
}
