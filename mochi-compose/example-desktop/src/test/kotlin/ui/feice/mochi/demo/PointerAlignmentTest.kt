// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.window.MochiDesktopWindowFrame

/** 画面每一行用自己的行号上色，再往真实窗口投鼠标消息：看到哪一行，就必须点到哪一行。 */
class PointerAlignmentTest {
    @Suppress("ktlint:standard:function-naming")
    interface User32 : StdCallLibrary {
        fun GetWindowRect(hwnd: Pointer, rect: IntArray): Boolean
        fun SetWindowPos(hwnd: Pointer, after: Pointer?, x: Int, y: Int, cx: Int, cy: Int, flags: Int): Boolean
        fun PostMessageW(hwnd: Pointer, msg: Int, wParam: Long, lParam: Long): Boolean
        fun SendMessageW(hwnd: Pointer, msg: Int, wParam: Long, lParam: Pointer): Long
        fun EnumChildWindows(parent: Pointer, callback: DesktopExperience21Test.EnumChildCallback, lParam: Long): Boolean
        fun GetDC(hwnd: Pointer?): Pointer?
        fun ReleaseDC(hwnd: Pointer?, dc: Pointer): Int
        fun PrintWindow(hwnd: Pointer, dc: Pointer, flags: Int): Boolean
        fun GetDpiForWindow(hwnd: Pointer): Int
        fun GetWindowLongPtrW(hwnd: Pointer, index: Int): Long
    }

    @Suppress("ktlint:standard:function-naming")
    interface Gdi32 : StdCallLibrary {
        fun CreateCompatibleDC(dc: Pointer?): Pointer?
        fun CreateDIBSection(dc: Pointer?, info: Pointer, usage: Int, bits: Array<Pointer?>, section: Pointer?, offset: Int): Pointer?
        fun SelectObject(dc: Pointer, obj: Pointer): Pointer?
        fun DeleteObject(obj: Pointer): Boolean
        fun DeleteDC(dc: Pointer): Boolean
    }

    private val user32 by lazy { Native.load("user32", User32::class.java, W32APIOptions.DEFAULT_OPTIONS) }
    private val gdi32 by lazy { Native.load("gdi32", Gdi32::class.java, W32APIOptions.DEFAULT_OPTIONS) }

    private fun rect(hwnd: Pointer) = IntArray(4).also { user32.GetWindowRect(hwnd, it) }

    /** 取窗口合成后的一个像素，返回 0xRRGGBB。 */
    private fun pixels(hwnd: Pointer): (Int, Int) -> Int {
        val r = rect(hwnd)
        val w = r[2] - r[0]
        val h = r[3] - r[1]
        val screen = checkNotNull(user32.GetDC(null))
        val dc = checkNotNull(gdi32.CreateCompatibleDC(screen))
        val info = Memory(44).apply {
            clear()
            setInt(0, 40)
            setInt(4, w)
            setInt(8, -h)
            setShort(12, 1)
            setShort(14, 32)
        }
        val bits = arrayOfNulls<Pointer>(1)
        val bitmap = checkNotNull(gdi32.CreateDIBSection(dc, info, 0, bits, null, 0))
        val old = gdi32.SelectObject(dc, bitmap)
        user32.PrintWindow(hwnd, dc, 2)
        val data = checkNotNull(bits[0]).getIntArray(0, w * h)
        old?.let { gdi32.SelectObject(dc, it) }
        gdi32.DeleteObject(bitmap)
        gdi32.DeleteDC(dc)
        user32.ReleaseDC(null, screen)
        return { x, y -> data[y * w + x] and 0xFFFFFF }
    }

    @Test
    fun pressedRowMatchesVisibleRow() {
        assumeTrue(Platform.isWindows() && Platform.is64Bit())
        assumeFalse(GraphicsEnvironment.isHeadless())
        lateinit var window: ComposeWindow
        lateinit var state: WindowState
        var origin = Offset.Zero
        val pointer = AtomicReference(Offset.Unspecified)
        val report = StringBuilder()
        var worst = 0f
        SwingUtilities.invokeAndWait {
            window = ComposeWindow()
            window.isUndecorated = true
            window.setSize(420, 600)
            window.setLocation(160, 60)
            state = WindowState(size = DpSize(420.dp, 600.dp))
            window.setContent {
                MochiTheme(systemBarAppearance = false) {
                    MochiDesktopWindowFrame(window, state, onCloseRequest = {}, title = "Mochi", minimumSize = Dimension(320, 400)) {
                        Canvas(
                            Modifier
                                .fillMaxSize()
                                .onGloballyPositioned { origin = it.positionInWindow() }
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) pointer.set(awaitPointerEvent().changes.first().position + origin)
                                    }
                                },
                        ) {
                            val top = origin.y.toInt()
                            for (y in 0 until size.height.toInt()) {
                                val row = y + top
                                drawRect(Color(row and 0xFF, row shr 8, 0x80), Offset(0f, y.toFloat()), Size(size.width, 1f))
                            }
                        }
                    }
                }
            }
            window.isVisible = true
        }
        try {
            val hwnd = checkNotNull(Native.getWindowPointer(window))

            fun probe(label: String) {
                Thread.sleep(700)
                var canvas: Pointer? = null
                user32.EnumChildWindows(
                    hwnd,
                    object : DesktopExperience21Test.EnumChildCallback {
                        override fun callback(hwnd: Pointer, lParam: Long): Boolean {
                            canvas = hwnd
                            return true
                        }
                    },
                    0L,
                )
                val child = canvas ?: hwnd
                val frame = rect(hwnd)
                val at = rect(child)
                val pixel = pixels(hwnd)
                val height = frame[3] - frame[1]
                report.append("$label frame=${frame.toList()} canvas=${at.toList()} dpi=${user32.GetDpiForWindow(hwnd)}\n")
                for (part in listOf(0.2f, 0.5f, 0.95f)) {
                    val x = (frame[2] - frame[0]) / 2
                    val y = (height * part).toInt()
                    val color = pixel(x, y)
                    val seen = ((color shr 8 and 0xFF) shl 8) or (color shr 16 and 0xFF)
                    // AWT 取的是消息自带的屏幕位置，投递的鼠标消息以 lParam 作为该位置，所以这里填屏幕坐标。
                    user32.PostMessageW(child, 0x0200, 0L, (((y + frame[1]) shl 16) or ((x + frame[0]) and 0xFFFF)).toLong())
                    // 第一条消息只会触发进入，位置要等下一条
                    for (attempt in 0 until 10) {
                        Thread.sleep(60)
                        if (abs(pointer.get().y - seen) <= 3f) break
                        user32.PostMessageW(child, 0x0200, 0L, (((y + frame[1]) shl 16) or ((x + 1 + frame[0]) and 0xFFFF)).toLong())
                    }
                    val delta = pointer.get().y - seen
                    worst = maxOf(worst, abs(delta))
                    report.append("  y=$y seen=$seen hit=${pointer.get().y} delta=$delta blue=${color and 0xFF}\n")
                }
            }

            fun size(w: Int, h: Int) = user32.SetWindowPos(hwnd, null, 160, 40, w, h, 0x0014)
            probe("start")
            size(640, 900)
            probe("larger")
            size(430, 560)
            probe("smaller")
            user32.PostMessageW(hwnd, 0x0112, 0xF030L, 0L)
            probe("maximized")
            user32.PostMessageW(hwnd, 0x0112, 0xF120L, 0L)
            probe("restored")
            repeat(4) { round ->
                repeat(12) { size(440 + it * 13, 600 + it * 17) }
                probe("grow $round")
                repeat(12) { size(700 - it * 13, 820 - it * 17) }
                probe("shrink $round")
            }
            for (dpi in listOf(144, 192, 120, 96)) {
                val r = Memory(16).apply { write(0, intArrayOf(160, 40, 160 + 420 * dpi / 96, 40 + 560 * dpi / 96), 0, 4) }
                user32.SendMessageW(hwnd, 0x02E0, (dpi.toLong() shl 16) or dpi.toLong(), r)
                probe("dpi $dpi")
            }
        } finally {
            SwingUtilities.invokeAndWait { window.dispose() }
        }
        println(report)
        assertTrue("点击行与看到的行最多差 3 像素（AWT 按逻辑像素取整）：\n$report", worst <= 3f)
    }
}
