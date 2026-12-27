# 侧边栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/sidebar.md)

用 `MochiSidebarLayout` 在内容左侧显示导航、会话列表或文件夹。手机可用推开式或浮动式抽屉，平板可让侧栏与正文并排显示。组件位于 `ui.feice.mochi.navigation`。

## 基本用法

```kotlin
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiSidebarHeader
import ui.feice.mochi.navigation.MochiSidebarHeaderButton
import ui.feice.mochi.navigation.MochiSidebarItem
import ui.feice.mochi.navigation.MochiSidebarLayout
import ui.feice.mochi.navigation.MochiSidebarProfileRow
import ui.feice.mochi.navigation.MochiSidebarSectionHeader
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiSidebarState

@Composable
fun ChatWorkspace(conversations: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val sidebar = rememberMochiSidebarState()
    val nav = rememberMochiNavigator("conversation")
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    MochiSidebarLayout(
        state = sidebar,
        sidebar = {
            MochiSidebarHeader(
                query = query,
                onQueryChange = { query = it },
                placeholder = "搜索对话",
                action = {
                    MochiSidebarHeaderButton(onClick = { sidebar.close() }) {
                        MochiLucideIcon("square-pen")
                    }
                },
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).mochiScrollFadeMask(listState),
            ) {
                item { MochiSidebarSectionHeader("今天") }
                items(conversations.size, key = { it }) { index ->
                    MochiSidebarItem(
                        title = conversations[index],
                        selected = index == selectedIndex,
                        onClick = {
                            onSelect(index)
                            sidebar.close()
                        },
                    )
                }
            }
            MochiSidebarProfileRow(
                name = "小果",
                subtitle = "偏好设置",
                onClick = {
                    sidebar.close()
                    nav.push("settings")
                },
            )
        },
    ) {
        MochiNavHost(nav) { route ->
            // 主页面路由内容
        }
    }
}
```

## 布局样式（MochiSidebarStyle）

`MochiSidebarStyle` 提供三种显示方式，使用同一个状态：

- **`Push`（默认）**：侧栏占屏幕宽度的 82%，最宽 `maxWidth`。打开时，页面跟着向右移动。
- **`Floating`**：侧栏浮在页面上面，页面不动，只会变暗：
  - 默认会在打开时隐藏系统导航栏，关闭后恢复，用 `hideNavigationBar` 控制。页面底部有输入栏时，用 `WindowInsets.navigationBarsIgnoringVisibility` 留白，避免位置跳动。

- **`MochiSidebarStyle.Docked`**：侧栏单独占一栏，正文用剩余宽度。正文不变暗，触摸和返回都留给正文，用 `open()`、`close()`、`toggle()` 控制开合。

`Push` 和 `Floating` 只修改 `graphicsLayer` 变换属性，主页面始终按完整容器尺寸排版，开合过程中不触发重新测量。用 `when` 列全 `MochiSidebarStyle` 的代码，升级后要补上 `Docked` 分支。

### 平板常驻并排

宽窗口让侧栏一直留在旁边，窄窗口换回抽屉。`Docked` 不会自己切换，按窗口宽度选样式即可：

```kotlin
val wide = MochiDefaults.widthClass() == MochiWidthClass.Expanded
val sidebar = rememberMochiSidebarState(initiallyOpen = wide)
// 窗口跨过分界时，变宽就展开，变窄就收起，不让抽屉挡住正文
LaunchedEffect(wide) { sidebar.animateTo(wide) }

MochiSidebarLayout(
    state = sidebar,
    style = if (wide) MochiSidebarStyle.Docked else MochiSidebarStyle.Push,
    sidebar = {
        MochiSidebarItem(title = "收件箱", selected = true, onClick = {})
    },
) {
    // 主页面内容
}
```

- 侧栏宽度取 `min(容器宽度 × 0.4, 320.dp)`，放在起始侧：从右往左的语言里会到右边。侧栏避开起始侧刘海，正文不再重复留白。
- 开合时正文宽度跟着变化，整页会重新排版。正文很重时先在真机上试一下。
- 它和[常驻导航侧栏](navigation-rail.md)用途不同：导航侧栏切换几个主页面，这里放会话、文件夹这类列表。正文里若再放 `MochiTabScaffold`，请传 `adaptiveNavigation = false`，否则开合侧栏时底栏和导航侧栏会来回切换，宽窗口还会并排两条侧栏。

## 参数与状态

### MochiSidebarLayout

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSidebarState` | 必填 | 由 `rememberMochiSidebarState()` 创建并跨配置重建保存的开合状态 |
| `sidebar` | `@Composable ColumnScope.() -> Unit` | 必填 | 侧边栏面板内容 |
| `modifier` | `Modifier` | `Modifier` | 外层根容器修饰符 |
| `style` | `MochiSidebarStyle` | `MochiSidebarStyle.Push` | 侧边栏展示样式（`Push`、`Floating` 或 `Docked`） |
| `swipeToOpen` | `Boolean` | `MochiSidebarDefaults.swipeToOpen()` | 是否允许在主页面任意位置右滑打开侧边栏；`Docked` 忽略 |
| `maxWidth` | `Dp` | `MochiSidebarDefaults.MaxWidth`（`360.dp`） | 面板最大宽度；抽屉实际宽度为 `min(容器宽度 × 0.82f, maxWidth)`。`Docked` 默认 `320.dp`，比例上限 `0.4f` |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | 背景、遮罩、选中/按下高亮与文字配色 |
| `hideNavigationBar` | `Boolean` | `true` | `Floating` 样式打开期间是否隐藏系统导航栏手势横条 |
| `content` | `@Composable () -> Unit` | 必填 | 主页面内容 |

### MochiSidebarState

用 `rememberMochiSidebarState(initiallyOpen = false)` 创建，屏幕旋转后仍会保留打开状态：

| 成员 | 类型 / 签名 | 说明 |
|---|---|---|
| `isOpen` | `Boolean` | 目标开合状态（正在打开或已打开时为 `true`） |
| `progress` | `Float` | 打开的程度，`0f` 关闭，`1f` 完全打开 |
| `open()` | `fun open()` | 启动弹簧动画展开至 `1f`（可在任意点击回调中调用） |
| `close()` | `fun close()` | 启动弹簧动画收起至 `0f` |
| `toggle()` | `fun toggle()` | 在展开与收起之间切换目标状态 |
| `animateTo(open)` | `suspend fun animateTo(open: Boolean)` | 挂起协程直至弹簧动画停稳在目标状态 |

## 手势与导航协同

这一节只适用于 `Push` 和 `Floating`。

- **全屏跟手右滑**：当 `swipeToOpen = true` 时，在主页面任意位置向右拖动 `1:1` 跟手展开；松手时打开进度超过 `0.5f` 或水平甩动速度超过 `500.dp/s` 即展开，否则继承末速度收回。
- **子组件手势优先**：收起状态下仅在 `Main` 事件阶段接管未被子组件消费的横向拖动（`dx > touchSlop && dx > abs(dy) * 1.2f`），横向滚动列表、滑块、开关与 `MochiSwipeRow` 照常响应自身手势；在侧边栏行上按下后再拖动不会误触发点击。
- **与页面返回配合**：在子页面里右滑是返回，回到第一页后再右滑才会打开侧栏。
- **关闭**：点击露出的页面、向左拖动或按返回键都能关闭。点击只会关闭侧栏，不会触发页面里的按钮。

## 平板浏览历史

侧栏、目录和详情可以共用一个 `rememberMochiNavigationHistory(initialRoute, capacity = 32)`。将 `MochiHistoryNavHost` 放在主内容区，切换时沿用标签页的缩放和淡入淡出，侧栏留在原位。路由和当前位置在重建后恢复。Android 与桌面端使用同一份实现。

```kotlin
val history = rememberMochiNavigationHistory("documents")
val sidebar = rememberMochiSidebarState(initiallyOpen = true)
MochiSidebarLayout(
    state = sidebar,
    style = MochiSidebarStyle.Docked,
    sidebar = {
        MochiSidebarItem(
            title = "Documents",
            selected = history.current == "documents",
            onClick = { history.navigate("documents") },
        )
        MochiSidebarItem(
            title = "Recent",
            selected = history.current == "recent",
            onClick = { history.navigate("recent") },
        )
    },
) {
    MochiHistoryNavHost(history, Modifier.fillMaxSize()) { route ->
        MochiLazyCompactTitleScaffold(
            title = if (route == "recent") "Recent" else "Documents",
            navigationIcon = {
                MochiBarGroup {
                    MochiBarGroupItem(enabled = history.canGoBack, onClick = { history.goBack() }) { Text("‹") }
                    MochiBarGroupItem(enabled = history.canGoForward, onClick = { history.goForward() }) { Text("›") }
                }
            },
        ) { item { Text(route) } }
    }
}
```

- `navigate(route)` 访问新页面并截断前进分支。重复访问当前路由返回 `false` 并保留前进记录。重选目录时可在协程中调用 `reselectCurrent()` 触发 `MochiTabReselectHandler`。
- `goBack()`、`goForward()` 在边界返回 `false`。`handleBack = true` 时，宿主在有上一页时处理系统返回。每个历史对象只交给一个宿主。
- `entries` 按访问顺序提供历史快照，`currentIndex` 为当前下标。`goTo(index)` 跳到对应访问并保留前进记录。`clear()` 仅保留当前页。平板示例中长按后退或前进可查看对应方向的记录，最近访问排在最前。菜单底部的“清除所有页面”清空两个方向的记录。
- 容量至少为 1，包含当前页。同一路由共用一份 `rememberSaveable` 状态。该路由的最后一条记录被移除且退场完成后，宿主释放这份状态。
- 示例中的搜索、关于、玻璃样式和触感反馈使用独立的 [居中面板](sheet.md)，关闭面板不新增历史。选择搜索结果后再访问对应路由。需要演示层级侧推时，可在详情中放独立的 `MochiNavHost`。

## 侧边栏行组件

### MochiSidebarHeader 与 MochiSidebarHeaderButton

顶部是搜索栏，右侧可以放按钮。按钮用 `MochiSidebarHeaderButton`，它的高度与搜索栏一致。

| 参数（`MochiSidebarHeader`） | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `query` | `String` | 必填 | 当前搜索文本 |
| `onQueryChange` | `(String) -> Unit` | 必填 | 搜索文本变化回调 |
| `modifier` | `Modifier` | `Modifier` | 外层行修饰符 |
| `placeholder` | `String` | 本地化的「搜索」 | 搜索框占位文本 |
| `action` | `(@Composable () -> Unit)?` | `null` | 行尾操作插槽，通常放置 `MochiSidebarHeaderButton` |

| 参数（`MochiSidebarHeaderButton`） | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 按钮修饰符 |
| `content` | `@Composable () -> Unit` | 必填 | 按钮图标内容 |

### MochiSidebarSectionHeader

用于「今天」「前 7 天」等分组小标题，采用 `footnote` SemiBold 字重与 `colors.secondaryContent` 配色，左右内边距 `24.dp`（`ItemInset + ItemPadding`）与列表项文字左边缘对齐（上边距 `18.dp`、下边距 `6.dp`）。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 分组标题文本（单行省略） |
| `modifier` | `Modifier` | `Modifier` | 标题修饰符 |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | 侧边栏配色 |

### MochiSidebarItem

一条对话或一个导航入口，选中时显示底色。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 行标题（`body` 字阶，单行省略） |
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 行修饰符 |
| `selected` | `Boolean` | `false` | 是否处于选中状态 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 行首图标插槽 |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 行尾徽标或附件插槽 |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | 侧边栏配色 |

### MochiSidebarProfileRow

侧边栏底部的账户或个人资料行，最小高度 `52.dp`（外层上下留白 `4.dp`）。未传 `avatar` 时默认绘制 `32.dp` 圆形 `primaryContainer` 徽章并取 `name` 首字符居中显示。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `name` | `String` | 必填 | 显示名称（单行省略） |
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 行修饰符 |
| `subtitle` | `String?` | `null` | 可选副标题（`footnote` 字阶，单行省略） |
| `avatar` | `(@Composable () -> Unit)?` | `null` | 自定义头像插槽；为 `null` 时使用首字符圆形头像 |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 行尾插槽 |
| `colors` | `MochiSidebarColors` | `MochiSidebarDefaults.colors()` | 侧边栏配色 |

## 颜色与默认值

### MochiSidebarColors（MochiSidebarDefaults.colors()）

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `background` | `Color` | `MochiDefaults.groupedContainer()` | `Push` 和 `Docked` 样式侧边栏底色 |
| `panel` | `Color` | `MochiDefaults.groupedContainer()` | `Floating` 样式浮动面板底色 |
| `scrim` | `Color` | 浅色 `Black 18%` / 深色 `Black 40%` | `Floating` 样式完全打开时主页面的压暗色 |
| `pushScrim` | `Color` | 浅色 `Black 5%` / 深色 `Black 24%` | `Push` 样式完全打开时主页面的轻量压暗色 |
| `selected` | `Color` | 浅色 `onSurface 8%` / 深色 `onSurface 14%` | 选中行胶囊底色 |
| `pressed` | `Color` | 浅色 `onSurface 6%` / 深色 `onSurface 10%` | 按下行叠加高亮色 |
| `content` | `Color` | `MochiTheme.colorScheme.onSurface` | 行主文字颜色 |
| `secondaryContent` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 分组小标题与副标题颜色 |

### MochiSidebarDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxWidth` | `360.dp` | 抽屉最大宽度 |
| `DockedMaxWidth` | `320.dp` | 常驻并排侧栏最大宽度 |
| `WidthFraction` | `0.82f` | 抽屉占容器宽度的比例上限 |
| `DockedWidthFraction` | `0.4f` | 常驻并排侧栏占容器宽度的比例上限 |
| `FloatingInset` | `8.dp` | `Floating` 面板距状态栏底边、屏幕左边与底边的内缩距离 |
| `ItemHeight` | `44.dp` | `MochiSidebarItem` 最小行高 |
| `ItemInset` | `10.dp` | 行高亮胶囊与头部距侧边栏左右边的距离 |
| `ItemPadding` | `14.dp` | 行内文字距高亮胶囊左右边的内边距 |
| `swipeToOpen()` | `Boolean` | `@Composable` 默认判断（`MochiNavigator.current?.canPop != true`），仅在当前导航栈无可弹出子页时开启右滑呼出 |
| `colors(background, panel, scrim, pushScrim, selected, pressed, content, secondaryContent)` | `MochiSidebarColors` | `@Composable` 配色工厂，从 `MochiTheme.colorScheme` 与 `MochiDefaults` 解析默认侧边栏令牌 |

完整示例见 [SidebarPage.kt](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/SidebarPage.kt)。
