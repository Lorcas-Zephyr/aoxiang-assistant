# MochiSlider

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/slider.md)

Drag to adjust a value, for settings such as volume or brightness that don't need an exact number.

- `MochiSlider`: an ordinary horizontal slider.
- `MochiVerticalSlider`: a vertical slider, for equalizers.
- `MochiStepSlider`: choose one of a few fixed levels.
- Inside a list card: `MochiListSliderRow`.

For an exact whole number, use a [stepper](stepper.md). For strength, use the [intensity slider](intensity-slider.md).

## Vertical volume

Drag `MochiVerticalSlider` up to increase the value and down to decrease it. It measures 44dp by 180dp by default. Use `Modifier.height` to set the length. It shares the horizontal slider’s origin, detents, steps and accessibility actions. Give each channel a distinct name.

```kotlin
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiVerticalSlider

MochiVerticalSlider(
    value = volume,
    onValueChange = { volume = it },
    modifier = Modifier.semantics { contentDescription = channelName },
)
```

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiSlider

var volume by remember { mutableFloatStateOf(0.5f) }
MochiSlider(
    value = volume,
    onValueChange = { volume = it },
)

// 0..100 range divided into 5 segments (4 interior ticks)
var level by remember { mutableFloatStateOf(40f) }
MochiSlider(
    value = level,
    onValueChange = { level = it },
    valueRange = 0f..100f,
    steps = 4,
)
```

## Interaction and geometry

- The track lines up with text above and below, and the thumb stays within its ends.
- Drag from anywhere on the track without the thumb jumping. Vertical swipes still scroll the page.
- Uses the theme's primary color by default. Change one slider with `colors`, or all of them with `LocalMochiControlPalette`.

## Neutral origin and detents

```kotlin
// Bidirectional fill from a neutral center at 0f
MochiSlider(
    value = balance,
    onValueChange = { balance = it },
    valueRange = -50f..50f,
    origin = 0f,
)

// Continuous slider with magnetic snap points
MochiSlider(
    value = zoom,
    onValueChange = { zoom = it },
    detents = listOf(0.5f, 0.75f),
)
```

- **Discrete ticks (`steps > 0`)**: Draws tick dots across the track, snaps values to ticks, and plays a tick haptic at each step. Thumb travel is inset by half a thumb at both ends, placing tick `i` at `ThumbWidth / 2 + i × (width - ThumbWidth) / (steps + 1)`; use this formula when aligning custom labels beneath the ticks.
- **Starting point (`origin`)**: the fill starts from `origin` instead of the left end, for settings with zero in the middle such as color temperature or balance. Passing it gives a light tick.
- **Detents**: marks set positions with ticks. Dragging near one snaps to it with a light tick, which is useful for marking a default. `MochiListSliderRow` supports this too.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Float` | Required | Current slider value |
| `onValueChange` | `(Float) -> Unit` | Required | Callback invoked when value changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the slider |
| `enabled` | `Boolean` | `true` | Whether the slider is interactive; lowers alpha to `0.4f` when `false` |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | Allowed value range |
| `steps` | `Int` | `0` | Number of interior tick marks between ends; `0` means continuous |
| `origin` | `Float?` | `null` | Neutral origin from which the active track fills; fills from the start when `null` |
| `detents` | `List<Float>` | `emptyList()` | Magnetic snap values active when `steps == 0` |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | Callback invoked when a drag gesture finishes |
| `colors` | `MochiSliderColors` | `MochiSliderDefaults.colors()` | Active track, inactive track, thumb, shadow, and tick colors |
| `gel` | `Float` | `0.6f` | Velocity-based jelly stretch factor; `0f` disables deformation |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile |

## MochiSliderDefaults

| Name | Value | Description |
|---|---|---|
| `ThumbWidth` | `38.dp` | Thumb width; tick positions inset by `ThumbWidth / 2` from each end |
| `MaxStretch` | `10.dp` | Maximum rubber-band stretch past either end |
| `DetentPull` | `0.025f` | Magnetic snap radius around each detent as a fraction of the full range |

`MochiSliderDefaults.colors(...)` defaults to `activeTrack = MochiTheme.colorScheme.primary`, `inactiveTrack = MochiDefaults.controlTrack()`, `thumb = MochiDefaults.sliderThumb()`, `thumbShadow = MochiTheme.colorScheme.shadow`, and `tick = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)`.

## MochiVerticalSliderDefaults

`MochiVerticalSlider` takes the same parameters as `MochiSlider`, with values increasing upward:

| Name | Value | Description |
|---|---|---|
| `Width` | `44.dp` | Default touch-target width of the vertical slider |
| `Height` | `180.dp` | Default track height; override with `Modifier.height(...)` |

## MochiStepSlider

Thick capsule slider for selecting among a small number of discrete levels (such as reasoning effort or graphics quality).

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiStepSlider

var effort by remember { mutableIntStateOf(1) }
MochiStepSlider(
    value = effort,
    onValueChange = { effort = it },
    count = 3,
)
```

### Interaction and geometry

- **Concentric three-layer capsule**: Renders a `56dp`-tall solid outer capsule (with no outer drop shadow by default), an inner fill segment inset by `Padding` (`8dp`) that extends from the start to the right edge of the thumb, and a white circular thumb framed by a `ThumbRing` (`4dp`) ring of the fill color, keeping the outer shell, fill, and thumb concentric.
- Each step has a dot. Tap to choose the nearest step. While dragging, `onValueChange` is called at each step.
- **Pairing with level labels**: To display the active level name, place a header row above the slider and render the level text in the primary color with `MochiBlurText` so it blur-crossfades when the level changes.

### MochiStepSlider parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Int` | Required | Selected level index (`0 until count`) |
| `onValueChange` | `(Int) -> Unit` | Required | Callback invoked when the selected level changes |
| `count` | `Int` | Required | Total number of discrete levels (at least `2`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the slider |
| `enabled` | `Boolean` | `true` | Whether the slider is interactive; lowers alpha to `0.4f` when `false` |
| `colors` | `MochiStepSliderColors` | `MochiStepSliderDefaults.colors()` | Outer container, fill, thumb, and passed/upcoming tick colors |

### MochiStepSliderDefaults

| Name | Value | Description |
|---|---|---|
| `Height` | `56.dp` | Overall control height |
| `Padding` | `8.dp` | Concentric inset between the outer capsule and the inner fill capsule |
| `ThumbRing` | `4.dp` | Width of the fill-colored ring framing the circular thumb |

`MochiStepSliderDefaults.colors(...)` defaults to `container = MochiDefaults.groupedContainer()`, `fill = MochiTheme.colorScheme.primary`, `thumb = Color.White`, `tick = MochiTheme.colorScheme.onSurface.copy(alpha = 0.18f)`, and `tickOnFill = Color.White.copy(alpha = 0.28f)`.
