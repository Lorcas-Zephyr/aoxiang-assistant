# List

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/list.md)

A grouped list puts settings, values and links in a rounded card. `MochiListSection` is the card and `MochiListRow` is a row inside it.

## Quick example

<!-- snippet: list-section -->
```kotlin
var bluetooth by remember { mutableStateOf(true) }

MochiListSection(header = "Network") {
    MochiListRow(title = "Wi-Fi", value = "Connected", chevron = true, onClick = { openWifi() })
    MochiListRow(
        title = "Bluetooth",
        trailing = { MochiSwitch(checked = bluetooth, onCheckedChange = { bluetooth = it }) },
    )
}
```

## Overview

A list is made of cards and rows, for settings, entries and forms:

- **`MochiListSection`**: a group of related rows with an optional `header` and `footer`. Dividers appear between rows automatically.
- **`MochiListRow`**: one setting or entry, with an icon, title, subtitle, and a value, check, arrow or custom control at the end. Subtitles show up to two lines.
- **`MochiListButton`**: Text-only action row rendered in the accent or destructive color. Left-aligned at `16dp` by default like standard rows; pass `centered = true` for standalone actions such as "Sign Out".
- **`MochiListCard`**: Card-only container without header or footer, suited for combining dense status content with action rows. Custom children declare their divider start inset via `Modifier.mochiListDivider(inset)`.
- **`MochiSwipeRow`**: Bidirectional swipeable row wrapper that reveals `MochiCapsule` action buttons, snaps open or closed by position and velocity projection, runs the outermost action on a full swipe past `60%` width, and on deletion slides out while collapsing row height.

For loading placeholders, see [loading and progress](refresh.md). For battery and capacity, see [gauges](badge.md).

## Basic usage and lazy sections

### Basic usage

```kotlin
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListIconTile
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.theme.MochiTheme

val cs = MochiTheme.colorScheme

MochiListSection(header = "Connectivity", footer = "Known Wi-Fi networks join automatically.") {
    MochiListRow(
        title = "Wi-Fi",
        onClick = { openWifiSettings() },
        value = "HONOR",
        chevron = true,
        leading = { MochiLucideIcon("wifi") },
    )
    MochiListRow(
        title = "Bluetooth",
        trailing = { MochiSwitch(checked = bluetoothOn, onCheckedChange = { bluetoothOn = it }) },
    )
    MochiListRow(
        title = "MacBook",
        subtitle = "MacBook Pro",
        loading = true,
    )
}

MochiListSection(header = "Notification Delivery") {
    options.forEachIndexed { index, label ->
        MochiListRow(
            title = label,
            onClick = { selectedIndex = index },
            checked = selectedIndex == index,
        )
    }
}

MochiListSection {
    MochiSwipeRow(
        actions = listOf(
            MochiSwipeAction("Delete", cs.error, onClick = { remove(item) }, removesRow = true),
            MochiSwipeAction("Flag", cs.tertiary, onClick = { flag(item) }),
        ),
    ) {
        MochiListRow(title = item.title, onClick = { open(item) })
    }
}
```

### Lazy sections

For many rows, such as history or search results, use `mochiListSection` in a lazy list. Add one row with `row` or a set of data with `rows`. Only visible rows are created, and they still look like one card.

```kotlin
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold

MochiLazyCompactTitleScaffold(title = "Sources") {
    mochiListSection("sources", header = "All sources", footer = "Pull to refresh feed status.") {
        rows(sources, key = { it.id }) { source ->
            MochiListRow(
                title = source.name,
                value = source.status,
                chevron = true,
                onClick = { openSource(source) },
            )
        }
        row(key = "add") {
            MochiListButton("Add Source", onClick = { addSource() })
        }
    }
}
```

Follow these rules when wiring `mochiListSection`:

- **Unique keys**: `key` must be unique within the `LazyColumn`. Each row's lazy item key is joined as `"mochi-section:$key:$rowKey"`, so row keys must produce distinct `toString()` representations.
- **Spacing in your own `LazyColumn`**: if you use `Arrangement.spacedBy(x)`, wrap the list in `CompositionLocalProvider(LocalMochiListItemSpacing provides x)` so the card isn't split. Title scaffolds already do this.
- **Section integrity**: Do not wrap each row of a `LazyColumn` in its own `MochiListCard` (which produces separate small cards), and do not emit `MochiListSectionHeader` as a standalone list item (which adds `28dp` of `SectionSpacing` so the header sits `38dp` above the card instead of the `10dp` `HeaderGap`).

### Lazy item animations

Animates items as they are added, removed or moved. Lazy title scaffolds enable it by default. In your own `LazyColumn`, call it directly:

```kotlin
LazyColumn {
    with(withMochiItemAnimation()) {
        items(records, key = { it.id }) { record ->
            MochiListCard {
                MochiListRow(title = record.title, value = record.time)
            }
        }
    }
}
```

| Name | Value | Description |
|---|---|---|
| `MochiLazyItemDefaults.FadeIn` | `tween(220)` | Fade-in for new items. Not used for rows in `mochiListSection` |
| `MochiLazyItemDefaults.Placement` | `spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset(1, 1))` | Animation for other items moving to their new places |
| `MochiLazyItemDefaults.FadeOut` | `null` | Removed items disappear immediately without lingering in layout, preventing overlapping items during batch key swaps and avoiding the `LayoutNode not found in RectList` crash in Compose 1.10 |

Initial composition and items entering the viewport during scroll do not animate (distinguished by `LazyItemScope.animateItem`).

## Info cards and action cards

When a settings page has both states and actions, split them into two kinds of cards:

- **Info cards** summarize state with dense content and accent colors (such as a title, metric, `MochiProgressBar`, and explanatory copy), optionally followed by a single accent-colored navigation row.
- **Action cards** hold only tappable rows, one action per row.

```kotlin
val cs = MochiTheme.colorScheme
MochiListCard {
    Column(
        Modifier
            .mochiListDivider(16.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("116.5 GB of 128 GB Used", style = MochiTheme.textStyles.body, color = cs.onSurface)
        MochiProgressBar(progress = 0.91f)
        Text("Offload unused apps and review large attachments to free up space.", style = MochiTheme.textStyles.footnote, color = cs.onSurfaceVariant)
    }
    MochiListRow(
        title = "Review Large Attachments",
        onClick = { openLargeAttachments() },
        chevron = true,
        colors = MochiListDefaults.colors(content = cs.primary),
    )
}
```

- **Custom dividers**: for your own content inside a card, set where the divider below it starts with `Modifier.mochiListDivider(inset)`. The library's rows do this automatically.
- **Header and footer on their own**: `MochiListSectionHeader` and `MochiListSectionFooter`.
- **Height animation**: the card's height changes smoothly as content is added, removed or expanded. Pass `animateHeight = false` when the parent controls the height. For selectable rows, use `onClick`, `selected`, `toggleableState` and `role` on `MochiListRow` instead of adding `clickable` outside.

## Row anatomy and variants

### Leading icons: tiles and symbols

Select between the two iOS list leading styles with `MochiListRow(leadingStyle = ...)`:

- **`MochiListLeadingStyle.Symbol` (default)**: a single-color icon in the accent color, with strokes matching the title's weight.
- **`MochiListLeadingStyle.Tile`**: an icon on a colored tile, used with `MochiListIconTile` for top-level lists such as a settings home. When changing the size, keep the row's `leadingSize` and the tile's `size` the same.

```kotlin
MochiListRow(
    title = "Favorites",
    onClick = { openFavorites() },
    chevron = true,
    leadingStyle = MochiListLeadingStyle.Tile,
    leading = {
        MochiListIconTile(containerColor = cs.primary, contentColor = cs.onPrimary) {
            MochiLucideIcon("star", size = 18.dp)
        }
    },
)
```

When `enabled = false`, the leading tile or symbol dims together with the text and trailing controls (`MochiDefaults.DisabledAlpha`).

### Status indicators and status chips

- **Unread dot (`titleTrailing`)**: Placed `8dp` to the right of `title` and vertically centered on the title line, reserved for compact indicators such as unread dots while trailing `value` strings (such as dates) stay aligned to the far right.
- **Status chip**: for states that can't be tapped, such as "Pinned" or "Flagged", put a `MochiListStatusChip` in `status`. It appears at the bottom right, and only its text is shortened when space is tight. Wrap it in `MochiBlurVisibility` to show and hide it.

```kotlin
MochiListRow(
    title = "Reading Notes",
    subtitle = "Chapter 1 excerpts",
    value = "Wed",
    status = {
        MochiListStatusChip(
            text = "Pinned",
            icon = { tint -> MochiLucideIcon("pin", style = MochiIconStyle.Filled, tint = tint, size = 14.dp) },
        )
    },
)
```

### Trailing controls and dividers

Trailing slots render from left to right in the order `value` → `loading` → `trailing` → `checked` → `chevron`, sitting `16dp` (`RowPadding`) from the right card edge with at least `16dp` from main content and `8dp` between adjacent trailing items:

- **Trailing content**: `value` sits on the title's line and is shortened when too long. Arrows, checks, loading indicators and custom controls are vertically centered in the row.
- **Colors**: change one list with `MochiListColors`, or change dividers and arrows everywhere with `listDivider` and `listChevron` in `LocalMochiControlPalette`.

### Slider rows and action rows

- **Slider rows (`MochiListSliderRow`)**:
  - **Single-row mode** (`title == null && supportingText == null`): Places an optional `leading` icon, `MochiSlider`, and optional `trailing` icon on one row (`12dp` spacing, `colors.secondary` tint), matching Volume and Brightness in iOS Settings. When a section contains a single slider, put its label in the section `header`.
  - **Several sliders**: with a `title`, the title and `valueText` appear above the slider and `supportingText` below it. Use this when a group has more than one slider.

```kotlin
MochiListSection(header = "Haptics") {
    MochiListSliderRow(
        value = gain,
        onValueChange = { gain = it },
        title = "Intensity",
        valueText = "${(gain * 100).roundToInt()}%",
        onValueChangeFinished = { saveGain(gain) },
    )
    MochiListSliderRow(
        value = offsetMs,
        onValueChange = { offsetMs = it },
        valueRange = -500f..500f,
        origin = 0f,
        title = "Sync Offset",
        valueText = "${offsetMs.roundToInt()} ms",
        supportingText = "Positive values fire early; negative values lag.",
    )
}
```

- **Text action (`MochiListButton`)**: a whole row as a text button, for actions such as "Add fingerprint". Put actions such as signing out or deleting in their own group with `destructive = true, centered = true`.

## Swipe actions

Wrap a row in `MochiSwipeRow`. Swiping left shows `actions` and swiping right shows `leadingActions`. Without `leadingActions`, swiping from the left edge still goes back. Screen reader users find these in the actions menu.

- **One row at a time**: swiping another row closes the open one. Tapping an open row only closes it and doesn't run `onClick`.
- **Full swipe**: with `fullSwipe = true`, swiping far enough and releasing runs the outermost action. Set `removesRow = true` when the action removes the row, and `onClick` is called after the removal animation.

## Disclosure, edit mode, reordering, and index bar

### Disclosure rows

`MochiListDisclosure` is an expandable row for use in `MochiListCard` or `MochiListSection`. Tapping it reveals the rows in `content` within the same card.

```kotlin
MochiListSection {
    MochiListDisclosure(
        title = "Notification Grouping",
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        MochiListRow("Lock Screen", value = "List")
        MochiListRow("Banner Style", value = "Temporary")
    }
}
```

### Multi-select edit mode

`rememberMochiListEditState()` keeps whether the list is being edited and which rows are selected. While editing, `MochiSelectableRow` shows a check circle and a tap toggles the row; otherwise a tap runs `onClick`. Put bulk actions in `MochiSelectionToolbar`; see [toolbars](toolbar.md).

```kotlin
val editState = rememberMochiListEditState()
MochiListCard {
    notes.forEach { note ->
        MochiSelectableRow(
            state = editState,
            key = note.id,
            title = note.title,
            subtitle = note.preview,
            onClick = { openNote(note) },
        )
    }
}
```

### Drag to reorder

Create the state with `rememberMochiReorderState { from, to -> ... }`, add `Modifier.mochiReorderable(state, key, index)` to each row, and wrap rows in `key(item.id)`.

```kotlin
val reorder = rememberMochiReorderState { from, to ->
    items.add(to, items.removeAt(from))
}
MochiListCard(showDividers = !reorder.isDragging) {
    items.forEachIndexed { index, item ->
        key(item.id) {
            MochiListRow(
                title = item.title,
                value = "#${index + 1}",
                modifier = Modifier.mochiReorderable(
                    state = reorder,
                    key = item.id,
                    index = index,
                    liftedColor = MochiListDefaults.colors().container,
                ),
            )
        }
    }
}
```

Long-press and drag. Other rows make room, and `onMove(from, to)` is called on release. Pass `showDividers = !reorder.isDragging` to hide dividers while dragging.

### Alphabet index bar and picker rows

- **Letter index (`MochiIndexBar`)**: the column of letters beside a contact list. Tapping or sliding calls `onSelect`, and the app scrolls the list. Place it at the right edge and leave `MochiIndexBarDefaults.Width` free on the right of the list.
- **Picker row (`MochiListPickerRow`)**: choose one of a few options; see [pickers in forms](picker.md#in-forms). To enter text, use `MochiListTextFieldRow`; see [text fields](textfield.md). To edit a value in a dialog, use an [input row](#input-rows).

```kotlin
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.list.MochiIndexBar
import ui.feice.mochi.list.MochiListPickerRow

val letters = persistentListOf("A", "B", "C", "D", "E", "#")
MochiIndexBar(
    labels = letters,
    onSelect = { index -> scope.launch { listState.scrollToItem(sectionIndexOf(index)) } },
    modifier = Modifier.align(Alignment.CenterEnd),
)

MochiListPickerRow(
    title = "Repeat",
    options = persistentListOf("Never", "Every Day", "Every Week", "Every Month"),
    selectedIndex = repeatIndex,
    onSelect = { repeatIndex = it },
)
```

### Input rows

`MochiListInputRow` shows the current value and opens a dialog to change it. Use it for settings people rarely edit, such as a port or a device name. It handles both text and numbers:

<!-- snippet: list-input -->
```kotlin
var port by rememberSaveable { mutableIntStateOf(7890) }

MochiListSection {
    MochiListInputRow(
        title = "Port",
        value = port.toString(),
        onConfirm = { port = it.toInt() },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        inputFilter = { it.filter(Char::isDigit) },
        validate = { if (it.toIntOrNull() in 1..65535) null else "Enter 1 to 65535" },
    )
}
```

- **When it applies**: `onConfirm` runs only after Done in the dialog or on the keyboard. Cancel, an outside tap and Back all drop the input.
- **Limiting input**: `inputFilter` removes unwanted characters and `validate` returns an error message. Done is disabled while there is an error.
- **Draft**: it survives rotation. A new `value` arriving while the dialog is open does not replace what is being typed.
- **Long values**: the value is truncated at the end of the row and the title stays visible. Pass `valueText` to add a unit or show "Not set".

For forms that are typed directly in the row, use `MochiListTextFieldRow`; see [text fields](textfield.md).

## Parameters and defaults

### MochiListSection and MochiListCard

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the section or card |
| `header` | `String?` | `null` | Section heading above the card (`MochiListSection` only) |
| `footer` | `String?` | `null` | Section footnote below the card (`MochiListSection` only) |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | Container, text, divider, and press-highlight colors |
| `showDividers` | `Boolean` | `true` | Whether to draw dividers between rows (`MochiListCard` only; pass `!reorder.isDragging` when reordering) |
| `animateHeight` | `Boolean` | `true` | Whether content height changes animate smoothly |
| `content` | `@Composable () -> Unit` | Required | Rows or custom composables inside the card |

### MochiListRow

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Primary title, truncated to one line with ellipsis |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `onClick` | `(() -> Unit)?` | `null` | Tap callback; when `null`, the row is non-clickable and shows no press highlight |
| `subtitle` | `String?` | `null` | Secondary text below the title, up to two lines |
| `value` | `String?` | `null` | Secondary trailing text, baseline-aligned with `title` |
| `leading` | `(@Composable () -> Unit)?` | `null` | Leading icon slot |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Trailing custom control slot (such as `MochiSwitch` or `MochiStepper`) |
| `chevron` | `Boolean` | `false` | Whether to draw a trailing navigation chevron (`›`) |
| `checked` | `Boolean` | `false` | Whether to draw a trailing selection checkmark |
| `loading` | `Boolean` | `false` | Whether to show a trailing `MochiActivityIndicator` spinner |
| `enabled` | `Boolean` | `true` | When disabled, the row dims its content and ignores row taps. Pass `enabled` separately to trailing controls. When both the row and a trailing switch, checkbox, radio button or segmented control are disabled, `MochiDefaults.DisabledAlpha` applies once |
| `destructive` | `Boolean` | `false` | Renders `title` in `colors.destructive` when `true` |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | Row color palette |
| `titleTrailing` | `(@Composable () -> Unit)?` | `null` | Compact indicator centered `8dp` to the right of `title` (such as an unread dot) |
| `status` | `(@Composable () -> Unit)?` | `null` | Bottom-right named status slot (for `MochiListStatusChip`) |
| `leadingStyle` | `MochiListLeadingStyle` | `MochiListLeadingStyle.Symbol` | Leading icon layout: `Tile` (icon tile) or `Symbol` (bare symbol) |
| `leadingSize` | `Dp` | `MochiListDefaults.LeadingSize` | Side length of the leading box in `Tile` mode (`28.dp` by default) |
| `selected` | `Boolean?` | `null` | Accessibility selection state for whole-row radio items (such as trailing `MochiRadioButton(..., onClick = null)`) without drawing a trailing checkmark |
| `toggleableState` | `ToggleableState?` | `null` | Accessibility toggle state for whole-row checkbox or tri-state rows (such as trailing `MochiCheckbox` / `MochiTriStateCheckbox`) |
| `role` | `Role?` | `null` | Accessibility role for whole-row taps; defaults to `Role.Checkbox` when `toggleableState` is non-null, else `Role.Button` |

### MochiSwipeRow and MochiSwipeAction

`MochiSwipeRow` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `actions` | `List<MochiSwipeAction>` | Required | Trailing actions revealed on left swipe, ordered right-to-left (first item outermost) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the swipe wrapper |
| `leadingActions` | `List<MochiSwipeAction>` | `emptyList()` | Leading actions revealed on right swipe, ordered left-to-right (first item outermost) |
| `fullSwipe` | `Boolean` | `true` | Whether dragging past the threshold arms and executes the first action on release |
| `fullSwipeFraction` | `Float` | `0.6f` | Fraction of row width required to arm full-swipe execution |
| `dividerInset` | `Dp` | `MochiListDefaults.RowPadding` | Start inset of the divider below this row inside a grouped card |
| `actionWidth` | `Dp` | `76.dp` | Slot width per action (including inter-capsule gap) |
| `background` | `Color` | `MochiListDefaults.colors().container` | Opaque background drawn behind the foreground row while swiped open |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile for threshold crossing and action confirmation |
| `content` | `@Composable () -> Unit` | Required | Foreground row composable (typically `MochiListRow`) |

`MochiSwipeAction` constructor parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `label` | `String` | Required | Capsule label text; blur-crossfades when updated |
| `color` | `Color` | Required | Capsule fill color |
| `onClick` | `() -> Unit` | Required | Callback invoked when the action triggers |
| `contentColor` | `Color` | `Color.White` | Label and icon tint color |
| `removesRow` | `Boolean` | `false` | Slides the row out and collapses its height to `0` before invoking `onClick` |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Optional icon displayed above `label` |

### MochiListSliderRow

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Float` | Required | Current slider value |
| `onValueChange` | `(Float) -> Unit` | Required | Callback invoked during slider drag |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | Value range |
| `steps` | `Int` | `0` | Number of discrete tick intervals (`0` for continuous values) |
| `enabled` | `Boolean` | `true` | Whether interaction is enabled |
| `leading` | `(@Composable () -> Unit)?` | `null` | Icon to the left of the slider, tinted with `colors.secondary` |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Icon to the right of the slider, tinted with `colors.secondary` |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | Row color palette |
| `origin` | `Float?` | `null` | Anchor value for bipolar track fill (such as `0f` for center-outward fill) |
| `gel` | `Float` | `0.6f` | Elastic stretch intensity passed to `MochiSlider` |
| `detents` | `List<Float>` | `emptyList()` | Magnetic snap values |
| `title` | `String?` | `null` | Top-left label; enables the multi-line titled slider row layout |
| `valueText` | `String?` | `null` | Top-right live value string rendered with tabular numerals (`tnum`) |
| `supportingText` | `String?` | `null` | Footnote caption below the slider (up to three lines) |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | Callback invoked when the drag gesture finishes |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Slider haptic profile |

### MochiListInputRow

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Row title, also the dialog title |
| `value` | `String` | Required | Current value, filled in and selected when the dialog opens |
| `onConfirm` | `(String) -> Unit` | Required | Called with the new text after confirming |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `enabled` | `Boolean` | `true` | Whether the row can be tapped |
| `valueText` | `String` | `value` | Text at the end of the row, such as the value with a unit |
| `placeholder` | `String` | `""` | Hint shown while the field is empty |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | Keyboard type and related settings; the action key is always Done |
| `inputFilter` | `(String) -> String` | `{ it }` | Runs on every change and returns the text to keep |
| `validate` | `(String) -> String?` | `{ null }` | Returns an error message, or `null` when the input is valid |
| `leading` | `(@Composable () -> Unit)?` | `null` | Leading icon |
| `leadingStyle` | `MochiListLeadingStyle` | `MochiListLeadingStyle.Symbol` | Leading icon style |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | Row color palette |

### MochiListDefaults

Dimension constants:

| Name | Value | Description |
|---|---|---|
| `RowMinHeight` | `52.dp` | Minimum row height at default text size (`22` body line height + `15` top and bottom) |
| `RowVerticalPadding` | `15.dp` | Vertical padding above and below row content |
| `RowPadding` | `16.dp` | Horizontal margin from card edges to leading icons, text-only content, and trailing items |
| `TextRowPadding` | `16.dp` | Start inset for text-only rows, section headers, and section footers |
| `LeadingSize` | `28.dp` | Default side length of a `Tile` leading icon |
| `LeadingCorner` | `6.25.dp` | Continuous corner radius of a `Tile` icon (`22.37%` of `28dp`) |
| `LeadingGap` | `15.dp` | Horizontal gap from a `Tile` icon to text |
| `SymbolWidth` | `24.dp` | Base reserved width of a `Symbol` leading icon (scales with font size) |
| `SymbolGap` | `16.dp` | Horizontal gap from a `Symbol` icon to text |
| `SupportingTextGap` | `4.dp` | Vertical gap between title and subtitle/status (overridable via `LocalMochiListSupportingTextGap`) |
| `SectionCorner` | `26.dp` | Continuous corner radius of grouped section cards |
| `SectionSpacing` | `28.dp` | Vertical spacing between grouped sections (shared with title scaffolds and sheets) |
| `HeaderGap` | `10.dp` | Bottom margin from section header to card |
| `FooterGap` | `8.dp` | Top margin from card to section footer |

`MochiListDefaults.colors(...)` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | `MochiDefaults.groupedContainer()` | Grouped card background color |
| `content` | `Color` | `MochiTheme.colorScheme.onSurface` | Primary title and row content color |
| `secondary` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Subtitle, trailing value, section header, and footer color |
| `divider` | `Color` | `LocalMochiControlPalette.current?.listDivider` (fallback `outlineVariant.copy(alpha = 0.6f)`) | Hairline divider color |
| `highlight` | `Color` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.1f)` | Press highlight color for clickable rows |
| `accent` | `Color` | `MochiTheme.colorScheme.primary` | Action button text, checkmark, and `Symbol` leading icon color |
| `destructive` | `Color` | `MochiTheme.colorScheme.error` | Destructive title and action color |
| `chevron` | `Color` | `LocalMochiControlPalette.current?.listChevron` (fallback `onSurface.copy(alpha = 0.3f)`) | Trailing `›` chevron color |

## Spacing

Sizes used by lists:

| Item | Size |
|---|---|
| Minimum row height | `RowMinHeight` `52.dp`; grows as `body line height + 30.dp` at larger text sizes |
| Vertical padding | `RowVerticalPadding` `15.dp` |
| Side margins | `RowPadding` `16.dp`: leading icons, text-only rows, and trailing values and controls all sit `16dp` from the card edge |
| Settings-style icon tile | `LeadingSize` `28.dp`, `LeadingCorner` `6.25.dp` (`22.37%` of side), `LeadingGap` `15.dp` |
| Bare symbol | `leadingStyle = MochiListLeadingStyle.Symbol`; `SymbolWidth` `24.dp` (scaled with font size), `SymbolGap` `16.dp` |
| Title to subtitle | `SupportingTextGap` `4.dp` by default; override locally with `CompositionLocalProvider(LocalMochiListSupportingTextGap provides 2.dp)` |
| Main content to trailing accessory | `16dp` minimum; `8dp` between adjacent trailing items (such as `value` and `›`) |
| Grouped card corner | `SectionCorner` `26.dp` |
| Section rhythm | `SectionSpacing` `28.dp`, `HeaderGap` `10.dp`, `FooterGap` `8.dp` |
| Typography | `body` (`17/22sp`), `subhead` (`15/20sp`), `navTitle` (`17sp` Semibold), `footnote` (`13sp`) |
| Separators | `0.5dp` hairline from text start to trailing card edge |

First, middle, last, and single-row card cells share one height calculation, and cards add no extra vertical padding above the first standard row or below the last; rows with identical styles and line counts have equal heights. Icon tiles, symbol icons, the text block (title and subtitle/status as one unit), and trailing controls all center vertically within the row.

Rows grow when text wraps, the system font is larger or a control is taller. Text is never cut off.
