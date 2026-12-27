// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.utils.BackHandler

/**
 * 侧栏与内容区共用的浏览历史。后退和前进只移动当前位置，打开不同目的地才丢弃前进分支。
 * 通过 [rememberMochiNavigationHistory] 创建，交给一个 [MochiHistoryNavHost] 显示。
 */
@Stable
public class MochiNavigationHistory internal constructor(initialRoute: String, private val capacity: Int) {
    init {
        require(capacity > 0) { "History capacity must be positive" }
    }

    internal val routes = mutableStateListOf(initialRoute)
    private var cursor by mutableIntStateOf(0)
    internal var activeSlot: TabPageSlot? = null

    /** 从最早到最新的访问记录快照。同一路由的多次访问分别保留。 */
    public val entries: List<String> get() = routes.toList()

    /** 当前访问在 [entries] 中的下标。 */
    public val currentIndex: Int get() = cursor

    /** 直接跳到指定访问，不截断前进分支。下标无效或已经在该位置时返回 false。 */
    public fun goTo(index: Int): Boolean {
        if (index !in routes.indices || index == cursor) return false
        cursor = index
        return true
    }

    /** 移除当前页之前与之后的所有访问，只保留当前页。 */
    public fun clear() {
        val keep = current
        cursor = 0
        routes[0] = keep
        routes.removeRange(1, routes.size)
    }

    /** 当前显示的路由。 */
    public val current: String get() = routes[cursor]

    /** 当前位置之前是否还有记录。 */
    public val canGoBack: Boolean get() = cursor > 0

    /** 当前位置之后是否还有记录。 */
    public val canGoForward: Boolean get() = cursor < routes.lastIndex

    /** 访问新路由。重复访问当前页时保留前进分支并返回 false。 */
    public fun navigate(route: String): Boolean {
        if (route == current) return false
        routes.removeRange(cursor + 1, routes.size)
        if (routes.size == capacity) routes.removeAt(0)
        routes.add(route)
        cursor = routes.lastIndex
        return true
    }

    /** 后退一页，在最早的记录处返回 false。 */
    public fun goBack(): Boolean = goTo(cursor - 1)

    /** 前进一页，在最新的记录处返回 false。 */
    public fun goForward(): Boolean = goTo(cursor + 1)

    /** 再点当前目录时，调用页面通过 [MochiTabReselectHandler] 登记的回顶操作。 */
    public suspend fun reselectCurrent() {
        activeSlot?.action?.invoke()
    }

    internal companion object {
        fun saver(capacity: Int): Saver<MochiNavigationHistory, Any> = listSaver<MochiNavigationHistory, String>(
            save = { listOf(it.cursor.toString()) + it.routes },
            restore = { saved ->
                val history = MochiNavigationHistory(saved[1], capacity)
                history.routes.addAll(saved.drop(2))
                history.cursor = saved.first().toInt()
                history
            },
        )
    }
}

/**
 * 创建并记住可以前进和后退的浏览记录，传给 [MochiHistoryNavHost]。
 *
 * @param initialRoute 第一个页面。
 * @param capacity 最多保留多少条记录，包含当前页面。
 */
@Composable
public fun rememberMochiNavigationHistory(initialRoute: String, capacity: Int = 32): MochiNavigationHistory =
    rememberSaveable(initialRoute, capacity, saver = MochiNavigationHistory.saver(capacity)) {
        MochiNavigationHistory(initialRoute, capacity)
    }

/**
 * 像浏览器一样可以前进和后退的页面区域，适合平板右侧的内容区或文档浏览。
 * 普通应用的逐级打开和返回用 [MochiNavHost]。
 *
 * @param history 浏览记录，用它打开、后退和前进。
 * @param handleBack 系统返回时是否先后退到上一条记录。
 * @param content 根据路由显示页面。
 */
@Composable
public fun MochiHistoryNavHost(
    history: MochiNavigationHistory,
    modifier: Modifier = Modifier,
    handleBack: Boolean = true,
    content: @Composable (route: String) -> Unit,
) {
    BackHandler(enabled = handleBack && history.canGoBack) { history.goBack() }
    val current = history.current
    MochiTabPageTransition(
        targetState = current,
        pages = null,
        onPageChange = {},
        background = MochiDefaults.groupedBackground(),
        modifier = modifier,
        savedPages = history.routes.toSet(),
    ) { route ->
        val slot = remember { TabPageSlot() }
        if (route == current) {
            DisposableEffect(history, slot) {
                history.activeSlot = slot
                onDispose { if (history.activeSlot === slot) history.activeSlot = null }
            }
        }
        // 切页时两个图层会短暂共存，只有当前目标页能提供卡片缩回位置。
        val outer = LocalMochiTabPageShown.current
        val shown = remember(history, route, outer) { { history.current == route && outer() } }
        CompositionLocalProvider(LocalMochiTabPage provides slot, LocalMochiTabPageShown provides shown) {
            content(route)
        }
    }
}
