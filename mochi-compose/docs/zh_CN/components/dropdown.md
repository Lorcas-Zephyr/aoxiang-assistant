# 下拉菜单

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/dropdown.md)

点击按钮后显示一列操作或选项。可以按住按钮直接滑到某一项再松手。

- `MochiDropdown`：带文字的按钮，菜单默认显示在按钮旁边，适合选择当前值。
- `MochiIconDropdown`：圆形图标按钮，菜单默认从按钮的位置展开，适合「更多」「添加」。
- 放在顶栏里的菜单按钮用 `MochiBarIconDropdown` 或 `MochiBarGroupDropdownItem`，见[顶栏按钮](button.md#顶栏按钮)。

长按或右键点击内容打开的菜单用[上下文菜单](context-menu.md)，需要放自定义内容时用[弹出层](popover.md)。

## 基本用法

单选菜单（传入非负 `selectedIndex` 显示当前选中态）：

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.Text

var expanded by remember { mutableStateOf(false) }
var selected by remember { mutableIntStateOf(0) }
val items = remember {
    persistentListOf(
        MochiItem("最近"),
        MochiItem("名称"),
        MochiItem("大小"),
    )
}

MochiDropdown(
    expanded = expanded,
    onExpandedChange = { expanded = it },
    items = items,
    onItemClick = { selected = it },
    selectedIndex = selected,
) {
    Text("排序：${items[selected].label}")
}
```

无选中态的操作菜单（省略 `selectedIndex`，可配置图标、分组分隔线与危险操作项）：

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon

var moreOpen by remember { mutableStateOf(false) }

MochiIconDropdown(
    expanded = moreOpen,
    onExpandedChange = { moreOpen = it },
    items = persistentListOf(
        MochiItem(
            label = "分享",
            icon = { tint -> MochiLucideIcon("share", tint = tint) },
        ),
        MochiItem(
            label = "删除",
            destructive = true,
            divider = true,
            icon = { tint -> MochiLucideIcon("trash", tint = tint) },
        ),
    ),
    onItemClick = { index -> /* 处理一级菜单点击 */ },
) {
    MochiLucideIcon("ellipsis", contentDescription = "更多操作")
}
```

## 参数

### MochiDropdown

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `expanded` | `Boolean` | 必填 | 菜单是否展开 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 展开或收起请求回调 |
| `items` | `ImmutableList<MochiItem>` | 必填 | 菜单项列表（使用 `persistentListOf(...)` 构造） |
| `onItemClick` | `(Int) -> Unit` | 必填 | 一级菜单项选中回调；选中后延迟 `behavior.dismissDelayMillis` 自动收起 |
| `modifier` | `Modifier` | `Modifier` | 作用于触发按钮的修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时按钮不透明度降至 `0.38f` 且忽略手势 |
| `selectedIndex` | `Int` | `-1` | 当前选中项下标；`-1` 表示无选中态的操作菜单 |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | 按钮、面板、选中项、滑动高亮、按压发光与阴影配色 |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior()` | 展开定位模式、触发手势、选项排版、触感与水平对齐方式 |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | 圆角平滑程度和拖出菜单时的拉伸幅度 |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | 动画配置（液态玻璃模式下默认解析为 `MochiMotions.Ios27Menu`）；控制菜单项错开显影（`stagger`），并驱动 `MochiPopoverBox` 的弹簧曲线 |
| `menuWidth` | `Dp` | `MochiDropdownDefaults.MenuWidth` | 面板基准宽度（实际宽度不小于触发按钮宽度，且不超过屏幕可用宽度） |
| `buttonPadding` | `PaddingValues` | `MochiDropdownDefaults.ButtonPadding` | 按钮内容内边距 |
| `buttonMinWidth` | `Dp` | `0.dp` | 按钮最小宽度 |
| `buttonMinHeight` | `Dp` | `MochiDropdownDefaults.ButtonMinHeight` | 按钮最小高度 |
| `buttonCornerRadius` | `Dp` | `MochiDropdownDefaults.ButtonCornerRadius` | 按钮圆角半径，默认胶囊；与圆角矩形控件（如键盘按键）并排时可传入相同圆角 |
| `onClick` | `(() -> Unit)?` | `null` | 配合 `MochiTrigger.LongPress` 使用的轻点回调：轻点执行 `onClick`，长按或鼠标右键点击展开菜单 |
| `buttonContent` | `@Composable RowScope.() -> Unit` | 必填 | 按钮内容插槽，`LocalContentColor` 已设为 `colors.buttonContentColor` |

### MochiIconDropdown

`MochiIconDropdown` 底层调用 `MochiDropdown`（`buttonPadding = PaddingValues(0.dp)`，最小宽高设为 `size`），差异参数如下：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.iconDropdownColors()` | 按钮与面板共用同一容器色，形变过渡无色差 |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.iconBehavior()` | 默认 `MochiOpenMode.Cover` 与 `MochiAlign.End` |
| `menuWidth` | `Dp` | `MochiDropdownDefaults.IconMenuWidth` | 图标菜单面板默认宽度（`220.dp`） |
| `size` | `Dp` | `MochiDropdownDefaults.IconButtonSize` | 圆形触发按钮直径（`48.dp`） |
| `onClick` | `(() -> Unit)?` | `null` | 配合 `MochiTrigger.LongPress` 使用的轻点回调 |
| `icon` | `@Composable () -> Unit` | 必填 | 按钮中心图标插槽 |

### MochiItem

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `label` | `String` | 必填 | 菜单项标题文本（单行省略，最小字号缩放 `0.85f`） |
| `destructive` | `Boolean` | `false` | 是否为危险操作（文字与图标使用 `colors.destructiveColor`） |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 图标插槽，参数 `tint` 为当前项解析后的前景色 |
| `divider` | `Boolean` | `false` | 在当前项上沿绘制分组分隔线（首项忽略，左右内缩 `12.dp`）；压在行界上，不额外占据行高 |
| `submenu` | `ImmutableList<MochiItem>?` | `null` | 二级子菜单列表；非空时行尾显示 `›`，选中后在父菜单上方展开独立子菜单卡片，支持多层嵌套 |
| `checked` | `Boolean` | `false` | 是否显示勾选标记；二级子菜单无 `selectedIndex`，通过该字段标记当前生效项（一级菜单中与 `selectedIndex` 叠加生效） |
| `onClick` | `(() -> Unit)?` | `null` | 菜单项独立点击回调；在一级菜单中早于 `onItemClick` 执行，在子菜单中作为唯一回调 |
| `panel` | `(@Composable ColumnScope.(close: () -> Unit) -> Unit)?` | `null` | 自定义二级面板内容（行尾显示 `›`，调用 `close()` 关闭整个菜单）；仅在[上下文菜单 `MochiContextMenu`](context-menu.md)中生效 |

### MochiDropdownBehavior

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `openMode` | `MochiOpenMode` | `MochiOpenMode.Detach` | `Detach`（面板静止在按钮外侧 `Gap` 间距处）或 `Cover`（面板从按钮所在位置覆盖展开） |
| `trigger` | `MochiTrigger` | `MochiTrigger.Press` | `Press`（按下即展开）或 `LongPress`（长按或鼠标右键点击展开；未传 `onClick` 时轻点同样展开） |
| `pressStyle` | `MochiPressStyle` | `MochiPressStyle.Grow` | `Grow`（按下放大至 `1.06×` 并从触点泛起柔光）或 `Shrink`（按下缩小至 `0.94×`） |
| `itemLayout` | `MochiItemLayout` | `MochiItemLayout.Material` | `Material`（图标在左、对勾在右、选中项铺胶囊底色）或 `Ios`（对勾列在左、图标在右、选中项不铺底色；液态玻璃模式固定采用行首对勾与图标列） |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 触觉反馈档位：`IosLike`、`Rich` 或 `Off` |
| `align` | `MochiAlign` | `MochiAlign.Start` | 面板相对触发按钮的水平对齐：`Start`、`Center` 或 `End` |
| `dismissDelayMillis` | `Long` | `150` | 选中菜单项后延迟收起的毫秒数（留出选中指示块滑动到位的时间） |
| `liquidCover` | `Boolean` | `true` | 液态玻璃菜单是否强制采用包裹定位：默认 `true` 时忽略 `openMode` 覆盖按钮位置展开；设为 `false` 时保留 `openMode`（`Detach` 下玻璃面板在按钮外侧 `8.dp` 展开，入口控件保留在原处） |

### MochiDropdownPhysics

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `fuseRadius` | `Dp` | `28.dp` | `MochiPopoverBox` 分离模式下的融球连接半径（下拉菜单固定采用 `28.dp` 水滴融球并集） |
| `g2Smoothing` | `Float` | `1f` | 圆角的平滑程度，`0f` 是普通圆角 |
| `gel` | `Float` | `0.6f` | `MochiPopoverBox` 展开速度驱动的果冻拉伸强度，`0f` 为关闭 |
| `squash` | `Float` | `0.04f` | `MochiPopoverBox` 展开途中锚点的弹性鼓起幅度 |
| `rubberMax` | `Dp` | `72.dp` | 手指拖出面板边界时，面板跟随拉出的最大橡皮筋位移 |

### MochiDropdownColors

| 参数 | 类型 | 默认值（`dropdownColors()`） | 说明 |
|---|---|---|---|
| `buttonColor` | `Color` | `MochiTheme.colorScheme.secondaryContainer` | 按钮底色（半透明色会作为后备预先合成到不透明 `panelColor` 上，避免底部阴影透出） |
| `buttonContentColor` | `Color` | `MochiTheme.colorScheme.onSecondaryContainer` | 按钮前景文字与图标颜色 |
| `panelColor` | `Color` | 浅色 `surfaceContainerLowest`，深色 `surfaceContainerHigh` | 菜单面板底色 |
| `panelContentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 菜单项默认文字与图标颜色（液态玻璃模式下未自定义时切换为 `MochiGlassContent.label`） |
| `selectedColor` | `Color` | `MochiDefaults.selectedIndicator()`（`secondaryContainer`） | `MochiItemLayout.Material` 下当前选中项的胶囊底色，与底栏和回应条选中色同源 |
| `selectedContentColor` | `Color` | `MochiDefaults.selectedContent()`（优先 `tabSelected`，否则 `onSecondaryContainer`） | `MochiItemLayout.Material` 下当前选中项的前景色 |
| `highlightColor` | `Color` | `onSurface.copy(alpha = 0.08f / 0.12f)` | 手指滑过或按住菜单项时的滑动高亮底色（浅色 `0.08f`，深色 `0.12f`） |
| `destructiveColor` | `Color` | `MochiTheme.colorScheme.error` | `destructive = true` 菜单项的前景色 |
| `shadowColor` | `Color` | `MochiTheme.colorScheme.shadow` | 面板双层投影基础色 |
| `glowColor` | `Color` | `Color.White.copy(alpha = 0.3f / 0.14f)` | 按压柔光颜色（浅色 `0.3f`，深色 `0.14f`） |

## 默认值

`MochiDropdownDefaults` 提供以下尺寸常量与工厂方法：

### 尺寸常量

| 名称 | 值 | 说明 |
|---|---|---|
| `MenuWidth` | `232.dp` | `MochiDropdown` 默认面板宽度 |
| `IconMenuWidth` | `220.dp` | `MochiIconDropdown` 默认面板宽度 |
| `ItemHeight` | `52.dp` | 纯色模式下的菜单项高度 |
| `PanelPadding` | `8.dp` | 纯色模式下的面板四边内边距 |
| `PanelCornerRadius` | `20.dp` | 纯色模式下的面板圆角半径 |
| `ButtonCornerRadius` | `10_000.dp` | 默认按钮圆角半径（半高胶囊或正圆） |
| `ButtonMinHeight` | `48.dp` | 触发按钮最小高度 |
| `IconButtonSize` | `48.dp` | 圆形图标触发按钮直径 |
| `ButtonPadding` | `PaddingValues(start = 20.dp, end = 18.dp)` | 胶囊文字按钮水平内边距 |
| `Gap` | `8.dp` | `Detach` 模式下按钮与面板之间的静止间距 |
| `ScreenMargin` | `12.dp` | 面板距屏幕边缘与系统安全区的最小边距 |

### 工厂方法

| 名称 | 值 | 说明 |
|---|---|---|
| `dropdownColors(...)` | `MochiDropdownColors` | 生成标准下拉菜单配色，支持按参数逐项覆盖 |
| `iconDropdownColors(buttonColor, buttonContentColor, panelColor)` | `MochiDropdownColors` | 按钮与面板默认共用同一容器色（浅色 `Color.White`，深色 `surfaceContainerHighest`），支持按参数覆盖 |
| `behavior(...)` | `MochiDropdownBehavior` | 生成菜单交互配置（默认 `Detach`、`Press`、`Start`） |
| `iconBehavior(...)` | `MochiDropdownBehavior` | 生成图标菜单交互配置（默认 `MochiOpenMode.Cover`、`MochiAlign.End`） |
| `physics(...)` | `MochiDropdownPhysics` | 生成圆角连续曲率、橡皮筋及融球果冻参数 |

## 多级子菜单

当 `MochiItem.submenu` 非空时，该项行尾显示 `›` 指示箭头，点击或滑选松手后展开层叠子菜单：

- 子菜单在点击的那一项附近展开，盖在上一级菜单上面。
- 子菜单第一行显示上一级的名称。点击第一行、点击菜单外面或按返回键，都会回到上一级。
- 可以嵌套多级。子菜单里的操作写在各自的 `MochiItem.onClick` 里，`onItemClick` 只处理第一级菜单。

## 长列表与手势细节

- **长菜单**：菜单会避开屏幕边缘和键盘，下方放不下时向上展开。选项太多时可以滚动，也只会创建看得见的选项。
- **按住滑动**：手指滑到长菜单的上下边缘时会自动滚动。打开时，已选中的选项会自动出现在可见范围内。
- **点击和长按做不同的事**：传入 `onClick`，并设置 `behavior = MochiDropdownDefaults.behavior(trigger = MochiTrigger.LongPress)`，这样点击执行操作，长按打开菜单。鼠标右键按下也会打开，不执行 `onClick`。
- **关闭**：在菜单外点左键或右键都会关闭；有子菜单打开时，先退回上一级。

## 液态玻璃

主题设置了 `MochiTheme.materials.menuGlass`，并且页面提供了可供玻璃显示的背景时，下拉菜单、子菜单和[上下文菜单](context-menu.md)都显示为玻璃，见 [iOS 外观](../guide/ios-theme.md)。

### 排版指标（LiquidMenu）

玻璃菜单的尺寸：

| 名称 | 值 | 说明 |
|---|---|---|
| 面板圆角 | `32.dp` | 面板外轮廓圆角 |
| 面板与高亮内缩 | `10.dp` | 列表上下留白与滑动高亮块左右同心内缩（高亮块圆角 `22.dp`） |
| 最小行高 | `42.dp` | 首基线距顶 `27.dp` + 末基线距底 `15.dp` |
| 默认宽度 | `250.dp` | `menuWidth` 保持默认值（`232.dp` 或 `220.dp`）时自动替换，自定义宽度原样保留 |
| 水平文字边距 | `28.dp` | 含选中或勾选项时左侧额外增加 `15.dp` 对勾列缩进（对勾中心位于 `l / 2 + 6.dp`） |
| 行首图标框 | `40.dp` | 向左偏移 `8.dp`，图标框与文字间距 `4.dp`；对勾与图标都排在文字前侧，选中项不铺底色块 |

## 菜单与页面转场

顶栏菜单需要在选中后一边收起一边推入下一导航页时，使用同包下的 `MochiPageMenuHost` 包裹整个来源页面（置于标题栏与滚动容器外层），并在转场期间保持离场页面组合：

```kotlin
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiCompactTitleScaffold

MochiPageMenuHost {
    MochiCompactTitleScaffold(
        title = "文稿",
        actions = {
            MochiBarIconDropdown(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                items = menuItems,
                onItemClick = { index ->
                    menuOpen = false
                    navigator.push(DetailRoute(index))
                },
                navId = "docs.more",
                contentKey = "more",
            ) {
                MochiLucideIcon("ellipsis", contentDescription = "更多")
            }
        },
    ) {
        /* 页面内容 */
    }
}
```

- `MochiPageMenuHost(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)`：选择菜单项后立即打开新页面时，用它包住当前页面，正在收起的菜单会跟着旧页面一起移走。
- 玻璃默认显示当前页面的内容。页面骨架和顶栏已经提供背景，自定义页面用 `MochiPageMenuHost` 包住即可。

## 系统要求与无障碍

- 玻璃在不同设备上的效果见[图形档位](../guide/compatibility.md)。不支持时会使用模糊或纯色，操作方式不变。
- **减弱动态效果**：系统关闭动画（`mochiReduceMotion()` 为 `true`）时，水滴形变、橡皮筋拉伸与子菜单父级缩放压暗自动跳过，菜单直接瞬时开合。
- **宿主窗口**：窗口浮层拦截返回 / Escape 键（优先逐级收起子菜单，再关闭根菜单）；Android 上宿主需继承自 `ComponentActivity`。
