// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.nativewin

import kotlin.native.internal.NativePtr
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import org.jetbrains.skia.BackendRenderTarget
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.DirectContext
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.PixelGeometry
import org.jetbrains.skia.Surface
import org.jetbrains.skia.SurfaceColorFormat
import org.jetbrains.skia.SurfaceOrigin
import org.jetbrains.skia.SurfaceProps
import platform.opengl32.GL_COLOR_BUFFER_BIT
import platform.opengl32.GL_RENDERER
import platform.opengl32.GL_VERSION
import platform.opengl32.glClear
import platform.opengl32.glFinish
import platform.opengl32.glGetString
import platform.windows.AC_SRC_ALPHA
import platform.windows.AC_SRC_OVER
import platform.windows.BITMAPINFO
import platform.windows.BITMAPINFOHEADER
import platform.windows.BI_RGB
import platform.windows.BLENDFUNCTION
import platform.windows.BitBlt
import platform.windows.ChoosePixelFormat
import platform.windows.CreateCompatibleDC
import platform.windows.CreateDIBSection
import platform.windows.CreateWindowExW
import platform.windows.DIB_RGB_COLORS
import platform.windows.DeleteDC
import platform.windows.DeleteObject
import platform.windows.DestroyWindow
import platform.windows.GetDC
import platform.windows.HBITMAP
import platform.windows.HDC
import platform.windows.HGDIOBJ
import platform.windows.HGLRC
import platform.windows.HWND
import platform.windows.PFD_DOUBLEBUFFER
import platform.windows.PFD_DRAW_TO_WINDOW
import platform.windows.PFD_MAIN_PLANE
import platform.windows.PFD_SUPPORT_OPENGL
import platform.windows.PFD_TYPE_RGBA
import platform.windows.PIXELFORMATDESCRIPTOR
import platform.windows.POINT
import platform.windows.ReleaseDC
import platform.windows.SIZE
import platform.windows.SRCCOPY
import platform.windows.SelectObject
import platform.windows.SetPixelFormat
import platform.windows.SwapBuffers
import platform.windows.ULW_ALPHA
import platform.windows.UpdateLayeredWindow
import platform.windows.WS_POPUP

/** 原生宿主可用的渲染后端；GPU 优先，失败时自动退回 CPU 光栅。 */
enum class Win32RendererKind { OpenGL, Software }

/** 一帧的像素快照（BGRA 预乘，自上而下）。 */
class Win32PixelSnapshot(val width: Int, val height: Int, val bgra: ByteArray)

internal interface Win32RenderBackend {
    val kind: Win32RendererKind
    val description: String

    /** 绘制并呈现一帧；返回 false 表示后端失效，需要回退。 */
    fun renderFrame(width: Int, height: Int, draw: (Canvas) -> Unit): Boolean

    /** 只把已有内容重新呈现到窗口（WM_PAINT 用）。 */
    fun present(hdc: HDC?)

    fun snapshot(): Win32PixelSnapshot?

    /** 最近一帧提交给 GPU 与等待上屏的耗时，供性能自检读取。 */
    val lastSubmitNanos: Long get() = 0L
    val lastPresentNanos: Long get() = 0L

    /** 空闲时归还暂存的显存。 */
    fun trimMemory() = Unit

    /** 推显卡驱动交还它扣住的已删除纹理，间隔约一秒反复调用才有效。 */
    fun drainDriver() = Unit

    /** 与窗口同一显卡上下文的离屏画布；软件后端没有。 */
    fun makeOffscreenSurface(width: Int, height: Int): Surface? = null

    fun dispose()
}

private const val CLEAR_COLOR = 0xFFFFFFFF.toInt()

/**
 * CPU 光栅后端：Skia 直接画进 Win32 DIB section（零拷贝），再 `BitBlt` 到窗口。
 * 作为 OpenGL 驱动缺失（远程桌面、虚拟机 GDI Generic）时的兜底。
 */
internal class SoftwareDibBackend(
    private val hwnd: HWND,
    /** 逐像素透明的分层窗口：底色清成全透明，用 `UpdateLayeredWindow` 按预乘 alpha 交给 DWM 合成。 */
    private val transparent: Boolean = false,
) : Win32RenderBackend {
    override val kind = Win32RendererKind.Software
    override val description = if (transparent) "Skia CPU raster → layered window" else "Skia CPU raster → GDI DIB section"

    private var memDc: HDC? = null
    private var dibBitmap: HBITMAP? = null
    private var oldBitmap: HGDIOBJ? = null
    private var bitsPtr: NativePtr = NativePtr.NULL
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var surface: Surface? = null

    private fun ensureSurface(width: Int, height: Int): Surface? {
        if (surface != null && width == surfaceWidth && height == surfaceHeight) return surface
        release()
        val windowDc = GetDC(hwnd) ?: return null
        try {
            val createdDc = CreateCompatibleDC(windowDc) ?: return null
            memScoped {
                val bmi = alloc<BITMAPINFO>()
                bmi.bmiHeader.biSize = sizeOf<BITMAPINFOHEADER>().toUInt()
                bmi.bmiHeader.biWidth = width
                bmi.bmiHeader.biHeight = -height // 自上而下，行序与 Skia 一致
                bmi.bmiHeader.biPlanes = 1u
                bmi.bmiHeader.biBitCount = 32u
                bmi.bmiHeader.biCompression = BI_RGB.toUInt()
                val bitsOut = alloc<COpaquePointerVar>()
                val hBmp = CreateDIBSection(createdDc, bmi.ptr, DIB_RGB_COLORS.toUInt(), bitsOut.ptr, null, 0u)
                val bits = bitsOut.value
                if (hBmp == null || bits == null) {
                    DeleteDC(createdDc)
                    return null
                }
                oldBitmap = SelectObject(createdDc, hBmp)
                memDc = createdDc
                dibBitmap = hBmp
                bitsPtr = bits.rawValue
                surfaceWidth = width
                surfaceHeight = height
                surface = Surface.makeRasterDirect(
                    imageInfo = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL),
                    pixelsPtr = bits.rawValue,
                    rowBytes = width * 4,
                    // 透明底上子像素抗锯齿会出彩边，改用灰度抗锯齿。
                    surfaceProps = SurfaceProps(pixelGeometry = if (transparent) PixelGeometry.UNKNOWN else PixelGeometry.RGB_H),
                )
                return surface
            }
        } finally {
            ReleaseDC(hwnd, windowDc)
        }
    }

    override fun renderFrame(width: Int, height: Int, draw: (Canvas) -> Unit): Boolean {
        val target = ensureSurface(width, height) ?: return true
        target.canvas.clear(if (transparent) 0 else CLEAR_COLOR)
        draw(target.canvas)
        target.flushAndSubmit()
        present(null)
        return true
    }

    private fun presentLayered(src: HDC) {
        val screenDc = GetDC(null) ?: return
        try {
            memScoped {
                val size = alloc<SIZE>().apply {
                    cx = surfaceWidth
                    cy = surfaceHeight
                }
                val origin = alloc<POINT>().apply {
                    x = 0
                    y = 0
                }
                val blend = alloc<BLENDFUNCTION>().apply {
                    BlendOp = AC_SRC_OVER.toUByte()
                    BlendFlags = 0u
                    SourceConstantAlpha = 255u
                    AlphaFormat = AC_SRC_ALPHA.toUByte()
                }
                UpdateLayeredWindow(hwnd, screenDc, null, size.ptr, src, origin.ptr, 0u, blend.ptr, ULW_ALPHA.toUInt())
            }
        } finally {
            ReleaseDC(null, screenDc)
        }
    }

    override fun present(hdc: HDC?) {
        val src = memDc ?: return
        if (transparent) {
            presentLayered(src)
            return
        }
        if (hdc != null) {
            BitBlt(hdc, 0, 0, surfaceWidth, surfaceHeight, src, 0, 0, SRCCOPY.toUInt())
            return
        }
        val dc = GetDC(hwnd) ?: return
        try {
            BitBlt(dc, 0, 0, surfaceWidth, surfaceHeight, src, 0, 0, SRCCOPY.toUInt())
        } finally {
            ReleaseDC(hwnd, dc)
        }
    }

    override fun snapshot(): Win32PixelSnapshot? {
        val w = surfaceWidth
        val h = surfaceHeight
        if (w <= 0 || h <= 0 || bitsPtr == NativePtr.NULL) return null
        val bytes = ByteArray(w * h * 4)
        bytes.usePinned { pinned ->
            platform.posix.memcpy(pinned.addressOf(0), interpretCPointer<ByteVar>(bitsPtr), bytes.size.toULong())
        }
        return Win32PixelSnapshot(w, h, bytes)
    }

    private fun release() {
        surface?.close()
        surface = null
        memDc?.let { dc ->
            oldBitmap?.let { SelectObject(dc, it) }
            dibBitmap?.let { DeleteObject(it) }
            DeleteDC(dc)
        }
        memDc = null
        dibBitmap = null
        oldBitmap = null
        bitsPtr = NativePtr.NULL
        surfaceWidth = 0
        surfaceHeight = 0
    }

    override fun dispose() = release()
}

/** 透明窗口用的分层 CPU 后端。 */
@Suppress("FunctionName")
internal fun LayeredDibBackend(hwnd: HWND): Win32RenderBackend = SoftwareDibBackend(hwnd, transparent = true)

private const val GR_GL_RGBA8 = 0x8058

private typealias SwapIntervalFn = CPointer<CFunction<(Int) -> Int>>

/**
 * GPU 后端：WGL 创建桌面 OpenGL 上下文，Skia Ganesh GL 直接画进默认帧缓冲，`SwapBuffers` 呈现。
 *
 * 取舍：D3D12 需要在 Kotlin 侧手写 DXGI/D3D12 COM vtable 与交换链同步，ANGLE 需要额外分发
 * libEGL/libGLESv2；WGL + opengl32 是系统自带、K/N 平台库直接可用的最短路径，
 * Skia 的 GL 后端也已编进自建 DLL。D3D12 留作后续优化。
 */
internal class WglOpenGlBackend private constructor(
    private val hwnd: HWND,
    private val hdc: HDC,
    private val glrc: HGLRC,
    private val context: DirectContext,
    override val description: String,
) : Win32RenderBackend {
    override val kind = Win32RendererKind.OpenGL

    override var lastSubmitNanos = 0L
        private set
    override var lastPresentNanos = 0L
        private set

    private var renderTarget: BackendRenderTarget? = null
    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0

    private fun ensureSurface(width: Int, height: Int): Surface? {
        if (surface != null && width == surfaceWidth && height == surfaceHeight) return surface
        releaseSurface()
        val rt = BackendRenderTarget.makeGL(width, height, 0, 8, 0, GR_GL_RGBA8)
        val created = Surface.makeFromBackendRenderTarget(
            context,
            rt,
            SurfaceOrigin.BOTTOM_LEFT,
            SurfaceColorFormat.RGBA_8888,
            ColorSpace.sRGB,
            SurfaceProps(pixelGeometry = PixelGeometry.RGB_H),
        ) ?: run {
            rt.close()
            return null
        }
        renderTarget = rt
        surface = created
        surfaceWidth = width
        surfaceHeight = height
        return created
    }

    override fun renderFrame(width: Int, height: Int, draw: (Canvas) -> Unit): Boolean {
        if (wglMakeCurrent(hdc, glrc) == 0) return false
        val target = ensureSurface(width, height) ?: return false
        target.canvas.clear(CLEAR_COLOR)
        draw(target.canvas)
        val drawn = Win32MonotonicClock.nanoTime()
        context.flushAndSubmit(target)
        val submitted = Win32MonotonicClock.nanoTime()
        SwapBuffers(hdc)
        lastSubmitNanos = submitted - drawn
        lastPresentNanos = Win32MonotonicClock.nanoTime() - submitted
        return true
    }

    // 计入缓存预算：每帧换下来的纹理留给下一帧复用，不再反复向驱动申请与删除。
    override fun makeOffscreenSurface(width: Int, height: Int): Surface? = Surface.makeRenderTarget(
        context,
        true,
        ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB),
    )

    override fun trimMemory() {
        if (wglMakeCurrent(hdc, glrc) == 0) return
        // 先处理清理线程归还的纹理，再调低上限清掉没有被引用的，最后调回来供下次动画复用。
        if (traceMemory) println("[memory] before ${glInventory()}")
        context.resetGLAll()
        context.flush()
        context.submit(false)
        context.resourceCacheLimit = IdleCacheBytes
        context.resourceCacheLimit = ActiveCacheBytes
        // 驱动要等命令真正执行完才释放已删除的纹理，停下来后没有后续帧推动它。
        glFinish()
        if (traceMemory) {
            println("[memory] after ${glInventory()}")
            context.resetGLAll()
        }
    }

    private var drain: DrainContext? = null
    private var drainFailed = false

    override fun drainDriver() {
        if (drainFailed) return
        val helper = drain ?: DrainContext.tryCreate().also { drain = it }
        if (helper == null) drainFailed = true else helper.swap()
        wglMakeCurrent(hdc, glrc)
    }

    override fun present(hdc: HDC?) {
        // 双缓冲 GL 没有可重放的前缓冲；由调用方重新 renderFrame。
    }

    override fun snapshot(): Win32PixelSnapshot? {
        val target = surface ?: return null
        val w = surfaceWidth
        val h = surfaceHeight
        val bitmap = Bitmap()
        return try {
            if (!bitmap.allocPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL))) return null
            if (!target.readPixels(bitmap, 0, 0)) return null
            val bytes = bitmap.readPixels(bitmap.imageInfo, w * 4, 0, 0) ?: return null
            Win32PixelSnapshot(w, h, bytes)
        } finally {
            bitmap.close()
        }
    }

    private fun releaseSurface() {
        surface?.close()
        surface = null
        renderTarget?.close()
        renderTarget = null
        surfaceWidth = 0
        surfaceHeight = 0
    }

    override fun dispose() {
        wglMakeCurrent(hdc, glrc)
        releaseSurface()
        runCatching { context.abandon() }
        runCatching { context.close() }
        wglMakeCurrent(null, null)
        drain?.dispose()
        drain = null
        wglDeleteContext(glrc)
        ReleaseDC(hwnd, hdc)
    }

    /**
     * 从不显示的 16×16 窗口与它自己的上下文。
     *
     * 驱动把已删除的纹理留作复用，只有一个上下文时要半分钟以上才陆续交还，占用看起来只涨不降；
     * 另一个上下文出一帧会触发它清点，几秒内就能放完（Intel 显卡实测，其他驱动上只是多交换一次缓冲）。
     */
    private class DrainContext(private val hwnd: HWND, private val hdc: HDC, private val glrc: HGLRC) {
        fun swap() {
            if (wglMakeCurrent(hdc, glrc) == 0) return
            glClear(GL_COLOR_BUFFER_BIT.toUInt())
            SwapBuffers(hdc)
        }

        fun dispose() {
            wglDeleteContext(glrc)
            ReleaseDC(hwnd, hdc)
            DestroyWindow(hwnd)
        }

        companion object {
            fun tryCreate(): DrainContext? {
                val hwnd = CreateWindowExW(0u, "STATIC", null, WS_POPUP.toUInt(), 0, 0, 16, 16, null, null, null, null) ?: return null
                val hdc = GetDC(hwnd)
                val glrc = if (hdc != null && setGlPixelFormat(hdc)) wglCreateContext(hdc) else null
                if (hdc == null || glrc == null || wglMakeCurrent(hdc, glrc) == 0) {
                    glrc?.let { wglDeleteContext(it) }
                    ReleaseDC(hwnd, hdc)
                    DestroyWindow(hwnd)
                    return null
                }
                setSwapInterval(0)
                return DrainContext(hwnd, hdc, glrc)
            }
        }
    }

    companion object {
        /** `MOCHI_NATIVE_TRACE=memory`：每次归还显存前后打印还活着的纹理。 */
        private val traceMemory = platform.posix.getenv("MOCHI_NATIVE_TRACE")?.toKString() == "memory"
        private const val ActiveCacheBytes = 96L * 1024 * 1024
        private const val IdleCacheBytes = 8L * 1024 * 1024

        /** 尝试在窗口上建立 WGL 上下文与 Skia GL DirectContext；任一步失败返回 null。 */
        fun tryCreate(hwnd: HWND): WglOpenGlBackend? {
            val hdc = GetDC(hwnd) ?: return null
            var glrc: HGLRC? = null
            try {
                if (!setGlPixelFormat(hdc)) {
                    ReleaseDC(hwnd, hdc)
                    return null
                }
                glrc = wglCreateContext(hdc)
                if (glrc == null || wglMakeCurrent(hdc, glrc) == 0) {
                    glrc?.let { wglDeleteContext(it) }
                    ReleaseDC(hwnd, hdc)
                    return null
                }
                val renderer = glGetString(GL_RENDERER.toUInt())?.reinterpret<ByteVar>()?.toKString() ?: "unknown"
                val version = glGetString(GL_VERSION.toUInt())?.reinterpret<ByteVar>()?.toKString() ?: "unknown"
                // GDI Generic 是 GL 1.1 软件实现，Skia 不支持，直接放弃走 CPU 光栅。
                if (renderer.contains("GDI Generic", ignoreCase = true)) {
                    wglMakeCurrent(null, null)
                    wglDeleteContext(glrc)
                    ReleaseDC(hwnd, hdc)
                    return null
                }
                // 开垂直同步：SwapBuffers 阻塞到下一个 vblank，动画由显示器刷新率节流。
                setSwapInterval(1)
                val context = runCatching { DirectContext.makeGL() }.getOrNull()
                if (context == null) {
                    wglMakeCurrent(null, null)
                    wglDeleteContext(glrc)
                    ReleaseDC(hwnd, hdc)
                    return null
                }
                context.resourceCacheLimit = ActiveCacheBytes
                return WglOpenGlBackend(hwnd, hdc, glrc, context, "Skia Ganesh OpenGL (WGL) · $renderer · GL $version")
            } catch (t: Throwable) {
                glrc?.let {
                    wglMakeCurrent(null, null)
                    wglDeleteContext(it)
                }
                ReleaseDC(hwnd, hdc)
                return null
            }
        }
    }
}

private fun setGlPixelFormat(hdc: HDC): Boolean = memScoped {
    val pfd = alloc<PIXELFORMATDESCRIPTOR>()
    pfd.nSize = sizeOf<PIXELFORMATDESCRIPTOR>().toUShort()
    pfd.nVersion = 1u
    pfd.dwFlags = (PFD_DRAW_TO_WINDOW or PFD_SUPPORT_OPENGL or PFD_DOUBLEBUFFER).toUInt()
    pfd.iPixelType = PFD_TYPE_RGBA.toUByte()
    pfd.cColorBits = 32u
    pfd.cAlphaBits = 8u
    pfd.cDepthBits = 0u
    pfd.cStencilBits = 8u
    pfd.iLayerType = PFD_MAIN_PLANE.toUByte()
    val format = ChoosePixelFormat(hdc, pfd.ptr)
    format != 0 && SetPixelFormat(hdc, format, pfd.ptr) != 0
}

/** 作用于当前上下文。 */
private fun setSwapInterval(interval: Int) {
    wglGetProcAddress("wglSwapIntervalEXT")?.reinterpret<CFunction<(Int) -> Int>>()?.let { swap: SwapIntervalFn -> swap(interval) }
}
