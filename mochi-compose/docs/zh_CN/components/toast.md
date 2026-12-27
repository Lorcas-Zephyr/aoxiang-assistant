# 顶部提示与横幅通知

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/toast.md)

从屏幕顶部出现、几秒后自动消失，不影响用户继续操作。

- `MochiToastHost` 短提示：反馈操作结果，例如「已保存」，也可以带撤销按钮。
- `MochiNotificationHost` 通知：显示新消息等内容，包含图标、标题和正文。

需要用户做决定时，用[对话框](dialog.md)。

## 基本用法

### 横幅通知

```kotlin
import ui.feice.mochi.basic.MochiNotificationHost
import ui.feice.mochi.basic.rememberMochiNotificationState
import ui.feice.mochi.icons.MochiLucideIcon

val notification = rememberMochiNotificationState()

MochiNotificationHost(state = notification)

notification.show(
    title = "更新提醒",
    subtitle = "Brian Tran 乐队巡演",
    message = "检测到当前页面有内容更新。",
    time = "刚刚",
    icon = { MochiLucideIcon("bell") },
    onClick = { openDetailPage() },
)
```

### 胶囊提示

```kotlin
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.icons.MochiLucideIcon

val toast = rememberMochiToastState()

MochiToastHost(state = toast)

toast.show(
    title = "已拷贝",
    icon = { tint -> MochiLucideIcon("circle-check", tint = tint) },
)
```

### 撤销上一次操作

先更新应用数据，再调用 `showUndo`。下面用收藏状态示例。点击胶囊会恢复收藏，超时、上滑或替换提示会保留取消收藏后的状态。

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiToastState

@Composable
fun FavoritePhoto() {
    val toast = rememberMochiToastState()
    var favorite by rememberSaveable { mutableStateOf(true) }
    MochiButton(
        onClick = {
            favorite = !favorite
            if (favorite) {
                toast.show("已收藏")
            } else {
                toast.showUndo("已取消收藏", actionLabel = "撤销") {
                    favorite = true
                    toast.show("已收藏")
                }
            }
        },
    ) { Text(if (favorite) "取消收藏" else "添加到收藏") }
    MochiToastHost(toast)
}
```

`showUndo(title, actionLabel, durationMillis, onUndo)` 立即替换当前提示。传入简短的本地化操作名，整条胶囊共用一个点击目标。辅助功能还可单独关闭提示。回调里可以调用 `show` 显示操作结果。

倒计时从入场结束开始。左侧[进度环](refresh.md)和自动关闭共用计时器，按住时一起暂停。松手后至少保留 `800ms`，剩余弧长在这段时间内走完。应用负责保留可恢复的数据。提示及其回调只在当前状态实例中有效。

### 依次显示

`enqueue` 和 `show` 的参数、默认值相同。在与宿主同生命周期的界面协程中调用 `enqueue`，它会等待前面的提示结束。自己的提示关闭或被替换后，调用返回 `Unit`。取消协程会从队列移除对应提示，已经显示的会立即收起。

```kotlin
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

val scope = rememberCoroutineScope()

// 在下载完成的回调里调用
scope.launch { toast.enqueue("地图已下载") }
scope.launch { toast.enqueue("离线词典已下载") }
```

`dismiss()` 只结束当前提示。`show` 和 `showUndo` 会立即替换当前提示，队列里的其他消息继续等待。每个状态只接一个 `MochiToastHost`。

## 参数与默认值

### `MochiNotificationHost`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiNotificationState` | 必填 | 横幅通知状态控制器，由 `rememberMochiNotificationState()` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层外框容器的修饰符。 |
| `colors` | `MochiNotificationColors` | `MochiNotificationDefaults.colors()` | 纯色模式背景、文本与按压高光配色；液态玻璃模式下使用默认配色时自动切换为 `MochiGlassContent` 令牌。 |
| `topMargin` | `Dp` | `MochiNotificationDefaults.TopMargin` | 稳态下横幅距状态栏下沿的距离。 |

`MochiNotificationState` 成员（`show(...)`、`isVisible`、`dismiss()`）：

| 成员 / 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `isVisible` | `Boolean` | 只读属性 | 当前是否有横幅通知请求显示。 |
| `dismiss()` | `Unit` | 方法 | 收起当前显示的横幅通知。 |
| `title` | `String` | 必填（`show`） | 首行左侧加粗主标题（`subhead` Semibold，单行）。 |
| `subtitle` | `String?` | `null`（`show`） | 第二行可选加粗副标题（`subhead` Semibold，单行）。 |
| `message` | `String?` | `null`（`show`） | 底行可选常规正文说明（`subhead` Normal，最多两行）。 |
| `time` | `String?` | `null`（`show`） | 首行右侧基线对齐的时间戳文本（`footnote`，如 `"now"`）。 |
| `icon` | `(@Composable () -> Unit)?` | `null`（`show`） | 左侧垂直居中的 `38.dp` 应用图标插槽。 |
| `durationMillis` | `Long` | `2800L`（`show`） | 自动收起前的停留时长（毫秒）；按住期间暂停计时，松手后至少保留 `800ms`。 |
| `onClick` | `(() -> Unit)?` | `null`（`show`） | 轻点横幅时执行的回调，执行后收起；为 `null` 时轻点仅收起。 |

`MochiNotificationDefaults` 常量与 `colors(...)`：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxWidth` | `400.dp` | 横幅最大宽度。 |
| `HorizontalMargin` | `12.dp` | 横幅距屏幕左右边缘留白。 |
| `TopMargin` | `8.dp` | 稳态下横幅距状态栏下沿留白。 |
| `CornerRadius` | `24.dp` | 圆角半径。 |
| `IconSize` | `38.dp` | 左侧应用图标标准尺寸。 |
| `colors(container, title, message, time, glow)` | `MochiNotificationColors` | 纯色模式横幅配色（浅色 `surfaceContainerLowest` / 深色 `surfaceContainerHigh`、`onSurface`、`88%` 不透明度 `onSurface`、`onSurfaceVariant` 与按压高光）。 |

### `MochiToastHost`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiToastState` | 必填 | 胶囊提示状态控制器，由 `rememberMochiToastState()` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层外框容器的修饰符。 |
| `colors` | `MochiToastColors` | `MochiToastDefaults.colors()` | 纯色模式胶囊背景、主副文本与按压高光配色；液态玻璃模式下使用默认配色时自动切换为 `MochiGlassContent` 令牌。 |

`MochiToastState` 方法（`show(...)`、`enqueue(...)`、`showUndo(...)`、`dismiss()`）：

| 方法 / 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `dismiss()` | `Unit` | 方法 | 收起当前提示并轮到下一条排队消息。 |
| `title` | `String` | 必填（`show` / `enqueue` / `showUndo`） | 单行主标题文本（`labelLarge` Semibold）。 |
| `subtitle` | `String?` | `null`（`show` / `enqueue`） | 单行副标题文本（`bodySmall`）。 |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null`（`show` / `enqueue`） | 左侧同心正方形图标插槽，回调传入当前内容前景色 `tint`。 |
| `actionLabel` | `String` | 必填（`showUndo`） | 撤销胶囊尾部显示的非空白本地化操作名。 |
| `durationMillis` | `Long` | `2200L`（`show` / `enqueue`），`5000L`（`showUndo`） | 自动收起前的停留时长（毫秒，`showUndo` 须为正数）；按住期间暂停计时，松手后至少保留 `800ms`。 |
| `onClick` / `onUndo` | `(() -> Unit)?` / `() -> Unit` | `null`（`show` / `enqueue`），必填（`showUndo`） | 轻点胶囊执行的回调（`onUndo` 仅在点按胶囊时触发，超时、上滑或被替换时不触发）。 |

`MochiToastDefaults` 几何常量与 `colors(...)`：

| 名称 | 值 | 说明 |
|---|---|---|
| `IslandWidth` | `120.dp` | 兼容保留的紧凑胶囊参考宽度（展开后最大宽度为 `360.dp`）。 |
| `IslandHeight` | `36.dp` | 兼容保留的紧凑胶囊参考高度。 |
| `colors(container, content, secondary, glow)` | `MochiToastColors` | 纯色模式胶囊配色（`inverseSurface`、对比度提亮至 `>= 12:1` 的 `inverseOnSurface`、`86%` 不透明度 `content` 与 `22%` 不透明度 `Color.White`）。 |

`MochiUndoToastDefaults` 用于 `showUndo`。操作名不能为空白，停留时长须为正数。

| 名称 | 值 | 说明 |
|---|---|---|
| `DurationMillis` | `5000L` | 可撤销时长，单位为毫秒。 |
| `RingSize` | `28.dp` | 倒计时圆环直径。 |
| `RingStrokeWidth` | `3.dp` | 倒计时圆环线宽。 |
| `ActionSpacing` | `16.dp` | 提示正文和操作名的间距。 |

## 动效、原地替换与手势

- **原地内容替换**：显示状态下调用 `show(...)` 时，外层边界原地变形至新内容尺寸，内部标题通过 `MochiBlurText`、其余图文插槽通过 `MochiBlurCrossfade` 过渡。
- 按住时不会自动消失，向上滑动可以提前关闭。
