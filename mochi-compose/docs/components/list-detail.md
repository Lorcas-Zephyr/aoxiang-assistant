# List and detail

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/list-detail.md)

Shows a list on the left and details on the right on wide screens, and one at a time on narrow screens. It suits apps such as mail and settings.

Both panes are shown from `840dp` wide. Below that, `showDetail` decides which one is visible. The app keeps track of the selected item and handles Back on narrow screens.

## Selection and back navigation

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiListDetailScaffold

@Composable
fun FolderBrowser() {
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    MochiListDetailScaffold(
        showDetail = folder != null,
        listPane = {
            MochiListSection {
                for (name in listOf("Photos", "Videos")) {
                    MochiListRow(
                        title = name,
                        checked = folder == name,
                        onClick = { folder = name },
                    )
                }
            }
        },
    ) {
        val current = folder
        if (current == null) {
            Text("Select a folder")
        } else {
            MochiListSection {
                MochiListRow(title = current, value = "Close", onClick = { folder = null })
            }
        }
    }
}
```

The host owns selection and back navigation. In a single pane, handle Back by clearing the selection before leaving the page. The scaffold keeps each pane's `rememberSaveable` state while hidden. Each pane manages its own scrolling.

The threshold applies after horizontal safe insets and any parent constraints. A [title scaffold](navbar.md) caps its content at `640dp` by default. Put the two-pane layout outside that cap or [override the limit](../guide/wide-screens.md) on the enclosing scaffold.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `showDetail` | `Boolean` | Required | Show the detail when true and the list when false. Both appear at expanded widths. |
| `listPane` | `@Composable () -> Unit` | Required | List or other selector. |
| `modifier` | `Modifier` | `Modifier` | Applied to the container. |
| `listWidth` | `Dp` | `MochiListDetailDefaults.ListWidth` | Positive. Capped at half the width left after the gap. |
| `paneSpacing` | `Dp` | `MochiDefaults.SectionSpacing` | Nonnegative. Capped at one third of the available width. |
| `detailPane` | `@Composable () -> Unit` | Required | Selected item or empty state. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiDefaults.ExpandedWidth` | `840dp` | Minimum usable width for two panes. |
| `MochiListDetailDefaults.ListWidth` | `320dp` | Preferred list width. |
| `MochiDefaults.SectionSpacing` | `28dp` | Gap between panes. |

At `840dp` the defaults leave `492dp` for detail. In single-pane mode the visible pane fills the available width.
