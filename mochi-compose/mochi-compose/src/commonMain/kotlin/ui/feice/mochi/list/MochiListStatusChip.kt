// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiConcentricOutline
import ui.feice.mochi.theme.MochiTheme

/**
 * 列表行里的状态标签，例如「置顶」。放在 [MochiListRow] 的 `status` 里。
 * 只显示状态，不能点击。未读数量用 [MochiBadge]。
 *
 * @param text 状态文字。
 * @param icon 文字前的小图标，参数是应使用的颜色。
 * @param containerColor 底色。
 * @param contentColor 文字和图标的颜色。
 */
@Composable
public fun MochiListStatusChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: (@Composable (tint: Color) -> Unit)? = null,
    containerColor: Color = MochiTheme.colorScheme.primary,
    contentColor: Color = MochiTheme.colorScheme.onPrimary,
) {
    val footnote = MochiTheme.textStyles.footnote
    val chipTextStyle = remember(footnote) { footnote.copy(fontWeight = FontWeight.SemiBold) }
    Row(
        modifier.mochiConcentricOutline().background(containerColor, MochiCapsule).padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) { icon(contentColor) }
        Text(
            text,
            modifier = Modifier.weight(1f, fill = false),
            style = chipTextStyle,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
