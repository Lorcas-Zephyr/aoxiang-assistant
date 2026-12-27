# 弹出层、确认与轮盘菜单

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/popover.md)

从按钮或其他内容旁边弹出一小块界面，不离开当前页面。按用途选择：

- 放自定义内容，例如简单的调节：`MochiPopoverButton`。旁边不是按钮时用 `MochiPopoverBox`。
- 请用户确认操作：`MochiConfirmationDialogBox` 从按钮旁边弹出，`MochiConfirmationDialog` 从屏幕底部弹出。
- 介绍新功能：`MochiTipCard` 放在页面里，`MochiTipPopover` 指向某个按钮。
- 单手快速选择：`MochiRadialMenu` 环形菜单。

只有一列选项时用[下拉菜单](dropdown.md)，内容较多时用[底部面板](sheet.md)。

## 弹出层

`MochiPopoverButton` 和 `MochiPopoverBox` 在两侧安全区内定位，底边避让软键盘。锚点滚出可见区域时，弹出层仍停在安全区内。若锚点上下都放不下一行，面板可以覆盖锚点。带按钮的操作确认框会单独滚动过长的标题和说明，给选项留出空间。

```kotlin
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiPopoverButton
import ui.feice.mochi.basic.Text

var open by remember { mutableStateOf(false) }

MochiPopoverButton(
    expanded = open,
    onExpandedChange = { open = it },
    popover = {
        Text("存储空间")
        Spacer(Modifier.height(12.dp))
        MochiButton(onClick = { open = false }, modifier = Modifier.fillMaxWidth()) {
            Text("知道了")
        }
    },
) {
    Text("显示详情")
}
```

### 组件选型与渲染行为

- **旁边是按钮时用 `MochiPopoverButton`**：它把按钮和面板做成一个组件，可以放任意内容，大小跟随内容。面板里的滑块和滚轮可以正常拖动。
- **按钮使用不透明的颜色**：半透明的按钮打开时会透出面板的阴影。卡片里的浅灰按钮可以用 `MochiDefaults.fill().compositeOver(MochiDefaults.groupedContainer())`。
- **阴影时机**：面板投影仅随展开进度渐显，按住未展开的按钮与静态按钮本身都不带阴影。
- **非按钮锚点使用 `MochiPopoverBox`**：仅用于锚点并非按钮的场景（如程序主动弹出的引导气泡或自定义状态组件）。由于锚点由外部自行绘制，`MochiPopoverBox` 不接管锚点按压形变：
  - 默认在锚点下方展开，下方空间不足且上方更宽裕时自动翻至上方；水平方向按 `align` 对齐锚点并夹入屏幕边距；内容高度超出安全区时自动支持垂直滚动，点击面板外侧或按返回键收起。
  - `cover = true` 时面板直接从锚点位置铺开并覆盖锚点。
  - 锚点本身带有实心底色时，将其传入 `colors.anchor` 可在锚点与面板间生成融球颈；纯文字或列表行尾等无底色锚点保持 `Color.Unspecified`，面板作为单团直接从锚点处生长并淡入。
  - `arrow = true`（且 `cover = false`、非液态玻璃模式）时，在面板朝向锚点的一侧绘制圆润小尖角，尖角自动避开面板圆角区域。
- **选项列表请直接用下拉菜单**：面板内是一组可点击选项时，改用 [`MochiDropdown` / `MochiIconDropdown`](dropdown.md)。在弹出层内手拼 `MochiListRow` 会缺少滑动高亮块、按住滑选与逐项轻震。

### MochiPopoverButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `expanded` | `Boolean` | 必填 | 弹出层是否展开 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 展开或收起请求回调 |
| `popover` | `@Composable ColumnScope.() -> Unit` | 必填 | 面板内容插槽（已应用 `contentPadding`，超高时可垂直滚动） |
| `modifier` | `Modifier` | `Modifier` | 作用于触发按钮的修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用触发按钮 |
| `width` | `Dp` | `MochiPopoverDefaults.Width` | 面板目标宽度（`300.dp`，不小于按钮宽度，屏幕较窄时自动收窄） |
| `contentPadding` | `PaddingValues` | `PaddingValues(MochiPopoverDefaults.ContentPadding)` | 面板内容内边距（默认四边 `16.dp`） |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | 按钮与面板配色（`buttonColor` / `buttonContentColor` 作用于按钮，`panelColor` / `panelContentColor` 作用于面板） |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior()` | 展开模式（`Detach` / `Cover`）、触发方式、按压样式与对齐方式 |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | 圆角平滑程度、按钮与面板相连的范围和拖动时的拉伸幅度 |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | 开合与内容显影动画配置 |
| `buttonPadding` | `PaddingValues` | `MochiDropdownDefaults.ButtonPadding` | 触发按钮内容内边距 |
| `buttonMinHeight` | `Dp` | `MochiDropdownDefaults.ButtonMinHeight` | 触发按钮最小高度（`48.dp`） |
| `buttonContent` | `@Composable RowScope.() -> Unit` | 必填 | 触发按钮内容插槽 |

### MochiPopoverBox

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `expanded` | `Boolean` | 必填 | 弹出层是否展开 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 展开或收起请求回调 |
| `popover` | `@Composable ColumnScope.() -> Unit` | 必填 | 面板内容插槽（已应用 `contentPadding`） |
| `modifier` | `Modifier` | `Modifier` | 作用于锚点外层容器的修饰符 |
| `width` | `Dp` | `MochiPopoverDefaults.Width` | 面板目标宽度（`300.dp`，超出屏幕边距时自动收窄） |
| `align` | `MochiAlign` | `MochiAlign.Center` | 面板相对锚点的水平对齐方式：`Start`、`Center` 或 `End` |
| `cover` | `Boolean` | `false` | 为 `true` 时面板自锚点位置铺开并覆盖锚点 |
| `arrow` | `Boolean` | `false` | 为 `true` 时在非包裹纯色面板边缘绘制指向锚点中心的小尖角 |
| `anchorCornerRadius` | `Dp` | `MochiDropdownDefaults.ButtonCornerRadius` | 锚点起始圆角半径，面板形变由此圆角插值至 `26.dp` |
| `contentPadding` | `PaddingValues` | `PaddingValues(MochiPopoverDefaults.ContentPadding)` | 面板内容内边距（默认四边 `16.dp`） |
| `colors` | `MochiPopoverColors` | `MochiPopoverDefaults.colors()` | 面板、内容、锚点融球颈与投影配色 |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | 开合与内容显影动画配置 |
| `anchor` | `@Composable () -> Unit` | 必填 | 锚点内容插槽 |

### MochiPopoverDefaults 与 MochiPopoverColors

| 名称 | 值 | 说明 |
|---|---|---|
| `Width` | `300.dp` | 弹出层默认宽度 |
| `CornerRadius` | `26.dp` | 弹出层面板圆角半径 |
| `ContentPadding` | `16.dp` | 面板默认内容内边距（内部圆角元素按 `26.dp - 16.dp` 保持同心） |
| `ArrowHeight` | `8.dp` | 指向锚点的小尖角高度 |
| `ArrowHalfWidth` | `10.dp` | 小尖角底边半宽 |
| `colors(...)` | `MochiPopoverColors` | 构造配色：`panel = surfaceContainerHigh`、`content = onSurface`、`anchor = Color.Unspecified`、`shadow = shadow` |

## 操作确认

操作确认按是否存在触发按钮分为两种形态，动作项统一使用 [`MochiDialogAction`](dialog.md)：

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiConfirmationDialog
import ui.feice.mochi.basic.MochiConfirmationDialogBox
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text

val actions = persistentListOf(
    MochiDialogAction("删除照片", role = MochiDialogActionRole.Destructive, onClick = ::deletePhoto),
    MochiDialogAction("取消", role = MochiDialogActionRole.Cancel),
)

// 有来源按钮：自按钮弹出，点击外部即取消
MochiConfirmationDialogBox(
    expanded = confirmOpen,
    onExpandedChange = { confirmOpen = it },
    actions = actions,
    title = "这张照片会从所有设备上删除。",
) {
    Text("删除")
}

// 无来源按钮：居中确认对话框，点击外部等同于取消
MochiConfirmationDialog(
    visible = dialogVisible,
    onDismissRequest = { dialogVisible = false },
    actions = actions,
    title = "要如何处理当前文稿？",
)
```

- **从按钮弹出（`MochiConfirmationDialogBox`）**：可以按住按钮直接滑到某个操作再松手。点击外面就是取消，所以取消操作不会显示。
- **没有来源按钮（`MochiConfirmationDialog`）**：显示在屏幕中间，点击外面取消。只传 `message` 时，它会显示为标题。两个按钮并排，三个以上竖排，取消按钮放在最后。

### MochiConfirmationDialogBox

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `expanded` | `Boolean` | 必填 | 确认面板是否展开 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 展开或收起请求回调 |
| `actions` | `ImmutableList<MochiDialogAction>` | 必填 | 操作项列表（自动忽略 `MochiDialogActionRole.Cancel`；仅 `enabled == true` 的项触发回调） |
| `modifier` | `Modifier` | `Modifier` | 作用于触发按钮的修饰符 |
| `title` | `String?` | `null` | 面板顶部说明标题 |
| `message` | `String?` | `null` | 面板顶部补充说明文本（与 `title` 换行拼接） |
| `enabled` | `Boolean` | `true` | 是否启用触发按钮 |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | 按钮与面板配色 |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior(align = MochiAlign.Center)` | 菜单交互配置（默认相对按钮水平居中对齐） |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | 融球、果冻与橡皮筋参数 |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | 开合动画配置 |
| `buttonPadding` | `PaddingValues` | `MochiDropdownDefaults.ButtonPadding` | 触发按钮内容内边距 |
| `buttonMinHeight` | `Dp` | `MochiDropdownDefaults.ButtonMinHeight` | 触发按钮最小高度（`48.dp`） |
| `buttonContent` | `@Composable RowScope.() -> Unit` | 必填 | 触发按钮内容插槽 |

### MochiConfirmationDialog

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `visible` | `Boolean` | 必填 | 对话框是否可见 |
| `onDismissRequest` | `() -> Unit` | 必填 | 关闭请求回调（点击按钮后、点击外部遮罩或系统返回时调用） |
| `actions` | `ImmutableList<MochiDialogAction>` | 必填 | 操作按钮列表（参见 [`MochiDialogAction`](dialog.md)） |
| `modifier` | `Modifier` | `Modifier` | 作用于对话框卡片的修饰符 |
| `title` | `String?` | `null` | 标题文本；为 `null` 时将 `message` 作为主标题展示 |
| `message` | `String?` | `null` | 辅助说明文本（`title` 非空时显示在标题下方） |
| `colors` | `MochiDialogColors` | `MochiDialogDefaults.colors()` | 对话框容器、文字、按钮与遮罩配色 |

### MochiConfirmationDialogDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `PopoverWidth` | `270.dp` | `MochiConfirmationDialogBox` 弹出确认面板宽度 |

## 提示

提供对应 Apple TipKit 的页面内嵌提示卡（`MochiTipCard`）与按钮锚定提示气泡（`MochiTipPopover`）。两个组件都是无状态受控展示组件，`visible` 状态与已关闭状态的持久化逻辑由调用方管理。

```kotlin
import ui.feice.mochi.basic.MochiTipCard
import ui.feice.mochi.basic.MochiTipPopover
import ui.feice.mochi.icons.MochiLucideIcon

MochiTipCard(
    title = "试试长按预览",
    visible = showInlineTip,
    onDismiss = { showInlineTip = false },
    message = "长按照片可打开预览并直接滑动选择操作。",
    icon = { MochiLucideIcon("sparkles") },
)

MochiTipPopover(
    title = "加入收藏",
    visible = showPopoverTip,
    onVisibleChange = { showPopoverTip = it },
    message = "点按星标收藏当前项目，长按可随时查看此说明。",
    icon = { MochiLucideIcon("heart") },
    onClick = { starred = !starred },
) {
    MochiLucideIcon("star", contentDescription = "收藏")
}
```

- **`MochiTipCard`**：放在页面里的提示卡片，关闭后下方内容会移上来。
- **`MochiTipPopover`**：带提示的图标按钮。传入 `onClick` 时，点击执行操作，长按或用鼠标右键点击显示提示；没有传时，点击显示提示。也可以把 `visible` 设为 `true` 主动显示。关闭时调用 `onVisibleChange(false)`。

### MochiTipCard

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 提示主标题 |
| `visible` | `Boolean` | 必填 | 是否显示提示卡；变为 `false` 时模糊淡出并折叠高度 |
| `onDismiss` | `() -> Unit` | 必填 | 右上角关闭按钮点击回调 |
| `modifier` | `Modifier` | `Modifier` | 作用于外层可见性容器的修饰符 |
| `message` | `String?` | `null` | 标题下方的补充说明文本 |
| `icon` | `(@Composable () -> Unit)?` | `null` | 左侧图标插槽（`LocalContentColor` 已设为 `MochiTheme.colorScheme.primary`） |

### MochiTipPopover

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 气泡提示主标题 |
| `visible` | `Boolean` | 必填 | 提示气泡是否展开 |
| `onVisibleChange` | `(Boolean) -> Unit` | 必填 | 气泡展开或关闭请求回调 |
| `modifier` | `Modifier` | `Modifier` | 作用于触发按钮的修饰符 |
| `message` | `String?` | `null` | 标题下方的补充说明文本 |
| `icon` | `(@Composable () -> Unit)?` | `null` | 气泡内容左侧图标插槽（`LocalContentColor` 为 `primary`） |
| `onClick` | `(() -> Unit)?` | `null` | 按钮轻点回调；非空时轻点执行该回调、长按或鼠标右键点击展开气泡，为 `null` 时轻点直接展开气泡 |
| `enabled` | `Boolean` | `true` | 是否启用触发按钮 |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.iconDropdownColors()` | 圆形按钮与气泡面板配色 |
| `align` | `MochiAlign` | `MochiAlign.Start` | 气泡相对按钮的水平对齐方式 |
| `size` | `Dp` | `MochiDropdownDefaults.IconButtonSize` | 圆形触发按钮直径（`48.dp`） |
| `buttonContent` | `@Composable () -> Unit` | 必填 | 触发按钮中心内容插槽（通常放置图标） |

## 轮盘菜单（MochiRadialMenu）

`MochiRadialMenu`（`ui.feice.mochi.basic` 包）用于围绕悬浮球或可拖动工具把手展开环形扇区快捷菜单：按下入口即在窗口浮层展开圆盘，支持一笔按住滑选、二级子轮盘原地切换、轻点驻留点选，以及长按静止自动切换为把手拖动。

```kotlin
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiRadialItem
import ui.feice.mochi.basic.MochiRadialMenu
import ui.feice.mochi.basic.mochiRadialMenuAnchor
import ui.feice.mochi.basic.rememberMochiRadialMenuState
import ui.feice.mochi.icons.MochiLucideIcon

val radialState = rememberMochiRadialMenuState()
var handleOffset by remember { mutableStateOf(Offset.Zero) }
var fps by remember { mutableIntStateOf(60) }

MochiIconButton(
    onClick = {},
    modifier = Modifier
        .offset { IntOffset(handleOffset.x.roundToInt(), handleOffset.y.roundToInt()) }
        .mochiRadialMenuAnchor(
            state = radialState,
            onHoldDrag = { delta -> handleOffset += delta },
        ),
) {
    MochiLucideIcon("layout-grid", contentDescription = "快捷轮盘")
}

MochiRadialMenu(
    state = radialState,
    items = persistentListOf(
        MochiRadialItem(
            id = "screenshot",
            label = "截屏",
            icon = { MochiLucideIcon("camera") },
        ),
        MochiRadialItem(
            id = "fps",
            label = "帧率",
            icon = { MochiLucideIcon("gauge") },
            children = persistentListOf(
                MochiRadialItem("fps_60", "60 Hz", checked = fps == 60),
                MochiRadialItem("fps_90", "90 Hz", checked = fps == 90),
                MochiRadialItem("fps_120", "120 Hz", checked = fps == 120),
            ),
        ),
        MochiRadialItem(
            id = "mute",
            label = "静音",
            icon = { MochiLucideIcon("volume-x") },
        ),
    ),
    onSelect = { item ->
        when (item.id) {
            "fps_60" -> fps = 60
            "fps_90" -> fps = 90
            "fps_120" -> fps = 120
            "screenshot" -> captureScreen()
            "mute" -> toggleMute()
        }
    },
)
```

### 交互模式与视觉机制

- **使用方法**：按住带有 `Modifier.mochiRadialMenuAnchor` 的内容，滑向某一项后松手选中，回到中间松手取消。每一级建议不超过 8 项。
- **二级菜单**：设置了 `children` 的项可以继续展开。停留片刻或继续向外滑就会进入下一级，回到中间停留片刻返回上一级。
- **轻点驻留模式（Sticky Mode）**：按下入口后未滑出 `DeadZone` 即松手（轻点），或在驻留态下点击分组项，轮盘保持展开等待点选。驻留态下支持点按或按住滑选扇区、点击中心圆返回上一级（一级时关闭）、再次点击底下的入口把手或点击盘外（`> Radius + 16.dp`）收起，系统返回键同样先退回上一级再关闭轮盘。
- **按住后拖动**：传入 `onHoldDrag` 时，按住不动片刻会收起菜单，改为拖动。悬浮球可以用它同时支持打开菜单和移动位置。
- **外观**：跟随主题显示玻璃或纯色。页面可以读取 `state.fraction`（`0f..1f`）配合打开进度做模糊或变暗。

### MochiRadialMenu

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiRadialMenuState` | 必填 | 轮盘菜单状态对象（由 `rememberMochiRadialMenuState()` 创建并传给锚点修饰符） |
| `items` | `ImmutableList<MochiRadialItem>` | 必填 | 第一级的选项，用 `persistentListOf(...)` 创建 |
| `onSelect` | `(MochiRadialItem) -> Unit` | 必填 | 选中叶子扇区时的回调（分组项展开二级轮盘，不触发此回调） |

### Modifier.mochiRadialMenuAnchor

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiRadialMenuState` | 必填 | 与 `MochiRadialMenu` 绑定的状态实例 |
| `onHoldDragStart` | `(() -> Unit)?` | `null` | 按住静止满 `HoldMillis` 进入把手拖动模式时的起始回调 |
| `onHoldDrag` | `((Offset) -> Unit)?` | `null` | 把手拖动增量回调（单位 px）；非 `null` 时启用长按静止转拖动 |
| `onHoldDragEnd` | `(() -> Unit)?` | `null` | 把手拖动结束松手时的回调 |

### MochiRadialMenuState 与 rememberMochiRadialMenuState

通过 `@Composable fun rememberMochiRadialMenuState(): MochiRadialMenuState` 创建并记住状态对象，公开成员如下：

| 名称 | 值 | 说明 |
|---|---|---|
| `isOpen` | `Boolean` | 轮盘当前是否处于打开状态（含按住滑动中与轻点驻留态） |
| `fraction` | `Float` | 展开动画归一化进度（夹在 `0f..1f` 之间），可用于驱动宿主页面背景效果 |
| `close()` | `Unit` | 主动收起轮盘，不触发任何选项回调 |

### MochiRadialItem

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | `String` | 必填 | 选项业务标识，供 `onSelect` 分发使用，并作为内部渲染键值 |
| `label` | `String` | 必填 | 图标下方的单行短标签（`11.sp`，超长省略，建议 4–5 字以内） |
| `enabled` | `Boolean` | `true` | 是否可用；为 `false` 时不透明度降至 `0.35f` 且不可高亮或触发 |
| `checked` | `Boolean` | `false` | 是否为当前生效项（未高亮时图标与标签显示主题强调色） |
| `children` | `ImmutableList<MochiRadialItem>` | `persistentListOf()` | 二级子项列表；非空时只读属性 `isGroup` 为 `true`，选中后原地切换为二级轮盘 |
| `icon` | `(@Composable () -> Unit)?` | `null` | 图标插槽（高 `28.dp`、最小宽 `28.dp`，前景色由 `LocalContentColor` 提供，支持 `24.dp` 图标或短数字文本） |

### MochiRadialMenuDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Radius` | `132.dp` | 轮盘外圆半径（整盘直径 `264.dp`） |
| `HubRadius` | `40.dp` | 中心返回 / 关闭圆半径（直径 `80.dp`） |
| `DeadZone` | `16.dp` | 按下或进入下一级后开始命中扇区的最小滑动阈值 |
| `DwellMillis` | `340L` | 悬停在分组格上展开二级轮盘，或在二级中心圆内悬停返回上一级的毫秒数 |
| `HoldMillis` | `460L` | 配置 `onHoldDrag` 时，按住入口静止收起轮盘并切换为拖动把手的毫秒数 |
