// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

/**
 * 纵轴刻度：步长只取 1 / 2 / 5 × 10ⁿ，取和「数据跨度 ÷ (期望条数 - 1)」在对数上最接近的那个，
 * 再把两端向外取整到步长的整数倍（和 Swift Charts 自动刻度的观感一致，具体条数是近似）。
 */
internal class AxisScale(val min: Float, val max: Float, val ticks: FloatArray)

internal fun niceScale(dataMin: Float, dataMax: Float, includeZero: Boolean, tickCount: Int): AxisScale {
    var lo = if (dataMin.isFinite()) dataMin else 0f
    var hi = if (dataMax.isFinite()) dataMax else 1f
    if (lo > hi) {
        lo = 0f
        hi = 1f
    }
    if (includeZero) {
        lo = min(lo, 0f)
        hi = max(hi, 0f)
    }
    if (hi - lo < 1e-6f) {
        // 全部相等（含全 0）：撑开一点，含 0 时只往远离 0 的一侧撑
        val pad = if (hi == 0f) 1f else abs(hi) * 0.1f
        when {
            includeZero && hi <= 0f && lo < 0f -> lo -= pad

            includeZero -> hi += pad

            else -> {
                lo -= pad
                hi += pad
            }
        }
    }
    val intervals = (tickCount - 1).coerceAtLeast(1)
    val step = nearestNiceStep((hi - lo) / intervals)
    val niceLo = floor(lo / step) * step
    val niceHi = ceil(hi / step) * step
    val n = ((niceHi - niceLo) / step).roundToInt() + 1
    if (n !in 2..64) return AxisScale(lo, hi, floatArrayOf(lo, hi))
    val ticks = FloatArray(n) { i ->
        val v = niceLo + i * step
        // 0.1 × 3 这种浮点漂移、以及 -0 都按步长对齐回去
        if (abs(v) < step * 1e-4f) 0f else (v / step).roundToInt() * step
    }
    return AxisScale(ticks.first(), ticks.last(), ticks)
}

private fun nearestNiceStep(raw: Float): Float {
    if (!(raw > 0f) || !raw.isFinite()) return 1f
    val base = 10.0.pow(floor(log10(raw.toDouble())))
    val f = raw / base
    var best = 1.0
    var bestDist = Double.MAX_VALUE
    for (c in NiceSteps) {
        val d = abs(ln(f / c))
        if (d < bestDist) {
            bestDist = d
            best = c
        }
    }
    return (best * base).toFloat()
}

private val NiceSteps = doubleArrayOf(1.0, 2.0, 5.0, 10.0)

/**
 * 一组算好的图表数据：类别、每个系列的值、纵轴域与刻度，以及排好版的坐标轴文字。
 * 只在数据变化时（组合阶段）建一次，绘制阶段只读，不分配。
 */
internal class ChartSnapshot(
    val series: ImmutableList<MochiChartSeries>,
    val labels: Array<String>,
    val values: Array<FloatArray>,
    val stacked: Boolean,
    val yMin: Float,
    val yMax: Float,
    val ticks: FloatArray,
    val tickLayouts: Array<TextLayoutResult>,
    val axisWidth: Float,
    val tickHeight: Float,
    val xLayouts: Array<TextLayoutResult>,
    val xLabelWidth: Float,
    val xLabelHeight: Float,
) {
    val count: Int get() = labels.size

    /** 类别一样：共有系列数值可原位插值，新增/移除系列平滑显隐 */
    fun sameCategories(other: ChartSnapshot): Boolean =
        labels.isNotEmpty() && labels.size == other.labels.size && labels.contentEquals(other.labels)

    /** 类别一样、系列数一样：数值完全一一对应过渡 */
    fun sameShape(other: ChartSnapshot): Boolean = sameCategories(other) && values.size == other.values.size

    fun hasTick(v: Float): Boolean {
        val eps = (abs(yMax - yMin) * 1e-4f).coerceAtLeast(1e-6f)
        for (t in ticks) if (abs(t - v) <= eps) return true
        return false
    }

    /** 第 [s] 个系列第 [i] 个点的颜色：点 → 系列 → 调色板 */
    fun color(s: Int, i: Int, palette: ImmutableList<Color>): Color {
        val ser = series.getOrNull(s) ?: return palette.firstOrNull() ?: Color.Gray
        val pc = ser.points.getOrNull(i)?.color ?: Color.Unspecified
        if (pc != Color.Unspecified) return pc
        if (ser.color != Color.Unspecified) return ser.color
        return if (palette.isEmpty()) Color.Gray else palette[s % palette.size]
    }

    fun seriesColor(s: Int, palette: ImmutableList<Color>): Color {
        val c = series.getOrNull(s)?.color ?: Color.Unspecified
        if (c != Color.Unspecified) return c
        return if (palette.isEmpty()) Color.Gray else palette[s % palette.size]
    }
}

internal fun chartSnapshot(
    series: ImmutableList<MochiChartSeries>,
    stacked: Boolean,
    includeZero: Boolean,
    tickCount: Int,
    axisFormatter: (Float) -> String,
    measurer: TextMeasurer?,
    style: TextStyle,
): ChartSnapshot {
    val count = series.firstOrNull()?.points?.size ?: 0
    val labels = Array(count) { series[0].points[it].label }
    val values = Array(series.size) { s ->
        val pts = series[s].points
        FloatArray(count) { i -> pts.getOrNull(i)?.value?.takeIf { it.isFinite() } ?: 0f }
    }
    var lo = Float.POSITIVE_INFINITY
    var hi = Float.NEGATIVE_INFINITY
    if (stacked) {
        for (i in 0 until count) {
            var pos = 0f
            var neg = 0f
            for (s in values.indices) {
                val v = values[s][i]
                if (v >= 0f) pos += v else neg += v
            }
            hi = max(hi, pos)
            lo = min(lo, neg)
        }
    } else {
        for (row in values) {
            for (v in row) {
                hi = max(hi, v)
                lo = min(lo, v)
            }
        }
    }
    if (count == 0 || values.isEmpty()) {
        lo = 0f
        hi = 1f
    }
    val scale = niceScale(lo, hi, includeZero || stacked, tickCount)
    val ticks = if (count == 0 || measurer == null) FloatArray(0) else scale.ticks
    val tickLayouts = Array(ticks.size) { measurer!!.measure(axisFormatter(ticks[it]), style, maxLines = 1, softWrap = false) }
    val xLayouts = if (measurer ==
        null
    ) {
        emptyArray()
    } else {
        Array(count) { measurer.measure(labels[it], style, maxLines = 1, softWrap = false) }
    }
    var axisWidth = 0f
    var tickHeight = 0f
    for (l in tickLayouts) {
        axisWidth = max(axisWidth, l.size.width.toFloat())
        tickHeight = max(tickHeight, l.size.height.toFloat())
    }
    var xw = 0f
    var xh = 0f
    for (l in xLayouts) {
        xw = max(xw, l.size.width.toFloat())
        xh = max(xh, l.size.height.toFloat())
    }
    return ChartSnapshot(
        series = series,
        labels = labels,
        values = values,
        stacked = stacked,
        yMin = scale.min,
        yMax = scale.max,
        ticks = ticks,
        tickLayouts = tickLayouts,
        axisWidth = axisWidth,
        tickHeight = tickHeight,
        xLayouts = xLayouts,
        xLabelWidth = xw,
        xLabelHeight = xh,
    )
}

/**
 * 数据过渡的全部状态，只用一个进度 [progress]（0 → 1）驱动，绘制阶段读：
 * - 类别相同：共有系列从「当前显示值」原位插值到新值，新增系列淡入（或柱体自基线长出）、移除系列淡出，纵轴域、轴宽与堆叠混合度同步插值；
 * - 类别不同：旧的一组整体快速淡出让位，新的一组从基线长出（柱）或从左往右描出（线、扇区）；
 * - 减弱动态：位置直接到位，新旧两组交叉淡化。
 * 中途改数据时从当前显示值接着走，不跳回起点。
 */
@Stable
internal class ChartTransition(initial: ChartSnapshot, entering: Boolean, reduce: Boolean, private val growFromZero: Boolean) {
    var progress: Float by mutableFloatStateOf(if (entering) 0f else 1f)
    var pendingEnter: Boolean = entering
    var target: ChartSnapshot = initial
        private set
    var from: Array<FloatArray> = if (entering && growFromZero && !reduce) zeros(initial) else initial.values
        private set
    var fromYMin: Float = initial.yMin
        private set
    var fromYMax: Float = initial.yMax
        private set
    var fromAxisWidth: Float = initial.axisWidth
        private set
    private var fromStackMix: Float = initialStackMix(initial)
    private var targetStackMix: Float = initialStackMix(initial)
    var outgoingStackMix: Float = 0f
        private set
    var sharedSeriesCount: Int = initial.values.size
        private set
    var outgoingStartSeries: Int = 0
        private set
    var fadingTicks: ChartSnapshot? = null
        private set
    var outgoing: ChartSnapshot? = null
        private set
    var outgoingValues: Array<FloatArray>? = null
        private set
    private var outgoingAlpha0 = 0f

    /** 新数据从左往右描出 / 扇区扫开 */
    var reveal: Boolean = entering && !growFromZero && !reduce
        private set

    /** 减弱动态：只做交叉淡化 */
    var crossfade: Boolean = entering && reduce
        private set

    /** 整组换掉：新横轴标签淡入 */
    var replaced: Boolean = false
        private set

    fun spatial(p: Float): Float = if (crossfade) 1f else p

    fun incomingAlpha(p: Float): Float = if (crossfade) p else 1f

    /** 同横轴下增减系列时：共有系列恒为 1，新增系列平滑淡入 */
    fun seriesAlpha(s: Int, p: Float): Float = when {
        crossfade -> p
        s < sharedSeriesCount -> 1f
        else -> (p / AddedSeriesFadeSpan).coerceIn(0f, 1f)
    }

    fun labelAlpha(p: Float): Float = when {
        crossfade -> p
        replaced -> (p / LabelFadeSpan).coerceIn(0f, 1f)
        else -> 1f
    }

    fun outgoingAlpha(p: Float): Float = when {
        outgoing == null -> 0f
        crossfade -> outgoingAlpha0 * (1f - p)
        else -> outgoingAlpha0 * (1f - (p / OutgoingFadeSpan).coerceIn(0f, 1f))
    }

    fun revealFraction(p: Float): Float = if (reveal) p else 1f

    fun stackMix(g: Float): Float = fromStackMix + (targetStackMix - fromStackMix) * g

    fun value(s: Int, i: Int, g: Float): Float {
        // 手动判界：getOrNull 返回 Float? 会装箱，这里每帧每点都要调
        val row = if (s < from.size) from[s] else null
        val a = if (row != null && i < row.size) row[i] else 0f
        val b = target.values[s][i]
        return a + (b - a) * g
    }

    fun yMin(g: Float): Float = fromYMin + (target.yMin - fromYMin) * g

    fun yMax(g: Float): Float = fromYMax + (target.yMax - fromYMax) * g

    fun axisWidth(g: Float): Float = fromAxisWidth + (target.axisWidth - fromAxisWidth) * g

    /** 换成 [next]，从当前显示状态接着走；调用方随后把 [progress] 从 0 动画到 1 */
    fun retarget(next: ChartSnapshot, reduce: Boolean) {
        val p = progress
        val g = spatial(p)
        val prev = target
        val shown = Array(prev.values.size) { s -> FloatArray(prev.count) { i -> value(s, i, g) } }
        val curOut = outgoingAlpha(p)
        val curIn = incomingAlpha(p)
        val curYMin = yMin(g)
        val curYMax = yMax(g)
        val curAxis = axisWidth(g)
        val curStack = stackMix(g)
        val nextStack = initialStackMix(next)
        if (!reduce && next.sameCategories(prev)) {
            val shared = min(prev.values.size, next.values.size)
            from = Array(next.values.size) { s ->
                when {
                    s < shared -> shown[s]
                    growFromZero -> FloatArray(next.count)
                    else -> next.values[s]
                }
            }
            sharedSeriesCount = shared
            if (prev.values.size > next.values.size) {
                outgoing = prev
                outgoingValues = shown
                outgoingStartSeries = next.values.size
                outgoingAlpha0 = curIn
                outgoingStackMix = curStack
            } else if (curOut > 0.01f) {
                outgoingAlpha0 = curOut
            } else {
                clearOutgoing()
            }
            fromStackMix = curStack
            targetStackMix = nextStack
            reveal = false
            crossfade = false
            replaced = false
        } else {
            outgoing = prev
            outgoingValues = shown
            outgoingStartSeries = 0
            outgoingAlpha0 = curIn
            outgoingStackMix = curStack
            sharedSeriesCount = if (reduce) 0 else next.values.size
            from = if (reduce || !growFromZero) next.values else zeros(next)
            fromStackMix = nextStack
            targetStackMix = nextStack
            reveal = !reduce && !growFromZero
            crossfade = reduce
            replaced = true
        }
        fadingTicks = if (prev.ticks.contentEquals(next.ticks)) null else prev
        fromYMin = curYMin
        fromYMax = curYMax
        fromAxisWidth = curAxis
        target = next
        pendingEnter = false
        progress = 0f
    }

    private fun clearOutgoing() {
        outgoing = null
        outgoingValues = null
        outgoingStartSeries = 0
        outgoingAlpha0 = 0f
    }

    private fun zeros(s: ChartSnapshot): Array<FloatArray> = Array(s.values.size) { FloatArray(s.count) }
}

private fun initialStackMix(s: ChartSnapshot): Float = if (s.stacked && s.values.size > 1) 1f else 0f

/** 整组换掉或移除多余系列时旧数据在进度前 42% 平滑淡完 */
private const val OutgoingFadeSpan = 0.42f

/** 同横轴新增对比系列时在前 65% 进度内平滑显影 */
private const val AddedSeriesFadeSpan = 0.65f

/** 新横轴标签在进度前一半淡入 */
private const val LabelFadeSpan = 0.5f
