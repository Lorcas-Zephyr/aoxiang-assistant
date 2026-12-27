// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewTreeObserver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeMatrix
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.requireView
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.CoroutineScope
import ui.feice.mochi.effect.glass.MochiLayerBackdrop
import ui.feice.mochi.utils.legacyFrostedGlass

internal actual val combineLiquidPasses: Boolean = false

// 祖先 graphicsLayer 平移或仅来源移动时，玻璃可能收不到 onGloballyPositioned。
// 只在窗口已有绘制时比较相对位置，静止时不申请下一帧。
internal actual fun DrawModifierNode.observeFrostedMotion(source: () -> MochiLayerBackdrop?): (() -> Unit)? {
    if (Build.VERSION.SDK_INT !in 29..32) return null
    val view = requireView()
    var previous = Offset.Unspecified
    val listener = ViewTreeObserver.OnPreDrawListener {
        if (node.isAttached && legacyFrostedGlass) {
            val coords = requireLayoutCoordinates()
            val offset = source()?.sampleOffset(coords) ?: coords.positionInWindow()
            if (offset != previous) {
                previous = offset
                invalidateDraw()
            }
        }
        true
    }
    view.viewTreeObserver.addOnPreDrawListener(listener)
    return { view.viewTreeObserver.removeOnPreDrawListener(listener) }
}

private val accentHslScratch = object : ThreadLocal<FloatArray>() {
    override fun initialValue(): FloatArray = FloatArray(3)
}

internal actual fun glassAccentArgb(argb: Int, lift: Float): Int {
    val hsl = accentHslScratch.get()!!
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = 1f
    hsl[2] = (hsl[2] + lift).coerceAtMost(0.72f)
    return ColorUtils.HSLToColor(hsl)
}

internal actual fun createGlassFilter(matrix: FloatArray): GraphicsLayerScope.() -> Unit {
    if (Build.VERSION.SDK_INT < 31) {
        val filter = ColorFilter.colorMatrix(ComposeMatrix(matrix))
        return { colorFilter = filter }
    }
    val effect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix(matrix))).asComposeRenderEffect()
    return { renderEffect = effect }
}

internal actual fun createLayerRetirement(scope: CoroutineScope?, step: () -> Unit): LayerRetirement = object : LayerRetirement {
    private val handler = Looper.getMainLooper()?.let { Handler(it) }
    private val callback = Runnable { step() }

    override fun post(): Boolean = handler?.post(callback) == true

    override fun cancel() {
        handler?.removeCallbacks(callback)
    }
}
