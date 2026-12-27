// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalWindowInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import ui.feice.mochi.utils.MochiRuntimeShader

internal actual class PlatformPaletteSampler actual constructor() {
    private var surface: Surface? = null
    private val drawScope = CanvasDrawScope()
    private val byteBuffer: ByteBuffer =
        ByteBuffer.allocate(PrivacyPalette.SampleMaxDim * PrivacyPalette.SampleMaxDim * 4).order(ByteOrder.LITTLE_ENDIAN)

    actual fun sampleInto(scope: DrawScope, layer: GraphicsLayer, sampleW: Int, sampleH: Int, outPixels: IntArray): Boolean {
        if (sampleW <= 0 || sampleH <= 0 || sampleW * sampleH > outPixels.size) return false
        val target = surface ?: Surface.makeRasterN32Premul(
            PrivacyPalette.SampleMaxDim,
            PrivacyPalette.SampleMaxDim,
        ).also { surface = it }

        val skiaCanvas = target.canvas
        skiaCanvas.save()
        skiaCanvas.clipRect(SkiaRect.makeWH(sampleW.toFloat(), sampleH.toFloat()))
        skiaCanvas.clear(0)
        drawScope.draw(
            density = scope,
            layoutDirection = scope.layoutDirection,
            canvas = skiaCanvas.asComposeCanvas(),
            size = Size(sampleW.toFloat(), sampleH.toFloat()),
        ) {
            drawLayer(layer)
        }
        skiaCanvas.restore()

        val info = ImageInfo(sampleW, sampleH, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL, ColorSpace.sRGB)
        val ok = SkiaBitmap().use { readBmp ->
            readBmp.allocPixels(info)
            if (target.readPixels(readBmp, 0, 0)) {
                val bytes = readBmp.readPixels(info, sampleW * 4, 0, 0) ?: return@use false
                byteBuffer.clear()
                byteBuffer.put(bytes, 0, sampleW * sampleH * 4)
                byteBuffer.flip()
                byteBuffer.asIntBuffer().get(outPixels, 0, sampleW * sampleH)
                true
            } else {
                false
            }
        }
        return ok
    }

    actual fun release() {
        surface?.close()
        surface = null
    }
}

internal actual class PlatformPaletteTexture actual constructor() {
    private var cachedImageBitmap: ImageBitmap? = null
    private var cachedGeneration: Int = -1

    actual fun bind(shader: MochiRuntimeShader, pixels: IntArray, width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        val bytes = ByteBuffer.allocate(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until width * height) {
            bytes.putInt(pixels[i])
        }
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL, ColorSpace.sRGB)
        SkiaBitmap().use { bmp ->
            if (!bmp.installPixels(info, bytes.array(), width * 4)) return false
            bmp.setImmutable()
            SkiaImage.makeFromBitmap(bmp).use { image ->
                image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR, null).use { skiaShader ->
                    shader.setInputShader("uPalette", skiaShader.asComposeShader())
                }
            }
        }
        return true
    }

    actual fun obtainImageBitmap(pixels: IntArray, width: Int, height: Int, generation: Int): ImageBitmap? {
        if (width <= 0 || height <= 0) return null
        if (cachedGeneration == generation && cachedImageBitmap != null) return cachedImageBitmap
        val bytes = ByteBuffer.allocate(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until width * height) {
            bytes.putInt(pixels[i])
        }
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL, ColorSpace.sRGB)
        return SkiaBitmap().use { bmp ->
            if (!bmp.installPixels(info, bytes.array(), width * 4)) return@use null
            bmp.setImmutable()
            SkiaImage.makeFromBitmap(bmp).use { image ->
                image.toComposeImageBitmap()
            }
        }?.also {
            cachedImageBitmap = it
            cachedGeneration = generation
        }
    }

    actual fun release() {
        cachedImageBitmap = null
        cachedGeneration = -1
    }
}

private val batchCirclePaint = object : ThreadLocal<SkiaPaint>() {
    override fun initialValue(): SkiaPaint = SkiaPaint().apply {
        isAntiAlias = true
        mode = PaintMode.FILL
    }
}

internal actual fun DrawScope.drawRawPointsBatch(coords: FloatArray, pairCount: Int, diameterPx: Float, argbColor: Int) {
    if (pairCount <= 0) return
    val paint = checkNotNull(batchCirclePaint.get())
    paint.color = argbColor
    val radius = (diameterPx * 0.5f).coerceAtLeast(0.5f)
    val skia = drawContext.canvas.skiaCanvas
    for (i in 0 until pairCount) {
        skia.drawCircle(coords[i * 2], coords[i * 2 + 1], radius, paint)
    }
}

private val seenFocusedWindowInfos = java.util.Collections.synchronizedSet(
    java.util.Collections.newSetFromMap(java.util.WeakHashMap<androidx.compose.ui.platform.WindowInfo, Boolean>()),
)

internal actual fun CompositionLocalConsumerModifierNode.isPrivacyHostActive(): Boolean {
    if (!node.isAttached) return false
    val info = currentValueOf(LocalWindowInfo)
    if (info.isWindowFocused) {
        seenFocusedWindowInfos.add(info)
        return true
    }
    // 真实窗口失焦后暂停连续粒子帧循环（后台 0 CPU/GPU 开销）；从未聚焦过的离屏测试场景允许步进渲染
    return !seenFocusedWindowInfos.contains(info)
}

internal actual class PlatformBackgroundPrivacyObserver actual constructor(private val onBackgroundChanged: (Boolean) -> Unit) {
    private var sawFocusedWindow = false

    actual fun update(node: CompositionLocalConsumerModifierNode, enabled: Boolean, recentsPolicy: MochiRecentsPolicy) {
        if (!enabled || !node.node.isAttached) {
            sawFocusedWindow = false
            onBackgroundChanged(false)
            return
        }
        val info = node.currentValueOf(LocalWindowInfo)
        if (info.isWindowFocused) {
            seenFocusedWindowInfos.add(info)
            sawFocusedWindow = true
            onBackgroundChanged(false)
        } else if (sawFocusedWindow || seenFocusedWindowInfos.contains(info)) {
            onBackgroundChanged(true)
        }
    }

    actual fun detach() {
        sawFocusedWindow = false
    }
}
