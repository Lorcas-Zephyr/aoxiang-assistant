# MochiComposerBar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/composer-bar.md)

The input bar at the bottom of a chat, comment or assistant page, with a text field, a "+" button and a send button. For ordinary forms, use [text fields](textfield.md).

- It grows as more lines are typed.
- "+" hides the keyboard and opens the attachment tray. Typing again or pressing Back closes it.
- The send button appears when there is something to send. Otherwise another button, such as voice input, can take its place.
- When replying to a message, show the quote above the field with `MochiComposerReplyBanner`.

## Usage

```kotlin
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiComposerBar
import ui.feice.mochi.basic.MochiComposerIconButton
import ui.feice.mochi.basic.MochiComposerReplyBanner
import ui.feice.mochi.basic.MochiRemovableChip
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.icons.MochiLucideIcon

var text by rememberSaveable { mutableStateOf("") }
var trayExpanded by rememberSaveable { mutableStateOf(false) }
var replying by rememberSaveable { mutableStateOf(true) }
var attachments by rememberSaveable { mutableStateOf(listOf("Sample.JPG")) }

MochiToolbarScaffold(
    modifier = Modifier.fillMaxSize(),
    toolbar = {
        MochiComposerBar(
            value = text,
            onValueChange = { text = it },
            onSend = {
                sendMessage(text, attachments)
                text = ""
                attachments = emptyList()
                replying = false
            },
            modifier = Modifier.align(Alignment.BottomCenter),
            canSend = text.isNotBlank() || attachments.isNotEmpty(),
            trayExpanded = trayExpanded,
            onTrayExpandedChange = { trayExpanded = it },
            replyBanner = if (replying) {
                {
                    MochiComposerReplyBanner(
                        sender = "Zhixia Lin",
                        previewText = "Please verify the bottom concentric corner alignment",
                        onDismiss = { replying = false },
                    )
                }
            } else {
                null
            },
            attachmentsRow = if (attachments.isNotEmpty()) {
                {
                    MochiChipGroup(contentPadding = PaddingValues(0.dp)) {
                        attachments.forEach { name ->
                            MochiRemovableChip(
                                label = name,
                                onRemove = { attachments = attachments - name },
                            )
                        }
                    }
                }
            } else {
                null
            },
            secondaryAction = {
                MochiComposerIconButton(onClick = { /* Start voice input */ }) {
                    MochiLucideIcon("mic", contentDescription = "Voice Input")
                }
            },
            attachmentTray = {
                /* Album / Camera / File attachment grid */
            },
        )
    },
) {
    LazyColumn(Modifier.fillMaxSize()) {
        /* Chat message bubbles */
    }
}
```

## Parameters

### `MochiComposerBar`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Current input text. |
| `onValueChange` | `(String) -> Unit` | Required | Callback invoked on text edits (preserves active IME composition ranges and selection). |
| `onSend` | `() -> Unit` | Required | Invoked when tapping the send button or triggering software keyboard `ImeAction.Send`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer dock container (attaches `mochiNavOccluder()`, navigation-bar padding, and `WindowInsets.ime` padding automatically). |
| `enabled` | `Boolean` | `true` | Enables text input and leading/trailing button interactions; lowers overall dock opacity to `0.4f` (`MochiDefaults.DisabledAlpha`) when `false`. |
| `placeholder` | `String` | `"发消息…"` | Animated placeholder text displayed while the input is empty. |
| `maxLines` | `Int` | `6` | Maximum visible lines before internal vertical scrolling engages. |
| `canSend` | `Boolean` | `value.isNotBlank()` | Whether sending is currently enabled (pass `value.isNotBlank() \|\| attachments.isNotEmpty()` when standalone attachments are allowed). |
| `trayExpanded` | `Boolean` | `false` | Whether the expandable bottom attachment tray is open. |
| `onTrayExpandedChange` | `((Boolean) -> Unit)?` | `null` | Callback for toggling the attachment tray; renders the default rotating `+` button when non-null and `leadingButton` is `null`. |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Backdrop source sampled for liquid-glass refraction. |
| `colors` | `MochiComposerBarColors` | `MochiComposerBarDefaults.colors()` | Surface, text, and action colors for the composer bar. |
| `replyBanner` | `(@Composable () -> Unit)?` | `null` | Concentric quote-reply banner slot at the top of the platter (animated via `MochiBlurVisibility`). |
| `attachmentsRow` | `(@Composable () -> Unit)?` | `null` | Horizontal attachment chips preview slot inside the platter (animated via `MochiBlurVisibility`). |
| `leadingButton` | `(@Composable () -> Unit)?` | `null` | Custom leading control slot; `null` renders the default `+` expand button when `onTrayExpandedChange` is provided. |
| `secondaryAction` | `(@Composable () -> Unit)?` | `null` | Trailing control shown while `canSend` is `false` (for example a voice button); `null` renders a `0.38f`-alpha disabled send circle. |
| `attachmentTray` | `(@Composable () -> Unit)?` | `null` | Expandable tray content animated below the bar row via `mochiAnimateHeight` and `MochiBlurVisibility`. |

### `MochiComposerReplyBanner`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `sender` | `String` | Required | Quoted message sender name (single-line emphasized primary text). |
| `previewText` | `String` | Required | Single-line quoted message summary (ellipsized on overflow). |
| `onDismiss` | `() -> Unit` | Required | Callback invoked when tapping the trailing dismiss button. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the banner container. |

### `MochiComposerIconButton`

Circular `38.dp` action button for the `leadingButton` and `secondaryAction` slots, sharing live liquid-glass refraction (`MochiGlassSurface`) with the composer platter and falling back to solid surface fill and press glow in solid mode:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click (plays tap feedback). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the circular button. |
| `enabled` | `Boolean` | `true` | Controls whether the button accepts clicks and press deformation. |
| `size` | `Dp` | `MochiComposerBarDefaults.ButtonSize` | Circle diameter (`38.dp` by default). |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Backdrop source sampled when control or bar liquid glass is active. |
| `colors` | `MochiComposerBarColors` | `MochiComposerBarDefaults.colors()` | Solid fallback container, icon, and press-glow colors. |
| `content` | `@Composable () -> Unit` | Required | Centered icon content (receives contrast-adapted `LocalContentColor`). |

## Defaults (`MochiComposerBarDefaults`)

| Name | Value | Description |
|---|---|---|
| `ButtonSize` | `38.dp` | Diameter of the leading expand circle and trailing send circle. |
| `PlatterMinHeight` | `42.dp` | Minimum single-line height of the center input platter. |
| `PlatterCornerRadius` | `21.dp` | Fixed corner radius of the input platter (`PlatterMinHeight / 2`). |
| `BannerInset` | `6.dp` | Concentric inset around the inline reply banner (producing a `15.dp` inner radius). |
| `HorizontalPadding` | `12.dp` | Outer start and end padding of the composer bar. |
| `VerticalPadding` | `8.dp` | Outer top and bottom padding of the composer bar. |
| `ItemSpacing` | `8.dp` | Horizontal spacing between the leading button, platter, and trailing action. |
| `colors(...)` | `MochiComposerBarColors` | Resolves default composer-bar colors from `MochiTheme.colorScheme`, `MochiDefaults`, and `MochiButtonDefaults.barColors()`. |

### `MochiComposerBarColors`

Obtain an instance via `MochiComposerBarDefaults.colors(...)`:

| Name | Default | Description |
|---|---|---|
| `platterContainer` | `MochiButtonDefaults.barColors().container` | Solid-mode center input platter fill color. |
| `buttonContainer` | `MochiButtonDefaults.barColors().container` | Solid-mode leading expand and `MochiComposerIconButton` fill color. |
| `buttonContent` | `MochiTheme.colorScheme.onSurface` | Solid-mode leading expand and `MochiComposerIconButton` icon tint. |
| `text` | `MochiTheme.colorScheme.onSurface` | Input text color (adapts to `MochiGlassContent.label` on glass when left at default `onSurface`). |
| `placeholder` | `MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)` | Placeholder text color (adapts to `MochiGlassContent.secondary` on glass when `text` uses default `onSurface`). |
| `cursor` | `MochiTheme.colorScheme.primary` | Caret and text selection handle color. |
| `sendContainer` | `MochiTheme.colorScheme.primary` | Active trailing send circle fill color. |
| `sendContent` | `MochiTheme.colorScheme.onPrimary` | Active trailing send arrow tint. |
| `disabledSendContainer` | `MochiDefaults.fill()` | Inactive trailing send circle fill when `secondaryAction` is `null`. |
| `disabledSendContent` | `MochiTheme.colorScheme.onSurfaceVariant` | Inactive trailing send arrow tint when `secondaryAction` is `null`. |
| `bannerContainer` | `MochiDefaults.fill().copy(alpha = 0.10f)` (light) / `0.22f` (dark) | Embedded reply banner background fill inside the platter. |
| `divider` | `MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)` | `0.5.dp` separator line color drawn below `replyBanner` inside the platter. |
| `glow` | `Color.White.copy(alpha = 0.28f)` (light) / `0.18f` (dark) | Fingertip radial press-glow color on solid circular buttons. |
