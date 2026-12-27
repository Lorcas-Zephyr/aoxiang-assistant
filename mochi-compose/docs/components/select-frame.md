# Selection Cards and Miniatures

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/select-frame.md)

Preview cards for choosing one option, such as a theme, wallpaper or layout.

- `MochiSelectFrame`: the card frame, with a ring around the selected one.
- `MochiMiniature`: shows real UI scaled down inside the card.
- `MochiSelectionCheck`: a check mark placed below the card.

When previews contain glass or blur and sit in a long list, wrap them in `MochiPrerendered` for smoother scrolling.

## Usage

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiMiniature
import ui.feice.mochi.basic.MochiSelectFrame
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiPrerendered

Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    options.forEach { option ->
        val isSelected = option == currentOption
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MochiSelectFrame(
                selected = isSelected,
                onClick = { currentOption = option },
                modifier = Modifier.width(84.dp).aspectRatio(0.56f),
                cornerRadius = 20.dp,
            ) {
                MochiPrerendered(key = option.id) {
                    MochiTheme(colors = option.colorScheme) {
                        MochiMiniature(scale = 0.5f) {
                            SettingsPreviewScreen()
                        }
                    }
                }
            }
            Text(option.label)
            MochiSelectionCheck(selected = isSelected)
        }
    }
}
```

## Parameters

### `MochiSelectFrame`

The frame of a selectable preview card. Real buttons and switches can go inside; they don't respond, and a tap only selects the card.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selected` | `Boolean` | Required | Whether this card is currently selected. |
| `onClick` | `() -> Unit` | Required | Callback invoked when the card is tapped. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer frame (typically sets width and aspect ratio). |
| `cornerRadius` | `Dp` | `MochiSelectFrameDefaults.CornerRadius` | Continuous corner radius of the outer border; the inner preview clips concentrically via `MochiRoundedRectangle((cornerRadius - Gap).coerceAtLeast(0.dp))`. |
| `content` | `@Composable () -> Unit` | Required | Preview content rendered inside the inset frame. |

### `MochiSelectionCheck`

Circular selection badge placed beneath a card and its caption, crossfading states with `MochiBlurCrossfade` (`MochiBlurTransitions.Appear`).

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selected` | `Boolean` | Required | Draws a filled `primary` circle with a `16.dp` `onPrimary` checkmark when `true`, or a `1.5.dp` `outlineVariant` ring when `false`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the `24.dp` badge box. |

### `MochiMiniature`

Shows real UI scaled down by `scale`, keeping text, corners and spacing in proportion. The parent needs a definite width and height. Wrap the content in `MochiTheme` to preview another theme.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `scale` | `Float` | Required | Scale factor in `(0f, 1f]` (for example, `0.5f` lays out content at double dimensions and scales it to `50%`). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the miniature container. |
| `content` | `@Composable () -> Unit` | Required | Full-scale UI content to miniaturize. When used outside `MochiSelectFrame`, interactive children remain touch-targetable unless covered. |

### `MochiPrerendered`

In `ui.feice.mochi.utils`. Records `content` into a `GraphicsLayer` for 4 initial frames plus `settleMillis` (suspending until the first non-empty draw if prefetched off-screen in a lazy list), snapshots the layer to an `ImageBitmap`, and subsequently draws only that bitmap while tearing down `content` composition and shader passes.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `key` | `Any` | Required | Whatever affects the preview, such as theme colors or dark mode. The image is generated again when it changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the live box and captured image. |
| `settleMillis` | `Long` | `250L` | Additional delay in milliseconds after the first 4 frames before capturing, allowing glass backdrops and transitions to settle. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Static preview content to snapshot. Do not wrap content that requires live touch handling or continuous animation after capture. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiSelectFrameDefaults.CornerRadius` | `22.dp` | Default continuous corner radius of `MochiSelectFrame`. |
| `MochiSelectFrameDefaults.Gap` | `6.dp` | Concentric inset gap between the outer ring and inner preview clip. |
| `MochiSelectFrameDefaults.CheckSize` | `24.dp` | Diameter of `MochiSelectionCheck`. |

## Geometry and Motion Details

### Scale and border interpolation

The selected card is slightly larger, with a thicker frame in the primary color.

### Concentric corners and external captions

Put the option's name and `MochiSelectionCheck` below `MochiSelectFrame`, not inside the card.
