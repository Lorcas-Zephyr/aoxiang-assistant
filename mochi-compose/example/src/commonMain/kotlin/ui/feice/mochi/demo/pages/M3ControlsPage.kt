// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.material3.M3Checkbox
import ui.feice.mochi.material3.M3RangeSlider
import ui.feice.mochi.material3.M3Slider
import ui.feice.mochi.material3.M3Switch
import ui.feice.mochi.material3.M3TriStateCheckbox

/** Material 3 的开关、多选与滑块 */
@Composable
fun M3ControlsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var wifi by rememberSaveable { mutableStateOf(true) }
    var plane by rememberSaveable { mutableStateOf(false) }
    var dnd by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableIntStateOf(1) }
    var volume by rememberSaveable { mutableFloatStateOf(0.6f) }
    var warmth by rememberSaveable { mutableFloatStateOf(3f) }
    var budgetStart by rememberSaveable { mutableFloatStateOf(200f) }
    var budgetEnd by rememberSaveable { mutableFloatStateOf(800f) }

    DemoPanelsPage(entry, modifier) {
        panel {
            MochiListSection(header = tr("连接", "Connections", "Conexiones")) {
                MochiListRow(
                    title = tr("无线局域网"),
                    trailing = {
                        M3Switch(
                            wifi,
                            { wifi = it },
                            thumbContent = { Glyph(DemoIcons.CHECK, Color.Unspecified, size = 16) },
                        )
                    },
                )
                MochiListRow(title = tr("飞行模式"), trailing = { M3Switch(plane, { plane = it }) })
                MochiListRow(title = tr("勿扰模式"), trailing = { M3Switch(dnd, { dnd = it }) })
                MochiListRow(title = tr("不可用"), enabled = false, trailing = { M3Switch(true, null, enabled = false) })
            }
        }
        panel {
            val files = listOf(
                tr("行程单.pdf", "Itinerary.pdf", "Itinerario.pdf"),
                tr("车票.pdf", "Tickets.pdf", "Billetes.pdf"),
                tr("路线图.png", "Route map.png", "Mapa de ruta.png"),
            )
            val all = (1 shl files.size) - 1
            val selection = when (selected) {
                0 -> ToggleableState.Off
                all -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
            MochiListSection(header = tr("离线文件", "Offline files", "Archivos sin conexión")) {
                MochiListRow(
                    title = tr("全选", "Select all", "Seleccionar todo"),
                    onClick = { selected = if (selected == all) 0 else all },
                    toggleableState = selection,
                    role = Role.Checkbox,
                    trailing = { M3TriStateCheckbox(selection, onClick = null) },
                )
                files.forEachIndexed { index, name ->
                    val bit = 1 shl index
                    val checked = (selected and bit) != 0
                    MochiListRow(
                        title = name,
                        onClick = { selected = if (!checked) selected or bit else selected and bit.inv() },
                        toggleableState = ToggleableState(checked),
                        role = Role.Checkbox,
                        trailing = { M3Checkbox(checked, onCheckedChange = null) },
                    )
                }
                MochiListRow(
                    title = tr("不可用"),
                    enabled = false,
                    toggleableState = ToggleableState.On,
                    role = Role.Checkbox,
                    trailing = { M3Checkbox(true, onCheckedChange = null, enabled = false) },
                )
            }
        }
        panel {
            MochiListSection(header = tr("滑块", "Sliders", "Controles deslizantes")) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    M3Slider(value = volume, onValueChange = { volume = it })
                    M3Slider(value = warmth, onValueChange = { warmth = it }, valueRange = 0f..5f, steps = 4)
                    M3RangeSlider(
                        value = budgetStart..budgetEnd,
                        onValueChange = {
                            budgetStart = it.start
                            budgetEnd = it.endInclusive
                        },
                        valueRange = 0f..1000f,
                    )
                    M3Slider(value = 0.4f, onValueChange = {}, enabled = false)
                }
            }
        }
    }
}
