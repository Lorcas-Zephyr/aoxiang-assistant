# MochiTaskProgressCard

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/task-progress-card.md)

Shows a task in progress, such as a download, export or sync, with its name, status, progress and a cancel button. If you only need a bar, use a [progress bar](refresh.md).

The app runs the task and updates the data here. When the total is unknown, pass `progress = null`. The [loading page](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/LoadingPage.kt) shows canceling and sending again.

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiTaskProgressCard
import ui.feice.mochi.basic.Text

@Composable
fun ExportTask(name: String, progress: Float?, onCancel: () -> Unit) {
    MochiTaskProgressCard(name, progress, status = "Exporting audio") {
        MochiButton(onClick = onCancel) { Text("Cancel") }
    }
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Task or file name. |
| `progress` | `Float?` | Required | `null` for an unknown total. Other values are clamped to 0–1. `NaN` counts as zero. |
| `modifier` | `Modifier` | `Modifier` | Fills the available width by default. |
| `status` | `String?` | `null` | Current step. Blank text is hidden. |
| `rate` | `String?` | `null` | Rate with units. Blank text is hidden. |
| `colors` | `MochiTaskProgressCardColors` | `MochiTaskProgressCardDefaults.colors()` | Colors for the solid surface, title, details, progress and track. |
| `action` | `@Composable () -> Unit` | `{}` | Trailing action. The button provides its enabled state and accessible name. |

## MochiTaskProgressCardDefaults

| Name | Value | Description |
|---|---|---|
| `Padding` | `16.dp` | Inset on all sides from `MochiDefaults.PageHorizontalPadding`. |
| `Spacing` | `12.dp` | Gap between the main content, action and progress area. |
| `DetailSpacing` | `4.dp` | Spacing between detail lines. |
| `colors(container, title, detail, progress, track)` | `MochiTaskProgressCardColors` | Card background, title, detail, progress and track colors, from the theme by default |
