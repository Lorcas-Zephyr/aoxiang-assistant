// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.flow.distinctUntilChanged
import ui.feice.mochi.utils.LocalView

@Composable
internal actual fun rememberHostBackAction(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) { { dispatcher?.onBackPressed() } }
}

@Composable
internal actual fun rememberImeVisibility(): () -> Boolean {
    val view = LocalView.current.nativeView
    return remember(view) { { ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true } }
}

@Composable
internal actual fun rememberPlatformScreenCorners(): MochiScreenCorners {
    val view = LocalView.current.nativeView
    val orientation = LocalConfiguration.current.orientation
    var corners by remember(view, orientation) { mutableStateOf(view.readScreenCorners() ?: MochiScreenCorners.None) }
    LaunchedEffect(view, orientation) {
        // insets 在窗口挂上、布局一次之后才有；最多等几帧
        repeat(10) {
            val c = view.readScreenCorners()
            if (c != null) {
                if (c != corners) corners = c
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
    }
    return corners
}

internal actual fun platformDefaultPageTransition(): MochiPageTransition = MochiPageTransition.IosPush

internal actual val platformUsesSlideFallbackCorner: Boolean = true

/** 还拿不到 insets 时返回 null */
private fun View.readScreenCorners(): MochiScreenCorners? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return MochiScreenCorners.None
    val insets = rootWindowInsets ?: return null
    fun r(position: Int): Float = insets.getRoundedCorner(position)?.radius?.toFloat() ?: 0f
    return MochiScreenCorners(
        topLeft = r(RoundedCorner.POSITION_TOP_LEFT),
        topRight = r(RoundedCorner.POSITION_TOP_RIGHT),
        bottomRight = r(RoundedCorner.POSITION_BOTTOM_RIGHT),
        bottomLeft = r(RoundedCorner.POSITION_BOTTOM_LEFT),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun sidebarNavigationBars(): WindowInsets = WindowInsets.navigationBarsIgnoringVisibility

/** 浮动样式打开时藏起系统导航栏（手势小白条），关掉后恢复 */
@Composable
internal actual fun HideNavBarWhileOpen(state: MochiSidebarState) {
    val view = LocalView.current.nativeView
    LaunchedEffect(state, view) {
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        val ctl = WindowCompat.getInsetsController(window, view)
        val oldBehavior = ctl.systemBarsBehavior
        ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        try {
            snapshotFlow { state.isOpen }
                .distinctUntilChanged()
                .collect { hide ->
                    if (hide) ctl.hide(WindowInsetsCompat.Type.navigationBars()) else ctl.show(WindowInsetsCompat.Type.navigationBars())
                }
        } finally {
            ctl.show(WindowInsetsCompat.Type.navigationBars())
            ctl.systemBarsBehavior = oldBehavior
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
