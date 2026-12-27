# Message bubbles

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/message-bubble.md)

Message bubbles for a chat page. Messages you send sit on the right, messages you receive on the left, and several in a row from the same person stay close together.

- `MochiMessageRow`: one message. It handles the side, the spacing, and the status text under the bubble.
- `MochiMessageBubble`: the bubble itself, for text, images, or anything else.

For the input at the bottom of the page, use [`MochiComposerBar`](composer-bar.md).

## Usage

```kotlin
import androidx.compose.foundation.layout.Column
import ui.feice.mochi.basic.MochiMessageBubble
import ui.feice.mochi.basic.MochiMessageRow

Column {
    MochiMessageRow(outgoing = false) {
        MochiMessageBubble("What time do we leave tomorrow?", outgoing = false)
    }
    MochiMessageRow(outgoing = true, status = "Read") {
        MochiMessageBubble("8 a.m.", outgoing = true)
    }
}
```

## Message list

Use `MochiMessagePosition.of` to tell the bubble whether the previous and next messages are from the same person. Corners and spacing adjust on their own, so the list needs no spacing.

`withMochiItemAnimation()` fades new messages in while the others slide out of the way. Leave it out if you don't want the animation.

```kotlin
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiMessageBubble
import ui.feice.mochi.basic.MochiMessagePosition
import ui.feice.mochi.basic.MochiMessageRow
import ui.feice.mochi.list.withMochiItemAnimation

class Message(val id: Long, val mine: Boolean, val text: String)

// messages are ordered from newest to oldest
@Composable
fun MessageList(messages: List<Message>) {
    val state = rememberLazyListState()
    LazyColumn(state = state, reverseLayout = true, contentPadding = PaddingValues(16.dp)) {
        with(withMochiItemAnimation()) {
            items(messages.size, key = { messages[it].id }) { index ->
                val message = messages[index]
                val position = MochiMessagePosition.of(
                    joinsPrevious = messages.getOrNull(index + 1)?.mine == message.mine,
                    joinsNext = messages.getOrNull(index - 1)?.mine == message.mine,
                )
                MochiMessageRow(message.mine, position = position) {
                    MochiMessageBubble(message.text, message.mine, position = position)
                }
            }
        }
    }
}
```

Call `state.requestScrollToItem(0)` when you add a message, and the list stays on the newest one. In a group chat, compare sender ids instead of only `mine`. You can also treat two messages sent far apart as not joined.

## Long-press menu

Wrap the bubble, not the whole row, in a [`MochiContextMenu`](context-menu.md). Get the shape from `MochiMessageBubbleDefaults.shape` so the lifted outline matches the bubble.

```kotlin
MochiMessageRow(outgoing = true, position = position, status = "Delivered") {
    MochiContextMenu(
        items = items,
        shape = MochiMessageBubbleDefaults.shape(outgoing = true, position = position),
    ) {
        MochiMessageBubble("Bring a jacket", outgoing = true, position = position)
    }
}
```

## Images and other content

Set the padding to 0 to let an image fill the bubble. Content is clipped to the bubble's corners.

```kotlin
MochiMessageBubble(outgoing = false, contentPadding = PaddingValues(0.dp)) {
    Image(painter, contentDescription = "Sunrise from the summit", modifier = Modifier.size(220.dp, 160.dp))
}
```

## Notes

- **Width**: Short messages hug their text. Long ones take up to 80% of the row, and never more than `maxWidth`. When text wraps, the bubble shrinks to its longest line.
- **Status text**: It lines up with the text in the bubble. Changes are animated, and `null` collapses it. Usually only your latest message shows one.
- **Failed messages**: Pass `statusColor = MochiTheme.colorScheme.error`.
- **Colors**: Received messages use the list card color, so place them on a `MochiDefaults.groupedBackground()` page. Inside a card their edges disappear, so pass your own `colors` there.
- **Screen readers**: The bubble and status are read as one item, without saying who sent it. To include the sender, set a full `contentDescription` on the `modifier` of `MochiMessageRow`, such as "Emma: See you tomorrow, read".

## Parameters

### MochiMessageRow

| Parameter | Type | Default | Description |
|---|---|---|---|
| `outgoing` | `Boolean` | Required | Whether you sent the message. |
| `modifier` | `Modifier` | `Modifier` | Applied to the whole row. |
| `position` | `MochiMessagePosition` | `Single` | Place within a run of messages. Sets the distance to the previous one. |
| `status` | `String?` | `null` | Small text under the bubble, such as delivery status or time. |
| `statusColor` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Color of the small text. |
| `maxWidth` | `Dp` | `MochiMessageBubbleDefaults.MaxWidth` | Maximum bubble width. |
| `content` | `@Composable () -> Unit` | Required | The bubble, or a long-press menu around it. |

### MochiMessageBubble

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Message text. The `content` overload does not have it. |
| `outgoing` | `Boolean` | Required | Sets the colors and which side gets smaller corners. |
| `modifier` | `Modifier` | `Modifier` | Applied to the bubble. |
| `position` | `MochiMessagePosition` | `Single` | Place within a run of messages. Use the same value as the row. |
| `colors` | `MochiMessageBubbleColors` | `MochiMessageBubbleDefaults.colors(outgoing)` | Container and content colors. |
| `contentPadding` | `PaddingValues` | `MochiMessageBubbleDefaults.ContentPadding` | Padding around the content. Only on the `content` overload. |
| `content` | `@Composable () -> Unit` | Required | Custom content in place of `text`. |

### MochiMessagePosition

| Name | Description |
|---|---|
| `Single` | A message on its own. |
| `First` | The first of several. |
| `Middle` | One in between. |
| `Last` | The last of several. |
| `of(joinsPrevious, joinsNext)` | Works out the position from whether the neighbours are joined. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiMessageBubbleDefaults.MaxWidth` | `420.dp` | Maximum bubble width. |
| `ContentPadding` | `14.dp` sides, `9.dp` top and bottom | Padding around the content. |
| `shape(outgoing, position)` | `20.dp` corners, `6.dp` where joined | Bubble shape, for the long-press menu. |
| `colors(outgoing)` | Sent: `primaryContainer`. Received: the card color | Appearances with a translucent `primaryContainer`, such as iOS, use `primary`. |
