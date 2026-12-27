// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTriStateCheckbox
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle

/** 开关、单选和多选 */
@Composable
fun SwitchPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var wifi by rememberSaveable { mutableStateOf(true) }
    var plane by rememberSaveable { mutableStateOf(false) }
    var dnd by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableIntStateOf(1) }

    DemoPanelsPage(entry, modifier) {
        panel {
            MochiListSection(header = tr("连接", "Connections", "Conexiones")) {
                SettingRow(DemoIcons.WIFI, tr("无线局域网"), wifi, { wifi = it })
                SettingRow(DemoIcons.PLANE, tr("飞行模式"), plane, { plane = it })
                SettingRow(DemoIcons.MOON, tr("勿扰模式"), dnd, { dnd = it })
                SettingRow(DemoIcons.BELL, tr("不可用"), true, null)
            }
        }
        panel {
            var bitrateIndex by rememberSaveable { mutableIntStateOf(1) }
            MochiListSection(Modifier.selectableGroup(), header = tr("音频码率")) {
                listOf("128 kbps", "256 kbps", "320 kbps").forEachIndexed { index, bitrate ->
                    MochiListRow(
                        title = bitrate,
                        onClick = { bitrateIndex = index },
                        selected = bitrateIndex == index,
                        role = Role.RadioButton,
                        trailing = { MochiRadioButton(bitrateIndex == index, onClick = null) },
                    )
                }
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
                    trailing = { MochiTriStateCheckbox(selection, onClick = null) },
                )
                files.forEachIndexed { index, name ->
                    val bit = 1 shl index
                    val checked = (selected and bit) != 0
                    MochiListRow(
                        title = name,
                        onClick = { selected = if (!checked) selected or bit else selected and bit.inv() },
                        toggleableState = ToggleableState(checked),
                        role = Role.Checkbox,
                        trailing = { MochiCheckbox(checked, onCheckedChange = null) },
                    )
                }
            }
        }
    }
}

private val LeadingTileShape = MochiRoundedRectangle(MochiListDefaults.LeadingCorner)
private val LeadingGlyphSize = (MochiListDefaults.LeadingSize.value * 0.6f).toInt()

@Composable
private fun SettingRow(icon: DemoIcon, label: String, checked: Boolean, onChange: ((Boolean) -> Unit)?) {
    val on = Tone.Primary.tile()
    val off = Tone.Neutral.tile()
    val active = checked && onChange != null
    // 颜色交给子节点在绘制阶段读取，避免开关过渡时重组整行
    val containerState = animateColorAsState(if (active) on.container else off.container, label = "tile")
    val contentState = animateColorAsState(if (active) on.content else off.content, label = "glyph")
    MochiListRow(
        label,
        enabled = onChange != null,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = { AnimatedSettingIcon(icon, { containerState.value }, { contentState.value }) },
        trailing = { MochiSwitch(checked, onChange, enabled = onChange != null) },
    )
}

@Composable
private fun AnimatedSettingIcon(icon: DemoIcon, container: () -> Color, content: () -> Color) {
    val drawBg = remember(container) {
        Modifier.drawWithCache {
            val outline = LeadingTileShape.createOutline(size, layoutDirection, this)
            onDrawBehind { drawOutline(outline, container()) }
        }
    }
    Box(
        Modifier.size(MochiListDefaults.LeadingSize).then(drawBg),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedSettingGlyph(icon, content)
    }
}

@Composable
private fun AnimatedSettingGlyph(icon: DemoIcon, tint: () -> Color) {
    Glyph(icon, tint(), size = LeadingGlyphSize, filled = true)
}
