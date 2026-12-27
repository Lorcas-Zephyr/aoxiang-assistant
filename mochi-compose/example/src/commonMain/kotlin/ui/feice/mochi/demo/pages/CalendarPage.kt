// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.dayCount
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.picker.MochiCalendar
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateFieldDefaults
import ui.feice.mochi.picker.MochiDateSelection
import ui.feice.mochi.theme.MochiTheme

/** 日历：选一天、选一段、点年月切到滚筒 */
@Composable
fun CalendarPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val formatDate = MochiDateFieldDefaults.dateFormatter()
    var single by rememberSaveable(stateSaver = SelectionSaver) {
        mutableStateOf<MochiDateSelection>(MochiDateSelection.Single(MochiDate(2026, 10, 17)))
    }
    var range by rememberSaveable(stateSaver = SelectionSaver) {
        mutableStateOf<MochiDateSelection>(MochiDateSelection.Range(MochiDate(2026, 10, 7), MochiDate(2026, 10, 20)))
    }

    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(tr("选一天"), footer = tr("左右滑动或点箭头翻月；点顶上的年月切到滚筒。")) {
                MochiCalendar(single, {
                    single = it
                }, Modifier.fillMaxWidth().semantics { contentDescription = tr("单选日历") })
            }
        }
        panel {
            DemoSection(tr("选一段")) {
                MochiCalendar(range, {
                    range = it
                }, Modifier.fillMaxWidth().semantics { contentDescription = tr("范围日历") })
                val r = range as MochiDateSelection.Range
                val start = r.start
                val end = r.end
                val text = when {
                    start == null -> tr("范围：还没选")

                    end == null -> {
                        val from = formatDate(start)
                        tr("范围：从 $from 开始，再点终点", "Starting $from. Select an end date.", "Desde $from. Selecciona la fecha final.")
                    }

                    else -> {
                        val from = formatDate(start)
                        val to = formatDate(end)
                        val days = (end.epochDay - start.epochDay + 1).toInt()
                        val duration = dayCount(days)
                        tr("范围：$from 到 $to（$duration）", "Range: $from to $to ($duration)", "Del $from al $to ($duration)")
                    }
                }
                MochiBlurText(text, style = MochiTheme.textStyles.subhead, color = cs.onSurfaceVariant)
            }
        }
    }
}

private val SelectionSaver = listSaver<MochiDateSelection, Long?>(
    save = { selection ->
        when (selection) {
            is MochiDateSelection.Single -> listOf(selection.date?.epochDay)
            is MochiDateSelection.Range -> listOf(selection.start?.epochDay, selection.end?.epochDay)
        }
    },
    restore = { days ->
        val start = days.first()?.let { MochiDate.ofEpochDay(it) }
        if (days.size == 1) MochiDateSelection.Single(start) else MochiDateSelection.Range(start, days[1]?.let { MochiDate.ofEpochDay(it) })
    },
)
