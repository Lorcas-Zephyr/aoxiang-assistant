# Color Picker

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/color-picker.md)

Let people choose a color.

- Any color, such as for a brush or a label: `MochiColorWell` is a round button that opens the `MochiColorPickerSheet` panel.
- The app's theme color: `MochiSeedPalette` shows a row of swatches, each previewing the colors generated from it.

## Presets and pasted colors

Pass a page-owned `MochiSheetState` to `MochiColorWell` and attach `Modifier.mochiSheetBackdrop(sheet)` to the page to scale it with the sheet. The well shows `presets` before recent colors, up to eight distinct swatches in all. Tap the comparison swatch to restore the original color.

Pasting `0x800A84FF` or `#0A84FF80` yields the same translucent blue. Only eight-digit input prefixed with `0x` uses leading alpha. With transparency off, the picker keeps the RGB channels.

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.picker.MochiColorWell

val sheet = rememberMochiSheetState()
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiColorWell(
    state = sheet,
    color = accent,
    onColorChange = { accent = it },
    presets = listOf(Color(0xFF0A84FF), Color(0xFF248A3D)),
)
```

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.picker.MochiColorPickerSheet
import ui.feice.mochi.picker.MochiColorWell

// Trailing color well in a list row (manages its own sheet and recents)
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiListSection {
    MochiListRow(
        title = "Accent Color",
        trailing = {
            MochiColorWell(
                color = accent,
                onColorChange = { accent = it },
                title = "Accent Color",
            )
        },
    )
}

// Standalone sheet controlled with an explicit MochiSheetState
val sheetState = rememberMochiSheetState(
    detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initial = MochiSheetDetent.Large,
)
MochiColorPickerSheet(
    state = sheetState,
    color = accent,
    onColorChange = { accent = it },
    title = "Accent Color",
)
```

## Monet seed palette

`MochiSeedPalette` chooses the app's theme color. Each swatch previews the generated colors for the current `PaletteStyle`: primary on top, secondary and tertiary below.

```kotlin
import androidx.compose.runtime.remember
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.ThemeController

val controller = remember { ThemeController() }

MochiSeedPalette(
    selected = controller.keyColor,
    onSelect = { controller.keyColor = it },
    style = controller.paletteStyle,
)
```

Swatches wrap to fit the width, and the selected one has a ring. The whole page changes color smoothly after switching; see [Theme](../guide/theme.md).

With `custom = true`, a rainbow ring at the end opens a picker for any color. `onSelect` is called after the panel closes, and only if the color changed. When `selected` isn't in `seeds`, the custom swatch is selected. Pass `null` when nothing is selected, for example while using wallpaper colors. For a single swatch, use `MochiSeedSwatch`.

## Parameters

### `MochiColorWell`

A round color button that opens the picker. After the panel closes, the chosen color is added to the recent ones, up to 8. To make the page underneath shrink back, create the `state` yourself and pass it to `Modifier.mochiSheetBackdrop(state)`. Use `presets` for fixed colors.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSheetState` | internal `Medium` / `Large` (initial `Large`) | Optional overload: page-owned sheet state for wiring `mochiSheetBackdrop`. |
| `color` | `Color` | Required | Currently selected color. |
| `onColorChange` | `(Color) -> Unit` | Required | Callback invoked when the color changes. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the color well canvas. |
| `title` | `String` | localized “Color” | Sheet header title and accessibility `contentDescription`. |
| `supportsAlpha` | `Boolean` | `true` | Shows the opacity slider and alpha-capable hex input inside the sheet when `true`. |
| `size` | `Dp` | `MochiColorPickerDefaults.WellSize` | Outer visual diameter of the color well. |
| `presets` | `List<Color>` | `emptyList()` | Optional overload (with `state`): fixed preset swatches shown before recent colors. |

### `MochiColorPickerSheet`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSheetState` | Required | Sheet state controlling visibility and detents. |
| `color` | `Color` | Required | Current color. |
| `onColorChange` | `(Color) -> Unit` | Required | Callback invoked as the user picks or adjusts a color. |
| `modifier` | `Modifier` | `Modifier` | Modifier forwarded to `MochiSheet`. |
| `title` | `String` | localized “Color” | Header title displayed in the sheet bar. |
| `supportsAlpha` | `Boolean` | `true` | Displays the `0%..100%` opacity gradient slider and accepts 8-digit `#RRGGBBAA` hex codes when `true`. |
| `recents` | `List<Color>` | `emptyList()` | Recent colors displayed in a horizontally scrollable bottom strip (capped to `MochiColorPickerDefaults.RecentCount`). |
| `onDismiss` | `() -> Unit` | `{}` | Callback invoked when the sheet is dismissed. |

### `MochiSeedPalette`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selected` | `Color?` | Required | Currently active seed color; values absent from `seeds` map to the custom swatch, and `null` clears selection. |
| `onSelect` | `(Color) -> Unit` | Required | Callback invoked when a preset swatch is tapped or a modified custom color sheet closes. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the palette container. |
| `seeds` | `ImmutableList<Color>` | `MochiSeedPaletteDefaults.Seeds` | Preset seed colors. |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | Scheme generation style used for swatch previews; match `ThemeController.paletteStyle`. |
| `custom` | `Boolean` | `true` | Appends a trailing rainbow custom-color swatch when `true`. |
| `swatchSize` | `Dp` | `MochiSeedPaletteDefaults.SwatchSize` | Diameter of each swatch. |

### `MochiSeedSwatch`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `seed` | `Color?` | Required | Seed color to preview; `null` renders a rainbow disc with a white plus icon. |
| `selected` | `Boolean` | Required | Whether the swatch is currently selected. |
| `onClick` | `() -> Unit` | Required | Tap callback. |
| `modifier` | `Modifier` | `Modifier` | Modifier (specify dimensions via `Modifier.size(...)`). |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | Scheme style that computes the three preview tones. |
| `rainbow` | `Boolean` | `false` | Draws a permanent outer rainbow ring when `true` (used for the custom seed entry). |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiColorPickerDefaults.WellSize` | `28.dp` | Default visual diameter of `MochiColorWell` (`44.dp` minimum touch target). |
| `MochiColorPickerDefaults.RecentCount` | `8` | Maximum number of recent colors retained and displayed. |
| `MochiSeedPaletteDefaults.SwatchSize` | `52.dp` | Default swatch diameter in `MochiSeedPalette`. |
| `MochiSeedPaletteDefaults.MinGap` | `12.dp` | Minimum horizontal spacing between swatches in `MochiSeedPalette`. |
| `MochiSeedPaletteDefaults.Seeds` | 10 preset `Color`s | Default seed colors distributed evenly across the hue wheel. |

## Sheet Picking Modes, Continuous Session, and Gamut Mapping

The panel has three ways to choose a color. You can switch between them without losing the current color, and the hue is kept even after passing through black, white or gray.

1. **Grid**: tap one of 120 common colors, or press and slide to preview them.
2. **Spectrum**: A secondary segmented control switches across five color spaces, pairing an unclipped high-contrast 2D cursor and floating loupe with a live-gradient slider for the third axis:
   - **HSB** (default): saturation across, brightness down, and a slider for hue.
   - **HSL**: Hue horizontally (`0°..360°`), lightness vertically (white at top, black at bottom), saturation on the slider (`0%..100%`).
   - **HCT** (Material Hue–Chroma–Tone): Hue horizontally, tone vertically (`100` at top, `0` at bottom), chroma on the slider (`0..150`).
   - **Lab**: `a` axis horizontally (green on left, red on right), `b` axis vertically (yellow at top, blue at bottom), lightness `L` on the slider (`0..100`).
   - **LCH**: Hue horizontally, lightness `L` vertically (`100` at top, `0` at bottom), chroma `C` on the slider (`0..150`).

Colors beyond what the screen can show appear as the closest available color.
3. **Sliders**: adjust RGB or HSB separately, with exact values while dragging.

At the bottom, you can adjust opacity, compare the original and current colors (tap the left half to restore the original), or type `#RRGGBB`, `#RRGGBBAA` or `0xAARRGGBB`. Preset and recent colors are below.
