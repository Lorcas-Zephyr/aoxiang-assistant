# 读数

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/stat.md)

一个数值，后面跟着小字单位，下面是名称，例如「24 ms」和「延迟」，或者「128」和「关注」。它直接放在页面背景上，不带卡片和图标。

- `MochiStat`：一个读数。
- `MochiStatRow`：把几个读数并排，每个一样宽，放不下时自动换行。

数值有上下限、需要看出占比时用[仪表](badge.md)。在设置列表里显示数值时用[列表行](list.md)的 `value`。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiStat
import ui.feice.mochi.basic.MochiStatRow
import ui.feice.mochi.theme.MochiDefaults

@Composable
fun ConnectionStats(latency: Int?, bitrate: String?, loss: String?) {
    MochiStatRow(Modifier.padding(horizontal = MochiDefaults.PageHorizontalPadding)) {
        MochiStat(value = latency?.toString(), label = "延迟", unit = "ms")
        MochiStat(value = bitrate, label = "码率", unit = "Mbps")
        MochiStat(value = loss, label = "丢包", unit = "%")
    }
}
```

还没有数据时把 `value` 传 `null`，数值的位置会显示一条短横线。

### 可以点击的读数

需要点进去时传 `onClick`，例如打开关注列表。整格都能点。

```kotlin
MochiStatRow {
    MochiStat(value = "128", label = "关注", onClick = { openFollowing() })
    MochiStat(value = "1.2", label = "粉丝", unit = "万", onClick = { openFollowers() })
}
```

### 页面上的主要读数

只有一个数最重要时单独放一个 `MochiStat`，换成更大的字。单位会跟着变大。

```kotlin
MochiStat(
    value = "24",
    label = "延迟",
    unit = "ms",
    valueStyle = MochiTheme.textStyles.displayMedium,
)
```

## 参数

### MochiStat

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `String?` | 必填 | 已经格式化好的数值。`null` 显示短横线 |
| `label` | `String` | 必填 | 数值下面的名称 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `unit` | `String?` | `null` | 数值后面的小字单位，不需要自己加空格 |
| `onClick` | `(() -> Unit)?` | `null` | 点击时调用。`null` 时不可点击 |
| `valueStyle` | `TextStyle` | `headlineSmall`，`SemiBold` | 数值的文字样式 |
| `horizontalAlignment` | `Alignment.Horizontal` | `Alignment.Start` | 数值和名称在自身宽度内如何对齐 |

### MochiStatRow

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `content` | `@Composable () -> Unit` | 必填 | 要并排的读数，每个直接子项占一格 |

## 行为

- 数值变化时逐位滚动，每个数字一样宽。位数增减时单位平滑移动。系统关闭动画时直接更新。
- `MochiStatRow` 占满可用宽度，自己没有左右边距。最宽的读数能单行放下时才并排，否则换行，并让各行数量尽量接近。
- 数值从不省略。单独一格也放不下时，数值和单位一起缩小。
- 读屏把一个读数念成一句，例如「延迟 24 ms」。可点击的读数会念作按钮。
- 从右到左的语言里，第一个读数在最右边，数字仍从左往右读。

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| 单位字号 | 数值的一半 | 不小于名称的字号 |
| 列间距 | `16.dp` | 两个读数之间 |
| 行间距 | `20.dp` | 换行后两行之间 |
| 最小点击区域 | `44.dp` | 只用于可点击的读数 |
