# Buttons

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/button.md)

Buttons trigger an action. `MochiButton` shows text and `MochiIconButton` shows an icon.

## Quick example

<!-- snippet: button -->
```kotlin
MochiButton(onClick = { save() }) {
    Text("Save track")
}
```

## Overview

Use `MochiDownloadButton` to show download progress, the `MochiBarButton` family in top bars, and `MochiBackButton` for going back.

A pressed button grows slightly and glows. Dragging off it before releasing cancels the click. Inside a `MochiButtonGroup`, the pressed button joins with neighbors of the same kind.

In a scrolling page, the click is canceled once scrolling starts. With `yieldToScroll = true` it is canceled as soon as the finger moves a little, which suits buttons in a horizontally scrolling list.

`MochiButtonStyle` decides whether a button is solid or glass. `Filled`, `Tonal`, `Outlined` and `Text` are solid; `ProminentGlass` and `Glass` are glass, and become `Filled` and `Tonal` when the theme has no glass. Top bar buttons follow the theme automatically.

## Choosing buttons and page composition

Match button size and form to the action's role and the screen's visual focal point instead of defaulting every control to `"leading icon + label"` or full-width twin pills:

| Scenario | Recommended form | Composition notes |
|---|---|---|
| Single in-page primary action (play / pause, start recording, shutter, cast connect) | `MochiHeroIconButton` (`64.dp` `IconSizeLarge` and `Filled` by default; pass `72.dp` `IconSizeHero` on full-screen stages) | The large circular icon-only button is the visual anchor, placed directly on the page background; flanking secondary actions use `48.dp` (`IconSize`) or `36.dp` (`IconSizeSmall`) icon-only buttons to set the size hierarchy |
| Floating primary action over scrolling content (compose note, add photo) | `MochiFloatingActionButton` (`56.dp` `FloatingActionSize` default) | Place in the `toolbar` slot of `MochiToolbarScaffold`; refracts live scrolling content when `controlGlass` is enabled and draws a dual-layer elevated shadow in solid mode |
| Universal single-action glyph (close, add, send, share, refresh, favorite) | `MochiIconButton` (`48.dp` default) or top-bar `MochiBarIconButton` (`44.dp`) | Prefer icon-only with `contentDescription` rather than pairing an icon and text |
| Several common actions side by side (share, download, more) | `MochiLabeledIconButton`, and `MochiLabeledIconDropdown` for the one that opens a menu | Keep each label to one or two words and split the width with `weight` |
| Specific action that needs words (`"Save track"`, `"Export logs"`, `"Retry"`) | Text-only `MochiButton` | Write a concrete `"Verb + Object"` label without a leading icon by default; wrap natural content width (centered or start-aligned), reserving `fillMaxWidth()` for bottom form submissions |
| Paired controls acting on the same target (undo / redo, decrement / increment, text formatting) | `MochiButtonGroup` (or `MochiBarGroup` for adjacent bar items) | Group only semantically paired actions that need metaball fusion; independent primary and secondary actions keep their natural widths instead of equal-width twin capsules |

## Usage

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiFloatingActionButton
import ui.feice.mochi.basic.MochiHeroIconButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

// 1. Unboxed focal stage: generous whitespace + MochiHeroIconButton flanked by 48dp secondary actions
Column(
    modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = MochiDefaults.SectionSpacing),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(24.dp),
) {
    MochiCounterText(elapsedSeconds, style = MochiTheme.textStyles.displaySmall, format = { "${it / 60}:${"%02d".format(it % 60)}" })
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiIconButton(onClick = { onRewind() }, style = MochiButtonStyle.Tonal) {
            MochiLucideIcon("skip-back", style = MochiIconStyle.Filled, size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Previous")
        }
        MochiHeroIconButton(onClick = { playing = !playing }) {
            MochiBlurCrossfade(playing) { isPlaying ->
                MochiLucideIcon(
                    if (isPlaying) "pause" else "play",
                    style = MochiIconStyle.Filled,
                    size = MochiButtonDefaults.IconGlyphLarge,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                )
            }
        }
        MochiIconButton(onClick = { onForward() }, style = MochiButtonStyle.Tonal) {
            MochiLucideIcon("skip-forward", style = MochiIconStyle.Filled, size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Next")
        }
    }
}

// 2. Floating primary action over scrolling content: live liquid glass refraction
MochiToolbarScaffold(
    toolbar = {
        MochiFloatingActionButton(
            onClick = { onCreateNote() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(MochiDefaults.PageHorizontalPadding),
        ) {
            MochiLucideIcon("plus", size = MochiButtonDefaults.IconGlyphFloating, contentDescription = "Create")
        }
    },
) {
    NotesList()
}

// 3. Text-only action button: natural content width, no redundant leading icon
MochiButton(onClick = { onSave() }) {
    Text("Save Track")
}

// 4. Semantically paired actions: fuse with a metaball neck inside MochiButtonGroup
MochiButtonGroup {
    MochiIconButton(onClick = { onUndo() }) {
        MochiLucideIcon("undo-2", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Undo")
    }
    MochiIconButton(onClick = { onRedo() }) {
        MochiLucideIcon("redo-2", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Redo")
    }
}
```

Buttons provide their active foreground color through `LocalContentColor`, which `Text` and `MochiLucideIcon` read automatically. Unless multi-line parameters or line breaks are specified explicitly, `Text` inside `MochiButton` defaults to a single line, scaling down to `0.8f` before truncating with an ellipsis.

Buttons read their enabled and disabled foregrounds from `MochiButtonColors.content` and `disabledContent`. When you change the background, check label and icon contrast in both states. For hold-to-confirm buttons, also check the label against the progress fill.

## Labeled icon buttons

When several common actions sit side by side, `MochiLabeledIconButton` adds a short label below the circular icon. If the last one, such as "More", opens a menu, use `MochiLabeledIconDropdown`.

```kotlin
Row(Modifier.fillMaxWidth()) {
    MochiLabeledIconButton(
        onClick = { onShare() },
        label = "Share",
        modifier = Modifier.weight(1f),
    ) { MochiLucideIcon("share", size = MochiButtonDefaults.IconGlyphMedium) }
    MochiLabeledIconButton(
        onClick = { onDownload() },
        label = "Download original",
        modifier = Modifier.weight(1f),
    ) { MochiLucideIcon("download", size = MochiButtonDefaults.IconGlyphMedium) }
    MochiLabeledIconDropdown(
        expanded = moreOpen,
        onExpandedChange = { moreOpen = it },
        items = persistentListOf(MochiItem("Copy link"), MochiItem("Delete", destructive = true)),
        onItemClick = { index -> onMenuAction(index) },
        label = "More",
        modifier = Modifier.weight(1f),
    ) { MochiLucideIcon("ellipsis", size = MochiButtonDefaults.IconGlyphMedium) }
}
```

Give every button the same `weight` to split the width evenly. Keep the default top alignment of `Row`, so icons stay level even when labels wrap differently.

A label takes up to two lines and then ends with an ellipsis. Tapping the icon or the label does the same thing. Screen readers read only `label`, so the icon needs no `contentDescription`.

The label color follows `LocalContentColor`. Provide a light color there when the buttons sit on a photo or camera view.

## Destructive buttons

For actions that are hard to undo, such as deleting or signing out, `MochiButtonDefaults.destructiveColors()` gives them the error color. Pass the same style you give the button.

```kotlin
MochiButton(onClick = { onDelete() }, colors = MochiButtonDefaults.destructiveColors()) {
    Text("Delete photo")
}

MochiIconButton(
    onClick = { onDelete() },
    style = MochiButtonStyle.Tonal,
    colors = MochiButtonDefaults.destructiveColors(MochiButtonStyle.Tonal),
) {
    MochiLucideIcon("trash", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Delete")
}
```

Use `Filled` for the main destructive action on a page, and `Tonal` or `Text` otherwise. Dialogs and menus don't need these colors: use `MochiDialogActionRole.Destructive` and `MochiItem(destructive = true)`.

## Parameters

### MochiButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state; switches to disabled colors and disables input when `false` |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | Visual style controlling default colors and body liquid glass rendering |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Container, content, outline, pressed overlay, glow, and disabled colors |
| `cornerRadius` | `Dp?` | `null` | Corner radius; draws a capsule when `null` or a rounded rectangle when specified |
| `contentPadding` | `PaddingValues` | `MochiButtonDefaults.ContentPadding` | Inner padding around content (`24.dp` horizontal, `12.dp` vertical by default; when using the default token under bounded width, horizontal padding compresses symmetrically down to `12.dp`) |
| `minHeight` | `Dp` | `MochiButtonDefaults.Height` | Minimum button height (`48.dp` by default; use `44.dp` `MochiBarButton` in top bars) |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.behavior()` | Press scale, follow offset, cancel slop, growth cap, fusion group, and scroll handoff for solid buttons |
| `content` | `@Composable RowScope.() -> Unit` | Required | Horizontally centered row slot with `8.dp` spacing between items |

### MochiIconButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Tonal` | Button style, tonal by default |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Button color set |
| `cornerRadius` | `Dp?` | `null` | Corner radius; draws a circle when `null` or a rounded square when specified |
| `size` | `Dp` | `MochiButtonDefaults.IconSize` | Width and height of the button (`48.dp` by default; sizes below `44.dp` automatically expand touch bounds to `44.dp`) |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.behavior()` | Press and group fusion parameters |
| `content` | `@Composable () -> Unit` | Required | Centered icon content |

### MochiLabeledIconButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Called when the icon or label is tapped |
| `label` | `String` | Required | Text below the icon, also read by screen readers |
| `modifier` | `Modifier` | `Modifier` | Modifier for the icon and label together |
| `enabled` | `Boolean` | `true` | Whether the button is enabled; the icon and label both fade when `false` |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Tonal` | Style of the circular button |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Colors of the circular button |
| `size` | `Dp` | `MochiButtonDefaults.IconSize` | Diameter of the circular button, excluding the label |
| `icon` | `@Composable () -> Unit` | Required | Centered icon |

### MochiLabeledIconDropdown

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the menu is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Called when the menu should open or close |
| `items` | `ImmutableList<MochiItem>` | Required | Menu items |
| `onItemClick` | `(Int) -> Unit` | Required | Called with the index of the chosen item |
| `label` | `String` | Required | Text below the icon, also read by screen readers |
| `modifier` | `Modifier` | `Modifier` | Modifier for the icon and label together |
| `enabled` | `Boolean` | `true` | Whether the button is enabled; an open menu closes when this becomes `false` |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Tonal` | Style of the circular button |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Colors of the circular button |
| `size` | `Dp` | `MochiButtonDefaults.IconSize` | Diameter of the circular button, excluding the label |
| `icon` | `@Composable () -> Unit` | Required | Centered icon |

### MochiHeroIconButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | Hero button style (solid primary fill by default; pass `ProminentGlass` for body glass) |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Button color set |
| `size` | `Dp` | `MochiButtonDefaults.IconSizeLarge` | Circle diameter (`64.dp` by default; pass `IconSizeHero` `72.dp` on full-screen stages) |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.heroBehavior()` | Large-circle press physics preset (`maxGrow = 8.dp`, `follow = 5.dp`, `cancelSlop = 56.dp`) |
| `content` | `@Composable () -> Unit` | Required | Centered icon content (pair with `IconGlyphLarge` or `IconGlyphHero`) |

### MochiFloatingActionButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button (`mochiNavOccluder()` is attached automatically) |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `size` | `Dp` | `MochiButtonDefaults.FloatingActionSize` | Circle diameter (`56.dp` by default) |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(MochiButtonStyle.Filled)` | Button colors; tints the live backdrop glass with `container` when bar glass is active |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.heroBehavior()` | Press physics used in solid fallback mode |
| `navId` | `String?` | `null` | Shared-bar transition ID; leave `null` for standard bottom-end floating buttons |
| `contentKey` | `Any?` | `null` | Icon identity key paired with `navId` |
| `content` | `@Composable () -> Unit` | Required | Centered icon content (pair with `IconGlyphFloating` `24.dp`) |

### MochiButtonGroup

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the group container |
| `spacing` | `Dp` | `8.dp` | Horizontal spacing between adjacent buttons |
| `behavior` | `MochiButtonGroupBehavior` | `MochiButtonDefaults.groupBehavior()` | Metaball neck radius, reach distance, neighbor attraction, and cross-kind fusion behavior |
| `content` | `@Composable RowScope.() -> Unit` | Required | Row slot holding `MochiButton` or `MochiIconButton` children; `MochiButton` items automatically match the tallest item height in the row |

### MochiButtonStyle

| Name | Value | Description |
|---|---|---|
| `Filled` | Solid | Primary solid fill (`primary` / `onPrimary`), solid regardless of theme glass settings |
| `Tonal` | Solid | Secondary container fill (`secondaryContainer` / `onSecondaryContainer`; `0.5f` container alpha inside glass sheets), always solid |
| `Outlined` | Solid | Transparent container with a `1.dp` `outlineVariant` border and `10%` primary pressed overlay |
| `Text` | Solid | Borderless transparent button with a `10%` primary pressed overlay |
| `Glass` | Glass | Glass button for secondary actions. Shown as `Tonal` when the theme has no control glass |
| `ProminentGlass` | Glass | Tinted glass button for the main action. Shown as `Filled` when the theme has no control glass |

`MochiButtonStyle` exposes two helper properties:

- `isGlass: Boolean`: `true` when the style is `Glass` or `ProminentGlass`.
- `solid: MochiButtonStyle`: Returns the solid fallback style (`ProminentGlass` maps to `Filled`, `Glass` maps to `Tonal`, and solid styles return `this`).

### MochiButtonBehavior

Create an instance with `MochiButtonDefaults.behavior(...)` or `MochiButtonDefaults.heroBehavior(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `pressScale` | `Float` | `1.08f` | Target scale factor while pressed on solid buttons |
| `follow` | `Dp` | `4.dp` (`5.dp` in `heroBehavior`) | Maximum follow shift toward the finger during a press drag |
| `cancelSlop` | `Dp` | `48.dp` (`56.dp` in `heroBehavior`) | Distance outside the button bounds past which releasing cancels the click |
| `maxGrow` | `Dp` | `6.dp` (`8.dp` in `heroBehavior`) | Maximum per-side expansion while pressed so wide buttons stay within card edges (dialogs use `3.dp`; pass `Dp.Unspecified` for uncapped scaling) |
| `fuseGroup` | `Any?` | `null` | Explicit fusion group key inside `MochiButtonGroup`; when `null`, buttons match automatically by equal `container`, `content`, and glass material |
| `yieldToScroll` | `Boolean` | `false` | Set `true` inside horizontally scrollable rows or chip strips so pointer movement past `touchSlop` releases deformation and hands the gesture to parent scrolling |

### MochiButtonGroupBehavior

Create an instance with `MochiButtonDefaults.groupBehavior(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `fuseRadius` | `Dp` | `20.dp` | Maximum radius of the metaball neck; `0.dp` disables fusion |
| `reach` | `Dp` | `20.dp` | Maximum edge-to-edge gap within which a pressed button connects to a neighbor |
| `attraction` | `Dp` | `3.dp` | Maximum distance neighbors lean toward a pressed button |
| `fuseAcrossKinds` | `Boolean` | `false` | Fuses all adjacent buttons regardless of color or `fuseGroup` when `true`; fuses only matching kinds by default |

### MochiButtonColors

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | Varies by `style` | Container fill color when enabled |
| `content` | `Color` | Varies by `style` | Text and icon tint color when enabled |
| `outline` | `Color` | Varies by `style` | `1.dp` border stroke color (`outlineVariant` for `Outlined`, transparent otherwise) |
| `pressedContainer` | `Color` | Varies by `style` | Overlay drawn on press for transparent-container styles (`Outlined` and `Text`) |
| `glow` | `Color` | Varies by `style` | Radial press highlight color; `alpha` sets peak brightness |
| `disabledContainer` | `Color` | Varies by `style` | Container fill color when disabled |
| `disabledContent` | `Color` | `onSurface` (`38%`) | Content color when disabled |

## Defaults

`MochiButtonDefaults` provides dimension tokens and factory functions:

| Name | Value | Description |
|---|---|---|
| `Height` | `48.dp` | Default `minHeight` for `MochiButton` |
| `IconSizeSmall` | `36.dp` | Compact secondary icon-button size (touch bounds automatically expand to at least `44.dp`) |
| `IconSize` | `48.dp` | Default regular `size` for `MochiIconButton` |
| `FloatingActionSize` | `56.dp` | Default circle diameter for `MochiFloatingActionButton` |
| `IconSizeLarge` | `64.dp` | Default circle diameter for `MochiHeroIconButton` |
| `IconSizeHero` | `72.dp` | Full-screen media, recorder, or shutter stage hero circle diameter |
| `IconGlyphSmall` / `IconGlyphMedium` / `IconGlyphFloating` / `IconGlyphLarge` / `IconGlyphHero` | `18.dp` / `22.dp` / `24.dp` / `28.dp` / `32.dp` | Recommended inner icon glyph sizes matching the five circular button size tiers |
| `ContentPadding` | `PaddingValues(horizontal = 24.dp, vertical = 12.dp)` | Default inner padding for `MochiButton` |
| `BarItemSize` | `44.dp` | Shared height and circle diameter for top-bar buttons and bar groups |
| `BarHorizontalPadding` | `16.dp` | Horizontal bar inset aligning outer button edges with list cards below |
| `BarContentPadding` | `PaddingValues(horizontal = 16.dp)` | Horizontal padding for `MochiBarButton` |
| `colors(style: MochiButtonStyle = MochiButtonStyle.Filled)` | `MochiButtonColors` | Default body button colors for a `MochiButtonStyle` |
| `destructiveColors(style: MochiButtonStyle = MochiButtonStyle.Filled)` | `MochiButtonColors` | Colors for destructive actions: `error` / `onError` for `Filled` and `ProminentGlass`, and `error` text on the usual container for the other styles |
| `barColors()` | `MochiButtonColors` | Top-bar button colors (`surfaceContainerLowest` in light mode, `surfaceContainerHigh` in dark mode), opaque on every top-bar style, including frosted, gradient blur and translucent fade |
| `behavior(...)` / `heroBehavior(...)` | `MochiButtonBehavior` | Factory functions for standard and large hero button press physics |
| `groupBehavior(fuseRadius = 20.dp, reach = 20.dp, attraction = 3.dp, fuseAcrossKinds = false)` | `MochiButtonGroupBehavior` | Factory function for button-group metaball fusion, reach, and neighbor attraction |

## Button Groups and Metaball Fusion

The group draws the backgrounds of its buttons, so don't add your own. Where the [merging effect](../guide/effects.md) isn't supported, buttons keep their separate shapes.

By default, only neighbors with the same colors and style join, so buttons with different meanings such as "Cancel" and "Delete" stay apart. To join buttons with different colors, give them the same `fuseGroup`. To join every button in the group, pass `MochiButtonDefaults.groupBehavior(fuseAcrossKinds = true)`.

## Bar buttons

Top bars and sheet headers use buttons `44.dp` high. When disabled, only the text or icon fades; the background stays the same.

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon

// Single text capsule ("Edit" -> "Done" crossfades via MochiBlurText)
MochiBarButton(
    text = if (editing) "Done" else "Edit",
    onClick = { editing = !editing },
    navId = "notes.edit",
)

// Two or more adjacent icon actions share one capsule group
MochiBarGroup(navId = "notes.actions") {
    MochiBarGroupItem(
        onClick = { onShare() },
        navId = "notes.share",
        contentKey = "share",
    ) {
        MochiLucideIcon("share", size = 22.dp, contentDescription = "Share")
    }
    MochiBarGroupDropdownItem(
        expanded = menuOpen,
        onExpandedChange = { menuOpen = it },
        items = persistentListOf(MochiItem("Pin"), MochiItem("Delete", destructive = true)),
        onItemClick = { index -> onMenuAction(index) },
        navId = "notes.more",
        contentKey = "more",
    ) {
        MochiLucideIcon("ellipsis", size = 22.dp, contentDescription = "More")
    }
}

// Standalone menu button in a bar: use the circular MochiBarIconDropdown
MochiBarIconDropdown(
    expanded = menuOpen,
    onExpandedChange = { menuOpen = it },
    items = persistentListOf(MochiItem("Sort By"), MochiItem("Select")),
    onItemClick = { index -> onMenuAction(index) },
    navId = "notes.more",
    contentKey = "more",
) {
    MochiLucideIcon("ellipsis", size = 22.dp, contentDescription = "More")
}
```

For a single menu button in a top bar, use `MochiBarIconDropdown`. `MochiBarGroup` is for two or more buttons; with only one it turns into an oval. For a menu inside a group, use `MochiBarGroupDropdownItem`; see [dropdowns](dropdown.md). `MochiBackButton` goes to the previous page, or performs the system back on the first page.

### MochiBarButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Button label; label changes crossfade with blur via `MochiBlurText` |
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Bar button colors; custom opaque/translucent accent containers tint bar glass |
| `navId` | `String?` | `null` | Shared-toolbar transition ID; internally uses `text` as `contentKey` |

### MochiBarIconButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Bar button colors |
| `navId` | `String?` | `null` | Shared-toolbar transition ID |
| `contentKey` | `Any?` | `null` | Icon identity key; matching keys across pages with the same `navId` travel intact without blur-replacing |
| `content` | `@Composable () -> Unit` | Required | Centered icon inside the `44.dp` circular button |

### MochiBarIconDropdown

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the dropdown menu is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when expansion state changes |
| `items` | `ImmutableList<MochiItem>` | Required | Menu items |
| `onItemClick` | `(Int) -> Unit` | Required | Callback invoked with the clicked item index |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `selectedIndex` | `Int` | `-1` | Selected item index, or `-1` for an action menu without selection state |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Bar button colors |
| `navId` | `String?` | `null` | Shared-toolbar transition ID |
| `contentKey` | `Any?` | `null` | Icon identity key |
| `icon` | `@Composable () -> Unit` | Required | Centered icon inside the `44.dp` circular button |

### MochiBarGroup

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the group capsule |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Shared capsule colors |
| `navId` | `String?` | `null` | Shared-toolbar ID for the group capsule shape (can morph into a single round button on another page) |
| `content` | `@Composable RowScope.() -> Unit` | Required | Row slot holding `MochiBarGroupItem` and `MochiBarGroupDropdownItem` children |

### MochiBarGroupItem

Declared as `RowScope.MochiBarGroupItem` for use inside `MochiBarGroup`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the item slot |
| `enabled` | `Boolean` | `true` | Controls the enabled state; dims the item icon alpha when `false` |
| `navId` | `String?` | `null` | Shared-toolbar transition ID for this item's icon |
| `contentKey` | `Any?` | `null` | Icon identity key |
| `width` | `Dp` | `44.dp` | Hit-target width of the item cell |
| `content` | `@Composable () -> Unit` | Required | Centered icon content |

### MochiBarGroupDropdownItem

With `onClick`, a tap runs the action and a long press or right-click opens the menu. Omit it or pass `null` to open the menu on press.

Use the overload with `onDismissComplete` to update the items after the menu closes and returns control to the button group. Reopening during the closing animation cancels the previous dismissal callback.

Declared as `RowScope.MochiBarGroupDropdownItem` for use inside `MochiBarGroup`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the dropdown menu is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when expansion state changes |
| `items` | `ImmutableList<MochiItem>` | Required | Menu items |
| `onItemClick` | `(Int) -> Unit` | Required | Callback invoked with the clicked item index |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the item slot |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `selectedIndex` | `Int` | `-1` | Selected item index |
| `navId` | `String?` | `null` | Shared-toolbar transition ID for this item's icon |
| `contentKey` | `Any?` | `null` | Icon identity key |
| `width` | `Dp` | `44.dp` | Hit-target width of the item cell |
| `icon` | `@Composable () -> Unit` | Required | Centered icon content |

### Shared Toolbar and Navigation IDs

To keep a top bar button in place while pages change, give it a `navId` and give its icon a `contentKey`. Buttons with the same purpose on two pages share one `navId`; don't repeat an ID within a page. `MochiBackButton` handles this itself, and pages that expand from a card don't need it. See [Navigation → Shared top bar](../guide/navigation.md#shared-toolbar).

## Liquid Glass

### Body Glass vs. Solid Styles

For a glass button, set `style` to `ProminentGlass` (main action) or `Glass` (secondary action) and enable `MochiTheme.materials.controlGlass` in the theme. Without it the matching solid style is shown, so you don't need to check.

Glass buttons inside page content show the page background color, not content scrolling behind them:

- Translucent button colors are blended with the page background before becoming glass.

A group can mix solid and glass buttons. Neighboring glass buttons with the same material join when pressed.

### Press and Drag Physics (_UIFlexInteraction)

Glass buttons have their own press animation and ignore `pressScale`, `maxGrow` and `follow` in `MochiButtonBehavior`:

- Pressing enlarges the whole button, more noticeably on small ones.
- Dragging stretches and moves it slightly toward the finger. `cancelSlop` still decides whether releasing counts as a click.

### Floating Buttons Over Scrolling Content

For buttons floating over scrolling content, such as a floating action button or a bottom toolbar, don't use `MochiButtonStyle.Glass`: it can't show what is behind it and looks dull. Wrap the page in `MochiToolbarScaffold` and use `MochiFloatingActionButton`, `MochiBarIconButton`, `MochiBarButton` or `MochiGlassSurface`.

Don't add `Modifier.clip(...)` around `MochiGlassSurface`, or its edge highlight and shadow are cut off. For a press glow, pass `interactionSource`.

## Download Button (MochiDownloadButton)

`MochiDownloadButton` shows every stage of a download in one button: "Get", waiting, progress and "Open". The app decides in `onClick` what a tap does for the current `state`.

```kotlin
import ui.feice.mochi.basic.MochiDownloadButton
import ui.feice.mochi.basic.MochiDownloadState

MochiDownloadButton(
    state = downloadState,
    label = "Get",
    doneLabel = "Open",
    onClick = {
        when (downloadState) {
            MochiDownloadState.Idle -> startDownload()
            MochiDownloadState.Waiting, is MochiDownloadState.Loading -> cancelDownload()
            MochiDownloadState.Done -> openApp()
        }
    },
)
```

### MochiDownloadButton Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiDownloadState` | Required | Current download lifecycle stage |
| `label` | `String` | Required | Pill label displayed in `Idle` |
| `onClick` | `() -> Unit` | Required | Click callback (typically starts in `Idle`, cancels while waiting/loading, and opens in `Done`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `doneLabel` | `String` | `label` | Pill label displayed in `Done` (such as `"Open"` or `"Install"`) |
| `enabled` | `Boolean` | `true` | Controls the enabled state; switches text to `onSurfaceVariant` and disables clicks when `false` |

### MochiDownloadState

| Name | Value | Description |
|---|---|---|
| `Idle` | `data object` | Not started; renders a `secondaryContainer` pill displaying `label` |
| `Waiting` | `data object` | Queued or connecting; fades out the pill plate and collapses button width to `30.dp`, displaying a `28.dp` (`2.5.dp` stroke) indeterminate `MochiProgressRing` |
| `Loading(progress)` | `data class` (`progress: Float`) | Downloading (`0f..1f`); displays a `28.dp` determinate `MochiProgressRing` around a `9.dp` (`2.dp` corner radius) stop square |
| `Done` | `data object` | Completed; expands back into a text pill displaying `doneLabel` |

### MochiDownloadButtonDefaults

| Name | Value | Description |
|---|---|---|
| `Height` | `30.dp` | Fixed button height and ring-state width (minimum text pill width is `Height * 2.4f`, i.e., `72.dp`) |
| `HorizontalPadding` | `16.dp` | Horizontal inner padding in text pill states |
