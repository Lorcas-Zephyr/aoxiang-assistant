// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.drawFilteredLayer

/**
 * 分别控制横向和竖向的模糊程度，适合做快速滚动时的拖影。各方向模糊相同时用 [mochiBlur]。
 *
 * @param overflow 内容画出自身边界多远，设置后超出的部分也会一起模糊。
 * @param radiusX 返回横向模糊半径，可以逐帧变化。
 * @param radiusY 返回竖向模糊半径，可以逐帧变化。
 */
public fun Modifier.mochiAxisBlur(overflow: Dp = 0.dp, radiusX: () -> Dp = { 0.dp }, radiusY: () -> Dp = { 0.dp }): Modifier =
    this then AxisBlurElement(radiusX, radiusY, overflow)

private class AxisBlurElement(val radiusX: () -> Dp, val radiusY: () -> Dp, val overflow: Dp) : ModifierNodeElement<AxisBlurNode>() {
    override fun create(): AxisBlurNode = AxisBlurNode(radiusX, radiusY, overflow)

    override fun update(node: AxisBlurNode) {
        val changed = node.radiusX !== radiusX || node.radiusY !== radiusY || node.overflow != overflow
        node.radiusX = radiusX
        node.radiusY = radiusY
        node.overflow = overflow
        if (changed) node.invalidatePlan()
    }

    override fun hashCode(): Int = (radiusX.hashCode() * 31 + radiusY.hashCode()) * 31 + overflow.hashCode()

    override fun equals(other: Any?): Boolean =
        other is AxisBlurElement && other.radiusX === radiusX && other.radiusY === radiusY && other.overflow == overflow

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiAxisBlur"
        properties["overflow"] = overflow
    }
}

private data class AxisBlurPlan(val kx: Int, val ky: Int, val lowX: Float, val lowY: Float)

internal class AxisBlurNode(var radiusX: () -> Dp, var radiusY: () -> Dp, var overflow: Dp) :
    Modifier.Node(),
    DrawModifierNode {
    private var cachedDensity by mutableFloatStateOf(1f)
    private var plan: State<AxisBlurPlan?>? = null
    private var layer: GraphicsLayer? = null
    private var effect: RenderEffect? = null
    private var lastLowX: Float = -1f
    private var lastLowY: Float = -1f

    fun invalidatePlan() {
        plan = null
        invalidateDraw()
    }

    private fun planState(density: Density): State<AxisBlurPlan?> {
        val d = density.density
        if (cachedDensity != d) cachedDensity = d
        return plan ?: derivedStateOf {
            if (!MochiGraphics.blur) return@derivedStateOf null
            val dx = radiusX().value.let { if (it.isFinite()) it * cachedDensity * MochiGraphics.blurScale else 0f }
            val dy = radiusY().value.let { if (it.isFinite()) it * cachedDensity * MochiGraphics.blurScale else 0f }
            if (dx < 0.75f && dy < 0.75f) return@derivedStateOf null
            val kx = axisDownsample(dx)
            val ky = axisDownsample(dy)
            // 正交轴维持极小正值，避免部分驱动将单零轴当作空操作跳过
            val lx = if (dx < 0.5f) 0.1f else (axisLowRadius(dx, kx) * 2f).roundToInt() * 0.5f
            val ly = if (dy < 0.5f) 0.1f else (axisLowRadius(dy, ky) * 2f).roundToInt() * 0.5f
            AxisBlurPlan(kx, ky, max(0.1f, lx), max(0.1f, ly))
        }.also { plan = it }
    }

    override fun ContentDrawScope.draw() {
        val p = planState(requireDensity()).value
        if (p == null || size.width < 1f || size.height < 1f) {
            release()
            drawContent()
            return
        }
        val kx = p.kx
        val ky = p.ky
        val overPx = overflow.toPx().coerceAtLeast(0f)
        val overX = ceil(overPx / kx).toInt() + glBlurPadding(p.lowX)
        val overY = ceil(overPx / ky).toInt() + glBlurPadding(p.lowY)
        val shiftX = overX.toFloat() * kx
        val shiftY = overY.toFloat() * ky
        val w = ceil(size.width / kx).toInt().coerceAtLeast(1) + overX * 2
        val h = ceil(size.height / ky).toInt().coerceAtLeast(1) + overY * 2

        val ctx = requireGraphicsContext()
        val l = layer ?: ctx.createGraphicsLayer().also { layer = it }
        val wantStrategy = if (kx > 1 || ky > 1) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        if (l.compositingStrategy != wantStrategy) {
            l.compositingStrategy = wantStrategy
        }
        val e = if (p.lowX == lastLowX && p.lowY == lastLowY && effect != null) {
            effect!!
        } else {
            layerBlurEffect(p.lowX, p.lowY, TileMode.Decal).also {
                effect = it
                lastLowX = p.lowX
                lastLowY = p.lowY
            }
        }
        l.record(IntSize(w, h)) {
            translate(overX.toFloat(), overY.toFloat()) {
                if (kx == 1 && ky == 1) {
                    this@draw.drawContent()
                } else {
                    scale(1f / kx, 1f / ky, pivot = Offset.Zero) {
                        this@draw.drawContent()
                    }
                }
            }
        }
        translate(-shiftX, -shiftY) {
            if (kx == 1 && ky == 1) {
                drawFilteredLayer(l, e)
            } else {
                scale(kx.toFloat(), ky.toFloat(), pivot = Offset.Zero) {
                    drawFilteredLayer(l, e)
                }
            }
        }
    }

    private fun release() {
        val l = layer ?: return
        if (isAttached) requireGraphicsContext().releaseGraphicsLayer(l)
        layer = null
    }

    override fun onDetach() {
        release()
        plan = null
        effect = null
        lastLowX = -1f
        lastLowY = -1f
    }
}

private fun axisBlurSigma(r: Float): Float = if (r <= 0f) 0f else 0.57735f * r + 0.5f

private fun axisDownsample(r: Float): Int {
    if (r < 0.75f) return 1
    val sigma = axisBlurSigma(r)
    return when {
        sigma >= 6.5f -> 4
        sigma >= 3.0f -> 2
        else -> 1
    }
}

private fun axisLowRadius(r: Float, k: Int): Float {
    if (k == 1) return r.coerceAtLeast(0.5f)
    val sigma = axisBlurSigma(r)
    val interp = k / 2.45f
    val lowSigma = sqrt((sigma * sigma - interp * interp).coerceAtLeast(0f)) / k
    return ((lowSigma - 0.5f) / 0.57735f).coerceAtLeast(0.5f)
}
