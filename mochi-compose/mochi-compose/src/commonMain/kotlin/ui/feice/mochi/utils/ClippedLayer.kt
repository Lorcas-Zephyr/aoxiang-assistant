// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize

// Skiko 在 clip 打开时缓存轮廓。首次录制前尺寸为零，后续 record 改变尺寸也不会清掉旧轮廓。
// 只对按图层边界裁剪的中间层显式传入矩形，尺寸相同时 setRectOutline 会复用原轮廓。
internal fun GraphicsLayer.recordClipped(density: Density, layoutDirection: LayoutDirection, size: IntSize, block: DrawScope.() -> Unit) {
    setRectOutline(size = size.toSize())
    record(density, layoutDirection, size, block)
}

// 录制 drawContent 时需要保留当前 DrawScope 的绘制上下文。
internal fun DrawScope.recordClipped(layer: GraphicsLayer, size: IntSize, block: DrawScope.() -> Unit) {
    layer.setRectOutline(size = size.toSize())
    layer.record(size, block)
}
