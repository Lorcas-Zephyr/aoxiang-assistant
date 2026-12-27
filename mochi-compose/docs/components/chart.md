# MochiChart

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/chart.md)

Show data on a page or in a card. Each chart has its own use:

- `MochiBarChart`: compare values across categories.
- `MochiLineChart`: see how a value changes over time.
- `MochiSectorChart`: a ring or pie showing each part of a whole.

Press or drag to read a single value. For just one value, a [gauge](badge.md) is more direct.

## Usage

```kotlin
import kotlin.math.roundToLong
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiLineChart
import ui.feice.mochi.chart.MochiSectorChart
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.theme.MochiTheme

val weeklySteps = persistentListOf(
    MochiChartPoint("Mon", 7420f),
    MochiChartPoint("Tue", 9180f),
    MochiChartPoint("Wed", 6850f),
    MochiChartPoint("Thu", 11280f),
    MochiChartPoint("Fri", 8340f),
)

// Single-series bar chart
MochiBarChart(points = weeklySteps)

// Monotone cubic smooth curve with gradient area fill
MochiLineChart(
    points = weeklySteps,
    smooth = true,
    showArea = true,
)

// Donut chart with rolling counter in the center slot
MochiSectorChart(points = weeklySteps) { selected ->
    val display = selected?.let { weeklySteps[it].value } ?: 43070f
    MochiCounterText(
        value = display.roundToLong(),
        style = MochiTheme.textStyles.titleMedium,
    )
}
```

## Interaction and geometry

- **Bar chart**: several series in one category can sit side by side (`Grouped`) or stack (`Stacked`), with an animated switch. Negative values point down.
- **Line chart**: `smooth = true` draws a curve that never goes beyond the highest and lowest values. `showArea` fills the area under the line, and `showPoints` marks the data points.
- **Sector chart**: sectors run clockwise from 12 o'clock. Set `innerRadiusRatio` to `0f` for a pie. The selected sector moves outward and the others fade.
- **Reading values**: hold briefly or drag sideways to show the value; vertical drags still scroll the page. Sectors are selected with a tap. Axis ticks are rounded automatically, and labels are thinned out when they don't fit.
- **Animation and accessibility**: charts animate when first shown and when data changes, or fade with reduced motion. Screen readers can read each data point.

## Multi-series usage

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.chart.MochiBarArrangement
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiChartSeries

val series = persistentListOf(
    MochiChartSeries(
        name = "Indoor",
        points = persistentListOf(
            MochiChartPoint("Mon", 21f),
            MochiChartPoint("Tue", 22f),
            MochiChartPoint("Wed", 20f),
        ),
    ),
    MochiChartSeries(
        name = "Outdoor",
        points = persistentListOf(
            MochiChartPoint("Mon", 16f),
            MochiChartPoint("Tue", 19f),
            MochiChartPoint("Wed", 14f),
        ),
    ),
)

MochiBarChart(
    series = series,
    arrangement = MochiBarArrangement.Grouped,
)
```

## MochiBarChart parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `points` / `series` | `ImmutableList<MochiChartPoint>` / `ImmutableList<MochiChartSeries>` | Required | Single-series point list, or multi-series list (X-axis labels read from the first series) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the chart; defaults to `200.dp` tall when height is unbounded |
| `color` | `Color` | `Color.Unspecified` | Bar color for the single-series overload; falls back to the first color in `colors.palette` |
| `arrangement` | `MochiBarArrangement` | `MochiBarArrangement.Grouped` | Multi-series bar layout: `Grouped` (side-by-side) or `Stacked` |
| `cornerRadius` | `Dp` | `MochiChartDefaults.BarCornerRadius` | Corner radius at the free end of each bar |
| `yTickCount` | `Int` | `MochiChartDefaults.YTickCount` | Target number of horizontal Y-axis grid lines |
| `xLabelStride` | `Int` | `0` | Step between visible X-axis labels; `0` computes stride automatically from label width |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | Formats values in the selection bubble and accessibility descriptions |
| `axisValueFormatter` | `(Float) -> String` | `valueFormatter` | Formats Y-axis tick labels |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | Grid, axis label, rule line, annotation bubble, and series palette colors |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior()` | Selection gesture, persistence, dim alpha, entry animation, and haptic configuration |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | Callback invoked when the selected category index changes (`null` when cleared) |

## MochiLineChart parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `points` / `series` | `ImmutableList<MochiChartPoint>` / `ImmutableList<MochiChartSeries>` | Required | Single-series point list, or multi-series list (X-axis labels read from the first series) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the chart; defaults to `200.dp` tall when height is unbounded |
| `color` | `Color` | `Color.Unspecified` | Line, area fill, and marker color for the single-series overload; falls back to the first color in `colors.palette` |
| `smooth` | `Boolean` | `false` | Connects points with a Fritsch–Carlson monotone cubic spline when `true` |
| `showArea` | `Boolean` | `false` | Draws a vertical gradient area fill between the line and baseline |
| `showPoints` | `Boolean` | `false` | Draws circular point markers with a card-colored cutout ring at each data point |
| `includeZero` | `Boolean` | `false` | Forces the Y-axis scale to include `0` |
| `lineWidth` | `Dp` | `MochiChartDefaults.LineWidth` | Stroke width of the line or curve |
| `pointRadius` | `Dp` | `MochiChartDefaults.PointRadius` | Radius of data point markers |
| `yTickCount` | `Int` | `MochiChartDefaults.YTickCount` | Target number of horizontal Y-axis grid lines |
| `xLabelStride` | `Int` | `0` | Step between visible X-axis labels; `0` computes stride automatically from label width |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | Formats values in the selection bubble and accessibility descriptions |
| `axisValueFormatter` | `(Float) -> String` | `valueFormatter` | Formats Y-axis tick labels |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | Grid, axis label, rule line, annotation bubble, and series palette colors |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior()` | Selection gesture, persistence, dim alpha, entry animation, and haptic configuration |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | Callback invoked when the selected category index changes (`null` when cleared) |

## MochiSectorChart parameters

Only positive weights are selectable. When the selected weight becomes zero, the chart clears selection and calls `onSelectionChange(null)`. For small values, set units or precision with `valueFormatter`. Percentages always use the original weights.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `points` | `ImmutableList<MochiChartPoint>` | Required | Angles follow relative positive weights. Negative and non-finite values count as `0`. For example, `0.00001f` and `0.00003f` represent 25% and 75%. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the chart; defaults to `200×200.dp` when size is unconstrained |
| `innerRadiusRatio` | `Float` | `MochiChartDefaults.SectorInnerRadiusRatio` | Inner-to-outer radius ratio (`0f..0.92f`); `0f` renders a pie chart |
| `angularInset` | `Dp` | `MochiChartDefaults.SectorAngularInset` | Perpendicular inset per radial edge; adjacent sectors are separated by `2 × angularInset` |
| `cornerRadius` | `Dp` | `MochiChartDefaults.SectorCornerRadius` | Fillet radius applied to the four inner and outer corners of each sector |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | Formats sector values for accessibility descriptions |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | Chart colors; sectors without an explicit color cycle through `colors.palette` |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior(keepSelection = true)` | Selection gesture, dim alpha, entry animation, and haptic configuration |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | Callback invoked when the selected sector index changes (`null` when cleared) |
| `centerContent` | `(@Composable BoxScope.(selectedIndex: Int?) -> Unit)?` | `null` | Center slot inside the donut hole receiving the active sector index (`null` when unselected) |

## Data and behavior parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `MochiChartPoint.label` | `String` | Required | Category label used on X-axis, selection bubble, and accessibility nodes |
| `MochiChartPoint.value` | `Float` | Required | Numeric value; `NaN` is treated as `0` |
| `MochiChartPoint.color` | `Color` | `Color.Unspecified` | Optional per-point color override for an individual bar, marker, or sector |
| `MochiChartSeries.name` | `String` | Required | Series name shown in multi-series annotation bubbles and accessibility descriptions |
| `MochiChartSeries.points` | `ImmutableList<MochiChartPoint>` | Required | Ordered points belonging to the series |
| `MochiChartSeries.color` | `Color` | `Color.Unspecified` | Series color; defaults to cycling through `colors.palette` |
| `MochiChartBehavior.selectable` | `Boolean` | `true` | Enables hold, tap, or drag selection gestures |
| `MochiChartBehavior.keepSelection` | `Boolean` | `false` | Retains selection after release and enables tap-to-select / tap-again-to-clear |
| `MochiChartBehavior.dimAlpha` | `Float` | `0.3f` | Target alpha applied to unselected items while a selection is active |
| `MochiChartBehavior.animate` | `Boolean` | `true` | Plays bar growth, line reveal, or sector sweep on initial entry |
| `MochiChartBehavior.annotationAboveChart` | `Boolean` | `false` | Places the Cartesian selection bubble above the plot area (over an external header) |
| `MochiChartBehavior.hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile played when selection changes |

## MochiChartDefaults

| Name | Value | Description |
|---|---|---|
| `Height` | `200.dp` | Default chart height when unbounded (also default width and height for sector charts) |
| `BarCornerRadius` | `4.dp` | Default corner radius at the free end of bars |
| `LineWidth` | `2.dp` | Default stroke width for polylines and smooth curves |
| `PointRadius` | `3.dp` | Default radius for line data point markers |
| `SectorInnerRadiusRatio` | `0.618f` | Default inner-to-outer radius ratio for donut charts |
| `SectorAngularInset` | `1.5.dp` | Perpendicular inset per sector side (`3.dp` total seam between adjacent sectors) |
| `SectorCornerRadius` | `5.dp` | Default corner fillet radius on inner and outer sector corners |
| `YTickCount` | `4` | Target number of Y-axis grid lines and tick labels |
| `ValueFormatter` | `{ formatValue(it) }` | Default formatter lambda delegating to `formatValue` |
| `formatValue(value: Float)` | `String` | Formats finite values with locale grouping: integer when `abs(value) ≥ 100f`, up to two decimals otherwise (`"–"` for non-finite values) |
| `axisLabelStyle()` | `TextStyle` | Default axis label typography (`labelSmall` with `FontWeight.Normal` and `0.sp` letter spacing) |
| `palette()` | `ImmutableList<Color>` | 6-color series palette derived from theme `primary`, `tertiary`, and `secondary` |
| `behavior(selectable, keepSelection, dimAlpha, animate, annotationAboveChart, hapticProfile)` | `MochiChartBehavior` | Factory creating `MochiChartBehavior` (`selectable = true`, `keepSelection = false`, `dimAlpha = 0.3f`, `animate = true`, `annotationAboveChart = false`, `hapticProfile = MochiHapticProfile.IosLike`) |

### `MochiChartColors` (`MochiChartDefaults.colors(...)`)

| Name | Default | Description |
|---|---|---|
| `grid` | `LocalMochiControlPalette.current?.listDivider` (fallback `outlineVariant.copy(alpha = 0.6f)`) | Horizontal Y-axis grid line color |
| `axisLabel` | `MochiTheme.colorScheme.onSurfaceVariant` | X-axis and Y-axis tick label color |
| `rule` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.3f)` | Vertical selection rule line color |
| `annotationContainer` | `MochiDefaults.fill()` composited over `groupedContainer().compositeOver(surface)` | Opaque background fill of the selection annotation bubble |
| `annotationLabel` | `MochiTheme.colorScheme.onSurfaceVariant` | Category and series label color inside the annotation bubble |
| `annotationValue` | `MochiTheme.colorScheme.onSurface` | Value text color inside the annotation bubble |
| `palette` | `MochiChartDefaults.palette()` | 6-color cycle: `primary`, `tertiary`, `secondary`, followed by those three colors blended `0.45f` toward `groupedContainer().compositeOver(surface)` |
