// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface

/** 菜单逐帧验收共用：像素差、PNG 落盘与对照拼图 */
internal object MenuFrameSheets {
    /** 两张图在给定区域里 RGB 通道的最大差（0..255） */
    fun maxChannelDiff(a: PixelMap, b: PixelMap, xs: IntRange, ys: IntRange): Int {
        var m = 0
        for (y in ys) {
            if (y < 0 || y >= a.height || y >= b.height) continue
            for (x in xs) {
                if (x < 0 || x >= a.width || x >= b.width) continue
                val ca = a[x, y]
                val cb = b[x, y]
                m = max(
                    m,
                    maxOf(
                        (abs(ca.red - cb.red) * 255f + 0.5f).toInt(),
                        (abs(ca.green - cb.green) * 255f + 0.5f).toInt(),
                        (abs(ca.blue - cb.blue) * 255f + 0.5f).toInt(),
                    ),
                )
            }
        }
        return m
    }

    fun savePng(image: SkiaImage, file: File) {
        file.parentFile?.mkdirs()
        val data = checkNotNull(image.encodeToData(EncodedImageFormat.PNG))
        file.writeBytes(data.bytes)
    }

    fun loadPng(file: File): SkiaImage = SkiaImage.makeFromEncoded(file.readBytes())

    /** 行 = 场景，列 = 时间点 */
    fun writeSheet(file: File, title: String, colLabels: List<String>, rows: List<Pair<String, List<SkiaImage>>>, dark: Boolean = true) {
        file.parentFile?.mkdirs()
        val cellW = rows.first().second.first().width
        val cellH = rows.first().second.first().height
        val cols = colLabels.size
        val labelW = 132
        val headerH = 62
        val gap = 6
        val pad = 16
        val sheetW = pad * 2 + labelW + cols * cellW + (cols - 1) * gap
        val sheetH = pad * 2 + headerH + rows.size * cellH + (rows.size - 1) * gap
        val typeface = FontMgr.default.matchFamilyStyle("Microsoft YaHei", FontStyle.BOLD)
            ?: FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 17f)
        val labelFont = Font(typeface, 14f)
        val surface = Surface.makeRasterN32Premul(sheetW, sheetH)
        try {
            val c = surface.canvas
            c.clear((if (dark) Color(0xFF2A2D33) else Color(0xFFE7EAF0)).toArgb())
            val textColor = (if (dark) Color(0xFFF1F3F7) else Color(0xFF1A1D24)).toArgb()
            val subColor = (if (dark) Color(0xFFB4BAC6) else Color(0xFF525866)).toArgb()
            val borderColor = Color(0xFF8A93A3).toArgb()
            SkiaPaint().use { p ->
                p.color = textColor
                c.drawString(title, pad.toFloat(), (pad + 20).toFloat(), titleFont, p)
                p.color = subColor
                colLabels.forEachIndexed { col, label ->
                    val x = pad + labelW + col * (cellW + gap)
                    c.drawString(label, (x + 6).toFloat(), (pad + 48).toFloat(), labelFont, p)
                }
                rows.forEachIndexed { rowIdx, (rowLabel, frames) ->
                    val y = pad + headerH + rowIdx * (cellH + gap)
                    p.color = textColor
                    c.drawString(rowLabel, pad.toFloat(), (y + cellH / 2 + 5).toFloat(), labelFont, p)
                    frames.forEachIndexed { col, img ->
                        val x = pad + labelW + col * (cellW + gap)
                        c.drawImage(img, x.toFloat(), y.toFloat())
                        p.color = borderColor
                        p.setStroke(true)
                        p.strokeWidth = 1f
                        c.drawRect(SkiaRect.makeXYWH(x.toFloat(), y.toFloat(), cellW.toFloat(), cellH.toFloat()), p)
                        p.setStroke(false)
                    }
                }
            }
            surface.makeImageSnapshot().use { snap ->
                file.writeBytes(checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 90)).bytes)
            }
        } finally {
            titleFont.close()
            labelFont.close()
            surface.close()
        }
    }
}
