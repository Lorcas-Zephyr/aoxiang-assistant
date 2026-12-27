# 轮播与页面指示器

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/pager.md)

横向滑动浏览一组卡片，并用圆点显示当前在第几页。

- `MochiCarousel`：一次显示一张大卡片，两侧露出相邻卡片，适合推荐内容和图片。
- `MochiPageControl`：一排页码圆点，可以单独与 `HorizontalPager` 搭配。点两侧翻页，按住拖动可以快速翻页。

## 基本用法

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiCarousel
import ui.feice.mochi.basic.MochiPageControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

// 卡片轮播（默认附带底部页面指示器）
MochiCarousel(pageCount = 6, height = 220.dp) { page ->
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochiTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Text("第 ${page + 1} 张")
    }
}

// 单独配合 HorizontalPager 使用页面指示器
val pagerState = rememberPagerState { 10 }
HorizontalPager(
    state = pagerState,
    modifier = Modifier.fillMaxWidth().height(180.dp),
) { page ->
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("页面 ${page + 1}")
    }
}
MochiPageControl(state = pagerState)
```

## 参数

### `MochiCarousel`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `pageCount` | `Int` | 必填 | 总页数。 |
| `height` | `Dp` | 必填 | 卡片轮播区域的高度（不含下方指示器高度）。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `state` | `PagerState` | `rememberPagerState { pageCount }` | 分页滚动状态对象。 |
| `peek` | `Dp` | `MochiCarouselDefaults.Peek` | 左右两侧露出相邻卡片的可见宽度（内部两侧 `contentPadding` 为 `peek + spacing`）。 |
| `spacing` | `Dp` | `MochiCarouselDefaults.Spacing` | 相邻两张卡片之间的间距。 |
| `cornerRadius` | `Dp` | `MochiCarouselDefaults.CornerRadius` | 单张卡片的连续圆角裁剪半径（`MochiRoundedRectangle`）。 |
| `showPageControl` | `Boolean` | `true` | 为 `true` 且 `pageCount > 1` 时，在卡片下方 `8.dp` 处显示 `MochiPageControl`。 |
| `content` | `@Composable (page: Int) -> Unit` | 必填 | 第 `page` 张卡片的内容（外层已完成连续圆角裁剪）。 |

### `MochiPageControl`（`PagerState` 重载）

直接绑定 Compose Foundation 的 `PagerState`：点按时调用 `state.animateScrollToPage` 动画翻页，长按拖选时调用 `state.scrollToPage` 跟手直达目标页。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `PagerState` | 必填 | 要同步与驱动的 `PagerState`。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `maxVisible` | `Int` | `MochiPageControlDefaults.MaxVisible` | 同时可见的最大圆点数量；超出时启用滑动窗口。 |
| `colors` | `MochiPageControlColors` | `MochiPageControlDefaults.colors()` | 活动点、非活动点与长按底衬胶囊颜色。 |

### `MochiPageControl`（回调重载）

不依赖 `PagerState` 的底层重载，适合接入自定义横向滚动容器或动画进度：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `pageCount` | `Int` | 必填 | 总页数。 |
| `position` | `() -> Float` | 必填 | 当前位置，可以带小数，例如 `currentPage + currentPageOffsetFraction` |
| `onPageSelect` | `(Int) -> Unit` | 必填 | 用户通过左右半区点按或长按拖选请求跳转到目标页时的回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `maxVisible` | `Int` | `MochiPageControlDefaults.MaxVisible` | 同时可见的最大圆点数量。 |
| `colors` | `MochiPageControlColors` | `MochiPageControlDefaults.colors()` | 活动点、非活动点与长按底衬胶囊颜色。 |

### `MochiPageControlColors`

通过 `MochiPageControlDefaults.colors(...)` 构建：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `active` | `Color` | `MochiTheme.colorScheme.onSurface` | 当前页胶囊指示点的颜色。 |
| `inactive` | `Color` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.25f)` | 未选中圆点的颜色。 |
| `track` | `Color` | `MochiDefaults.fill()` | 长按进入快速拖选模式时浮现的胶囊底衬颜色。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiCarouselDefaults.Peek` | `28.dp` | 轮播左右露出相邻卡片的默认宽度。 |
| `MochiCarouselDefaults.Spacing` | `12.dp` | 轮播卡片间距。 |
| `MochiCarouselDefaults.CornerRadius` | `28.dp` | 轮播卡片连续圆角半径。 |
| `MochiCarouselDefaults.SideScale` | `0.92f` | 相邻离焦卡片的最小缩放比例。 |
| `MochiCarouselDefaults.SideAlpha` | `0.6f` | 相邻离焦卡片的最低不透明度。 |
| `MochiPageControlDefaults.DotSize` | `8.dp` | 常规圆点的直径与胶囊高度。 |
| `MochiPageControlDefaults.ActiveWidth` | `20.dp` | 当前选中点拉长后的胶囊宽度。 |
| `MochiPageControlDefaults.Pitch` | `18.dp` | 相邻两个圆点中心的间距（控件总宽为 `Pitch * min(pageCount, maxVisible) + 16.dp`）。 |
| `MochiPageControlDefaults.Height` | `28.dp` | 指示器布局与触控热区高度。 |
| `MochiPageControlDefaults.MaxVisible` | `7` | 默认最多同时显示的圆点数。 |

## 交互与几何细节

### 轮播离焦变换

离开中间的卡片会略微缩小并变淡。

### 胶囊连续转移与多页窗口

圆点会跟随滑动逐渐变化。页数超过 `maxVisible` 时只显示一部分，两端较小的圆点表示还有更多页。

### 点按翻页与长按拖选

点击左半边到上一页，点击右半边到下一页；从右到左的语言方向相反。按住片刻后左右拖动，可以快速翻页。
