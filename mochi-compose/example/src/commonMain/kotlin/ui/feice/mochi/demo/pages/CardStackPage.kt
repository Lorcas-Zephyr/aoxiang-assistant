// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCardStack
import ui.feice.mochi.basic.MochiCardStackDefaults
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoFooterSlot
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.rememberDemoList
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.theme.MochiTheme

@Immutable
private data class DemoNotification(
    val id: Int,
    val app: String,
    val time: String,
    val title: String,
    val body: String,
    val icon: DemoIcon,
    val tone: Tone,
)

private data class NotificationTemplate(
    val app: String,
    val time: String,
    val title: String,
    val body: String,
    val icon: DemoIcon,
    val tone: Tone,
)

private val InitialTemplates get() = listOf(
    NotificationTemplate(
        app = tr("日历"),
        time = tr("刚刚"),
        title = tr("设计评审改至 15:30"),
        body = tr("地点在三楼东侧会议室，提纲和原型稿在共享文件夹里。"),
        icon = DemoIcons.CALENDAR,
        tone = Tone.Primary,
    ),
    NotificationTemplate(
        app = tr("驿站服务"),
        time = tr("6 分钟前"),
        title = tr("包裹已到南门快递柜"),
        body = tr("04 号格口，取件码 8392。"),
        icon = DemoIcons.HOME,
        tone = Tone.Secondary,
    ),
    NotificationTemplate(
        app = tr("云端备份"),
        time = tr("24 分钟前"),
        title = tr("夜间备份已完成"),
        body = tr("上传了 18 张照片和 2 份文稿，手机上腾出了 1.4 GB。"),
        icon = DemoIcons.LOCK,
        tone = Tone.Tertiary,
    ),
    NotificationTemplate(
        app = tr("居家环境"),
        time = tr("1 小时前"),
        title = tr("客厅空气净化器滤芯剩余 12%"),
        body = tr("按最近的使用时长，大约两周后需要更换。"),
        icon = DemoIcons.SUN,
        tone = Tone.Neutral,
    ),
)

private val IncomingTemplates get() = listOf(
    NotificationTemplate(
        app = tr("航班动态"),
        time = tr("刚刚"),
        title = tr("MU5108 登机口改为 B22"),
        body = tr("预计 18:10 准点起飞。"),
        icon = DemoIcons.PLANE,
        tone = Tone.Primary,
    ),
    NotificationTemplate(
        app = tr("音频设备"),
        time = tr("刚刚"),
        title = tr("耳机充电盒电量低于 15%"),
        body = tr("左耳 90%，右耳 88%。"),
        icon = DemoIcons.VOLUME_HIGH,
        tone = Tone.Secondary,
    ),
    NotificationTemplate(
        app = tr("无线网络"),
        time = tr("刚刚"),
        title = tr("已连接办公室 5GHz 网络"),
        body = tr("连接速率 640 Mbps。"),
        icon = DemoIcons.WIFI,
        tone = Tone.Neutral,
    ),
    NotificationTemplate(
        app = tr("文稿协作"),
        time = tr("刚刚"),
        title = tr("季度预算表收到 2 条批注"),
        body = tr("财务组核对了第三季度的差旅和采购明细，请确认改动。"),
        icon = DemoIcons.NOTE,
        tone = Tone.Tertiary,
    ),
)

private fun buildInitialNotifications(): List<DemoNotification> = (1..InitialTemplates.size).map(::notificationForId)

private fun notificationForId(id: Int): DemoNotification {
    val initialCount = InitialTemplates.size
    val tpl = if (id <= initialCount) InitialTemplates[id - 1] else IncomingTemplates[(id - initialCount - 1) % IncomingTemplates.size]
    return DemoNotification(id, tpl.app, tpl.time, tpl.title, tpl.body, tpl.icon, tpl.tone)
}

/** 堆叠卡片 */
@Composable
fun CardStackPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val notifications = rememberDemoList(
        save = { it.id },
        restore = ::notificationForId,
    ) { buildInitialNotifications() }
    var nextId by rememberSaveable { mutableIntStateOf(InitialTemplates.size + 1) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var peekDpValue by rememberSaveable { mutableIntStateOf(9) }
    var clearGroupOnSwipe by rememberSaveable { mutableStateOf(true) }
    var lastFeedback by rememberSaveable { mutableStateOf<String?>(null) }

    val snapshotList: ImmutableList<DemoNotification> = notifications.toImmutableList()
    var lastNonEmpty by remember { mutableStateOf(snapshotList) }
    if (snapshotList.isNotEmpty()) {
        lastNonEmpty = snapshotList
    }

    LaunchedEffect(snapshotList.isEmpty()) {
        if (snapshotList.isEmpty() && expanded) {
            expanded = false
        }
    }

    fun pushNotification() {
        val added = notificationForId(nextId++)
        notifications.add(0, added)
        lastFeedback = tr("已收到「${added.title}」", "Received “${added.title}”", "Recibida: «${added.title}»")
    }

    fun resetAll() {
        notifications.clear()
        notifications.addAll(buildInitialNotifications())
        expanded = false
        lastFeedback = tr("已恢复示例通知")
    }

    DemoPanelsPage(entry, modifier) {
        panel {
            Column(Modifier.fillMaxWidth()) {
                DemoSection(tr("通知中心"), container = false, cards = true) {
                    MochiBlurCrossfade(snapshotList.isEmpty(), Modifier.fillMaxWidth()) { empty ->
                        if (empty) {
                            MochiEmptyState(
                                title = tr("没有未读通知"),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                message = tr("新通知会按时间堆叠在这里。"),
                                icon = { Glyph(DemoIcons.BELL, cs.onSurfaceVariant, size = 48) },
                                action = {
                                    MochiButton(
                                        onClick = ::resetAll,
                                        style = MochiButtonStyle.Tonal,
                                    ) {
                                        Text(tr("恢复示例"))
                                    }
                                },
                            )
                        } else {
                            val activeItems = if (snapshotList.isNotEmpty()) snapshotList else lastNonEmpty
                            MochiCardStack(
                                items = activeItems,
                                expanded = expanded,
                                onExpandedChange = { next ->
                                    expanded = next
                                    val n = activeItems.size
                                    lastFeedback = if (next) {
                                        tr("共 $n 条通知", "Notifications: $n", "Notificaciones: $n")
                                    } else {
                                        tr("已收起")
                                    }
                                },
                                key = { it.id },
                                title = tr("通知中心"),
                                collapseLabel = tr("收起"),
                                peekOffset = peekDpValue.dp,
                                onCardClick = { item ->
                                    lastFeedback = tr("已打开「${item.title}」", "Opened “${item.title}”", "Abierta: «${item.title}»")
                                },
                                onDismiss = { item ->
                                    notifications.remove(item)
                                    lastFeedback = tr("已清除「${item.title}」", "Cleared “${item.title}”", "Borrada: «${item.title}»")
                                },
                                onDismissAll = if (clearGroupOnSwipe) {
                                    {
                                        val n = notifications.size
                                        notifications.clear()
                                        expanded = false
                                        lastFeedback = tr("已清除全部 $n 条通知", "Cleared all ($n)", "Todas borradas ($n)")
                                    }
                                } else {
                                    null
                                },
                            ) { item ->
                                NotificationCardBody(item)
                            }
                        }
                    }
                }
                DemoFooterSlot(
                    lastFeedback ?: tr("点卡片展开列表，左右滑动清除。"),
                )
            }
        }

        panel {
            DemoSection(null, container = false) {
                MochiButtonGroup(Modifier.fillMaxWidth()) {
                    MochiButton(
                        onClick = ::pushNotification,
                        modifier = Modifier.weight(1f),
                        style = MochiButtonStyle.Filled,
                    ) {
                        Text(tr("发送一条"))
                    }
                    MochiButton(
                        onClick = ::resetAll,
                        modifier = Modifier.weight(1f),
                        style = MochiButtonStyle.Tonal,
                    ) {
                        Text(tr("重置"))
                    }
                }
            }
            DemoSettingsSection(
                title = tr("设置"),
            ) {
                Toggles(
                    label = tr("状态"),
                    options = listOf(tr("折叠") to false, tr("展开") to true),
                    value = expanded,
                    onChange = { next ->
                        if (notifications.isNotEmpty()) {
                            expanded = next
                        }
                    },
                )
                Toggles(
                    label = tr("露边间距"),
                    options = listOf(
                        tr("紧凑") to 6,
                        tr("标准") to MochiCardStackDefaults.PeekOffset.value.toInt(),
                        tr("宽松") to 12,
                    ),
                    value = peekDpValue,
                    onChange = { peekDpValue = it },
                )
                Toggles(
                    label = tr("折叠横滑"),
                    options = listOf(tr("整组清除") to true, tr("只删顶卡") to false),
                    value = clearGroupOnSwipe,
                    onChange = { clearGroupOnSwipe = it },
                )
            }
        }
    }
}

@Composable
private fun NotificationCardBody(item: DemoNotification) {
    val cs = MochiTheme.colorScheme
    val subhead = MochiTheme.textStyles.subhead
    val footnote = MochiTheme.textStyles.footnote
    val titleStyle = remember(subhead) { subhead.copy(fontWeight = FontWeight.SemiBold) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AppIcon(
            glyph = item.icon,
            colors = item.tone.tile(),
            size = 38.dp,
            corner = 10.dp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.app,
                    style = footnote,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = item.time,
                    style = footnote,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = item.title,
                style = titleStyle,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.body,
                style = subhead,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
