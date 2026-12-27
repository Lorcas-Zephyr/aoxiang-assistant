// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.list.MochiEditableGrid
import ui.feice.mochi.list.MochiEditableGridDefaults
import ui.feice.mochi.list.MochiGridActionLabels
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private val ToolIds = listOf(
    "calendar", "color", "loading", "chart", "icons", "log-view", "picker", "toast", "shapes", "browser", "share-sheet",
)
private const val ToolIconSize = 28

@Composable
fun EditableGridPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val navigator = MochiNavigator.current
    var editing by rememberSaveable { mutableStateOf(false) }
    var order by rememberSaveable { mutableStateOf(ToolIds.toTypedArray()) }
    var spans by rememberSaveable { mutableStateOf(IntArray(ToolIds.size) { if (it == 0) 2 else 1 }) }
    DemoPage(
        entry,
        modifier,
        list = list,
        actions = {
            val label = if (editing) tr("完成", "Done", "Listo") else tr("整理工具", "Organize tools", "Organizar herramientas")
            val icon = if (editing) DemoIcons.CHECK else DemoIcons.EDIT
            MochiBarIconButton(
                onClick = { editing = !editing },
                modifier = Modifier.semantics { contentDescription = label },
                navId = "edit-tools",
                contentKey = icon,
            ) {
                MochiMorphIcon(icon.vector())
            }
        },
    ) {
        item(key = "tools") {
            val tools = order.map { id -> catalog.first { it.id == id } }.toImmutableList()
            val lineHeight = MochiTheme.textStyles.body.lineHeight
            val defaultHeight = MochiEditableGridDefaults.RowHeight
            val rowHeight = with(LocalDensity.current) {
                if (lineHeight.isSp) {
                    val content = ToolIconSize.dp + lineHeight.toDp() * 2
                    maxOf(defaultHeight, content + MochiDefaults.PageHorizontalPadding * 2)
                } else {
                    defaultHeight
                }
            }
            val labels = MochiGridActionLabels(
                tr("向前移动", "Move earlier", "Mover antes"),
                tr("向后移动", "Move later", "Mover después"),
                tr("加宽一列", "Widen by one column", "Ampliar una columna"),
                tr("缩窄一列", "Narrow by one column", "Reducir una columna"),
            )
            MochiEditableGrid(
                items = tools,
                key = { it.id },
                onMove = { from, to -> order = order.toMutableList().apply { add(to, removeAt(from)) }.toTypedArray() },
                editing = editing,
                span = { spans[ToolIds.indexOf(it.id)] },
                onSpanChange = { tool, span ->
                    spans = spans.copyOf().apply { this[ToolIds.indexOf(tool.id)] = span }
                },
                onItemClick = if (editing) null else ({ tool -> navigator?.push(tool.id, from = "tool-${tool.id}") }),
                scrollState = list,
                rowHeight = rowHeight,
                actionLabels = labels,
            ) { tool, _ ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .mochiNavSource("tool-${tool.id}", MochiListDefaults.SectionCorner, MochiDefaults.groupedContainer())
                        .padding(MochiDefaults.PageHorizontalPadding),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Glyph(tool.glyph, MochiTheme.colorScheme.primary, size = ToolIconSize)
                    Text(
                        tool.title,
                        modifier = Modifier.padding(end = 20.dp),
                        style = MochiTheme.textStyles.body,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}
