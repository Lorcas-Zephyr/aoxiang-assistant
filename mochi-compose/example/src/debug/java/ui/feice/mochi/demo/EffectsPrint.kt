// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.sin
import ui.feice.mochi.theme.MochiTheme

// 两个宿主在同一坐标系绘制海报，细线、色块交界和水面倒影可用于对照折射。
private class PrintInk(val sky: Color, val sun: Color, val far: Color, val ridge: Color, val sea: Color, val sail: Color)

private val Prints = listOf(
    PrintInk(Color(0xFFFFE8C8), Color(0xFFFF673E), Color(0xFFF6A47E), Color(0xFF295479), Color(0xFF3FC6C1), Color(0xFFFC533D)),
    PrintInk(Color(0xFFDCEEFF), Color(0xFFFFC530), Color(0xFF85BBEA), Color(0xFF40388D), Color(0xFF748CF2), Color(0xFFFFAD22)),
    PrintInk(Color(0xFFFFDFE2), Color(0xFFF64067), Color(0xFFD595AF), Color(0xFF742D67), Color(0xFFFFAA8C), Color(0xFFE42A51)),
    PrintInk(Color(0xFFDAF4ED), Color(0xFFFFAE28), Color(0xFF79C6B5), Color(0xFF116565), Color(0xFF42ACCF), Color(0xFFFF763D)),
)
internal val PrintCount: Int = Prints.size
private val Night =
    PrintInk(Color(0xFF121E42), Color(0xFFFFECB6), Color(0xFF505488), Color(0xFF182C54), Color(0xFF245176), Color(0xFFEB703D))
private val Paper = Color(0xFFFFF9E9)
private val Hull = Color(0xFF102C44)

@Composable
internal fun EffectsPrint(index: Int, modifier: Modifier = Modifier) {
    val dark = MochiTheme.colorScheme.isDark
    val ink = if (dark && index == 0) Night else Prints[index]
    Canvas(modifier) {
        clipRect {
            scale(scaleX = if (index % 2 == 0) 1f else -1f, scaleY = 1f) {
                seascape(ink, index)
            }
        }
    }
}

private fun DrawScope.seascape(ink: PrintInk, index: Int) {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val horizon = h * 0.56f
    val sunX = w * (0.68f - index * 0.045f)
    val sun = Offset(sunX, h * 0.355f)
    drawRect(ink.sky)
    drawCircle(ink.sun, u * 0.218f, sun)
    if (ink === Night) {
        drawCircle(ink.sky, u * 0.193f, sun + Offset(u * 0.08f, -u * 0.055f))
        repeat(36) { i ->
            val p = Offset(w * ((i * 37) % 97) / 97f, h * (0.12f + ((i * 19) % 31) / 100f))
            if ((p - sun).getDistance() > u * 0.23f) drawCircle(Paper, u * 0.0025f, p)
        }
    } else {
        repeat(5) { i ->
            val y = sun.y + u * (0.075f + i * 0.028f)
            drawLine(ink.sky, Offset(0f, y), Offset(w, y), u * (0.004f + i * 0.002f))
        }
    }
    // 远山与近岸分开，保留斜向的轮廓。
    val mountains = Path().apply {
        moveTo(0f, h * 0.39f)
        lineTo(w * 0.18f, h * 0.445f)
        lineTo(w * 0.35f, h * 0.34f)
        lineTo(w * 0.62f, h * 0.49f)
        lineTo(w * 0.82f, h * 0.41f)
        lineTo(w, h * 0.46f)
        lineTo(w, horizon)
        lineTo(0f, horizon)
        close()
    }
    drawPath(mountains, ink.far)
    val shore = Path().apply {
        moveTo(0f, h * 0.36f)
        cubicTo(w * 0.14f, h * 0.37f, w * 0.2f, h * 0.51f, w * 0.49f, horizon)
        lineTo(0f, horizon)
        close()
        moveTo(w, h * 0.335f)
        cubicTo(w * 0.9f, h * 0.38f, w * 0.91f, h * 0.49f, w * 0.67f, horizon)
        lineTo(w, horizon)
        close()
    }
    drawPath(shore, ink.ridge)
    drawRect(ink.sea, Offset(0f, horizon), Size(w, h - horizon))
    val ripple = Path()
    repeat(35) { row ->
        val t = row / 35f
        val y = horizon + (h - horizon) * t
        val height = h * (0.002f + 0.008f * t)
        val x = sunX + sin(row * 2.37f) * u * (0.03f + 0.13f * t)
        val dx = u * (0.045f + 0.13f * t + 0.04f * sin(row * 1.6f))
        drawLine(if (row % 3 == 0) ink.sun else Paper, Offset(x - dx, y), Offset(x + dx, y), height, StrokeCap.Round)
        val start = ((row * 47 + 9) % 101) / 101f * w
        ripple.moveTo(start - w * 0.22f, y)
        ripple.lineTo(start, y + height * 1.4f)
        ripple.lineTo(start + w * 0.15f, y)
        ripple.close()
    }
    drawPath(ripple, ink.ridge.copy(alpha = 0.52f))
    val mast = Offset(w * (0.31f + index * 0.08f), h * 0.705f)
    sailboat(mast, minOf(w * 0.34f, h * 0.42f), ink)
    sailboat(Offset(w * 0.825f, h * 0.605f), u * 0.115f, ink)
}

private fun DrawScope.sailboat(mast: Offset, length: Float, ink: PrintInk) {
    fun point(x: Float, y: Float) = mast + Offset(x, y) * length
    fun polygon(color: Color, a: Offset, b: Offset, c: Offset, d: Offset? = null) {
        val path = Path()
        path.moveTo(a.x, a.y)
        path.lineTo(b.x, b.y)
        path.lineTo(c.x, c.y)
        if (d != null) path.lineTo(d.x, d.y)
        path.close()
        drawPath(path, color)
    }
    repeat(10) { i ->
        val x = 0.06f * sin(i * 2.4f)
        val y = 0.11f + i * 0.061f
        val half = 0.37f - i * 0.027f
        val color = if (i % 2 == 0) ink.sail else Hull
        drawLine(color.copy(alpha = 0.72f), point(x - half, y), point(x + half, y), length * 0.026f, StrokeCap.Round)
    }
    drawLine(Hull, mast, point(0f, -1.11f), length * 0.012f)
    polygon(ink.sail, point(0f, -1.11f), point(-0.21f, -1.05f), point(0f, -1.01f))
    polygon(Paper, point(-0.025f, -0.97f), point(-0.49f, -0.09f), point(-0.025f, -0.09f))
    polygon(ink.sail, point(0.025f, -0.88f), point(0.025f, -0.09f), point(0.39f, -0.09f))
    polygon(ink.sail, point(-0.025f, -0.27f), point(-0.39f, -0.27f), point(-0.425f, -0.21f), point(-0.025f, -0.21f))
    polygon(Hull, point(-0.55f, -0.05f), point(0.48f, -0.05f), point(0.33f, 0.055f), point(-0.4f, 0.055f))
}
