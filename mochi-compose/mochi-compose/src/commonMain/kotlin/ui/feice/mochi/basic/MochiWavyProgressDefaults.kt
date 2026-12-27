// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * [MochiWavyProgressBar] 与 [MochiWavyProgressRing] 的默认几何尺寸、波浪参数与相位周期常量。
 */
public object MochiWavyProgressDefaults {
    /** 线性波浪进度条的默认描边粗细。 */
    public val LinearStrokeWidth: Dp = 4.dp

    /** 线性波浪进度条活跃波段的默认波幅（中心线上下各偏移该距离）。 */
    public val LinearAmplitude: Dp = 3.dp

    /** 线性波浪进度条相邻两个波峰之间的默认波长。 */
    public val LinearWavelength: Dp = 24.dp

    /** 线性波浪进度条活跃波段末端与剩余直线轨道之间的默认净间距。 */
    public val TrackGap: Dp = 6.dp

    /** 环形波浪进度指示器的默认外径尺寸。 */
    public val RingSize: Dp = 48.dp

    /** 环形波浪进度指示器的默认描边粗细。 */
    public val RingStrokeWidth: Dp = 4.dp

    /** 环形波浪进度指示器沿径向起伏的默认波幅。 */
    public val RingAmplitude: Dp = 2.2.dp

    /** 环形波浪进度指示器绕整圈排布的默认完整波数。 */
    public const val RingWaves: Int = 8

    /** 波浪相位推进一整周（`2π`）的默认周期时长（毫秒）。 */
    public const val PhasePeriodMillis: Int = 1100
}
