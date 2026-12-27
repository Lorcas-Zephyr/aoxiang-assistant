// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.theme.MochiTheme

/** 列表下一页的加载状态，由应用保存，同时传给 [MochiLoadMore] 和 [MochiLoadMoreEffect]。 */
@Immutable
public sealed interface MochiLoadMoreState {
    /** 没有在加载，后面可能还有内容。只有这个状态会自动加载。 */
    public data object Idle : MochiLoadMoreState

    /** 正在加载。第一页或刷新还没有完成时也用它，避免同时请求下一页。 */
    public data object Loading : MochiLoadMoreState

    /**
     * 加载失败，等用户点重试。
     *
     * @property message 失败原因，例如「网络已断开」。最多显示两行。
     */
    public data class Failed(val message: String) : MochiLoadMoreState

    /** 已经全部加载完。 */
    public data object End : MochiLoadMoreState
}

/**
 * 长列表最后一行，显示下一页正在加载、加载失败或没有更多。放在懒加载列表的末尾，不用套卡片。
 * 从头刷新用 [ui.feice.mochi.basic.rememberMochiRefreshState]，整个列表都没有内容时用 [ui.feice.mochi.basic.MochiEmptyState]。
 *
 * 它只负责显示。要在快滑到底时自动加载，再加一个 [MochiLoadMoreEffect]。
 *
 * 各状态高度相同，切换时列表不会跳。加载很快完成时不显示转圈，转圈一旦出现会停留片刻再换成结果。
 *
 * ```kotlin
 * val listState = rememberLazyListState()
 * MochiLoadMoreEffect(listState, loadState, onLoadMore = ::loadNextPage)
 * LazyColumn(state = listState) {
 *     items(comments, key = { it.id }) { CommentRow(it) }
 *     item(key = "load-more") {
 *         MochiLoadMore(loadState, onLoadMore = ::loadNextPage, retryText = "重试")
 *     }
 * }
 * ```
 *
 * @param state 当前状态。
 * @param onLoadMore 点击重试或 [loadText] 按钮时调用。在回调里马上把状态改为 [MochiLoadMoreState.Loading]。
 * @param retryText 失败时重试按钮的文字。
 * @param loadText 空闲时显示的按钮文字，用于点一下才加载的列表。传 `null` 时空闲状态留空，适合自动加载。
 * @param loadingText 转圈旁边的文字，传 `null` 时只显示转圈。
 * @param endText 全部加载完时的文字，传 `null` 时留空。
 */
@Composable
public fun MochiLoadMore(
    state: MochiLoadMoreState,
    onLoadMore: () -> Unit,
    retryText: String,
    modifier: Modifier = Modifier,
    loadText: String? = null,
    loadingText: String? = null,
    endText: String? = null,
) {
    // 空白时才等一会儿再转圈。用户刚点过按钮，要马上有回应
    val shown = rememberShownState(state, delayLoading = loadText == null)
    val currentState by rememberUpdatedState(state)
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    val textStyle = MochiTheme.textStyles.footnote
    val textColor = MochiTheme.colorScheme.onSurfaceVariant
    // 按最高的失败状态（两行文字）留高度，字号放大后各状态仍然一样高
    val lineHeight = textStyle.lineHeight
    val rowHeight = if (lineHeight.isSp) {
        maxOf(MinRowHeight, with(LocalDensity.current) { lineHeight.toDp() } * MessageMaxLines + TextVerticalPadding * 2)
    } else {
        MinRowHeight
    }

    MochiBlurCrossfade(
        targetState = shown,
        // 播报放在一直存在的外层：刚插入的节点自己带播报属性时，读屏不一定会念
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (shown is MochiLoadMoreState.Failed) liveRegion = LiveRegionMode.Polite },
        transition = MochiBlurTransitions.Subtle,
    ) { slot ->
        // 正在退场的一份仍能收到点击，这时状态已经变了，不能再请求一次
        val load: () -> Unit = { if (currentState == slot) currentOnLoadMore() }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = rowHeight)
                .then(if (slot == shown) Modifier else Modifier.clearAndSetSemantics { })
                .padding(horizontal = MochiListDefaults.TextRowPadding),
            contentAlignment = Alignment.Center,
        ) {
            when (slot) {
                MochiLoadMoreState.Idle -> if (loadText != null) LoadMoreButton(loadText, load)

                MochiLoadMoreState.Loading -> Row(
                    Modifier.semantics(mergeDescendants = true) { },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiActivityIndicator()
                    if (loadingText != null) {
                        Text(
                            loadingText,
                            Modifier.weight(1f, fill = false),
                            color = textColor,
                            style = textStyle,
                            maxLines = MessageMaxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                is MochiLoadMoreState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    val hasMessage = slot.message.isNotBlank()
                    if (hasMessage) {
                        Text(
                            slot.message,
                            Modifier.weight(1f, fill = false),
                            color = textColor,
                            style = textStyle,
                            maxLines = MessageMaxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    LoadMoreButton(retryText, load, if (hasMessage) Modifier.hangEnd(ButtonPadding) else Modifier)
                }

                MochiLoadMoreState.End -> if (endText != null) {
                    Text(
                        endText,
                        color = textColor,
                        style = remember(textStyle) { textStyle.copy(textAlign = TextAlign.Center) },
                        maxLines = MessageMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 列表快滑到底时自动加载下一页，和 [MochiLoadMore] 一起使用。它不显示内容，放在列表外面。
 *
 * - 只在 [MochiLoadMoreState.Idle] 时加载，每次空闲只调用一次。
 * - 内容不满一屏时也会加载，直到填满屏幕或状态变为 [MochiLoadMoreState.End]。
 * - 失败后不会自动重试，用户点重试后由应用重新加载。
 * - 状态重新回到空闲，或者列表项数变化后，可以再次加载。
 *
 * 在 [onLoadMore] 里马上把状态改为 [MochiLoadMoreState.Loading]。加载成功时把新内容和新状态一起更新。
 * 没有更多内容时一定要改为 [MochiLoadMoreState.End]，否则停在底部会继续请求。
 *
 * @param listState 列表的滚动状态，要和列表使用同一个。
 * @param state 当前状态。
 * @param onLoadMore 需要加载下一页时调用。
 * @param prefetchDistance 最后一个可见项后面不超过几项时开始加载，[MochiLoadMore] 自己也算一项。`0` 表示最后一项露出来才加载。
 */
@Composable
public fun MochiLoadMoreEffect(listState: LazyListState, state: MochiLoadMoreState, onLoadMore: () -> Unit, prefetchDistance: Int = 3) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    val idle = state == MochiLoadMoreState.Idle
    LaunchedEffect(listState, idle, prefetchDistance) {
        if (!idle) return@LaunchedEffect
        // 新内容和空闲状态同时到达时，列表还没重新排版，layoutInfo 是旧的，会误以为仍在底部
        withFrameNanos { }
        var requestedCount = 0
        snapshotFlow { listState.layoutInfo.let { if (it.isNearEnd(prefetchDistance)) it.totalItemsCount else 0 } }
            .collect { count ->
                if (count != 0 && count != requestedCount) {
                    requestedCount = count
                    currentOnLoadMore()
                }
            }
    }
}

private fun LazyListLayoutInfo.isNearEnd(distance: Int): Boolean {
    val last = visibleItemsInfo.lastOrNull() ?: return false
    return last.index >= totalItemsCount - 1 - distance.coerceAtLeast(0)
}

/**
 * 画面上显示的状态。空白时开始加载先等 [LoadingDelayNanos]，这段时间内有结果就不出现转圈；
 * 转圈出现后至少停留 [LoadingHoldNanos]，不会闪一下。
 */
@Composable
private fun rememberShownState(state: MochiLoadMoreState, delayLoading: Boolean): MochiLoadMoreState {
    var shown by remember { mutableStateOf(state) }
    // 转圈是哪一帧出现的。进入列表时就在加载则为 null，不用停留
    val loadingSince = remember { mutableStateOf<Long?>(null) }
    val currentDelayLoading by rememberUpdatedState(delayLoading)
    LaunchedEffect(state) {
        if (state == shown) return@LaunchedEffect
        if (state == MochiLoadMoreState.Loading) {
            val start = withFrameNanos { it }
            loadingSince.value = if (shown !is MochiLoadMoreState.Failed && currentDelayLoading) {
                awaitFrameAt(start + LoadingDelayNanos)
            } else {
                start
            }
        } else if (shown == MochiLoadMoreState.Loading) {
            loadingSince.value?.let { awaitFrameAt(it + LoadingHoldNanos) }
        }
        shown = state
    }
    return shown
}

private suspend fun awaitFrameAt(timeNanos: Long): Long {
    while (true) {
        val now = withFrameNanos { it }
        if (now >= timeNanos) return now
    }
}

@Composable
private fun LoadMoreButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val footnote = MochiTheme.textStyles.footnote
    MochiButton(
        onClick = onClick,
        modifier = modifier,
        style = MochiButtonStyle.Text,
        contentPadding = ButtonContentPadding,
        minHeight = MochiButtonDefaults.BarItemSize,
    ) {
        // 和失败说明同一字号，基线对齐，靠颜色和字重区分
        Text(text, style = remember(footnote) { footnote.copy(fontWeight = FontWeight.SemiBold) })
    }
}

/** 按钮没有底色，行尾的内边距看不见：不计入宽度，让文字而不是热区对齐右边线，整组也按看得见的部分居中。 */
private fun Modifier.hangEnd(inset: Dp): Modifier = layout { measurable, constraints ->
    val hang = inset.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = hang))
    layout(constraints.constrainWidth(placeable.width - hang), placeable.height) { placeable.placeRelative(0, 0) }
}

private const val MessageMaxLines = 2
private const val LoadingDelayNanos = 300_000_000L
private const val LoadingHoldNanos = 500_000_000L
private val MinRowHeight = 56.dp
private val TextVerticalPadding = 8.dp
private val ButtonPadding = 12.dp
private val ButtonContentPadding = PaddingValues(horizontal = ButtonPadding, vertical = 6.dp)
