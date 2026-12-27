// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateField
import ui.feice.mochi.picker.MochiDatePicker
import ui.feice.mochi.picker.MochiDurationPicker
import ui.feice.mochi.picker.MochiTime
import ui.feice.mochi.picker.MochiTimeField
import ui.feice.mochi.picker.MochiTimePicker
import ui.feice.mochi.picker.MochiWheelPicker
import ui.feice.mochi.picker.MochiWheelPickerGroup

/** 滚筒与时间日期：通用滚筒、时间 / 日期 / 时长滚筒、表单里的紧凑日期和菜单式选择 */
@Composable
fun PickerPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var fruit by rememberSaveable { mutableIntStateOf(2) }
    var size by rememberSaveable { mutableIntStateOf(1) }
    var tone by rememberSaveable { mutableIntStateOf(0) }
    var time by rememberSaveable(stateSaver = TimeSaver) { mutableStateOf(MochiTime(14, 30)) }
    var date by rememberSaveable(stateSaver = DateSaver) { mutableStateOf(MochiDate(2026, 1, 31)) }
    var duration by rememberSaveable { mutableLongStateOf(5100L) }
    var fieldDate by rememberSaveable(stateSaver = DateSaver) { mutableStateOf(MochiDate(2026, 10, 17)) }
    var fieldTime by rememberSaveable(stateSaver = TimeSaver) { mutableStateOf(MochiTime(9, 0)) }
    var repeat by rememberSaveable { mutableIntStateOf(0) }

    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(tr("滚筒")) {
                MochiWheelPicker(
                    Fruits,
                    fruit,
                    { fruit = it },
                    Modifier.fillMaxWidth().semantics { contentDescription = tr("水果滚筒") },
                )
                MochiWheelPickerGroup(Modifier.fillMaxWidth()) {
                    MochiWheelPicker(Sizes, size, { size = it }, Modifier.weight(1f))
                    MochiWheelPicker(Tones, tone, { tone = it }, Modifier.weight(1.4f))
                }
            }
        }
        panel {
            DemoSection(tr("日期和时间")) {
                MochiTimePicker(
                    time,
                    { time = it },
                    Modifier.fillMaxWidth().semantics { contentDescription = tr("时间滚筒") },
                )
                MochiDatePicker(date, { date = it }, Modifier.fillMaxWidth().semantics { contentDescription = tr("日期滚筒") })
                MochiDurationPicker(duration, { duration = it }, Modifier.fillMaxWidth())
            }
        }
        panel {
            MochiListSection(header = tr("表单里")) {
                MochiListRow(tr("日期"), trailing = { MochiDateField(fieldDate, { fieldDate = it }) })
                MochiListRow(tr("时间"), trailing = { MochiTimeField(fieldTime, { fieldTime = it }, minuteInterval = 5) })
                MochiListPickerRow(tr("重复"), Repeats, repeat, { repeat = it })
            }
        }
        panel { DateRangeFieldDemo() }
    }
}

private val DateSaver = Saver<MochiDate, Long>(save = { it.epochDay }, restore = { MochiDate.ofEpochDay(it) })
private val TimeSaver = Saver<MochiTime, IntArray>(
    save = { intArrayOf(it.hour, it.minute, it.second) },
    restore = { MochiTime(it[0], it[1], it[2]) },
)

private val Fruits get() = persistentListOf(tr("苹果"), tr("香蕉"), tr("樱桃"), tr("榴莲"), tr("葡萄"), tr("芒果"), tr("橙子"), tr("桃子"), tr("西瓜"))
private val Sizes get() = persistentListOf(tr("小"), tr("中"), tr("大"), tr("超大"))
private val Tones get() = persistentListOf(tr("午夜蓝"), tr("森林绿"), tr("珊瑚红"), tr("奶油白"), tr("石墨灰"), tr("薰衣草"))
private val Repeats get() = persistentListOf(tr("永不"), tr("每天"), tr("工作日"), tr("每周"), tr("每月"))
