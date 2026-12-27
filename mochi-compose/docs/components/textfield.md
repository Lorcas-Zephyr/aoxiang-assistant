# Text input

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/textfield.md)

Enter text. Choose by where it is used:

- Ordinary forms: `MochiTextField`.
- Settings lists: `MochiListTextFieldRow` to type directly, `MochiListFormRow` to choose on tap.
- Rename text in place: `MochiInlineTextField`.
- In a dialog: `MochiDialogTextField`.
- Verification codes: `MochiCodeField`.

For whole numbers, use the [integer field](int-field.md). For suggestions, use the [suggestion field](suggestion-field.md). `Text`, which displays text, is covered at the end of this page.

## MochiTextField

Standalone text field. Single-line, it is a capsule (`48dp` tall, `24dp` corner radius) with no border or underline. Focus does not change the container; only the cursor uses the primary color.

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.icons.MochiLucideIcon

var query by remember { mutableStateOf("") }
MochiTextField(
    value = query,
    onValueChange = { query = it },
    placeholder = "Search or enter a message",
    leading = { MochiLucideIcon("search", size = 20.dp) },
    trailing = {
        MochiIconButton(
            onClick = { send(query) },
            enabled = query.isNotBlank(),
            style = MochiButtonStyle.Filled,
            size = MochiTextFieldDefaults.TrailingButtonSize,
        ) {
            MochiLucideIcon("arrow-up", size = 18.dp, contentDescription = "Send")
        }
    },
)
```

Pass the validation message to `error`. The editable node reports this message to accessibility services. Set `error` to `null` to clear it and restore `supportingText` below the field. This example checks for a missing `@` after the field loses focus.

```kotlin
var email by remember { mutableStateOf("") }
var editing by remember { mutableStateOf(false) }
val missingAt = email.isNotEmpty() && '@' !in email
MochiTextField(
    value = email,
    onValueChange = { email = it },
    placeholder = "Email",
    leading = { MochiLucideIcon("mail", size = 20.dp) },
    onFocusChange = { editing = it },
    error = if (missingAt && !editing) "Missing @ in email address" else null,
)
```

### Sizing and slot alignment

The field has the same default height as `MochiButton`, so they can sit side by side. With `singleLine = false` it grows with its content, and buttons stay next to the last line.

- **Buttons inside the field**: size a trailing button with `MochiTextFieldDefaults.TrailingButtonSize`. For a control at the start, such as a country code menu, set `leadingInset` to `MochiTextFieldDefaults.LeadingControlInset`.
- **Clearing and passwords**: with `clearButton = true`, a clear button appears once there is text. With `secure = true`, the text is hidden and a button reveals it.

### Validation, character limits, and focus

- When `error` isn't `null`, the field turns red, shows the message below and shakes. To shake again for the same error, change the value of `shakeTrigger`.
- **Character limit and helper text**: Setting `maxLength` truncates excess characters and displays a rolling `current / maxLength` counter at the bottom end (tinted with `colors.error` at the limit); `supportingText` appears at the bottom start when `error` is `null`. Neither occupies vertical space when unset.
- **Programmatic focus and selection**: Attach `Modifier.focusRequester(...)` to `modifier` to request focus from code. Set `selectAllOnFocus = true` to select all existing text automatically whenever the field gains focus.

### Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Current text value |
| `onValueChange` | `(String) -> Unit` | Required | Callback invoked when text changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer container |
| `placeholder` | `String` | `""` | Placeholder text that fades out on input and fades back in when cleared |
| `enabled` | `Boolean` | `true` | Whether the field is interactive; lowers overall alpha to `0.4f` when `false` |
| `singleLine` | `Boolean` | `true` | Restricts input to a single horizontal line |
| `maxLines` | `Int` | `if (singleLine) 1 else 6` | Maximum visible lines |
| `secure` | `Boolean` | `false` | Masks text as dots and shows the password visibility toggle |
| `error` | `String?` | `null` | Error message; tints the container and triggers a horizontal shake when non-null |
| `supportingText` | `String?` | `null` | Helper text shown below the field (`error` takes precedence when non-null) |
| `maxLength` | `Int?` | `null` | Maximum character count; displays a rolling counter below the field |
| `clearButton` | `Boolean` | `true` | Shows a clear button while focused and non-empty |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | Software keyboard options |
| `keyboardActions` | `KeyboardActions` | `KeyboardActions.Default` | Software keyboard action callbacks |
| `shakeTrigger` | `Any?` | `error` | Shake trigger key; shakes whenever changed to a new non-null, non-`false` value |
| `shape` | `Shape` | `MochiTextFieldDefaults.Shape` | Container shape |
| `textStyle` | `TextStyle` | `MochiTheme.textStyles.body` | Text style for input and placeholder |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | Container, text, cursor, icon, and error colors |
| `leading` | `(@Composable () -> Unit)?` | `null` | Leading icon or embedded control slot |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Trailing button or icon slot |
| `selectAllOnFocus` | `Boolean` | `false` | Selects all text automatically when gaining focus |
| `leadingInset` | `Dp` | `MochiTextFieldDefaults.LeadingIconInset` | Start padding used when `leading` is non-null |
| `onRevealChange` | `((Boolean) -> Unit)?` | `null` | Callback invoked when password visibility changes in `secure` mode |
| `onFocusChange` | `((Boolean) -> Unit)?` | `null` | Callback invoked when focus state changes |

### MochiTextFieldDefaults

| Name | Value | Description |
|---|---|---|
| `Height` | `48.dp` | Single-line height (matches `MochiButtonDefaults.Height`) |
| `Shape` | `MochiRoundedRectangle(24.dp)` | Default continuous rounded shape (`Height / 2` radius) |
| `HorizontalPadding` | `16.dp` | Horizontal text padding when leading or trailing slots are absent |
| `LeadingIconInset` | `14.dp` | Start inset when `leading` holds an icon |
| `LeadingControlInset` | `6.dp` | Start inset when `leading` holds a concentric capsule control (matches `TrailingInset`) |
| `TrailingInset` | `6.dp` | Concentric inset from top, bottom, and end edges for trailing slots |
| `TrailingButtonSize` | `36.dp` | Concentric trailing button size (`Height - TrailingInset * 2`) |
| `colors(...)` | `MochiTextFieldColors` | Creates a text field color set derived from `MochiTheme.colorScheme` and `MochiDefaults` |

### MochiTextFieldColors

Obtain an instance via `MochiTextFieldDefaults.colors(...)`:

| Name | Default | Description |
|---|---|---|
| `container` | `MochiDefaults.fill().copy(alpha = 0.08f)` (light) / `0.2f` (dark) | Resting field container fill color |
| `content` | `MochiTheme.colorScheme.onSurface` | Input text color |
| `placeholder` | `MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)` | Placeholder text color |
| `cursor` | `MochiTheme.colorScheme.primary` | Caret, text selection handle, and active `MochiCodeField` ring color |
| `icon` | `MochiTheme.colorScheme.onSurfaceVariant` | Leading icon, clear button, and password visibility toggle tint |
| `error` | `MochiTheme.colorScheme.error` | Error message, error caret, and limit-reached counter color |
| `errorContainer` | `MochiTheme.colorScheme.error.copy(alpha = 0.12f)` | Container fill color when `error` is active |
| `supporting` | `MochiTheme.colorScheme.onSurfaceVariant` | Helper text and character counter color |

## MochiInlineTextField

In-place rename control for titles, folders, or list names. Entering edit mode keeps the text size and layout position fixed while fading in a rounded highlight behind the text bounds, selecting the existing text, and opening the keyboard.

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiInlineTextField
import ui.feice.mochi.theme.MochiTheme

var title by remember { mutableStateOf("My Reminders") }
var editing by remember { mutableStateOf(false) }

MochiInlineTextField(
    value = title,
    onValueChange = { title = it },
    editing = editing,
    onEditingChange = { editing = it },
    style = MochiTheme.textStyles.largeTitle,
)
```

### Behavior

- **Entering edit mode**: The caller owns `editing`. Set `editing = true` either by tapping the text itself (when `editOnTap = true`) or from an external "Rename" button or context menu action.
- **Commit and cancel**: Pressing Done on the keyboard or moving focus away commits the draft, invoking `onValueChange` only on commit when the trimmed text has changed. Leading and trailing whitespace is trimmed; if the trimmed result is empty and `allowEmpty = false`, the edit is discarded and `value` is kept. Pressing Back cancels the edit and reverts the draft to `value`.
- The highlight doesn't change the size or position of the text.

### Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Committed text value |
| `onValueChange` | `(String) -> Unit` | Required | Callback invoked with the new text on commit |
| `editing` | `Boolean` | Required | Whether inline editing is active |
| `onEditingChange` | `(Boolean) -> Unit` | Required | Callback invoked when edit state changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the field |
| `style` | `TextStyle` | `MochiTheme.textStyles.body` | Text style |
| `color` | `Color` | `MochiTheme.colorScheme.onSurface` | Text color |
| `maxLines` | `Int` | `1` | Maximum visible lines |
| `editOnTap` | `Boolean` | `true` | Enters edit mode when the text is tapped while inactive |
| `allowEmpty` | `Boolean` | `false` | Allows committing an empty string |
| `highlight` | `Color` | `MochiTheme.colorScheme.primary.copy(alpha = 0.12f)` | Rounded highlight color drawn behind the text while editing |
| `cursor` | `Color` | `MochiTheme.colorScheme.primary` | Cursor and selection handle color |

## MochiListTextFieldRow and MochiListFormRow

Form rows for settings lists. Type directly in `MochiListTextFieldRow`, and use `MochiListFormRow` for values chosen after a tap, such as a birthday or region. Their contents line up, so they work well together.

```kotlin
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import ui.feice.mochi.basic.MochiListFormRow
import ui.feice.mochi.basic.MochiListTextFieldRow
import ui.feice.mochi.list.MochiListSection

MochiListSection(header = "Contact") {
    MochiListTextFieldRow(
        value = name,
        onValueChange = { name = it },
        label = "Name",
        placeholder = "Required",
    )
    MochiListTextFieldRow(
        value = phone,
        onValueChange = { phone = it },
        label = "Phone",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
    )
    MochiListFormRow(
        label = "Birthday",
        value = birthday,
        onClick = { pickBirthday() },
        placeholder = "Add birthday",
    )
}
```

### Behavior and alignment

- **Row metrics and dividers**: Minimum height (`MochiListDefaults.RowMinHeight`, `52dp`), vertical padding (`RowVerticalPadding`, `15dp`), and card boundary insets match `MochiListRow`. Dividers start at the text edge (`16dp`) and run to the trailing edge of the card.
- **Column alignment**: The optional leading label uses `MochiListTextFieldDefaults.LabelWidth` (`88dp`) by default; sharing the same `labelWidth` across rows in a card aligns all input regions and form values into a single column.
- Tapping anywhere on `MochiListTextFieldRow` starts typing. `MochiListFormRow` shows `placeholder` when `value` is `null`.

### MochiListTextFieldRow parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Current text value |
| `onValueChange` | `(String) -> Unit` | Required | Callback invoked when text changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `label` | `String?` | `null` | Optional leading label; when `null`, the input starts at the leading text edge |
| `placeholder` | `String` | `""` | Placeholder text |
| `enabled` | `Boolean` | `true` | Whether the row is interactive |
| `singleLine` | `Boolean` | `true` | Restricts input to a single line |
| `maxLines` | `Int` | `if (singleLine) 1 else 5` | Maximum visible lines |
| `secure` | `Boolean` | `false` | Masks text as dots and uses the password keyboard |
| `labelWidth` | `Dp` | `MochiListTextFieldDefaults.LabelWidth` | Leading label column width (`88.dp` by default) |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | Software keyboard options |
| `keyboardActions` | `KeyboardActions` | `KeyboardActions.Default` | Software keyboard action callbacks |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | List row color tokens |

### MochiListFormRow parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `label` | `String` | Required | Leading field label |
| `value` | `String?` | Required | Selected value text; displays `placeholder` when `null` |
| `onClick` | `() -> Unit` | Required | Callback invoked when the row is tapped |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `placeholder` | `String` | `""` | Placeholder shown when `value` is `null` |
| `enabled` | `Boolean` | `true` | Whether the row is interactive |
| `labelWidth` | `Dp` | `MochiListTextFieldDefaults.LabelWidth` | Leading label column width (`88.dp` by default) |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | List row color tokens |

### MochiListTextFieldDefaults

| Name | Value | Description |
|---|---|---|
| `LabelWidth` | `88.dp` | Default leading label column width shared across form rows in a card |

## MochiDialogTextField

Capsule text field for the `content` slot of `MochiDialog` (such as "New Folder" or password prompts).

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogTextField

MochiDialog(
    visible = showDialog,
    onDismissRequest = { showDialog = false },
    title = "New Folder",
    message = "Enter a name for this folder.",
    actions = persistentListOf(
        MochiDialogAction("Cancel", MochiDialogActionRole.Cancel),
        MochiDialogAction("Save", MochiDialogActionRole.Primary, enabled = folder.isNotBlank()) {
            createFolder(folder)
        },
    ),
) {
    MochiDialogTextField(
        value = folder,
        onValueChange = { folder = it },
        placeholder = "Name",
    )
}
```

### Behavior and geometry

- **Concentric width and fill**: Extends `10dp` outward on each side beyond the dialog's `24dp` body padding so its edges align with the dialog action buttons (`MochiDialogDefaults.ButtonInset`, `14dp` from the card edge). The capsule is concentric with the dialog card and uses the secondary dialog button fill.
- **Auto-focus and keyboard coordination**: When `autoFocus = true`, requests focus and opens the software keyboard as the dialog appears while `MochiDialog` shifts upward to stay centered above the keyboard. Dismissing the dialog hides the keyboard without returning focus to fields on the underlying screen. Set `enabled = false` on the primary `MochiDialogAction` until the input is valid.
- **Caret suppression during motion**: Pauses caret drawing while the dialog opens, closes, deforms interactively, changes height, or translates with the keyboard, then resumes blinking once settled. Focus, selection, and the IME session are not interrupted.

### Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Current text value |
| `onValueChange` | `(String) -> Unit` | Required | Callback invoked when text changes |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the field |
| `placeholder` | `String` | `""` | Placeholder text |
| `secure` | `Boolean` | `false` | Masks text as dots and adds the visibility toggle |
| `autoFocus` | `Boolean` | `true` | Automatically focuses and opens the keyboard when shown |
| `error` | `String?` | `null` | Error message; tints the field and triggers a shake when non-null |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | Software keyboard options |
| `keyboardActions` | `KeyboardActions` | `KeyboardActions.Default` | Software keyboard action callbacks |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors(container = ...)` | Field colors (defaults to `surfaceContainerHigh` in light mode and `surfaceContainerHighest` in dark mode) |

## MochiCodeField

Segmented numeric verification code input displaying one digit per cell.

```kotlin
import ui.feice.mochi.basic.MochiCodeField

MochiCodeField(
    value = code,
    onValueChange = {
        code = it
        wrong = false
    },
    error = wrong,
    shakeTrigger = attempts,
    onComplete = { verify(it) },
)
```

### Behavior

- **Digits and autofill**: Renders `length` cells (`6` by default, `56dp` min height, `56dp` max width, `8dp` spacing, `14dp` continuous corner radius), accepts digits only, opens the numeric keyboard, and supports full-code pasting and system SMS autofill.
- The current box has an outline and a cursor, and turns red on error.
- **Completion and error state**: Invokes `onComplete` as soon as `length` digits are entered. Setting `error = true` tints the cells and border with error colors, and changing `shakeTrigger` shakes the entire row with haptic feedback.

### Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Current digit string |
| `onValueChange` | `(String) -> Unit` | Required | Callback invoked with filtered digits (truncated to `length`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the row |
| `length` | `Int` | `6` | Number of digit cells |
| `enabled` | `Boolean` | `true` | Whether the field is interactive |
| `error` | `Boolean` | `false` | Applies error fill and border colors to all cells |
| `shakeTrigger` | `Any?` | `null` | Shake trigger key; shakes the row whenever changed to a new non-null, non-`false` value |
| `onComplete` | `(String) -> Unit` | `{}` | Callback invoked when `value.length` reaches `length` |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | Cell fill, digit, caret, and error colors |

## Keyboard

When the keyboard opens, `MochiTextField`, `MochiListTextFieldRow` and `MochiCodeField` scroll themselves and the text below them above it.

Apply `Modifier.imePadding()` to scrollable containers on custom screens so their viewport shrinks with the software keyboard. `MochiDialog` and `MochiSheet` handle keyboard insets automatically.

## Text and LocalMochiFontCrossfade

Displays text, using the color and font of its container automatically, such as in buttons and list rows.

Inside `MochiButton` and `MochiBarGroup`, text stays on one line by default. It shrinks first and is shortened only if it still doesn't fit.

### Text parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Text string to display |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the text layout |
| `color` | `Color` | `Color.Unspecified` | Explicit text color; falls back to `style.color` and `LocalContentColor.current` when unspecified |
| `style` | `TextStyle` | `LocalTextStyle.current` | Typography style (honors `style.brush` and `style.alpha` when a brush is set) |
| `maxLines` | `Int` | `Int.MAX_VALUE` | Maximum number of visible lines |
| `overflow` | `TextOverflow` | `TextOverflow.Clip` | Visual overflow handling once `minFontScale` is exhausted |
| `softWrap` | `Boolean` | `true` | Whether text wraps at soft line breaks |
| `minFontScale` | `Float` | `1f` | Minimum font-size scale factor (`0.3f..1f`) tried in `0.5.sp` steps before applying `overflow`; `1f` disables auto-sizing |

### LocalMochiFontCrossfade

`LocalMochiFontCrossfade` is `false` by default. When `true`, changes of font, weight or size are animated, which suits font previews. Keep it off in long lists for smoother scrolling.
