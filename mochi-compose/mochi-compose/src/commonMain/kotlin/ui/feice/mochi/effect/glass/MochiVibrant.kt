// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.utils.supportsBlend

/**
 * 让文字或图标透出背后内容的颜色，适合放在壁纸和照片上。内容本身只决定形状。
 * [matrix] 或 [backdrop] 为 `null`，以及 Android 10 以下时，按原来的颜色显示。
 *
 * @param backdrop 背后的内容。
 * @param matrix 4×5 颜色矩阵，按行排列共 20 个数，用来调整透出的颜色。
 * @param blur 背后内容的模糊半径。
 * @param contentAlignment 内容在容器里的位置。
 * @param content 决定形状的文字或图标。
 */
@Composable
public fun MochiVibrant(
    backdrop: MochiBackdrop?,
    matrix: List<Float>?,
    modifier: Modifier = Modifier,
    blur: Dp = 0.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    if (backdrop == null || matrix == null || !supportsBlend) {
        Box(modifier, contentAlignment, content = content)
        return
    }
    require(matrix.size == 20) { "matrix 要 4×5 = 20 个数" }
    val filter = remember(matrix) {
        ColorFilter.colorMatrix(ColorMatrix(FloatArray(20) { i -> if (i % 5 == 4) matrix[i] * 255f else matrix[i] }))
    }

    Box(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }, contentAlignment) {
        content()
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { blendMode = BlendMode.SrcIn }
                .then(MatrixLayerElement(filter))
                .mochiBackdropBlur(
                    backdrop = backdrop.layer,
                    sigma = blur,
                    padEdges = blur > 0.dp,
                ),
        )
    }
}

private data class MatrixLayerElement(val filter: ColorFilter) : ModifierNodeElement<MatrixLayerNode>() {
    override fun create(): MatrixLayerNode = MatrixLayerNode(filter)

    override fun update(node: MatrixLayerNode) {
        if (node.filter != filter) {
            node.filter = filter
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "matrixLayer"
    }
}

private class MatrixLayerNode(filter: ColorFilter) :
    Modifier.Node(),
    DrawModifierNode {
    private val paint = Paint().also { it.colorFilter = filter }
    var filter: ColorFilter = filter
        set(v) {
            field = v
            paint.colorFilter = v
        }

    override fun ContentDrawScope.draw() {
        drawIntoCanvas { c ->
            c.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            c.restore()
        }
    }
}
