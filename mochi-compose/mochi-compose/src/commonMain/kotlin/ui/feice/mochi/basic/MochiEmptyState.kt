// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

/** [MochiEmptyState] 的默认尺寸。 */
public object MochiEmptyStateDefaults {
    /** 图标区域的边长。 */
    public val IconSize: Dp = 56.dp
}

/**
 * 没有内容时显示的占位说明，例如搜索没有结果、列表为空或网络断开。
 * 写清楚为什么是空的，并尽量在 [action] 里提供下一步。
 *
 * @param title 简短说明当前情况，例如「没有录音」。
 * @param message 补充说明，告诉用户可以怎么做。
 * @param icon 标题上方的图标，默认使用次要文字颜色。
 * @param action 说明下方的操作，通常放一个 [MochiButton]。
 */
@Composable
public fun MochiEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val bodyStyle = MochiTheme.textStyles.body
    val subheadStyle = MochiTheme.textStyles.subhead
    val titleStyle = remember(bodyStyle) {
        bodyStyle.copy(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
    val messageStyle = remember(subheadStyle) { subheadStyle.copy(textAlign = TextAlign.Center) }
    MochiBlurVisibility(shown, modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                CompositionLocalProvider(LocalContentColor provides MochiTheme.colorScheme.onSurfaceVariant) {
                    Box(Modifier.size(MochiEmptyStateDefaults.IconSize), contentAlignment = Alignment.Center) { icon() }
                }
                Spacer(Modifier.height(4.dp))
            }
            Text(
                title,
                style = titleStyle,
                color = MochiTheme.colorScheme.onSurface,
            )
            if (message != null) {
                Text(
                    message,
                    style = messageStyle,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (action != null) {
                Spacer(Modifier.height(10.dp))
                action()
            }
        }
    }
}
