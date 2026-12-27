// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativewin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.system.exitProcess
import kotlinx.coroutines.delay
import platform.windows.SWP_NOACTIVATE
import platform.windows.SWP_NOZORDER
import platform.windows.SetWindowPos
import ui.feice.mochi.nativewin.win32ComposeApplication

/** 自检：每一行画成自己的行号，截取合成后的窗口，比对看到的行与鼠标点到的行。 */
internal fun runPointerCheck(outputDirectory: String) {
    var pointer = Offset.Zero
    var failures = 0
    win32ComposeApplication(title = "Mochi", size = DpSize(420.dp, 600.dp), integratedTitleBar = true) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) pointer = awaitPointerEvent().changes.first().position
                }
            },
        ) {
            for (y in 0 until size.height.toInt()) {
                drawRect(Color(y and 0xFF, y shr 8, 0x80), Offset(0f, y.toFloat()), Size(size.width, 1f))
            }
        }
        LaunchedEffect(Unit) {
            suspend fun probe(label: String) {
                delay(600)
                val hwnd = window.hwnd ?: return
                val shot = window.captureWindowPixels() ?: return
                for (part in listOf(0.1f, 0.5f, 0.95f)) {
                    val x = shot.width / 2
                    val y = (shot.height * part).toInt()
                    val i = (y * shot.width + x) * 4
                    val seen = ((shot.bgra[i + 1].toInt() and 0xFF) shl 8) or (shot.bgra[i + 2].toInt() and 0xFF)
                    move(hwnd, Offset(x.toFloat(), y.toFloat()))
                    delay(80)
                    val ok = abs(pointer.y - seen) <= 2f
                    if (!ok) failures++
                    println("[pointer] ${if (ok) "PASS" else "FAIL"} $label size=${window.clientSizePx} y=$y seen=$seen hit=${pointer.y}")
                }
            }
            fun size(w: Int, h: Int) = SetWindowPos(window.hwnd, null, 160, 40, w, h, (SWP_NOZORDER or SWP_NOACTIVATE).toUInt())
            probe("start")
            size(640, 900)
            probe("larger")
            size(430, 560)
            probe("smaller")
            window.toggleMaximize()
            probe("maximized")
            window.toggleMaximize()
            probe("restored")
            repeat(12) { size(440 + it * 13, 600 + it * 17) }
            probe("live resize")
            window.captureWindowPng("$outputDirectory/pointer.png")
            println(if (failures == 0) "[pointer] ALL PASS" else "[pointer] $failures FAILED")
            window.requestClose()
        }
    }
    if (failures > 0) exitProcess(2)
}
