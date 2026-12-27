// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.mochiScrollIndicator
import ui.feice.mochi.list.LocalMochiListItemSpacing
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection

/**
 * 带候选列表的输入框，例如搜索历史或地址补全。获得焦点后，候选显示在输入框下方，会把后面的内容往下推。
 *
 * 组件不负责筛选，需要根据 [value] 更新 [suggestions]。选择候选或按下搜索键后，列表会收起。
 *
 * @param value 当前输入的文字。
 * @param onValueChange 文字变化时调用。
 * @param suggestions 候选文字。为空时不显示列表。
 * @param placeholder 没有输入时显示的提示。
 * @param onSuggestionSelect 选中候选时调用，默认把它填入输入框。
 * @param onSearch 按下键盘上的搜索键时调用，参数是当前输入的文字。
 * @param maxHeight 候选列表的最大高度，超出后可以滚动。
 * @param leading 文字前的内容，例如搜索图标。
 * @param trailing 文字后的内容。
 */
@Composable
public fun MochiSuggestionField(
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: ImmutableList<String>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "",
    onSuggestionSelect: (String) -> Unit = onValueChange,
    onSearch: (String) -> Unit = {},
    maxHeight: Dp = MochiSuggestionFieldDefaults.MaxHeight,
    colors: MochiTextFieldColors = MochiTextFieldDefaults.colors(),
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    require(maxHeight.value.isFinite() && maxHeight > 0.dp) { "maxHeight must be finite and positive" }
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val options = suggestions.takeIf { enabled && focused && it.isNotEmpty() }
    var highlight by remember(options, value) { mutableIntStateOf(-1) }

    fun select(item: String) {
        if (!focused || !enabled) return
        focus.clearFocus()
        onSuggestionSelect(item)
    }

    Column(modifier) {
        MochiTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.onPreviewKeyEvent { event ->
                if (options == null || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> highlight = (highlight + 1).coerceAtMost(options.lastIndex)
                    Key.DirectionUp -> if (highlight >= 0) highlight-- else return@onPreviewKeyEvent false
                    Key.Enter, Key.NumPadEnter -> select(options.getOrNull(highlight) ?: return@onPreviewKeyEvent false)
                    Key.Escape -> focus.clearFocus()
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
            placeholder = placeholder,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focus.clearFocus()
                    onSearch(value)
                },
            ),
            colors = colors,
            leading = leading,
            trailing = trailing,
            onFocusChange = { focused = it },
        )
        MochiBlurCrossfade(options, Modifier.fillMaxWidth().clipToBounds(), contentAlignment = Alignment.TopStart) { items ->
            if (items != null) {
                SuggestionRows(items, maxHeight, highlight, active = items == options, onSelect = ::select)
            }
        }
    }
}

@Composable
private fun SuggestionRows(items: ImmutableList<String>, maxHeight: Dp, highlight: Int, active: Boolean, onSelect: (String) -> Unit) {
    val state = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    LaunchedEffect(active, highlight) {
        if (active && highlight >= 0) {
            val layout = state.layoutInfo
            val row = layout.visibleItemsInfo.firstOrNull { it.index == highlight }
            if (row == null || row.offset < 0 || row.offset + row.size > layout.viewportEndOffset) {
                state.animateScrollToItem(highlight)
            }
        }
    }
    CompositionLocalProvider(LocalMochiListItemSpacing provides 0.dp) {
        LazyColumn(
            modifier = Modifier
                .padding(top = MochiSuggestionFieldDefaults.Gap)
                .heightIn(max = maxHeight)
                .clip(MochiSuggestionFieldDefaults.Shape)
                .mochiScrollIndicator(state, overscroll = overscroll, interactive = false)
                .mochiContainedScroll(overscroll),
            state = state,
            flingBehavior = MochiScrollDefaults.flingBehavior(),
            overscrollEffect = overscroll,
            userScrollEnabled = active,
        ) {
            mochiListSection("suggestions") {
                rows(items.size) { index ->
                    MochiListRow(
                        title = items[index],
                        checked = highlight == index,
                        onClick = if (active) ({ onSelect(items[index]) }) else null,
                    )
                }
            }
        }
    }
}
