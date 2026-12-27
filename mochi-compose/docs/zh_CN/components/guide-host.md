# 分步引导

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/guide-host.md)

`ui.feice.mochi.navigation.MochiGuideHost` 在目标控件旁显示提示，其他区域用遮罩压暗。用户仍然操作原来的控件。应用决定何时开始、哪一步已经完成以及是否记住进度。只需说明一个按钮时，可以用[工具提示](tooltip.md)或[提示气泡](popover.md)。

## 从实际操作推进

下面的相册操作只在用户点「开始引导」后显示提示。切换照片后，提示移到收藏按钮。若操作需要等服务器确认，把切换步骤的代码放到成功回调里。

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.navigation.MochiGuideHost
import ui.feice.mochi.navigation.MochiGuideStep
import ui.feice.mochi.navigation.mochiGuideAnchor

@Composable
fun PhotoActions(next: () -> Unit, favorite: () -> Unit) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val step = when (stage) {
        1 -> MochiGuideStep("next", "查看下一张照片")
        2 -> MochiGuideStep("favorite", "收藏这张照片")
        else -> null
    }
    MochiGuideHost(step, onDismiss = { stage = 0 }, modifier = Modifier.fillMaxSize()) {
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MochiButton(
                onClick = {
                    next()
                    if (stage == 1) stage = 2
                },
                modifier = Modifier.mochiGuideAnchor("next"),
            ) { Text("下一张") }
            MochiButton(
                onClick = {
                    favorite()
                    if (stage == 2) stage = 0
                },
                modifier = Modifier.mochiGuideAnchor("favorite"),
            ) { Text("收藏") }
            MochiButton(onClick = { stage = 1 }, style = MochiButtonStyle.Text) { Text("开始引导") }
        }
    }
}
```

## 锚点和取消

把 `Modifier.mochiGuideAnchor(key)` 放在目标的点击范围上。每个宿主单独登记锚点，同一宿主里的键应唯一。列表项用数据标识作键，避免排序后指向另一项。

目标尚未排版、已被回收或完全滚出可见区域时，宿主等待目标出现，期间不拦截触摸。应用可先滚动到目标列表项。提示使用 [MochiTipCard](popover.md) 和弹出层的避让规则，优先在目标下方显示，空间不足时移到上方。长内容可以滚动。

关闭提示、轻点遮罩或按返回键会调用 `onDismiss`。把 `step` 设为 `null` 即可结束。引导只覆盖宿主内的安全绘制区。开启玻璃后，提示卡仍使用主题的实色分组底色。

## 参数

`MochiGuideHost` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `step` | `MochiGuideStep?` | 必填 | 当前引导步骤（传 `null` 收起引导）。 |
| `onDismiss` | `() -> Unit` | 必填 | 用户请求取消。 |
| `modifier` | `Modifier` | `Modifier` | 宿主范围。 |
| `tipWidth` | `Dp` | `MochiGuideDefaults.TipWidth` | 提示首选宽度，须为有限正值，默认 `300.dp`。 |
| `scrim` | `Color` | `MochiGuideDefaults.scrim()` | 目标外的遮罩色，跟随主题。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 需要标注的页面内容。 |

`MochiGuideStep` 与 `Modifier.mochiGuideAnchor` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `MochiGuideStep.anchorKey` | `String` | 必填 | 对应目标 `mochiGuideAnchor(key)` 的非空白标识（空白时抛出 `IllegalArgumentException`）。 |
| `MochiGuideStep.title` | `String` | 必填 | 非空白提示标题（空白时抛出 `IllegalArgumentException`）。 |
| `MochiGuideStep.message` | `String?` | `null` | 标题下方的可选补充说明正文。 |
| `mochiGuideAnchor(key)` | `String` | 必填 | 向最近外层 `MochiGuideHost` 登记目标边界的非空白键（空白时抛出 `IllegalArgumentException`）。 |

## MochiGuideDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `TipWidth` | `MochiPopoverDefaults.Width`（300dp） | 提示首选宽度，窄窗口会收窄。 |
| `Gap` | `12.dp` | 提示与目标之间的间隔。 |
| `scrim()` | `MochiDefaults.scrim()` | 黑色遮罩，浅色模式不透明度为 30%，深色模式为 50%。 |
