// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import com.sun.jna.Callback
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.awt.BasicStroke
import java.awt.Color as AwtColor
import java.awt.Component
import java.awt.Container
import java.awt.Dimension
import java.awt.Font as AwtFont
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.event.MouseWheelEvent
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.abs
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorInfo
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PixelGeometry
import org.jetbrains.skia.SurfaceProps
import org.jetbrains.skiko.SkiaLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.MochiOverscrollEffect
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.window.MochiDesktopWindowFrame
import ui.feice.mochi.window.MochiWindowHitRegions

class DesktopExperience21Test {
    @Structure.FieldOrder("left", "top", "right", "bottom")
    open class WinRect : Structure {
        @JvmField var left: Int = 0

        @JvmField var top: Int = 0

        @JvmField var right: Int = 0

        @JvmField var bottom: Int = 0

        constructor() : super()
    }

    interface EnumChildCallback : Callback {
        fun callback(hwnd: Pointer, lParam: Long): Boolean
    }

    @Suppress("ktlint:standard:function-naming")
    interface TestUser32 : StdCallLibrary {
        fun GetWindowRect(hwnd: Pointer, lpRect: WinRect): Boolean
        fun GetClientRect(hwnd: Pointer, lpRect: WinRect): Boolean
        fun SetWindowPos(hwnd: Pointer, hwndInsertAfter: Pointer?, x: Int, y: Int, cx: Int, cy: Int, uFlags: Int): Boolean
        fun SendMessageW(hwnd: Pointer, msg: Int, wParam: Long, lParam: Long): Long
        fun EnumChildWindows(hWndParent: Pointer, lpEnumFunc: EnumChildCallback, lParam: Long): Boolean
        fun GetClassNameW(hwnd: Pointer, lpClassName: CharArray, nMaxCount: Int): Int
    }

    private fun findSkiaLayer(root: Component?): SkiaLayer? {
        if (root == null) return null
        if (root is SkiaLayer) return root
        if (root is Container) {
            for (i in 0 until root.componentCount) {
                findSkiaLayer(root.getComponent(i))?.let { return it }
            }
        }
        return null
    }

    @Test
    fun discreteWheelSmoothingCurveGrayscaleTextAndDpiChangeAlignment() {
        assumeTrue(Platform.isWindows() && Platform.is64Bit())
        assumeFalse(GraphicsEnvironment.isHeadless())

        fun edt(block: () -> Unit) = SwingUtilities.invokeAndWait(block)

        val listState = LazyListState()
        lateinit var overscroll: MochiOverscrollEffect
        lateinit var window: ComposeWindow
        lateinit var state: WindowState
        val hitRegions = MochiWindowHitRegions()

        try {
            edt {
                window = ComposeWindow()
                window.isUndecorated = true
                window.setSize(480, 640)
                window.setLocation(140, 90)
                state = WindowState(size = DpSize(480.dp, 640.dp))
                window.setContent {
                    MochiTheme(systemBarAppearance = false) {
                        ProvideMochiOverscroll {
                            MochiDesktopWindowFrame(
                                window = window,
                                state = state,
                                onCloseRequest = {},
                                title = "Mochi",
                                minimumSize = Dimension(320, 400),
                                hitRegions = hitRegions,
                            ) {
                                overscroll = rememberMochiOverscrollEffect()
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize().background(Color.White),
                                    overscrollEffect = overscroll,
                                    flingBehavior = MochiScrollDefaults.flingBehavior(),
                                ) {
                                    items(80) { index ->
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .background(Color.White)
                                                .padding(horizontal = 16.dp),
                                        ) {
                                            Text(
                                                text = "桌面灰度抗锯齿与滚轮曲线测试行 $index — Grayscale AA",
                                                color = Color.Black,
                                                style = MochiTheme.textStyles.body,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                window.isVisible = true
            }

            Thread.sleep(500)
            var skiaLayer: SkiaLayer? = null
            edt {
                skiaLayer = findSkiaLayer(window.contentPane)
                skiaLayer?.renderImmediately()
            }
            val layer = checkNotNull(skiaLayer)

            // 1. 验证桌面窗口默认保持 Compose 灰度抗锯齿（SkiaLayer.pixelGeometry == UNKNOWN，白底黑字无 RGB 次像素彩边）
            fun countSubpixelPixels(): Int {
                var colored = 0
                edt {
                    layer.renderImmediately()
                    val shot = captureSkiaLayerWithSurfaceGeometry(layer)
                    assertNotNull("SkiaLayer Picture 回放位图应非空", shot)
                    val bmp = checkNotNull(shot)
                    try {
                        val maxX = minOf(bmp.width - 10, 420)
                        val maxY = minOf(bmp.height - 10, 360)
                        for (y in 80 until maxY) {
                            for (x in 16 until maxX) {
                                val argb = bmp.getColor(x, y)
                                val r = (argb ushr 16) and 0xFF
                                val g = (argb ushr 8) and 0xFF
                                val b = argb and 0xFF
                                val lum = (r + g + b) / 3
                                if (lum in 35..235 && abs(r - b) >= 12) {
                                    colored++
                                }
                            }
                        }
                    } finally {
                        bmp.close()
                    }
                }
                return colored
            }

            assertEquals("SkiaLayer 应保持 Compose 默认 PixelGeometry.UNKNOWN", PixelGeometry.UNKNOWN, layer.pixelGeometry)
            assertEquals("灰度抗锯齿下白底黑字不应出现 RGB 次像素彩边", 0, countSubpixelPixels())

            // 2. 验证物理鼠标离散滚轮的事件 -> 位移时间曲线（t=0ms 首帧即刻响应 + 指数衰减收敛 + 边界零橡皮筋）
            fun currentScrolledPx(itemHeightPx: Float): Float =
                listState.firstVisibleItemIndex * itemHeightPx + listState.firstVisibleItemScrollOffset

            val densityScale = layer.contentScale.coerceAtLeast(1f)
            val itemHeightPx = 48f * densityScale
            val curveSamples = ArrayList<Pair<Long, Float>>()

            val wheelHost = layer.parent ?: window.contentPane
            val tStartNs = System.nanoTime()
            edt {
                val wheelEvent = MouseWheelEvent(
                    wheelHost,
                    MouseWheelEvent.MOUSE_WHEEL,
                    System.currentTimeMillis(),
                    0,
                    200,
                    240,
                    wheelHost.locationOnScreen.x + 200,
                    wheelHost.locationOnScreen.y + 240,
                    0,
                    false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL,
                    3,
                    1,
                    1.0,
                )
                for (listener in wheelHost.mouseWheelListeners) {
                    listener.mouseWheelMoved(wheelEvent)
                }
            }
            // 让 MainUIDispatcher (SwingUtilities.invokeLater) 在同一帧消费 channel 并执行 userScroll
            edt {
                layer.renderImmediately()
                curveSamples += 0L to currentScrolledPx(itemHeightPx)
            }

            repeat(12) {
                Thread.sleep(16)
                edt {
                    layer.renderImmediately()
                    val elapsedMs = (System.nanoTime() - tStartNs) / 1_000_000L
                    curveSamples += elapsedMs to currentScrolledPx(itemHeightPx)
                }
                assertEquals("离散滚轮平滑过程中不应产生越界橡皮筋位移", 0f, overscroll.offset.y, 0.01f)
            }

            val firstFrameDisp = curveSamples.first().second
            val finalDisp = curveSamples.last().second
            assertTrue("单格滚轮应产生有效滚动位移，实际=$finalDisp", finalDisp > 40f)
            assertTrue(
                "拨动滚轮当帧（t=0ms）应立即响应 >=20% 总位移而无 6dp 起手死区: first=$firstFrameDisp final=$finalDisp",
                firstFrameDisp >= finalDisp * 0.20f,
            )

            // 额外等待 80ms 验证静止后无二次触摸惯性滑行
            Thread.sleep(80)
            var afterRestDisp = 0f
            edt {
                layer.renderImmediately()
                afterRestDisp = currentScrolledPx(itemHeightPx)
            }
            assertEquals("滚轮指数衰减静止后不得继续触发触摸惯性过冲", finalDisp, afterRestDisp, 1.5f)

            // 导出「改前 Compose 100ms LinearEasing vs 改后 Mochi 指数衰减」事件->位移对照曲线图与日志
            exportScrollCurveArtifact(curveSamples, finalDisp)

            // 3. 验证精确触控板高频小数流（含中途凑整 1.0 帧）零缓冲 1:1 当帧直通，不被误判拆分为滚轮平滑子帧
            val beforeTpPx = currentScrolledPx(itemHeightPx)
            val tpSteps = doubleArrayOf(0.35, 0.65, 1.0, 0.45)
            val perFrameDeltas = ArrayList<Float>(tpSteps.size)
            var prevPx = beforeTpPx
            tpSteps.forEach { rot ->
                Thread.sleep(8)
                edt {
                    val tpEvent = MouseWheelEvent(
                        wheelHost,
                        MouseWheelEvent.MOUSE_WHEEL,
                        System.currentTimeMillis(),
                        0,
                        200,
                        240,
                        wheelHost.locationOnScreen.x + 200,
                        wheelHost.locationOnScreen.y + 240,
                        0,
                        false,
                        MouseWheelEvent.WHEEL_UNIT_SCROLL,
                        3,
                        rot.toInt(),
                        rot,
                    )
                    for (listener in wheelHost.mouseWheelListeners) {
                        listener.mouseWheelMoved(tpEvent)
                    }
                }
                edt {
                    layer.renderImmediately()
                    val nowPx = currentScrolledPx(itemHeightPx)
                    perFrameDeltas += (nowPx - prevPx)
                    prevPx = nowPx
                }
            }
            // 中途 rot=1.0（索引 2）应保持为 Trackpad 1:1 当帧全量直通（与单格总步长 finalDisp 一致），而非按离散滚轮首帧 ~34% 拆分
            val midIntegerFrameDelta = perFrameDeltas[2]
            assertTrue(
                "精确触控板流中途 1.0 帧应 1:1 全量直通（预期≈$finalDisp，实际=$midIntegerFrameDelta）",
                midIntegerFrameDelta >= finalDisp * 0.85f,
            )
            val afterTpImmediatePx = currentScrolledPx(itemHeightPx)
            Thread.sleep(60)
            var afterTpWaitPx = 0f
            edt {
                layer.renderImmediately()
                afterTpWaitPx = currentScrolledPx(itemHeightPx)
            }
            assertEquals("精确触控板事件流停止后不应残留二次平滑推进", afterTpImmediatePx, afterTpWaitPx, 1.0f)

            // 4. 验证连续 8 帧横向+纵向拉高 SetWindowPos：返回当刻（0ms 等待）子 SunAwtCanvas 与 ComposeScene 必须已同步跟上新宽高
            val u32 = Native.load("user32", TestUser32::class.java, W32APIOptions.DEFAULT_OPTIONS)
            val hwnd = checkNotNull(Native.getWindowPointer(window))
            val initCr = WinRect()
            assertTrue(u32.GetClientRect(hwnd, initCr))
            val baseW = (initCr.right - initCr.left).coerceAtLeast(480)
            val baseH = (initCr.bottom - initCr.top).coerceAtLeast(600)
            for (step in 1..8) {
                val targetW = if (step in 5..6) baseW + 4 * 32 else baseW + step * 32
                val targetH = baseH + step * 34
                assertTrue(u32.SetWindowPos(hwnd, null, 120, 24, targetW, targetH, 0x0004))
                val stepCr = WinRect()
                assertTrue(u32.GetClientRect(hwnd, stepCr))
                var stepCanvas: WinRect? = null
                u32.EnumChildWindows(
                    hwnd,
                    object : EnumChildCallback {
                        override fun callback(hwnd: Pointer, lParam: Long): Boolean {
                            val buf = CharArray(64)
                            val len = u32.GetClassNameW(hwnd, buf, buf.size)
                            if (len > 0 && String(buf, 0, len) == "SunAwtCanvas") {
                                val r = WinRect()
                                if (u32.GetWindowRect(hwnd, r)) {
                                    stepCanvas = r
                                }
                                return false
                            }
                            return true
                        }
                    },
                    0L,
                )
                val cv = checkNotNull(stepCanvas)
                val clientW = stepCr.right - stepCr.left
                val clientH = stepCr.bottom - stepCr.top
                val cvW = cv.right - cv.left
                val cvH = cv.bottom - cv.top
                assertTrue(
                    "连续缩放第 $step 帧返回瞬间 SunAwtCanvas 宽度应已覆盖客户区: clientW=$clientW canvasW=$cvW",
                    cvW >= clientW && cvW <= clientW + 2,
                )
                assertTrue(
                    "连续缩放第 $step 帧返回瞬间 SunAwtCanvas 高度应已覆盖客户区: clientH=$clientH canvasH=$cvH",
                    cvH >= clientH && cvH <= clientH + 2,
                )
            }

            // 5. 验证运行时 WM_DPICHANGED 后客户区与 SunAwtCanvas 子窗口对齐且顶栏命中区有效
            val suggested = Memory(16L).apply {
                write(0L, intArrayOf(140, 90, 140 + 660, 90 + 840), 0, 4)
            }
            val newDpi = 144L
            u32.SendMessageW(hwnd, 0x02E0, (newDpi shl 16) or newDpi, Pointer.nativeValue(suggested))
            Thread.sleep(150)
            edt { layer.renderImmediately() }

            val cr = WinRect()
            assertTrue(u32.GetClientRect(hwnd, cr))
            var childCanvasRect: WinRect? = null
            u32.EnumChildWindows(
                hwnd,
                object : EnumChildCallback {
                    override fun callback(hwnd: Pointer, lParam: Long): Boolean {
                        val buf = CharArray(64)
                        val len = u32.GetClassNameW(hwnd, buf, buf.size)
                        if (len > 0 && String(buf, 0, len) == "SunAwtCanvas") {
                            val r = WinRect()
                            if (u32.GetWindowRect(hwnd, r)) {
                                childCanvasRect = r
                            }
                            return false
                        }
                        return true
                    }
                },
                0L,
            )
            val foundCanvasRect = checkNotNull(childCanvasRect) { "应存在 SunAwtCanvas 子窗口" }
            val canvasW = foundCanvasRect.right - foundCanvasRect.left
            val canvasH = foundCanvasRect.bottom - foundCanvasRect.top
            assertEquals("WM_DPICHANGED 后 SunAwtCanvas 宽度必须与客户区严格一致", cr.right - cr.left, canvasW)
            assertEquals("WM_DPICHANGED 后 SunAwtCanvas 高度必须与客户区严格一致", cr.bottom - cr.top, canvasH)
            assertFalse("WM_DPICHANGED 后顶栏拖拽命中区应保持有效", hitRegions.dragBarBoundsPx.isEmpty)
            assertFalse("WM_DPICHANGED 后右上角红绿灯命中区应保持有效", hitRegions.rightInteractiveBoundsPx.isEmpty)
        } finally {
            edt { window.dispose() }
        }
    }

    private fun captureSkiaLayerWithSurfaceGeometry(layer: SkiaLayer): SkiaBitmap? {
        val pictureField = SkiaLayer::class.java.getDeclaredField("picture").apply { isAccessible = true }
        val holder = pictureField.get(layer) ?: return null
        val instance = holder.javaClass.getMethod("getInstance").invoke(holder) as? Picture ?: return null
        val width = (holder.javaClass.getMethod("getWidth").invoke(holder) as Number).toInt()
        val height = (holder.javaClass.getMethod("getHeight").invoke(holder) as Number).toInt()
        if (width <= 0 || height <= 0) return null
        val bitmap = SkiaBitmap()
        val colorInfo = ColorInfo(ColorType.BGRA_8888, ColorAlphaType.OPAQUE, ColorSpace.sRGB)
        bitmap.setImageInfo(ImageInfo(colorInfo, width, height))
        bitmap.allocN32Pixels(width, height, true)
        val canvas = SkiaCanvas(bitmap, SurfaceProps(pixelGeometry = layer.pixelGeometry))
        try {
            canvas.drawPicture(instance)
        } finally {
            canvas.close()
        }
        return bitmap
    }

    private fun exportScrollCurveArtifact(measuredAfter: List<Pair<Long, Float>>, totalDispPx: Float) {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: return
        val outDir = File(repoRoot, "artifacts/desktop21").apply { mkdirs() }
        val curveCsv = File(outDir, "01-scroll-curve-data.csv")
        val curvePng = File(outDir, "01-scroll-time-curve.png")
        if (curveCsv.exists() && curvePng.exists() && !java.lang.Boolean.getBoolean("mochi.exportScrollCurveArtifact")) {
            return
        }

        // 生成改前（Compose 默认 6dp 首帧限幅 + 100ms LinearEasing 匀速折线）与改后（Mochi 实测指数衰减曲线）的对照数据与图表
        val csvLines = ArrayList<String>()
        csvLines += "time_ms,before_compose_linear_px,after_mochi_measured_px"
        val maxTime = maxOf(160L, measuredAfter.lastOrNull()?.first ?: 160L)

        fun composeBeforePxAt(tMs: Float): Float {
            val threshold = 6f * 1.25f
            if (tMs <= 0f) return minOf(threshold, totalDispPx)
            if (tMs >= 100f) return totalDispPx
            return threshold + (totalDispPx - threshold) * (tMs / 100f)
        }

        for ((t, afterPx) in measuredAfter) {
            val beforePx = composeBeforePxAt(t.toFloat())
            csvLines += "$t,${"%.2f".format(beforePx)},${"%.2f".format(afterPx)}"
        }
        File(outDir, "01-scroll-curve-data.csv").writeText(csvLines.joinToString("\n"))

        val w = 920
        val h = 500
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g.color = AwtColor(248, 250, 252)
        g.fillRect(0, 0, w, h)

        val padL = 82
        val padR = 44
        val padT = 68
        val padB = 64
        val plotW = w - padL - padR
        val plotH = h - padT - padB

        g.color = AwtColor(226, 232, 240)
        for (i in 0..4) {
            val gy = padT + (plotH * i / 4)
            g.drawLine(padL, gy, padL + plotW, gy)
        }
        for (tTick in 0..200 step 25) {
            if (tTick <= maxTime) {
                val gx = padL + (plotW * tTick / maxTime.toFloat()).toInt()
                g.drawLine(gx, padT, gx, padT + plotH)
            }
        }

        g.color = AwtColor(30, 41, 59)
        g.font = AwtFont("Segoe UI", AwtFont.BOLD, 17)
        g.drawString("Windows Mouse Wheel Scroll Curve: Event (t=0ms) -> Cumulative Displacement (px)", padL, 34)
        g.font = AwtFont("Segoe UI", AwtFont.PLAIN, 12)
        g.color = AwtColor(100, 116, 139)
        g.drawString(
            "Before: Compose 6dp start cap + 100ms LinearEasing hard stop  |  After: Mochi t=0 immediate + tau=34ms exponential ease-out",
            padL,
            54,
        )

        fun mapX(tMs: Float): Int = padL + ((tMs / maxTime.toFloat()) * plotW).toInt()
        fun mapY(px: Float): Int = padT + plotH - ((px / (totalDispPx * 1.08f).coerceAtLeast(1f)) * plotH).toInt()

        // 绘制改前折线（红色虚线/折线）
        g.color = AwtColor(225, 29, 72)
        g.stroke = BasicStroke(2.6f)
        var prevBx = mapX(0f)
        var prevBy = mapY(composeBeforePxAt(0f))
        for (t in 2..maxTime.toInt() step 2) {
            val nx = mapX(t.toFloat())
            val ny = mapY(composeBeforePxAt(t.toFloat()))
            g.drawLine(prevBx, prevBy, nx, ny)
            prevBx = nx
            prevBy = ny
        }

        // 绘制改后实测曲线（翠绿实线 + 帧采样圆点）
        g.color = AwtColor(16, 185, 129)
        g.stroke = BasicStroke(3.0f)
        for (i in 1 until measuredAfter.size) {
            val (t0, y0) = measuredAfter[i - 1]
            val (t1, y1) = measuredAfter[i]
            g.drawLine(mapX(t0.toFloat()), mapY(y0), mapX(t1.toFloat()), mapY(y1))
        }
        for ((t, y) in measuredAfter) {
            val cx = mapX(t.toFloat())
            val cy = mapY(y)
            g.fillOval(cx - 4, cy - 4, 8, 8)
        }

        // 坐标轴刻度与图例
        g.color = AwtColor(71, 85, 105)
        g.font = AwtFont("Segoe UI", AwtFont.PLAIN, 12)
        for (i in 0..4) {
            val ratio = (4 - i) / 4f
            val valPx = (totalDispPx * 1.08f * ratio).toInt()
            val gy = padT + (plotH * i / 4)
            g.drawString("${valPx}px", 24, gy + 4)
        }
        for (tTick in 0..200 step 25) {
            if (tTick <= maxTime) {
                val gx = padL + (plotW * tTick / maxTime.toFloat()).toInt()
                g.drawString("${tTick}ms", gx - 14, padT + plotH + 22)
            }
        }

        val legendX = padL + plotW - 470
        val legendY = padT + plotH - 58
        g.color = AwtColor(225, 29, 72)
        g.fillRect(legendX, legendY, 18, 4)
        g.color = AwtColor(30, 41, 59)
        g.drawString("Before (Compose Desktop default: 6dp cap + 100ms LinearEasing)", legendX + 26, legendY + 6)

        g.color = AwtColor(16, 185, 129)
        g.fillRect(legendX, legendY + 22, 18, 4)
        g.color = AwtColor(30, 41, 59)
        g.drawString("After (Mochi measured: t=0 immediate response + exponential decay)", legendX + 26, legendY + 28)

        g.dispose()
        ImageIO.write(img, "png", File(outDir, "01-scroll-time-curve.png"))
    }
}
