# MochiIntensitySlider

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/intensity-slider.md)

A slider for strength, such as reasoning effort or effect intensity, where further right means stronger. A flowing light appears near the maximum. It can be continuous or split into steps.

For ordinary values such as volume or brightness, use a [slider](slider.md).

## Usage

```kotlin
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiIntensitySlider
import ui.feice.mochi.icons.MochiLucideIcon

// Continuous slider with end icons and default 0.5 detent
var power by remember { mutableFloatStateOf(0.5f) }
MochiIntensitySlider(
    value = power,
    onValueChange = { power = it },
    startIcon = { tint -> MochiLucideIcon("sparkles", size = 18.dp, tint = tint) },
    endIcon = { tint -> MochiLucideIcon("zap", size = 18.dp, tint = tint) },
)

// Stepped slider: 5 stops where value = stopIndex / 4f
var level by remember { mutableIntStateOf(1) }
MochiIntensitySlider(
    value = level / 4f,
    onValueChange = { level = (it * 4).roundToInt() },
    stops = 5,
)
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Float` | Required | Current value in `0f..1f`; lands on `i / (stops - 1f)` when stepped |
| `onValueChange` | `(Float) -> Unit` | Required | Callback invoked immediately on tap and throughout dragging |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer row |
| `enabled` | `Boolean` | `true` | Whether the slider is interactive; lowers alpha to `0.4f` and halts the high-value animation loop when `false` |
| `stops` | `Int` | `0` | Number of discrete stops; `0` means continuous, `>= 2` divides the range into `stops` positions including both ends |
| `detent` | `Float?` | `0.5f` | Tick mark and magnetic snap point in continuous mode; pass `null` to disable |
| `colors` | `MochiIntensitySliderColors` | `MochiIntensitySliderDefaults.colors()` | Track, inner border, low-value fill, high-value blue/purple gradient, thumb, tick, and icon colors |
| `startIcon` | `(@Composable (Color) -> Unit)?` | `null` | Leading icon slot receiving `colors.icon` as its suggested tint |
| `endIcon` | `(@Composable (Color) -> Unit)?` | `null` | Trailing icon slot receiving `colors.icon` as its suggested tint |

## Defaults

`MochiIntensitySliderDefaults` defines the following metrics and thresholds:

| Name | Value | Description |
|---|---|---|
| `Height` | `32.dp` | Overall height (reserves vertical room for thumb shadow and press scale) |
| `TrackHeight` | `24.dp` | Capsule track height |
| `ThumbSize` | `28.dp` | Circular thumb diameter (extends `2dp` above and below the track) |
| `ThumbInset` | `13.dp` | Distance from the thumb center to either track end at `0f` and `1f` |
| `TickSize` | `4.dp` | Tick dot diameter |
| `IconSpacing` | `12.dp` | Horizontal gap between `startIcon` / `endIcon` and the track |
| `HighFrom` | `0.5f` | Value threshold above which high-intensity visual effects begin fading in |
| `colors(...)` | `MochiIntensitySliderColors` | Creates an intensity slider color set |

### MochiIntensitySliderColors

Obtain an instance via `MochiIntensitySliderDefaults.colors(...)`:

| Name | Default | Description |
|---|---|---|
| `track` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.1f)` | Resting capsule track fill color |
| `trackBorder` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.06f)` | `0.5.dp` inner border stroke around the track |
| `fill` | `MochiTheme.colorScheme.primary` | Low-intensity filled track segment color |
| `highBlue` | `Color(0xFF339CFF)` | Blue stop of the high-intensity flowing gradient and burst particles |
| `highPurple` | `Color(0xFF924FF7)` (light) / `Color(0xFFAD7BF9)` (dark) | Purple stop of the high-intensity flowing gradient and max-value burst particles |
| `thumb` | `Color.White` | `28.dp` circular thumb fill color at rest |
| `thumbBorder` | `Color.Black.copy(alpha = 0.15f)` (light) / `Color.Black.copy(alpha = 0.2f)` (dark) | `0.5.dp` border stroke around the thumb |
| `tickOn` | `Color.White.copy(alpha = 0.3f)` | Passed stop or detent dot color |
| `tickOff` | `MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)` | Upcoming stop or detent dot color |
| `icon` | `MochiTheme.colorScheme.onSurfaceVariant` | Suggested tint passed to `startIcon` and `endIcon` |

`highBlue` and `highPurple` use dedicated intensity colors independent of the theme brand color; override them via `MochiIntensitySliderDefaults.colors(highBlue = ..., highPurple = ...)`.

## Appearance

- With steps, each level has a dot. In continuous mode, only the `detent` position has one.

## High-intensity visual effects

Above `MochiIntensitySliderDefaults.HighFrom` (`0.5f`), high-intensity effects ramp up continuously via `smoothstep(0.5f, 1f, value)` (an extension over Codex, which shows them only on its top tier):

- **Flowing blue-purple field**: Twelve Gaussian color lobes drift at independent frequencies with subtle animated grain, composited with W3C `luminosity` blending over a horizontal blue-to-purple base gradient. Crossing `0.5f` upward reveals the field from right to left over `2s` with a feathered edge.
- **Drifting stars and tick fade-out**: Fourteen glowing white particles drift slowly across the filled segment, lighting up progressively as the value approaches `1f`, while track ticks fade out and scale down to `0.75×`.
- **Max-value particle burst**: Reaching `1f` emits a `0.62s` radial burst of sixteen blue-purple particles from the thumb center.

## Animation lifecycle and fallbacks

- The light effect plays only while the value is above `0.5f` and the slider is enabled and visible, so it uses no power otherwise.
- **Reduced motion**: When reduced motion is active (`mochiReduceMotion()`, including `LocalMochiReduceMotion`, system accessibility reduced motion, or zero animator duration scale), the high-value gradient renders statically at frame `0` and skips the frame loop, reveal sweep, and particle burst.
- Skiko uses SkSL for the animated field. AndroidX defaults to AGSL on API 33+. On API 23–32, the field uses GLSL when OpenGL ES 3 is available and `MochiGraphics.glslEnabled` is true. Otherwise it uses a static blue-purple gradient. The drifting stars and particle burst remain visible on both paths.

## Interaction and accessibility

- **Tap and drag**: Uses `MochiMotionTokens.Control` for taps, external updates, and step changes, retaining velocity across rapid updates. Continuous dragging tracks the finger directly. The thumb grows to `32/28` on `PressDown` and springs back on `PressRelease`.
- **Detent snapping and haptics**: Continuous sliders play a tick haptic when crossing `detent` or hitting `0f` / `1f`, and snap magnetically within `2.5%` of `detent`. Stepped sliders play a tick haptic on every stop change.
- **Accessibility**: Publishes `0f..1f` progress-bar semantics with `setProgress` support, reporting `stops - 2` interior steps when stepped.
