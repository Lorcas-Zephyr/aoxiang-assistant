// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiLogView
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.tr
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

/** 归档文件的校验记录。 */
@Composable
fun LogViewPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var count by rememberSaveable { mutableIntStateOf(32) }
    var follow by rememberSaveable { mutableStateOf(true) }
    val state = rememberLazyListState()
    val lines = remember(count) {
        ((count - 199).coerceAtLeast(1)..count).map { index ->
            val file = index.toString().padStart(4, '0')
            val result = if (index % 13 == 0) "CRC ERROR" else "OK"
            "archive/part-$file.zip  $result"
        }.toImmutableList()
    }
    DemoPanelsPage(
        entry,
        modifier,
        actions = {
            MochiBarIconButton(onClick = { count++ }, navId = "appendLog", contentKey = "plus") {
                MochiLucideIcon("plus", contentDescription = tr("追加日志", "Append entry", "Añadir registro"))
            }
        },
    ) {
        panel {
            MochiLogView(lines = lines, state = state, followTail = follow)
        }
        panel {
            MochiListSection {
                MochiListRow(
                    title = tr("跟随末尾", "Follow new entries", "Seguir registros nuevos"),
                    trailing = { MochiSwitch(follow, { follow = it }) },
                )
            }
        }
    }
}
