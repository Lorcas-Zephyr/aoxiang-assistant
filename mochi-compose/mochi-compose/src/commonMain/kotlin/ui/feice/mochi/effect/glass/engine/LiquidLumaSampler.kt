// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.unit.IntRect
import com.kyant.backdrop.Backdrop
import ui.feice.mochi.effect.glass.MochiLayerBackdrop
import ui.feice.mochi.utils.HostView

/** 绘制时更新窗口坐标。异步取样时复制四个边界值，避免动画期间逐帧分配矩形。 */
internal class SampleBounds {
    var left = 0
        private set
    var top = 0
        private set
    var right = 0
        private set
    var bottom = 0
        private set

    fun set(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    fun offset(dx: Int, dy: Int) {
        set(left + dx, top + dy, right + dx, bottom + dy)
    }
}

/** 从玻璃外沿取样亮度。取样时才解析当前背景，避免转场结束后仍引用旧图层。 */
internal class LiquidLumaSampler {
    @Volatile
    var luma: Float? = null
        internal set

    fun request(view: HostView, outer: SampleBounds, inner: SampleBounds, face: Backdrop, coordinates: LayoutCoordinates) {
        if (outer.right - outer.left < 2 || outer.bottom - outer.top < 2) return
        WindowLumaCopy.requestLuma(view, outer, inner, this, face, coordinates)
    }
}

internal expect object WindowLumaCopy {
    val available: Boolean

    fun onMotionStateChanged(active: Boolean)

    fun requestLuma(
        view: HostView,
        outer: SampleBounds,
        inner: SampleBounds,
        target: LiquidLumaSampler,
        face: Backdrop,
        coordinates: LayoutCoordinates,
    )

    fun requestColor(view: HostView, rect: IntRect, target: BackdropSampler)
}

/** 注册当前窗口中可供取样的背景，返回解绑操作。Android 直接从窗口取样。 */
internal expect fun CompositionLocalConsumerModifierNode.registerSampleSource(source: MochiLayerBackdrop, bottom: Boolean): (() -> Unit)?
