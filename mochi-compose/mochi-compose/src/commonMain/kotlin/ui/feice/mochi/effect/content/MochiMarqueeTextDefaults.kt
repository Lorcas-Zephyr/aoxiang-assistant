// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 过长单行文字的阅读速度和边缘遮罩。 */
public object MochiMarqueeTextDefaults {
    /** 每次换文案后往返一次。 */
    public const val Iterations: Int = 1

    /** 默认每秒移动的距离。 */
    public val Velocity: Dp = 30.dp

    /** 在首尾各停留的毫秒数。 */
    public const val PauseMillis: Int = 1200

    /** 只有被遮挡的一端使用渐隐。 */
    public val FadeLength: Dp = 12.dp
}
