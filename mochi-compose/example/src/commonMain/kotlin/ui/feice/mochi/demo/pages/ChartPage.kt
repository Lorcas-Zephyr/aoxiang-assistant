// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiGauge
import ui.feice.mochi.basic.MochiLinearGauge
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.chart.MochiBarArrangement
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartDefaults
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiChartSeries
import ui.feice.mochi.chart.MochiLineChart
import ui.feice.mochi.chart.MochiSectorChart
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

/** 图表 */
@Composable
fun ChartPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    DemoPanelsPage(entry, modifier) {
        panel("steps") { StepsBarSection() }
        panel("temperature") { TemperatureLineSection() }
        panel("screen-time") { ScreenTimeBarSection() }
        panel("storage") { StorageSectorSection() }
        panel("gauge") { GaugeSection() }
        panel("stat") {
            DemoSection(tr("读数", "Readouts", "Lecturas"), container = false) { StatDemo() }
        }
    }
}

/** 圆形仪表和线性仪表 */
@Composable
private fun GaugeSection() {
    val cs = MochiTheme.colorScheme
    var battery by rememberSaveable { mutableFloatStateOf(72f) }
    DemoSection(tr("仪表")) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiGauge(battery, label = tr("电量 %"), minLabel = "0", maxLabel = "100")
            MochiGauge(battery * 0.4f + 10f, range = 0f..60f, size = 96.dp, strokeWidth = 8.dp, label = "km/h", color = cs.tertiary)
        }
        MochiLinearGauge(
            battery * 1.28f,
            range = 0f..128f,
            label = tr("存储空间"),
            valueSuffix = " GB",
            minLabel = "0",
            maxLabel = "128 GB",
        )
        MochiSlider(
            battery,
            { battery = it },
            Modifier.fillMaxWidth().semantics { contentDescription = tr("仪表数值") },
            valueRange = 0f..100f,
        )
    }
}

@Composable
private fun StepsBarSection() {
    val cs = MochiTheme.colorScheme
    var rangeIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedBar by remember { mutableStateOf<Int?>(null) }
    val points = if (rangeIndex == 0) WeeklySteps else MonthlySteps
    val avgSteps = if (rangeIndex == 0) WeeklyAverageSteps else MonthlyAverageSteps
    val summaryAlpha = animateFloatAsState(
        targetValue = if (selectedBar == null) 1f else 0f,
        animationSpec = if (selectedBar == null) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "stepsSummaryAlpha",
    )

    DemoSection(
        title = tr("步数"),
        footer = tr("按住柱子左右滑动查看单日步数。"),
    ) {
        MochiSegmentedControl(
            selectedIndex = rangeIndex,
            onSelect = { rangeIndex = it },
            items = StepRanges,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            modifier = Modifier.graphicsLayer { alpha = summaryAlpha.value },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(tr("日均"), style = MochiTheme.textStyles.footnote, color = cs.onSurfaceVariant)
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MochiCounterText(
                    value = avgSteps,
                    style = MochiTheme.textStyles.headlineMedium.emphasized(),
                    color = cs.onSurface,
                    format = { NumberFormat.getIntegerInstance().format(it) },
                )
                Text(
                    text = tr("步"),
                    style = MochiTheme.textStyles.subhead,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            MochiBlurText(
                text = if (rangeIndex == 0) tr("周一至周日") else tr("近 30 天"),
                style = MochiTheme.textStyles.footnote,
                color = cs.onSurfaceVariant,
            )
        }
        MochiBarChart(
            points = points,
            modifier = Modifier.fillMaxWidth(),
            valueFormatter = StepFormatter,
            axisValueFormatter = MochiChartDefaults.ValueFormatter,
            behavior = MochiChartDefaults.behavior(annotationAboveChart = true),
            onSelectionChange = { selectedBar = it },
        )
    }
}

@Composable
private fun TemperatureLineSection() {
    val cs = MochiTheme.colorScheme
    val palette = MochiChartDefaults.palette()
    var smooth by rememberSaveable { mutableStateOf(true) }
    var showArea by rememberSaveable { mutableStateOf(true) }
    var compareLow by rememberSaveable { mutableStateOf(false) }
    var showPoints by rememberSaveable { mutableStateOf(false) }

    val series = if (compareLow) DualTempSeries else SingleTempSeries

    DemoSection(
        title = tr("气温"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr("未来 7 天"), style = MochiTheme.textStyles.subhead.emphasized(), color = cs.onSurface)
                Text(tr("最高 26°，最低 12°"), style = MochiTheme.textStyles.footnote, color = cs.onSurfaceVariant)
            }
            MochiBlurVisibility(visible = compareLow) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SeriesLegendDot(label = tr("最高温"), color = palette[0])
                    SeriesLegendDot(label = tr("最低温"), color = palette[1])
                }
            }
        }
        MochiLineChart(
            series = series,
            modifier = Modifier.fillMaxWidth(),
            smooth = smooth,
            showArea = showArea,
            showPoints = showPoints,
            valueFormatter = TempFormatter,
        )
        MochiChipGroup(
            wrap = true,
            contentPadding = PaddingValues(0.dp),
        ) {
            MochiChip(label = tr("平滑"), selected = smooth, onClick = { smooth = !smooth }, showCheck = true)
            MochiChip(label = tr("阴影"), selected = showArea, onClick = { showArea = !showArea }, showCheck = true)
            MochiChip(label = tr("最低温"), selected = compareLow, onClick = { compareLow = !compareLow }, showCheck = true)
            MochiChip(label = tr("圆点"), selected = showPoints, onClick = { showPoints = !showPoints }, showCheck = true)
        }
    }
}

@Composable
private fun ScreenTimeBarSection() {
    val palette = MochiChartDefaults.palette()
    var modeIndex by rememberSaveable { mutableIntStateOf(0) }
    val arrangement = if (modeIndex == 0) MochiBarArrangement.Stacked else MochiBarArrangement.Grouped

    DemoSection(
        title = tr("屏幕使用时间"),
    ) {
        MochiSegmentedControl(
            selectedIndex = modeIndex,
            onSelect = { modeIndex = it },
            items = BarModes,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            SeriesLegendDot(label = tr("效率"), color = palette[0])
            SeriesLegendDot(label = tr("社交"), color = palette[1])
            SeriesLegendDot(label = tr("媒体"), color = palette[2])
        }
        MochiBarChart(
            series = ScreenTimeSeries,
            modifier = Modifier.fillMaxWidth(),
            arrangement = arrangement,
            valueFormatter = HourFormatter,
        )
    }
}

@Composable
private fun StorageSectorSection() {
    val cs = MochiTheme.colorScheme
    val palette = MochiChartDefaults.palette()
    var selectedSector by remember { mutableStateOf<Int?>(null) }

    DemoSection(
        title = tr("存储空间"),
    ) {
        MochiSectorChart(
            points = StoragePoints,
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            valueFormatter = GbFormatter,
            onSelectionChange = { selectedSector = it },
        ) { selected ->
            val item = selected?.let { StoragePoints.getOrNull(it) }
            val label = item?.label ?: tr("已用空间")
            val gb = (item?.value ?: StorageTotalGb).roundToLong()
            val detail = if (item != null) {
                val pct = (item.value / StorageTotalGb * 100f).roundToInt()
                tr("占已用 $pct%", "$pct% of used", "$pct% del espacio usado")
            } else {
                tr("共 256 GB")
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                MochiBlurText(
                    text = label,
                    style = MochiTheme.textStyles.footnote,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    minFontScale = 0.85f,
                    contentAlignment = Alignment.Center,
                )
                MochiCounterText(
                    value = gb,
                    style = MochiTheme.textStyles.titleLarge.emphasized(),
                    color = cs.onSurface,
                    format = { "$it GB" },
                )
                MochiBlurText(
                    text = detail,
                    style = MochiTheme.textStyles.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    minFontScale = 0.85f,
                    contentAlignment = Alignment.Center,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    for (col in 0 until 2) {
                        val idx = row * 2 + col
                        val pt = StoragePoints[idx]
                        val dimmed = selectedSector != null && selectedSector != idx
                        val itemAlpha = animateFloatAsState(
                            targetValue = if (dimmed) 0.38f else 1f,
                            animationSpec = if (dimmed) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
                            label = "storageLegendAlpha",
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer { alpha = itemAlpha.value },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(9.dp).background(palette[idx % palette.size], CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = pt.label,
                                style = MochiTheme.textStyles.subhead,
                                color = cs.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            Text(
                                text = "${pt.value.roundToInt()} GB",
                                style = MochiTheme.textStyles.footnote,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MochiTheme.textStyles.footnote, color = MochiTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

private val StepRanges get() = persistentListOf(tr("本周"), tr("本月"))
private val BarModes get() = persistentListOf(tr("堆叠"), tr("并排"))

private val StepFormatter: (Float) -> String = { MochiChartDefaults.formatValue(it).let { v -> tr("$v 步", "$v steps", "$v pasos") } }
private val TempFormatter: (Float) -> String = { "${it.roundToInt()}°" }
private val HourFormatter: (Float) -> String = { MochiChartDefaults.formatValue(it).let { v -> tr("$v 小时", "$v hr", "$v h") } }
private val GbFormatter: (Float) -> String = { "${it.roundToInt()} GB" }

private val WeeklySteps: ImmutableList<MochiChartPoint> get() = persistentListOf(
    MochiChartPoint(tr("周一"), 7420f),
    MochiChartPoint(tr("周二"), 9180f),
    MochiChartPoint(tr("周三"), 6850f),
    MochiChartPoint(tr("周四"), 11280f),
    MochiChartPoint(tr("周五"), 8340f),
    MochiChartPoint(tr("周六"), 13160f),
    MochiChartPoint(tr("周日"), 9650f),
)

private val MonthlySteps: ImmutableList<MochiChartPoint> get() = persistentListOf(
    MochiChartPoint(tr("1日"), 6820f),
    MochiChartPoint(tr("2日"), 8410f),
    MochiChartPoint(tr("3日"), 7930f),
    MochiChartPoint(tr("4日"), 10520f),
    MochiChartPoint(tr("5日"), 9140f),
    MochiChartPoint(tr("6日"), 12480f),
    MochiChartPoint(tr("7日"), 8760f),
    MochiChartPoint(tr("8日"), 6390f),
    MochiChartPoint(tr("9日"), 7580f),
    MochiChartPoint(tr("10日"), 9420f),
    MochiChartPoint(tr("11日"), 8150f),
    MochiChartPoint(tr("12日"), 11060f),
    MochiChartPoint(tr("13日"), 13240f),
    MochiChartPoint(tr("14日"), 9870f),
    MochiChartPoint(tr("15日"), 7120f),
    MochiChartPoint(tr("16日"), 8640f),
    MochiChartPoint(tr("17日"), 6950f),
    MochiChartPoint(tr("18日"), 9530f),
    MochiChartPoint(tr("19日"), 10280f),
    MochiChartPoint(tr("20日"), 12890f),
    MochiChartPoint(tr("21日"), 10140f),
    MochiChartPoint(tr("22日"), 7460f),
    MochiChartPoint(tr("23日"), 8290f),
    MochiChartPoint(tr("24日"), 8910f),
    MochiChartPoint(tr("25日"), 7680f),
    MochiChartPoint(tr("26日"), 11420f),
    MochiChartPoint(tr("27日"), 13650f),
    MochiChartPoint(tr("28日"), 9320f),
    MochiChartPoint(tr("29日"), 8040f),
    MochiChartPoint(tr("30日"), 9510f),
)

private val WeeklyAverageSteps: Long = WeeklySteps.map { it.value.toDouble() }.average().roundToLong()
private val MonthlyAverageSteps: Long = MonthlySteps.map { it.value.toDouble() }.average().roundToLong()

private val HighTempPoints: ImmutableList<MochiChartPoint> get() = persistentListOf(
    MochiChartPoint(tr("周一"), 21f),
    MochiChartPoint(tr("周二"), 23f),
    MochiChartPoint(tr("周三"), 19f),
    MochiChartPoint(tr("周四"), 22f),
    MochiChartPoint(tr("周五"), 26f),
    MochiChartPoint(tr("周六"), 25f),
    MochiChartPoint(tr("周日"), 22f),
)

private val LowTempPoints: ImmutableList<MochiChartPoint> get() = persistentListOf(
    MochiChartPoint(tr("周一"), 13f),
    MochiChartPoint(tr("周二"), 15f),
    MochiChartPoint(tr("周三"), 12f),
    MochiChartPoint(tr("周四"), 14f),
    MochiChartPoint(tr("周五"), 17f),
    MochiChartPoint(tr("周六"), 16f),
    MochiChartPoint(tr("周日"), 14f),
)

private val SingleTempSeries: ImmutableList<MochiChartSeries> get() = persistentListOf(
    MochiChartSeries(tr("最高温"), HighTempPoints),
)

private val DualTempSeries: ImmutableList<MochiChartSeries> get() = persistentListOf(
    MochiChartSeries(tr("最高温"), HighTempPoints),
    MochiChartSeries(tr("最低温"), LowTempPoints),
)

private val ScreenTimeSeries: ImmutableList<MochiChartSeries> get() = persistentListOf(
    MochiChartSeries(
        name = tr("效率"),
        points = persistentListOf(
            MochiChartPoint(tr("周一"), 2.4f),
            MochiChartPoint(tr("周二"), 2.8f),
            MochiChartPoint(tr("周三"), 3.1f),
            MochiChartPoint(tr("周四"), 2.6f),
            MochiChartPoint(tr("周五"), 2.2f),
            MochiChartPoint(tr("周六"), 1.1f),
            MochiChartPoint(tr("周日"), 1.3f),
        ),
    ),
    MochiChartSeries(
        name = tr("社交"),
        points = persistentListOf(
            MochiChartPoint(tr("周一"), 1.2f),
            MochiChartPoint(tr("周二"), 1.0f),
            MochiChartPoint(tr("周三"), 1.4f),
            MochiChartPoint(tr("周四"), 1.1f),
            MochiChartPoint(tr("周五"), 1.8f),
            MochiChartPoint(tr("周六"), 2.3f),
            MochiChartPoint(tr("周日"), 2.0f),
        ),
    ),
    MochiChartSeries(
        name = tr("媒体"),
        points = persistentListOf(
            MochiChartPoint(tr("周一"), 0.9f),
            MochiChartPoint(tr("周二"), 0.7f),
            MochiChartPoint(tr("周三"), 1.1f),
            MochiChartPoint(tr("周四"), 0.8f),
            MochiChartPoint(tr("周五"), 1.5f),
            MochiChartPoint(tr("周六"), 2.6f),
            MochiChartPoint(tr("周日"), 2.2f),
        ),
    ),
)

private val StoragePoints: ImmutableList<MochiChartPoint> get() = persistentListOf(
    MochiChartPoint(tr("应用"), 68f),
    MochiChartPoint(tr("照片"), 46f),
    MochiChartPoint(tr("媒体"), 29f),
    MochiChartPoint(tr("系统数据"), 19f),
)

private val StorageTotalGb: Float = StoragePoints.sumOf { it.value.toDouble() }.toFloat()
