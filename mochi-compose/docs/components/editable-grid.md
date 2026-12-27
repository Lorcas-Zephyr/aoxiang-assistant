# MochiEditableGrid

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/editable-grid.md)

A grid of cards that can be reordered by long-pressing and dragging, for a limited number of items such as quick actions or widgets. A card can also span several columns; drag or tap the handle at the bottom to change its width.

- Dragging only shows a preview. The app is told to update its data on release.
- When space is short, cards get narrower for the moment. The column count stored by the app stays the same.
- All cards are created at once. For large data sets, use a lazy grid.
- Inside a scrolling page, pass its scroll state so dragging to the edge scrolls automatically.
- Screen reader users can move and resize cards from the actions menu.

The [tools page](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/EditableGridPage.kt) shows how to save the order and widths.

## Usage

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiEditableGrid

@Composable
fun ToolGrid() {
    val scroll = rememberScrollState()
    var tools by rememberSaveable { mutableStateOf(arrayOf("Calendar", "Clock", "Files")) }
    var widths by rememberSaveable { mutableStateOf(mapOf("Calendar" to 2)) }
    Column(Modifier.verticalScroll(scroll)) {
        MochiEditableGrid(
            items = tools.toList().toImmutableList(),
            key = { it },
            onMove = { from, to ->
                tools = tools.toMutableList().apply { add(to, removeAt(from)) }.toTypedArray()
            },
            span = { widths[it] ?: 1 },
            onSpanChange = { tool, count -> widths = widths + (tool to count) },
            scrollState = scroll,
        ) { tool, _ ->
            Text(tool)
        }
    }
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<T>` | Required | Cards in the current order. |
| `key` | `(T) -> Any` | Required | A unique stable key independent of position. |
| `onMove` | `(Int, Int) -> Unit` | Required | Original and destination indices, both zero-based. The caller updates the order. |
| `modifier` | `Modifier` | `Modifier` | Applied to the full grid. |
| `editing` | `Boolean` | `true` | Whether reordering and resizing are allowed. |
| `span` | `(T) -> Int` | `{ 1 }` | Requested column count. Must be positive. |
| `onSpanChange` | `((T, Int) -> Unit)?` | `null` | Receives the card and new span. Omit to hide handles. |
| `onItemClick` | `((T) -> Unit)?` | `null` | Action on a regular tap. |
| `scrollState` | `ScrollableState?` | `null` | Parent scroll state. Omit to turn off automatic scrolling. |
| `minColumnWidth` | `Dp` | `MochiEditableGridDefaults.MinColumnWidth` | Minimum column width of at least 44dp. Displays one column in narrower spaces. |
| `rowHeight` | `Dp` | `MochiEditableGridDefaults.RowHeight` | Row height of at least 44dp. |
| `spacing` | `Dp` | `MochiEditableGridDefaults.Spacing` | Nonnegative gap between rows and columns. |
| `actionLabels` | `MochiGridActionLabels` | `MochiEditableGridDefaults.actionLabels()` | Accessibility labels `MochiGridActionLabels(earlier, later, wider, narrower)` for moving earlier, moving later, widening and narrowing. |
| `content` | `@Composable BoxScope.(T, Int) -> Unit` | Required | Receives the item and its displayed span. The grid draws the solid `groupedContainer()` card background (`26.dp` corner). |

## MochiEditableGridDefaults

| Name | Value | Description |
|---|---|---|
| `MinColumnWidth` | `136.dp` | Default minimum column width. |
| `RowHeight` | `104.dp` | Card height. |
| `Spacing` | `12.dp` | Gap between cells. |
| `ScrollEdge` | `52.dp` | Height of each automatic scrolling zone. |
| `MaxScrollSpeed` | `640.dp` | Maximum scrolling distance per second. |
| `HandleSize` | `44.dp` | Touch target size for resizing. |
| `actionLabels()` | `MochiGridActionLabels` | Chinese, Spanish or English labels according to the system language. |
