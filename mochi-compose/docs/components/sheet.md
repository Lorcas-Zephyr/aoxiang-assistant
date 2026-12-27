# MochiSheet

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/sheet.md)

A sheet rises from the bottom of the screen for editing, choosing or completing a short task without leaving the page.

## Quick example

<!-- snippet: sheet -->
```kotlin
val sheet = rememberMochiSheetState()

MochiButton(onClick = { sheet.show() }) {
    Text("Open sheet")
}
MochiSheet(state = sheet) {
    MochiSheetHeader(title = "Sheet title")
    MochiSheetContent {
        Text("Sheet content")
    }
}
```

## Overview

`MochiSheet` can rest at half height or full screen. Set `detents` to choose which heights are available.

The sheet excludes system bars, cutouts and mandatory gesture areas on both sides. It uses all remaining width below `600.dp`. At `600.dp` or more, it centers the sheet with at least `16.dp` on each side and caps its width at `640.dp`. Both detents use this width. The scrim and outside-tap target still cover the entire window.

- Half height (`Medium`): half the window, with a small gap around it.
- **Changing height**: drag the whole sheet. It settles at the nearest height, and a quick swipe down closes it.
- **Closing**: tap outside or press Back. The page underneath responds as soon as the sheet starts closing. If the sheet has its own pages, Back goes to the previous one first.

## Usage

### `MochiSheetHeader` and `MochiSheetContent`

Place `MochiSheetHeader` above `MochiSheetContent` inside `MochiSheet` for standard sheet layouts:

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

val sheet = rememberMochiSheetState() // Medium + Large by default
var autoJoin by remember { mutableStateOf(true) }

Box(Modifier.mochiSheetBackdrop(sheet)) {
    MochiButton(onClick = { sheet.show() }) {
        Text("Open Sheet")
    }
}

MochiSheet(
    state = sheet,
    onDismiss = { /* Called after the dismiss animation finishes and unmounts */ },
) {
    MochiSheetHeader(
        title = "Join Network",
        navigationIcon = {
            MochiBarIconButton(onClick = { sheet.hide() }) {
                MochiLucideIcon("x", contentDescription = "Close")
            }
        },
        actions = {
            MochiBarIconButton(
                onClick = {
                    save()
                    sheet.hide()
                },
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
            ) {
                MochiLucideIcon("check", contentDescription = "Confirm")
            }
        },
    )
    MochiSheetContent {
        MochiListSection {
            MochiListRow("Auto-Join", trailing = { MochiSwitch(autoJoin, { autoJoin = it }) })
        }
    }
}
```

- **Coordinated nested scrolling**: `MochiSheetContent` includes vertical scrolling; do not wrap another vertical scroll container inside or around it. In a bottom sheet with overflowing content, dragging upward raises the sheet to its highest detent before scrolling the body; dragging downward once scrolled to the top moves the sheet itself and snaps or dismisses by velocity on release.
- **What goes inside**: for simple content such as confirmations and permissions, place the icon, title, text and buttons directly, without cards. Use `MochiListSection` for several settings; its colors adapt to the sheet.
- **Full-height only**: Pass `rememberMochiSheetState(detents = listOf(MochiSheetDetent.Large))`.

### Floating Header (`MochiSheetScaffold`)

Use `MochiSheetScaffold` when long body content should scroll underneath a pinned header:

```kotlin
MochiSheet(sheet) {
    MochiSheetScaffold(
        header = {
            MochiSheetHeader(
                title = "Color",
                navigationIcon = {
                    MochiBarIconButton(onClick = { sheet.hide() }) {
                        MochiLucideIcon("x", contentDescription = "Close")
                    }
                },
            )
        },
    ) {
        MochiListSection { /* Option rows */ }
        MochiListSection { /* Additional rows */ }
    }
}
```

- At scroll offset zero, spacing and concentric alignment match `MochiSheetHeader` + `MochiSheetContent`.
- When content scrolls under the header, it shows the same blur as a page's top bar.
- Body content uses the dynamic concentric inset on the start, end, and bottom by default, or uses the start, end, and bottom values of `contentPadding` when supplied. Built-in scrolling coordinates with sheet dragging under the same nested-scroll rules; do not add another scroll container.

### Long lists (`MochiLazySheetScaffold`)

Place `MochiLazySheetScaffold` directly inside `MochiSheet`. It shares the pinned header and scroll edge effects of `MochiSheetScaffold`. Its `LazyColumn` composes items near the viewport. Avoid wrapping it in `MochiSheetContent` or `verticalScroll`.

This example uses the basic imports above and a `List<String>` called `networks` with unique names. Each row in `mochiListSection` has its own key and the rows form one card. Keep `listState` outside the sheet to retain the scroll position when the sheet closes and reopens.

```kotlin
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import ui.feice.mochi.basic.MochiLazySheetScaffold
import ui.feice.mochi.basic.rememberSaveableMochiSheetState
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows

val sheet = rememberSaveableMochiSheetState()
val listState = rememberLazyListState()
var selected by rememberSaveable { mutableStateOf(networks.firstOrNull()) }

MochiButton(onClick = { sheet.show() }) { Text(selected ?: "Choose a network") }
MochiSheet(sheet) {
    MochiLazySheetScaffold(
        header = { MochiSheetHeader("Choose a network") },
        listState = listState,
    ) {
        mochiListSection(key = "networks") {
            rows(networks, key = { it }) { name ->
                MochiListRow(name, checked = name == selected, onClick = { selected = name })
            }
        }
    }
}
```

An upward drag expands the sheet to its highest detent before scrolling the list. A downward drag moves the sheet once the list reaches the top. `rememberSaveableMochiSheetState` restores the detent and `rememberLazyListState` restores the list position. The sheet handles navigation bar and keyboard insets.

## Parameters

### `MochiSheet`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSheetState` | Required | Sheet state controller created via `rememberMochiSheetState`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the sheet surface container inside the window overlay. |
| `onDismiss` | `() -> Unit` | `{}` | Invoked after the dismiss animation completes and the overlay unmounts. |
| `color` | `Color` | `MochiDefaults.sheetBackground()` | Sheet surface color (elevated grouped background, matching iOS elevated `systemGroupedBackground`). |
| `grabber` | `Boolean` | `true` | Draws a centered `36.dp × 5.dp` drag indicator `6.dp` below the top edge without consuming layout height. |
| `hideNavigationBar` | `Boolean` | `true` | Hides system navigation-bar icons and the gesture pill while floating when `Medium` is in `detents`; independent of the transparent navigation-bar background policy. |
| `navigator` | `MochiNavigator?` | `null` | Navigator instance shared with an internal `MochiNavHost`; inner subpages and active exit transitions handle Back first. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Sheet content (typically `MochiSheetHeader` + `MochiSheetContent`, `MochiSheetScaffold`, `MochiLazySheetScaffold`, or `MochiNavHost`). |

### `rememberMochiSheetState`, `MochiSheetState`, and Backdrop Modifier

Use `rememberSaveableMochiSheetState(detents, initial)` to reopen a visible sheet at its target detent after recreation. It takes the same arguments as `rememberMochiSheetState`. Save the selection and form fields separately. Drag coordinates are discarded.

`rememberMochiSheetState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `detents` | `List<MochiSheetDetent>` | `listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large)` | The state copies the list on first composition. An empty list allows only `Large`. |
| `initial` | `MochiSheetDetent` | `detents.firstOrNull() ?: MochiSheetDetent.Large` | Target when opening the sheet. If this detent is unavailable, the sheet opens at the first allowed detent. |

`MochiSheetState` members and companion modifier:

| Name | Type / Signature | Description |
|---|---|---|
| `isVisible` | `Boolean` | Whether the sheet is currently requested to be visible (becomes `false` as soon as `hide()` starts closing). |
| `show()` | `fun show()` | Opens the sheet, reversing in place if called mid-dismissal or mid-back gesture. |
| `hide()` | `fun hide()` | Dismisses the sheet. |
| `Modifier.mochiSheetBackdrop(state, shrink = MochiSheetDefaults.ShrinkBackdrop)` | `(MochiSheetState, Boolean) -> Modifier` | Add to the page underneath. It shrinks back when the sheet is full screen. On by default on Android and off on desktop |

### `MochiSheetHeader`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Single-line title centered across the full sheet width (`MochiTheme.textStyles.navTitle`, ellipsized on overflow). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the header layout container. |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | Leading `44.dp` bar control slot (outer glass button shadow is suppressed automatically). |
| `actions` | `(@Composable () -> Unit)?` | `null` | Trailing `44.dp` bar action slot (outer glass button shadow is suppressed automatically). |

### `MochiSheetContent`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the scrollable body column. |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | Vertical arrangement and spacing between child items. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Scrollable body content with stable concentric four-sided insets aligned to header controls. |

### `MochiSheetScaffold`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | Required | Header pinned above the scrolling content (typically `MochiSheetHeader`). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer scaffold container. |
| `scrollState` | `ScrollState` | `rememberScrollState()` | Scroll state for the vertical body column. |
| `contentPadding` | `PaddingValues?` | `null` | Aligns with header controls by default; overrides start, end, and bottom padding (header height sets the top inset, and sheets supporting `Medium` add `8.dp` to each custom side inset). |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | Vertical arrangement and spacing between child items. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Body content that scrolls underneath the header. |

### `MochiLazySheetScaffold`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | Required | Pinned header, typically `MochiSheetHeader`. |
| `modifier` | `Modifier` | `Modifier` | Applies to the whole scaffold. |
| `listState` | `LazyListState` | `rememberLazyListState()` | Tracks and controls the list position. |
| `contentPadding` | `PaddingValues?` | `null` | Aligns with header controls by default. Overrides start, end and bottom padding. Header height sets the top inset. Sheets supporting `Medium` add `8.dp` to each custom side inset. |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | Spacing between items. Rows in the same `mochiListSection` stay joined. |
| `content` | `LazyListScope.() -> Unit` | Required | Define rows with `item`, `items` or `mochiListSection`. |

## Multi-Page Navigation Inside a Sheet

Create a dedicated `MochiNavigator` for the sheet and pass it to both `MochiSheet` and the internal `MochiNavHost`:

```kotlin
val nav = rememberMochiNavigator("network")

MochiSheet(sheet, navigator = nav) {
    MochiNavHost(
        navigator = nav,
        // Leave corners as null to inherit the sheet's active transition corners
        spec = MochiNavDefaults.spec(pushBackdrop = MochiDefaults.sheetBackground()),
    ) { route ->
        Column(Modifier.fillMaxSize()) {
            when (route) {
                "network" -> {
                    MochiSheetHeader(
                        title = "Join Network",
                        navigationIcon = {
                            MochiBarIconButton(
                                onClick = { sheet.hide() },
                                navId = "sheet.leading",
                                contentKey = "close",
                            ) { MochiLucideIcon("x", contentDescription = "Close") }
                        },
                        actions = {
                            MochiBarButton(
                                text = "Next",
                                onClick = { nav.push("advanced") },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* Root page content */ }
                }
                "advanced" -> {
                    MochiSheetHeader(
                        title = "Advanced",
                        navigationIcon = {
                            MochiBackButton(onClick = { nav.pop() })
                        },
                        actions = {
                            MochiBarButton(
                                text = "Done",
                                onClick = { nav.pop() },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* Subpage content */ }
                }
            }
        }
    }
}
```

- **Back**: pass the same navigator to `MochiSheet` and `MochiNavHost`. Back goes to the previous page inside the sheet, and closes the sheet on the first page.
- **Corners**: don't set `corners` on the inner `MochiNavHost`; it uses the sheet's corners automatically:
  - While floating (`Medium` or mid-drag), push transitions clip all four corners, placing both bottom corners on the sheet's current visible bottom edge.
  - Once settled at `Large` with bottom fill active (including upward rubber-band overpull and spring return), push transitions round only the top two corners and keep both bottom corners square (`0px`) so transitions do not cut notches into the navigation bar area.
  - At rest, clipping is owned solely by the outer sheet surface without an extra static clip layer.
- **Bottom spacing**: `MochiSheetContent`, `MochiSheetScaffold` and `MochiLazySheetScaffold` already leave room for the navigation bar. Don't add more outside `MochiNavHost`.

## Concentric Geometry, System Bars, and Keyboard

### Corner Formula and Bottom Fill

- The sheet's corners are concentric with the phone's screen corners, and the bottom corners become square at full screen.
- On Android, a page with `mochiSheetBackdrop` shrinks as the sheet expands. On desktop it only dims by default.
- Content is laid out for the sheet's greatest height, so text doesn't rewrap while dragging.

### Header and Content Concentric Insets

- Centered sheets already avoid the system bars, so pages inside don't need status bar spacing.
- `MochiSheetHeader` positions its buttons to match the sheet's corners, so don't add your own padding.
- `MochiSheetContent` calculates body insets from the stable corner radius, with a minimum of `10.dp` for centered sheets and `12.dp` for bottom sheets. With the `Medium` detent, horizontal insets are at least `20.dp` to keep body width stable during a drag.

### System Navigation Bar and Predictive Back

- While a sheet is shown, the system navigation bar becomes transparent. The original setting returns when all sheets close.
- With `hideNavigationBar = true`, the system navigation bar is hidden while the sheet rests at half height. Swipe up from the bottom to bring it back. It is shown again at full screen.
- **Predictive back**: Swiping system Back at the root shrinks the sheet toward its visible bottom-center (down to `90%` scale); releasing dismisses, and canceling springs back.

### Centered tablet sheets

On tablets and desktop, `presentation = MochiSheetPresentation.Centered` shows the sheet in the middle of the screen, which suits search or an about page. `Adaptive` chooses for you: centered from 600 dp wide, otherwise from the bottom. Limit the size with `centeredMaxWidth` and `centeredMaxHeight`, 624 × 680 dp by default.

Provide `LocalMochiSheetPresentation` at the tablet host to center all sheets, including the share sheet, color picker and in-app browser. It takes precedence over each sheet’s setting. The default value of `null` leaves those settings in control.

```kotlin
CompositionLocalProvider(LocalMochiSheetPresentation provides MochiSheetPresentation.Centered) {
    TabletContent()
}
```

Centered sheets move up with the keyboard by default. For a search field at the top, pass `liftCenteredOnIme = false` to keep the panel in place. Only the part of the keyboard that covers the panel reduces the scrollable area. Space below a custom viewport is excluded.

### Keyboard Tracking

Bottom sheets track `WindowInsets.ime` on each frame and adjust placement and content height in two stages.

1. **Whole-sheet lift**: While below `Large`, the sheet translates upward (`keyboardLift`) to ride above the keyboard up to `largeTop`, adjusting placement offset alone without mutating `state.top`, detent snapping, or `mochiSheetBackdrop` progress.
2. **Shrinking the content**: if the keyboard still covers it, the content area gets smaller and the focused field scrolls above the keyboard.

Dismissing the sheet while the keyboard is open clears focus first (`clearFocus(force = true)`) so the keyboard and sheet animate down together.

## Liquid Glass

When the theme sets `MochiTheme.materials.sheetGlass`, sheets are glass:

- **Glass at half height, opaque at full screen**: the glass gradually becomes a solid background as you pull up.
- **Use theme colors**: read `MochiDefaults.sheetBackground()`, `groupedBackground()` and `groupedContainer()` inside the sheet and they adapt to glass. Read outside, they are ordinary opaque colors.
- **Inner navigation on glass**: At medium height inside a glass sheet, page backgrounds are transparent and the outgoing lower page fades out proportionally (`1 - cover * (1 - opaque)`) as an incoming pushed page covers it, so the two translucent pages do not show through each other; at `Large`, transitions behave the same as in an opaque sheet.
