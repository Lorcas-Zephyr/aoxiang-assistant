// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion

/**
 * 折线图，用来看数值随时间的变化，例如一周的体重。按住或横向拖动可以查看单个数值。
 * 比较类别大小时用 [MochiBarChart]。
 *
 * @param points 数据，按横轴顺序排列。
 * @param modifier 没有指定高度时使用 [MochiChartDefaults.Height]。
 * @param color 线条颜色。不指定时使用配色里的第一种。
 * @param smooth 是否用平滑曲线连接各点。为 `false` 时用直线。
 * @param showArea 是否填充线条下方的区域。
 * @param showPoints 是否在每个数据处画圆点。
 * @param includeZero 纵轴是否必须包含 0。为 `false` 时只显示数据所在的范围，变化更明显。
 * @param lineWidth 线条粗细。
 * @param pointRadius 圆点半径。
 * @param yTickCount 纵轴大约显示几条刻度线，实际数量会取整到易读的刻度。
 * @param xLabelStride 横轴每隔几个数据显示一个标签。`0` 表示按空间自动决定。
 * @param valueFormatter 选中数据和读屏使用的数值格式，例如加上单位。
 * @param axisValueFormatter 纵轴刻度的数值格式，默认与 [valueFormatter] 相同。
 * @param behavior 是否可以选中数据，以及动画和震动。
 * @param onSelectionChange 选中的数据变化时调用，参数是序号。取消选中时为 `null`。
 */
@Composable
public fun MochiLineChart(
    points: ImmutableList<MochiChartPoint>,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    smooth: Boolean = false,
    showArea: Boolean = false,
    showPoints: Boolean = false,
    includeZero: Boolean = false,
    lineWidth: Dp = MochiChartDefaults.LineWidth,
    pointRadius: Dp = MochiChartDefaults.PointRadius,
    yTickCount: Int = MochiChartDefaults.YTickCount,
    xLabelStride: Int = 0,
    valueFormatter: (Float) -> String = MochiChartDefaults.ValueFormatter,
    axisValueFormatter: (Float) -> String = valueFormatter,
    colors: MochiChartColors = MochiChartDefaults.colors(),
    behavior: MochiChartBehavior = MochiChartDefaults.behavior(),
    onSelectionChange: ((Int?) -> Unit)? = null,
) {
    val wrapped = remember(points, color) {
        persistentListOf(MochiChartSeries(name = "", points = points, color = color))
    }
    MochiLineChart(
        series = wrapped,
        modifier = modifier,
        smooth = smooth,
        showArea = showArea,
        showPoints = showPoints,
        includeZero = includeZero,
        lineWidth = lineWidth,
        pointRadius = pointRadius,
        yTickCount = yTickCount,
        xLabelStride = xLabelStride,
        valueFormatter = valueFormatter,
        axisValueFormatter = axisValueFormatter,
        colors = colors,
        behavior = behavior,
        onSelectionChange = onSelectionChange,
    )
}

/**
 * 可以同时显示几条线的折线图，例如比较两个城市的气温。
 *
 * @param series 几组数据。各组按顺序对应，横轴标签取自第一组。
 * @param modifier 没有指定高度时使用 [MochiChartDefaults.Height]。
 * @param smooth 是否用平滑曲线连接各点。为 `false` 时用直线。
 * @param showArea 是否填充线条下方的区域。
 * @param showPoints 是否在每个数据处画圆点。
 * @param includeZero 纵轴是否必须包含 0。为 `false` 时只显示数据所在的范围，变化更明显。
 * @param lineWidth 线条粗细。
 * @param pointRadius 圆点半径。
 * @param yTickCount 纵轴大约显示几条刻度线，实际数量会取整到易读的刻度。
 * @param xLabelStride 横轴每隔几个数据显示一个标签。`0` 表示按空间自动决定。
 * @param valueFormatter 选中数据和读屏使用的数值格式，例如加上单位。
 * @param axisValueFormatter 纵轴刻度的数值格式，默认与 [valueFormatter] 相同。
 * @param behavior 是否可以选中数据，以及动画和震动。
 * @param onSelectionChange 选中的数据变化时调用，参数是序号。取消选中时为 `null`。
 */
@Composable
public fun MochiLineChart(
    series: ImmutableList<MochiChartSeries>,
    modifier: Modifier = Modifier,
    smooth: Boolean = false,
    showArea: Boolean = false,
    showPoints: Boolean = false,
    includeZero: Boolean = false,
    lineWidth: Dp = MochiChartDefaults.LineWidth,
    pointRadius: Dp = MochiChartDefaults.PointRadius,
    yTickCount: Int = MochiChartDefaults.YTickCount,
    xLabelStride: Int = 0,
    valueFormatter: (Float) -> String = MochiChartDefaults.ValueFormatter,
    axisValueFormatter: (Float) -> String = valueFormatter,
    colors: MochiChartColors = MochiChartDefaults.colors(),
    behavior: MochiChartBehavior = MochiChartDefaults.behavior(),
    onSelectionChange: ((Int?) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val axisStyle = MochiChartDefaults.axisLabelStyle()
    val snapshot = remember(series, includeZero, yTickCount, axisValueFormatter, measurer, axisStyle) {
        chartSnapshot(
            series = series,
            stacked = false,
            includeZero = includeZero,
            tickCount = yTickCount.coerceAtLeast(2),
            axisFormatter = axisValueFormatter,
            measurer = measurer,
            style = axisStyle,
        )
    }
    val reduce = mochiReduceMotion()
    val smoothnessState = animateFloatAsState(
        targetValue = if (smooth) 1f else 0f,
        animationSpec = if (reduce) MochiMotionTokens.Fade else MochiMotionTokens.Settle,
        label = "lineSmooth",
    )
    val areaFadeState = animateFloatAsState(
        targetValue = if (showArea) 1f else 0f,
        animationSpec = if (showArea) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "lineArea",
    )
    val pointScaleState = animateFloatAsState(
        targetValue = if (showPoints) 1f else 0f,
        animationSpec = if (reduce) MochiMotionTokens.Fade else MochiMotionTokens.Settle,
        label = "linePoints",
    )
    val scratch = remember { LineScratch() }

    CartesianChartFrame(
        snapshot = snapshot,
        growFromZero = false,
        modifier = modifier,
        colors = colors,
        behavior = behavior,
        valueFormatter = valueFormatter,
        xLabelStride = xLabelStride,
        onSelectionChange = onSelectionChange,
    ) { frame ->
        val palette = frame.palette ?: return@CartesianChartFrame
        val strokePx = lineWidth.toPx().coerceAtLeast(1f)
        val dotPx = pointRadius.toPx().coerceAtLeast(0f)
        val smoothness = smoothnessState.value.coerceIn(0f, 1f)
        val areaFade = areaFadeState.value.coerceIn(0f, 1f)
        val pointScale = pointScaleState.value.coerceAtLeast(0f)

        val out = frame.transition.outgoing
        val outValues = frame.transition.outgoingValues
        if (out != null && outValues != null && frame.outAlpha > 0.003f) {
            drawLineSet(
                scratch = scratch,
                snapshot = out,
                geo = frame.outGeometry,
                palette = palette,
                strokePx = strokePx,
                dotPx = dotPx,
                smoothness = smoothness,
                areaFade = areaFade,
                pointScale = pointScale,
                baseAlpha = frame.outAlpha,
                startSeries = frame.transition.outgoingStartSeries,
                perSeriesAlpha = false,
                reveal = 1f,
                applySelection = false,
                frame = frame,
                values = outValues,
            )
        }

        val target = frame.transition.target
        if (target.count > 0 && target.values.isNotEmpty() && frame.inAlpha > 0.003f) {
            drawLineSet(
                scratch = scratch,
                snapshot = target,
                geo = frame.geometry,
                palette = palette,
                strokePx = strokePx,
                dotPx = dotPx,
                smoothness = smoothness,
                areaFade = areaFade,
                pointScale = pointScale,
                baseAlpha = frame.inAlpha,
                startSeries = 0,
                perSeriesAlpha = true,
                reveal = frame.reveal.coerceIn(0f, 1f),
                applySelection = true,
                frame = frame,
                values = null,
            )
        }
    }
}

@Stable
private class LineScratch {
    val linePath: Path = Path()
    val areaPath: Path = Path()
    val revealPath: Path = Path()
    val measure: PathMeasure = PathMeasure()
    var xs: FloatArray = FloatArray(16)
        private set
    var ys: FloatArray = FloatArray(16)
        private set
    var deltas: FloatArray = FloatArray(16)
        private set
    var tangents: FloatArray = FloatArray(16)
        private set

    private var cachedStrokePx: Float = -1f
    private var cachedStroke: Stroke? = null
    private var areaSlots: Array<AreaBrushSlot?> = arrayOfNulls(4)

    fun ensureCapacity(n: Int) {
        if (xs.size < n) {
            val cap = max(n, xs.size * 2)
            xs = FloatArray(cap)
            ys = FloatArray(cap)
            deltas = FloatArray(cap)
            tangents = FloatArray(cap)
        }
    }

    fun obtainStroke(widthPx: Float): Stroke {
        val existing = cachedStroke
        if (existing != null && cachedStrokePx == widthPx) return existing
        return Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round).also {
            cachedStrokePx = widthPx
            cachedStroke = it
        }
    }

    fun obtainAreaBrush(seriesIndex: Int, color: Color, topAlpha: Float, startY: Float, endY: Float): Brush {
        if (seriesIndex >= areaSlots.size) {
            areaSlots = areaSlots.copyOf(max(seriesIndex + 1, areaSlots.size * 2))
        }
        val safeEnd = max(startY + 1f, endY)
        val slot = areaSlots[seriesIndex]
        if (slot != null &&
            slot.color == color &&
            abs(slot.topAlpha - topAlpha) <= 0.002f &&
            abs(slot.startY - startY) <= 0.5f &&
            abs(slot.endY - safeEnd) <= 0.5f
        ) {
            return slot.brush
        }
        val brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = topAlpha), color.copy(alpha = 0f)),
            startY = startY,
            endY = safeEnd,
        )
        if (slot != null) {
            slot.color = color
            slot.topAlpha = topAlpha
            slot.startY = startY
            slot.endY = safeEnd
            slot.brush = brush
        } else {
            areaSlots[seriesIndex] = AreaBrushSlot(color, topAlpha, startY, safeEnd, brush)
        }
        return brush
    }
}

private class AreaBrushSlot(var color: Color, var topAlpha: Float, var startY: Float, var endY: Float, var brush: Brush)

private fun DrawScope.drawLineSet(
    scratch: LineScratch,
    snapshot: ChartSnapshot,
    geo: CartesianGeometry,
    palette: ImmutableList<Color>,
    strokePx: Float,
    dotPx: Float,
    smoothness: Float,
    areaFade: Float,
    pointScale: Float,
    baseAlpha: Float,
    startSeries: Int,
    perSeriesAlpha: Boolean,
    reveal: Float,
    applySelection: Boolean,
    frame: CartesianFrame,
    values: Array<FloatArray>?,
) {
    val seriesCount = snapshot.values.size
    val count = snapshot.count
    if (seriesCount <= startSeries || count == 0 || reveal <= 0.001f) return

    scratch.ensureCapacity(count)
    val xs = scratch.xs
    for (i in 0 until count) xs[i] = geo.centerX(i)

    val baseY = geo.y(0f).coerceIn(geo.top, geo.bottom)
    val stroke = scratch.obtainStroke(strokePx)
    val g = frame.g
    val selStrength = if (applySelection && frame.selected in 0 until count) frame.strength else 0f
    // 选择激活时折线轻微退后，突出竖向规则线与交点圆点
    val lineAlpha = (baseAlpha * (1f - 0.2f * selStrength)).coerceIn(0f, 1f)
    val clipPad = max(strokePx, max(dotPx * 2f, 6.dp.toPx()))

    clipRect(
        left = geo.left - clipPad,
        top = geo.top - clipPad,
        right = geo.right + clipPad,
        bottom = geo.bottom + clipPad,
    ) {
        // 第一遍：面积渐变填充（位于所有折线下方）
        if (areaFade > 0.003f && count >= 2) {
            val targetPeak = if (seriesCount == 1) SingleAreaTopAlpha else MultiAreaTopAlpha
            val outSnapshot = frame.transition.outgoing
            val peakAlpha = if (perSeriesAlpha && outSnapshot != null && !frame.transition.replaced) {
                val fromPeak = if (outSnapshot.values.size == 1) SingleAreaTopAlpha else MultiAreaTopAlpha
                fromPeak + (targetPeak - fromPeak) * frame.p.coerceIn(0f, 1f)
            } else {
                targetPeak
            }
            for (s in startSeries until seriesCount) {
                val sAlpha = if (perSeriesAlpha) frame.transition.seriesAlpha(s, frame.p) else 1f
                if (sAlpha <= 0.003f) continue
                val minY = fillSeriesPoints(scratch, geo, frame, values, s, count, g)
                buildMonotoneCurve(scratch, count, smoothness)
                val endX: Float
                val sourcePath: Path
                if (reveal >= 0.999f) {
                    sourcePath = scratch.linePath
                    endX = xs[count - 1]
                } else {
                    scratch.measure.setPath(scratch.linePath, false)
                    val segLen = scratch.measure.length * reveal
                    if (segLen <= 0.5f) continue
                    scratch.revealPath.rewind()
                    scratch.measure.getSegment(0f, segLen, scratch.revealPath, true)
                    sourcePath = scratch.revealPath
                    endX = scratch.measure.getPosition(segLen).x
                }
                val area = scratch.areaPath
                area.rewind()
                area.addPath(sourcePath)
                area.lineTo(endX, baseY)
                area.lineTo(xs[0], baseY)
                area.close()
                val seriesColor = snapshot.seriesColor(s, palette)
                val brush = scratch.obtainAreaBrush(s, seriesColor, peakAlpha, min(minY, baseY), max(minY, baseY))
                drawPath(area, brush = brush, alpha = (baseAlpha * sAlpha * areaFade).coerceIn(0f, 1f))
            }
        }

        // 第二遍：折线或单调三次曲线
        if (count >= 2 && lineAlpha > 0.003f) {
            for (s in startSeries until seriesCount) {
                val sAlpha = if (perSeriesAlpha) frame.transition.seriesAlpha(s, frame.p) else 1f
                val effectiveAlpha = (lineAlpha * sAlpha).coerceIn(0f, 1f)
                if (effectiveAlpha <= 0.003f) continue
                fillSeriesPoints(scratch, geo, frame, values, s, count, g)
                buildMonotoneCurve(scratch, count, smoothness)
                val pathToDraw = if (reveal >= 0.999f) {
                    scratch.linePath
                } else {
                    scratch.measure.setPath(scratch.linePath, false)
                    val segLen = scratch.measure.length * reveal
                    if (segLen <= 0.5f) continue
                    scratch.revealPath.rewind()
                    scratch.measure.getSegment(0f, segLen, scratch.revealPath, true)
                    scratch.revealPath
                }
                drawPath(pathToDraw, color = snapshot.seriesColor(s, palette), alpha = effectiveAlpha, style = stroke)
            }
        }

        // 第三遍：数据点标记与选中交点高亮（压在折线与竖向规则线之上）
        val showRegularDots = (pointScale > 0.01f && dotPx > 0.2f) || count == 1
        if (!showRegularDots && selStrength <= 0.003f) return@clipRect

        val ringPadPx = PointRingWidth.toPx()
        val selRingPadPx = SelectedRingWidth.toPx()
        val selDotPx = max(dotPx * 1.45f, MinSelectedRadius.toPx())
        val ys = scratch.ys

        for (s in startSeries until seriesCount) {
            val sAlpha = if (perSeriesAlpha) frame.transition.seriesAlpha(s, frame.p) else 1f
            if (sAlpha <= 0.003f) continue
            fillSeriesPoints(scratch, geo, frame, values, s, count, g)
            if (showRegularDots) {
                val r = (if (count == 1) max(dotPx, 3.dp.toPx()) else dotPx) * (if (count == 1) 1f else pointScale)
                if (r > 0.2f) {
                    for (i in 0 until count) {
                        if (applySelection && selStrength > 0.99f && i == frame.selected) continue
                        val revealGate = if (count <= 1 || reveal >= 0.999f) {
                            1f
                        } else {
                            (reveal * count - i).coerceIn(0f, 1f)
                        }
                        val a = (baseAlpha * sAlpha * (if (applySelection) frame.selectionAlpha(i) else 1f) * revealGate).coerceIn(0f, 1f)
                        if (a <= 0.003f) continue
                        val center = Offset(xs[i], ys[i])
                        drawCircle(frame.ringColor, radius = r + ringPadPx, center = center, alpha = a)
                        drawCircle(snapshot.color(s, i, palette), radius = r, center = center, alpha = a)
                    }
                }
            }
            if (selStrength > 0.003f) {
                val sel = frame.selected
                val a = (baseAlpha * sAlpha * selStrength).coerceIn(0f, 1f)
                val r = selDotPx * (0.7f + 0.3f * selStrength)
                val center = Offset(xs[sel], ys[sel])
                drawCircle(frame.ringColor, radius = r + selRingPadPx, center = center, alpha = a)
                drawCircle(snapshot.color(s, sel, palette), radius = r, center = center, alpha = a)
            }
        }
    }
}

/** 填充第 [s] 个系列的当前像素纵坐标，并返回该系列最高点（最小像素 Y）供面积渐变定界 */
private fun fillSeriesPoints(
    scratch: LineScratch,
    geo: CartesianGeometry,
    frame: CartesianFrame,
    values: Array<FloatArray>?,
    s: Int,
    count: Int,
    g: Float,
): Float {
    val ys = scratch.ys
    var minY = geo.bottom
    for (i in 0 until count) {
        val v = if (values != null) values[s][i] else frame.transition.value(s, i, g)
        val y = geo.y(v)
        ys[i] = y
        if (y < minY) minY = y
    }
    return minY.coerceAtLeast(geo.top)
}

/**
 * Fritsch–Carlson 单调三次 Hermite 样条（兼容 LTR 与 RTL 方向）：
 * - 相邻斜率异号或为 0（局部极值、水平段）时切线归零，杜绝假极值过冲；
 * - 将切线约束在半径为 3 的单调圆域内；
 * - 按 [smoothness] 在割线斜率（折线）与单调样条切线之间凸组合插值，全程保持单调性。
 */
private fun buildMonotoneCurve(scratch: LineScratch, count: Int, smoothness: Float) {
    val path = scratch.linePath
    val xs = scratch.xs
    val ys = scratch.ys
    path.rewind()
    if (count <= 0) return
    path.moveTo(xs[0], ys[0])
    if (count == 1) return
    if (count == 2 || smoothness <= 0.001f) {
        for (i in 1 until count) path.lineTo(xs[i], ys[i])
        return
    }

    val d = scratch.deltas
    val m = scratch.tangents
    for (i in 0 until count - 1) {
        val dx = xs[i + 1] - xs[i]
        d[i] = if (abs(dx) > 1e-4f) (ys[i + 1] - ys[i]) / dx else 0f
    }
    m[0] = d[0]
    m[count - 1] = d[count - 2]
    for (i in 1 until count - 1) {
        val d0 = d[i - 1]
        val d1 = d[i]
        m[i] = if (d0 * d1 <= 0f) 0f else (d0 + d1) * 0.5f
    }
    for (i in 0 until count - 1) {
        val di = d[i]
        if (abs(di) < 1e-6f) {
            m[i] = 0f
            m[i + 1] = 0f
        } else {
            val a = m[i] / di
            val b = m[i + 1] / di
            val h2 = a * a + b * b
            if (h2 > 9f) {
                val tau = 3f / sqrt(h2)
                m[i] *= tau
                m[i + 1] *= tau
            }
        }
    }

    val third = 1f / 3f
    for (i in 0 until count - 1) {
        val x0 = xs[i]
        val y0 = ys[i]
        val x1 = xs[i + 1]
        val y1 = ys[i + 1]
        val h = x1 - x0
        val di = d[i]
        val m0 = di + (m[i] - di) * smoothness
        val m1 = di + (m[i + 1] - di) * smoothness
        val step = h * third
        path.cubicTo(
            x0 + step,
            y0 + m0 * step,
            x1 - step,
            y1 - m1 * step,
            x1,
            y1,
        )
    }
}

private const val SingleAreaTopAlpha = 0.20f
private const val MultiAreaTopAlpha = 0.14f

private val PointRingWidth = 1.5.dp
private val SelectedRingWidth = 2.dp
private val MinSelectedRadius = 4.5.dp
