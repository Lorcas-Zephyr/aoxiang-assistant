# Edit Menu and Text Toolbar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/edit-menu.md)

A horizontal row of actions above text or content, such as cut, copy and paste.

- To give the menu for selected text a Mochi look across the app: add `ProvideMochiTextToolbar` at the root.
- To show it when any content is long-pressed or right-clicked: `Modifier.mochiEditMenu` or `MochiEditMenuBox`.
- To control when and where it appears yourself: `MochiEditMenu`.

For more actions or a preview, use a [context menu](context-menu.md).

## Text Selection Toolbar

Wrap the app in `ProvideMochiTextToolbar` and the system menu for selected text gets a Mochi look. It is Android only; the other components also work on desktop:

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.ProvideMochiTextToolbar

var text by rememberSaveable { mutableStateOf("Double-tap a word or drag selection handles to open the edit menu.") }

ProvideMochiTextToolbar {
    MochiTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = false,
    )
}
```

- It applies to both text fields and selectable text, with no extra setup.
- **Preserves selection handle dragging**: In text toolbar mode, touches outside the capsule are not intercepted (`dismissOnOutsideTap = false`), so users can drag the selection teardrop handles, tap elsewhere in the field to move the caret, or scroll the page while the menu is open. The capsule position and available actions follow the selection.

## Long Press, Right-Click and Controlled Overlay

Attach `Modifier.mochiEditMenu` (or wrap content in `MochiEditMenuBox`) on non-input elements such as chat bubbles or annotation cards to open the horizontal edit menu at the element's window bounds on long press or right-click, or call `MochiEditMenu` directly with an explicit window `Rect`:

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiEditMenuItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiEditMenu
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

val actions = persistentListOf(
    MochiEditMenuItem("Copy") { copyMessage() },
    MochiEditMenuItem("Reply") { replyMessage() },
    MochiEditMenuItem("Forward") { forwardMessage() },
    MochiEditMenuItem("Bookmark") { favoriteMessage() },
    MochiEditMenuItem("Translate") { translateMessage() },
    MochiEditMenuItem("Delete", destructive = true) { deleteMessage() },
)

Box(
    Modifier
        .mochiEditMenu(items = actions)
        .background(MochiTheme.colorScheme.primary, MochiRoundedRectangle(18.dp))
        .padding(horizontal = 14.dp, vertical = 10.dp),
) {
    Text("Long-press or right-click this message", color = MochiTheme.colorScheme.onPrimary)
}
```

### Interaction and Layout Behavior

- **Right-click**: opens the menu as soon as the button goes down, with no wait, and does not run the content's own click. When menus are nested, only the innermost one opens.
- **Menus that belong to text**: on desktop, right-clicking a text field or selectable text still opens the text's own menu. Anywhere else in the content opens the edit menu.
- **Closing**: a left or right click outside the menu closes it. Right-clicking other content also closes it first; click again to open that menu.
- **Position**: above the content by default, or below when there isn't room, keeping clear of the status bar and keyboard.
- **Many actions**: when they don't fit in one row, they are split into pages with arrows at the ends.
- **Slide to choose**: tap an item, or press, slide to it and release.
- **Appearance**: glass or solid, following the theme. With `arrow = true`, a small pointer points at the content.

## API Reference

### MochiEditMenu

| Parameter | Type | Default | Description |
|---|---|---|---|
| `visible` | `Boolean` | Required | Whether the edit menu is visible |
| `onDismissRequest` | `() -> Unit` | Required | Callback invoked to close the menu (after action clicks, outside taps, or Back presses) |
| `anchorBoundsInWindow` | `Rect` | Required | Anchor bounds in the current window coordinate space (such as `LayoutCoordinates.boundsInWindow()`) |
| `items` | `ImmutableList<MochiEditMenuItem>` | Required | Horizontal action items (construct with `persistentListOf(...)`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the capsule surface inside the overlay |
| `arrow` | `Boolean` | `false` | Whether to draw a callout pointer arrow, joined to the capsule, toward the anchor center (supported in both solid and liquid glass modes) |
| `dismissOnOutsideTap` | `Boolean` | `true` | Whether a tap, left click or right click outside the capsule intercepts the touch and dismisses the menu (`false` for text toolbars) |
| `dismissOnBack` | `Boolean` | `true` | Whether pressing the system Back button dismisses the menu |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | Colors for the solid container, content, destructive tint, press highlight, dividers, and shadow |

### Modifier.mochiEditMenu and MochiEditMenuBox

`MochiEditMenuBox` is `Modifier.mochiEditMenu` as a container, with the same parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<MochiEditMenuItem>` | Required | Horizontal actions shown on long press or right-click; an empty list disables both |
| `enabled` | `Boolean` | `true` | Whether long press and right-click open the menu; setting `false` closes an open menu |
| `arrow` | `Boolean` | `false` | Whether to draw a callout pointer arrow toward the anchor |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | Edit menu colors |

### ProvideMochiTextToolbar and rememberMochiTextToolbar (Android only)

`rememberMochiTextToolbar(...)` (Android only) returns a `TextToolbar` for providing `LocalTextToolbar` yourself. Usually `ProvideMochiTextToolbar` is enough:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the anchor coordinate tracking box |
| `arrow` | `Boolean` | `false` | Whether to draw a callout pointer arrow toward the text selection |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | Edit menu colors |
| `content` | `@Composable () -> Unit` | Required | Subtree whose text selection toolbar is replaced |

### MochiTextToolbar

`MochiTextToolbar` shows cut, copy, paste, select all and autofill depending on what is available, and hides when nothing is:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `rect` | `Rect` | Required | Selection bounds in the host `View` coordinate space (translated to window coordinates automatically) |
| `onCopyRequested` | `(() -> Unit)?` | Required | Copy action callback; omitted from the capsule when `null` |
| `onPasteRequested` | `(() -> Unit)?` | Required | Paste action callback; omitted from the capsule when `null` |
| `onCutRequested` | `(() -> Unit)?` | Required | Cut action callback; omitted from the capsule when `null` |
| `onSelectAllRequested` | `(() -> Unit)?` | Required | Select All action callback; omitted from the capsule when `null` |
| `onAutofillRequested` | `(() -> Unit)?` | `null` (5-arg overload) | Autofill action callback; omitted from the capsule when `null` |

### MochiEditMenuItem

| Parameter | Type | Default | Description |
|---|---|---|---|
| `label` | `String` | Required | Single-line action label |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Optional leading icon slot (`17.dp` default box size, `MochiEditMenuDefaults.IconSize`) |
| `destructive` | `Boolean` | `false` | Marks destructive actions such as Delete, tinting label and icon with `colors.destructive` |
| `enabled` | `Boolean` | `true` | Whether interactive; when `false`, multiplies alpha by `MochiDefaults.DisabledAlpha` and ignores taps |
| `onClick` | `() -> Unit` | Required | Callback invoked when selected (followed automatically by `onDismissRequest`) |

### MochiEditMenuDefaults and MochiEditMenuColors

`MochiEditMenuDefaults` metrics and color factory:

| Name | Value | Description |
|---|---|---|
| `MinHeight` | `46.dp` | Minimum capsule height (grows with line height under large font scales) |
| `ItemHorizontalPadding` | `16.dp` | Horizontal padding inside each action cell |
| `ItemVerticalPadding` | `11.dp` | Vertical padding inside each action cell |
| `IconSize` | `17.dp` | Default leading icon size inside an action cell |
| `IconSpacing` | `7.dp` | Spacing between an action's leading icon and label |
| `ChevronWidth` | `40.dp` | Width of left/right pagination chevron cells |
| `HighlightInset` | `4.dp` | Inset between the sliding concentric selection pill and the outer capsule edge |
| `DividerVerticalInset` | `11.dp` | Top and bottom inset applied to hairline vertical dividers between cells |
| `AnchorGap` | `10.dp` | Vertical spacing between the capsule and anchor bounds |
| `ScreenMargin` | `12.dp` | Minimum margin between the capsule and window safe-drawing bounds |
| `ArrowHeight` | `6.5.dp` | Height of the optional callout pointer arrow |
| `ArrowHalfWidth` | `6.5.dp` | Half-width of the optional callout pointer arrow base |
| `AnchorPressScale` | `0.97f` | Scale factor applied to the anchor element during `mochiEditMenu` long-press hold |
| `colors(...)` | `MochiEditMenuColors` | Builds edit menu colors derived from `MochiTheme.colorScheme` |

`MochiEditMenuColors` (`MochiEditMenuDefaults.colors(...)`):

| Name | Default | Description |
|---|---|---|
| `container` | `surfaceContainerLowest` (light) / `surfaceContainerHigh` (dark) | Solid capsule background color when menu glass is inactive |
| `content` | `MochiTheme.colorScheme.onSurface` | Normal action text and icon color (adapts to `MochiGlassContent.label` on glass) |
| `destructive` | `MochiTheme.colorScheme.error` | Destructive action text and icon color (adapts via `MochiGlassContent.accent` on glass) |
| `highlight` | `onSurface.copy(alpha = 0.08f)` (light) / `0.14f` (dark) | Inset concentric sliding highlight pill color in solid mode |
| `divider` | `outlineVariant.copy(alpha = 0.56f)` (light) / `0.42f` (dark) | Hairline vertical divider color between adjacent cells in solid mode |
| `shadow` | `MochiTheme.colorScheme.shadow` | Dual-layer floating capsule shadow base color in solid mode |
| `border` | `Color.Transparent` | Optional solid capsule rim border color (solid overlays draw no decorative border by default) |
