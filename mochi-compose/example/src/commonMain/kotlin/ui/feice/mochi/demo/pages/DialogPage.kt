// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiConfirmationDialog
import ui.feice.mochi.basic.MochiConfirmationDialogBox
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogDismissReason
import ui.feice.mochi.basic.MochiHoldButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoFooterSlot
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.theme.MochiTheme

/** 对话框与确认：警告框、操作确认、长按确认按钮 */
@Composable
fun DialogPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    // 0 = 没开，1 = 两个按钮，2 = 三个按钮，3 = 一个按钮
    var open by rememberSaveable { mutableIntStateOf(0) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    var draftOpen by rememberSaveable { mutableStateOf(false) }
    // 草稿的去向：0 = 还没选，1 = 已保存，2 = 已删除，3 = 继续编辑
    var draftResult by rememberSaveable { mutableIntStateOf(0) }
    val close = { open = 0 }

    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(tr("警告框"), container = false, footer = tr("按住按钮在按钮之间滑动，松手选中；用返回手势拖动关闭。")) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MochiButton(onClick = { open = 1 }) { Text(tr("删除笔记")) }
                    MochiButton(onClick = { open = 2 }, style = MochiButtonStyle.Tonal) { Text(tr("照片权限")) }
                    MochiButton(onClick = { open = 3 }, style = MochiButtonStyle.Tonal) { Text(tr("加入网络")) }
                }
            }
        }
        panel {
            DemoSection(tr("未保存的草稿", "Unsaved draft", "Borrador sin guardar"), container = false) {
                MochiButton(onClick = { draftOpen = true }, style = MochiButtonStyle.Tonal) {
                    Text(tr("关闭草稿", "Close draft", "Cerrar borrador"))
                }
                DemoFooterSlot(
                    when (draftResult) {
                        1 -> tr("草稿已保存", "Draft saved", "Borrador guardado")
                        2 -> tr("草稿已删除", "Draft deleted", "Borrador eliminado")
                        3 -> tr("继续编辑草稿", "Still editing the draft", "Sigues editando el borrador")
                        else -> null
                    },
                    inset = 0.dp,
                )
            }
        }
        panel {
            DemoSection(tr("操作确认"), container = false, footer = tr("按住「删除…」直接滑到选项上松手；点外面取消。")) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MochiConfirmationDialogBox(
                        expanded = confirm,
                        onExpandedChange = { confirm = it },
                        actions = persistentListOf(
                            MochiDialogAction(tr("删除照片"), MochiDialogActionRole.Destructive) {},
                            MochiDialogAction(tr("仅从相簿移除")) {},
                        ),
                        title = tr("这张照片会从所有设备上删除。"),
                    ) { Text(tr("删除…")) }
                    MochiButton({ sheet = true }, style = MochiButtonStyle.Tonal) { Text(tr("处理文稿")) }
                }
            }
        }
        panel {
            DemoSection(tr("长按确认"), container = false) {
                MochiHoldButton({}, Modifier.semantics { contentDescription = tr("按住删除") }) {
                    Text(tr("按住删除全部"))
                }
            }
        }
    }

    MochiDialog(
        visible = open == 1,
        onDismissRequest = close,
        title = tr("删除这条笔记？"),
        message = tr("「周末采购清单」会从所有设备上删除，删除后无法恢复。"),
        actions = persistentListOf(
            MochiDialogAction(tr("取消"), MochiDialogActionRole.Cancel) {},
            MochiDialogAction(tr("删除"), MochiDialogActionRole.Destructive) {},
        ),
    )
    MochiDialog(
        visible = open == 2,
        onDismissRequest = close,
        title = tr("允许「相机」访问你的照片？"),
        message = tr("用来保存你拍的照片，以及从相册里挑一张做头像。"),
        icon = { AppIcon(DemoIcons.CAMERA, Tone.Primary.tile(), 64.dp, corner = 16.dp) },
        actions = persistentListOf(
            MochiDialogAction(tr("允许完全访问"), MochiDialogActionRole.Primary) {},
            MochiDialogAction(tr("限制访问…")) {},
            MochiDialogAction(tr("不允许"), MochiDialogActionRole.Cancel) {},
        ),
    )
    MochiDialog(
        visible = open == 3,
        onDismissRequest = close,
        title = tr("已加入网络"),
        message = tr("下次在范围内会自动连接「HONOR-1059」。"),
        actions = persistentListOf(MochiDialogAction(tr("好"), MochiDialogActionRole.Primary) {}),
    )
    MochiDialog(
        visible = draftOpen,
        title = tr("保存这篇草稿？", "Save this draft?", "¿Guardar este borrador?"),
        actions = persistentListOf(
            MochiDialogAction(tr("不保存", "Don't save", "No guardar"), MochiDialogActionRole.Destructive) { draftResult = 2 },
            MochiDialogAction(tr("保存", "Save", "Guardar"), MochiDialogActionRole.Primary) { draftResult = 1 },
        ),
        onDismiss = { reason ->
            draftOpen = false
            if (reason != MochiDialogDismissReason.Action) draftResult = 3
        },
        dismissOnOutsideTap = true,
    )
    MochiConfirmationDialog(
        visible = sheet,
        onDismissRequest = { sheet = false },
        actions = persistentListOf(
            MochiDialogAction(tr("存储到文件")) {},
            MochiDialogAction(tr("拷贝链接")) {},
            MochiDialogAction(tr("删除"), MochiDialogActionRole.Destructive) {},
            MochiDialogAction(tr("取消"), MochiDialogActionRole.Cancel) {},
        ),
        title = tr("要怎么处理这个文稿？"),
    )
}
