// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.kyant.backdrop.Backdrop
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import ui.feice.mochi.effect.glass.engine.observeFrostedMotion
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.needsGlBlur
import ui.feice.mochi.utils.recordClipped
import ui.feice.mochi.utils.saturatedBlur
import ui.feice.mochi.utils.supportsBlur

/** 背景来源当前是否具备有效录制图层。 */
internal fun Backdrop.hasLiveSource(coordinates: LayoutCoordinates? = null): Boolean {
    val shared = resolveSharedBackdrop(coordinates) ?: return true
    return shared.graphicsLayer != null && shared.sourceWidth > 0f && shared.sourceHeight > 0f
}

/**
 * 降采样背景模糊修饰符：
 * - 按目标高斯 [sigma] 选择 1x / 2x / 4x（两级 0.5x 硬件双线性抗混叠）离屏录制；
 * - 使用 `TileMode.Clamp` 并在录制前铺满不透明背景底色，消除边缘采样透明黑造成的暗边；
 * - 背景代次、几何位置与半径不变时直接复用已烘焙图层，alpha 过渡期间零重算。
 */
internal fun Modifier.mochiBackdropBlur(
    backdrop: Backdrop?,
    sigma: Dp,
    saturation: Float = 1f,
    padEdges: Boolean = false,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier = if (backdrop == null) {
    this
} else {
    this then BackdropBlurElement(backdrop, sigma, saturation, padEdges, layerBlock)
}

private data class BackdropBlurElement(
    val backdrop: Backdrop,
    val sigma: Dp,
    val saturation: Float,
    val padEdges: Boolean,
    val layerBlock: (GraphicsLayerScope.() -> Unit)?,
) : ModifierNodeElement<BackdropBlurNode>() {
    override fun create(): BackdropBlurNode = BackdropBlurNode(backdrop, sigma, saturation, padEdges, layerBlock)

    override fun update(node: BackdropBlurNode) {
        val backdropChanged = node.backdrop !== backdrop
        val paramsChanged = node.sigma != sigma ||
            node.saturation != saturation ||
            node.padEdges != padEdges ||
            node.layerBlock !== layerBlock
        if (backdropChanged) {
            node.rebindBackdrop(backdrop)
        }
        node.sigma = sigma
        node.saturation = saturation
        node.padEdges = padEdges
        node.layerBlock = layerBlock
        if (backdropChanged || paramsChanged) {
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiBackdropBlur"
        properties["sigma"] = sigma
        properties["saturation"] = saturation
    }
}

private class BackdropBlurNode(
    var backdrop: Backdrop,
    var sigma: Dp,
    var saturation: Float,
    var padEdges: Boolean,
    var layerBlock: (GraphicsLayerScope.() -> Unit)?,
) : Modifier.Node(),
    DrawModifierNode,
    LayoutAwareModifierNode,
    GlobalPositionAwareModifierNode {
    private var coordinates: LayoutCoordinates? = null
    private var subscribedShared: MochiLayerBackdrop? = null
    private val redrawCallback: () -> Unit = {
        if (isAttached) invalidateDraw()
    }
    private var probeScope: BlurLayerProbeScope? = null

    private var midLayer: GraphicsLayer? = null
    private var blurLayer: GraphicsLayer? = null
    private var glOutput: GraphicsLayer? = null
    private var effect: RenderEffect? = null
    private var lastRx: Float = Float.NaN
    private var lastRy: Float = Float.NaN
    private var lastSat: Float = Float.NaN

    private var bakedGen: Int = Int.MIN_VALUE
    private var bakedBgArgb: Int = 0
    private var bakedLw: Int = -1
    private var bakedLh: Int = -1
    private var bakedPad: Int = -1
    private var bakedOffset = Offset.Unspecified
    private var stopObservingMotion: (() -> Unit)? = null
    private var bakedScaleKey: Int = Int.MIN_VALUE
    private var bakedRx: Float = Float.NaN
    private var bakedRy: Float = Float.NaN
    private var bakedSat: Float = Float.NaN

    override fun onAttach() {
        stopObservingMotion = observeFrostedMotion { subscribedShared }
        syncSubscription()
    }

    fun rebindBackdrop(next: Backdrop) {
        backdrop = next
        bakedGen = Int.MIN_VALUE
        syncSubscription()
    }

    private fun syncSubscription() {
        val want = if (isAttached) backdrop.resolveSharedBackdrop(coordinates) else null
        if (subscribedShared === want) return
        subscribedShared?.unregisterRedrawListener(redrawCallback)
        subscribedShared = want
        want?.registerRedrawListener(redrawCallback)
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        syncSubscription()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        syncSubscription()
        // 移动已缓存的内容层不会自动重录它。背景取样位置改变时需要重算。
        if (blurLayer != null && coordinates.isAttached && sampleOffset(coordinates) != bakedOffset) {
            invalidateDraw()
        }
    }

    private fun sampleOffset(dst: LayoutCoordinates): Offset = subscribedShared?.sampleOffset(dst) ?: dst.positionInWindow()

    private fun releaseLayers() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        midLayer?.let { ctx?.releaseGraphicsLayer(it) }
        midLayer = null
        blurLayer?.let { ctx?.releaseGraphicsLayer(it) }
        blurLayer = null
        glOutput?.let { ctx?.releaseGraphicsLayer(it) }
        glOutput = null
        effect = null
        lastRx = Float.NaN
        lastRy = Float.NaN
        lastSat = Float.NaN
        bakedGen = Int.MIN_VALUE
    }

    override fun onDetach() {
        stopObservingMotion?.invoke()
        stopObservingMotion = null
        subscribedShared?.unregisterRedrawListener(redrawCallback)
        subscribedShared = null
        coordinates = null
        releaseLayers()
    }

    override fun ContentDrawScope.draw() {
        val dst = coordinates?.takeIf { it.isAttached } ?: return
        syncSubscription()
        if (size.width < 1f || size.height < 1f) {
            drawContent()
            return
        }
        if (!backdrop.hasLiveSource(dst)) {
            if (glOutput != null) releaseLayers()
            val bg = backdrop.resolveBackdropBgColor(dst)
            if (bg != Color.Unspecified && bg.alpha > 0f) {
                drawRect(bg)
            }
            drawContent()
            return
        }
        val sigmaPx = sigma.toPx() * MochiGraphics.blurScale
        val canBlur = supportsBlur &&
            MochiGraphics.blur &&
            sigmaPx >= 0.3f
        if (!canBlur) {
            if (glOutput != null) releaseLayers()
            val bg = backdrop.resolveBackdropBgColor(dst)
            if (bg != Color.Unspecified && bg.alpha > 0f) {
                drawRect(bg)
            }
            val d = Density(density, fontScale)
            with(backdrop) { drawBackdrop(d, dst, layerBlock) }
            drawContent()
            return
        }
        drawBackdropBlur(dst, sigmaPx)
        drawContent()
    }

    private fun ContentDrawScope.drawBackdropBlur(dst: LayoutCoordinates, sigmaPx: Float) {
        val w = ceil(size.width).toInt().coerceAtLeast(1)
        val h = ceil(size.height).toInt().coerceAtLeast(1)
        val padPx = if (padEdges) min(48, ceil(sigmaPx * 2f).toInt()) else 0
        val extW = (w + padPx * 2).toFloat()
        val extH = (h + padPx * 2).toFloat()
        val downsample = when {
            sigmaPx >= 16f -> 4
            sigmaPx >= 6f -> 2
            else -> 1
        }
        val lw = ceil(extW / downsample).toInt().coerceAtLeast(1)
        val lh = ceil(extH / downsample).toInt().coerceAtLeast(1)
        val sx = lw.toFloat() / extW
        val sy = lh.toFloat() / extH
        val invSx = extW / lw.toFloat()
        val invSy = extH / lh.toFloat()

        val interpX = if (downsample == 1) 0f else invSx / 2.45f
        val interpY = if (downsample == 1) 0f else invSy / 2.45f
        val lowSigmaX = sqrt((sigmaPx * sigmaPx - interpX * interpX).coerceAtLeast(0f)) * sx
        val lowSigmaY = sqrt((sigmaPx * sigmaPx - interpY * interpY).coerceAtLeast(0f)) * sy
        val rx = (((lowSigmaX - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f
        val ry = (((lowSigmaY - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f
        val qSat = (saturation * 20f).roundToInt() / 20f

        val ctx = requireGraphicsContext()
        val out = blurLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            it.compositingStrategy = CompositingStrategy.Offscreen
            blurLayer = it
        }
        if (effect == null || rx != lastRx || ry != lastRy || qSat != lastSat) {
            effect = saturatedBlur(rx, ry, qSat)
            if (!needsGlBlur) out.renderEffect = effect
            lastRx = rx
            lastRy = ry
            lastSat = qSat
        }

        val lb = layerBlock
        val scaleKey = if (lb == null) {
            0
        } else {
            val ps = probeScope?.also { it.reset(density, fontScale, size) }
                ?: BlurLayerProbeScope(density, fontScale, size).also { probeScope = it }
            ps.lb()
            ((ps.scaleX * 200f).roundToInt() shl 16) xor ((ps.scaleY * 200f).roundToInt() and 0xFFFF)
        }

        val gen = backdrop.resolveSourceGeneration(dst)
        val bg = backdrop.resolveBackdropBgColor(dst)
        val bgArgb = if (bg != Color.Unspecified) bg.toArgb() else 0
        val offset = sampleOffset(dst)

        val cacheHit = gen >= 0 &&
            gen == bakedGen &&
            bgArgb == bakedBgArgb &&
            lw == bakedLw &&
            lh == bakedLh &&
            padPx == bakedPad &&
            offset == bakedOffset &&
            scaleKey == bakedScaleKey &&
            rx == bakedRx &&
            ry == bakedRy &&
            qSat == bakedSat

        if (!cacheHit) {
            val d = Density(density, fontScale)
            val dir = layoutDirection
            val padF = padPx.toFloat()
            if (downsample >= 4) {
                val midW = ceil(extW * 0.5f).toInt().coerceAtLeast(1)
                val midH = ceil(extH * 0.5f).toInt().coerceAtLeast(1)
                val midSx = midW.toFloat() / extW
                val midSy = midH.toFloat() / extH
                val mid = midLayer ?: ctx.createGraphicsLayer().also {
                    it.clip = true
                    it.compositingStrategy = CompositingStrategy.Offscreen
                    midLayer = it
                }
                mid.recordClipped(d, dir, IntSize(midW, midH)) {
                    if (bg != Color.Unspecified && bg.alpha > 0f) {
                        drawRect(bg)
                    }
                    scale(midSx, midSy, Offset.Zero) {
                        translate(padF, padF) {
                            with(backdrop) { drawBackdrop(d, dst, lb) }
                        }
                    }
                }
                out.recordClipped(d, dir, IntSize(lw, lh)) {
                    scale(lw.toFloat() / midW.toFloat(), lh.toFloat() / midH.toFloat(), Offset.Zero) {
                        drawLayer(mid)
                    }
                }
            } else {
                midLayer?.let {
                    ctx.releaseGraphicsLayer(it)
                    midLayer = null
                }
                out.recordClipped(d, dir, IntSize(lw, lh)) {
                    if (bg != Color.Unspecified && bg.alpha > 0f) {
                        drawRect(bg)
                    }
                    if (downsample == 1) {
                        translate(padF, padF) {
                            with(backdrop) { drawBackdrop(d, dst, lb) }
                        }
                    } else {
                        scale(sx, sy, Offset.Zero) {
                            translate(padF, padF) {
                                with(backdrop) { drawBackdrop(d, dst, lb) }
                            }
                        }
                    }
                }
            }
            if (needsGlBlur) {
                val output = glOutput ?: ctx.createGraphicsLayer().also { glOutput = it }
                output.recordClipped(d, dir, IntSize(lw, lh)) {
                    drawFilteredLayer(out, effect)
                }
            }
            bakedGen = gen
            bakedBgArgb = bgArgb
            bakedLw = lw
            bakedLh = lh
            bakedPad = padPx
            bakedOffset = offset
            bakedScaleKey = scaleKey
            bakedRx = rx
            bakedRy = ry
            bakedSat = qSat
        }

        val filtered = glOutput ?: out
        clipRect(0f, 0f, size.width, size.height) {
            translate(-padPx.toFloat(), -padPx.toFloat()) {
                if (downsample == 1) {
                    drawLayer(filtered)
                } else {
                    scale(invSx, invSy, Offset.Zero) {
                        drawLayer(filtered)
                    }
                }
            }
        }
    }
}

private class BlurLayerProbeScope(override var density: Float, override var fontScale: Float, override var size: Size) :
    GraphicsLayerScope {
    override var scaleX: Float = 1f
    override var scaleY: Float = 1f
    override var alpha: Float = 1f
    override var translationX: Float = 0f
    override var translationY: Float = 0f
    override var shadowElevation: Float = 0f
    override var rotationX: Float = 0f
    override var rotationY: Float = 0f
    override var rotationZ: Float = 0f
    override var cameraDistance: Float = 8f
    override var transformOrigin: TransformOrigin = TransformOrigin.Center
    override var shape: Shape = RectangleShape
    override var clip: Boolean = false
    override var renderEffect: RenderEffect? = null
    override var ambientShadowColor: Color = Color.Black
    override var spotShadowColor: Color = Color.Black
    override var compositingStrategy: androidx.compose.ui.graphics.CompositingStrategy =
        androidx.compose.ui.graphics.CompositingStrategy.Auto

    fun reset(d: Float, fs: Float, s: Size) {
        density = d
        fontScale = fs
        size = s
        scaleX = 1f
        scaleY = 1f
        rotationZ = 0f
        translationX = 0f
        translationY = 0f
    }
}
