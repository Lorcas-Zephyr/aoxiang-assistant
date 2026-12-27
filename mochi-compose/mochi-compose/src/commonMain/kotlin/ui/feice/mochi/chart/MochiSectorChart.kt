// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 环形图或饼图，用来看各部分占整体的比例，例如存储空间的使用情况。点击扇区可以选中，再次点击取消。
 * 部分很多或大小接近时难以比较，改用 [MochiBarChart]。
 *
 * @param points 每个扇区的数据。负数按 0 处理。
 * @param modifier 没有指定大小时使用默认的正方形尺寸。
 * @param innerRadiusRatio 中间空心部分的半径比例。`0f` 为实心饼图，最大 `0.92f`。
 * @param angularInset 每个扇区向内收的距离，相邻扇区的空隙是它的两倍。
 * @param cornerRadius 扇区的圆角半径。
 * @param valueFormatter 读屏使用的数值格式，例如加上单位。
 * @param behavior 是否可以选中扇区，以及动画和震动。
 * @param onSelectionChange 选中的扇区变化时调用，参数是序号。取消选中时为 `null`。
 * @param centerContent 圆环中间的内容，参数是选中的序号，没有选中时为 `null`。
 */
@Composable
public fun MochiSectorChart(
    points: ImmutableList<MochiChartPoint>,
    modifier: Modifier = Modifier,
    innerRadiusRatio: Float = MochiChartDefaults.SectorInnerRadiusRatio,
    angularInset: Dp = MochiChartDefaults.SectorAngularInset,
    cornerRadius: Dp = MochiChartDefaults.SectorCornerRadius,
    valueFormatter: (Float) -> String = MochiChartDefaults.ValueFormatter,
    colors: MochiChartColors = MochiChartDefaults.colors(),
    behavior: MochiChartBehavior = MochiChartDefaults.behavior(keepSelection = true),
    onSelectionChange: ((Int?) -> Unit)? = null,
    centerContent: (@Composable BoxScope.(selectedIndex: Int?) -> Unit)? = null,
) {
    val snapshot = remember(points, valueFormatter) {
        chartSnapshot(
            series = persistentListOf(MochiChartSeries(name = "", points = points)),
            stacked = false,
            includeZero = true,
            tickCount = 2,
            axisFormatter = valueFormatter,
            measurer = null,
            style = TextStyle.Default,
        )
    }
    val reduce = mochiReduceMotion()
    val transition = remember { ChartTransition(snapshot, behavior.animate, reduce, growFromZero = false) }
    val period = rememberFramePeriodNanos()
    val selection = remember { ChartSelectionState() }
    selection.haptics = rememberMochiHaptics(behavior.hapticProfile)
    selection.onChange = onSelectionChange

    LaunchedEffect(snapshot) {
        if (transition.target !== snapshot) {
            if (!snapshot.sameShape(transition.target)) selection.reset()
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

    val selIndex = selection.selected.takeIf { it in 0 until snapshot.count } ?: -1
    val dimStrengthState = animateFloatAsState(
        targetValue = if (selIndex >= 0) 1f else 0f,
        animationSpec = if (selIndex >= 0) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "sectorDim",
    )
    val ratioState = animateFloatAsState(
        targetValue = innerRadiusRatio.coerceIn(0f, MaxInnerRatio),
        animationSpec = if (reduce) MochiMotionTokens.Fade else MochiMotionTokens.Page,
        label = "sectorInnerRatio",
    )
    val pullState = remember { SectorPullState() }
    LaunchedEffect(selIndex, snapshot.count, reduce) {
        pullState.animateTo(selIndex, snapshot.count, reduce)
    }

    val scratchPath = remember { Path() }
    val drawGeo = remember { SectorGeometry() }
    val layoutGeo = remember { SectorGeometry() }
    val hitTest = remember(layoutGeo) { ChartHitTest { layoutGeo.hitIndexAt(it) } }
    val descriptions = remember(snapshot, valueFormatter) {
        var total = 0f
        if (snapshot.values.isNotEmpty()) {
            for (v in snapshot.values[0]) if (v > 0f) total += v
        }
        Array(snapshot.count) { i -> describeSector(snapshot, total, i, valueFormatter) }
    }
    val activeSelection = selIndex.takeIf { it >= 0 }

    Layout(
        content = {
            Spacer(
                Modifier.layoutId(CanvasId).drawBehind {
                    val p = transition.progress
                    val g = transition.spatial(p)
                    val ratio = ratioState.value
                    val marginPx = OuterMargin.toPx()
                    val insetPx = angularInset.toPx().coerceAtLeast(0f)
                    val cornerPx = cornerRadius.toPx().coerceAtLeast(0f)
                    val tick = pullState.frameTick
                    val dimStrength = if (tick >= 0) dimStrengthState.value else 0f

                    val out = transition.outgoing
                    val outVals = transition.outgoingValues
                    val outAlpha = transition.outgoingAlpha(p)
                    if (out != null && outVals != null && outVals.isNotEmpty() && outAlpha > 0.003f) {
                        drawGeo.compute(size.width, size.height, marginPx, ratio, out.count) { outVals[0][it] }
                        drawSectors(
                            scratch = scratchPath,
                            snapshot = out,
                            geo = drawGeo,
                            palette = colors.palette,
                            reveal = 1f,
                            baseAlpha = outAlpha,
                            insetPx = insetPx,
                            cornerPx = cornerPx,
                            dimStrength = 0f,
                            dimAlpha = behavior.dimAlpha,
                            pulls = null,
                            shiftMaxPx = 0f,
                            growMaxPx = 0f,
                        )
                    }

                    val target = transition.target
                    val inAlpha = transition.incomingAlpha(p)
                    val reveal = transition.revealFraction(p)
                    if (target.count > 0 && target.values.isNotEmpty() && inAlpha > 0.003f && reveal > 0.001f) {
                        drawGeo.compute(size.width, size.height, marginPx, ratio, target.count) {
                            transition.value(0, it, g)
                        }
                        drawSectors(
                            scratch = scratchPath,
                            snapshot = target,
                            geo = drawGeo,
                            palette = colors.palette,
                            reveal = reveal,
                            baseAlpha = inAlpha,
                            insetPx = insetPx,
                            cornerPx = cornerPx,
                            dimStrength = dimStrength,
                            dimAlpha = behavior.dimAlpha,
                            pulls = pullState.pulls,
                            shiftMaxPx = SelectedShift.toPx(),
                            growMaxPx = SelectedRadiusGrow.toPx(),
                        )
                    }
                },
            )
            for (i in 0 until snapshot.count) {
                val interactive = behavior.selectable && behavior.keepSelection
                Spacer(
                    Modifier.layoutId(i).semantics {
                        contentDescription = descriptions[i]
                        if (interactive) {
                            role = Role.Button
                            selected = selIndex == i
                            onClick {
                                selection.select(if (selection.selected == i) -1 else i)
                                true
                            }
                        }
                    },
                )
            }
            if (centerContent != null) {
                Box(Modifier.layoutId(CenterId), contentAlignment = Alignment.Center) {
                    centerContent(activeSelection)
                }
            }
        },
        modifier = modifier
            .semantics { isTraversalGroup = true }
            .chartSelectionGesture(behavior.selectable, behavior.keepSelection, selection, hitTest),
    ) { measurables, constraints ->
        val defaultPx = MochiChartDefaults.Height.roundToPx()
        val h = if (constraints.hasBoundedHeight && constraints.minHeight == constraints.maxHeight) {
            constraints.maxHeight
        } else {
            defaultPx.coerceIn(constraints.minHeight, if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE)
        }
        val w = if (constraints.hasBoundedWidth) {
            if (constraints.minWidth ==
                constraints.maxWidth
            ) {
                constraints.maxWidth
            } else {
                h.coerceIn(constraints.minWidth, constraints.maxWidth)
            }
        } else {
            max(constraints.minWidth, h)
        }

        val ratio = innerRadiusRatio.coerceIn(0f, MaxInnerRatio)
        layoutGeo.compute(w.toFloat(), h.toFloat(), OuterMargin.toPx(), ratio, snapshot.count) {
            if (snapshot.values.isEmpty()) 0f else snapshot.values[0][it]
        }
        layoutGeo.ringSlopPx = RingHitSlop.toPx()

        val nodeSize = MinNodeSize.roundToPx().coerceAtMost(min(w, h))
        val nodeConstraints = Constraints.fixed(nodeSize, nodeSize)
        val centerMax = if (layoutGeo.innerR > 8f) {
            ((layoutGeo.innerR - CenterPadding.toPx()).coerceAtLeast(0f) * 2f).roundToInt()
        } else {
            (layoutGeo.outerR * 1.4f).roundToInt().coerceAtLeast(0)
        }
        val centerConstraints = Constraints(maxWidth = centerMax.coerceAtMost(w), maxHeight = centerMax.coerceAtMost(h))

        var canvas: Placeable? = null
        var center: Placeable? = null
        val nodes = arrayOfNulls<Placeable>(snapshot.count)
        for (m in measurables) {
            when (val id = m.layoutId) {
                CanvasId -> canvas = m.measure(Constraints.fixed(w, h))
                CenterId -> center = m.measure(centerConstraints)
                is Int -> if (id in nodes.indices) nodes[id] = m.measure(nodeConstraints)
            }
        }

        layout(w, h) {
            canvas?.place(0, 0)
            val midR = (layoutGeo.innerR + layoutGeo.outerR) * 0.5f
            for (i in nodes.indices) {
                val node = nodes[i] ?: continue
                val midAngle = -HalfPi + (layoutGeo.startAngles[i] + layoutGeo.endAngles[i]) * 0.5f
                val nx = (
                    layoutGeo.cx + midR * cos(
                        midAngle,
                    ) - node.width * 0.5f
                    ).roundToInt().coerceIn(0, (w - node.width).coerceAtLeast(0))
                val ny = (
                    layoutGeo.cy + midR * sin(
                        midAngle,
                    ) - node.height * 0.5f
                    ).roundToInt().coerceIn(0, (h - node.height).coerceAtLeast(0))
                node.place(nx, ny)
            }
            center?.let { c ->
                c.place(((w - c.width) * 0.5f).roundToInt(), ((h - c.height) * 0.5f).roundToInt())
            }
        }
    }
}

@Stable
private class SectorPullState {
    var pulls: FloatArray = FloatArray(8)
        private set
    private var startPulls: FloatArray = FloatArray(8)
    var frameTick: Int by mutableIntStateOf(0)
        private set

    suspend fun animateTo(selectedIndex: Int, count: Int, reduce: Boolean) {
        if (pulls.size < count) {
            val cap = max(count, pulls.size * 2)
            pulls = pulls.copyOf(cap)
            startPulls = startPulls.copyOf(cap)
        }
        var anyDiff = false
        for (i in 0 until count) {
            val goal = if (i == selectedIndex) 1f else 0f
            startPulls[i] = pulls[i]
            if (abs(pulls[i] - goal) > 0.001f) anyDiff = true
        }
        if (!anyDiff) return
        if (reduce) {
            for (i in 0 until count) pulls[i] = if (i == selectedIndex) 1f else 0f
            frameTick++
            return
        }
        val spec = if (selectedIndex >= 0) MochiMotionTokens.Control else MochiMotionTokens.Settle
        animate(0f, 1f, animationSpec = spec) { t, _ ->
            for (i in 0 until count) pulls[i] = lerp(startPulls[i], if (i == selectedIndex) 1f else 0f, t)
            frameTick++
        }
    }
}

private class SectorGeometry {
    var cx: Float = 0f
    var cy: Float = 0f
    var innerR: Float = 0f
    var outerR: Float = 0f
    var count: Int = 0
    var activeCount: Int = 0
    var ringSlopPx: Float = 24f
    var startAngles: FloatArray = FloatArray(8)
        private set
    var endAngles: FloatArray = FloatArray(8)
        private set

    inline fun compute(width: Float, height: Float, marginPx: Float, innerRatio: Float, n: Int, valueAt: (Int) -> Float) {
        if (startAngles.size < n) {
            val cap = max(n, startAngles.size * 2)
            startAngles = FloatArray(cap)
            endAngles = FloatArray(cap)
        }
        cx = width * 0.5f
        cy = height * 0.5f
        outerR = (min(width, height) * 0.5f - marginPx).coerceAtLeast(1f)
        innerR = outerR * innerRatio
        count = n
        var sum = 0f
        var nonZero = 0
        for (i in 0 until n) {
            val v = max(0f, valueAt(i))
            if (v > ValueEps) {
                sum += v
                nonZero++
            }
        }
        activeCount = nonZero
        var cursor = 0f
        for (i in 0 until n) {
            startAngles[i] = cursor
            if (sum > ValueEps) {
                val v = max(0f, valueAt(i))
                if (v > ValueEps) cursor = (cursor + v / sum * TwoPi).coerceAtMost(TwoPi)
            }
            endAngles[i] = cursor
        }
    }

    fun hitIndexAt(position: Offset): Int {
        if (count <= 0 || activeCount <= 0) return -1
        val dx = position.x - cx
        val dy = position.y - cy
        val dist = hypot(dx, dy)
        val minR = if (innerR > ringSlopPx) innerR * 0.55f else 0f
        if (dist < minR || dist > outerR + ringSlopPx * 1.5f) return -1
        var a = atan2(dy, dx) + HalfPi
        if (a < 0f) a += TwoPi
        if (a >= TwoPi) a -= TwoPi
        for (i in 0 until count) {
            val s = startAngles[i]
            val e = endAngles[i]
            if (e - s > AngleEps && a >= s && a <= e) return i
        }
        return -1
    }
}

private fun DrawScope.drawSectors(
    scratch: Path,
    snapshot: ChartSnapshot,
    geo: SectorGeometry,
    palette: ImmutableList<Color>,
    reveal: Float,
    baseAlpha: Float,
    insetPx: Float,
    cornerPx: Float,
    dimStrength: Float,
    dimAlpha: Float,
    pulls: FloatArray?,
    shiftMaxPx: Float,
    growMaxPx: Float,
) {
    val maxAngle = TwoPi * reveal.coerceIn(0f, 1f)
    val singleFull = geo.activeCount == 1 && reveal >= 0.999f
    for (i in 0 until geo.count) {
        val a0 = geo.startAngles[i]
        val sweep = min(geo.endAngles[i], maxAngle) - a0
        if (sweep <= AngleEps) continue
        val pull = if (pulls != null && i < pulls.size) pulls[i] else 0f
        val selFactor = lerp(1f, lerp(dimAlpha, 1f, pull.coerceIn(0f, 1f)), dimStrength)
        val alpha = (baseAlpha * selFactor).coerceIn(0f, 1f)
        if (alpha <= 0.003f) continue

        val midRad = -HalfPi + a0 + sweep * 0.5f
        val shift = shiftMaxPx * pull
        buildSectorPath(
            path = scratch,
            cx = geo.cx + shift * cos(midRad),
            cy = geo.cy + shift * sin(midRad),
            innerR = geo.innerR,
            outerR = geo.outerR + growMaxPx * pull,
            startRad = -HalfPi + a0,
            sweepRad = sweep,
            insetPx = if (singleFull) 0f else insetPx,
            cornerPx = cornerPx,
            fullCircle = singleFull,
        )
        if (!scratch.isEmpty) drawPath(scratch, color = sectorColor(snapshot, i, palette), alpha = alpha)
    }
}

private fun buildSectorPath(
    path: Path,
    cx: Float,
    cy: Float,
    innerR: Float,
    outerR: Float,
    startRad: Float,
    sweepRad: Float,
    insetPx: Float,
    cornerPx: Float,
    fullCircle: Boolean,
) {
    path.rewind()
    if (sweepRad <= AngleEps || outerR <= 1f) return
    if (fullCircle && sweepRad >= TwoPi - 1e-3f) {
        path.fillType = PathFillType.EvenOdd
        path.addOval(Rect(cx - outerR, cy - outerR, cx + outerR, cy + outerR))
        if (innerR > 0.5f) path.addOval(Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR))
        return
    }

    path.fillType = PathFillType.NonZero
    val sweep = sweepRad.coerceAtMost(TwoPi - 1e-3f)
    val a0 = startRad
    val a1 = startRad + sweep
    val half = sweep * 0.5f
    val sinHalf = if (half >= HalfPi) 1f else sin(half)
    val d = insetPx.coerceAtLeast(0f).coerceAtMost(outerR * sinHalf * 0.45f)
    val r = innerR.coerceAtLeast(0f)

    if (r > 0.5f && d < r * sinHalf - 0.25f) {
        val thickness = outerR - r
        if (thickness <= 0.5f) return
        var rcOut = cornerPx.coerceAtMost((outerR * sinHalf - d) / (1f + sinHalf)).coerceAtMost(thickness * 0.48f).coerceAtLeast(0f)
        val maxInArc = if (half >= HalfPi) r - d - 0.2f else (r * sinHalf - d) / (1f - sinHalf).coerceAtLeast(1e-3f)
        var rcIn = cornerPx.coerceAtMost(maxInArc).coerceAtMost(thickness * 0.48f).coerceAtLeast(0f)
        val uOut2 = (outerR - rcOut) * (outerR - rcOut) - (d + rcOut) * (d + rcOut)
        val uIn2 = (r + rcIn) * (r + rcIn) - (d + rcIn) * (d + rcIn)
        if (uOut2 < uIn2) {
            val common = min(rcOut, rcIn).coerceAtMost(thickness * 0.45f)
            rcOut = common
            rcIn = common
        }
        path.traceOuterRim(cx, cy, outerR, a0, a1, d, rcOut)
        val rInCenter = (r + rcIn).coerceAtLeast(1e-3f)
        val deltaIn = asin(((d + rcIn) / rInCenter).coerceIn(0f, 1f))
        val thetaIn0 = a0 + deltaIn
        val thetaIn1 = a1 - deltaIn
        if (rcIn > 0.1f) {
            path.arcCircle(cx + rInCenter * cos(thetaIn1), cy + rInCenter * sin(thetaIn1), rcIn, a1 + HalfPi, HalfPi - deltaIn)
        }
        path.arcCircle(cx, cy, r, thetaIn1, -max(0f, thetaIn1 - thetaIn0))
        if (rcIn > 0.1f) {
            path.arcCircle(cx + rInCenter * cos(thetaIn0), cy + rInCenter * sin(thetaIn0), rcIn, thetaIn0 + PiFloat, HalfPi - deltaIn)
        }
        path.close()
        return
    }

    val apexR = if (half < HalfPi - 0.02f && d > 0f) d / max(sin(half), 1e-3f) else d
    if (apexR >= outerR - 0.5f) return
    val rcOut = cornerPx.coerceAtMost((outerR * sinHalf - d) / (1f + sinHalf)).coerceAtMost((outerR - apexR) * 0.35f).coerceAtLeast(0f)
    path.traceOuterRim(cx, cy, outerR, a0, a1, d, rcOut)
    if (half < HalfPi - 0.02f) {
        val rOutCenter = (outerR - rcOut).coerceAtLeast(1e-3f)
        val uOut = sqrt(max(0f, rOutCenter * rOutCenter - (d + rcOut) * (d + rcOut)))
        val rcTip = cornerPx.coerceAtMost((uOut * tan(half) - d).coerceAtLeast(0f) * 0.75f)
        val mid = (a0 + a1) * 0.5f
        if (rcTip > 0.2f) {
            val tipDist = (d + rcTip) / max(sin(half), 1e-3f)
            path.arcCircle(cx + tipDist * cos(mid), cy + tipDist * sin(mid), rcTip, a1 + HalfPi, (PiFloat - sweep).coerceAtLeast(0f))
        } else {
            val tipDist = (d / max(sin(half), 1e-3f)).coerceAtMost(outerR - rcOut)
            path.lineTo(cx + tipDist * cos(mid), cy + tipDist * sin(mid))
        }
    } else {
        path.lineTo(cx + d * sin(a1), cy - d * cos(a1))
        path.lineTo(cx - d * sin(a0), cy + d * cos(a0))
    }
    path.close()
}

private fun Path.traceOuterRim(cx: Float, cy: Float, outerR: Float, a0: Float, a1: Float, d: Float, rcOut: Float) {
    val rOutCenter = (outerR - rcOut).coerceAtLeast(1e-3f)
    val deltaOut = asin(((d + rcOut) / rOutCenter).coerceIn(0f, 1f))
    val thetaOut0 = a0 + deltaOut
    val thetaOut1 = a1 - deltaOut
    if (rcOut > 0.1f) {
        arcCircle(cx + rOutCenter * cos(thetaOut0), cy + rOutCenter * sin(thetaOut0), rcOut, a0 - HalfPi, HalfPi + deltaOut, true)
    }
    arcCircle(cx, cy, outerR, thetaOut0, max(0f, thetaOut1 - thetaOut0), forceMoveTo = rcOut <= 0.1f)
    if (rcOut > 0.1f) {
        arcCircle(cx + rOutCenter * cos(thetaOut1), cy + rOutCenter * sin(thetaOut1), rcOut, thetaOut1, HalfPi + deltaOut)
    }
}

private fun Path.arcCircle(cx: Float, cy: Float, r: Float, startRad: Float, sweepRad: Float, forceMoveTo: Boolean = false) {
    arcTo(Rect(cx - r, cy - r, cx + r, cy + r), startRad * RadToDeg, sweepRad * RadToDeg, forceMoveTo)
}

private fun sectorColor(snapshot: ChartSnapshot, i: Int, palette: ImmutableList<Color>): Color {
    val pc = snapshot.series.firstOrNull()?.points?.getOrNull(i)?.color ?: Color.Unspecified
    if (pc != Color.Unspecified) return pc
    return if (palette.isEmpty()) Color.Gray else palette[i % palette.size]
}

private fun describeSector(snapshot: ChartSnapshot, total: Float, i: Int, format: (Float) -> String): String {
    val label = snapshot.labels[i]
    val v = if (snapshot.values.isEmpty()) 0f else max(0f, snapshot.values[0][i])
    val pct = if (total > ValueEps) (v / total * 100f).roundToInt() else 0
    return "$label, ${format(v)}, $pct%"
}

private const val CanvasId = "sector-canvas"
private const val CenterId = "sector-center"
private const val PiFloat = PI.toFloat()
private const val HalfPi = PiFloat * 0.5f
private const val TwoPi = PiFloat * 2f
private const val RadToDeg = 180f / PiFloat
private const val MaxInnerRatio = 0.92f
private const val ValueEps = 1e-4f
private const val AngleEps = 1e-4f

private val OuterMargin = 8.dp
private val SelectedShift = 5.dp
private val SelectedRadiusGrow = 1.5.dp
private val CenterPadding = 10.dp
private val RingHitSlop = 20.dp
private val MinNodeSize = 44.dp
