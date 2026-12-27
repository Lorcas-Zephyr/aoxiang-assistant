# MochiLogView

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/log-view.md)

显示构建输出、诊断信息等只读日志，新内容到来时可以自动滚到底部。记录很多时也能流畅滚动，文字可以选取。

```kotlin
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiLogView

@Composable
fun BuildOutput(entries: ImmutableList<String>, follow: Boolean) {
    val state = rememberLazyListState()
    MochiLogView(lines = entries, state = state, followTail = follow)
}
```

传入新列表时默认保留阅读位置。若列表只在末尾追加，这个位置仍对应原来的记录。若会删除开头的记录，位置按索引保留。需要保留哪段历史由调用方决定。

打开 `followTail` 时立即滚到末尾。随后记录数或末条文字变化会再次滚到底部。查看旧记录时可将它设为 `false`。示例中的[日志页](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/LogViewPage.kt)保留最近 200 条校验结果。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `lines` | `ImmutableList<String>` | 必填 | 按显示顺序传入记录，可包含换行。 |
| `modifier` | `Modifier` | `Modifier` | 默认占满可用宽度。可用 `Modifier.height(400.dp)` 指定高度。 |
| `state` | `LazyListState` | `rememberLazyListState()` | 滚动位置，可由调用方控制。 |
| `followTail` | `Boolean` | `false` | 打开后跟随新记录。 |
| `textStyle` | `TextStyle` | `MochiLogViewDefaults.textStyle()` | 每条记录的字样。 |
| `colors` | `MochiLogViewColors` | `MochiLogViewDefaults.colors()` | 纯色背景与文字颜色，不使用玻璃。 |
| `shape` | `Shape` | `MochiTheme.shapes.large` | 背景与内容裁切轮廓。 |
| `contentPadding` | `PaddingValues` | `MochiLogViewDefaults.ContentPadding` | 可滚动内容的内边距。 |

## MochiLogViewDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxHeight` | `320.dp` | 未指定固定高度时的上限，适合嵌入纵向滚动页面。 |
| `ContentPadding` | `PaddingValues(16.dp)` | 四边留白。 |
| `textStyle()` | `MochiTheme.textStyles.bodySmall.copy(fontFamily = FontFamily.Monospace)` | 保留主题字号和行高。 |
| `colors(container, content)` | `MochiLogViewColors` | 默认 `container = MochiDefaults.groupedContainer()`、`content = MochiTheme.colorScheme.onSurface`。 |
