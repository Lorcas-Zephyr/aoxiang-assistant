// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:modifier-missing-check")

package ui.feice.mochi.starter

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogDismissReason
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListInputRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.mochiGlassMaterials

// 组件文档开头的最小用法。文档里的片段取自 snippet 标记之间，由 check_docs.py 核对是否一致。

// snippet: playback
@Composable
fun PlaybackScreen() {
    var autoplay by rememberSaveable { mutableStateOf(false) }

    MochiLargeTitleScaffold(title = "播放") {
        MochiListSection {
            MochiListRow(
                title = "自动播放下一集",
                trailing = { MochiSwitch(checked = autoplay, onCheckedChange = { autoplay = it }) },
            )
        }
    }
}
// end snippet

@Composable
internal fun ButtonSnippet(save: () -> Unit) {
    // snippet: button
    MochiButton(onClick = { save() }) {
        Text("保存音轨")
    }
    // end snippet
}

@Composable
internal fun ListSnippet(openWifi: () -> Unit) {
    // snippet: list-section
    var bluetooth by remember { mutableStateOf(true) }

    MochiListSection(header = "网络") {
        MochiListRow(title = "无线局域网", value = "已连接", chevron = true, onClick = { openWifi() })
        MochiListRow(
            title = "蓝牙",
            trailing = { MochiSwitch(checked = bluetooth, onCheckedChange = { bluetooth = it }) },
        )
    }
    // end snippet
}

@Composable
internal fun ListInputSnippet() {
    // snippet: list-input
    var port by rememberSaveable { mutableIntStateOf(7890) }

    MochiListSection {
        MochiListInputRow(
            title = "端口",
            value = port.toString(),
            onConfirm = { port = it.toInt() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            inputFilter = { it.filter(Char::isDigit) },
            validate = { if (it.toIntOrNull() in 1..65535) null else "请输入 1 到 65535" },
        )
    }
    // end snippet
}

@Composable
internal fun DialogDismissSnippet(save: () -> Unit, discard: () -> Unit, keepEditing: () -> Unit) {
    // snippet: dialog-dismiss
    var asking by remember { mutableStateOf(true) }

    MochiDialog(
        visible = asking,
        title = "保存这篇草稿？",
        actions = persistentListOf(
            MochiDialogAction("不保存", MochiDialogActionRole.Destructive) { discard() },
            MochiDialogAction("保存", MochiDialogActionRole.Primary) { save() },
        ),
        onDismiss = { reason ->
            asking = false
            if (reason != MochiDialogDismissReason.Action) keepEditing()
        },
        dismissOnOutsideTap = true,
    )
    // end snippet
}

@Composable
internal fun SheetSnippet() {
    // snippet: sheet
    val sheet = rememberMochiSheetState()

    MochiButton(onClick = { sheet.show() }) {
        Text("打开面板")
    }
    MochiSheet(state = sheet) {
        MochiSheetHeader(title = "面板标题")
        MochiSheetContent {
            Text("面板内容")
        }
    }
    // end snippet
}

// snippet: large-title
@Composable
fun LibraryScreen(albums: List<String>, onOpen: (String) -> Unit) {
    // 根页面用大标题。点进去的页面换成 MochiCompactTitleScaffold，参数一样
    MochiLargeTitleScaffold(title = "专辑") {
        MochiListSection {
            albums.forEach { album ->
                MochiListRow(title = album, chevron = true, onClick = { onOpen(album) })
            }
        }
    }
}
// end snippet

@Composable
internal fun TabSnippet(home: @Composable () -> Unit, settings: @Composable () -> Unit) {
    // snippet: tabs
    val tabs = remember {
        persistentListOf(
            MochiTabItem("首页") { tint -> MochiLucideIcon("house", tint = tint) },
            MochiTabItem("设置") { tint -> MochiLucideIcon("settings", tint = tint) },
        )
    }

    MochiTabScaffold(items = tabs) { index ->
        if (index == 0) home() else settings()
    }
    // end snippet
}

@Composable
internal fun ThemeColorSnippet() {
    // snippet: theme-color
    val controller = remember { ThemeController(ColorSchemeMode.System, keyColor = Color(0xFF3F7D58)) }

    MochiTheme(controller = controller) {
        NotesScreen(notes = emptyList(), onOpen = {})
    }
    // end snippet
}

@Composable
internal fun ThemeGlassSnippet() {
    // snippet: theme-glass
    MochiTheme(materials = mochiGlassMaterials()) {
        NotesScreen(notes = emptyList(), onOpen = {})
    }
    // end snippet
}
