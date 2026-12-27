# MochiMarqueeText

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/marquee-text.md)

放不下时自动滚动的单行文字，适合歌名、文件名这类不想截断的标题。放得下时保持静止。

所在的容器要限制宽度。系统减弱动态效果时，放不下的部分显示省略号。[加载与进度页](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/LoadingPage.kt)里有长文件名的例子。

```kotlin
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.content.MochiMarqueeText

@Composable
fun FileName(name: String) {
    MochiMarqueeText(name, Modifier.width(220.dp))
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 要显示的文字，换行符替换为空格。 |
| `modifier` | `Modifier` | `Modifier` | 单行文字的布局约束。 |
| `enabled` | `Boolean` | `true` | 关闭后采用单行省略。 |
| `color` | `Color` | `Color.Unspecified` | 默认沿用字样或当前前景色。 |
| `style` | `TextStyle` | `LocalTextStyle.current` | 文字样式。 |
| `iterations` | `Int` | `MochiMarqueeTextDefaults.Iterations` | 非负的往返次数，零表示静止。 |
| `velocity` | `Dp` | `MochiMarqueeTextDefaults.Velocity` | 每秒移动的距离，须为有限正值。 |
| `pauseMillis` | `Int` | `MochiMarqueeTextDefaults.PauseMillis` | 在两端各停留多久，单位为毫秒，不能为负。 |
| `fadeLength` | `Dp` | `MochiMarqueeTextDefaults.FadeLength` | 边缘渐隐长度，须为有限非负值，零关闭渐隐。 |

## MochiMarqueeTextDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Iterations` | `1` | 往返一次。 |
| `Velocity` | `30.dp` | 每秒移动距离。 |
| `PauseMillis` | `1200` | 每端的停留时长。 |
| `FadeLength` | `12.dp` | 被遮挡一侧的渐隐长度。 |
