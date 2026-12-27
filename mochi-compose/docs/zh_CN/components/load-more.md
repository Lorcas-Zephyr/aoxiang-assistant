# 加载更多

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/load-more.md)

放在长列表最后一行，告诉用户下一页正在加载、加载失败，或者没有更多了。快滑到底时可以自动加载。

从头刷新用[下拉刷新](refresh.md)，整个列表都没有内容时用[空状态](refresh.md#空状态)。

## 基本用法

`MochiLoadMore` 显示最后一行，`MochiLoadMoreEffect` 负责自动加载，两者使用同一个状态。

```kotlin
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiLoadMore
import ui.feice.mochi.list.MochiLoadMoreEffect
import ui.feice.mochi.list.MochiLoadMoreState

@Composable
fun EpisodeList(episodes: List<Episode>, loadState: MochiLoadMoreState, onLoadMore: () -> Unit) {
    val listState = rememberLazyListState()
    MochiLoadMoreEffect(listState, loadState, onLoadMore)
    LazyColumn(state = listState) {
        items(episodes, key = { it.id }) { MochiListRow(it.title) }
        item(key = "load-more") {
            MochiLoadMore(loadState, onLoadMore, retryText = "重试")
        }
    }
}
```

在 `onLoadMore` 里先把状态改为 `Loading`，再去请求：

```kotlin
fun loadNextPage() {
    loadState = MochiLoadMoreState.Loading
    scope.launch {
        try {
            val page = repository.load(nextPage)
            episodes += page.items
            loadState = if (page.hasMore) MochiLoadMoreState.Idle else MochiLoadMoreState.End
        } catch (e: IOException) {
            loadState = MochiLoadMoreState.Failed("网络已断开")
        }
    }
}
```

- 给每一项设置 `key`，新内容接上时列表停在原来的位置。
- 新内容和新状态一起更新，否则列表可能多请求一次。
- 没有更多时一定要改为 `End`。一直是 `Idle` 时，停在底部会继续请求。
- 第一页或刷新还没完成时，状态也用 `Loading`。

## 点一下才加载

不加 `MochiLoadMoreEffect`，传入 `loadText`，空闲时会显示一个按钮。

```kotlin
MochiLoadMore(loadState, onLoadMore, retryText = "重试", loadText = "加载更早的评论")
```

## 状态

`MochiLoadMoreState` 由应用保存。各状态高度相同，切换时列表不会跳。

| 状态 | 显示 | 自动加载 |
|---|---|---|
| `Idle` | 留空，传了 `loadText` 时显示按钮 | 快滑到底时加载一次 |
| `Loading` | 转圈，可以加文字 | 否 |
| `Failed(message)` | 失败原因和重试按钮，读屏会念出来 | 否，等用户点重试 |
| `End` | 留空，传了 `endText` 时显示文字 | 否 |

加载在 0.3 秒内完成时不显示转圈。转圈出现后至少停留 0.5 秒。点重试或 `loadText` 按钮后马上转圈。

## MochiLoadMore 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiLoadMoreState` | 必填 | 当前状态。 |
| `onLoadMore` | `() -> Unit` | 必填 | 点击重试或 `loadText` 按钮时调用。 |
| `retryText` | `String` | 必填 | 重试按钮的文字。 |
| `modifier` | `Modifier` | `Modifier` | 默认占满可用宽度。 |
| `loadText` | `String?` | `null` | 空闲时的按钮文字，`null` 表示留空。 |
| `loadingText` | `String?` | `null` | 转圈旁边的文字，`null` 表示只显示转圈。 |
| `endText` | `String?` | `null` | 全部加载完时的文字，`null` 表示留空。 |

## MochiLoadMoreEffect 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `listState` | `LazyListState` | 必填 | 和列表使用同一个滚动状态。 |
| `state` | `MochiLoadMoreState` | 必填 | 当前状态，只在 `Idle` 时加载。 |
| `onLoadMore` | `() -> Unit` | 必填 | 需要下一页时调用。 |
| `prefetchDistance` | `Int` | `3` | 最后一个可见项后面不超过几项时开始加载，`MochiLoadMore` 自己也算一项。 |
