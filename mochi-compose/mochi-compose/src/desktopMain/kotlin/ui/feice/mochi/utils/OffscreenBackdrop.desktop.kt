// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.floor
import kotlin.math.max
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL

internal actual class PlatformBackdropRaster actual constructor() {
    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private val drawScope = CanvasDrawScope()
    private var snapshot: SkiaImage? = null

    actual fun record(scope: DrawScope, layer: GraphicsLayer, width: Int, height: Int): Boolean {
        if (!OffscreenSurfaces.enabled || width <= 0 || height <= 0) return false
        val allocW = (width + 31) and 31.inv()
        val allocH = (height + 31) and 31.inv()
        var target = surface
        if (target == null || surfaceWidth < width || surfaceHeight < height || surfaceWidth > allocW + 64 || surfaceHeight > allocH + 64) {
            target?.close()
            target = OffscreenSurfaces.make(allocW, allocH)
            surface = target
            surfaceWidth = allocW
            surfaceHeight = allocH
        }
        val skiaCanvas = target.canvas
        skiaCanvas.save()
        skiaCanvas.clipRect(Rect.makeWH(width.toFloat(), height.toFloat()))
        skiaCanvas.clear(0)
        drawScope.draw(
            density = scope,
            layoutDirection = scope.layoutDirection,
            canvas = skiaCanvas.asComposeCanvas(),
            size = Size(width.toFloat(), height.toFloat()),
        ) {
            drawLayer(layer)
        }
        skiaCanvas.restore()
        val next = if (surfaceWidth == width && surfaceHeight == height) {
            target.makeImageSnapshot()
        } else {
            target.makeImageSnapshot(IRect.makeXYWH(0, 0, width, height)) ?: return false
        }
        snapshot?.close()
        snapshot = next
        return true
    }

    actual fun draw(scope: DrawScope, width: Float, height: Float): Boolean {
        val img = snapshot ?: return false
        scope.drawContext.canvas.skiaCanvas.drawImage(img, 0f, 0f)
        return true
    }

    actual fun release() {
        snapshot?.close()
        snapshot = null
        surface?.close()
        surface = null
        surfaceWidth = 0
        surfaceHeight = 0
    }
}

private val sharedDownRuntimeEffect: RuntimeEffect by lazy(LazyThreadSafetyMode.PUBLICATION) {
    RuntimeEffect.makeForShader(LIQUID_DOWN_AGSL)
}

internal actual class PlatformPyramidBaker actual constructor() {
    private var atlasSurface: Surface? = null
    private var atlasSurfaceW = 0
    private var atlasSurfaceH = 0
    private var halfSurface: Surface? = null
    private var halfSurfaceW = 0
    private var halfSurfaceH = 0
    private val drawScope = CanvasDrawScope()
    private var downBuilder: RuntimeShaderBuilder? = null
    private var srcPaint: Paint? = null
    private var shaderPaint: Paint? = null
    private var atlasSnapshot: SkiaImage? = null

    actual fun bake(
        density: Density,
        layoutDirection: LayoutDirection,
        l0: GraphicsLayer,
        bw: Int,
        bh: Int,
        validW: Float,
        validH: Float,
        maxLod: Int,
        atlasW: Int,
        atlasH: Int,
    ): Boolean {
        if (!OffscreenSurfaces.enabled || bw <= 0 || bh <= 0 || atlasW <= 0 || atlasH <= 0) return false
        var atlas = atlasSurface
        if (atlas == null || atlasSurfaceW != atlasW || atlasSurfaceH != atlasH) {
            atlas?.close()
            atlas = OffscreenSurfaces.make(atlasW, atlasH)
            atlasSurface = atlas
            atlasSurfaceW = atlasW
            atlasSurfaceH = atlasH
        }
        val atlasCanvas = atlas.canvas
        atlasCanvas.clear(0)
        drawScope.draw(
            density = density,
            layoutDirection = layoutDirection,
            canvas = atlasCanvas.asComposeCanvas(),
            size = Size(bw.toFloat(), bh.toFloat()),
        ) {
            drawLayer(l0)
        }

        if (maxLod >= 1) {
            val reqHalfW = (bw shr 1).coerceAtLeast(1)
            val reqHalfH = (bh shr 1).coerceAtLeast(1)
            var half = halfSurface
            if (half == null || halfSurfaceW < reqHalfW || halfSurfaceH < reqHalfH) {
                half?.close()
                half = OffscreenSurfaces.make(reqHalfW, reqHalfH)
                halfSurface = half
                halfSurfaceW = reqHalfW
                halfSurfaceH = reqHalfH
            }
            val halfCanvas = half.canvas
            val builder = downBuilder ?: RuntimeShaderBuilder(sharedDownRuntimeEffect).also { downBuilder = it }
            val copyPaint = srcPaint ?: Paint().apply { blendMode = BlendMode.SRC }.also { srcPaint = it }
            val downPaint = shaderPaint ?: Paint().apply { blendMode = BlendMode.SRC }.also { shaderPaint = it }

            var prevImg = atlas.makeImageSnapshot(IRect.makeXYWH(0, 0, bw, bh))
            var x = 0
            val rowY = bh + 2
            for (i in 1..maxLod) {
                val curPrev = prevImg ?: break
                val lw = bw shr i
                val lh = bh shr i
                if (lw < 1 || lh < 1) break
                halfCanvas.drawImageRect(
                    curPrev,
                    Rect.makeWH(curPrev.width.toFloat(), curPrev.height.toFloat()),
                    Rect.makeWH(lw.toFloat(), lh.toFloat()),
                    SamplingMode.LINEAR,
                    copyPaint,
                    true,
                )
                curPrev.close()
                prevImg = null

                val halfSnap = half.makeImageSnapshot(IRect.makeXYWH(0, 0, lw, lh)) ?: break
                val childShader = halfSnap.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.DEFAULT, null)
                val vx = if (i == 1 && validW < bw) max(0.5f, floor(validW * 0.5f) - 0.5f) else max(0.5f, lw - 0.5f)
                val vy = if (i == 1 && validH < bh) max(0.5f, floor(validH * 0.5f) - 0.5f) else max(0.5f, lh - 0.5f)
                builder.child("content", childShader)
                builder.uniform("uValid", vx, vy)
                val downShader = builder.makeShader()
                downPaint.shader = downShader
                atlasCanvas.save()
                atlasCanvas.translate(x.toFloat(), rowY.toFloat())
                atlasCanvas.drawRect(Rect.makeWH(lw.toFloat(), lh.toFloat()), downPaint)
                atlasCanvas.restore()
                downPaint.shader = null
                downShader.close()
                childShader.close()
                halfSnap.close()

                prevImg = atlas.makeImageSnapshot(IRect.makeXYWH(x, rowY, lw, lh))
                x += lw + 2
            }
            prevImg?.close()
        }

        val next = atlas.makeImageSnapshot()
        atlasSnapshot?.close()
        atlasSnapshot = next
        return true
    }

    actual fun draw(scope: DrawScope): Boolean {
        val img = atlasSnapshot ?: return false
        scope.drawContext.canvas.skiaCanvas.drawImage(img, 0f, 0f)
        return true
    }

    actual fun drawCropped(scope: DrawScope, fullW: Int, fullH: Int, bw: Int, bh: Int, maxLod: Int, cropX0: Int, cropY0: Int): Boolean {
        val img = atlasSnapshot ?: return false
        val copyPaint = srcPaint ?: Paint().apply { blendMode = BlendMode.SRC }.also { srcPaint = it }
        val skiaCanvas = scope.drawContext.canvas.skiaCanvas
        skiaCanvas.drawImageRect(
            img,
            Rect.makeXYWH(cropX0.toFloat(), cropY0.toFloat(), bw.toFloat(), bh.toFloat()),
            Rect.makeXYWH(0f, 0f, bw.toFloat(), bh.toFloat()),
            SamplingMode.DEFAULT,
            copyPaint,
            true,
        )
        var srcX = 0
        var dstX = 0
        val srcRowY = fullH + 2
        val dstRowY = bh + 2
        for (i in 1..maxLod) {
            val fullLw = fullW shr i
            val lw = bw shr i
            val lh = bh shr i
            if (fullLw < 1 || lw < 1 || lh < 1) break
            skiaCanvas.drawImageRect(
                img,
                Rect.makeXYWH((srcX + (cropX0 shr i)).toFloat(), (srcRowY + (cropY0 shr i)).toFloat(), lw.toFloat(), lh.toFloat()),
                Rect.makeXYWH(dstX.toFloat(), dstRowY.toFloat(), lw.toFloat(), lh.toFloat()),
                SamplingMode.DEFAULT,
                copyPaint,
                true,
            )
            srcX += fullLw + 2
            dstX += lw + 2
        }
        return true
    }

    actual fun release() {
        atlasSnapshot?.close()
        atlasSnapshot = null
        shaderPaint?.shader = null
        shaderPaint?.close()
        shaderPaint = null
        srcPaint?.close()
        srcPaint = null
        downBuilder?.close()
        downBuilder = null
        halfSurface?.close()
        halfSurface = null
        halfSurfaceW = 0
        halfSurfaceH = 0
        atlasSurface?.close()
        atlasSurface = null
        atlasSurfaceW = 0
        atlasSurfaceH = 0
    }
}
