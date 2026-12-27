// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

/** 列表里的一页。同一个 [contentKey] 出现多次时用 [occurrence] 区分（自底向顶从 0 数） */
internal data class NavIdentity(val contentKey: Any, val occurrence: Int)

internal class NavTarget(val identity: NavIdentity, val key: Any, val source: String?, val transition: MochiPageTransition?) {
    val route: String = identity.contentKey.toString()
}

/**
 * 把应用手里的页面列表变成 [navigator] 的打开、关闭转场。
 *
 * 只看栈顶怎么变：新栈顶原来就在栈里，就关掉它上面的页；不在就打开新页。
 * 栈顶以下的增删没有画面，等转场停稳再由 [settle] 对齐，过程中不会闪出中间页。
 */
internal class NavStackSync(val navigator: MochiNavigator) {
    var targets: List<NavTarget> by mutableStateOf(emptyList())
        private set

    var onBack: () -> Unit = {}
    var readTargets: () -> List<NavTarget> = { targets }

    /** 栈顶已经停稳，但下面的页和列表还没对齐 */
    val needsSettle: Boolean
        get() {
            val live = navigator.entries.filter { !it.closing }
            return live.size == navigator.entries.size &&
                live.last().let { !it.inTransition && it.progress.value == 1f } &&
                live.map { it.identity } != targets.map { it.identity }
        }

    /** 首次组合时直接摆好，不播转场。[restored] 里 contentKey 对得上的页沿用原来的 id，页内保存的状态才接得回去 */
    fun start(initial: List<NavTarget>) {
        targets = initial
        val restored = navigator.entries.toList()
        val reuse = restored.size == initial.size && restored.indices.all { restored[it].route == initial[it].route }
        if (reuse) {
            restored.forEachIndexed { i, e ->
                e.identity = initial[i].identity
                e.pageKey = initial[i].key
            }
        } else {
            navigator.rebuild(initial.map(navigator::newSettledEntry))
        }
    }

    /** 交给应用移除 [count] 页。应用可以不移除，那一页就留在原位 */
    fun requestPop(count: Int): Boolean {
        // 列表刚改过、界面还没跟上时也要按最新的来
        sync(readTargets())
        if (targets.size <= count) return false
        repeat(count) { onBack() }
        sync(readTargets())
        return true
    }

    fun sync(next: List<NavTarget>) {
        // 清空再填是常见写法，中间那一刻保持原样
        if (next.isEmpty()) return
        val top = next.last()
        if (live(top.identity) == null && targets.any { it.identity == top.identity }) settle()
        targets = next
        val destination = live(top.identity)
        if (destination == null) {
            navigator.openPage(top.route, top.source, top.transition, top)
        } else {
            val open = navigator.entries.filter { !it.closing }
            when (open.lastIndex - open.indexOf(destination)) {
                0 -> Unit
                1 -> navigator.closeTop()
                else -> navigator.closeAbove(destination)
            }
        }
        val byIdentity = next.associateBy { it.identity }
        navigator.entries.forEach { e -> if (!e.closing) byIdentity[e.identity]?.let { e.pageKey = it.key } }
    }

    /** 让栈和列表逐页对齐：移除被替换的页，补上直接插到下面的页 */
    fun settle() {
        val live = navigator.entries.filter { !it.closing }
        val order = targets.map { t -> live.firstOrNull { it.identity == t.identity } ?: navigator.newSettledEntry(t) }
        // 栈顶不在列表里说明列表刚变、还没同步，这时不能动
        if (order.lastOrNull() !== live.lastOrNull() && live.lastOrNull()?.identity !in targets.map { it.identity }) return
        navigator.rebuild(order)
    }

    private fun live(identity: NavIdentity) = navigator.entries.lastOrNull { !it.closing && it.identity == identity }

    companion object {
        val Saver: Saver<NavStackSync, Any> = listSaver<NavStackSync, String>(
            save = { sync ->
                val nav = sync.navigator
                buildList {
                    add(nav.nextId.toString())
                    sync.targets.forEach { t ->
                        val entry = nav.entries.lastOrNull { !it.closing && it.identity == t.identity }
                        // 列表里有、栈里还没补上的页没有状态可存，给一个用不到的 id
                        add((entry?.id ?: -1).toString())
                        add(t.route)
                        add(t.source ?: "")
                        add(t.transition?.name ?: "")
                    }
                }
            },
            restore = { saved ->
                var next = saved[0].toInt()
                val entries = saved.drop(1).chunked(4).map { (id, route, source, transition) ->
                    MochiNavEntry(
                        id = id.toInt().takeIf { it >= 0 } ?: next++,
                        route = route,
                        source = source.ifEmpty { null },
                        opened = true,
                        explicitTransition = MochiPageTransition.entries.firstOrNull { it.name == transition },
                    )
                }
                NavStackSync(MochiNavigator("", entries, next)).also { it.navigator.external = it }
            },
        )
    }
}

internal fun <K : Any> navTargets(
    backStack: List<K>,
    contentKey: (K) -> Any,
    source: (K) -> String?,
    transition: (K) -> MochiPageTransition?,
): List<NavTarget> {
    val seen = HashMap<Any, Int>()
    return backStack.map { key ->
        val id = contentKey(key)
        val occurrence = seen[id] ?: 0
        seen[id] = occurrence + 1
        NavTarget(NavIdentity(id, occurrence), key, source(key), transition(key))
    }
}
