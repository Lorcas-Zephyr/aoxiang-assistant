// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import kotlin.math.ceil
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.glBlurEffect
import ui.feice.mochi.utils.needsGlBlur

internal fun layerBlurEffect(x: Float, y: Float, tileMode: TileMode): RenderEffect =
    if (needsGlBlur) glBlurEffect(x, y, tileMode) else BlurEffect(x, y, tileMode)

// GL 输出与输入等大，需把 Decal 模糊向外延伸的部分也录进去。
internal fun glBlurPadding(radius: Float): Int = if (needsGlBlur) ceil(3f * blurSigma(radius)).toInt() else 0

/** 先在内容自己的坐标内取样。外层 graphicsLayer 只负责缩放、平移和裁剪。 */
internal fun Modifier.glContentEffect(effect: DrawScope.() -> RenderEffect?): Modifier = this then ContentEffectElement(effect)

private data class ContentEffectElement(val effect: DrawScope.() -> RenderEffect?) : ModifierNodeElement<ContentEffectNode>() {
    override fun create(): ContentEffectNode = ContentEffectNode(effect)

    override fun update(node: ContentEffectNode) {
        node.effect = effect
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glContentEffect"
    }
}

private class ContentEffectNode(var effect: DrawScope.() -> RenderEffect?) :
    Modifier.Node(),
    DrawModifierNode {
    private var input: GraphicsLayer? = null

    override fun ContentDrawScope.draw() {
        val filter = if (size.width >= 1f && size.height >= 1f) effect() else null
        if (filter == null) {
            release()
            drawContent()
            return
        }
        val layer = input ?: requireGraphicsContext().createGraphicsLayer().also { input = it }
        layer.record { this@draw.drawContent() }
        drawFilteredLayer(layer, filter)
    }

    private fun release() {
        val layer = input ?: return
        requireGraphicsContext().releaseGraphicsLayer(layer)
        input = null
    }

    override fun onDetach() {
        release()
    }
}
