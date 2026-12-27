# Navigation rail

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/navigation-rail.md)

A navigation bar fixed to the side of the screen, for tablets, landscape and desktop windows. It switches between a few main pages.

- For a bottom bar on narrow screens and a rail on wide ones, use [`MochiTabScaffold`](tabbar.md), which switches automatically.
- To show a full directory or a conversation list, use the [sidebar](sidebar.md).

By default only the selected item shows its label. `MochiNavigationRailDefaults` has several ready-made styles:

| Style | Appearance |
|---|---|
| `PillPreset` | Default. Attached to the screen edge, with a pill behind the selected icon and a label only on the selected item |
| `TilePreset` | A tile behind the selected item, with labels on every item |
| `FloatingPreset` | Floats next to the content, vertically centered |
| `IconOnlyPreset` | Icons only |
| `AccentOnlyPreset` | No background on the selected item, only a different icon and text color |

When using it on its own, put the rail and the page in the same row. The row needs a definite height, and the app handles system bar spacing. Use `dividersAfter` to group items and `footer` to keep entries such as settings at the bottom.

Drag the current item up or down to switch. The rail scrolls when there are too many items to fit.

```kotlin
val home = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Outline))
val selectedHome = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Filled))
val destinations = persistentListOf(
    MochiTabItem("Home", home, selectedHome),
    MochiTabItem("Discover") { MochiLucideIcon("compass", tint = it) },
    MochiTabItem("Library") { MochiLucideIcon("folder", tint = it) },
)
val settings = MochiTabItem("Settings") { MochiLucideIcon("sliders-horizontal", tint = it) }
var index by rememberSaveable { mutableIntStateOf(0) }
Row(Modifier.fillMaxSize()) {
    MochiNavigationRail(
        items = destinations,
        selectedIndex = index,
        onSelect = { index = it },
        preset = MochiNavigationRailDefaults.DefaultPreset,
        dividersAfter = setOf(1),
        footer = { MochiNavigationRailItem(settings, onClick = { /* open settings */ }) },
    )
    MochiBlurText(destinations[index].label, Modifier.weight(1f))
}
```

### MochiNavigationRail Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | Destination labels, outline/filled icons, and badges. |
| `selectedIndex` | `Int` | — | Zero-based active index. An out-of-range index leaves all items unselected. |
| `onSelect` | `(Int) -> Unit` | — | Invoked with the index selected by tap or vertical drag. |
| `preset` | `MochiNavigationRailPreset` | (required in preset overload) | Applies a tab-derived preset (`style`, `indicator`, `solidSelected`, `behavior`) from `MochiNavigationRailDefaults`. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root rail column. |
| `enabled` | `Boolean` | `true` | Enables tap, vertical drag selection, and scrolling. |
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | Shared with `MochiTabBar`; defaults to selected label only (`selectedLabelOnly = true`), and also supports all labels (`selectedLabelOnly = false`) or icon-only (`MochiTabBarDefaults.iconOnlyBehavior()`). |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` for a full-height edge-docked rail, or `Floating` for a vertically centered concentric floating container. |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | `Pill` (default) for the original `56dp × 32dp` icon capsule, or `Tile` for a `64dp`-wide continuous rounded rectangle wrapping icon and label. |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | Whether the selected item has a background. When `false`, only the icon and text color change |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected, style)` | Container, indicator, active/inactive foreground, shadow, and badge colors derived from `MochiTabBarDefaults.colors()`. |
| `dividersAfter` | `Set<Int>` | `emptySet()` | Inserts a short group divider below each listed item index. |
| `footer` | `(@Composable ColumnScope.() -> Unit)?` | `null` | Bottom-pinned slot for auxiliary actions (pair with `MochiNavigationRailItem`). |

### MochiNavigationRailItem Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `item` | `MochiTabItem` | — | Auxiliary item label, icons, and optional badge. |
| `onClick` | `() -> Unit` | — | Invoked when the footer item is activated. |
| `modifier` | `Modifier` | `Modifier` | Applied to the item container. |
| `selected` | `Boolean` | `false` | Whether the auxiliary item renders in the active state. |
| `enabled` | `Boolean` | `true` | Enables click and focus interaction. |
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | Matches label visibility (selected label only by default) and row height with the main rail. |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | Matches `Pill` or `Tile` press/active indicator geometry. |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | Matches solid indicator block or accent-only styling. |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected)` | Color tokens for the footer item. |

### MochiNavigationRailDefaults

| Name | Value | Description |
|---|---|---|
| `Style` | `MochiNavigationRailStyle.Docked` | Default rail container style. |
| `Indicator` | `MochiNavigationRailIndicator.Pill` | Default selected indicator shape (original capsule). |
| `SolidSelected` | `true` | Default solid `secondaryContainer` selection mode. |
| `DefaultPreset` / `PillPreset` | `MochiNavigationRailPreset` | Default preset: docked full-height + original pill + solid block + selected label only. |
| `TilePreset` | `MochiNavigationRailPreset` | Solid tile preset: docked full-height + `64dp` rounded rectangle wrapping icon and label + all labels. |
| `FloatingPreset` | `MochiNavigationRailPreset` | Floating wrapper preset: vertically centered concentric floating container + tab capsule + selected label only. |
| `IconOnlyPreset` | `MochiNavigationRailPreset` | Icon-only preset: docked full-height + centered capsule + labels hidden. |
| `AccentOnlyPreset` | `MochiNavigationRailPreset` | Accent-only preset: docked full-height + no background block + accent icon and selected label. |
| `behavior(showLabels = true, selectedLabelOnly = true)` | `MochiTabBarBehavior` | Returns the shared behavior with `selectedLabelOnly = true` by default. |
| `Width` | `88dp` | Default rail width. |
| `MinItemHeight` | `52dp` | Minimum destination height. |
| `TileWidth` | `64dp` | Width of the `Tile` indicator. |
| `TileHeight` | `60dp` | Baseline height of the labeled `Tile` indicator. |
| Row height with labels on the selected item only | `60dp` / `52dp` | `60dp` for the selected item, `52dp` for the rest. On selection the label slides out from under the icon and the neighbors move apart or close up. |
| `TileIconOnlyHeight` | `56dp` | Height of the `Tile` indicator in icon-only mode. |
| `TileCornerRadius` | `18dp` | Continuous corner radius of the `Tile` indicator. |
| `IndicatorWidth` | `56dp` | Width of the `Pill` indicator. |
| `IndicatorHeight` | `32dp` | Height of the `Pill` indicator when labels are shown (`36dp` in icon-only mode). |
| `DividerWidth` | `32dp` | Width of group dividers. |
| `Padding` | `8dp` | Outer content inset. |
| `colors(solidSelected = SolidSelected, style = Style, container, indicator, selectedContent, content, shadow, badge, onBadge)` | `MochiTabBarColors` | Same colors as the tab bar by default. No shadow when attached to the screen edge |
