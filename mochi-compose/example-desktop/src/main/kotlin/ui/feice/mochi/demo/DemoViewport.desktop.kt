// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

// 桌面没有最小宽度可调，布局直接跟着窗口宽度走。
internal const val supportsTabletPreview = false

@Composable
internal fun systemSmallestWidth(): Int = (LocalWindowInfo.current.containerSize.width / LocalDensity.current.density).toInt()

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun DemoViewport(layout: DemoLayout, widthOverride: Int?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    content()
}
