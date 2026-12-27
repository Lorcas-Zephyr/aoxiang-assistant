// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.nativewin

import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.value
import platform.windows.GetDC
import platform.windows.GetDeviceCaps
import platform.windows.GetModuleHandleW
import platform.windows.GetProcAddress
import platform.windows.HWND
import platform.windows.LOGPIXELSX
import platform.windows.LoadLibraryW
import platform.windows.RECT
import platform.windows.ReleaseDC

/** Win32 DPI 基准：100% 缩放对应 96 DPI。 */
internal const val USER_DEFAULT_SCREEN_DPI = 96

internal const val WM_DPICHANGED_MSG: UInt = 0x02E0u
internal const val WM_MOUSEHWHEEL_MSG: UInt = 0x020Eu
internal const val WM_MOUSELEAVE_MSG: UInt = 0x02A3u
internal const val DWMWA_EXTENDED_FRAME_BOUNDS = 9u
private const val DWMWA_WINDOW_CORNER_PREFERENCE = 33u
private const val DWMWCP_ROUND = 2

private typealias SetDpiCtxFn = CPointer<CFunction<(COpaquePointer?) -> Int>>
private typealias GetDpiForWindowFn = CPointer<CFunction<(HWND?) -> UInt>>
private typealias AdjustForDpiFn = CPointer<CFunction<(CPointer<RECT>?, UInt, Int, UInt, UInt) -> Int>>
private typealias DwmGetAttrFn = CPointer<CFunction<(HWND?, UInt, COpaquePointer?, UInt) -> Int>>

private typealias DwmExtendFn = CPointer<CFunction<(HWND?, COpaquePointer?) -> Int>>

/**
 * 运行时按需解析的 DPI / DWM 接口。
 *
 * K/N 自带的 mingw 头文件按较旧的 `_WIN32_WINNT` 生成，Per-Monitor V2 相关函数（Win10 1703+）
 * 与 `DwmGetWindowAttribute` 并不总在 `platform.windows` 里，这里用 `GetProcAddress` 动态取，
 * 旧系统上缺失时自动退回系统 DPI。
 */
internal object Win32Dpi {
    private val user32 = GetModuleHandleW("user32.dll")

    private val setProcessDpiAwarenessContext: SetDpiCtxFn? =
        user32?.let { GetProcAddress(it, "SetProcessDpiAwarenessContext") }?.reinterpret()
    private val getDpiForWindow: GetDpiForWindowFn? =
        user32?.let { GetProcAddress(it, "GetDpiForWindow") }?.reinterpret()
    private val adjustWindowRectExForDpi: AdjustForDpiFn? =
        user32?.let { GetProcAddress(it, "AdjustWindowRectExForDpi") }?.reinterpret()
    private val dwmGetWindowAttribute: DwmGetAttrFn? by lazy {
        LoadLibraryW("dwmapi.dll")?.let { GetProcAddress(it, "DwmGetWindowAttribute") }?.reinterpret()
    }

    private val dwmSetWindowAttribute: DwmGetAttrFn? by lazy {
        LoadLibraryW("dwmapi.dll")?.let { GetProcAddress(it, "DwmSetWindowAttribute") }?.reinterpret()
    }
    private val dwmExtendFrame: DwmExtendFn? by lazy {
        LoadLibraryW("dwmapi.dll")?.let { GetProcAddress(it, "DwmExtendFrameIntoClientArea") }?.reinterpret()
    }

    /** 当前进程实际生效的 DPI 感知模式，写进验证报告。 */
    var awarenessMode: String = "unaware"
        private set

    /**
     * 声明 Per-Monitor V2 DPI 感知（`DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2 == -4`）。
     * V2 下非客户区（标题栏、边框）也随显示器 DPI 自动缩放，且收到 `WM_DPICHANGED`。
     */
    fun enablePerMonitorV2() {
        val fn = setProcessDpiAwarenessContext
        if (fn != null) {
            if (fn((-4L).toCPointer()) != 0) {
                awarenessMode = "per-monitor-v2"
                return
            }
            // 已被清单或更早的调用设置过：仍然尝试 V1（-3）作为回退。
            if (fn((-3L).toCPointer()) != 0) {
                awarenessMode = "per-monitor-v1"
                return
            }
        }
        awarenessMode = "system"
    }

    fun dpiForWindow(hwnd: HWND?): Int {
        val fn = getDpiForWindow
        if (fn != null && hwnd != null) {
            val dpi = fn(hwnd).toInt()
            if (dpi > 0) return dpi
        }
        val dc = GetDC(null) ?: return USER_DEFAULT_SCREEN_DPI
        return try {
            GetDeviceCaps(dc, LOGPIXELSX).takeIf { it > 0 } ?: USER_DEFAULT_SCREEN_DPI
        } finally {
            ReleaseDC(null, dc)
        }
    }

    /** 按目标 DPI 把客户区尺寸换算成窗口外框尺寸。 */
    fun adjustWindowRect(rect: CPointer<RECT>, style: UInt, exStyle: UInt, dpi: Int): Boolean {
        val fn = adjustWindowRectExForDpi
        if (fn != null) return fn(rect, style, 0, exStyle, dpi.toUInt()) != 0
        return platform.windows.AdjustWindowRectEx(rect, style, 0, exStyle) != 0
    }

    /** 没有系统标题栏时保留窗口阴影与 Win11 圆角。 */
    fun keepNativeShadowAndCorners(hwnd: HWND) {
        memScoped {
            val round = alloc<IntVar>().apply { value = DWMWCP_ROUND }
            dwmSetWindowAttribute?.invoke(hwnd, DWMWA_WINDOW_CORNER_PREFERENCE, round.ptr, sizeOf<IntVar>().toUInt())
            val margins = allocArray<IntVar>(4)
            margins[3] = 1
            dwmExtendFrame?.invoke(hwnd, margins)
        }
    }

    /**
     * 读取 DWM 绘制的可见外框（不含 Win10/11 不可见的 7px 拖拽边框）。
     * 截图按这个矩形裁切，避免把隐形边框截成黑边。
     */
    fun extendedFrameBounds(hwnd: HWND, out: CPointer<RECT>): Boolean {
        val fn = dwmGetWindowAttribute ?: return false
        return fn(hwnd, DWMWA_EXTENDED_FRAME_BOUNDS, out, sizeOf<RECT>().toUInt()) == 0
    }
}

internal fun dpiToDensity(dpi: Int): Float = dpi.toFloat() / USER_DEFAULT_SCREEN_DPI
