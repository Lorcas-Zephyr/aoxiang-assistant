# MochiChart

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/chart.md)

在页面或卡片里显示数据。三种图表各有用途：

- `MochiBarChart` 柱状图：比较几个类别的大小。
- `MochiLineChart` 折线图：查看随时间的变化。
- `MochiSectorChart` 环形图或饼图：查看各部分的占比。

按住或拖动可以查看单个数值。只有一个数值时，用[仪表](badge.md)更直接。

## 基本用法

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
    MochiChartPoint("周一", 7420f),
    MochiChartPoint("周二", 9180f),
    MochiChartPoint("周三", 6850f),
    MochiChartPoint("周四", 11280f),
    MochiChartPoint("周五", 8340f),
)

// 单系列柱状图
MochiBarChart(points = weeklySteps)

// 单调三次平滑曲线 + 渐变面积填充
MochiLineChart(
    points = weeklySteps,
    smooth = true,
    showArea = true,
)

// 环形图（中心展示滚动数值）
MochiSectorChart(points = weeklySteps) { selected ->
    val display = selected?.let { weeklySteps[it].value } ?: 43070f
    MochiCounterText(
        value = display.roundToLong(),
        style = MochiTheme.textStyles.titleMedium,
    )
}
```

## 交互与几何细节

- **柱状图**：同一类别有多个系列时，可以并排（`Grouped`）或堆叠（`Stacked`），切换时带动画。负数向下显示。
- **折线图**：`smooth = true` 时用平滑曲线，曲线不会超出数据的最高和最低值。`showArea` 填充线下方的区域，`showPoints` 显示数据点。
- **环形图**：从 12 点方向顺时针排列。`innerRadiusRatio` 设为 `0f` 时变成饼图。选中的部分会向外移动，其他部分变淡。
- **查看数值**：按住片刻或横向拖动后显示数值气泡，上下滑动仍然滚动页面。环形图点一下就能选中。坐标轴刻度会自动取整，标签放不下时自动减少。
- **动画和读屏**：首次显示和数据变化时带动画，系统减弱动态效果时改为淡入。读屏可以逐个读出数据点。

## 多系列用法

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.chart.MochiBarArrangement
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiChartSeries

val series = persistentListOf(
    MochiChartSeries(
        name = "室内",
        points = persistentListOf(
            MochiChartPoint("周一", 21f),
            MochiChartPoint("周二", 22f),
            MochiChartPoint("周三", 20f),
        ),
    ),
    MochiChartSeries(
        name = "室外",
        points = persistentListOf(
            MochiChartPoint("周一", 16f),
            MochiChartPoint("周二", 19f),
            MochiChartPoint("周三", 14f),
        ),
    ),
)

MochiBarChart(
    series = series,
    arrangement = MochiBarArrangement.Grouped,
)
```

## MochiBarChart 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `points` / `series` | `ImmutableList<MochiChartPoint>` / `ImmutableList<MochiChartSeries>` | 必填 | 单系列数据点列表，或多系列列表（横轴标签取首个系列） |
| `modifier` | `Modifier` | `Modifier` | 修饰符；未指定固定高度时默认高 `200.dp` |
| `color` | `Color` | `Color.Unspecified` | 单系列重载的柱体颜色；未指定时取 `colors.palette` 首色 |
| `arrangement` | `MochiBarArrangement` | `MochiBarArrangement.Grouped` | 多系列重载的排列方式：`Grouped`（并排）或 `Stacked`（堆叠） |
| `cornerRadius` | `Dp` | `MochiChartDefaults.BarCornerRadius` | 柱体自由端的圆角半径 |
| `yTickCount` | `Int` | `MochiChartDefaults.YTickCount` | 纵轴期望网格线数量 |
| `xLabelStride` | `Int` | `0` | 横轴标签步长；`0` 表示按标签宽度自动稀疏化 |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | 选择气泡与无障碍朗读的数值格式化函数 |
| `axisValueFormatter` | `(Float) -> String` | `valueFormatter` | 纵轴刻度标签格式化函数 |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | 网格线、坐标轴、规则线、气泡与系列调色板配色 |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior()` | 选择手势、保留状态、淡化透明度、动画与触感配置 |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | 选中类别下标变化回调；取消选中时传 `null` |

## MochiLineChart 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `points` / `series` | `ImmutableList<MochiChartPoint>` / `ImmutableList<MochiChartSeries>` | 必填 | 单系列数据点列表，或多系列列表（横轴标签取首个系列） |
| `modifier` | `Modifier` | `Modifier` | 修饰符；未指定固定高度时默认高 `200.dp` |
| `color` | `Color` | `Color.Unspecified` | 单系列重载的线条、面积填充与点标记颜色；未指定时取 `colors.palette` 首色 |
| `smooth` | `Boolean` | `false` | 是否使用 Fritsch–Carlson 单调三次样条平滑连接 |
| `showArea` | `Boolean` | `false` | 是否在折线与基线之间绘制纵向渐变面积填充 |
| `showPoints` | `Boolean` | `false` | 是否在每个数据点处绘制带底色隔离圈的圆点标记 |
| `includeZero` | `Boolean` | `false` | 纵轴刻度是否强制包含 `0` |
| `lineWidth` | `Dp` | `MochiChartDefaults.LineWidth` | 折线线宽 |
| `pointRadius` | `Dp` | `MochiChartDefaults.PointRadius` | 数据点圆点半径 |
| `yTickCount` | `Int` | `MochiChartDefaults.YTickCount` | 纵轴期望网格线数量 |
| `xLabelStride` | `Int` | `0` | 横轴标签步长；`0` 表示按标签宽度自动稀疏化 |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | 选择气泡与无障碍朗读的数值格式化函数 |
| `axisValueFormatter` | `(Float) -> String` | `valueFormatter` | 纵轴刻度标签格式化函数 |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | 网格线、坐标轴、规则线、气泡与系列调色板配色 |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior()` | 选择手势、保留状态、淡化透明度、动画与触感配置 |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | 选中类别下标变化回调；取消选中时传 `null` |

## MochiSectorChart 参数

只有正权重扇区可选。已选项更新为零时，组件清除选择并通过 `onSelectionChange(null)` 通知调用方。若原始值很小，可传入 `valueFormatter` 指定单位或精度；百分比始终按原始权重计算。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `points` | `ImmutableList<MochiChartPoint>` | 必填 | 按正权重的比例分配角度。负值和非有限值按 `0` 处理。例：`0.00001f` 和 `0.00003f` 分别占 25% 和 75% |
| `modifier` | `Modifier` | `Modifier` | 修饰符；未指定固定尺寸时默认采用 `200×200.dp` |
| `innerRadiusRatio` | `Float` | `MochiChartDefaults.SectorInnerRadiusRatio` | 内半径占外半径的比例（`0f..0.92f`）；`0f` 为饼图 |
| `angularInset` | `Dp` | `MochiChartDefaults.SectorAngularInset` | 扇区每侧法向内缩距离，相邻扇区间距为 `2 × angularInset` |
| `cornerRadius` | `Dp` | `MochiChartDefaults.SectorCornerRadius` | 扇区内外四角的圆角半径 |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | 无障碍朗读使用的数值格式化函数 |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | 图表配色；扇区默认依次取用 `colors.palette` |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior(keepSelection = true)` | 选择手势、淡化透明度、动画与触感配置 |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | 选中扇区下标变化回调；未选中时传 `null` |
| `centerContent` | `(@Composable BoxScope.(selectedIndex: Int?) -> Unit)?` | `null` | 环形图中心插槽，参数为当前选中的扇区下标（未选中时为 `null`） |

## 数据与行为配置参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `MochiChartPoint.label` | `String` | 必填 | 横轴类别名、选择气泡标题与无障碍名称 |
| `MochiChartPoint.value` | `Float` | 必填 | 数据点数值；`NaN` 按 `0` 处理 |
| `MochiChartPoint.color` | `Color` | `Color.Unspecified` | 单独覆盖该柱体、数据点或扇区的颜色 |
| `MochiChartSeries.name` | `String` | 必填 | 系列名称，多系列时显示在注释气泡与无障碍描述中 |
| `MochiChartSeries.points` | `ImmutableList<MochiChartPoint>` | 必填 | 该系列的数据点列表 |
| `MochiChartSeries.color` | `Color` | `Color.Unspecified` | 系列主色；未指定时按顺序取 `colors.palette` |
| `MochiChartBehavior.selectable` | `Boolean` | `true` | 是否启用长按、点击或拖动选点手势 |
| `MochiChartBehavior.keepSelection` | `Boolean` | `false` | 松手后是否保留选择（开启后支持轻点切换与再次轻点取消） |
| `MochiChartBehavior.dimAlpha` | `Float` | `0.3f` | 存在选中项时其余数据项的目标不透明度 |
| `MochiChartBehavior.animate` | `Boolean` | `true` | 首次进入组合时是否播放生长、描线或扫开进场动画 |
| `MochiChartBehavior.annotationAboveChart` | `Boolean` | `false` | 是否将直角坐标选择气泡浮在绘图区顶部外侧（覆盖上方摘要区） |
| `MochiChartBehavior.hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 切换选中项时的触觉反馈配置 |

## MochiChartDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `200.dp` | 未指定固定高度时的默认图表高度（环形图同时作为默认宽高） |
| `BarCornerRadius` | `4.dp` | 柱体自由端的默认 圆角半径 |
| `LineWidth` | `2.dp` | 折线与曲线的默认描边宽度 |
| `PointRadius` | `3.dp` | 折线数据点圆点的默认半径 |
| `SectorInnerRadiusRatio` | `0.618f` | 环形图默认内半径占外半径的比例 |
| `SectorAngularInset` | `1.5.dp` | 扇区每侧向内平行缩进距离（相邻扇区总缝宽 `3.dp`） |
| `SectorCornerRadius` | `5.dp` | 扇区内外四角的默认圆角半径 |
| `YTickCount` | `4` | 纵轴期望网格线与刻度数量 |
| `ValueFormatter` | `{ formatValue(it) }` | 默认数值格式化函数（委托 `formatValue`） |
| `formatValue(value: Float)` | `String` | 按系统语言分组格式化有限数值：`abs(value) ≥ 100f` 取整，其余最多保留两位小数（非有限值返回 `"–"`） |
| `axisLabelStyle()` | `TextStyle` | 坐标轴刻度标签默认字阶（基于 `labelSmall`，常规字重 `FontWeight.Normal`，字距 `0.sp`） |
| `palette()` | `ImmutableList<Color>` | 由主题 `primary`、`tertiary`、`secondary` 派生的 6 色调色板 |
| `behavior(selectable, keepSelection, dimAlpha, animate, annotationAboveChart, hapticProfile)` | `MochiChartBehavior` | 构建 `MochiChartBehavior` 的工厂函数（默认 `selectable = true`、`keepSelection = false`、`dimAlpha = 0.3f`、`animate = true`、`annotationAboveChart = false`、`hapticProfile = MochiHapticProfile.IosLike`） |

### `MochiChartColors`（`MochiChartDefaults.colors(...)`）

| 名称 | 默认值 | 说明 |
|---|---|---|
| `grid` | `LocalMochiControlPalette.current?.listDivider`（回退为 `outlineVariant.copy(alpha = 0.6f)`） | 水平纵轴网格线颜色 |
| `axisLabel` | `MochiTheme.colorScheme.onSurfaceVariant` | 横轴与纵轴刻度标签颜色 |
| `rule` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.3f)` | 选点时的竖向规则线颜色 |
| `annotationContainer` | `MochiDefaults.fill()` 预叠合于 `groupedContainer().compositeOver(surface)` | 选择注释气泡的不透明背景底色 |
| `annotationLabel` | `MochiTheme.colorScheme.onSurfaceVariant` | 注释气泡内的类别名与系列名颜色 |
| `annotationValue` | `MochiTheme.colorScheme.onSurface` | 注释气泡内的数值文字颜色 |
| `palette` | `MochiChartDefaults.palette()` | 6 色循环调色板：依次为 `primary`、`tertiary`、`secondary`，以及三者向 `groupedContainer().compositeOver(surface)` 混合 `0.45f` 的次级浅色 |
