// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.view.View
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** 当前窗口左上角在屏幕上的位置。按钮和浮层都换算到屏幕坐标再对齐。 */
internal fun View.windowOriginOnScreen(): Offset {
    val onScreen = IntArray(2)
    val inWindow = IntArray(2)
    getLocationOnScreen(onScreen)
    getLocationInWindow(inWindow)
    return Offset((onScreen[0] - inWindow[0]).toFloat(), (onScreen[1] - inWindow[1]).toFloat())
}

/**
 * 窗口浮层首帧可靠的状态栏与挖孔安全顶高（px）：
 * 新挂载或刚从 GONE 唤醒的 OverlayHost 在首次 WindowInsets 分发前，Compose 侧 statusBars 可能暂为 0；
 * 同步兜底读取根窗口的 getRootWindowInsets（含隐藏态状态栏与刘海挖孔），防止全屏列表/面板首帧冲入状态栏。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun rememberSafeStatusBarTopPx(): Int {
    if (LocalMochiIgnoreStatusBarInsets.current) return 0
    val density = LocalDensity.current
    val view = LocalView.current
    val rootTop = ViewCompat.getRootWindowInsets(view)
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout())
        ?.top ?: 0
    return maxOf(
        WindowInsets.statusBars.getTop(density),
        WindowInsets.statusBarsIgnoringVisibility.getTop(density),
        WindowInsets.displayCutout.getTop(density),
        rootTop,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun rememberSafeNavigationBarBottomPx(): Int {
    val density = LocalDensity.current
    val view = LocalView.current
    val rootBottom = ViewCompat.getRootWindowInsets(view)
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
        ?.bottom ?: 0
    return maxOf(
        WindowInsets.navigationBars.getBottom(density),
        WindowInsets.navigationBarsIgnoringVisibility.getBottom(density),
        rootBottom,
    )
}
