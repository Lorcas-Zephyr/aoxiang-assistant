// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.CompletableDeferred
import ui.feice.mochi.utils.smoothstep

/**
 * 保存打开过的页面，并用来打开新页面和返回。用 [rememberMochiNavigator] 创建，交给 [MochiNavHost] 显示。
 * 旋转屏幕或系统回收后，页面列表仍会恢复。
 *
 * ```kotlin
 * navigator.push("detail/42")                  // 打开页面
 * navigator.push("detail/42", from = "card-42") // 从标记过的卡片展开
 * navigator.pop()                              // 返回
 * ```
 */
@Stable
public class MochiNavigator internal constructor(root: String, restored: List<MochiNavEntry>?, nextId: Int) {
    internal val entries = mutableStateListOf<MochiNavEntry>()

    /** 被 popTo 等直接移出栈的页面 id，由 MochiNavHost 统一清理 SaveableStateHolder，防止状态泄漏 */
    internal val orphanedIds = mutableStateListOf<Int>()
    internal var nextId: Int = nextId
        private set

    init {
        if (restored.isNullOrEmpty()) {
            entries += MochiNavEntry(this.nextId++, root, null, opened = true)
        } else {
            for (i in restored.indices) {
                restored[i].parentEntry = restored.getOrNull(i - 1)
            }
            entries += restored
        }
    }

    /** 返回栈由应用的列表持有时的同步器（见 [MochiNavDisplay]），自己管栈时为 null */
    internal var external: NavStackSync? = null

    /** 当前返回栈（不含正在关闭的页）。由 [MochiNavDisplay] 创建时是各页 `contentKey` 的文字形式 */
    public val backStack: List<String>
        get() = external?.targets?.map { it.route } ?: entries.filter { !it.closing }.map { it.route }

    /** 最上面（没在关闭）的路由 */
    public val current: String get() = entries.last { !it.closing }.route

    /** 能不能返回（栈里除了根还有页） */
    public val canPop: Boolean
        get() = external?.let { it.targets.size > 1 } ?: (entries.count { !it.closing } > 1)

    /** 有页面正在打开、拖动返回或关闭 */
    public val isTransitioning: Boolean get() = entries.any { it.inTransition }

    private var durationScaleState by mutableFloatStateOf(1f)

    /**
     * 页面转场时长倍率（默认 `1f`；设为 `3f` 可将所有推入与返回动画放慢 3 倍以便逐帧观察细节）。
     */
    public var durationScale: Float
        get() = durationScaleState
        set(value) {
            durationScaleState = if (value.isFinite()) value.coerceAtLeast(0f) else 1f
        }

    internal var hostDefaultTransition: MochiPageTransition by mutableStateOf(MochiPageTransition.PlatformDefault)
    internal var hostPageTransition: ((String) -> MochiPageTransition?)? by mutableStateOf(null)

    internal fun effectiveTransition(e: MochiNavEntry): MochiPageTransition = e.explicitTransition
        ?: if (e.source != null) {
            MochiPageTransition.IosZoom
        } else {
            hostPageTransition?.invoke(e.route) ?: hostDefaultTransition
        }

    internal fun usesSourceMorph(e: MochiNavEntry): Boolean = e.source != null && effectiveTransition(e).supportsSourceMorph

    /**
     * 打开新页面。
     *
     * @param route 新页面的路由。
     * @param from 从哪张卡片展开，传入它在 [mochiNavSource] 里的标识。不传时使用默认动画。
     */
    public fun push(route: String, from: String? = null) {
        pushInternal(route = route, from = from, explicitTransition = null)
    }

    /**
     * 用指定的动画打开新页面，返回时使用相同的动画。
     *
     * @param route 新页面的路由。
     * @param transition 页面动画。
     * @param from 从哪张卡片展开，传入它在 [mochiNavSource] 里的标识。只对支持从卡片展开的动画有效。
     */
    public fun push(route: String, transition: MochiPageTransition, from: String? = null) {
        pushInternal(route = route, from = from, explicitTransition = transition)
    }

    private fun pushInternal(route: String, from: String?, explicitTransition: MochiPageTransition?) {
        checkOwnsStack("push")
        openPage(route, from, explicitTransition, target = null)
    }

    private fun checkOwnsStack(action: String) {
        check(external == null) {
            "MochiNavDisplay 的返回栈在应用手里，$action 不可用，请直接增删传给它的列表 / " +
                "The app owns the back stack of MochiNavDisplay. Edit that list instead of calling $action."
        }
    }

    internal fun openPage(route: String, from: String?, explicitTransition: MochiPageTransition?, target: NavTarget?) {
        pendingPops = 0
        val effectiveFrom = if (explicitTransition != null && !explicitTransition.supportsSourceMorph) null else from
        // 正在退出的同一页（同一个来源、同一预设且未转侧滑/丢失目标）：直接原地掉头重开，位置与速度连续
        val leaving = entries.asReversed().takeWhile { it.closing }.firstOrNull {
            it.source == effectiveFrom &&
                it.explicitTransition == explicitTransition &&
                it.route == route &&
                it.identity == target?.identity &&
                it.callerSideExit == null &&
                !it.callerTargetLost
        }
        if (leaving != null) {
            if (effectiveFrom != null) {
                val openTop = entries.lastOrNull { !it.closing }
                if (openTop != null && openTop !== leaving) {
                    leaving.parentEntry = openTop
                }
                leaving.callerSnapshot?.resumeOpen(leaving.move.value)
                leaving.callerReturnStarted = false
                leaving.callerTargetLost = false
                if (entries.lastOrNull() !== leaving) {
                    entries.remove(leaving)
                    entries.add(leaving)
                }
            }
            leaving.pageKey = target?.key
            leaving.closing = false
            return
        }
        // 同一页换了来源重新打开，没法接着原来的转场走。两份内容不能同时存在，直接收掉旧的
        if (target != null) {
            entries.filter { it.closing && it.identity == target.identity }.forEach {
                remove(it)
                orphanedIds += it.id
            }
        }
        // 允许旧卡片缩回与新卡片展开并行过渡；若推入无来源页，则先收尾挂在同一父页上的残余缩回卡片
        val parent = entries.lastOrNull { !it.closing }
        if (effectiveFrom == null && parent != null) {
            finishSourceReturnsTo(parent)
        }
        entries += MochiNavEntry(nextId++, route, effectiveFrom, opened = false, explicitTransition = explicitTransition).also {
            it.identity = target?.identity
            it.pageKey = target?.key
            it.parentEntry = parent
        }
    }

    /**
     * 返回上一页（带转场）。栈里只剩根时返回 false。
     */
    public fun pop(): Boolean {
        external?.let { return it.requestPop(1) }
        return closeTop()
    }

    internal fun closeTop(): Boolean {
        val open = entries.filter { !it.closing }
        if (open.size <= 1) return false
        val target = open.last()
        if (target.source != null) {
            finishReturnsTo(target)
        } else {
            finishSourceReturnsTo(target)
        }
        target.closing = true
        return true
    }

    /**
     * 立即移除根页以上的全部页面，包括仍在缩回的卡片。适用于侧栏已经切换根页内容的情况。
     * 如果根页没有子页则返回 false。普通返回仍使用 [pop]。
     */
    public fun popToRootImmediately(): Boolean {
        checkOwnsStack("popToRootImmediately")
        if (entries.size <= 1) return false
        pendingPops = 0
        while (entries.size > 1) {
            val discarded = entries.removeAt(entries.lastIndex)
            discarded.callerSnapshot?.dispose()
            orphanedIds += discarded.id
        }
        return true
    }

    private fun finishSourceReturnsTo(parent: MochiNavEntry) {
        for (i in entries.lastIndex downTo 0) {
            val child = entries[i]
            if (child.closing && child.source != null && under(child) === parent) {
                finishReturnsTo(child)
                val removed = entries.removeAt(i)
                removed.callerSnapshot?.dispose()
                orphanedIds += removed.id
            }
        }
    }

    private fun finishReturnsTo(parent: MochiNavEntry) {
        for (i in entries.lastIndex downTo 0) {
            val child = entries[i]
            if (child.closing && under(child) === parent) {
                finishReturnsTo(child)
                val removed = entries.removeAt(i)
                removed.callerSnapshot?.dispose()
                orphanedIds += removed.id
            }
        }
    }

    /** 排队中的返回次数（保留内部兼容） */
    internal var pendingPops = 0

    /** 一页关完后调用：有排队的返回就接着执行 */
    internal fun onClosed() {
        if (pendingPops > 0) {
            pendingPops--
            pop()
        }
    }

    /**
     * [entry] 被上面那页盖住了多少：0 = 上面没页或没打开，1 = 完全盖住。跟着转场进度和返回手势走
     */
    internal fun coverOf(entry: MochiNavEntry): Float {
        val directAbove = above(entry) ?: return 0f
        if (directAbove.source == null) {
            return slideCoverOf(entry)
        }
        var maxCover = 0f
        for (i in 0 until entries.size) {
            val page = entries[i]
            if (page !== entry && page.source != null && !page.callerTargetLost && under(page) === entry) {
                val side = page.callerSideExit
                val base = if (side != null) {
                    side.clipProgress * (1f - side.progress.value)
                } else {
                    effectiveClip(page)
                }
                val c = (base.coerceIn(0f, 1f) * (1f - CoverBackReveal * page.back.value)).coerceIn(0f, 1f)
                if (c > maxCover) maxCover = c
            }
        }
        return maxCover
    }

    /** Keep the exposed page's offset continuous when an outgoing slide is removed. */
    internal fun slideCoverOf(entry: MochiNavEntry): Float {
        val index = entries.indexOf(entry)
        if (index < 0) return 0f
        var cover = 0f
        for (i in index + 1 until entries.size) {
            val page = entries[i]
            if (page.source != null) break
            cover = maxOf(cover, slideProgress(page))
            if (cover >= 1f) return 1f
        }
        return cover
    }

    /** 栈里从这一页打开的最顶层子页面 */
    internal fun above(entry: MochiNavEntry): MochiNavEntry? {
        for (i in entries.lastIndex downTo 0) {
            val candidate = entries[i]
            if (candidate !== entry && under(candidate) === entry) return candidate
        }
        return null
    }

    /**
     * 返回到栈里第 [index] 页（0 = 根，按 [backStack] 的顺序）。侧推页面从各自当前位置一起退出。
     * 返回 false：index 不在栈里，或者已经在那一页
     */
    public fun popTo(index: Int): Boolean {
        external?.let {
            val last = it.targets.lastIndex
            return index in 0 until last && it.requestPop(last - index)
        }
        val open = entries.filter { !it.closing }
        if (index < 0 || index >= open.lastIndex) return false
        closeAbove(open[index])
        return true
    }

    /** 关掉 [destination] 之上的全部页面 */
    internal fun closeAbove(destination: MochiNavEntry) {
        pendingPops = 0
        val destIdx = entries.indexOf(destination)
        val exiting = entries.subList(destIdx + 1, entries.size)
        if (exiting.all { it.source == null }) {
            exiting.forEach { it.closing = true }
            return
        }
        for (i in entries.lastIndex downTo destIdx + 1) {
            if (entries[i].closing) {
                val removed = entries.removeAt(i)
                removed.callerSnapshot?.dispose()
                orphanedIds += removed.id
            }
        }
        val top = entries.last()
        while (entries.size > destIdx + 2) {
            val removed = entries.removeAt(destIdx + 1)
            removed.callerSnapshot?.dispose()
            orphanedIds += removed.id
        }
        top.parentEntry = destination
        top.closing = true
    }

    /** 按应用列表重排已经停稳的栈：丢掉不在列表里的页，补上缺的页。[order] 自底向顶，不含正在关闭的页 */
    internal fun rebuild(order: List<MochiNavEntry>) {
        val closing = entries.filter { it.closing }
        entries.filter { !it.closing && it !in order }.forEach {
            it.callerSnapshot?.dispose()
            orphanedIds += it.id
        }
        order.forEachIndexed { i, e -> e.parentEntry = order.getOrNull(i - 1) }
        val next = order + closing
        if (entries.size != next.size || next.indices.any { entries[it] !== next[it] }) {
            entries.clear()
            entries += next
        }
    }

    internal fun newSettledEntry(target: NavTarget): MochiNavEntry = MochiNavEntry(
        id = nextId++,
        route = target.route,
        source = target.source.takeIf { target.transition?.supportsSourceMorph != false },
        opened = true,
        explicitTransition = target.transition,
    ).also {
        it.identity = target.identity
        it.pageKey = target.key
    }

    internal fun remove(entry: MochiNavEntry) {
        entry.callerSnapshot?.dispose()
        entries.remove(entry)
    }

    internal fun under(entry: MochiNavEntry): MochiNavEntry? {
        val parent = entry.parentEntry
        if (parent != null && parent in entries) return parent
        val i = entries.indexOf(entry)
        return if (i > 0) entries[i - 1] else null
    }

    // —— 来源登记（布局 / 绘制时读，不需要在静止态触发重组）——

    private val sources = HashMap<String, SourceHandle>()

    internal fun registerSource(h: SourceHandle) {
        sources[h.key] = h
        for (i in entries.lastIndex downTo 0) {
            val e = entries[i]
            if (e.source == h.key && (h.entry == null || under(e) === h.entry)) {
                e.callerSnapshot?.let { it.liveHandle = h }
            }
        }
    }

    internal fun unregisterSource(h: SourceHandle) {
        if (sources[h.key] === h) sources.remove(h.key)
    }

    internal fun source(key: String): SourceHandle? = sources[key]?.takeIf { it.shown() }

    internal fun activeSourceEntryFor(h: SourceHandle): MochiNavEntry? {
        for (i in entries.lastIndex downTo 0) {
            val e = entries[i]
            if (e.source == h.key && !e.callerTargetLost && e.callerSideExit == null) {
                if (h.entry == null || under(e) === h.entry) return e
            }
        }
        return null
    }

    internal fun hasReturningSourceEntry(key: String): Boolean = entries.any {
        it.source == key && (it.closing || it.backActive) && !it.callerTargetLost && it.callerSideExit == null
    }

    // —— 共享元素与遮挡物/隐藏栏的响应式版本（严格单向无环：placement 与 layer 拆开避免 draw 自激）——

    internal var sharedPlacementVersion by mutableIntStateOf(0)
        private set

    internal fun notifySharedPlacementChanged() {
        sharedPlacementVersion++
    }

    internal var overlayLayerVersion by mutableIntStateOf(0)
        private set

    internal fun notifyOverlayLayerReady() {
        overlayLayerVersion++
    }

    internal var carriedLayerVersion by mutableIntStateOf(0)
        private set

    internal fun notifyCarriedLayerUpdated() {
        carriedLayerVersion++
    }

    // —— 共享元素（mochiNavSharedElement）——

    private val shared = ArrayList<SharedHandle>()

    internal val sharedHandles: List<SharedHandle>
        get() {
            sharedPlacementVersion
            overlayLayerVersion
            return shared
        }

    internal fun registerShared(h: SharedHandle) {
        shared += h
        sharedPlacementVersion++
        overlayLayerVersion++
    }

    internal fun unregisterShared(h: SharedHandle) {
        shared -= h
        sharedPlacementVersion++
        overlayLayerVersion++
    }

    internal fun sharedFor(key: String, entry: MochiNavEntry): SharedHandle? {
        for (i in 0 until shared.size) {
            val h = shared[i]
            if (h.entry === entry && h.key == key) return h
        }
        return null
    }

    internal fun isSharedActive(h: SharedHandle): Boolean {
        sharedPlacementVersion
        val ownerEntry = h.entry ?: return false
        for (idx in entries.lastIndex downTo 0) {
            val morph = entries[idx]
            if (morph.source == null || !morph.inTransition || morph.callerTargetLost || morph.callerSideExit != null) {
                continue
            }
            val under = under(morph) ?: continue
            val other = when (ownerEntry) {
                morph -> under
                under -> morph
                else -> continue
            }
            for (i in 0 until shared.size) {
                val item = shared[i]
                if (item !== h && item.entry === other && item.key == h.key && item.placed && item.coords?.isAttached == true) {
                    return true
                }
            }
        }
        return false
    }

    internal fun activeSharedMaskForSource(h: SourceHandle): Int {
        sharedPlacementVersion
        val ownerEntry = h.entry ?: activeSourceEntryFor(h)?.let { under(it) } ?: return 0
        var mask = 0
        var bit = 1
        for (i in 0 until shared.size) {
            val sh = shared[i]
            if (sh.entry === ownerEntry) {
                if (isSharedActive(sh)) mask = mask or bit
                bit = bit shl 1
            }
        }
        return mask
    }

    // —— 遮挡物（顶栏、底栏、滚动边缘渐隐，见 mochiNavOccluder）——

    private val occluders = ArrayList<OccluderHandle>()

    internal val occluderHandles: List<OccluderHandle>
        get() {
            overlayLayerVersion
            return occluders
        }

    internal fun registerOccluder(h: OccluderHandle) {
        occluders += h
        overlayLayerVersion++
    }

    internal fun unregisterOccluder(h: OccluderHandle) {
        occluders -= h
        overlayLayerVersion++
    }

    // —— 收起的栏（mochiHideWhenCovered）——

    private val hidden = ArrayList<HideHandle>()

    internal val hiddenHandles: List<HideHandle>
        get() {
            overlayLayerVersion
            return hidden
        }

    internal fun registerHidden(h: HideHandle) {
        hidden += h
        overlayLayerVersion++
    }

    internal fun unregisterHidden(h: HideHandle) {
        hidden -= h
        overlayLayerVersion++
    }

    internal fun hasHiddenHandlesFor(entry: MochiNavEntry): Boolean {
        overlayLayerVersion
        for (i in 0 until hidden.size) {
            if (hidden[i].entry === entry) return true
        }
        return false
    }

    internal fun isCarriedUnderSource(entry: MochiNavEntry): Boolean {
        for (i in 0 until entries.size) {
            val p = entries[i]
            if (p !== entry && p.source != null && p.inTransition && under(p) === entry) return true
        }
        return false
    }

    internal fun isMovingOrCovered(entry: MochiNavEntry): Boolean = entry.inTransition || above(entry) != null

    internal fun carriedShift(entry: MochiNavEntry, c: LayoutCoordinates): Float {
        if (!isCarriedUnderSource(entry)) return 0f
        for (i in 0 until hidden.size) {
            val h = hidden[i]
            if (h.entry !== entry || !h.shown()) continue
            val hc = h.coords ?: continue
            var p: LayoutCoordinates? = c
            while (p != null) {
                if (p === hc) return hideOffset(h)
                p = p.parentCoordinates
            }
        }
        return 0f
    }

    internal fun hideOffset(h: HideHandle): Float {
        val e = h.entry ?: return 0f
        if (above(e)?.source == null) return 0f
        return (h.height + h.below) * smoothstep(0f, HideDoneAt, coverOf(e))
    }

    // —— 跨页共享的顶栏（见 MochiNavBarItem.kt）——

    private val bars = ArrayList<BarHandle>()

    private var barsVersion by mutableIntStateOf(0)

    internal val barHandles: List<BarHandle>
        get() {
            barsVersion
            return bars
        }

    internal fun registerBar(h: BarHandle) {
        bars += h
        barsVersion++
    }

    internal fun unregisterBar(h: BarHandle) {
        bars -= h
        barsVersion++
    }

    internal fun invalidateBars() {
        barsVersion++
    }

    internal fun barsOf(entry: MochiNavEntry): List<BarHandle> {
        barsVersion
        return bars.filter { it.entry === entry && it.shown() }
    }

    internal val hasSlideTransition: Boolean
        get() = entries.size >= 2 && entries.last().let {
            !usesSourceMorph(it) && effectiveTransition(it).usesSharedTopBar && it.inTransition
        }

    internal fun slideChainStartIndex(): Int {
        val n = entries.size
        if (n < 2) return -1
        fun sliding(e: MochiNavEntry) = !usesSourceMorph(e) && effectiveTransition(e).usesSharedTopBar && e.inTransition
        if (!sliding(entries[n - 1])) return -1
        var i = n - 1
        while (i >= 1 && sliding(entries[i])) i--
        return i
    }

    internal fun isBarCarried(h: BarHandle): Boolean {
        barsVersion
        val start = slideChainStartIndex()
        if (start < 0) return false
        val base = entries[start]
        if (base.contentCoords?.takeIf { it.isAttached } == null) return false
        val e = h.entry ?: return false
        var inChain = false
        for (i in start until entries.size) {
            if (entries[i] === e) {
                inChain = true
                break
            }
        }
        if (!inChain) return false
        val page = e.contentCoords?.takeIf { it.isAttached } ?: return false
        return h.restRect(page) != null
    }

    internal fun hasSharedBarGlassInSlideChain(): Boolean {
        val handles = barHandles
        if (handles.isEmpty()) return false
        val start = slideChainStartIndex()
        if (start < 0) return false
        for (i in start until entries.size) {
            val e = entries[i]
            for (j in 0 until handles.size) {
                val h = handles[j]
                if (h.entry === e && h is BarShapeHandle && h.glass != null && h.shown()) {
                    return true
                }
            }
        }
        return false
    }

    /** 提供当前导航器的读取入口。 */
    public companion object {
        /** 最近一层 [MochiNavHost] 的导航器，宿主外返回 null。 */
        public val current: MochiNavigator?
            @Composable @ReadOnlyComposable
            get() = LocalMochiNavigator.current

        internal fun saver(root: String): Saver<MochiNavigator, Any> = listSaver<MochiNavigator, String>(
            save = { nav ->
                buildList {
                    add("v2:${nav.nextId}")
                    nav.entries.filter { !it.closing }.forEach {
                        add(it.id.toString())
                        add(it.route)
                        add(it.source ?: "")
                        add(it.explicitTransition?.name ?: "")
                    }
                }
            },
            restore = { list ->
                val header = list[0]
                if (header.startsWith("v2:")) {
                    val next = header.removePrefix("v2:").toInt()
                    val restored = list.drop(1).chunked(4).map { (id, route, source, transName) ->
                        val tr = transName.takeIf { it.isNotEmpty() }?.let { name ->
                            MochiPageTransition.entries.firstOrNull { it.name == name }
                        }
                        MochiNavEntry(id.toInt(), route, source.ifEmpty { null }, opened = true, explicitTransition = tr)
                    }
                    MochiNavigator(root, restored, next)
                } else {
                    val next = header.toInt()
                    val restored = list.drop(1).chunked(3).map { (id, route, source) ->
                        MochiNavEntry(id.toInt(), route, source.ifEmpty { null }, opened = true)
                    }
                    MochiNavigator(root, restored, next)
                }
            },
        )
    }
}

/**
 * 创建并记住导航器。
 *
 * @param root 第一个页面的路由，不能再往前返回。
 */
@Composable
public fun rememberMochiNavigator(root: String): MochiNavigator =
    rememberSaveable(root, saver = MochiNavigator.saver(root)) { MochiNavigator(root, null, 0) }

internal val LocalMochiNavigator = staticCompositionLocalOf<MochiNavigator?> { null }

internal val LocalMochiNavEntry = staticCompositionLocalOf<MochiNavEntry?> { null }

/** 栈里的一页和它的转场状态 */
@Stable
internal class MochiNavEntry(
    val id: Int,
    val route: String,
    val source: String?,
    opened: Boolean,
    val explicitTransition: MochiPageTransition? = null,
) {
    /** 应用列表里对应的页（[MochiNavDisplay]），字符串路由的页为 null */
    var identity: NavIdentity? = null

    /** 传给页面内容的键。关闭中的页保留最后一次的键，退场时内容不变 */
    var pageKey: Any? by mutableStateOf(null)

    /** 宿主下层页面（并发多卡片退场/进场时保持各自真实的父页面归属） */
    var parentEntry: MochiNavEntry? = null

    /** 缩放通道进度：0 = 源卡片宽，1 = 整屏宽（退场时允许微回弹 < 0f） */
    val progress = Animatable(if (opened) 1f else 0f)

    val barMotion by lazy(LazyThreadSafetyMode.NONE) { SharedBarMotion(if (opened) 1f else 0f) }

    /** 位移与 0..0.3 页面显影通道进度（退场时允许微回弹 < 0f） */
    val move = Animatable(if (opened) 1f else 0f)

    /**
     * 底边揭露、圆角插值与压暗的无回弹通道（0..1）。
     * 仅在 MochiNavHost 真实动画或跟手期置 [clipIndependent] = true；
     * 未挂载宿主直接 snapTo(progress) 的单元测试通过 [effectiveClip] 自动回退读取 [progress]。
     */
    val clip = Animatable(if (opened) 1f else 0f)
    var clipIndependent by mutableStateOf(false)

    /** 来源卡片快照与几何跟随器（非快照字段，避免在布局或绘制阶段惰性绑定时污染 Snapshot 观察者） */
    var callerSnapshot: NavCallerSnapshot? = null

    /** 页面根骨架登记的画布底色（非快照字段），供宽屏来源容器变形期间填充目标页底部超出区 */
    var pageBackground: Color = Color.Unspecified

    /** 原卡片滚出屏幕后的侧滑退场控制器 */
    var callerSideExit: CallerSideExit? by mutableStateOf(null)
    var sideExitVelocity = 0f

    /** 退场中途原卡片滚出视口时置 true，隐藏变形容器并等待共享手势释放后销毁 */
    var callerTargetLost by mutableStateOf(false)

    /** 本轮退场是否已锚定返回起点（防止预测性返回松手提交后 LaunchedEffect 重复重置） */
    var callerReturnStarted by mutableStateOf(false)

    /** 退场中的卡片上是否有活跃指针正在共享触摸给底层页面 */
    var callerGestureActive by mutableStateOf(false)

    /** 侧推页：预测性返回松手那一刻的速度（打开进度 / 秒，往关闭方向为负） */
    var releaseVelocity = 0f

    /** 兼容外部单测直接驱动的预测性返回预演量 0..1 */
    val back = Animatable(0f)

    var backEdge by mutableIntStateOf(0)

    var backDy by mutableFloatStateOf(0f)

    var backActive by mutableStateOf(false)

    /**
     * 当前侧推转场是否从已打开端（1 → 0）发起：用于保持返回手势中途取消（1 → 0.5 → 1）或推入中途返回时沿着同一条
     * 分裂 / 汇合轨迹连续折返，不在松手瞬间切换轨迹跳变
     */
    var morphReverse by mutableStateOf(false)
        private set

    /** 页面自身的无源转场折返方向标记：仅在 0 或 1 端点翻转，保证半途打断返回/重开时纵向与共享轴轨迹零跳变 */
    var slideReverse by mutableStateOf(false)
        private set

    fun beginSlideMotion(returning: Boolean) {
        if (source != null) return
        val pageP = slideProgress(this)
        if (returning && pageP >= 1f - MorphEpsilon) {
            slideReverse = true
        } else if (!returning && pageP <= MorphEpsilon) {
            slideReverse = false
        }
    }

    // 页面位置到达端点时，按钮可能还在回弹。等顶栏也落定才能换轨。
    fun beginBarMotion(returning: Boolean) {
        if (source != null) return
        beginSlideMotion(returning)
        val p = slideBarProgress(this)
        if (barMotion.pose != null && !barMotion.atRest(if (returning) 1f else 0f)) return
        if (returning && p >= 1f - MorphEpsilon) {
            morphReverse = true
        } else if (!returning && p <= MorphEpsilon) {
            morphReverse = false
        }
    }

    /** 宿主动画协程运行期计数 > 0 时使 [inTransition] O(1) 布尔短路，避免动画每帧反复唤醒下游 derivedStateOf */
    private var animatingCount by mutableIntStateOf(0)
    val animating: Boolean get() = animatingCount > 0

    internal fun beginAnimating() {
        animatingCount++
    }

    internal fun endAnimating() {
        animatingCount = (animatingCount - 1).coerceAtLeast(0)
    }

    var closing: Boolean
        get() = closingState
        set(value) {
            if (value != closingState) {
                turnVelocity = progress.velocity
                turnMoveVelocity = move.velocity
                turnClipVelocity = clip.velocity
                beginBarMotion(returning = value)
            }
            closingState = value
        }
    private var closingState by mutableStateOf(false)

    var turnVelocity = 0f
    var turnMoveVelocity = 0f
    var turnClipVelocity = 0f

    /** 从来源打开的页：交叉淡化时钟（0 → 1，按 MochiMotionTokens.Fade 150ms 走），对齐 0.3.0 的收起/掉头显隐时序 */
    val fade = Animatable(1f)
    var fadeClosing by mutableStateOf(false)
    var fadeFromSource = 0f
    var fadeFromPage = 1f
    var fadeFromOccluder = 0f

    /** 各通道实时稳态弹簧速度缓存：[0] = progress, [1] = move, [2] = clip；手势打断或转场收敛时即时清零 */
    val steadyVel = FloatArray(3)

    var started = false

    var contentCoords: LayoutCoordinates? by mutableStateOf(null)

    var coverReaderCount by mutableIntStateOf(0)
    var coverLayer: GraphicsLayer? by mutableStateOf(null)
    var coverCoords: LayoutCoordinates? = null

    val inTransition: Boolean by derivedStateOf {
        animating || closing || backActive || callerSideExit != null ||
            progress.isRunning || progress.value != 1f || back.value != 0f ||
            (
                source != null && (
                    move.isRunning || move.value != 1f || fade.isRunning ||
                        (clipIndependent && (clip.isRunning || clip.value != 1f))
                    )
                )
    }
}

/** 读取当前条目的有效揭露进度：宿主独立驱动期读 [MochiNavEntry.clip]，否则回退 [MochiNavEntry.progress] */
internal fun effectiveClip(e: MochiNavEntry): Float = if (e.clipIndependent) e.clip.value else e.progress.value

/** 来源元素（卡片）的登记信息 */
internal class SourceHandle(var key: String) {
    var entry: MochiNavEntry? = null
    var shown: () -> Boolean = AlwaysShown
    var coords: LayoutCoordinates? = null

    /** 是否处于已放置状态（布尔去重，仅在挂载/滚出回收切换时通知观察者，彻底避免 onGloballyPositioned 重排死循环） */
    var placed by mutableStateOf(false)

    /** 仅在关联条目退场期间且根坐标真实移动超过 0.5px 时更新，唤醒底层列表滚动跟随 */
    var livePosInRoot by mutableStateOf(Offset.Unspecified)
        private set

    /** 首次离屏图层录制完成信号（零 Snapshot 写入，避免在 draw 阶段触发快照失效） */
    var layerRecorded = CompletableDeferred<Unit>()
        private set

    var layer: GraphicsLayer? = null
    var size: Size = Size.Zero
    var radius: Float = 0f
    var color: Color = Color.Transparent

    fun updatePlacement(coordinates: LayoutCoordinates, trackLiveMotion: Boolean) {
        coords = coordinates
        if (!placed) placed = true
        if (trackLiveMotion && coordinates.isAttached) {
            val pos = coordinates.positionInRoot()
            val prev = livePosInRoot
            if (prev == Offset.Unspecified || (pos - prev).getDistanceSquared() > 0.25f) {
                livePosInRoot = pos
            }
        }
    }

    fun clearPlacement() {
        coords = null
        if (placed) placed = false
        if (livePosInRoot != Offset.Unspecified) livePosInRoot = Offset.Unspecified
    }

    fun resetRecordedSignal() {
        if (layerRecorded.isCompleted) {
            layerRecorded = CompletableDeferred()
        }
    }
}

internal class HideHandle {
    var entry: MochiNavEntry? = null
    var shown: () -> Boolean = AlwaysShown
    var coords: LayoutCoordinates? = null
    var layer: GraphicsLayer? = null
    var height: Float = 0f
    var below: Float = 0f
}

internal class OccluderHandle {
    var entry: MochiNavEntry? = null
    var shown: () -> Boolean = AlwaysShown
    var coords: LayoutCoordinates? = null
    var layer: GraphicsLayer? = null
}

/** 当前页面的打开动画是否已经结束。加载大量内容前先等它变为 `true`，可以避免动画卡顿。 */
@Composable
public fun rememberMochiNavSettled(): State<Boolean> {
    val e = LocalMochiNavEntry.current
    return remember(e) { derivedStateOf { e == null || (!e.inTransition && !e.closing) } }
}

/** 有来源的页直接改 back 预演时下面那页露出的比例（兼容回退） */
private const val CoverBackReveal = 0.6f
