# MochiDateRangeField

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/date-range-field.md)

A small button that shows a range of dates. Tap it to open a calendar, then pick the start and the end. Good for check-in and check-out, time off and trips, usually at the end of a list row.

To pick a single day, use [`MochiDateField`](picker.md#in-forms). To keep the calendar on screen, use the [calendar](calendar.md).

## Basic usage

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
            title = "Stay",
            trailing = {
                MochiDateRangeField(
                    start = checkIn,
                    end = checkOut,
                    onRangeChange = { start, end ->
                        checkIn = start
                        checkOut = end
                    },
                    min = MochiDate.today(),
                    placeholder = "Select dates",
                    endPlaceholder = "Check-out",
                )
            },
        )
    }
}
```

## Picking a range

- `onRangeChange` is called only after both ends are picked. Your app never receives a range with only a start.
- With only the start picked, the button reads "Dec 24 – Check-out" and the calendar stays open. Tapping outside or going back at this point drops the new start and keeps the original dates.
- If the second date is earlier, the two dates are swapped. Tapping the same day twice picks just that day.
- The calendar stays open after both ends are picked, so the range can be picked again. Tap outside to close it, as with `MochiDateField`.

To let people remove the dates, pass `onClear`. A "Clear" button appears below the calendar:

```kotlin
MochiDateRangeField(
    start = start,
    end = end,
    onRangeChange = { from, to ->
        start = from
        end = to
    },
    placeholder = "Select dates",
    onClear = {
        start = null
        end = null
    },
)
```

## Displayed text

By default the text follows the system language and leaves out repeated parts. Assuming the current year is 2026:

| Dates | Chinese | English (US) |
|---|---|---|
| Same month | 12月24日 – 12月28日 | Dec 24 – 28 |
| Into next year | 12月30日 – 2027年1月3日 | Dec 30 – Jan 3, 2027 |
| Both next year | 2027年1月3日 – 1月8日 | Jan 3 – 8, 2027 |
| One day | 12月24日 | Dec 24 |

When space is tight the whole text shrinks, down to 80%, before its end is cut off. If the row title is long, limit the button with `Modifier.widthIn(max = …)`.

Use `format` for your own format. If the two ends are joined with `" – "`, only the end that changes is animated while picking. With any other separator the whole text changes together.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `start` | `MochiDate?` | Required | Current start. If either `start` or `end` is `null`, nothing is selected. |
| `end` | `MochiDate?` | Required | Current end, included in the range. |
| `onRangeChange` | `(start: MochiDate, end: MochiDate) -> Unit` | Required | Called after both ends are picked. The start is never later than the end. |
| `modifier` | `Modifier` | `Modifier` | Applied to the button. |
| `enabled` | `Boolean` | `true` | Whether the button can be tapped. |
| `min` | `MochiDate` | `MochiDate(1900, 1, 1)` | Earliest selectable date. |
| `max` | `MochiDate` | `MochiDate(2100, 12, 31)` | Latest selectable date. |
| `placeholder` | `String` | `"–"` | Text shown when nothing is selected. |
| `endPlaceholder` | `String` | `"…"` | Text shown in place of the end while only the start is picked. |
| `onClear` | `(() -> Unit)?` | `null` | Called when "Clear" is tapped. When `null`, "Clear" is not shown. |
| `format` | `(MochiDate, MochiDate) -> String` | `MochiDateRangeFieldDefaults.formatter()` | Turns the two ends into text. Return a single date when they are equal. |
| `colors` | `MochiDateFieldColors` | `MochiDateFieldDefaults.colors()` | Button colors, shared with `MochiDateField`. |

## MochiDateRangeFieldDefaults

| Name | Value | Description |
|---|---|---|
| `formatter()` | `(MochiDate, MochiDate) -> String` | Shows a range in the system language, leaving out the current year and repeated parts. |
