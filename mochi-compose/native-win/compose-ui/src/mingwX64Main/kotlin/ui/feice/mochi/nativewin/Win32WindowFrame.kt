// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.nativewin

import androidx.compose.ui.unit.DpSize
import kotlin.math.roundToInt
import kotlin.native.internal.NativePtr
import kotlinx.cinterop.CPointed
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.MemScope
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readValue
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import platform.windows.DefWindowProcW
import platform.windows.GetCursorPos
import platform.windows.GetMonitorInfoW
import platform.windows.GetWindowRect
import platform.windows.HMONITOR
import platform.windows.HTBOTTOM
import platform.windows.HTBOTTOMLEFT
import platform.windows.HTBOTTOMRIGHT
import platform.windows.HTCAPTION
import platform.windows.HTCLIENT
import platform.windows.HTLEFT
import platform.windows.HTNOWHERE
import platform.windows.HTRIGHT
import platform.windows.HTTOP
import platform.windows.HTTOPLEFT
import platform.windows.HTTOPRIGHT
import platform.windows.HWND
import platform.windows.IsIconic
import platform.windows.IsZoomed
import platform.windows.LPARAM
import platform.windows.LRESULT
import platform.windows.MINMAXINFO
import platform.windows.MONITORINFO
import platform.windows.MONITOR_DEFAULTTONEAREST
import platform.windows.MonitorFromPoint
import platform.windows.MonitorFromRect
import platform.windows.MonitorFromWindow
import platform.windows.NCCALCSIZE_PARAMS
import platform.windows.POINT
import platform.windows.RECT
import platform.windows.SWP_FRAMECHANGED
import platform.windows.SWP_NOACTIVATE
import platform.windows.SWP_NOMOVE
import platform.windows.SWP_NOSIZE
import platform.windows.SWP_NOZORDER
import platform.windows.ScreenToClient
import platform.windows.SetWindowPos
import platform.windows.UINT
import platform.windows.WINDOWPOS
import platform.windows.WM_DISPLAYCHANGE
import platform.windows.WM_GETMINMAXINFO
import platform.windows.WM_MOVING
import platform.windows.WM_NCACTIVATE
import platform.windows.WM_NCCALCSIZE
import platform.windows.WM_NCHITTEST
import platform.windows.WM_SETTINGCHANGE
import platform.windows.WM_WINDOWPOSCHANGING
import platform.windows.WPARAM

/** 一体式标题栏里某一点的用途。 */
enum class Win32HitArea {
    /** 普通内容。 */
    Content,

    /** 标题栏按钮：优先于边缘缩放，保证贴边按钮点得到。 */
    Interactive,

    /** 可拖动窗口、双击最大化的空白处。 */
    Caption,
}

private fun <T : CPointed> LPARAM.asPointer(): CPointer<T>? = if (this == 0L) null else interpretCPointer(NativePtr.NULL + this)

/**
 * 去掉系统标题栏但保留 `WS_OVERLAPPEDWINDOW`，贴边分屏、`Win+方向键`、最大化最小化动画与阴影仍由系统提供。
 * 行为与 JVM 桌面端的 `WindowsNativeFrame` 一致。
 */
internal class Win32WindowFrame(
    private val hitTester: () -> ((x: Float, y: Float) -> Win32HitArea)?,
    private val minimumSize: () -> DpSize,
) {
    fun install(hwnd: HWND) {
        Win32Dpi.keepNativeShadowAndCorners(hwnd)
        val keep = SWP_NOMOVE or SWP_NOSIZE or SWP_NOZORDER or SWP_NOACTIVATE
        SetWindowPos(hwnd, null, 0, 0, 0, 0, (SWP_FRAMECHANGED or keep).toUInt())
    }

    /** 返回 null 表示交给窗口继续处理。 */
    fun handleMessage(hwnd: HWND, msg: UINT, wParam: WPARAM, lParam: LPARAM): LRESULT? {
        when (msg.toInt()) {
            WM_NCCALCSIZE -> {
                if (wParam == 0uL) return null
                val params = lParam.asPointer<NCCALCSIZE_PARAMS>() ?: return null
                if (IsZoomed(hwnd) != 0) {
                    // 最大化时系统给的矩形比屏幕大一圈，收到工作区内，不盖住任务栏。
                    memScoped {
                        workArea(MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST.toUInt()))?.let { work ->
                            val rect = params.pointed.rgrc[0]
                            rect.left = work.left
                            rect.top = work.top
                            rect.right = work.right
                            rect.bottom = work.bottom
                        }
                    }
                }
                return 0L
            }

            // lParam 传 -1：失焦时不重画已经去掉的系统标题栏。
            WM_NCACTIVATE -> return DefWindowProcW(hwnd, msg, wParam, -1L)

            WM_NCHITTEST -> return hitTest(hwnd, lowWord(lParam), highWord(lParam)).toLong()

            WM_GETMINMAXINFO -> {
                val info = lParam.asPointer<MINMAXINFO>() ?: return null
                val scale = dpiToDensity(Win32Dpi.dpiForWindow(hwnd))
                val size = minimumSize()
                memScoped {
                    val work = workArea(MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST.toUInt()))
                    // 高缩放配低分辨率时，最小尺寸不超过工作区。
                    val maxW = work?.let { it.right - it.left } ?: Int.MAX_VALUE
                    val maxH = work?.let { it.bottom - it.top } ?: Int.MAX_VALUE
                    info.pointed.ptMinTrackSize.x = (size.width.value * scale).roundToInt().coerceAtMost(maxW)
                    info.pointed.ptMinTrackSize.y = (size.height.value * scale).roundToInt().coerceAtMost(maxH)
                }
                return 0L
            }

            // 拖动时顶边不越出光标所在显示器的工作区，否则标题栏会拖丢。
            WM_MOVING -> {
                val rect = lParam.asPointer<RECT>()?.pointed ?: return null
                if (!isFloating(hwnd)) return null
                memScoped {
                    val cursor = alloc<POINT>()
                    if (GetCursorPos(cursor.ptr) == 0) return null
                    val work = workArea(MonitorFromPoint(cursor.readValue(), MONITOR_DEFAULTTONEAREST.toUInt())) ?: return null
                    if (rect.top >= work.top) return null
                    val shift = work.top - rect.top
                    rect.top += shift
                    rect.bottom += shift
                }
                return 1L
            }

            WM_WINDOWPOSCHANGING -> {
                val pos = lParam.asPointer<WINDOWPOS>()?.pointed ?: return null
                if ((pos.flags and SWP_NOMOVE.toUInt()) != 0u || !isFloating(hwnd)) return null
                memScoped {
                    val target = alloc<RECT>().apply {
                        left = pos.x
                        top = pos.y
                        right = pos.x + pos.cx.coerceAtLeast(1)
                        bottom = pos.y + pos.cy.coerceAtLeast(1)
                    }
                    val work = workArea(MonitorFromRect(target.ptr, MONITOR_DEFAULTTONEAREST.toUInt()))
                    if (work != null && pos.y < work.top) pos.y = work.top
                }
                return null
            }

            WM_DISPLAYCHANGE, WM_SETTINGCHANGE -> {
                if (IsZoomed(hwnd) != 0 && IsIconic(hwnd) == 0) alignToWorkArea(hwnd)
                return null
            }
        }
        return null
    }

    private fun isFloating(hwnd: HWND) = IsZoomed(hwnd) == 0 && IsIconic(hwnd) == 0

    private fun alignToWorkArea(hwnd: HWND) = memScoped {
        val work = workArea(MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST.toUInt())) ?: return@memScoped
        SetWindowPos(
            hwnd,
            null,
            work.left,
            work.top,
            work.right - work.left,
            work.bottom - work.top,
            (SWP_NOZORDER or SWP_NOACTIVATE or SWP_FRAMECHANGED).toUInt(),
        )
    }

    private fun MemScope.workArea(monitor: HMONITOR?): RECT? {
        if (monitor == null) return null
        val info = alloc<MONITORINFO>().apply { cbSize = sizeOf<MONITORINFO>().toUInt() }
        return if (GetMonitorInfoW(monitor, info.ptr.reinterpret()) != 0) info.rcWork else null
    }

    private fun hitTest(hwnd: HWND, screenX: Int, screenY: Int): Int = memScoped {
        val wr = alloc<RECT>()
        if (GetWindowRect(hwnd, wr.ptr) == 0) return HTNOWHERE
        if (screenX < wr.left || screenX >= wr.right || screenY < wr.top || screenY >= wr.bottom) return HTNOWHERE
        val point = alloc<POINT>().apply {
            x = screenX
            y = screenY
        }
        ScreenToClient(hwnd, point.ptr)
        val area = hitTester()?.invoke(point.x.toFloat(), point.y.toFloat()) ?: Win32HitArea.Content
        if (area == Win32HitArea.Interactive) return HTCLIENT

        if (IsZoomed(hwnd) == 0) {
            val scale = dpiToDensity(Win32Dpi.dpiForWindow(hwnd))
            val border = (EdgeDp * scale).roundToInt()
            val corner = (CornerDp * scale).roundToInt()
            val left = screenX < wr.left + border
            val right = screenX >= wr.right - border
            val top = screenY < wr.top + border
            val bottom = screenY >= wr.bottom - border
            if (left || right || top || bottom) {
                val nearLeft = screenX < wr.left + corner
                val nearRight = screenX >= wr.right - corner
                val nearTop = screenY < wr.top + corner
                val nearBottom = screenY >= wr.bottom - corner
                return when {
                    nearTop && nearLeft -> HTTOPLEFT
                    nearTop && nearRight -> HTTOPRIGHT
                    nearBottom && nearLeft -> HTBOTTOMLEFT
                    nearBottom && nearRight -> HTBOTTOMRIGHT
                    left -> HTLEFT
                    right -> HTRIGHT
                    top -> HTTOP
                    else -> HTBOTTOM
                }
            }
        }
        if (area == Win32HitArea.Caption) HTCAPTION else HTCLIENT
    }

    private fun lowWord(value: Long): Int = value.toShort().toInt()

    private fun highWord(value: Long): Int = (value shr 16).toShort().toInt()

    private companion object {
        const val EdgeDp = 6f
        const val CornerDp = 12f
    }
}
