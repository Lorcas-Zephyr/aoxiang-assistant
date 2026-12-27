// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.RenderEffect as AndroidEffect
import android.graphics.RuntimeShader
import android.graphics.Shader as NativeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.systemGestureExclusion as excludeSystemGesture
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.ceil
import kotlin.math.floor
import ui.feice.mochi.utils.gl.GlRenderer

internal actual fun Modifier.systemGestureExclusion(): Modifier = excludeSystemGesture()

// 同一个 View 也可能被绘制到 Bitmap 的软件画布上。此时由调用方沿用无着色器的绘制路径。
internal actual fun DrawScope.canDrawRuntimeShader(): Boolean =
    Build.VERSION.SDK_INT >= 33 && drawContext.canvas.nativeCanvas.isHardwareAccelerated

internal actual class MochiRuntimeShader actual constructor(private val source: String) {
    private val floats = mutableMapOf<String, FloatArray>()
    private val ints = mutableMapOf<String, Int>()
    private val colors = mutableMapOf<String, Int>()
    private val inputs = mutableMapOf<String, Shader>()
    private var native: Shader? = null
    internal var shot: Bitmap? = null

    @get:RequiresApi(33)
    actual val shader: Shader
        get() = native ?: RuntimeShader(source).also { program ->
            floats.forEach { (name, values) -> program.setFloatUniform(name, values) }
            ints.forEach { (name, value) -> program.setIntUniform(name, value) }
            colors.forEach { (name, value) -> program.setColorUniform(name, value) }
            inputs.forEach { (name, value) -> program.setInputShader(name, value) }
            native = program
        }

    actual fun setFloatUniform(name: String, v0: Float) {
        val arr = floats[name]?.takeIf { it.size == 1 } ?: FloatArray(1).also { floats[name] = it }
        arr[0] = v0
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setFloatUniform(name, v0)
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float) {
        val arr = floats[name]?.takeIf { it.size == 2 } ?: FloatArray(2).also { floats[name] = it }
        arr[0] = v0
        arr[1] = v1
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setFloatUniform(name, v0, v1)
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float) {
        val arr = floats[name]?.takeIf { it.size == 3 } ?: FloatArray(3).also { floats[name] = it }
        arr[0] = v0
        arr[1] = v1
        arr[2] = v2
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setFloatUniform(name, v0, v1, v2)
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float, v3: Float) {
        val arr = floats[name]?.takeIf { it.size == 4 } ?: FloatArray(4).also { floats[name] = it }
        arr[0] = v0
        arr[1] = v1
        arr[2] = v2
        arr[3] = v3
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setFloatUniform(name, v0, v1, v2, v3)
    }

    actual fun setFloatUniform(name: String, vararg values: Float) {
        floats[name] = values
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setFloatUniform(name, values)
    }

    actual fun setIntUniform(name: String, value: Int) {
        ints[name] = value
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setIntUniform(name, value)
    }

    actual fun setColorUniform(name: String, color: Int) {
        colors[name] = color
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setColorUniform(name, color)
    }

    actual fun setInputShader(name: String, input: Shader) {
        inputs[name] = input
        if (Build.VERSION.SDK_INT >= 33) (native as? RuntimeShader)?.setInputShader(name, input)
    }

    private fun glFloats(): Map<String, FloatArray> {
        if (colors.isEmpty()) return floats
        return floats + colors.mapValues { (_, c) ->
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f, Color.alpha(c) / 255f)
        }
    }

    actual fun glShader(scope: DrawScope, left: Float, top: Float, right: Float, bottom: Float): Shader? {
        val x = floor(left)
        val y = floor(top)
        val bitmap = GlRenderer.render(
            source, glFloats(), ints, (ceil(right) - x).toInt(), (ceil(bottom) - y).toInt(), x, y,
            input = shot, hardwareOutput = scope.drawContext.canvas.nativeCanvas.isHardwareAccelerated, allowPixelPack = true,
        ) ?: return null
        return BitmapShader(bitmap, NativeShader.TileMode.CLAMP, NativeShader.TileMode.CLAMP).apply {
            if (x != 0f || y != 0f) setLocalMatrix(Matrix().apply { setTranslate(x, y) })
        }
    }

    internal fun glass(layer: GraphicsLayer, width: Int, height: Int, generation: Int, blurRadius: Float, hardware: Boolean): Bitmap? =
        GlRenderer.render(
            source, glFloats(), ints, width, height, 0f, 0f,
            layer = layer, generation = generation, preBlurRadius = blurRadius, hardwareOutput = hardware, allowPixelPack = true,
        )

    actual fun renderEffect(child: String): RenderEffect {
        if (Build.VERSION.SDK_INT >= 33 && !usesGlsl) {
            return AndroidEffect.createRuntimeShaderEffect(shader as RuntimeShader, child).asComposeRenderEffect()
        }
        val parameters = glFloats().toMap()
        val integers = ints.toMap()
        return glFilter { layer, hardware ->
            GlRenderer.render(
                source, parameters, integers, layer.size.width, layer.size.height, 0f, 0f,
                layer = layer, hardwareOutput = hardware, allowPixelPack = true,
            )
        }
    }
}

internal actual fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float, mirror: Boolean): RenderEffect {
    if (Build.VERSION.SDK_INT < 31) return glBlurEffect(radiusX, radiusY, if (mirror) TileMode.Mirror else TileMode.Clamp, saturation)

    val tile = if (mirror) android.graphics.Shader.TileMode.MIRROR else android.graphics.Shader.TileMode.CLAMP
    val blur = AndroidEffect.createBlurEffect(radiusX, radiusY, tile)
    if (saturation == 1f) return blur.asComposeRenderEffect()
    val matrix = ColorMatrix().apply { setSaturation(saturation) }
    val filter = AndroidEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
    return AndroidEffect.createChainEffect(filter, blur).asComposeRenderEffect()
}

internal actual fun chainRenderEffect(outer: RenderEffect, inner: RenderEffect): RenderEffect =
    if (Build.VERSION.SDK_INT >= 31 && !needsGlBlur && !usesGlsl) {
        AndroidEffect.createChainEffect(outer.asAndroidRenderEffect(), inner.asAndroidRenderEffect()).asComposeRenderEffect()
    } else {
        outer
    }

internal actual val bakesOffscreenSnapshots: Boolean = false

internal actual class PlatformBackdropRaster actual constructor() {
    actual fun record(scope: DrawScope, layer: GraphicsLayer, width: Int, height: Int): Boolean = false

    actual fun draw(scope: DrawScope, width: Float, height: Float): Boolean = false

    actual fun release() = Unit
}

internal actual class PlatformPyramidBaker actual constructor() {
    actual fun bake(
        density: androidx.compose.ui.unit.Density,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        l0: GraphicsLayer,
        bw: Int,
        bh: Int,
        validW: Float,
        validH: Float,
        maxLod: Int,
        atlasW: Int,
        atlasH: Int,
    ): Boolean = false

    actual fun draw(scope: DrawScope): Boolean = false

    actual fun drawCropped(scope: DrawScope, fullW: Int, fullH: Int, bw: Int, bh: Int, maxLod: Int, cropX0: Int, cropY0: Int): Boolean =
        false

    actual fun release() = Unit
}
