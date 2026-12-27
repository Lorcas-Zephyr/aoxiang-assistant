// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(
    kotlin.native.runtime.NativeRuntimeApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    androidx.compose.ui.InternalComposeUiApi::class,
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.experimental.ExperimentalNativeApi::class,
)

package ui.feice.mochi.nativewin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.Win32CursorIcon
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.platform.DefaultArchitectureComponentsOwner
import androidx.compose.ui.platform.FrameRecomposer
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.WindowInfoImpl
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.scene.SingleComposeSceneRenderingScope
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toDpSize
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.enableSavedStateHandles
import kotlin.math.roundToInt
import kotlin.native.internal.NativePtr
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toKString
import kotlinx.cinterop.toLong
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.cinterop.wcstr
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.jetbrains.skia.paragraph.FontCollection
import org.jetbrains.skia.paragraph.ParagraphBuilder
import org.jetbrains.skia.paragraph.ParagraphStyle
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.getenv
import platform.windows.BITMAPINFO
import platform.windows.BITMAPINFOHEADER
import platform.windows.BI_RGB
import platform.windows.BeginPaint
import platform.windows.CREATESTRUCTW
import platform.windows.CS_HREDRAW
import platform.windows.CS_OWNDC
import platform.windows.CS_VREDRAW
import platform.windows.CW_USEDEFAULT
import platform.windows.CreateCompatibleDC
import platform.windows.CreateDIBSection
import platform.windows.CreateWindowExW
import platform.windows.DIB_RGB_COLORS
import platform.windows.DefWindowProcW
import platform.windows.DeleteDC
import platform.windows.DeleteObject
import platform.windows.DestroyWindow
import platform.windows.EndPaint
import platform.windows.GetClientRect
import platform.windows.GetDC
import platform.windows.GetDeviceCaps
import platform.windows.GetModuleHandleW
import platform.windows.GetMonitorInfoW
import platform.windows.GetWindowRect
import platform.windows.HWND
import platform.windows.IDC_ARROW
import platform.windows.IsWindowVisible
import platform.windows.KillTimer
import platform.windows.LPARAM
import platform.windows.LRESULT
import platform.windows.LoadCursorW
import platform.windows.LoadIconW
import platform.windows.MA_NOACTIVATE
import platform.windows.MINMAXINFO
import platform.windows.MONITORINFO
import platform.windows.MONITOR_DEFAULTTONEAREST
import platform.windows.MonitorFromWindow
import platform.windows.PAINTSTRUCT
import platform.windows.POINT
import platform.windows.PostMessageW
import platform.windows.PostQuitMessage
import platform.windows.PrintWindow
import platform.windows.RECT
import platform.windows.RegisterClassExW
import platform.windows.ReleaseCapture
import platform.windows.ReleaseDC
import platform.windows.SC_MAXIMIZE
import platform.windows.SC_MINIMIZE
import platform.windows.SC_RESTORE
import platform.windows.SWP_NOACTIVATE
import platform.windows.SWP_NOSIZE
import platform.windows.SWP_NOZORDER
import platform.windows.SW_HIDE
import platform.windows.SW_SHOW
import platform.windows.SW_SHOWNOACTIVATE
import platform.windows.SW_SHOWNORMAL
import platform.windows.ScreenToClient
import platform.windows.SelectObject
import platform.windows.SetCapture
import platform.windows.SetCursor
import platform.windows.SetTimer
import platform.windows.SetWindowPos
import platform.windows.ShowWindow
import platform.windows.TME_LEAVE
import platform.windows.TRACKMOUSEEVENT
import platform.windows.TrackMouseEvent
import platform.windows.UINT
import platform.windows.UpdateWindow
import platform.windows.VREFRESH
import platform.windows.WM_ACTIVATE
import platform.windows.WM_CHAR
import platform.windows.WM_CLOSE
import platform.windows.WM_DESTROY
import platform.windows.WM_ENTERSIZEMOVE
import platform.windows.WM_ERASEBKGND
import platform.windows.WM_EXITSIZEMOVE
import platform.windows.WM_GETMINMAXINFO
import platform.windows.WM_KEYDOWN
import platform.windows.WM_KEYUP
import platform.windows.WM_KILLFOCUS
import platform.windows.WM_LBUTTONDOWN
import platform.windows.WM_LBUTTONUP
import platform.windows.WM_MBUTTONDOWN
import platform.windows.WM_MBUTTONUP
import platform.windows.WM_MOUSEACTIVATE
import platform.windows.WM_MOUSEMOVE
import platform.windows.WM_MOUSEWHEEL
import platform.windows.WM_NCCREATE
import platform.windows.WM_NCDESTROY
import platform.windows.WM_NULL
import platform.windows.WM_PAINT
import platform.windows.WM_RBUTTONDOWN
import platform.windows.WM_RBUTTONUP
import platform.windows.WM_SETCURSOR
import platform.windows.WM_SETFOCUS
import platform.windows.WM_SHOWWINDOW
import platform.windows.WM_SIZE
import platform.windows.WM_SYSCOMMAND
import platform.windows.WM_SYSKEYDOWN
import platform.windows.WM_SYSKEYUP
import platform.windows.WM_TIMER
import platform.windows.WM_XBUTTONDOWN
import platform.windows.WM_XBUTTONUP
import platform.windows.WNDCLASSEXW
import platform.windows.WPARAM
import platform.windows.WS_EX_LAYERED
import platform.windows.WS_EX_NOACTIVATE
import platform.windows.WS_EX_TOOLWINDOW
import platform.windows.WS_EX_TOPMOST
import platform.windows.WS_OVERLAPPEDWINDOW
import platform.windows.WS_POPUP
import ui.feice.mochi.window.WheelSmoothingAccumulator

/**
 * Scope exposed inside [win32ComposeApplication] / [Win32ComposeWindow] content.
 */
interface Win32WindowScope {
    val window: Win32ComposeWindow
    val hwnd: HWND?
    val density: Density
    val dpi: Int
    val clientSizePx: IntSize
    val rendererKind: Win32RendererKind
    val rendererDescription: String
    val dpiAwareness: String
    fun requestClose()

    /** 截取客户区（渲染后端的真实帧缓冲）。 */
    fun captureClientPng(outputPath: String): Boolean

    /** 截取带标题栏的窗口，按 DWM 可见外框裁掉不可见的拖拽边框。 */
    fun captureWindowPng(outputPath: String): Boolean
}

private val activeWindows = HashMap<Long, Win32ComposeWindow>()
private var windowClassRegistered = false
private const val WINDOW_CLASS_NAME = "MochiComposeNativeWin32Class"
private const val LIVE_RESIZE_TIMER_ID: ULong = 0x4D4FuL
private const val SIZE_MINIMIZED = 1
private const val SIZE_MAXIMIZED = 2
private const val WHEEL_DELTA = 120f
private const val WheelResetDistancePx = 36f

/** 竖向滚动停下多久之后，滚轮才可以转去滚横向内容。 */
private const val WheelTurnDelayNanos = 500_000_000L
private const val XBUTTON1 = 0x0001

private fun signedLowWord(value: Long): Int = (value.toInt() and 0xFFFF).toShort().toInt()

private fun signedHighWord(value: Long): Int = ((value.toInt() ushr 16) and 0xFFFF).toShort().toInt()

private fun win32WndProc(hwnd: HWND?, msg: UINT, wParam: WPARAM, lParam: LPARAM): LRESULT {
    if (hwnd == null) return DefWindowProcW(null, msg, wParam, lParam)
    val key = hwnd.toLong()

    if (msg == WM_NCCREATE.toUInt()) {
        val cs = lParam.let { ptrVal ->
            if (ptrVal == 0L) null else interpretCPointer<CREATESTRUCTW>(NativePtr.NULL + ptrVal)
        }
        val lpCreateParams = cs?.pointed?.lpCreateParams
        if (lpCreateParams != null) {
            val win = lpCreateParams.asStableRef<Win32ComposeWindow>().get()
            win.bindHwnd(hwnd)
            activeWindows[key] = win
        }
        return DefWindowProcW(hwnd, msg, wParam, lParam)
    }

    val window = activeWindows[key]
    if (window != null) {
        val result = window.handleMessage(hwnd, msg, wParam, lParam)
        if (msg == WM_NCDESTROY.toUInt()) {
            activeWindows.remove(key)
        }
        if (result != null) return result
    }
    return DefWindowProcW(hwnd, msg, wParam, lParam)
}

private const val VK_PROCESSKEY = 0xE5
private const val WM_IME_STARTCOMPOSITION_MSG = 0x010Du
private const val WM_IME_ENDCOMPOSITION_MSG = 0x010Eu
private const val WM_IME_COMPOSITION_MSG = 0x010Fu
private const val WM_IME_SETCONTEXT_MSG = 0x0281u
private const val ISC_SHOWUICOMPOSITIONWINDOW = 0x80000000L

/** 任意原生窗口里按下鼠标时的回调，供组件库区分键盘与指针操作。 */
object Win32PointerPressHooks {
    private val listeners = mutableListOf<() -> Unit>()

    fun add(listener: () -> Unit) {
        listeners += listener
    }

    internal fun notifyPress() = listeners.forEach { it() }
}

/** 一帧各阶段耗时，单位纳秒。 */
data class Win32FrameTimings(val drawNanos: Long, val submitNanos: Long, val presentNanos: Long, val endNanos: Long = 0L) {
    val workNanos: Long get() = drawNanos + submitNanos
}

/**
 * Self-developed Win32 Compose window host backed by `CanvasLayersComposeScene`,
 * [Win32MainDispatcher] and a GPU-first render backend (WGL OpenGL, CPU raster fallback).
 *
 * - Per-Monitor V2 DPI：density 跟随所在显示器，跨屏拖动时按 `WM_DPICHANGED` 建议矩形重排；
 * - 输入：五个鼠标键、悬停进出、纵横滚轮、键盘（左右修饰键区分）、焦点；
 * - 缩放：`WM_SIZE` 内同步出帧，模态拖拽循环里用计时器继续驱动动画与调度器，避免黑边与卡帧。
 */
class Win32ComposeWindow(
    private val dispatcher: Win32MainDispatcher,
    private val title: String = "Mochi Compose Native (mingwX64)",
    private val initialSize: DpSize = DpSize(520.dp, 420.dp),
    private val minimumSize: DpSize = DpSize(320.dp, 240.dp),
    private val preferredRenderer: Win32RendererKind = Win32RendererKind.OpenGL,
    private val integratedTitleBar: Boolean = false,
    private val onAfterFrame: ((frameIndex: Int, scope: Win32WindowScope) -> Unit)? = null,
    /** 外观与行为选项（无边框、透明、置顶、隐藏关闭等），默认是普通应用窗口。 */
    val options: Win32WindowOptions = Win32WindowOptions(),
    private val content: @Composable Win32WindowScope.() -> Unit,
) : Win32WindowScope {
    override val window: Win32ComposeWindow get() = this
    private var _hwnd: HWND? = null
    override val hwnd: HWND? get() = _hwnd

    private var _dpi: Int = USER_DEFAULT_SCREEN_DPI
    override val dpi: Int get() = _dpi

    private var _density: Density = Density(1f)
    override val density: Density get() = _density

    private var _clientSizePx: IntSize = IntSize(1, 1)
    override val clientSizePx: IntSize get() = _clientSizePx

    private var backend: Win32RenderBackend? = null
    override val rendererKind: Win32RendererKind get() = backend?.kind ?: Win32RendererKind.Software
    override val rendererDescription: String get() = backend?.description ?: "uninitialized"
    override val dpiAwareness: String get() = Win32Dpi.awarenessMode

    /** 一体式标题栏的命中判定，坐标为客户区像素；边缘缩放由窗口自己处理。 */
    var hitTester: ((x: Float, y: Float) -> Win32HitArea)? = null

    /**
     * 窗口消息钩子，先于默认处理调用；返回非 null 表示已处理，该值作为消息结果。
     * 用来接托盘回调、热键等应用自定义消息。
     */
    var messageHook: ((msg: UInt, wParam: ULong, lParam: Long) -> Long?)? = null

    /** 窗口当前是否可见（未隐藏、未最小化到不可见）。 */
    val isVisible: Boolean get() = _hwnd?.let { IsWindowVisible(it) != 0 } ?: false

    /** 显示窗口；[activate] 为 false 时不抢前台焦点。 */
    fun show(activate: Boolean = !options.noActivate) {
        val handle = _hwnd ?: return
        ShowWindow(handle, if (activate) SW_SHOW else SW_SHOWNOACTIVATE)
        markDirty()
    }

    /** 隐藏窗口，场景与状态保留，之后可再 [show]。 */
    fun hide() {
        _hwnd?.let { ShowWindow(it, SW_HIDE) }
    }

    /** 按屏幕像素移动窗口左上角，不改大小、不改层级、不抢焦点。 */
    fun moveToPx(x: Int, y: Int) {
        val handle = _hwnd ?: return
        SetWindowPos(handle, null, x, y, 0, 0, (SWP_NOSIZE or SWP_NOZORDER or SWP_NOACTIVATE).toUInt())
    }

    /** 按像素设置窗口外框位置与大小。 */
    fun setBoundsPx(x: Int, y: Int, width: Int, height: Int) {
        val handle = _hwnd ?: return
        SetWindowPos(handle, null, x, y, width.coerceAtLeast(1), height.coerceAtLeast(1), (SWP_NOZORDER or SWP_NOACTIVATE).toUInt())
    }

    /** 真正销毁窗口（不受 [Win32WindowOptions.hideOnClose] 影响）。 */
    fun destroy() {
        _hwnd?.let { PostMessageW(it, WM_APP_DESTROY, 0u, 0L) }
    }

    /** 窗口级按键回调：先于焦点节点，与在没有节点消费之后。 */
    var onPreviewKeyEvent: ((KeyEvent) -> Boolean)? = null
    var onKeyEvent: ((KeyEvent) -> Boolean)? = null

    var isMaximized: Boolean by mutableStateOf(false)
        private set
    val isActive: Boolean get() = windowInfo.isWindowFocused

    private val frame = Win32WindowFrame({ hitTester }, { minimumSize })
    private val semanticsOwnerList = mutableListOf<SemanticsOwner>()

    /** 当前全部语义树，主场景在前，浮层在后。 */
    val semanticsOwners: List<SemanticsOwner> get() = semanticsOwnerList.toList()

    fun minimize() = postSystemCommand(SC_MINIMIZE)

    fun toggleMaximize() = postSystemCommand(if (isMaximized) SC_RESTORE else SC_MAXIMIZE)

    private fun postSystemCommand(command: Int) {
        _hwnd?.let { PostMessageW(it, WM_SYSCOMMAND.toUInt(), command.toULong(), 0L) }
    }

    private var currentCursorResource = IDC_ARROW
    private var renderDirty = true
    private var isRendering = false
    private var isClosed = false
    private var isMinimized = false
    private var inSizeMove = false
    private var trackingMouseLeave = false
    private var pointerInside = false
    private var lastPointerPosition = Offset.Zero
    private var frameCount = 0
    private var resourcesDisposed = false

    private val wheel = WheelSmoothingAccumulator()
    private var wheelHorizontal = false
    private var wheelPosition = Offset.Zero
    private var wheelButtons = PointerButtons()
    private var wheelNanos = 0L
    private var verticalWheelNanos = 0L
    private var lastFrameNanos = 0L
    private val prefetch = Win32PrefetchScheduler()

    /** 最近几帧自己要花的时间，预取只用剩下的空档。 */
    private var expectedWorkNanos = 0L
    private var frameStartNanos = 0L
    private val memory = Win32MemoryKeeper({ backend?.trimMemory() }, { backend?.drainDriver() })

    /** 最近一帧的耗时：组合布局绘制、提交 GPU、等待上屏。 */
    var lastFrameTimings = Win32FrameTimings(0L, 0L, 0L)
        private set

    private val windowInfo = WindowInfoImpl().apply {
        isWindowFocused = true
    }
    private val archOwner = DefaultArchitectureComponentsOwner()

    private val frameRecomposer = FrameRecomposer(dispatcher) {
        markDirty()
    }
    private val sceneRenderingScope = SingleComposeSceneRenderingScope {
        markDirty()
    }

    private val textInput = Win32TextInput { _hwnd }
    private var suppressChar = false

    private val platformContext: PlatformContext = object : PlatformContext by PlatformContext.Empty() {
        override val windowInfo get() = this@Win32ComposeWindow.windowInfo
        override val architectureComponentsOwner get() = archOwner
        override val prefetchScheduler get() = prefetch
        override val semanticsOwnerListener = object : PlatformContext.SemanticsOwnerListener {
            override fun onSemanticsOwnerAppended(semanticsOwner: SemanticsOwner) {
                semanticsOwnerList += semanticsOwner
            }

            override fun onSemanticsOwnerRemoved(semanticsOwner: SemanticsOwner) {
                semanticsOwnerList -= semanticsOwner
            }

            override fun onSemanticsChange(semanticsOwner: SemanticsOwner) = Unit

            override fun onLayoutChange(semanticsOwner: SemanticsOwner, semanticsNodeId: Int) = Unit
        }
        override suspend fun startInputMethod(request: PlatformTextInputMethodRequest): Nothing = textInput.run(request)
        override fun setPointerIcon(pointerIcon: PointerIcon) {
            val iconId = (pointerIcon as? Win32CursorIcon)?.resourceId ?: IDC_ARROW
            currentCursorResource = iconId
            if (pointerInside) SetCursor(LoadCursorW(null, iconId))
        }
    }

    private val scene = CanvasLayersComposeScene(
        frameRecomposer = frameRecomposer,
        platformContext = platformContext,
        invalidateLayout = sceneRenderingScope::onSceneInvalidation,
        invalidateDraw = sceneRenderingScope::onSceneInvalidation,
    )

    internal fun bindHwnd(handle: HWND) {
        _hwnd = handle
        dispatcher.attachWindow(handle)
    }

    private fun markDirty() {
        if (!renderDirty) {
            renderDirty = true
            // 只唤醒主循环，由它统一出帧。若在这里 InvalidateRect，持续动画会在每次 WM_PAINT 里再次
            // 触发 WM_PAINT，PeekMessage 循环永远取不完，调度器与输入都会饿死。
            _hwnd?.let { PostMessageW(it, WM_NULL.toUInt(), 0u, 0L) }
        }
    }

    override fun requestClose() {
        // 投递而不是当场销毁：可能正处在点击回调或绘制里，此时不能拆场景。
        _hwnd?.let { PostMessageW(it, WM_CLOSE.toUInt(), 0u, 0L) }
    }

    /** 直接向场景注入键盘事件（测试与宿主扩展用）。 */
    fun sendKeyEvent(event: KeyEvent): Boolean {
        if (isClosed) return false
        val consumed = onPreviewKeyEvent?.invoke(event) == true ||
            scene.sendKeyEvent(event) ||
            onKeyEvent?.invoke(event) == true
        markDirty()
        return consumed
    }

    override fun captureClientPng(outputPath: String): Boolean {
        val snap = backend?.snapshot() ?: return false
        return writeBgraPng(outputPath, snap.width, snap.height, snap.bgra)
    }

    override fun captureWindowPng(outputPath: String): Boolean {
        val shot = captureWindowPixels() ?: return captureClientPng(outputPath)
        return writeBgraPng(outputPath, shot.width, shot.height, shot.bgra)
    }

    /** 经 DWM 合成后、用户实际看到的窗口画面。 */
    fun captureWindowPixels(): Win32PixelSnapshot? {
        val handle = _hwnd ?: return null
        return runCatching {
            memScoped {
                val rc = alloc<RECT>()
                if (GetWindowRect(handle, rc.ptr) == 0) return null
                val w = (rc.right - rc.left).coerceAtLeast(1)
                val h = (rc.bottom - rc.top).coerceAtLeast(1)
                // DWM 可见外框；Win10/11 的窗口矩形左右下各含约 7px 不可见拖拽边框，PrintWindow 会画成黑色。
                val frame = alloc<RECT>()
                val hasFrame = Win32Dpi.extendedFrameBounds(handle, frame.ptr)
                val cropLeft = if (hasFrame) (frame.left - rc.left).coerceIn(0, w - 1) else 0
                val cropTop = if (hasFrame) (frame.top - rc.top).coerceIn(0, h - 1) else 0
                val cropRight = if (hasFrame) (frame.right - rc.left).coerceIn(cropLeft + 1, w) else w
                val cropBottom = if (hasFrame) (frame.bottom - rc.top).coerceIn(cropTop + 1, h) else h

                val screenDc = GetDC(null) ?: return null
                try {
                    val captureDc = CreateCompatibleDC(screenDc) ?: return null
                    try {
                        val bmi = alloc<BITMAPINFO>()
                        bmi.bmiHeader.biSize = sizeOf<BITMAPINFOHEADER>().toUInt()
                        bmi.bmiHeader.biWidth = w
                        bmi.bmiHeader.biHeight = -h
                        bmi.bmiHeader.biPlanes = 1u
                        bmi.bmiHeader.biBitCount = 32u
                        bmi.bmiHeader.biCompression = BI_RGB.toUInt()
                        val bitsOut = alloc<COpaquePointerVar>()
                        val bmp = CreateDIBSection(captureDc, bmi.ptr, DIB_RGB_COLORS.toUInt(), bitsOut.ptr, null, 0u)
                        val bits = bitsOut.value
                        if (bmp == null || bits == null) return null
                        val old = SelectObject(captureDc, bmp)
                        try {
                            val ok = PrintWindow(handle, captureDc, 2u) // PW_RENDERFULLCONTENT
                            if (ok == 0) return null
                            val full = ByteArray(w * 4 * h)
                            full.usePinned { pinned ->
                                platform.posix.memcpy(pinned.addressOf(0), bits.reinterpret<ByteVar>(), full.size.toULong())
                            }
                            val cw = cropRight - cropLeft
                            val ch = cropBottom - cropTop
                            val cropped = ByteArray(cw * ch * 4)
                            for (row in 0 until ch) {
                                full.copyInto(
                                    cropped,
                                    destinationOffset = row * cw * 4,
                                    startIndex = ((row + cropTop) * w + cropLeft) * 4,
                                    endIndex = ((row + cropTop) * w + cropLeft + cw) * 4,
                                )
                            }
                            // GDI 写出的非客户区 alpha 为 0，统一置为不透明。
                            var idx = 3
                            while (idx < cropped.size) {
                                cropped[idx] = 0xFF.toByte()
                                idx += 4
                            }
                            Win32PixelSnapshot(cw, ch, cropped)
                        } finally {
                            SelectObject(captureDc, old)
                            DeleteObject(bmp)
                        }
                    } finally {
                        DeleteDC(captureDc)
                    }
                } finally {
                    ReleaseDC(null, screenDc)
                }
            }
        }.getOrNull()
    }

    private fun writeBgraPng(outputPath: String, w: Int, h: Int, rawBytes: ByteArray): Boolean {
        val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        val image = Image.makeRaster(info, rawBytes, w * 4)
        val pngData = image.encodeToData(EncodedImageFormat.PNG, 100) ?: return false
        val pngBytes = pngData.bytes
        val fp = fopen(outputPath, "wb") ?: return false
        try {
            pngBytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1u, pngBytes.size.toULong(), fp)
            }
        } finally {
            fclose(fp)
        }
        return true
    }

    private fun applyDpi(newDpi: Int) {
        _dpi = newDpi
        _density = Density(dpiToDensity(newDpi))
        scene.density = _density
        windowInfo.containerDpSize = _clientSizePx.toSize().toDpSize(_density)
    }

    private fun createBackend(handle: HWND) {
        val forced = getenv("MOCHI_NATIVE_RENDERER")?.let { it.toKString() }?.lowercase()
        val wantGl = when (forced) {
            "software", "cpu", "raster" -> false
            "gl", "opengl" -> true
            else -> preferredRenderer == Win32RendererKind.OpenGL
        }
        backend = if (options.transparent) {
            LayeredDibBackend(handle)
        } else {
            (if (wantGl) WglOpenGlBackend.tryCreate(handle) else null) ?: SoftwareDibBackend(handle)
        }
    }

    private fun style(): UInt = if (options.frameless) WS_POPUP.toUInt() else WS_OVERLAPPEDWINDOW.toUInt()

    private fun exStyle(): UInt {
        var ex = 0u
        if (options.toolWindow) ex = ex or WS_EX_TOOLWINDOW.toUInt()
        if (options.topmost) ex = ex or WS_EX_TOPMOST.toUInt()
        if (options.transparent) ex = ex or WS_EX_LAYERED.toUInt()
        if (options.noActivate) ex = ex or WS_EX_NOACTIVATE.toUInt()
        return ex
    }

    /** 按窗口所在显示器的 DPI 设定初始客户区大小并居中到该显示器工作区。 */
    private fun placeInitialWindow(handle: HWND) {
        val windowDpi = Win32Dpi.dpiForWindow(handle)
        applyDpi(windowDpi)
        val scale = dpiToDensity(windowDpi)
        val clientW = (initialSize.width.value * scale).roundToInt().coerceAtLeast(1)
        val clientH = (initialSize.height.value * scale).roundToInt().coerceAtLeast(1)
        memScoped {
            val rect = alloc<RECT>().apply {
                left = 0
                top = 0
                right = clientW
                bottom = clientH
            }
            if (!integratedTitleBar && !options.frameless) Win32Dpi.adjustWindowRect(rect.ptr, style(), exStyle(), windowDpi)
            var winW = rect.right - rect.left
            var winH = rect.bottom - rect.top
            var x = 0
            var y = 0
            val monitor = MonitorFromWindow(handle, MONITOR_DEFAULTTONEAREST.toUInt())
            val info = alloc<MONITORINFO>().apply { cbSize = sizeOf<MONITORINFO>().toUInt() }
            val fixed = options.initialPositionPx
            if (fixed != null) {
                x = fixed.x
                y = fixed.y
            } else if (monitor != null && GetMonitorInfoW(monitor, info.ptr) != 0) {
                val area = info.rcWork
                winW = winW.coerceAtMost(area.right - area.left)
                winH = winH.coerceAtMost(area.bottom - area.top)
                x = area.left + ((area.right - area.left - winW) / 2).coerceAtLeast(0)
                y = area.top + ((area.bottom - area.top - winH) / 2).coerceAtLeast(0)
            }
            SetWindowPos(handle, null, x, y, winW, winH, (SWP_NOZORDER or SWP_NOACTIVATE).toUInt())
        }
    }

    /** 创建窗口并运行消息循环，直到收到退出消息（单窗口应用用）。 */
    fun run() {
        open()
        Win32EventLoop.run(dispatcher)
    }

    /**
     * 只创建并（按 [Win32WindowOptions.initiallyVisible]）显示窗口，不进入消息循环。
     * 多窗口应用先逐个 open，再调用一次 [Win32EventLoop.run]。
     */
    fun open() {
        check(_hwnd == null && !isClosed) { "Win32ComposeWindow 只能打开一次" }
        ensureWindowClassRegistered()

        archOwner.enableSavedStateHandles()
        archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val selfRef = StableRef.create(this)
        val createdHwnd = try {
            CreateWindowExW(
                dwExStyle = exStyle(),
                lpClassName = WINDOW_CLASS_NAME,
                lpWindowName = title,
                dwStyle = style(),
                X = CW_USEDEFAULT,
                Y = CW_USEDEFAULT,
                nWidth = 640,
                nHeight = 480,
                hWndParent = null,
                hMenu = null,
                hInstance = GetModuleHandleW(null),
                lpParam = selfRef.asCPointer(),
            )
        } finally {
            selfRef.dispose()
        } ?: error("CreateWindowExW failed for Win32ComposeWindow")

        if (integratedTitleBar) frame.install(createdHwnd)
        placeInitialWindow(createdHwnd)
        textInput.setImeEnabled(false)
        createBackend(createdHwnd)
        updateClientSizeFromHwnd(createdHwnd)
        scene.density = _density
        scene.setContent {
            this@Win32ComposeWindow.content()
        }
        archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
        archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        Win32EventLoop.register(this)
        if (options.initiallyVisible) {
            ShowWindow(createdHwnd, if (options.noActivate) SW_SHOWNOACTIVATE else SW_SHOWNORMAL)
            UpdateWindow(createdHwnd)
            renderAndPresent()
        }
    }

    internal val isOpenAndAlive: Boolean get() = _hwnd != null && !isClosed

    private val canRender: Boolean get() = !isClosed && !isMinimized && isVisible

    /** 事件循环每轮调用：有脏区就出一帧，空档跑预取。 */
    internal fun serviceFrame() {
        if (renderDirty && canRender) {
            renderAndPresent()
            prefetch.runUntil(lastFrameNanos + refreshPeriodNanos() - expectedWorkNanos)
        } else if (prefetch.hasWork && canRender) {
            prefetch.runIdle()
        }
    }

    /** 这个窗口希望事件循环最多等多久（毫秒）；null 表示不在乎。 */
    internal fun desiredWaitMs(): UInt? {
        if (!canRender) return null
        val vsynced = backend?.kind == Win32RendererKind.OpenGL
        return when {
            // GL 后端开了垂直同步，SwapBuffers 已经按刷新率节流；CPU 后端按约 120Hz 节流。
            renderDirty -> if (vsynced) 0u else 8u

            prefetch.hasWork -> 0u

            else -> null
        }
    }

    /** 空闲时归还显存的倒计时（毫秒）。 */
    internal fun idleTrimWaitMs(nowNanos: Long): UInt = memory.onIdle(nowNanos)

    internal fun disposeIfAbandoned() {
        isClosed = true
        disposeResources()
    }

    /** 与窗口同一显卡上下文的离屏画布，只能在界面线程使用；软件渲染时返回 null。 */
    fun makeOffscreenSurface(width: Int, height: Int): Surface? = if (offscreenOnCpu) null else backend?.makeOffscreenSurface(width, height)

    /** 排查驱动问题用：`MOCHI_NATIVE_OFFSCREEN=cpu` 强制走内存画布。 */
    private val offscreenOnCpu = getenv("MOCHI_NATIVE_OFFSCREEN")?.toKString() == "cpu"

    internal fun handleMessage(hwnd: HWND, msg: UINT, wParam: WPARAM, lParam: LPARAM): LRESULT? {
        messageHook?.invoke(msg, wParam, lParam)?.let { return it }
        when (msg.toInt()) {
            WM_APP_DESTROY.toInt() -> {
                DestroyWindow(hwnd)
                return 0L
            }

            WM_SHOWWINDOW -> {
                if (wParam != 0uL) markDirty()
                return null
            }

            WM_MOUSEACTIVATE -> if (options.noActivate) return MA_NOACTIVATE.toLong()
        }
        if (integratedTitleBar) {
            frame.handleMessage(hwnd, msg, wParam, lParam)?.let { return it }
        }
        when (msg) {
            WM_APP_DISPATCH -> {
                dispatcher.drainPending()
                return 0L
            }

            WM_DPICHANGED_MSG -> {
                val newDpi = (wParam.toInt() and 0xFFFF).takeIf { it > 0 } ?: USER_DEFAULT_SCREEN_DPI
                applyDpi(newDpi)
                if (lParam != 0L) {
                    val suggested = interpretCPointer<RECT>(NativePtr.NULL + lParam)!!.pointed
                    SetWindowPos(
                        hwnd,
                        null,
                        suggested.left,
                        suggested.top,
                        suggested.right - suggested.left,
                        suggested.bottom - suggested.top,
                        (SWP_NOZORDER or SWP_NOACTIVATE).toUInt(),
                    )
                }
                updateClientSizeFromHwnd(hwnd)
                renderDirty = true
                renderAndPresent()
                return 0L
            }

            WM_MOUSEHWHEEL_MSG -> {
                onWheel(hwnd, lParam, wParam, signedHighWord(wParam.toLong()) / WHEEL_DELTA, horizontal = true)
                return 0L
            }

            WM_IME_SETCONTEXT_MSG ->
                // 组字内容由输入框自己画，不要系统再弹一个组字窗。
                return DefWindowProcW(hwnd, msg, wParam, lParam and ISC_SHOWUICOMPOSITIONWINDOW.inv())

            WM_IME_STARTCOMPOSITION_MSG -> {
                textInput.onStartComposition()
                return 0L
            }

            WM_IME_COMPOSITION_MSG -> {
                textInput.onComposition(lParam)
                markDirty()
                return 0L
            }

            WM_IME_ENDCOMPOSITION_MSG -> {
                textInput.onEndComposition()
                markDirty()
                return 0L
            }

            WM_MOUSELEAVE_MSG -> {
                trackingMouseLeave = false
                if (pointerInside) {
                    pointerInside = false
                    sendPointer(PointerEventType.Exit, lastPointerPosition, PointerButtons(), null)
                }
                return 0L
            }
        }

        return when (msg.toInt()) {
            WM_ERASEBKGND -> 1L

            WM_SETCURSOR -> {
                if ((lParam.toInt() and 0xFFFF) == 1) { // HTCLIENT
                    SetCursor(LoadCursorW(null, currentCursorResource))
                    1L
                } else {
                    null
                }
            }

            WM_ACTIVATE -> {
                val active = (wParam.toInt() and 0xFFFF) != 0
                windowInfo.isWindowFocused = active
                if (!isClosed && archOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    archOwner.lifecycle.handleLifecycleEvent(
                        if (active) Lifecycle.Event.ON_RESUME else Lifecycle.Event.ON_PAUSE,
                    )
                }
                markDirty()
                0L
            }

            WM_SETFOCUS -> {
                windowInfo.isWindowFocused = true
                markDirty()
                0L
            }

            WM_KILLFOCUS -> {
                windowInfo.isWindowFocused = false
                markDirty()
                0L
            }

            WM_GETMINMAXINFO -> {
                if (lParam != 0L) {
                    val info = interpretCPointer<MINMAXINFO>(NativePtr.NULL + lParam)!!.pointed
                    val scale = dpiToDensity(_dpi)
                    memScoped {
                        val rect = alloc<RECT>().apply {
                            left = 0
                            top = 0
                            right = (minimumSize.width.value * scale).roundToInt()
                            bottom = (minimumSize.height.value * scale).roundToInt()
                        }
                        Win32Dpi.adjustWindowRect(rect.ptr, style(), 0u, _dpi)
                        info.ptMinTrackSize.x = rect.right - rect.left
                        info.ptMinTrackSize.y = rect.bottom - rect.top
                    }
                }
                0L
            }

            WM_ENTERSIZEMOVE -> {
                // 拖动/缩放时 DefWindowProc 进入模态循环，外层消息泵停转；用计时器继续驱动调度器与动画。
                inSizeMove = true
                SetTimer(hwnd, LIVE_RESIZE_TIMER_ID, 8u, null)
                0L
            }

            WM_EXITSIZEMOVE -> {
                inSizeMove = false
                KillTimer(hwnd, LIVE_RESIZE_TIMER_ID)
                0L
            }

            WM_TIMER -> {
                if (wParam == LIVE_RESIZE_TIMER_ID) {
                    dispatcher.drainPending()
                    if (renderDirty && !isMinimized) renderAndPresent()
                    0L
                } else {
                    null
                }
            }

            WM_SIZE -> {
                isMinimized = wParam.toInt() == SIZE_MINIMIZED
                if (!isMinimized) {
                    isMaximized = wParam.toInt() == SIZE_MAXIMIZED
                    updateClientSizeFromHwnd(hwnd)
                    renderDirty = true
                    // 同步出帧：新尺寸的内容在 DWM 合成前就已经画好，放大窗口时不会露出黑边。
                    renderAndPresent()
                }
                0L
            }

            WM_PAINT -> {
                memScoped {
                    val ps = alloc<PAINTSTRUCT>()
                    val hdc = BeginPaint(hwnd, ps.ptr)
                    val active = backend
                    if (active != null && !isMinimized) {
                        if (renderDirty || active.kind == Win32RendererKind.OpenGL) {
                            renderSceneFrame()
                        } else {
                            active.present(hdc)
                        }
                    }
                    EndPaint(hwnd, ps.ptr)
                }
                0L
            }

            WM_MOUSEMOVE -> {
                val pos = Offset(signedLowWord(lParam).toFloat(), signedHighWord(lParam).toFloat())
                if (!trackingMouseLeave) {
                    memScoped {
                        val tme = alloc<TRACKMOUSEEVENT>().apply {
                            cbSize = sizeOf<TRACKMOUSEEVENT>().toUInt()
                            dwFlags = TME_LEAVE.toUInt()
                            hwndTrack = hwnd
                        }
                        trackingMouseLeave = TrackMouseEvent(tme.ptr) != 0
                    }
                }
                if (!pointerInside) {
                    pointerInside = true
                    sendPointer(PointerEventType.Enter, pos, pointerButtonsFromWParam(wParam), null)
                }
                sendPointer(PointerEventType.Move, pos, pointerButtonsFromWParam(wParam), null)
                0L
            }

            WM_LBUTTONDOWN, WM_RBUTTONDOWN, WM_MBUTTONDOWN, WM_XBUTTONDOWN -> {
                val button = buttonForMessage(msg.toInt(), wParam)
                val pos = Offset(signedLowWord(lParam).toFloat(), signedHighWord(lParam).toFloat())
                SetCapture(hwnd)
                Win32PointerPressHooks.notifyPress()
                sendPointer(PointerEventType.Press, pos, pointerButtonsFromWParam(wParam), button)
                if (msg.toInt() == WM_XBUTTONDOWN) 1L else 0L
            }

            WM_LBUTTONUP, WM_RBUTTONUP, WM_MBUTTONUP, WM_XBUTTONUP -> {
                val button = buttonForMessage(msg.toInt(), wParam)
                val pos = Offset(signedLowWord(lParam).toFloat(), signedHighWord(lParam).toFloat())
                if (!anyButtonDown(wParam)) ReleaseCapture()
                sendPointer(PointerEventType.Release, pos, pointerButtonsFromWParam(wParam), button)
                if (msg.toInt() == WM_XBUTTONUP) 1L else 0L
            }

            WM_MOUSEWHEEL -> {
                // 滚轮向用户方向转动（向下滚）时 delta 为负；Compose 约定 scrollDelta.y > 0 表示向下。
                onWheel(hwnd, lParam, wParam, -signedHighWord(wParam.toLong()) / WHEEL_DELTA, horizontal = false)
                0L
            }

            WM_KEYDOWN, WM_SYSKEYDOWN -> {
                // 输入法正在处理的按键，结果会从组字消息送来。
                if ((wParam.toInt() and 0xFF) == VK_PROCESSKEY) return null
                // 输入框按重组后的文字计算删除长度与光标；同一帧挤进两次按键时，先把上一次编辑刷进界面。
                if (textInput.isActive && renderDirty) renderAndPresent()
                val consumed = sendKeyEvent(translateKeyMessage(wParam, lParam, down = true, typedByChar = textInput.isActive))
                suppressChar = consumed
                // 未被消费的系统键（Alt+F4、Alt+空格等）交还 DefWindowProc。
                if (consumed || msg.toInt() == WM_KEYDOWN) 0L else null
            }

            WM_CHAR -> {
                if (!suppressChar) {
                    textInput.onChar(wParam.toInt().toChar())
                    markDirty()
                }
                0L
            }

            WM_KEYUP, WM_SYSKEYUP -> {
                val consumed = sendKeyEvent(translateKeyMessage(wParam, lParam, down = false))
                if (consumed || msg.toInt() == WM_KEYUP) 0L else null
            }

            WM_CLOSE -> {
                if (options.hideOnClose) ShowWindow(hwnd, SW_HIDE) else DestroyWindow(hwnd)
                0L
            }

            WM_DESTROY -> {
                isClosed = true
                // 窗口与 HDC 还有效时先放掉 GPU 资源；再晚 wglMakeCurrent 会失败，纹理无法归还。
                disposeResources()
                Win32EventLoop.unregister(this)
                if (options.quitOnDestroy) PostQuitMessage(0)
                0L
            }

            else -> null
        }
    }

    private fun buttonForMessage(msg: Int, wParam: WPARAM): PointerButton = when (msg) {
        WM_LBUTTONDOWN, WM_LBUTTONUP -> PointerButton.Primary
        WM_RBUTTONDOWN, WM_RBUTTONUP -> PointerButton.Secondary
        WM_MBUTTONDOWN, WM_MBUTTONUP -> PointerButton.Tertiary
        else -> if ((signedHighWord(wParam.toLong()) and XBUTTON1) != 0) PointerButton.Back else PointerButton.Forward
    }

    /**
     * 整格滚轮按帧做指数衰减，曲线与桌面端同一份；触控板与高精度滚轮本身就是连续位移，直接应用。
     */
    private fun onWheel(hwnd: HWND, lParam: LPARAM, wParam: WPARAM, notches: Float, horizontal: Boolean) {
        // 滚轮消息的坐标是屏幕坐标。
        val position = memScoped {
            val pt = alloc<POINT>().apply {
                x = signedLowWord(lParam)
                y = signedHighWord(lParam)
            }
            ScreenToClient(hwnd, pt.ptr)
            Offset(pt.x.toFloat(), pt.y.toFloat())
        }
        val modifiers = currentKeyboardModifiers()
        // 按住 Shift 转滚轮是横向滚动，Windows 程序的通行做法。
        val sideways = horizontal || modifiers.isShiftPressed
        if (wheel.isActive &&
            (wheelHorizontal != sideways || (position - wheelPosition).getDistance() > WheelResetDistancePx)
        ) {
            wheel.reset()
        }
        wheelHorizontal = sideways
        wheelPosition = position
        wheelButtons = pointerButtonsFromWParam(wParam)
        if (notches != notches.roundToInt().toFloat() || modifiers.isCtrlPressed || modifiers.isAltPressed) {
            wheel.reset()
            dispatchWheel(notches)
            return
        }
        val first = wheel.onImpulse(notches.toDouble(), 0.0)
        if (first != 0.0) {
            wheelNanos = Win32MonotonicClock.nanoTime()
            dispatchWheel(first.toFloat())
        }
    }

    private fun advanceWheel() {
        if (!wheel.isActive) return
        val now = Win32MonotonicClock.nanoTime()
        val step = wheel.onFrame((now - wheelNanos) / 1_000_000.0)
        wheelNanos = now
        if (step != 0.0) dispatchWheel(step.toFloat())
        // 滚动量经协程送到列表，出帧前取完，位移落在当帧。
        dispatcher.drainPending()
    }

    private fun dispatchWheel(notches: Float) {
        if (wheelHorizontal) {
            sendPointer(PointerEventType.Scroll, wheelPosition, wheelButtons, null, Offset(notches, 0f))
            return
        }
        val now = Win32MonotonicClock.nanoTime()
        if (sendPointer(PointerEventType.Scroll, wheelPosition, wheelButtons, null, Offset(0f, notches))) {
            verticalWheelNanos = now
        } else if (now - verticalWheelNanos > WheelTurnDelayNanos) {
            // 指针下面没有能上下滚的内容，就拿来滚横向的。刚把长页面滚到头时不转，免得末尾的横排突然跑起来。
            sendPointer(PointerEventType.Scroll, wheelPosition, wheelButtons, null, Offset(notches, 0f))
        }
    }

    private fun sendPointer(
        type: PointerEventType,
        position: Offset,
        buttons: PointerButtons,
        button: PointerButton?,
        scrollDelta: Offset = Offset.Zero,
    ): Boolean {
        if (isClosed) return false
        lastPointerPosition = position
        val result = scene.sendPointerEvent(
            eventType = type,
            position = position,
            scrollDelta = scrollDelta,
            timeMillis = Win32MonotonicClock.uptimeMillis(),
            buttons = buttons,
            keyboardModifiers = currentKeyboardModifiers(),
            button = button,
        )
        markDirty()
        return result.anyChangeConsumed
    }

    private fun updateClientSizeFromHwnd(hwnd: HWND) {
        memScoped {
            val rc = alloc<RECT>()
            if (GetClientRect(hwnd, rc.ptr) != 0) {
                val w = (rc.right - rc.left).coerceAtLeast(1)
                val h = (rc.bottom - rc.top).coerceAtLeast(1)
                val newSize = IntSize(w, h)
                _clientSizePx = newSize
                windowInfo.containerSize = newSize
                windowInfo.containerDpSize = newSize.toSize().toDpSize(_density)
                scene.size = newSize
            }
        }
    }

    private fun renderSceneFrame() {
        val active = backend ?: return
        if (isRendering || isClosed) return
        isRendering = true
        try {
            renderDirty = false
            val size = _clientSizePx
            scene.size = size
            scene.density = _density
            val nanoTime = Win32MonotonicClock.nanoTime()
            var drawn = nanoTime
            val ok = active.renderFrame(size.width, size.height) { canvas ->
                with(sceneRenderingScope) {
                    scene.render(frameRecomposer, canvas.asComposeCanvas(), nanoTime)
                }
                drawn = Win32MonotonicClock.nanoTime()
            }
            lastFrameNanos = Win32MonotonicClock.nanoTime()
            lastFrameTimings = Win32FrameTimings(drawn - nanoTime, active.lastSubmitNanos, active.lastPresentNanos, lastFrameNanos)
            memory.onFrame(lastFrameNanos)
            if (!ok && active.kind == Win32RendererKind.OpenGL) {
                // GPU 设备丢失或驱动异常：退回 CPU 光栅，保证窗口仍然可用。
                active.dispose()
                backend = _hwnd?.let { SoftwareDibBackend(it) }
                renderDirty = true
            }
        } finally {
            isRendering = false
        }
    }

    private fun renderAndPresent() {
        if (isClosed || isMinimized) return
        frameStartNanos = Win32MonotonicClock.nanoTime()
        if (!isRendering) advanceWheel()
        if (isClosed) return
        renderSceneFrame()
        // 涨得快、降得慢：宁可少预取一点，也不把下一帧挤掉。
        // 偶发的长帧按一个刷新间隔算，免得之后十几帧都不敢预取。
        val work = minOf(lastFrameNanos - frameStartNanos - lastFrameTimings.presentNanos, refreshPeriodNanos())
        expectedWorkNanos = if (work > expectedWorkNanos) work else expectedWorkNanos - (expectedWorkNanos - work) / 8
        if (wheel.isActive) markDirty()
        frameCount++
        onAfterFrame?.invoke(frameCount, this)
    }

    private var refreshNanos = 0L
    private var refreshCheckedNanos = 0L

    /** 当前显示器的刷新间隔；窗口可能被拖到另一块屏幕，隔一会儿重读。 */
    private fun refreshPeriodNanos(): Long {
        if (refreshNanos == 0L || lastFrameNanos - refreshCheckedNanos > 1_000_000_000L) {
            refreshCheckedNanos = lastFrameNanos
            val dc = GetDC(_hwnd)
            val rate = GetDeviceCaps(dc, VREFRESH)
            ReleaseDC(_hwnd, dc)
            refreshNanos = 1_000_000_000L / (if (rate > 1) rate else 60)
        }
        return refreshNanos
    }

    private fun disposeResources() {
        if (resourcesDisposed) return
        resourcesDisposed = true
        // 多窗口时把调度器的唤醒目标交给还活着的窗口；都没了就退回线程消息。
        dispatcher.attachWindow(Win32EventLoop.anyOtherHwnd(this))
        runCatching {
            if (archOwner.lifecycle.currentState != Lifecycle.State.DESTROYED) {
                archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
            archOwner.viewModelStore.clear()
        }
        runCatching { scene.close() }
        runCatching { frameRecomposer.close() }
        backend?.dispose()
        backend = null
    }

    private fun ensureWindowClassRegistered() {
        if (windowClassRegistered) return
        memScoped {
            val wc = alloc<WNDCLASSEXW>()
            wc.cbSize = sizeOf<WNDCLASSEXW>().toUInt()
            // CS_OWNDC：WGL 上下文绑定的 HDC 在窗口生命周期内保持不变。
            wc.style = (CS_HREDRAW or CS_VREDRAW or CS_OWNDC).toUInt()
            wc.lpfnWndProc = staticCFunction(::win32WndProc)
            wc.hInstance = GetModuleHandleW(null)
            wc.hCursor = LoadCursorW(null, IDC_ARROW)
            wc.hbrBackground = null
            // 程序自带图标资源时取第一个，没有则为空，沿用系统默认图标。
            wc.hIcon = LoadIconW(GetModuleHandleW(null), interpretCPointer(NativePtr.NULL + 1L))
            wc.lpszClassName = WINDOW_CLASS_NAME.wcstr.ptr
            RegisterClassExW(wc.ptr)
            windowClassRegistered = true
        }
    }
}

/**
 * Skia 只在构造段落时加载 `icudtl.dat`，而断字、光标移动直接调 ICU。
 * 先建一个空段落，保证界面首次排版之前也能用。
 */
private fun loadUnicodeData() {
    val fonts = FontCollection()
    val style = ParagraphStyle()
    ParagraphBuilder(style, fonts).close()
    style.close()
    fonts.close()
}

/**
 * Entry point to run a single-window native Win32 Compose Desktop application on `mingwX64`.
 */
fun win32ComposeApplication(
    title: String = "Mochi Compose Native (mingwX64)",
    size: DpSize = DpSize(520.dp, 420.dp),
    minimumSize: DpSize = DpSize(320.dp, 240.dp),
    renderer: Win32RendererKind = Win32RendererKind.OpenGL,
    integratedTitleBar: Boolean = false,
    onAfterFrame: ((frameIndex: Int, scope: Win32WindowScope) -> Unit)? = null,
    options: Win32WindowOptions = Win32WindowOptions(),
    content: @Composable Win32WindowScope.() -> Unit,
) {
    // 必须在创建任何窗口之前声明 DPI 感知。
    Win32Dpi.enablePerMonitorV2()
    loadUnicodeData()
    withWin32MainDispatcher { dispatcher ->
        Win32ComposeWindow(
            dispatcher = dispatcher,
            title = title,
            initialSize = size,
            minimumSize = minimumSize,
            preferredRenderer = renderer,
            integratedTitleBar = integratedTitleBar,
            onAfterFrame = onAfterFrame,
            options = options,
            content = content,
        ).run()
    }
}

/** [win32MultiWindowApplication] 里开窗口、退出程序用的入口。 */
class Win32ApplicationScope internal constructor(val dispatcher: Win32MainDispatcher) {
    /** 新建并打开一个 Compose 窗口；可以在启动时调用，也可以之后在界面线程随时调用。 */
    fun openWindow(
        title: String = "Mochi",
        size: DpSize = DpSize(520.dp, 420.dp),
        minimumSize: DpSize = DpSize(160.dp, 120.dp),
        renderer: Win32RendererKind = Win32RendererKind.OpenGL,
        integratedTitleBar: Boolean = false,
        options: Win32WindowOptions = Win32WindowOptions(quitOnDestroy = false),
        content: @Composable Win32WindowScope.() -> Unit,
    ): Win32ComposeWindow = Win32ComposeWindow(
        dispatcher = dispatcher,
        title = title,
        initialSize = size,
        minimumSize = minimumSize,
        preferredRenderer = renderer,
        integratedTitleBar = integratedTitleBar,
        options = options,
        content = content,
    ).also { it.open() }

    /** 结束消息循环，程序随之退出。 */
    fun exit() = Win32EventLoop.quit()
}

/**
 * 多窗口原生应用的入口：在 [setup] 里用 [Win32ApplicationScope.openWindow] 开任意个窗口
 * （普通窗口、透明浮窗、隐藏的设置窗口……），所有窗口共用一个消息循环。
 *
 * ```
 * win32MultiWindowApplication(exitWhenNoWindows = false) {
 *     val menu = openWindow(options = Win32WindowOptions(frameless = true, transparent = true, initiallyVisible = false)) { … }
 *     openWindow(title = "设置", options = Win32WindowOptions(hideOnClose = true)) { … }
 * }
 * ```
 *
 * @param exitWhenNoWindows 为 true 时所有 Compose 窗口都销毁后自动退出；托盘类常驻程序传 false，
 *   用 [Win32ApplicationScope.exit] 退出。
 */
fun win32MultiWindowApplication(exitWhenNoWindows: Boolean = true, setup: Win32ApplicationScope.() -> Unit) {
    Win32Dpi.enablePerMonitorV2()
    loadUnicodeData()
    withWin32MainDispatcher { dispatcher ->
        Win32ApplicationScope(dispatcher).setup()
        Win32EventLoop.run(dispatcher, exitWhenNoWindows)
    }
}
