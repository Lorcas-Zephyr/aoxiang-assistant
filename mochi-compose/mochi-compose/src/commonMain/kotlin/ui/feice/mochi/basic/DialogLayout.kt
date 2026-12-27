// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.compactWindowHeight

/** 窗口较矮时把小图标放在文字旁。较大的自定义图标仍独占一行。 */
@Composable
internal fun DialogHeading(icon: (@Composable () -> Unit)?, text: @Composable () -> Unit) {
    val compact = compactWindowHeight()
    Layout(
        content = {
            Box { icon?.invoke() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { text() }
        },
    ) { children, constraints ->
        val glyph = children[0].measure(constraints)
        val sideBySide = compact && glyph.width in 1..(constraints.maxWidth / 3)
        val gap = 12.dp.roundToPx()
        val x = if (sideBySide) glyph.width + gap else 0
        val label = children[1].measure(constraints.copy(maxWidth = (constraints.maxWidth - x).coerceAtLeast(0)))
        val y = if (!sideBySide && glyph.height > 0 && label.height > 0) glyph.height + gap else 0
        layout(maxOf(glyph.width, label.width + x), maxOf(glyph.height, label.height + y)) {
            glyph.placeRelative(0, 0)
            label.placeRelative(x, y)
        }
    }
}

/** 优先固定按钮。剩余高度放不下一行输入框和上边距时，允许整张卡片滚动。 */
@Composable
internal fun DialogLayout(
    shape: Shape,
    buttons: @Composable (slideEnabled: Boolean) -> Unit,
    body: @Composable (maxContentHeight: Dp) -> Unit,
) {
    val scroll = rememberScrollState()
    val overflow by remember(scroll) { derivedStateOf { scroll.maxValue in 1 until Int.MAX_VALUE } }
    BoxWithConstraints {
        val viewport = constraints.maxHeight
        // 正文里的懒列表和滚动容器仍须有有限高度。
        val contentLimit = maxHeight.coerceAtLeast(MochiDialogDefaults.ButtonHeight)
        Layout(
            modifier = Modifier.then(if (overflow) Modifier.clip(shape) else Modifier).verticalScroll(scroll),
            content = {
                body(contentLimit)
                buttons(!overflow)
            },
        ) { children, loose ->
            val actions = children[1].measure(loose)
            val minBody = (24.dp + MochiDialogDefaults.ButtonHeight).roundToPx()
            val maxBody = (viewport - actions.height).coerceAtLeast(minBody)
            val text = children[0].measure(loose.copy(maxHeight = maxBody))
            layout(maxOf(text.width, actions.width), text.height + actions.height) {
                text.place(0, 0)
                actions.place(0, text.height)
            }
        }
    }
}
