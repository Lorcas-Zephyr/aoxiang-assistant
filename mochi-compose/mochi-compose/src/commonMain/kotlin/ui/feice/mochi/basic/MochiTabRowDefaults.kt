// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 页内标签的尺寸，颜色与底部标签栏共用。 */
public object MochiTabRowDefaults {
    /** 标签的最小高度。 */
    public val MinHeight: Dp = 44.dp

    /** 滚动标签左右留白。 */
    public val HorizontalPadding: Dp = 16.dp

    /** 选中下划线的厚度。 */
    public val IndicatorHeight: Dp = 3.dp
}
