// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.demo.nativewin

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.system.exitProcess
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.wcstr
import platform.windows.HWND
import platform.windows.ImmGetContext
import platform.windows.ImmNotifyIME
import platform.windows.ImmReleaseContext
import platform.windows.ImmSetCompositionStringW
import platform.windows.PostMessageW
import platform.windows.WM_CHAR
import platform.windows.WM_KEYDOWN
import platform.windows.WM_KEYUP
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.nativewin.Win32MonotonicClock
import ui.feice.mochi.nativewin.win32ComposeApplication
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController

private const val SCS_SETSTR = 0x9u
private const val NI_COMPOSITIONSTR = 0x15u
private const val CPS_COMPLETE = 0x1u

/** 阶段 4 自检：字符、代理对、退格，以及经系统输入法上下文写入的组字与上屏。 */
internal fun runImeCheck(outDir: String) {
    var text by mutableStateOf("")
    var field = Offset.Zero
    val failures = mutableListOf<String>()
    var imeAccepted = false
    var step = 0
    var entered = 0L

    win32ComposeApplication(
        title = "Mochi 输入",
        size = DpSize(440.dp, 360.dp),
        onAfterFrame = { frame, scope ->
            val hwnd = scope.hwnd
            val now = Win32MonotonicClock.nanoTime() / 1_000_000L
            if (entered == 0L) entered = now

            fun stage(name: String, ok: () -> Boolean, next: (HWND) -> Unit) {
                if (now - entered < 500L || hwnd == null) return
                val passed = ok()
                println("[stage4] ${if (passed) "PASS" else "FAIL"} $name: \"$text\"")
                if (!passed) failures += name
                scope.captureWindowPng("$outDir/stage4-$step-$name.png")
                step++
                entered = Win32MonotonicClock.nanoTime() / 1_000_000L
                next(hwnd)
            }

            if (frame > 3) {
                when (step) {
                    0 -> stage("empty", { field != Offset.Zero }) { click(it, field) }
                    1 -> stage("focus", { text.isEmpty() }) { w -> "ab麻薯\uD83C\uDF61".forEach { typeChar(w, it) } }
                    2 -> stage("typed", { text == "ab麻薯\uD83C\uDF61" }) { w -> repeat(2) { pressKey(w, 0x08) } }
                    3 -> stage("backspace", { text == "ab麻" }) { imeAccepted = setComposition(it, "nihao") }
                    4 -> stage("composing", { !imeAccepted || text == "ab麻nihao" }) { if (imeAccepted) complete(it) }
                    5 -> stage("committed", { !imeAccepted || text == "ab麻nihao" }) { scope.requestClose() }
                }
            }
        },
    ) {
        LaunchedEffect(Unit) { while (true) withFrameNanos { } }
        MochiTheme(controller = remember { ThemeController(ColorSchemeMode.Light) }) {
            MochiLargeTitleScaffold(title = "输入") {
                MochiTextField(
                    text,
                    { text = it },
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .onGloballyPositioned { field = it.boundsInWindow().center },
                    placeholder = "写点什么",
                )
            }
        }
    }
    println("[stage4] system input method context accepted composition: $imeAccepted")
    println("[stage4] ${if (failures.isEmpty() && step == 6) "ALL PASS" else "FAILED $failures step=$step"}")
    if (failures.isNotEmpty() || step != 6) exitProcess(2)
}

private fun typeChar(hwnd: HWND, unit: Char) {
    PostMessageW(hwnd, WM_CHAR.toUInt(), unit.code.toULong(), 1L)
}

private fun pressKey(hwnd: HWND, vk: Int) {
    PostMessageW(hwnd, WM_KEYDOWN.toUInt(), vk.toULong(), 1L)
    PostMessageW(hwnd, WM_KEYUP.toUInt(), vk.toULong(), 0xC0000001L)
}

private fun setComposition(hwnd: HWND, value: String): Boolean {
    val context = ImmGetContext(hwnd) ?: return false
    return try {
        memScoped {
            ImmSetCompositionStringW(context, SCS_SETSTR, value.wcstr.ptr, (value.length * 2).toUInt(), null, 0u) != 0
        }
    } finally {
        ImmReleaseContext(hwnd, context)
    }
}

private fun complete(hwnd: HWND) {
    val context = ImmGetContext(hwnd) ?: return
    ImmNotifyIME(context, NI_COMPOSITIONSTR, CPS_COMPLETE, 0u)
    ImmReleaseContext(hwnd, context)
}
