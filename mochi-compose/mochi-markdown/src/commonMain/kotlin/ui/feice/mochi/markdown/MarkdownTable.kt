// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.mask.mochiScrollFadeMask

/** 表格：列宽按内容取，超宽时横向滚动，不足时铺满。行与行之间只有一条细线。 */
@Composable
internal fun MarkdownTable(
    table: MarkdownContent.Table,
    style: MochiMarkdownStyle,
    allowAnyLink: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val columns = table.columns.size
    val rows = table.rows.size
    val line = hairline()
    Layout(
        content = {
            table.rows.forEachIndexed { row, cells ->
                val base = if (row == 0) style.text.copy(fontWeight = FontWeight.SemiBold) else style.text
                cells.forEachIndexed { column, cell ->
                    MarkdownText(
                        inline = cell,
                        textStyle = base.copy(textAlign = table.columns[column].textAlign),
                        style = style,
                        allowAnyLink = allowAnyLink,
                        onOpen = onOpen,
                        modifier = Modifier
                            .semantics { collectionItemInfo = CollectionItemInfo(row, 1, column, 1) }
                            .padding(end = if (column == columns - 1) 0.dp else ColumnGap)
                            .padding(vertical = CellPadding),
                    )
                }
            }
            repeat(rows - 1) { Spacer(Modifier.background(style.dividerColor)) }
        },
        modifier = modifier
            .fillMaxWidth()
            .semantics { collectionInfo = CollectionInfo(rows, columns) }
            .mochiScrollFadeMask(scroll, extent = FadeExtent, vertical = false)
            .horizontalScroll(scroll),
    ) { measurables, constraints ->
        // 列再多，总宽也不能超过 Constraints 能表示的范围
        val widest = minOf(MaxColumnWidth.roundToPx(), MaxTableWidth / columns)
        val narrowest = minOf(MinColumnWidth.roundToPx(), widest)
        val widths = IntArray(columns) { column ->
            (0 until rows)
                .maxOf { row -> measurables[row * columns + column].maxIntrinsicWidth(Constraints.Infinity) }
                .coerceIn(narrowest, widest)
        }
        val natural = widths.sum()
        if (natural < constraints.minWidth) {
            // 多出来的宽度按各列原来的比例分掉，舍入的零头给最后一列
            val target = constraints.minWidth
            for (column in widths.indices) widths[column] = (widths[column].toLong() * target / natural).toInt()
            widths[columns - 1] += target - widths.sum()
        }
        val width = widths.sum()
        val cells = List(rows * columns) { measurables[it].measure(Constraints.fixedWidth(widths[it % columns])) }
        val heights = IntArray(rows) { row -> (0 until columns).maxOf { cells[row * columns + it].height } }
        val thickness = line.roundToPx().coerceAtLeast(1)
        val dividers = List(rows - 1) { measurables[rows * columns + it].measure(Constraints.fixed(width, thickness)) }
        layout(width, heights.sum() + thickness * (rows - 1)) {
            var y = 0
            for (row in 0 until rows) {
                var x = 0
                for (column in 0 until columns) {
                    cells[row * columns + column].placeRelative(x, y)
                    x += widths[column]
                }
                y += heights[row]
                if (row < rows - 1) {
                    dividers[row].placeRelative(0, y)
                    y += thickness
                }
            }
        }
    }
}

private val MarkdownAlign.textAlign: TextAlign
    get() = when (this) {
        MarkdownAlign.Start -> TextAlign.Start
        MarkdownAlign.Left -> TextAlign.Left
        MarkdownAlign.Center -> TextAlign.Center
        MarkdownAlign.Right -> TextAlign.Right
    }

private val ColumnGap = 20.dp
private val CellPadding = 8.dp
private val MinColumnWidth = 48.dp
private val MaxColumnWidth = 280.dp
private const val MaxTableWidth = 200_000
