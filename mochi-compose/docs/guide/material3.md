# Use Mochi in an existing Material 3 app

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/material3.md)

Inside the host’s `MaterialTheme`, wrap a control, settings row or screen in `MochiMaterialTheme`. It maps the current `colorScheme`, `typography` and `shapes` to `MochiTheme`. Keep the host’s window and system bar settings, navigation and overscroll. The bridge leaves `LocalIndication` in place.

## Add the dependency

`mochi-material3` is an optional bridge for using both libraries during migration. Keep the app’s existing Material 3 dependency. AndroidX app modules in this repository can use a project dependency.

```kotlin
dependencies {
    implementation(project(":mochi-material3"))
}
```

The module brings in `mochi-compose`. Using the core library alone does not pull in Material 3.

| Target | Material 3 dependency in this repository |
|---|---|
| AndroidX | `androidx.compose.material3:material3` at `1.4.0` via Compose BOM `2026.02.00` |
| desktop JVM | `org.jetbrains.compose.material3:material3:1.12.0-alpha03` |

## Migrate one screen at a time

1. Keep `MaterialTheme` and wrap a control or screen in `MochiMaterialTheme`. Set `useMochiControls = true` to switch to Mochi rendering and interactions.
2. If the screen only needs the existing colors, read them with `materialMochiColorScheme()`. The screen below uses Mochi typography and continuous corners while keeping the host’s window settings.
3. Once all screens have migrated, use `MochiTheme` at the root. Switch to [system dynamic color](theme.md#system-dynamic-color) or your own `MochiColorScheme`. Depend on `mochi-compose` directly and remove `mochi-material3` and Material 3 after replacing all remaining references.

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.material3.materialMochiColorScheme
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.defaultShapes
import ui.feice.mochi.theme.defaultTextStyles

@Composable
fun MigratedScreen(content: @Composable () -> Unit) {
    MochiHostTheme(
        colors = materialMochiColorScheme(),
        textStyles = defaultTextStyles(),
        shapes = defaultShapes(),
        content = content,
    )
}
```

Android also supports converting a `ColorScheme` outside composition. The desktop bridge uses an alpha release of Material 3 internally and only exposes the composable lookup above.

```kotlin
import androidx.compose.material3.ColorScheme
import ui.feice.mochi.material3.toMochiColorScheme
import ui.feice.mochi.theme.MochiColorScheme

fun appColors(existing: ColorScheme, dark: Boolean): MochiColorScheme =
    existing.toMochiColorScheme(dark)
```

Both functions copy colors by role and preserve app overrides. If omitted, `dark` is inferred by comparing the luminance of `surface` and `onSurface`. An explicit value changes only `isDark`.

## Material 3 to Mochi reference

| Material 3 theme field | Mochi lookup | Mapping |
|---|---|---|
| `MaterialTheme.colorScheme` | `MochiTheme.colorScheme` | Copies 36 matching color roles, including `surfaceContainerLowest` through `surfaceContainerHighest`. `shadow` uses `scrim`. Fixed roles have no matching fields. |
| `MaterialTheme.typography` | `MochiTheme.textStyles` | Keeps the 15 matching styles. `headlineLarge` maps to `largeTitle`, `titleMedium` to `navTitle` and `bodyLarge/Medium/Small` to `body/subhead/footnote`, respectively. |
| `MaterialTheme.shapes` | `MochiTheme.shapes` | Keeps the five sizes from `extraSmall` to `extraLarge`. `largeIncreased` uses `large`, the two larger sizes use `extraLarge` and `full` uses `CircleShape`. |
| `MaterialTheme.motionScheme` | `MochiTheme.motionScheme` | Motion keeps the Mochi defaults. `fastSpatialSpec<Float>()` maps to `fastSpatial`. Drop the `Spec` suffix for other `Float` animations as well. |
| `LocalContentColor.current`, `LocalTextStyle.current` | Same names in `ui.feice.mochi.theme` | The bridge reads the host content color and text style in its scope. |

`MochiMaterialTheme` maps typography, shapes and composition locals. The color conversion functions copy colors only. The table covers common parameters. Mochi uses `ImmutableList` for component list parameters.

| Material 3 | Mochi | Parameter changes |
|---|---|---|
| `Text` | [`ui.feice.mochi.basic.Text`](theme.md) | `text: String`, `color`, `style`, `maxLines`, `overflow`, `softWrap`. Move `fontSize` and `fontWeight` into `style.copy(...)`. |
| `Text(AnnotatedString)` | Foundation `BasicText` | Keep the spans and supply `MochiTheme.textStyles.body` with a text color. For monospaced logs use [`MochiLogView`](../components/log-view.md). |
| `Icon` | [`MochiLucideIcon`](../components/icons.md) | Choose a Lucide `name` and keep `tint` and `contentDescription`. Use Foundation `Image` to keep an existing `ImageVector`. |
| `Surface`, `Card` | [`MochiSurface`](../components/surface.md) | `color`, `contentColor`, `shape`, `onClick`, `enabled`. Use `MochiListSection` for grouped rows. |
| `IconButton`, `FilledIconButton` | [`MochiIconButton`](../components/button.md) | Keep `onClick` and `enabled`. Use `style = MochiButtonStyle.Text` for no fill and `Filled` for a solid fill. The default is `Tonal`. |
| `Button`, `FilledTonalButton`, `OutlinedButton`, `TextButton` | [`MochiButton`](../components/button.md) | Choose `MochiButtonStyle.Filled`, `Tonal`, `Outlined` or `Text`, respectively. Keep `onClick`, `enabled` and `contentPadding`. |
| `FloatingActionButtonMenu` | [`MochiIconDropdown`](../components/dropdown.md) | Use `items` and `onItemClick` for a menu of actions. To keep several floating buttons, manage their expanded state and placement in the app. |
| `FloatingActionButton` | [`MochiFloatingActionButton`](../components/button.md) | Keep `onClick` and icon `content`. Set `size` for the diameter. |
| `DropdownMenu` | [`MochiDropdown`](../components/dropdown.md) | Keep `expanded`, replace `onDismissRequest` with `onExpandedChange`, place the anchor in `buttonContent` and mark the selection with `selectedIndex`. |
| `ExposedDropdownMenuBox` | [`MochiListPickerRow`](../components/list.md) | For read-only selection, supply `options`, `selectedIndex` and `onSelect`. For editable search, keep the query in a `MochiTextField` and filter the choices in the app. |
| `DropdownMenuItem` | [`MochiItem`](../components/dropdown.md) | Map `text` to `label: String` and `leadingIcon` to `icon`. Supply `items` and handle the index in `onItemClick`. |
| `nonInteractiveScrollbar` | `Modifier.mochiScrollIndicator` | Use `interactive = false` with `LazyListState`, `LazyGridState` or `ScrollState`. For the general `ScrollableState` overload, pass `spec = MochiScrollIndicatorSpec(draggable = false)`. |
| `Switch`, `Checkbox` | [`MochiSwitch`, `MochiCheckbox`](../components/switch.md) | `checked`, `onCheckedChange`, `enabled` |
| `Switch`, `Checkbox` | [`M3Switch`, `M3Checkbox`](../components/m3-controls.md) | Same `checked`, `onCheckedChange`, `enabled`; `M3Switch` adds `hapticProfile` and a `thumbContent` icon overload. Native M3 geometry and motion (52×32 track, drag-to-toggle thumb with spring morph, checkmark drawing). Unlike Material 3's `Switch`, `thumbContent` only shows while checked. |
| `TriStateCheckbox` | [`MochiTriStateCheckbox`](../components/switch.md) | Pass `ToggleableState` and `onClick`. A dash marks a mixed selection. |
| `TriStateCheckbox` | [`M3TriStateCheckbox`](../components/m3-controls.md) | Pass `ToggleableState` and `onClick`. A centered horizontal line marks a mixed selection. |
| `RadioButton` | [`MochiRadioButton`](../components/radio-button.md) | `selected`, `onClick`, `enabled` |
| `HorizontalDivider`, `VerticalDivider` | [`MochiHorizontalDivider`, `MochiVerticalDivider`](../components/surface.md) | `thickness`, `color` |
| `Slider` | [`MochiSlider`](../components/slider.md) | `value`, `onValueChange`, `valueRange`, `steps`, `onValueChangeFinished` |
| `Slider` | [`M3Slider`](../components/m3-controls.md) | Same `value`, `onValueChange`, `valueRange`, `steps`, `onValueChangeFinished`. Native M3 Expressive geometry (16dp track, 4×44dp handle that narrows while pressed, stop indicators, value bubble). A `M3SliderState` twin overload is available. |
| `RangeSlider` | [`M3RangeSlider`](../components/m3-controls.md) | `value: ClosedFloatingPointRange<Float>` and `onValueChange` with the same extras as `M3Slider`. Handles block each other and cannot cross. A `M3RangeSliderState` twin overload is available. |
| `TextField`, `OutlinedTextField` | [`MochiTextField`](../components/textfield.md) | Keep `value` and `onValueChange`. Rename `leadingIcon` and `trailingIcon` to `leading` and `trailing`. Combine `isError` and the error message in `error: String?`. Pass a string for `placeholder`. |
| `SearchBar` | [`MochiSearchBar`](../components/navbar.md#mochisearchbar) | `query`, `onQueryChange`, `onSearch`, `onCancel` |
| `ListItem` | [`MochiListRow`](../components/list.md) | Pass `headlineContent` and `supportingContent` as `title` and `subtitle` strings. Use `leading` and `trailing` for the side slots. |
| `FilterChip` | [`MochiChip`](../components/chip.md) | `label: String`, `selected`, `onClick`, `leadingIcon` |
| `Badge`, `BadgedBox` | [`MochiBadge`, `MochiBadgedBox`](../components/badge.md) | Pass a string in `text` or `badge`. Pass `null` to hide it. |
| `AlertDialog` | [`MochiDialog`](../components/dialog.md) | Set `visible`, keep `onDismissRequest`, map `text` to `message` and pass confirm and cancel buttons as `MochiDialogAction` entries in `actions`. |
| `ModalBottomSheet` | [`MochiSheet`](../components/sheet.md) | Use `MochiSheetState` and `onDismiss`. Put long lists in `MochiLazySheetScaffold`. |
| `SnackbarHost`, `showSnackbar` | [`MochiToastHost`](../components/toast.md) | Create state with `rememberMochiToastState()`. Use `show` to replace the current toast, `showUndo` for an undo action or `enqueue` to wait in line. It returns `Unit` when the toast ends. |
| `LinearProgressIndicator` | [`MochiProgressBar`](../components/refresh.md) | Replace `progress = { fraction }` with `progress = fraction`. Omit it for indeterminate progress. |
| `CircularProgressIndicator` | [`MochiProgressRing`](../components/refresh.md) | Pass `progress = fraction` or `progress = null` for indeterminate progress. Keep `strokeWidth`. |
| `TooltipBox`, `PlainTooltip` | [`MochiTooltip`](../components/tooltip.md) | Pass the label as `text` and use the trailing slot for the anchor. |
| `TabRow`, `Tab` | [`MochiTabRow`](../components/tab-row.md) | Use a list of labels for `tabs`, map `selectedTabIndex` to `selectedIndex` and handle taps in `onSelect`. |
| `NavigationBar`, `NavigationRail` | [`MochiTabBar`](../components/tabbar.md), [`MochiNavigationRail`](../components/navigation-rail.md) | Supply a list of `MochiTabItem` entries in `items`, using `selectedIndex` and `onSelect` (`MochiNavigationRail` defaults to `PillPreset` with `selectedLabelOnly = true`; pass `preset = MochiNavigationRailDefaults.TilePreset` to show all labels). |
| `ModalNavigationDrawer` | [`MochiSidebarLayout`](../components/sidebar.md) | Pass `state` from `rememberMochiSidebarState()` in place of `drawerState`. Rename `drawerContent` to `sidebar`. |
| `Scaffold`, `TopAppBar` | [`MochiCompactTitleScaffold`, `MochiTitleBar`](../components/navbar.md) | Use the title bar alone with an existing scroll container. Pass a string for `title` and keep `navigationIcon` and `actions`. |
| `ripple()` | [`mochiPressIndication()`](custom-controls.md) | Pass it to Foundation’s `indication` and keep the existing `interactionSource`. |
| `LoadingIndicator` | `MochiMorphIndicator` | Keep `color`. For determinate progress, pass `progress = { fraction }`. |
| `LinearWavyProgressIndicator` | [`MochiWavyProgressBar`](../components/refresh.md) | Supply a `Float` or `null` for `progress`. Use `strokeWidth` for track thickness. |
| `SecondaryTabRow`, `SecondaryScrollableTabRow` | [`MochiTabRow`](../components/tab-row.md) | Use the tab parameters above. Set `scrollable = true` for horizontal scrolling. |
| `NavigationRailItem` | [`MochiTabItem`, `MochiNavigationRailItem`](../components/navigation-rail.md) | Put primary destinations in `items: ImmutableList<MochiTabItem>`; use `MochiNavigationRailItem` inside the rail's `footer` slot for pinned bottom actions. |
| `NavigationDrawerItem` | `MochiSidebarItem` | Map `label` to `title` and `icon` to `leading`. Keep `selected` and `onClick`. |
| `RichTooltip` | [`MochiTipPopover`](../components/popover.md) | Pass `title` and `message`, then control visibility with `visible` and `onVisibleChange`. |
| `SingleChoiceSegmentedButtonRow` | [`MochiSegmentedControl`](../components/segmented.md) | Pass labels in `items` and manage selection with `selectedIndex` and `onSelect`. |
| `PullToRefreshBox` | [`rememberMochiRefreshState`](../components/refresh.md) | Pass a shared `overscroll` and a suspending `onRefresh` callback. Show progress with `MochiRefreshIndicator`. |
| `ButtonDefaults.buttonColors()`, `IconButtonDefaults.iconButtonColors()` | `MochiButtonDefaults.colors(style)` | In `copy`, map `containerColor` and `contentColor` to `container` and `content`. For disabled colors, use `disabledContainer` and `disabledContent`. |
| `lightColorScheme`, `darkColorScheme` | Same names in `ui.feice.mochi.theme` | Generate a scheme with `keyColor`, `style` and `contrastLevel`. Override individual roles with `copy`. |
| `dynamicLightColorScheme`, `dynamicDarkColorScheme` | `dynamicMochiColorScheme` | In composition, pass `dark = false` or `dark = true`, respectively. Omit the flag to follow the system. |

For continuous output, pass `lines` to [`MochiLogView`](../components/log-view.md) to avoid concatenating the entire log into a single `Text`. Set `followTail = true` to follow new entries.

## Replace one switch

This settings row keeps Material 3’s `Text` and replaces only the switch with `MochiSwitch`. The caller still supplies the checked state and callback.

```kotlin
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.material3.MochiMaterialTheme

@Composable
fun SyncSetting(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row {
        Text("Sync")
        MochiMaterialTheme {
            MochiSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
```

The bridge reads Material 3’s `LocalContentColor` and `LocalTextStyle`. Delegated buttons and icon buttons copy both values again inside their content slots. Mochi text and icons in those slots inherit the button’s current content color, and text inherits the host’s text style. The surrounding Material 3 values stay unchanged.

The bridge uses the core library’s `MochiHostTheme` to scope the theme and `MochiHostControls` to supply host controls. Material 3 apps only need to call `MochiMaterialTheme`. [MaterialHostTest](../../mochi-material3/src/androidUnitTest/kotlin/ui/feice/mochi/material3/MaterialHostTest.kt) shows mixed controls and a light-to-dark theme change.

## MochiMaterialTheme parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `dark` | `Boolean` | `surface.luminance() < onSurface.luminance()` | Uses the host’s color scheme. Passing a dark mode flag changes Mochi’s `isDark` flag without recoloring the palette. |
| `materials` | `MochiMaterials` | `MochiMaterials(scrollEdge = null)` | Glass and scroll-edge blur are off by default. |
| `useMochiControls` | `Boolean` | `false` | Pass `true` to use Mochi rendering and interactions for the controls below while keeping the host theme. |
| `content` | `@Composable () -> Unit` | Required | Both libraries’ components can share this scope. |

## Which controls delegate by default

With `useMochiControls = false`, the following controls delegate to Material 3 by default.

| Mochi control | When it delegates |
|---|---|
| [`MochiButton` and `MochiIconButton`](../components/button.md) | Solid, outlined and text styles with default press behavior. Mochi handles explicit glass styles, glass bar controls and custom press behavior. |
| [`MochiSwitch`](../components/switch.md) | Uses `Switch` when `gel`, `hapticProfile` and `colors.thumbShadow` keep their defaults. |
| [`MochiSlider`](../components/slider.md) | Uses `Slider` with the same three defaults, a finite positive range span, `origin = null` and empty `detents`. Supports `steps`. |

Clickable [`MochiListRow` and `MochiListButton`](../components/list.md) keep their Mochi layout. Compose’s `Modifier.clickable` handles taps and uses the host’s `LocalIndication` for press feedback. Mochi skips its own row highlight.

By default, `MochiMaterialTheme` provides `LocalMochiReduceMotion = true` and `MochiShadows.None` throughout its content. Reduced motion affects only Mochi components that read this value. Material 3 animations and controls outside the scope are unaffected. `M3Switch`, `M3Checkbox` and `M3TriStateCheckbox` ignore the forced value and follow the reduce-motion setting outside the bridge (explicitly provided by the app or the system animator setting). Nested bridges use the outermost bridge's captured value; a `LocalMochiReduceMotion` provider between the bridge and an M3 control has no effect on M3 controls.

To use Mochi interactions and shadows for the switch above, change the wrapper to `MochiMaterialTheme(useMochiControls = true)`. This preserves the parent’s `LocalMochiReduceMotion`, including an explicit `true`. A value of `null` follows the system setting.

## Enable glass or blur separately

Set `materials` on `MochiMaterialTheme` independently of `useMochiControls`. `mochiGlassMaterials()` enables both glass and scroll-edge blur by default.

- For scroll-edge blur alone, pass `MochiMaterials()`. Its `scrollEdge` defaults to `MochiScrollEdge.Default`.
- For glass alone, pass `mochiGlassMaterials(scrollEdge = null)`. Body buttons also require an explicit `MochiButtonStyle.Glass` or `MochiButtonStyle.ProminentGlass`. Without `controlGlass`, they fall back to `Tonal` and `Filled` respectively. Floating bars need a [backdrop](effects.md) to refract scrolling content.
