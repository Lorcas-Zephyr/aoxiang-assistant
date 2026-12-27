# Symbol Effects

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/symbol-effects.md)

Animate icons to respond to an action or show a state.

- Bounce after favoriting, wiggle on a new message: `Modifier.mochiSymbolEffect` with `trigger`, which plays once.
- Keep playing while recording or syncing: `Modifier.mochiSymbolEffect` with `isActive`.
- Transition when the icon changes, appears or disappears: `MochiSymbol`.
- Icons that light up layer by layer, such as signal strength: `MochiVariableColorSymbol`.

Use continuous effects only for real states, not as decoration.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import ui.feice.mochi.effect.symbol.MochiSymbol
import ui.feice.mochi.effect.symbol.MochiSymbolEffect
import ui.feice.mochi.effect.symbol.MochiSymbolReplaceStyle
import ui.feice.mochi.effect.symbol.mochiSymbolEffect
import ui.feice.mochi.icons.rememberMochiLucideIcon

var unreadCount by remember { mutableIntStateOf(0) }
var isRecording by remember { mutableStateOf(false) }
var muted by remember { mutableStateOf(false) }

// 1. Discrete trigger: wiggle around the top of the bell once per trigger change (skipped on initial composition)
val bell = rememberMochiLucideIcon("bell")
if (bell != null) {
    MochiSymbol(
        imageVector = bell,
        contentDescription = "Notifications",
        modifier = Modifier.mochiSymbolEffect(
            effect = MochiSymbolEffect.Wiggle(),
            trigger = unreadCount.takeIf { it > 0 },
            transformOrigin = TransformOrigin(0.5f, 0.1f),
        ),
    )
}

// 2. Indefinite state: breathe with alpha pulse only while recording is active, settling smoothly when stopped
val mic = rememberMochiLucideIcon("mic")
if (mic != null) {
    MochiSymbol(
        imageVector = mic,
        contentDescription = "Recording",
        modifier = Modifier.mochiSymbolEffect(
            effect = MochiSymbolEffect.Breathe(pulse = true),
            isActive = isRecording,
        ),
    )
}

// 3. In-place replace and fixed-slot visibility
val speaker = rememberMochiLucideIcon(if (muted) "volume-x" else "volume-2")
if (speaker != null) {
    MochiSymbol(
        imageVector = speaker,
        contentDescription = if (muted) "Muted" else "Sound On",
        replace = MochiSymbolReplaceStyle.DownUp,
    )
}
```

Layered variable color (`MochiVariableColorSymbol`):

```kotlin
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.ui.graphics.vector.ImageVector
import ui.feice.mochi.effect.symbol.MochiVariableColorStyle
import ui.feice.mochi.effect.symbol.MochiVariableColorSymbol

MochiVariableColorSymbol(
    layers = wifiLayers, // Ordered list of ImageVectors sharing identical dimensions and viewport
    contentDescription = "Wi-Fi Signal",
    value = signalStrength,
    isActive = isSearching,
    style = MochiVariableColorStyle(cumulative = true, reversing = true),
)
```

## Effects and Transitions

### `MochiSymbolEffect` overview

| Effect | Discrete Mode (`trigger`) | Indefinite Mode (`isActive`) |
|---|---|---|
| `Bounce(direction: MochiSymbolBounceDirection = Up)` | `Up` squashes slightly, rebounds past `1f` with upward lift, and settles; `Down` presses downward and rebounds on an underdamped spring. | Not applicable (implements `MochiDiscreteSymbolEffect` only). |
| `Wiggle(direction: MochiSymbolWiggleDirection = Clockwise)` | Oscillates through two decaying cycles along `Left`, `Right`, `Forward`, `Backward`, `Up`, or `Down` translation, or `Clockwise` / `CounterClockwise` rotation; `Forward` and `Backward` mirror automatically in RTL layouts. | Not applicable (implements `MochiDiscreteSymbolEffect` only). |
| `Rotate(direction: MochiSymbolRotateDirection = Clockwise)` | Rotates once and stops | Keeps rotating. When turned off, it finishes the current turn |
| `Scale(direction: MochiSymbolScaleDirection = Up)` | Grows or shrinks, then returns | Stays larger or smaller until turned off |
| `Pulse` | Dips alpha along a cosine curve down to `PulseMinAlpha` and back once. | Cycles opacity while `isActive = true` and returns to full opacity when deactivated. |
| `Breathe(pulse: Boolean = false)` | Slowly scales up to `BreatheScale` and back once; with `pulse = true`, alpha also dips to `BreatheMinAlpha`. | Cycles breathing while `isActive = true` and returns to rest when deactivated. |

- **Rapid re-trigger coalescing**: If `trigger` changes again while a discrete effect is playing, playback restarts immediately when the current cycle is within `2%` of rest; otherwise one more run of `options.repeatCount` cycles is queued after the current cycle finishes. Playback never snaps back mid-air, and rapid taps do not build up a queue.
- **Functional state semantics**: Indefinite effects (`MochiIndefiniteSymbolEffect`) indicate an ongoing operation (such as voice recording, cloud sync, or indexing). Do not leave them on permanently as decoration. Switching to a different `MochiIndefiniteSymbolEffect` while `isActive = true` continues from the current scale or envelope.
- **Keeping the space when hidden**: `MochiSymbol` keeps its space, so nothing around it moves. `MochiSymbolVisibility` gives the space up and neighbors move in.
- **Replace styles (`MochiSymbolReplaceStyle`)**: `DownUp` (default: outgoing shrinks and blurs out while incoming grows in), `UpUp` (outgoing enlarges and fades out while incoming grows in), `OffUp` (outgoing snaps off immediately while incoming grows in), and `Magic` (delegates to `MochiMorphIcon` for contour-paired stroke morphing).
- **Reduced motion**: bounces and rotations become a slight change in opacity, and icons switch without animation. `MochiVariableColorSymbol` is unchanged.

## Parameters

### `Modifier.mochiSymbolEffect` (discrete)

| Parameter | Type | Default | Description |
|---|---|---|---|
| `effect` | `MochiDiscreteSymbolEffect` | Required | Discrete symbol effect to play (`Bounce`, `Wiggle`, `Rotate`, `Scale`, `Pulse`, or `Breathe`). |
| `trigger` | `Any?` | Required | Plays once whenever this value changes to a new non-`null`, non-`false` value; initial composition does not play. |
| `options` | `MochiSymbolEffectOptions` | `MochiSymbolEffectOptions.Default` | Cycle repeat count per trigger and playback speed multiplier. |
| `transformOrigin` | `TransformOrigin` | `TransformOrigin.Center` | Pivot for scale and rotation transforms (for example `TransformOrigin(0.5f, 0.1f)` to swing a bell from its top). |

### `Modifier.mochiSymbolEffect` (indefinite)

| Parameter | Type | Default | Description |
|---|---|---|---|
| `effect` | `MochiIndefiniteSymbolEffect` | Required | Indefinite state effect to run (`Rotate`, `Scale`, `Pulse`, or `Breathe`). |
| `isActive` | `Boolean` | Required | Runs while `true` and settles back to rest from the current progress when `false`; pass named `isActive =` for dual-mode effects. |
| `options` | `MochiSymbolEffectOptions` | `MochiSymbolEffectOptions.Default` | Playback options (indefinite effects apply `speed` and ignore `repeatCount`). |
| `transformOrigin` | `TransformOrigin` | `TransformOrigin.Center` | Pivot for scale and rotation transforms. |

### `MochiSymbolEffectOptions`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `repeatCount` | `Int` | `1` | Number of consecutive cycles played per discrete trigger (coerced to at least `1`); ignored by indefinite effects. |
| `speed` | `Float` | `1f` | Playback speed multiplier (for example `2f` halves cycle duration while preserving amplitude). |

### `MochiSymbol`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `imageVector` | `ImageVector` | Required | Vector glyph to render; transitions in place via `replace` when changed. |
| `contentDescription` | `String?` | Required | Accessibility label for screen readers; pass `null` when decorative or labeled by adjacent text. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer symbol box (attach `mochiSymbolEffect` here). |
| `tint` | `Color` | `LocalContentColor.current` | Tint color; pass `Color.Unspecified` to preserve intrinsic vector colors. |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | Side length of both the rendered vector and the reserved layout slot. |
| `visible` | `Boolean` | `true` | Controls symbol visibility while retaining the fixed `size` layout slot. |
| `replace` | `MochiSymbolReplaceStyle` | `MochiSymbolReplaceStyle.DownUp` | In-place transition style used when `imageVector` changes. |
| `appear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Up` | Incoming scale direction when `visible` becomes `true` (`Up` grows from small, `Down` shrinks from large). |
| `disappear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Down` | Outgoing scale direction when `visible` becomes `false` (`Down` shrinks out, `Up` enlarges out). |

### `MochiSymbolVisibility`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `visible` | `Boolean` | Required | Whether `content` is visible; occupied layout size interpolates between `0` and content bounds. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the visibility container. |
| `appear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Up` | Scale direction used when appearing. |
| `disappear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Down` | Scale direction used when disappearing. |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | Reference symbol size used to compute the hidden blur radius (`size * BlurFraction`). |
| `content` | `@Composable () -> Unit` | Required | Composable slot animated in and out. |

### `MochiVariableColorSymbol` and `MochiVariableColorStyle`

`MochiVariableColorSymbol` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `layers` | `ImmutableList<ImageVector>` | Required | Ordered vector layers drawn stacked in the same viewport coordinate space. |
| `contentDescription` | `String?` | Required | Accessibility label for screen readers; pass `null` when decorative. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the symbol canvas. |
| `tint` | `Color` | `LocalContentColor.current` | Uniform tint applied to all layers; pass `Color.Unspecified` to keep intrinsic colors. |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | Width and height of the symbol canvas. |
| `value` | `Float` | `1f` | Resting strength (`0f..1f`); layer `i` stays lit at rest when `value > i.toFloat() / layers.size`. |
| `trigger` | `Any?` | `null` | Plays the variable-color sequence when changed to a new non-`null`, non-`false` value (ignored on initial composition and while `isActive = true`). |
| `isActive` | `Boolean` | `false` | Cycles variable color while `true` and blends back to `value` when `false`. |
| `style` | `MochiVariableColorStyle` | `MochiVariableColorStyle()` | Configures iterative vs. cumulative fill, reversing, and inactive layer visibility. |
| `options` | `MochiSymbolEffectOptions` | `MochiSymbolEffectOptions.Default` | Repeat count per discrete trigger and playback speed multiplier. |

`MochiVariableColorStyle` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `cumulative` | `Boolean` | `false` | `false` lights one moving layer at a time (iterative); `true` progressively fills layers and holds them lit (cumulative). |
| `reversing` | `Boolean` | `false` | Reverses back down from the last layer to the first when `true`; resets after reaching the end when `false`. |
| `hideInactiveLayers` | `Boolean` | `false` | Hides unlit layers completely (`0f` alpha) when `true`; dims them to `InactiveAlpha` when `false`. |

### `MochiSymbolDefaults` transition factories

To use the same animations in `MochiBlurVisibility` or `MochiBlurCrossfade`, use `MochiSymbolDefaults.visibilityTransition(...)` and `replaceTransition(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `appear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Up` | `visibilityTransition` parameter: incoming scale direction. |
| `disappear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Down` | `visibilityTransition` parameter: outgoing scale direction. |
| `style` | `MochiSymbolReplaceStyle` | `MochiSymbolReplaceStyle.DownUp` | `replaceTransition` parameter: replace style (`Magic` returns the `DownUp` blur spec). |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | Reference symbol size used to compute peak blur radius. |

## Defaults

### `MochiSymbolEffectDefaults`

| Name | Value | Description |
|---|---|---|
| `BounceUpSquash` | `0.88f` | Initial pre-jump squash scale for `Bounce(Up)`. |
| `BounceUpPeak` | `1.1f` | Peak rebound scale for `Bounce(Up)`. |
| `BounceLift` | `0.5f` | Upward vertical translation factor per unit of scale above `1f` during `Bounce(Up)`. |
| `BounceDownDepth` | `0.8f` | Minimum compressed scale reached during `Bounce(Down)`. |
| `BounceSink` | `0.25f` | Downward vertical translation factor per unit of scale below `1f` during `Bounce(Down)`. |
| `WiggleDurationMillis` | `700` | Total duration of two decaying oscillation cycles in `Wiggle` (ms). |
| `WiggleOffset` | `0.12f` | First-peak translational offset in `Wiggle` as a fraction of content width or height. |
| `WiggleAngle` | `15f` | First-peak rotational angle in `Wiggle` (degrees). |
| `RotateResponseMillis` | `700` | How fast one turn is, in milliseconds |
| `RotatePeriodMillis` | `1000` | Duration of one constant-speed revolution for indefinite `Rotate` (ms). |
| `ScaleUp` | `1.2f` | Target scale for `Scale(Up)`. |
| `ScaleDown` | `0.8f` | Target scale for `Scale(Down)`. |
| `PulseMinAlpha` | `0.35f` | Minimum trough opacity reached during `Pulse`. |
| `PulsePeriodMillis` | `1000` | Duration of one opacity cycle in `Pulse` (ms). |
| `BreatheScale` | `1.08f` | Peak scale reached during `Breathe`. |
| `BreatheMinAlpha` | `0.55f` | Minimum trough opacity reached during `Breathe(pulse = true)`. |
| `BreathePeriodMillis` | `1600` | Duration of one breathing cycle in `Breathe` (ms). |
| `ReducedDip` | `0.45f` | Maximum opacity dip applied to discrete effects under reduced motion. |
| `ReducedDipMillis` | `300` | Total duration of the reduced-motion discrete opacity dip (ms). |

### `MochiSymbolDefaults` and `MochiVariableColorDefaults`

| Name | Value | Description |
|---|---|---|
| `MochiSymbolDefaults.Size` | `24.dp` | Default side length for `MochiSymbol`, `MochiSymbolVisibility`, and `MochiVariableColorSymbol`. |
| `MochiSymbolDefaults.BlurFraction` | `0.2f` | Peak blur radius when fully hidden as a fraction of `size` (`4.8.dp` for a `24.dp` symbol). |
| `MochiSymbolDefaults.SmallScale` | `0.5f` | Endpoint scale when growing in from small or shrinking out. |
| `MochiSymbolDefaults.LargeScale` | `1.35f` | Endpoint scale when shrinking in from large or enlarging out (including `UpUp` replace). |
| `MochiSymbolDefaults.ReplaceScale` | `0.6f` | Endpoint scale for incoming replace glyphs (and outgoing glyphs in `DownUp`). |
| `MochiVariableColorDefaults.StepMillis` | `200` | Base step duration per layer in variable-color animations (ms). |
| `MochiVariableColorDefaults.InactiveAlpha` | `0.3f` | Resting opacity of unlit layers when `hideInactiveLayers = false`. |
