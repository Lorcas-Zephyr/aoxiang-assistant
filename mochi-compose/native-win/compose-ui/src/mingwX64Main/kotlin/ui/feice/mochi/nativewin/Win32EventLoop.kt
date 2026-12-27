// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.nativewin

import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import platform.windows.DispatchMessageW
import platform.windows.HWND
import platform.windows.MSG
import platform.windows.MsgWaitForMultipleObjects
import platform.windows.PM_REMOVE
import platform.windows.PeekMessageW
import platform.windows.PostQuitMessage
import platform.windows.QS_ALLINPUT
import platform.windows.TranslateMessage
import platform.windows.WM_APP
import platform.windows.WM_QUIT

/** 线程内投递给窗口、要求真正销毁它的消息（绕过 hideOnClose）。 */
internal val WM_APP_DESTROY: UInt = (WM_APP + 2).toUInt()

/**
 * 同一线程上所有原生窗口共用的消息循环。
 *
 * 单窗口应用直接用 [Win32ComposeWindow.run]；多窗口应用先对每个窗口调用 [Win32ComposeWindow.open]，
 * 再调用一次 [run]。循环会把本线程全部窗口的消息分发出去（包括应用自己用 Win32 创建的窗口），
 * 每轮给有变化的 Compose 窗口出帧，空闲时阻塞等待，CPU 占用为 0。
 */
object Win32EventLoop {
    private val windows = mutableListOf<Win32ComposeWindow>()

    /**
     * 每轮分发线程消息之前调用；返回 true 表示这条消息已被消费，不再分发。
     * 适合处理没有目标窗口的线程消息（如 `RegisterHotKey` 的 `WM_HOTKEY`）。
     */
    var threadMessageHook: ((msg: UInt, wParam: ULong, lParam: Long) -> Boolean)? = null

    /**
     * 每轮循环调用一次，用于不属于任何 Compose 窗口的逐帧工作（游戏循环、自绘动画、外部渲染器）。
     * 返回距下次需要调用还有多少毫秒：0 表示尽快再调，[Long.MAX_VALUE] 表示有消息再说。
     *
     * ```kotlin
     * Win32EventLoop.frameHook = {
     *     game.tick()
     *     if (game.isAnimating) 0L else Long.MAX_VALUE
     * }
     * ```
     */
    var frameHook: (() -> Long)? = null

    /** 当前还开着的 Compose 窗口。 */
    val openWindows: List<Win32ComposeWindow> get() = windows.toList()

    internal fun register(window: Win32ComposeWindow) {
        if (window !in windows) windows += window
    }

    internal fun unregister(window: Win32ComposeWindow) {
        windows -= window
    }

    internal fun anyOtherHwnd(except: Win32ComposeWindow): HWND? = windows.firstOrNull { it !== except && it.isOpenAndAlive }?.hwnd

    /** 结束消息循环（所有窗口随之停止出帧，进程可在 [run] 返回后退出）。 */
    fun quit() = PostQuitMessage(0)

    /**
     * 运行消息循环，直到收到 `WM_QUIT`，或者 [exitWhenNoWindows] 为 true 且所有 Compose 窗口都已销毁。
     */
    fun run(dispatcher: Win32MainDispatcher, exitWhenNoWindows: Boolean = true) {
        memScoped {
            val msg = alloc<MSG>()
            var quit = false
            while (!quit) {
                while (PeekMessageW(msg.ptr, null, 0u, 0u, PM_REMOVE.toUInt()) != 0) {
                    if (msg.message == WM_QUIT.toUInt()) {
                        quit = true
                        break
                    }
                    if (msg.hwnd == null && threadMessageHook?.invoke(msg.message, msg.wParam, msg.lParam) == true) continue
                    TranslateMessage(msg.ptr)
                    DispatchMessageW(msg.ptr)
                }
                if (quit) break

                val nextTimerMs = dispatcher.drainPending()
                for (window in windows.toList()) window.serviceFrame()
                val hookMs = frameHook?.invoke() ?: Long.MAX_VALUE
                if (exitWhenNoWindows && windows.isEmpty()) break

                val nextMs = minOf(nextTimerMs, hookMs)
                var waitMs: UInt = if (nextMs == Long.MAX_VALUE) 0xFFFFFFFFu else nextMs.coerceIn(0L, 60_000L).toUInt()
                for (window in windows) {
                    window.desiredWaitMs()?.let { if (it < waitMs) waitMs = it }
                }
                if (waitMs > 0u) {
                    // 界面里常驻的小定时器会让等待提前返回，所以空闲按上一帧的时间算，不看这次等待有没有超时。
                    val now = Win32MonotonicClock.nanoTime()
                    for (window in windows) {
                        val trim = window.idleTrimWaitMs(now)
                        if (trim < waitMs) waitMs = trim
                    }
                    MsgWaitForMultipleObjects(0u, null, 0, waitMs, QS_ALLINPUT.toUInt())
                }
            }
        }
        // 循环结束时还没销毁的窗口（比如隐藏着的）在这里统一释放资源。
        for (window in windows.toList()) window.disposeIfAbandoned()
        windows.clear()
    }
}
