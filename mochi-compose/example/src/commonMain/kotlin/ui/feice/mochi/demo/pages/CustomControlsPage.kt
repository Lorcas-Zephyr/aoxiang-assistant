// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiVerticalDivider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.rememberReflowPlacement
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiControlDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

@Composable
fun CustomControlsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    DemoPage(entry, modifier) {
        demoItem { FileTypeSelection() }
    }
}

@Composable
private fun FileTypeSelection(modifier: Modifier = Modifier) {
    var photos by rememberSaveable { mutableStateOf(true) }
    var videos by rememberSaveable { mutableStateOf(false) }
    var documents by rememberSaveable { mutableStateOf(true) }
    val shape = remember { MochiRoundedRectangle(MochiListDefaults.SectionCorner) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MochiListDefaults.SectionSpacing)) {
        MochiSurface(shape = shape) {
            BoxWithConstraints {
                val wide = maxWidth >= 600.dp
                val motion = rememberReflowPlacement()
                Layout(
                    modifier = Modifier.fillMaxWidth(),
                    content = {
                        FileTypeRow(tr("照片"), photos, { photos = it })
                        FileTypeRow(tr("视频"), videos, { videos = it })
                        FileTypeRow(tr("文档"), documents, { documents = it })
                        repeat(2) {
                            if (wide) MochiVerticalDivider() else MochiHorizontalDivider()
                        }
                    },
                ) { children, constraints ->
                    val width = constraints.maxWidth
                    val columns = (width - 2).coerceAtLeast(0)
                    val left = IntArray(3) { if (wide) columns * it / 3 + it else 0 }
                    val widths = IntArray(3) { if (wide) columns * (it + 1) / 3 - columns * it / 3 else width }
                    val h = (0..2).maxOf { children[it].minIntrinsicHeight(widths[it]) }
                    val cells = List(3) { children[it].measure(Constraints.fixed(widths[it], h)) }
                    val dividers = List(2) {
                        children[3 + it].measure(if (wide) Constraints.fixed(1, h) else Constraints.fixed(widths[it], 1))
                    }
                    val step = if (wide) 0 else h + 1
                    layout(width, h + 2 * step) {
                        cells.forEachIndexed { index, cell -> motion.place(this, cell, index, left[index], index * step) }
                        dividers.forEachIndexed { index, divider ->
                            if (wide) {
                                divider.placeRelative(left[index + 1] - 1, (index + 1) * step)
                            } else {
                                divider.placeRelative(left[index], index * step + h)
                            }
                        }
                    }
                }
            }
        }
        ClearButton(
            tr("全不选"),
            onClick = {
                photos = false
                videos = false
                documents = false
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
            enabled = photos || videos || documents,
        )
    }
}

@Composable
private fun ClearButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MochiButtonDefaults.colors()
    val shape = MochiTheme.shapes.full
    val background by animateColorAsState(if (enabled) colors.container else colors.disabledContainer, label = "button")
    val content by animateColorAsState(if (enabled) colors.content else colors.disabledContent, label = "label")
    Box(
        modifier
            .then(if (enabled) Modifier.mochiPressDeform() else Modifier)
            .background(background, shape)
            .clickable(
                interactionSource = null,
                indication = mochiPressIndication(shape, glow = colors.glow),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = MochiButtonDefaults.Height)
            .padding(MochiButtonDefaults.ContentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MochiTheme.textStyles.body.emphasized(), color = content)
    }
}

@Composable
private fun FileTypeRow(
    title: String,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MochiControlDefaults.colors()
    val background by animateColorAsState(colors.containerColor(enabled, selected), label = "row")
    val content by animateColorAsState(colors.contentColor(enabled, selected), label = "title")
    Row(
        modifier
            .fillMaxWidth()
            .background(background)
            .toggleable(
                value = selected,
                interactionSource = null,
                indication = mochiPressIndication(overlay = colors.pressedOverlay),
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onSelectedChange,
            )
            .heightIn(min = MochiListDefaults.RowMinHeight)
            .padding(horizontal = MochiListDefaults.RowPadding, vertical = MochiListDefaults.RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MochiTheme.textStyles.body, color = content)
        MochiSelectionCheck(selected, Modifier.padding(start = MochiListDefaults.SymbolGap))
    }
}
