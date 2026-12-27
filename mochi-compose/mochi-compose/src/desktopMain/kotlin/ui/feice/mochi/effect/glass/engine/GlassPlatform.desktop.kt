// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ui.feice.mochi.effect.glass.MochiLayerBackdrop
import ui.feice.mochi.picker.argbToHsl
import ui.feice.mochi.picker.hslToArgb

internal actual val combineLiquidPasses: Boolean = true

internal actual fun DrawModifierNode.observeFrostedMotion(source: () -> MochiLayerBackdrop?): (() -> Unit)? = null

internal actual fun glassAccentArgb(argb: Int, lift: Float): Int {
    val hsl = argbToHsl(Color(argb))
    return hslToArgb(hsl[0], 1f, (hsl[2] + lift).coerceAtMost(0.72f))
}

internal actual fun createGlassFilter(matrix: FloatArray): GraphicsLayerScope.() -> Unit {
    val filter = ColorFilter.colorMatrix(ColorMatrix(matrix))
    return { colorFilter = filter }
}

internal actual fun createLayerRetirement(scope: CoroutineScope?, step: () -> Unit): LayerRetirement = object : LayerRetirement {
    private var pending: Job? = null

    override fun post(): Boolean {
        if (scope == null || !scope.isActive) return false
        pending = scope.launch {
            withFrameNanos { step() }
        }
        return true
    }

    override fun cancel() {
        pending?.cancel()
        pending = null
    }
}
