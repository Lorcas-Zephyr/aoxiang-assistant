# 页内标签

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/tab-row.md)

页面里的一排文字标签，用来切换同一主题下的内容，例如「全部、未读、已归档」。标签较多或文字较长时，设置 `scrollable = true` 横向滚动。

切换应用的主要页面用[底部标签栏](tabbar.md)，两到五个简短选项也可以用[分段选择器](segmented.md)。

## 基本用法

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

## 配合左右滑动的页面

内容放在 `HorizontalPager` 里时，传它的 `PagerState`，不用再传序号。下划线和文字颜色跟着手指移动，点标签会翻到对应的页。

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

val labels = persistentListOf("全部", "未读", "已归档")
val pager = rememberPagerState { labels.size }
MochiTabRow(pager, labels)
HorizontalPager(pager) { page ->
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(labels[page])
    }
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `tabs` | `ImmutableList<String>` | — | 按显示顺序排列的标题。 |
| `selectedIndex` | `Int` | — | 从 0 开始，越界时无选中项，也不显示下划线。 |
| `onSelect` | `(Int) -> Unit` | — | 回传点击位置，选中状态由调用方保存。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择。 |
| `scrollable` | `Boolean` | `false` | 按内容宽度排列，允许横向滚动，选中的标签会滚到中间。 |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | 复用标签栏配色。 |

接收 `PagerState` 的重载用 `state` 代替 `selectedIndex` 和 `onSelect`，其余参数相同。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `PagerState` | — | 传给 `HorizontalPager` 的同一个状态，当前页保存在这里。 |
| `tabs` | `ImmutableList<String>` | — | 每页一个标题，按页的顺序排列。 |

## 行为

- 下划线从原来的标签滑到新标签，宽度同时变化。中途又换了标签时，从当前位置接着走。
- `scrollable = true` 时，标签行随翻页一起滚动。首次显示直接停在选中的标签。
- 开启减弱动态效果后，点标签立即切换。用手滑动页面时，下划线仍然跟随。

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiTabRowDefaults.MinHeight` | `44dp` | 最小高度。 |
| `HorizontalPadding` | `16dp` | 滚动模式下单侧留白。 |
| `IndicatorHeight` | `3dp` | 下划线粗细。 |
