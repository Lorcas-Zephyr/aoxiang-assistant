# 滚动指示器、滚动过渡、弹性头图与速度模糊

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/scroll-effects.md)

给滚动内容添加效果，可以单独使用：

- `Modifier.mochiScrollIndicator`：可以拖动的滚动条。
- `Modifier.mochiScrollTransition`：列表项进出屏幕时缩小或变淡。
- `MochiStretchyHeader`：下拉时放大的顶部大图。
- `Modifier.mochiVelocityBlur`：快速滚动时的模糊。

系统减弱动态效果时，这些动画会自动关闭，滚动本身不受影响。

## 滚动指示器

`Modifier.mochiScrollIndicator` 可以用于 `LazyColumn`、网格、分页和普通滚动内容。普通滚动内容要把它放在 `verticalScroll` 之前，否则滚动条会跟着内容移走：

```kotlin
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.mochiScrollIndicator

val listState = rememberLazyListState()
val overscroll = rememberMochiOverscrollEffect()

LazyColumn(
    modifier = Modifier.mochiScrollIndicator(
        state = listState,
        insets = PaddingValues(top = 56.dp, bottom = 24.dp),
        overscroll = overscroll,
    ),
    state = listState,
    overscrollEffect = overscroll,
) {
    items(items) { item ->
        RowContent(item)
    }
}
```

### 绘制与交互机制

- **自动隐藏**：滚动时出现，停止一秒后消失。内容没有超出屏幕时不显示。
- **拉过头时变短**：传入与滚动内容共用的 `overscroll`，滚动条会在拉到尽头时变短。
- **可以拖动**：设置 `draggable = true` 后，按住滚动条片刻即可拖动，适合很长的列表。点击滚动条以外的地方不受影响。

### 参数与默认值

通用重载 `Modifier.mochiScrollIndicator` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `ScrollableState` | 必填 | 目标滚动容器状态（自动识别 `LazyListState`、`LazyGridState`、`LazyStaggeredGridState`、`PagerState` 与 `ScrollState`） |
| `orientation` | `Orientation` | `Orientation.Vertical` | 滚动轴向（各具体状态便捷重载自动从布局或 `vertical` 参数解析） |
| `spec` | `MochiScrollIndicatorSpec` | `MochiScrollIndicatorSpec.Default` | 几何尺寸、边距、显隐时序与拖拽配置 |
| `reverseScrolling` | `Boolean?` | `null` | 是否反向滚动；为 `null` 时自动读取懒加载状态的 `reverseLayout` |
| `overscroll` | `(() -> Float)?` | `null` | 自定义越界平移像素回调；为 `null` 且 `overscrollEffect` 为 `MochiOverscrollEffect` 时自动读取其主轴 `offset` |
| `overscrollEffect` | `OverscrollEffect?` | `null` | 容器共用的越界回弹实例，使滑块拖过两端时同步拉出越界并在松手后回弹 |
| `onDraggingChanged` | `(Boolean) -> Unit` | `{}` | 长按滑块直接拖拽状态变化回调 |

便捷重载（`ScrollState` / `LazyListState` / `LazyGridState` / `LazyStaggeredGridState` / `PagerState`）参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | 对应状态类型 | 必填 | 目标滚动容器的状态实例 |
| `vertical` | `Boolean` | `true` | 仅 `ScrollState` 重载提供：`true` 为竖向，`false` 为横向 |
| `insets` | `PaddingValues` | `PaddingValues()` | 在默认 `3.dp` 边距基础上附加的轨道内缩边距，用于避开浮动顶栏、底栏与安全区 |
| `overscroll` | `MochiOverscrollEffect?` | `null` | 与滚动容器共享的越界回弹实例 |
| `interactive` | `Boolean` | `true` | 是否允许长按滑块直接拖拽定位 |
| `color` | `Color` | `Color.Unspecified` | 指示器颜色；为 `Color.Unspecified` 时取 `MochiTheme.colorScheme.onSurface` 乘以 `Alpha` |

`MochiScrollIndicatorSpec` 属性（`MochiScrollIndicatorSpec.Default` 使用以下全部默认值）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `shape` | `Shape` | `MochiScrollIndicatorDefaults.Shape` | 滑块轮廓形状（默认 `MochiCapsule`胶囊） |
| `color` | `Color` | `Color.Unspecified` | 指示器颜色；为 `Color.Unspecified` 时解析为 `MochiTheme.colorScheme.onSurface` 乘以 `MochiScrollIndicatorDefaults.Alpha` |
| `thickness` | `Dp` | `MochiScrollIndicatorDefaults.Thickness` | 常规滚动时的指示器粗细 |
| `expandedThickness` | `Dp` | `MochiScrollIndicatorDefaults.ExpandedThickness` | 长按抓住直接拖拽时的展宽粗细 |
| `startPadding` | `Dp` | `MochiScrollIndicatorDefaults.StartPadding` | 轨道起始端留白（竖向为顶部，横向为阅读方向起始端） |
| `endPadding` | `Dp` | `MochiScrollIndicatorDefaults.EndPadding` | 轨道末尾端留白 |
| `edgePadding` | `Dp` | `MochiScrollIndicatorDefaults.EdgePadding` | 指示器距视口贴靠边缘的间隙 |
| `insets` | `PaddingValues?` | `null` | 四边独立覆盖边距；非 `null` 时整体替代 `startPadding`、`endPadding` 与 `edgePadding` |
| `minimumLength` | `Dp` | `MochiScrollIndicatorDefaults.MinimumLength` | 常规滚动时的最短胶囊长度 |
| `minimumOverscrollLength` | `Dp` | `MochiScrollIndicatorDefaults.MinimumOverscrollLength` | 越界拉动压短时的最短胶囊长度 |
| `fadeInMillis` | `Int` | `MochiScrollIndicatorDefaults.FadeInMillis` | 开始滚动时的淡入时长（毫秒，`0` 表示立即显示） |
| `fadeOutMillis` | `Int` | `MochiScrollIndicatorDefaults.FadeOutMillis` | 静置超时后的淡出时长（毫秒） |
| `autoHideMillis` | `Long` | `MochiScrollIndicatorDefaults.AutoHideMillis` | 停止滚动后开始淡出前的静置时长（毫秒） |
| `draggable` | `Boolean` | `true` | 是否允许长按可见滑块直接拖拽定位内容 |
| `longPressMillis` | `Long` | `MochiScrollIndicatorDefaults.LongPressMillis` | 按住可见滑块触发直接拖拽的静止时长（毫秒） |
| `dragHitSlop` | `Dp` | `MochiScrollIndicatorDefaults.DragHitSlop` | 围绕可见滑块外扩的触摸命中容差 |

`MochiScrollIndicatorDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `Shape` | `MochiCapsule` | 默认胶囊轮廓，展宽过程中始终保持半圆端头 |
| `Insets` | `PaddingValues(3.dp)` | 四边等距内缩快捷值 |
| `Thickness` | `3.dp` | 常规滚动时的指示器粗细 |
| `ExpandedThickness` | `8.dp` | 长按抓住直接操控时的指示器粗细 |
| `StartPadding` / `EndPadding` | `3.dp` | 轨道首尾两端默认留白 |
| `EdgePadding`（`EdgeInset`） | `3.dp` | 指示器距视口贴靠边缘的默认间距 |
| `DragHitSlop` | `12.dp` | 围绕可见滑块外扩的长按拖拽命中半径 |
| `MinimumLength`（`MinLength`） | `36.dp` | 常规滚动时的最短胶囊长度 |
| `MinimumOverscrollLength`（`CompressedMinLength`） | `7.dp` | 橡皮筋越界压短时的最短胶囊长度 |
| `Alpha` | `0.35f` | 默认颜色相对 `onSurface` 的不透明度 |
| `FadeInMillis` | `0` | 开始滚动时的淡入时长（毫秒，`0` 为立即显示） |
| `AutoHideMillis`（`HideDelayMillis`） | `1000L` | 停止滚动后保持可见的静置时长（毫秒） |
| `FadeOutMillis` | `250` | 静置结束后的淡出时长（毫秒） |
| `LongPressMillis` | `250L` | 触发滑块直接拖拽所需的按住静止时长（毫秒） |
| `ExpandMillis` / `RetractMillis` | `200` / `300` | 兼容保留的粗细过渡时长常量（毫秒）；内置滑块现改用 `MochiMotionTokens.Control` 与 `MochiMotionTokens.Settle` 弹簧过渡 |

### 底层几何计算与无状态绘制

面向无需挂载 `ScrollableState` 监听器、自行按帧计算或绘制滚动条的自定义视口容器：

`MochiScrollIndicatorGeometry` 表示滚动条的位置和长度：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `startPx` | `Float` | 指示器沿视口主轴的物理起点像素坐标（竖向为 `top`，横向为 `left`） |
| `lengthPx` | `Float` | 指示器沿视口主轴的像素长度 |
| `endPx` | `Float` | 指示器沿视口主轴的物理终点坐标（`startPx + lengthPx`） |
| `isVisible` | `Boolean` | 当前是否需要绘制（`lengthPx > 0f`） |
| `Empty` | `MochiScrollIndicatorGeometry` | 伴生空几何常量，在 `viewport / content > 0.99` 或轨道空间不足时返回 |

`calculateMochiScrollIndicator` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `viewportSizePx` | `Float` | 必填 | 视口沿主轴方向的像素尺寸 |
| `contentSizePx` | `Float` | 必填 | 内容沿主轴方向的总像素尺寸 |
| `scrollOffsetPx` | `Float` | 必填 | 自视觉起点的有界滚动像素偏移 |
| `overscrollPx` | `Float` | `0f` | 内容的实际越界平移像素（向下/向右为正，向上/向左为负） |
| `density` | `Float` | `1f` | 屏幕密度倍数，用于计算默认像素边距与最短长度 |
| `startInsetPx` | `Float` | `3f * density` | 轨道起始端像素留白 |
| `endInsetPx` | `Float` | `3f * density` | 轨道末尾端像素留白 |
| `reverseAxis` | `Boolean` | `false` | 横向 RTL 布局下镜像主轴物理起点坐标 |
| `minimumLengthPx` | `Float` | `36f * density` | 常规滚动时的最短像素长度 |
| `minimumOverscrollLengthPx` | `Float` | `7f * density` | 越界压短时的最短像素长度 |

`MochiScrollIndicatorMetrics` 接口成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `viewportSize` | `Int` | 视口沿主轴方向的像素尺寸（未完成测量时返回 `Int.MAX_VALUE`） |
| `contentSize` | `Int` | 包含两端 `contentPadding` 的内容总像素长度（未就绪时返回 `Int.MAX_VALUE`） |
| `scrollOffset` | `Int` | 自视觉起点的有界滚动像素偏移（未就绪时返回 `Int.MAX_VALUE`） |

`Modifier.drawMochiScrollIndicator` 参数（不含自动显隐计时器与触摸拦截的纯绘制修饰符）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `metrics` | `MochiScrollIndicatorMetrics?` | 必填 | 按帧读取的视口、内容总长与滚动偏移度量源（为 `null` 时跳过绘制） |
| `orientation` | `Orientation` | `Orientation.Vertical` | 主滚动轴向 |
| `spec` | `MochiScrollIndicatorSpec` | `MochiScrollIndicatorSpec.Default` | 形状、颜色、粗细与内缩边距配置 |
| `overscroll` | `() -> Float` | `{ 0f }` | 拉过头的距离，单位是像素 |
| `alpha` | `() -> Float` | `{ 1f }` | 不透明度，`0f..1f` |
| `expansion` | `() -> Float` | `{ 0f }` | 变粗的程度，`0f` 是 `thickness`，`1f` 是 `expandedThickness` |

## 滚动过渡

让列表项在进出屏幕时缩小、变淡或移动。把它加在 `LazyColumn`、`LazyRow`、网格或分页的每一项最外层，普通的 `Column` 加 `verticalScroll` 不支持：

```kotlin
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.scroll.MochiScrollTransitions
import ui.feice.mochi.effect.scroll.mochiScrollTransition

LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
    items(cards, key = { it.id }) { card ->
        PostcardView(
            card = card,
            modifier = Modifier.mochiScrollTransition(
                orientation = Orientation.Horizontal,
                insets = PaddingValues(horizontal = 16.dp),
                transition = MochiScrollTransitions.carousel(),
            ),
        )
    }
}
```

### 相位定义与内置预设

传入 `transition` 的 `phase` 取值范围为 `-1f..1f`：

- `0f`：整项完全位于去除 `insets` 后的可见视口内，保持默认恒等状态；
- `-1f..0f`：正在越过开头侧边缘（竖向为顶边，横向为阅读方向起始边，RTL 下自动翻转），绝对值表示超出边界占自身主轴尺寸的比例；
- `0f..1f`：正在越过末尾侧边缘，数值表示超出末尾边界的比例。

`MochiScrollTransitions` 提供三种预设转换函数：

- **`edgeFade(minScale, minAlpha)`**：越过首尾边缘时以中心为原点等比缩小并淡出，适用于竖向或横向列表。
- **`carousel(minScale, minAlpha)`**：越过左右边缘时以靠近视口内侧的边为缩放中心轻微缩小并降低不透明度，两侧卡片向视口内侧收拢。
- **`parallax(maxOffset, minScale, minAlpha, orientation)`**：越过边缘时沿滚动轴向视口内侧滞留微移，同时伴随轻度缩放与淡出。

### 参数与默认值

`Modifier.mochiScrollTransition` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `orientation` | `Orientation` | `Orientation.Vertical` | 宿主懒加载容器的滚动方向 |
| `insets` | `PaddingValues` | `PaddingValues()` | 可见视口范围的内缩边距（如浮动顶栏高度或轮播水平内边距），越过内缩边才开始变换 |
| `transition` | `GraphicsLayerScope.(phase: Float) -> Unit` | 必填 | 根据当前相位配置缩放、透明度、位移或旋转的图层回调 |

`MochiScrollTransitions` 预设参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `edgeFade: minScale` | `Float` | `0.92f` | 完全越出可见边缘时的缩放比例 |
| `edgeFade: minAlpha` | `Float` | `0f` | 完全越出可见边缘时的不透明度 |
| `carousel: minScale` | `Float` | `0.9f` | 完全越出两侧边缘时的缩放比例 |
| `carousel: minAlpha` | `Float` | `0.6f` | 完全越出两侧边缘时的不透明度 |
| `parallax: maxOffset` | `Dp` | `20.dp` | 完全越出边缘时朝视口内侧补偿的最大位移 |
| `parallax: minScale` | `Float` | `0.95f` | 完全越出边缘时的缩放比例 |
| `parallax: minAlpha` | `Float` | `0.75f` | 完全越出边缘时的不透明度 |
| `parallax: orientation` | `Orientation` | `Orientation.Horizontal` | 视差补偿位移的轴向 |

## 弹性头图

详情页顶部的大图，作为滚动内容的第一项使用，可以配合 `MochiTitleBar`：

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.scroll.MochiStretchyHeader
import ui.feice.mochi.effect.scroll.MochiStretchyHeaderDefaults
import ui.feice.mochi.effect.scroll.rememberMochiStretchyHeaderState
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults

val listState = rememberLazyListState()
val headerState = rememberMochiStretchyHeaderState(listState)
val barBottom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + MochiTitleBarDefaults.Height
val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
val barAlpha = MochiStretchyHeaderDefaults.barProgress(headerState, barBottom)
val backdrop = rememberMochiBarBackdrop()

Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop)
            .mochiScrollEdgeBlur(top = barBottom, alpha = barAlpha),
        state = listState,
        contentPadding = PaddingValues(bottom = navBottom + 24.dp),
    ) {
        item(key = "header") {
            MochiStretchyHeader(
                height = 320.dp,
                state = headerState,
            ) {
                Image(
                    bitmap = coverBitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        /* 下方分组列表项 */
    }

    MochiTitleBar(
        title = "水母馆",
        navigationIcon = { MochiBackButton() },
        titleProgress = barAlpha,
        backgroundProgress = barAlpha,
        backdrop = backdrop,
    )
}
```

### 拉伸、视差与顶栏联动

- **下拉放大**：在页面顶部下拉时，图片会放大，下方不会露出空隙。
- **上滑时移动较慢**：图片的移动速度由 `parallaxRatio` 控制。标题和按钮放在 `overlay` 里，它们不会跟着放大。
- **配合顶栏**：用 `rememberMochiStretchyHeaderState(listState)` 创建状态，再把 `MochiStretchyHeaderDefaults.barProgress(...)` 传给顶栏，图片滚走后顶栏会逐渐显示。

### 参数与默认值

`MochiStretchyHeader` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 应用于头图外层容器的修饰符 |
| `height` | `Dp` | `MochiStretchyHeaderDefaults.Height` | 未拉伸时的头图基准高度 |
| `state` | `MochiStretchyHeaderState?` | `null` | 可选状态对象，向外暴露折叠进度与实时几何读数 |
| `overscroll` | `MochiOverscrollEffect?` | `null` | 可选的显式越界回弹实例；为 `null` 时自动读取 `ProvideMochiOverscroll` 产生的视口坐标位移 |
| `parallaxRatio` | `Float` | `MochiStretchyHeaderDefaults.ParallaxRatio` | 向上正常滚动时的视差系数（`0f..1f`，`0f` 无视差，`0.5f` 半速上移，`1f` 固定于顶部） |
| `contentAlignment` | `Alignment` | `Alignment.Center` | 背景 `content` 在容器内的对齐方式 |
| `overlay` | `(@Composable BoxScope.() -> Unit)?` | `null` | 可选的前景叠加层，保持 `1:1` 尺寸随列表移动，不参与背景放大与视差偏移 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 参与越界放大与上滑视差的背景媒体插槽 |

`Modifier.mochiStretchyHeader` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiStretchyHeaderState?` | `null` | 可选状态对象，向外暴露折叠进度与实时几何读数 |
| `overscroll` | `MochiOverscrollEffect?` | `null` | 可选的显式越界回弹实例 |
| `parallaxRatio` | `Float` | `MochiStretchyHeaderDefaults.ParallaxRatio` | 向上正常滚动时的视差系数（`0f..1f`） |

`rememberMochiStretchyHeaderState` 与 `MochiStretchyHeaderDefaults.barProgress` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `listState` / `scrollState` | `LazyListState` / `ScrollState` | 可选重载 | 页面的滚动状态。传入后，图片滚出屏幕时进度仍然准确 |
| `headerIndex` | `Int` | `0` | `LazyListState` 重载中头图所在的列表项索引 |
| `state` | `MochiStretchyHeaderState` | 必填 | `barProgress` 读取的头图状态实例 |
| `barBottom` | `Dp` | 必填 | 顶栏下沿距滚动容器顶边的距离 |
| `fadeSpan` | `Dp` | `MochiStretchyHeaderDefaults.BarFadeSpan` | 头图底边触及 `barBottom` 前平滑淡入顶栏的滚动跨度 |

`MochiStretchyHeaderDefaults` 常量与 `MochiStretchyHeaderState` 读数：

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `280.dp` | 头图默认基准高度 |
| `ParallaxRatio` | `0.5f` | 向上正常滚动时的默认半速视差系数 |
| `BarFadeSpan` | `36.dp` | 顶栏标题与滚动边缘渐隐在头图收起末尾的默认过渡距离 |
| `state.progress` | `() -> Float`（`0f..1f`） | 无参折叠进度回调（`0f` 为展开，`1f` 为滚过头图底边） |
| `state.collapseProgress(collapsedInsetPx: Float = 0f)` | `0f..1f` | 扣除顶部预留像素高度后的折叠进度 |
| `state.heightPx` / `pullPx` / `scrollPx` | `Float`（px） | 图片原来的高度、下拉的距离和上滑的距离 |

## 速度感应运动模糊

`Modifier.mochiVelocityBlur` 在快速惯性甩动期间沿滚动轴施加单向各向异性运动模糊，慢速跟手和静止时不模糊：

```kotlin
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import ui.feice.mochi.effect.scroll.mochiVelocityBlur

val listState = rememberLazyListState()

LazyColumn(
    state = listState,
    modifier = Modifier.mochiVelocityBlur(state = listState),
) {
    items(messages, key = { it.id }) { message ->
        MessageRow(message)
    }
}
```

### 什么时候模糊

- **只在快速滚动时出现**：慢慢滑动时内容保持清晰。速度超过 `deadZoneVelocity` 后逐渐模糊，在 `fullBlurVelocity` 达到最大。
- **停下立即清晰**：滚动停止或手指按停后，模糊马上消失。

### 参数与默认值

`Modifier.mochiVelocityBlur`（`LazyListState` 与 `ScrollState` 重载）参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `LazyListState` / `ScrollState` | 必填 | 被监听帧间滚动速度的列表或滚动容器状态 |
| `orientation` | `Orientation` | `Orientation.Vertical` | 施加方向性运动模糊的轴向（`Vertical` 仅模糊 Y 轴，`Horizontal` 仅模糊 X 轴） |
| `enabled` | `Boolean` | `true` | 是否启用速度感应运动模糊 |
| `maxBlur` | `Dp` | `MochiVelocityBlurDefaults.MaxBlur` | 达到或超过 `fullBlurVelocity` 时的峰值单轴模糊半径 |
| `deadZoneVelocity` | `Dp` | `MochiVelocityBlurDefaults.DeadZoneVelocity` | 触发运动模糊的最小线速度死区（每秒 dp） |
| `fullBlurVelocity` | `Dp` | `MochiVelocityBlurDefaults.FullBlurVelocity` | 达到 `maxBlur` 满档模糊的线速度（每秒 dp） |

`Modifier.mochiVelocityBlur`（自定义像素速度源重载）参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `velocityPxPerSec` | `() -> Offset` | 必填 | 当前速度，单位是像素每秒 |
| `enabled` | `Boolean` | `true` | 是否启用速度感应运动模糊 |
| `maxBlur` | `Dp` | `MochiVelocityBlurDefaults.MaxBlur` | 达到或超过 `fullBlurVelocity` 时的各轴峰值模糊半径 |
| `deadZoneVelocity` | `Dp` | `MochiVelocityBlurDefaults.DeadZoneVelocity` | 触发各轴模糊的最小速度死区（每秒 dp） |
| `fullBlurVelocity` | `Dp` | `MochiVelocityBlurDefaults.FullBlurVelocity` | 各轴达到 `maxBlur` 的速度（每秒 dp） |

`MochiVelocityBlurDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxBlur` | `6.dp` | 高速滚动时的默认峰值单轴高斯模糊半径 |
| `DeadZoneVelocity` | `650.dp` | 速度死区（每秒 dp），低于该速度不模糊 |
| `FullBlurVelocity` | `3600.dp` | 达到 `MaxBlur` 满档运动模糊的速度（每秒 dp） |
