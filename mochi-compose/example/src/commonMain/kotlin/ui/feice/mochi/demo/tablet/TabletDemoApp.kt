// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.tablet

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import ui.feice.mochi.demo.ComponentEntries
import ui.feice.mochi.demo.DemoDestination
import ui.feice.mochi.demo.EffectEntries
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.NavigationEntries
import ui.feice.mochi.demo.catalog.CatalogGrid
import ui.feice.mochi.demo.tr
import ui.feice.mochi.navigation.MochiNavigationPlacementDefaults
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.ThemeController

/** 平板和桌面宽窗口共用此宿主。卡片栈、双向历史、任务面板与手机导航独立。 */
@Composable
internal fun TabletDemoApp(
    controller: ThemeController,
    initialRoute: String,
    initialBlurSection: Int,
    listMode: Boolean,
    changeView: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    shortcutsEnabled: Boolean = true,
) {
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    TabletDemoShell(
        controller = controller,
        initialRoute = initialRoute,
        nav = rememberMochiNavigator("home"),
        listMode = listMode,
        changeView = changeView,
        componentEntries = ComponentEntries,
        effectEntries = EffectEntries,
        navigationEntries = NavigationEntries,
        placement = MochiNavigationPlacementDefaults.resolve(
            availableWidth = width,
            hasDirectory = true,
            preferred = LocalDemoAppearance.current?.navigationPlacement,
        ),
        canDockSidebar = width >= TabletSplitThreshold,
        modifier = modifier,
        shortcutsEnabled = shortcutsEnabled,
    ) { route ->
        val navigation = checkNotNull(LocalTabletNavigation.current)
        DemoDestination(
            route,
            controller,
            initialBlurSection,
            onCatalogView = { list ->
                changeView(list)
                navigation.showCatalog()
            },
        ) { CatalogGrid(tr("组件"), ComponentEntries, listMode, changeView) }
    }
}
