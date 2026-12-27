# Carousel and Page Control

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/pager.md)

Swipe through a set of cards, with dots showing which page you are on.

- `MochiCarousel`: shows one large card at a time with its neighbors peeking in, for featured content and photos.
- `MochiPageControl`: a row of page dots that also works with `HorizontalPager`. Tap either side to turn a page, or hold and drag to move quickly.

## Usage

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiCarousel
import ui.feice.mochi.basic.MochiPageControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

// Card carousel (includes a page control below by default)
MochiCarousel(pageCount = 6, height = 220.dp) { page ->
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochiTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Text("Card ${page + 1}")
    }
}

// Standalone page control bound to a HorizontalPager
val pagerState = rememberPagerState { 10 }
HorizontalPager(
    state = pagerState,
    modifier = Modifier.fillMaxWidth().height(180.dp),
) { page ->
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Page ${page + 1}")
    }
}
MochiPageControl(state = pagerState)
```

## Parameters

### `MochiCarousel`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `pageCount` | `Int` | Required | Total number of pages. |
| `height` | `Dp` | Required | Height of the card pager area (excluding the page control below). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer column. |
| `state` | `PagerState` | `rememberPagerState { pageCount }` | Pager state controlling the current page and scroll offset. |
| `peek` | `Dp` | `MochiCarouselDefaults.Peek` | Visible width of the neighboring cards on the left and right edges (`HorizontalPager` uses `peek + spacing` horizontal content padding). |
| `spacing` | `Dp` | `MochiCarouselDefaults.Spacing` | Gap between adjacent cards. |
| `cornerRadius` | `Dp` | `MochiCarouselDefaults.CornerRadius` | Continuous corner radius (`MochiRoundedRectangle`) that clips each card. |
| `showPageControl` | `Boolean` | `true` | Renders `MochiPageControl` `8.dp` below the pager when `true` and `pageCount > 1`. |
| `content` | `@Composable (page: Int) -> Unit` | Required | Content for `page` (already clipped to continuous rounded corners). |

### `MochiPageControl` (`PagerState` Overload)

Binds directly to a Compose Foundation `PagerState`, animating tap steps via `state.animateScrollToPage` and jumping immediately during hold-and-drag scrubbing via `state.scrollToPage`.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `PagerState` | Required | `PagerState` to observe and drive. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the control canvas. |
| `maxVisible` | `Int` | `MochiPageControlDefaults.MaxVisible` | Maximum number of dots shown at once before windowing activates. |
| `colors` | `MochiPageControlColors` | `MochiPageControlDefaults.colors()` | Active pill, inactive dot, and scrub-track colors. |

### `MochiPageControl` (Stateless Overload)

Low-level overload decoupled from `PagerState`, suitable for custom scroll containers or animated progress values:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `pageCount` | `Int` | Required | Total number of pages. |
| `position` | `() -> Float` | Required | Current position, which can be fractional, such as `currentPage + currentPageOffsetFraction` |
| `onPageSelect` | `(Int) -> Unit` | Required | Callback invoked when the user taps left/right or scrubs to a target page index. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the control canvas. |
| `maxVisible` | `Int` | `MochiPageControlDefaults.MaxVisible` | Maximum number of dots shown at once. |
| `colors` | `MochiPageControlColors` | `MochiPageControlDefaults.colors()` | Active pill, inactive dot, and scrub-track colors. |

### `MochiPageControlColors`

Constructed via `MochiPageControlDefaults.colors(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `active` | `Color` | `MochiTheme.colorScheme.onSurface` | Color of the active page capsule. |
| `inactive` | `Color` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.25f)` | Color of unselected page dots. |
| `track` | `Color` | `MochiDefaults.fill()` | Capsule backdrop shown behind the dots during hold-and-drag scrubbing. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiCarouselDefaults.Peek` | `28.dp` | Default neighbor card width revealed on each side. |
| `MochiCarouselDefaults.Spacing` | `12.dp` | Gap between carousel cards. |
| `MochiCarouselDefaults.CornerRadius` | `28.dp` | Continuous corner radius of each carousel card. |
| `MochiCarouselDefaults.SideScale` | `0.92f` | Minimum scale factor applied to off-center cards. |
| `MochiCarouselDefaults.SideAlpha` | `0.6f` | Minimum alpha applied to off-center cards. |
| `MochiPageControlDefaults.DotSize` | `8.dp` | Diameter of inactive dots and height of the active capsule. |
| `MochiPageControlDefaults.ActiveWidth` | `20.dp` | Stretched width of the active page capsule. |
| `MochiPageControlDefaults.Pitch` | `18.dp` | Center-to-center distance between adjacent dots (total control width is `Pitch * min(pageCount, maxVisible) + 16.dp`). |
| `MochiPageControlDefaults.Height` | `28.dp` | Control height and touch target height. |
| `MochiPageControlDefaults.MaxVisible` | `7` | Maximum visible dot count before sliding-window edge scaling begins. |

## Interaction and Geometry Details

### Draw-phase carousel transforms

Cards away from the center shrink slightly and fade.

### Continuous capsule transfer and windowing

Dots follow the swipe. When there are more pages than `maxVisible`, only some are shown, and smaller dots at the ends mean there are more.

### Tap stepping and hold-to-scrub

Tap the left half for the previous page and the right half for the next. This is reversed in right-to-left languages. Hold briefly and drag to move through pages quickly.
