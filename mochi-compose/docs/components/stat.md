# Stats

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/stat.md)

A value with a small unit after it and a name below, such as "24 ms" and "Latency", or "128" and "Following". It sits directly on the page background, without a card or an icon.

- `MochiStat`: one reading.
- `MochiStatRow`: several readings side by side, all the same width, wrapping when they don't fit.

When a value has a minimum and maximum, use a [gauge](badge.md). In a settings list, use the `value` of a [list row](list.md).

## Usage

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
        MochiStat(value = latency?.toString(), label = "Latency", unit = "ms")
        MochiStat(value = bitrate, label = "Bitrate", unit = "Mbps")
        MochiStat(value = loss, label = "Packet loss", unit = "%")
    }
}
```

Pass `null` as `value` while there is no data. A short dash takes its place.

### Tappable stats

Pass `onClick` when a reading opens something, such as the list of people you follow. The whole cell responds to taps.

```kotlin
MochiStatRow {
    MochiStat(value = "128", label = "Following", onClick = { openFollowing() })
    MochiStat(value = "12", label = "Followers", unit = "K", onClick = { openFollowers() })
}
```

### One main reading

When one number matters most, place a single `MochiStat` with a larger style. The unit grows with it.

```kotlin
MochiStat(
    value = "24",
    label = "Latency",
    unit = "ms",
    valueStyle = MochiTheme.textStyles.displayMedium,
)
```

## Parameters

### MochiStat

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String?` | — | The formatted value. `null` shows a short dash. |
| `label` | `String` | — | The name below the value. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `unit` | `String?` | `null` | Small unit after the value. Do not add a space yourself. |
| `onClick` | `(() -> Unit)?` | `null` | Called on tap. `null` makes it read-only. |
| `valueStyle` | `TextStyle` | `headlineSmall`, `SemiBold` | Text style of the value. |
| `horizontalAlignment` | `Alignment.Horizontal` | `Alignment.Start` | How the value and name align within their width. |

### MochiStatRow

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `content` | `@Composable () -> Unit` | — | The readings. Each direct child takes one cell. |

## Behavior

- Digits roll to the new value and all have the same width. When a digit is added or removed, the unit slides along. With reduced motion, the value updates immediately.
- `MochiStatRow` fills the available width and has no side padding of its own. Readings stay side by side while the widest one fits on a single line. Otherwise they wrap into rows of similar length.
- Values are never truncated. If one doesn't fit in a cell by itself, the value and unit shrink together.
- Screen readers read each stat as one phrase, such as "Latency 24 ms". Tappable stats are announced as buttons.
- In right-to-left languages, the first stat is on the right. Digits still read left to right.

## Defaults

| Name | Value | Description |
|---|---|---|
| Unit size | Half the value size | Never smaller than the name |
| Column spacing | `16.dp` | Between two stats |
| Row spacing | `20.dp` | Between rows after wrapping |
| Minimum tap area | `44.dp` | Tappable stats only |
