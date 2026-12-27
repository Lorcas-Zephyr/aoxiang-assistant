# 编辑菜单与文本工具栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/edit-menu.md)

显示在文字或内容上方的一排横向操作，例如剪切、复制和粘贴。

- 让应用里选中文字后的菜单使用 Mochi 样式：在根部加上 `ProvideMochiTextToolbar`。
- 长按任意内容或用鼠标右键点击时显示：`Modifier.mochiEditMenu` 或 `MochiEditMenuBox`。
- 由自己控制显示和位置：`MochiEditMenu`。

操作较多或需要预览时，用[上下文菜单](context-menu.md)。

## 文本选区工具栏

用 `ProvideMochiTextToolbar` 包住应用后，选中文字时出现的系统菜单会换成 Mochi 样式。它只支持 Android，其他组件在桌面端也能用：

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.ProvideMochiTextToolbar

var text by rememberSaveable { mutableStateOf("双击选词或拖拽水滴把手体验横向编辑菜单。") }

ProvideMochiTextToolbar {
    MochiTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = false,
    )
}
```

- 输入框和可选择的文字都会生效，不需要分别设置。
- **不阻挡选区把手拖拽**：文本工具栏模式下胶囊外侧区域不拦截触摸（`dismissOnOutsideTap = false`），菜单展开期间用户可直接拖动底层的选区水滴把手、点按其他文本位置移动光标或滚动页面，胶囊位置与可用动作随选区实时更新。

## 长按、右键与受控弹出

对聊天气泡、注释卡片等非输入元素挂载 `Modifier.mochiEditMenu`（或包裹 `MochiEditMenuBox`），长按或用鼠标右键点击后，在该元素的窗口边界处弹出横向编辑菜单；也可直接传入窗口坐标矩形受控调用 `MochiEditMenu`：

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiEditMenuItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiEditMenu
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

val actions = persistentListOf(
    MochiEditMenuItem("拷贝") { copyMessage() },
    MochiEditMenuItem("回复") { replyMessage() },
    MochiEditMenuItem("转发") { forwardMessage() },
    MochiEditMenuItem("收藏") { favoriteMessage() },
    MochiEditMenuItem("翻译") { translateMessage() },
    MochiEditMenuItem("删除", destructive = true) { deleteMessage() },
)

Box(
    Modifier
        .mochiEditMenu(items = actions)
        .background(MochiTheme.colorScheme.primary, MochiRoundedRectangle(18.dp))
        .padding(horizontal = 14.dp, vertical = 10.dp),
) {
    Text("长按或右键点击这条消息", color = MochiTheme.colorScheme.onPrimary)
}
```

### 交互与排版机制

- **鼠标右键**：按下就打开，不用等长按，也不会触发内容自己的点击。菜单互相嵌套时，只打开最里面的一个。
- **文字自己的菜单**：桌面端在输入框或可选择的文字上点右键，打开的仍是文字自己的菜单，其余位置才打开编辑菜单。
- **关闭**：在菜单外点左键或右键都会关闭。菜单开着时，在别的内容上点右键也是先关闭，再点一次才打开那里的菜单。
- **位置**：默认显示在内容上方，空间不够时移到下方，并避开状态栏和键盘。
- **操作较多**：一行放不下时分成多页，两端出现翻页箭头。
- **滑动选择**：可以点击，也可以按住滑到某一项再松手。
- **外观**：跟随主题显示玻璃或纯色。`arrow = true` 时，会有一个小尖角指向内容。

## API 参考

### MochiEditMenu

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `visible` | `Boolean` | 必填 | 编辑菜单是否可见 |
| `onDismissRequest` | `() -> Unit` | 必填 | 请求关闭菜单的回调（点击动作项后、点击外部或按返回键时调用） |
| `anchorBoundsInWindow` | `Rect` | 必填 | 锚点在当前窗口坐标系下的矩形边界（如 `LayoutCoordinates.boundsInWindow()`） |
| `items` | `ImmutableList<MochiEditMenuItem>` | 必填 | 横向操作项列表（使用 `persistentListOf(...)` 构建） |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层内胶囊本体的修饰符 |
| `arrow` | `Boolean` | `false` | 是否在朝向锚点的一侧融合绘制指向锚点中心的气泡小尖角（纯色与液态玻璃模式均支持） |
| `dismissOnOutsideTap` | `Boolean` | `true` | 点击胶囊外部空白处（鼠标左键或右键）是否拦截手势并关闭菜单；文本选区工具栏传 `false` |
| `dismissOnBack` | `Boolean` | `true` | 按系统返回键时是否拦截并关闭菜单 |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | 纯色底板、文字、破坏性强调色、按压高亮、分隔线与阴影配色 |

### Modifier.mochiEditMenu 与 MochiEditMenuBox

`MochiEditMenuBox` 把 `Modifier.mochiEditMenu` 包装成容器，参数相同：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiEditMenuItem>` | 必填 | 长按或右键点击后弹出的横向操作项列表；为空时两种方式都不打开 |
| `enabled` | `Boolean` | `true` | 是否启用长按和右键打开；变为 `false` 时自动收起已打开的菜单 |
| `arrow` | `Boolean` | `false` | 是否绘制指向锚点的气泡小尖角 |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | 编辑菜单配色 |

### ProvideMochiTextToolbar 与 rememberMochiTextToolbar（仅 Android）

`rememberMochiTextToolbar(...)`（仅 Android）返回一个 `TextToolbar`，用于自己提供 `LocalTextToolbar` 的情况。一般直接用 `ProvideMochiTextToolbar`：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 作用于锚点坐标跟踪容器的修饰符 |
| `arrow` | `Boolean` | `false` | 是否绘制指向文本选区的气泡小尖角 |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | 编辑菜单配色 |
| `content` | `@Composable () -> Unit` | 必填 | 需要接管文本选区工具栏的子树内容 |

### MochiTextToolbar

`MochiTextToolbar` 会根据可用的操作显示剪切、复制、粘贴、全选和自动填充，没有可用操作时自动隐藏：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `rect` | `Rect` | 必填 | 选区在宿主 `View` 坐标系下的矩形边界（内部自动换算为窗口坐标） |
| `onCopyRequested` | `(() -> Unit)?` | 必填 | 复制动作回调；为 `null` 时不展示该项 |
| `onPasteRequested` | `(() -> Unit)?` | 必填 | 粘贴动作回调；为 `null` 时不展示该项 |
| `onCutRequested` | `(() -> Unit)?` | 必填 | 剪切动作回调；为 `null` 时不展示该项 |
| `onSelectAllRequested` | `(() -> Unit)?` | 必填 | 全选动作回调；为 `null` 时不展示该项 |
| `onAutofillRequested` | `(() -> Unit)?` | `null`（5 参数重载） | 自动填充动作回调；为 `null` 时不展示该项 |

### MochiEditMenuItem

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `label` | `String` | 必填 | 操作项单行标题文本 |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 可选前置图标插槽（默认槽位尺寸 `17.dp`，`MochiEditMenuDefaults.IconSize`） |
| `destructive` | `Boolean` | `false` | 是否为删除等破坏性操作（文字与图标使用警示红色） |
| `enabled` | `Boolean` | `true` | 是否可点击；为 `false` 时乘以 `MochiDefaults.DisabledAlpha` 且忽略点按 |
| `onClick` | `() -> Unit` | 必填 | 选中该项时执行的回调（随后自动触发 `onDismissRequest`） |

### MochiEditMenuDefaults 与 MochiEditMenuColors

`MochiEditMenuDefaults` 尺寸常量与配色工厂：

| 名称 | 值 | 说明 |
|---|---|---|
| `MinHeight` | `46.dp` | 胶囊最小高度（大字号下随文字行高增高） |
| `ItemHorizontalPadding` | `16.dp` | 单个操作项左右内边距 |
| `ItemVerticalPadding` | `11.dp` | 单个操作项上下内边距 |
| `IconSize` | `17.dp` | 操作项前置图标默认尺寸 |
| `IconSpacing` | `7.dp` | 操作项前置图标与标题之间的间距 |
| `ChevronWidth` | `40.dp` | 多页切换时左 / 右翻页箭头格宽度 |
| `HighlightInset` | `4.dp` | 按住或滑选时内缩同心高亮胶囊距外层边缘的留白 |
| `DividerVerticalInset` | `11.dp` | 相邻操作项之间细竖向分隔线的上下内缩留白 |
| `AnchorGap` | `10.dp` | 胶囊边缘与锚点矩形之间的垂直间距 |
| `ScreenMargin` | `12.dp` | 胶囊距窗口安全区域边缘的最小边距 |
| `ArrowHeight` | `6.5.dp` | 可选气泡小尖角高度 |
| `ArrowHalfWidth` | `6.5.dp` | 可选气泡小尖角底边半宽 |
| `AnchorPressScale` | `0.97f` | `mochiEditMenu` 长按蓄力阶段锚点元素的缩放比例 |
| `colors(...)` | `MochiEditMenuColors` | 基于当前 `MochiTheme.colorScheme` 构建编辑菜单配色 |

`MochiEditMenuColors`（`MochiEditMenuDefaults.colors(...)`）：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `container` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerHigh` | 未启用菜单玻璃时的纯色胶囊实底色 |
| `content` | `MochiTheme.colorScheme.onSurface` | 普通操作项的文字与图标颜色（启用玻璃时切换为 `MochiGlassContent.label`） |
| `destructive` | `MochiTheme.colorScheme.error` | 破坏性操作项的文字与图标颜色（启用玻璃时经 `MochiGlassContent.accent` 适配） |
| `highlight` | 浅色 `onSurface.copy(alpha = 0.08f)` / 深色 `0.14f` | 纯色模式下按住或滑选时的内缩同心高亮胶囊底色 |
| `divider` | 浅色 `outlineVariant.copy(alpha = 0.56f)` / 深色 `0.42f` | 纯色模式下相邻操作项之间的内缩细竖向分隔线颜色 |
| `shadow` | `MochiTheme.colorScheme.shadow` | 纯色模式下的双层浮动胶囊投影基色 |
| `border` | `Color.Transparent` | 可选纯色胶囊描边色（纯色浮层默认不画装饰描边） |
