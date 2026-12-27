// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiLoadMore
import ui.feice.mochi.list.MochiLoadMoreEffect
import ui.feice.mochi.list.MochiLoadMoreState
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 滑到底自动加载下一页：第三页第一次会失败，第四页之后没有更多。 */
@Composable
internal fun LoadMoreDemo(modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    val scope = rememberCoroutineScope()
    var count by remember { mutableIntStateOf(PageSize) }
    var failedOnce by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<MochiLoadMoreState>(MochiLoadMoreState.Idle) }

    fun loadNextPage() {
        state = MochiLoadMoreState.Loading
        scope.launch {
            delay(1200)
            if (count == PageSize * 2 && !failedOnce) {
                failedOnce = true
                state = MochiLoadMoreState.Failed(tr("网络已断开", "No connection", "Sin conexión"))
            } else {
                count += PageSize
                state = if (count >= EpisodeCount) MochiLoadMoreState.End else MochiLoadMoreState.Idle
            }
        }
    }

    MochiLoadMoreEffect(listState, state, onLoadMore = ::loadNextPage)
    LazyColumn(
        modifier
            .fillMaxWidth()
            .height(demoPreviewHeight(380.dp))
            .clip(MochiTheme.shapes.extraLarge)
            .background(MochiDefaults.groupedContainer())
            .mochiContainedScroll(overscroll),
        state = listState,
        overscrollEffect = overscroll,
        flingBehavior = MochiScrollDefaults.flingBehavior(),
    ) {
        items(count, key = { it }) { index ->
            val number = EpisodeCount - index
            MochiListRow(tr("第 $number 期", "Episode $number", "Episodio $number"))
        }
        item(key = "load-more") {
            MochiLoadMore(
                state = state,
                onLoadMore = ::loadNextPage,
                retryText = tr("重试", "Retry", "Reintentar"),
                endText = tr("没有更多了", "No more episodes", "No hay más episodios"),
            )
        }
    }
}

private const val PageSize = 12
private const val EpisodeCount = 48
