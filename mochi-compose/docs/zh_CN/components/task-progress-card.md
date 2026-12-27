# MochiTaskProgressCard

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/task-progress-card.md)

显示一个正在进行的任务，例如下载、导出或同步，包含名称、状态、进度和取消按钮。只需要一条进度时用[进度条](refresh.md)。

任务由应用执行，并更新这里的数据。不知道总量时，`progress` 传 `null`。[加载与进度页](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/LoadingPage.kt)演示了取消和重新发送。

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiTaskProgressCard
import ui.feice.mochi.basic.Text

@Composable
fun ExportTask(name: String, progress: Float?, onCancel: () -> Unit) {
    MochiTaskProgressCard(name, progress, status = "正在导出音频") {
        MochiButton(onClick = onCancel) { Text("取消") }
    }
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 任务或文件名。 |
| `progress` | `Float?` | 必填 | `null` 表示总量未知。其他值限制在 0 到 1，`NaN` 视为零。 |
| `modifier` | `Modifier` | `Modifier` | 默认占满可用宽度。 |
| `status` | `String?` | `null` | 当前步骤。空白时隐藏。 |
| `rate` | `String?` | `null` | 带单位的速率。空白时隐藏。 |
| `colors` | `MochiTaskProgressCardColors` | `MochiTaskProgressCardDefaults.colors()` | 实色背景、标题、次要文字、进度与轨道颜色。 |
| `action` | `@Composable () -> Unit` | `{}` | 行尾操作。由按钮设置启用状态和无障碍名称。 |

## MochiTaskProgressCardDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Padding` | `16.dp` | 四周内边距，跟随 `MochiDefaults.PageHorizontalPadding`。 |
| `Spacing` | `12.dp` | 主行、行尾操作和进度区之间的间距。 |
| `DetailSpacing` | `4.dp` | 任务名下各行的间距。 |
| `colors(container, title, detail, progress, track)` | `MochiTaskProgressCardColors` | 卡片底色、标题、说明、进度和进度条底色，默认来自主题 |
