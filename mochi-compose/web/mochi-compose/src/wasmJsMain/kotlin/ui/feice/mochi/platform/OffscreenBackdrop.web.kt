// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

// 网页上拿不到画布的显卡上下文，自建画布只能放在内存里，每帧都要重新上传。
// 两个类都返回 false，调用方改用图层滤镜，全程留在显卡上。

internal actual class PlatformBackdropRaster actual constructor() {
    actual fun record(scope: DrawScope, layer: GraphicsLayer, width: Int, height: Int): Boolean = false

    actual fun draw(scope: DrawScope, width: Float, height: Float): Boolean = false

    actual fun release() = Unit
}

internal actual class PlatformPyramidBaker actual constructor() {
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
    ): Boolean = false

    actual fun draw(scope: DrawScope): Boolean = false

    actual fun drawCropped(scope: DrawScope, fullW: Int, fullH: Int, bw: Int, bh: Int, maxLod: Int, cropX0: Int, cropY0: Int): Boolean =
        false

    actual fun release() = Unit
}
