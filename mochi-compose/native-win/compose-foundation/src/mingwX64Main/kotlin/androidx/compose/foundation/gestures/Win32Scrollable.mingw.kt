// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package androidx.compose.foundation.gestures

import androidx.compose.animation.SplineBasedFloatDecayAnimationSpec
import androidx.compose.animation.core.generateDecayAnimationSpec
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFold
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.windows.SPI_GETWHEELSCROLLCHARS
import platform.windows.SPI_GETWHEELSCROLLLINES
import platform.windows.SystemParametersInfoW

internal actual fun CompositionLocalConsumerModifierNode.platformScrollConfig(): ScrollConfig = Win32ScrollConfig

private object Win32ScrollConfig : ScrollConfig {
    private val lineStep = 21.dp

    // 窗口已按帧平滑滚轮，这里逐帧直接应用，不再叠一层 100ms 线性动画。
    override val isSmoothScrollingEnabled: Boolean get() = false

    private fun queryWheelLines(uiAction: UInt, fallback: Int): Int = memScoped {
        val out = alloc<UIntVar>()
        val ok = SystemParametersInfoW(uiAction, 0u, out.ptr, 0u)
        if (ok != 0 && out.value > 0u && out.value < 100u) out.value.toInt() else fallback
    }

    override fun Density.calculateMouseWheelScroll(event: PointerEvent, bounds: IntSize): Offset {
        val total = event.changes.fastFold(Offset.Zero) { acc, c -> acc + c.scrollDelta }
        val vLines = queryWheelLines(SPI_GETWHEELSCROLLLINES.toUInt(), 3)
        val hChars = queryWheelLines(SPI_GETWHEELSCROLLCHARS.toUInt(), 3)
        val stepPx = lineStep.toPx()
        return Offset(
            x = -total.x * hChars * stepPx,
            y = -total.y * vLines * stepPx,
        )
    }
}

internal actual fun platformScrollableDefaultFlingBehavior(): ScrollableDefaultFlingBehavior = DefaultFlingBehavior(
    SplineBasedFloatDecayAnimationSpec(UnityDensity).generateDecayAnimationSpec(),
)

@Composable
internal actual fun rememberPlatformDefaultFlingBehavior(): FlingBehavior {
    val flingSpec = rememberSplineBasedDecay<Float>()
    return remember(flingSpec) {
        DefaultFlingBehavior(flingSpec)
    }
}
