# Wide screens and landscape

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/wide-screens.md)

## Window and container widths

On Android and desktop, `MochiDefaults` in `ui.feice.mochi.theme` uses available width. Rotating a phone, entering split screen or resizing a desktop window can change its `MochiWidthClass`.

| Width after horizontal safe insets | Class | Default root navigation | List and detail |
|---|---|---|---|
| Below `600dp` | `Compact` | Bottom bar | One pane |
| At least `600dp` and below `840dp` | `Medium` | Rail | One pane |
| At least `840dp` | `Expanded` | Rail | Two panes |

Each scaffold measures its own container. A `900dp` window with an `88dp` rail leaves `812dp` for the page. A [list and detail scaffold](../components/list-detail.md) there still shows one pane.

`availableWidth()` subtracts the left and right insets from the union of `safeDrawing` and `mandatorySystemGestures`. This includes display cutouts and side navigation bars. `widthClass()` classifies this window width. In a nested layout that already handles insets, pass the available `Dp` to `widthClass(width)`.

```kotlin
val window = MochiDefaults.widthClass()
val width = MochiDefaults.availableWidth()
BoxWithConstraints {
    val pane = MochiDefaults.widthClass(maxWidth)
    Text("$window ($width) / $pane ($maxWidth)")
}
```

### Small windows and split screen

By default Android recreates the activity when a small window or split-screen divider is resized. The page may flash, and state not kept with `rememberSaveable` is lost. Declare in `AndroidManifest.xml` that the app handles size changes, and Mochi layouts update to the new width directly:

```xml
<activity
    android:name=".MainActivity"
    android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout" />
```

Do not add this if your app relies on recreation to switch size-specific resources such as `layout-land`.

## Animating layout changes

Provide `LocalMochiReflowSpec` at the app root to share one motion curve across root tabs, the navigation rail and list-detail panes. The catalog uses the same critically damped spring as the home grid, with a 0.35 second response. The default value is `null`. In that case the tab bar keeps its original animation and list-detail panes switch immediately.

```kotlin
val motion = spring<Float>(dampingRatio = 1f, stiffness = MochiMotions.stiffnessFor(0.35f))
CompositionLocalProvider(LocalMochiReflowSpec provides motion) {
    AppContent()
}
```

Use `MochiLazyGridLargeTitleScaffold` for a page with multiple previews and settings. Give each panel its own key and keep the same grid state. Each panel takes its final column width and can cross other panels while moving.

```kotlin
MochiLazyGridLargeTitleScaffold(
    title = "Appearance",
    columns = GridCells.Fixed(if (expanded) 2 else 1),
) {
    item(key = "preview") { Box(Modifier.animateItem()) { Preview() } }
    item(key = "settings") { Box(Modifier.animateItem()) { Settings() } }
}
```

For custom layouts, `mochiReflowProgress(expanded)` goes from 0 for stacked content to 1 for two columns. The first composition and reduced motion go straight to the target. Animate positions to avoid measuring text at a new width every frame.

## Previewing a tablet inside a window

For a fixed-aspect preview on Android, pass the content bounds in host-window pixels as an `IntRect` to `LocalMochiViewportBounds`. Sheets, menus and scrims then stay inside the preview. If the outer container already accounts for the status bar, provide `true` for `LocalMochiIgnoreStatusBarInsets` to avoid adding the inset twice. The defaults are `null` and `false`, respectively.

## Bottom bar, rail or sidebar

Mochi can pick one of the three for the window, or the app can decide.

```kotlin
val placement = MochiNavigationPlacementDefaults.resolve(
    availableWidth = MochiDefaults.availableWidth(),
    hasDirectory = true, // folders, playlists or other second-level entries
)
when (placement) {
    MochiNavigationPlacement.BottomBar -> PhoneLayout()
    MochiNavigationPlacement.Rail -> RailLayout()
    MochiNavigationPlacement.Sidebar -> SidebarLayout()
}
```

| Situation | Automatic result |
|---|---|
| Less than `600dp` available | Bottom bar |
| Only a few top-level destinations | Rail, however wide the window gets |
| A directory to keep on screen, and `840dp` left for the page beside it | Sidebar |
| A directory, but not enough room | Rail |

- Pass `preferred` to fix one, for example `preferred = MochiNavigationPlacement.Rail`. Windows below `600dp` still use the bottom bar.
- The sidebar is assumed to take `320dp`. Pass your own width as `sidebarWidth`.
- If you only switch between the bottom bar and the rail, use `MochiTabScaffold`. It decides for you.
- Show one primary navigation per window. Keep page state outside the `when` so it survives the switch.

In the demo, Theme → Display mode → Navigation offers automatic, rail and sidebar. The option appears on tablets and wide desktop windows.

## Root tabs

[MochiTabScaffold](../components/tabbar.md) switches to a [navigation rail](../components/navigation-rail.md) (`MochiNavigationRail`) at `MochiDefaults.MediumWidth` (`600dp`). By default (`MochiNavigationRailDefaults.DefaultPreset = PillPreset`), the `88dp` edge-docked rail sits on the start side, renders a `56×32dp` `secondaryContainer` pill around the selected icon, shows the label only on the selected item (`selectedLabelOnly = true`), and lets the active page's `MochiTitleBar` scroll-edge material extend across the docked rail without a vertical seam. Configure alternative presets (`TilePreset`, `FloatingPreset`, `IconOnlyPreset`, `AccentOnlyPreset`), section dividers (`railDividersAfter`), or bottom pinned controls (`railFooter` with `MochiNavigationRailItem`) through `MochiTabScaffold`'s `rail*` parameters. The selected tab and each tab's scroll position survive the switch; reselecting the current tab scrolls to the top, and custom scrollers register `MochiTabReselectHandler`.

With the rail, `LocalMochiBottomBarInset` is zero. Custom lists can still use `MochiTabScaffoldDefaults.contentBottomPadding()` to clear the system navigation bar. To keep bottom tabs at all widths, pass `adaptiveNavigation = false`.

```kotlin
MochiTabScaffold(items = tabs, adaptiveNavigation = false) { index ->
    Text(tabs[index].label)
}
```

## Text width and short windows

[Title scaffolds](../components/navbar.md) center their content and cap it at `MochiDefaults.ContentMaxWidth` (`640dp` including `16dp` on each side). Keep this width for forms and reading. For a grid or a preview beside controls, set `LocalMochiContentMaxWidth` on that page. A finite value such as `960.dp` sets a new limit. `Dp.Infinity` removes it. Horizontal safe insets still apply.

```kotlin
CompositionLocalProvider(LocalMochiContentMaxWidth provides Dp.Infinity) {
    MochiLazyLargeTitleScaffold(title = "Library") {
        item { Text("Photos") }
    }
}
```

`MochiDefaults.isCompactHeight()` returns true for a window shorter than `480dp`. Large-title scaffolds then show only the compact top-bar title, keeping the search slot. The height check uses the window, independent of the keyboard inset. Save the selected item and editable values with `rememberSaveable` outside width-dependent branches.

## Overlays

At `600dp` of usable width, a [sheet](../components/sheet.md) centers with at least `16dp` on each side and a maximum width of `640dp`; on desktop windows, `MochiSheetDefaults.ShrinkBackdrop` defaults to `false` so `Modifier.mochiSheetBackdrop(state)` keeps the rear window unscaled (pass `shrink = true` to opt into stacked-card recession). [Dialogs](../components/dialog.md) scroll long content and keep actions in view when space permits. [Menus](../components/dropdown.md) and [popovers](../components/popover.md) account for side insets and the keyboard. Built-in controls display a concentric G2 focus ring (`Modifier.mochiFocusRing`) during keyboard `Tab` and arrow-key navigation while suppressing focus outlines on mouse and touch clicks; desktop JVM windows can pair custom window chrome with `ui.feice.mochi.window.MochiWindowTitleBar(title, modifier, dragModifier, icon, actions)`.

Open **Navigation → Landscape and wide screens** in the demo. Resize the window and compare the reported window width with the content width after changing the limit.
