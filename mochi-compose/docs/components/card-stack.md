# Card Stack

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/card-stack.md)

Stacks a group of notifications or cards, and spreads them into a list on tap. It suits places with many items that shouldn't fill the screen.

When collapsed, the first card is visible with the edges of the next ones below it. When expanded, a title and a collapse button appear on top. If every card should always be visible, use a [list](list.md).

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiCardStack
import ui.feice.mochi.basic.Text

val notifications = remember {
    mutableStateListOf("Design review moved to 15:30", "Package delivered to locker 04", "Nightly backup completed")
}
var expanded by rememberSaveable { mutableStateOf(false) }

MochiCardStack(
    items = notifications.toImmutableList(),
    expanded = expanded,
    onExpandedChange = { expanded = it },
    title = "Notifications",
    collapseLabel = "Show Less",
    onCardClick = { item -> openNotification(item) },
    onDismiss = { item -> notifications.remove(item) },
    onDismissAll = {
        notifications.clear()
        expanded = false
    },
) { item ->
    Text(item)
}
```

## Parameters and Defaults

### `MochiCardStack`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<T>` | Required | Ordered list of card items where index `0` is the frontmost card; occupies `0` height when empty. |
| `expanded` | `Boolean` | Required | Whether the stack is expanded into a vertical list (`false` = collapsed stack, `true` = expanded list). |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Invoked with `true` when tapping the collapsed stack and `false` when tapping the default collapse capsule. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer stack container. |
| `enabled` | `Boolean` | `true` | Enables tap-to-expand/collapse, per-card tap actions, and horizontal swipe-to-dismiss gestures. |
| `key` | `((item: T) -> Any)?` | `null` | Stable key selector for tracking top-card insertions and single-card dismissal reflow; defaults to the item itself when `null`. |
| `title` | `String?` | `null` | Group title displayed on the leading side of the default expanded header; when `null`, only the trailing collapse capsule is shown. |
| `collapseLabel` | `String` | `"收起"` | Text label displayed inside the default trailing collapse capsule button. |
| `onCardClick` | `((item: T) -> Unit)?` | `null` | Optional callback invoked when an individual card is tapped while expanded. |
| `onDismiss` | `((item: T) -> Unit)?` | `null` | Invoked when swiping an individual card away while expanded, or as a fallback for the top card when swiping the collapsed stack without `onDismissAll`. |
| `onDismissAll` | `(() -> Unit)?` | `null` | Invoked when swiping the entire collapsed stack past the dismissal threshold; falls back to `onDismiss` on the top card when `null`. |
| `colors` | `MochiCardStackColors` | `MochiCardStackDefaults.colors()` | Colors for card surfaces, backing stack layers, header title, collapse button, and press glow. |
| `cornerRadius` | `Dp` | `MochiCardStackDefaults.CornerRadius` | Corner radius applied to each card surface. |
| `maxVisibleBackCards` | `Int` | `MochiCardStackDefaults.MaxVisibleBackCards` | Maximum number of backing card layers visible behind the top card when collapsed. |
| `peekOffset` | `Dp` | `MochiCardStackDefaults.PeekOffset` | Vertical peek distance exposed beneath each visible backing card when collapsed. |
| `cardSpacing` | `Dp` | `MochiCardStackDefaults.CardSpacing` | Vertical spacing between adjacent cards when expanded. |
| `headerSpacing` | `Dp` | `MochiCardStackDefaults.HeaderSpacing` | Vertical spacing between the expanded header row and the first card. |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile for crossing the swipe dismissal threshold and confirming removal. |
| `header` | `(@Composable (onCollapse: () -> Unit) -> Unit)?` | `null` | Optional custom header slot shown when expanded, receiving `onCollapse`; uses the built-in title and compact collapse capsule when `null`. |
| `content` | `@Composable (item: T) -> Unit` | Required | Card body slot, provided with `colors.contentColor` via `LocalContentColor`. |

### `MochiCardStackDefaults` and `MochiCardStackColors`

Geometry and interaction constants:

| Name | Value | Description |
|---|---|---|
| `MaxVisibleBackCards` | `2` | Maximum backing layers visible behind the top card when collapsed (3 total visible layers; deeper items rest at the last slot with `0` opacity). |
| `ScaleStep` | `0.05f` | How much each card further back shrinks when collapsed |
| `BackAlphaStep` | `0f` | How much each card further back fades when collapsed. `0f` means no fading |
| `PeekOffset` | `9.dp` | How much of each card behind shows below when collapsed |
| `CardSpacing` | `10.dp` | Vertical gap between adjacent cards when expanded. |
| `HeaderSpacing` | `10.dp` | Vertical gap between the group header row and the first card when expanded. |
| `CornerRadius` | `26.dp` | Default corner radius (matching `MochiListDefaults.SectionCorner`). |
| `CollapseButtonHeight` | `32.dp` | Visual height of the default collapse capsule button (touch target automatically expands to at least `44.dp`). |
| `CollapseButtonPadding` | `PaddingValues(horizontal = 14.dp, vertical = 4.dp)` | Content padding inside the default collapse capsule button. |
| `DismissThresholdFraction` | `0.36f` | Horizontal drag fraction of card width required to arm swipe dismissal. |
| `DismissVelocityThreshold` | `480.dp` | Horizontal release velocity per second required to fling a card or stack away. |
| `PressScale` | `0.97f` | Subtle inward scale factor while pressing an interactive card. |
| `PressFollow` | `3.dp` | Maximum directional follow offset while pressing an interactive card. |

`MochiCardStackDefaults.colors(...)` parameters (returns `@Immutable class MochiCardStackColors` with `copy(...)`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `containerColor` | `Color` | `MochiDefaults.groupedContainer()` | Opaque surface color for the top card and all expanded cards (inside `MochiSheet`, `LocalMochiElevated` selects the elevated surface). |
| `contentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Default foreground content color inside cards. |
| `backContainerColor` | `Color` | Subtle darkening composited over `containerColor` (`8%` black in light mode, `34%` black in dark mode) | Target surface color for the deepest visible backing card when collapsed, preserving theme surface hue while separating stacked edges. |
| `headerTitleColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Text color of the expanded group header title. |
| `collapseContainerColor` | `Color` | `MochiDefaults.fill()` | Background color of the default trailing collapse capsule button. |
| `collapseContentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Foreground color of the default trailing collapse capsule button. |
| `glowColor` | `Color` | `28%` white in light mode / `18%` white in dark mode | Radial fingertip highlight color while pressing a card. |

## Geometry, Motion, and Gestures

### Collapsed Peek Edges and Variable-Height Measurement

- **Cards of different heights**: each card can have its own height. When collapsed, taller cards are clipped to the first one so they never stick out above it.
- **Expanding and collapsing**: height is animated for you, so don't add `animateContentSize` or `mochiAnimateHeight` outside. Tap again mid-way to reverse.

### Swipe Dismissal, Top-Card Entry, and Accessibility

- **Swipe to remove**: swiping a card while expanded calls `onDismiss`. While collapsed, it removes the whole group and calls `onDismissAll`, or just the first card if `onDismissAll` is missing. Without either callback, cards can't be removed.
- **New cards**: a card inserted at the start of the list animates in. While collapsed, hidden cards are skipped by screen readers.
