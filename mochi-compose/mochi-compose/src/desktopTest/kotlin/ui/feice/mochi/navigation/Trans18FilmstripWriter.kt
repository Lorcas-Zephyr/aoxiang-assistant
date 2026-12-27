// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.ImageComposeScene
import java.awt.BasicStroke
import java.awt.Color as AwtColor
import java.awt.Font as AwtFont
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.abs
import org.jetbrains.skia.EncodedImageFormat

internal data class FilmstripRow(
    val title: String,
    val subtitle: String,
    val frames: List<BufferedImage>,
    val frameLabels: List<String> = DefaultPercentLabels,
) {
    companion object {
        val DefaultPercentLabels: List<String> = listOf("0%", "25%", "50%", "75%", "100%")
    }
}

internal data class CapturedAnimFrame(val progress: Float, val image: BufferedImage)

internal object Trans18FilmstripWriter {
    fun resolveOutDir(subdir: String = "artifacts/trans18"): File? {
        val cwd = File(System.getProperty("user.dir") ?: return null)
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: return null
        return File(repoRoot, subdir).takeIf { it.isDirectory }
    }

    fun captureBufferedImage(scene: ImageComposeScene, timeNanos: Long): BufferedImage {
        val pngBytes = scene.render(timeNanos).use { img ->
            checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
        }
        return ImageIO.read(ByteArrayInputStream(pngBytes))
    }

    /**
     * 从真实逐帧捕获序列中按目标归一化进度（例如推入 `0.00 / 0.25 / 0.50 / 0.75 / 1.00`，或退出 `1.00 / 0.75 / 0.50 / 0.25 / 0.00`）
     * 选取最接近的 5 帧真实渲染图。
     */
    fun pickFiveFrames(
        captured: List<CapturedAnimFrame>,
        targets: List<Float> = listOf(0f, 0.25f, 0.50f, 0.75f, 1f),
    ): List<BufferedImage> {
        require(captured.isNotEmpty()) { "captured frames must not be empty" }
        return targets.mapIndexed { idx, target ->
            when (idx) {
                0 -> captured.first().image
                targets.lastIndex -> captured.last().image
                else -> captured.minBy { abs(it.progress - target) }.image
            }
        }
    }

    fun writeFilmstripSheetIfConfigured(
        fileName: String,
        sheetTitle: String,
        rows: List<FilmstripRow>,
        subdir: String = "artifacts/trans18",
    ) {
        val outDir = resolveOutDir(subdir) ?: return
        if (rows.isEmpty()) return
        val firstFrame = rows.first().frames.first()
        val frameW = firstFrame.width
        val frameH = firstFrame.height
        val cols = 5
        val outerPad = 24
        val colGap = 14
        val sheetHeaderH = 52
        val rowHeaderH = 48
        val frameLabelH = 24
        val rowBottomGap = 20

        val totalW = outerPad * 2 + cols * frameW + (cols - 1) * colGap
        val rowTotalH = rowHeaderH + frameLabelH + frameH + rowBottomGap
        val totalH = outerPad * 2 + sheetHeaderH + rows.size * rowTotalH - rowBottomGap

        val out = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)

        g.color = AwtColor(20, 22, 26)
        g.fillRect(0, 0, totalW, totalH)

        val fontFamily = pickCjkCapableFontFamily()
        val sheetTitleFont = AwtFont(fontFamily, AwtFont.BOLD, 22)
        val rowTitleFont = AwtFont(fontFamily, AwtFont.BOLD, 17)
        val subtitleFont = AwtFont(fontFamily, AwtFont.PLAIN, 13)
        val badgeFont = AwtFont(fontFamily, AwtFont.BOLD, 13)

        g.font = sheetTitleFont
        g.color = AwtColor(244, 246, 250)
        g.drawString(sheetTitle, outerPad, outerPad + 28)

        var y = outerPad + sheetHeaderH
        for (row in rows) {
            g.font = rowTitleFont
            g.color = AwtColor(238, 241, 247)
            g.drawString(row.title, outerPad, y + 20)

            g.font = subtitleFont
            g.color = AwtColor(156, 164, 178)
            g.drawString(row.subtitle, outerPad, y + 39)

            val labelY = y + rowHeaderH
            val imgY = labelY + frameLabelH
            for (c in 0 until minOf(cols, row.frames.size)) {
                val x = outerPad + c * (frameW + colGap)
                val label = row.frameLabels.getOrElse(c) { "${c * 25}%" }
                g.font = badgeFont
                g.color = AwtColor(196, 204, 218)
                g.drawString(label, x + 2, labelY + 16)

                g.drawImage(row.frames[c], x, imgY, frameW, frameH, null)
                g.color = AwtColor(58, 63, 74)
                g.stroke = BasicStroke(1f)
                g.drawRect(x, imgY, frameW - 1, frameH - 1)
            }
            y += rowTotalH
        }
        g.dispose()
        saveJpeg(File(outDir, fileName), out)
    }

    private fun pickCjkCapableFontFamily(): String {
        val candidates = listOf("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC", "SansSerif")
        val available = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        return candidates.firstOrNull { it in available } ?: AwtFont.SANS_SERIF
    }

    fun saveJpeg(outFile: File, rgb: BufferedImage, quality: Float = 0.90f) {
        outFile.parentFile?.mkdirs()
        val writer = ImageIO.getImageWritersByFormatName("jpg").next()
        ImageIO.createImageOutputStream(outFile).use { ios ->
            writer.output = ios
            val param = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = quality
            }
            writer.write(null, IIOImage(rgb, null, null), param)
        }
        writer.dispose()
    }
}
