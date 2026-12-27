// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.unit.Dp
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle

/** [MochiSuggestionField] 的候选列表尺寸。 */
public object MochiSuggestionFieldDefaults {
    /** 默认最多同时露出四行单行候选。 */
    public val MaxHeight: Dp = MochiListDefaults.RowMinHeight * 4

    /** 列表与输入框之间的间距。 */
    public val Gap: Dp = MochiListDefaults.FooterGap

    internal val Shape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)
}
