# 列表

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/list.md)

分组列表把设置项、键值和入口放进圆角卡片。`MochiListSection` 是卡片，`MochiListRow` 是其中一行。

## 最小用法

<!-- snippet: list-section -->
```kotlin
var bluetooth by remember { mutableStateOf(true) }

MochiListSection(header = "网络") {
    MochiListRow(title = "无线局域网", value = "已连接", chevron = true, onClick = { openWifi() })
    MochiListRow(
        title = "蓝牙",
        trailing = { MochiSwitch(checked = bluetooth, onCheckedChange = { bluetooth = it }) },
    )
}
```

## 说明

列表由卡片和行组成，适合放设置项、入口和表单：

- **`MochiListSection`**：一组相关的行，可以带小标题 `header` 和说明 `footer`。行与行之间自动显示分隔线。
- **`MochiListRow`**：一行设置或入口，可以显示图标、标题、副标题，以及行尾的数值、对勾、箭头或自定义控件。副标题最多显示两行。
- **`MochiListButton`**：仅含强调色或警示色文字的操作行，默认与普通纯文字行一致靠左对齐（`16dp`），传 `centered = true` 时居中显示（如独立成组的「退出登录」）。
- **`MochiListCard`**：不含小标题与说明的纯卡片容器，适合组合自定义信息块与操作行；自定义子项通过 `Modifier.mochiListDivider(inset)` 声明下方分隔线的起点。
- **`MochiSwipeRow`**：支持左右滑动露出胶囊操作按钮的行包装容器，跟手拖拽，按位置与速度投影吸附，越过 `60%` 宽度直接触发首项操作，删除时滑出并连续收起行高。

加载中的占位见[加载进度](refresh.md)，电量和容量见[仪表](badge.md)。

## 基本用法与懒加载分组

### 基本用法

```kotlin
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListIconTile
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.theme.MochiTheme

val cs = MochiTheme.colorScheme

MochiListSection(header = "网络与连接", footer = "已自动加入已知无线局域网。") {
    MochiListRow(
        title = "无线局域网",
        onClick = { openWifiSettings() },
        value = "HONOR",
        chevron = true,
        leading = { MochiLucideIcon("wifi") },
    )
    MochiListRow(
        title = "蓝牙",
        trailing = { MochiSwitch(checked = bluetoothOn, onCheckedChange = { bluetoothOn = it }) },
    )
    MochiListRow(
        title = "MacBook",
        subtitle = "MacBook Pro",
        loading = true,
    )
}

MochiListSection(header = "通知显示方式") {
    options.forEachIndexed { index, label ->
        MochiListRow(
            title = label,
            onClick = { selectedIndex = index },
            checked = selectedIndex == index,
        )
    }
}

MochiListSection {
    MochiSwipeRow(
        actions = listOf(
            MochiSwipeAction("删除", cs.error, onClick = { remove(item) }, removesRow = true),
            MochiSwipeAction("标记", cs.tertiary, onClick = { flag(item) }),
        ),
    ) {
        MochiListRow(title = item.title, onClick = { open(item) })
    }
}
```

### 懒加载分组

行数很多时，例如历史记录和搜索结果，在懒加载列表里使用 `mochiListSection`。用 `row` 添加一行，用 `rows` 添加一组数据。它只创建看得见的行，外观仍是一张完整的卡片。

```kotlin
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold

MochiLazyCompactTitleScaffold(title = "来源") {
    mochiListSection("sources", header = "全部来源", footer = "下拉刷新采集状态。") {
        rows(sources, key = { it.id }) { source ->
            MochiListRow(
                title = source.name,
                value = source.status,
                chevron = true,
                onClick = { openSource(source) },
            )
        }
        row(key = "add") {
            MochiListButton("添加来源", onClick = { addSource() })
        }
    }
}
```

接入 `mochiListSection` 时需遵循以下规则：

- **键值唯一性**：分组 `key` 在同一 `LazyColumn` 内必须唯一。列表项的实际 key 由分组 `key` 与行的 `key` 拼接为字符串（`"mochi-section:$key:$rowKey"`），因此行 `key` 的 `toString()` 结果需彼此区分。
- **自定义 `LazyColumn` 的间距**：使用了 `Arrangement.spacedBy(x)` 时，用 `CompositionLocalProvider(LocalMochiListItemSpacing provides x)` 包住列表，卡片才不会断开。标题骨架已经处理好。
- **分组完整性**：避免在 `LazyColumn` 中每行单独套一个 `MochiListCard`（会变成一列分离的小卡片），也避免将 `MochiListSectionHeader` 单独拆成独立的列表项（会叠加上分组间距 `28dp`，导致小标题到卡片的距离变为 `38dp`，偏离规范的 `10dp`）。

### 懒加载条目动画

让列表项增加、移除和移动时带动画。懒加载标题骨架默认开启，自定义 `LazyColumn` 可以直接调用：

```kotlin
LazyColumn {
    with(withMochiItemAnimation()) {
        items(records, key = { it.id }) { record ->
            MochiListCard {
                MochiListRow(title = record.title, value = record.time)
            }
        }
    }
}
```

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiLazyItemDefaults.FadeIn` | `tween(220)` | 新增内容的淡入动画，`mochiListSection` 里的行不使用 |
| `MochiLazyItemDefaults.Placement` | `spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset(1, 1))` | 其他项移动到新位置的动画 |
| `MochiLazyItemDefaults.FadeOut` | `null` | 移除条目直接消失，不做淡出驻留，避免整批替换 key 时新旧节点重叠及 Compose 1.10 的 `LayoutNode not found in RectList` 崩溃 |

首次布局与滚动进入视口的条目不触发动画（由 `LazyItemScope.animateItem` 区分）。

## 信息卡与操作卡

设置页里既有状态又有操作时，把它们分成两类卡片：

- **信息卡**：承载高密度的状态概览与强调色视觉元素（如标题、数值、`MochiProgressBar` 与说明文字），底部可接一行强调色跳转操作。
- **操作卡**：仅放置可点击的标准行，每行对应一项操作。

```kotlin
val cs = MochiTheme.colorScheme
MochiListCard {
    Column(
        Modifier
            .mochiListDivider(16.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("已用 116.5 GB / 128 GB", style = MochiTheme.textStyles.body, color = cs.onSurface)
        MochiProgressBar(progress = 0.91f)
        Text("清理未使用的应用与大型附件以释放空间。", style = MochiTheme.textStyles.footnote, color = cs.onSurfaceVariant)
    }
    MochiListRow(
        title = "查看大型附件",
        onClick = { openLargeAttachments() },
        chevron = true,
        colors = MochiListDefaults.colors(content = cs.primary),
    )
}
```

- **自定义分隔线**：在卡片里放自己的内容时，用 `Modifier.mochiListDivider(inset)` 设置下方分隔线从哪里开始。库里的列表行会自动设置。
- **单独使用小标题和说明**：`MochiListSectionHeader` 和 `MochiListSectionFooter`。
- **高度动画**：增加、移除或展开内容时，卡片高度会平滑变化。外层已经控制高度时，传 `animateHeight = false`。整行单选或多选时，使用 `MochiListRow` 的 `onClick`、`selected`、`toggleableState` 和 `role`，不要在外面加 `clickable`。

## 行结构与变体

### 行首图标：图标块与符号图标

通过 `MochiListRow(leadingStyle = ...)` 选择 iOS 列表的两种行首图标布局：

- **`MochiListLeadingStyle.Symbol`（默认）**：单色图标，使用主题强调色，线条粗细与标题一致。
- **`MochiListLeadingStyle.Tile`**：带彩色底块的图标，配合 `MochiListIconTile` 使用，适合设置首页这样的顶层目录。改变大小时，行的 `leadingSize` 和图标块的 `size` 要一致。

```kotlin
MochiListRow(
    title = "收藏夹",
    onClick = { openFavorites() },
    chevron = true,
    leadingStyle = MochiListLeadingStyle.Tile,
    leading = {
        MochiListIconTile(containerColor = cs.primary, contentColor = cs.onPrimary) {
            MochiLucideIcon("star", size = 18.dp)
        }
    },
)
```

当 `enabled = false` 时，行首图标块或符号图标、正文与行尾控件一同按 `MochiDefaults.DisabledAlpha` 变淡。

### 状态标记与状态胶囊

- **未读圆点（`titleTrailing`）**：紧跟在标题右侧 `8dp` 处并与标题垂直居中，仅用于未读小圆点等紧凑标记；日期等 `value` 仍保留在标题行最右侧。
- **状态标签**：「置顶」「标记」这类不能点击的状态，用 `MochiListStatusChip` 放进 `status`，显示在行的右下角。空间不够时只缩短标签文字。需要动态显示或隐藏时，外面套一层 `MochiBlurVisibility`。

```kotlin
MochiListRow(
    title = "读书笔记",
    subtitle = "第一章摘录",
    value = "周三",
    status = {
        MochiListStatusChip(
            text = "置顶",
            icon = { tint -> MochiLucideIcon("pin", style = MochiIconStyle.Filled, tint = tint, size = 14.dp) },
        )
    },
)
```

### 行尾附件与分隔线

行尾各插槽按 `value` → `loading` → `trailing` → `checked` → `chevron` 顺序在右侧从左往右排列，整体距卡片右边缘固定 `16dp`（`RowPadding`），与左侧正文保持至少 `16dp` 间距，相邻行尾元素之间留 `8dp`：

- **行尾内容**：`value` 与标题同一行，太长时省略。箭头、对勾、加载图标和自定义控件在整行里垂直居中。
- **颜色**：用 `MochiListColors` 修改单个列表。用 `LocalMochiControlPalette` 的 `listDivider` 和 `listChevron` 统一修改分隔线和箭头。

### 滑块行与文字操作行

- **滑块行（`MochiListSliderRow`）**：
  - **单行模式**（不传 `title` 与 `supportingText`）：左图标、滑块、右图标排在同一行（间距 `12dp`，图标着次要色），用于 iOS「设置」中的音量或亮度调节。分组内仅有一条滑块时，滑块用途写在分组 `header` 中。
  - **多条滑块**：传入 `title` 时，上方显示标题和 `valueText`，下方可以用 `supportingText` 补充说明，适合一组里有多条滑块的情况。

```kotlin
MochiListSection(header = "触感反馈") {
    MochiListSliderRow(
        value = gain,
        onValueChange = { gain = it },
        title = "强度",
        valueText = "${(gain * 100).roundToInt()}%",
        onValueChangeFinished = { saveGain(gain) },
    )
    MochiListSliderRow(
        value = offsetMs,
        onValueChange = { offsetMs = it },
        valueRange = -500f..500f,
        origin = 0f,
        title = "同步偏移",
        valueText = "${offsetMs.roundToInt()} ms",
        supportingText = "正值提前触发，负值延后触发。",
    )
}
```

- **文字操作行（`MochiListButton`）**：整行是一个文字按钮，适合「添加指纹」这类操作。退出登录、删除等操作单独成组，并传 `destructive = true, centered = true`。

## 左右滑操作

用 `MochiSwipeRow` 包住一行，左滑显示 `actions`，右滑显示 `leadingActions`。没有设置 `leadingActions` 时，从屏幕左边缘右滑仍然是返回。读屏用户可以在操作菜单里使用这些操作。

- **一次只展开一行**：滑动另一行时，已展开的行会自动收回。展开后点击这一行只会收回，不会执行 `onClick`。
- **滑到底直接执行**：`fullSwipe = true` 时，滑过一定距离松手会直接执行最外侧的操作。操作会移除这一行时设置 `removesRow = true`，移除动画结束后才调用 `onClick`。

## 展开行、编辑多选、拖动排序与字母索引

### 可展开行

`MochiListDisclosure` 是可以展开的一行，放在 `MochiListCard` 或 `MochiListSection` 里。点击后，`content` 里的行在同一张卡片中展开。

```kotlin
MochiListSection {
    MochiListDisclosure(
        title = "通知显示",
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        MochiListRow("锁定屏幕", value = "列表")
        MochiListRow("横幅样式", value = "临时")
    }
}
```

### 编辑多选

用 `rememberMochiListEditState()` 保存是否在编辑，以及选中了哪些行。编辑时，`MochiSelectableRow` 前面会出现勾选圈，点击整行切换选中；不在编辑时，点击执行 `onClick`。批量操作放在 `MochiSelectionToolbar` 里，见[底部工具栏](toolbar.md)。

```kotlin
val editState = rememberMochiListEditState()
MochiListCard {
    notes.forEach { note ->
        MochiSelectableRow(
            state = editState,
            key = note.id,
            title = note.title,
            subtitle = note.preview,
            onClick = { openNote(note) },
        )
    }
}
```

### 长按拖动排序

用 `rememberMochiReorderState { from, to -> ... }` 创建排序状态，给每一行加上 `Modifier.mochiReorderable(state, key, index)`，外面再套 `key(item.id)`。

```kotlin
val reorder = rememberMochiReorderState { from, to ->
    items.add(to, items.removeAt(from))
}
MochiListCard(showDividers = !reorder.isDragging) {
    items.forEachIndexed { index, item ->
        key(item.id) {
            MochiListRow(
                title = item.title,
                value = "第 ${index + 1} 项",
                modifier = Modifier.mochiReorderable(
                    state = reorder,
                    key = item.id,
                    index = index,
                    liftedColor = MochiListDefaults.colors().container,
                ),
            )
        }
    }
}
```

长按后拖动，其他行会让开，松手后调用 `onMove(from, to)`。传 `showDividers = !reorder.isDragging` 可以在拖动时隐藏分隔线。

### 字母索引条与菜单选择行

- **字母索引（`MochiIndexBar`）**：通讯录右侧的一列字母。点击或滑动时调用 `onSelect`，由应用滚动列表。把它贴在屏幕右边缘，并给列表右侧留出 `MochiIndexBarDefaults.Width`。
- **下拉选择行（`MochiListPickerRow`）**：从几个选项里选一个，见[表单里的选择](picker.md#表单里)。需要输入文字时用 `MochiListTextFieldRow`，见[文字输入](textfield.md)。点一下弹窗再改的，用[弹窗输入行](#弹窗输入行)。

```kotlin
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.list.MochiIndexBar
import ui.feice.mochi.list.MochiListPickerRow

val letters = persistentListOf("A", "B", "C", "D", "E", "#")
MochiIndexBar(
    labels = letters,
    onSelect = { index -> scope.launch { listState.scrollToItem(sectionIndexOf(index)) } },
    modifier = Modifier.align(Alignment.CenterEnd),
)

MochiListPickerRow(
    title = "重复",
    options = persistentListOf("永不", "每天", "每周", "每月"),
    selectedIndex = repeatIndex,
    onSelect = { repeatIndex = it },
)
```

### 弹窗输入行

`MochiListInputRow` 平时只显示当前值，点一下弹出输入框来改，适合端口、设备名称这类偶尔才改一次的设置。文字和数字都用它：

<!-- snippet: list-input -->
```kotlin
var port by rememberSaveable { mutableIntStateOf(7890) }

MochiListSection {
    MochiListInputRow(
        title = "端口",
        value = port.toString(),
        onConfirm = { port = it.toInt() },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        inputFilter = { it.filter(Char::isDigit) },
        validate = { if (it.toIntOrNull() in 1..65535) null else "请输入 1 到 65535" },
    )
}
```

- **什么时候生效**：按「完成」或键盘上的完成键才调用 `onConfirm`。取消、点外面和返回都会放弃这次输入。
- **限制输入**：`inputFilter` 去掉不要的字符，`validate` 返回错误说明。有错误时不能按「完成」。
- **草稿**：旋转屏幕后还在。弹窗打开时 `value` 变了，也不会覆盖正在输入的内容。
- **长内容**：行尾放不下时省略，标题仍然看得见。需要带单位或显示「未设置」时，传入 `valueText`。

一直在行里直接输入的表单用 `MochiListTextFieldRow`，见[文字输入](textfield.md)。

## 参数与默认值

### MochiListSection 与 MochiListCard

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `header` | `String?` | `null` | 卡片上方的分组小标题（仅 `MochiListSection`） |
| `footer` | `String?` | `null` | 卡片下方的分组说明（仅 `MochiListSection`） |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | 卡片、文字、分隔线与按下高亮配色 |
| `showDividers` | `Boolean` | `true` | 是否绘制行间分隔线（仅 `MochiListCard`，拖动排序时可传 `!reorder.isDragging`） |
| `animateHeight` | `Boolean` | `true` | 内容高度变化时是否平滑过渡 |
| `content` | `@Composable () -> Unit` | 必填 | 分组内的行或自定义内容 |

### MochiListRow

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 主标题，单行超出省略 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `onClick` | `(() -> Unit)?` | `null` | 点击回调；为 `null` 时不响应点击且无按下高亮 |
| `subtitle` | `String?` | `null` | 副标题，最多显示两行 |
| `value` | `String?` | `null` | 行尾次要文字值，始终与标题共用基线 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 行首图标内容 |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 行尾自定义控件（如 `MochiSwitch`、`MochiStepper`） |
| `chevron` | `Boolean` | `false` | 是否显示行尾导航箭头「›」 |
| `checked` | `Boolean` | `false` | 是否显示行尾选中对勾 |
| `loading` | `Boolean` | `false` | 是否显示行尾 `MochiActivityIndicator` 转圈 |
| `enabled` | `Boolean` | `true` | 禁用时减淡整行并关闭行点击。行尾控件需单独传入 `enabled`。行与行尾的开关、勾选框、单选按钮或分段选择器同时禁用时，`MochiDefaults.DisabledAlpha` 只应用一次 |
| `destructive` | `Boolean` | `false` | 标题是否使用警示色 `colors.destructive` |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | 行配色 |
| `titleTrailing` | `(@Composable () -> Unit)?` | `null` | 标题右侧 `8dp` 处垂直居中的紧凑标记（如未读小圆点） |
| `status` | `(@Composable () -> Unit)?` | `null` | 右下角具名状态插槽（放置 `MochiListStatusChip`） |
| `leadingStyle` | `MochiListLeadingStyle` | `MochiListLeadingStyle.Symbol` | 行首图标样式：`Tile`（彩色图标块）或 `Symbol`（无底块符号） |
| `leadingSize` | `Dp` | `MochiListDefaults.LeadingSize` | `Tile` 模式下图标块的边长（默认 `28.dp`） |
| `selected` | `Boolean?` | `null` | 整行作为单选条目（如搭配行尾 `MochiRadioButton(..., onClick = null)`）时的读屏选中态，不自动绘制行尾对勾 |
| `toggleableState` | `ToggleableState?` | `null` | 整行作为复选或三态复选条目（如搭配行尾 `MochiCheckbox` / `MochiTriStateCheckbox`）时的读屏开关状态 |
| `role` | `Role?` | `null` | 整行点击的无障碍角色；传 `null` 时若设置了 `toggleableState` 默认取 `Role.Checkbox`，否则取 `Role.Button` |

### MochiSwipeRow 与 MochiSwipeAction

`MochiSwipeRow` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `actions` | `List<MochiSwipeAction>` | 必填 | 左滑露出的右侧操作列表，从右往左排列，首项在最右侧 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `leadingActions` | `List<MochiSwipeAction>` | `emptyList()` | 右滑露出的左侧操作列表，从左往右排列，首项在最左侧 |
| `fullSwipe` | `Boolean` | `true` | 是否允许滑过阈值后松手直接执行首项操作 |
| `fullSwipeFraction` | `Float` | `0.6f` | 触发全滑执行的行宽比例阈值 |
| `dividerInset` | `Dp` | `MochiListDefaults.RowPadding` | 位于分组卡片内时下方分隔线的起点缩进 |
| `actionWidth` | `Dp` | `76.dp` | 单个操作槽位宽度（含胶囊间距） |
| `background` | `Color` | `MochiListDefaults.colors().container` | 滑开期间绘制在前景行背后的不透明底色 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 阈值与确认触感配置 |
| `content` | `@Composable () -> Unit` | 必填 | 前景行内容（通常为 `MochiListRow`） |

`MochiSwipeAction` 构造参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `label` | `String` | 必填 | 胶囊按钮文字，变更时模糊替换 |
| `color` | `Color` | 必填 | 胶囊底色 |
| `onClick` | `() -> Unit` | 必填 | 操作触发回调 |
| `contentColor` | `Color` | `Color.White` | 文字与图标颜色 |
| `removesRow` | `Boolean` | `false` | 为 `true` 时先滑出并收起行高度，动画完成后再调用 `onClick` |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 文字上方的可选图标 |

### MochiListSliderRow

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Float` | 必填 | 当前滑块数值 |
| `onValueChange` | `(Float) -> Unit` | 必填 | 拖动过程中的数值回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | 数值范围 |
| `steps` | `Int` | `0` | 离散步进刻度数（`0` 为连续滑动） |
| `enabled` | `Boolean` | `true` | 是否启用 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 滑块左侧图标（着 `colors.secondary` 色） |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 滑块右侧图标（着 `colors.secondary` 色） |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | 行配色 |
| `origin` | `Float?` | `null` | 双向滑块的填充起点（如 `0f` 从中间向两侧填充） |
| `gel` | `Float` | `0.6f` | 滑块果冻拉伸强度 |
| `detents` | `List<Float>` | `emptyList()` | 磁性吸附刻度值列表 |
| `title` | `String?` | `null` | 滑块上方左侧标题；传入后启用多行带标题布局 |
| `valueText` | `String?` | `null` | 标题行右侧等宽数字（`tnum`）实时文本 |
| `supportingText` | `String?` | `null` | 滑块下方的说明文字（最多三行） |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | 松手结束拖动时的回调 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 滑块触感配置 |

### MochiListInputRow

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 行的标题，也是弹窗的标题 |
| `value` | `String` | 必填 | 当前值，打开弹窗时填进输入框并全选 |
| `onConfirm` | `(String) -> Unit` | 必填 | 确认后调用，参数是新的文字 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可以点击 |
| `valueText` | `String` | `value` | 行尾显示的文字，例如带单位的值 |
| `placeholder` | `String` | `""` | 输入框为空时显示的提示 |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | 键盘类型等设置，回车键固定为「完成」 |
| `inputFilter` | `(String) -> String` | `{ it }` | 每次输入后先经过它，返回要保留的文字 |
| `validate` | `(String) -> String?` | `{ null }` | 返回错误说明，没有问题时返回 `null` |
| `leading` | `(@Composable () -> Unit)?` | `null` | 行首图标 |
| `leadingStyle` | `MochiListLeadingStyle` | `MochiListLeadingStyle.Symbol` | 行首图标样式 |
| `colors` | `MochiListColors` | `MochiListDefaults.colors()` | 行配色 |

### MochiListDefaults

尺寸常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `RowMinHeight` | `52.dp` | 默认字号下的最小行高（正文行高 `22` + 上下各 `15`） |
| `RowVerticalPadding` | `15.dp` | 行内内容上下留白 |
| `RowPadding` | `16.dp` | 行左右边距：行首图标、纯文字行起点与行尾附件距卡片边缘 `16dp` |
| `TextRowPadding` | `16.dp` | 纯文字行、分组小标题与分组说明的左起点缩进 |
| `LeadingSize` | `28.dp` | `Tile` 图标块默认边长 |
| `LeadingCorner` | `6.25.dp` | `Tile` 图标块圆角（边长的 `22.37%`） |
| `LeadingGap` | `15.dp` | `Tile` 图标块到文字的间距 |
| `SymbolWidth` | `24.dp` | `Symbol` 符号图标预留基准宽度（随字号缩放） |
| `SymbolGap` | `16.dp` | `Symbol` 符号图标到文字的间距 |
| `SupportingTextGap` | `4.dp` | 标题与副标题/状态胶囊之间的纵向间距（可通过 `LocalMochiListSupportingTextGap` 局部覆盖） |
| `SectionCorner` | `26.dp` | 分组卡片圆角 |
| `SectionSpacing` | `28.dp` | 页面上相邻分组之间的纵向间距（大标题骨架与面板内容共用） |
| `HeaderGap` | `10.dp` | 分组小标题底边到卡片顶边的间距 |
| `FooterGap` | `8.dp` | 卡片底边到分组说明顶边的间距 |

`MochiListDefaults.colors(...)` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | `MochiDefaults.groupedContainer()` | 分组卡片底色 |
| `content` | `Color` | `MochiTheme.colorScheme.onSurface` | 主标题与正文颜色 |
| `secondary` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 副标题、行尾值、分组小标题与说明颜色 |
| `divider` | `Color` | `LocalMochiControlPalette.current?.listDivider`（回退为 `outlineVariant.copy(alpha = 0.6f)`） | 行间分隔线颜色 |
| `highlight` | `Color` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.1f)` | 可点击行的按下高亮颜色 |
| `accent` | `Color` | `MochiTheme.colorScheme.primary` | 操作文字、选中对勾与 `Symbol` 行首图标颜色 |
| `destructive` | `Color` | `MochiTheme.colorScheme.error` | 警示操作文字颜色 |
| `chevron` | `Color` | `LocalMochiControlPalette.current?.listChevron`（回退为 `onSurface.copy(alpha = 0.3f)`） | 行尾导航箭头「›」颜色 |

## 间距规范

列表使用的尺寸：

| 项目 | 尺寸 |
|---|---|
| 最小行高 | `RowMinHeight` `52.dp`；大字号下按 `正文行高 + 30.dp` 同步增高 |
| 行内上下留白 | `RowVerticalPadding` `15.dp` |
| 左右边距 | `RowPadding` `16.dp`：行首图标、纯文字行文字、行尾值与控件距卡片边 `16dp` |
| 「设置」式图标块 | `LeadingSize` `28.dp`、`LeadingCorner` `6.25.dp`（边长的 `22.37%`）、`LeadingGap` `15.dp` |
| 无底块符号图标 | `leadingStyle = MochiListLeadingStyle.Symbol`；`SymbolWidth` `24.dp`（随字号缩放）、`SymbolGap` `16.dp` |
| 标题到副标题 | `SupportingTextGap` 默认 `4.dp`，局部紧凑列表可通过 `CompositionLocalProvider(LocalMochiListSupportingTextGap provides 2.dp)` 调整 |
| 正文到行尾附件 | 最小 `16dp`；多个行尾元素之间（如值与「›」）相距 `8dp` |
| 分组卡片圆角 | `SectionCorner` `26.dp` |
| 分组节奏 | `SectionSpacing` `28.dp`、`HeaderGap` `10.dp`、`FooterGap` `8.dp` |
| 字阶 | `body`（`17/22sp`）、`subhead`（`15/20sp`）、`navTitle`（`17sp` Semibold）、`footnote`（`13sp`） |
| 分隔线 | `0.5dp` 细线，起点对齐文字左缘，右端至卡片边缘 |

首行、中间行、末行与单行卡片共用同一套高度规则，卡片不对标准首末行额外追加上下留白；同样式、相同行数的行高严格相等。行首图标块、符号图标、文字块（标题与副标题/状态作为整体）及行尾控件都在整行内垂直居中。

文字换行、系统字号变大或控件较高时，行会自动变高，不会裁切文字。
