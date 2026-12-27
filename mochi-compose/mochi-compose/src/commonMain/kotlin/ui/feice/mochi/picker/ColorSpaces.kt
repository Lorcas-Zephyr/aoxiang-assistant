// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import ui.feice.mochi.utils.MochiString

/**
 * 选色面板用到的色彩空间换算：HSB / HSL 纯标量快路径、sRGB ↔ CIE Lab / LCH（D65），以及 HCT（materialkolor）。
 *
 * Lab / LCH 里很多组合在 sRGB 里显示不出来。这里不把超出的分量截到 0..1（那样色相、明度都会跑偏，
 * 平面上会出现一块块的色带），而是保持明度和色相、把彩度降到刚好能显示为止（CSS Color 4 的色域映射思路），
 * 所以给出的 RGB 每个分量都本来就在 0..1 里。
 */
internal object ColorSpaces {
    /** 一个 sRGB 颜色（各分量 0..1）打包成不透明 ARGB（0xFFRRGGBB） */
    fun argb(r: Float, g: Float, b: Float): Int {
        fun ch(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** 将不透明度（0..1）合成到未预乘 RGB 整型（保留底色低 24 位 RRGGBB） */
    fun argbWithAlpha(alpha: Float, rgbArgb: Int): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (a shl 24) or (rgbArgb and 0x00FFFFFF)
    }

    // —— sRGB 传递函数 ——

    private fun toLinear(c: Double): Double = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun fromLinear(c: Double): Double = if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1.0 / 2.4) - 0.055

    // —— Lab（D65 白点）——

    private const val Xn = 0.95047
    private const val Yn = 1.0
    private const val Zn = 1.08883
    private const val Eps = 216.0 / 24389.0
    private const val Kappa = 24389.0 / 27.0

    private fun f(t: Double): Double = if (t > Eps) cbrt(t) else (Kappa * t + 16.0) / 116.0

    private fun fInv(t: Double): Double {
        val t3 = t * t * t
        return if (t3 > Eps) t3 else (116.0 * t - 16.0) / Kappa
    }

    /** sRGB（0..1）→ Lab：L 0..100，a / b 大约 −128..127 */
    fun srgbToLab(r: Float, g: Float, b: Float): DoubleArray {
        val lr = toLinear(r.toDouble())
        val lg = toLinear(g.toDouble())
        val lb = toLinear(b.toDouble())
        val x = 0.4124564 * lr + 0.3575761 * lg + 0.1804375 * lb
        val y = 0.2126729 * lr + 0.7151522 * lg + 0.0721750 * lb
        val z = 0.0193339 * lr + 0.1191920 * lg + 0.9503041 * lb
        val fx = f(x / Xn)
        val fy = f(y / Yn)
        val fz = f(z / Zn)
        return doubleArrayOf(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz))
    }

    /**
     * LCH（L 0..100，C ≥ 0，h 角度）→ sRGB。显示不出来时保持 L 和 h，二分找最大能显示的 C。
     * 结果每个分量都在 0..1（来自色域内的线性值，不是截出来的）；全局部标量运算，每像素零堆分配。
     */
    fun lchToSrgb(l: Double, c: Double, hDeg: Double, out: FloatArray) {
        val fy = (l + 16.0) / 116.0
        val yVal = Yn * (if (l > Kappa * Eps) fy * fy * fy else l / Kappa)
        val h = Math.toRadians(hDeg)
        val ca = cos(h)
        val sa = sin(h)

        fun linearR(x: Double, z: Double): Double = 3.2404542 * x - 1.5371385 * yVal - 0.4985314 * z
        fun linearG(x: Double, z: Double): Double = -0.9692660 * x + 1.8760108 * yVal + 0.0415560 * z
        fun linearB(x: Double, z: Double): Double = 0.0556434 * x - 0.2040259 * yVal + 1.0572252 * z

        var x = Xn * fInv(fy + (c * ca) / 500.0)
        var z = Zn * fInv(fy - (c * sa) / 200.0)
        var lr = linearR(x, z)
        var lg = linearG(x, z)
        var lb = linearB(x, z)
        if (lr < 0.0 || lr > 1.0 || lg < 0.0 || lg > 1.0 || lb < 0.0 || lb > 1.0) {
            var lo = 0.0
            var hi = c
            repeat(18) {
                val mid = (lo + hi) * 0.5
                val mx = Xn * fInv(fy + (mid * ca) / 500.0)
                val mz = Zn * fInv(fy - (mid * sa) / 200.0)
                val mr = linearR(mx, mz)
                val mg = linearG(mx, mz)
                val mb = linearB(mx, mz)
                if (mr in 0.0..1.0 && mg in 0.0..1.0 && mb in 0.0..1.0) lo = mid else hi = mid
            }
            x = Xn * fInv(fy + (lo * ca) / 500.0)
            z = Zn * fInv(fy - (lo * sa) / 200.0)
            lr = linearR(x, z)
            lg = linearG(x, z)
            lb = linearB(x, z)
            if (lr < 0.0 || lr > 1.0 || lg < 0.0 || lg > 1.0 || lb < 0.0 || lb > 1.0) {
                // 只有 L 在两端时会到这里（彩度 0 的灰在浮点上差一点点）：直接用这个明度的灰
                lr = yVal
                lg = yVal
                lb = yVal
            }
        }
        out[0] = fromLinear(lr).toFloat()
        out[1] = fromLinear(lg).toFloat()
        out[2] = fromLinear(lb).toFloat()
    }

    /** Lab → sRGB，色域外同样按 LCH 降彩度映射回来 */
    fun labToSrgb(l: Double, a: Double, b: Double, out: FloatArray) {
        lchToSrgb(l, hypot(a, b), Math.toDegrees(atan2(b, a)), out)
    }

    /** sRGB → LCH：L、C、h（0..360） */
    fun srgbToLch(r: Float, g: Float, b: Float): DoubleArray {
        val lab = srgbToLab(r, g, b)
        var h = Math.toDegrees(atan2(lab[2], lab[1]))
        if (h < 0) h += 360.0
        return doubleArrayOf(lab[0], hypot(lab[1], lab[2]), h)
    }

    /** HCT → ARGB：materialkolor 自己会把彩度降到能显示的最大值 */
    fun hctToArgb(hue: Double, chroma: Double, tone: Double): Int = Hct.from(hue, chroma, tone).toInt()

    /** ARGB → HCT：色相、彩度、色调 */
    fun argbToHct(argb: Int): DoubleArray {
        val h = Hct.fromInt(argb)
        return doubleArrayOf(h.hue, h.chroma, h.tone)
    }
}

/** HSB/HSV → ARGB（h 角度 0..360，s、v 0..1）：纯标量计算，零 ColorSpace 分配 */
internal fun hsvToArgb(h: Float, s: Float, v: Float): Int {
    val sat = s.coerceIn(0f, 1f)
    val value = v.coerceIn(0f, 1f)
    val c = value * sat
    val hue = h.mod(360f) / 60f
    val x = c * (1f - abs(hue.mod(2f) - 1f))
    val m = value - c
    val r: Float
    val g: Float
    val b: Float
    when (hue.toInt()) {
        0 -> {
            r = c
            g = x
            b = 0f
        }

        1 -> {
            r = x
            g = c
            b = 0f
        }

        2 -> {
            r = 0f
            g = c
            b = x
        }

        3 -> {
            r = 0f
            g = x
            b = c
        }

        4 -> {
            r = x
            g = 0f
            b = c
        }

        else -> {
            r = c
            g = 0f
            b = x
        }
    }
    return ColorSpaces.argb(r + m, g + m, b + m)
}

/**
 * RGB（0..1）→ HSB/HSV：h 0..360，s、v 0..1。
 * 灰阶（max == min）无色相定义时继承 [fallbackHue]，避免黑白灰跳回 0° 大红。
 */
internal fun rgbToHsv(r: Float, g: Float, b: Float, fallbackHue: Float = 0f, out: FloatArray = FloatArray(3)): FloatArray {
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val s = if (max <= 1e-6f) 0f else (d / max).coerceIn(0f, 1f)
    val h = if (d <= 1e-6f) {
        fallbackHue.coerceIn(0f, 360f)
    } else {
        var deg = when (max) {
            r -> 60f * (((g - b) / d).mod(6f))
            g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        if (deg < 0f) deg += 360f
        // 当上一帧停在 360° 右边界且新颜色色相仍在 0°/360° 邻域内时保留 360°，避免滑条或平面游标左跳
        if (fallbackHue >= 359.99f && (deg <= 0.5f || deg >= 359.5f)) 360f else deg
    }
    out[0] = h
    out[1] = s
    out[2] = max.coerceIn(0f, 1f)
    return out
}

/** Color → HSB/HSV：h 0..360，s、v 0..1 */
internal fun argbToHsv(c: Color, fallbackHue: Float = 0f): FloatArray = rgbToHsv(c.red, c.green, c.blue, fallbackHue)

/** HSL → ARGB（h 角度，s、l 0..1）：纯标量计算，零 ColorSpace 校验开销 */
internal fun hslToArgb(h: Float, s: Float, l: Float): Int {
    val sat = s.coerceIn(0f, 1f)
    val lit = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * lit - 1f)) * sat
    val hue = h.mod(360f) / 60f
    val x = c * (1f - abs(hue.mod(2f) - 1f))
    val m = lit - c / 2f
    val r: Float
    val g: Float
    val b: Float
    when (hue.toInt()) {
        0 -> {
            r = c
            g = x
            b = 0f
        }

        1 -> {
            r = x
            g = c
            b = 0f
        }

        2 -> {
            r = 0f
            g = c
            b = x
        }

        3 -> {
            r = 0f
            g = x
            b = c
        }

        4 -> {
            r = x
            g = 0f
            b = c
        }

        else -> {
            r = c
            g = 0f
            b = x
        }
    }
    return ColorSpaces.argb(r + m, g + m, b + m)
}

/** ARGB → HSL：h 0..360，s、l 0..1；灰阶时色相继承 [fallbackHue] */
internal fun argbToHsl(c: Color, fallbackHue: Float = 0f): FloatArray {
    val r = c.red
    val g = c.green
    val b = c.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    if (d < 1e-6f) return floatArrayOf(fallbackHue.coerceIn(0f, 360f), 0f, l)
    val s = (d / (1f - abs(2f * l - 1f))).coerceIn(0f, 1f)
    var h = when (max) {
        r -> 60f * (((g - b) / d).mod(6f))
        g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    if (h < 0f) h += 360f
    if (fallbackHue >= 359.99f && (h <= 0.5f || h >= 359.5f)) h = 360f
    return floatArrayOf(h, s, l)
}

/**
 * 色谱的一种色彩模型：平面两个轴 + 滑条一个轴，三个都归一化到 0..1。
 * - [HSB]：横轴饱和度 S，纵轴 1 - V（上亮下黑），滑条调色相 0°..360°（支持 GPU 双层解析渐变直绘）
 * - [HSL]：横轴色相，纵轴 1 - L（上白下黑），滑条调饱和度 0%..100%
 * - [HCT]：横轴色相，纵轴 1 - Tone/100，滑条调彩度 0..150
 * - [Lab]：横轴 a（绿 → 红），纵轴 b（黄 → 蓝），滑条调明度 L 0..100
 * - [LCH]：横轴色相，纵轴 1 - L/100，滑条调彩度 C 0..150
 */
internal enum class SpectrumModel(val sliderLabel: MochiString, val sliderMax: Int, val sliderSuffix: String) {
    HSB(MochiString.Hue, 360, "°"),
    HSL(MochiString.Saturation, 100, "%"),
    HCT(MochiString.Chroma, 150, ""),
    Lab(MochiString.Lightness, 100, ""),
    LCH(MochiString.Chroma, 150, ""),
    ;

    /** 平面上 (x, y)、滑条 z 处的颜色（ARGB，已映射到 sRGB 色域内） */
    fun argb(x: Float, y: Float, z: Float, scratch: FloatArray = FloatArray(3)): Int = when (this) {
        HSB -> hsvToArgb(z * 360f, x, 1f - y)

        HSL -> hslToArgb(x * 360f, z, 1f - y)

        HCT -> ColorSpaces.hctToArgb(x * 360.0, z * 150.0, (1f - y) * 100.0)

        Lab -> {
            ColorSpaces.labToSrgb(z * 100.0, (x * 2f - 1f) * 128.0, (1f - y * 2f) * 128.0, scratch)
            ColorSpaces.argb(scratch[0], scratch[1], scratch[2])
        }

        LCH -> {
            ColorSpaces.lchToSrgb((1f - y) * 100.0, z * 150.0, x * 360.0, scratch)
            ColorSpaces.argb(scratch[0], scratch[1], scratch[2])
        }
    }

    /** 颜色在这个模型里的位置 (x, y, z) */
    fun locate(c: Color): FloatArray = when (this) {
        HSB -> {
            val hsv = argbToHsv(c)
            floatArrayOf(hsv[1], 1f - hsv[2], hsv[0] / 360f)
        }

        HSL -> {
            val hsl = argbToHsl(c)
            floatArrayOf(hsl[0] / 360f, 1f - hsl[2], hsl[1])
        }

        HCT -> {
            val h = ColorSpaces.argbToHct(c.toArgb())
            floatArrayOf((h[0] / 360.0).toFloat(), (1.0 - h[2] / 100.0).toFloat(), (h[1] / 150.0).toFloat().coerceAtMost(1f))
        }

        Lab -> {
            val lab = ColorSpaces.srgbToLab(c.red, c.green, c.blue)
            floatArrayOf((lab[1] / 256.0 + 0.5).toFloat(), (0.5 - lab[2] / 256.0).toFloat(), (lab[0] / 100.0).toFloat())
        }

        LCH -> {
            val lch = ColorSpaces.srgbToLch(c.red, c.green, c.blue)
            floatArrayOf((lch[2] / 360.0).toFloat(), (1.0 - lch[0] / 100.0).toFloat(), (lch[1] / 150.0).toFloat().coerceAtMost(1f))
        }
    }

    /** 滑条在 z 时整张平面的样子（小图，画的时候双线性放大） */
    fun render(z: Float, w: Int, h: Int, out: IntArray = IntArray(w * h), active: () -> Boolean): IntArray? {
        val scratch = FloatArray(3)
        for (j in 0 until h) {
            if (!active()) return null
            val y = (j + 0.5f) / h
            for (i in 0 until w) out[j * w + i] = argb((i + 0.5f) / w, y, z, scratch)
        }
        return out
    }
}
