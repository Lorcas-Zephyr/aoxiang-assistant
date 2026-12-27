// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import ui.feice.mochi.navigation.MochiNavDefaults
import ui.feice.mochi.navigation.MochiNavDisplay
import ui.feice.mochi.navigation.MochiNavSpec
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.MochiScreenCorners

/**
 * 用 Mochi 的动画显示 Navigation 3 的页面，直接替换 `NavDisplay` 即可，已有的页面和 `entryProvider` 不需要修改。
 * 没有使用 Navigation 3 时，用 `MochiNavHost` 或 `MochiNavDisplay`。
 *
 * ```kotlin
 * MochiNav3Display(
 *     backStack = backStack,
 *     onBack = { backStack.removeLastOrNull() },
 *     entryProvider = entryProvider {
 *         entry<Maps> { MapsPage(onOpen = { backStack.add(MapDetail(it)) }) }
 *         entry<MapDetail> { key -> MapDetailPage(key.id) }
 *     },
 * )
 * ```
 *
 * 单个页面的动画写在 `metadata` 里，见 [MochiNav3Metadata]。可以嵌套使用，返回时先处理里面的页面。
 * 不支持 `Scene`，一次只显示一个页面。
 *
 * @param backStack 从最早到最新的页面，至少一项。
 * @param onBack 需要返回时调用，在这里移除最后一项。不移除时页面会弹回原位。
 * @param entryDecorators 与 `NavDisplay` 的含义相同。传入自己的列表时，需要加上 `rememberSaveableStateHolderNavEntryDecorator()` 才能保留页面状态。
 * @param defaultTransition 默认的页面动画。
 * @param spec 打开和返回的动画参数。
 * @param corners 屏幕的圆角。传 `null` 时自动获取。
 * @param windowGlass 菜单和面板的玻璃是否取用整页画面。页面里有 `WebView` 等原生视图时传 `false`，否则部分设备会崩溃。
 * @param entryProvider 根据页面返回要显示的内容。
 */
@Composable
public fun <T : Any> MochiNav3Display(
    backStack: List<T>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    entryDecorators: List<NavEntryDecorator<T>> = listOf(rememberSaveableStateHolderNavEntryDecorator()),
    defaultTransition: MochiPageTransition = MochiNavDefaults.defaultTransition(),
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    windowGlass: Boolean = true,
    entryProvider: (key: T) -> NavEntry<T>,
) {
    val entries = rememberDecoratedNavEntries(backStack, entryDecorators, entryProvider)
    val owners = remember { ContentOwners() }
    MochiNavDisplay(
        backStack = entries.mapIndexed { i, entry ->
            Page(entry, (i + 1..entries.lastIndex).any { entries[it].contentKey == entry.contentKey })
        },
        onBack = onBack,
        modifier = modifier,
        contentKey = { it.entry.contentKey },
        source = { it.entry.metadata[MochiNav3Metadata.SourceKey] as? String },
        pageTransition = { it.entry.metadata[MochiNav3Metadata.TransitionKey] as? MochiPageTransition },
        defaultTransition = defaultTransition,
        spec = spec,
        corners = corners,
        windowGlass = windowGlass,
    ) { page ->
        val claim = remember(owners, page.entry.contentKey) { ContentClaim(owners, page.entry.contentKey) }
        if (claim.hold(page.repeatedAbove)) page.entry.Content()
    }
}

/** @property repeatedAbove 上面还有一页 contentKey 相同 */
private data class Page<T : Any>(val entry: NavEntry<T>, val repeatedAbove: Boolean)

/**
 * Navigation 3 按 contentKey 存页内状态和 ViewModel，同一个 key 的内容不能同时出现两份。
 * 返回栈里有重复的页时，转场中两份会短暂并存，这里保证只有一份在画。
 */
private class ContentOwners {
    val byKey = HashMap<Any, ContentClaim>()

    /** 有内容让出来时加一，叫醒等着的那一份 */
    var released by mutableIntStateOf(0)
}

private class ContentClaim(private val owners: ContentOwners, private val key: Any) : RememberObserver {
    fun hold(repeatedAbove: Boolean): Boolean {
        if (repeatedAbove) {
            release()
            return false
        }
        val owner = owners.byKey[key]
        if (owner == null) owners.byKey[key] = this
        if (owner == null || owner === this) return true
        owners.released
        return false
    }

    private fun release() {
        if (owners.byKey[key] !== this) return
        owners.byKey.remove(key)
        owners.released++
    }

    override fun onRemembered() = Unit

    override fun onForgotten() = release()

    override fun onAbandoned() = release()
}

/**
 * 写进 `NavEntry` 的 `metadata`，单独指定一页怎么打开。两项可以用 `+` 合并：
 * `entry<MapDetail>(metadata = MochiNav3Metadata.transition(MochiPageTransition.IosModal)) { … }`
 */
public object MochiNav3Metadata {
    internal const val SourceKey = "ui.feice.mochi.navigation3.source"
    internal const val TransitionKey = "ui.feice.mochi.navigation3.transition"

    /** 从带有同名 `mochiNavSource(key)` 的卡片或图标展开 */
    public fun source(key: String): Map<String, Any> = mapOf(SourceKey to key)

    /** 这一页打开和返回使用的转场 */
    public fun transition(transition: MochiPageTransition): Map<String, Any> = mapOf(TransitionKey to transition)
}
