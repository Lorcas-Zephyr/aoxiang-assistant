// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import ui.feice.mochi.basic.LocalMochiSheetPresentation
import ui.feice.mochi.basic.MochiSheetPresentation
import ui.feice.mochi.demo.tablet.LocalTabletNavigation
import ui.feice.mochi.demo.tablet.TabletPanelCloseButton
import ui.feice.mochi.navigation.MochiBackButton

internal fun catalogRoute(index: Int): String = "home/$index"

/** 只共享页面可发出的操作，堆栈和动画由各端分别管理。 */
@Stable
internal interface DemoNavigation {
    fun open(route: String, from: String? = null)

    fun back()
}

/** 应用建好导航后回调一次，供入口在界面外面控制页面。 */
internal val LocalDemoNavigationListener = staticCompositionLocalOf<((DemoNavigation) -> Unit)?> { null }

@Composable
internal fun ReportDemoNavigation(navigation: DemoNavigation) {
    val listener = LocalDemoNavigationListener.current ?: return
    LaunchedEffect(navigation) { listener(navigation) }
}

@Composable
internal fun rememberDemoNavigation(): DemoNavigation = LocalTabletNavigation.current ?: rememberPhoneNavigation()

@Composable
internal fun DemoNavigationButtons() {
    if (LocalTabletNavigation.current == null) {
        MochiBackButton(history = ::routeTitle)
    } else {
        TabletPanelCloseButton()
    }
}

@Composable
internal fun demoSheetPresentation(): MochiSheetPresentation = LocalMochiSheetPresentation.current ?: MochiSheetPresentation.Bottom
