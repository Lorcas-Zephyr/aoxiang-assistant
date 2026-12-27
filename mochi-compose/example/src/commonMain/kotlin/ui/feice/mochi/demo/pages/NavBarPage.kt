// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionFooter
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/** 导航栏与搜索：紧凑顶栏 + 搜索栏。搜索时隐藏分组标题，但不切换大标题骨架。 */
@Composable
fun NavBarPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    val trimmed = query.trim()
    val shown = remember(trimmed) { Settings.filter { trimmed.isEmpty() || it.first.contains(trimmed, ignoreCase = true) } }
    val groupedRows = remember(shown) {
        Groups.mapNotNull { (header, names) ->
            val rows = shown.filter { it.first in names }
            if (rows.isEmpty()) null else header to rows
        }
    }

    MochiLazyCompactTitleScaffold(
        title = entry.title,
        modifier = modifier,
        subtitle = if (trimmed.isEmpty()) {
            tr("${shown.size} 项设置", "${shown.size} settings", "Ajustes: ${shown.size}")
        } else {
            tr("找到 ${shown.size} 项", "Results: ${shown.size}", "Resultados: ${shown.size}")
        },
        navigationIcon = { DemoNavigationButtons() },
        actions = {
            MochiBarButton(if (editing) tr("完成") else tr("编辑"), onClick = { editing = !editing }, navId = "navbar.primary")
        },
        searchBar = { MochiSearchBar(query, { query = it }) },
    ) {
        if (shown.isEmpty()) {
            demoItem(key = "empty") {
                val hint = tr("没有找到「$query」，试试别的关键词。", "No results for “$query”. Try another keyword.", "Sin resultados para «$query».")
                MochiEmptyState(
                    tr("无结果"),
                    Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 24.dp),
                    message = hint,
                    icon = { Glyph(DemoIcons.SEARCH, cs.onSurfaceVariant, size = 44) },
                )
            }
        }
        groupedRows.forEach { (header, rows) ->
            demoItem(key = "group-$header") {
                MochiListSection(header = if (trimmed.isEmpty()) header else null) {
                    rows.forEach { (name, glyph) ->
                        MochiListRow(
                            name,
                            onClick = {},
                            chevron = !editing,
                            leadingStyle = MochiListLeadingStyle.Tile,
                            leading = {
                                AppIcon(
                                    glyph,
                                    Tone.Neutral.tile(),
                                    MochiListDefaults.LeadingSize,
                                    corner = MochiListDefaults.LeadingCorner,
                                )
                            },
                        )
                    }
                }
            }
        }
        demoItem(key = "footer") {
            MochiListSectionFooter(tr("聚焦搜索栏后，拖动内容可以收起键盘。"))
        }
    }
}

private val Settings get() = listOf(
    tr("无线局域网") to DemoIcons.WIFI,
    tr("飞行模式") to DemoIcons.PLANE,
    tr("通知") to DemoIcons.BELL,
    tr("专注模式") to DemoIcons.MOON,
    tr("声音与触感") to DemoIcons.VOLUME_HIGH,
    tr("相机") to DemoIcons.CAMERA,
    tr("隐私与安全性") to DemoIcons.LOCK,
    tr("个人信息") to DemoIcons.USER,
    tr("健康") to DemoIcons.HEART,
    tr("主屏幕") to DemoIcons.HOME,
    tr("搜索") to DemoIcons.SEARCH,
    tr("备忘录") to DemoIcons.NOTE,
)

private val Groups get() = listOf(
    tr("连接") to setOf(tr("无线局域网"), tr("飞行模式")),
    tr("通用") to setOf(tr("通知"), tr("专注模式"), tr("声音与触感"), tr("主屏幕"), tr("搜索")),
    tr("隐私") to setOf(tr("隐私与安全性"), tr("个人信息"), tr("健康")),
    tr("应用") to setOf(tr("相机"), tr("备忘录")),
)
