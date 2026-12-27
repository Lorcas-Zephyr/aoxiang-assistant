// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalMochiNavTitleSharedKey：标题脚手架读，应用在页面外提供

package ui.feice.mochi.navigation

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/**
 * 从卡片展开页面时，让卡片里的图片移动并变成新页面里的大图。在两个页面的对应元素上使用相同的 [key]。
 *
 * 需要与 [mochiNavSource] 搭配，普通打开页面时没有效果。两边最好是同一张图，且宽高比相近。
 *
 * @param key 标识，两个页面必须相同。
 * @param shape 元素看得见的形状。被卡片裁掉的圆角也要算上，例如贴在卡片左侧的图片只有左边两个圆角。
 * @param contentScale 移动过程中如何适应大小。图片用 [ContentScale.Crop]，文字和图标用 [ContentScale.Fit]。
 */
public fun Modifier.mochiNavSharedElement(
    key: String,
    shape: CornerBasedShape = NoCorners,
    contentScale: ContentScale = ContentScale.Crop,
): Modifier = this then SharedElementElement(key, shape, contentScale)

/**
 * 页面顶栏标题的共享元素 key：标题脚手架（MochiLazyCompactTitleScaffold 等）里的顶栏标题按它登记 [mochiNavSharedElement]，
 * 从来源卡片打开时卡片上的名字可以直接飞成顶栏标题。在页面外面用 CompositionLocalProvider 提供；null（默认）不登记
 */
public val LocalMochiNavTitleSharedKey: ProvidableCompositionLocal<String?> = staticCompositionLocalOf { null }

private val NoCorners: CornerBasedShape = MochiRoundedRectangle(0.dp)

private data class SharedElementElement(val key: String, val shape: CornerBasedShape, val contentScale: ContentScale) :
    ModifierNodeElement<SharedElementNode>() {
    override fun create(): SharedElementNode = SharedElementNode(key, shape).also { it.handle.contentScale = contentScale }

    override fun update(node: SharedElementNode) {
        node.handle.key = key
        node.handle.shape = shape
        node.handle.contentScale = contentScale
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiNavSharedElement"
        properties["key"] = key
        properties["shape"] = shape
    }
}

private class SharedElementNode(key: String, shape: CornerBasedShape) :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode,
    DrawModifierNode {
    val handle = SharedHandle(key, shape)
    private var nav: MochiNavigator? = null
    private var localCoords: LayoutCoordinates? = null

    @Suppress("SuspiciousCompositionLocalModifierRead")
    override fun onAttach() {
        nav = currentValueOf(LocalMochiNavigator)
        handle.entry = currentValueOf(LocalMochiNavEntry)
        handle.density = requireDensity()
        nav?.registerShared(handle)
    }

    override fun onDetach() {
        clearCoords()
        nav?.unregisterShared(handle)
        nav = null
        handle.layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        handle.layer = null
    }

    override fun onUnplaced() {
        clearCoords()
    }

    private fun clearCoords() {
        if (handle.coords === localCoords) {
            val wasPlaced = handle.placed
            handle.placed = false
            handle.coords = null
            if (wasPlaced) nav?.notifySharedPlacementChanged()
        }
        localCoords = null
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        val wasPlaced = handle.placed
        localCoords = coordinates
        handle.placed = true
        handle.coords = coordinates
        if (!wasPlaced) nav?.notifySharedPlacementChanged()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val wasPlaced = handle.placed
        localCoords = coordinates
        handle.placed = true
        handle.coords = coordinates
        if (!wasPlaced) nav?.notifySharedPlacementChanged()
    }

    override fun ContentDrawScope.draw() {
        val n = nav
        val active = n?.isSharedActive(handle) == true
        handle.size = size
        handle.layoutDirection = layoutDirection
        if (size.width < 1f || size.height < 1f) {
            if (!active) drawContent()
            return
        }
        val existing = handle.layer
        // 静止态采用 Auto 策略常驻保留轻量 RenderNode 显示列表（零离屏纹理分配），转场激活期切至 Offscreen：
        // 确保 HardwareRenderer 按 dirtyLayers 注册顺序先更新宿主根层 geo.drawShared 时，源端与目标端图层已就绪，彻底消除首帧闪烁
        val layer = existing ?: requireGraphicsContext().createGraphicsLayer().also { handle.layer = it }
        layer.compositingStrategy = if (active) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        layer.record { this@draw.drawContent() }
        if (existing == null) {
            n?.notifyOverlayLayerReady()
        }
        if (!active) {
            drawLayer(layer)
        }
    }
}

/** 共享元素的登记信息 */
internal class SharedHandle(var key: String, var shape: CornerBasedShape) {
    var contentScale: ContentScale = ContentScale.Crop
    var entry: MochiNavEntry? = null
    var coords: LayoutCoordinates? = null
    var placed: Boolean = false
    var layer: GraphicsLayer? = null
    var size: Size = Size.Zero
    var density: Density = Density(1f)
    var layoutDirection: LayoutDirection = LayoutDirection.Ltr

    /** 四个角的半径（px，元素自己的大小下）：左上、右上、右下、左下 */
    fun radiiInto(out: FloatArray) {
        val s = size
        val d = density
        val rtl = layoutDirection == LayoutDirection.Rtl
        val ts = shape.topStart.toPx(s, d)
        val te = shape.topEnd.toPx(s, d)
        val be = shape.bottomEnd.toPx(s, d)
        val bs = shape.bottomStart.toPx(s, d)
        if (rtl) {
            out[0] = te
            out[1] = ts
            out[2] = bs
            out[3] = be
        } else {
            out[0] = ts
            out[1] = te
            out[2] = be
            out[3] = bs
        }
    }
}

/** 实例级可复用缓冲区，避免同屏多共享元素或并发宿主互踩静态可变缓存 */
internal class SharedFlightScratch {
    val radiiA = FloatArray(4)
    val radiiB = FloatArray(4)
    val maskLayerPaint = Paint()
    val alphaPaint = Paint()
}

/**
 * 在容器局部坐标空间内绘制飞行中的共享元素：
 * - 单次 `saveLayer` 内配合 `drawG2CornerMasks` 擦除真 G2 圆角；
 * - `ContentScale.Crop` 下底层 `from.layer` 在 `mix < 0.996f` 期间以 `alpha = 1f` 不透明垫底，消除双半透明发灰渗漏。
 */
internal fun DrawScope.drawSharedFlight(
    from: SharedHandle,
    to: SharedHandle,
    r: Rect,
    fromScale: Float,
    toScale: Float,
    t: Float,
    scratch: SharedFlightScratch = SharedFlightScratch(),
) {
    val a = from.layer
    val b = to.layer
    if (a == null && b == null) return
    if (r.width <= 0.5f || r.height <= 0.5f) return
    val aReady = a != null && from.size.width > 0f && from.size.height > 0f
    val bReady = b != null && to.size.width > 0f && to.size.height > 0f
    if (!aReady && !bReady) return

    val tc = t.coerceIn(0f, 1f)
    val c0: Float
    val c1: Float
    val c2: Float
    val c3: Float
    if (aReady && bReady) {
        val ra = scratch.radiiA.also { from.radiiInto(it) }
        val rb = scratch.radiiB.also { to.radiiInto(it) }
        c0 = lerp(ra[0] * fromScale, rb[0] * toScale, tc)
        c1 = lerp(ra[1] * fromScale, rb[1] * toScale, tc)
        c2 = lerp(ra[2] * fromScale, rb[2] * toScale, tc)
        c3 = lerp(ra[3] * fromScale, rb[3] * toScale, tc)
    } else if (aReady) {
        val ra = scratch.radiiA.also { from.radiiInto(it) }
        c0 = ra[0] * fromScale
        c1 = ra[1] * fromScale
        c2 = ra[2] * fromScale
        c3 = ra[3] * fromScale
    } else {
        val rb = scratch.radiiB.also { to.radiiInto(it) }
        c0 = rb[0] * toScale
        c1 = rb[1] * toScale
        c2 = rb[2] * toScale
        c3 = rb[3] * toScale
    }
    val mix = smoothstep(0.3f, 0.7f, tc)
    val localBounds = Rect(Offset.Zero, r.size)
    val opaqueBase = from.contentScale == ContentScale.Crop && to.contentScale == ContentScale.Crop

    fun DrawScope.drawActiveContent() {
        if (aReady && bReady) {
            drawFlightLayers(a, from, b, to, r.size, mix, opaqueBase, scratch.alphaPaint)
        } else if (aReady) {
            drawScaled(a, from.size, r.size, from.contentScale, 1f, scratch.alphaPaint)
        } else if (b != null) {
            drawScaled(b, to.size, r.size, to.contentScale, 1f, scratch.alphaPaint)
        }
    }

    translate(r.left, r.top) {
        clipRect(0f, 0f, r.width, r.height) {
            if (c0 <= 0.5f && c1 <= 0.5f && c2 <= 0.5f && c3 <= 0.5f) {
                drawActiveContent()
            } else {
                drawIntoCanvas { canvas ->
                    scratch.maskLayerPaint.alpha = 1f
                    scratch.maskLayerPaint.blendMode = BlendMode.SrcOver
                    canvas.saveLayer(localBounds, scratch.maskLayerPaint)
                    try {
                        drawActiveContent()
                        drawG2CornerMasks(localBounds, c0, c1, c2, c3)
                    } finally {
                        canvas.restore()
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawFlightLayers(
    a: GraphicsLayer,
    from: SharedHandle,
    b: GraphicsLayer,
    to: SharedHandle,
    box: Size,
    mix: Float,
    opaqueBase: Boolean,
    paint: Paint,
) {
    if (opaqueBase) {
        if (mix < 0.996f) {
            drawScaled(a, from.size, box, from.contentScale, 1f, paint)
        }
        if (mix > 0.004f) {
            drawScaled(b, to.size, box, to.contentScale, mix, paint)
        }
    } else {
        drawScaled(a, from.size, box, from.contentScale, 1f - mix, paint)
        drawScaled(b, to.size, box, to.contentScale, mix, paint)
    }
}

private fun DrawScope.drawScaled(layer: GraphicsLayer, content: Size, box: Size, contentScale: ContentScale, alpha: Float, paint: Paint) {
    if (alpha <= 0.004f || content.width <= 0f || content.height <= 0f) return
    val f = contentScale.computeScaleFactor(content, box)
    val dx = (box.width - content.width * f.scaleX) / 2f
    val dy = (box.height - content.height * f.scaleY) / 2f
    if (alpha < 0.996f) {
        drawIntoCanvas { canvas ->
            paint.alpha = alpha
            paint.blendMode = BlendMode.SrcOver
            canvas.saveLayer(Rect(Offset.Zero, box), paint)
            try {
                translate(dx, dy) { scale(f.scaleX, f.scaleY, pivot = Offset.Zero) { drawLayer(layer) } }
            } finally {
                canvas.restore()
            }
        }
    } else {
        translate(dx, dy) { scale(f.scaleX, f.scaleY, pivot = Offset.Zero) { drawLayer(layer) } }
    }
}
