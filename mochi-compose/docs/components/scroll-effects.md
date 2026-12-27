# Scroll Indicator, Scroll Transition, Stretchy Header, and Velocity Blur

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/scroll-effects.md)

Effects for scrolling content. Each works on its own:

- `Modifier.mochiScrollIndicator`: a scroll bar that can be dragged.
- `Modifier.mochiScrollTransition`: items shrink or fade as they enter and leave the screen.
- `MochiStretchyHeader`: a large image at the top that grows when pulled down.
- `Modifier.mochiVelocityBlur`: blur while scrolling fast.

With reduced motion, these animations turn off and scrolling still works as usual.

## Scroll Indicator

`Modifier.mochiScrollIndicator` works with `LazyColumn`, grids, pagers and ordinary scrolling content. With `verticalScroll`, put it before that modifier, or the bar moves away with the content:

```kotlin
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.mochiScrollIndicator

val listState = rememberLazyListState()
val overscroll = rememberMochiOverscrollEffect()

LazyColumn(
    modifier = Modifier.mochiScrollIndicator(
        state = listState,
        insets = PaddingValues(top = 56.dp, bottom = 24.dp),
        overscroll = overscroll,
    ),
    state = listState,
    overscrollEffect = overscroll,
) {
    items(items) { item ->
        RowContent(item)
    }
}
```

### Rendering and scrub mechanics

- **Hides itself**: appears while scrolling and disappears after a second. It isn't shown when everything fits.
- **Shrinks at the ends**: pass the `overscroll` shared with the scrolling content, and the bar gets shorter when pulled past the end.
- **Draggable**: with `draggable = true`, hold the bar briefly and drag it, which helps in very long lists. Taps elsewhere are not affected.

### Parameters and defaults

General `Modifier.mochiScrollIndicator` overload parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `ScrollableState` | Required | Target scrollable state (`LazyListState`, `LazyGridState`, `LazyStaggeredGridState`, `PagerState`, `ScrollState`, or custom) |
| `orientation` | `Orientation` | `Orientation.Vertical` | Scroll axis (inferred automatically by the typed convenience overloads) |
| `spec` | `MochiScrollIndicatorSpec` | `MochiScrollIndicatorSpec.Default` | Geometry, insets, timing, and direct-manipulation configuration |
| `reverseScrolling` | `Boolean?` | `null` | Whether positive scroll deltas move toward the start; inferred from `reverseLayout` when `null` |
| `overscroll` | `(() -> Float)?` | `null` | Custom overscroll translation in px; reads `MochiOverscrollEffect.offset` automatically when `null` |
| `overscrollEffect` | `OverscrollEffect?` | `null` | Shared overscroll effect enabling rubber-band stretch when dragging the thumb past either end |
| `onDraggingChanged` | `(Boolean) -> Unit` | `{}` | Callback invoked when long-press thumb dragging starts or finishes |

Convenience overloads (`ScrollState` / `LazyListState` / `LazyGridState` / `LazyStaggeredGridState` / `PagerState`) parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | Typed scroll state | Required | Scroll state of the target container |
| `vertical` | `Boolean` | `true` | `ScrollState` overload only: `true` for vertical scroll, `false` for horizontal scroll |
| `insets` | `PaddingValues` | `PaddingValues()` | Additional track insets added on top of the default `3.dp` clearance to clear floating bars and safe areas |
| `overscroll` | `MochiOverscrollEffect?` | `null` | Overscroll effect shared with the scroll container |
| `interactive` | `Boolean` | `true` | Enables long-press thumb grabbing and direct drag scrubbing |
| `color` | `Color` | `Color.Unspecified` | Thumb color; defaults to `MochiTheme.colorScheme.onSurface` multiplied by `Alpha` when `Color.Unspecified` |

`MochiScrollIndicatorSpec` properties (`MochiScrollIndicatorSpec.Default` uses all default values):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `shape` | `Shape` | `MochiScrollIndicatorDefaults.Shape` | Thumb outline shape (`MochiCapsule` capsule by default) |
| `color` | `Color` | `Color.Unspecified` | Thumb color; resolves to `MochiTheme.colorScheme.onSurface` at `MochiScrollIndicatorDefaults.Alpha` when `Color.Unspecified` |
| `thickness` | `Dp` | `MochiScrollIndicatorDefaults.Thickness` | Resting thumb thickness during normal scrolling |
| `expandedThickness` | `Dp` | `MochiScrollIndicatorDefaults.ExpandedThickness` | Expanded thumb thickness while held for direct scrubbing |
| `startPadding` | `Dp` | `MochiScrollIndicatorDefaults.StartPadding` | Track clearance at the start bound (top for vertical, reading-start for horizontal) |
| `endPadding` | `Dp` | `MochiScrollIndicatorDefaults.EndPadding` | Track clearance at the end bound |
| `edgePadding` | `Dp` | `MochiScrollIndicatorDefaults.EdgePadding` | Gap between the thumb and the hugged viewport edge |
| `insets` | `PaddingValues?` | `null` | Four-sided inset override; replaces `startPadding`, `endPadding`, and `edgePadding` when non-null |
| `minimumLength` | `Dp` | `MochiScrollIndicatorDefaults.MinimumLength` | Minimum capsule length during normal scrolling |
| `minimumOverscrollLength` | `Dp` | `MochiScrollIndicatorDefaults.MinimumOverscrollLength` | Minimum capsule length when compressed by overscroll |
| `fadeInMillis` | `Int` | `MochiScrollIndicatorDefaults.FadeInMillis` | Fade-in duration in ms (`0` shows immediately) |
| `fadeOutMillis` | `Int` | `MochiScrollIndicatorDefaults.FadeOutMillis` | Fade-out duration in ms after `autoHideMillis` elapses |
| `autoHideMillis` | `Long` | `MochiScrollIndicatorDefaults.AutoHideMillis` | Idle hold time in ms before fade-out starts |
| `draggable` | `Boolean` | `true` | Enables long-press thumb grabbing and direct drag scrubbing |
| `longPressMillis` | `Long` | `MochiScrollIndicatorDefaults.LongPressMillis` | Stationary hold duration in ms required to grab the visible thumb |
| `dragHitSlop` | `Dp` | `MochiScrollIndicatorDefaults.DragHitSlop` | Touch target expansion around the visible thumb |

`MochiScrollIndicatorDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `Shape` | `MochiCapsule` | Default capsule outline, maintaining half-thickness caps while expanding |
| `Insets` | `PaddingValues(3.dp)` | Uniform four-edge inset preset |
| `Thickness` | `3.dp` | Resting thumb thickness while scrolling |
| `ExpandedThickness` | `8.dp` | Thumb thickness while held for direct manipulation |
| `StartPadding` / `EndPadding` | `3.dp` | Default clearance trimmed off the head and tail of the track |
| `EdgePadding` (`EdgeInset`) | `3.dp` | Default gap between the thumb and the hugged viewport edge |
| `DragHitSlop` | `12.dp` | Touch expansion around the visible thumb |
| `MinimumLength` (`MinLength`) | `36.dp` | Minimum capsule length during normal scrolling |
| `MinimumOverscrollLength` (`CompressedMinLength`) | `7.dp` | Minimum capsule length when compressed by overscroll |
| `Alpha` | `0.35f` | Default opacity applied to `onSurface` |
| `FadeInMillis` | `0` | Fade-in duration when scrolling starts (`0` shows immediately) |
| `AutoHideMillis` (`HideDelayMillis`) | `1000L` | Idle delay before fade-out begins (ms) |
| `FadeOutMillis` | `250` | Fade-out duration once `AutoHideMillis` elapses (ms) |
| `LongPressMillis` | `250L` | Stationary hold time on the visible thumb before dragging starts (ms) |
| `ExpandMillis` / `RetractMillis` | `200` / `300` | Retained compatibility duration constants (ms); built-in thumb thickness transitions use `MochiMotionTokens.Control` and `MochiMotionTokens.Settle` springs |

### Low-level geometry and stateless drawing

For custom viewport containers that compute or draw scrollbars directly without `ScrollableState` observers:

`MochiScrollIndicatorGeometry` is the position and length of the bar:

| Name | Type / Signature | Description |
|---|---|---|
| `startPx` | `Float` | Physical start coordinate along the main axis (`top` for vertical, `left` for horizontal) |
| `lengthPx` | `Float` | Capsule length in pixels along the main axis |
| `endPx` | `Float` | Physical end coordinate (`startPx + lengthPx`) |
| `isVisible` | `Boolean` | Returns `true` when `lengthPx > 0f` |
| `Empty` | `MochiScrollIndicatorGeometry` | Companion invisible geometry returned when `viewport / content > 0.99` or track space is insufficient |

`calculateMochiScrollIndicator` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `viewportSizePx` | `Float` | Required | Viewport main-axis size in pixels |
| `contentSizePx` | `Float` | Required | Total content main-axis size in pixels |
| `scrollOffsetPx` | `Float` | Required | Bounded scroll offset from the visual start in pixels |
| `overscrollPx` | `Float` | `0f` | Content overscroll translation in pixels (positive downward/rightward, negative upward/leftward) |
| `density` | `Float` | `1f` | Display density multiplier used by default pixel insets and minimum lengths |
| `startInsetPx` | `Float` | `3f * density` | Track start clearance in pixels |
| `endInsetPx` | `Float` | `3f * density` | Track end clearance in pixels |
| `reverseAxis` | `Boolean` | `false` | Mirrors physical main-axis start coordinates for horizontal RTL layouts |
| `minimumLengthPx` | `Float` | `36f * density` | Minimum capsule length in pixels during normal scrolling |
| `minimumOverscrollLengthPx` | `Float` | `7f * density` | Minimum capsule length in pixels when compressed by overscroll |

`MochiScrollIndicatorMetrics` interface members:

| Name | Type / Signature | Description |
|---|---|---|
| `viewportSize` | `Int` | Viewport main-axis size in pixels (`Int.MAX_VALUE` before measurement) |
| `contentSize` | `Int` | Total content main-axis size including content padding (`Int.MAX_VALUE` before measurement) |
| `scrollOffset` | `Int` | Bounded scroll offset in pixels from the visual start (`Int.MAX_VALUE` before measurement) |

`Modifier.drawMochiScrollIndicator` parameters (stateless draw-only modifier without auto-hide timers or pointer input):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `metrics` | `MochiScrollIndicatorMetrics?` | Required | Per-frame viewport, content, and scroll-offset source (`null` skips drawing) |
| `orientation` | `Orientation` | `Orientation.Vertical` | Main scroll axis |
| `spec` | `MochiScrollIndicatorSpec` | `MochiScrollIndicatorSpec.Default` | Shape, color, thickness, and inset configuration |
| `overscroll` | `() -> Float` | `{ 0f }` | How far it is pulled past the end, in pixels |
| `alpha` | `() -> Float` | `{ 1f }` | Opacity, `0f..1f` |
| `expansion` | `() -> Float` | `{ 0f }` | How thick it is, from `thickness` at `0f` to `expandedThickness` at `1f` |

## Scroll Transition

Shrinks, fades or moves items as they enter and leave the screen. Add it to the outermost part of each item in a `LazyColumn`, `LazyRow`, grid or pager. An ordinary `Column` with `verticalScroll` isn't supported:

```kotlin
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.scroll.MochiScrollTransitions
import ui.feice.mochi.effect.scroll.mochiScrollTransition

LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
    items(cards, key = { it.id }) { card ->
        PostcardView(
            card = card,
            modifier = Modifier.mochiScrollTransition(
                orientation = Orientation.Horizontal,
                insets = PaddingValues(horizontal = 16.dp),
                transition = MochiScrollTransitions.carousel(),
            ),
        )
    }
}
```

### Phase semantics and presets

The `phase` passed to `transition` lies in `-1f..1f`:

- `0f`: The item lies completely inside the inset visible viewport (identity);
- `-1f..0f`: Crossing the leading edge (top edge for vertical lists, start edge for horizontal lists, mirrored automatically in RTL), with magnitude equal to the clipped fraction of the item's main-axis size;
- `0f..1f`: Crossing the trailing edge, equal to the fraction clipped past that bound.

`MochiScrollTransitions` provides three built-in presets:

- **`edgeFade(minScale, minAlpha)`**: Scales down about the center and fades out as items cross either edge, suited for vertical or horizontal lists.
- **`carousel(minScale, minAlpha)`**: Slightly scales down and dims horizontal cards around their inner edge so side items tuck inward toward the viewport.
- **`parallax(maxOffset, minScale, minAlpha, orientation)`**: Shifts outgoing items slightly inward along the scroll axis with slight scaling and dimming.

### Parameters and defaults

`Modifier.mochiScrollTransition` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `orientation` | `Orientation` | `Orientation.Vertical` | Scroll axis of the enclosing lazy container |
| `insets` | `PaddingValues` | `PaddingValues()` | Insets subtracted from the viewport before evaluating edge crossings (such as top-bar height or horizontal carousel padding) |
| `transition` | `GraphicsLayerScope.(phase: Float) -> Unit` | Required | Layer callback configuring scale, alpha, translation, or rotation for the current phase |

`MochiScrollTransitions` preset parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `edgeFade: minScale` | `Float` | `0.92f` | Scale factor when fully past the visible edge |
| `edgeFade: minAlpha` | `Float` | `0f` | Alpha when fully past the visible edge |
| `carousel: minScale` | `Float` | `0.9f` | Scale factor when fully past either horizontal edge |
| `carousel: minAlpha` | `Float` | `0.6f` | Alpha when fully past either horizontal edge |
| `parallax: maxOffset` | `Dp` | `20.dp` | Maximum inward translation applied when fully past the edge |
| `parallax: minScale` | `Float` | `0.95f` | Scale factor when fully past the edge |
| `parallax: minAlpha` | `Float` | `0.75f` | Alpha when fully past the edge |
| `parallax: orientation` | `Orientation` | `Orientation.Horizontal` | Axis along which parallax translation is applied |

## Stretchy Header

A large image at the top of a detail page, used as the first item of the scrolling content and often paired with `MochiTitleBar`:

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.scroll.MochiStretchyHeader
import ui.feice.mochi.effect.scroll.MochiStretchyHeaderDefaults
import ui.feice.mochi.effect.scroll.rememberMochiStretchyHeaderState
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults

val listState = rememberLazyListState()
val headerState = rememberMochiStretchyHeaderState(listState)
val barBottom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + MochiTitleBarDefaults.Height
val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
val barAlpha = MochiStretchyHeaderDefaults.barProgress(headerState, barBottom)
val backdrop = rememberMochiBarBackdrop()

Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop)
            .mochiScrollEdgeBlur(top = barBottom, alpha = barAlpha),
        state = listState,
        contentPadding = PaddingValues(bottom = navBottom + 24.dp),
    ) {
        item(key = "header") {
            MochiStretchyHeader(
                height = 320.dp,
                state = headerState,
            ) {
                Image(
                    bitmap = coverBitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        /* Grouped sections below */
    }

    MochiTitleBar(
        title = "The Jellyfish Room",
        navigationIcon = { MochiBackButton() },
        titleProgress = barAlpha,
        backgroundProgress = barAlpha,
        backdrop = backdrop,
    )
}
```

### Stretch, parallax, and title-bar coordination

- **Grows when pulled**: pulling down at the top enlarges the image without leaving a gap below.
- **Moves slower when scrolling up**: `parallaxRatio` controls the image's speed. Put titles and buttons in `overlay`, which doesn't grow with the image.
- **With a top bar**: create the state with `rememberMochiStretchyHeaderState(listState)` and pass `MochiStretchyHeaderDefaults.barProgress(...)` to the bar, which then appears as the image scrolls away.

### Parameters and defaults

`MochiStretchyHeader` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer header box |
| `height` | `Dp` | `MochiStretchyHeaderDefaults.Height` | Resting header height before overscroll stretch |
| `state` | `MochiStretchyHeaderState?` | `null` | Optional state holder exposing collapse progress and live pixel metrics |
| `overscroll` | `MochiOverscrollEffect?` | `null` | Optional explicit overscroll instance; reads `ProvideMochiOverscroll` viewport displacement automatically when `null` |
| `parallaxRatio` | `Float` | `MochiStretchyHeaderDefaults.ParallaxRatio` | Upward scroll parallax factor (`0f..1f`: `0f` = 1:1 scroll, `0.5f` = half speed, `1f` = pinned at top) |
| `contentAlignment` | `Alignment` | `Alignment.Center` | Alignment of background `content` inside the header |
| `overlay` | `(@Composable BoxScope.() -> Unit)?` | `null` | Optional foreground slot that scrolls `1:1` without background stretch or parallax |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Background media slot subject to overscroll scaling and upward parallax |

`Modifier.mochiStretchyHeader` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiStretchyHeaderState?` | `null` | Optional state holder exposing collapse progress and live pixel metrics |
| `overscroll` | `MochiOverscrollEffect?` | `null` | Optional explicit overscroll instance |
| `parallaxRatio` | `Float` | `MochiStretchyHeaderDefaults.ParallaxRatio` | Upward scroll parallax factor (`0f..1f`) |

`rememberMochiStretchyHeaderState` and `MochiStretchyHeaderDefaults.barProgress` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `listState` / `scrollState` | `LazyListState` / `ScrollState` | Optional overload | Scroll state of the page. With it, progress stays correct after the image leaves the screen |
| `headerIndex` | `Int` | `0` | Item index of the header inside `LazyListState` |
| `state` | `MochiStretchyHeaderState` | Required | Header state read by `barProgress` |
| `barBottom` | `Dp` | Required | Distance from the scroll container top to the bottom edge of the top bar |
| `fadeSpan` | `Dp` | `MochiStretchyHeaderDefaults.BarFadeSpan` | Scroll distance before `barBottom` over which the top bar fades in |

`MochiStretchyHeaderDefaults` constants and `MochiStretchyHeaderState` metrics:

| Name | Value | Description |
|---|---|---|
| `Height` | `280.dp` | Default resting header height |
| `ParallaxRatio` | `0.5f` | Default half-speed upward parallax ratio |
| `BarFadeSpan` | `36.dp` | Default scroll span over which the top-bar title and edge fade ramp in |
| `state.progress` | `() -> Float` (`0f..1f`) | Parameterless collapse progress lambda (`0f` expanded, `1f` past header bottom) |
| `state.collapseProgress(collapsedInsetPx: Float = 0f)` | `0f..1f` | Collapse progress accounting for a reserved top inset in pixels |
| `state.heightPx` / `pullPx` / `scrollPx` | `Float` (px) | Original image height, distance pulled down and distance scrolled up |

## Velocity Blur

`Modifier.mochiVelocityBlur` applies axis-anisotropic directional motion blur during fast flings; slow drags and resting content are not blurred:

```kotlin
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import ui.feice.mochi.effect.scroll.mochiVelocityBlur

val listState = rememberLazyListState()

LazyColumn(
    state = listState,
    modifier = Modifier.mochiVelocityBlur(state = listState),
) {
    items(messages, key = { it.id }) { message ->
        MessageRow(message)
    }
}
```

### When it blurs

- **Only at speed**: content stays sharp while scrolling slowly. Blur starts above `deadZoneVelocity` and reaches its maximum at `fullBlurVelocity`.
- **Sharp when stopped**: blur disappears as soon as scrolling stops.

### Parameters and defaults

`Modifier.mochiVelocityBlur` (`LazyListState` and `ScrollState` overloads) parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `LazyListState` / `ScrollState` | Required | Scroll state observed for frame-to-frame scroll speed |
| `orientation` | `Orientation` | `Orientation.Vertical` | Axis along which directional blur is applied (`Vertical` blurs Y only, `Horizontal` blurs X only) |
| `enabled` | `Boolean` | `true` | Enables velocity-driven motion blur |
| `maxBlur` | `Dp` | `MochiVelocityBlurDefaults.MaxBlur` | Peak single-axis blur radius at or above `fullBlurVelocity` |
| `deadZoneVelocity` | `Dp` | `MochiVelocityBlurDefaults.DeadZoneVelocity` | Minimum linear speed (dp per second) required before blur begins |
| `fullBlurVelocity` | `Dp` | `MochiVelocityBlurDefaults.FullBlurVelocity` | Linear speed (dp per second) at which blur reaches `maxBlur` |

`Modifier.mochiVelocityBlur` (custom velocity source overload) parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `velocityPxPerSec` | `() -> Offset` | Required | Current speed in pixels per second |
| `enabled` | `Boolean` | `true` | Enables velocity-driven motion blur |
| `maxBlur` | `Dp` | `MochiVelocityBlurDefaults.MaxBlur` | Peak per-axis blur radius at or above `fullBlurVelocity` |
| `deadZoneVelocity` | `Dp` | `MochiVelocityBlurDefaults.DeadZoneVelocity` | Minimum per-axis speed (dp per second) required before blur begins |
| `fullBlurVelocity` | `Dp` | `MochiVelocityBlurDefaults.FullBlurVelocity` | Per-axis speed (dp per second) at which blur reaches `maxBlur` |

`MochiVelocityBlurDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `MaxBlur` | `6.dp` | Default peak single-axis Gaussian blur radius during high-speed scrolling |
| `DeadZoneVelocity` | `650.dp` | Speed dead zone (dp per second); no blur below this speed |
| `FullBlurVelocity` | `3600.dp` | Speed (dp per second) at which motion blur reaches `MaxBlur` |
