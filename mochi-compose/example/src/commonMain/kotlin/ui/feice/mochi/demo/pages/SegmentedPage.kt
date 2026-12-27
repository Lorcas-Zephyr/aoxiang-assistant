// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.shape.MochiConcentric
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.prominent

/** 分段选择器 */
@Composable
fun SegmentedPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var range by rememberSaveable { mutableIntStateOf(1) }
    var view by rememberSaveable { mutableIntStateOf(0) }

    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(tr("步数", "Steps", "Pasos")) {
                MochiSegmentedControl(
                    range,
                    { range = it },
                    Ranges,
                    Modifier.fillMaxWidth(),
                )
                val data = Steps[range]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MochiBlurText(RangeTitles[range], style = ts.bodyMedium, color = cs.onSurfaceVariant)
                    MochiCounterText((data.sum() / data.size).toLong(), style = ts.headlineMedium.prominent(), format = {
                        tr("$it 步", "$it steps", "Pasos: $it")
                    })
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val max = data.max().toFloat()
                    data.forEach { v ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height((96 * v / max).dp)
                                .background(cs.primary.copy(alpha = 0.8f), MochiConcentric.shape(fallback = 6.dp)),
                        )
                    }
                }
            }
        }
        panel {
            DemoSection(tr("跟着文字宽")) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MochiSegmentedControl(view, { view = it }, Views)
                }
            }
        }
        panel {
            DemoSection(tr("页内标签")) {
                val pager = rememberPagerState { StorageSizes.size }
                MochiTabRow(pager, persistentListOf(tr("照片"), tr("视频"), tr("文档")))
                HorizontalPager(pager, Modifier.fillMaxWidth()) { page ->
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(StorageSizes[page], style = ts.headlineMedium)
                        Text(StorageCounts[page], color = cs.onSurfaceVariant, style = ts.bodyMedium)
                    }
                }
            }
        }
    }
}

private val Ranges get() = persistentListOf(tr("日"), tr("周"), tr("月"), tr("年"))
private val Views get() = persistentListOf(tr("列表"), tr("网格"), tr("画廊"))
private val RangeTitles get() = listOf(tr("今天每小时平均"), tr("本周每天平均"), tr("本月每天平均"), tr("今年每月平均"))
private val StorageSizes = listOf("8.2 GB", "21 GB", "540 MB")
private val StorageCounts get() = listOf(
    tr("2,416 张", "2,416 photos", "2.416 fotos"),
    tr("138 个", "138 videos", "138 videos"),
    tr("92 份", "92 documents", "92 documentos"),
)
private val Steps get() = listOf(
    listOf(320, 860, 1240, 400, 2100, 1800, 640, 980),
    listOf(6200, 8400, 7300, 10200, 5400, 12800, 9100),
    listOf(7400, 8100, 6900, 9800, 8800, 7600, 10400, 9300, 8000, 7100),
    listOf(7800, 8200, 8600, 9100, 8800, 9400, 10100, 9700, 8900, 8300, 8000, 8600),
)
