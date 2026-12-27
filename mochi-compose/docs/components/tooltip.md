# Tooltip

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/tooltip.md)

Shows a short description on long press or hover, for icon-only buttons. A normal tap still runs the button's own action.

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTooltip
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
fun AddCopy(onClick: () -> Unit) {
    val label = "Add a copy"
    MochiTooltip(text = label) {
        MochiIconButton(onClick = onClick) {
            MochiLucideIcon("plus", contentDescription = label)
        }
    }
}
```

Give the icon a `contentDescription` so screen readers can announce the action directly. Compose Foundation handles long-click semantics and the timeout. Removing the anchor from composition also closes the tooltip. Avoid wrapping controls that already have a long-press action. Use [MochiTipPopover](popover.md) for a title, a close button or programmatic visibility.

The tooltip centers above the control and moves below it when space is limited. Near the window edges it shifts inward. Text wraps as font size increases. The tooltip uses a solid background and the continuous corners of `MochiTheme.shapes.medium`. It does not sample a glass backdrop.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Label text. A blank value dismisses the tooltip |
| `modifier` | `Modifier` | `Modifier` | Modifier for the anchor container |
| `enabled` | `Boolean` | `true` | Controls the tooltip. The wrapped control keeps its own enabled state |
| `colors` | `MochiTooltipColors` | `MochiTooltipDefaults.colors()` | Background and text colors |
| `content` | `@Composable () -> Unit` | Required | The target control |

## MochiTooltipDefaults

| Name | Value | Description |
|---|---|---|
| `MaxWidth` | `280.dp` | Maximum width including padding |
| `Gap` | `6.dp` | Space between tooltip and anchor |
| `WindowMargin` | `8.dp` | Window margin, reduced when space is limited |
| `HorizontalPadding` | `12.dp` | Text padding on each side |
| `VerticalPadding` | `8.dp` | Text padding above and below |
| `colors().container` | `MochiTheme.colorScheme.inverseSurface` | Background color |
| `colors().content` | `MochiTheme.colorScheme.inverseOnSurface` | Text color |
