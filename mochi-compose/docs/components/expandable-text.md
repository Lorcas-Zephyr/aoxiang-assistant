# Expandable text

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/expandable-text.md)

Shows the first few lines of a long text with a "More" label at the end. Tap it to read everything, then tap "Less" to go back. Use it for summaries, comments and release notes. Text that already fits has no label.

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.effect.content.MochiExpandableText

@Composable
fun Summary(text: String) {
    MochiExpandableText(text, expandLabel = "More", collapseLabel = "Less")
}
```

For a single line that scrolls to show the rest, use [marquee text](marquee-text.md).

## Keep the state yourself

Pass `expanded` and `onExpandedChange` when other code needs to read or change the state.

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.effect.content.MochiExpandableText

var expanded by rememberSaveable { mutableStateOf(false) }
MochiExpandableText(
    text = summary,
    expanded = expanded,
    onExpandedChange = { expanded = it },
    expandLabel = "More",
    collapseLabel = "Less",
)
```

## Text with links

`text` can also be an `AnnotatedString`. Its links stay clickable.

```kotlin
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import ui.feice.mochi.effect.content.MochiExpandableText

val notes = buildAnnotatedString {
    append("For every change, see the ")
    withLink(LinkAnnotation.Url("https://example.com/changelog")) { append("changelog") }
    append(".")
}
MochiExpandableText(notes, expandLabel = "More", collapseLabel = "Less")
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` or `AnnotatedString` | Required | The full text. |
| `expanded` | `Boolean` | Required | Whether the full text is shown. |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Receives `true` when expanding and `false` when collapsing. |
| `expandLabel` | `String` | Required | Label at the end while collapsed. |
| `collapseLabel` | `String` | Required | Label at the end while expanded. |
| `modifier` | `Modifier` | `Modifier` | Applies to the whole component. |
| `collapsedLines` | `Int` | `3` | Lines shown while collapsed. At least 1. |
| `color` | `Color` | `Color.Unspecified` | Text color. Falls back to the style or the local content color. |
| `style` | `TextStyle` | `LocalTextStyle.current` | Text style. The labels use the same font size. |

The overload that remembers its own state drops `expanded` and `onExpandedChange` and adds one parameter:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `initiallyExpanded` | `Boolean` | `false` | Whether the text starts expanded. Changing `text` returns to this state. |

## Behavior

- When the last visible line is long, its end fades out to make room for the label. The text itself fades, so any background or image works.
- Visible text stays still while expanding, and the content below moves with the height. Tapping again midway turns back from the current height.
- If the label fits on the last line of the full text, the height equals that of plain text. Otherwise the label starts a new line.
- When you collapse from the end of a long text, the surrounding scroll container brings the beginning back on screen.
- Screen readers read the full text and offer expand and collapse actions.
- While a link is hidden, keyboard focus skips the links and stops at the label. Expand the text to reach each link.
- With reduced motion, the result appears at once.

The component animates its own height, so don't wrap it in `mochiAnimateHeight`. Inside `MochiListSection` it needs no extra setup.
