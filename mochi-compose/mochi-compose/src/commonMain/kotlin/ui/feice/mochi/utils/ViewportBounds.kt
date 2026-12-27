// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.utils

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect

/**
 * 应用只使用窗口的一部分时，设置实际显示区域，让面板、对话框和菜单留在里面。
 * 单位为像素，从窗口左上角计算。默认为 `null`，表示使用整个窗口。
 */
public val LocalMochiViewportBounds: ProvidableCompositionLocal<IntRect?> = staticCompositionLocalOf { null }

/**
 * 是否全局关闭状态栏与顶部挖孔避让（在固定比例测试视口或全屏沉浸模式下置为 `true`，使顶栏、列表、面板与浮层均按 `0` 顶部安全区排布）。
 */
public val LocalMochiIgnoreStatusBarInsets: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

internal fun Modifier.mochiOverlayViewport(bounds: IntRect?): Modifier = if (bounds == null) {
    this
} else {
    this.layout { measurable, constraints ->
        val w = bounds.width.coerceAtLeast(0)
        val h = bounds.height.coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        val outW = maxOf(constraints.maxWidth, bounds.right)
        val outH = maxOf(constraints.maxHeight, bounds.bottom)
        layout(outW, outH) {
            placeable.place(bounds.left, bounds.top)
        }
    }
}
