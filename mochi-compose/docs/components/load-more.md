# Load more

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/load-more.md)

The last row of a long list. It tells people that the next page is loading, that loading failed, or that there is nothing more. It can load automatically as they approach the end.

To reload from the top, use [pull to refresh](refresh.md). When the whole list is empty, use an [empty state](refresh.md#empty-state).

## Usage

`MochiLoadMore` shows the last row and `MochiLoadMoreEffect` loads automatically. Give both the same state.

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
            MochiLoadMore(loadState, onLoadMore, retryText = "Retry")
        }
    }
}
```

In `onLoadMore`, set the state to `Loading` before starting the request:

```kotlin
fun loadNextPage() {
    loadState = MochiLoadMoreState.Loading
    scope.launch {
        try {
            val page = repository.load(nextPage)
            episodes += page.items
            loadState = if (page.hasMore) MochiLoadMoreState.Idle else MochiLoadMoreState.End
        } catch (e: IOException) {
            loadState = MochiLoadMoreState.Failed("No connection")
        }
    }
}
```

- Give every item a `key` so the list keeps its position when new content arrives.
- Update the content and the state together. Otherwise the list may request one page too many.
- Always switch to `End` when there is nothing more. While the state stays `Idle`, a list resting at the end keeps requesting.
- Use `Loading` while the first page or a refresh is still in progress, too.

## Load on tap

Leave out `MochiLoadMoreEffect` and pass `loadText` to show a button while idle.

```kotlin
MochiLoadMore(loadState, onLoadMore, retryText = "Retry", loadText = "Load earlier comments")
```

## States

The app holds the `MochiLoadMoreState`. Every state has the same height, so the list does not jump when it changes.

| State | Shows | Loads automatically |
|---|---|---|
| `Idle` | Nothing, or a button when `loadText` is set | Once, near the end |
| `Loading` | A spinner, with optional text | No |
| `Failed(message)` | The reason and a retry button, announced by screen readers | No, waits for a tap on retry |
| `End` | Nothing, or text when `endText` is set | No |

The spinner does not appear if loading finishes within 0.3 seconds. Once visible, it stays for at least 0.5 seconds. After a tap on retry or the `loadText` button, it appears at once.

## MochiLoadMore parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiLoadMoreState` | Required | Current state. |
| `onLoadMore` | `() -> Unit` | Required | Called when retry or the `loadText` button is tapped. |
| `retryText` | `String` | Required | Label of the retry button. |
| `modifier` | `Modifier` | `Modifier` | Fills the available width by default. |
| `loadText` | `String?` | `null` | Button label while idle. `null` leaves the row empty. |
| `loadingText` | `String?` | `null` | Text beside the spinner. `null` shows only the spinner. |
| `endText` | `String?` | `null` | Text after everything has loaded. `null` leaves the row empty. |

## MochiLoadMoreEffect parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `listState` | `LazyListState` | Required | The same scroll state the list uses. |
| `state` | `MochiLoadMoreState` | Required | Current state. Loads only while `Idle`. |
| `onLoadMore` | `() -> Unit` | Required | Called when the next page is needed. |
| `prefetchDistance` | `Int` | `3` | Starts loading when at most this many items remain after the last visible one. `MochiLoadMore` counts as one. |
