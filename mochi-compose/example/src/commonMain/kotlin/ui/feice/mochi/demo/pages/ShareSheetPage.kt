// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiShareAction
import ui.feice.mochi.basic.MochiShareContact
import ui.feice.mochi.basic.MochiSharePreview
import ui.feice.mochi.basic.MochiShareSheet
import ui.feice.mochi.basic.MochiShareSheetDefaults
import ui.feice.mochi.basic.MochiShareTarget
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.basic.rememberSaveableMochiSheetState
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

private enum class SharePreset(val icon: DemoIcon, val tone: Tone) {
    Photo(DemoIcons.IMAGE, Tone.Primary),
    Document(DemoIcons.NOTE, Tone.Secondary),
    WebLink(DemoIcons.BROWSER, Tone.Tertiary),
    ;

    val label: String
        get() = when (this) {
            Photo -> tr("照片")
            Document -> tr("文档")
            WebLink -> tr("链接")
        }

    val title: String
        get() = when (this) {
            Photo -> tr("IMG_4821.HEIC")
            Document -> tr("旅行预算表.pdf")
            WebLink -> "fieldjournal.org/trails"
        }

    val subtitle: String
        get() = when (this) {
            Photo -> tr("4032 × 3024，实况照片")
            Document -> tr("PDF 文档，共 6 页")
            WebLink -> tr("杭州周边徒步路线")
        }

    val optionsLabel: String
        get() = when (this) {
            Photo -> tr("选项")
            Document -> tr("格式")
            WebLink -> tr("发送方式")
        }
}

@Immutable
private class ActionMeta(
    val id: String,
    val label: String,
    val subtitle: String? = null,
    val group: Int = 0,
    val destructive: Boolean = false,
    val icon: DemoIcon,
)

private val DefaultPinnedIds = listOf("copy", "save", "qrcode")
private val DefaultUnpinnedIds = listOf("bookmark", "pin-home", "find", "print", "hide")

private val AllActionCatalog get() = listOf(
    ActionMeta("copy", tr("拷贝"), group = 0, icon = DemoIcons.COPY),
    ActionMeta("save", tr("存储到文件"), subtitle = tr("云盘或本地文件夹"), group = 0, icon = DemoIcons.NOTE),
    ActionMeta("qrcode", tr("生成二维码"), group = 0, icon = DemoIcons.QR_CODE),
    ActionMeta("bookmark", tr("添加书签"), group = 1, icon = DemoIcons.STAR),
    ActionMeta("pin-home", tr("添加到主屏幕"), group = 1, icon = DemoIcons.PIN),
    ActionMeta("find", tr("在页面中查找"), group = 1, icon = DemoIcons.SEARCH),
    ActionMeta("print", tr("打印"), group = 2, icon = DemoIcons.SCAN),
    ActionMeta("hide", tr("不感兴趣"), group = 2, destructive = true, icon = DemoIcons.FLAG),
).associateBy { it.id }

/** 分享面板 */
@Composable
fun ShareSheetPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val sheetState = rememberSaveableMochiSheetState()
    val toastState = rememberMochiToastState()
    val cs = MochiTheme.colorScheme

    var preset by rememberSaveable { mutableStateOf(SharePreset.Photo) }
    var dismissOnSelect by rememberSaveable { mutableStateOf(true) }
    var showContacts by rememberSaveable { mutableStateOf(true) }
    var pinnedIds by rememberSaveable { mutableStateOf(DefaultPinnedIds) }
    var unpinnedIds by rememberSaveable { mutableStateOf(DefaultUnpinnedIds) }

    val contacts = remember(cs) {
        persistentListOf(
            MochiShareContact(
                id = "lin",
                name = tr("林知夏"),
                channelLabel = tr("隔空投送"),
                avatar = {
                    MochiAvatar(
                        initials = tr("知夏"),
                        size = MochiShareSheetDefaults.ContactAvatarSize,
                        background = SolidColor(cs.primaryContainer),
                        contentColor = cs.onPrimaryContainer,
                    )
                },
                badge = { AppIcon(DemoIcons.WIFI, Tone.Primary.tile(), size = 17.dp, corner = 8.5.dp) },
                onClick = { toastState.show(tr("已隔空投送给林知夏")) },
            ),
            MochiShareContact(
                id = "zhou",
                name = tr("周予安"),
                channelLabel = tr("信息"),
                avatar = {
                    MochiAvatar(
                        initials = tr("予安"),
                        size = MochiShareSheetDefaults.ContactAvatarSize,
                        background = SolidColor(cs.secondaryContainer),
                        contentColor = cs.onSecondaryContainer,
                    )
                },
                badge = { AppIcon(DemoIcons.CHAT, Tone.Secondary.tile(), size = 17.dp, corner = 8.5.dp) },
                onClick = { toastState.show(tr("已发送给周予安")) },
            ),
            MochiShareContact(
                id = "group",
                name = tr("周末徒步群"),
                channelLabel = tr("信息"),
                avatar = {
                    MochiAvatar(
                        initials = tr("徒步"),
                        size = MochiShareSheetDefaults.ContactAvatarSize,
                        background = SolidColor(cs.tertiaryContainer),
                        contentColor = cs.onTertiaryContainer,
                    )
                },
                badge = { AppIcon(DemoIcons.CHAT, Tone.Secondary.tile(), size = 17.dp, corner = 8.5.dp) },
                onClick = { toastState.show(tr("已转发到周末徒步群")) },
            ),
            MochiShareContact(
                id = "chen",
                name = tr("陈默"),
                channelLabel = tr("附近的设备"),
                avatar = {
                    MochiAvatar(
                        initials = tr("陈默", "CM", "CM"),
                        size = MochiShareSheetDefaults.ContactAvatarSize,
                        background = SolidColor(cs.surfaceContainerHighest),
                        contentColor = cs.onSurface,
                    )
                },
                badge = { AppIcon(DemoIcons.PHONE, Tone.Primary.tile(), size = 17.dp, corner = 8.5.dp) },
                onClick = { toastState.show(tr("正在发送给陈默")) },
            ),
            MochiShareContact(
                id = "su",
                name = tr("苏晚"),
                channelLabel = tr("信息"),
                avatar = { MochiAvatar(initials = tr("苏晚", "SW", "SW"), size = MochiShareSheetDefaults.ContactAvatarSize) },
                badge = { AppIcon(DemoIcons.CHAT, Tone.Secondary.tile(), size = 17.dp, corner = 8.5.dp) },
                onClick = { toastState.show(tr("已发送给苏晚")) },
            ),
        )
    }

    val targets = remember {
        persistentListOf(
            MochiShareTarget(
                id = "airdrop",
                label = tr("隔空投送"),
                icon = {
                    AppIcon(
                        glyph = DemoIcons.WIFI,
                        colors = Tone.Primary.tile(),
                        size = MochiShareSheetDefaults.TargetIconSize,
                        corner = MochiShareSheetDefaults.TargetIconCorner,
                    )
                },
                onClick = { toastState.show(tr("已打开隔空投送")) },
            ),
            MochiShareTarget(
                id = "messages",
                label = tr("信息"),
                icon = {
                    AppIcon(
                        glyph = DemoIcons.CHAT,
                        colors = Tone.Secondary.tile(),
                        size = MochiShareSheetDefaults.TargetIconSize,
                        corner = MochiShareSheetDefaults.TargetIconCorner,
                    )
                },
                onClick = { toastState.show(tr("已新建信息")) },
            ),
            MochiShareTarget(
                id = "notes",
                label = tr("备忘录"),
                icon = {
                    AppIcon(
                        glyph = DemoIcons.NOTE,
                        colors = Tone.Tertiary.tile(),
                        size = MochiShareSheetDefaults.TargetIconSize,
                        corner = MochiShareSheetDefaults.TargetIconCorner,
                    )
                },
                onClick = { toastState.show(tr("已存到备忘录")) },
            ),
            MochiShareTarget(
                id = "link-share",
                label = tr("拷贝链接"),
                icon = {
                    AppIcon(
                        glyph = DemoIcons.LINK,
                        colors = Tone.Neutral.tile(),
                        size = MochiShareSheetDefaults.TargetIconSize,
                        corner = MochiShareSheetDefaults.TargetIconCorner,
                    )
                },
                onClick = { toastState.show(tr("已拷贝链接")) },
            ),
            MochiShareTarget(
                id = "browser",
                label = tr("浏览器"),
                icon = {
                    AppIcon(
                        glyph = DemoIcons.BROWSER,
                        colors = Tone.Primary.tile(),
                        size = MochiShareSheetDefaults.TargetIconSize,
                        corner = MochiShareSheetDefaults.TargetIconCorner,
                    )
                },
                onClick = { toastState.show(tr("已在浏览器中打开")) },
            ),
        )
    }

    val actions = remember(pinnedIds, unpinnedIds, preset) {
        buildList {
            for (id in pinnedIds) {
                val meta = AllActionCatalog[id] ?: continue
                add(
                    MochiShareAction(
                        id = meta.id,
                        label = meta.label,
                        subtitle = meta.subtitle,
                        destructive = meta.destructive,
                        pinned = true,
                        group = meta.group,
                        icon = { tint -> Glyph(meta.icon, tint) },
                        onClick = { toastState.show(tr("已执行「${meta.label}」", "${meta.label} done", "${meta.label}: hecho")) },
                    ),
                )
            }
            for (id in unpinnedIds) {
                val meta = AllActionCatalog[id] ?: continue
                add(
                    MochiShareAction(
                        id = meta.id,
                        label = meta.label,
                        subtitle = meta.subtitle,
                        destructive = meta.destructive,
                        pinned = false,
                        group = meta.group,
                        icon = { tint -> Glyph(meta.icon, tint) },
                        onClick = { toastState.show(tr("已执行「${meta.label}」", "${meta.label} done", "${meta.label}: hecho")) },
                    ),
                )
            }
        }.toImmutableList()
    }

    val preview = remember(preset) {
        MochiSharePreview(
            title = preset.title,
            subtitle = preset.subtitle,
            optionsLabel = preset.optionsLabel,
            onOptionsClick = {
                toastState.show(tr("已打开${preset.optionsLabel}", "Opened ${preset.optionsLabel}", "${preset.optionsLabel} abierto"))
            },
            thumbnail = {
                AppIcon(
                    glyph = preset.icon,
                    colors = preset.tone.tile(),
                    size = MochiShareSheetDefaults.PreviewThumbnailSize,
                    corner = MochiShareSheetDefaults.PreviewThumbnailCorner,
                )
            },
        )
    }

    val orderModified = pinnedIds != DefaultPinnedIds || unpinnedIds != DefaultUnpinnedIds

    Box(modifier.fillMaxSize()) {
        DemoPanelsPage(entry, Modifier.mochiSheetBackdrop(sheetState)) {
            panel("preview") {
                DemoSection(
                    title = tr("分享内容"),
                    footer = tr("往上拉展开全屏，点面板底部的「编辑操作…」调整常用项。"),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AppIcon(preset.icon, preset.tone.tile(), size = 52.dp, corner = 14.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                preset.title,
                                style = MochiTheme.textStyles.body.emphasized(),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                preset.subtitle,
                                style = MochiTheme.textStyles.footnote,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    MochiIconButton(
                        onClick = { sheetState.show() },
                        modifier = Modifier.align(Alignment.CenterHorizontally).semantics { contentDescription = tr("分享") },
                        style = MochiButtonStyle.Filled,
                    ) { Glyph(DemoIcons.SHARE, LocalContentColor.current) }
                }
            }

            panel("settings") {
                DemoSettingsSection(tr("设置")) {
                    Toggles(
                        label = tr("内容"),
                        options = SharePreset.entries.map { it.label to it },
                        value = preset,
                        onChange = { preset = it },
                    )
                    MochiListRow(
                        title = tr("显示最近联系人"),
                        trailing = { MochiSwitch(showContacts, { showContacts = it }) },
                    )
                    MochiListRow(
                        title = tr("点选后自动关闭"),
                        trailing = { MochiSwitch(dismissOnSelect, { dismissOnSelect = it }) },
                    )
                }
            }

            panel("favorites") {
                MochiListSection(
                    header = tr("常用操作"),
                ) {
                    if (pinnedIds.isEmpty()) {
                        MochiListRow(title = tr("没有常用操作"), enabled = false)
                    } else {
                        pinnedIds.forEachIndexed { idx, id ->
                            val meta = AllActionCatalog[id] ?: return@forEachIndexed
                            MochiListRow(
                                title = meta.label,
                                value = tr("第 ${idx + 1} 项", "#${idx + 1}", "N.º ${idx + 1}"),
                                leading = { Glyph(meta.icon, cs.primary) },
                            )
                        }
                    }
                    if (orderModified) {
                        MochiListButton(
                            text = tr("恢复默认顺序"),
                            onClick = {
                                pinnedIds = DefaultPinnedIds
                                unpinnedIds = DefaultUnpinnedIds
                                toastState.show(tr("已恢复默认顺序"))
                            },
                        )
                    }
                }
            }
        }

        MochiShareSheet(
            state = sheetState,
            preview = preview,
            contacts = if (showContacts) contacts else persistentListOf(),
            targets = targets,
            actions = actions,
            dismissOnSelect = dismissOnSelect,
            onActionsOrderChange = { updated ->
                pinnedIds = updated.filter { it.pinned }.map { it.id }
                unpinnedIds = updated.filter { !it.pinned }.map { it.id }
            },
        )

        MochiToastHost(toastState)
    }
}
