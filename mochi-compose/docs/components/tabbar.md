# MochiTabBar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/tabbar.md)

A tab bar switches between the main pages of your app. On wide screens it becomes a side rail.

## Quick example

<!-- snippet: tabs -->
```kotlin
val tabs = remember {
    persistentListOf(
        MochiTabItem("Home") { tint -> MochiLucideIcon("house", tint = tint) },
        MochiTabItem("Settings") { tint -> MochiLucideIcon("settings", tint = tint) },
    )
}

MochiTabScaffold(items = tabs) { index ->
    if (index == 0) home() else settings()
}
```

## Overview

Usually you want `MochiTabScaffold`, which contains the tab bar and its pages and switches to a rail on wide screens. To manage pages yourself, use `MochiTabBar`.

In `MochiTabScaffold`, tapping across tabs expands labels only for the pages involved. Dragging still previews each tab. The old page stays visible during warm-up. Pages then share coverage so that switching again mid-transition does not expose the background.

## Imports

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabBarSearch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.rememberMochiTabBarScrollBehavior
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.mochiHideWhenCovered
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
```

## Root Tab Scaffold: MochiTabScaffold

Below `600dp` wide it shows a bottom bar, otherwise a [rail](navigation-rail.md). The current tab and scroll positions are kept when switching. To always show the bottom bar, pass `adaptiveNavigation = false`.

Set which labels the rail shows with `railBehavior`. While the rail is shown, `LocalMochiBottomBarInset` is `0.dp` and collapsing on scroll has no effect.

- **Keeps page state**: pages keep their content and scroll position when you switch tabs. Set `swipeBetweenTabs` to switch by swiping sideways.
- **Tap again to scroll to top**: works automatically on pages with title scaffolds. On pages with your own `LazyColumn`, add `MochiTabReselectHandler { listState.animateScrollToItem(0) }`.
- **Bottom spacing**: title scaffolds leave room for the tab bar. For your own scrolling list, use `MochiTabScaffoldDefaults.contentBottomPadding()` as the bottom padding.
- **Scroll collapse and backdrop capture**: Collapses the bar into a circle showing the active icon on downward scroll and expands it on upward scroll across both solid and glass bars. Records the bottom content strip into a `MochiBackdrop` and passes it directly to `MochiTabBar(backdrop = ...)` without overriding child pages' `LocalGlassSources`.
- **Push occlusion**: Applies `Modifier.mochiHideWhenCovered()` so pushing a destination in `MochiNavHost` hides the tab bar automatically.

```kotlin
val tabs = remember {
    persistentListOf(
        MochiTabItem(
            label = "Catalog",
            selectedIcon = { tint -> MochiLucideIcon("layout-grid", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("layout-grid", tint = tint) },
        MochiTabItem(
            label = "Inspect",
            selectedIcon = { tint -> MochiLucideIcon("scan", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("scan", tint = tint) },
        MochiTabItem(
            label = "Settings",
            selectedIcon = { tint -> MochiLucideIcon("settings", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("settings", tint = tint) },
    )
}
val tabState = rememberMochiTabScaffoldState()

MochiNavHost(navigator) { route ->
    when (route) {
        "home" -> MochiTabScaffold(
            items = tabs,
            state = tabState,
            onSelect = { viewModel.onTabSelected(it) },
        ) { index ->
            when (index) {
                0 -> CatalogPage()
                1 -> DetectorPage()
                else -> SettingsPage()
            }
        }
        "detail" -> DetailPage(
            onOpenDetector = {
                tabState.select(1)
                navigator.popTo(0)
            },
        )
    }
}
```

### MochiTabScaffold Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | Required | Tab definitions |
| `adaptiveNavigation` | `Boolean` | `true` when omitted | Pass `false` to keep the bottom bar at any width |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the full-size root container |
| `state` | `MochiTabScaffoldState` | `rememberMochiTabScaffoldState()` | Selection state holder; call `state.select(index)` to switch tabs programmatically |
| `onSelect` | `(Int) -> Unit` | `{}` | Invoked after tab selection changes via tap or horizontal swipe |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | Tab bar color tokens |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | Bottom bar dimensions, physics, and label visibility rules |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | Root container background and base color for glass backdrop sampling |
| `swipeBetweenTabs` | `Boolean` | `true` | Enables horizontal swipe gestures between adjacent tabs |
| `collapseOnScroll` | `Boolean` | `true` | Collapses and expands the tab bar on vertical scroll; when `false`, the bar stays expanded while reselect-to-top and push hiding remain active |
| `railBehavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | Label visibility (defaults to `selectedLabelOnly = true`; also supports all labels or icon-only), gel stretch, and haptics for the wide-screen navigation rail |
| `railStyle` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | Wide-screen navigation rail appearance (`Docked` full-height by default, or concentric `Floating` container) |
| `railIndicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | Wide-screen rail indicator shape (`Pill` original capsule by default, or `Tile` wrapping icon and label) |
| `railSolidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | Whether the selected item in the rail has a background |
| `railColors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(railSolidSelected, railStyle)` | Wide-screen navigation rail color tokens derived from `MochiTabBarDefaults.colors()` |
| `railDividersAfter` | `Set<Int>` | `emptySet()` | Inserts short group dividers below the listed item indices on the wide-screen rail |
| `railFooter` | `(@Composable ColumnScope.() -> Unit)?` | `null` | Bottom-pinned auxiliary slot on the wide-screen rail (pair with `MochiNavigationRailItem`) |
| `content` | `@Composable (index: Int) -> Unit` | Required | Composable page content for tab `index` |

### State and Bottom Inset Helpers

- `rememberMochiTabScaffoldState(initialIndex: Int = 0): MochiTabScaffoldState`: Saves `selectedIndex` across configuration changes and exposes `select(index: Int)` to switch tabs with the depth transition.
- `MochiTabReselectHandler(onReselect: suspend () -> Unit)`: Registers the suspend callback triggered when the active tab is tapped again; no-op outside `MochiTabScaffold`.
- `LocalMochiBottomBarInset`: `ProvidableCompositionLocal<Dp>` (defaults to `0.dp`) reporting the total height occupied from the bottom screen edge by the bottom bar, navigation bar insets, and outer padding.

`MochiTabScaffoldDefaults` constants and helpers:

| Name | Value | Description |
|---|---|---|
| `BarClearance` | `16.dp` | Extra spacing between the last scrollable item and the top of the bottom bar |
| `EndPadding` | `40.dp` | Bottom content padding above the system navigation bar when no bottom bar is present |
| `contentBottomPadding()` | `@Composable () -> Dp` | Returns `maxOf(nav + EndPadding, bar + BarClearance)` when a bottom bar is present, or `nav + EndPadding` otherwise |

## Standalone Tab Bar: MochiTabBar

Use `MochiTabBar` directly when placing a tab bar outside the root screen, or when combining a detached `search` button or top `accessory` bar.

```kotlin
var selectedTab by rememberSaveable { mutableIntStateOf(0) }
val scrollBehavior = rememberMochiTabBarScrollBehavior()
val items = remember {
    persistentListOf(
        MochiTabItem(
            label = "Home",
            selectedIcon = { tint -> MochiLucideIcon("house", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("house", tint = tint) },
        MochiTabItem(
            label = "Search",
            selectedIcon = { tint -> MochiLucideIcon("search", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("search", tint = tint) },
        MochiTabItem(
            label = "Profile",
            selectedIcon = { tint -> MochiLucideIcon("user", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("user", tint = tint) },
    )
}

Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(bottom = 104.dp),
    ) { /* List items */ }

    MochiTabBar(
        selectedIndex = selectedTab,
        onSelect = { selectedTab = it },
        items = items,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        scrollBehavior = scrollBehavior,
    )
}
```

Both `icon` and `selectedIcon` receive the live interpolated `tint` color, which transitions continuously between `colors.content` and `colors.selectedContent` as the indicator crosses each tab. Pass `tint` directly to `MochiLucideIcon`.

### MochiTabBar Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selectedIndex` | `Int` | Required | Active tab index (clamped internally to `0..items.lastIndex`) |
| `onSelect` | `(Int) -> Unit` | Required | Invoked when a different tab is tapped or settled on after press-and-slide |
| `items` | `ImmutableList<MochiTabItem>` | Required | Tab definitions; renders nothing if empty |
| `modifier` | `Modifier` | `Modifier` | Outer container modifier (`mochiNavOccluder()` is applied internally) |
| `enabled` | `Boolean` | `true` | Enables touch input |
| `scrollBehavior` | `MochiTabBarScrollBehavior?` | `null` | Scroll-collapse controller; stays expanded when `null` |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | Container, indicator, content, shadow, and badge colors |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | Dimensions, jelly and metaball parameters, haptics, and label mode |
| `windowInsets` | `WindowInsets` | `MochiTabBarDefaults.windowInsets` | Clears the bottom navigation bar by default; pass `WindowInsets(0)` inside non-fullscreen containers |
| `onReselect` | `((Int) -> Unit)?` | `null` | Invoked when tapping or releasing on the already-selected tab (typically to scroll to top) |
| `search` | `MochiTabBarSearch?` | `null` | Detached circular search button on the right; omitted when `null` |
| `accessory` | `(@Composable (inline: Boolean) -> Unit)?` | `null` | Capsule accessory above the bar; `inline` becomes `true` when collapsed into the bar row |
| `material` | `MochiGlass?` | `MochiTheme.materials.bar` | Glass used by the tab bar. `null` makes it solid |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Backdrop source sampled by the glass material; see [iOS Appearance and Glass Materials](../guide/ios-theme.md) |

### MochiTabItem Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `label` | `String` | Required | Tab title (`10.sp` Semibold stacked, `13.sp` Semibold inline) and accessibility `Role.Tab` label |
| `selectedIcon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Selected-state icon (typically filled); falls back to `icon` when `null` |
| `badge` | `String?` | `null` | Top-right badge: `null` hides it, `""` draws a `10.dp` dot, non-empty text draws an `18.dp` capsule |
| `icon` | `@Composable (tint: Color) -> Unit` | Required | Default unselected-state icon (typically outline) |

When icons are `ImageVector`s, use the shorter form `MochiTabItem(label, icon, selectedIcon = icon, badge = null, size = 24.dp)`.

### Colors and Behavior Defaults

`MochiTabBarDefaults.colors()` returns `MochiTabBarColors`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | `surfaceContainerLowest` in light, `surfaceContainerHigh` in dark | Solid capsule fill color |
| `indicator` | `Color` | `MochiDefaults.selectedIndicator()` (`secondaryContainer`) | Selection indicator fill color (shared across bars, dropdowns, and reaction bars) |
| `selectedContent` | `Color` | `MochiDefaults.selectedContent(glass)` (`LocalMochiControlPalette.current?.tabSelected`, else `primary` on glass bars or `onSecondaryContainer` on solid bars) | Selected icon and label color (red in the Nothing appearance) |
| `content` | `Color` | `onSurface` on glass bars, `onSurfaceVariant` on solid bars | Unselected icon and label color |
| `shadow` | `Color` | `shadow` | Soft dual-layer shadow color on solid bars |
| `badge` | `Color` | `error` | Badge capsule background color |
| `onBadge` | `Color` | `onError` | Badge label color |

`MochiTabBarDefaults.behavior()` and `MochiTabBarDefaults.iconOnlyBehavior()` return `MochiTabBarBehavior`:

| Parameter | Type | Default (`behavior` / `iconOnlyBehavior`) | Description |
|---|---|---|---|
| `height` | `Dp` | `64.dp` / `52.dp` | Capsule height |
| `itemWidth` | `Dp` | `92.dp` / `60.dp` | Target item width; narrows and centers the bar when items require less than available width |
| `gel` | `Float` | `0.6f` | Velocity-driven jelly stretch strength on solid bars (`0f` disables stretch) |
| `fuseRadius` | `Dp` | `22.dp` / `18.dp` | Metaball neck radius between trailing droplet and indicator on solid bars (`0.dp` disables the droplet) |
| `pressScale` | `Float` | `1.12f` | Indicator scale factor while pressed on solid bars |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic tick profile when sliding across tab boundaries |
| `showLabels` | `Boolean` | `true` / `false` | Shows labels permanently (`false` in `iconOnlyBehavior`) |
| `selectedLabelOnly` | `Boolean` | `false` | Shows the label on the selected tab only (stacked below the icon, or inline to the right in icon-only mode) |

### Tablet top tabs

For a text tab bar at the top on tablets, set `textOnly = true`, and use `leadingAction` and `trailingAction` for a button at each end, such as opening a sidebar and searching. Give them accessible descriptions.

## Layout Variants

Icon-only mode, selected-label-only mode, the detached search button, and the top accessory bar are all options of the same `MochiTabBar` and can be combined.

### Icons Only

```kotlin
MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    behavior = MochiTabBarDefaults.iconOnlyBehavior(),
)
```

`iconOnlyBehavior()` sets a `52.dp` height and `60.dp` item width, omits labels, centers icons in their cells, and produces a nearly circular indicator while keeping the bar's corner radius equal to the indicator radius plus the `4.dp` inset. Pass `showLabels = false` to `MochiTabBarDefaults.behavior(...)` for custom dimensions.

### Selected Label Only

```kotlin
// Stacked: selected label appears below the icon
val stackedBehavior = MochiTabBarDefaults.behavior(selectedLabelOnly = true)

// Inline: in icon-only mode, selected label expands to the right of the icon
val inlineBehavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true)
```

- **Stacked with labels (`showLabels = true`)**: Unselected icons shift down `7.dp` to sit centered in their cells. Selecting a tab lifts the icon and blurs in the `10.sp` Semibold label using the content-transition appear curve (`MochiBlurTransitions.Appear`); deselecting blurs it out along the reverse path.
- **Inline with icons only (`showLabels = false`)**: The selected tab expands a `13.sp` Semibold label `6.dp` to the right of its icon. Each cell's extra width equals its measured label width multiplied by its continuous selection fraction, so cell widths and overall bar width interpolate continuously without layout jumps during indicator slides or press-and-drag gestures. Touch hit-testing maps finger positions through the live cell widths.

### Detached Search Button

```kotlin
var searching by rememberSaveable { mutableStateOf(false) }
var query by rememberSaveable { mutableStateOf("") }

MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    search = MochiTabBarSearch(
        active = searching,
        onActiveChange = { searching = it },
        query = query,
        onQueryChange = { query = it },
        placeholder = "Search",
    ),
)
```

`MochiTabBarSearch` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `active` | `Boolean` | Required | Whether the search field is currently expanded |
| `onActiveChange` | `(Boolean) -> Unit` | Required | Invoked with `true` when tapping the search button, or `false` when tapping the collapsed tab circle or pressing system back |
| `query` | `String` | Required | Current search query |
| `onQueryChange` | `(String) -> Unit` | Required | Invoked when the query text changes |
| `placeholder` | `String?` | `null` | The search field and button use localized “Search” when omitted. |
| `onSearch` | `(String) -> Unit` | `{}` | Invoked on software keyboard `ImeAction.Search` |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Button icon; defaults to the built-in `22.dp` magnifier glyph when `null` |

- At rest, a circular button with diameter equal to `behavior.height` sits `8.dp` to the right of the tab bar, supporting press glow and elastic deformation; the tab bar yields the width of one button plus the `8.dp` gap.
- Tapping the button collapses the tab bar into a circle showing the active tab's icon while expanding the button into a focused text field on a shared spring. On solid bars, a metaball neck (up to `14.dp` radius) stretches between the two shapes mid-transition and disappears at rest.
- Tapping the collapsed left circle or pressing system back invokes `onActiveChange(false)`, reversing both shapes along the shared spring and clearing focus to dismiss the keyboard.

### Top Accessory Bar

```kotlin
MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    scrollBehavior = scrollBehavior,
    accessory = { inline ->
        if (inline) CompactMiniPlayer() else ExpandedMiniPlayer()
    },
)
```

- When expanded, the accessory is a `48.dp` capsule floating `8.dp` above the tab bar across the full row width (including any search button); the component's measured height includes both the accessory and the gap.
- During scroll collapse, the accessory interpolates down into the main row to the right of the collapsed tab circle and fills the remaining width (stopping to the left of the search button if present).
- Once collapsed, `inline` switches to `true` and swaps between expanded and compact content via `MochiBlurCrossfade`.
- The accessory renders its own soft shadow, press glow, and press deformation; while search is active, it fades out and consumes pointer events without firing clicks.

## Interaction and Solid Bar Mechanics

### Icons and Badges

- **Selected icon**: with `selectedIcon`, the icon changes when selected. The glass tab bar always uses `selectedIcon` and shows selection with color.
- **Badge**: set with `badge`. Digits roll when they change. See [badges](badge.md) for the style.

### Drag Deformation, Droplet Neck, and Soft Shadow

- Hold the tab bar and slide sideways, then release to switch to the tab under your finger.

### Scroll Collapse and Programmatic Control

Use `rememberMochiTabBarScrollBehavior()` to collapse the tab bar when scrolling down and expand it when scrolling up. Add its `nestedScrollConnection` to the scrolling content. You can also call `collapse()` and `expand()` yourself:

```kotlin
val scrollBehavior = rememberMochiTabBarScrollBehavior()

MochiSwitch(
    checked = scrollBehavior.collapsed,
    onCheckedChange = { shouldCollapse ->
        if (shouldCollapse) scrollBehavior.collapse() else scrollBehavior.expand()
    },
)
MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    scrollBehavior = scrollBehavior,
)
```

### Hiding on Navigation Push

Attach `Modifier.mochiHideWhenCovered()` when placing a standalone `MochiTabBar` inside a `MochiNavHost` page (`MochiTabScaffold` applies this automatically):

- **When a page is pushed**: the tab bar moves away with its page and returns with it.
- **Source-card transitions (`mochiNavSource`)**: Slides the bar downward off screen along an eased curve tied to transition progress (completing by `60%` expansion) and slides it back up on return, staying continuous across partial back gestures and mid-flight reversals.

## Liquid Glass Tab Bar

When the theme has glass for bars, `MochiTabBar` is glass automatically and is used the same way.

- When the theme's glass has `adaptive = true`, the tab bar turns lighter or darker with the content behind it to keep text readable.
