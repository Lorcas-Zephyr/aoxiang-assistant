# MochiSuggestionField

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/suggestion-field.md)

带候选列表的输入框，例如搜索历史或标签补全。获得焦点后，候选显示在输入框下方，后面的内容会往下移。

- 应用负责根据输入筛选和排序候选。
- 点击候选会把它填入输入框，传入 `onSuggestionSelect` 可以改成其他操作。
- 键盘的搜索键会把当前文字交给 `onSearch`。
- 桌面端可以用上下方向键选择、回车确认、`Esc` 收起。

[文字输入示例](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/TextInputPage.kt)演示了边输入边筛选。

## 基本用法

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSuggestionField

@Composable
fun CitySearch(cities: ImmutableList<String>, search: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    MochiSuggestionField(
        value = query,
        onValueChange = { query = it },
        suggestions = cities.filter { it.contains(query, ignoreCase = true) }.toImmutableList(),
        onSearch = search,
    )
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `String` | 必填 | 当前输入。 |
| `onValueChange` | `(String) -> Unit` | 必填 | 文字改变时回调。 |
| `suggestions` | `ImmutableList<String>` | 必填 | 按显示顺序排列的候选文本。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整个组件。 |
| `enabled` | `Boolean` | `true` | 是否接受输入。 |
| `placeholder` | `String` | `""` | 空白时显示的文字。 |
| `onSuggestionSelect` | `(String) -> Unit` | `onValueChange` | 处理一次候选选择。 |
| `onSearch` | `(String) -> Unit` | `{}` | 输入法搜索时回调。 |
| `maxHeight` | `Dp` | `MochiSuggestionFieldDefaults.MaxHeight` | 候选区高度上限，须为有限正值。 |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | 输入框的颜色。 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 输入区前的内容。 |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 输入区后的内容。 |

## MochiSuggestionFieldDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxHeight` | `MochiListDefaults.RowMinHeight * 4`（`208.dp`） | 四行单行候选的默认高度。 |
| `Gap` | `MochiListDefaults.FooterGap`（`8.dp`） | 输入框与候选列表的间距。 |
