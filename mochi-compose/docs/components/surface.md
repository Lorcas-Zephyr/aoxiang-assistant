# Surface and dividers

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/surface.md)

A basic container with a background and shape, for building cards or blocks the library doesn't have. Text inside automatically uses a suitable color. Add your own padding.

For settings, use a [list](list.md). For floating bars with glass, see [custom controls](../guide/custom-controls.md).

## Usage

The entire surface opens the details page. A horizontal line separates the title from the values. The vertical line matches the taller column. For independent actions, omit the surface’s `onClick` and give the children their own click handlers.

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiVerticalDivider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListDefaults

@Composable
fun StorageSummary(title: String, used: String, free: String, openDetails: () -> Unit) {
    val padding = MochiListDefaults.RowPadding
    MochiSurface(onClick = openDetails) {
        Column {
            Text(title, Modifier.padding(padding))
            MochiHorizontalDivider()
            Row(Modifier.height(IntrinsicSize.Min)) {
                Text(used, Modifier.weight(1f).padding(padding))
                MochiVerticalDivider()
                Text(free, Modifier.weight(1f).padding(padding))
            }
        }
    }
}
```

## MochiSurface

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applies to the entire surface. |
| `enabled` | `Boolean` | `true` | Controls only the surface’s `onClick`. Disabling it fades the entire surface to `MochiDefaults.DisabledAlpha`. Set the enabled state of child controls separately. |
| `shape` | `Shape` | `MochiSurfaceDefaults.shape()` | Clips the background, press feedback and children. |
| `color` | `Color` | `MochiSurfaceDefaults.color()` | Background color. |
| `contentColor` | `Color` | `MochiSurfaceDefaults.contentColor(color)` | Foreground provided to children. Pass a matching text color for a custom background. |
| `onClick` | `(() -> Unit)?` | `null` | Enforces `44.dp` minimum touch bounds (`MochiSurfaceDefaults.MinSize`), button semantics, `mochiPressIndication`, and a concentric keyboard focus ring (`mochiFocusRing(shape)`) when provided. A `null` value leaves click handling to children. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Use a `Column` or `Row` to arrange multiple children. |

## MochiHorizontalDivider / MochiVerticalDivider

A horizontal divider fills the available width. A vertical divider fills the available height. If that dimension is unbounded, set the length with `Modifier.width` or `Modifier.height`. Add padding to the divider’s `modifier` to inset the ends.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Controls length and insets. |
| `thickness` | `Dp` | `MochiDividerDefaults.Thickness` | Stroke width, at least one physical pixel. |
| `color` | `Color` | `MochiDividerDefaults.color()` | Line color. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiSurfaceDefaults.MinSize` | `44.dp` | Minimum width and height of a clickable surface, subject to parent constraints. |
| `MochiSurfaceDefaults.shape()` | `MochiTheme.shapes.large` | Corners by default. |
| `MochiSurfaceDefaults.color()` | `MochiTheme.colorScheme.surface` | Theme surface color. |
| `MochiSurfaceDefaults.contentColor(color)` | Matching foreground color | Chooses a suitable text color for the background. For colors outside the theme, the surrounding text color is used |
| `MochiDividerDefaults.Thickness` | `Dp.Hairline` | One physical pixel. |
| `MochiDividerDefaults.color()` | `MochiListDefaults.colors().divider` | Follows the list appearance. |
