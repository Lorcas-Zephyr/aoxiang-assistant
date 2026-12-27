# 聊天气泡

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/message-bubble.md)

聊天页里的消息气泡。自己发的靠右，收到的靠左，同一个人连续发的几条会靠在一起。

- `MochiMessageRow`：一条消息，负责左右位置、间距和气泡下面的状态文字。
- `MochiMessageBubble`：气泡本身，可以放文字、图片或其他内容。

页面底部的输入框用 [`MochiComposerBar`](composer-bar.md)。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.Column
import ui.feice.mochi.basic.MochiMessageBubble
import ui.feice.mochi.basic.MochiMessageRow

Column {
    MochiMessageRow(outgoing = false) {
        MochiMessageBubble("明天几点出发？", outgoing = false)
    }
    MochiMessageRow(outgoing = true, status = "已读") {
        MochiMessageBubble("早上八点", outgoing = true)
    }
}
```

## 消息列表

用 `MochiMessagePosition.of` 告诉气泡，上一条和下一条是不是同一个人发的。圆角和间距会自动调整，列表里不用再设置间距。

`withMochiItemAnimation()` 让新消息淡入，其他消息滑动让位。不需要动画时去掉它。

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

// messages 从新到旧排列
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

添加新消息时调用 `state.requestScrollToItem(0)`，列表会停在最新一条。群聊里按发送者的 id 比较，不要只比较 `mine`。隔了很久的两条消息，也可以当作不相连。

## 长按菜单

用 [`MochiContextMenu`](context-menu.md) 包住气泡，不要包住整行。形状用 `MochiMessageBubbleDefaults.shape` 取得，浮起时的轮廓就和气泡一样。

```kotlin
MochiMessageRow(outgoing = true, position = position, status = "已送达") {
    MochiContextMenu(
        items = items,
        shape = MochiMessageBubbleDefaults.shape(outgoing = true, position = position),
    ) {
        MochiMessageBubble("记得带外套", outgoing = true, position = position)
    }
}
```

## 图片和其他内容

图片铺满气泡时，把留白设为 0。内容会按气泡的圆角裁切。

```kotlin
MochiMessageBubble(outgoing = false, contentPadding = PaddingValues(0.dp)) {
    Image(painter, contentDescription = "山顶的日出", modifier = Modifier.size(220.dp, 160.dp))
}
```

## 使用说明

- **宽度**：短消息贴合文字，长消息最多占一行的 80%，并且不超过 `maxWidth`。文字换行后，气泡收到最长一行的宽度。
- **状态文字**：和气泡里的文字对齐。文字变化时有过渡，传 `null` 时收起。通常只给自己最新的一条显示。
- **发送失败**：传 `statusColor = MochiTheme.colorScheme.error`。
- **颜色**：收到的消息与列表卡片同色，应放在 `MochiDefaults.groupedBackground()` 的页面上。放在卡片里会看不清边界，需要自己传 `colors`。
- **读屏**：气泡和状态合成一条，但不会说明是谁发的。需要时在 `MochiMessageRow` 的 `modifier` 上设置完整的 `contentDescription`，例如「林知夏：明天见，已读」。

## 参数

### MochiMessageRow

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `outgoing` | `Boolean` | 必填 | 是否为自己发出的消息。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整行。 |
| `position` | `MochiMessagePosition` | `Single` | 在连续几条里的位置，决定与上一条的距离。 |
| `status` | `String?` | `null` | 气泡下方的小字，例如发送状态或时间。 |
| `statusColor` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 小字的颜色。 |
| `maxWidth` | `Dp` | `MochiMessageBubbleDefaults.MaxWidth` | 气泡的最大宽度。 |
| `content` | `@Composable () -> Unit` | 必填 | 气泡，或包住气泡的长按菜单。 |

### MochiMessageBubble

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 消息文字。使用 `content` 的重载没有这个参数。 |
| `outgoing` | `Boolean` | 必填 | 决定配色和哪一侧的角变小。 |
| `modifier` | `Modifier` | `Modifier` | 作用于气泡。 |
| `position` | `MochiMessagePosition` | `Single` | 在连续几条里的位置，与所在的行使用同一个值。 |
| `colors` | `MochiMessageBubbleColors` | `MochiMessageBubbleDefaults.colors(outgoing)` | 底色和内容颜色。 |
| `contentPadding` | `PaddingValues` | `MochiMessageBubbleDefaults.ContentPadding` | 内容四周的留白，只有 `content` 重载提供。 |
| `content` | `@Composable () -> Unit` | 必填 | 自定义内容，代替 `text`。 |

### MochiMessagePosition

| 名称 | 说明 |
|---|---|
| `Single` | 单独一条。 |
| `First` | 几条里的第一条。 |
| `Middle` | 夹在中间的一条。 |
| `Last` | 几条里的最后一条。 |
| `of(joinsPrevious, joinsNext)` | 按前后两条是否相连得出位置。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiMessageBubbleDefaults.MaxWidth` | `420.dp` | 气泡的最大宽度。 |
| `ContentPadding` | 左右 `14.dp`，上下 `9.dp` | 内容四周的留白。 |
| `shape(outgoing, position)` | 大角 `20.dp`，相连的角 `6.dp` | 气泡的形状，传给长按菜单。 |
| `colors(outgoing)` | 发出 `primaryContainer`，收到为卡片底色 | `primaryContainer` 半透明的外观（例如 iOS）改用 `primary`。 |
