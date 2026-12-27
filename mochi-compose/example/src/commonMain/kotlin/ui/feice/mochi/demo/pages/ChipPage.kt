// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiRemovableChip
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

/** 选择芯片：单选、多选、可移除 */
@Composable
fun ChipPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var mailbox by rememberSaveable { mutableIntStateOf(0) }
    var tastes by rememberSaveable { mutableStateOf(setOf(tr("咸"), tr("辣"))) }
    var filters by rememberSaveable { mutableStateOf(AllFilters) }

    DemoPanelsPage(entry, modifier) {
        panel {
            // bleed = 页面左右边距：滑动区伸到屏幕边，第一个芯片仍和卡片对齐
            DemoSection(tr("单选"), container = false) {
                MochiChipGroup(contentPadding = PaddingValues(0.dp), bleed = 16.dp) {
                    Mailboxes.forEachIndexed { i, (label, icon) ->
                        MochiChip(
                            label,
                            selected = mailbox == i,
                            onClick = { mailbox = i },
                            leadingIcon = { MochiLucideIcon(icon, size = 17.dp, style = MochiIconStyle.Filled) },
                        )
                    }
                }
                MochiCounterText(MailCounts[mailbox].toLong(), style = ts.headlineMedium, format = {
                    tr("$it 封邮件", "$it emails", "Correos: $it")
                })
            }
        }
        panel {
            DemoSection(tr("多选"), container = false) {
                MochiChipGroup(wrap = true, contentPadding = PaddingValues(0.dp)) {
                    Tastes.forEach { t ->
                        MochiChip(t, selected = t in tastes, onClick = {
                            tastes = if (t in tastes) tastes - t else tastes + t
                        }, showCheck = true)
                    }
                }
            }
        }
        panel {
            DemoSection(tr("可移除"), container = false) {
                MochiChipGroup(wrap = true, contentPadding = PaddingValues(0.dp)) {
                    filters.forEach { f -> key(f) { MochiRemovableChip(f, onRemove = { filters = filters - f }) } }
                }
                MochiRoomVisibility(filters.isEmpty(), axis = MochiRoomAxis.Vertical) {
                    Text(tr("没有筛选条件"), style = ts.subhead, color = cs.onSurfaceVariant)
                }
                MochiButton({
                    filters = AllFilters
                }, style = MochiButtonStyle.Tonal, enabled = filters != AllFilters) { Text(tr("恢复全部条件")) }
            }
        }
    }
}

private val Mailboxes get() = listOf(
    tr("全部") to "mail",
    tr("未读") to "mail-dot",
    tr("已标记") to "flag",
    tr("有附件") to "paperclip",
    tr("今天") to "calendar-1",
    tr("本周") to "calendar",
)
private val MailCounts get() = listOf(1284, 37, 12, 206, 9, 58)
private val Tastes get() = listOf(tr("甜"), tr("咸"), tr("辣"), tr("酸"), tr("清淡"), tr("重口"), tr("素食"), tr("海鲜"))
private val AllFilters get() = listOf(tr("价格 < 100"), tr("有货"), tr("包邮"), tr("4 星以上"), tr("附近 3 公里"))
