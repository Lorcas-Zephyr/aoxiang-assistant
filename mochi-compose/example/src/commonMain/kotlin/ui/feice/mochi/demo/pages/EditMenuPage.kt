// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiEditMenu
import ui.feice.mochi.basic.MochiEditMenuItem
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiEditMenu
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.copyFeedback
import ui.feice.mochi.demo.rememberDemoActions
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private enum class AnchorSpot {
    Top,
    Start,
    End,
    Bottom,
    ;

    val label: String
        get() = when (this) {
            Top -> tr("顶部")
            Start -> tr("靠左")
            End -> tr("靠右")
            Bottom -> tr("底部")
        }
}

private val BubbleShape = MochiRoundedRectangle(18.dp)

private val IncomingMessage get() = tr("航班提前了半小时落地，我已经到行李转盘这儿了。")
private const val IncomingTranslation =
    "The flight landed half an hour early. I'm already at the baggage claim."
private val OutgoingMessage get() = tr("这么快！我在到达层 3 号门外等你。")

/** 编辑菜单 */
@Composable
fun EditMenuPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val actions = rememberDemoActions()

    var draft by rememberSaveable {
        mutableStateOf(tr("明天下午三点去牙科诊所复查，记得带上拍过的片子和医保卡。"))
    }
    var showIcons by rememberSaveable { mutableStateOf(false) }
    var showArrow by rememberSaveable { mutableStateOf(false) }
    var incomingTranslated by rememberSaveable { mutableStateOf(false) }
    var incomingStarred by rememberSaveable { mutableStateOf(false) }
    var outgoingDeleted by rememberSaveable { mutableStateOf(false) }
    var bubbleFeedback by rememberSaveable {
        mutableStateOf(tr("长按气泡弹出菜单，按住滑动选操作，点箭头翻页。"))
    }
    var activeSpot by rememberSaveable { mutableStateOf<AnchorSpot?>(null) }
    var spotFeedback by rememberSaveable {
        mutableStateOf(tr("点按钮弹出菜单；靠近屏幕顶边时会自动朝下展开。"))
    }

    val spotBounds = remember { Array(AnchorSpot.entries.size) { Rect.Zero } }

    val incomingActions = remember(showIcons, incomingStarred, incomingTranslated) {
        buildBubbleMenuItems(
            showIcons = showIcons,
            starred = incomingStarred,
            translated = incomingTranslated,
            canDelete = false,
            onCopy = {
                bubbleFeedback = actions.copyFeedback(IncomingMessage, tr("已拷贝消息"))
            },
            onAction = { action -> bubbleFeedback = tr("已选择「$action」", "Selected “$action”", "Seleccionaste «$action»") },
            onToggleStar = {
                incomingStarred = !incomingStarred
                bubbleFeedback = if (incomingStarred) tr("已收藏") else tr("已取消收藏")
            },
            onToggleTranslate = {
                incomingTranslated = !incomingTranslated
                bubbleFeedback = if (incomingTranslated) tr("已显示译文") else tr("已收起译文")
            },
            onDelete = {},
        )
    }

    val outgoingActions = remember(showIcons) {
        buildBubbleMenuItems(
            showIcons = showIcons,
            starred = false,
            translated = false,
            canDelete = true,
            onCopy = {
                bubbleFeedback = actions.copyFeedback(OutgoingMessage, tr("已拷贝消息"))
            },
            onAction = { action -> bubbleFeedback = tr("已选择「$action」", "Selected “$action”", "Seleccionaste «$action»") },
            onToggleStar = { bubbleFeedback = tr("已收藏") },
            onToggleTranslate = { bubbleFeedback = tr("已是中文，无需翻译") },
            onDelete = {
                outgoingDeleted = true
                bubbleFeedback = tr("已删除")
            },
        )
    }

    val manualActions: ImmutableList<MochiEditMenuItem> = remember(showIcons, activeSpot) {
        val spotName = activeSpot?.label ?: ""
        persistentListOf(
            MochiEditMenuItem(
                label = tr("剪切"),
                icon = menuIcon(showIcons, "scissors"),
            ) { spotFeedback = tr("$spotName：剪切", "$spotName: Cut", "$spotName: cortar") },
            MochiEditMenuItem(
                label = tr("拷贝"),
                icon = menuIcon(showIcons, "copy"),
            ) { spotFeedback = tr("$spotName：拷贝", "$spotName: Copy", "$spotName: copiar") },
            MochiEditMenuItem(
                label = tr("粘贴"),
                icon = menuIcon(showIcons, "clipboard"),
            ) { spotFeedback = tr("$spotName：粘贴", "$spotName: Paste", "$spotName: pegar") },
            MochiEditMenuItem(
                label = tr("全选"),
                icon = menuIcon(showIcons, "check-check"),
            ) { spotFeedback = tr("$spotName：全选", "$spotName: Select All", "$spotName: seleccionar todo") },
        )
    }

    DemoPanelsPage(entry, modifier) {
        panel(key = "text-toolbar") {
            DemoSection(
                title = tr("选中文字"),
                footer = tr("双击或拖动选择文字。"),
            ) {
                DemoTextToolbar(modifier = Modifier.fillMaxWidth(), arrow = showArrow) {
                    MochiTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = tr("输入或粘贴文字"),
                        singleLine = false,
                        maxLines = 4,
                    )
                }
            }
        }

        panel(key = "chat-bubbles") {
            DemoSection(
                title = tr("长按气泡"),
                animateHeight = true,
                footer = bubbleFeedback,
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Column(
                            Modifier
                                .widthIn(max = 284.dp)
                                .mochiEditMenu(items = incomingActions, arrow = showArrow)
                                .background(MochiDefaults.fill(), BubbleShape)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(IncomingMessage, style = MochiTheme.textStyles.body, color = cs.onSurface)
                            MochiRoomVisibility(visible = incomingTranslated, axis = MochiRoomAxis.Vertical) {
                                Text(
                                    IncomingTranslation,
                                    modifier = Modifier.padding(top = 6.dp),
                                    style = MochiTheme.textStyles.footnote,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            MochiRoomVisibility(visible = incomingStarred, axis = MochiRoomAxis.Vertical) {
                                Text(
                                    tr("已收藏"),
                                    modifier = Modifier.padding(top = 6.dp),
                                    style = MochiTheme.textStyles.footnote,
                                    color = cs.primary,
                                )
                            }
                        }
                    }

                    MochiBlurVisibility(visible = !outgoingDeleted, contentAlignment = Alignment.CenterEnd) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Box(
                                Modifier
                                    .widthIn(max = 284.dp)
                                    .mochiEditMenu(items = outgoingActions, arrow = showArrow)
                                    .background(cs.primary, BubbleShape)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(OutgoingMessage, style = MochiTheme.textStyles.body, color = cs.onPrimary)
                            }
                        }
                    }

                    MochiBlurVisibility(visible = outgoingDeleted, contentAlignment = Alignment.CenterEnd) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            MochiButton(
                                onClick = {
                                    outgoingDeleted = false
                                    bubbleFeedback = tr("已恢复消息")
                                },
                                style = MochiButtonStyle.Tonal,
                            ) {
                                Text(tr("恢复消息"))
                            }
                        }
                    }
                }
            }
        }

        panel(key = "anchor-positions") {
            DemoSection(
                title = tr("弹出位置"),
                footer = spotFeedback,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(188.dp),
                ) {
                    SpotButton(
                        spot = AnchorSpot.Top,
                        alignment = Alignment.TopCenter,
                        onBoundsChange = { spotBounds[AnchorSpot.Top.ordinal] = it },
                        onClick = { activeSpot = AnchorSpot.Top },
                    )
                    SpotButton(
                        spot = AnchorSpot.Start,
                        alignment = Alignment.CenterStart,
                        onBoundsChange = { spotBounds[AnchorSpot.Start.ordinal] = it },
                        onClick = { activeSpot = AnchorSpot.Start },
                    )
                    SpotButton(
                        spot = AnchorSpot.End,
                        alignment = Alignment.CenterEnd,
                        onBoundsChange = { spotBounds[AnchorSpot.End.ordinal] = it },
                        onClick = { activeSpot = AnchorSpot.End },
                    )
                    SpotButton(
                        spot = AnchorSpot.Bottom,
                        alignment = Alignment.BottomCenter,
                        onBoundsChange = { spotBounds[AnchorSpot.Bottom.ordinal] = it },
                        onClick = { activeSpot = AnchorSpot.Bottom },
                    )
                }
            }
        }

        panel(key = "display-options") {
            DemoSettingsSection(
                title = tr("样式"),
            ) {
                Toggles(
                    label = tr("菜单项"),
                    options = listOf(tr("纯文字") to false, tr("带图标") to true),
                    value = showIcons,
                    onChange = { showIcons = it },
                )
                Toggles(
                    label = tr("尖角"),
                    options = listOf(tr("关闭") to false, tr("开启") to true),
                    value = showArrow,
                    onChange = { showArrow = it },
                )
            }
        }
    }

    val currentSpot = activeSpot
    var lastSpotRect by remember { mutableStateOf(Rect.Zero) }
    if (currentSpot != null) {
        lastSpotRect = spotBounds[currentSpot.ordinal]
    }
    MochiEditMenu(
        visible = currentSpot != null,
        onDismissRequest = { activeSpot = null },
        anchorBoundsInWindow = if (currentSpot != null) spotBounds[currentSpot.ordinal] else lastSpotRect,
        items = manualActions,
        arrow = showArrow,
    )
}

@Composable
private fun BoxScope.SpotButton(spot: AnchorSpot, alignment: Alignment, onBoundsChange: (Rect) -> Unit, onClick: () -> Unit) {
    MochiButton(
        onClick = onClick,
        style = MochiButtonStyle.Tonal,
        modifier = Modifier
            .align(alignment)
            .onGloballyPositioned { onBoundsChange(it.boundsInWindow()) },
    ) {
        Text(spot.label)
    }
}

private fun buildBubbleMenuItems(
    showIcons: Boolean,
    starred: Boolean,
    translated: Boolean,
    canDelete: Boolean,
    onCopy: () -> Unit,
    onAction: (String) -> Unit,
    onToggleStar: () -> Unit,
    onToggleTranslate: () -> Unit,
    onDelete: () -> Unit,
): ImmutableList<MochiEditMenuItem> = buildList(8) {
    add(MochiEditMenuItem(tr("拷贝"), icon = menuIcon(showIcons, "copy"), onClick = onCopy))
    add(MochiEditMenuItem(tr("回复"), icon = menuIcon(showIcons, "undo-2")) { onAction(tr("回复")) })
    add(MochiEditMenuItem(tr("转发"), icon = menuIcon(showIcons, "redo-2")) { onAction(tr("转发")) })
    add(
        MochiEditMenuItem(
            label = if (starred) tr("取消收藏") else tr("收藏", "Favorite", "Favorito"),
            icon = menuIcon(showIcons, "bookmark"),
            onClick = onToggleStar,
        ),
    )
    add(
        MochiEditMenuItem(
            label = if (translated) tr("原文") else tr("翻译"),
            icon = menuIcon(showIcons, "languages"),
            onClick = onToggleTranslate,
        ),
    )
    add(MochiEditMenuItem(tr("引用"), icon = menuIcon(showIcons, "message-circle-more")) { onAction(tr("引用")) })
    add(MochiEditMenuItem(tr("多选"), icon = menuIcon(showIcons, "check-check")) { onAction(tr("多选")) })
    add(
        MochiEditMenuItem(
            label = tr("删除"),
            icon = menuIcon(showIcons, "trash"),
            destructive = true,
            enabled = canDelete,
            onClick = onDelete,
        ),
    )
}.toImmutableList()

private fun menuIcon(enabled: Boolean, name: String): (@Composable (Color) -> Unit)? = if (!enabled) {
    null
} else {
    { tint -> MochiLucideIcon(name = name, tint = tint, size = 16.dp) }
}
