// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativewin

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.sizeOf
import kotlinx.coroutines.delay
import platform.windows.ClientToScreen
import platform.windows.GetMonitorInfoW
import platform.windows.GetWindowRect
import platform.windows.HTBOTTOMRIGHT
import platform.windows.HTCAPTION
import platform.windows.HTCLIENT
import platform.windows.HTLEFT
import platform.windows.HWND
import platform.windows.IsIconic
import platform.windows.MK_LBUTTON
import platform.windows.MONITORINFO
import platform.windows.MONITOR_DEFAULTTONEAREST
import platform.windows.MonitorFromWindow
import platform.windows.POINT
import platform.windows.PostMessageW
import platform.windows.RECT
import platform.windows.SW_RESTORE
import platform.windows.SendMessageW
import platform.windows.ShowWindow
import platform.windows.WM_LBUTTONDOWN
import platform.windows.WM_LBUTTONUP
import platform.windows.WM_MOUSEMOVE
import platform.windows.WM_NCHITTEST
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoWindow
import ui.feice.mochi.demo.initialize
import ui.feice.mochi.nativewin.Win32ComposeWindow
import ui.feice.mochi.nativewin.win32ComposeApplication

private fun packed(x: Int, y: Int): Long = ((x and 0xFFFF) or ((y and 0xFFFF) shl 16)).toLong()

internal fun move(hwnd: HWND, at: Offset) {
    PostMessageW(hwnd, WM_MOUSEMOVE.toUInt(), 0u, packed(at.x.roundToInt(), at.y.roundToInt()))
}

internal fun click(hwnd: HWND, at: Offset) {
    val point = packed(at.x.roundToInt(), at.y.roundToInt())
    PostMessageW(hwnd, WM_MOUSEMOVE.toUInt(), 0u, point)
    PostMessageW(hwnd, WM_LBUTTONDOWN.toUInt(), MK_LBUTTON.toULong(), point)
    PostMessageW(hwnd, WM_LBUTTONUP.toUInt(), 0u, point)
}

/** 自检：命中区、红绿灯三个按钮、最大化是否盖住任务栏。 */
internal fun runFrameCheck(outputDirectory: String) {
    DemoLanguage.initialize("zh-CN")
    var failures = 0

    fun check(name: String, passed: Boolean, detail: String = "") {
        println("[frame] ${if (passed) "PASS" else "FAIL"} $name $detail")
        if (!passed) failures++
    }
    win32ComposeApplication(title = "Mochi", size = DpSize(420.dp, 840.dp), integratedTitleBar = true) {
        DemoWindow("button")
        LaunchedEffect(Unit) {
            delay(900)
            val handle = window.hwnd ?: return@LaunchedEffect
            val scale = window.density.density
            val size = window.clientSizePx
            check("client fills window", clientFillsWindow(handle, size.width, size.height))
            check("caption drags", hitTest(handle, size.width / 2, (18 * scale).toInt()) == HTCAPTION)
            check("content is client", hitTest(handle, size.width / 2, size.height / 2) == HTCLIENT)
            check("left edge resizes", hitTest(handle, 1, size.height / 2) == HTLEFT)
            check("corner resizes", hitTest(handle, size.width - 2, size.height - 2) == HTBOTTOMRIGHT)
            val close = checkNotNull(window.boundsOf("关闭")) { "close button not found" }
            check("close button is client", hitTest(handle, close.center.x.toInt(), close.center.y.toInt()) == HTCLIENT)

            move(handle, close.center)
            delay(1200)
            window.captureClientPng("$outputDirectory/frame-hover.png")
            click(handle, checkNotNull(window.boundsOf("最大化")).center)
            delay(900)
            check("green dot maximizes", window.isMaximized)
            check("maximized keeps taskbar", matchesWorkArea(handle))
            window.captureWindowPng("$outputDirectory/frame-maximized.png")
            click(handle, checkNotNull(window.boundsOf("还原")).center)
            delay(900)
            check("green dot restores", !window.isMaximized && window.clientSizePx == size, "${window.clientSizePx}")
            window.captureWindowPng("$outputDirectory/frame-restored.png")
            click(handle, checkNotNull(window.boundsOf("最小化")).center)
            delay(700)
            check("yellow dot minimizes", IsIconic(handle) != 0)
            ShowWindow(handle, SW_RESTORE)
            delay(700)
            println(if (failures == 0) "[frame] ALL PASS" else "[frame] $failures FAILED")
            click(handle, checkNotNull(window.boundsOf("关闭")).center)
            delay(3000)
            println("[frame] FAIL red dot did not close")
            exitProcess(3)
        }
    }
    if (failures > 0) exitProcess(2)
}

private fun hitTest(hwnd: HWND, x: Int, y: Int): Int = memScoped {
    val point = alloc<POINT>().apply {
        this.x = x
        this.y = y
    }
    ClientToScreen(hwnd, point.ptr)
    SendMessageW(hwnd, WM_NCHITTEST.toUInt(), 0u, packed(point.x, point.y)).toInt()
}

private fun clientFillsWindow(hwnd: HWND, width: Int, height: Int): Boolean = memScoped {
    val rect = alloc<RECT>()
    GetWindowRect(hwnd, rect.ptr)
    rect.right - rect.left == width && rect.bottom - rect.top == height
}

private fun matchesWorkArea(hwnd: HWND): Boolean = memScoped {
    val info = alloc<MONITORINFO>().apply { cbSize = sizeOf<MONITORINFO>().toUInt() }
    GetMonitorInfoW(MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST.toUInt()), info.ptr)
    val origin = alloc<POINT>()
    ClientToScreen(hwnd, origin.ptr)
    val client = alloc<RECT>()
    platform.windows.GetClientRect(hwnd, client.ptr)
    val work = info.rcWork
    origin.x == work.left && origin.y == work.top && client.right == work.right - work.left && client.bottom == work.bottom - work.top
}

internal fun Win32ComposeWindow.boundsOf(description: String): Rect? {
    fun find(node: SemanticsNode): Rect? {
        if (node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(description) == true) return node.boundsInWindow
        return node.children.firstNotNullOfOrNull(::find)
    }
    return semanticsOwners.firstNotNullOfOrNull { find(it.unmergedRootSemanticsNode) }
}
