// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoFooterSlot
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.rememberDemoList
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.rememberDemoNavigation
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListDisclosure
import ui.feice.mochi.list.MochiListIconTile
import ui.feice.mochi.list.MochiListInputRow
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionFooter
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.list.mochiListDivider
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.mochiReorderable
import ui.feice.mochi.list.rememberMochiReorderState
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.rememberMochiHaptics

internal const val HapticPreviewRoute = "haptics"

@Composable
internal fun HapticPreview() {
    val haptics = rememberMochiHaptics()
    MochiLazyCompactTitleScaffold(
        title = tr("触感反馈"),
        navigationIcon = { DemoNavigationButtons() },
    ) {
        item {
            MochiListSection(
                footer = tr(
                    "点按一项体验振动。实际反馈取决于设备和系统设置。",
                    "Tap a row to try it. Feedback depends on your device and system settings.",
                    "Toca una opción para probarla. La vibración depende del dispositivo y de los ajustes del sistema.",
                ),
            ) {
                MochiListButton(tr("滑过选项或刻度"), onClick = haptics::tick)
                MochiListButton(tr("长按呼出"), onClick = haptics::longPress)
                MochiListButton(tr("越过阈值"), onClick = haptics::threshold)
                MochiListButton(tr("确认"), onClick = haptics::confirm)
                MochiListButton(tr("操作被拒绝", "Action rejected", "Acción rechazada"), onClick = haptics::reject)
            }
        }
    }
}

/** 每组独立演示一种列表布局或手势。分组按需加载，保留各组的分隔线和边界。 */
@Suppress("MochiTooManyCards")
@Composable
fun ListPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = rememberDemoNavigation()
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var notify by rememberSaveable { mutableIntStateOf(1) }
    var loadingRow by rememberSaveable { mutableIntStateOf(-1) }
    var bluetooth by rememberSaveable { mutableStateOf(true) }
    var display by rememberSaveable { mutableStateOf(false) }
    var notifyOpen by rememberSaveable { mutableStateOf(true) }
    val mails = rememberDemoList { Mails.toList() }
    var removed by rememberSaveable { mutableIntStateOf(0) }
    val read = rememberDemoList<String> { emptyList() }
    val flagged = rememberDemoList<String> { emptyList() }
    val pinned = rememberDemoList<String> { emptyList() }

    LaunchedEffect(loadingRow) {
        if (loadingRow >= 0) {
            delay(1800)
            loadingRow = -1
        }
    }

    var boldText by rememberSaveable { mutableStateOf(false) }
    val order = rememberDemoList { listOf(tr("相机"), tr("照片"), tr("备忘录"), tr("日历"), tr("天气")) }
    val reorder = rememberMochiReorderState { from, to -> order.add(to, order.removeAt(from)) }
    val storageTitleStyle = remember(ts.titleMedium) { ts.titleMedium.emphasized() }
    DemoPage(entry, modifier) {
        demoItem {
            MochiListCard {
                Column(
                    Modifier
                        .mochiListDivider(16.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(tr("储存空间快满了"), style = storageTitleStyle, modifier = Modifier.weight(1f).alignByBaseline())
                        Text(
                            tr("58.2 / 64 GB", "58.2 / 64 GB", "58,2 / 64 GB"),
                            style = ts.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    MochiProgressBar(0.91f)
                    Text(tr("照片暂停同步。清理一些大文件，或者把旧照片移到电脑上。"), style = ts.bodyMedium, color = cs.onSurfaceVariant)
                }
                MochiListRow(tr("查看大文件"), onClick = {}, colors = MochiListDefaults.colors(content = cs.primary), chevron = true)
            }
        }
        demoItem {
            MochiListSection(header = tr("设置")) {
                val neutralTile = Tone.Neutral.tile()
                MochiListRow(
                    tr("无线局域网"),
                    onClick = {},
                    value = "HONOR-1059",
                    chevron = true,
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        MochiListIconTile(
                            containerColor = neutralTile.container,
                            contentColor = neutralTile.content,
                        ) {
                            Glyph(DemoIcons.WIFI, LocalContentColor.current, size = 17, filled = true)
                        }
                    },
                )
                MochiListRow(
                    tr("蓝牙"),
                    trailing = { MochiSwitch(bluetooth, { bluetooth = it }) },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        MochiListIconTile(
                            containerColor = neutralTile.container,
                            contentColor = neutralTile.content,
                        ) {
                            Glyph(DemoIcons.BLUETOOTH, LocalContentColor.current, size = 17, filled = true)
                        }
                    },
                )
                MochiListRow(
                    tr("勿扰模式"),
                    onClick = {},
                    value = tr("关闭"),
                    chevron = true,
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        MochiListIconTile(
                            containerColor = neutralTile.container,
                            contentColor = neutralTile.content,
                        ) {
                            Glyph(DemoIcons.MOON, LocalContentColor.current, size = 17, filled = true)
                        }
                    },
                )
            }
        }
        demoItem {
            SymbolIconSection(boldText, onBoldChange = { boldText = it })
        }
        demoItem { ProxySection() }
        demoItem {
            MochiListSection(header = tr("可展开")) {
                MochiListDisclosure(tr("显示与亮度"), display, { display = it }, value = tr("自动")) {
                    MochiListRow(tr("浅色"), checked = true)
                    MochiListRow(tr("深色"))
                    MochiListRow(tr("自动"), value = tr("日落到日出"))
                }
                MochiListDisclosure(tr("通知"), notifyOpen, { notifyOpen = it }) {
                    MochiListRow(tr("锁定屏幕"), value = tr("列表"))
                    MochiListRow(tr("横幅风格"), value = tr("临时"))
                }
            }
        }
        demoItem {
            MochiListSection(header = tr("我的设备")) {
                Devices.forEachIndexed { i, (name, model, icon) ->
                    MochiListRow(
                        name,
                        subtitle = model,
                        onClick = { loadingRow = i },
                        loading = loadingRow == i,
                        chevron = loadingRow != i,
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = {
                            AppIcon(icon, Tone.Neutral.tile(), MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner)
                        },
                    )
                }
            }
        }
        demoItem {
            Column(Modifier.fillMaxWidth()) {
                MochiListSection(header = tr("通知方式")) {
                    NotifyModes.forEachIndexed { i, label ->
                        MochiListRow(label, onClick = { notify = i }, checked = notify == i)
                    }
                }
                DemoFooterSlot(NotifyFooters[notify])
            }
        }
        demoItem {
            Column(Modifier.fillMaxWidth()) {
                MochiListSection(header = tr("左滑操作")) {
                    mails.forEach { mail ->
                        key(mail.first) {
                            val isFlagged = mail.first in flagged
                            val isRead = mail.first in read
                            val isPinned = mail.first in pinned
                            val actions = remember(mail, isFlagged, cs.error, cs.tertiary, cs.onTertiary) {
                                listOf(
                                    MochiSwipeAction(tr("删除"), cs.error, onClick = {
                                        mails.remove(mail)
                                        removed++
                                    }, removesRow = true),
                                    MochiSwipeAction(if (isFlagged) tr("取消标记") else tr("标记"), cs.tertiary, onClick = {
                                        if (!flagged.remove(mail.first)) flagged.add(mail.first)
                                    }, contentColor = cs.onTertiary),
                                )
                            }
                            val leadingActions = remember(mail, isRead, isPinned, cs.primary, cs.onPrimary, cs.secondary, cs.onSecondary) {
                                listOf(
                                    MochiSwipeAction(if (isRead) tr("未读") else tr("已读"), cs.primary, onClick = {
                                        if (!read.remove(mail.first)) read.add(mail.first)
                                    }, contentColor = cs.onPrimary),
                                    MochiSwipeAction(if (isPinned) tr("取消置顶") else tr("置顶"), cs.secondary, onClick = {
                                        if (!pinned.remove(mail.first)) pinned.add(mail.first)
                                    }, contentColor = cs.onSecondary),
                                )
                            }
                            MochiSwipeRow(
                                actions = actions,
                                leadingActions = leadingActions,
                                dividerInset = MochiListDefaults.TextRowPadding,
                            ) {
                                MochiListRow(
                                    mail.first,
                                    subtitle = mail.second,
                                    value = mail.third,
                                    onClick = {},
                                    titleTrailing = { MailUnreadIndicator(unread = !isRead) },
                                    status = {
                                        MailStatusChips(
                                            pinned = isPinned,
                                            flagged = isFlagged,
                                        )
                                    },
                                )
                            }
                        }
                    }
                    if (mails.isEmpty()) {
                        MochiListRow(tr("全部删完了"), onClick = {
                            mails.addAll(Mails)
                            removed = 0
                        }, value = tr("恢复"), colors = MochiListDefaults.colors(secondary = cs.primary))
                    }
                }
                DemoFooterSlot(
                    if (removed ==
                        0
                    ) {
                        tr("往左或往右滑一行；左滑到底直接删除。")
                    } else {
                        tr("删了 $removed 封", "Deleted messages: $removed", "Mensajes eliminados: $removed")
                    },
                )
            }
        }
        demoItem {
            Column(Modifier.fillMaxWidth()) {
                MochiListSectionHeader(tr("拖动排序"))
                val listColors = MochiListDefaults.colors()
                MochiListCard(colors = listColors, showDividers = !reorder.isDragging) {
                    order.forEachIndexed { i, name ->
                        key(name) {
                            MochiListRow(
                                name,
                                modifier = Modifier.mochiReorderable(reorder, name, i, listColors.container),
                                value = tr("第 ${i + 1} 个", "Item ${i + 1}", "Elemento ${i + 1}"),
                            )
                        }
                    }
                }
                MochiListSectionFooter(tr("长按一行后上下拖。"))
            }
        }
        demoItem {
            MochiListSection(header = tr("触感")) {
                MochiListRow(
                    tr("触感反馈"),
                    subtitle = tr("试听各类操作震动"),
                    chevron = true,
                    onClick = { nav.open(HapticPreviewRoute) },
                )
            }
        }
        mochiListSection(
            "lazy-contacts",
            header = tr("懒加载分组"),
        ) {
            rows(LazyContacts, key = { it }) { i ->
                MochiListRow(
                    tr("联系人 ${i + 1}", "Contact ${i + 1}", "Contacto ${i + 1}"),
                    subtitle = if (i % 3 == 0) tr("常用联系人") else null,
                    value = if (i % 4 == 1) tr("工作") else null,
                    chevron = true,
                    onClick = {},
                )
            }
        }
        demoItem {
            MochiListCard { MochiListButton(tr("退出登录"), onClick = {}, destructive = true, centered = true) }
        }
    }
}

// 关闭粗体时不套嵌套 MochiTheme；切换时用 movableContentOf 保住开关动画
@Composable
private fun SymbolIconSection(boldText: Boolean, onBoldChange: (Boolean) -> Unit) {
    val currentOnBoldChange by rememberUpdatedState(onBoldChange)
    val baseStyles = MochiTheme.textStyles
    val boldStyles = remember(baseStyles) { baseStyles.copy(body = baseStyles.body.copy(fontWeight = FontWeight.SemiBold)) }
    val sectionContent = remember {
        movableContentOf { isBold: Boolean ->
            MochiListSection(header = tr("符号图标")) {
                MochiListRow(
                    tr("粗体文字"),
                    trailing = { MochiSwitch(isBold, { currentOnBoldChange(it) }) },
                    leading = { Glyph(DemoIcons.NOTE, LocalContentColor.current) },
                )
                SymbolRows.forEach { (label, icon) ->
                    MochiListRow(
                        label,
                        onClick = {},
                        chevron = true,
                        leading = { Glyph(icon, LocalContentColor.current) },
                    )
                }
            }
        }
    }
    if (boldText) {
        MochiTheme(
            colors = MochiTheme.colorScheme,
            textStyles = boldStyles,
            shapes = MochiTheme.shapes,
            motionScheme = MochiTheme.motionScheme,
            systemBarAppearance = false,
            materials = MochiTheme.materials,
        ) {
            sectionContent(true)
        }
    } else {
        sectionContent(false)
    }
}

@Composable
private fun ProxySection() {
    var host by rememberSaveable { mutableStateOf("192.168.1.20") }
    var port by rememberSaveable { mutableIntStateOf(7890) }
    val portError = tr("请输入 1 到 65535", "Enter 1 to 65535", "Introduce de 1 a 65535")
    MochiListSection(header = tr("代理", "Proxy", "Proxy")) {
        MochiListInputRow(
            title = tr("服务器", "Server", "Servidor"),
            value = host,
            onConfirm = { host = it.trim() },
            valueText = host.ifEmpty { tr("未设置", "Not set", "Sin definir") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        MochiListInputRow(
            title = tr("端口", "Port", "Puerto"),
            value = port.toString(),
            onConfirm = { port = it.toInt() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            inputFilter = { it.filter { c -> c in '0'..'9' }.take(5) },
            validate = { if (it.toIntOrNull() in 1..65535) null else portError },
        )
    }
}

private val LazyContacts = List(100) { it }
private val NotifyModes get() = listOf(tr("关闭"), tr("通知"), tr("询问"))
private val MarkSpring = MochiMotions.responseSpring(0.3f, 0.6f)

private val Devices get() = listOf(
    Triple("MacBook Pro", tr("MacBook Pro 13 英寸"), DemoIcons.LAPTOP),
    Triple("REDMI K90 Pro Max", "25102RKBEC", DemoIcons.PHONE),
    Triple("Windows", "Windows", DemoIcons.DESKTOP),
)

private val NotifyFooters get() = listOf(
    tr("不会自动加入网络，也不会通知。"),
    tr("自动加入已知网络；没有已知网络时，通知你有可用网络。"),
    tr("每次都会先问你。"),
)

private val Mails get() = arrayOf(
    Triple(tr("周末采购清单"), tr("牛奶、燕麦、电池、厨房纸"), tr("昨天")),
    Triple(tr("读书笔记"), tr("示能和意符的区别，第 1 章"), tr("周三")),
    Triple(tr("航班提醒"), tr("明早 8:40 起飞，记得提前值机"), tr("周二")),
)

/** 置顶、标记状态胶囊 */
@Composable
internal fun MailStatusChips(pinned: Boolean, flagged: Boolean) {
    val cs = MochiTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        MochiRoomVisibility(pinned) {
            MochiListStatusChip(tr("置顶"), Modifier.padding(start = 6.dp), icon = { Glyph(DemoIcons.PIN, it, size = 14, filled = true) })
        }
        MochiRoomVisibility(flagged) {
            MochiListStatusChip(
                tr("标记"),
                Modifier.padding(start = 6.dp),
                icon = { Glyph(DemoIcons.FLAG, it, size = 14, filled = true) },
                containerColor = cs.tertiary,
                contentColor = cs.onTertiary,
            )
        }
    }
}

/** 未读小点 */
@Composable
internal fun MailUnreadIndicator(unread: Boolean) {
    MarkDot(unread, MochiTheme.colorScheme.primary)
}

@Composable
private fun MarkDot(shown: Boolean, color: Color) {
    val kState = animateFloatAsState(if (shown) 1f else 0f, MarkSpring, label = "mark")
    val settledHidden by remember { derivedStateOf { kState.value == 0f } }
    val settledVisible by remember { derivedStateOf { kState.value == 1f } }
    if (settledHidden) {
        Spacer(Modifier.size(10.dp))
        return
    }
    Box(
        Modifier
            .size(10.dp)
            .then(
                if (settledVisible) {
                    Modifier
                } else {
                    Modifier.graphicsLayer {
                        val k = kState.value
                        scaleX = k
                        scaleY = k
                        alpha = k.coerceIn(0f, 1f)
                    }
                },
            )
            .background(color, CircleShape),
    )
}

private val SymbolRows get() = listOf(
    tr("收藏") to DemoIcons.STAR,
    tr("通知") to DemoIcons.BELL,
    tr("分享") to DemoIcons.SHARE,
    tr("链接") to DemoIcons.LINK,
)
