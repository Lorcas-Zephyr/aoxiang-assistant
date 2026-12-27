# MochiSuggestionField

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/suggestion-field.md)

A text field with a list of suggestions, such as search history or tags. On focus, suggestions appear below the field and push the following content down.

- The app filters and sorts suggestions based on the input.
- Tapping a suggestion fills it in. Pass `onSuggestionSelect` to do something else.
- The keyboard's search key sends the current text to `onSearch`.
- On desktop, use the arrow keys to choose, Enter to confirm and `Esc` to close.

The [text input example](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/TextInputPage.kt) shows filtering while typing.

## Usage

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSuggestionField

@Composable
fun CitySearch(cities: ImmutableList<String>, search: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    MochiSuggestionField(
        value = query,
        onValueChange = { query = it },
        suggestions = cities.filter { it.contains(query, ignoreCase = true) }.toImmutableList(),
        onSearch = search,
    )
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Current text. |
| `onValueChange` | `(String) -> Unit` | Required | Called when the user edits the text. |
| `suggestions` | `ImmutableList<String>` | Required | Suggestions in display order. |
| `modifier` | `Modifier` | `Modifier` | Applied to the whole component. |
| `enabled` | `Boolean` | `true` | Whether editing is enabled. |
| `placeholder` | `String` | `""` | Text to show when the field is empty. |
| `onSuggestionSelect` | `(String) -> Unit` | `onValueChange` | Handles one selection. |
| `onSearch` | `(String) -> Unit` | `{}` | Handles the IME search action. |
| `maxHeight` | `Dp` | `MochiSuggestionFieldDefaults.MaxHeight` | Maximum list height. Must be finite and positive. |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | Field colors. |
| `leading` | `(@Composable () -> Unit)?` | `null` | Content before the input. |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Content after the input. |

## MochiSuggestionFieldDefaults

| Name | Value | Description |
|---|---|---|
| `MaxHeight` | `MochiListDefaults.RowMinHeight * 4` (`208.dp`) | Default height for four single-line results. |
| `Gap` | `MochiListDefaults.FooterGap` (`8.dp`) | Space between the field and the list. |
