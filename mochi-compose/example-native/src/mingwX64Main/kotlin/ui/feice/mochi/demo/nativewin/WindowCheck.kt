// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.demo.nativewin

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.system.exitProcess
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toLong
import platform.windows.ClientToScreen
import platform.windows.HWND
import platform.windows.POINT
import platform.windows.PostMessageW
import platform.windows.RECT
import platform.windows.SWP_NOACTIVATE
import platform.windows.SWP_NOMOVE
import platform.windows.SWP_NOZORDER
import platform.windows.SendMessageW
import platform.windows.SetWindowPos
import platform.windows.WM_KEYDOWN
import platform.windows.WM_KEYUP
import platform.windows.WM_MOUSEWHEEL
import ui.feice.mochi.nativewin.Win32WindowScope
import ui.feice.mochi.nativewin.win32ComposeApplication

private const val WM_DPICHANGED = 0x02E0u

/** 阶段 2 自检：真实 Win32 消息驱动滚轮、按键、缩放与 DPI 变化，每项都有断言并截图。 */
internal fun runWindowCheck(outDir: String) {
    val list = LazyListState()
    val keys = mutableListOf<Key>()
    val failures = mutableListOf<String>()
    var step = 0
    var waited = 0

    fun check(name: String, ok: Boolean, detail: String) {
        println("[stage2] ${if (ok) "PASS" else "FAIL"} $name: $detail")
        if (!ok) failures += name
    }

    /** 条件满足就进入下一步；等太久记为失败并继续，不会卡死。 */
    fun advanceWhen(name: String, ok: Boolean, detail: String): Boolean {
        if (!ok && waited++ < 150) return false
        check(name, ok, detail)
        waited = 0
        step++
        return true
    }

    var sizeBefore = IntSize.Zero
    win32ComposeApplication(
        title = "Mochi Native 自检",
        size = DpSize(560.dp, 520.dp),
        onAfterFrame = { frame, scope ->
            val hwnd = scope.hwnd
            if (hwnd != null && frame > 3) {
                when (step) {
                    0 -> {
                        println("[stage2] renderer ${scope.rendererDescription}, dpi ${scope.dpi}, client ${scope.clientSizePx}")
                        scope.captureWindowPng("$outDir/stage2-fonts.png")
                        step++
                        postWheel(hwnd, scope, clicks = -3)
                    }

                    1 -> if (advanceWhen("wheel", list.offsetPx() > 0, "向下滚 3 格，列表到第 ${list.firstVisibleItemIndex} 行")) {
                        for (vk in longArrayOf(0x28, 0x41, 0x0D)) {
                            PostMessageW(hwnd, WM_KEYDOWN.toUInt(), vk.toULong(), 1L)
                            PostMessageW(hwnd, WM_KEYUP.toUInt(), vk.toULong(), 0xC0000001L)
                        }
                    }

                    2 -> if (advanceWhen("keys", keys == listOf(Key.DirectionDown, Key.A, Key.Enter), "收到 $keys")) {
                        sizeBefore = scope.clientSizePx
                        SetWindowPos(hwnd, null, 0, 0, 1000, 760, (SWP_NOMOVE or SWP_NOZORDER or SWP_NOACTIVATE).toUInt())
                    }

                    3 -> if (advanceWhen("resize", scope.clientSizePx != sizeBefore, "$sizeBefore 变为 ${scope.clientSizePx}")) {
                        scope.captureWindowPng("$outDir/stage2-resized.png")
                        sendDpi(hwnd, 144, 1200, 900)
                    }

                    4 -> if (advanceWhen(
                            "dpi",
                            scope.dpi == 144 && scope.density.density == 1.5f,
                            "dpi ${scope.dpi}，density ${scope.density.density}，client ${scope.clientSizePx}",
                        )
                    ) {
                        scope.captureWindowPng("$outDir/stage2-dpi144.png")
                        scope.requestClose()
                    }
                }
            }
        },
    ) {
        // 让画面持续出帧，自检步骤才会被推进。
        LaunchedEffect(Unit) {
            while (true) androidx.compose.runtime.withFrameNanos { }
        }
        Stage2Screen(list) { keys += it }
    }
    println("[stage2] ${if (failures.isEmpty() && step == 5) "ALL PASS" else "FAILED $failures step=$step"}")
    if (failures.isNotEmpty() || step != 5) exitProcess(2)
}

private fun LazyListState.offsetPx(): Int = firstVisibleItemIndex * 1000 + firstVisibleItemScrollOffset

private fun postWheel(hwnd: HWND, scope: Win32WindowScope, clicks: Int) = memScoped {
    val pt = alloc<POINT>().apply {
        x = scope.clientSizePx.width / 2
        y = scope.clientSizePx.height - 40
    }
    ClientToScreen(hwnd, pt.ptr)
    val wParam = ((clicks * 120) and 0xFFFF).toULong() shl 16
    val lParam = ((pt.x and 0xFFFF) or ((pt.y and 0xFFFF) shl 16)).toLong()
    PostMessageW(hwnd, WM_MOUSEWHEEL.toUInt(), wParam, lParam)
}

private fun sendDpi(hwnd: HWND, dpi: Int, width: Int, height: Int) = memScoped {
    val rect = alloc<RECT>().apply {
        left = 80
        top = 60
        right = 80 + width
        bottom = 60 + height
    }
    SendMessageW(hwnd, WM_DPICHANGED, (dpi or (dpi shl 16)).toULong(), rect.ptr.toLong())
}

@Composable
private fun Stage2Screen(list: LazyListState, onKey: (Key) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F6F8))
            .onKeyEvent {
                if (it.type == KeyEventType.KeyDown && !it.isCtrlPressed) onKey(it.key)
                true
            }
            .focusRequester(focus)
            .focusable()
            .padding(24.dp),
    ) {
        for ((name, weight) in listOf(
            "Normal" to FontWeight.Normal,
            "Medium" to FontWeight.Medium,
            "SemiBold" to FontWeight.SemiBold,
            "Bold" to FontWeight.Bold,
        )) {
            BasicText(
                "$name 微软雅黑粗体对照，麻薯设置 0123",
                style = TextStyle(color = Color(0xFF14171F), fontSize = 19.sp, fontWeight = weight),
            )
        }
        LazyColumn(Modifier.padding(top = 16.dp).fillMaxWidth().weight(1f), state = list) {
            items(200) { index ->
                BasicText(
                    "第 ${index + 1} 行",
                    modifier = Modifier.fillMaxWidth().height(36.dp).padding(8.dp),
                    style = TextStyle(color = Color(0xFF4A5160), fontSize = 14.sp),
                )
            }
        }
    }
}
