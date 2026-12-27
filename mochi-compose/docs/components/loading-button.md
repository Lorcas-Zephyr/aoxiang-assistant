# MochiLoadingButton

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/loading-button.md)

A button that shows a spinner after it is tapped, for actions that take a moment, such as signing in or sending a code. It ignores further taps while loading and returns to normal when the work is done.

For actions that finish at once, use a [regular button](button.md). To show download progress, use `MochiDownloadButton`.

## Usage

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiLoadingButton

@Composable
fun SendCodeButton(sendCode: suspend () -> Unit) {
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    MochiLoadingButton(
        onClick = {
            sending = true
            scope.launch {
                try {
                    sendCode()
                } finally {
                    sending = false
                }
            }
        },
        text = "Get code",
        loading = sending,
        loadingText = "Sending",
    )
}
```

You own `loading`. Set it to `true` right away in `onClick`, and back to `false` on both success and failure.

## Spinner only

Without `loadingText`, only the spinner is shown while loading. Screen readers still read `text`.

```kotlin
MochiLoadingButton(
    onClick = { confirm() },
    text = "Confirm sign-in",
    loading = submitting,
    modifier = Modifier.fillMaxWidth(),
)
```

## Notes

- **Width**: The button always reserves room for the wider of `text` and the loading content, so its width does not change. If `loadingText` is much longer than `text`, the idle button is wider too.
- **Quick work**: If the work finishes within about 0.15 seconds, no spinner appears. Once shown, it stays for at least about half a second, and the button can be tapped again after it goes away.
- **Loading text**: Keep passing the same `loadingText`. Don't switch it to `null` along with `loading`, or the text cannot transition smoothly.
- **Color**: The container keeps its color while loading. The spinner uses the text color.
- **Disabled**: Only `enabled = false` grays the button out. Don't write `enabled = !loading`, or it turns gray while loading.
- **Screen readers**: While loading, the button's name and an in-progress state are read. If `loadingText` is set, it is read as the state.
- **Reduced motion**: Text and spinner switch at once, and the spinner stays still.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Called on tap. Not called while loading. |
| `text` | `String` | Required | The button text, also its screen reader name. |
| `loading` | `Boolean` | Required | Whether work is in progress. |
| `modifier` | `Modifier` | `Modifier` | Applied to the whole button. |
| `enabled` | `Boolean` | `true` | Whether the button can be tapped. |
| `loadingText` | `String?` | `null` | Text shown next to the spinner while loading. |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | Button style, same as `MochiButton`. |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Button colors. |
| `minHeight` | `Dp` | `MochiButtonDefaults.Height` | Minimum height, `48.dp` by default. |
