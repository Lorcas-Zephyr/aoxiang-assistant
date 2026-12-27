# Dialog

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/dialog.md)

Appears in the middle of the screen to confirm an action, explain something important or ask for a short input.

- For a confirmation that opens next to a button and closes on an outside tap, use [`MochiConfirmationDialog`](popover.md).
- For feedback that needs no response, use a [toast](toast.md).
- For more content or several steps, use a [bottom sheet](sheet.md).

Long text scrolls while the buttons stay at the bottom. The dialog moves above the keyboard when it opens.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole

var show by remember { mutableStateOf(false) }

MochiDialog(
    visible = show,
    onDismissRequest = { show = false },
    title = "Delete this note?",
    message = "This action cannot be undone.",
    actions = persistentListOf(
        MochiDialogAction("Cancel", MochiDialogActionRole.Cancel),
        MochiDialogAction("Delete", MochiDialogActionRole.Destructive) { delete() },
    ),
)
```

Pass `ui.feice.mochi.icons.MochiLucideIcon` to the `icon` slot to display a header symbol. As the card scales into place, the icon traces its strokes in sequence; the caller writes no animation code:

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

MochiDialog(
    visible = show,
    onDismissRequest = { show = false },
    title = "Enable Liquid Glass?",
    message = "Real-time refraction and blur run on every frame and use additional power.",
    icon = { MochiLucideIcon("triangle-exclamation-point", tint = MochiTheme.colorScheme.error, size = 44.dp) },
    actions = persistentListOf(
        MochiDialogAction("Cancel", MochiDialogActionRole.Cancel),
        MochiDialogAction("Enable", MochiDialogActionRole.Primary) { enableGlass() },
    ),
)
```

Use a standard tap action for consent prompts (such as power or mobile-data notices); reserve `holdToConfirm = true` for irreversible destructive actions or notices that must be read before dismissing.

## Tell How It Was Closed

`onDismissRequest` runs for buttons, outside taps and Back alike. To handle them separately, use `onDismiss`, which receives the reason:

<!-- snippet: dialog-dismiss -->
```kotlin
var asking by remember { mutableStateOf(true) }

MochiDialog(
    visible = asking,
    title = "Save this draft?",
    actions = persistentListOf(
        MochiDialogAction("Don't save", MochiDialogActionRole.Destructive) { discard() },
        MochiDialogAction("Save", MochiDialogActionRole.Primary) { save() },
    ),
    onDismiss = { reason ->
        asking = false
        if (reason != MochiDialogDismissReason.Action) keepEditing()
    },
    dismissOnOutsideTap = true,
)
```

| `MochiDialogDismissReason` | When |
|---|---|
| `Action` | Any button was pressed, including Cancel. Its `onClick` has already run |
| `OutsideTap` | The area outside the dialog was tapped, with `dismissOnOutsideTap = true` |
| `Back` | The Back key was pressed or the back gesture was completed |

Each dismissal is reported once, and buttons no longer run after closing starts. The `onDismiss` overload has no `onDismissRequest`; the other parameters are the same. Keep using `onDismissRequest` when every case is handled the same way.

## Parameters and Defaults

### `MochiDialog`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `visible` | `Boolean` | Required | Whether the dialog is visible. |
| `onDismissRequest` | `() -> Unit` | Required | Called when dismissal is requested (after an action's `onClick`, upon predictive back commit, or on outside tap when `dismissOnOutsideTap` is enabled). |
| `onDismiss` | `(MochiDialogDismissReason) -> Unit` | Required | Only in the other overload, in place of `onDismissRequest`; receives the reason. |
| `title` | `String` | Required | Leading-aligned bold title (`17.sp` Semibold via `MochiTheme.textStyles.navTitle`; omitted when empty). |
| `actions` | `ImmutableList<MochiDialogAction>` | Required | Bottom capsule actions (build with `persistentListOf(...)`). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the dialog card container. |
| `message` | `String?` | `null` | Leading-aligned message (`15.sp`, `20.sp` line height). Scrolls with the title and custom content. |
| `icon` | `(@Composable () -> Unit)?` | `null` | The icon appears above the title. In windows shorter than `480.dp`, an icon up to one third of the body width sits beside the text. `LocalMochiIconDraw` animates the strokes of `MochiLucideIcon`. |
| `dismissOnOutsideTap` | `Boolean` | `false` | Whether tapping the scrim outside the card invokes `onDismissRequest` (off by default, matching iOS alerts). |
| `dismissOnBack` | `Boolean` | `true` | Whether the system Back key or predictive back gesture dismisses the dialog; when `false`, predictive back shrinks the card slightly and springs back on release. |
| `colors` | `MochiDialogColors` | `MochiDialogDefaults.colors()` | Colors for the card, scrim, and action roles. |
| `content` | `(@Composable ColumnScope.() -> Unit)?` | `null` | Custom content between the text and the buttons |

### `MochiDialogAction` and `MochiDialogActionRole`

`MochiDialogAction` constructor parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `label` | `String` | Required | Single-line button label (`17.sp` Semibold). |
| `role` | `MochiDialogActionRole` | `MochiDialogActionRole.Default` | Semantic role controlling button colors and ordering. |
| `enabled` | `Boolean` | `true` | Whether the button accepts input. |
| `holdToConfirm` | `Boolean` | `false` | Requires pressing and holding until the progress fill completes (renders [`MochiHoldButton`](toolbar.md); excluded from slide selection). |
| `onClick` | `() -> Unit` | `{}` | Invoked on confirmation before calling `onDismissRequest`. |

`MochiDialogActionRole` values and button ordering:

| Name | Value / Appearance | Description |
|---|---|---|
| `Default` | Gray capsule, standard label | Standard secondary action. |
| `Primary` | Primary-filled capsule, on-primary label | Preferred action; renders tinted prominent control glass (`MochiButtonStyle.ProminentGlass`) for non-hold buttons when control glass is enabled. |
| `Cancel` | Gray capsule, standard label | Cancel action; placed on the left when two buttons sit side by side, or at the bottom when one or three-plus buttons stack vertically, regardless of input list order. |
| `Destructive` | Gray capsule, `error` red label | Destructive action such as delete or reset. |

### `MochiDialogDefaults`

Geometry constants:

| Name | Value | Description |
|---|---|---|
| `MaxWidth` | `320.dp` | Maximum card width (with at least `36.dp` horizontal screen margin). |
| `ButtonInset` | `14.dp` | Start, end, and bottom inset from the card edge to the button group (`20.dp` top spacing from body, `8.dp` gap between buttons). |
| `ButtonHeight` | `48.dp` | Capsule button height; the card corner radius is `ButtonHeight / 2 + ButtonInset = 38.dp`, kept concentric via `MochiConcentricContainer`. |

`MochiDialogDefaults.colors(...)` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | Light `surfaceContainerLowest` / Dark `surfaceContainerHigh` | Card surface color when rendering solid. |
| `title` | `Color` | `MochiTheme.colorScheme.onSurface` | Title text color. |
| `message` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Body message text color. |
| `scrim` | `Color` | `MochiDefaults.scrim()` | Backdrop dimming color (`30%` black in light mode, `50%` black in dark mode, shared with sheets and context menus). |
| `button` | `Color` | Light `surfaceContainerHigh` / Dark `surfaceContainerHighest` | Container color for `Default`, `Cancel`, and `Destructive` buttons. |
| `buttonContent` | `Color` | `MochiTheme.colorScheme.onSurface` | Label color for `Default` and `Cancel` buttons. |
| `primary` | `Color` | `MochiTheme.colorScheme.primary` | Container color for `Primary` buttons. |
| `onPrimary` | `Color` | `MochiTheme.colorScheme.onPrimary` | Label color for `Primary` buttons. |
| `destructive` | `Color` | `MochiTheme.colorScheme.error` | Label color for `Destructive` buttons. |

## Scrollable Content and Custom Slots

### `MochiDialogScrollContent`

Wrap long changelogs, terms, or option lists inside `MochiDialogScrollContent` within the `content` slot:

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

MochiDialog(
    visible = show,
    onDismissRequest = { show = false },
    title = "Export Format",
    actions = persistentListOf(
        MochiDialogAction("Cancel", MochiDialogActionRole.Cancel),
        MochiDialogAction("Export", MochiDialogActionRole.Primary) { export(selected) },
    ),
) {
    MochiDialogScrollContent {
        MochiListCard {
            formats.forEachIndexed { index, name ->
                MochiListRow(
                    title = name,
                    checked = index == selected,
                    onClick = { selected = index },
                )
            }
        }
    }
}
```

- **Long content**: the default maximum height is `380.dp`. Beyond that it scrolls, with faded edges showing there is more.

`MochiDialogScrollContent` parameters and defaults:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the scrollable column. |
| `maxHeight` | `Dp` | `MochiDialogScrollContentDefaults.MaxHeight` (`380.dp`) | Maximum height before vertical scrolling and edge fading engage. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Scrollable column content. |

`MochiDialogScrollContentDefaults`:

| Name | Value | Description |
|---|---|---|
| `MaxHeight` | `380.dp` | Default maximum viewport height before vertical scrolling and edge fading engage. |

### Text Input and Checkboxes

- **Text input**: put a `MochiDialogTextField` in `content`; see [text fields](textfield.md). The dialog moves out of the keyboard's way and hides it when closing.
- **Checkbox rows (such as "Don't show again")**: Add a row with `Modifier.toggleable(...)` in `content` and place `MochiCheckbox(checked = checked, onCheckedChange = null)` at the leading edge as a display-only indicator.

## Interaction, Motion, and Materials

### Press and Slide Selection

- **Slide to choose**: press one button and slide to another before releasing. Releasing outside the buttons cancels. Buttons with `holdToConfirm` are excluded.
- **Hold-to-confirm (`holdToConfirm`)**: Buttons with `holdToConfirm = true` handle their own press-and-hold gesture, sweeping a progress fill from start to end and firing `onClick` plus dismissal only once full (rolling back if released early). They do not participate in slide selection.

### Predictive Back and Dismissal

- Dragging system Back from the left edge shrinks the card from its center (down to `0.9×`), shifts it up to `12.dp` toward the swipe direction, and lightens the backdrop scrim by up to `40%`; right-edge back swipes (`BackEventCompat.EDGE_RIGHT`) skip the live shrink preview while still honoring commit dismissal.
- Releasing commits `onDismissRequest` when `dismissOnBack = true`, or springs back to rest (`MochiMotionTokens.Control`) without dismissing when `dismissOnBack = false` (useful alongside `holdToConfirm = true` so critical notices cannot be skipped).

### Liquid Glass and Solid Fallback

- When `MochiTheme.materials.alertGlass` is active, the card renders thick liquid glass (`GlassRole.Alert`, locking its tone to the theme with `adaptive = false`); during open and close animations it switches to the motion rendering tier (`GlassMotionWhile`) and re-renders at full resolution once settled.
- With the default colors, text and buttons on a glass dialog automatically use readable colors. Your own `colors` are left as they are.
