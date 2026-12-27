// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import kotlinx.serialization.serializer
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.rememberMochiNavigator

/**
 * 用可序列化的类打开页面的导航器，用 [rememberMochiTypedNavigator] 创建，交给 [MochiTypedNavHost] 显示。
 *
 * ```kotlin
 * val navigator = rememberMochiTypedNavigator(HomeKey)
 * MochiTypedNavHost(navigator) {
 *     entry<HomeKey> { HomePage(onOpen = { id -> navigator.push(DetailKey(id)) }) }
 *     entry<DetailKey> { key -> DetailPage(key.id) }
 * }
 * ```
 *
 * 页面的类必须加上 `@Serializable`。[backStack] 和 [current] 只能在 [MochiTypedNavHost] 的页面里读取。
 */
@Stable
public class MochiTypedNavigator @PublishedApi internal constructor(
    /** 内部使用的 [MochiNavigator]，需要与接收它的组件配合时使用。 */
    public val mochiNavigator: MochiNavigator,
) {
    /** 由 [MochiTypedNavHost] 组合时安装；类型化解码都经过它 */
    internal var registry: MochiTypedRegistry? = null

    /** 当前返回栈的类型化 key（不含正在关闭的页）。未注册的路由抛 [IllegalStateException] */
    public val backStack: List<Any> get() = mochiNavigator.backStack.map(::decodeOrThrow)

    /** 最上面（没在关闭）的 key */
    public val current: Any get() = decodeOrThrow(mochiNavigator.current)

    /** 能不能返回（栈里除了根还有页） */
    public val canPop: Boolean get() = mochiNavigator.canPop

    /** 有页面正在打开、拖动返回或关闭 */
    public val isTransitioning: Boolean get() = mochiNavigator.isTransitioning

    /** 页面转场时长倍率（同 [MochiNavigator.durationScale]） */
    public var durationScale: Float
        get() = mochiNavigator.durationScale
        set(value) {
            mochiNavigator.durationScale = value
        }

    /**
     * 打开一页。
     * @param from 来源元素的 key（[ui.feice.mochi.navigation.mochiNavSource]）。给了就从那个元素
     *   「打开应用」式地长成整页；不给则采用当前宿主默认转场
     */
    public inline fun <reified T : Any> push(key: T, from: String? = null) {
        mochiNavigator.push(encodeMochiTypedRoute(serializer<T>(), key), from)
    }

    /**
     * 使用指定的 [MochiPageTransition] 预设打开一页（返回时对称采用同一预设退出）。
     * @param transition 本次跳转与对应返回所使用的页面转场预设
     * @param from 可选来源元素的 key（供支持来源变形的预设执行容器变形）
     */
    public inline fun <reified T : Any> push(key: T, transition: MochiPageTransition, from: String? = null) {
        mochiNavigator.push(encodeMochiTypedRoute(serializer<T>(), key), transition, from)
    }

    /** 返回上一页（带转场）。栈里只剩根时返回 false。 */
    public fun pop(): Boolean = mochiNavigator.pop()

    /**
     * 返回到栈里第 [index] 页（0 = 根，按 [backStack] 的顺序）。
     * 返回 false：index 不在栈里，或者已经在那一页
     */
    public fun popTo(index: Int): Boolean = mochiNavigator.popTo(index)

    /** 把路由字符串解码回 key；未注册或数据损坏返回 null（历史菜单标题等只读场景用） */
    public fun decodeRoute(route: String): Any? = registry?.decode(route)

    private fun decodeOrThrow(route: String): Any {
        val reg = registry ?: error("MochiTypedNavHost has not composed yet: backStack/current can only be read after the host composes")
        return reg.decode(route) ?: error("route is not registered in the entries of MochiTypedNavHost, or its data is corrupted: $route")
    }
}

/**
 * 创建并记住导航器，旋转屏幕或系统回收后仍会恢复。页面的类需要加上 `@Serializable`。
 *
 * @param root 第一个页面，不能再往前返回。
 */
@Composable
public inline fun <reified T : Any> rememberMochiTypedNavigator(root: T): MochiTypedNavigator {
    val core = rememberMochiNavigator(encodeMochiTypedRoute(serializer<T>(), root))
    return remember(core) { MochiTypedNavigator(core) }
}
