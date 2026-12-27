# 对话框

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/dialog.md)

在屏幕中间弹出，请用户确认操作、了解重要信息或输入一小段内容。

- 从按钮旁边弹出、点外面就能取消的确认，用 [`MochiConfirmationDialog`](popover.md)。
- 只反馈结果、不需要用户处理的，用[短提示](toast.md)。
- 内容较多或有多个步骤的，用[底部面板](sheet.md)。

正文过长时可以滚动，按钮固定在底部。键盘弹出时，对话框会自动移到键盘上方。

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole

var show by remember { mutableStateOf(false) }

MochiDialog(
    visible = show,
    onDismissRequest = { show = false },
    title = "删除这条笔记？",
    message = "删除后无法恢复。",
    actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel),
        MochiDialogAction("删除", MochiDialogActionRole.Destructive) { delete() },
    ),
)
```

需要展示顶部警示图标时，将 `ui.feice.mochi.icons.MochiLucideIcon` 传入 `icon` 插槽。卡片放大落位时，图标会逐笔描绘出场，调用方不用写动画代码：

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

MochiDialog(
    visible = show,
    onDismissRequest = { show = false },
    title = "启用液态玻璃？",
    message = "开启后每一帧会执行实时折射与模糊渲染，耗电量更高。",
    icon = { MochiLucideIcon("triangle-exclamation-point", tint = MochiTheme.colorScheme.error, size = 44.dp) },
    actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel),
        MochiDialogAction("启用", MochiDialogActionRole.Primary) { enableGlass() },
    ),
)
```

仅需用户知情同意的设置（如功耗、流量提醒）使用常规点按确认；`holdToConfirm = true` 留给不可撤销的高危操作或要求读完才能关闭的强提醒。

## 分清是怎么关掉的

`onDismissRequest` 在按按钮、点外面和返回时都会调用。要分开处理时，改用 `onDismiss`，它会告诉你关闭原因：

<!-- snippet: dialog-dismiss -->
```kotlin
var asking by remember { mutableStateOf(true) }

MochiDialog(
    visible = asking,
    title = "保存这篇草稿？",
    actions = persistentListOf(
        MochiDialogAction("不保存", MochiDialogActionRole.Destructive) { discard() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary) { save() },
    ),
    onDismiss = { reason ->
        asking = false
        if (reason != MochiDialogDismissReason.Action) keepEditing()
    },
    dismissOnOutsideTap = true,
)
```

| `MochiDialogDismissReason` | 什么时候 |
|---|---|
| `Action` | 按了任意按钮，包括取消。按钮的 `onClick` 已经先执行 |
| `OutsideTap` | 点了对话框外面，需要 `dismissOnOutsideTap = true` |
| `Back` | 按了返回键，或完成了返回手势 |

每次关闭只通知一次，开始关闭后再按按钮不会执行。`onDismiss` 的重载没有 `onDismissRequest`，其他参数相同。两种情况处理一样时，继续用 `onDismissRequest`。

## 参数与默认值

### `MochiDialog`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `visible` | `Boolean` | 必填 | 是否显示对话框。 |
| `onDismissRequest` | `() -> Unit` | 必填 | 请求关闭回调（按钮 `onClick` 执行完毕后、系统返回提交后，或开启 `dismissOnOutsideTap` 点外部后调用）。 |
| `onDismiss` | `(MochiDialogDismissReason) -> Unit` | 必填 | 只在另一个重载里，代替 `onDismissRequest`，参数是关闭原因。 |
| `title` | `String` | 必填 | 靠左对齐的粗体标题（`17.sp` Semibold，即 `MochiTheme.textStyles.navTitle`；传空字符串时不渲染）。 |
| `actions` | `ImmutableList<MochiDialogAction>` | 必填 | 底部操作按钮列表（使用 `persistentListOf(...)` 构建）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于对话框卡片容器的修饰符。 |
| `message` | `String?` | `null` | 靠左对齐的说明正文（`15.sp`，行高 `20.sp`），与标题和自定义内容一起滚动。 |
| `icon` | `(@Composable () -> Unit)?` | `null` | 图标默认放在标题上方。窗口高度不足 `480.dp` 且图标宽度不超过正文宽度的三分之一时，图标与文字并排。弹出时 `LocalMochiIconDraw` 驱动 `MochiLucideIcon` 逐笔描绘。 |
| `dismissOnOutsideTap` | `Boolean` | `false` | 点击卡片外部遮罩区域是否触发 `onDismissRequest`（与 iOS 警告框一致默认关闭）。 |
| `dismissOnBack` | `Boolean` | `true` | 系统返回键与预测性返回手势是否允许关闭对话框；设为 `false` 时返回手势仅让卡片轻微缩小并在松手后弹回。 |
| `colors` | `MochiDialogColors` | `MochiDialogDefaults.colors()` | 卡片、背景压暗与各角色按钮配色。 |
| `content` | `(@Composable ColumnScope.() -> Unit)?` | `null` | 放在正文和按钮之间的自定义内容 |

### `MochiDialogAction` 与 `MochiDialogActionRole`

`MochiDialogAction` 构造参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `label` | `String` | 必填 | 按钮文本（单行 `17.sp` Semibold）。 |
| `role` | `MochiDialogActionRole` | `MochiDialogActionRole.Default` | 按钮语义角色，决定配色与排列位置。 |
| `enabled` | `Boolean` | `true` | 是否启用交互。 |
| `holdToConfirm` | `Boolean` | `false` | 是否要求按住读条填满后才确认（内部渲染 [`MochiHoldButton`](toolbar.md)，不参与滑选）。 |
| `onClick` | `() -> Unit` | `{}` | 确认时先执行此回调，随后调用 `onDismissRequest`。 |

`MochiDialogActionRole` 枚举值与按钮排列规则：

| 名称 | 值 / 外观 | 说明 |
|---|---|---|
| `Default` | 灰色胶囊、常规字色 | 普通次要操作。 |
| `Primary` | 主色胶囊、反白字色 | 首选操作；启用控件玻璃时（非长按按钮）自动渲染为染色液态玻璃胶囊（`MochiButtonStyle.ProminentGlass`）。 |
| `Cancel` | 灰色胶囊、常规字色 | 取消操作；无论传入列表顺序如何，双按钮并排时固定排在左侧，单按钮或三个及以上竖排时固定排在最底部。 |
| `Destructive` | 灰色胶囊、`error` 红字 | 删除、重置等危险操作。 |

### `MochiDialogDefaults`

几何常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxWidth` | `320.dp` | 对话框卡片最大宽度（左右距窗口边缘至少留白 `36.dp`）。 |
| `ButtonInset` | `14.dp` | 按钮区域距卡片左、右、底边的内缩距离（距上方正文区 `20.dp`，按钮间距 `8.dp`）。 |
| `ButtonHeight` | `48.dp` | 胶囊按钮高度；卡片圆角为 `ButtonHeight / 2 + ButtonInset = 38.dp`，通过 `MochiConcentricContainer` 保证按钮与卡片圆角同心。 |

`MochiDialogDefaults.colors(...)` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerHigh` | 纯色模式下的卡片底色。 |
| `title` | `Color` | `MochiTheme.colorScheme.onSurface` | 标题文字颜色。 |
| `message` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 说明正文颜色。 |
| `scrim` | `Color` | `MochiDefaults.scrim()` | 背景压暗遮罩颜色（浅色 `30%` 黑、深色 `50%` 黑，与底部面板和上下文菜单一致）。 |
| `button` | `Color` | 浅色 `surfaceContainerHigh` / 深色 `surfaceContainerHighest` | `Default`、`Cancel`、`Destructive` 按钮背景色。 |
| `buttonContent` | `Color` | `MochiTheme.colorScheme.onSurface` | `Default` 与 `Cancel` 按钮文字颜色。 |
| `primary` | `Color` | `MochiTheme.colorScheme.primary` | `Primary` 按钮背景色。 |
| `onPrimary` | `Color` | `MochiTheme.colorScheme.onPrimary` | `Primary` 按钮文字颜色。 |
| `destructive` | `Color` | `MochiTheme.colorScheme.error` | `Destructive` 按钮文字颜色。 |

## 可滚动长内容与自定义插槽

### `MochiDialogScrollContent`

当对话框内需要放置长更新日志、协议条款或多行选项列表时，在 `content` 插槽中使用 `MochiDialogScrollContent`：

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

MochiDialog(
    visible = show,
    onDismissRequest = { show = false },
    title = "选择导出格式",
    actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel),
        MochiDialogAction("导出", MochiDialogActionRole.Primary) { export(selected) },
    ),
) {
    MochiDialogScrollContent {
        MochiListCard {
            formats.forEachIndexed { index, name ->
                MochiListRow(
                    title = name,
                    checked = index == selected,
                    onClick = { selected = index },
                )
            }
        }
    }
}
```

- **长内容**：默认最高 `380.dp`，超出后可以滚动，上下边缘会变淡，提示还有更多内容。

`MochiDialogScrollContent` 参数与默认值：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 作用于可滚动容器列的修饰符。 |
| `maxHeight` | `Dp` | `MochiDialogScrollContentDefaults.MaxHeight`（`380.dp`） | 滚动区域的最大高度上限，超出后启用竖向滚动与渐隐遮罩。 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 可滚动的自定义内容。 |

`MochiDialogScrollContentDefaults`：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxHeight` | `380.dp` | 启用竖向滚动与边缘渐隐前的默认可视区域最大高度。 |

### 输入框与复选项

- **文字输入**：在 `content` 里放 `MochiDialogTextField`，见[文字输入](textfield.md)。对话框会自动避开键盘，关闭时收起键盘。
- **复选行（如「不再提示」）**：在 `content` 中放置整行挂有 `Modifier.toggleable(...)` 的行容器，行首放入 `MochiCheckbox(checked = checked, onCheckedChange = null)` 仅负责状态展示。

## 交互、动效与材质

### 按下与滑选

- **滑动选择**：按住一个按钮后可以直接滑到另一个按钮再松手，滑出按钮区域松手则取消。设置了 `holdToConfirm` 的按钮不参与。
- **长按确认（`holdToConfirm`）**：设为 `true` 的按钮独立处理长按手势，按住期间进度层沿阅读方向填满后才执行 `onClick` 并关闭对话框，中途松手则回退，不参与跨按钮滑选。

### 预测性返回与关闭控制

- 从屏幕左边缘拖动系统返回手势期间，卡片以中心为原点随进度缩小（最低至 `0.9×`）、朝手势滑动方向平移最多 `12.dp`，同时背景压暗最高减轻 `40%`；从右边缘发起的返回手势（`BackEventCompat.EDGE_RIGHT`）跳过跟手缩小预览，松手提交时仍按 `dismissOnBack` 执行关闭。
- `dismissOnBack = true` 时松手触发 `onDismissRequest`，滑回则按控制弹簧（`MochiMotionTokens.Control`）复位；`dismissOnBack = false` 时松手同样弹回而不关闭，适合搭配 `holdToConfirm = true` 确保重要提示被完整阅读。

### 液态玻璃与纯色回退

- 主题启用 `MochiTheme.materials.alertGlass` 时，卡片使用厚实液态玻璃（`GlassRole.Alert`，固定跟随当前主题明暗 `adaptive = false`）；开合动画运行期间自动切换至运动渲染档（`GlassMotionWhile`），停稳后以全分辨率重绘一次。
- 使用默认颜色时，玻璃对话框里的文字和按钮会自动换成清晰的颜色。自己传入 `colors` 时不会调整。
