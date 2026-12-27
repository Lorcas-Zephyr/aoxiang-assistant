// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.sun.jna.Callback
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.SwingUtilities
import javax.swing.Timer

/**
 * Windows 原生无边框自绘标题栏桥接：
 * 1. 为 `ComposeWindow` 保留 `WS_OVERLAPPEDWINDOW`，恢复 DWM 打开、最小化、最大化、还原与关闭动画，
 *    支持 Aero Snap、`Win+方向键`、标题栏双击最大化与原生边缘缩放；
 * 2. 通过 `WM_NCCALCSIZE` 将整个窗口设为自绘客户区（最大化时精确对齐所在显示器物理工作区 `rcWork`）；
 * 3. 通过主窗口与子 `SunAwtCanvas` 的 `WM_NCHITTEST` 与 `WM_ERASEBKGND` 协同，映射边缘缩放热区与 `HTCAPTION`，
 *    并在原生消息线程用当前主题背景画刷同步填充缩放期间新露出的客户区边缘，消除黑边闪烁；
 * 4. 接管 `WM_DPICHANGED`、`WM_DISPLAYCHANGE` 与 `WM_SETTINGCHANGE`，在运行中修改系统缩放、跨不同 DPI 显示器拖动
 *    或修改屏幕分辨率时自动对齐新工作区与客户区子画布，立即触发 `SkiaLayer` 密度与顶栏命中区同步。
 */
@Suppress("ktlint:standard:function-naming", "ktlint:standard:property-naming")
internal object WindowsNativeFrame {
    internal const val GWL_STYLE = -16
    private const val GWLP_WNDPROC = -4

    internal const val WS_OVERLAPPED = 0x00000000L
    internal const val WS_POPUP = 0x80000000L
    internal const val WS_CAPTION = 0x00C00000L
    internal const val WS_SYSMENU = 0x00080000L
    internal const val WS_THICKFRAME = 0x00040000L
    internal const val WS_MINIMIZEBOX = 0x00020000L
    internal const val WS_MAXIMIZEBOX = 0x00010000L

    private const val WM_CREATE = 0x0001
    private const val WM_DESTROY = 0x0002
    private const val WM_SIZE = 0x0005
    internal const val WM_CLOSE = 0x0010
    internal const val WM_ERASEBKGND = 0x0014
    private const val WM_SETTINGCHANGE = 0x001A
    private const val WM_GETMINMAXINFO = 0x0024
    internal const val WM_WINDOWPOSCHANGING = 0x0046
    internal const val WM_DISPLAYCHANGE = 0x007E
    private const val ResizeSettleMillis = 120
    private const val WM_NCCALCSIZE = 0x0083
    internal const val WM_NCHITTEST = 0x0084
    private const val WM_NCACTIVATE = 0x0086
    internal const val WM_SYSCOMMAND = 0x0112
    private const val WM_PARENTNOTIFY = 0x0210
    internal const val WM_MOVING = 0x0216
    internal const val WM_DPICHANGED = 0x02E0
    private const val WM_PRINTCLIENT = 0x0318

    internal const val SC_MINIMIZE = 0xF020L
    internal const val SC_MAXIMIZE = 0xF030L
    internal const val SC_RESTORE = 0xF120L

    private const val SIZE_RESTORED = 0L
    private const val SIZE_MINIMIZED = 1L
    private const val SIZE_MAXIMIZED = 2L

    private const val SWP_NOSIZE = 0x0001
    internal const val SWP_NOMOVE = 0x0002
    private const val SWP_NOZORDER = 0x0004
    private const val SWP_NOACTIVATE = 0x0010
    private const val SWP_FRAMECHANGED = 0x0020

    internal const val HTTRANSPARENT = -1L
    private const val HTNOWHERE = 0L
    internal const val HTCLIENT = 1L
    internal const val HTCAPTION = 2L
    internal const val HTLEFT = 10L
    internal const val HTRIGHT = 11L
    internal const val HTTOP = 12L
    internal const val HTTOPLEFT = 13L
    internal const val HTTOPRIGHT = 14L
    internal const val HTBOTTOM = 15L
    internal const val HTBOTTOMLEFT = 16L
    internal const val HTBOTTOMRIGHT = 17L

    private const val MONITOR_DEFAULTTONEAREST = 2
    private const val PM_NOREMOVE = 0x0000
    private const val DWMWA_TRANSITIONS_FORCEDISABLED = 3
    private const val DWMWA_WINDOW_CORNER_PREFERENCE = 33
    private const val DWMWCP_ROUND = 2

    @Volatile
    private var edtThread: Thread? = null

    val isSupported: Boolean = Platform.isWindows() && Platform.is64Bit()

    interface WndProcCallback : Callback {
        fun callback(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long
    }

    interface EnumChildProc : Callback {
        fun callback(hwnd: Pointer, lParam: Long): Boolean
    }

    @Structure.FieldOrder("left", "top", "right", "bottom")
    open class RECT : Structure {
        @JvmField var left: Int = 0

        @JvmField var top: Int = 0

        @JvmField var right: Int = 0

        @JvmField var bottom: Int = 0

        constructor() : super()
        constructor(p: Pointer) : super(p) {
            read()
        }
    }

    @Structure.FieldOrder("x", "y")
    open class POINT : Structure() {
        @JvmField var x: Int = 0

        @JvmField var y: Int = 0
    }

    @Structure.FieldOrder("cbSize", "rcMonitor", "rcWork", "dwFlags")
    class MONITORINFO : Structure() {
        @JvmField var cbSize: Int = size()

        @JvmField var rcMonitor: RECT = RECT()

        @JvmField var rcWork: RECT = RECT()

        @JvmField var dwFlags: Int = 0
    }

    @Structure.FieldOrder("cxLeftWidth", "cxRightWidth", "cyTopHeight", "cyBottomHeight")
    class MARGINS(
        @JvmField var cxLeftWidth: Int = 0,
        @JvmField var cxRightWidth: Int = 0,
        @JvmField var cyTopHeight: Int = 0,
        @JvmField var cyBottomHeight: Int = 1,
    ) : Structure()

    @Structure.FieldOrder("hwnd", "message", "wParam", "lParam", "time", "ptX", "ptY", "lPrivate")
    class MSG : Structure() {
        @JvmField var hwnd: Pointer? = null

        @JvmField var message: Int = 0

        @JvmField var wParam: Long = 0L

        @JvmField var lParam: Long = 0L

        @JvmField var time: Int = 0

        @JvmField var ptX: Int = 0

        @JvmField var ptY: Int = 0

        @JvmField var lPrivate: Int = 0
    }

    interface User32Ex : StdCallLibrary {
        fun GetWindowLongPtrW(hwnd: Pointer, nIndex: Int): Long
        fun SetWindowLongPtrW(hwnd: Pointer, nIndex: Int, dwNewLong: Long): Long
        fun SetWindowLongPtrW(hwnd: Pointer, nIndex: Int, dwNewLong: WndProcCallback): Long
        fun CallWindowProcW(lpPrevWndFunc: Long, hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long
        fun DefWindowProcW(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long
        fun SetWindowPos(hwnd: Pointer, hwndInsertAfter: Pointer?, x: Int, y: Int, cx: Int, cy: Int, uFlags: Int): Boolean
        fun PostMessageW(hwnd: Pointer, msg: Int, wParam: Long, lParam: Long): Boolean
        fun SendMessageW(hwnd: Pointer, msg: Int, wParam: Long, lParam: Long): Long
        fun PeekMessageW(lpMsg: MSG, hWnd: Pointer?, wMsgFilterMin: Int, wMsgFilterMax: Int, wRemoveMsg: Int): Boolean
        fun InSendMessage(): Boolean
        fun IsZoomed(hwnd: Pointer): Boolean
        fun IsIconic(hwnd: Pointer): Boolean
        fun GetWindowRect(hwnd: Pointer, lpRect: RECT): Boolean
        fun GetClientRect(hwnd: Pointer, lpRect: RECT): Boolean
        fun FillRect(hDC: Pointer, lprc: RECT, hbr: Pointer): Int
        fun ScreenToClient(hwnd: Pointer, lpPoint: POINT): Boolean
        fun GetCursorPos(lpPoint: POINT): Boolean
        fun MonitorFromWindow(hwnd: Pointer, dwFlags: Int): Pointer?
        fun MonitorFromPoint(pt: Long, dwFlags: Int): Pointer?
        fun MonitorFromRect(lprc: RECT, dwFlags: Int): Pointer?
        fun GetMonitorInfoW(hMonitor: Pointer, lpmi: MONITORINFO): Boolean
        fun EnumChildWindows(hWndParent: Pointer, lpEnumFunc: EnumChildProc, lParam: Long): Boolean
        fun GetDpiForWindow(hwnd: Pointer): Int
    }

    private interface Gdi32Ex : StdCallLibrary {
        fun CreateSolidBrush(crColor: Int): Pointer?
        fun DeleteObject(hObject: Pointer): Boolean
    }

    private interface DwmapiEx : StdCallLibrary {
        fun DwmSetWindowAttribute(hwnd: Pointer, dwAttribute: Int, pvAttribute: IntByReference, cbAttribute: Int): Int
        fun DwmExtendFrameIntoClientArea(hwnd: Pointer, pMarInset: MARGINS): Int
    }

    internal val user32: User32Ex by lazy {
        Native.load("user32", User32Ex::class.java, W32APIOptions.DEFAULT_OPTIONS)
    }

    private val gdi32: Gdi32Ex by lazy {
        Native.load("gdi32", Gdi32Ex::class.java, W32APIOptions.DEFAULT_OPTIONS)
    }

    private val dwmapi: DwmapiEx by lazy {
        Native.load("dwmapi", DwmapiEx::class.java, W32APIOptions.DEFAULT_OPTIONS)
    }

    private class ChildHook(val childHwnd: Pointer, val prevWndProc: Long, val callback: WndProcCallback)

    private class FrameSession(
        val window: ComposeWindow,
        val state: WindowState,
        val hitRegions: MochiWindowHitRegions,
        var resizable: Boolean,
        val frameHwnd: Pointer,
        var prevFrameProc: Long = 0L,
        val children: ConcurrentHashMap<Long, ChildHook> = ConcurrentHashMap(),
    ) {
        private val brushLock = Any()
        val resizeQueued = AtomicBoolean(false)

        /** 只在 EDT 读写。 */
        var applyingClientSize = false
        val settleTimer = Timer(ResizeSettleMillis) { applyClientSize(this) }.apply { isRepeats = false }

        @Volatile
        private var currentColorRef: Int = -1

        @Volatile
        var bgBrush: Pointer? = null
            private set

        val frameCallback = object : WndProcCallback {
            override fun callback(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long =
                handleFrameMessage(this@FrameSession, hwnd, uMsg, wParam, lParam)
        }

        val enumChildCallback = object : EnumChildProc {
            override fun callback(hwnd: Pointer, lParam: Long): Boolean {
                hookChild(hwnd)
                return true
            }
        }

        fun updateBackgroundArgb(argb: Int) {
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            val colorRef = r or (g shl 8) or (b shl 16)
            if (colorRef == currentColorRef && bgBrush != null) return
            synchronized(brushLock) {
                if (colorRef == currentColorRef && bgBrush != null) return
                val nextBrush = runCatching { gdi32.CreateSolidBrush(colorRef) }.getOrNull() ?: return
                val oldBrush = bgBrush
                bgBrush = nextBrush
                currentColorRef = colorRef
                if (oldBrush != null) {
                    runCatching { gdi32.DeleteObject(oldBrush) }
                }
            }
        }

        fun hookChild(childHwnd: Pointer) {
            val key = Pointer.nativeValue(childHwnd)
            if (key == 0L || key == Pointer.nativeValue(frameHwnd) || children.containsKey(key)) return
            val cb = object : WndProcCallback {
                override fun callback(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long {
                    val hook = children[Pointer.nativeValue(hwnd)] ?: return user32.DefWindowProcW(hwnd, uMsg, wParam, lParam)
                    when (uMsg) {
                        WM_NCHITTEST -> {
                            val sx = signedLowWord(lParam)
                            val sy = signedHighWord(lParam)
                            val hit = hitTestFrame(this@FrameSession, sx, sy)
                            if (hit != HTCLIENT) return HTTRANSPARENT
                        }

                        WM_ERASEBKGND -> {
                            if (eraseWithThemeBrush(hwnd, wParam, bgBrush)) return 1L
                        }

                        WM_PARENTNOTIFY -> {
                            if ((wParam.toInt() and 0xFFFF) == WM_CREATE && lParam != 0L) {
                                hookChild(Pointer(lParam))
                                user32.EnumChildWindows(hwnd, enumChildCallback, 0L)
                            }
                        }

                        WM_DESTROY -> {
                            unhookChild(hwnd)
                        }
                    }
                    return user32.CallWindowProcW(hook.prevWndProc, hwnd, uMsg, wParam, lParam)
                }
            }
            val prev = user32.SetWindowLongPtrW(childHwnd, GWLP_WNDPROC, cb)
            if (prev != 0L) {
                children[key] = ChildHook(childHwnd, prev, cb)
                user32.EnumChildWindows(childHwnd, enumChildCallback, 0L)
            }
        }

        fun unhookChild(childHwnd: Pointer) {
            val key = Pointer.nativeValue(childHwnd)
            val removed = children.remove(key) ?: return
            runCatching { user32.SetWindowLongPtrW(removed.childHwnd, GWLP_WNDPROC, removed.prevWndProc) }
        }

        fun dispose() {
            settleTimer.stop()
            for (key in children.keys.toList()) {
                children.remove(key)?.let { hook ->
                    runCatching { user32.SetWindowLongPtrW(hook.childHwnd, GWLP_WNDPROC, hook.prevWndProc) }
                }
            }
            if (prevFrameProc != 0L) {
                runCatching { user32.SetWindowLongPtrW(frameHwnd, GWLP_WNDPROC, prevFrameProc) }
                prevFrameProc = 0L
            }
            synchronized(brushLock) {
                bgBrush?.let { brush -> runCatching { gdi32.DeleteObject(brush) } }
                bgBrush = null
                currentColorRef = -1
            }
        }
    }

    private val sessions = ConcurrentHashMap<Long, FrameSession>()

    fun install(
        window: ComposeWindow,
        state: WindowState,
        hitRegions: MochiWindowHitRegions,
        resizable: Boolean = true,
        backgroundArgb: Int? = null,
    ) {
        if (SwingUtilities.isEventDispatchThread()) {
            edtThread = Thread.currentThread()
        } else if (edtThread == null) {
            SwingUtilities.invokeLater { edtThread = Thread.currentThread() }
        }
        if (!isSupported || !window.isDisplayable) return
        val hwnd = Native.getWindowPointer(window) ?: return
        val key = Pointer.nativeValue(hwnd)
        if (key == 0L) return

        val existing = sessions[key]
        if (existing != null) {
            existing.resizable = resizable
            if (backgroundArgb != null) existing.updateBackgroundArgb(backgroundArgb)
            user32.EnumChildWindows(hwnd, existing.enumChildCallback, 0L)
            return
        }

        val session = FrameSession(window, state, hitRegions, resizable, hwnd)
        if (backgroundArgb != null) {
            session.updateBackgroundArgb(backgroundArgb)
        } else {
            window.background?.let { session.updateBackgroundArgb(it.rgb) }
        }
        val prev = user32.SetWindowLongPtrW(hwnd, GWLP_WNDPROC, session.frameCallback)
        if (prev == 0L) return
        session.prevFrameProc = prev
        sessions[key] = session

        val oldStyle = user32.GetWindowLongPtrW(hwnd, GWL_STYLE)
        val resizeBits = if (resizable) WS_THICKFRAME or WS_MAXIMIZEBOX else 0L
        val desiredStyle = (oldStyle and WS_POPUP.inv()) or
            WS_OVERLAPPED or WS_CAPTION or WS_SYSMENU or WS_MINIMIZEBOX or resizeBits
        if (oldStyle != desiredStyle) {
            user32.SetWindowLongPtrW(hwnd, GWL_STYLE, desiredStyle)
        }

        runCatching {
            dwmapi.DwmSetWindowAttribute(hwnd, DWMWA_TRANSITIONS_FORCEDISABLED, IntByReference(0), 4)
            dwmapi.DwmSetWindowAttribute(hwnd, DWMWA_WINDOW_CORNER_PREFERENCE, IntByReference(DWMWCP_ROUND), 4)
            dwmapi.DwmExtendFrameIntoClientArea(hwnd, MARGINS(0, 0, 0, 1))
        }

        user32.EnumChildWindows(hwnd, session.enumChildCallback, 0L)
        user32.SetWindowPos(
            hwnd,
            null,
            0,
            0,
            0,
            0,
            SWP_FRAMECHANGED or SWP_NOMOVE or SWP_NOSIZE or SWP_NOZORDER or SWP_NOACTIVATE,
        )
    }

    fun updateBackground(window: ComposeWindow, backgroundArgb: Int) {
        if (!isSupported || !window.isDisplayable) return
        val hwnd = Native.getWindowPointer(window) ?: return
        sessions[Pointer.nativeValue(hwnd)]?.updateBackgroundArgb(backgroundArgb)
    }

    fun refreshChildren(window: ComposeWindow) {
        if (!isSupported || !window.isDisplayable) return
        val hwnd = Native.getWindowPointer(window) ?: return
        val session = sessions[Pointer.nativeValue(hwnd)] ?: return
        user32.EnumChildWindows(hwnd, session.enumChildCallback, 0L)
    }

    fun uninstall(window: ComposeWindow) {
        if (!isSupported || !window.isDisplayable) return
        val hwnd = Native.getWindowPointer(window) ?: return
        sessions.remove(Pointer.nativeValue(hwnd))?.dispose()
    }

    fun minimize(window: ComposeWindow): Boolean {
        if (!isSupported || !window.isDisplayable) return false
        val hwnd = Native.getWindowPointer(window) ?: return false
        return user32.PostMessageW(hwnd, WM_SYSCOMMAND, SC_MINIMIZE, 0L)
    }

    fun toggleMaximize(window: ComposeWindow): Boolean {
        if (!isSupported || !window.isDisplayable) return false
        val hwnd = Native.getWindowPointer(window) ?: return false
        val cmd = if (user32.IsZoomed(hwnd)) SC_RESTORE else SC_MAXIMIZE
        return user32.PostMessageW(hwnd, WM_SYSCOMMAND, cmd, 0L)
    }

    fun requestCloseWithAnimation(window: ComposeWindow): Boolean {
        if (!isSupported || !window.isDisplayable) return false
        val hwnd = Native.getWindowPointer(window) ?: return false
        return user32.PostMessageW(hwnd, WM_CLOSE, 0L, 0L)
    }

    private fun eraseWithThemeBrush(hwnd: Pointer, wParam: Long, brush: Pointer?): Boolean {
        if (wParam == 0L || brush == null) return false
        val rc = RECT()
        if (!user32.GetClientRect(hwnd, rc)) return false
        if (rc.right <= rc.left || rc.bottom <= rc.top) return true
        return user32.FillRect(Pointer(wParam), rc, brush) != 0
    }

    private fun handleFrameMessage(session: FrameSession, hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long {
        when (uMsg) {
            WM_NCCALCSIZE -> {
                if (wParam != 0L && lParam != 0L) {
                    if (user32.IsZoomed(hwnd)) {
                        queryWorkArea(hwnd)?.let { work ->
                            Pointer(lParam).write(0, intArrayOf(work.left, work.top, work.right, work.bottom), 0, 4)
                        }
                    }
                    return 0L
                }
            }

            WM_ERASEBKGND -> {
                if (eraseWithThemeBrush(hwnd, wParam, session.bgBrush)) return 1L
            }

            WM_PRINTCLIENT -> {
                if (eraseWithThemeBrush(hwnd, wParam, session.bgBrush)) return 0L
            }

            WM_NCACTIVATE -> {
                return user32.DefWindowProcW(hwnd, uMsg, wParam, -1L)
            }

            WM_NCHITTEST -> {
                val sx = signedLowWord(lParam)
                val sy = signedHighWord(lParam)
                return hitTestFrame(session, sx, sy)
            }

            WM_GETMINMAXINFO -> {
                if (lParam != 0L) {
                    val prev = user32.CallWindowProcW(session.prevFrameProc, hwnd, uMsg, wParam, lParam)
                    val dpi = runCatching { user32.GetDpiForWindow(hwnd) }.getOrDefault(96).coerceAtLeast(96)
                    val minSize = session.window.minimumSize
                    var minW = ((minSize.width * dpi + 48) / 96).coerceAtLeast(240)
                    var minH = ((minSize.height * dpi + 48) / 96).coerceAtLeast(300)
                    // 高缩放搭配低分辨率（如 175% @ 1280x720）时不超过当前显示器工作区宽高
                    queryWorkArea(hwnd)?.let { work ->
                        val workW = (work.right - work.left).coerceAtLeast(160)
                        val workH = (work.bottom - work.top).coerceAtLeast(200)
                        minW = minW.coerceAtMost(workW)
                        minH = minH.coerceAtMost(workH)
                    }
                    Pointer(lParam).write(24L, intArrayOf(minW, minH), 0, 2)
                    return prev
                }
            }

            WM_MOVING -> {
                if (lParam != 0L && !user32.IsZoomed(hwnd) && !user32.IsIconic(hwnd)) {
                    val p = Pointer(lParam)
                    val coords = p.getIntArray(0L, 4)
                    val cursor = POINT()
                    val mon = if (user32.GetCursorPos(cursor)) {
                        user32.MonitorFromPoint(packPoint(cursor.x, cursor.y), MONITOR_DEFAULTTONEAREST)
                    } else {
                        val r = RECT().apply {
                            left = coords[0]
                            top = coords[1]
                            right = coords[2]
                            bottom = coords[3]
                        }
                        user32.MonitorFromRect(r, MONITOR_DEFAULTTONEAREST)
                    }
                    if (mon != null) {
                        val mi = MONITORINFO()
                        if (user32.GetMonitorInfoW(mon, mi) && coords[1] < mi.rcWork.top) {
                            val shift = mi.rcWork.top - coords[1]
                            coords[1] += shift
                            coords[3] += shift
                            p.write(0L, coords, 0, 4)
                            return 1L
                        }
                    }
                }
            }

            WM_WINDOWPOSCHANGING -> {
                if (lParam != 0L && !user32.IsZoomed(hwnd) && !user32.IsIconic(hwnd)) {
                    val p = Pointer(lParam)
                    val flags = p.getInt(32L)
                    if ((flags and SWP_NOMOVE) == 0) {
                        val x = p.getInt(16L)
                        val y = p.getInt(20L)
                        val cx = p.getInt(24L)
                        val cy = p.getInt(28L)
                        val targetRect = RECT().apply {
                            left = x
                            top = y
                            right = x + cx.coerceAtLeast(1)
                            bottom = y + cy.coerceAtLeast(1)
                        }
                        val mon = user32.MonitorFromRect(targetRect, MONITOR_DEFAULTTONEAREST)
                            ?: user32.MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST)
                        if (mon != null) {
                            val mi = MONITORINFO()
                            if (user32.GetMonitorInfoW(mon, mi) && y < mi.rcWork.top) {
                                p.setInt(20L, mi.rcWork.top)
                            }
                        }
                    }
                }
            }

            WM_DPICHANGED -> {
                val suggested = if (lParam != 0L) RECT(Pointer(lParam)) else null
                val prev = user32.CallWindowProcW(session.prevFrameProc, hwnd, uMsg, wParam, lParam)
                if (!user32.IsIconic(hwnd)) {
                    if (user32.IsZoomed(hwnd)) {
                        alignMaximizedToWorkArea(hwnd)
                    } else if (suggested != null) {
                        val mon = user32.MonitorFromRect(suggested, MONITOR_DEFAULTTONEAREST)
                            ?: user32.MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST)
                        val mi = MONITORINFO()
                        val bounds = if (mon != null && user32.GetMonitorInfoW(mon, mi)) {
                            val dpi = (wParam.toInt() and 0xFFFF).coerceAtLeast(96)
                            val grip = ((96 * dpi + 48) / 96).coerceAtLeast(64)
                            clampPhysicalRectToWorkArea(
                                suggested.left,
                                suggested.top,
                                suggested.right,
                                suggested.bottom,
                                mi.rcWork.left,
                                mi.rcWork.top,
                                mi.rcWork.right,
                                mi.rcWork.bottom,
                                grip,
                            )
                        } else {
                            intArrayOf(suggested.left, suggested.top, suggested.right, suggested.bottom)
                        }
                        user32.SetWindowPos(
                            hwnd,
                            null,
                            bounds[0],
                            bounds[1],
                            (bounds[2] - bounds[0]).coerceAtLeast(1),
                            (bounds[3] - bounds[1]).coerceAtLeast(1),
                            SWP_NOZORDER or SWP_NOACTIVATE or SWP_FRAMECHANGED,
                        )
                    }
                }
                scheduleSkiaDisplaySync(session.window)
                return prev
            }

            WM_DISPLAYCHANGE, WM_SETTINGCHANGE -> {
                val prev = user32.CallWindowProcW(session.prevFrameProc, hwnd, uMsg, wParam, lParam)
                if (!user32.IsIconic(hwnd)) {
                    if (user32.IsZoomed(hwnd)) {
                        alignMaximizedToWorkArea(hwnd)
                    } else {
                        reclampFloatingWindowAfterDisplayChange(hwnd)
                    }
                }
                scheduleSkiaDisplaySync(session.window)
                return prev
            }

            WM_PARENTNOTIFY -> {
                if ((wParam.toInt() and 0xFFFF) == WM_CREATE && lParam != 0L) {
                    session.hookChild(Pointer(lParam))
                    user32.EnumChildWindows(hwnd, session.enumChildCallback, 0L)
                }
            }

            WM_SIZE -> {
                val prev = user32.CallWindowProcW(session.prevFrameProc, hwnd, uMsg, wParam, lParam)
                when (wParam) {
                    SIZE_MAXIMIZED -> syncWindowState(session.state, maximized = true, minimized = false)
                    SIZE_MINIMIZED -> syncWindowState(session.state, maximized = null, minimized = true)
                    SIZE_RESTORED -> syncWindowState(session.state, maximized = false, minimized = false)
                }
                if (wParam != SIZE_MINIMIZED && !user32.IsIconic(hwnd)) {
                    val cr = RECT()
                    if (user32.GetClientRect(hwnd, cr)) {
                        val physW = cr.right - cr.left
                        val physH = cr.bottom - cr.top
                        if (physW > 0 && physH > 0) {
                            syncNativeResizeAndPresent(session, physW, physH)
                        }
                    }
                }
                return prev
            }

            WM_DESTROY -> {
                val prev = session.prevFrameProc
                sessions.remove(Pointer.nativeValue(hwnd))?.dispose()
                if (prev != 0L) {
                    return user32.CallWindowProcW(prev, hwnd, uMsg, wParam, lParam)
                }
            }
        }
        return user32.CallWindowProcW(session.prevFrameProc, hwnd, uMsg, wParam, lParam)
    }

    private fun queryWorkArea(hwnd: Pointer): RECT? {
        val mon = user32.MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST) ?: return null
        val mi = MONITORINFO()
        return if (user32.GetMonitorInfoW(mon, mi)) mi.rcWork else null
    }

    private fun alignMaximizedToWorkArea(hwnd: Pointer) {
        val work = queryWorkArea(hwnd) ?: return
        user32.SetWindowPos(
            hwnd,
            null,
            work.left,
            work.top,
            (work.right - work.left).coerceAtLeast(1),
            (work.bottom - work.top).coerceAtLeast(1),
            SWP_NOZORDER or SWP_NOACTIVATE or SWP_FRAMECHANGED,
        )
    }

    private fun reclampFloatingWindowAfterDisplayChange(hwnd: Pointer) {
        val wr = RECT()
        if (!user32.GetWindowRect(hwnd, wr)) return
        val work = queryWorkArea(hwnd) ?: return
        val dpi = runCatching { user32.GetDpiForWindow(hwnd) }.getOrDefault(96).coerceAtLeast(96)
        val grip = ((96 * dpi + 48) / 96).coerceAtLeast(64)
        val clamped = clampPhysicalRectToWorkArea(
            wr.left,
            wr.top,
            wr.right,
            wr.bottom,
            work.left,
            work.top,
            work.right,
            work.bottom,
            grip,
        )
        if (clamped[0] != wr.left || clamped[1] != wr.top || clamped[2] != wr.right || clamped[3] != wr.bottom) {
            user32.SetWindowPos(
                hwnd,
                null,
                clamped[0],
                clamped[1],
                (clamped[2] - clamped[0]).coerceAtLeast(1),
                (clamped[3] - clamped[1]).coerceAtLeast(1),
                SWP_NOZORDER or SWP_NOACTIVATE or SWP_FRAMECHANGED,
            )
        }
    }

    private fun scheduleSkiaDisplaySync(window: ComposeWindow) {
        val task = { DesktopSkiaLayerBridge.onDisplayOrDpiChanged(window) }
        if (SwingUtilities.isEventDispatchThread()) task() else SwingUtilities.invokeLater(task)
    }

    /**
     * 连续缩放时只在 EDT 上按**当时**的客户区同步一次，中途的旧尺寸直接跳过。
     * 同步期间 AWT 仍可能用排队中的旧尺寸事件把画布改回去：画布比窗口小，上屏时被拉伸，看到的位置和点到的位置就错开，
     * 所以停下后再核对一次。
     */
    private fun syncNativeResizeAndPresent(session: FrameSession, physW: Int, physH: Int) {
        if (SwingUtilities.isEventDispatchThread()) {
            edtThread = Thread.currentThread()
            applyClientSize(session)
        } else {
            // 不阻塞窗口消息线程等待 EDT 同步上屏：那样会与 Direct3D 取缓冲互等，造成整窗卡死
            alignChildCanvasesToClient(session, physW, physH)
            if (session.resizeQueued.compareAndSet(false, true)) {
                SwingUtilities.invokeLater {
                    session.resizeQueued.set(false)
                    applyClientSize(session)
                }
            }
        }
        SwingUtilities.invokeLater { session.settleTimer.restart() }
    }

    /** 让 AWT 布局、子画布与当前客户区一致，尺寸已经一致时什么都不做。 */
    private fun applyClientSize(session: FrameSession) {
        if (session.applyingClientSize || !session.window.isDisplayable) return
        val client = RECT()
        if (user32.IsIconic(session.frameHwnd) || !user32.GetClientRect(session.frameHwnd, client)) return
        val width = client.right - client.left
        val height = client.bottom - client.top
        if (width <= 0 || height <= 0) return
        session.applyingClientSize = true
        try {
            DesktopSkiaLayerBridge.onNativeResize(session.window, width, height)
            alignChildCanvasesToClient(session, width, height)
        } finally {
            session.applyingClientSize = false
        }
    }

    private fun alignChildCanvasesToClient(session: FrameSession, physW: Int, physH: Int) {
        user32.EnumChildWindows(
            session.frameHwnd,
            object : EnumChildProc {
                override fun callback(hwnd: Pointer, lParam: Long): Boolean {
                    session.hookChild(hwnd)
                    val r = RECT()
                    if (user32.GetWindowRect(hwnd, r)) {
                        val cw = r.right - r.left
                        val ch = r.bottom - r.top
                        if (cw < physW || ch < physH || cw > physW + 2 || ch > physH + 2) {
                            user32.SetWindowPos(
                                hwnd,
                                null,
                                0,
                                0,
                                physW,
                                physH,
                                SWP_NOZORDER or SWP_NOACTIVATE,
                            )
                        }
                    }
                    return true
                }
            },
            0L,
        )
    }

    private fun syncWindowState(state: WindowState, maximized: Boolean?, minimized: Boolean) {
        val update = {
            if (state.isMinimized != minimized) state.isMinimized = minimized
            if (maximized != null) {
                val desired = if (maximized) WindowPlacement.Maximized else WindowPlacement.Floating
                if (state.placement != desired) state.placement = desired
            }
        }
        if (SwingUtilities.isEventDispatchThread()) update() else SwingUtilities.invokeLater(update)
    }

    private fun hitTestFrame(session: FrameSession, screenX: Int, screenY: Int): Long {
        val hwnd = session.frameHwnd
        val wr = RECT()
        if (!user32.GetWindowRect(hwnd, wr)) return HTNOWHERE
        if (screenX < wr.left || screenX >= wr.right || screenY < wr.top || screenY >= wr.bottom) {
            return HTNOWHERE
        }

        val pt = POINT().apply {
            x = screenX
            y = screenY
        }
        user32.ScreenToClient(hwnd, pt)
        val cx = pt.x.toFloat()
        val cy = pt.y.toFloat()

        // 优先保护红绿灯、左上返回按钮与自定义顶栏交互区的客户区事件，避免边缘缩放或拖拽热区吞掉按钮点击
        if (session.hitRegions.isInteractiveArea(cx, cy)) {
            return HTCLIENT
        }

        if (session.resizable && !user32.IsZoomed(hwnd)) {
            val dpi = runCatching { user32.GetDpiForWindow(hwnd) }.getOrDefault(96).coerceAtLeast(96)
            val border = ((6 * dpi + 48) / 96).coerceAtLeast(5)
            val corner = ((12 * dpi + 48) / 96).coerceAtLeast(10)
            val onLeft = screenX < wr.left + border
            val onRight = screenX >= wr.right - border
            val onTop = screenY < wr.top + border
            val onBottom = screenY >= wr.bottom - border

            if (onTop && screenX < wr.left + corner) return HTTOPLEFT
            if (onTop && screenX >= wr.right - corner) return HTTOPRIGHT
            if (onBottom && screenX < wr.left + corner) return HTBOTTOMLEFT
            if (onBottom && screenX >= wr.right - corner) return HTBOTTOMRIGHT
            if (onLeft && screenY < wr.top + corner) return HTTOPLEFT
            if (onRight && screenY < wr.top + corner) return HTTOPRIGHT
            if (onLeft && screenY >= wr.bottom - corner) return HTBOTTOMLEFT
            if (onRight && screenY >= wr.bottom - corner) return HTBOTTOMRIGHT
            if (onLeft) return HTLEFT
            if (onRight) return HTRIGHT
            if (onTop) return HTTOP
            if (onBottom) return HTBOTTOM
        }

        if (session.hitRegions.isCaptionArea(cx, cy)) {
            return HTCAPTION
        }
        return HTCLIENT
    }

    private fun signedLowWord(lParam: Long): Int = (lParam and 0xFFFFL).toShort().toInt()

    private fun signedHighWord(lParam: Long): Int = ((lParam ushr 16) and 0xFFFFL).toShort().toInt()

    private fun packPoint(x: Int, y: Int): Long = (x.toLong() and 0xFFFFFFFFL) or (y.toLong() shl 32)
}

/**
 * 在 DPI 缩放或屏幕分辨率变更后将物理像素窗口矩形夹紧至目标显示器工作区内：
 * - 宽高不超过显示器新工作区宽高；
 * - 顶边不越出 `workTop` 且不沉入工作区底边以下，横向至少保留 [minVisibleGripPx] 可抓取宽度。
 */
internal fun clampPhysicalRectToWorkArea(
    rectLeft: Int,
    rectTop: Int,
    rectRight: Int,
    rectBottom: Int,
    workLeft: Int,
    workTop: Int,
    workRight: Int,
    workBottom: Int,
    minVisibleGripPx: Int = 96,
): IntArray {
    val workW = (workRight - workLeft).coerceAtLeast(1)
    val workH = (workBottom - workTop).coerceAtLeast(1)
    val targetW = (rectRight - rectLeft).coerceIn(1, workW)
    val targetH = (rectBottom - rectTop).coerceIn(1, workH)
    val grip = minOf(minVisibleGripPx.coerceAtLeast(32), targetW, workW)
    val minX = workLeft - targetW + grip
    val maxX = workRight - grip
    val clampedX = if (minX <= maxX) rectLeft.coerceIn(minX, maxX) else workLeft
    val maxTop = (workBottom - minOf(48, targetH, workH)).coerceAtLeast(workTop)
    val clampedY = rectTop.coerceIn(workTop, maxTop)
    return intArrayOf(clampedX, clampedY, clampedX + targetW, clampedY + targetH)
}
