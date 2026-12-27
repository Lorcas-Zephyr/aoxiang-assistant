// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.theme.MochiColorScheme

/**
 * 从 [MochiColorScheme] 提取的隐私遮罩配色快照，在主题切换时自动触发重采样与平滑缓冲重建。
 */
@Immutable
internal data class PrivacyThemeColors(
    val isDark: Boolean,
    val surface: Color,
    val frostedBase: Color,
    val onSurface: Color,
    val redacted: Color,
) {
    companion object {
        fun from(cs: MochiColorScheme): PrivacyThemeColors {
            val redactedTint = cs.secondaryContainer.copy(alpha = if (cs.isDark) 0.42f else 0.55f)
            // 对齐库内 CoreMaterial 毛玻璃面色：浅色通透亮雾白，深色细腻磨砂炭灰并与主题容器色融合
            val frostedCore = if (cs.isDark) {
                Color(0xFF28292E).copy(alpha = 0.52f).compositeOver(cs.surfaceContainerHighest)
            } else {
                Color(0xFFFCFCFE).copy(alpha = 0.64f).compositeOver(cs.surfaceContainerHigh)
            }
            return PrivacyThemeColors(
                isDark = cs.isDark,
                surface = cs.surfaceContainerHighest,
                frostedBase = frostedCore,
                onSurface = cs.onSurface,
                redacted = redactedTint.compositeOver(cs.surfaceContainerHighest),
            )
        }
    }
}

/**
 * 防还原隐私调色与平滑毛玻璃缓冲（最高 `16×16` 宏观格 + 三遍分离式对称盒式高斯平滑）。
 *
 * - 为 [MochiPrivacyStyle.Particles] 提取与原文本/前景色同色系的单色墨迹 [particleInkColor]，避免混入杂乱彩点；
 * - 为 [MochiPrivacyStyle.Frosted] 与媒体点云底色生成彻底抹除字形高频分量的平滑色云网格 [cells]，
 *   配合着色器四抽头 B 样条双三次连续插值消除一切网格块状伪影与色带。
 */
internal class PrivacyPalette {
    var cols: Int = 1
        private set
    var rows: Int = 1
        private set

    /** 0 = 透明底文本/行内控件，1 = 照片或铺满底色的媒体块（由整块平均覆盖率平滑映射，不暴露逐格字长）。 */
    var mediaRatio: Float = 0f
        private set

    /** 文本与行内控件点云使用的同色系单色颗粒颜色（对齐 Telegram 文本剧透原版单色调）。 */
    var particleInkColor: Color = Color.Gray
        private set

    /** 长度至少为 `cols * rows` 的不透明 ARGB 高斯预平滑色块（alpha 固定 0xFF 供纹理插值）。 */
    val cells: IntArray = IntArray(MaxCells)

    var generation: Int = 0
        private set

    private val rawR = FloatArray(MaxCells)
    private val rawG = FloatArray(MaxCells)
    private val rawB = FloatArray(MaxCells)
    private val rawCov = FloatArray(MaxCells)
    private val bufAR = FloatArray(MaxCells)
    private val bufAG = FloatArray(MaxCells)
    private val bufAB = FloatArray(MaxCells)
    private val bufBR = FloatArray(MaxCells)
    private val bufBG = FloatArray(MaxCells)
    private val bufBB = FloatArray(MaxCells)

    fun computeGridSize(widthPx: Float, heightPx: Float, minCellPx: Float): Pair<Int, Int> {
        val safeCell = minCellPx.coerceAtLeast(8f)
        val c = (widthPx / safeCell).toInt().coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        val r = (heightPx / safeCell).toInt().coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        return c to r
    }

    /** 无离屏像素可读时（如首帧硬件位图异步回读前），使用当前主题表面与前景色构建干净的默认缓冲。 */
    fun buildThemeFallback(targetCols: Int, targetRows: Int, theme: PrivacyThemeColors) {
        cols = targetCols.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        rows = targetRows.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        mediaRatio = 0f
        particleInkColor = normalizeInkColor(theme.onSurface.red, theme.onSurface.green, theme.onSurface.blue, theme)
        val baseColor = lerpColor(theme.frostedBase, particleInkColor, if (theme.isDark) 0.16f else 0.12f)
        val packed = packQuantizedOpaque(baseColor.red, baseColor.green, baseColor.blue)
        for (i in 0 until cols * rows) {
            cells[i] = packed
        }
        generation++
    }

    /**
     * 从 `sampleW × sampleH`（`<= 48×48`）离屏缩略图聚合出 `targetCols × targetRows`（`<= 16×16`）平滑缓冲。
     */
    fun updateFromSample(pixels: IntArray, sampleW: Int, sampleH: Int, targetCols: Int, targetRows: Int, theme: PrivacyThemeColors) {
        if (sampleW <= 0 || sampleH <= 0) {
            buildThemeFallback(targetCols, targetRows, theme)
            return
        }
        val c = targetCols.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        val r = targetRows.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        cols = c
        rows = r

        var totalAlphaSum = 0f
        var totalWeightR = 0f
        var totalWeightG = 0f
        var totalWeightB = 0f
        val totalSamplePixels = (sampleW * sampleH).coerceAtLeast(1)

        for (gy in 0 until r) {
            val y0 = (gy * sampleH) / r
            val y1 = max(y0 + 1, ((gy + 1) * sampleH) / r).coerceAtMost(sampleH)
            for (gx in 0 until c) {
                val x0 = (gx * sampleW) / c
                val x1 = max(x0 + 1, ((gx + 1) * sampleW) / c).coerceAtMost(sampleW)
                var sumA = 0f
                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var cellPixels = 0
                for (sy in y0 until y1) {
                    val rowOff = sy * sampleW
                    for (sx in x0 until x1) {
                        val argb = pixels[rowOff + sx]
                        val a = ((argb ushr 24) and 0xFF) / 255f
                        val pr = ((argb ushr 16) and 0xFF) / 255f
                        val pg = ((argb ushr 8) and 0xFF) / 255f
                        val pb = (argb and 0xFF) / 255f
                        sumA += a
                        sumR += pr * a
                        sumG += pg * a
                        sumB += pb * a
                        cellPixels++
                    }
                }
                val idx = gy * c + gx
                val cov = if (cellPixels > 0) (sumA / cellPixels).coerceIn(0f, 1f) else 0f
                rawCov[idx] = cov
                if (sumA > 0.015f) {
                    rawR[idx] = (sumR / sumA).coerceIn(0f, 1f)
                    rawG[idx] = (sumG / sumA).coerceIn(0f, 1f)
                    rawB[idx] = (sumB / sumA).coerceIn(0f, 1f)
                } else {
                    rawR[idx] = -1f
                }
                totalAlphaSum += sumA
                totalWeightR += sumR
                totalWeightG += sumG
                totalWeightB += sumB
            }
        }

        val meanCov = (totalAlphaSum / totalSamplePixels).coerceIn(0f, 1f)
        mediaRatio = smoothstep01((meanCov - 0.46f) / 0.26f)

        val avgInkR = if (totalAlphaSum > 0.04f) (totalWeightR / totalAlphaSum).coerceIn(0f, 1f) else theme.onSurface.red
        val avgInkG = if (totalAlphaSum > 0.04f) (totalWeightG / totalAlphaSum).coerceIn(0f, 1f) else theme.onSurface.green
        val avgInkB = if (totalAlphaSum > 0.04f) (totalWeightB / totalAlphaSum).coerceIn(0f, 1f) else theme.onSurface.blue
        particleInkColor = normalizeInkColor(avgInkR, avgInkG, avgInkB, theme)

        val baseR = theme.frostedBase.red
        val baseG = theme.frostedBase.green
        val baseB = theme.frostedBase.blue

        // 构建毛玻璃与媒体底色初始网格：透明底文本按平滑均衡后的覆盖率融入毛玻璃底色（抹平短词尾端空白，不泄露字长）
        val minTextCov = (meanCov * 0.78f).coerceAtLeast(0.14f)
        for (i in 0 until c * r) {
            val fgR = if (rawR[i] >= 0f) rawR[i] else avgInkR
            val fgG = if (rawR[i] >= 0f) rawG[i] else avgInkG
            val fgB = if (rawR[i] >= 0f) rawB[i] else avgInkB
            val textInfluence = (max(rawCov[i], minTextCov) * 0.72f).coerceIn(0.11f, 0.44f)
            val blend = lerpF(textInfluence, rawCov[i].coerceIn(0.65f, 1f), mediaRatio)
            bufAR[i] = lerpF(baseR, fgR, blend)
            bufAG[i] = lerpF(baseG, fgG, blend)
            bufAB[i] = lerpF(baseB, fgB, blend)
        }

        // 先对原始宏观格做 64 级色阶量化切断微弱差分残余，再执行分离式对称高斯近似卷积：
        // 文本采用宽核三遍平滑彻底抹平词间空隙；照片与媒体采用两遍紧凑高斯核衔接着色器三次 B 样条，既消除高频细节又保留画面自然色彩分区
        for (i in 0 until c * r) {
            bufAR[i] = (bufAR[i].coerceIn(0f, 1f) * 63f).roundToInt() / 63f
            bufAG[i] = (bufAG[i].coerceIn(0f, 1f) * 63f).roundToInt() / 63f
            bufAB[i] = (bufAB[i].coerceIn(0f, 1f) * 63f).roundToInt() / 63f
        }

        if (mediaRatio > 0.45f) {
            repeat(2) {
                blurHorizontalBinomial(bufAR, bufAG, bufAB, bufBR, bufBG, bufBB, c, r)
                blurVerticalBinomial(bufBR, bufBG, bufBB, bufAR, bufAG, bufAB, c, r)
            }
        } else {
            val radiusX = if (c >= 6) 2 else 1
            val radiusY = if (r >= 6) 2 else 1
            repeat(3) {
                blurHorizontal(bufAR, bufAG, bufAB, bufBR, bufBG, bufBB, c, r, radiusX)
                blurVertical(bufBR, bufBG, bufBB, bufAR, bufAG, bufAB, c, r, radiusY)
            }
        }

        // 参照 CoreMaterial 毛玻璃配方做鲜艳度提亮与通透面色融合，保留照片冷暖色云层次而不发灰发暗
        val satBoost = lerpF(1.06f, 1.32f, mediaRatio)
        val veilMix = if (theme.isDark) {
            lerpF(0.18f, 0.08f, mediaRatio)
        } else {
            lerpF(0.20f, 0.07f, mediaRatio)
        }
        for (i in 0 until c * r) {
            var cr = bufAR[i]
            var cg = bufAG[i]
            var cb = bufAB[i]
            val luma = 0.2126f * cr + 0.7152f * cg + 0.0722f * cb
            cr = (luma + (cr - luma) * satBoost).coerceIn(0f, 1f)
            cg = (luma + (cg - luma) * satBoost).coerceIn(0f, 1f)
            cb = (luma + (cb - luma) * satBoost).coerceIn(0f, 1f)
            cr = lerpF(cr, baseR, veilMix)
            cg = lerpF(cg, baseG, veilMix)
            cb = lerpF(cb, baseB, veilMix)
            cells[i] = packOpaque8(cr, cg, cb)
        }
        generation++
    }

    /**
     * 规范化文本点云的单色墨迹色：完整保留原文字自身的色相与单色纯净度（黑灰字即单色灰黑颗粒，主题强调色字即同色系单色颗粒），
     * 仅约束极端过暗或过亮时的可读对比度。
     */
    private fun normalizeInkColor(rIn: Float, gIn: Float, bIn: Float, theme: PrivacyThemeColors): Color {
        var r = rIn.coerceIn(0f, 1f)
        var g = gIn.coerceIn(0f, 1f)
        var b = bIn.coerceIn(0f, 1f)
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        if (theme.isDark) {
            if (luma < 0.42f) {
                val lift = ((0.48f - luma) / (1f - luma).coerceAtLeast(0.05f)).coerceIn(0f, 0.75f)
                r = lerpF(r, theme.onSurface.red, lift)
                g = lerpF(g, theme.onSurface.green, lift)
                b = lerpF(b, theme.onSurface.blue, lift)
            }
        } else {
            if (luma > 0.72f) {
                val darken = ((luma - 0.62f) / luma.coerceAtLeast(0.05f)).coerceIn(0f, 0.75f)
                r = lerpF(r, theme.onSurface.red, darken)
                g = lerpF(g, theme.onSurface.green, darken)
                b = lerpF(b, theme.onSurface.blue, darken)
            }
        }
        val qr = ((r.coerceIn(0f, 1f) * 31f).roundToInt()) / 31f
        val qg = ((g.coerceIn(0f, 1f) * 31f).roundToInt()) / 31f
        val qb = ((b.coerceIn(0f, 1f) * 31f).roundToInt()) / 31f
        return Color(qr, qg, qb, 1f)
    }

    private fun blurHorizontalBinomial(
        srcR: FloatArray,
        srcG: FloatArray,
        srcB: FloatArray,
        dstR: FloatArray,
        dstG: FloatArray,
        dstB: FloatArray,
        w: Int,
        h: Int,
    ) {
        if (w <= 1) {
            val n = w * h
            srcR.copyInto(dstR, 0, 0, n)
            srcG.copyInto(dstG, 0, 0, n)
            srcB.copyInto(dstB, 0, 0, n)
            return
        }
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val i0 = row + (x - 1).coerceAtLeast(0)
                val i1 = row + x
                val i2 = row + (x + 1).coerceAtMost(w - 1)
                dstR[i1] = (srcR[i0] + srcR[i1] * 2f + srcR[i2]) * 0.25f
                dstG[i1] = (srcG[i0] + srcG[i1] * 2f + srcG[i2]) * 0.25f
                dstB[i1] = (srcB[i0] + srcB[i1] * 2f + srcB[i2]) * 0.25f
            }
        }
    }

    private fun blurVerticalBinomial(
        srcR: FloatArray,
        srcG: FloatArray,
        srcB: FloatArray,
        dstR: FloatArray,
        dstG: FloatArray,
        dstB: FloatArray,
        w: Int,
        h: Int,
    ) {
        if (h <= 1) {
            val n = w * h
            srcR.copyInto(dstR, 0, 0, n)
            srcG.copyInto(dstG, 0, 0, n)
            srcB.copyInto(dstB, 0, 0, n)
            return
        }
        for (x in 0 until w) {
            for (y in 0 until h) {
                val i0 = (y - 1).coerceAtLeast(0) * w + x
                val i1 = y * w + x
                val i2 = (y + 1).coerceAtMost(h - 1) * w + x
                dstR[i1] = (srcR[i0] + srcR[i1] * 2f + srcR[i2]) * 0.25f
                dstG[i1] = (srcG[i0] + srcG[i1] * 2f + srcG[i2]) * 0.25f
                dstB[i1] = (srcB[i0] + srcB[i1] * 2f + srcB[i2]) * 0.25f
            }
        }
    }

    private fun blurHorizontal(
        srcR: FloatArray,
        srcG: FloatArray,
        srcB: FloatArray,
        dstR: FloatArray,
        dstG: FloatArray,
        dstB: FloatArray,
        w: Int,
        h: Int,
        radius: Int,
    ) {
        if (w <= 1 || radius <= 0) {
            val n = w * h
            srcR.copyInto(dstR, 0, 0, n)
            srcG.copyInto(dstG, 0, 0, n)
            srcB.copyInto(dstB, 0, 0, n)
            return
        }
        val inv = 1f / (2 * radius + 1)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sr = 0f
                var sg = 0f
                var sb = 0f
                for (k in -radius..radius) {
                    val sx = (x + k).coerceIn(0, w - 1)
                    val idx = row + sx
                    sr += srcR[idx]
                    sg += srcG[idx]
                    sb += srcB[idx]
                }
                val out = row + x
                dstR[out] = sr * inv
                dstG[out] = sg * inv
                dstB[out] = sb * inv
            }
        }
    }

    private fun blurVertical(
        srcR: FloatArray,
        srcG: FloatArray,
        srcB: FloatArray,
        dstR: FloatArray,
        dstG: FloatArray,
        dstB: FloatArray,
        w: Int,
        h: Int,
        radius: Int,
    ) {
        if (h <= 1 || radius <= 0) {
            val n = w * h
            srcR.copyInto(dstR, 0, 0, n)
            srcG.copyInto(dstG, 0, 0, n)
            srcB.copyInto(dstB, 0, 0, n)
            return
        }
        val inv = 1f / (2 * radius + 1)
        for (x in 0 until w) {
            for (y in 0 until h) {
                var sr = 0f
                var sg = 0f
                var sb = 0f
                for (k in -radius..radius) {
                    val sy = (y + k).coerceIn(0, h - 1)
                    val idx = sy * w + x
                    sr += srcR[idx]
                    sg += srcG[idx]
                    sb += srcB[idx]
                }
                val out = y * w + x
                dstR[out] = sr * inv
                dstG[out] = sg * inv
                dstB[out] = sb * inv
            }
        }
    }

    private fun packQuantizedOpaque(r: Float, g: Float, b: Float): Int {
        val qr = ((r.coerceIn(0f, 1f) * 63f).roundToInt() * 255) / 63
        val qg = ((g.coerceIn(0f, 1f) * 63f).roundToInt() * 255) / 63
        val qb = ((b.coerceIn(0f, 1f) * 63f).roundToInt() * 255) / 63
        return (0xFF shl 24) or (qr shl 16) or (qg shl 8) or qb
    }

    private fun packOpaque8(r: Float, g: Float, b: Float): Int {
        val ir = (r.coerceIn(0f, 1f) * 255f).roundToInt()
        val ig = (g.coerceIn(0f, 1f) * 255f).roundToInt()
        val ib = (b.coerceIn(0f, 1f) * 255f).roundToInt()
        return (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
    }

    companion object {
        const val SampleMaxDim: Int = 48
        private const val MaxCells: Int = MochiPrivacyDefaults.MaxSampleGrid * MochiPrivacyDefaults.MaxSampleGrid
    }
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = lerpF(a.red, b.red, t),
    green = lerpF(a.green, b.green, t),
    blue = lerpF(a.blue, b.blue, t),
    alpha = 1f,
)

private fun smoothstep01(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
