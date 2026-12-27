// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.rememberReflowPlacement
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

/** 主题色板：色块共用卡片轮廓，之间只留细缝。 */
@Composable
internal fun ThemeColorPalette(title: String) {
    DemoSection(title, padding = 0.dp, clip = false) {
        PaletteGrid()
    }
}

private val SurfaceLevelNames get() = listOf(
    tr("最低", "Lowest", "Mínimo"),
    tr("低", "Low", "Bajo"),
    tr("容器", "Container", "Contenedor"),
    tr("高", "High", "Alto"),
    tr("最高", "Highest", "Máximo"),
)

@Composable
internal fun ThemeSurfaceLevels(title: String) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val shape = MochiTheme.shapes.extraLarge
    val topShape = remember(shape) { shape.corners(topStart = true, topEnd = true, bottomEnd = false, bottomStart = false) }
    val bottomShape = remember(shape) { shape.corners(topStart = false, topEnd = false, bottomEnd = true, bottomStart = true) }
    DemoSection(title, padding = 0.dp, clip = false) {
        Column(Modifier.fillMaxWidth()) {
            SurfaceLevelNames.forEachIndexed { index, name ->
                val color = when (index) {
                    0 -> cs.surfaceContainerLowest
                    1 -> cs.surfaceContainerLow
                    2 -> cs.surfaceContainer
                    3 -> cs.surfaceContainerHigh
                    else -> cs.surfaceContainerHighest
                }
                val rowShape = when (index) {
                    0 -> topShape
                    SurfaceLevelNames.lastIndex -> bottomShape
                    else -> RectangleShape
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        // 缓存首末行圆角路径，换配色时只重绘颜色
                        .cachedShapeBackground(rowShape, color)
                        .padding(horizontal = MochiListDefaults.TextRowPadding, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("${index + 1}", color = cs.onSurfaceVariant, style = ts.footnote, modifier = Modifier.alignByBaseline())
                    Text(name, color = cs.onSurface, style = ts.body, modifier = Modifier.weight(1f).alignByBaseline())
                }
            }
        }
    }
}

private class PaletteSpec(val name: String, val token: String)

private val PaletteSpecs get() = listOf(
    PaletteSpec(tr("主色"), "primary"),
    PaletteSpec(tr("主色容器"), "primaryContainer"),
    PaletteSpec(tr("辅助色"), "secondary"),
    PaletteSpec(tr("辅助色容器"), "secondaryContainer"),
    PaletteSpec(tr("第三色"), "tertiary"),
    PaletteSpec(tr("第三色容器"), "tertiaryContainer"),
)

private fun swatchColor(cs: MochiColorScheme, index: Int): Color = when (index) {
    0 -> cs.primary
    1 -> cs.primaryContainer
    2 -> cs.secondary
    3 -> cs.secondaryContainer
    4 -> cs.tertiary
    else -> cs.tertiaryContainer
}

private fun swatchContentColor(cs: MochiColorScheme, index: Int): Color = when (index) {
    0 -> cs.onPrimary
    1 -> cs.onPrimaryContainer
    2 -> cs.onSecondary
    3 -> cs.onSecondaryContainer
    4 -> cs.onTertiary
    else -> cs.onTertiaryContainer
}

@Composable
private fun PaletteGrid() {
    val threshold = 300.dp * LocalDensity.current.fontScale
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val shape = MochiTheme.shapes.extraLarge
    val labelStyle = remember(ts.labelLarge) { ts.labelLarge.emphasized().copy(textAlign = TextAlign.Center) }
    val tokenStyle = remember(ts.footnote) { ts.footnote.copy(textAlign = TextAlign.Center) }
    val motion = rememberReflowPlacement()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= threshold) 2 else 1
        val lastRow = PaletteSpecs.lastIndex / columns
        Layout(
            modifier = Modifier.fillMaxWidth().cachedShapeBackground(shape, MochiDefaults.groupedContainer()),
            content = {
                PaletteSpecs.forEachIndexed { index, spec ->
                    val start = index % columns == 0
                    val end = index % columns == columns - 1
                    val top = index < columns
                    val bottom = index / columns == lastRow
                    val cellShape = remember(shape, columns, index) {
                        shape.corners(top && start, top && end, bottom && end, bottom && start)
                    }
                    val color = swatchContentColor(cs, index)
                    // 色块和文字位于同一图层，移动时不会脱节，也无需逐帧重建轮廓。
                    Box(Modifier.cachedShapeBackground(cellShape, swatchColor(cs, index)), contentAlignment = Alignment.Center) {
                        Column(
                            Modifier.padding(MochiListDefaults.TextRowPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(spec.name, color = color, style = labelStyle)
                            Text(spec.token, color = color, style = tokenStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val gap = 2.dp.roundToPx()
            val available = (constraints.maxWidth - gap * (columns - 1)).coerceAtLeast(0)
            fun left(i: Int) = available * i / columns
            val widths = IntArray(columns) { left(it + 1) - left(it) }
            val rowHeight =
                maxOf(112.dp.roundToPx(), measurables.indices.maxOf { measurables[it].minIntrinsicHeight(widths[it % columns]) })
            val cells = measurables.mapIndexed { i, child -> child.measure(Constraints.fixed(widths[i % columns], rowHeight)) }
            val height = (lastRow + 1) * rowHeight + lastRow * gap
            layout(constraints.maxWidth, constraints.constrainHeight(height)) {
                cells.forEachIndexed { i, cell ->
                    val column = i % columns
                    motion.place(this, cell, i, left(column) + gap * column, (i / columns) * (rowHeight + gap))
                }
            }
        }
    }
}

@Composable
private fun Modifier.cachedShapeBackground(shape: Shape, color: Color): Modifier {
    val colorState = rememberUpdatedState(color)
    return then(
        remember(shape, colorState) {
            Modifier.drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                onDrawBehind { drawOutline(outline, colorState.value) }
            }
        },
    )
}

/** 只保留指定的角，其余为直角；非 CornerBasedShape 原样返回 */
private fun Shape.corners(topStart: Boolean, topEnd: Boolean, bottomEnd: Boolean, bottomStart: Boolean): Shape {
    val s = this as? CornerBasedShape ?: return this
    return s.copy(
        topStart = if (topStart) s.topStart else ZeroCornerSize,
        topEnd = if (topEnd) s.topEnd else ZeroCornerSize,
        bottomEnd = if (bottomEnd) s.bottomEnd else ZeroCornerSize,
        bottomStart = if (bottomStart) s.bottomStart else ZeroCornerSize,
    )
}
