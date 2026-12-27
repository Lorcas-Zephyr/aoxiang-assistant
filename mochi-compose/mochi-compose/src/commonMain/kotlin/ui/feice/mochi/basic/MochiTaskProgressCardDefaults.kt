// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * [MochiTaskProgressCard] 的颜色。
 *
 * @property container 卡片底色。
 * @property title 任务名称的颜色。
 * @property detail 状态和速度的颜色。
 * @property progress 已完成部分的颜色。
 * @property track 未完成部分的颜色。
 */
@Immutable
public data class MochiTaskProgressCardColors(
    val container: Color,
    val title: Color,
    val detail: Color,
    val progress: Color,
    val track: Color,
)

/** [MochiTaskProgressCard] 的间距与配色。 */
public object MochiTaskProgressCardDefaults {
    /** 内容到卡片边缘的距离。 */
    public val Padding: Dp = MochiDefaults.PageHorizontalPadding

    /** 文字与操作、进度条与读数之间的距离。 */
    public val Spacing: Dp = 12.dp

    /** 任务名与状态之间的距离。 */
    public val DetailSpacing: Dp = 4.dp

    /** 创建任务卡片的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = MochiDefaults.groupedContainer(),
        title: Color = MochiTheme.colorScheme.onSurface,
        detail: Color = MochiTheme.colorScheme.onSurfaceVariant,
        progress: Color = MochiTheme.colorScheme.primary,
        track: Color = progress.copy(alpha = progress.alpha * MochiProgressDefaults.TrackAlpha),
    ): MochiTaskProgressCardColors = remember(container, title, detail, progress, track) {
        MochiTaskProgressCardColors(container, title, detail, progress, track)
    }
}
