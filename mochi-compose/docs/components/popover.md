# Popovers, Confirmation, and Radial Menu

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/popover.md)

Opens a small piece of UI next to a button or other content without leaving the page. Choose by purpose:

- Custom content, such as a quick adjustment: `MochiPopoverButton`, or `MochiPopoverBox` when the anchor isn't a button.
- Confirming an action: `MochiConfirmationDialogBox` opens next to a button, and `MochiConfirmationDialog` opens from the bottom of the screen.
- Introducing a feature: `MochiTipCard` sits in the page, and `MochiTipPopover` points at a button.
- Quick one-handed choices: `MochiRadialMenu`.

For a single list of options, use a [dropdown](dropdown.md). For more content, use a [bottom sheet](sheet.md).

## Popover

`MochiPopoverButton` and `MochiPopoverBox` use the horizontal safe area and stay above the keyboard. The panel remains visible when its anchor scrolls out of view and may cover the anchor if neither side can fit one row. In a button-anchored confirmation, a long heading and message scroll separately to leave room for actions.

```kotlin
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiPopoverButton
import ui.feice.mochi.basic.Text

var open by remember { mutableStateOf(false) }

MochiPopoverButton(
    expanded = open,
    onExpandedChange = { open = it },
    popover = {
        Text("Storage")
        Spacer(Modifier.height(12.dp))
        MochiButton(onClick = { open = false }, modifier = Modifier.fillMaxWidth()) {
            Text("Done")
        }
    },
) {
    Text("Show Details")
}
```

### Choosing a Variant and Rendering Behavior

- **Use `MochiPopoverButton` when the anchor is a button**: the button and panel are one component. It takes any content and sizes to fit, and sliders and wheels inside work as usual.
- **Use an opaque button color**: a translucent button shows the panel's shadow through it while open. For a light gray button in a card, use `MochiDefaults.fill().compositeOver(MochiDefaults.groupedContainer())`.
- **Shadow timing**: The panel shadow appears only as the popover opens; neither a resting button nor a held-but-unopened button casts a shadow.
- **Use `MochiPopoverBox` for non-button anchors**: Reserved for anchors managed outside the popover (such as programmatically triggered tips or custom status indicators). Because `MochiPopoverBox` does not own the anchor's pointer input, it omits button press scaling:
  - Opens below the anchor by default, flipping above when space below is insufficient and more room exists above; aligns horizontally by `align` within screen margins, scrolls vertically when content exceeds safe bounds, and closes on outside tap or Back.
  - `cover = true` spreads the panel directly over the anchor's bounds.
  - Pass an opaque fill to `colors.anchor` when the anchor has a solid background so a metaball neck bridges the two; leave `colors.anchor` as `Color.Unspecified` for plain text or trailing row labels so the panel grows and fades in as a single body from the anchor's position.
  - `arrow = true` (when `cover = false` and solid mode is active) draws a rounded pointer toward the anchor's center, clamped clear of the panel's rounded corners.
- **Use dropdowns for option lists**: When the panel holds selectable actions or options, use [`MochiDropdown` / `MochiIconDropdown`](dropdown.md). `MochiListRow` items placed inside a popover lack the sliding highlight, press-and-slide selection, and per-row haptic ticks.

### MochiPopoverButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the popover is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when the popover requests to open or close |
| `popover` | `@Composable ColumnScope.() -> Unit` | Required | Panel content slot (`contentPadding` is applied; scrolls vertically when taller than safe bounds) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the trigger button |
| `enabled` | `Boolean` | `true` | Whether the trigger button is enabled |
| `width` | `Dp` | `MochiPopoverDefaults.Width` | Target panel width (`300.dp`; never narrower than the button, shrinking to fit narrow screens) |
| `contentPadding` | `PaddingValues` | `PaddingValues(MochiPopoverDefaults.ContentPadding)` | Inner padding around `popover` content (`16.dp` on all sides by default) |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | Button and panel colors (`buttonColor` / `buttonContentColor` style the button; `panelColor` / `panelContentColor` style the panel) |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior()` | Open mode (`Detach` / `Cover`), trigger gesture, press style, and alignment |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | Corner smoothness, how far the button and panel stay joined, and stretching when pulled |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | Open, close, and content reveal motion spec |
| `buttonPadding` | `PaddingValues` | `MochiDropdownDefaults.ButtonPadding` | Content padding inside the trigger button |
| `buttonMinHeight` | `Dp` | `MochiDropdownDefaults.ButtonMinHeight` | Minimum trigger button height (`48.dp`) |
| `buttonContent` | `@Composable RowScope.() -> Unit` | Required | Trigger button content slot |

### MochiPopoverBox

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the popover is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when the popover requests to open or close |
| `popover` | `@Composable ColumnScope.() -> Unit` | Required | Panel content slot (`contentPadding` is applied) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the anchor wrapper box |
| `width` | `Dp` | `MochiPopoverDefaults.Width` | Target panel width (`300.dp`, clamped to screen margins) |
| `align` | `MochiAlign` | `MochiAlign.Center` | Horizontal alignment relative to the anchor: `Start`, `Center`, or `End` |
| `cover` | `Boolean` | `false` | When `true`, expands the panel from the anchor's bounds and covers it |
| `arrow` | `Boolean` | `false` | When `true`, draws a small rounded arrow toward the anchor on non-cover solid panels |
| `anchorCornerRadius` | `Dp` | `MochiDropdownDefaults.ButtonCornerRadius` | Starting corner radius interpolated toward `26.dp` during morphing |
| `contentPadding` | `PaddingValues` | `PaddingValues(MochiPopoverDefaults.ContentPadding)` | Inner padding around `popover` content (`16.dp` on all sides by default) |
| `colors` | `MochiPopoverColors` | `MochiPopoverDefaults.colors()` | Colors for the panel, content, optional anchor metaball neck, and shadow |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | Open, close, and content reveal motion spec |
| `anchor` | `@Composable () -> Unit` | Required | Anchor composable slot |

### MochiPopoverDefaults and MochiPopoverColors

| Name | Value | Description |
|---|---|---|
| `Width` | `300.dp` | Default popover panel width |
| `CornerRadius` | `26.dp` | Popover panel corner radius |
| `ContentPadding` | `16.dp` | Default inner content padding (inner rounded elements use `26.dp - 16.dp` for concentricity) |
| `ArrowHeight` | `8.dp` | Height of the optional anchor pointer arrow |
| `ArrowHalfWidth` | `10.dp` | Half-width of the arrow base |
| `colors(...)` | `MochiPopoverColors` | Builds popover colors: `panel = surfaceContainerHigh`, `content = onSurface`, `anchor = Color.Unspecified`, `shadow = shadow` |

## Confirmation

Confirmation dialogs come in an anchored button form and a standalone centered form, both driven by [`MochiDialogAction`](dialog.md):

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiConfirmationDialog
import ui.feice.mochi.basic.MochiConfirmationDialogBox
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text

val actions = persistentListOf(
    MochiDialogAction("Delete Photo", role = MochiDialogActionRole.Destructive, onClick = ::deletePhoto),
    MochiDialogAction("Cancel", role = MochiDialogActionRole.Cancel),
)

// With a source button: opens from the button; tapping outside cancels
MochiConfirmationDialogBox(
    expanded = confirmOpen,
    onExpandedChange = { confirmOpen = it },
    actions = actions,
    title = "This photo will be deleted from all your devices.",
) {
    Text("Delete")
}

// Without a source button: centered confirmation dialog; tapping outside cancels
MochiConfirmationDialog(
    visible = dialogVisible,
    onDismissRequest = { dialogVisible = false },
    actions = actions,
    title = "What would you like to do with this document?",
)
```

- **From a button (`MochiConfirmationDialogBox`)**: press the button, slide to an action and release. Tapping outside cancels, so cancel actions aren't shown.
- **Without a source button (`MochiConfirmationDialog`)**: appears in the middle of the screen, and tapping outside cancels. If only `message` is given, it becomes the title. Two buttons sit side by side, three or more stack, and cancel comes last.

### MochiConfirmationDialogBox

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the confirmation popover is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when the popover requests to open or close |
| `actions` | `ImmutableList<MochiDialogAction>` | Required | Action list (`MochiDialogActionRole.Cancel` items are omitted; invokes `onClick` only when `enabled` is `true`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the trigger button |
| `title` | `String?` | `null` | Header title shown above the options |
| `message` | `String?` | `null` | Supporting header text joined below `title` |
| `enabled` | `Boolean` | `true` | Whether the trigger button is enabled |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | Button and panel colors |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior(align = MochiAlign.Center)` | Menu interaction behavior (centered horizontally by default) |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | Metaball, jelly, and rubber-band physics parameters |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | Open and close animation spec |
| `buttonPadding` | `PaddingValues` | `MochiDropdownDefaults.ButtonPadding` | Content padding inside the trigger button |
| `buttonMinHeight` | `Dp` | `MochiDropdownDefaults.ButtonMinHeight` | Minimum trigger button height (`48.dp`) |
| `buttonContent` | `@Composable RowScope.() -> Unit` | Required | Trigger button content slot |

### MochiConfirmationDialog

| Parameter | Type | Default | Description |
|---|---|---|---|
| `visible` | `Boolean` | Required | Whether the dialog is visible |
| `onDismissRequest` | `() -> Unit` | Required | Dismiss callback invoked after action clicks, outside taps, or Back presses |
| `actions` | `ImmutableList<MochiDialogAction>` | Required | Dialog action buttons (see [`MochiDialogAction`](dialog.md)) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the dialog card |
| `title` | `String?` | `null` | Heading text; when `null`, `message` is promoted to the heading slot |
| `message` | `String?` | `null` | Supporting body text shown below a non-null `title` |
| `colors` | `MochiDialogColors` | `MochiDialogDefaults.colors()` | Dialog container, text, button, and scrim colors |

### MochiConfirmationDialogDefaults

| Name | Value | Description |
|---|---|---|
| `PopoverWidth` | `270.dp` | Panel width used by `MochiConfirmationDialogBox` |

## Tips

Provides an inline tip card (`MochiTipCard`, matching Apple TipKit's `TipView`) and an anchored popover tip (`MochiTipPopover`, matching `popoverTip`). Both are stateless controlled composables; callers own `visible` state and "don't show again" persistence.

```kotlin
import ui.feice.mochi.basic.MochiTipCard
import ui.feice.mochi.basic.MochiTipPopover
import ui.feice.mochi.icons.MochiLucideIcon

MochiTipCard(
    title = "Try Long-Press Preview",
    visible = showInlineTip,
    onDismiss = { showInlineTip = false },
    message = "Press and hold a photo to preview it and slide straight onto an action.",
    icon = { MochiLucideIcon("sparkles") },
)

MochiTipPopover(
    title = "Save to Favorites",
    visible = showPopoverTip,
    onVisibleChange = { showPopoverTip = it },
    message = "Tap the star to favorite this item, or long-press anytime to view this tip.",
    icon = { MochiLucideIcon("heart") },
    onClick = { starred = !starred },
) {
    MochiLucideIcon("star", contentDescription = "Favorite")
}
```

- **`MochiTipCard`**: a tip card inside the page. When closed, the content below moves up.
- **`MochiTipPopover`**: an icon button with a tip. With `onClick`, a tap runs the action and a long press or right-click shows the tip; without it, a tap shows the tip. Set `visible` to `true` to show it yourself. Closing calls `onVisibleChange(false)`.

### MochiTipCard

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Primary tip title |
| `visible` | `Boolean` | Required | Whether the card is visible; setting `false` blur-fades and collapses its height |
| `onDismiss` | `() -> Unit` | Required | Callback invoked when the close button is tapped |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer visibility container |
| `message` | `String?` | `null` | Supporting description below `title` |
| `icon` | `(@Composable () -> Unit)?` | `null` | Optional leading icon slot (`LocalContentColor` is set to `MochiTheme.colorScheme.primary`) |

### MochiTipPopover

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Primary tip title inside the bubble |
| `visible` | `Boolean` | Required | Whether the tip bubble is open |
| `onVisibleChange` | `(Boolean) -> Unit` | Required | Callback invoked when the bubble requests to open or close |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the trigger button |
| `message` | `String?` | `null` | Supporting description below `title` |
| `icon` | `(@Composable () -> Unit)?` | `null` | Optional leading icon slot inside the bubble (`LocalContentColor` is `primary`) |
| `onClick` | `(() -> Unit)?` | `null` | Primary button tap action; when non-null, tapping runs `onClick` and long-pressing or right-clicking opens the tip, otherwise tapping opens the tip |
| `enabled` | `Boolean` | `true` | Whether the trigger button is enabled |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.iconDropdownColors()` | Colors for the circular button and tip bubble |
| `align` | `MochiAlign` | `MochiAlign.Start` | Horizontal alignment of the bubble relative to the button |
| `size` | `Dp` | `MochiDropdownDefaults.IconButtonSize` | Circular trigger button diameter (`48.dp`) |
| `buttonContent` | `@Composable () -> Unit` | Required | Centered content slot inside the trigger button (typically an icon) |

## Radial Menu (MochiRadialMenu)

`MochiRadialMenu` (`ui.feice.mochi.basic`) opens a circular sector menu around a floating button or draggable tool handle: pressing the anchor opens a radial disk in the window overlay, supporting single-stroke press-and-slide selection, in-place drill-down into second-level groups, sticky tap mode, and hold-still fallback to handle dragging.

```kotlin
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiRadialItem
import ui.feice.mochi.basic.MochiRadialMenu
import ui.feice.mochi.basic.mochiRadialMenuAnchor
import ui.feice.mochi.basic.rememberMochiRadialMenuState
import ui.feice.mochi.icons.MochiLucideIcon

val radialState = rememberMochiRadialMenuState()
var handleOffset by remember { mutableStateOf(Offset.Zero) }
var fps by remember { mutableIntStateOf(60) }

MochiIconButton(
    onClick = {},
    modifier = Modifier
        .offset { IntOffset(handleOffset.x.roundToInt(), handleOffset.y.roundToInt()) }
        .mochiRadialMenuAnchor(
            state = radialState,
            onHoldDrag = { delta -> handleOffset += delta },
        ),
) {
    MochiLucideIcon("layout-grid", contentDescription = "Quick actions")
}

MochiRadialMenu(
    state = radialState,
    items = persistentListOf(
        MochiRadialItem(
            id = "screenshot",
            label = "Capture",
            icon = { MochiLucideIcon("camera") },
        ),
        MochiRadialItem(
            id = "fps",
            label = "Frame Rate",
            icon = { MochiLucideIcon("gauge") },
            children = persistentListOf(
                MochiRadialItem("fps_60", "60 Hz", checked = fps == 60),
                MochiRadialItem("fps_90", "90 Hz", checked = fps == 90),
                MochiRadialItem("fps_120", "120 Hz", checked = fps == 120),
            ),
        ),
        MochiRadialItem(
            id = "mute",
            label = "Mute",
            icon = { MochiLucideIcon("volume-x") },
        ),
    ),
    onSelect = { item ->
        when (item.id) {
            "fps_60" -> fps = 60
            "fps_90" -> fps = 90
            "fps_120" -> fps = 120
            "screenshot" -> captureScreen()
            "mute" -> toggleMute()
        }
    },
)
```

### Interaction Modes and Visual Behavior

- **How it works**: press content with `Modifier.mochiRadialMenuAnchor`, move toward an item and release to choose it. Release in the middle to cancel. Keep each level to 8 items or fewer.
- **Second level**: items with `children` can open further. Pause on one or keep moving outward to enter it, and pause in the middle to go back.
- **Sticky tap mode**: Releasing before crossing `DeadZone` (a quick tap on the anchor), or tapping a group sector while open, keeps the disk open in sticky mode. In sticky mode, users can tap or drag-release on sectors to select, tap the center hub to step back (or close from the root ring), tap the underlying anchor again or tap outside (`> Radius + 16.dp`) to close, or press the system Back button (`BackHandler` pops one level before closing).
- **Hold to drag**: with `onHoldDrag`, holding still for a moment closes the menu and starts dragging instead. A floating button can use this both to open the menu and to be moved.
- **Appearance**: glass or solid, following the theme. The page can read `state.fraction` (`0f..1f`) to blur or dim along with it.

### MochiRadialMenu

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiRadialMenuState` | Required | State holder created via `rememberMochiRadialMenuState()` and shared with `mochiRadialMenuAnchor` |
| `items` | `ImmutableList<MochiRadialItem>` | Required | First-level items, created with `persistentListOf(...)` |
| `onSelect` | `(MochiRadialItem) -> Unit` | Required | Callback invoked when an enabled leaf item is selected (group items drill into `children` without calling `onSelect`) |

### Modifier.mochiRadialMenuAnchor

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiRadialMenuState` | Required | State instance bound to `MochiRadialMenu` |
| `onHoldDragStart` | `(() -> Unit)?` | `null` | Callback invoked when holding still past `HoldMillis` switches into handle dragging |
| `onHoldDrag` | `((Offset) -> Unit)?` | `null` | Drag delta callback in pixels; passing a non-null lambda enables hold-to-drag |
| `onHoldDragEnd` | `(() -> Unit)?` | `null` | Callback invoked when a handle drag gesture ends |

### MochiRadialMenuState and rememberMochiRadialMenuState

Create and remember a state instance with `@Composable fun rememberMochiRadialMenuState(): MochiRadialMenuState`. Public members:

| Name | Value | Description |
|---|---|---|
| `isOpen` | `Boolean` | Whether the radial menu is currently open (both during press-and-slide and in sticky mode) |
| `fraction` | `Float` | Normalized expansion progress clamped to `0f..1f`, suitable for driving host backdrop effects |
| `close()` | `Unit` | Closes the radial menu without selecting any item |

### MochiRadialItem

| Parameter | Type | Default | Description |
|---|---|---|---|
| `id` | `String` | Required | Application-defined identifier for dispatching actions in `onSelect` and keying level transitions |
| `label` | `String` | Required | Short single-line caption below the icon (`11.sp`, ellipsized) |
| `enabled` | `Boolean` | `true` | Whether selectable; when `false`, cell alpha drops to `0.35f` and the sector ignores highlight and selection |
| `checked` | `Boolean` | `false` | Marks the currently active option, tinting its resting icon and label with the primary accent color |
| `children` | `ImmutableList<MochiRadialItem>` | `persistentListOf()` | Second-level child items; when non-empty, `isGroup` is `true` and selecting drills into the child ring in place |
| `icon` | `(@Composable () -> Unit)?` | `null` | Optional icon slot (`28.dp` height, `28.dp` min width, tinted via `LocalContentColor`; fits `24.dp` icons or short numeric labels) |

### MochiRadialMenuDefaults

| Name | Value | Description |
|---|---|---|
| `Radius` | `132.dp` | Outer disk radius (`264.dp` total diameter) |
| `HubRadius` | `40.dp` | Center back/close hub radius (`80.dp` diameter) |
| `DeadZone` | `16.dp` | Minimum drag distance from touch-down or level drill-down before sector hit-testing arms |
| `DwellMillis` | `340L` | Dwell duration in milliseconds to expand a hovered group sector or step back from the second-level center hub |
| `HoldMillis` | `460L` | Stationary hold duration in milliseconds before closing the menu and starting `onHoldDrag` |
