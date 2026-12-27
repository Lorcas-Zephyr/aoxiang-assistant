// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.starter

import androidx.compose.runtime.Composable
import kotlinx.serialization.Serializable
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.typed.MochiTypedNavHost
import ui.feice.mochi.navigation.typed.rememberMochiTypedNavigator

// 类型化导航文档开头的最小用法。文档里的片段取自 snippet 标记之间，由 check_docs.py 核对是否一致。

// snippet: typed-nav
@Serializable
object HomeKey

@Serializable
data class DetailKey(val id: Long)

@Composable
fun TypedNavScreen() {
    val nav = rememberMochiTypedNavigator(HomeKey)
    MochiTypedNavHost(nav) {
        entry<HomeKey> {
            TypedHomePage(onOpen = { id -> nav.push(DetailKey(id)) })
        }
        entry<DetailKey>(transition = MochiPageTransition.IosPush) { key ->
            TypedDetailPage(key.id)
        }
    }
}
// end snippet

@Composable
private fun TypedHomePage(onOpen: (Long) -> Unit) {
    MochiLargeTitleScaffold(title = "收件箱") {
        MochiListSection {
            MochiListRow(title = "项目周报", subtitle = "周五发出", chevron = true, onClick = { onOpen(42L) })
        }
    }
}

@Composable
private fun TypedDetailPage(id: Long) {
    MochiLargeTitleScaffold(
        title = "邮件",
        navigationIcon = { MochiBackButton() },
        actions = { MochiBarIconButton(onClick = {}) { MochiLucideIcon("star") } },
    ) {
        MochiListSection {
            MochiListRow(title = "编号", value = id.toString())
            MochiListRow(title = "状态", trailing = { Text("未读") })
        }
    }
}
