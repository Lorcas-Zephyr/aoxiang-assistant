// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/** 绘图区与坐标换算。可变、复用，绘制和排版各持一份，不每帧分配 */
internal class CartesianGeometry {
    var left: Float = 0f
    var top: Float = 0f
    var right: Float = 0f
    var bottom: Float = 0f
    var count: Int = 0
    var rtl: Boolean = false
    var yMin: Float = 0f
    var yMax: Float = 1f

    val band: Float get() = if (count > 0) (right - left) / count else right - left

    /** 第 [i] 个类别带的中心（RTL 时从右往左排） */
    fun centerX(i: Int): Float {
        val c = band * (i + 0.5f)
        return if (rtl) right - c else left + c
    }

    fun y(v: Float): Float {
        val span = yMax - yMin
        if (!(span > 0f)) return bottom
        return bottom - (v - yMin) / span * (bottom - top)
    }

    fun indexAt(x: Float): Int {
        if (count <= 0 || !(band > 0f)) return -1
        val d = if (rtl) right - x else x - left
        return floor(d / band).toInt().coerceIn(0, count - 1)
    }

    /** 按 Swift Charts 默认布局：纵轴标签在尾侧（LTR 右边），横轴标签在下面 */
    fun set(
        density: Density,
        width: Float,
        height: Float,
        axisWidth: Float,
        snapshot: ChartSnapshot,
        rtl: Boolean,
        yMin: Float,
        yMax: Float,
    ) {
        with(density) {
            val axisArea = if (axisWidth > 0f) axisWidth + AxisGap.toPx() else 0f
            this@CartesianGeometry.rtl = rtl
            left = if (rtl) axisArea else 0f
            right = (if (rtl) width else width - axisArea).coerceAtLeast(left + 1f)
            top = max(snapshot.tickHeight / 2f, MinTopInset.toPx())
            val xArea = if (snapshot.xLabelHeight > 0f) snapshot.xLabelHeight + XLabelGap.toPx() else snapshot.tickHeight / 2f
            bottom = (height - xArea).coerceAtLeast(top + 1f)
        }
        count = snapshot.count
        this.yMin = yMin
        this.yMax = yMax
    }

    fun copyPlotFrom(other: CartesianGeometry, count: Int) {
        left = other.left
        top = other.top
        right = other.right
        bottom = other.bottom
        rtl = other.rtl
        yMin = other.yMin
        yMax = other.yMax
        this.count = count
    }
}

/** 每帧交给柱 / 线绘制的上下文，复用一份 */
internal class CartesianFrame {
    val geometry: CartesianGeometry = CartesianGeometry()
    val outGeometry: CartesianGeometry = CartesianGeometry()
    lateinit var transition: ChartTransition
    var p: Float = 1f
    var g: Float = 1f
    var inAlpha: Float = 1f
    var outAlpha: Float = 0f
    var reveal: Float = 1f
    var selected: Int = -1
    var strength: Float = 0f
    var dimAlpha: Float = 0.3f
    var palette: ImmutableList<Color>? = null
    var ringColor: Color = Color.White

    /** 有选择时：选中的保持原样，其他淡到 [dimAlpha] */
    fun selectionAlpha(i: Int): Float = if (strength <= 0f || selected < 0 || i == selected) 1f else 1f + (dimAlpha - 1f) * strength
}

/**
 * 柱状图和折线图共用的外框：坐标轴、网格、数据过渡、选择手势、规则线、气泡和每个数据点的无障碍节点。
 * [drawMarks] 只负责画柱子或折线（新旧两组都从 [CartesianFrame] 里取）。
 */
@Composable
internal fun CartesianChartFrame(
    snapshot: ChartSnapshot,
    growFromZero: Boolean,
    colors: MochiChartColors,
    behavior: MochiChartBehavior,
    valueFormatter: (Float) -> String,
    xLabelStride: Int,
    onSelectionChange: ((Int?) -> Unit)?,
    modifier: Modifier = Modifier,
    drawMarks: DrawScope.(CartesianFrame) -> Unit,
) {
    val reduce = mochiReduceMotion()
    val transition = remember { ChartTransition(snapshot, behavior.animate, reduce, growFromZero) }
    val period = rememberFramePeriodNanos()
    val selection = remember { ChartSelectionState() }
    selection.haptics = rememberMochiHaptics(behavior.hapticProfile)
    selection.onChange = onSelectionChange
    LaunchedEffect(snapshot) {
        if (transition.target !== snapshot) {
            if (!snapshot.sameCategories(transition.target)) selection.reset()
            transition.retarget(snapshot, reduce)
        } else if (!transition.pendingEnter) {
            return@LaunchedEffect
        }
        if (transition.pendingEnter) {
            transition.pendingEnter = false
            awaitFrameSettle(period)
        }
        val spec = if (transition.crossfade) MochiMotionTokens.Fade else MochiMotionTokens.Page
        animate(transition.progress, 1f, animationSpec = spec) { v, _ -> transition.progress = v }
    }
    val active = selection.selected >= 0
    val strength = animateFloatAsState(
        if (active) 1f else 0f,
        if (active) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "chartSelection",
    )
    val frame = remember { CartesianFrame() }
    val layoutGeometry = remember { CartesianGeometry() }
    val hitTest = remember(layoutGeometry) { ChartHitTest { layoutGeometry.indexAt(it.x) } }
    val ringColor = MochiDefaults.groupedContainer().compositeOver(MochiTheme.colorScheme.surface)
    val descriptions = remember(snapshot, valueFormatter) { Array(snapshot.count) { describePoint(snapshot, it, valueFormatter) } }
    val layoutDirection = LocalLayoutDirection.current
    val above = behavior.annotationAboveChart
    Layout(
        content = {
            Spacer(
                Modifier.layoutId(CanvasId).drawBehind {
                    val p = transition.progress
                    val g = transition.spatial(p)
                    val target = transition.target
                    val geo = frame.geometry
                    geo.set(
                        this,
                        size.width,
                        size.height,
                        transition.axisWidth(g),
                        target,
                        layoutDirection == LayoutDirection.Rtl,
                        transition.yMin(g),
                        transition.yMax(g),
                    )
                    frame.transition = transition
                    frame.p = p
                    frame.g = g
                    frame.inAlpha = transition.incomingAlpha(p)
                    frame.outAlpha = transition.outgoingAlpha(p)
                    frame.reveal = transition.revealFraction(p)
                    frame.selected = selection.shown
                    frame.strength = strength.value
                    frame.dimAlpha = behavior.dimAlpha
                    frame.palette = colors.palette
                    frame.ringColor = ringColor
                    val gridWidth = max(1f, 0.5.dp.toPx())
                    val fading = transition.fadingTicks
                    drawTicks(target, geo, fading, p, 1f, colors, gridWidth)
                    if (fading != null) drawTicks(fading, geo, target, 1f - p, 0f, colors, gridWidth)
                    val out = transition.outgoing
                    if (out != null && frame.outAlpha > 0.003f) {
                        frame.outGeometry.copyPlotFrom(geo, out.count)
                        if (transition.replaced) {
                            drawXLabels(out, frame.outGeometry, xLabelStride, frame.outAlpha, colors.axisLabel)
                        }
                    }
                    drawXLabels(target, geo, xLabelStride, transition.labelAlpha(p), colors.axisLabel)
                    val shown = frame.selected
                    if (frame.strength > 0f && shown in 0 until target.count) {
                        val x = geo.centerX(shown)
                        drawLine(
                            colors.rule,
                            Offset(x, if (above) geo.top else 0f),
                            Offset(x, geo.bottom),
                            strokeWidth = 1.dp.toPx(),
                            alpha = frame.strength,
                        )
                    }
                    drawMarks(frame)
                },
            )
            for (i in 0 until snapshot.count) {
                Spacer(Modifier.layoutId(i).semantics { contentDescription = descriptions[i] })
            }
            val shown = selection.shown
            if (shown in 0 until snapshot.count) {
                val rows = remember(snapshot, shown, valueFormatter, colors.palette) {
                    List(snapshot.series.size) { s ->
                        AnnotationRow(
                            snapshot.seriesColor(s, colors.palette),
                            snapshot.series[s].name,
                            valueFormatter(snapshot.values[s][shown]),
                        )
                    }
                }
                ChartAnnotation(
                    snapshot.labels[shown],
                    rows,
                    colors,
                    Modifier.layoutId(BubbleId).graphicsLayer {
                        val s = strength.value
                        alpha = s
                        scaleX = 0.94f + 0.06f * s
                        scaleY = scaleX
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    },
                )
            }
        },
        modifier = modifier
            .semantics { isTraversalGroup = true }
            .chartSelectionGesture(behavior.selectable, behavior.keepSelection, selection, hitTest),
    ) { measurables, constraints ->
        val w = if (constraints.hasBoundedWidth) constraints.maxWidth else max(constraints.minWidth, DefaultWidth.roundToPx())
        val h = if (constraints.hasBoundedHeight && constraints.minHeight == constraints.maxHeight) {
            constraints.maxHeight
        } else {
            MochiChartDefaults.Height.roundToPx().coerceIn(
                constraints.minHeight,
                if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE,
            )
        }
        val target = transition.target.takeIf { it.count == snapshot.count } ?: snapshot
        layoutGeometry.set(
            this,
            w.toFloat(),
            h.toFloat(),
            target.axisWidth,
            target,
            layoutDirection == LayoutDirection.Rtl,
            target.yMin,
            target.yMax,
        )
        val band = layoutGeometry.band
        val plotH = (layoutGeometry.bottom - layoutGeometry.top).roundToInt().coerceAtLeast(1)
        val nodeConstraints = Constraints.fixed(band.roundToInt().coerceAtLeast(1), plotH)
        var canvas: androidx.compose.ui.layout.Placeable? = null
        var bubble: androidx.compose.ui.layout.Placeable? = null
        val nodes = arrayOfNulls<androidx.compose.ui.layout.Placeable>(snapshot.count)
        for (m in measurables) {
            when (val id = m.layoutId) {
                CanvasId -> canvas = m.measure(Constraints.fixed(w, h))
                BubbleId -> bubble = m.measure(Constraints(maxWidth = w))
                is Int -> if (id in nodes.indices) nodes[id] = m.measure(nodeConstraints)
            }
        }
        layout(w, h) {
            canvas?.place(0, 0)
            for (i in nodes.indices) {
                nodes[i]?.place((layoutGeometry.centerX(i) - band / 2f).roundToInt(), layoutGeometry.top.roundToInt())
            }
            val b = bubble
            val shown = selection.shown
            if (b != null && shown in 0 until layoutGeometry.count) {
                val x = (layoutGeometry.centerX(shown) - b.width / 2f).roundToInt().coerceIn(0, (w - b.width).coerceAtLeast(0))
                val y = if (above) (layoutGeometry.top - b.height - BubbleGap.toPx()).roundToInt() else 0
                b.place(x, y, zIndex = 1f)
            }
        }
    }
}

/** 网格线 + 纵轴标签。[other] 里也有的刻度用 [sharedAlpha]，没有的用 [ownAlpha]（0 = 不画） */
private fun DrawScope.drawTicks(
    s: ChartSnapshot,
    geo: CartesianGeometry,
    other: ChartSnapshot?,
    ownAlpha: Float,
    sharedAlpha: Float,
    colors: MochiChartColors,
    gridWidth: Float,
) {
    val gap = AxisGap.toPx()
    val fadeBand = max(16.dp.toPx(), (geo.bottom - geo.top) * 0.18f)
    for (k in s.ticks.indices) {
        val v = s.ticks[k]
        val baseAlpha = if (other == null || other.hasTick(v)) sharedAlpha else ownAlpha
        if (baseAlpha <= 0.003f) continue
        val y = geo.y(v)
        val outside = when {
            y < geo.top -> geo.top - y
            y > geo.bottom -> y - geo.bottom
            else -> 0f
        }
        if (outside >= fadeBand) continue
        val edgeFade = 1f - (outside / fadeBand).coerceIn(0f, 1f)
        val a = (baseAlpha * edgeFade).coerceIn(0f, 1f)
        if (a <= 0.003f) continue
        drawLine(colors.grid, Offset(geo.left, y), Offset(geo.right, y), strokeWidth = gridWidth, alpha = a)
        val layout = s.tickLayouts[k]
        val x = if (geo.rtl) geo.left - gap - layout.size.width else geo.right + gap
        drawText(layout, colors.axisLabel, Offset(x, y - layout.size.height / 2f), alpha = a)
    }
}

/** 横轴标签：放在类别带中心下方，夹在绘图区左右之内；放不下时按步长隔几个画一个 */
private fun DrawScope.drawXLabels(s: ChartSnapshot, geo: CartesianGeometry, stride: Int, alpha: Float, color: Color) {
    if (alpha <= 0.003f || s.xLayouts.isEmpty()) return
    val step = if (stride > 0) stride else autoStride(s.xLabelWidth + XLabelMinGap.toPx(), geo.band)
    val y = geo.bottom + XLabelGap.toPx()
    var i = 0
    while (i < s.count) {
        val layout = s.xLayouts[i]
        val w = layout.size.width.toFloat()
        val x = (geo.centerX(i) - w / 2f).coerceIn(geo.left, max(geo.left, geo.right - w))
        drawText(layout, color, Offset(x, y), alpha = alpha)
        i += step
    }
}

private fun autoStride(need: Float, band: Float): Int {
    if (!(band > 0f)) return 1
    val raw = ceil(need / band).toInt().coerceAtLeast(1)
    for (c in StrideSteps) if (c >= raw) return c
    return raw
}

private fun describePoint(s: ChartSnapshot, i: Int, format: (Float) -> String): String {
    val label = s.labels[i]
    if (s.series.size <= 1) return if (s.values.isEmpty()) label else "$label, ${format(s.values[0][i])}"
    return buildString {
        append(label)
        for (k in s.series.indices) {
            append(", ")
            append(s.series[k].name)
            append(' ')
            append(format(s.values[k][i]))
        }
    }
}

private val StrideSteps = intArrayOf(1, 2, 3, 4, 5, 7, 10, 14, 15, 20, 25, 30, 50, 100, 200, 500)

private const val CanvasId = "chart-canvas"
private const val BubbleId = "chart-bubble"

/** 绘图区到纵轴标签 */
private val AxisGap = 6.dp

/** 绘图区到横轴标签 */
private val XLabelGap = 4.dp

/** 相邻横轴标签之间至少空这么多 */
private val XLabelMinGap = 10.dp

/** 顶部最少留白：折线和点标记不被裁 */
private val MinTopInset = 4.dp

/** 气泡放在图表上方时离绘图区顶 */
private val BubbleGap = 6.dp

/** 父布局没限制宽度时的默认宽度 */
private val DefaultWidth = 320.dp
