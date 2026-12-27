# Segmented Control

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/segmented.md)

Choose one of two to five short options, such as "Day, Week, Month". The change applies right away. All options stay visible, and the selected segment can be dragged.

For more options or longer text, use [chips](chip.md) or a [dropdown](dropdown.md). For switching content within a page, [tab rows](tab-row.md) also work.

## Usage

```kotlin
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults

var selected by remember { mutableIntStateOf(0) }

MochiSegmentedControl(
    selectedIndex = selected,
    onSelect = { selected = it },
    items = persistentListOf("Day", "Week", "Month", "Year"),
    modifier = Modifier.fillMaxWidth(),
)

// Compact intrinsic-width control inside a settings row
MochiSegmentedControl(
    selectedIndex = unitIndex,
    onSelect = { unitIndex = it },
    items = persistentListOf("°C", "°F"),
    behavior = MochiSegmentedDefaults.behavior(height = 32.dp),
)
```

## Parameters

### MochiSegmentedControl

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selectedIndex` | `Int` | Required | Currently selected segment index (coerced to `0..items.lastIndex`; renders nothing when `items` is empty) |
| `onSelect` | `(Int) -> Unit` | Required | Callback invoked with the newly selected segment index |
| `items` | `ImmutableList<String>` | Required | Single-line segment labels |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the control |
| `enabled` | `Boolean` | `true` | Controls the enabled state; lowers overall alpha to `0.4f` (`MochiDefaults.DisabledAlpha`) and disables pointer input when `false` |
| `colors` | `MochiSegmentedColors` | `MochiSegmentedDefaults.colors()` | Track, thumb, selected label, and unselected label colors |
| `behavior` | `MochiSegmentedBehavior` | `MochiSegmentedDefaults.behavior()` | Height, segment padding, jelly stretch, trailing lag, press scale, and haptic profile |

### MochiSegmentedBehavior

Create an instance with `MochiSegmentedDefaults.behavior(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `height` | `Dp` | `36.dp` | Capsule track height (`32.dp` fits compact setting rows) |
| `segmentPadding` | `Dp` | `14.dp` | Minimum horizontal padding on each side of a label when measuring intrinsic width |
| `gel` | `Float` | `0.6f` | Jelly stretch and elongation-thinning intensity during thumb travel; `0f` disables |
| `trail` | `Float` | `0.55f` | Trailing-edge lag factor (`0f..1f`) during thumb travel; `0f` disables trailing lag in favor of symmetric velocity-based jelly stretch |
| `pressScale` | `Float` | `1.14f` | Thumb scale factor while held on the selected segment, expanding slightly past the top and bottom track edges |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile used on segment taps and drag-scrubbing |

### MochiSegmentedColors

Create an instance with `MochiSegmentedDefaults.colors(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `track` | `Color` | `MochiSegmentedDefaults.trackColor()` | Opaque capsule track fill |
| `thumb` | `Color` | `surfaceContainerLowest` (light) / `surfaceBright` (dark) | Raised selected thumb fill |
| `selectedContent` | `Color` | `onSurface` | Text color of the selected segment |
| `content` | `Color` | `onSurface` | Text color of unselected segments. Same as selected by default, told apart by weight |
| `shadow` | `Color` | `Color.Transparent` | Unused binary-compatibility field (segmented thumbs never cast a shadow) |

## Defaults

`MochiSegmentedDefaults` provides color and behavior factories:

| Name | Value | Description |
|---|---|---|
| `trackColor()` | `Color` | Pre-composites `MochiDefaults.fill()` over the grouped container (dark) or `surfaceContainer` (light) to produce a consistent opaque gray over cards, sheets, glass, or web content |
| `colors(...)` | `MochiSegmentedColors` | Default segmented control colors derived from `MochiTheme.colorScheme` |
| `behavior(...)` | `MochiSegmentedBehavior` | Creates dimension, elastic motion, and haptic settings |

## Interaction and Geometry

- **Tap switching and trailing capsule**: Pressing an unselected segment dims its label to `0.55f` alpha; releasing inside the track fires a haptic tick and slides the thumb to that segment, whereas sliding outside before release cancels. When `trail > 0f`, the thumb's leading edge tracks the target while its trailing edge lags behind, forming one elongated, slightly thinned capsule that settles on arrival without mid-flight bulging.
- Hold the selected segment and drag it sideways, with a light tick at each segment.
- **Continuous weight crossfade**: Labels render in `footnote` style using two stacked text layers (regular weight and `FontWeight.SemiBold`) whose alphas crossfade continuously with the live thumb position, so weight and color change as the thumb passes.
- All segments have the same width. With `Modifier.fillMaxWidth()` they fill the row; otherwise the longest text decides.
