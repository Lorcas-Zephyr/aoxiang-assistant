# MochiShareSheet

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/share-sheet.md)

A share panel of your own, with frequent contacts, share targets and a list of actions. If the system can handle it, use the system share sheet.

- It opens at half height and can be pulled up to full screen.
- With `onActionsOrderChange`, people can favorite actions and reorder them. The app needs to save the new order.
- Actions with `pinned = true` appear on top. The rest are split into cards by `group`.
- Add `Modifier.mochiSheetBackdrop(state)` to the page underneath and it shrinks back when the sheet is full screen.

## Usage

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiShareAction
import ui.feice.mochi.basic.MochiShareContact
import ui.feice.mochi.basic.MochiSharePreview
import ui.feice.mochi.basic.MochiShareSheet
import ui.feice.mochi.basic.MochiShareSheetDefaults
import ui.feice.mochi.basic.MochiShareTarget
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon

val shareSheet = rememberMochiSheetState()
var actions by remember {
    mutableStateOf(
        persistentListOf(
            MochiShareAction(
                id = "copy",
                label = "Copy Link",
                pinned = true,
                icon = { tint -> MochiLucideIcon("copy", tint = tint) },
                onClick = { /* Copy to clipboard */ },
            ),
            MochiShareAction(
                id = "bookmark",
                label = "Add Bookmark",
                group = 0,
                icon = { tint -> MochiLucideIcon("star", tint = tint) },
                onClick = { /* Save bookmark */ },
            ),
        ),
    )
}

Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().mochiSheetBackdrop(shareSheet)) {
        MochiButton(onClick = { shareSheet.show() }) {
            Text("Share")
        }
    }

    MochiShareSheet(
        state = shareSheet,
        preview = MochiSharePreview(
            title = "Design Guidelines.pdf",
            subtitle = "PDF Document, 24 pages",
            optionsLabel = "Options",
            onOptionsClick = { /* Open format options */ },
        ),
        contacts = persistentListOf(
            MochiShareContact(
                id = "lin",
                name = "Zhixia Lin",
                channelLabel = "AirDrop",
                avatar = {
                    MochiAvatar("ZL", size = MochiShareSheetDefaults.ContactAvatarSize)
                },
                onClick = { /* Share to contact */ },
            ),
        ),
        targets = persistentListOf(
            MochiShareTarget(
                id = "notes",
                label = "Notes",
                icon = { MochiLucideIcon("file-text") },
                onClick = { /* Share to Notes */ },
            ),
        ),
        actions = actions,
        onActionsOrderChange = { updated ->
            actions = updated.toImmutableList()
        },
    )
}
```

## Parameters

### `MochiShareSheet`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSheetState` | Required | Sheet state controller created via `rememberMochiSheetState`. |
| `preview` | `MochiSharePreview` | Required | Header preview metadata for the shared item. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the underlying `MochiSheet` surface container. |
| `contacts` | `ImmutableList<MochiShareContact>` | `persistentListOf()` | First-row quick-share contact items; omitted when empty. |
| `targets` | `ImmutableList<MochiShareTarget>` | `persistentListOf()` | Second-row app and system share targets; omitted when empty. |
| `actions` | `ImmutableList<MochiShareAction>` | `persistentListOf()` | Grouped action rows displayed below the horizontal strips. |
| `editActionsLabel` | `String` | `"编辑操作…"` | Label for the bottom button that pushes the edit-actions subpage. |
| `onActionsOrderChange` | `((updatedActions: List<MochiShareAction>) -> Unit)?` | `null` | Callback invoked when pinning, unpinning, or reordering actions in the edit subpage; `null` hides the edit button. |
| `dismissOnSelect` | `Boolean` | `true` | Automatically calls `state.hide()` after tapping a contact, target, or action row. |
| `hideNavigationBar` | `Boolean` | `true` | Hides the system navigation gesture pill while floating below `Large`. |
| `colors` | `MochiShareSheetColors` | `MochiShareSheetDefaults.colors()` | Color tokens for the share sheet. |

### Models

#### `MochiSharePreview`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Single-line primary title (`body.emphasized()`, ellipsized on overflow). |
| `subtitle` | `String?` | `null` | Single-line secondary metadata (`footnote`). |
| `optionsLabel` | `String?` | `null` | Optional options button label rendered beneath the subtitle as `optionsLabel ›`. |
| `onOptionsClick` | `(() -> Unit)?` | `null` | Callback invoked when tapping the options label; renders an interactive tinted pill when non-`null`. |
| `thumbnail` | `(@Composable () -> Unit)?` | `null` | Leading `48.dp` continuous-corner thumbnail slot. |

#### `MochiShareContact`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `id` | `String` | Required | Stable unique identifier for the contact item. |
| `name` | `String` | Required | Contact or group display name. |
| `channelLabel` | `String?` | `null` | Optional delivery channel caption (such as AirDrop or Messages). |
| `avatar` | `@Composable () -> Unit` | Required | `56.dp` circular avatar slot. |
| `badge` | `(@Composable () -> Unit)?` | `null` | Bottom-end `20.dp` channel badge slot. |
| `onClick` | `() -> Unit` | Required | Callback invoked when the contact is tapped. |

#### `MochiShareTarget`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `id` | `String` | Required | Stable unique identifier for the target item. |
| `label` | `String` | Required | App or target label (centered, up to two lines). |
| `icon` | `@Composable () -> Unit` | Required | `54.dp` continuous-corner squircle icon slot. |
| `onClick` | `() -> Unit` | Required | Callback invoked when the target is tapped. |

#### `MochiShareAction`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `id` | `String` | Required | Stable unique identifier used for pinning and drag-reordering. |
| `label` | `String` | Required | Primary action label. |
| `subtitle` | `String?` | `null` | Optional supporting subtitle. |
| `destructive` | `Boolean` | `false` | Renders the action label and icon in the theme error color. |
| `pinned` | `Boolean` | `false` | Places the action in the top favorites card. |
| `group` | `Int` | `0` | Grouping key for unpinned actions; matching keys share a `MochiListSection` card. |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Trailing `22.dp` symbol icon slot. |
| `onClick` | `() -> Unit` | Required | Callback invoked when the action row is tapped. |

`MochiShareAction.copy(...)` duplicates an action while overriding specified fields (for example, toggling `pinned`).

## Defaults (`MochiShareSheetDefaults`)

| Name | Value | Description |
|---|---|---|
| `PreviewThumbnailSize` | `48.dp` | Edge length of the header preview thumbnail. |
| `PreviewThumbnailCorner` | `12.dp` | Corner radius of the preview thumbnail. |
| `ContactCellWidth` | `74.dp` | Width of each cell in the contacts strip. |
| `ContactAvatarSize` | `56.dp` | Diameter of each circular contact avatar. |
| `ContactBadgeSize` | `20.dp` | Diameter of the bottom-end channel badge on contact avatars. |
| `TargetCellWidth` | `72.dp` | Width of each cell in the app targets strip. |
| `TargetIconSize` | `54.dp` | Edge length of each app target icon tile. |
| `TargetIconCorner` | `54.dp * 0.2237f` | Continuous corner radius of app target tiles (`22.37%` of side length). |
| `ActionIconSize` | `22.dp` | Size of the trailing symbol slot on action rows. |
| `colors(...)` | `MochiShareSheetColors` | Resolves default share-sheet colors from `MochiDefaults.sheetBackground()` and `MochiTheme.colorScheme`. |

### `MochiShareSheetColors` (`MochiShareSheetDefaults.colors(...)`)

| Name | Default | Description |
|---|---|---|
| `sheetBackground` | `MochiDefaults.sheetBackground()` | Opaque sheet background color (floating `Medium` detent refracts window glass when enabled and crossfades to this color at `Large`). |
| `title` | `MochiTheme.colorScheme.onSurface` | Text color for the preview title, contact names, target labels, and action titles. |
| `subtitle` | `MochiTheme.colorScheme.onSurfaceVariant` | Text color for the preview subtitle, contact channel captions, and secondary descriptions. |
| `accent` | `MochiTheme.colorScheme.primary` | Tint for the preview options pill and the add-to-favorites button in the edit subpage. |
| `destructive` | `MochiTheme.colorScheme.error` | Tint for destructive action rows and the remove-from-favorites button in the edit subpage. |
| `thumbnailContainer` | `MochiDefaults.fill()` | Background fill of the header preview thumbnail tile. |
| `targetContainer` | Light `surfaceContainerLowest` / Dark `surfaceContainerHigh` | Surface fill of app target squircle tiles and contact channel badge backdrops. |
| `divider` | `MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)` | Hairline divider color between the header and horizontal strips. |
