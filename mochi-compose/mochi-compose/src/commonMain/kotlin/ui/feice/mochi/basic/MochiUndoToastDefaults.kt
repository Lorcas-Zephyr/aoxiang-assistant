// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** [MochiToastState.showUndo] 的停留时长、倒计时圆环和文字间距。 */
public object MochiUndoToastDefaults {
    /** 入场完成后可撤销的时长，单位为毫秒。 */
    public const val DurationMillis: Long = 5000L

    /** 倒计时圆环的直径。 */
    public val RingSize: Dp = MochiProgressDefaults.RingSize

    /** 倒计时圆环的线宽。 */
    public val RingStrokeWidth: Dp = MochiProgressDefaults.RingStrokeWidth

    /** 操作名称与提示正文之间的距离。 */
    public val ActionSpacing: Dp = 16.dp
}
