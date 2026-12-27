# Sidebar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/sidebar.md)

Use `MochiSidebarLayout` in `ui.feice.mochi.navigation` to show destinations, conversations or folders beside the main page. Choose a push or floating drawer on a phone, or keep a sidebar beside the content on a tablet.

## Usage

```kotlin
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiSidebarHeader
import ui.feice.mochi.navigation.MochiSidebarHeaderButton
import ui.feice.mochi.navigation.MochiSidebarItem
import ui.feice.mochi.navigation.MochiSidebarLayout
import ui.feice.mochi.navigation.MochiSidebarProfileRow
import ui.feice.mochi.navigation.MochiSidebarSectionHeader
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiSidebarState

@Composable
fun ChatWorkspace(conversations: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val sidebar = rememberMochiSidebarState()
    val nav = rememberMochiNavigator("conversation")
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    MochiSidebarLayout(
        state = sidebar,
        sidebar = {
            MochiSidebarHeader(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search chats",
                action = {
                    MochiSidebarHeaderButton(onClick = { sidebar.close() }) {
                        MochiLucideIcon("square-pen")
                    }
                },
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).mochiScrollFadeMask(listState),
            ) {
                item { MochiSidebarSectionHeader("Today") }
                items(conversations.size, key = { it }) { index ->
                    MochiSidebarItem(
                        title = conversations[index],
                        selected = index == selectedIndex,
                        onClick = {
                            onSelect(index)
                            sidebar.close()
                        },
                    )
                }
            }
            MochiSidebarProfileRow(
                name = "Alex",
                subtitle = "Settings",
                onClick = {
                    sidebar.close()
                    nav.push("settings")
                },
            )
        },
    ) {
        MochiNavHost(nav) { route ->
            // Main page routes
        }
    }
}
```

## Styles (MochiSidebarStyle)

`MochiSidebarStyle` offers three ways to show it, all with the same state:

- **`Push` (default)**: the sidebar takes 82% of the width, up to `maxWidth`. The page moves right as it opens.
- **`Floating`**: the sidebar floats above the page, which stays in place and only dims:
  - The system navigation bar is hidden while it is open and returns after closing; control this with `hideNavigationBar`. If the page has an input bar at the bottom, use `WindowInsets.navigationBarsIgnoringVisibility` for its spacing so it doesn't jump.

- **`MochiSidebarStyle.Docked`**: The sidebar takes its own column and the page uses the remaining width. The page is not dimmed and keeps its touches and Back events. Use `open()`, `close()` or `toggle()`.

`Push` and `Floating` animate only through `graphicsLayer` transforms; the main page stays measured at full container size and is not relaid out while opening or closing. Code with an exhaustive `when` on `MochiSidebarStyle` needs a `Docked` branch after upgrading.

### Docked sidebar on tablets

Keep the sidebar beside the page in a wide window and go back to a drawer in a narrow one. `Docked` does not switch by itself, so choose the style from the window width:

```kotlin
val wide = MochiDefaults.widthClass() == MochiWidthClass.Expanded
val sidebar = rememberMochiSidebarState(initiallyOpen = wide)
// Expand when the window becomes wide and close when it becomes narrow, so a drawer never covers the page
LaunchedEffect(wide) { sidebar.animateTo(wide) }

MochiSidebarLayout(
    state = sidebar,
    style = if (wide) MochiSidebarStyle.Docked else MochiSidebarStyle.Push,
    sidebar = {
        MochiSidebarItem(title = "Inbox", selected = true, onClick = {})
    },
) {
    // Main page
}
```

- The width is `min(containerWidth * 0.4, 320.dp)`. The sidebar sits on the start edge, which is the right side in right-to-left languages. It avoids a cutout on that edge, and the page does not reserve that space again.
- The page width changes while the sidebar opens or closes, so the whole page is laid out again. Try heavy pages on a real device first.
- It is not the [navigation rail](navigation-rail.md): the rail switches between a few root pages, while this sidebar holds lists such as conversations or folders. If the page contains a `MochiTabScaffold`, pass `adaptiveNavigation = false`. Otherwise opening the sidebar can swap the tab bar and the rail, and a wide window shows two side columns.

## Parameters and state

### MochiSidebarLayout

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSidebarState` | Required | Open/close state created with `rememberMochiSidebarState()` and saved across recreation |
| `sidebar` | `@Composable ColumnScope.() -> Unit` | Required | Drawer panel content |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer root container |
| `style` | `MochiSidebarStyle` | `MochiSidebarStyle.Push` | `Push`, `Floating` or `Docked` |
| `swipeToOpen` | `Boolean` | `MochiSidebarDefaults.swipeToOpen()` | Opens the sidebar on an unconsumed right swipe anywhere on the main page. Ignored by `Docked` |
| `maxWidth` | `Dp` | `MochiSidebarDefaults.MaxWidth` (`360.dp`) | Maximum panel width; a drawer is `min(containerWidth * 0.82f, maxWidth)` wide. `Docked` defaults to `320.dp` with a `0.4f` fraction |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | Surface, scrim, highlight, and text colors |
| `hideNavigationBar` | `Boolean` | `true` | Hides the system navigation bar handle transiently while a `Floating` sidebar is open |
| `content` | `@Composable () -> Unit` | Required | Main page content |

### MochiSidebarState

Create it with `rememberMochiSidebarState(initiallyOpen = false)`. It stays open across rotation:

| Member | Type / Signature | Description |
|---|---|---|
| `isOpen` | `Boolean` | Target open state (`true` while opening or open) |
| `progress` | `Float` | How far it is open, from `0f` closed to `1f` fully open |
| `open()` | `fun open()` | Launches the spring animation toward `1f` (callable from click callbacks) |
| `close()` | `fun close()` | Launches the spring animation toward `0f` |
| `toggle()` | `fun toggle()` | Toggles `isOpen` between open and closed |
| `animateTo(open)` | `suspend fun animateTo(open: Boolean)` | Suspends until the spring settles at `open` |

## Gestures and navigation coordination

This section applies to `Push` and `Floating` only.

- **Full-page swipe to open**: When `swipeToOpen = true`, dragging right anywhere on the main page tracks `1:1` with the finger; releasing past `0.5f` progress or flinging faster than `500.dp/s` settles open, otherwise settles closed at release velocity.
- **Child gesture priority**: When closed, only horizontal drags (`dx > touchSlop && dx > abs(dy) * 1.2f`) left unconsumed in the `Main` pointer pass are claimed, preserving horizontal lists, sliders, switches, and `MochiSwipeRow` items; pressing a sidebar row and dragging does not trigger `onClick`.
- **With page navigation**: on a deeper page, swiping right goes back. Only on the first page does it open the sidebar.
- **Closing**: tap the visible part of the page, drag left or press Back. That tap only closes the sidebar and doesn't press anything on the page.

## Tablet browsing history

Share one `rememberMochiNavigationHistory(initialRoute, capacity = 32)` between the sidebar, catalog and details. Place `MochiHistoryNavHost` in the content pane. It reuses the tab scale and fade transition while the sidebar stays in place. Routes and the current position survive state restoration. Android and desktop share the implementation.

```kotlin
val history = rememberMochiNavigationHistory("documents")
val sidebar = rememberMochiSidebarState(initiallyOpen = true)
MochiSidebarLayout(
    state = sidebar,
    style = MochiSidebarStyle.Docked,
    sidebar = {
        MochiSidebarItem(
            title = "Documents",
            selected = history.current == "documents",
            onClick = { history.navigate("documents") },
        )
        MochiSidebarItem(
            title = "Recent",
            selected = history.current == "recent",
            onClick = { history.navigate("recent") },
        )
    },
) {
    MochiHistoryNavHost(history, Modifier.fillMaxSize()) { route ->
        MochiLazyCompactTitleScaffold(
            title = if (route == "recent") "Recent" else "Documents",
            navigationIcon = {
                MochiBarGroup {
                    MochiBarGroupItem(enabled = history.canGoBack, onClick = { history.goBack() }) { Text("‹") }
                    MochiBarGroupItem(enabled = history.canGoForward, onClick = { history.goForward() }) { Text("›") }
                }
            },
        ) { item { Text(route) } }
    }
}
```

- `navigate(route)` opens a new destination and trims the forward branch. Visiting the current route returns `false` and preserves that branch. On reselection, call `reselectCurrent()` from a coroutine to invoke the page's `MochiTabReselectHandler`.
- `goBack()` and `goForward()` return `false` at the respective boundaries. With `handleBack = true`, the host handles system back when there is a previous page. Use one host per history instance.
- `entries` lists visits in order and `currentIndex` identifies the current visit. `goTo(index)` jumps without removing forward visits. `clear()` keeps only the current page. In the tablet demo, hold Back or Forward to see visits in that direction, nearest first. Clear All Pages at the bottom clears both directions.
- Capacity includes the current page and must be at least one. Visits to a route share its `rememberSaveable` state. The host drops that state after the last visit is removed and the exit transition finishes.
- The demo presents Search, About, Glass Style and Haptics as independent [centered sheets](sheet.md). Closing a sheet leaves history intact. Selecting a search result opens its destination. A detail page can use its own `MochiNavHost` for a push transition demo.

## Row components

### MochiSidebarHeader and MochiSidebarHeaderButton

A search bar at the top, with room for buttons on the right. Use `MochiSidebarHeaderButton`, which matches the search bar's height.

| Parameter (`MochiSidebarHeader`) | Type | Default | Description |
|---|---|---|---|
| `query` | `String` | Required | Current search text |
| `onQueryChange` | `(String) -> Unit` | Required | Callback invoked when search text changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the header `Row` |
| `placeholder` | `String` | localized “Search” | Search field placeholder text |
| `action` | `(@Composable () -> Unit)?` | `null` | Trailing slot, typically a `MochiSidebarHeaderButton` |

| Parameter (`MochiSidebarHeaderButton`) | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Click callback |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `content` | `@Composable () -> Unit` | Required | Icon content |

### MochiSidebarSectionHeader

Renders group labels such as `"Today"` or `"Previous 7 days"` in SemiBold `footnote` (`colors.secondaryContent`), padded `24.dp` (`ItemInset + ItemPadding`) horizontally to align with item text (`18.dp` top, `6.dp` bottom).

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Single-line section label |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the text |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | Sidebar color set |

### MochiSidebarItem

A conversation or navigation entry, with a background when selected.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Single-line row title (`body` text style, ellipsis overflow) |
| `onClick` | `() -> Unit` | Required | Click callback |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `selected` | `Boolean` | `false` | Whether the item is currently selected |
| `leading` | `(@Composable () -> Unit)?` | `null` | Optional leading icon slot |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Optional trailing badge or accessory slot |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | Sidebar color set |

### MochiSidebarProfileRow

Account or profile row at the bottom of the sidebar (`52.dp` minimum height with `4.dp` outer vertical padding). When `avatar` is `null`, renders a `32.dp` circular `primaryContainer` badge displaying the first character of `name`.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `name` | `String` | Required | Single-line display name |
| `onClick` | `() -> Unit` | Required | Click callback |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `subtitle` | `String?` | `null` | Optional single-line subtitle (`footnote` text style) |
| `avatar` | `(@Composable () -> Unit)?` | `null` | Custom avatar slot; `null` renders a single-character monogram circle |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Optional trailing slot |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | Sidebar color set |

## Colors and defaults

### MochiSidebarColors (MochiSidebarDefaults.colors())

| Parameter | Type | Default | Description |
|---|---|---|---|
| `background` | `Color` | `MochiDefaults.groupedContainer()` | Sidebar background for `Push` and `Docked` |
| `panel` | `Color` | `MochiDefaults.groupedContainer()` | Floating panel background in `Floating` style |
| `scrim` | `Color` | Light `Black 18%` / Dark `Black 40%` | Main-page dimming overlay at full openness in `Floating` style |
| `pushScrim` | `Color` | Light `Black 5%` / Dark `Black 24%` | Light main-page dimming overlay at full openness in `Push` style |
| `selected` | `Color` | Light `onSurface 8%` / Dark `onSurface 14%` | Capsule fill for selected rows |
| `pressed` | `Color` | Light `onSurface 6%` / Dark `onSurface 10%` | Press highlight overlay on rows |
| `content` | `Color` | `MochiTheme.colorScheme.onSurface` | Primary row text color |
| `secondaryContent` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Section-header and subtitle text color |

### MochiSidebarDefaults

| Name | Value | Description |
|---|---|---|
| `MaxWidth` | `360.dp` | Maximum drawer width |
| `DockedMaxWidth` | `320.dp` | Maximum docked sidebar width |
| `WidthFraction` | `0.82f` | Maximum fraction of container width occupied by a drawer |
| `DockedWidthFraction` | `0.4f` | Maximum fraction of container width occupied by a docked sidebar |
| `FloatingInset` | `8.dp` | Start, top (below status bar), and bottom inset of a `Floating` panel |
| `ItemHeight` | `44.dp` | Minimum height of `MochiSidebarItem` |
| `ItemInset` | `10.dp` | Horizontal inset of row highlight capsules and `MochiSidebarHeader` |
| `ItemPadding` | `14.dp` | Inner horizontal padding between capsule edges and row content |
| `swipeToOpen()` | `Boolean` | `@Composable` default (`MochiNavigator.current?.canPop != true`), enabling edge/right-swipe opening only when no child route can pop |
| `colors(background, panel, scrim, pushScrim, selected, pressed, content, secondaryContent)` | `MochiSidebarColors` | `@Composable` color factory resolving default sidebar tokens from `MochiTheme.colorScheme` and `MochiDefaults` |

See [SidebarPage.kt](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/SidebarPage.kt) for a complete example.
