# MochiLoadingButton

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/loading-button.md)

点击后会显示转圈的按钮，适合登录、发送验证码这类要等一会儿的操作。加载时不能重复点击，完成后恢复原样。

立即完成的操作用[普通按钮](button.md)。需要显示下载进度时用 `MochiDownloadButton`。

## 基本用法

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiLoadingButton

@Composable
fun SendCodeButton(sendCode: suspend () -> Unit) {
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    MochiLoadingButton(
        onClick = {
            sending = true
            scope.launch {
                try {
                    sendCode()
                } finally {
                    sending = false
                }
            }
        },
        text = "获取验证码",
        loading = sending,
        loadingText = "正在发送",
    )
}
```

`loading` 由你保存。在 `onClick` 里立刻设为 `true`，成功或失败后都要设回 `false`。

## 只显示转圈

不传 `loadingText` 时，加载期间只显示转圈。读屏仍会念出 `text`。

```kotlin
MochiLoadingButton(
    onClick = { confirm() },
    text = "确认登录",
    loading = submitting,
    modifier = Modifier.fillMaxWidth(),
)
```

## 说明

- **宽度**：按钮始终按 `text` 和加载内容中较宽的一个留出位置，切换时宽度不变。`loadingText` 比 `text` 长很多时，平时的按钮也会偏宽。
- **很快完成时**：约 0.15 秒内完成就不显示转圈。转圈显示后至少停留约半秒，收起后才能再次点击，不会一闪而过。
- **加载文字**：`loadingText` 请一直传同一段文字，不要随 `loading` 改成 `null`，收起时才能平滑过渡。
- **颜色**：加载时底色不变，转圈与文字同色。
- **禁用**：`enabled = false` 才会变灰。不要写成 `enabled = !loading`，否则加载时也会变灰。
- **读屏**：加载时念出按钮名称和正在进行的状态。传了 `loadingText` 时，状态念的是这段文字。
- **减弱动态效果**：文字和转圈直接切换，转圈静止显示。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击时调用，加载时不会调用。 |
| `text` | `String` | 必填 | 按钮上的文字，也是读屏名称。 |
| `loading` | `Boolean` | 必填 | 是否正在加载。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整个按钮。 |
| `enabled` | `Boolean` | `true` | 是否可以点击。 |
| `loadingText` | `String?` | `null` | 加载时显示在转圈旁边的文字。 |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | 按钮样式，与 `MochiButton` 相同。 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | 按钮的颜色。 |
| `minHeight` | `Dp` | `MochiButtonDefaults.Height` | 最小高度，默认 `48.dp`。 |
