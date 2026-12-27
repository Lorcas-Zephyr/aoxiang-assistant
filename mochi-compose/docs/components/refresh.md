# Pull to refresh, empty state, and loading

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/refresh.md)

Tell people that something is loading, how far it has got, or that there is nothing to show.

- Pull to refresh: pass `onRefresh` to a page scaffold, or wrap other scrolling content in `MochiPullToRefreshBox`.
- Nothing to show: `MochiEmptyState`.
- Unknown duration: `MochiActivityIndicator`, or the more expressive `MochiMorphIndicator`.
- Known progress: `MochiProgressBar`, `MochiProgressRing`, or the wavy `MochiWavyProgressBar`.

## Pull to refresh

Title scaffolds only need `onRefresh`. For other scrolling content, use `MochiPullToRefreshBox` or combine the parts below.

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiRefreshIndicator
import ui.feice.mochi.basic.mochiRefreshHold
import ui.feice.mochi.basic.rememberMochiRefreshState
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect

val overscroll = rememberMochiOverscrollEffect()
val listState = rememberLazyListState()
val refresh = rememberMochiRefreshState(overscroll, listState) {
    reloadFeed() // suspend; returning ends the refresh
}

Box {
    LazyColumn(
        modifier = Modifier.mochiRefreshHold(refresh),
        state = listState,
        overscrollEffect = overscroll,
    ) {
        items(articles, key = { it.id }) { article ->
            ArticleRow(article)
        }
    }
    MochiRefreshIndicator(
        state = refresh,
        modifier = Modifier.align(Alignment.TopCenter),
    )
}
```

### Gesture and hold mechanics

Pulling downward reveals the 8 capsule spokes clockwise from 12 o'clock according to `pullFraction()` (`0f..1f`), and the indicator fades in between `8dp` and `28dp` of gap.

- **Trigger**: refreshing starts once pulled past `96.dp`, without waiting for release. Flinging to the top doesn't trigger it.
- **While refreshing**: after release, content rests `56.dp` lower and returns when `onRefresh` finishes.
- **Re-arm guard (`16dp`)**: Overscroll offset must recede within `MochiRefreshDefaults.Rearm` (`16.dp`) before another refresh can arm, preventing a second trigger if the finger is still holding when `onRefresh` completes.

### List integration

- **Pass `listState` when refreshing a `LazyColumn`**: otherwise items added at the start stay above the screen, out of sight. Update the data before `onRefresh` returns. If the user has scrolled down, the position is kept.
- **Scrollable content height**: Since Compose 1.7, scroll containers whose content fits inside the viewport do not dispatch overscroll, so a manually wired `LazyColumn` or `Column` must have content taller than its viewport to pull and refresh (Mochi's title scaffolds pad short content by `1px` automatically so short pages bounce and refresh).
- **Indicator position**: align `MochiRefreshIndicator` with the top of the scrolling content. Pass `onRefresh = null` to turn refreshing off. `state.isRefreshing` tells whether it is in progress.

### Parameters and defaults

`rememberMochiRefreshState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `overscroll` | `MochiOverscrollEffect` | Required | Overscroll effect instance shared with the scrolling container |
| `listState` | `LazyListState?` | `null` | Lazy list state; keeps item `0` pinned when a refresh finishes while at the top |
| `onRefresh` | `(suspend () -> Unit)?` | Required | Suspend refresh callback whose return ends the refresh; pass `null` to disable |

`MochiRefreshIndicator` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiRefreshState` | Required | Pull-to-refresh state (exposing `isRefreshing`, `pullFraction()`, `hold()`, and `gap()`) |
| `modifier` | `Modifier` | `Modifier` | Modifier, typically aligned to `Alignment.TopCenter` |
| `color` | `Color` | `MochiProgressDefaults.activityColor()` | Spoke color |

`MochiRefreshState` members:

| Name | Value | Description |
|---|---|---|
| `isRefreshing` | `val isRefreshing: Boolean` | Whether `onRefresh` is currently active |
| `pullFraction()` | `fun pullFraction(): Float` | Downward pull progress in `0f..1f` relative to `MochiRefreshDefaults.Trigger` |
| `hold()` | `fun hold(): Float` | Extra layout height in pixels reserved below the top edge while refreshing or springing back |
| `gap()` | `fun gap(): Float` | Active indicator gap height in pixels (`overscroll.offset.y.coerceAtLeast(0f) + hold()`) |

`Modifier.mochiRefreshHold` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiRefreshState` | Required | Pull-to-refresh state whose `hold()` height shifts content downward during layout placement |

`MochiRefreshDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `Trigger` | `96.dp` | Pull distance required to trigger a refresh |
| `Hold` | `56.dp` | Space reserved by `Modifier.mochiRefreshHold` while refreshing |
| `Rearm` | `16.dp` | Maximum overscroll distance within which the pull must recede before re-arming |
| `IndicatorSize` | `24.dp` | Diameter of `MochiRefreshIndicator` |

## Empty state

A message for when there is nothing to show, such as an empty list, no search results or no connection.

```kotlin
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon

MochiEmptyState(
    title = "No Notes",
    message = "Notes you create appear here.",
    icon = { MochiLucideIcon("file-text", size = 48.dp) },
    action = {
        MochiButton(onClick = { createNote() }, style = MochiButtonStyle.Tonal) {
            Text("New Note")
        }
    },
)
```

- **Centered layout**: Centers `icon`, `title` (`22sp` Bold, `28sp` line height, `onSurface`), `message` (`subhead`, `onSurfaceVariant`), and optional `action` horizontally with `32dp` horizontal and `24dp` vertical outer padding.
- **Icon tint and sizing**: Places `icon` inside a centered `MochiEmptyStateDefaults.IconSize` (`56.dp`) box with `onSurfaceVariant` provided through `LocalContentColor`.
- **Entrance transition**: Fades and unblurs in on initial composition via `MochiBlurVisibility`.

### Parameters and defaults

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Primary heading text |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the container |
| `message` | `String?` | `null` | Supporting description below the title |
| `icon` | `(@Composable () -> Unit)?` | `null` | Top icon slot (sized to `MochiEmptyStateDefaults.IconSize`, `56.dp`) |
| `action` | `(@Composable () -> Unit)?` | `null` | Bottom action slot, typically holding a `MochiButton` |

`MochiEmptyStateDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `IconSize` | `56.dp` | Centered container size for the `icon` slot |

## Loading and progress indicators

### Activity indicator (MochiActivityIndicator)

A spinner for waits of unknown length. It stays still with reduced motion, and screen readers announce that something is loading.

```kotlin
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.theme.MochiTheme

MochiActivityIndicator()
MochiActivityIndicator(size = 28.dp, color = MochiTheme.colorScheme.primary)
```

To show an inline loading spinner at the trailing edge of a single grouped list row, pass `loading = true` to `MochiListRow` (see [List](list.md)).

### Progress bar and progress ring (MochiProgressBar, MochiProgressRing)

- **`MochiProgressBar`**: Fills the available width and defaults to `6.dp` tall.
  - With `progress` (`0f..1f`), it shows actual progress and moves smoothly when it changes.
  - Call `MochiProgressBar()` when the total is unknown. A rounded segment sweeps in the reading direction and stays centered under reduced motion. Accessibility services receive an indeterminate progress value.
- **`MochiProgressRing`**: Circular progress indicator with rounded stroke caps (`28.dp` diameter and `3.dp` stroke width by default):
  - **Determinate** (`progress: Float` in `0f..1f`): Grows clockwise from 12 o'clock with a spring transition; place a stop square or percentage readout in `content`.
  - **Indeterminate** (`progress = null`): Spins a `90°` quarter-turn arc continuously on a `900ms` cycle, matching waiting or connecting states (parking statically at the top under reduced motion).
  - **Open arc** (`sweep < 360f`): Centers the gap at the bottom and constrains both track and progress to `sweep` degrees.

Both components default their track alpha to `30%` of the active progress color (`MochiProgressDefaults.TrackAlpha`).

```kotlin
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

MochiProgressBar() // Waiting for the file size
MochiProgressBar(progress = 0.68f)

MochiProgressRing(progress = null) // Indeterminate waiting state
MochiProgressRing(progress = downloadProgress, size = 56.dp, strokeWidth = 6.dp) {
    Text("${(downloadProgress * 100).roundToInt()}%", style = MochiTheme.textStyles.footnote)
}
```

For download progress inside a button, use the [download button](button.md). For battery or capacity, use [gauges](badge.md).

### Wavy progress indicators (MochiWavyProgressBar, MochiWavyProgressRing)

Linear and circular sine-wave progress indicators for media playback, transcoding, and long-running transfers. A moving wave means work is running; a flat line or arc means it is paused or complete:

- **`MochiWavyProgressBar`** follows the reading direction, including RTL. Defaults are a `4.dp` stroke, `3.dp` amplitude and `24.dp` wavelength. Both ends taper to the centerline, with a `6.dp` gap between rounded caps. With `progress = null`, the wave sweeps across the track. Between sweeps, the track spans the full width.
- **`MochiWavyProgressRing`** advances clockwise from 12 o’clock. Defaults are a `48.dp` diameter, `4.dp` stroke, `2.2.dp` amplitude and `8` waves per revolution. Use the center `content` slot for a percentage with `MochiCounterText`. With `progress = null`, the arc expands and contracts as it rotates.
- With `active = false`, or once complete, the wave flattens. It also stops when the window loses focus or motion is reduced.

```kotlin
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.MochiWavyProgressRing
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.theme.MochiTheme

MochiWavyProgressBar(progress = transcodeProgress, active = isRunning)
MochiWavyProgressBar(progress = null, active = isRunning) // Indeterminate wavy bar

MochiWavyProgressRing(progress = transcodeProgress, active = isRunning) {
    MochiCounterText(
        value = (transcodeProgress * 100f).roundToInt().toLong(),
        style = MochiTheme.textStyles.footnote,
        format = { "$it%" },
    )
}
```

### Skeleton placeholder (MochiSkeleton)

Shows a placeholder the size of the real content. While `loading` is `true`, `content` is hidden behind it. When it becomes `false`, the real content fades in without moving the layout.

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSkeleton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiTheme

Row(verticalAlignment = Alignment.CenterVertically) {
    MochiSkeleton(loading = isLoading, shape = MochiCapsule) {
        Box(Modifier.size(40.dp).background(MochiTheme.colorScheme.primaryContainer, MochiCapsule))
    }
    Spacer(Modifier.width(12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MochiSkeleton(loading = isLoading) {
            Text(user?.name ?: "Placeholder Name", style = MochiTheme.textStyles.body)
        }
        MochiSkeleton(loading = isLoading) {
            Text(user?.bio ?: "Representative placeholder biography line", style = MochiTheme.textStyles.footnote)
        }
    }
}
```

- **Sizing dynamic text**: When final text is unknown during loading, pass sample text of similar length inside `content` to size the placeholder (it stays invisible until `loading` becomes `false`); pass `shape = MochiCapsule` for circular avatars or pill-shaped text lines.
- **Coordinating with navigation**: Pair with `rememberMochiNavSettled()` (`ui.feice.mochi.navigation`) to defer heavy data loads until push transitions finish settling.

### Parameters and defaults

`MochiActivityIndicator` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the canvas |
| `size` | `Dp` | `20.dp` | Overall width and height of the spinner |
| `color` | `Color` | `MochiProgressDefaults.activityColor()` | Base spoke color (multiplies alpha by `0.3..1.0` while spinning, or `0.55` in static `reveal` mode) |
| `reveal` | `(() -> Float)?` | `null` | When non-`null`, stops rotation and statically reveals spokes clockwise from 12 o'clock by fraction (`0f..1f`) |

`MochiProgressBar` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `Float` | Required for determinate progress | Clamped to `0f..1f`. Omit this argument to use the indeterminate overload |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the bar |
| `color` | `Color` | `MochiTheme.colorScheme.primary` | Active fill color |
| `trackColor` | `Color` | `color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha)` | Background track color |
| `height` | `Dp` | `MochiProgressDefaults.BarHeight` | Bar height |

`MochiProgressRing` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `Float?` | Required | Determinate progress in `0f..1f`, or `null` for continuous indeterminate rotation |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the ring box |
| `size` | `Dp` | `MochiProgressDefaults.RingSize` | Outer diameter of the ring |
| `strokeWidth` | `Dp` | `MochiProgressDefaults.RingStrokeWidth` | Arc stroke width |
| `color` | `Color` | `MochiTheme.colorScheme.primary` | Active arc color |
| `trackColor` | `Color` | `color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha)` | Track arc color |
| `sweep` | `Float` | `360f` | Total arc sweep in degrees; values below `360f` leave a centered opening at the bottom |
| `content` | `(@Composable () -> Unit)?` | `null` | Optional composable centered inside the ring |

`MochiSkeleton` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `loading` | `Boolean` | Required | Draws the sweeping placeholder while `true`; crossfades to `content` when `false` |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the wrapper |
| `shape` | `Shape` | `MochiRoundedRectangle(8.dp)` | Outline shape of the placeholder block |
| `color` | `Color` | `MochiDefaults.fill()` | Base fill color of the placeholder block |
| `content` | `@Composable () -> Unit` | Required | Real or representative-sized composable measured to size the placeholder |

`MochiProgressDefaults` constants and functions:

| Name | Value | Description |
|---|---|---|
| `TrackAlpha` | `0.3f` | Default track alpha multiplier relative to the active progress color for bars and rings |
| `BarHeight` | `6.dp` | Height of the linear bar |
| `RingSize` | `28.dp` | Outer diameter of the ring |
| `RingStrokeWidth` | `3.dp` | Ring stroke width |
| `activityColor()` | `Black 60%` in light / `White 80%` in dark | Default spoke color for `MochiActivityIndicator` and `MochiRefreshIndicator` |

`MochiWavyProgressBar` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `Float?` | Required | Determinate progress in `0f..1f`, or `null` for an indeterminate sweeping wave |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer bar container |
| `active` | `Boolean` | `true` | Keeps waves animating while `true`; flattens the wave and freezes phase when `false` |
| `color` | `Color` | `MochiTheme.colorScheme.primary` | Active wave stroke color |
| `trackColor` | `Color` | `color.copy(alpha = MochiProgressDefaults.TrackAlpha)` | Remaining straight track stroke color |
| `strokeWidth` | `Dp` | `MochiWavyProgressDefaults.LinearStrokeWidth` | Rounded stroke width for both wave and track |
| `amplitude` | `Dp` | `MochiWavyProgressDefaults.LinearAmplitude` | Peak wave displacement above and below the centerline |
| `wavelength` | `Dp` | `MochiWavyProgressDefaults.LinearWavelength` | Spatial distance between consecutive wave crests |
| `gap` | `Dp` | `MochiWavyProgressDefaults.TrackGap` | Clear gap between the active rounded cap and the remaining track cap |

`MochiWavyProgressRing` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `Float?` | Required | Determinate progress in `0f..1f`, or `null` for continuous indeterminate rotation |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer ring box |
| `active` | `Boolean` | `true` | Keeps radial waves animating while `true`; flattens into a plain arc and freezes phase when `false` |
| `size` | `Dp` | `MochiWavyProgressDefaults.RingSize` | Overall outer diameter of the ring |
| `strokeWidth` | `Dp` | `MochiWavyProgressDefaults.RingStrokeWidth` | Rounded stroke width for both active wave and track arc |
| `amplitude` | `Dp` | `MochiWavyProgressDefaults.RingAmplitude` | Peak radial displacement inside and outside the base circle |
| `waves` | `Int` | `MochiWavyProgressDefaults.RingWaves` | Number of complete sine waves around a full `360°` revolution |
| `color` | `Color` | `MochiTheme.colorScheme.primary` | Active wavy arc color |
| `trackColor` | `Color` | `color.copy(alpha = MochiProgressDefaults.TrackAlpha)` | Background circular track color |
| `content` | `(@Composable () -> Unit)?` | `null` | Optional composable centered inside the ring |

`MochiWavyProgressDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `LinearStrokeWidth` | `4.dp` | Default stroke width for `MochiWavyProgressBar` |
| `LinearAmplitude` | `3.dp` | Default wave amplitude for `MochiWavyProgressBar` |
| `LinearWavelength` | `24.dp` | Default wavelength for `MochiWavyProgressBar` |
| `TrackGap` | `6.dp` | Default clear gap between the active wave and remaining track |
| `RingSize` | `48.dp` | Default outer diameter for `MochiWavyProgressRing` |
| `RingStrokeWidth` | `4.dp` | Default stroke width for `MochiWavyProgressRing` |
| `RingAmplitude` | `2.2.dp` | Default radial wave amplitude for `MochiWavyProgressRing` |
| `RingWaves` | `8` | Default complete wave count around `360°` for `MochiWavyProgressRing` |
| `PhasePeriodMillis` | `1100` | Duration in milliseconds for one full `2π` wave phase cycle |
