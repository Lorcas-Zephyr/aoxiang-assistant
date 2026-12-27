# M3 controls

[Components](../../README.md#components)  /  [中文](../zh_CN/components/m3-controls.md)

- `M3Switch`: a Material 3 switch that takes effect immediately.
- `M3Checkbox`: a Material 3 checkbox for picking any number of options from a set.
- `M3TriStateCheckbox`: a "select all" for a group that can show a partial selection.
- `M3Slider`: a Material 3 slider for picking a value from a continuous or stepped range.
- `M3RangeSlider`: a Material 3 slider with two handles for picking a value range.

These components live in the `mochi-material3` module, package `ui.feice.mochi.material3`. They draw Material 3 geometry (52×32 switch track, thumb that changes size, G2-cornered box, 16dp slider track with a 4×44dp handle), call no Material 3 widgets themselves, and read colors from the matching roles of `MochiTheme.colorScheme`. Use them when you want the Material 3 look and motion; otherwise use the [`MochiSwitch`](switch.md) family or [`MochiSlider`](slider.md).

## Basic usage

The caller keeps the switch state. Tapping or holding and dragging the thumb both report the new value; the switch settles in the new position only after you write it back to `checked`:

<!-- snippet: m3-switch -->
```kotlin
var wifi by rememberSaveable { mutableStateOf(true) }

M3Switch(
    checked = wifi,
    onCheckedChange = { wifi = it },
)
```

The icon overload takes `thumbContent` as the trailing slot (typically a check on the selected side, sized `M3SwitchDefaults.IconSize`). The icon only shows on the checked side, unlike Material 3's `Switch`, which can also show one while unchecked. It blurs in and out with the selection; thumb sizes match the iconless variant (16dp unchecked, 24dp checked).

## Interaction and colors

- **Tap and drag**: tap to toggle directly, or hold the thumb and drag horizontally — the thumb tracks the finger, and on release it settles to the side you crossed the midpoint toward or flung at, eased by a Mochi spring, with a light haptic tick when crossing the midpoint. Vertical drags are handed back to the scrolling container.
- **Slide**: when toggled, the thumb speeds up, carries the track slightly past the end, and both spring back softly together. While moving fast it stretches slightly along the way with a touch of blur, and it is a perfect circle once it stops. Reversing mid-flight continues from the current speed. With system animations off, it moves straight to the end.
- **Drag past an end**: the whole switch is pulled along and stretched, with more resistance the further you go, and it springs back on release. The track, thumb and icon deform together, so the gap around the thumb stays even. Leave about 8dp of free space beside it and avoid narrow containers that clip.
- **Press**: the thumb grows, and the same highlight as other M3 controls lights up under the finger and follows it, never reaching outside the track.
- **Colors follow the position**: track, thumb and icon switch to the colors of the other side while the thumb crosses the middle. The unchecked track carries a 2dp `outline` border that fades out toward the checked side. Colors follow the M3 roles; the unchecked thumb defaults to `outline` and automatically falls back to `onSurfaceVariant` in themes where it would blend into the track; the checked and unchecked icons likewise fall back to `primary` and `onSurface` when they would blend into the thumb. Disabled colors follow the M3 alpha rules.
- **Disabled**: the whole control switches to the M3 disabled (gray) palette and stops responding.
- In a `MochiListRow`'s `trailing` slot, pass `null` for `onCheckedChange` and let the row handle clicks.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `checked` | `Boolean` | required | Current switch state |
| `onCheckedChange` | `((Boolean) -> Unit)?` | required | Change callback; `null` shows state only and disables gestures |
| `thumbContent` | `(@Composable () -> Unit)?` | trailing slot | Icon overload only; content inside the thumb, expected monochrome, `null` for no icon |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `colors` | `M3SwitchColors` | `M3SwitchDefaults.colors()` | Track, thumb, border and icon colors per state |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback style for toggling |

## M3SwitchDefaults

| Name | Value | Description |
|---|---|---|
| `TrackWidth` / `TrackHeight` | `52.dp` / `32.dp` | Track size |
| `UncheckedThumbSize` | `16.dp` | Unchecked thumb diameter |
| `CheckedThumbSize` | `24.dp` | Checked thumb diameter |
| `PressedThumbSize` | `28.dp` | Thumb diameter while pressed and checked; `24.dp` when unchecked |
| `StateLayerSize` | `40.dp` | Deprecated; the circular press layer is no longer drawn |
| `TrackOutlineWidth` | `2.dp` | Unchecked track outline width |
| `IconSize` | `16.dp` | Icon size inside the thumb |
| `TouchHeight` | `44.dp` | Minimum touch height for a standalone switch |

## M3Checkbox

A Material 3 18dp square checkbox with G2 continuous corners. On toggle the box squashes down and rebounds on a bouncy Mochi spring (never exceeding its size), while the checkmark draws in from half size on a bouncy spring; unchecking nudges it up briefly, then shrinks it out fast, and the mark blurs in and out as a whole. For single-choice groups use [`MochiRadioButton`](radio-button.md).

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.material3.M3Checkbox

var dontAskAgain by rememberSaveable { mutableStateOf(false) }

M3Checkbox(
    checked = dontAskAgain,
    onCheckedChange = { dontAskAgain = it },
)
```

### M3Checkbox parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `checked` | `Boolean` | required | Current checkbox state |
| `onCheckedChange` | `((Boolean) -> Unit)?` | required | Change callback; `null` only draws, clicks go to the outer container |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | Box, border and checkmark colors per state |

## M3TriStateCheckbox

Represents the selection of a group: an outlined box when nothing is selected, a centered horizontal line for a partial selection, and a checkmark when all are selected. The line and checkmark morph into each other on a bouncy spring, the box squashes and rebounds the same way, and box and border colors stay put.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.ui.state.ToggleableState
import ui.feice.mochi.material3.M3TriStateCheckbox

@Composable
fun SelectAllFiles(total: Int, selected: Int, onSelectAll: (Boolean) -> Unit) {
    val state = when (selected) {
        0 -> ToggleableState.Off
        total -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    M3TriStateCheckbox(
        state = state,
        onClick = { onSelectAll(state != ToggleableState.On) },
        enabled = total > 0,
    )
}
```

### M3TriStateCheckbox parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `ToggleableState` | required | `Off`, `Indeterminate` or `On` |
| `onClick` | `(() -> Unit)?` | required | Caller decides the next selection; `null` only draws the mark |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | Disabled keeps the state and ignores interaction |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | Shared with `M3Checkbox` |

### M3CheckboxDefaults

| Name | Value | Description |
|---|---|---|
| `Size` | `18.dp` | Box side length |
| `CornerRadius` | `2.dp` | Box corner radius (G2 continuous) |
| `StrokeWidth` | `2.dp` | Border and checkmark stroke width |
| `TouchSize` | `44.dp` | Minimum touch area for standalone use |

## M3Slider

The M3 Expressive slider: a 16dp track with rounded ends, a 4×44dp handle, a gap around the handle, and stop indicators at both ends (4dp tick dots when `steps` is set). Tapping the track springs the handle to the touch point with a slight overshoot; dragging from the handle is a relative grab that never jumps, while dragging from the track puts the handle right under the finger; while dragging the handle tracks the finger and stops dead on release instead of coasting past it, stretching slightly with a touch of horizontal blur at speed; dragging past an end pulls the whole track along and it springs back on release. With `steps` set the handle still tracks the finger while dragging and jumps to the nearest tick only on release; the reported value always lands on a tick. While pressed the handle narrows to 2dp and a value bubble pops up above it. With system animations off, everything snaps into place.

A continuous slider gives one haptic tick on reaching either end, and a stepped one ticks on crossing each tick mark. The total height is fixed at 84dp: the bottom 44dp is the handle area and the space above is reserved for the value bubble, so don't add height constraints to it. Accessibility services see an adjustable progress bar and can write a target value straight into it.

<!-- snippet: m3-slider -->
```kotlin
var volume by rememberSaveable { mutableFloatStateOf(0.6f) }

M3Slider(
    value = volume,
    onValueChange = { volume = it },
)
```

### M3Slider parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Float` | required | Current value; one outside `valueRange` is shown clamped into it |
| `onValueChange` | `(Float) -> Unit` | required | Change callback |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | Value range; both ends must be finite |
| `steps` | `Int` | `0` | Tick count inside the range; the value always lands on a tick, the handle tracks the finger while dragging and jumps to the nearest tick on release |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | Called once when a tap (including one on the handle) or drag gesture finishes |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | Track, handle, stop indicator and value bubble colors per state |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback style for crossing tick marks and reaching the ends |

You can also keep the state in `rememberM3SliderState` and call `M3Slider(state)`. The value survives rotation.

## M3RangeSlider

Two handles on the same track for picking a range. The handle closer to the touch point responds; when they overlap or sit within the touch slop of each other the drag direction decides, and a tap takes the nearer one (the start handle when equidistant). Handles block each other and cannot cross, but can touch for an equal-value range, and a spring overshoot rests against the other handle instead of flying past it. Springs, overshoot stretch, the no-coast release and the value bubble behave like `M3Slider`, and each handle stretches and blurs only with its own speed, so the one you are not dragging stays sharp. Accessibility services see two adjustable nodes, one per handle, and a value written into either cannot pass the other.

```kotlin
var priceStart by rememberSaveable { mutableFloatStateOf(20f) }
var priceEnd by rememberSaveable { mutableFloatStateOf(80f) }

M3RangeSlider(
    value = priceStart..priceEnd,
    onValueChange = {
        priceStart = it.start
        priceEnd = it.endInclusive
    },
    valueRange = 0f..100f,
)
```

### M3RangeSlider parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `ClosedFloatingPointRange<Float>` | required | Current range; both ends must be finite, an end outside `valueRange` is shown clamped into it, and reversed ends are swapped |
| `onValueChange` | `(ClosedFloatingPointRange<Float>) -> Unit` | required | Change callback |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | Value range; both ends must be finite |
| `steps` | `Int` | `0` | Tick count inside the range; the value always lands on a tick, the handle tracks the finger while dragging and jumps to the nearest tick on release |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | Called once when a tap (including one on the handle) or drag gesture finishes |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | Shared with `M3Slider` |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback style for crossing tick marks and reaching the ends |

You can also keep the state in `rememberM3RangeSliderState` and call `M3RangeSlider(state)`. The range survives rotation.

### M3SliderDefaults

| Name | Value | Description |
|---|---|---|
| `TrackHeight` | `16.dp` | Track height |
| `HandleWidth` | `4.dp` | Handle width; narrows to `PressedHandleWidth` while pressed |
| `PressedHandleWidth` | `2.dp` | Handle width while pressed |
| `HandleHeight` | `44.dp` | Handle height |
| `HandleGap` | `6.dp` | Gap between the handle and each track segment |
| `TrackInsideCornerRadius` | `2.dp` | Track corner radius on the handle-gap side; outer ends are fully rounded |
| `StopIndicatorSize` | `4.dp` | Diameter of the end stops and step ticks |
| `ValueIndicatorBottomSpace` | `12.dp` | Space between the value bubble's bottom edge and the handle's top edge |
| `ValueIndicatorCornerRadius` | `4.dp` | Value bubble corner radius (G2 continuous) |
| `ValueIndicatorHorizontalPadding` / `ValueIndicatorVerticalPadding` | `8.dp` / `4.dp` | Value bubble text padding |

In `colors()` the stop indicators contrast with the track they sit on: the active side takes the inactive track color and the inactive side takes the active track color. Disabled colors follow the M3 opacity rules, composited over the surface color.
