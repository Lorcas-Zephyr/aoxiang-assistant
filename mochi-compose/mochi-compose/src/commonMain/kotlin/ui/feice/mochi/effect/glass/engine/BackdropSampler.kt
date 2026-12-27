// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntRect
import ui.feice.mochi.utils.HostView

/** 标签栏与自适应玻璃共用 [WindowLumaCopy] 的取样缓存。 */
internal class BackdropSampler {
    @Volatile
    internal var isReleased = false
        private set

    /** 最近一次读到的平均颜色（sRGB 编码值），还没读到时为 null */
    @Volatile
    var average: Color? = null
        internal set

    /** 请求 [rect]（窗口坐标）的平均颜色，结果保存在 [average]。 */
    fun request(view: HostView, rect: IntRect) {
        if (isReleased || rect.width < 1 || rect.height < 1) return
        WindowLumaCopy.requestColor(view, rect, this)
    }

    fun release() {
        isReleased = true
        average = null
    }
}
