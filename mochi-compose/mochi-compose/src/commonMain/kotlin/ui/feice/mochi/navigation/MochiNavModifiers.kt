// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch

/**
 * 标记一张可以展开成页面的卡片。打开页面时传入相同的标识，页面就会从卡片的位置展开，返回时缩回来：
 *
 * ```kotlin
 * AlbumCard(Modifier.mochiNavSource("album-1", 26.dp, cardColor).clickable { navigator.push("album/1", from =
 * "album-1") })
 * ```
 *
 * 只在 [MochiNavHost] 或 [MochiNavDisplay] 里有效。卡片同时使用 `mochiPressDeform` 时，把它写在这个修饰符前面，
 * 页面就会从按下后的大小开始展开。
 *
 * @param key 标识，在同一页面里不能重复。
 * @param cornerRadius 卡片的圆角半径。
 * @param color 卡片的底色。
 */
public fun Modifier.mochiNavSource(key: String, cornerRadius: Dp, color: Color): Modifier =
    this then NavSourceElement(key, cornerRadius, color)

/** 没有效果，可以直接移除。从卡片展开页面用 [mochiNavSource]，让图片在两页之间移动用 [mochiNavSharedElement]。 */
@Deprecated("移除此修饰符。来源卡片转场使用 mochiNavSource。", ReplaceWith("this"))
@Suppress("UNUSED_PARAMETER")
public fun Modifier.mochiSharedElement(key: String): Modifier = this

private data class NavSourceElement(val key: String, val radius: Dp, val color: Color) : ModifierNodeElement<NavSourceNode>() {
    override fun create(): NavSourceNode = NavSourceNode(key, radius, color)

    override fun update(node: NavSourceNode) {
        node.update(key, radius, color)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiNavSource"
        properties["key"] = key
        properties["cornerRadius"] = radius
        properties["color"] = color
    }
}

private class NavSourceNode(key: String, private var radius: Dp, private var color: Color) :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode,
    DrawModifierNode {
    private val handle = SourceHandle(key)
    private var nav: MochiNavigator? = null
    private var localCoords: LayoutCoordinates? = null
    private var placed: Boolean = false

    @Suppress("SuspiciousCompositionLocalModifierRead")
    override fun onAttach() {
        nav = currentValueOf(LocalMochiNavigator)
        handle.entry = currentValueOf(LocalMochiNavEntry)
        handle.shown = currentValueOf(LocalMochiTabPageShown)
        sync()
        nav?.registerSource(handle)
    }

    override fun onDetach() {
        clearPlacement()
        nav?.unregisterSource(handle)
        nav = null
        handle.layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        handle.layer = null
        handle.resetRecordedSignal()
    }

    override fun onUnplaced() {
        // LazyColumn / LazyGrid 滚出视口回收不放置但仍保持 attached 时，必须立即清空坐标防止幽灵锚点
        clearPlacement()
    }

    private fun clearPlacement() {
        placed = false
        if (handle.coords === localCoords) {
            handle.clearPlacement()
        }
        localCoords = null
    }

    fun update(key: String, radius: Dp, color: Color) {
        val changed = key != handle.key || this.radius != radius || this.color != color
        val prevCoords = localCoords
        val wasPlaced = placed
        this.radius = radius
        this.color = color
        if (key != handle.key) {
            clearPlacement()
            nav?.unregisterSource(handle)
            handle.key = key
            nav?.registerSource(handle)
            if (wasPlaced && prevCoords?.isAttached == true) {
                onGloballyPositioned(prevCoords)
            }
        }
        if (changed) handle.resetRecordedSignal()
        if (isAttached) sync()
    }

    private fun sync() {
        handle.radius = with(requireDensity()) { radius.toPx() }
        handle.color = color
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        placed = true
        localCoords = coordinates
        handle.updatePlacement(coordinates, trackLiveMotion = false)
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        placed = true
        localCoords = coordinates
        handle.updatePlacement(
            coordinates,
            trackLiveMotion = nav?.hasReturningSourceEntry(handle.key) == true,
        )
    }

    override fun ContentDrawScope.draw() {
        handle.size = size
        val n = nav
        val activeEntry = n?.activeSourceEntryFor(handle)
        if (size.width < 1f || size.height < 1f) {
            if (activeEntry == null) drawContent()
            return
        }
        if (activeEntry != null) {
            // 订阅来源页内共享元素挂载状态，当目标页共享元素滚出视口 (b.onUnplaced) 时立即重录完整未挖空卡片
            n.activeSharedMaskForSource(handle)
        }
        val existing = handle.layer
        // 静止态采用 Auto 策略常驻保留轻量 RenderNode 显示列表（零离屏纹理分配），转场激活期切至 Offscreen：
        // 确保 push 首帧无论 EntryLayer 与本节点的 dirtyLayers 更新先后，srcLayer 均已就绪，彻底消除首帧空白卡闪烁；
        // 关闭结束 activeEntry 归空当帧立即原位 drawLayer(layer) 衔接，零闪烁回落
        val layer = existing ?: requireGraphicsContext().createGraphicsLayer().also { handle.layer = it }
        layer.compositingStrategy = if (activeEntry != null) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        layer.record { this@draw.drawContent() }
        handle.layerRecorded.complete(Unit)
        if (existing == null) {
            n?.notifyOverlayLayerReady()
        }
        if (activeEntry == null || activeEntry.contentCoords?.isAttached != true) {
            drawLayer(layer)
        }
    }
}

/**
 * 标记页面里浮在内容上面的遮挡物（顶栏、底栏、滚动边缘渐隐）。从这一页的卡片「打开应用」式展开时，
 * 卡片原本有一部分压在栏下面：变形中的容器不会一出发就把栏一下盖住，而是栏先留在容器上面、随打开进度淡掉，
 * 缩回来源时原路淡回来，落地时卡片仍在栏下面。
 *
 * 库里的 [MochiTitleBar]、[mochiScrollEdgeFade]、MochiTabBar、MochiBottomToolbar 已经自带；自己画的浮动栏加在最外层。
 * 不在 [MochiNavHost] 里时没有效果。
 */
public fun Modifier.mochiNavOccluder(): Modifier = this then OccluderElement

private object OccluderElement : ModifierNodeElement<OccluderNode>() {
    override fun create(): OccluderNode = OccluderNode()

    override fun update(node: OccluderNode) = Unit

    override fun hashCode(): Int = 0x0cc1

    override fun equals(other: Any?): Boolean = other === this

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiNavOccluder"
    }
}

private class OccluderNode :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    DrawModifierNode {
    private val handle = OccluderHandle()
    private var nav: MochiNavigator? = null

    @Suppress("SuspiciousCompositionLocalModifierRead")
    override fun onAttach() {
        val n = currentValueOf(LocalMochiNavigator) ?: return
        handle.entry = currentValueOf(LocalMochiNavEntry) ?: return
        handle.shown = currentValueOf(LocalMochiTabPageShown)
        nav = n
        n.registerOccluder(handle)
    }

    override fun onDetach() {
        nav?.unregisterOccluder(handle)
        nav = null
        handle.layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        handle.layer = null
        handle.coords = null
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        handle.coords = coordinates
    }

    override fun ContentDrawScope.draw() {
        if (size.width < 1f || size.height < 1f) {
            drawContent()
            return
        }
        val n = nav
        val existing = handle.layer
        // 常驻录制轻量 RenderNode 显示列表（Auto 策略零离屏纹理分配），确保从来源卡片打开的首帧
        // 无论 dirtyLayers 更新顺序如何，drawOccluders 都能立即读到非空图层、彻底消除首帧丢栏闪烁
        val layer = existing ?: requireGraphicsContext().createGraphicsLayer().also { handle.layer = it }
        layer.record { this@draw.drawContent() }
        if (existing == null) {
            n?.notifyOverlayLayerReady()
        }
        drawLayer(layer)
    }
}

/** 打开新页面时隐藏，返回时恢复，用于标签栏和底部工具栏。 */
public fun Modifier.mochiHideWhenCovered(): Modifier = this then HideWhenCoveredElement

private object HideWhenCoveredElement : ModifierNodeElement<HideWhenCoveredNode>() {
    override fun create(): HideWhenCoveredNode = HideWhenCoveredNode()

    override fun update(node: HideWhenCoveredNode) = Unit

    override fun hashCode(): Int = 0x60c0

    override fun equals(other: Any?): Boolean = other === this

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiHideWhenCovered"
    }
}

private class HideWhenCoveredNode :
    Modifier.Node(),
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    DrawModifierNode {
    private val handle = HideHandle()
    private var nav: MochiNavigator? = null
    private var belowMeasured = false
    private var pendingCarriedNotify = false

    @Suppress("SuspiciousCompositionLocalModifierRead")
    override fun onAttach() {
        nav = currentValueOf(LocalMochiNavigator)
        handle.entry = currentValueOf(LocalMochiNavEntry)
        handle.shown = currentValueOf(LocalMochiTabPageShown)
        nav?.registerHidden(handle)
    }

    override fun onDetach() {
        nav?.unregisterHidden(handle)
        nav = null
        pendingCarriedNotify = false
        handle.coords = null
        handle.layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        handle.layer = null
        belowMeasured = false
    }

    private fun refreshBelowIfUncovered() {
        val coordinates = handle.coords?.takeIf { it.isAttached } ?: return
        val e = handle.entry ?: return
        if ((nav?.coverOf(e) ?: 0f) > 0f) return
        val root = coordinates.findRootCoordinates()
        if (root.size.height > 0) {
            handle.below = (root.size.height - coordinates.positionInRoot().y - coordinates.size.height).coerceAtLeast(0f)
            belowMeasured = true
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        handle.height = p.height.toFloat()
        return layout(p.width, p.height) {
            p.place(0, 0)
        }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        belowMeasured = false
        handle.coords = coordinates
        refreshBelowIfUncovered()
    }

    override fun ContentDrawScope.draw() {
        if (size.width < 1f || size.height < 1f) return
        val n = nav
        val e = handle.entry
        if (!belowMeasured) refreshBelowIfUncovered()
        val existing = handle.layer
        // 常驻录制轻量 RenderNode 显示列表（Auto 策略零离屏纹理开销），消除 push 首帧 Spacer.drawBehind
        // 早于本节点 updateDisplayList 执行时 handle.layer 仍为 null 导致的 1 帧整栏消失闪烁
        val layer = existing ?: requireGraphicsContext().createGraphicsLayer().also { handle.layer = it }
        layer.record { this@draw.drawContent() }
        if (existing == null) {
            n?.notifyOverlayLayerReady()
            n?.notifyCarriedLayerUpdated()
        }
        val above = if (n != null && e != null) n.above(e) else null
        if (n != null && e != null && above != null && above.source != null) {
            val carried = n.isCarriedUnderSource(e)
            if (carried && existing != null && !pendingCarriedNotify && isAttached) {
                pendingCarriedNotify = true
                coroutineScope.launch {
                    pendingCarriedNotify = false
                    if (isAttached) n.notifyCarriedLayerUpdated()
                }
            }
            if (carried) return
            val dy = n.hideOffset(handle)
            if (dy < handle.height + handle.below - 0.5f) {
                translate(0f, dy) { drawLayer(layer) }
            }
            return
        }
        drawLayer(layer)
    }
}

/** 收起进度到这里时元素已经完全滑出去 */
internal const val HideDoneAt = 0.75f
