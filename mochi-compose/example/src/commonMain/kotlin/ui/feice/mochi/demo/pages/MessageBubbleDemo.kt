// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiMessageBubble
import ui.feice.mochi.basic.MochiMessageBubbleDefaults
import ui.feice.mochi.basic.MochiMessagePosition
import ui.feice.mochi.basic.MochiMessageRow
import ui.feice.mochi.demo.common.DemoComposerRow
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.mask.MochiFadeAmount
import ui.feice.mochi.effect.mask.MochiFadeEdge
import ui.feice.mochi.effect.mask.MochiFadeMaskDefaults
import ui.feice.mochi.effect.mask.mochiFadeMask
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.withMochiItemAnimation

/** 聊天气泡：直接放在页面底色上，外面不套卡片 */
@Composable
internal fun MessageBubbleDemo(modifier: Modifier = Modifier) {
    val messages = remember { mutableStateListOf<BubbleMessage>().apply { addAll(sampleMessages()) } }
    var nextId by remember { mutableIntStateOf(messages.size) }
    val listState = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    val scope = rememberCoroutineScope()

    fun add(mine: Boolean, text: String, status: String?): Int {
        val id = nextId++
        messages += BubbleMessage(id, mine, text, status)
        // 停在底部时跟着新消息走，正在翻看前面的消息时不打扰
        if (mine || listState.firstVisibleItemIndex == 0) listState.requestScrollToItem(0)
        return id
    }

    fun updateStatus(id: Int, status: String) {
        val index = messages.indexOfFirst { it.id == id }
        if (index >= 0) messages[index] = messages[index].copy(status = status)
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyColumn(
            Modifier
                .fillMaxWidth()
                .height(demoPreviewHeight(356.dp))
                .mochiFadeMask(amount = rememberReverseFade(listState))
                .mochiContainedScroll(overscroll),
            state = listState,
            reverseLayout = true,
            overscrollEffect = overscroll,
        ) {
            val lastMine = messages.lastOrNull { it.mine }?.id
            with(withMochiItemAnimation()) {
                items(messages.size, key = { messages[messages.lastIndex - it].id }) { reversed ->
                    val index = messages.lastIndex - reversed
                    val message = messages[index]
                    BubbleMessageRow(
                        message = message,
                        position = MochiMessagePosition.of(
                            joinsPrevious = messages.getOrNull(index - 1)?.mine == message.mine,
                            joinsNext = messages.getOrNull(index + 1)?.mine == message.mine,
                        ),
                        status = message.status.takeIf { message.id == lastMine },
                        onDelete = { messages.removeAll { it.id == message.id } },
                    )
                }
            }
        }
        DemoComposerRow(
            placeholder = tr("发消息", "Message", "Mensaje"),
            onSend = { text ->
                val id = add(mine = true, text = text, status = tr("发送中", "Sending", "Enviando"))
                scope.launch {
                    delay(SendMillis)
                    updateStatus(id, tr("已送达", "Delivered", "Entregado"))
                    delay(ReadMillis)
                    updateStatus(id, tr("已读", "Read", "Leído"))
                    delay(ReplyMillis)
                    add(mine = false, text = tr("收到，明天见。", "Got it. See you tomorrow.", "Vale, nos vemos mañana."), status = null)
                }
            },
        )
    }
}

@Composable
private fun BubbleMessageRow(message: BubbleMessage, position: MochiMessagePosition, status: String?, onDelete: () -> Unit) {
    val sender = if (message.mine) tr("我", "Me", "Yo") else tr("林知夏", "Emma", "Lucía")
    val spoken = listOfNotNull("$sender: ${message.text}", status).joinToString(", ")
    MochiMessageRow(
        outgoing = message.mine,
        modifier = Modifier.semantics { contentDescription = spoken },
        position = position,
        status = status,
    ) {
        MochiContextMenu(
            items = persistentListOf(
                MochiItem(
                    label = tr("删除", "Delete", "Eliminar"),
                    destructive = true,
                    icon = { MochiLucideIcon("trash", tint = it) },
                    onClick = onDelete,
                ),
            ),
            shape = MochiMessageBubbleDefaults.shape(message.mine, position),
        ) {
            MochiMessageBubble(message.text, message.mine, position = position)
        }
    }
}

/** 列表从下往上排，顶边对应更早的消息，底边对应最新的消息 */
@Composable
private fun rememberReverseFade(state: LazyListState): MochiFadeAmount {
    val extent = with(LocalDensity.current) { MochiFadeMaskDefaults.Extent.toPx() }
    return remember(state, extent) {
        MochiFadeAmount { edge ->
            val info = state.layoutInfo
            val oldest = info.visibleItemsInfo.lastOrNull()
            when {
                edge == MochiFadeEdge.Bottom && state.firstVisibleItemIndex > 0 -> 1f
                edge == MochiFadeEdge.Bottom -> (state.firstVisibleItemScrollOffset / extent).coerceIn(0f, 1f)
                edge != MochiFadeEdge.Top || oldest == null -> 0f
                oldest.index < info.totalItemsCount - 1 -> 1f
                else -> ((oldest.offset + oldest.size - info.viewportEndOffset) / extent).coerceIn(0f, 1f)
            }
        }
    }
}

@Immutable
private data class BubbleMessage(val id: Int, val mine: Boolean, val text: String, val status: String? = null)

private fun sampleMessages(): List<BubbleMessage> = listOf(
    BubbleMessage(0, false, tr("明天几点出发？", "What time do we leave tomorrow?", "¿A qué hora salimos mañana?")),
    BubbleMessage(
        1,
        true,
        tr(
            "早上八点，在地铁站 B 口见。车程大约一个半小时，到了先去吃早饭，再上山。",
            "8 a.m., at exit B of the station. It's about an hour and a half by car. Breakfast first, then the hike.",
            "A las 8, en la salida B de la estación. Es hora y media en coche. Primero desayunamos y luego subimos.",
        ),
    ),
    BubbleMessage(2, true, tr("记得带外套", "Bring a jacket", "Trae una chaqueta"), tr("已读", "Read", "Leído")),
    BubbleMessage(3, false, tr("好", "OK", "Vale")),
    BubbleMessage(4, false, tr("我带相机", "I'll bring my camera", "Llevo la cámara")),
    BubbleMessage(5, false, tr("要不要叫上陈默？", "Should we invite Daniel?", "¿Invitamos a Daniel?")),
)

private const val SendMillis = 700L
private const val ReadMillis = 1200L
private const val ReplyMillis = 900L
