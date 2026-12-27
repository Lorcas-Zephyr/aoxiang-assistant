# 工具栏与长按确认

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/toolbar.md)

页面底部的一排操作。先用 `MochiToolbarScaffold` 包住页面，再选择合适的工具栏：

- `MochiBottomToolbar`：按钮分布在两端，适合编辑器。
- `MochiFloatingToolbar`：居中的胶囊，适合照片、地图。
- `MochiSelectionToolbar`：列表多选时使用，中间显示已选数量。
- `MochiSearchToolbar`：放在底部的搜索框。
- `MochiKeyboardToolbar`：键盘弹出时，用来切换输入框和收起键盘。

`MochiHoldButton` 需要按住一会儿才会执行，适合防止误触。

切换应用的主要页面用[底部标签栏](tabbar.md)。

## 引入

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiBottomToolbar
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiFloatingToolbar
import ui.feice.mochi.basic.MochiHoldButton
import ui.feice.mochi.basic.MochiHoldButtonDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiKeyboardToolbar
import ui.feice.mochi.basic.MochiSearchToolbar
import ui.feice.mochi.basic.MochiSelectionToolbar
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme
```

## 工具栏脚手架：MochiToolbarScaffold

标题脚手架（如 `MochiLargeTitleScaffold`、`MochiLazyLargeTitleScaffold`）已为自身顶栏连接背景采样；在页面底部放置工具栏时，用 `MochiToolbarScaffold` 包裹整页：

```kotlin
MochiToolbarScaffold(
    toolbar = {
        MochiFloatingToolbar(Modifier.align(Alignment.BottomCenter)) {
            MochiBarGroupItem(onClick = onFilter) { MochiLucideIcon("funnel") }
            MochiBarGroupItem(onClick = onShare) { MochiLucideIcon("share") }
        }
    },
) {
    MochiLazyLargeTitleScaffold(title = "相册") { /* 页面内容 */ }
}
```

- 将 `content` 录制为栏级玻璃背景来源（`rememberMochiBarBackdrop(background)`），并通过 `LocalMochiBackdrop` 提供给 `toolbar`（同时清空外层继承的栏级来源 `LocalGlassSources.current.bar`，使底部工具栏取样当前页内容）。
- `toolbar` 运行在 `BoxScope` 中，调用方通过 `Modifier.align(Alignment.BottomCenter)` 指定底部工具栏停靠位置（或放置右下角悬浮主操作圆钮 [`MochiFloatingActionButton`](button.md#mochifloatingactionbutton)）。
- 当主题关闭 `controlGlass` 时不创建背景录制层，`MochiFloatingActionButton`、`MochiBarGroup`、`MochiBarButton`、`MochiBarIconButton` 与 `MochiSearchBar` 自动回退为纯色。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `toolbar` | `@Composable BoxScope.() -> Unit` | 必填 | 悬浮在内容上方的工具栏插槽 |
| `modifier` | `Modifier` | `Modifier` | 外层全屏容器修饰符 |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | 页面底色，玻璃取样时垫在最底层 |
| `content` | `@Composable () -> Unit` | 必填 | 页面主体内容（录制为液态玻璃的背景来源） |

## 底部工具栏：MochiBottomToolbar

贴靠屏幕底部、系统导航栏上方的双侧操作栏，按钮复用 [顶栏按钮组件](button.md#顶栏按钮)（详见 [大标题页面与搜索栏](navbar.md)）：

```kotlin
MochiToolbarScaffold(
    toolbar = {
        MochiBottomToolbar(Modifier.align(Alignment.BottomCenter)) {
            MochiBarGroup {
                MochiBarGroupItem(onClick = onBack) { MochiLucideIcon("chevron-left") }
                MochiBarGroupItem(onClick = onForward) { MochiLucideIcon("chevron-right") }
            }
            Spacer(Modifier.weight(1f))
            MochiBarIconButton(onClick = onShare) {
                MochiLucideIcon("share", contentDescription = "分享")
            }
        }
    },
) {
    ReaderPage()
}
```

- 相关联的多个操作放入 `MochiBarGroup` 共用同一块 `44.dp` 高胶囊；组与组之间放置 `Spacer(Modifier.weight(1f))` 推向左右两侧（内边距左 `16.dp`、右 `16.dp`、上 `12.dp`、下 `8.dp`，项间距 `8.dp`）。
- 背后绘制滚动边缘渐隐底色：上半段 `60%` 高度为 S 曲线渐变（`MochiSmoothGradient.vertical`），下半段 `40%` 为实色 `edgeColor`，渐变起止处没有硬线。`edgeColor` 应与页面底色一致，传 `Color.Transparent` 可关闭渐隐层。
- 内置 `Modifier.mochiNavOccluder()`，在来源卡片转场（`mochiNavSource`）中先留在变形容器上方再随进度淡出；若所在页面会侧推子页，可额外附加 `Modifier.mochiHideWhenCovered()`。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 外层行容器修饰符（内部已附加 `fillMaxWidth()` 与 `mochiNavOccluder()`） |
| `edgeColor` | `Color` | `MochiDefaults.groupedBackground()` | 滚动边缘渐隐底色；传 `Color.Transparent` 关闭 |
| `windowInsets` | `WindowInsets` | `WindowInsets.navigationBars` | 底部系统栏安全区避让 |
| `content` | `@Composable RowScope.() -> Unit` | 必填 | 栏内按钮与弹性间距内容 |

## 浮动工具栏：MochiFloatingToolbar

居中的胶囊工具栏：

```kotlin
var menuExpanded by remember { mutableStateOf(false) }
val moreItems = remember {
    persistentListOf(
        MochiItem("幻灯片放映", icon = { tint -> MochiLucideIcon("play", tint = tint) }),
        MochiItem("隐藏已选照片", icon = { tint -> MochiLucideIcon("eye-off", tint = tint) }),
    )
}

MochiToolbarScaffold(
    toolbar = {
        MochiFloatingToolbar(Modifier.align(Alignment.BottomCenter)) {
            MochiBarGroupItem(onClick = onZoomOut) { MochiLucideIcon("minus") }
            MochiBarGroupItem(onClick = onZoomIn) { MochiLucideIcon("plus") }
            MochiBarGroupDropdownItem(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                items = moreItems,
                onItemClick = { index -> handleAction(index) },
            ) {
                MochiLucideIcon("ellipsis")
            }
        }
    },
) {
    GalleryGrid()
}
```

- 整条在底部水平居中包裹单个 `MochiBarGroup`（高 `44.dp`，外留水平 `16.dp`、垂直 `8.dp` 边距及系统导航栏安全区），不铺设整宽渐隐背景层。
- 普通图标项使用 `MochiBarGroupItem`（单格 `44.dp × 44.dp`），弹出菜单项使用 `MochiBarGroupDropdownItem`（展开时菜单面板从整个胶囊变形展开）。
- 内置 `Modifier.mochiNavOccluder()`。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 外层居中容器修饰符（内部已附加 `fillMaxWidth()` 与 `mochiNavOccluder()`） |
| `windowInsets` | `WindowInsets` | `WindowInsets.navigationBars` | 底部系统导航栏安全区避让 |
| `content` | `@Composable RowScope.() -> Unit` | 必填 | 居中 `MochiBarGroup` 胶囊内的按钮项 |

## 多选编辑工具栏：MochiSelectionToolbar

对应 iOS 列表进入多选编辑模式后的底部操作栏，左右两侧放置操作按钮，正中显示已选数量或状态说明：

```kotlin
MochiToolbarScaffold(
    toolbar = {
        MochiSelectionToolbar(
            title = "已选择 $selectedCount 项",
            modifier = Modifier.align(Alignment.BottomCenter),
            leading = {
                MochiBarButton(text = "移动", onClick = onMoveSelected)
            },
            trailing = {
                MochiBarIconButton(
                    onClick = onDeleteSelected,
                    colors = MochiButtonDefaults.barColors().copy(content = MochiTheme.colorScheme.error),
                ) {
                    MochiLucideIcon("trash", contentDescription = "删除所选")
                }
            },
        )
    },
) {
    EditableFileList()
}
```

- 底层基于 `MochiBottomToolbar` 构建，自带导航栏安全区与 `edgeColor` 滚动边缘渐隐。
- 标题始终在屏幕中间，两侧按钮数量不同也不受影响。选中数量变化时，文字会平滑更新。
- 文字操作用 `MochiBarButton`，图标操作用 `MochiBarIconButton`；删除等危险操作通过 `MochiButtonDefaults.barColors().copy(content = MochiTheme.colorScheme.error)` 将前景色设为错误色。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String?` | 必填 | 居中的状态说明文本；传 `null` 时不渲染中间文本 |
| `modifier` | `Modifier` | `Modifier` | 传给底层 `MochiBottomToolbar` 的修饰符 |
| `edgeColor` | `Color` | `MochiDefaults.groupedBackground()` | 滚动边缘渐隐底色；传 `Color.Transparent` 关闭 |
| `windowInsets` | `WindowInsets` | `WindowInsets.navigationBars` | 底部系统导航栏安全区避让 |
| `leading` | `(@Composable RowScope.() -> Unit)?` | `null` | 左侧按钮插槽（项间距 `8.dp`） |
| `trailing` | `(@Composable RowScope.() -> Unit)?` | `null` | 右侧按钮插槽（靠右对齐，项间距 `8.dp`） |

## 底部搜索工具栏：MochiSearchToolbar

放在底部的搜索框，两侧可以放按钮，会跟随键盘移动：

```kotlin
var query by rememberSaveable { mutableStateOf("") }

MochiToolbarScaffold(
    toolbar = {
        MochiSearchToolbar(
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.align(Alignment.BottomCenter),
            placeholder = "搜索备忘录",
            trailing = {
                MochiBarIconButton(onClick = onCompose) {
                    MochiLucideIcon("square-pen", contentDescription = "新建")
                }
            },
        )
    },
) {
    NotesList(query = query)
}
```

- **随键盘升降**：内部对 `WindowInsets.navigationBars.union(WindowInsets.ime)` 取并集，静止时停在系统导航栏上方，弹出键盘时贴着键盘上沿升起。
- 搜索框旁边有按钮时，高度会自动与按钮对齐。
- **独立玻璃与融合边界**：搜索胶囊与两侧按钮各自为独立的玻璃表面，靠近时不生成融球颈；若需要搜索框聚焦展开时将相邻按钮融球并入，可将它们放在同一个 `MochiGlassGroup` 中绘制。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `query` | `String` | 必填 | 当前搜索文本 |
| `onQueryChange` | `(String) -> Unit` | 必填 | 搜索文本变更回调 |
| `modifier` | `Modifier` | `Modifier` | 传给底层 `MochiBottomToolbar` 的修饰符 |
| `placeholder` | `String` | 本地化的「搜索」 | 搜索框占位提示文本 |
| `onSearch` | `(String) -> Unit` | `{}` | 软键盘触发 `ImeAction.Search` 时的回调 |
| `onCancel` | `() -> Unit` | `{}` | 点击聚焦后滑入的圆形取消钮（`✕`）时的回调（内部已清空输入并收起焦点） |
| `edgeColor` | `Color` | `MochiDefaults.groupedBackground()` | 滚动边缘渐隐底色；传 `Color.Transparent` 关闭 |
| `windowInsets` | `WindowInsets` | `WindowInsets.navigationBars.union(WindowInsets.ime)` | 底部系统导航栏与软键盘安全区避让 |
| `leading` | `(@Composable RowScope.() -> Unit)?` | `null` | 搜索框左侧栏按钮插槽 |
| `trailing` | `(@Composable RowScope.() -> Unit)?` | `null` | 搜索框右侧栏按钮插槽 |

## 键盘工具栏：MochiKeyboardToolbar

键盘弹出时，显示在键盘上方的工具栏：

```kotlin
Box(Modifier.fillMaxSize()) {
    FormPage()
    MochiKeyboardToolbar(
        onDone = { focusManager.clearFocus() },
        modifier = Modifier.align(Alignment.BottomCenter),
        onPrevious = { firstField.requestFocus() },
        onNext = { secondField.requestFocus() },
    )
}
```

- 只在键盘弹出时显示，并跟随键盘移动，不需要自己处理键盘留白。
- 传入 `onPrevious` 或 `onNext` 后，左侧显示切换输入框的箭头，没有传的方向不可用。右侧是「完成」按钮。用 `content` 在中间添加自己的按钮。
- **无底栏按钮与按钮组**：整条工具栏不绘制通栏底板，不添加固定外描边，直接由标准栏按钮组（`MochiBarGroup`）与栏按钮（`MochiBarButton`）悬浮在键盘上方（在 `MochiToolbarScaffold` 中且开启控件玻璃时渲染为液态玻璃，否则渲染为无描边胶囊按钮与按钮组）。不要在外部额外包裹背景容器。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onDone` | `() -> Unit` | 必填 | 右侧确认按钮点击回调（通常用于清除焦点收起键盘） |
| `modifier` | `Modifier` | `Modifier` | 外层行修饰符（在全屏容器底部传 `Modifier.align(Alignment.BottomCenter)`） |
| `onPrevious` | `(() -> Unit)?` | `null` | 聚焦上一输入项的回调；传 `null` 时禁用上箭头 |
| `onNext` | `(() -> Unit)?` | `null` | 聚焦下一输入项的回调；传 `null` 时禁用下箭头 |
| `doneLabel` | `String` | 本地化的「完成」 | 右侧确认按钮文案 |
| `content` | `(@Composable RowScope.() -> Unit)?` | `null` | 位于前后切换组与右侧弹簧间距之间的附加按钮或按钮组插槽 |

## 长按确认按钮：MochiHoldButton

用于清空数据、恢复出厂设置等不可逆危险操作，要求持续按满 `holdMillis` 时长才执行回调：

```kotlin
MochiHoldButton(
    onConfirm = { viewModel.deleteAllRecords() },
    modifier = Modifier.fillMaxWidth(),
) {
    MochiLucideIcon("trash", size = 20.dp)
    Text("按住删除全部记录")
}
```

- 每次都从头计时，需要连续按住 `holdMillis` 毫秒。关闭系统动画后也需要按满。
- 按钮获得焦点后，按住回车键、数字键盘回车键或空格键可以确认。提前松键、焦点移走、窗口失去焦点或按钮变为禁用时，取消本次键盘计时。
- 键盘、鼠标和触摸共用一次计时。多种输入重叠时只认最先按下的一项，系统自动连发不会重启计时或重复确认。全部松开后可以再次按住。
- 指针按住时按钮轻微形变，`colors.progress` 图层沿阅读方向匀速填充。
- 填满时按钮请求一次确认触感并调用 `onConfirm`。停顿 `250ms` 后，填充进度用弹簧退回起点（`stiffness = 300f`）。
- 提前松手或开始滚动时取消，不会调用 `onConfirm`。
- 按钮可用时，读屏服务可通过 `onLongClick` 直接确认。

### MochiHoldButton 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onConfirm` | `() -> Unit` | 必填 | 持续按满 `holdMillis` 后执行的确认回调 |
| `modifier` | `Modifier` | `Modifier` | 胶囊按钮修饰符（默认最小高度 `52.dp`，水平内边距 `24.dp`） |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时不响应手势且内容透明度降至 `40%` |
| `holdMillis` | `Int` | `MochiHoldButtonDefaults.HoldMillis` | 触发确认所需的持续按住毫秒数 |
| `colors` | `MochiHoldButtonColors` | `MochiHoldButtonDefaults.colors()` | 底色、内容色与进度填充层配色 |
| `content` | `@Composable RowScope.() -> Unit` | 必填 | 水平居中排列的按钮内容（项间距 `8.dp`） |

### 默认值与配色

`MochiHoldButtonDefaults` 常量与工厂方法：

| 名称 | 值 | 说明 |
|---|---|---|
| `HoldMillis` | `1200` | 默认长按确认时长（`1.2` 秒） |
| `Height` | `52.dp` | 按钮默认最小高度 |
| `colors(...)` | `MochiHoldButtonColors` | 创建长按确认按钮配色（默认使用危险色阶） |

`MochiHoldButtonDefaults.colors()` 参数（`MochiHoldButtonColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | 浅色 `error.copy(alpha = 0.12f)`，深色 `error.copy(alpha = 0.22f)` | 胶囊静止底色 |
| `content` | `Color` | `error` | 按钮内图标与文字颜色 |
| `progress` | `Color` | 浅色 `error.copy(alpha = 0.24f)`，深色 `error.copy(alpha = 0.40f)` | 按住期间沿阅读方向扫过的进度填充色 |
