// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.demo.tablet

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoNavigation
import ui.feice.mochi.demo.catalog.CatalogGroup
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.catalogRoute
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.navigation.MochiNavigationHistory
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.rememberMochiNavigationHistory
import ui.feice.mochi.theme.LocalContentColor

internal val LocalTabletNavigation = staticCompositionLocalOf<TabletNavigation?> { null }

internal fun tabletCategory(route: String): Int = when {
    route.startsWith("home/") -> route.substringAfter('/').toIntOrNull()?.coerceIn(0, 3) ?: 0

    route.startsWith("theme/") -> 3

    route.startsWith("bar/") -> 2

    else -> when (catalog.firstOrNull { it.id == route.substringBefore('/') }?.group) {
        CatalogGroup.Navigation -> 2
        CatalogGroup.Effects -> 1
        else -> 0
    }
}

/** 目录和详情共用历史。搜索等临时任务覆盖当前内容，关闭后仍可前进。 */
@Stable
internal class TabletNavigation(
    val history: MochiNavigationHistory,
    private val cards: MochiNavigator,
    val sheet: MochiSheetState,
    panel: MutableState<String?>,
) : DemoNavigation {
    val current: String get() = if (cards.canPop) cards.current else history.current
    val canGoBack: Boolean get() = cards.canPop || history.canGoBack
    val canGoForward: Boolean get() = !cards.canPop && history.canGoForward

    // 展开的卡片尚在前进分支中，目录仍作为它的返回目标保留在底层。
    val currentIndex: Int get() = history.currentIndex + if (cards.canPop) 1 else 0

    fun visit(index: Int) {
        if (index !in history.entries.indices || index == currentIndex) return
        if (cards.canPop && index == history.currentIndex) {
            cards.pop()
        } else {
            cards.popToRootImmediately()
            history.goTo(index)
        }
    }

    fun clearHistory() {
        if (cards.canPop) history.goForward()
        cards.popToRootImmediately()
        history.clear()
    }

    override fun back() {
        if (!cards.pop() && history.canGoBack) {
            cards.popToRootImmediately()
            history.goBack()
        }
    }

    fun forward() {
        if (!canGoForward) return
        cards.popToRootImmediately()
        history.goForward()
    }

    var panelRoute by panel
        private set

    override fun open(route: String, from: String?) {
        if (isTabletPanel(route)) {
            panelRoute = route
            if (!sheet.isVisible) sheet.show()
            return
        }
        if (sheet.isVisible) sheet.hide()
        if (route == current) return
        // 侧栏或标签切换会替换底页。先结束卡片层（含尚在缩回的旧卡片），只播放目标页的切换。
        val hadCard = cards.canPop
        if (hadCard && route == history.current) {
            // 返回原目录，宿主会检查卡片是否仍已挂载且在视口内。
            cards.pop()
            return
        }
        cards.popToRootImmediately()
        if (hadCard) history.goForward()
        if (history.navigate(route) && from != null) {
            // 目录留在来源层。卡片作为下一条记录，手势或系统返回后可以直接前进。
            history.goBack()
            cards.push(route, from)
        }
    }

    fun showCatalog() {
        val category = tabletCategory(current)
        open(catalogRoute(if (category == 3) 0 else category))
    }

    fun dismissed() {
        if (!sheet.isVisible) panelRoute = null
    }
}

@Composable
internal fun rememberTabletNavigation(initialRoute: String, cards: MochiNavigator): TabletNavigation {
    val panel = rememberSaveable(initialRoute) { mutableStateOf(initialRoute.takeIf(::isTabletPanel)) }
    val start = if (initialRoute == "home" || isTabletPanel(initialRoute)) catalogRoute(0) else initialRoute
    val history = rememberMochiNavigationHistory(start)
    val sheet = rememberTabletPanelState()
    // 重建时只恢复正在展示的任务，不能因历史前进、后退重新打开搜索。
    LaunchedEffect(sheet) { if (panel.value != null) sheet.show() }
    return remember(history, cards, sheet, panel) { TabletNavigation(history, cards, sheet, panel) }
}

@Composable
internal fun TabletHistoryButtons(navigation: TabletNavigation) {
    MochiBarGroup(navId = "tablet.history") {
        HistoryButton(navigation, forward = false)
        HistoryButton(navigation, forward = true)
    }
}

@Composable
private fun RowScope.HistoryButton(navigation: TabletNavigation, forward: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    var clearAfterDismiss by remember(navigation) { mutableStateOf(false) }
    val entries = navigation.history.entries
    val current = navigation.currentIndex
    val icon = if (forward) DemoIcons.CHEVRON_RIGHT else DemoIcons.BACK
    val label = if (forward) tr("前进", "Forward", "Adelante") else tr("后退", "Back", "Atrás")
    val targets = remember(entries, current, forward) {
        if (forward) (current + 1..entries.lastIndex).toList() else (current - 1 downTo 0).toList()
    }
    val items = remember(entries, targets, DemoLanguage.locale) {
        buildList {
            for (target in targets) add(MochiItem(routeTitle(entries[target])))
            add(
                MochiItem(
                    tr("清除所有页面", "Clear All Pages", "Borrar todas las páginas"),
                    destructive = true,
                    divider = true,
                    icon = { tint -> Glyph(DemoIcons.TRASH, tint) },
                ),
            )
        }.toImmutableList()
    }
    MochiBarGroupDropdownItem(
        expanded = expanded,
        onExpandedChange = {
            if (it) clearAfterDismiss = false
            expanded = it
        },
        items = items,
        onItemClick = { index ->
            if (index == targets.size) {
                clearAfterDismiss = true
                expanded = false
            } else {
                targets.getOrNull(index)?.let(navigation::visit)
            }
        },
        onDismissComplete = {
            if (clearAfterDismiss) {
                clearAfterDismiss = false
                navigation.clearHistory()
            }
        },
        onClick = if (forward) navigation::forward else navigation::back,
        enabled = targets.isNotEmpty(),
        navId = if (forward) "tablet.forward" else "tablet.back",
        contentKey = icon,
        modifier = Modifier.semantics { contentDescription = label },
    ) { Glyph(icon, LocalContentColor.current) }
}
