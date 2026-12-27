// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.mochiScrollIndicator
import ui.feice.mochi.theme.MochiTheme

/**
 * 等宽字体的只读日志，适合显示构建输出或诊断信息。只排版看得见的部分，记录很多时也能流畅滚动。
 * 长行会自动换行，每条记录里的文字可以选取。
 *
 * 组件不限制记录数量，需要由调用方决定保留多少。
 *
 * @param lines 日志记录，每项可以包含换行。
 * @param state 滚动位置。需要从外部控制滚动时传入。
 * @param followTail 是否自动滚到最新一条。用户想查看旧记录时应设为 `false`。
 * @param textStyle 文字样式。
 * @param shape 背景的形状。
 * @param contentPadding 文字到边缘的距离。
 */
@Composable
public fun MochiLogView(
    lines: ImmutableList<String>,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    followTail: Boolean = false,
    textStyle: TextStyle = MochiLogViewDefaults.textStyle(),
    colors: MochiLogViewColors = MochiLogViewDefaults.colors(),
    shape: Shape = MochiTheme.shapes.large,
    contentPadding: PaddingValues = MochiLogViewDefaults.ContentPadding,
) {
    val overscroll = rememberMochiOverscrollEffect()
    if (followTail && lines.isNotEmpty()) {
        LaunchedEffect(state, lines.size, lines.last()) {
            state.scrollToItem(lines.lastIndex)
            // 末条记录换行后可能比视口还高，定位到记录开头仍会漏掉末尾。
            val layout = state.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull() ?: return@LaunchedEffect
            val overflow = last.offset + last.size + layout.afterContentPadding - layout.viewportEndOffset
            if (overflow > 0) state.scrollBy(overflow.toFloat())
        }
    }
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = MochiLogViewDefaults.MaxHeight)
            .clip(shape)
            .background(colors.container)
            .mochiScrollIndicator(state, overscroll = overscroll, interactive = false)
            .mochiContainedScroll(overscroll),
        state = state,
        contentPadding = contentPadding,
        overscrollEffect = overscroll,
        flingBehavior = MochiScrollDefaults.flingBehavior(),
    ) {
        items(lines.size) { index ->
            SelectionContainer {
                Text(lines[index], color = colors.content, style = textStyle)
            }
        }
    }
}
