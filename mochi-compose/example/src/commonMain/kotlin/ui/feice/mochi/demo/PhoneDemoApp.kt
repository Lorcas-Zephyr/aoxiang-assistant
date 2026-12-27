// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.demo.catalog.CatalogGrid
import ui.feice.mochi.demo.catalog.CatalogSearchRoute
import ui.feice.mochi.demo.catalog.catalogShortcuts
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.tab
import ui.feice.mochi.demo.theme.ThemeTab
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.MochiTabScaffoldState
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.theme.ThemeController

/** 手机的底部标签页、详情堆栈和返回路径。 */
@Composable
internal fun PhoneDemoApp(
    controller: ThemeController,
    initialRoute: String,
    initialBlurSection: Int,
    listMode: Boolean,
    changeView: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    shortcutsEnabled: Boolean = true,
) {
    val homeTab = initialRoute.removePrefix("home/").toIntOrNull()
    val homeTabs = rememberMochiTabScaffoldState(homeTab?.coerceIn(0, 3) ?: 0)
    // 从平板布局换过来时垫上首页，返回才有去处
    val appearance = LocalDemoAppearance.current
    val resumed = remember { appearance?.lastRoute?.takeIf { homeTab == null && it != "home" } }
    val nav = rememberMochiNavigator(if (homeTab != null || resumed != null) "home" else initialRoute)
    LaunchedEffect(nav) { if (resumed != null && !nav.canPop) nav.push(resumed) }
    SideEffect {
        appearance?.lastRoute = if (nav.current == "home") catalogRoute(homeTabs.selectedIndex) else nav.current
    }
    ReportDemoNavigation(remember(nav) { PhoneNavigation(nav) })
    MochiNavHost(
        nav,
        modifier.catalogShortcuts(
            enabled = shortcutsEnabled,
            onSearch = { if (nav.current != CatalogSearchRoute) nav.push(CatalogSearchRoute) },
            onBack = { nav.pop() },
        ),
        predictiveBack = LocalDemoAppearance.current?.predictiveBack ?: true,
    ) { route ->
        if (route == "home") {
            HomeScreen(controller, homeTabs, listMode, changeView)
        } else {
            DemoDestination(
                route,
                controller,
                initialBlurSection,
                onCatalogView = { list ->
                    changeView(list)
                    if (homeTabs.selectedIndex == 3) homeTabs.select(0)
                    nav.popTo(0)
                },
            ) { HomeScreen(controller, homeTabs, listMode, changeView) }
        }
    }
}

private class PhoneNavigation(private val nav: MochiNavigator?) : DemoNavigation {
    override fun open(route: String, from: String?) {
        nav?.push(route, from)
    }

    override fun back() {
        nav?.pop()
    }
}

@Composable
internal fun rememberPhoneNavigation(): DemoNavigation {
    val nav = MochiNavigator.current
    return remember(nav) { PhoneNavigation(nav) }
}

@Composable
private fun HomeScreen(
    controller: ThemeController,
    homeTabs: MochiTabScaffoldState,
    listMode: Boolean,
    changeView: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = persistentListOf(
        DemoIcons.GRID.tab(tr("组件")),
        DemoIcons.EFFECTS.tab(tr("效果")),
        DemoIcons.NAVIGATION.tab(tr("导航")),
        DemoIcons.PALETTE.tab(tr("主题")),
    )
    MochiTabScaffold(
        items = tabs,
        state = homeTabs,
        collapseOnScroll = false,
        modifier = modifier,
        behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
    ) { page ->
        val cascade = rememberEnteringCascadeSession(active = homeTabs.selectedIndex == page)
        CompositionLocalProvider(LocalCatalogCascade provides cascade) {
            when (page) {
                0 -> CatalogGrid(tr("组件"), ComponentEntries, listMode, changeView)
                1 -> CatalogGrid(tr("效果"), EffectEntries, listMode, changeView)
                2 -> CatalogGrid(tr("导航"), NavigationEntries, listMode, changeView)
                else -> ThemeTab(controller)
            }
        }
    }
}
