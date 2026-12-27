# Title bars, scaffolds, and search bar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/navbar.md)

A title scaffold is a complete scrolling page with a top bar, a title and a place for the back button. The large title collapses into the bar as you scroll.

## Quick example

<!-- snippet: large-title -->
```kotlin
@Composable
fun LibraryScreen(albums: List<String>, onOpen: (String) -> Unit) {
    // Large titles are for root pages. Pages opened from here use MochiCompactTitleScaffold, same parameters
    MochiLargeTitleScaffold(title = "Albums") {
        MochiListSection {
            albums.forEach { album ->
                MochiListRow(title = album, chevron = true, onClick = { onOpen(album) })
            }
        }
    }
}
```

## Overview

Root pages can use the large title `MochiLargeTitleScaffold`; other pages use `MochiCompactTitleScaffold`. Use their lazy versions for long content. When the page has its own scrolling container, use only the bar, `MochiTitleBar`.

## Default title policy

- **Start from the page level**: Large titles are for root pages, meaning tabs and the app's home. Pages opened from somewhere else, such as details, editors and settings subpages, use `MochiCompactTitleScaffold` or `MochiLazyCompactTitleScaffold`. A large title on every page puts all the weight at the top and leaves the rest looking empty.
- **Root pages with section headers**: use `MochiCompactTitleScaffold`. With headers such as "Colors" and "General" in the page, a large title would feel repetitive.
- **Root pages without section headers**: pages such as an inbox or a directory can use the large title. Don't switch scaffolds when headers are hidden during a search.
- **Scroll-driven collapse on catalog and tab pages**: At window heights of `480dp` or more, top-level catalog tabs with a large title start expanded at scroll offset `0`, collapse into the centered top-bar title on upward scroll, and expand again when scrolled back to the top. Inside `MochiTabScaffold`, each tab preserves its scroll position independently, and reselecting the active tab scrolls back to the expanded top.

Below `480dp` of window height the large-title scaffolds keep only the compact title. The lazy version keeps item index `0` for the header so restoring the scroll position still selects the same body item. The search slot remains available.

Content keeps clear of screen edges and the keyboard, and is centered with a maximum width of `640dp`. To change that, see [wide screens](../guide/wide-screens.md). When `MochiTitleBar` is used alone, its parent decides the width.

## MochiLargeTitleScaffold and MochiCompactTitleScaffold

`MochiLargeTitleScaffold` is a complete scrolling page whose large title collapses into the bar as you scroll up. `MochiCompactTitleScaffold` takes the same parameters and always shows the title in the bar.

Both scaffolds own body scrolling as well as status-bar and bottom-bar insets (reserving bottom clearance automatically through `MochiTabScaffoldDefaults.contentBottomPadding()`) and maintain vertical bounce even when content is shorter than the viewport; do not wrap them in another `verticalScroll` modifier or add duplicate status-bar padding.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLargeTitleScaffold

@Composable
fun InboxScreen(onRefresh: suspend () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    MochiLargeTitleScaffold(
        title = "Inbox",
        subtitle = "Updated just now",
        navigationIcon = { MochiBackButton() },
        actions = { MochiBarButton("Edit", onClick = { }, navId = "app.primary") },
        searchBar = { MochiSearchBar(query = query, onQueryChange = { query = it }) },
        onRefresh = onRefresh,
    ) {
        MochiListSection {
            MochiListRow("Welcome to Mochi", chevron = true, onClick = { })
        }
    }
}

@Composable
fun SettingsScreen() {
    var query by rememberSaveable { mutableStateOf("") }
    MochiCompactTitleScaffold(
        title = "Settings",
        navigationIcon = { MochiBackButton() },
        searchBar = { MochiSearchBar(query = query, onQueryChange = { query = it }) },
    ) {
        MochiListSection(header = "Connections") {
            MochiListRow("Wi-Fi", value = "Connected", chevron = true, onClick = { })
        }
        MochiListSection(header = "General") {
            MochiListRow("About", chevron = true, onClick = { })
        }
    }
}
```

### Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Page title; shown as both the body large title and collapsed bar title in `MochiLargeTitleScaffold`, or only in the bar in `MochiCompactTitleScaffold` |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer scaffold container |
| `subtitle` | `String?` | `null` | Optional navigation subtitle |
| `scrollState` | `ScrollState` | `rememberScrollState()` | Vertical scroll state for the `Column` body |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | Top-start slot, typically `MochiBackButton()` |
| `actions` | `(@Composable RowScope.() -> Unit)?` | `null` | Top-end action slot (`8.dp` item spacing) |
| `searchBar` | `(@Composable () -> Unit)?` | `null` | Optional search bar placed `12.dp` below the large title or at the top of a compact body |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | Page background color and scroll-edge fill color |
| `barHeight` | `Dp` | `MochiTitleBarDefaults.Height` (`50.dp`) | Top-bar height excluding status-bar insets |
| `contentSpacing` | `Dp` | `MochiListDefaults.SectionSpacing` (`28.dp`) | Vertical spacing between body children |
| `onRefresh` | `(suspend () -> Unit)?` | `null` | Optional suspend pull-to-refresh callback; `null` disables pull to refresh |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Scrollable body content (padded `16.dp` horizontally; compact scaffolds add `12.dp` top padding below the bar) |

For actions in the bar, use `MochiBackButton`, `MochiBarButton`, `MochiBarIconButton`, `MochiBarIconDropdown` or `MochiBarGroup`; see [bar buttons](button.md#bar-buttons). To keep buttons in place while pages change, see [shared toolbar](../guide/navigation.md#shared-toolbar). The demo is in [NavBarPage.kt](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/NavBarPage.kt).

### Collapsing title, snapping, and optical leading

- **Long titles**: the font shrinks first, and the text is shortened only if it still doesn't fit.
- **Header snapping**: When a fling or drag would come to rest mid-header (across the large title and `searchBar`), the scaffold snaps to fully expanded or fully collapsed around the compact-title fade midpoint by scaling the fling deceleration or settling with `MochiMotionTokens.Settle`.
- **Shared title flight**: Providing `LocalMochiNavTitleSharedKey` around a page registers `navTitle` as a `ContentScale.Fit` `mochiNavSharedElement` so a card's title can fly into the top bar during a source morph.

### Subtitle

With `subtitle`, a line appears below the large title, and below the bar title once collapsed.

### Pull to refresh and keyboard dismissal

- **Pull to refresh**: pass `onRefresh` to enable it. The animation ends when the function returns. For other scrolling content, see [pull to refresh](refresh.md).
- **Hiding the keyboard**: the keyboard closes when the page starts scrolling, and the search text is kept.

## Lazy scaffolds (MochiLazyLargeTitleScaffold / MochiLazyCompactTitleScaffold)

When content is longer than a screen, use `MochiLazyLargeTitleScaffold` or `MochiLazyCompactTitleScaffold`. There are only two differences: the scroll state is `listState`, and content is added with `item` and `items`. The large title and search bar count as item `0`.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun SourcesScreen(sources: List<String>, onDelete: (String) -> Unit) {
    val destructiveColor = MochiTheme.colorScheme.error
    MochiLazyCompactTitleScaffold(title = "Sources") {
        item {
            MochiListSection(header = "Overview") {
                MochiListRow("Enabled sources", value = "${sources.size}")
            }
        }
        mochiListSection("all-sources", header = "All sources") {
            rows(sources, key = { it }) { name ->
                MochiListRow(name, chevron = true, onClick = { })
            }
        }
        items(sources.size, key = { "full-bleed:${sources[it]}" }) { index ->
            MochiSwipeRow(
                actions = listOf(
                    MochiSwipeAction("Delete", destructiveColor, onClick = { onDelete(sources[index]) }, removesRow = true),
                ),
                modifier = Modifier.layout { measurable, constraints ->
                    val pad = 16.dp.roundToPx()
                    val width = constraints.maxWidth + pad * 2
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(constraints.maxWidth, placeable.height) { placeable.place(-pad, 0) }
                },
            ) {
                MochiListRow(sources[index])
            }
        }
    }
}
```

- **Groups**: put each `MochiListSection` in one `item`, or use `mochiListSection` for many rows. Content that scrolls away is released, so keep its state with `rememberSaveable`.
- **Animations**: new items fade in and others move smoothly, with no extra setup.
- **Full-width rows**: scaffolds have `16.dp` side padding. For rows that reach the screen edges, such as a chat list, use `Modifier.layout` to widen them by `32.dp` and move them `16.dp` to the left.

## MochiTitleBar

When a page has its own `LazyColumn`, grid or pager, place `MochiTitleBar` directly. It already includes the status bar height, so don't add that again. Leave the status bar height plus `MochiTitleBarDefaults.Height` above the content below it.

When pages on a tablet share a tab bar at the top, use `LocalMochiTitleBarReservation` to say how much width it takes, and titles avoid it. Titles are hidden when there isn't enough room.

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.theme.MochiDefaults

@Composable
fun CustomListScreen() {
    val listState = rememberLazyListState()
    val background = MochiDefaults.groupedBackground()
    val backdrop = rememberMochiBarBackdrop(background)
    val edgeProgress = MochiScrollEdgeDefaults.progress(listState)
    val barBottom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + MochiTitleBarDefaults.Height

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(backdrop)
                .mochiScrollEdgeBlur(barBottom, alpha = edgeProgress),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = barBottom + 12.dp,
                end = 16.dp,
                bottom = MochiTabScaffoldDefaults.contentBottomPadding(),
            ),
        ) {
            // List items
        }
        MochiTitleBar(
            title = "Custom List",
            navigationIcon = { MochiBackButton() },
            actions = { MochiBarButton("Done", onClick = { }, navId = "app.primary") },
            background = background,
            backgroundProgress = edgeProgress,
            backdrop = backdrop,
        )
    }
}
```

### Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Centered bar title (`navTitle`), blur-replaced in place when text changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer bar container |
| `subtitle` | `String?` | `null` | Optional centered subtitle (`12.sp` / `14.sp` line height), blur-replaced when text changes |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | Leading control slot (`16.dp` from start edge) |
| `actions` | `(@Composable RowScope.() -> Unit)?` | `null` | Trailing action slot (`8.dp` spacing, `16.dp` from end edge) |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | Scroll-edge fill color |
| `barHeight` | `Dp` | `MochiTitleBarDefaults.Height` (`50.dp`) | Bar height excluding status-bar insets |
| `titleProgress` | `() -> Float` | `{ 1f }` | How visible the title is, from `0f` hidden to `1f` fully shown. Pass scroll progress if you have your own large title |
| `backgroundProgress` | `() -> Float` | `titleProgress` | How visible the bar's background is. When the title is always shown, pass `MochiScrollEdgeDefaults.progress(state)` so it doesn't cover content at the top |
| `backdrop` | `MochiBackdrop?` | `null` | Recorded body backdrop (`rememberMochiBarBackdrop` paired with `mochiBackdropSource`) sampled by liquid-glass bar buttons; `null` inherits `LocalMochiBackdrop.current` |

### MochiTitleBarDefaults

| Name | Value | Description |
|---|---|---|
| `Height` | `50.dp` | Standard top-bar height excluding the status-bar inset |
| `ContentLift` | `3.dp` | Upward visual offset of buttons and titles from the bar's geometric center |

## Scroll edge effect

Top-bar scroll-edge rendering splits work across two modifiers so neither samples itself and no divider line is needed when resting at the top:

1. **Add `Modifier.mochiScrollEdgeBlur(top, alpha)` to the scrolling content**: `top` is the status bar height plus the bar height. Content scrolled into that area is blurred.
2. **On the bar (`Modifier.mochiScrollEdgeFade(color, bottom, extent, alpha, tone)`)**: in `ui.feice.mochi.navigation`; draws the translucent or fading page fill and attaches `mochiNavOccluder()` automatically.

Title scaffolds already do this. On custom pages, get the progress from `MochiScrollEdgeDefaults.progress(state)` and pass it to both `alpha` of `mochiScrollEdgeBlur` and `backgroundProgress` of the bar, so there is no blur at the top.

### Top-bar styles (MochiTopBarStyle and MochiScrollEdge)

Configure top-bar scroll-edge behavior via `MochiMaterials(scrollEdge = ...)` (see [iOS appearance → Scroll edge effect](../guide/ios-theme.md#scroll-edge-effect) for metric details):

| Style | Behavior and preset (`MochiScrollEdge.of(style)`) |
|---|---|
| `MochiTopBarStyle.Frosted` | Default. Content behind the bar is evenly blurred, with a thin line at the bottom edge |
| `MochiTopBarStyle.GradientBlur` | Blur fades out from top to bottom, with no line |
| `MochiTopBarStyle.SolidFade` | Covers the bar with opaque page `color` and fades out over `extent` (`16.dp`) toward content without blur. Used automatically when `materials.scrollEdge == null` or `MochiGraphics.blur` is false for a blur style |
| `MochiTopBarStyle.TranslucentFade` | Runs a single purely linear fade from the bar's start edge to the end of its outer extension (total span `barHeight + extent`, default `extent = 20.dp`), ramping linearly from peak page `color` (`0.86f` light / `0.8f` dark) down to `0` with no flat solid plateau at the leading segment and no blur |

For bottom bars, use `Modifier.mochiScrollEdgeFade(color, bottom = true)`, which fades content without blurring it. To fade the edges of a small scrolling area, use `mochiScrollFadeMask`.

## MochiSearchBar

In `ui.feice.mochi.basic`. Renders a capsule text field with a leading magnifier icon concentrically inset `(height - 18.dp) / 2` from the start edge, an animated placeholder fade, and an in-place scaling `18.dp` circular clear button on the right (`32.dp × height` hit target) whenever `query` is non-empty.

- **Focused circular dismiss button**: Focusing the field slides and fades in a circular `✕` button (`MochiButtonStyle.Glass`, matching `height`, with press deformation and glow) on the right while the capsule narrows by weight. Tapping `✕` clears `query`, clears focus to dismiss the keyboard, invokes `onCancel()`, and slides the button back out.
- **Material adaptation**: Inside a bar providing a glass source when `MochiTheme.materials.controlGlass != null`, both the field and the `✕` button render as liquid glass; inside scrollable scaffold headers or regular page bodies, the capsule uses a solid `onSurface 8%` fill (suppressing outer glass shadow in scaffold headers so scrolling lists never sample themselves).
- **Height**: `36.dp` by default. Next to top bar buttons, pass `height = MochiButtonDefaults.BarItemSize` so the edges line up.

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
fun BarSearchRow(query: String, onQueryChange: (String) -> Unit, onFilter: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            modifier = Modifier.weight(1f),
            placeholder = "Search mail",
            height = MochiButtonDefaults.BarItemSize,
        )
        MochiBarIconButton(onClick = onFilter, navId = "app.filter", contentKey = "filter") {
            MochiLucideIcon("sliders-horizontal")
        }
    }
}
```

### Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `query` | `String` | Required | Current search text |
| `onQueryChange` | `(String) -> Unit` | Required | Callback invoked when text changes or is cleared |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer `Row` |
| `placeholder` | `String` | localized “Search” | Placeholder text shown when `query` is empty |
| `cancelText` | `String` | localized “Cancel” | Accessibility `contentDescription` for the focused circular `✕` button |
| `onSearch` | `(String) -> Unit` | `{}` | Callback invoked on the IME `Search` action |
| `onCancel` | `() -> Unit` | `{}` | Callback invoked after tapping the circular `✕` button to clear and unfocus |
| `height` | `Dp` | `MochiSearchBarDefaults.Height` (`36.dp`) | Height of both the input capsule and the focused circular `✕` button; pass `MochiButtonDefaults.BarItemSize` (`44.dp`) alongside top-bar buttons |
