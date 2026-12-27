// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.effect.elastic.MochiFollowSpring

/**
 * 选色面板单次打开期间的连续色彩状态机。
 *
 * 将连续色相 [hue]（0..360，保留 360° 右边界）、HSB 分量、未预乘 24 位底色 [rgbArgb]、不透明度 [alpha]
 * 以及当前色谱模型的三维坐标 `(planeX, planeY, planeZ)` 统一收口在面板顶层：
 * 1. 切换「网格 / 色谱 / 滑块」或切换色彩模型时，连续色相与平面坐标不随子组件卸载而丢失；
 * 2. 拖至纯黑（V=0 / L=0）、纯白（S=0 / L=1）、灰阶或全透明（alpha=0）时保留原有色相与底色，不跳回 0° 大红或纯黑；
 * 3. 初始色或外部/网格选入纯白、纯黑后切入 HSL / HCT / LCH 时，赋予饱满的第三维饱和度/彩度，避免 2D 色谱退化为纯灰墙；
 * 4. 仅当外部传入的 RGB 与本会话最近一次发出的 [lastEmittedRgb] 不同时才反推内部坐标，消除 8-bit 往返量化抖动。
 */
@Stable
internal class ColorPickerSession(initial: Color, initialModel: SpectrumModel = SpectrumModel.HSB, supportsAlpha: Boolean = true) {
    /** 打开本次面板时的初始颜色（用于底部原色/当前色对比与一键还原） */
    var initialColor: Color by mutableStateOf(normalizeAlpha(initial, supportsAlpha))
        private set

    /** 连续色相角度（0f..360f，允许停留在 360f 右端点而不回绕为 0f） */
    var hue: Float by mutableFloatStateOf(0f)
        private set

    /** HSB 连续饱和度（0f..1f） */
    var hsbS: Float by mutableFloatStateOf(0f)
        private set

    /** HSB 连续明度（0f..1f） */
    var hsbV: Float by mutableFloatStateOf(1f)
        private set

    /** 不透明度（0f..1f） */
    var alpha: Float by mutableFloatStateOf(if (supportsAlpha) initial.alpha.coerceIn(0f, 1f) else 1f)
        private set

    /** 未预乘的不透明底色 ARGB（恒为 0xFFRRGGBB），即使 alpha == 0f 也完整保留 RGB 通道 */
    var rgbArgb: Int by mutableIntStateOf(0xFFFFFFFF.toInt())
        private set

    /** 当前激活的色谱模型及其平面与滑条归一化坐标 (0f..1f) */
    var planeModel: SpectrumModel by mutableStateOf(initialModel)
        private set
    var planeX: Float by mutableFloatStateOf(0f)
        private set
    var planeY: Float by mutableFloatStateOf(0f)
        private set
    var planeZ: Float by mutableFloatStateOf(1f)
        private set

    /** 最近一次向外部回调发出的 24 位 RGB（0x00RRGGBB）与 alpha，用于识别外部主动改色 */
    var lastEmittedRgb: Int = 0
        private set
    var lastEmittedAlpha: Float = 1f
        private set

    private var savedHslS: Float = DefaultVividHslS
    private var savedChromaZ: Float = DefaultVividChromaZ
    private val scratch = FloatArray(3)

    init {
        applyExternalColor(normalizeAlpha(initial, supportsAlpha), supportsAlpha, fallbackHue = 0f)
    }

    /** 当前不透明实色（供二维色板游标、放大镜、滑块渐变端点绘制） */
    val opaqueColor: Color
        get() = Color(rgbArgb)

    /** 合成当前 [alpha] 后的输出颜色（直通未预乘浮点通道，alpha=0 时仍保留底层 RGB） */
    val currentColor: Color
        get() {
            val r = ((rgbArgb ushr 16) and 0xFF) / 255f
            val g = ((rgbArgb ushr 8) and 0xFF) / 255f
            val b = (rgbArgb and 0xFF) / 255f
            return Color(r, g, b, alpha)
        }

    /** 面板重新打开时刷新基准初始色与内部状态 */
    fun resetForOpen(color: Color, supportsAlpha: Boolean) {
        val normalized = normalizeAlpha(color, supportsAlpha)
        initialColor = normalized
        applyExternalColor(normalized, supportsAlpha, fallbackHue = hue)
    }

    /** 同步外部 `color`：RGB 与 [lastEmittedRgb] 相同时绝不覆盖连续色相与平面坐标；灰阶继承当前 [hue] */
    fun syncExternal(color: Color, supportsAlpha: Boolean) {
        val extRgb = color.toArgb() and 0x00FFFFFF
        val extAlpha = if (supportsAlpha) color.alpha.coerceIn(0f, 1f) else 1f
        if (extRgb != lastEmittedRgb) {
            applyExternalColor(color, supportsAlpha, fallbackHue = hue)
        } else if (abs(extAlpha - lastEmittedAlpha) > AlphaSyncTolerance) {
            alpha = extAlpha
            lastEmittedAlpha = extAlpha
        }
    }

    /** 切换色谱二级模型（HSB / HSL / HCT / Lab / LCH），将当前颜色与连续色相无损映射到新模型 */
    fun selectSpectrumModel(model: SpectrumModel) {
        if (planeModel == model) return
        planeModel = model
        syncPlaneFromCurrentState(model)
    }

    /** 在色谱平面或第三维滑条上拾色（直接锚定手指坐标，不反推回跳） */
    fun pickFromSpectrum(model: SpectrumModel, x: Float, y: Float, z: Float): Color {
        if (planeModel != model) planeModel = model
        val nx = x.coerceIn(0f, 1f)
        val ny = y.coerceIn(0f, 1f)
        val nz = z.coerceIn(0f, 1f)
        planeX = nx
        planeY = ny
        planeZ = nz

        if (model == SpectrumModel.HSB) {
            hsbS = nx
            hsbV = 1f - ny
            hue = nz * 360f
            rgbArgb = hsvToArgb(hue, hsbS, hsbV)
        } else {
            if (model == SpectrumModel.HSL && nz > 0.01f) savedHslS = nz
            if ((model == SpectrumModel.HCT || model == SpectrumModel.LCH) && nz > 0.01f) savedChromaZ = nz
            rgbArgb = model.argb(nx, ny, nz, scratch)
            val c = Color(rgbArgb)
            val fallback = if (model == SpectrumModel.HSL || model == SpectrumModel.LCH) nx * 360f else hue
            val hsv = rgbToHsv(c.red, c.green, c.blue, fallbackHue = fallback, out = scratch)
            hue = hsv[0]
            if (hsv[2] > 1e-5f) {
                hsbS = hsv[1]
            }
            hsbV = hsv[2]
        }
        return markEmitted()
    }

    /** 在「滑块 → HSB」模式下更新连续 HSB 分量（V=0 或 S=0 时完整保留另外两个维度） */
    fun updateHsb(newHue: Float = hue, newS: Float = hsbS, newV: Float = hsbV): Color {
        hue = newHue.coerceIn(0f, 360f)
        hsbS = newS.coerceIn(0f, 1f)
        hsbV = newV.coerceIn(0f, 1f)
        rgbArgb = hsvToArgb(hue, hsbS, hsbV)
        syncPlaneFromCurrentState(planeModel)
        return markEmitted()
    }

    /** 在「滑块 → RGB」模式下更新单通道或三通道（0f..1f），灰阶时保留原有 [hue] */
    fun updateRgb(
        red: Float = ((rgbArgb ushr 16) and 0xFF) / 255f,
        green: Float = ((rgbArgb ushr 8) and 0xFF) / 255f,
        blue: Float = (rgbArgb and 0xFF) / 255f,
    ): Color {
        val nextArgb = ColorSpaces.argb(red, green, blue)
        rgbArgb = nextArgb
        val c = Color(nextArgb)
        val prevS = hsbS
        val hsv = rgbToHsv(c.red, c.green, c.blue, fallbackHue = hue, out = scratch)
        hue = hsv[0]
        hsbS = if (hsv[2] <= 1e-5f) prevS else hsv[1]
        hsbV = hsv[2]
        rememberChromaticSaturation(c)
        syncPlaneFromCurrentState(planeModel)
        return markEmitted()
    }

    /** 更新不透明度（0f..1f），绝不改动 [hue]、[hsbS]、[hsbV]、[rgbArgb] 与平面坐标 */
    fun updateAlpha(newAlpha: Float): Color {
        alpha = newAlpha.coerceIn(0f, 1f)
        return markEmitted()
    }

    /** 从网格点选不透明色（保留当前 [alpha]，若点中首行黑白灰格则继承当前 [hue]） */
    fun selectGridColor(gridColor: Color): Color {
        applyRgbOnly(gridColor, fallbackHue = hue)
        return markEmitted()
    }

    /** 从「最近使用」或「原色还原」选中完整颜色 */
    fun selectFullColor(target: Color, supportsAlpha: Boolean): Color {
        applyExternalColor(target, supportsAlpha, fallbackHue = hue)
        return markEmitted()
    }

    /** 一键还原至打开面板时的 [initialColor] */
    fun revertToInitial(supportsAlpha: Boolean): Color = selectFullColor(initialColor, supportsAlpha)

    /** 应用解析成功的 Hex 色值（6 位仅改底色保留当前 alpha，8 位同时更新 alpha） */
    fun applyParsedHex(parsed: ParsedHexColor, supportsAlpha: Boolean): Color {
        applyRgbOnly(Color(parsed.rgbArgb), fallbackHue = hue)
        if (supportsAlpha && parsed.alpha != null) {
            alpha = parsed.alpha.coerceIn(0f, 1f)
        }
        return markEmitted()
    }

    private fun applyExternalColor(color: Color, supportsAlpha: Boolean, fallbackHue: Float) {
        alpha = if (supportsAlpha) color.alpha.coerceIn(0f, 1f) else 1f
        applyRgbOnly(color, fallbackHue)
        lastEmittedRgb = rgbArgb and 0x00FFFFFF
        lastEmittedAlpha = alpha
    }

    private fun applyRgbOnly(color: Color, fallbackHue: Float) {
        val rawRgb = color.toArgb() and 0x00FFFFFF
        rgbArgb = (0xFF shl 24) or rawRgb
        val opaque = Color(rgbArgb)
        val prevS = hsbS
        val hsv = rgbToHsv(opaque.red, opaque.green, opaque.blue, fallbackHue = fallbackHue, out = scratch)
        hue = hsv[0]
        hsbS = if (hsv[2] <= 1e-5f) prevS else hsv[1]
        hsbV = hsv[2]
        rememberChromaticSaturation(opaque)
        syncPlaneFromCurrentState(planeModel)
    }

    private fun rememberChromaticSaturation(opaque: Color) {
        val max = maxOf(opaque.red, opaque.green, opaque.blue)
        val min = minOf(opaque.red, opaque.green, opaque.blue)
        val l = (max + min) * 0.5f
        if (max - min > 1e-4f && l > ExtremeLightnessEps && l < 1f - ExtremeLightnessEps) {
            val hsl = argbToHsl(opaque, hue)
            if (hsl[1] > 0.05f) savedHslS = hsl[1]
            val hct = ColorSpaces.argbToHct(opaque.toArgb())
            val cz = (hct[1] / 150.0).toFloat().coerceIn(0f, 1f)
            if (cz > 0.05f) savedChromaZ = cz
        }
    }

    private fun syncPlaneFromCurrentState(model: SpectrumModel) {
        val opaque = Color(rgbArgb)
        val r = opaque.red
        val g = opaque.green
        val b = opaque.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val isGray = (max - min) < 1e-5f
        val l = (max + min) * 0.5f
        val extremeBW = l <= ExtremeLightnessEps || l >= 1f - ExtremeLightnessEps

        when (model) {
            SpectrumModel.HSB -> {
                planeX = hsbS.coerceIn(0f, 1f)
                planeY = (1f - hsbV).coerceIn(0f, 1f)
                planeZ = (hue / 360f).coerceIn(0f, 1f)
            }

            SpectrumModel.HSL -> {
                val hsl = argbToHsl(opaque, fallbackHue = hue)
                planeX = preserveRightEdgeX((hsl[0] / 360f).coerceIn(0f, 1f))
                planeY = (1f - hsl[2]).coerceIn(0f, 1f)
                planeZ = if (extremeBW) savedHslS.coerceAtLeast(DefaultVividHslS) else hsl[1].coerceIn(0f, 1f)
            }

            SpectrumModel.HCT -> {
                if (isGray) {
                    planeX = (hue / 360f).coerceIn(0f, 1f)
                    if (extremeBW) {
                        planeY = if (l <= ExtremeLightnessEps) 1f else 0f
                        planeZ = savedChromaZ.coerceAtLeast(DefaultVividChromaZ)
                    } else {
                        val hct = ColorSpaces.argbToHct(rgbArgb)
                        planeY = (1.0 - hct[2] / 100.0).toFloat().coerceIn(0f, 1f)
                        planeZ = 0f
                    }
                } else {
                    val hct = ColorSpaces.argbToHct(rgbArgb)
                    planeX = preserveRightEdgeX((hct[0] / 360.0).toFloat().coerceIn(0f, 1f))
                    planeY = (1.0 - hct[2] / 100.0).toFloat().coerceIn(0f, 1f)
                    planeZ = (hct[1] / 150.0).toFloat().coerceIn(0f, 1f)
                }
            }

            SpectrumModel.Lab -> {
                val loc = SpectrumModel.Lab.locate(opaque)
                planeX = loc[0].coerceIn(0f, 1f)
                planeY = loc[1].coerceIn(0f, 1f)
                planeZ = loc[2].coerceIn(0f, 1f)
            }

            SpectrumModel.LCH -> {
                if (isGray) {
                    planeX = (hue / 360f).coerceIn(0f, 1f)
                    if (extremeBW) {
                        planeY = if (l <= ExtremeLightnessEps) 1f else 0f
                        planeZ = savedChromaZ.coerceAtLeast(DefaultVividChromaZ)
                    } else {
                        val lch = ColorSpaces.srgbToLch(r, g, b)
                        planeY = (1.0 - lch[0] / 100.0).toFloat().coerceIn(0f, 1f)
                        planeZ = 0f
                    }
                } else {
                    val lch = ColorSpaces.srgbToLch(r, g, b)
                    planeX = preserveRightEdgeX((lch[2] / 360.0).toFloat().coerceIn(0f, 1f))
                    planeY = (1.0 - lch[0] / 100.0).toFloat().coerceIn(0f, 1f)
                    planeZ = (lch[1] / 150.0).toFloat().coerceIn(0f, 1f)
                }
            }
        }
    }

    private fun preserveRightEdgeX(rawX: Float): Float =
        if ((hue >= 359.99f || planeX >= 0.9999f) && (rawX <= 0.002f || rawX >= 0.998f)) 1f else rawX

    private fun markEmitted(): Color {
        lastEmittedRgb = rgbArgb and 0x00FFFFFF
        lastEmittedAlpha = alpha
        return currentColor
    }

    companion object {
        private const val ExtremeLightnessEps = 0.005f
        private const val DefaultVividHslS = 1f
        private const val DefaultVividChromaZ = 0.65f
        private const val AlphaSyncTolerance = 0.003f

        private fun normalizeAlpha(color: Color, supportsAlpha: Boolean): Color = if (supportsAlpha) color else color.copy(alpha = 1f)
    }
}

/** 跟手浮起预览圆盘状态：手指触点坐标 1:1 实时记录，无滞后 */
@Stable
internal class ColorLoupeState {
    var active: Boolean by mutableStateOf(false)
        private set
    var touchX: Float by mutableFloatStateOf(0f)
        private set
    var touchY: Float by mutableFloatStateOf(0f)
        private set

    fun show(pos: Offset, width: Float, height: Float) {
        touchX = pos.x.coerceIn(0f, width.coerceAtLeast(0f))
        touchY = pos.y.coerceIn(0f, height.coerceAtLeast(0f))
        active = true
    }

    fun move(pos: Offset, width: Float, height: Float) {
        touchX = pos.x.coerceIn(0f, width.coerceAtLeast(0f))
        touchY = pos.y.coerceIn(0f, height.coerceAtLeast(0f))
    }

    fun hide() {
        active = false
    }
}

/** 通道渐变滑块弹簧跟随状态：静止时零常驻协程 */
@Stable
internal class ChannelSliderAnimState(initial: Float) {
    var pos by mutableFloatStateOf(initial)
        private set
    var press by mutableFloatStateOf(0f)
        private set
    var target: Float = initial
    var held: Boolean = false
    var dragging: Boolean = false
    var reduceMotion: Boolean = false
    private var loop: Job? = null
    val isRunning: Boolean get() = loop?.isActive == true

    fun ensureRunning(scope: CoroutineScope) {
        if (loop?.isActive == true) return
        loop = scope.launch {
            val posSpring = MochiFollowSpring(0.18f, 0.88f)
            val pressSpring = MochiFollowSpring(0.22f, 0.72f)
            posSpring.snapTo(Offset(pos, 0f))
            pressSpring.snapTo(Offset(press, 0f))
            while (true) {
                val t = target
                val pTarget = if (held) 1f else 0f
                if (reduceMotion) {
                    pos = t
                    press = pTarget
                    break
                }
                if (abs(pos - t) < 0.0003f && abs(posSpring.velocity.x) < 0.005f &&
                    abs(press - pTarget) < 0.002f && abs(pressSpring.velocity.x) < 0.01f
                ) {
                    pos = t
                    press = pTarget
                    break
                }
                val dt = posSpring.awaitFrameDelta()
                posSpring.response = if (dragging) 0.06f else 0.18f
                pos = posSpring.step(Offset(t, 0f), dt).x
                press = pressSpring.step(Offset(pTarget, 0f), dt).x.coerceAtLeast(0f)
            }
        }
    }
}

/** Hex 解析结果：[rgbArgb] 为 0xFFRRGGBB；[alpha] 非空表示输入了 8 位 RRGGBBAA，为空表示保留当前不透明度 */
internal data class ParsedHexColor(val rgbArgb: Int, val alpha: Float?)

internal fun colorWellSwatches(presets: List<Color>, recents: List<Color>, supportsAlpha: Boolean): List<Color> =
    (presets.asSequence() + recents.asSequence())
        .filter { it != Color.Unspecified }
        .map { if (supportsAlpha) it else it.copy(alpha = 1f) }
        .distinctBy { it.toArgb() }
        .take(MochiColorPickerDefaults.RecentCount)
        .toList()

// 只在带 0x 前缀时把首字节当作透明度。裸八位和 # 前缀仍然是 RRGGBBAA。
private fun androidHexDigits(raw: String, supportsAlpha: Boolean): String? {
    val text = raw.trim()
    if (!text.startsWith("0x", ignoreCase = true)) return null
    val digits = text.substring(2).uppercase(Locale.ROOT)
    if (digits.any { !it.isHexDigit() }) return null
    return when (digits.length) {
        6 -> digits
        8 -> digits.substring(2) + if (supportsAlpha) digits.take(2) else ""
        else -> null
    }
}

/** 编辑时保留尚未输完的 0x 前缀。六位 Android 色值等提交再解析，以免接下来的两位被误当成尾部透明度。 */
internal fun editingHexDigits(raw: String, supportsAlpha: Boolean): String {
    val text = raw.trim()
    if (text.startsWith("0x", ignoreCase = true)) {
        val digits = text.drop(2).filter { it.isHexDigit() }.take(8).uppercase(Locale.ROOT)
        if (digits.length < 8) return "0x$digits"
        return sanitizeHexInput("0x$digits", supportsAlpha)
    }
    return sanitizeHexInput(raw, supportsAlpha)
}

/** 剥离 `#`、过滤非十六进制字符、转大写并按是否支持透明度限制最大长度（6 或 8 位） */
internal fun sanitizeHexInput(raw: String, supportsAlpha: Boolean): String {
    androidHexDigits(raw, supportsAlpha)?.let { return it }
    val maxLen = if (supportsAlpha) 8 else 6
    val sb = StringBuilder(minOf(raw.length, maxLen))
    for (i in raw.indices) {
        val ch = raw[i]
        val upper = when (ch) {
            in '0'..'9', in 'A'..'F' -> ch
            in 'a'..'f' -> (ch.code - 32).toChar()
            else -> continue
        }
        sb.append(upper)
        if (sb.length == maxLen) break
    }
    return sb.toString()
}

/** 编辑过程中的实时解析：仅当满 6 位（或 [supportsAlpha] 下满 8 位）时立即生效，不打断半成品输入 */
internal fun parseRealtimeHex(sanitized: String, supportsAlpha: Boolean): ParsedHexColor? {
    if (sanitized.startsWith("0x", ignoreCase = true)) return null
    val clean = sanitizeHexInput(sanitized, supportsAlpha)
    if (clean.length != sanitized.trimStart('#').length) {
        val stripped = sanitized.replace("#", "")
        if (stripped.any { !it.isHexDigit() }) return null
    }
    return when {
        clean.length == 6 -> {
            val rgb = clean.toIntOrNull(16) ?: return null
            ParsedHexColor((0xFF shl 24) or rgb, alpha = null)
        }

        supportsAlpha && clean.length == 8 -> {
            val full = clean.toLongOrNull(16) ?: return null
            val rgb = ((full ushr 8) and 0x00FFFFFFL).toInt()
            val a = (full and 0xFFL).toInt() / 255f
            ParsedHexColor((0xFF shl 24) or rgb, alpha = a)
        }

        else -> null
    }
}

/** 回车或失焦提交解析：除 6/8 位外额外支持 3 位简写 `RGB -> RRGGBB`（保留当前 alpha） */
internal fun parseCommittedHex(raw: String, supportsAlpha: Boolean): ParsedHexColor? {
    val stripped = androidHexDigits(raw, supportsAlpha) ?: raw.trim().removePrefix("#")
    if (stripped.isEmpty() || stripped.any { !it.isHexDigit() }) return null
    val upper = stripped.uppercase(Locale.ROOT)
    return when {
        upper.length == 3 -> {
            val r = upper[0].digitToInt(16)
            val g = upper[1].digitToInt(16)
            val b = upper[2].digitToInt(16)
            val rgb = ((r * 17) shl 16) or ((g * 17) shl 8) or (b * 17)
            ParsedHexColor((0xFF shl 24) or rgb, alpha = null)
        }

        upper.length == 6 -> {
            val rgb = upper.toIntOrNull(16) ?: return null
            ParsedHexColor((0xFF shl 24) or rgb, alpha = null)
        }

        supportsAlpha && upper.length == 8 -> {
            val full = upper.toLongOrNull(16) ?: return null
            val rgb = ((full ushr 8) and 0x00FFFFFFL).toInt()
            val a = (full and 0xFFL).toInt() / 255f
            ParsedHexColor((0xFF shl 24) or rgb, alpha = a)
        }

        else -> null
    }
}

/** 将当前有效底色与不透明度格式化为大写十六进制数字串（不含 `#` 前缀；满不透明时 6 位，半透明时 8 位 `RRGGBBAA`） */
internal fun formatHexDigits(rgbArgb: Int, alpha: Float, supportsAlpha: Boolean): String {
    val rgb = rgbArgb and 0x00FFFFFF
    val alphaByte = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return if (supportsAlpha && alphaByte < 255) {
        String.format(Locale.ROOT, "%06X%02X", rgb, alphaByte)
    } else {
        String.format(Locale.ROOT, "%06X", rgb)
    }
}

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
