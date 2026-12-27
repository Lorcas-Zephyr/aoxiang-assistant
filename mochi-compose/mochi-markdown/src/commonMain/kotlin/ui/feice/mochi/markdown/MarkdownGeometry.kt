// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiRoundedRectangle

/** [position] 处的链接。只认文字本身占的格子，行尾空白处不算。 */
internal fun TextLayoutResult.linkAt(position: Offset, links: List<MarkdownSpan>): MarkdownSpan? {
    val length = layoutInput.text.length
    // 返回的是最近的光标位置，点在字的后半边时会落到下一个字
    val caret = getOffsetForPosition(position)
    for (offset in intArrayOf(caret, caret - 1)) {
        if (offset !in 0 until length || !getBoundingBox(offset).contains(position)) continue
        links.firstOrNull { offset >= it.start && offset < it.end }?.let { return it }
    }
    return null
}

/** [start] 到 [end] 的文字在每一行占的矩形，高度为 [height]，左右各伸出 [inset]，单位为像素。 */
internal fun TextLayoutResult.lineBoxes(start: Int, end: Int, height: Float, inset: Float): List<Rect> {
    // 文字刚换、还没重新排版时，区间可能超出旧的排版结果
    if (start >= end || end > layoutInput.text.length) return emptyList()
    val boxes = ArrayList<Rect>()
    for (line in getLineForOffset(start)..getLineForOffset(end - 1)) {
        val from = maxOf(start, getLineStart(line))
        val to = minOf(end, getLineEnd(line, visibleEnd = true)) - 1
        if (to < from) continue
        val first = getBoundingBox(from)
        val last = getBoundingBox(to)
        val center = (getLineTop(line) + getLineBottom(line)) / 2f
        boxes += Rect(
            left = minOf(first.left, last.left) - inset,
            top = center - height / 2f,
            right = maxOf(first.right, last.right) + inset,
            bottom = center + height / 2f,
        )
    }
    return boxes
}

/** 把几个矩形按 [shape] 拼成一条路径。 */
internal fun highlightPath(boxes: List<Rect>, shape: Shape, layoutDirection: LayoutDirection, density: Density): Path {
    val path = Path()
    for (box in boxes) {
        val outline = Path().apply { addOutline(shape.createOutline(box.size, layoutDirection, density)) }
        path.addPath(outline, box.topLeft)
    }
    return path
}

/** 键盘焦点框的形状：只圈住一个链接，折行时每行各圈一段。 */
internal class LinkFocusShape(private val layout: TextLayoutResult?, private val link: MarkdownSpan?, private val inset: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val result = layout
        if (result == null || link == null) return Outline.Generic(Path())
        val fontSize = result.layoutInput.style.fontSize
        val textHeight = if (fontSize.isSp) with(density) { fontSize.toPx() } else result.getLineBottom(0) - result.getLineTop(0)
        val boxes = result.lineBoxes(link.start, link.end, textHeight * ChipHeightEm, inset)
        return Outline.Generic(highlightPath(boxes, FocusCorner, layoutDirection, density))
    }

    private companion object {
        val FocusCorner: Shape = MochiRoundedRectangle(6.dp)
    }
}
