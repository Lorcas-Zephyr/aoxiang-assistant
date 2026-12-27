# 大标题页面与搜索栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/navbar.md)

标题骨架是一个完整的可滚动页面，包含顶栏、标题和返回按钮的位置。大标题在上滑时收进顶栏。

## 最小用法

<!-- snippet: large-title -->
```kotlin
@Composable
fun LibraryScreen(albums: List<String>, onOpen: (String) -> Unit) {
    // 根页面用大标题。点进去的页面换成 MochiCompactTitleScaffold，参数一样
    MochiLargeTitleScaffold(title = "专辑") {
        MochiListSection {
            albums.forEach { album ->
                MochiListRow(title = album, chevron = true, onClick = { onOpen(album) })
            }
        }
    }
}
```

## 说明

根页面可以用大标题 `MochiLargeTitleScaffold`，其他页面用 `MochiCompactTitleScaffold`。内容很长时用它们的懒加载版本。页面自己有滚动容器时，只使用顶栏 `MochiTitleBar`。

## 默认标题规则

- **先看页面层级**：大标题只给根页面，也就是标签页和应用首页。从别处点进去的页面，例如详情、编辑、设置子页，用 `MochiCompactTitleScaffold` 或 `MochiLazyCompactTitleScaffold`。每一页都放大标题，重量会全压在顶部，下面显得空。
- **根页面有分组小标题时**：用 `MochiCompactTitleScaffold`。页面里已经有「配色」「通用」这类小标题，再加大标题会显得重复。
- **根页面没有分组小标题时**：收件箱、目录这类页面可以用大标题。搜索时临时隐藏小标题，不需要更换骨架。
- **目录与标签页滚动折叠**：窗口高度达到 `480dp` 时，保留大标题的顶层目录页初始展开，向上滚动时大标题交接至顶栏居中标题，滚回顶部重新展开。配合 `MochiTabScaffold` 时，各标签页独立保存滚动位置，再次点击当前标签滚回顶部展开。

窗口高度不足 `480dp` 时，大标题骨架只显示顶栏里的紧凑标题。懒加载版本为标题保留索引 `0`，恢复滚动位置时正文不会错一项。搜索栏插槽仍然可用。

内容会避开屏幕边缘和键盘，最宽 `640dp` 并居中显示。要修改最大宽度，见[宽屏与横屏](../guide/wide-screens.md)。单独使用 `MochiTitleBar` 时，宽度由父布局决定。

## MochiLargeTitleScaffold 与 MochiCompactTitleScaffold

`MochiLargeTitleScaffold` 是可以滚动的完整页面，向上滑动时大标题收进顶栏。`MochiCompactTitleScaffold` 的参数相同，标题一直显示在顶栏里。

两个骨架已托管正文滚动与状态栏、底部栏安全区（通过 `MochiTabScaffoldDefaults.contentBottomPadding()` 自动避让底部标签栏），并保证内容不满一屏时仍可拉出越界回弹与下拉刷新；外层不要再套 `verticalScroll` 或重复添加状态栏内边距。

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLargeTitleScaffold

@Composable
fun InboxScreen(onRefresh: suspend () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    MochiLargeTitleScaffold(
        title = "收件箱",
        subtitle = "刚刚更新",
        navigationIcon = { MochiBackButton() },
        actions = { MochiBarButton("编辑", onClick = { }, navId = "app.primary") },
        searchBar = { MochiSearchBar(query = query, onQueryChange = { query = it }) },
        onRefresh = onRefresh,
    ) {
        MochiListSection {
            MochiListRow("欢迎使用 Mochi", chevron = true, onClick = { })
        }
    }
}

@Composable
fun SettingsScreen() {
    var query by rememberSaveable { mutableStateOf("") }
    MochiCompactTitleScaffold(
        title = "设置",
        navigationIcon = { MochiBackButton() },
        searchBar = { MochiSearchBar(query = query, onQueryChange = { query = it }) },
    ) {
        MochiListSection(header = "连接") {
            MochiListRow("无线局域网", value = "已连接", chevron = true, onClick = { })
        }
        MochiListSection(header = "通用") {
            MochiListRow("关于本机", chevron = true, onClick = { })
        }
    }
}
```

### 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 页面标题；大标题骨架同时用作正文大标题与折叠后的顶栏标题，紧凑骨架仅显示在顶栏 |
| `modifier` | `Modifier` | `Modifier` | 外层骨架容器修饰符 |
| `subtitle` | `String?` | `null` | 可选导航副标题 |
| `scrollState` | `ScrollState` | `rememberScrollState()` | 正文 `Column` 的纵向滚动状态 |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | 顶栏左侧插槽，通常传入 `MochiBackButton()` |
| `actions` | `(@Composable RowScope.() -> Unit)?` | `null` | 顶栏右侧操作区（项间距 `8.dp`） |
| `searchBar` | `(@Composable () -> Unit)?` | `null` | 可选搜索栏，位于大标题下方（间距 `12.dp`）或紧凑页正文顶部 |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | 页面背景色与顶栏滚动边缘底色 |
| `barHeight` | `Dp` | `MochiTitleBarDefaults.Height`（`50.dp`） | 不含状态栏安全区的顶栏高度 |
| `contentSpacing` | `Dp` | `MochiListDefaults.SectionSpacing`（`28.dp`） | 正文相邻子项之间的纵向间距 |
| `onRefresh` | `(suspend () -> Unit)?` | `null` | 可选挂起刷新回调；为 `null` 时不启用下拉刷新 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 正文内容（左右各留 `16.dp` 边距；紧凑骨架在顶栏下额外留 `12.dp` 顶部间距） |

顶栏里的操作用 `MochiBackButton`、`MochiBarButton`、`MochiBarIconButton`、`MochiBarIconDropdown` 或 `MochiBarGroup`，见[顶栏按钮](button.md#顶栏按钮)。切换页面时要让按钮留在原位平滑变化，见[共享顶栏](../guide/navigation.md#共享顶栏)。演示页面见 [NavBarPage.kt](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/NavBarPage.kt)。

### 折叠大标题、吸附与光学左对齐

- **标题太长时**：先缩小字号，仍放不下再省略。
- **标题区惯性吸附**：当松手后的惯性落点或拖动停顿位于整个标题区（含大标题与 `searchBar`）中间时，骨架以顶栏小标题淡入中点为分界自动调整惯性减速率或启动 `MochiMotionTokens.Settle` 弹簧，停在完全展开或完全收起位置。
- **共享标题飞行**：在页面外层提供 `LocalMochiNavTitleSharedKey` 时，顶栏标题自动登记为 `ContentScale.Fit` 的 `mochiNavSharedElement`，来源卡片变形转场时，卡片上的标题文本会飞入顶栏。

### 副标题

传入 `subtitle` 时，大标题下方显示一行副标题，收起后显示在顶栏标题下方。

### 下拉刷新与滚动收起键盘

- **下拉刷新**：传入 `onRefresh` 即可启用，函数执行完后刷新动画自动结束。其他滚动内容的用法见[下拉刷新](refresh.md)。
- **收起键盘**：开始滚动页面时自动收起键盘，搜索框里的内容不变。

## 懒加载骨架（MochiLazyLargeTitleScaffold / MochiLazyCompactTitleScaffold）

内容超过一屏时，用 `MochiLazyLargeTitleScaffold` 或 `MochiLazyCompactTitleScaffold`。区别只有两处：滚动状态改为 `listState`，内容用 `item` 和 `items` 添加。大标题和搜索栏算作第 `0` 项。

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun SourcesScreen(sources: List<String>, onDelete: (String) -> Unit) {
    val destructiveColor = MochiTheme.colorScheme.error
    MochiLazyCompactTitleScaffold(title = "来源") {
        item {
            MochiListSection(header = "概览") {
                MochiListRow("已启用来源", value = "${sources.size}")
            }
        }
        mochiListSection("all-sources", header = "全部来源") {
            rows(sources, key = { it }) { name ->
                MochiListRow(name, chevron = true, onClick = { })
            }
        }
        items(sources.size, key = { "full-bleed:${sources[it]}" }) { index ->
            MochiSwipeRow(
                actions = listOf(
                    MochiSwipeAction("删除", destructiveColor, onClick = { onDelete(sources[index]) }, removesRow = true),
                ),
                modifier = Modifier.layout { measurable, constraints ->
                    val pad = 16.dp.roundToPx()
                    val width = constraints.maxWidth + pad * 2
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(constraints.maxWidth, placeable.height) { placeable.place(-pad, 0) }
                },
            ) {
                MochiListRow(sources[index])
            }
        }
    }
}
```

- **分组**：每个 `MochiListSection` 放进一个 `item`，行数很多时用 `mochiListSection`。滑出屏幕的内容会被回收，需要保留的状态用 `rememberSaveable`。
- **增减动画**：列表项增加时淡入，其他项平滑移动，不需要另外设置。
- **铺满宽度的行**：骨架两侧有 `16.dp` 边距。聊天列表这类需要贴到屏幕边缘的行，用 `Modifier.layout` 把宽度加大 `32.dp`，并左移 `16.dp`。

## MochiTitleBar

页面自己使用 `LazyColumn`、网格或分页时，直接放置 `MochiTitleBar`。它已经包含状态栏的高度，不要再加状态栏留白；下方内容的顶部留白是状态栏高度加 `MochiTitleBarDefaults.Height`。

平板上所有页面共用一个顶部标签栏时，用 `LocalMochiTitleBarReservation` 告诉页面标签栏占了多宽，标题会自动避开它。空间不够时标题会隐藏。

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.theme.MochiDefaults

@Composable
fun CustomListScreen() {
    val listState = rememberLazyListState()
    val background = MochiDefaults.groupedBackground()
    val backdrop = rememberMochiBarBackdrop(background)
    val edgeProgress = MochiScrollEdgeDefaults.progress(listState)
    val barBottom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + MochiTitleBarDefaults.Height

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(backdrop)
                .mochiScrollEdgeBlur(barBottom, alpha = edgeProgress),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = barBottom + 12.dp,
                end = 16.dp,
                bottom = MochiTabScaffoldDefaults.contentBottomPadding(),
            ),
        ) {
            // 列表内容
        }
        MochiTitleBar(
            title = "自定义列表",
            navigationIcon = { MochiBackButton() },
            actions = { MochiBarButton("完成", onClick = { }, navId = "app.primary") },
            background = background,
            backgroundProgress = edgeProgress,
            backdrop = backdrop,
        )
    }
}
```

### 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 顶栏居中标题（`navTitle`），文案变化时原地模糊替换 |
| `modifier` | `Modifier` | `Modifier` | 顶栏外层容器修饰符 |
| `subtitle` | `String?` | `null` | 可选居中副标题（`12.sp` / 行高 `14.sp`），文案变化时原地模糊替换 |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | 左侧控件插槽（距左边 `16.dp`） |
| `actions` | `(@Composable RowScope.() -> Unit)?` | `null` | 右侧操作插槽（间距 `8.dp`，距右边 `16.dp`） |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | 顶栏滚动边缘底色 |
| `barHeight` | `Dp` | `MochiTitleBarDefaults.Height`（`50.dp`） | 不含状态栏的顶栏高度 |
| `titleProgress` | `() -> Float` | `{ 1f }` | 标题的显示程度，`0f` 隐藏，`1f` 完全显示。有自己的大标题时，传入滚动进度 |
| `backgroundProgress` | `() -> Float` | `titleProgress` | 顶栏背景的显示程度。标题一直显示时，传入 `MochiScrollEdgeDefaults.progress(state)`，避免停在顶部时遮住内容 |
| `backdrop` | `MochiBackdrop?` | `null` | 正文背景录制来源（`rememberMochiBarBackdrop` 配合正文的 `mochiBackdropSource`），供液态玻璃栏按钮取样；为 `null` 时沿用外层 `LocalMochiBackdrop` |

### MochiTitleBarDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `50.dp` | 不含状态栏安全区的标准顶栏高度 |
| `ContentLift` | `3.dp` | 按钮与标题相对栏几何中心向上的绘制偏移量 |

## 滚动边缘效果

顶栏的滚动边缘效果拆成两个修饰符，不需要额外绘制分隔线，玻璃或模糊也不会取样自身：

1. **滚动内容加 `Modifier.mochiScrollEdgeBlur(top, alpha)`**：`top` 是状态栏加顶栏的高度，滚到这个范围里的内容会变模糊。
2. **栏侧 `Modifier.mochiScrollEdgeFade(color, bottom, extent, alpha, tone)`**（`ui.feice.mochi.navigation`）：挂在顶栏或底栏上，绘制半透明或渐隐的页面底色，并自动包含 `mochiNavOccluder()`。

标题骨架已经自动处理。自定义页面用 `MochiScrollEdgeDefaults.progress(state)` 得到滚动进度，同时传给 `mochiScrollEdgeBlur` 的 `alpha` 和顶栏的 `backgroundProgress`，这样停在顶部时不会显示模糊。

### 顶栏样式（MochiTopBarStyle 与 MochiScrollEdge）

通过主题 `MochiMaterials(scrollEdge = ...)` 配置顶栏边缘样式（预设参数见 [iOS 外观 → 滚动边缘效果](../guide/ios-theme.md#滚动边缘效果)）：

| 样式 | 行为与默认预设（`MochiScrollEdge.of(style)`） |
|---|---|
| `MochiTopBarStyle.Frosted` | 默认样式。顶栏后面的内容均匀模糊，下沿有一条细线 |
| `MochiTopBarStyle.GradientBlur` | 模糊从上到下逐渐减弱，没有细线 |
| `MochiTopBarStyle.SolidFade` | 栏内铺满不透明页面底色，向内容侧延伸 `extent`（`16.dp`）渐隐至透明，不模糊。当 `materials.scrollEdge == null` 或模糊样式下 `MochiGraphics.blur` 为 `false` 时自动回退为此样式 |
| `MochiTopBarStyle.TranslucentFade` | 从栏起始边到栏外延伸段末端（总跨度 `栏高 + extent`，默认 `extent = 20.dp`）执行单段纯线性渐隐（峰值浅色 `0.86f`、深色 `0.8f` 线性递减至 `0`，前段不铺平顶实心色块），不模糊 |

底部工具栏用 `Modifier.mochiScrollEdgeFade(color, bottom = true)`，它只让内容逐渐变淡，不会模糊。要让页面里一小块滚动内容的边缘变淡，用 `mochiScrollFadeMask`。

## MochiSearchBar

位于 `ui.feice.mochi.basic` 包。采用胶囊形输入框：左侧放置与胶囊圆头同心的放大镜图标（左内边距 `(height - 18.dp) / 2`），占位文案支持淡入淡出过渡，输入非空时右侧原地缩放显出 `18.dp` 圆形清除按钮（点击热区宽 `32.dp`、高等于输入框高度）。

- **聚焦圆形关闭按钮**：输入框获得焦点时，右侧滑入并淡入一颗同高度的圆形 `✕` 按钮（`MochiButtonStyle.Glass`，带按压形变与发光），胶囊输入框同步按权重收窄让位；点击 `✕` 会清空输入、清除焦点并收起软键盘、回调 `onCancel()`，随后按钮收回。
- **材质自适应**：放在提供背景来源的顶栏内且 `MochiTheme.materials.controlGlass != null` 时，搜索框与圆形 `✕` 按钮都渲染为液态玻璃；放在标题骨架的正文标题区或普通正文内时，胶囊使用 `onSurface 8%` 纯色填充（正文标题区内同时关闭外阴影，避免长列表滚动时取样自身）。
- **高度**：默认 `36.dp`。与顶栏按钮放在同一行时，传入 `height = MochiButtonDefaults.BarItemSize`，上下边缘才能对齐。

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
fun BarSearchRow(query: String, onQueryChange: (String) -> Unit, onFilter: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            modifier = Modifier.weight(1f),
            placeholder = "搜索邮件",
            height = MochiButtonDefaults.BarItemSize,
        )
        MochiBarIconButton(onClick = onFilter, navId = "app.filter", contentKey = "filter") {
            MochiLucideIcon("sliders-horizontal")
        }
    }
}
```

### 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `query` | `String` | 必填 | 当前搜索文本 |
| `onQueryChange` | `(String) -> Unit` | 必填 | 文本输入或点击清除按钮时的回调 |
| `modifier` | `Modifier` | `Modifier` | 外层行容器修饰符 |
| `placeholder` | `String` | 本地化的「搜索」 | 输入为空时显示的占位文本 |
| `cancelText` | `String` | 本地化的「取消」 | 右侧聚焦圆形 `✕` 按钮的无障碍说明（`contentDescription`） |
| `onSearch` | `(String) -> Unit` | `{}` | 软键盘触发 `ImeAction.Search` 时的回调 |
| `onCancel` | `() -> Unit` | `{}` | 点击右侧圆形 `✕` 按钮清空并失焦后的回调 |
| `height` | `Dp` | `MochiSearchBarDefaults.Height`（`36.dp`） | 输入胶囊与右侧圆形 `✕` 按钮的高度；与顶栏按钮并排时传 `MochiButtonDefaults.BarItemSize`（`44.dp`） |
