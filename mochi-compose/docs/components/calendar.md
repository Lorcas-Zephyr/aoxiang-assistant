# Calendar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/calendar.md)

A month calendar shown directly on the page, for picking one day or a range of days. Swipe to change month, or tap the month and year in the title to jump further.

In a list row where space is limited, use [`MochiDateField`](picker.md#in-forms), which opens the calendar on tap. For dates far in the past such as birthdays, the [wheel pickers](picker.md) are faster.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.picker.MochiCalendar
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateSelection

// Single-day selection
var single by remember {
    mutableStateOf<MochiDateSelection>(MochiDateSelection.Single(MochiDate.today()))
}
MochiCalendar(
    selection = single,
    onSelectionChange = { single = it },
    min = MochiDate(2020, 1, 1),
    max = MochiDate(2030, 12, 31),
)

// Range selection: first tap sets start, second tap sets end
var range by remember {
    mutableStateOf<MochiDateSelection>(MochiDateSelection.Range(start = null, end = null))
}
MochiCalendar(
    selection = range,
    onSelectionChange = { range = it },
)
```

## Parameters

### `MochiCalendar`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selection` | `MochiDateSelection` | Required | Current selection state (`Single` or `Range`). The initial visible month anchors to the selected date (or range `start`), falling back to `MochiDate.today()` when `null`. |
| `onSelectionChange` | `(MochiDateSelection) -> Unit` | Required | Callback invoked when the user taps an in-range date. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the root column. |
| `min` | `MochiDate` | `MochiDate(1900, 1, 1)` | Minimum selectable date (inclusive); bounds backward month paging and the year wheel. |
| `max` | `MochiDate` | `MochiDate(2100, 12, 31)` | Maximum selectable date (inclusive); bounds forward month paging and the year wheel. |
| `firstDayOfWeek` | `Int` | `MochiCalendarDefaults.firstDayOfWeek()` | First column of the week using ISO numbering (`1` = Monday .. `7` = Sunday). |
| `colors` | `MochiCalendarColors` | `MochiCalendarDefaults.colors()` | Selection circle, range track, text, and navigation icon colors. |

### `MochiDateSelection`

The sealed interface `MochiDateSelection` defines two selection modes:

| Subtype | Properties | Description |
|---|---|---|
| `MochiDateSelection.Single` | `date: MochiDate?` | Picks one date; `date = null` represents an empty selection. |
| `MochiDateSelection.Range` | `start: MochiDate?`, `end: MochiDate?` | Picks a date span; the first tap emits `Range(date, null)` and a second tap on or after `start` emits `Range(start, date)`. Tapping earlier than `start` or tapping when both bounds are already set starts a new span `Range(date, null)`. |

### `MochiCalendarColors`

Constructed via `MochiCalendarDefaults.colors(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `accent` | `Color` | `MochiTheme.colorScheme.primary` | Color of the selection circle, today's date number, title chevron, and month paging arrows. |
| `onAccent` | `Color` | `MochiTheme.colorScheme.onPrimary` | Text color of day numbers inside selected circles. |
| `rangeFill` | `Color` | `primary.copy(alpha = if (isDark) 0.28f else 0.16f)` | Fill color of the week-by-week range bar connecting `start` and `end`. |
| `content` | `Color` | `MochiTheme.colorScheme.onSurface` | Text color of the month header and standard selectable days. |
| `secondaryContent` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Text color of weekday column headers; dates outside `min..max` draw at `40%` alpha of this color. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiCalendarDefaults.CellHeight` | `44.dp` | Height of a single calendar row. The body container stays fixed at `CellHeight * 7` (`308.dp`) so paging across months or toggling the wheel picker never shifts surrounding layout. |
| `MochiCalendarDefaults.SelectionSize` | `40.dp` | Diameter of the selection circle and height of the range fill bar. |
| `MochiCalendarDefaults.firstDayOfWeek()` | Locale-dependent | Resolves the locale's first day of the week (`1` for Monday in China and most of Europe, `7` for Sunday in the US, `6` for Saturday-first locales). |

## Interaction and Geometry Details

### Month paging and in-place wheel picker

Swipe or tap the arrows to change month. An arrow is disabled at the month of `min` or `max`. Tapping the month and year in the title switches to wheels, and tapping again returns to the calendar.

### Selection circle and range bar motion

The selected day is a filled circle. For a range, the first and last days are filled circles joined by a band.

### Today indicator and haptics

When unselected, today's date renders in semibold `accent` text. Out-of-bounds dates (`date !in min..max`) draw at `40%` opacity and ignore taps. Every valid date tap emits a light selection tick.
