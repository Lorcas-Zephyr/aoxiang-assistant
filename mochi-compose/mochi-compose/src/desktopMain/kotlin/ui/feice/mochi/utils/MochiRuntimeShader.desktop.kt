// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.skiaImageFilter
import androidx.compose.ui.graphics.skiaShader
import kotlin.math.roundToInt
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import ui.feice.mochi.effect.content.blurSigma
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL

internal actual fun Modifier.systemGestureExclusion(): Modifier = this

internal actual fun DrawScope.canDrawRuntimeShader(): Boolean = true

internal actual class MochiRuntimeShader actual constructor(source: String) {
    private val builder = RuntimeEffect.makeForShader(source).use { RuntimeShaderBuilder(it) }
    private val atlas = if (source == LIQUID_COMBINED_AGSL) LiquidAtlasBounds() else null
    private var snapshot: Shader? = null

    actual val shader: Shader
        get() = snapshot ?: builder.makeShader().asComposeShader().also { snapshot = it }

    actual fun setFloatUniform(name: String, v0: Float) {
        builder.uniform(name, v0)
        atlas?.update1(name, v0)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float) {
        builder.uniform(name, v0, v1)
        atlas?.update2(name, v0, v1)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float) {
        builder.uniform(name, v0, v1, v2)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float, v3: Float) {
        builder.uniform(name, v0, v1, v2, v3)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, vararg values: Float) {
        builder.uniform(name, values)
        atlas?.update(name, values)
        snapshot = null
    }

    actual fun setIntUniform(name: String, value: Int) {
        builder.uniform(name, value)
        snapshot = null
    }

    actual fun setColorUniform(name: String, color: Int) {
        builder.uniform(
            name,
            ((color ushr 16) and 255) / 255f,
            ((color ushr 8) and 255) / 255f,
            (color and 255) / 255f,
            (color ushr 24) / 255f,
        )
        snapshot = null
    }

    actual fun glShader(scope: DrawScope, left: Float, top: Float, right: Float, bottom: Float): Shader? = shader

    actual fun setInputShader(name: String, input: Shader) {
        builder.child(name, input.skiaShader)
        snapshot = null
    }

    actual fun renderEffect(child: String): RenderEffect =
        ImageFilter.makeRuntimeShader(builder, child, atlas?.input()).asComposeRenderEffect()
}

// 面板从底边滑入时，Skia 会按可见输出裁掉输入图集的第二行，玻璃就采到了透明黑。
// 平铺滤镜会请求完整的源矩形。第一块覆盖图集和全部输出，着色器只读这一块；尺寸未变时直接复用同一原生滤镜避免每帧分配。
internal class LiquidAtlasBounds {
    private var width = 0
    private var height = 0
    private var maxLod = 0
    private var finishWidth = 0f
    private var finishHeight = 0f
    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedFilter: ImageFilter? = null

    fun update1(name: String, v0: Float) {
        when (name) {
            "uMaxLod" -> maxLod = v0.toInt()
            "uFinishW" -> finishWidth = v0
            "uFinishH" -> finishHeight = v0
        }
    }

    fun update2(name: String, v0: Float, v1: Float) {
        if (name == "uBackSize") {
            width = v0.toInt()
            height = v1.toInt()
        }
    }

    fun update(name: String, values: FloatArray) {
        when (name) {
            "uBackSize" -> update2(name, values[0], values[1])
            "uMaxLod", "uFinishW", "uFinishH" -> update1(name, values[0])
        }
    }

    fun input(): ImageFilter {
        // 与 LiquidNode.packPyramidAtOrigin 对齐，第二行各级之间留 2px。
        val rowWidth = width - (width shr maxLod) + 2 * (maxLod - 1)
        val w = maxOf(finishWidth, maxOf(width, rowWidth).toFloat())
        val h = maxOf(finishHeight, (height + 2 + (height shr 1)).toFloat())
        val existing = cachedFilter
        if (existing != null && w == cachedW && h == cachedH) {
            return existing
        }
        existing?.close()
        return ImageFilter.makeTile(0f, 0f, w, h, 0f, 0f, w + 1f, h + 1f, null).also {
            cachedW = w
            cachedH = h
            cachedFilter = it
        }
    }
}

private const val SaturatedBlurCacheLimit = 64

private val saturatedBlurCache = object : LinkedHashMap<Long, RenderEffect>(SaturatedBlurCacheLimit, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, RenderEffect>?): Boolean = size > SaturatedBlurCacheLimit
}

internal actual fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float, mirror: Boolean): RenderEffect {
    val qx = (radiusX.coerceAtLeast(0f) * 20f).roundToInt().coerceIn(0, 0xFFFFF)
    val qy = (radiusY.coerceAtLeast(0f) * 20f).roundToInt().coerceIn(0, 0xFFFFF)
    val qs = (saturation.coerceAtLeast(0f) * 100f).roundToInt().coerceIn(0, 0x7FFF)
    val key = (qx.toLong() shl 36) or (qy.toLong() shl 16) or (if (mirror) 0x8000L else 0L) or qs.toLong()
    synchronized(saturatedBlurCache) {
        saturatedBlurCache[key]?.let { return it }
    }
    val rx = qx / 20f
    val ry = qy / 20f
    val sat = qs / 100f
    val blur = ImageFilter.makeBlur(blurSigma(rx), blurSigma(ry), if (mirror) FilterTileMode.MIRROR else FilterTileMode.CLAMP)
    val effect = if (qs == 100) {
        blur.use { it.asComposeRenderEffect() }
    } else {
        val colors = androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(sat) }
        blur.use {
            ColorFilter.makeMatrix(ColorMatrix(colors.values)).use { filter ->
                ImageFilter.makeColorFilter(filter, it, null).asComposeRenderEffect()
            }
        }
    }
    synchronized(saturatedBlurCache) {
        saturatedBlurCache[key] = effect
    }
    return effect
}

internal actual fun chainRenderEffect(outer: RenderEffect, inner: RenderEffect): RenderEffect =
    ImageFilter.makeCompose(outer.skiaImageFilter, inner.skiaImageFilter).asComposeRenderEffect()

internal actual val legacyFrostedGlass: Boolean = false
internal actual val glFrostedBlur: Boolean = false
internal actual val usesGlsl: Boolean = false
internal actual val usesDirectGl: Boolean = false
internal actual val needsGlBlur: Boolean = false
internal actual val bakesOffscreenSnapshots: Boolean = true
internal actual fun glBlurEffect(radiusX: Float, radiusY: Float, tileMode: TileMode, saturation: Float): RenderEffect =
    error("Desktop uses Skia filters")

internal actual fun DrawScope.snapshotBlurSource(layer: GraphicsLayer, radius: Float, generation: Int): ImageBitmap? = null

internal actual fun DrawScope.drawFilteredLayer(layer: GraphicsLayer, effect: RenderEffect?) {
    layer.renderEffect = effect
    drawLayer(layer)
}

internal actual fun DrawScope.drawGlGlass(
    layer: GraphicsLayer,
    shader: MochiRuntimeShader,
    width: Int,
    height: Int,
    generation: Int,
    blurRadius: Float,
): Boolean = error("Desktop uses Skia filters")
