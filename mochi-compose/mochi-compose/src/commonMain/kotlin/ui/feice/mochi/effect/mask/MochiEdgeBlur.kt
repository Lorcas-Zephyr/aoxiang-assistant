// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.mask

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import ui.feice.mochi.effect.glass.BackdropScrollNode
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.MochiLayerBackdrop
import ui.feice.mochi.effect.glass.ScrollEdgeBlurHost
import ui.feice.mochi.effect.glass.ScrollEdgeBlurHostKey
import ui.feice.mochi.theme.LocalMochiMaterials
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.PlatformBackdropRaster
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.needsGlBlur
import ui.feice.mochi.utils.recordClipped
import ui.feice.mochi.utils.saturatedBlur
import ui.feice.mochi.utils.snapshotBlurSource
import ui.feice.mochi.utils.supportsBlur

/**
 * 顶栏下方的滚动边缘模糊，加在滚动容器上：
 * - 均匀毛玻璃（[MochiTopBarStyle.Frosted]）降采样后用固定半径模糊，按透明度淡入。
 * - 渐变模糊（[MochiTopBarStyle.GradientBlur]）混合多级高斯模糊。
 * - 未启用滚动边缘或不支持模糊时原样绘制。
 */
public fun Modifier.mochiScrollEdgeBlur(top: Dp, alpha: () -> Float = { 1f }): Modifier =
    this then ScrollEdgeBlurElement(top, null, alpha, backdrop = null)

/** 绘制阶段读取像素高度的滚动边缘模糊。 */
internal fun Modifier.mochiScrollEdgeBlur(linePx: () -> Float, progress: () -> Float = { 1f }): Modifier =
    this then ScrollEdgeBlurElement(Dp.Unspecified, linePx, progress, backdrop = null)

/** 融合滚动边缘模糊与玻璃背景来源：单次顶带录制同时供给边缘模糊与 [MochiLayerBackdrop]。 */
internal fun Modifier.mochiScrollEdgeBlurSource(top: Dp, alpha: () -> Float = { 1f }, backdrop: MochiBackdrop? = null): Modifier =
    (if (backdrop == null) this else this.graphicsLayer()) then
        ScrollEdgeBlurElement(top, null, alpha, backdrop)

/** 像素高度版的融合滚动边缘模糊与玻璃背景来源。 */
internal fun Modifier.mochiScrollEdgeBlurSource(
    linePx: () -> Float,
    progress: () -> Float = { 1f },
    backdrop: MochiBackdrop? = null,
): Modifier = (if (backdrop == null) this else this.graphicsLayer()) then
    ScrollEdgeBlurElement(Dp.Unspecified, linePx, progress, backdrop)

private data class ScrollEdgeBlurElement(val top: Dp, val linePx: (() -> Float)?, val alpha: () -> Float, val backdrop: MochiBackdrop?) :
    ModifierNodeElement<ScrollEdgeBlurNode>() {
    override fun create(): ScrollEdgeBlurNode = ScrollEdgeBlurNode(top, linePx, alpha, backdrop)

    override fun update(node: ScrollEdgeBlurNode) {
        val backdropChanged = node.explicitBackdrop !== backdrop
        val paramsChanged = node.top != top || node.linePx != linePx || node.alpha != alpha
        if (backdropChanged) {
            node.detachExplicitBackdrop()
            node.explicitBackdrop = backdrop
        }
        node.top = top
        node.linePx = linePx
        node.alpha = alpha
        if (backdropChanged) {
            node.syncCoordinatesToBackdrop()
        }
        if (backdropChanged || paramsChanged) {
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = if (backdrop == null) "mochiScrollEdgeBlur" else "mochiScrollEdgeBlurSource"
    }
}

private class ScrollEdgeBlurNode(var top: Dp, var linePx: (() -> Float)?, var alpha: () -> Float, var explicitBackdrop: MochiBackdrop?) :
    BackdropScrollNode(),
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    GlobalPositionAwareModifierNode,
    ScrollEdgeBlurHost {
    override val traverseKey: Any get() = ScrollEdgeBlurHostKey

    private var rawStripLayer: GraphicsLayer? = null
    private var frostedMidLayer: GraphicsLayer? = null
    private var frostedBlurLayer: GraphicsLayer? = null
    private var frostedGlOutput: GraphicsLayer? = null
    private var fadeSharpLayer: GraphicsLayer? = null
    private var fadeBlurLayer: GraphicsLayer? = null
    private var fadeCompLayer: GraphicsLayer? = null
    private var frostedEffectCache: androidx.compose.ui.graphics.RenderEffect? = null
    private var lastFrostedRx: Float = Float.NaN
    private var lastFrostedRy: Float = Float.NaN

    private var gradBand: MultiOctaveBlurBand? = null
    private val gradMasks = OctaveGradientMaskCache()
    private var rawStripRaster: PlatformBackdropRaster? = null
    private var frostedBandRaster: PlatformBackdropRaster? = null

    private var boundBackdrop: MochiLayerBackdrop? = null
    private var lastCoordinates: LayoutCoordinates? = null

    private fun currentTarget(): MochiLayerBackdrop? = (explicitBackdrop?.layer as? MochiLayerBackdrop) ?: boundBackdrop

    override val capturesBackdrop: Boolean get() = currentTarget() != null
    override val refreshesOnScroll: Boolean get() = true

    override fun bindBackdrop(target: MochiLayerBackdrop) {
        if (boundBackdrop === target) {
            syncCoordinatesToBackdrop()
            return
        }
        detachBoundBackdropOnly()
        boundBackdrop = target
        syncCoordinatesToBackdrop()
        if (isAttached) invalidateDraw()
    }

    override fun unbindBackdrop(target: MochiLayerBackdrop) {
        if (boundBackdrop !== target) return
        detachBoundBackdropOnly()
        boundBackdrop = null
        if (isAttached) invalidateDraw()
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        lastCoordinates = coordinates
        syncCoordinatesToBackdrop()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        lastCoordinates = coordinates
        syncCoordinatesToBackdrop()
    }

    fun syncCoordinatesToBackdrop() {
        val coords = lastCoordinates ?: return
        val target = currentTarget() ?: return
        if (coords.isAttached && target.layerCoordinates !== coords) {
            target.layerCoordinates = coords
        }
    }

    private fun releaseBlurLayers() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        gradBand?.release(ctx)
        gradBand = null
        frostedBandRaster?.release()
        frostedBandRaster = null
        frostedMidLayer?.let { ctx?.releaseGraphicsLayer(it) }
        frostedMidLayer = null
        frostedBlurLayer?.let { ctx?.releaseGraphicsLayer(it) }
        frostedBlurLayer = null
        frostedGlOutput?.let { ctx?.releaseGraphicsLayer(it) }
        frostedGlOutput = null
        fadeSharpLayer?.let { ctx?.releaseGraphicsLayer(it) }
        fadeSharpLayer = null
        fadeBlurLayer?.let { ctx?.releaseGraphicsLayer(it) }
        fadeBlurLayer = null
        fadeCompLayer?.let { ctx?.releaseGraphicsLayer(it) }
        fadeCompLayer = null
        frostedEffectCache = null
        lastFrostedRx = Float.NaN
        lastFrostedRy = Float.NaN
    }

    private fun releaseAllLayers() {
        releaseBlurLayers()
        rawStripRaster?.release()
        rawStripRaster = null
        val ctx = if (isAttached) requireGraphicsContext() else null
        rawStripLayer?.let { ctx?.releaseGraphicsLayer(it) }
        rawStripLayer = null
    }

    private fun clearPublishedFrom(target: MochiLayerBackdrop?) {
        if (target == null) return
        val coords = lastCoordinates
        if (coords != null && target.layerCoordinates === coords) {
            target.layerCoordinates = null
        }
        val raw = rawStripLayer
        val ctx = if (isAttached) requireGraphicsContext() else null
        if (raw != null) {
            target.clearSourceLayer(raw, ctx)
        } else {
            target.clearTopBandOverlay()
        }
    }

    fun detachExplicitBackdrop() {
        clearPublishedFrom(explicitBackdrop?.layer as? MochiLayerBackdrop)
    }

    private fun detachBoundBackdropOnly() {
        clearPublishedFrom(boundBackdrop)
    }

    override fun onDetach() {
        super.onDetach()
        clearPublishedFrom(currentTarget())
        releaseAllLayers()
        boundBackdrop = null
        lastCoordinates = null
    }

    private fun ContentDrawScope.recordRawTopStrip(ctx: GraphicsContext, w: Int, capH: Int): GraphicsLayer {
        val raw = rawStripLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            rawStripLayer = it
        }
        recordClipped(raw, IntSize(w, capH)) {
            clipRect(0f, 0f, w.toFloat(), capH.toFloat()) {
                this@recordRawTopStrip.drawContent()
            }
        }
        val raster = rawStripRaster ?: PlatformBackdropRaster().also { rawStripRaster = it }
        if (raster.record(this, raw, w, capH)) {
            recordClipped(raw, IntSize(w, capH)) {
                raster.draw(this, w.toFloat(), capH.toFloat())
            }
        }
        return raw
    }

    override fun ContentDrawScope.draw() {
        val target = currentTarget()
        val edge = currentValueOf(LocalMochiMaterials).scrollEdge
        val a = alpha().coerceIn(0f, 1f)
        val styleBlurs = supportsBlur &&
            edge != null &&
            edge.style.blurs &&
            edge.blur.value > 0f
        val canBlur = styleBlurs && a > 0.001f

        if (size.width < 1f || size.height < 1f) {
            target?.clearTopBandOverlay()
            drawContent()
            return
        }
        if (!canBlur && target == null) {
            if (!styleBlurs) releaseAllLayers()
            drawContent()
            return
        }

        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()
        val rawLine = linePx?.invoke() ?: top.toPx()
        val line = min(size.height, max(0f, rawLine))
        val lineInt = min(h, ceil(line).toInt().coerceAtLeast(1))
        val barMargin = ceil(48.dp.toPx()).toInt()
        val ctx = requireGraphicsContext()

        if (!canBlur) {
            if (!styleBlurs) releaseBlurLayers()
            val capH = min(h, lineInt + barMargin).coerceAtLeast(1)
            drawContent()
            if (target != null) {
                val raw = recordRawTopStrip(ctx, w, capH)
                target.publishSource(
                    rawLayer = raw,
                    topBand = null,
                    bandBottom = 0,
                    el = 0f,
                    et = 0f,
                    invSx = 1f,
                    invSy = 1f,
                    density = this,
                    layoutDirection = layoutDirection,
                    srcW = size.width,
                    srcH = capH.toFloat(),
                    offsetY = 0f,
                )
            }
            return
        }

        if (edge.style == MochiTopBarStyle.GradientBlur) {
            drawGradientTopBar(ctx, target, edge, a, line, lineInt, barMargin, w, h)
            return
        }
        drawFrostedTopBar(ctx, target, edge.blur.toPx(), a, lineInt, barMargin, w, h)
    }

    private fun ContentDrawScope.drawGradientTopBar(
        ctx: GraphicsContext,
        target: MochiLayerBackdrop?,
        edge: ui.feice.mochi.theme.MochiScrollEdge,
        a: Float,
        line: Float,
        lineInt: Int,
        barMargin: Int,
        w: Int,
        h: Int,
    ) {
        // 半径固定，淡入只改各级的权重：换半径会换降采样档位，刚开始滚动时会一跳一跳
        val sigma = edge.blur.toPx() * GradientBlurSigmaScale
        val mid = line - edge.inset.toPx()
        val soft = edge.softness.toPx().coerceAtLeast(0.5f)
        val bandBottom = min(h, ceil(mid + soft * 0.85f).toInt() + 1)
        if (sigma < MinSigma || bandBottom <= 1) {
            drawContent()
            if (target != null) {
                val capH = min(h, lineInt + barMargin).coerceAtLeast(1)
                val raw = recordRawTopStrip(ctx, w, capH)
                target.publishSource(raw, null, 0, 0f, 0f, 1f, 1f, this, layoutDirection, size.width, capH.toFloat(), 0f)
            }
            return
        }

        val reach = progressiveBlurReachPx(sigma)
        val eb = min(h, bandBottom + reach)
        val capH = min(h, max(eb, lineInt + barMargin)).coerceAtLeast(bandBottom)
        // 无论是否开启液态玻璃（target 是否为 null），始终通过 DrawScope.record 捕获顶带原始内容，
        // 避免离屏层使用外部 ContentDrawScope 导致录制为空使渐变模糊失效
        val raw = recordRawTopStrip(ctx, w, capH)

        if (bandBottom < h) {
            clipRect(0f, bandBottom.toFloat(), w.toFloat(), h.toFloat()) {
                this@drawGradientTopBar.drawContent()
            }
        }
        val masks = gradMasks.get(mid, soft, bandBottom, a)
        val band = gradBand ?: MultiOctaveBlurBand(boostSaturation = true).also { gradBand = it }
        val bakedBand = band.renderAndDraw(
            scope = this,
            ctx = ctx,
            visLeft = 0,
            visTop = 0,
            visRight = w,
            visBottom = bandBottom,
            extLeft = 0,
            extTop = 0,
            extRight = w,
            extBottom = eb,
            sigmaPx = sigma,
            masks = masks,
            includeSharp = true,
            bakeForReuse = true,
        ) {
            drawLayer(raw)
        }
        if (target != null) {
            target.publishSource(
                rawLayer = raw,
                topBand = bakedBand,
                bandBottom = if (bakedBand != null) bandBottom else 0,
                el = 0f,
                et = 0f,
                invSx = 1f,
                invSy = 1f,
                density = this,
                layoutDirection = layoutDirection,
                srcW = size.width,
                srcH = capH.toFloat(),
                offsetY = 0f,
            )
        }
    }

    private fun ContentDrawScope.drawFrostedTopBar(
        ctx: GraphicsContext,
        target: MochiLayerBackdrop?,
        maxSigma: Float,
        a: Float,
        lineInt: Int,
        barMargin: Int,
        w: Int,
        h: Int,
    ) {
        if (maxSigma < MinSigma || lineInt <= 1) {
            drawContent()
            if (target != null) {
                val capH = min(h, lineInt + barMargin).coerceAtLeast(1)
                val raw = recordRawTopStrip(ctx, w, capH)
                target.publishSource(raw, null, 0, 0f, 0f, 1f, 1f, this, layoutDirection, size.width, capH.toFloat(), 0f)
            }
            return
        }
        val reach = ceil(maxSigma * 2.5f).toInt() + 4
        val eb = min(h, lineInt + reach)
        val capH = min(h, max(eb, lineInt + barMargin)).coerceAtLeast(lineInt)
        val ew = w.toFloat()
        val eh = eb.toFloat()
        val downsample = uniformDownsample(maxSigma)
        val lw = ceil(ew / downsample).toInt().coerceAtLeast(1)
        val lh = ceil(eh / downsample).toInt().coerceAtLeast(1)
        val sx = lw.toFloat() / ew
        val sy = lh.toFloat() / eh
        val invSx = ew / lw.toFloat()
        val invSy = eh / lh.toFloat()

        val interpX = if (downsample == 1) 0f else invSx / 2.45f
        val interpY = if (downsample == 1) 0f else invSy / 2.45f
        val lowSigmaX = sqrt((maxSigma * maxSigma - interpX * interpX).coerceAtLeast(0f)) * sx
        val lowSigmaY = sqrt((maxSigma * maxSigma - interpY * interpY).coerceAtLeast(0f)) * sy
        val rx = (((lowSigmaX - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f
        val ry = (((lowSigmaY - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f

        val input = frostedBlurLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            it.compositingStrategy = CompositingStrategy.Offscreen
            frostedBlurLayer = it
        }
        if (frostedEffectCache == null || rx != lastFrostedRx || ry != lastFrostedRy) {
            frostedEffectCache = saturatedBlur(rx, ry, 1.28f, mirror = true)
            if (!needsGlBlur) input.renderEffect = frostedEffectCache
            lastFrostedRx = rx
            lastFrostedRy = ry
        }

        val isFading = a < 0.999f
        val raw = recordRawTopStrip(ctx, w, capH)
        val safeDensity = Density(density, fontScale)
        val dir = layoutDirection

        if (downsample >= 4) {
            val midW = ceil(ew * 0.5f).toInt().coerceAtLeast(1)
            val midH = ceil(eh * 0.5f).toInt().coerceAtLeast(1)
            val mid = frostedMidLayer ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                frostedMidLayer = it
            }
            mid.recordClipped(safeDensity, dir, IntSize(midW, midH)) {
                scale(midW.toFloat() / ew, midH.toFloat() / eh, Offset.Zero) {
                    clipRect(0f, 0f, ew, eh) { drawLayer(raw) }
                }
            }
            input.recordClipped(safeDensity, dir, IntSize(lw, lh)) {
                scale(lw.toFloat() / midW.toFloat(), lh.toFloat() / midH.toFloat(), Offset.Zero) {
                    drawLayer(mid)
                }
            }
        } else {
            input.recordClipped(safeDensity, dir, IntSize(lw, lh)) {
                if (downsample == 1) {
                    clipRect(0f, 0f, ew, eh) { drawLayer(raw) }
                } else {
                    scale(sx, sy, Offset.Zero) {
                        clipRect(0f, 0f, ew, eh) { drawLayer(raw) }
                    }
                }
            }
        }

        if (lineInt < h) {
            clipRect(0f, lineInt.toFloat(), w.toFloat(), h.toFloat()) {
                this@drawFrostedTopBar.drawContent()
            }
        }
        // 顶带还会作为玻璃的背景。只算一次模糊，屏幕和玻璃都读同一层。
        var blurLayer = if (needsGlBlur) {
            val output = frostedGlOutput ?: ctx.createGraphicsLayer().also { frostedGlOutput = it }
            output.recordClipped(safeDensity, dir, IntSize(lw, lh)) {
                drawFilteredLayer(input, frostedEffectCache)
            }
            output
        } else {
            input
        }
        val fRaster = frostedBandRaster ?: PlatformBackdropRaster().also { frostedBandRaster = it }
        val activeTopBand: GraphicsLayer
        if (isFading) {
            // 预乘空间精确线性插值 (1 - a)*raw + a*blur，消除半透明卡片间隙在 50% 过渡时的 alpha 凹陷
            val sharpPart = fadeSharpLayer ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                fadeSharpLayer = it
            }
            sharpPart.alpha = 1f - a
            sharpPart.recordClipped(safeDensity, dir, IntSize(w, lineInt)) {
                clipRect(0f, 0f, ew, lineInt.toFloat()) { drawLayer(raw) }
            }
            val blurPart = fadeBlurLayer ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                it.blendMode = BlendMode.Plus
                fadeBlurLayer = it
            }
            blurPart.alpha = a
            blurPart.recordClipped(safeDensity, dir, IntSize(w, lineInt)) {
                clipRect(0f, 0f, ew, lineInt.toFloat()) {
                    if (downsample == 1) drawLayer(blurLayer) else scale(invSx, invSy, Offset.Zero) { drawLayer(blurLayer) }
                }
            }
            val comp = fadeCompLayer ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                fadeCompLayer = it
            }
            comp.recordClipped(safeDensity, dir, IntSize(w, lineInt)) {
                drawLayer(sharpPart)
                drawLayer(blurPart)
            }
            if (fRaster.record(this, comp, w, lineInt)) {
                comp.recordClipped(safeDensity, dir, IntSize(w, lineInt)) {
                    fRaster.draw(this, ew, lineInt.toFloat())
                }
            }
            clipRect(0f, 0f, ew, lineInt.toFloat()) {
                drawLayer(comp)
            }
            activeTopBand = comp
        } else {
            if (fRaster.record(this, blurLayer, lw, lh)) {
                val bakedOut = frostedGlOutput ?: ctx.createGraphicsLayer().also { frostedGlOutput = it }
                bakedOut.recordClipped(safeDensity, dir, IntSize(lw, lh)) {
                    fRaster.draw(this, lw.toFloat(), lh.toFloat())
                }
                blurLayer = bakedOut
            }
            clipRect(0f, 0f, ew, lineInt.toFloat()) {
                if (downsample == 1) {
                    drawLayer(blurLayer)
                } else {
                    scale(invSx, invSy, Offset.Zero) { drawLayer(blurLayer) }
                }
            }
            activeTopBand = blurLayer
        }

        if (target != null) {
            val useUnscaledBand = isFading || downsample == 1
            target.publishSource(
                rawLayer = raw,
                topBand = activeTopBand,
                bandBottom = lineInt,
                el = 0f,
                et = 0f,
                invSx = if (useUnscaledBand) 1f else invSx,
                invSy = if (useUnscaledBand) 1f else invSy,
                density = this,
                layoutDirection = layoutDirection,
                srcW = size.width,
                srcH = capH.toFloat(),
                offsetY = 0f,
            )
        }
    }
}

/**
 * 让内容的边缘逐渐变模糊，越靠近边缘越模糊。只想让边缘淡出时用 [mochiFadeMask]。
 * 设备不支持模糊时没有效果。
 *
 * @param edges 哪几条边需要模糊，以及模糊的范围。
 * @param blur 最边缘处的模糊半径。
 * @param amount 各边效果的强度，可以随滚动变化。
 */
public fun Modifier.mochiProgressiveBlur(
    edges: MochiFadeEdges,
    blur: Dp = MochiProgressiveBlurDefaults.Blur,
    amount: MochiFadeAmount = MochiFadeAmount { 1f },
): Modifier = this then ProgressiveBlurElement(edges, amount, blur)

/** 渐进模糊在遮罩边缘使用的默认强度。 */
public object MochiProgressiveBlurDefaults {
    /** 最靠边处的模糊 sigma。 */
    public val Blur: Dp = 12.dp
}

private data class ProgressiveBlurElement(val edges: MochiFadeEdges, val amount: MochiFadeAmount, val blur: Dp) :
    ModifierNodeElement<ProgressiveBlurNode>() {
    override fun create(): ProgressiveBlurNode = ProgressiveBlurNode(edges, amount, blur)

    override fun update(node: ProgressiveBlurNode) {
        if (node.edges != edges || node.amount != amount || node.blur != blur) {
            node.edges = edges
            node.amount = amount
            node.blur = blur
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiProgressiveBlur"
    }
}

private class ProgressiveBlurNode(var edges: MochiFadeEdges, var amount: MochiFadeAmount, var blur: Dp) :
    Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private var contentLayer: GraphicsLayer? = null

    // 固定四边专属槽位（0 = Top, 1 = Bottom, 2 = Left, 3 = Right），滚动期间绝不互换槽位或突变合并
    private val slotBands = arrayOfNulls<MultiOctaveBlurBand>(4)
    private val slotMasks = Array(4) { OctaveEdgeRampMaskCache(axisVertical = it < 2, fadeFromStart = it % 2 == 0) }

    private fun bandAt(slot: Int): MultiOctaveBlurBand =
        slotBands[slot] ?: MultiOctaveBlurBand(boostSaturation = true).also { slotBands[slot] = it }

    private fun releaseLayers() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        for (i in 0 until 4) {
            slotBands[i]?.release(ctx)
            slotBands[i] = null
        }
        contentLayer?.let { ctx?.releaseGraphicsLayer(it) }
        contentLayer = null
    }

    override fun onDetach() {
        releaseLayers()
    }

    override fun ContentDrawScope.draw() {
        if (!supportsBlur || size.width < 1f || size.height < 1f) {
            if (contentLayer != null) releaseLayers()
            drawContent()
            return
        }
        val sigma = blur.toPx()
        if (sigma < MinSigma) {
            drawContent()
            return
        }
        (amount as? ScrollFadeAmount)?.density = density
        val rtl = currentValueOf(LocalLayoutDirection) == LayoutDirection.Rtl
        val startEdge = if (rtl) MochiFadeEdge.End else MochiFadeEdge.Start
        val endEdge = if (rtl) MochiFadeEdge.Start else MochiFadeEdge.End
        val leftDp = if (rtl) edges.end else edges.start
        val rightDp = if (rtl) edges.start else edges.end

        val topLen = edges.top.toPx()
        val botLen = edges.bottom.toPx()
        val leftLen = leftDp.toPx()
        val rightLen = rightDp.toPx()

        val topAmt = if (topLen > 0f) amount.amount(MochiFadeEdge.Top).coerceIn(0f, 1f) else 0f
        val botAmt = if (botLen > 0f) amount.amount(MochiFadeEdge.Bottom).coerceIn(0f, 1f) else 0f
        val leftAmt = if (leftLen > 0f) amount.amount(startEdge).coerceIn(0f, 1f) else 0f
        val rightAmt = if (rightLen > 0f) amount.amount(endEdge).coerceIn(0f, 1f) else 0f

        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()

        val visT = if (topLen > 0f && topAmt > 0.001f) min(h, ceil(topLen).toInt()) else 0
        val visB = if (botLen > 0f && botAmt > 0.001f) min(h - visT, ceil(botLen).toInt()) else 0
        val visL = if (leftLen > 0f && leftAmt > 0.001f) min(w, ceil(leftLen).toInt()) else 0
        val visR = if (rightLen > 0f && rightAmt > 0.001f) min(w - visL, ceil(rightLen).toInt()) else 0

        if (visT <= 0 && visB <= 0 && visL <= 0 && visR <= 0) {
            drawContent()
            return
        }

        drawProgressiveBands(w, h, sigma, visT, visB, visL, visR, topLen, botLen, leftLen, rightLen, topAmt, botAmt, leftAmt, rightAmt)
    }

    private fun ContentDrawScope.drawProgressiveBands(
        w: Int,
        h: Int,
        sigma: Float,
        visT: Int,
        visB: Int,
        visL: Int,
        visR: Int,
        topLen: Float,
        botLen: Float,
        leftLen: Float,
        rightLen: Float,
        topAmt: Float,
        botAmt: Float,
        leftAmt: Float,
        rightAmt: Float,
    ) {
        val ctx = requireGraphicsContext()
        val c = contentLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            contentLayer = it
        }
        recordClipped(c, IntSize(w, h)) { this@drawProgressiveBands.drawContent() }

        // Android 10 的离屏渲染器会使窗口里复用的清晰层失效。清晰区和三档模糊共用同一份像素。
        val pixels = if (needsGlBlur) snapshotBlurSource(c) else null
        fun DrawScope.drawSource() {
            if (pixels != null) drawImage(pixels) else drawLayer(c)
        }

        val clearL = visL
        val clearT = visT
        val clearR = w - visR
        val clearB = h - visB
        if (clearR > clearL && clearB > clearT) {
            clipRect(clearL.toFloat(), clearT.toFloat(), clearR.toFloat(), clearB.toFloat()) {
                drawSource()
            }
        }
        val pad = progressiveBlurReachPx(sigma)

        fun drawSlot(slot: Int, vl: Int, vt: Int, vr: Int, vb: Int, el: Int, et: Int, er: Int, eb: Int, rampPx: Float, amt: Float) {
            if (vr <= vl || vb <= vt || amt <= 0f) return
            val span = if (slot < 2) (vb - vt).toFloat() else (vr - vl).toFloat()
            val masks = slotMasks[slot].get(span, rampPx, amt)
            bandAt(slot).renderAndDraw(
                scope = this,
                ctx = ctx,
                visLeft = vl,
                visTop = vt,
                visRight = vr,
                visBottom = vb,
                extLeft = el,
                extTop = et,
                extRight = er,
                extBottom = eb,
                sigmaPx = sigma,
                masks = masks,
                includeSharp = true,
                bakeForReuse = true,
            ) {
                drawSource()
            }
        }

        if (visT > 0) drawSlot(0, 0, 0, w, visT, 0, 0, w, min(h, visT + pad), topLen, topAmt)
        if (visB > 0) drawSlot(1, 0, h - visB, w, h, 0, max(0, h - visB - pad), w, h, botLen, botAmt)
        if (visL > 0 && clearB > clearT) {
            drawSlot(2, 0, visT, visL, h - visB, 0, max(0, visT - pad), min(w, visL + pad), min(h, h - visB + pad), leftLen, leftAmt)
        }
        if (visR > 0 && clearB > clearT) {
            drawSlot(
                3,
                w - visR,
                visT,
                w,
                h - visB,
                max(0, w - visR - pad),
                max(0, visT - pad),
                w,
                min(h, h - visB + pad),
                rightLen,
                rightAmt,
            )
        }
    }
}

private fun uniformDownsample(sigma: Float): Int = when {
    sigma >= 16f -> 4
    sigma >= 6f -> 2
    else -> 1
}

/**
 * 分级高斯渐进模糊条带（清晰原图加上 [OctaveScales] 几级模糊）：
 * - 小半径的级数排得密：清晰原图只和很轻的一级混合，字边不会同时露出清晰和模糊两层影子；
 * - 各级高斯模糊在采样边界处镜像取样，内容滚过屏幕顶边或底边时整条颜色不会跳；
 * - 预乘空间按权重之和为 1（[BlendMode.Plus]）合成，没有半透明凹陷。
 */
internal class MultiOctaveBlurBand(private val boostSaturation: Boolean = false) {
    private var sharedHalfLayer: GraphicsLayer? = null
    private val blurLayers = arrayOfNulls<GraphicsLayer>(BlurLevels)
    private val maskLayers = arrayOfNulls<GraphicsLayer>(BlurLevels + 1)
    private var compLayer: GraphicsLayer? = null
    private var compRaster: PlatformBackdropRaster? = null
    private val cachedEffects = arrayOfNulls<androidx.compose.ui.graphics.RenderEffect>(BlurLevels)
    private val lastRx = FloatArray(BlurLevels) { Float.NaN }
    private val lastRy = FloatArray(BlurLevels) { Float.NaN }

    fun renderAndDraw(
        scope: DrawScope,
        ctx: GraphicsContext,
        visLeft: Int,
        visTop: Int,
        visRight: Int,
        visBottom: Int,
        extLeft: Int,
        extTop: Int,
        extRight: Int,
        extBottom: Int,
        sigmaPx: Float,
        masks: Array<Brush>,
        includeSharp: Boolean,
        bakeForReuse: Boolean = false,
        drawFullSource: DrawScope.() -> Unit,
    ): GraphicsLayer? {
        val vw = visRight - visLeft
        val vh = visBottom - visTop
        val ew = (extRight - extLeft).coerceAtLeast(1).toFloat()
        val eh = (extBottom - extTop).coerceAtLeast(1).toFloat()
        if (vw <= 0 || vh <= 0 || sigmaPx < MinSigma) return null

        val safeDensity = Density(scope.density, scope.fontScale)
        val dir = scope.layoutDirection
        val elF = extLeft.toFloat()
        val etF = extTop.toFloat()
        val visSize = Size(vw.toFloat(), vh.toFloat())
        val dx = (extLeft - visLeft).toFloat()
        val dy = (extTop - visTop).toFloat()

        // 1. 清晰阶 L0（仅在容器内自绘时参与合成；窗口级浮层纱幕直接透出底层清晰页面）
        var firstCompositeIndex = 1
        if (includeSharp) {
            firstCompositeIndex = 0
            val m0 = maskLayers[0] ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                maskLayers[0] = it
            }
            m0.blendMode = BlendMode.SrcOver
            m0.recordClipped(safeDensity, dir, IntSize(vw, vh)) {
                translate(-visLeft.toFloat(), -visTop.toFloat()) {
                    drawFullSource()
                }
                drawRect(brush = masks[0], size = visSize, blendMode = BlendMode.DstIn)
            }
        }

        // 2. 半径递增的各级模糊（同帧共享单一 0.5x 半分辨率降采样层）
        var halfRecordedThisFrame = false
        val midW = ceil(ew * 0.5f).toInt().coerceAtLeast(1)
        val midH = ceil(eh * 0.5f).toInt().coerceAtLeast(1)
        for (i in 0 until BlurLevels) {
            val octSigma = sigmaPx * OctaveScales[i]
            val mLayer = maskLayers[i + 1] ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                maskLayers[i + 1] = it
            }
            mLayer.blendMode = if (i + 1 == firstCompositeIndex) BlendMode.SrcOver else BlendMode.Plus

            if (octSigma < MinSigma) {
                mLayer.recordClipped(safeDensity, dir, IntSize(vw, vh)) {
                    translate(-visLeft.toFloat(), -visTop.toFloat()) {
                        drawFullSource()
                    }
                    drawRect(brush = masks[i + 1], size = visSize, blendMode = BlendMode.DstIn)
                }
                continue
            }

            val downsample = uniformDownsample(octSigma)
            val lw = ceil(ew / downsample).toInt().coerceAtLeast(1)
            val lh = ceil(eh / downsample).toInt().coerceAtLeast(1)
            val sx = lw.toFloat() / ew
            val sy = lh.toFloat() / eh
            val invSx = ew / lw.toFloat()
            val invSy = eh / lh.toFloat()

            val interpX = if (downsample == 1) 0f else invSx / 2.45f
            val interpY = if (downsample == 1) 0f else invSy / 2.45f
            val lowSigmaX = sqrt((octSigma * octSigma - interpX * interpX).coerceAtLeast(0f)) * sx
            val lowSigmaY = sqrt((octSigma * octSigma - interpY * interpY).coerceAtLeast(0f)) * sy
            val rx = (((lowSigmaX - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f
            val ry = (((lowSigmaY - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f

            val bLayer = blurLayers[i] ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                blurLayers[i] = it
            }
            if (cachedEffects[i] == null || rx != lastRx[i] || ry != lastRy[i]) {
                val saturation = if (boostSaturation) 1f + 0.18f * OctaveScales[i] else 1f
                cachedEffects[i] = saturatedBlur(rx, ry, saturation, mirror = true)
                lastRx[i] = rx
                lastRy[i] = ry
            }

            if (downsample >= 4) {
                val mid = sharedHalfLayer ?: ctx.createGraphicsLayer().also {
                    it.clip = true
                    it.compositingStrategy = CompositingStrategy.Offscreen
                    sharedHalfLayer = it
                }
                if (!halfRecordedThisFrame) {
                    halfRecordedThisFrame = true
                    mid.recordClipped(safeDensity, dir, IntSize(midW, midH)) {
                        scale(midW.toFloat() / ew, midH.toFloat() / eh, Offset.Zero) {
                            translate(-elF, -etF) { drawFullSource() }
                        }
                    }
                }
                bLayer.recordClipped(safeDensity, dir, IntSize(lw, lh)) {
                    scale(lw.toFloat() / midW.toFloat(), lh.toFloat() / midH.toFloat(), Offset.Zero) {
                        drawLayer(mid)
                    }
                }
            } else {
                bLayer.recordClipped(safeDensity, dir, IntSize(lw, lh)) {
                    if (downsample == 1) {
                        translate(-elF, -etF) { drawFullSource() }
                    } else {
                        scale(sx, sy, Offset.Zero) {
                            translate(-elF, -etF) { drawFullSource() }
                        }
                    }
                }
            }

            mLayer.recordClipped(safeDensity, dir, IntSize(vw, vh)) {
                translate(dx, dy) {
                    if (downsample == 1) {
                        drawFilteredLayer(bLayer, cachedEffects[i])
                    } else {
                        scale(invSx, invSy, Offset.Zero) { drawFilteredLayer(bLayer, cachedEffects[i]) }
                    }
                }
                drawRect(brush = masks[i + 1], size = visSize, blendMode = BlendMode.DstIn)
            }
        }

        // 3. 预乘空间单位分解合成
        val cLayer = compLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            it.compositingStrategy = CompositingStrategy.Offscreen
            compLayer = it
        }
        cLayer.recordClipped(safeDensity, dir, IntSize(vw, vh)) {
            for (k in firstCompositeIndex..BlurLevels) {
                maskLayers[k]?.let { drawLayer(it) }
            }
        }
        val activeCompRaster = if (bakeForReuse) {
            val r = compRaster ?: PlatformBackdropRaster().also { compRaster = it }
            if (r.record(scope, cLayer, vw, vh)) {
                cLayer.recordClipped(safeDensity, dir, IntSize(vw, vh)) {
                    r.draw(this, vw.toFloat(), vh.toFloat())
                }
                r
            } else {
                null
            }
        } else {
            compRaster?.release()
            compRaster = null
            null
        }
        scope.clipRect(visLeft.toFloat(), visTop.toFloat(), visRight.toFloat(), visBottom.toFloat()) {
            translate(visLeft.toFloat(), visTop.toFloat()) {
                if (activeCompRaster == null || !activeCompRaster.draw(this, vw.toFloat(), vh.toFloat())) {
                    drawLayer(cLayer)
                }
            }
        }
        return cLayer
    }

    fun release(ctx: GraphicsContext?) {
        sharedHalfLayer?.let { ctx?.releaseGraphicsLayer(it) }
        sharedHalfLayer = null
        compRaster?.release()
        compRaster = null
        for (i in 0 until BlurLevels) {
            blurLayers[i]?.let { ctx?.releaseGraphicsLayer(it) }
            blurLayers[i] = null
            cachedEffects[i] = null
            lastRx[i] = Float.NaN
            lastRy[i] = Float.NaN
        }
        for (i in 0..BlurLevels) {
            maskLayers[i]?.let { ctx?.releaseGraphicsLayer(it) }
            maskLayers[i] = null
        }
        compLayer?.let { ctx?.releaseGraphicsLayer(it) }
        compLayer = null
    }
}

/** 各级模糊的半径，相对于最大 sigma。相邻两级差得越小，混在一起越像一次真正的变半径模糊 */
private val OctaveScales = floatArrayOf(0.08f, 0.22f, 0.5f, 1f)
private const val BlurLevels = 4

/** 目标半径 [uRaw]（0..1，相对于最大 sigma）落在哪两级之间，就按方差插值混这两级；[out] 之和恒为 1 */
private fun evaluateOctaveWeights(uRaw: Float, out: FloatArray) {
    val u = uRaw.coerceIn(0f, 1f)
    out.fill(0f)
    var upper = 0
    while (upper < BlurLevels - 1 && u > OctaveScales[upper]) upper++
    val lo = if (upper == 0) 0f else OctaveScales[upper - 1]
    val hi = OctaveScales[upper]
    val t = ((u * u - lo * lo) / (hi * hi - lo * lo)).coerceIn(0f, 1f)
    out[upper] = 1f - t
    out[upper + 1] = t
}

/** 每级一把渐变刷：[radiusAt] 给出条带上 0..1 位置处的相对半径 */
private inline fun octaveBrushes(
    scratch: FloatArray,
    brush: (Array<Pair<Float, Color>>) -> Brush,
    radiusAt: (Float) -> Float,
): Array<Brush> {
    val stops = Array(BlurLevels + 1) { Array(ProgressiveStops) { 0f to Color.Transparent } }
    for (i in 0 until ProgressiveStops) {
        val frac = i / (ProgressiveStops - 1f)
        evaluateOctaveWeights(radiusAt(frac), scratch)
        for (level in 0..BlurLevels) stops[level][i] = frac to Color.Black.copy(alpha = scratch[level])
    }
    return Array(BlurLevels + 1) { brush(stops[it]) }
}

/** 淡入程度按 1/64 取整，避免每帧重建渐变刷 */
private fun quantizeStrength(strength: Float): Float = (strength.coerceIn(0f, 1f) * 64f).roundToInt() / 64f

/** 顶栏的渐变边缘权重遮罩缓存。 */
internal class OctaveGradientMaskCache {
    private var lastMid: Float = Float.NaN
    private var lastSoft: Float = Float.NaN
    private var lastBottom: Int = -1
    private var lastStrength: Float = Float.NaN
    private var cached: Array<Brush>? = null
    private val weightScratch = FloatArray(BlurLevels + 1)

    fun get(mid: Float, soft: Float, bandBottom: Int, strength: Float): Array<Brush> {
        val qMid = (mid * 2f).roundToInt() / 2f
        val qSoft = ((soft * 2f).roundToInt() / 2f).coerceAtLeast(0.5f)
        val qStrength = quantizeStrength(strength)
        val prev = cached
        if (prev != null && qMid == lastMid && qSoft == lastSoft && bandBottom == lastBottom && qStrength == lastStrength) return prev
        val h = bandBottom.coerceAtLeast(1).toFloat()
        val brushes = octaveBrushes(weightScratch, { Brush.verticalGradient(colorStops = it, startY = 0f, endY = h) }) { frac ->
            if (frac >= 1f) {
                0f
            } else {
                val z = (qMid - frac * h) / qSoft
                val m = (1.25f / (1f + exp(-1.702f * z)) - 0.25f).coerceIn(0f, 1f)
                m.pow(1.15f) * qStrength
            }
        }
        lastMid = qMid
        lastSoft = qSoft
        lastBottom = bandBottom
        lastStrength = qStrength
        cached = brushes
        return brushes
    }
}

private class OctaveEdgeRampMaskCache(private val axisVertical: Boolean, private val fadeFromStart: Boolean) {
    private var lastSpan: Float = Float.NaN
    private var lastRamp: Float = Float.NaN
    private var lastStrength: Float = Float.NaN
    private var cached: Array<Brush>? = null
    private val weightScratch = FloatArray(BlurLevels + 1)

    fun get(spanPx: Float, rampLenPx: Float, strength: Float): Array<Brush> {
        val qSpan = spanPx.roundToInt().toFloat().coerceAtLeast(1f)
        val qRamp = rampLenPx.roundToInt().toFloat().coerceAtLeast(1f)
        val qStrength = quantizeStrength(strength)
        val prev = cached
        if (prev != null && qSpan == lastSpan && qRamp == lastRamp && qStrength == lastStrength) return prev
        val brushes = octaveBrushes(
            weightScratch,
            {
                if (axisVertical) {
                    Brush.verticalGradient(colorStops = it, startY = 0f, endY = qSpan)
                } else {
                    Brush.horizontalGradient(colorStops = it, startX = 0f, endX = qSpan)
                }
            },
        ) { frac ->
            val pos = frac * qSpan
            val t = ((if (fadeFromStart) pos else qSpan - pos) / qRamp).coerceIn(0f, 1f)
            (1f - t * t * (3f - 2f * t)).coerceIn(0f, 1f).pow(1.15f) * qStrength
        }
        lastSpan = qSpan
        lastRamp = qRamp
        lastStrength = qStrength
        cached = brushes
        return brushes
    }
}

internal fun progressiveBlurReachPx(sigma: Float): Int = if (sigma < MinSigma) 0 else ceil(sigma * 2.5f).toInt() + 4

private const val GradientBlurSigmaScale: Float = 2.25f
private const val MinSigma: Float = 0.3f
private const val ProgressiveStops: Int = 32
