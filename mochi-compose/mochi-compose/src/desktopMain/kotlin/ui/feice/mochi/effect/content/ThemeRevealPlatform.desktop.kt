// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.skiaPaint
import kotlinx.coroutines.CancellationException
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.MochiRuntimeShader

@Composable
internal actual fun rememberRevealLayer(): GraphicsLayer? = rememberGraphicsLayer()

internal actual fun Modifier.recordRevealLayer(layer: GraphicsLayer?): Modifier {
    if (layer == null) return this
    return drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }
}

internal actual fun HostView.canCaptureReveal(): Boolean = true

internal actual suspend fun captureWindow(view: HostView, bounds: Rect, layer: GraphicsLayer?): ImageBitmap? = try {
    // 快照只读，后续创建位图着色器时可直接共享像素。
    layer?.toImageBitmap()?.also { it.asSkiaBitmap().setImmutable() }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

// 仅用于已被下一次点击取代、尚未交给绘制层的快照。
internal actual fun ImageBitmap.recycleSafely() {
    asSkiaBitmap().close()
}

internal actual fun MochiRuntimeShader.bindRevealShot(shot: ImageBitmap?): Boolean {
    val input = shot?.asSkiaBitmap()?.makeShader(sampling = SamplingMode.LINEAR) ?: Shader.makeColor(0)
    input.use { setInputShader("uShot", it.asComposeShader()) }
    return true
}

internal actual fun applyRevealFeather(hole: Paint, glow: Paint, radius: Float): Boolean {
    val filter = if (radius > 0f) MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurSigma(radius)) else null
    filter.use {
        hole.skiaPaint.maskFilter = it
        glow.skiaPaint.maskFilter = it
    }
    return filter != null
}

// Android BlurMaskFilter 的半径换算为 Skia 使用的标准差。
