# Page tabs

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/tab-row.md)

A row of text tabs inside a page for switching content on the same topic, such as "All, Unread, Archived". With many tabs or long text, set `scrollable = true` to scroll sideways.

For the app's main pages, use the [tab bar](tabbar.md). For two to five short options, a [segmented control](segmented.md) also works.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabRow

val labels = persistentListOf("JPEG", "PNG", "WebP")
var index by rememberSaveable { mutableIntStateOf(0) }
MochiTabRow(labels, index, onSelect = { index = it })
```

## With a pager

When the content sits in a `HorizontalPager`, pass its `PagerState` instead of an index. The underline and text colors follow the finger, and tapping a tab turns to that page.

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.basic.Text

val labels = persistentListOf("All", "Unread", "Archived")
val pager = rememberPagerState { labels.size }
MochiTabRow(pager, labels)
HorizontalPager(pager) { page ->
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(labels[page])
    }
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `tabs` | `ImmutableList<String>` | — | Labels in display order. |
| `selectedIndex` | `Int` | — | Zero-based. An invalid index leaves all items unselected and hides the underline. |
| `onSelect` | `(Int) -> Unit` | — | Returns the tapped index. The caller owns selection. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `enabled` | `Boolean` | `true` | Allow selection. |
| `scrollable` | `Boolean` | `false` | Measure each tab at its natural width and allow scrolling. The selected tab scrolls to the center. |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | Shared with the tab bar. |

The `PagerState` overload replaces `selectedIndex` and `onSelect` with `state`. Its other parameters are the same.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `PagerState` | — | The state passed to `HorizontalPager`. It holds the current page. |
| `tabs` | `ImmutableList<String>` | — | One label per page, in page order. |

## Behavior

- The underline slides from the old tab to the new one, changing width on the way. If the selection changes again midway, it continues from where it is.
- With `scrollable = true`, the row scrolls together with the pager. The first display starts at the selected tab.
- When reduced motion is on, taps switch immediately. Dragging a page still moves the underline.

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiTabRowDefaults.MinHeight` | `44dp` | Minimum tab height. |
| `HorizontalPadding` | `16dp` | Padding per side in scrolling mode. |
| `IndicatorHeight` | `3dp` | Underline thickness. |
