// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import java.io.InputStream
import java.util.Collections
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** 一段路径：flags 的位 1 = 填充、2 = 描边、4 = evenOdd、8/16 = 圆 / 方线头、32/64 = 圆 / 斜角拐角；[rotation] 绕 ([px], [py]) 转 */
@Immutable
internal class IconPath(val d: String, val flags: Int, val width: Float, val rotation: Float, val px: Float, val py: Float)

/** 名称解析结果：[canonical] 为 Lucide 主图标名，[style] 为剥离 `-outline` / `-sharp` 后缀后的有效样式 */
internal class ResolvedIcon(val canonical: String, val style: MochiIconStyle)

/** 解析资源里的一行：`flags,线宽[,旋转角,支点x,支点y]|d`，用制表符分开每段路径（下标直扫免 split 集合分配） */
internal fun parseIconLine(line: CharSequence): List<IconPath> = parseIconLine(line, 0, line.length)

private fun parseIconLine(line: CharSequence, start: Int, end: Int): List<IconPath> {
    if (start >= end) return emptyList()
    var count = 1
    for (i in start until end) if (line[i] == '\t') count++
    val out = ArrayList<IconPath>(count)
    var segStart = start
    while (segStart <= end) {
        var segEnd = indexOfChar(line, '\t', segStart, end)
        if (segEnd < 0) segEnd = end
        if (segEnd > segStart) {
            val bar = indexOfChar(line, '|', segStart, segEnd)
            val c1 = indexOfChar(line, ',', segStart, bar)
            val flags = parseIntRange(line, segStart, c1)
            val c2 = indexOfChar(line, ',', c1 + 1, bar)
            val width: Float
            var rotation = 0f
            var px = 0f
            var py = 0f
            if (c2 < 0) {
                width = parseFloatRange(line, c1 + 1, bar)
            } else {
                width = parseFloatRange(line, c1 + 1, c2)
                val c3 = indexOfChar(line, ',', c2 + 1, bar)
                if (c3 < 0) {
                    rotation = parseFloatRange(line, c2 + 1, bar)
                } else {
                    rotation = parseFloatRange(line, c2 + 1, c3)
                    val c4 = indexOfChar(line, ',', c3 + 1, bar)
                    if (c4 < 0) {
                        px = parseFloatRange(line, c3 + 1, bar)
                    } else {
                        px = parseFloatRange(line, c3 + 1, c4)
                        py = parseFloatRange(line, c4 + 1, bar)
                    }
                }
            }
            out.add(IconPath(line.substring(bar + 1, segEnd), flags, width, rotation, px, py))
        }
        segStart = segEnd + 1
    }
    return out
}

private fun indexOfChar(s: CharSequence, ch: Char, from: Int, to: Int): Int {
    for (i in from until to) if (s[i] == ch) return i
    return -1
}

private fun parseIntRange(s: CharSequence, from: Int, to: Int): Int {
    var i = from
    var neg = false
    if (i < to && s[i] == '-') {
        neg = true
        i++
    }
    var v = 0
    while (i < to) {
        v = v * 10 + (s[i] - '0')
        i++
    }
    return if (neg) -v else v
}

private fun parseFloatRange(s: CharSequence, from: Int, to: Int): Float {
    // 线宽常见为整数或简单小数（如 0、1.5、2.15），无科学计数法时走无分配解析
    var dot = -1
    for (i in from until to) {
        val c = s[i]
        if (c == '.') {
            if (dot >= 0) return s.substring(from, to).toFloat()
            dot = i
        } else if (c == 'e' || c == 'E') {
            return s.substring(from, to).toFloat()
        }
    }
    if (dot < 0) return parseIntRange(s, from, to).toFloat()
    var i = from
    var neg = false
    if (i < to && s[i] == '-') {
        neg = true
        i++
    }
    var whole = 0L
    while (i < dot) {
        whole = whole * 10L + (s[i] - '0')
        i++
    }
    var frac = 0L
    var div = 1f
    i = dot + 1
    while (i < to) {
        frac = frac * 10L + (s[i] - '0')
        div *= 10f
        i++
    }
    val res = whole.toFloat() + frac.toFloat() / div
    return if (neg) -res else res
}

/** 解析 `lucide-aliases.txt` 文本到通用别名表与旧 Ionicons 同名覆盖表（`@ion:` 前缀） */
internal fun parseAliases(text: String, aliasesOut: MutableMap<String, String>, legacyOverridesOut: MutableMap<String, String>) {
    var start = 0
    val len = text.length
    while (start < len) {
        var rawEnd = text.indexOf('\n', start)
        if (rawEnd < 0) rawEnd = len
        val end = if (rawEnd > start && text[rawEnd - 1] == '\r') rawEnd - 1 else rawEnd
        if (start < end && text[start] != '#') {
            val tab = indexOfChar(text, '\t', start, end)
            if (tab in (start + 1) until end) {
                val key = text.substring(start, tab)
                val target = text.substring(tab + 1, end)
                if (key.startsWith(LegacyOverridePrefix)) {
                    legacyOverridesOut[key.substring(LegacyOverridePrefix.length)] = target
                } else {
                    aliasesOut[key] = target
                }
            }
        }
        start = rawEnd + 1
    }
}

/**
 * 统一解析图标名与有效样式：
 * - [legacy] = true（[MochiIonicons]）：优先命中旧 Ionicons 同名语义覆盖（如 `person` -> `user`）
 * - [legacy] = false（[MochiLucide]）：优先命中 Lucide 原生主名，缺失时再回退兼容别名
 * - 名字非原生主名且带 `-outline` / `-sharp` 后缀时，剥离后缀并将有效样式固定为 [MochiIconStyle.Outline] / [MochiIconStyle.Sharp]
 */
internal fun resolveIconName(
    name: String,
    defaultStyle: MochiIconStyle,
    legacy: Boolean,
    isCanonical: (String) -> Boolean,
    aliases: Map<String, String>,
    legacyOverrides: Map<String, String>,
): ResolvedIcon? {
    if (name.isEmpty() || name.contains('@')) return null

    fun lookupBase(q: String): String? {
        if (!legacy && isCanonical(q)) return q
        if (legacy) legacyOverrides[q]?.let { return it }
        if (isCanonical(q)) return q
        return aliases[q]
    }

    lookupBase(name)?.let { return ResolvedIcon(it, defaultStyle) }

    if (name.endsWith(OutlineSuffix) && name.length > OutlineSuffix.length) {
        val base = name.substring(0, name.length - OutlineSuffix.length)
        lookupBase(base)?.let { return ResolvedIcon(it, MochiIconStyle.Outline) }
    } else if (name.endsWith(SharpSuffix) && name.length > SharpSuffix.length) {
        val base = name.substring(0, name.length - SharpSuffix.length)
        lookupBase(base)?.let { return ResolvedIcon(it, MochiIconStyle.Sharp) }
    }
    return null
}

private const val LegacyOverridePrefix = "@ion:"
private const val OutlineSuffix = "-outline"
private const val SharpSuffix = "-sharp"
private const val FillVariantSuffix = "@fill"

private data class VectorKey(val file: String, val strokeBits: Int, val optical: Boolean, val sharp: Boolean)

private class OpticalTransform(val scale: Float, val tx: Float, val ty: Float)

// 预热和绘制可能在不同线程访问同一个缓存。按访问顺序淘汰，读取也要加锁。
private fun <K, V> iconCache(): MutableMap<K, V> = Collections.synchronizedMap(
    object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > 1024
    },
)

/**
 * 资源只读一次：整份文本留在内存里，名字 → 这一行在文本里的起止位置及是否含描边位；某个图标第一次用到时才解析成路径。
 * 做好的 [ImageVector] 按（数据键、有效线宽、是否光学归一、是否直角）缓存。
 *
 * 画布采用 Lucide 原生 `24×24` 网格，默认描边线宽 `1.5`（对应 `24dp` 图标下 `1.5dp`）。
 * [MochiIconStyle.Filled] 优先选用 `<name>@fill` 精选实心/镂空变体；其余线条型图标自动加粗到 `2.25` 线宽，
 * 避免在 28dp 彩色 Tile 图标块或选中态 Tab 中显得发虚。
 */
@Stable
internal object IconStore {
    private class Data(
        val text: String,
        val ranges: HashMap<String, Long>,
        val aliases: HashMap<String, String>,
        val legacyOverrides: HashMap<String, String>,
    ) {
        fun isCanonical(name: String): Boolean = !name.contains('@') && ranges.containsKey(name)
    }

    private class CentroidScratch {
        val mask = CentroidMask(CentroidGrid)
        val canvas = mask.canvas.apply {
            scale(CentroidGrid / ViewportSize, CentroidGrid / ViewportSize)
        }
        val paint = Paint().apply {
            isAntiAlias = true
            strokeCap = StrokeCap.Round
            strokeJoin = StrokeJoin.Round
        }
        val matrix = Matrix()
        val path = Path()
        var centroidX: Float = 0f
        var centroidY: Float = 0f
    }

    // 24×24 抗锯齿 ALPHA_8 网格（与 Lucide 24×24 原生画布 1:1 对应，576 字节，24dp 图标下重心误差 < 0.08dp）
    private const val CentroidGrid = 24
    private const val ViewportSize = 24f
    private const val ViewportCenter = 12f
    private const val RangeMask = 0x3FFFFFFFL
    private const val HasStrokeBit = 1L shl 62
    private val BlackBrush = SolidColor(Color.Black)
    private val PathNames = Array(32) { "$PathNamePrefix$it" }

    @Volatile private var data: Data? = null

    @Volatile private var index: List<MochiIconInfo>? = null

    private val vectors = iconCache<VectorKey, ImageVector>()
    private val opticals = iconCache<String, OpticalTransform>()

    private val IdentityOptical = OpticalTransform(1f, 0f, 0f)

    private val scratchLocal = object : ThreadLocal<CentroidScratch>() {
        override fun initialValue(): CentroidScratch = CentroidScratch()
    }

    private val pathParserLocal = object : ThreadLocal<PathParser>() {
        override fun initialValue(): PathParser = PathParser()
    }

    /** 预热底层矢量与别名表 */
    fun warmUp(assets: IconAssets) {
        data(assets)
    }

    fun exists(assets: IconAssets, name: String, legacy: Boolean): Boolean = resolve(assets, name, MochiIconStyle.Outline, legacy) != null

    fun resolveName(assets: IconAssets, name: String, legacy: Boolean): String? =
        resolve(assets, name, MochiIconStyle.Outline, legacy)?.canonical

    fun resolve(assets: IconAssets, name: String, style: MochiIconStyle, legacy: Boolean): ResolvedIcon? {
        val d = data(assets)
        return resolveIconName(name, style, legacy, d::isCanonical, d.aliases, d.legacyOverrides)
    }

    fun index(assets: IconAssets): List<MochiIconInfo> = index ?: synchronized(this) {
        index ?: run {
            val zh = HashMap<String, List<String>>(2560)
            lines(read(assets, "mochi-icons/lucide-zh.txt", ascii = false)).forEach { parts ->
                zh[parts[0]] = words(parts.getOrNull(1))
            }
            lines(read(assets, "mochi-icons/lucide-index.txt", ascii = true))
                .map { parts -> MochiIconInfo(parts[0], words(parts.getOrNull(2)), zh[parts[0]].orEmpty(), parts[1].toInt()) }
                .toList()
                .also { index = it }
        }
    }

    private fun lines(text: String) = text.lineSequence().filter { it.isNotEmpty() && !it.startsWith('#') }.map { it.split('\t') }

    private fun words(s: String?): List<String> = s?.split(' ')?.filter { it.isNotEmpty() }.orEmpty()

    fun vector(assets: IconAssets, name: String, style: MochiIconStyle, weight: Int, optical: Boolean, legacy: Boolean): ImageVector? {
        val resolved = resolve(assets, name, style, legacy) ?: return null
        val d = data(assets)
        val canonical = resolved.canonical
        val effStyle = resolved.style
        val file: String
        val strokeMultiplier: Float
        val sharp: Boolean
        when (effStyle) {
            MochiIconStyle.Outline -> {
                file = canonical
                strokeMultiplier = strokeScale(weight)
                sharp = false
            }

            MochiIconStyle.Filled -> {
                val fillVariant = "$canonical$FillVariantSuffix"
                if (d.ranges.containsKey(fillVariant)) {
                    file = fillVariant
                    strokeMultiplier = 1f
                } else {
                    // 无独立填充变体的线条类图标（如 wifi、search、qr-code、sliders）采用 1.5× 加粗描边（2.25dp）撑起 Tile 与选中态
                    file = canonical
                    strokeMultiplier = FilledStrokeBoost
                }
                sharp = false
            }

            MochiIconStyle.Sharp -> {
                file = canonical
                strokeMultiplier = strokeScale(weight)
                sharp = true
            }
        }
        return vectorByFile(d, canonical, file, strokeMultiplier, optical, sharp)
    }

    private fun vectorByFile(d: Data, canonical: String, file: String, stroke: Float, optical: Boolean, sharp: Boolean): ImageVector? {
        val packed = d.ranges[file] ?: return null
        // 纯填充无描边变体不受线宽缩放影响，归一到 1f 共享缓存
        val effectiveStroke = if ((packed and HasStrokeBit) != 0L) stroke else 1f
        val key = VectorKey(file, effectiveStroke.toRawBits(), optical, sharp)
        vectors[key]?.let { return it }
        val start = ((packed ushr 32) and RangeMask).toInt()
        val end = (packed and RangeMask).toInt()
        val paths = parseIconLine(d.text, start, end)
        // 同一主图标的所有样式与字重共享常规描边态的光学变换，保证切换 Outline / Filled 时零位置与大小偏移
        val opt = if (optical) opticalOf(d, canonical, if (file == canonical) paths else null) else null
        return build(file, paths, effectiveStroke, opt, sharp).also { vectors[key] = it }
    }

    private fun opticalOf(d: Data, canonical: String, parsedPaths: List<IconPath>?): OpticalTransform {
        opticals[canonical]?.let { return it }
        val paths = parsedPaths ?: run {
            val packed = d.ranges[canonical] ?: return IdentityOptical
            val start = ((packed ushr 32) and RangeMask).toInt()
            val end = (packed and RangeMask).toInt()
            parseIconLine(d.text, start, end)
        }
        val parser = pathParserLocal.get()!!
        val scratch = scratchLocal.get()!!
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        scratch.mask.clear()
        try {
            for (i in paths.indices) {
                val p = paths[i]
                parser.clear()
                parser.parsePathString(p.d)
                val path = scratch.path
                path.rewind()
                parser.toPath(path)
                if (p.rotation != 0f) {
                    scratch.matrix.apply {
                        reset()
                        translate(p.px, p.py)
                        rotateZ(p.rotation)
                        translate(-p.px, -p.py)
                    }
                    path.transform(scratch.matrix)
                }
                path.fillType = if (p.flags and 4 != 0) PathFillType.EvenOdd else PathFillType.NonZero
                val rect = path.getBounds()
                val half = if (p.flags and 2 != 0) p.width / 2f else 0f
                if (rect.width + 2f * half > 0f && rect.height + 2f * half > 0f) {
                    left = min(left, rect.left - half)
                    top = min(top, rect.top - half)
                    right = max(right, rect.right + half)
                    bottom = max(bottom, rect.bottom + half)
                }
                if (p.flags and 1 != 0) {
                    scratch.paint.style = PaintingStyle.Fill
                    scratch.canvas.drawPath(path, scratch.paint)
                }
                if (p.flags and 2 != 0) {
                    scratch.paint.style = PaintingStyle.Stroke
                    scratch.paint.strokeWidth = p.width
                    scratch.canvas.drawPath(path, scratch.paint)
                }
            }
        } finally {
            parser.clear()
        }
        val w = right - left
        val h = bottom - top
        val res = if (w > 0f && h > 0f) {
            val scale = min(OpticalArea / sqrt(w * h), OpticalMax / max(w, h)).coerceIn(0.85f, 1.3f)
            val hasCentroid = computeCentroid(scratch)
            val centerX = (left + right) / 2f
            val centerY = (top + bottom) / 2f
            val cx = if (hasCentroid) (centerX + scratch.centroidX) / 2f else centerX
            val cy = if (hasCentroid) (centerY + scratch.centroidY) / 2f else centerY
            OpticalTransform(scale, ViewportCenter - cx * scale, ViewportCenter - cy * scale)
        } else {
            IdentityOptical
        }
        opticals[canonical] = res
        return res
    }

    private fun data(assets: IconAssets): Data = data ?: synchronized(this) {
        data ?: run {
            val text = read(assets, "mochi-icons/lucide.txt", ascii = true)
            val ranges = HashMap<String, Long>(3072)
            var start = 0
            val len = text.length
            while (start < len) {
                var rawEnd = text.indexOf('\n', start)
                if (rawEnd < 0) rawEnd = len
                val end = if (rawEnd > start && text[rawEnd - 1] == '\r') rawEnd - 1 else rawEnd
                if (start < end && text[start] != '#') {
                    val tab = indexOfChar(text, '\t', start, end)
                    if (tab in start until end) {
                        val bodyStart = tab + 1
                        val strokeFlag = if (lineHasStroke(text, bodyStart, end)) HasStrokeBit else 0L
                        val packed = strokeFlag or ((bodyStart.toLong() and RangeMask) shl 32) or (end.toLong() and RangeMask)
                        ranges[text.substring(start, tab)] = packed
                    }
                }
                start = rawEnd + 1
            }
            val aliases = HashMap<String, String>(1024)
            val legacyOverrides = HashMap<String, String>(8)
            parseAliases(read(assets, "mochi-icons/lucide-aliases.txt", ascii = true), aliases, legacyOverrides)
            Data(text, ranges, aliases, legacyOverrides).also { data = it }
        }
    }

    /** 扫描一行内各段开头的十进制 flags 是否包含描边位（bit 2） */
    private fun lineHasStroke(text: String, from: Int, to: Int): Boolean {
        var seg = from
        while (seg < to) {
            var flags = 0
            var p = seg
            while (p < to) {
                val c = text[p]
                if (c in '0'..'9') {
                    flags = flags * 10 + (c - '0')
                    p++
                } else {
                    break
                }
            }
            if ((flags and 2) != 0) return true
            val nextTab = indexOfChar(text, '\t', p, to)
            if (nextTab < 0) return false
            seg = nextTab + 1
        }
        return false
    }

    private fun read(assets: IconAssets, path: String, ascii: Boolean): String = assets.open(path).use { stream ->
        val bytes = readExactBytes(stream)
        String(bytes, if (ascii) Charsets.ISO_8859_1 else Charsets.UTF_8)
    }

    private fun readExactBytes(stream: InputStream): ByteArray {
        val hint = stream.available()
        if (hint <= 0) return stream.readBytes()
        val buf = ByteArray(hint)
        var offset = 0
        while (offset < hint) {
            val n = stream.read(buf, offset, hint - offset)
            if (n <= 0) break
            offset += n
        }
        val extra = stream.read()
        if (extra == -1) {
            return if (offset == hint) buf else buf.copyOf(offset)
        }
        val tail = stream.readBytes()
        val merged = ByteArray(offset + 1 + tail.size)
        System.arraycopy(buf, 0, merged, 0, offset)
        merged[offset] = extra.toByte()
        System.arraycopy(tail, 0, merged, offset + 1, tail.size)
        return merged
    }

    private fun build(name: String, paths: List<IconPath>, stroke: Float, opt: OpticalTransform?, sharp: Boolean): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, ViewportSize, ViewportSize)
        val parser = pathParserLocal.get()!!
        val nodeLists = try {
            Array(paths.size) { i ->
                parser.clear()
                ArrayList(parser.parsePathString(paths[i].d).toNodes())
            }
        } finally {
            parser.clear()
        }
        if (opt != null && opt !== IdentityOptical) {
            b.addGroup(
                scaleX = opt.scale,
                scaleY = opt.scale,
                translationX = opt.tx,
                translationY = opt.ty,
            )
        }
        for (i in paths.indices) {
            val p = paths[i]
            if (p.rotation != 0f) b.addGroup(rotate = p.rotation, pivotX = p.px, pivotY = p.py)
            val f = p.flags
            b.addPath(
                pathData = nodeLists[i],
                // 按顺序命名：描绘出场（LocalMochiIconDraw）按名字一段一段地画
                name = if (i < PathNames.size) PathNames[i] else "$PathNamePrefix$i",
                pathFillType = if (f and 4 != 0) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = if (f and 1 != 0) BlackBrush else null,
                stroke = if (f and 2 != 0) BlackBrush else null,
                strokeLineWidth = p.width * stroke,
                strokeLineCap = when {
                    sharp -> StrokeCap.Square
                    f and 8 != 0 -> StrokeCap.Round
                    f and 16 != 0 -> StrokeCap.Square
                    else -> StrokeCap.Butt
                },
                strokeLineJoin = when {
                    sharp -> StrokeJoin.Miter
                    f and 32 != 0 -> StrokeJoin.Round
                    f and 64 != 0 -> StrokeJoin.Bevel
                    else -> StrokeJoin.Miter
                },
                strokeLineMiter = if (sharp) 4f else 10f,
            )
            if (p.rotation != 0f) b.clearGroup()
        }
        return b.build()
    }

    /** 墨迹重心（24 画布坐标）：复用 24×24 ALPHA_8 缓冲，按整数累加跳过透明像素，零装箱写回 [CentroidScratch] */
    private fun computeCentroid(s: CentroidScratch): Boolean {
        val bytes = s.mask.readAlpha()
        val rowBytes = s.mask.rowBytes
        var sum = 0L
        var sx = 0L
        var sy = 0L
        for (y in 0 until CentroidGrid) {
            val rowOffset = y * rowBytes
            var rowSum = 0L
            for (x in 0 until CentroidGrid) {
                val a = bytes[rowOffset + x].toInt() and 0xFF
                if (a != 0) {
                    rowSum += a
                    sx += a.toLong() * x
                }
            }
            if (rowSum != 0L) {
                sum += rowSum
                sy += rowSum * y
            }
        }
        if (sum <= 0L) return false
        val unit = ViewportSize / CentroidGrid
        s.centroidX = (sx.toFloat() / sum + 0.5f) * unit
        s.centroidY = (sy.toFloat() / sum + 0.5f) * unit
        return true
    }

    /** 归一后墨迹面积的平方根（24 画布上，等价于原 512 画布上的 360） */
    private const val OpticalArea = 16.875f

    /** 归一后最长边不超过它（24 画布上，等价于原 512 画布上的 440） */
    private const val OpticalMax = 20.625f
}

/** 图标里每段路径的名字前缀，后面跟它在图标里的序号 */
internal const val PathNamePrefix = "p"

/** 纯描边图标在 [MochiIconStyle.Filled] 下的线宽倍率（1.5dp × 1.5 = 2.25dp，对齐 Bold 字重） */
internal const val FilledStrokeBoost = 1.5f

/**
 * 字重 → 描边相对常规体的粗细，按 SF Symbols 九档字重的线宽比例取近似（常规 = 1）；中间的字重线性插值
 */
internal fun strokeScale(weight: Int): Float {
    val w = (weight.coerceIn(100, 900) - 100) / 100f
    val i = w.toInt().coerceAtMost(StrokeScales.size - 2)
    return StrokeScales[i] + (StrokeScales[i + 1] - StrokeScales[i]) * (w - i)
}

private val StrokeScales = floatArrayOf(0.45f, 0.6f, 0.8f, 1f, 1.15f, 1.3f, 1.5f, 1.75f, 2f)
