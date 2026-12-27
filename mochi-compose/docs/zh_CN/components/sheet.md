# MochiSheet

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/sheet.md)

底部面板从屏幕底部升起，用来编辑、选择或完成一小段流程，不离开当前页面。

## 最小用法

<!-- snippet: sheet -->
```kotlin
val sheet = rememberMochiSheetState()

MochiButton(onClick = { sheet.show() }) {
    Text("打开面板")
}
MochiSheet(state = sheet) {
    MochiSheetHeader(title = "面板标题")
    MochiSheetContent {
        Text("面板内容")
    }
}
```

## 说明

`MochiSheet` 可以停在半屏或全屏。要让面板打开后显示哪几种高度，用 `detents` 设置。

面板先让出两侧的系统栏、挖孔和强制手势区。剩余宽度小于 `600.dp` 时使用全部可用宽度。达到 `600.dp` 后，面板居中，左右各留至少 `16.dp`，宽度上限为 `640.dp`。这两个档位共用同一宽度，遮罩和点击关闭的范围仍覆盖整个窗口。

- 半屏（`Medium`）：高度是窗口的一半，四周留出一点空隙。
- **调整高度**：可以拖动整个面板，松手后停在最近的高度，快速下滑关闭。
- **关闭**：点击外面或按返回键关闭，开始收起后就能操作下面的页面。面板里有子页面时，返回键先退回上一个子页面。

## 基本用法

### `MochiSheetHeader` 与 `MochiSheetContent`

常规面板将 `MochiSheetHeader` 与 `MochiSheetContent` 依次放入 `MochiSheet` 中：

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

val sheet = rememberMochiSheetState() // 默认支持 Medium + Large
var autoJoin by remember { mutableStateOf(true) }

Box(Modifier.mochiSheetBackdrop(sheet)) {
    MochiButton(onClick = { sheet.show() }) {
        Text("打开面板")
    }
}

MochiSheet(
    state = sheet,
    onDismiss = { /* 收起动画结束并卸载浮层后回调 */ },
) {
    MochiSheetHeader(
        title = "加入网络",
        navigationIcon = {
            MochiBarIconButton(onClick = { sheet.hide() }) {
                MochiLucideIcon("x", contentDescription = "关闭")
            }
        },
        actions = {
            MochiBarIconButton(
                onClick = {
                    save()
                    sheet.hide()
                },
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
            ) {
                MochiLucideIcon("check", contentDescription = "确认")
            }
        },
    )
    MochiSheetContent {
        MochiListSection {
            MochiListRow("自动加入", trailing = { MochiSwitch(autoJoin, { autoJoin = it }) })
        }
    }
}
```

- **嵌套滚动联动**：`MochiSheetContent` 内置竖向滚动，无需在外层或内层再套滚动容器。底部面板的内容超出一屏时，向上推会先把面板拉至最高档位再滚动正文；正文滚回顶部后继续向下拖则直接拖动面板，松手按速度投影吸附或关闭。
- **面板里的内容**：确认、授权这类简单内容，直接放图标、标题、说明和按钮，不需要卡片。有多项设置时再用 `MochiListSection`，颜色会自动适应面板。
- **仅全屏档位**：传入 `rememberMochiSheetState(detents = listOf(MochiSheetDetent.Large))`。

### 悬浮固定头部（`MochiSheetScaffold`）

当正文较长且需要从固定头部下方滚过时，使用 `MochiSheetScaffold`：

```kotlin
MochiSheet(sheet) {
    MochiSheetScaffold(
        header = {
            MochiSheetHeader(
                title = "颜色",
                navigationIcon = {
                    MochiBarIconButton(onClick = { sheet.hide() }) {
                        MochiLucideIcon("x", contentDescription = "关闭")
                    }
                },
            )
        },
    ) {
        MochiListSection { /* 选项分组 */ }
        MochiListSection { /* 更多分组 */ }
    }
}
```

- 停留在滚动顶部时，间距与同心对齐效果与「`MochiSheetHeader` + `MochiSheetContent`」一致。
- 内容滚到头部下面时，头部会显示和页面顶栏相同的模糊效果。
- 正文左、右、下边距默认采用与头部相同的动态同心内缩；传入 `contentPadding` 时采用其左、右、下边距。内置竖向滚动同样与面板手势嵌套联动，不要额外嵌套滚动容器。

### 长列表（`MochiLazySheetScaffold`）

直接在 `MochiSheet` 中放 `MochiLazySheetScaffold`。它和 `MochiSheetScaffold` 共用固定头部和滚动边缘效果。正文是 `LazyColumn`，只组合视口附近的项。不要在外面再套 `MochiSheetContent` 或 `verticalScroll`。

示例沿用上面的基础导入。`networks` 是名称不重复的 `List<String>`。用 `mochiListSection` 把各行连成一张卡片，每行有独立的键。将 `listState` 放在面板外，关闭后再打开仍停在上次的位置。

```kotlin
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import ui.feice.mochi.basic.MochiLazySheetScaffold
import ui.feice.mochi.basic.rememberSaveableMochiSheetState
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows

val sheet = rememberSaveableMochiSheetState()
val listState = rememberLazyListState()
var selected by rememberSaveable { mutableStateOf(networks.firstOrNull()) }

MochiButton(onClick = { sheet.show() }) { Text(selected ?: "选择网络") }
MochiSheet(sheet) {
    MochiLazySheetScaffold(
        header = { MochiSheetHeader("选择网络") },
        listState = listState,
    ) {
        mochiListSection(key = "networks") {
            rows(networks, key = { it }) { name ->
                MochiListRow(name, checked = name == selected, onClick = { selected = name })
            }
        }
    }
}
```

上滑先展开到最高档，再滚动列表。列表回到顶部后继续下拉，面板随手指移动。`rememberSaveableMochiSheetState` 恢复档位，`rememberLazyListState` 恢复首项位置。导航栏和键盘留白由面板处理。

## 参数

### `MochiSheet`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSheetState` | 必填 | 面板状态控制器，由 `rememberMochiSheetState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层内面板容器本身的修饰符。 |
| `onDismiss` | `() -> Unit` | `{}` | 收起动画完成并卸载面板浮层后调用。 |
| `color` | `Color` | `MochiDefaults.sheetBackground()` | 面板底色（浮起层级的分组底色，对应 iOS elevated `systemGroupedBackground`）。 |
| `grabber` | `Boolean` | `true` | 是否在面板顶边下方 `6.dp` 居中绘制 `36.dp × 5.dp` 的拖动指示条（不占布局高度）。 |
| `hideNavigationBar` | `Boolean` | `true` | 支持 `Medium` 档位时，在非全屏状态下是否自动隐藏系统导航栏图标与手势条；不影响窗口导航栏透明背景策略。 |
| `navigator` | `MochiNavigator?` | `null` | 与面板内部 `MochiNavHost` 共享的导航器实例；有子页或子页退出转场未结束时优先处理内部返回。 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 面板内容（通常为 `MochiSheetHeader` + `MochiSheetContent`、`MochiSheetScaffold`、`MochiLazySheetScaffold` 或 `MochiNavHost`）。 |

### `rememberMochiSheetState`、`MochiSheetState` 与背景修饰符

需要旋转后恢复面板时，使用 `rememberSaveableMochiSheetState(detents, initial)`，参数与 `rememberMochiSheetState` 相同。它在重建时按目标档位重新打开可见面板，丢弃拖动坐标。选择和表单内容由调用方另行保存。

`rememberMochiSheetState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `detents` | `List<MochiSheetDetent>` | `listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large)` | 首次组合时复制可停靠的档位列表。传入空列表时仅允许全屏档 `Large`。 |
| `initial` | `MochiSheetDetent` | `detents.firstOrNull() ?: MochiSheetDetent.Large` | 面板打开时的目标档位。指定的档位不可用时采用列表中的首档。 |

`MochiSheetState` 成员与配套修饰符：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `isVisible` | `Boolean` | 当前是否处于请求显示状态（调用 `hide()` 开始收起时即变为 `false`）。 |
| `show()` | `fun show()` | 请求展开面板；若正处于收起或返回动画途中则原地反向展开。 |
| `hide()` | `fun hide()` | 请求收起面板。 |
| `Modifier.mochiSheetBackdrop(state, shrink = MochiSheetDefaults.ShrinkBackdrop)` | `(MochiSheetState, Boolean) -> Modifier` | 加在面板下面的页面上，面板全屏时页面缩小退到后面。Android 默认开启，桌面端默认关闭 |

### `MochiSheetHeader`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 相对整个面板居中的单行标题（`MochiTheme.textStyles.navTitle`，超长省略）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于头部布局容器的修饰符。 |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | 左侧 `44.dp` 顶栏控件插槽（内部自动关闭按钮玻璃外阴影）。 |
| `actions` | `(@Composable () -> Unit)?` | `null` | 右侧 `44.dp` 顶栏操作插槽（内部自动关闭按钮玻璃外阴影）。 |

### `MochiSheetContent`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 作用于可滚动内容列的修饰符。 |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | 子项垂直排列方式与间距。 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 面板正文内容，自动应用与头部按钮对齐的四边恒定安全同心内缩。 |

### `MochiSheetScaffold`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | 必填 | 固定悬浮在顶部的头部内容（通常为 `MochiSheetHeader`）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于脚手架外层容器的修饰符。 |
| `scrollState` | `ScrollState` | `rememberScrollState()` | 正文竖向滚动状态。 |
| `contentPadding` | `PaddingValues?` | `null` | 默认与头部按钮同心对齐；可覆盖左、右、下边距（顶部由头部高度决定，含 `Medium` 档位时自定义左右边距各加 `8.dp`）。 |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | 子项垂直排列方式与间距。 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 从头部下方滚过的正文内容。 |

### `MochiLazySheetScaffold`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | 必填 | 固定头部，通常使用 `MochiSheetHeader`。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整个脚手架。 |
| `listState` | `LazyListState` | `rememberLazyListState()` | 列表位置与滚动控制。 |
| `contentPadding` | `PaddingValues?` | `null` | 默认与头部按钮同心对齐。可覆盖左右与底部间距。顶部由头部高度决定。支持半屏时，自定义左右间距各加 `8.dp`。 |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | 列表项间距。`mochiListSection` 同组内的行保持相连。 |
| `content` | `LazyListScope.() -> Unit` | 必填 | 使用 `item`、`items` 或 `mochiListSection` 声明列表项。 |

## 面板内多页导航

为面板创建独立的 `MochiNavigator`，同时传给 `MochiSheet` 与内部 `MochiNavHost`：

```kotlin
val nav = rememberMochiNavigator("network")

MochiSheet(sheet, navigator = nav) {
    MochiNavHost(
        navigator = nav,
        // corners 保持默认 null，自动继承面板当前转场圆角
        spec = MochiNavDefaults.spec(pushBackdrop = MochiDefaults.sheetBackground()),
    ) { route ->
        Column(Modifier.fillMaxSize()) {
            when (route) {
                "network" -> {
                    MochiSheetHeader(
                        title = "加入网络",
                        navigationIcon = {
                            MochiBarIconButton(
                                onClick = { sheet.hide() },
                                navId = "sheet.leading",
                                contentKey = "close",
                            ) { MochiLucideIcon("x", contentDescription = "关闭") }
                        },
                        actions = {
                            MochiBarButton(
                                text = "下一步",
                                onClick = { nav.push("advanced") },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* 根页内容 */ }
                }
                "advanced" -> {
                    MochiSheetHeader(
                        title = "高级设置",
                        navigationIcon = {
                            MochiBackButton(onClick = { nav.pop() })
                        },
                        actions = {
                            MochiBarButton(
                                text = "完成",
                                onClick = { nav.pop() },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* 子页内容 */ }
                }
            }
        }
    }
}
```

- **返回**：把同一个导航器传给 `MochiSheet` 和 `MochiNavHost`，返回键会先退回上一个子页面，在第一页时才关闭面板。
- **圆角**：不要给里面的 `MochiNavHost` 设置 `corners`，它会自动使用面板的圆角：
  - 半屏悬浮及竖向拖动途中，侧推页面裁切全部四角，底部两角落在面板当前可见底边上。
  - 全屏停稳开启补底后（包括向上橡皮筋过拉及弹簧回程），侧推仅保留顶部两角圆角，底部两角保持直角（`0px`），避免在底部导航区切出缺口。
  - 无转场静止时，圆角裁切完全由面板外层表面承担，不叠加静态裁切层。
- **底部留白**：`MochiSheetContent`、`MochiSheetScaffold` 和 `MochiLazySheetScaffold` 已经留出导航栏的空间，不要在 `MochiNavHost` 外面再加。

## 同心几何、系统栏与键盘

### 圆角公式与底部补齐

- 面板的圆角与手机屏幕的圆角同心，全屏时底部变为直角。
- Android 上，加了 `mochiSheetBackdrop` 的页面会随面板展开缩小；桌面端默认只变暗，不缩小。
- 内容按面板最高时的高度排列，拖动面板时文字不会重新换行。

### 头部与正文同心内缩

- 居中面板已经避开系统栏，里面的页面不需要再加状态栏留白。
- `MochiSheetHeader` 会根据面板圆角自动调整按钮的位置，不需要自己加边距。
- `MochiSheetContent` 的正文内缩按稳定圆角计算。居中面板最少留 `10.dp`，底部面板最少留 `12.dp`。有 `Medium` 档位时，正文水平内缩至少为 `20.dp`，拖动过程中保持正文宽度不变。

### 系统导航栏与预测性返回

- 面板显示时，系统导航栏会变成透明，所有面板关闭后恢复原来的设置。
- `hideNavigationBar = true` 时，面板停在半屏期间会隐藏系统导航栏，从屏幕底部上滑仍能呼出。全屏时会重新显示。
- **预测性返回**：在根页执行系统返回手势时，面板以可见底边中心为原点跟手缩小（最大缩至 `90%`），松手提交关闭，滑回则按弹簧恢复原尺寸。

### 平板居中面板

在平板和桌面端，可以传 `presentation = MochiSheetPresentation.Centered` 让面板显示在屏幕中间，适合搜索或关于页。`Adaptive` 会自动选择：宽度达到 600 dp 时居中，否则从底部打开。用 `centeredMaxWidth` 和 `centeredMaxHeight` 限制大小，默认是 624 × 680 dp。

要让整个平板界面的所有面板居中，在宿主提供 `LocalMochiSheetPresentation`。这个值优先于单个面板的设置，也会作用于分享、选色和内置浏览器。默认值为 `null`，各组件沿用自己的设置。

```kotlin
CompositionLocalProvider(LocalMochiSheetPresentation provides MochiSheetPresentation.Centered) {
    TabletContent()
}
```

居中面板默认随键盘上移。搜索框位于顶部时，可传入 `liftCenteredOnIme = false` 固定面板位置。只有键盘实际遮挡的部分会缩短正文滚动区域。使用自定义视口时，视口下方的留白不计入遮挡高度。

### 键盘联动

底部抽屉会逐帧读取 `WindowInsets.ime`，依次调整面板位置和正文高度。

1. **整体抬升**：面板尚未到达 `Large` 顶边时，整块面板随键盘逐帧向上平移（最高抬至 `largeTop`），仅改变摆放偏移而不修改 `state.top`、停靠档位换算或背景页缩放。
2. **缩小内容区域**：仍然被键盘挡住时，内容区域会变小，正在输入的位置自动滚到键盘上方。

键盘开启状态下关闭面板时，面板先主动清除焦点（`clearFocus(force = true)`），让软键盘与面板同步向下收起。

## 液态玻璃

主题设置了 `MochiTheme.materials.sheetGlass` 时，面板显示为玻璃：

- **半屏是玻璃，全屏不透明**：向上拉时，玻璃逐渐变成不透明的底色。
- **使用主题颜色**：在面板里面读取 `MochiDefaults.sheetBackground()`、`groupedBackground()` 和 `groupedContainer()`，它们会自动适应玻璃。在面板外面读取，得到的是普通的不透明颜色。
- **玻璃面板内的侧推过渡**：半屏玻璃状态下面板内页面背景透明，侧推新页时下层页面随遮盖进度按 `1 - cover * (1 - opaque)` 淡出，避免上下两页半透明内容叠印；拉至全屏不透明状态时与常规面板一致。
