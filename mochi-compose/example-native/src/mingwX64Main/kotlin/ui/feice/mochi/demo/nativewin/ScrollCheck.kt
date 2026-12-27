// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlin.native.runtime.NativeRuntimeApi::class, kotlin.ExperimentalStdlibApi::class)

package ui.feice.mochi.demo.nativewin

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.native.runtime.GC
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.coroutines.delay
import platform.posix.getenv
import platform.windows.ClientToScreen
import platform.windows.HWND
import platform.windows.POINT
import platform.windows.PostMessageW
import platform.windows.WM_MOUSEWHEEL
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoWindow
import ui.feice.mochi.demo.initialize
import ui.feice.mochi.nativewin.Win32FrameTimings
import ui.feice.mochi.nativewin.Win32MonotonicClock
import ui.feice.mochi.nativewin.win32ComposeApplication

private fun wheel(hwnd: HWND, at: Offset, notches: Int) = memScoped {
    val point = alloc<POINT>().apply {
        x = at.x.toInt()
        y = at.y.toInt()
    }
    ClientToScreen(hwnd, point.ptr)
    val position = ((point.x and 0xFFFF) or ((point.y and 0xFFFF) shl 16)).toLong()
    PostMessageW(hwnd, WM_MOUSEWHEEL.toUInt(), ((notches * 120) shl 16).toUInt().toULong(), position)
}

private fun List<Long>.millis(part: Double): String {
    if (isEmpty()) return "-"
    val value = sorted()[((size - 1) * part).toInt()] / 10_000
    return "${value / 100}.${(value % 100).toString().padStart(2, '0')}"
}

/** `MOCHI_NATIVE_CHECK_SIZE=420x680` 换一个窗口大小量。 */
private fun checkSize(): DpSize {
    val size = getenv("MOCHI_NATIVE_CHECK_SIZE")?.toKString()?.split('x')?.mapNotNull { it.toIntOrNull() }.orEmpty()
    return if (size.size == 2) DpSize(size[0].dp, size[1].dp) else DpSize(1000.dp, 760.dp)
}

/** 自检：连续滚动几张代表页，打印每帧耗时分布。 */
internal fun runScrollCheck(outputDirectory: String) {
    DemoLanguage.initialize("zh-CN")
    var route by mutableStateOf("home")
    val frames = ArrayList<Win32FrameTimings>()
    var recording = false
    win32ComposeApplication(
        title = "Mochi",
        size = checkSize(),
        integratedTitleBar = true,
        onAfterFrame = { _, scope -> if (recording) frames += scope.window.lastFrameTimings },
    ) {
        key(route) { DemoWindow(route) }
        LaunchedEffect(Unit) {
            delay(500)
            for (page in listOf("home", "theme/Appearance", "list", "icons", "button", "blur-fx")) {
                route = page
                delay(900)
                val hwnd = window.hwnd ?: return@LaunchedEffect
                val at = Offset(window.clientSizePx.width * 0.6f, window.clientSizePx.height * 0.6f)
                frames.clear()
                val collections = GC.lastGCInfo?.epoch ?: 0L
                recording = true
                val started = Win32MonotonicClock.nanoTime()
                var downFrames = 0
                for (direction in listOf(-1, 1)) {
                    repeat(16) {
                        wheel(hwnd, at, direction)
                        delay(60)
                    }
                    if (direction < 0) downFrames = frames.size
                    if (direction < 0) window.captureClientPng("$outputDirectory/scroll-${page.replace('/', '-')}.png")
                }
                recording = false
                val seconds = (Win32MonotonicClock.nanoTime() - started) / 1_000_000_000.0
                val info = GC.lastGCInfo
                val pause = info?.let { (it.firstPauseEndTimeNs - it.firstPauseRequestTimeNs) / 1000 } ?: 0L
                // 连续出帧时两帧上屏的间隔；停顿后重新开始的那一段不算。
                val gaps = frames.zipWithNext { a, b -> b.endNanos - a.endNanos }.filter { it < 50_000_000 }
                val missed = gaps.count { it > 10_400_000 }
                val missedDown = gaps.take(downFrames).count { it > 10_400_000 }
                println(
                    "[scroll] $page fps=${(frames.size / seconds).toInt()} " +
                        "draw=${frames.map { it.drawNanos }.millis(0.5)}/${frames.map { it.drawNanos }.millis(0.95)} " +
                        "submit=${frames.map { it.submitNanos }.millis(0.5)}/${frames.map { it.submitNanos }.millis(0.95)} " +
                        "present=${frames.map { it.presentNanos }.millis(0.5)}/${frames.map { it.presentNanos }.millis(0.95)} " +
                        "gap=${gaps.millis(0.5)}/${gaps.millis(0.95)}/${gaps.millis(0.99)} missed=$missed(down $missedDown)/${gaps.size} " +
                        "work max=${frames.map {
                            it.workNanos
                        }.millis(1.0)} over8ms=${frames.count { it.workNanos > 8_000_000 }}/${frames.size} " +
                        "gc=${(info?.epoch ?: 0L) - collections} pause=${pause}us",
                )
            }
            window.requestClose()
        }
    }
}
