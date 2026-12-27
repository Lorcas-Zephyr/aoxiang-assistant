# Toast and Notification Banner

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/toast.md)

Appears at the top of the screen and goes away after a few seconds, without getting in the way.

- `MochiToastHost`: feedback on an action, such as "Saved", optionally with an undo button.
- `MochiNotificationHost`: new messages and similar content, with an icon, title and text.

When the user has to decide something, use a [dialog](dialog.md).

## Usage

### Notification Banner

```kotlin
import ui.feice.mochi.basic.MochiNotificationHost
import ui.feice.mochi.basic.rememberMochiNotificationState
import ui.feice.mochi.icons.MochiLucideIcon

val notification = rememberMochiNotificationState()

MochiNotificationHost(state = notification)

notification.show(
    title = "Notify Me",
    subtitle = "The Brian Tran Band Tour",
    message = "An update was detected on this page.",
    time = "now",
    icon = { MochiLucideIcon("bell") },
    onClick = { openDetailPage() },
)
```

### Capsule Toast

```kotlin
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.icons.MochiLucideIcon

val toast = rememberMochiToastState()

MochiToastHost(state = toast)

toast.show(
    title = "Copied",
    icon = { tint -> MochiLucideIcon("circle-check", tint = tint) },
)
```

### Undo the last action

Update the application data first, then call `showUndo`. In this example, tapping the capsule restores a photo to favorites. If the toast times out, the user swipes it away or a new message replaces it, the photo stays out of favorites.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiToastState

@Composable
fun FavoritePhoto() {
    val toast = rememberMochiToastState()
    var favorite by rememberSaveable { mutableStateOf(true) }
    MochiButton(
        onClick = {
            favorite = !favorite
            if (favorite) {
                toast.show("Added to favorites")
            } else {
                toast.showUndo("Removed from favorites", actionLabel = "Undo") {
                    favorite = true
                    toast.show("Added to favorites")
                }
            }
        },
    ) { Text(if (favorite) "Remove from favorites" else "Add to favorites") }
    MochiToastHost(toast)
}
```

`showUndo(title, actionLabel, durationMillis, onUndo)` replaces the current toast immediately. Supply a short, localized action label. The entire capsule is one tap target. Accessibility services also expose a separate dismiss action. The callback can call `show` to display the result.

The countdown starts after entry. The leading [progress ring](refresh.md) and automatic dismissal share a timer that pauses while pressed. After release, the remaining arc runs down over at least `800ms`. Keep the data needed to restore the item in your app. The toast and its callback live only in the current state instance.

### Display messages in order

`enqueue` accepts the same parameters and defaults as `show`. Call `enqueue` from a UI coroutine scoped to the host. It waits for earlier messages to finish, then returns `Unit` when its own toast closes or is replaced. Cancelling the coroutine removes its message from the queue or dismisses it if already visible.

```kotlin
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

val scope = rememberCoroutineScope()

// Call from the download completion handler.
scope.launch { toast.enqueue("Map downloaded") }
scope.launch { toast.enqueue("Offline dictionary downloaded") }
```

`dismiss()` ends only the current message. `show` and `showUndo` replace the current toast immediately. Other queued messages keep their place. Attach one `MochiToastHost` to each state.

## Parameters and Defaults

### `MochiNotificationHost`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiNotificationState` | Required | Notification banner state controller created via `rememberMochiNotificationState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer overlay container. |
| `colors` | `MochiNotificationColors` | `MochiNotificationDefaults.colors()` | Solid-mode container, text, and press glow colors; adapts to `MochiGlassContent` tokens when Liquid Glass is active and default colors are used. |
| `topMargin` | `Dp` | `MochiNotificationDefaults.TopMargin` | Steady-state top offset below the status bar inset. |

`MochiNotificationState` members (`show(...)`, `isVisible`, `dismiss()`):

| Member / Parameter | Type | Default | Description |
|---|---|---|---|
| `isVisible` | `Boolean` | Read-only property | Returns `true` while a notification banner is requested for display. |
| `dismiss()` | `Unit` | Method | Dismisses the currently displayed notification banner. |
| `title` | `String` | Required (`show`) | Primary bold heading on the top row (`subhead` Semibold, single line). |
| `subtitle` | `String?` | `null` (`show`) | Optional bold secondary heading on the second row (`subhead` Semibold, single line). |
| `message` | `String?` | `null` (`show`) | Optional regular body text on the bottom row (`subhead` Normal, up to two lines). |
| `time` | `String?` | `null` (`show`) | Optional trailing timestamp aligned to the first baseline of `title` (`footnote`, e.g. `"now"`). |
| `icon` | `(@Composable () -> Unit)?` | `null` (`show`) | Vertically centered `38.dp` leading app icon slot. |
| `durationMillis` | `Long` | `2800L` (`show`) | Auto-dismiss duration in milliseconds; paused while pressed, keeping at least `800ms` after release. |
| `onClick` | `(() -> Unit)?` | `null` (`show`) | Invoked on tap before dismissing; `null` dismisses on tap without an extra action. |

`MochiNotificationDefaults` constants and `colors(...)`:

| Name | Value | Description |
|---|---|---|
| `MaxWidth` | `400.dp` | Maximum banner width. |
| `HorizontalMargin` | `12.dp` | Horizontal margin from screen edges. |
| `TopMargin` | `8.dp` | Steady-state top margin below the status bar. |
| `CornerRadius` | `24.dp` | Continuous corner radius. |
| `IconSize` | `38.dp` | Standard leading app icon size. |
| `colors(container, title, message, time, glow)` | `MochiNotificationColors` | Solid-mode banner colors (`surfaceContainerLowest` in light mode / `surfaceContainerHigh` in dark mode, `onSurface`, `onSurface` at `88%` alpha, `onSurfaceVariant`, and press glow). |

### `MochiToastHost`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiToastState` | Required | Capsule toast state controller created via `rememberMochiToastState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer overlay container. |
| `colors` | `MochiToastColors` | `MochiToastDefaults.colors()` | Solid-mode capsule container, text, and press glow colors; adapts to `MochiGlassContent` tokens when Liquid Glass is active and default colors are used. |

`MochiToastState` methods (`show(...)`, `enqueue(...)`, `showUndo(...)`, `dismiss()`):

| Method / Parameter | Type | Default | Description |
|---|---|---|---|
| `dismiss()` | `Unit` | Method | Dismisses the current toast and advances to the next queued message. |
| `title` | `String` | Required (`show` / `enqueue` / `showUndo`) | Single-line primary label (`labelLarge` Semibold). |
| `subtitle` | `String?` | `null` (`show` / `enqueue`) | Single-line secondary label (`bodySmall`). |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` (`show` / `enqueue`) | Concentric leading square icon slot, invoked with the resolved `tint` color. |
| `actionLabel` | `String` | Required (`showUndo`) | Non-blank localized action label shown at the trailing end of the undo capsule. |
| `durationMillis` | `Long` | `2200L` (`show` / `enqueue`), `5000L` (`showUndo`) | Auto-dismiss duration in milliseconds (must be positive for `showUndo`); paused while pressed, keeping at least `800ms` after release. |
| `onClick` / `onUndo` | `(() -> Unit)?` / `() -> Unit` | `null` (`show` / `enqueue`), Required (`showUndo`) | Tap callback invoked before dismissing (`onUndo` runs only on capsule tap, not on timeout, swipe, or replacement). |

`MochiToastDefaults` geometry constants and `colors(...)`:

| Name | Value | Description |
|---|---|---|
| `IslandWidth` | `120.dp` | Retained compact capsule reference width (expanded width is capped at `360.dp`). |
| `IslandHeight` | `36.dp` | Retained compact capsule reference height. |
| `colors(container, content, secondary, glow)` | `MochiToastColors` | Solid-mode capsule colors (`inverseSurface`, contrast-checked `inverseOnSurface` boosted to `>= 12:1`, `content` at `86%` alpha, and `Color.White` at `22%` alpha). |

`MochiUndoToastDefaults` applies to `showUndo`. The action label must contain text and the duration must be positive.

| Name | Value | Description |
|---|---|---|
| `DurationMillis` | `5000L` | Time available to undo, in milliseconds. |
| `RingSize` | `28.dp` | Countdown ring diameter. |
| `RingStrokeWidth` | `3.dp` | Countdown ring stroke width. |
| `ActionSpacing` | `16.dp` | Gap between the title and action label. |

## Motion, In-Place Replacement, and Gestures

- **In-place replacement**: Calling `show(...)` while already visible updates the outer bounds in place while `MochiBlurText` and `MochiBlurCrossfade` transition text and icon slots.
- It stays while pressed, and can be swiped up to dismiss it early.
