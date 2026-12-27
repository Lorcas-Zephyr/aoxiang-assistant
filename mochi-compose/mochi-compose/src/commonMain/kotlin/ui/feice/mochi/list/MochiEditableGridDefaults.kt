// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiRoundedRectangle

/**
 * [MochiEditableGrid] 在读屏里的操作名称。
 *
 * @property earlier 向前移动。
 * @property later 向后移动。
 * @property wider 增加宽度。
 * @property narrower 减小宽度。
 */
@Immutable
public data class MochiGridActionLabels(val earlier: String, val later: String, val wider: String, val narrower: String)

/** [MochiEditableGrid] 的布局、自动滚动与辅助功能默认值。 */
public object MochiEditableGridDefaults {
    /** 能排下两列时，两列的宽度都不会小于这个值。 */
    public val MinColumnWidth: Dp = 136.dp

    /** 一张卡只占一行，可以横跨多列。 */
    public val RowHeight: Dp = 104.dp

    /** 行间与列间使用相同的间距。 */
    public val Spacing: Dp = 12.dp

    /** 距离可见区域上下边缘多远时开始滚动。 */
    public val ScrollEdge: Dp = 52.dp

    /** 贴边时每秒最多滚动的距离。 */
    public val MaxScrollSpeed: Dp = 640.dp

    /** 调宽手柄位于卡片底部末端。 */
    public val HandleSize: Dp = 44.dp

    internal val Shape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)

    /** 返回当前系统语言的操作名称，支持中文、英文和西班牙文。应用有自己的语言设置时，应传入自己的文字。 */
    @Composable
    public fun actionLabels(): MochiGridActionLabels = when (Locale.current.language) {
        "zh" -> MochiGridActionLabels("向前移动", "向后移动", "加宽一列", "缩窄一列")
        "es" -> MochiGridActionLabels("Mover antes", "Mover después", "Ampliar una columna", "Reducir una columna")
        else -> MochiGridActionLabels("Move earlier", "Move later", "Widen by one column", "Narrow by one column")
    }
}
