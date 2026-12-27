// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:modifier-missing-check")

package ui.feice.mochi.starter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

// 「快速开始」教程的完整代码。文档里的片段取自 snippet 标记之间，由 check_docs.py 核对是否一致。

// snippet: activity
class NotesActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge() // 写在 super.onCreate 前面
        super.onCreate(savedInstanceState)
        setContent { NotesApp() }
    }
}
// end snippet

// snippet: app
@Composable
fun NotesApp() {
    val notes = remember { mutableStateListOf("买牛奶", "给妈妈打电话", "周五交报告") }
    MochiTheme {
        val nav = rememberMochiNavigator("notes") // 第一页的名字
        val toast = rememberMochiToastState()
        ProvideMochiOverscroll {
            MochiNavHost(nav) { route ->
                if (route == "notes") {
                    NotesScreen(notes, onOpen = { note -> nav.push("note/$note") })
                } else {
                    val note = route.removePrefix("note/")
                    NoteScreen(
                        note = note,
                        onDelete = {
                            notes.remove(note)
                            nav.pop()
                            toast.show("已删除")
                        },
                    )
                }
            }
            MochiToastHost(toast) // 放在导航外面，返回上一页时提示不会消失
        }
    }
}
// end snippet

// snippet: list
@Composable
fun NotesScreen(notes: List<String>, onOpen: (String) -> Unit) {
    MochiLazyLargeTitleScaffold(title = "记事") {
        mochiListSection(key = "notes") {
            rows(notes, key = { it }) { note ->
                MochiListRow(title = note, chevron = true, onClick = { onOpen(note) })
            }
        }
    }
}
// end snippet

// snippet: detail
@Composable
fun NoteScreen(note: String, onDelete: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    MochiLazyCompactTitleScaffold(
        title = "记事",
        navigationIcon = { MochiBackButton() },
    ) {
        item { Text(note, style = MochiTheme.textStyles.headlineSmall) }
        item {
            MochiButton(onClick = { asking = true }, style = MochiButtonStyle.Tonal) {
                Text("删除这条记事")
            }
        }
    }
    MochiDialog(
        visible = asking,
        onDismissRequest = { asking = false },
        title = "删除这条记事？",
        message = "删除后无法恢复。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("删除", MochiDialogActionRole.Destructive) { onDelete() },
        ),
    )
}
// end snippet
