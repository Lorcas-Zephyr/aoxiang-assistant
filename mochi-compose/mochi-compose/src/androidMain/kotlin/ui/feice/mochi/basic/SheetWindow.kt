// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.WeakHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import ui.feice.mochi.theme.refreshMochiSystemBars

internal actual val defaultSheetBackdropShrink: Boolean = true

/** A transparent window bar is separate from hiding its icons while the sheet floats. */
@Composable
internal actual fun TransparentSheetNavigationBar() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.findSheetWindow()
        if (window == null) {
            onDispose { }
        } else {
            SheetNavigationBarWindows.acquire(window)
            onDispose { SheetNavigationBarWindows.release(window) }
        }
    }
}

// Overlapping sheets share one override; closing either one must not restore an opaque bar
// while another sheet still owns the window. Window references are not retained after release.
@Suppress("DEPRECATION")
internal object SheetNavigationBarWindows {
    private class Appearance(val color: Int, val divider: Int?, val contrast: Boolean?, var owners: Int = 1)
    private val windows = WeakHashMap<Window, Appearance>()

    fun acquire(window: Window) {
        val active = windows[window]
        if (active != null) {
            active.owners++
        } else {
            windows[window] = Appearance(
                window.navigationBarColor,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) window.navigationBarDividerColor else null,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced else null,
            )
        }
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        refreshMochiSystemBars(window)
    }

    fun release(window: Window) {
        val saved = windows[window] ?: return
        if (--saved.owners > 0) return
        windows.remove(window)
        window.navigationBarColor = saved.color
        if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.P
        ) {
            window.navigationBarDividerColor = saved.divider ?: android.graphics.Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = saved.contrast ?: false
        refreshMochiSystemBars(window)
    }
}

/** 面板半屏悬浮时藏起系统导航栏，全屏或关掉时恢复 */
@Composable
internal actual fun HideNavBarWhileFloating(state: MochiSheetState) {
    val view = LocalView.current
    LaunchedEffect(state, view) {
        val window = view.findSheetWindow() ?: return@LaunchedEffect
        val ctl = WindowCompat.getInsetsController(window, view)
        val oldBehavior = ctl.systemBarsBehavior
        ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        try {
            // 拖动与弹簧运动中不触发 SystemUI Binder IPC，避免过顶/离顶临界点全局 requestApplyInsets() 掉帧；
            // 推迟到 !state.inMotion 停稳后再统一切换导航栏显隐，内容已用 ignoringVisibility 安全区不会跳动。
            var appliedHide = false
            snapshotFlow {
                if (state.inMotion) {
                    null
                } else {
                    state.requested && MochiSheetDetent.Medium in state.detents && state.largeness < 0.999f
                }
            }
                .distinctUntilChanged()
                .collect { hide ->
                    if (hide == null || hide == appliedHide) return@collect
                    appliedHide = hide
                    if (hide) {
                        ctl.hide(WindowInsetsCompat.Type.navigationBars())
                    } else {
                        ctl.show(WindowInsetsCompat.Type.navigationBars())
                        refreshMochiSystemBars(window)
                    }
                }
        } finally {
            ctl.show(WindowInsetsCompat.Type.navigationBars())
            ctl.systemBarsBehavior = oldBehavior
            refreshMochiSystemBars(window)
        }
    }
}

private fun View.findSheetWindow(): Window? {
    var p = parent
    while (p != null) {
        if (p is DialogWindowProvider) return p.window
        p = p.parent
    }
    return (this as? DialogWindowProvider)?.window ?: context.findActivity()?.window
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
