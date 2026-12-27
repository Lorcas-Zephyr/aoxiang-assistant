# MochiTabBar

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/tabbar.md)

底部标签栏在应用的几个主要页面之间切换。屏幕较宽时，它自动变成侧栏。

## 最小用法

<!-- snippet: tabs -->
```kotlin
val tabs = remember {
    persistentListOf(
        MochiTabItem("首页") { tint -> MochiLucideIcon("house", tint = tint) },
        MochiTabItem("设置") { tint -> MochiLucideIcon("settings", tint = tint) },
    )
}

MochiTabScaffold(items = tabs) { index ->
    if (index == 0) home() else settings()
}
```

## 说明

一般使用 `MochiTabScaffold`，它包含标签栏和各个页面，屏幕较宽时自动改用侧栏。只需要一条标签栏、自己管理页面时，用 `MochiTabBar`。

用 `MochiTabScaffold` 跨项点选时，只有参与切换的页面分配文字宽度。按住拖动仍会逐项预览。预热期间保留旧页，随后按各页的可见比例叠放，连续改点也不会露出空白背景。

## 引入

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabBarSearch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.rememberMochiTabBarScrollBehavior
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.mochiHideWhenCovered
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
```

## 根页脚手架：MochiTabScaffold

宽度小于 `600dp` 时显示底栏，否则显示[侧栏](navigation-rail.md)。切换时，当前标签和滚动位置都会保留。要一直显示底栏，传 `adaptiveNavigation = false`。

用 `railBehavior` 设置侧栏显示哪些文字。显示侧栏时，`LocalMochiBottomBarInset` 为 `0.dp`，随滚动收起也不会生效。

- **保留页面状态**：切换标签后，原来页面的内容和滚动位置都会保留。设置 `swipeBetweenTabs` 后可以左右滑动切换。
- **再次点击回到顶部**：使用标题骨架的页面自动支持。自己使用 `LazyColumn` 的页面，加上 `MochiTabReselectHandler { listState.animateScrollToItem(0) }`。
- **底部留白**：标题骨架会自动留出标签栏的高度。自己使用滚动列表时，底部边距用 `MochiTabScaffoldDefaults.contentBottomPadding()`。
- **滚动收起与背景采样**：内容向下滚动时底栏收起为仅显示当前图标的圆形胶囊，向上滚动时展开（纯色与玻璃材质行为一致）；自动录制底部条带为 `MochiBackdrop` 并直接传给 `MochiTabBar(backdrop = ...)`，不覆写子页面的 `LocalGlassSources`。
- **侧推自动隐藏**：内置 `Modifier.mochiHideWhenCovered()`，作为 `MochiNavHost` 根页时侧推子页会自动收起标签栏。

```kotlin
val tabs = remember {
    persistentListOf(
        MochiTabItem(
            label = "目录",
            selectedIcon = { tint -> MochiLucideIcon("layout-grid", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("layout-grid", tint = tint) },
        MochiTabItem(
            label = "检测",
            selectedIcon = { tint -> MochiLucideIcon("scan", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("scan", tint = tint) },
        MochiTabItem(
            label = "设置",
            selectedIcon = { tint -> MochiLucideIcon("settings", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("settings", tint = tint) },
    )
}
val tabState = rememberMochiTabScaffoldState()

MochiNavHost(navigator) { route ->
    when (route) {
        "home" -> MochiTabScaffold(
            items = tabs,
            state = tabState,
            onSelect = { viewModel.onTabSelected(it) },
        ) { index ->
            when (index) {
                0 -> CatalogPage()
                1 -> DetectorPage()
                else -> SettingsPage()
            }
        }
        "detail" -> DetailPage(
            onOpenDetector = {
                tabState.select(1)
                navigator.popTo(0)
            },
        )
    }
}
```

### MochiTabScaffold 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | 必填 | 标签项列表 |
| `adaptiveNavigation` | `Boolean` | 省略时为 `true` | 传 `false` 可在任意宽度下保留底栏 |
| `modifier` | `Modifier` | `Modifier` | 外层全屏容器修饰符 |
| `state` | `MochiTabScaffoldState` | `rememberMochiTabScaffoldState()` | 选中状态持有者；在代码中调用 `state.select(index)` 切换标签 |
| `onSelect` | `(Int) -> Unit` | `{}` | 点击标签或左右滑换页完成后的回调 |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | 标签栏配色 |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | 底栏尺寸、物理参数与标签显示规则 |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | 页面容器底色及玻璃背景采样的基底色 |
| `swipeBetweenTabs` | `Boolean` | `true` | 是否允许左右滑动页面切换标签 |
| `collapseOnScroll` | `Boolean` | `true` | 是否随正文滚动收起与展开标签栏；设为 `false` 时常驻展开，重选回顶与导航收起照常生效 |
| `railBehavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | 宽屏常驻侧栏的文字档位（默认仅选中项显示文字 `selectedLabelOnly = true`，可选全部文字或仅图标）、弹性拉伸与触感参数 |
| `railStyle` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | 宽屏常驻侧栏外观（默认 `Docked` 贴边通高，可选 `Floating` 同心悬浮包裹） |
| `railIndicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | 宽屏常驻侧栏选中块形状（默认 `Pill` 原版胶囊，可选 `Tile` 包裹图标与文字） |
| `railSolidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | 侧栏的选中项是否有底色 |
| `railColors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(railSolidSelected, railStyle)` | 与 `MochiTabBarDefaults.colors()` 同源的宽屏常驻侧栏配色 |
| `railDividersAfter` | `Set<Int>` | `emptySet()` | 宽屏常驻侧栏在对应索引项目下方插入分组短分隔线 |
| `railFooter` | `(@Composable ColumnScope.() -> Unit)?` | `null` | 宽屏常驻侧栏底部固定项插槽（可配合 `MochiNavigationRailItem`） |
| `content` | `@Composable (index: Int) -> Unit` | 必填 | 第 `index` 个标签对应的页面内容 |

### 状态与底部留白辅助 API

- `rememberMochiTabScaffoldState(initialIndex: Int = 0): MochiTabScaffoldState`：跨配置变更保存当前选中索引 `selectedIndex`，通过 `select(index: Int)` 触发带景深动画的标签切换。
- `MochiTabReselectHandler(onReselect: suspend () -> Unit)`：在标签页内登记重选当前标签时的挂起动作；在 `MochiTabScaffold` 之外调用时无操作。
- `LocalMochiBottomBarInset`：`ProvidableCompositionLocal<Dp>`（默认 `0.dp`），表示底部栏从屏幕下沿向上占据的总高度（含系统导航栏与外边距）。

`MochiTabScaffoldDefaults` 常量与计算函数：

| 名称 | 值 | 说明 |
|---|---|---|
| `BarClearance` | `16.dp` | 有底部栏时，滚动内容末尾与底部栏上沿之间的间距 |
| `EndPadding` | `40.dp` | 无底部栏时，滚动内容末尾在系统导航栏上方的留白 |
| `contentBottomPadding()` | `@Composable () -> Dp` | 有底部栏时返回 `maxOf(nav + EndPadding, bar + BarClearance)`，无底部栏时返回 `nav + EndPadding` |

## 独立标签栏：MochiTabBar

当标签栏不位于应用根页，或需要组合独立搜索圆钮（`search`）与上方附件条（`accessory`）时，直接使用 `MochiTabBar`。

```kotlin
var selectedTab by rememberSaveable { mutableIntStateOf(0) }
val scrollBehavior = rememberMochiTabBarScrollBehavior()
val items = remember {
    persistentListOf(
        MochiTabItem(
            label = "首页",
            selectedIcon = { tint -> MochiLucideIcon("house", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("house", tint = tint) },
        MochiTabItem(
            label = "搜索",
            selectedIcon = { tint -> MochiLucideIcon("search", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("search", tint = tint) },
        MochiTabItem(
            label = "我的",
            selectedIcon = { tint -> MochiLucideIcon("user", tint = tint, style = MochiIconStyle.Filled) },
        ) { tint -> MochiLucideIcon("user", tint = tint) },
    )
}

Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(bottom = 104.dp),
    ) { /* 列表内容 */ }

    MochiTabBar(
        selectedIndex = selectedTab,
        onSelect = { selectedTab = it },
        items = items,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        scrollBehavior = scrollBehavior,
    )
}
```

`icon` 与 `selectedIcon` 接收当前帧插值后的 `tint` 颜色：指示块滑过标签时，该颜色在 `colors.content` 与 `colors.selectedContent` 之间连续过渡，直接传给 `MochiLucideIcon` 的 `tint` 参数。

### MochiTabBar 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selectedIndex` | `Int` | 必填 | 当前选中项索引（内部限制在 `0..items.lastIndex`） |
| `onSelect` | `(Int) -> Unit` | 必填 | 点击其他标签或按住滑选松手落定在其他标签时调用 |
| `items` | `ImmutableList<MochiTabItem>` | 必填 | 标签项集合；为空时不渲染任何内容 |
| `modifier` | `Modifier` | `Modifier` | 外层容器修饰符（内部已附加 `mochiNavOccluder()`） |
| `enabled` | `Boolean` | `true` | 是否响应触摸手势 |
| `scrollBehavior` | `MochiTabBarScrollBehavior?` | `null` | 滚动收起控制器；传 `null` 时不随滚动收起 |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | 胶囊、指示块、内容、投影与角标配色 |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | 尺寸、果冻与融球参数、触感及标签显示模式 |
| `windowInsets` | `WindowInsets` | `MochiTabBarDefaults.windowInsets` | 默认避让底部系统导航栏；嵌入非全屏容器时传 `WindowInsets(0)` |
| `onReselect` | `((Int) -> Unit)?` | `null` | 点击或滑选松手落在当前已选中项时的回调（常用于回顶） |
| `search` | `MochiTabBarSearch?` | `null` | 右侧独立搜索圆钮配置；传 `null` 时不显示 |
| `accessory` | `(@Composable (inline: Boolean) -> Unit)?` | `null` | 上方胶囊附件条内容；收起并入底栏同行时 `inline` 为 `true` |
| `material` | `MochiGlass?` | `MochiTheme.materials.bar` | 标签栏使用的玻璃，`null` 时是纯色 |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | 玻璃取样的背景来源，详见 [iOS 外观与玻璃材质](../guide/ios-theme.md) |

### MochiTabItem 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `label` | `String` | 必填 | 标签标题（竖排 `10.sp` Semibold，横排 `13.sp` Semibold），同时作为无障碍 `Role.Tab` 的名称 |
| `selectedIcon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 选中态图标（通常为实心样式）；传 `null` 时始终使用 `icon` |
| `badge` | `String?` | `null` | 右上角角标：`null` 不显示，`""` 显示 `10.dp` 小红点，非空字符串显示 `18.dp` 高胶囊文本 |
| `icon` | `@Composable (tint: Color) -> Unit` | 必填 | 默认未选中态图标（通常为描边样式） |

图标是 `ImageVector` 时，可以用更短的写法 `MochiTabItem(label, icon, selectedIcon = icon, badge = null, size = 24.dp)`。

### 配色与手感默认值

`MochiTabBarDefaults.colors()` 返回 `MochiTabBarColors`：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | 浅色 `surfaceContainerLowest`，深色 `surfaceContainerHigh` | 纯色胶囊底色 |
| `indicator` | `Color` | `MochiDefaults.selectedIndicator()`（`secondaryContainer`） | 选中指示块底色（与侧栏、下拉菜单、回应条同源） |
| `selectedContent` | `Color` | `MochiDefaults.selectedContent(glass)`（优先取 `LocalMochiControlPalette.current?.tabSelected`，否则玻璃栏取 `primary`、纯色栏取 `onSecondaryContainer`） | 选中项图标与文字颜色（Nothing 外观下为红色） |
| `content` | `Color` | 玻璃栏 `onSurface`，纯色栏 `onSurfaceVariant` | 未选中项图标与文字颜色 |
| `shadow` | `Color` | `shadow` | 纯色胶囊柔和双层投影颜色 |
| `badge` | `Color` | `error` | 角标胶囊底色 |
| `onBadge` | `Color` | `onError` | 角标文字颜色 |

`MochiTabBarDefaults.behavior()` 与 `MochiTabBarDefaults.iconOnlyBehavior()` 返回 `MochiTabBarBehavior`：

| 参数 | 类型 | 默认值（`behavior` / `iconOnlyBehavior`） | 说明 |
|---|---|---|---|
| `height` | `Dp` | `64.dp` / `52.dp` | 胶囊高度 |
| `itemWidth` | `Dp` | `92.dp` / `60.dp` | 每项理想宽度；总宽小于可用宽度时整条收窄并居中 |
| `gel` | `Float` | `0.6f` | 纯色栏指示块移动时的果冻拉伸强度，`0f` 关闭 |
| `fuseRadius` | `Dp` | `22.dp` / `18.dp` | 纯色栏尾随水滴与指示块之间的融球颈半径，`0.dp` 关闭水滴 |
| `pressScale` | `Float` | `1.12f` | 纯色栏按住时指示块的放大倍率 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 按住滑过标签边界时的触感配置 |
| `showLabels` | `Boolean` | `true` / `false` | 是否常驻显示标签文字（`iconOnlyBehavior` 固定为 `false`） |
| `selectedLabelOnly` | `Boolean` | `false` | 是否仅在选中项显示标签（竖排于图标下方，或仅图标模式下横排于图标右侧） |

### 平板顶部标签

平板顶部的文字标签栏，用 `textOnly = true` 只显示文字，用 `leadingAction` 和 `trailingAction` 在两端各放一个按钮，例如打开侧栏和搜索。记得给它们写读屏说明。

## 布局变体

仅图标、仅选中项显示标签、独立搜索圆钮与上方附件条都由同一个 `MochiTabBar` 提供，可以组合使用。

### 仅图标模式

```kotlin
MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    behavior = MochiTabBarDefaults.iconOnlyBehavior(),
)
```

`iconOnlyBehavior()` 默认高 `52.dp`、每项宽 `60.dp`，隐藏文字并将图标置于单元格中心，指示块接近圆形；底栏圆角仍等于指示块圆角加 `4.dp` 内边距。也可向 `MochiTabBarDefaults.behavior(showLabels = false)` 传入自定义宽高。

### 仅选中项显示标签

```kotlin
// 竖排：选中项标签位于图标下方
val stackedBehavior = MochiTabBarDefaults.behavior(selectedLabelOnly = true)

// 横排：仅图标布局下，选中项标签展开在图标右侧
val inlineBehavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true)
```

- **带标签竖排（`showLabels = true`）**：未选中项图标下移 `7.dp` 在整格内居中；选中时图标上移让出空间，`10.sp` Semibold 标签以内容变换同款的模糊透明度曲线（`MochiBlurTransitions.Appear`）淡入，取消选中时反向模糊淡出。
- **仅图标横排（`showLabels = false`）**：选中项在图标右侧 `6.dp` 处横向展开 `13.sp` Semibold 标签。每个单元格的附加宽度等于自身标签宽度乘以当前选中程度，指示块滑动或按住拖拽时各格宽度与底栏总宽连续插值，无布局跳变；按住滑选按各格实时宽度映射手指位置。

### 独立搜索圆钮

```kotlin
var searching by rememberSaveable { mutableStateOf(false) }
var query by rememberSaveable { mutableStateOf("") }

MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    search = MochiTabBarSearch(
        active = searching,
        onActiveChange = { searching = it },
        query = query,
        onQueryChange = { query = it },
        placeholder = "搜索",
    ),
)
```

`MochiTabBarSearch` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `active` | `Boolean` | 必填 | 是否处于搜索展开状态 |
| `onActiveChange` | `(Boolean) -> Unit` | 必填 | 点击搜索圆钮展开（`true`），或点击左侧小圆 / 按系统返回键退出（`false`）时调用 |
| `query` | `String` | 必填 | 当前搜索关键词 |
| `onQueryChange` | `(String) -> Unit` | 必填 | 输入文本变更回调 |
| `placeholder` | `String?` | `null` | 省略时，搜索框占位文字和圆钮的无障碍说明均使用本地化的「搜索」。 |
| `onSearch` | `(String) -> Unit` | `{}` | 软键盘触发 `ImeAction.Search` 时的回调 |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 圆钮图标；传 `null` 时绘制内置 `22.dp` 放大镜 |

- 静止时，底栏右侧间隔 `8.dp` 放置直径等于 `behavior.height` 的圆形按钮，支持按压发光与弹性形变；底栏可用宽度相应让出一个圆钮加间距。
- 点击圆钮后，底栏收窄为仅显示当前选中图标的圆钮，搜索圆钮同步展开为搜索输入框并自动请求焦点；纯色栏在过渡中段于两块胶囊之间拉出最大半径 `14.dp` 的融球颈，静止后消失。
- 点击左侧圆钮或按系统返回键触发 `onActiveChange(false)`，两块形状沿原弹簧缩回并清除焦点收起键盘。

### 上方附件条

```kotlin
MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    scrollBehavior = scrollBehavior,
    accessory = { inline ->
        if (inline) CompactMiniPlayer() else ExpandedMiniPlayer()
    },
)
```

- 展开态下，附件条是高度 `48.dp`、浮在底栏上方 `8.dp` 的独立胶囊，宽度与底栏整行（含右侧搜索圆钮）对齐，组件总高度包含附件条与间距。
- 随滚动收起时，附件条沿同一收起进度连续下移至底栏同行，填入左侧小圆右侧的剩余宽度（存在搜索圆钮时，搜索圆钮停在最右端）。
- 收起落定后回调参数 `inline` 变为 `true`，两套内容通过 `MochiBlurCrossfade` 模糊交叉替换。
- 附件条具备独立的柔和投影、按压发光与形变；进入搜索状态时淡出并屏蔽点击事件。

## 交互与纯色栏细节

### 图标与角标

- **选中图标**：传入 `selectedIcon` 后，选中时换成另一个图标。玻璃标签栏一直使用 `selectedIcon`，用颜色区分是否选中。
- **角标**：用 `badge` 设置，数字变化时会滚动。样式见[角标](badge.md)。

### 拖拽形变、水滴融球颈与柔和投影

- 按住标签栏后可以左右滑动选择，松手后切换到手指所在的标签。

### 滚动联动与编程收起

用 `rememberMochiTabBarScrollBehavior()` 让标签栏在向下滚动时收起、向上滚动时展开。把它的 `nestedScrollConnection` 加到滚动内容上。也可以调用 `collapse()` 和 `expand()` 自己控制：

```kotlin
val scrollBehavior = rememberMochiTabBarScrollBehavior()

MochiSwitch(
    checked = scrollBehavior.collapsed,
    onCheckedChange = { shouldCollapse ->
        if (shouldCollapse) scrollBehavior.collapse() else scrollBehavior.expand()
    },
)
MochiTabBar(
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    items = items,
    scrollBehavior = scrollBehavior,
)
```

### 页面导航收起

在 `MochiNavHost` 页面中自建 `MochiTabBar` 时，添加 `Modifier.mochiHideWhenCovered()`（`MochiTabScaffold` 已内置）：

- **推入新页面时**：标签栏跟着原来的页面一起移走，返回时一起回来。
- **来源卡片转场（`mochiNavSource`）**：标签栏沿转场进度叠加缓动向下滑出屏幕（展开至 `60%` 进度时完全移出视口），返回时沿原路径滑回，手势中途停顿或反向拖拽都保持连续。

## 液态玻璃标签栏

主题设置了标签栏玻璃时，`MochiTabBar` 会自动显示为玻璃，用法不变。

- 主题玻璃的 `adaptive` 为 `true` 时，标签栏会根据背后内容的明暗自动调整深浅，保证文字清晰。
