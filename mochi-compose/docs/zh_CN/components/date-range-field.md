# MochiDateRangeField

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/date-range-field.md)

显示一段日期的小按钮，点击后弹出月历，先点起点，再点终点。适合入住和离开、请假、出行，常放在列表行尾。

只选一天用 [`MochiDateField`](picker.md#表单里)，需要一直显示月历时用[日历](calendar.md)。

## 基本用法

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateRangeField

@Composable
fun StayDates() {
    var checkIn by remember { mutableStateOf<MochiDate?>(null) }
    var checkOut by remember { mutableStateOf<MochiDate?>(null) }

    MochiListSection {
        MochiListRow(
            title = "住宿",
            trailing = {
                MochiDateRangeField(
                    start = checkIn,
                    end = checkOut,
                    onRangeChange = { start, end ->
                        checkIn = start
                        checkOut = end
                    },
                    min = MochiDate.today(),
                    placeholder = "选择日期",
                    endPlaceholder = "离开",
                )
            },
        )
    }
}
```

## 选择过程

- 选好两端才会调用 `onRangeChange`，应用不会收到只有起点的结果。
- 只选了起点时，按钮显示「12月24日 – 离开」，弹层保持打开。这时点外面或返回会放弃这次选择，保留原来的日期。
- 第二次点的日期更早时，两个日期自动对调。两次点同一天表示只有这一天。
- 选好后弹层不会自动关闭，可以接着重选，点外面收起，与 `MochiDateField` 相同。

需要能去掉日期时传入 `onClear`，月历下方会出现「清除」：

```kotlin
MochiDateRangeField(
    start = start,
    end = end,
    onRangeChange = { from, to ->
        start = from
        end = to
    },
    placeholder = "选择日期",
    onClear = {
        start = null
        end = null
    },
)
```

## 显示的文字

默认按系统语言显示，省去重复的部分。下面假设今年是 2026 年：

| 日期 | 中文 | 英文（美国） |
|---|---|---|
| 同一个月 | 12月24日 – 12月28日 | Dec 24 – 28 |
| 跨到明年 | 12月30日 – 2027年1月3日 | Dec 30 – Jan 3, 2027 |
| 都在明年 | 2027年1月3日 – 1月8日 | Jan 3 – 8, 2027 |
| 只有一天 | 12月24日 | Dec 24 |

宽度不够时文字会整体缩小，最多缩到八成，仍放不下才省略末尾。列表行的标题较长时，可以用 `Modifier.widthIn(max = …)` 限制按钮宽度。

用 `format` 可以换成自己的格式。两端之间用 `" – "` 连接时，选择过程中只有变化的那一端播放过渡；用别的连接方式时整段文字一起过渡。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `start` | `MochiDate?` | 必填 | 当前起点。`start` 和 `end` 有一个为 `null` 就算还没有选择。 |
| `end` | `MochiDate?` | 必填 | 当前终点，包含这一天。 |
| `onRangeChange` | `(start: MochiDate, end: MochiDate) -> Unit` | 必填 | 选好两端后调用，起点不会晚于终点。 |
| `modifier` | `Modifier` | `Modifier` | 作用于按钮。 |
| `enabled` | `Boolean` | `true` | 是否可以点击。 |
| `min` | `MochiDate` | `MochiDate(1900, 1, 1)` | 最早可以选择的日期。 |
| `max` | `MochiDate` | `MochiDate(2100, 12, 31)` | 最晚可以选择的日期。 |
| `placeholder` | `String` | `"–"` | 还没有选择时显示的文字。 |
| `endPlaceholder` | `String` | `"…"` | 选了起点、还没选终点时，显示在终点位置的文字。 |
| `onClear` | `(() -> Unit)?` | `null` | 点「清除」时调用。为 `null` 时不显示「清除」。 |
| `format` | `(MochiDate, MochiDate) -> String` | `MochiDateRangeFieldDefaults.formatter()` | 把起点和终点转成显示的文字。两端相同时应只返回一个日期。 |
| `colors` | `MochiDateFieldColors` | `MochiDateFieldDefaults.colors()` | 按钮的颜色，与 `MochiDateField` 共用。 |

## MochiDateRangeFieldDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `formatter()` | `(MochiDate, MochiDate) -> String` | 按系统语言显示一段日期，省去今年的年份和重复的部分。 |
