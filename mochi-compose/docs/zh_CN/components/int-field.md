# MochiIntField

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/int-field.md)

输入一个整数，适合端口号、预算这类范围较大的值。范围很小时用[步进器](stepper.md)，点按钮就能调整。

- 输入过程中可以暂时清空或超出范围，此时会显示提示，但不会改变 `value`。
- 按完成或点击别处后，没有被接受的内容会恢复成当前值。
- `value` 本身超出范围时不会自动修正，需要应用先处理好。

[数量示例](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/StepperPage.kt)演示了输入杯数和超出范围时的提示。

## 基本用法

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiIntField

@Composable
fun Quantity() {
    var cups by rememberSaveable { mutableIntStateOf(3) }
    MochiIntField(
        value = cups,
        onValueChange = { cups = it },
        valueRange = 1..99,
    )
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Int` | 必填 | 当前整数。 |
| `onValueChange` | `(Int) -> Unit` | 必填 | 接收新的有效整数。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整个组件。 |
| `enabled` | `Boolean` | `true` | 是否接受输入。 |
| `valueRange` | `IntRange` | `MochiIntFieldDefaults.ValueRange` | 含上下限的非空范围。 |
| `placeholder` | `String` | `""` | 空白时显示的文字。 |
| `rangeError` | `String?` | `null` | 越界时的提示，默认格式为 `"${valueRange.first} – ${valueRange.last}"`。 |
| `supportingText` | `String?` | `null` | 输入框下方的补充信息。 |
| `selectAllOnFocus` | `Boolean` | `true` | 获得焦点时是否全选。 |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | 输入框的颜色。 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 输入区前的内容。 |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 输入区后的内容。 |

## MochiIntFieldDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `ValueRange` | `Int.MIN_VALUE..Int.MAX_VALUE` | 有符号 32 位整数。 |

## 锁屏与拨号圆形数字键盘（`MochiKeypad`）

`ui.feice.mochi.basic.MochiKeypad` 提供 3 列 × 4 行圆形数字按键（前三行为 `1`–`9`，末行依次为 `bottomStart`、`0`、`bottomEnd`），适用于锁屏 PIN 密码输入、口令校验与电话拨号盘：

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiKeypad
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
fun PasscodeKeypad(onDigit: (Int) -> Unit, onDelete: () -> Unit) {
    MochiKeypad(
        onDigit = onDigit,
        showLetters = true,
        bottomEnd = {
            MochiIconButton(onClick = onDelete) {
                MochiLucideIcon("delete", contentDescription = "删除")
            }
        },
    )
}
```

- **长按**：传入 `onDigitLongPress` 可以给按键加长按操作，例如长按 `0` 输入 `+`。
- **尺寸和颜色**：空间较窄时按键会自动缩小，字体较大时会自动变大。放在照片或深色背景上时，使用 `MochiKeypadDefaults.wallpaperColors()`。

### MochiKeypad 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onDigit` | `(Int) -> Unit` | 必填 | 按下数字键时回调 `0..9`。 |
| `modifier` | `Modifier` | `Modifier` | 作用于键盘网格的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否响应数字输入与触感；为 `false` 时数字变淡。 |
| `colors` | `MochiKeypadColors` | `MochiKeypadDefaults.colors()` | 常态圆底、按下圆底、数字与辅助字母配色（`MochiKeypadColors(container, pressedContainer, content, secondaryContent)`）。 |
| `showLetters` | `Boolean` | `true` | 是否在 `2`–`9` 数字下方显示电话字母（`ABC`..`WXYZ`），`1` 与 `0` 同步保留基线占位。 |
| `showPlus` | `Boolean` | `false` | 是否在 `0` 下方显示 `+`（国际拨号场景）。 |
| `vibrancy` | `MochiKeypadVibrancy?` | `null` | 可选的 `MochiKeypadVibrancy(backdrop, matrix, blur = 0.dp)`，对 `MochiBackdrop` 执行模糊与 `4×5` 色矩阵提亮后填入 10 个圆键。 |
| `haptics` | `Boolean` | `true` | 按下数字键时是否触发轻刻度触感。 |
| `onDigitLongPress` | `((Int) -> Unit)?` | `null` | 按住某个数字键达到系统长按时长时的回调。 |
| `bottomStart` | `(@Composable BoxScope.() -> Unit)?` | `null` | 左下角辅助插槽（注入 `colors.content` 与 `body` 字阶，最宽可伸展至 `keySize + horizontalSpacing`）。 |
| `bottomEnd` | `(@Composable BoxScope.() -> Unit)?` | `null` | 右下角辅助插槽（常放退格删除图标或文字按钮）。 |

### MochiKeypadDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `KeySize` | `78.dp` | 圆形按键默认直径。 |
| `MinKeySize` | `56.dp` | 窄容器缩放时的最小按键直径。 |
| `HorizontalSpacing` | `26.dp` | 同行按键默认水平间距。 |
| `VerticalSpacing` | `16.dp` | 上下行按键默认垂直间距。 |
| `ReleaseFadeMillis` | `420` | 松手后 `pressedContainer` 淡回的时长（毫秒）。 |
| `Letters` | `ImmutableList<String>` | 按数字 `0..9` 索引的字母表 `["", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"]`。 |
| `colors(container, pressedContainer, content, secondaryContent)` | `MochiKeypadColors` | 主题页面配色（常态圆底 `MochiDefaults.fill()`，按下为 `onSurface` 浅色 `28%` / 深色 `45%`，前景 `onSurface`）。 |
| `wallpaperColors(container, pressedContainer, content, secondaryContent)` | `MochiKeypadColors` | 锁屏与深色壁纸配色（常态 `White 20%`，按下 `White 62%`，纯白前景）。 |
