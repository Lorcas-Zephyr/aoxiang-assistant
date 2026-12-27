// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativewin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.coroutines.delay
import platform.windows.ClientToScreen
import platform.windows.HWND
import platform.windows.MK_LBUTTON
import platform.windows.POINT
import platform.windows.PostMessageW
import platform.windows.WM_LBUTTONDOWN
import platform.windows.WM_LBUTTONUP
import platform.windows.WM_MOUSEHWHEEL
import platform.windows.WM_MOUSEMOVE
import platform.windows.WM_MOUSEWHEEL
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoWindow
import ui.feice.mochi.demo.initialize
import ui.feice.mochi.nativewin.Win32ComposeWindow
import ui.feice.mochi.nativewin.Win32FrameTimings
import ui.feice.mochi.nativewin.win32ComposeApplication

private fun point(at: Offset): Long = ((at.x.roundToInt() and 0xFFFF) or ((at.y.roundToInt() and 0xFFFF) shl 16)).toLong()

private fun wheel(hwnd: HWND, message: Int, at: Offset, notches: Int) = memScoped {
    val screen = alloc<POINT>().apply {
        x = at.x.roundToInt()
        y = at.y.roundToInt()
    }
    ClientToScreen(hwnd, screen.ptr)
    val position = ((screen.x and 0xFFFF) or ((screen.y and 0xFFFF) shl 16)).toLong()
    PostMessageW(hwnd, message.toUInt(), ((notches * 120) shl 16).toUInt().toULong(), position)
}

private fun Win32ComposeWindow.nodes(): List<SemanticsNode> {
    fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
    return semanticsOwners.flatMap { all(it.unmergedRootSemanticsNode) }
}

private fun Win32ComposeWindow.textBounds(text: String): Rect? = nodes().firstOrNull { node ->
    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
}?.boundsInWindow

/** 页面里最宽的横向滚动区。 */
private fun Win32ComposeWindow.sidewaysScroller(): SemanticsNode? = nodes()
    .filter { node -> node.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)?.let { it.maxValue() > 0f } == true }
    .maxByOrNull { it.boundsInWindow.width }

private fun SemanticsNode.sidewaysPosition(): Float = config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)?.value?.invoke() ?: 0f

private fun List<Long>.millis(part: Double): String {
    if (isEmpty()) return "-"
    return (sorted()[((size - 1) * part).toInt()] / 10_000 / 100f).toString()
}

/** 自检：移动和缩放时的文字、共享元素转场的每帧耗时、鼠标横向滚动和拖动。 */
internal fun runMotionCheck(outputDirectory: String) {
    DemoLanguage.initialize("zh-CN")
    var failures = 0
    var route by mutableStateOf("text")
    var shift by mutableFloatStateOf(0f)
    var zoom by mutableFloatStateOf(1f)
    val frames = ArrayList<Win32FrameTimings>()
    win32ComposeApplication(
        title = "Mochi",
        size = DpSize(1000.dp, 760.dp),
        integratedTitleBar = true,
        onAfterFrame = { _, scope -> frames += scope.window.lastFrameTimings },
    ) {
        if (route == "text") {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                Box(
                    Modifier.offset(40.dp, 40.dp).graphicsLayer {
                        translationY = shift
                        scaleX = zoom
                        scaleY = zoom
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
                ) { BasicText("组件 Mochi 按钮与选择", style = TextStyle(fontSize = 13.sp)) }
            }
        } else if (route == "row") {
            Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                repeat(40) { BasicText("项目 $it", Modifier.padding(24.dp)) }
            }
        } else {
            key(route) { DemoWindow(route) }
        }
        LaunchedEffect(Unit) {
            delay(500)
            for (step in 0..10) {
                shift = step / 10f
                delay(40)
                window.captureClientPng("$outputDirectory/shift-$step.png")
            }
            shift = 0f
            for (step in 0..12) {
                zoom = 1f + step * 0.004f
                delay(40)
                window.captureClientPng("$outputDirectory/zoom-$step.png")
            }
            val hwnd = window.hwnd ?: return@LaunchedEffect
            route = "home"
            delay(1500)
            for (round in 1..4) {
                for (opening in listOf(true, false)) {
                    val target = if (opening) window.textBounds("步进器与数量") else window.boundsOf("返回")
                    if (target == null) {
                        println("[motion] FAIL target missing, opening=$opening")
                        exitProcess(2)
                    }
                    frames.clear()
                    click(hwnd, target.center)
                    delay(140)
                    if (round == 2) window.captureClientPng("$outputDirectory/shared-${if (opening) "open" else "close"}.png")
                    delay(760)
                    val work = frames.map { it.workNanos }
                    val gaps = frames.zipWithNext { a, b -> b.endNanos - a.endNanos }.filter { it < 200_000_000 }
                    println(
                        "[motion] ${if (opening) "open " else "close"} #$round frames=${frames.size} " +
                            "draw=${frames.map { it.drawNanos }.millis(0.5)}/${frames.map { it.drawNanos }.millis(0.95)} " +
                            "submit=${frames.map { it.submitNanos }.millis(0.5)}/${frames.map { it.submitNanos }.millis(0.95)} " +
                            "work=${work.millis(0.5)}/${work.millis(0.95)}/${work.millis(1.0)} " +
                            "gap=${gaps.millis(0.5)}/${gaps.millis(0.95)}/${gaps.millis(1.0)}",
                    )
                }
            }
            for (page in listOf("carousel", "chip", "mask")) {
                route = page
                delay(1200)
                val scroller = window.sidewaysScroller()
                if (scroller == null) {
                    println("[motion] SKIP $page has nothing to scroll sideways")
                    continue
                }
                val bounds = scroller.boundsInWindow
                val start = Offset(bounds.right - bounds.width * 0.25f, bounds.center.y)
                val before = scroller.sidewaysPosition()
                PostMessageW(hwnd, WM_MOUSEMOVE.toUInt(), 0u, point(start))
                PostMessageW(hwnd, WM_LBUTTONDOWN.toUInt(), MK_LBUTTON.toULong(), point(start))
                repeat(12) {
                    delay(12)
                    val at = start - Offset(bounds.width * 0.035f * (it + 1), 0f)
                    PostMessageW(hwnd, WM_MOUSEMOVE.toUInt(), MK_LBUTTON.toULong(), point(at))
                }
                PostMessageW(hwnd, WM_LBUTTONUP.toUInt(), 0u, point(start - Offset(bounds.width * 0.42f, 0f)))
                delay(1200)
                val dragged = scroller.sidewaysPosition()
                wheel(hwnd, WM_MOUSEHWHEEL, start, -1)
                delay(1200)
                val wheeled = scroller.sidewaysPosition()
                val passed = dragged > before + 10f && wheeled < dragged - 10f
                if (!passed) failures++
                println("[motion] ${if (passed) "PASS" else "FAIL"} $page start=$before dragged=$dragged wheeled=$wheeled")
                window.captureClientPng("$outputDirectory/sideways-$page.png")
            }
            // 没有竖向内容时，普通滚轮也能滚横排
            route = "row"
            delay(500)
            val row = checkNotNull(window.sidewaysScroller())
            wheel(hwnd, WM_MOUSEWHEEL, row.boundsInWindow.center, -2)
            delay(800)
            val rolled = row.sidewaysPosition() > 10f
            if (!rolled) failures++
            println("[motion] ${if (rolled) "PASS" else "FAIL"} plain wheel over a row, at=${row.sidewaysPosition()}")
            window.requestClose()
        }
    }
    if (failures > 0) exitProcess(2)
}
