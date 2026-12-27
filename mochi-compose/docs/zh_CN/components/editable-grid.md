# MochiEditableGrid

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/editable-grid.md)

可以长按拖动排序的卡片网格，适合快捷操作、小工具这类数量不多的内容。卡片还可以占用多列，拖动底部的手柄或点击它来调整宽度。

- 拖动时只显示预览，松手后才通知应用更新数据。
- 空间不够时，卡片会暂时变窄，应用保存的列数不变。
- 所有卡片会一次创建，数据很多时请用懒加载网格。
- 放在可以滚动的页面里时，传入它的滚动状态，拖到屏幕边缘就会自动滚动。
- 读屏用户可以用操作菜单移动卡片和调整宽度。

[工具整理页](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/EditableGridPage.kt)演示了如何保存顺序和宽度。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiEditableGrid

@Composable
fun ToolGrid() {
    val scroll = rememberScrollState()
    var tools by rememberSaveable { mutableStateOf(arrayOf("日历", "时钟", "文件")) }
    var widths by rememberSaveable { mutableStateOf(mapOf("日历" to 2)) }
    Column(Modifier.verticalScroll(scroll)) {
        MochiEditableGrid(
            items = tools.toList().toImmutableList(),
            key = { it },
            onMove = { from, to ->
                tools = tools.toMutableList().apply { add(to, removeAt(from)) }.toTypedArray()
            },
            span = { widths[it] ?: 1 },
            onSpanChange = { tool, count -> widths = widths + (tool to count) },
            scrollState = scroll,
        ) { tool, _ ->
            Text(tool)
        }
    }
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<T>` | 必填 | 当前顺序的卡片数据。 |
| `key` | `(T) -> Any` | 必填 | 唯一且稳定的键，不能用当前下标。 |
| `onMove` | `(Int, Int) -> Unit` | 必填 | 原下标、目标下标，均从 0 开始。调用方更新顺序。 |
| `modifier` | `Modifier` | `Modifier` | 作用于网格整体。 |
| `editing` | `Boolean` | `true` | 是否允许排序和调整跨度。 |
| `span` | `(T) -> Int` | `{ 1 }` | 期望列数，须为正整数。 |
| `onSpanChange` | `((T, Int) -> Unit)?` | `null` | 接收卡片和新的列数。省略时不显示手柄。 |
| `onItemClick` | `((T) -> Unit)?` | `null` | 短按卡片的操作。 |
| `scrollState` | `ScrollableState?` | `null` | 外层滚动状态，省略时关闭自动滚动。 |
| `minColumnWidth` | `Dp` | `MochiEditableGridDefaults.MinColumnWidth` | 最小列宽，至少 44dp。空间更窄时仅显示一列。 |
| `rowHeight` | `Dp` | `MochiEditableGridDefaults.RowHeight` | 行高，至少 44dp。 |
| `spacing` | `Dp` | `MochiEditableGridDefaults.Spacing` | 非负行列间距。 |
| `actionLabels` | `MochiGridActionLabels` | `MochiEditableGridDefaults.actionLabels()` | 辅助功能操作文案 `MochiGridActionLabels(earlier, later, wider, narrower)`，依次对应向前、向后、加宽和缩窄。 |
| `content` | `@Composable BoxScope.(T, Int) -> Unit` | 必填 | 接收卡片数据和实际列数。网格已绘制 `groupedContainer()` 实色卡片背景（`26.dp` 圆角）。 |

## MochiEditableGridDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `MinColumnWidth` | `136.dp` | 默认最小列宽。 |
| `RowHeight` | `104.dp` | 卡片高度。 |
| `Spacing` | `12.dp` | 行列间距。 |
| `ScrollEdge` | `52.dp` | 贴边自动滚动区高度。 |
| `MaxScrollSpeed` | `640.dp` | 每秒最多滚动的距离。 |
| `HandleSize` | `44.dp` | 调宽手柄的触摸区边长。 |
| `actionLabels()` | `MochiGridActionLabels` | 按系统语言选择中文、西班牙语或英语。 |
