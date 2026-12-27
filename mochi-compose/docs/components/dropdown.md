# Dropdown Menu

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/dropdown.md)

Shows a list of actions or options when a button is tapped. You can also press the button, slide to an item and release.

- `MochiDropdown`: a button with text. The menu opens next to it by default, good for choosing the current value.
- `MochiIconDropdown`: a round icon button. The menu opens from the button itself by default, good for "More" and "Add".
- For menu buttons in a top bar, use `MochiBarIconDropdown` or `MochiBarGroupDropdownItem`; see [top bar buttons](button.md#bar-buttons).

For a menu opened by long-pressing or right-clicking content, use a [context menu](context-menu.md). For custom content, use a [popover](popover.md).

## Usage

Single-choice menu (pass a non-negative `selectedIndex` to show the active selection):

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.Text

var expanded by remember { mutableStateOf(false) }
var selected by remember { mutableIntStateOf(0) }
val items = remember {
    persistentListOf(
        MochiItem("Recent"),
        MochiItem("Name"),
        MochiItem("Size"),
    )
}

MochiDropdown(
    expanded = expanded,
    onExpandedChange = { expanded = it },
    items = items,
    onItemClick = { selected = it },
    selectedIndex = selected,
) {
    Text("Sort: ${items[selected].label}")
}
```

Action menu with no selection state (omit `selectedIndex`; supports icons, group dividers, and destructive items):

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon

var moreOpen by remember { mutableStateOf(false) }

MochiIconDropdown(
    expanded = moreOpen,
    onExpandedChange = { moreOpen = it },
    items = persistentListOf(
        MochiItem(
            label = "Share",
            icon = { tint -> MochiLucideIcon("share", tint = tint) },
        ),
        MochiItem(
            label = "Delete",
            destructive = true,
            divider = true,
            icon = { tint -> MochiLucideIcon("trash", tint = tint) },
        ),
    ),
    onItemClick = { index -> /* Handle first-level item click */ },
) {
    MochiLucideIcon("ellipsis", contentDescription = "More actions")
}
```

## Parameters

### MochiDropdown

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the menu is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when the menu requests to open or close |
| `items` | `ImmutableList<MochiItem>` | Required | Menu items (construct with `persistentListOf(...)`) |
| `onItemClick` | `(Int) -> Unit` | Required | First-level item selection callback; the menu closes automatically after `behavior.dismissDelayMillis` |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the trigger button |
| `enabled` | `Boolean` | `true` | Whether the button is enabled; when `false`, button alpha drops to `0.38f` and input is ignored |
| `selectedIndex` | `Int` | `-1` | Selected item index; `-1` renders an action menu with no selection state |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | Colors for the button, panel, selection, sliding highlight, press glow, and shadow |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior()` | Placement mode, trigger gesture, item layout, haptics, and horizontal alignment |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | Corner smoothness and how far the menu stretches when pulled |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | Motion spec (resolves to `MochiMotions.Ios27Menu` in liquid glass mode when left at the default); controls item `stagger` on menus and spatial/content springs on `MochiPopoverBox` |
| `menuWidth` | `Dp` | `MochiDropdownDefaults.MenuWidth` | Base panel width (never narrower than the button and clamped to available screen width) |
| `buttonPadding` | `PaddingValues` | `MochiDropdownDefaults.ButtonPadding` | Content padding inside the button |
| `buttonMinWidth` | `Dp` | `0.dp` | Minimum button width |
| `buttonMinHeight` | `Dp` | `MochiDropdownDefaults.ButtonMinHeight` | Minimum button height |
| `buttonCornerRadius` | `Dp` | `MochiDropdownDefaults.ButtonCornerRadius` | Button corner radius, a capsule by default; pass a matching radius when placed next to rounded-rectangle controls such as keyboard keys |
| `onClick` | `(() -> Unit)?` | `null` | Tap action used with `MochiTrigger.LongPress`: a tap runs `onClick`, while a long press or right-click opens the menu |
| `buttonContent` | `@Composable RowScope.() -> Unit` | Required | Button content slot with `LocalContentColor` set to `colors.buttonContentColor` |

### MochiIconDropdown

`MochiIconDropdown` delegates to `MochiDropdown` with `buttonPadding = PaddingValues(0.dp)` and minimum width and height set to `size`. Differing parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.iconDropdownColors()` | Button and panel share one container color so morphing shows no color seam |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.iconBehavior()` | Defaults to `MochiOpenMode.Cover` and `MochiAlign.End` |
| `menuWidth` | `Dp` | `MochiDropdownDefaults.IconMenuWidth` | Default panel width for icon menus (`220.dp`) |
| `size` | `Dp` | `MochiDropdownDefaults.IconButtonSize` | Circular trigger button diameter (`48.dp`) |
| `onClick` | `(() -> Unit)?` | `null` | Tap action used with `MochiTrigger.LongPress` |
| `icon` | `@Composable () -> Unit` | Required | Centered icon slot inside the button |

### MochiItem

| Parameter | Type | Default | Description |
|---|---|---|---|
| `label` | `String` | Required | Item title text (single-line ellipsis with `0.85f` minimum font scale) |
| `destructive` | `Boolean` | `false` | Marks a destructive action (tints label and icon with `colors.destructiveColor`) |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Icon slot receiving the resolved foreground `tint` color |
| `divider` | `Boolean` | `false` | Draws a `12.dp`-inset group separator along the top edge of this row (ignored on index `0`); takes no extra layout height |
| `submenu` | `ImmutableList<MochiItem>?` | `null` | Second-level submenu items; adds a trailing `›` chevron and expands an independent stacked child card above the parent menu, supporting arbitrary nesting |
| `checked` | `Boolean` | `false` | Shows a checkmark; marks active values inside submenus where `selectedIndex` does not apply (combines with `selectedIndex` at the root level) |
| `onClick` | `(() -> Unit)?` | `null` | Per-item click callback; runs before `onItemClick` at the root level and serves as the sole callback inside submenus |
| `panel` | `(@Composable ColumnScope.(close: () -> Unit) -> Unit)?` | `null` | Custom second-level panel slot (shows a trailing `›`; call `close()` to dismiss the entire menu); active only in [`MochiContextMenu`](context-menu.md) |

### MochiDropdownBehavior

| Parameter | Type | Default | Description |
|---|---|---|---|
| `openMode` | `MochiOpenMode` | `MochiOpenMode.Detach` | `Detach` (panel rests `Gap` outside the button) or `Cover` (panel expands over the button's position) |
| `trigger` | `MochiTrigger` | `MochiTrigger.Press` | `Press` (opens on touch down) or `LongPress` (opens on long press or right-click; tapping also opens when `onClick` is `null`) |
| `pressStyle` | `MochiPressStyle` | `MochiPressStyle.Grow` | `Grow` (scales to `1.06×` with a radial press glow) or `Shrink` (scales to `0.94×`) |
| `itemLayout` | `MochiItemLayout` | `MochiItemLayout.Material` | `Material` (leading icon, trailing check, filled selection pill) or `Ios` (leading check column, trailing icon, no selection fill; liquid glass menus always use leading check and icon columns) |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile: `IosLike`, `Rich`, or `Off` |
| `align` | `MochiAlign` | `MochiAlign.Start` | Horizontal alignment of the panel relative to the button: `Start`, `Center`, or `End` |
| `dismissDelayMillis` | `Long` | `150` | Delay in milliseconds before closing after selection so the selection indicator can settle |
| `liquidCover` | `Boolean` | `true` | Whether liquid glass menus force cover placement: defaults to `true` to expand over the button's position regardless of `openMode`; when `false`, preserves `openMode` (`Detach` opens `8.dp` outside the button while keeping the entry control in place) |

### MochiDropdownPhysics

| Parameter | Type | Default | Description |
|---|---|---|---|
| `fuseRadius` | `Dp` | `28.dp` | Metaball neck radius for `MochiPopoverBox` in `Detach` mode (dropdown menus use a fixed `28.dp` droplet-platter union) |
| `g2Smoothing` | `Float` | `1f` | How smooth the corners are. `0f` gives ordinary rounded corners |
| `gel` | `Float` | `0.6f` | Velocity-driven jelly stretch intensity on `MochiPopoverBox`; `0f` disables |
| `squash` | `Float` | `0.04f` | Anchor swell amplitude while `MochiPopoverBox` opens |
| `rubberMax` | `Dp` | `72.dp` | Maximum rubber-band displacement when dragging outside the panel |

### MochiDropdownColors

| Parameter | Type | Default (`dropdownColors()`) | Description |
|---|---|---|---|
| `buttonColor` | `Color` | `MochiTheme.colorScheme.secondaryContainer` | Button fill color (translucent fills are composited onto opaque `panelColor` as a fallback so the panel shadow never bleeds through) |
| `buttonContentColor` | `Color` | `MochiTheme.colorScheme.onSecondaryContainer` | Foreground text and icon color on the button |
| `panelColor` | `Color` | `surfaceContainerLowest` in light mode, `surfaceContainerHigh` in dark mode | Menu panel fill color |
| `panelContentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Default text and icon color for menu items (switches to `MochiGlassContent.label` in liquid glass mode unless customized) |
| `selectedColor` | `Color` | `MochiDefaults.selectedIndicator()` (`secondaryContainer`) | Pill fill color for the selected row in `MochiItemLayout.Material`, shared with tab bars and reaction bars |
| `selectedContentColor` | `Color` | `MochiDefaults.selectedContent()` (`tabSelected` when specified, otherwise `onSecondaryContainer`) | Foreground color for the selected row in `MochiItemLayout.Material` |
| `highlightColor` | `Color` | `onSurface.copy(alpha = 0.08f / 0.12f)` | Sliding highlight fill under the hovered or pressed row (`0.08f` light, `0.12f` dark) |
| `destructiveColor` | `Color` | `MochiTheme.colorScheme.error` | Foreground color for items with `destructive = true` |
| `shadowColor` | `Color` | `MochiTheme.colorScheme.shadow` | Base color for the two-layer panel shadow |
| `glowColor` | `Color` | `Color.White.copy(alpha = 0.3f / 0.14f)` | Radial press glow color (`0.3f` light, `0.14f` dark) |

## Defaults

`MochiDropdownDefaults` provides dimension constants and factory functions:

### Constants

| Name | Value | Description |
|---|---|---|
| `MenuWidth` | `232.dp` | Default panel width for `MochiDropdown` |
| `IconMenuWidth` | `220.dp` | Default panel width for `MochiIconDropdown` |
| `ItemHeight` | `52.dp` | Menu row height in solid mode |
| `PanelPadding` | `8.dp` | Panel inset on all sides in solid mode |
| `PanelCornerRadius` | `20.dp` | Panel corner radius in solid mode |
| `ButtonCornerRadius` | `10_000.dp` | Default button corner radius (full capsule or circle) |
| `ButtonMinHeight` | `48.dp` | Minimum trigger button height |
| `IconButtonSize` | `48.dp` | Circular icon trigger diameter |
| `ButtonPadding` | `PaddingValues(start = 20.dp, end = 18.dp)` | Horizontal padding for capsule text buttons |
| `Gap` | `8.dp` | Resting gap between button and panel in `Detach` mode |
| `ScreenMargin` | `12.dp` | Minimum clearance from screen edges and system bars |

### Factory Functions

| Name | Value | Description |
|---|---|---|
| `dropdownColors(...)` | `MochiDropdownColors` | Builds standard dropdown colors with per-parameter overrides |
| `iconDropdownColors(buttonColor, buttonContentColor, panelColor)` | `MochiDropdownColors` | Shares one container color (`Color.White` in light mode, `surfaceContainerHighest` in dark mode) between button and panel by default, with per-parameter overrides |
| `behavior(...)` | `MochiDropdownBehavior` | Builds interaction behavior (`Detach`, `Press`, `Start` by default) |
| `iconBehavior(...)` | `MochiDropdownBehavior` | Builds icon dropdown behavior (`MochiOpenMode.Cover` and `MochiAlign.End` by default) |
| `physics(...)` | `MochiDropdownPhysics` | Builds corner continuity, rubber-band, and metaball/jelly parameters |

## Nested Submenus

When `MochiItem.submenu` is non-null, the row displays a trailing `›` chevron and expands a stacked child menu on selection:

- A submenu opens near the item that was tapped, on top of its parent menu.
- The first row of a submenu shows its parent's name. Tapping that row, tapping outside or pressing Back returns to the parent.
- Submenus can be nested. Put their actions in each `MochiItem.onClick`; `onItemClick` only handles the first level.

## Long Lists and Gesture Details

- **Long menus**: the menu avoids screen edges and the keyboard, and opens upward when there isn't room below. With many options it scrolls and only creates the visible ones.
- **Press and slide**: a long menu scrolls automatically when your finger reaches its top or bottom edge. When it opens, the selected option is scrolled into view.
- **Different actions for tap and long press**: pass `onClick` and set `behavior = MochiDropdownDefaults.behavior(trigger = MochiTrigger.LongPress)`. A tap runs the action and a long press opens the menu. Pressing the right mouse button also opens it, without running `onClick`.
- **Closing**: a left or right click outside the menu closes it. With a submenu open, it goes back one level first.

## Liquid Glass

When the theme sets `MochiTheme.materials.menuGlass` and the page provides a background for the glass to show, dropdowns, submenus and [context menus](context-menu.md) are glass. See the [iOS look](../guide/ios-theme.md).

### Layout Metrics (LiquidMenu)

Sizes of the glass menu:

| Name | Value | Description |
|---|---|---|
| Panel corner radius | `32.dp` | Continuous-curvature outer radius of the glass panel |
| Panel & highlight inset | `10.dp` | Vertical list padding and concentric horizontal highlight inset (`22.dp` highlight radius) |
| Minimum row height | `42.dp` | `27.dp` top-to-first-baseline + `15.dp` last-baseline-to-bottom |
| Default width | `250.dp` | Replaces default `menuWidth` when left at `232.dp` or `220.dp` (custom widths are preserved) |
| Horizontal text padding | `28.dp` | Adds a `15.dp` leading checkmark column when any item is selected or checked (checkmark centered at `l / 2 + 6.dp`) |
| Leading icon box | `40.dp` | Shifted `-8.dp` horizontally with a `4.dp` gap to text; both checkmark and icon sit on the leading side with no filled selection pill |

## Page Navigation

Wrap the full destination (outside title bars and scroll containers) in `MochiPageMenuHost` when a toolbar menu should close on the outgoing page while the next destination slides in, keeping the outgoing destination composed during the transition:

```kotlin
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiCompactTitleScaffold

MochiPageMenuHost {
    MochiCompactTitleScaffold(
        title = "Documents",
        actions = {
            MochiBarIconDropdown(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                items = menuItems,
                onItemClick = { index ->
                    menuOpen = false
                    navigator.push(DetailRoute(index))
                },
                navId = "docs.more",
                contentKey = "more",
            ) {
                MochiLucideIcon("ellipsis", contentDescription = "More")
            }
        },
    ) {
        /* Page content */
    }
}
```

- `MochiPageMenuHost(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)`: wrap a page with it when choosing an item opens a new page right away, so the closing menu moves away with the old page.
- By default the glass shows the current page. Page scaffolds and top bars already provide it; wrap custom pages in `MochiPageMenuHost`.

## Requirements and accessibility

- For how glass looks on different devices, see [graphics levels](../guide/compatibility.md). Where it isn't supported, blur or a solid color is used and the controls work the same.
- **Reduce motion**: When system animations are disabled (`mochiReduceMotion()` is `true`), droplet morphing, rubber-band pull, and submenu parent shrink/dim are skipped automatically.
- **Host window**: The window overlay intercepts Back / Escape presses (collapsing active submenus before closing the root menu); on Android it requires a `ComponentActivity` host.
