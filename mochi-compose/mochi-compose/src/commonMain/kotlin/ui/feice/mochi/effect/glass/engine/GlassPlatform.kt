// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.CoroutineScope
import ui.feice.mochi.effect.glass.MochiLayerBackdrop

internal expect fun DrawModifierNode.observeFrostedMotion(source: () -> MochiLayerBackdrop?): (() -> Unit)?

internal expect fun glassAccentArgb(argb: Int, lift: Float): Int

internal expect fun createGlassFilter(matrix: FloatArray): GraphicsLayerScope.() -> Unit

/** Skia 按输出裁剪反推输入范围，分两次绘制时面色层的裁剪会丢掉图集中的高层级。 */
internal expect val combineLiquidPasses: Boolean

/** 旧图层仍可能被本帧的消费者引用。回收队列必须在创建图层的线程上推进。 */
internal interface LayerRetirement {
    fun post(): Boolean

    fun cancel()
}

internal expect fun createLayerRetirement(scope: CoroutineScope?, step: () -> Unit): LayerRetirement
