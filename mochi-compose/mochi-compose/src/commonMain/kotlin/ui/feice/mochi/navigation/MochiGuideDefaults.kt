// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiPopoverDefaults
import ui.feice.mochi.theme.MochiDefaults

/**
 * 一步只指向一个控件。调用方在操作成功后切换步骤，最后把步骤设为 null。
 *
 * @param anchorKey 与 [mochiGuideAnchor] 一致的稳定键。同一宿主内不能重复。
 * @param title 这次要做的操作，例如「收藏照片」。
 * @param message 可选的补充说明。
 */
@Immutable
public data class MochiGuideStep(val anchorKey: String, val title: String, val message: String? = null)

/** [MochiGuideHost] 的提示宽度、与目标的距离及遮罩颜色。 */
public object MochiGuideDefaults {
    /** 提示与普通弹出层等宽，窄窗口会自行缩小。 */
    public val TipWidth: Dp = MochiPopoverDefaults.Width

    /** 提示与目标之间的空隙。 */
    public val Gap: Dp = 12.dp

    /** 引导显示时，目标以外区域的遮罩颜色。 */
    @Composable
    @ReadOnlyComposable
    public fun scrim(): Color = MochiDefaults.scrim()
}
