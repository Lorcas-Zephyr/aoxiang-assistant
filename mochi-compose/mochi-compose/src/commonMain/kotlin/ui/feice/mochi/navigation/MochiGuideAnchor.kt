// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 锚点向最近的宿主登记，嵌套页面可以安全复用相同的键。

package ui.feice.mochi.navigation

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo

/**
 * 在最近的 [MochiGuideHost] 中登记控件的可见范围。放在控件的点击区域上，保留原有点击和无障碍操作。
 * 列表里用数据的稳定标识，不用当前下标。离开布局后自动注销。
 */
public fun Modifier.mochiGuideAnchor(key: String): Modifier = this then GuideAnchorElement(key)

internal val LocalGuideAnchors = staticCompositionLocalOf<GuideAnchors?> { null }

internal class GuideAnchors {
    private data class Entry(val owner: Any, val bounds: Rect)

    private val entries = mutableStateMapOf<String, Entry>()

    fun bounds(key: String): Rect? = entries[key]?.bounds

    fun place(key: String, owner: Any, bounds: Rect) {
        if (bounds.isEmpty) remove(key, owner) else entries[key] = Entry(owner, bounds)
    }

    fun remove(key: String, owner: Any) {
        // 转场期间新旧控件可能短暂共用一个键。旧控件稍后退出时不能移除新控件。
        if (entries[key]?.owner === owner) entries.remove(key)
    }
}

private data class GuideAnchorElement(val key: String) : ModifierNodeElement<GuideAnchorNode>() {
    override fun create(): GuideAnchorNode = GuideAnchorNode(key)

    override fun update(node: GuideAnchorNode) {
        node.update(key)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiGuideAnchor"
        properties["key"] = key
    }
}

private class GuideAnchorNode(private var key: String) :
    Modifier.Node(),
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    private var anchors: GuideAnchors? = null
    private var coordinates: LayoutCoordinates? = null

    fun update(newKey: String) {
        if (key == newKey) return
        anchors?.remove(key, this)
        key = newKey
        coordinates?.takeIf { it.isAttached }?.let { onGloballyPositioned(it) }
    }

    @Suppress("SuspiciousCompositionLocalModifierRead")
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val current = currentValueOf(LocalGuideAnchors)
        if (current !== anchors) anchors?.remove(key, this)
        anchors = current
        this.coordinates = coordinates
        current?.place(key, this, coordinates.boundsInWindow())
    }

    override fun onUnplaced() = clear()

    override fun onReset() = clear()

    override fun onDetach() = clear()

    private fun clear() {
        anchors?.remove(key, this)
        anchors = null
        coordinates = null
    }
}
