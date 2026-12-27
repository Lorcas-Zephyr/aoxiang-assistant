// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.PlatformWindowInsetsProviderNode

/**
 * 把标题栏等占去的顶部高度当作状态栏边距交给正文。`WindowInsets.statusBars` 读组合局部变量，
 * `Modifier.statusBarsPadding()` 读布局树上最近的边距节点，两条路都要接上，否则顶栏背景让开了、标题没让开。
 */
@OptIn(InternalComposeUiApi::class)
@Composable
internal fun ProvideWindowTopInset(topPx: Int, content: @Composable () -> Unit) {
    val base = LocalPlatformWindowInsets.current
    val insets = remember(base, topPx) { TopWindowInsets(base, topPx) }
    CompositionLocalProvider(LocalPlatformWindowInsets provides insets) {
        Box(Modifier.fillMaxSize().then(TopInsetElement(topPx)), propagateMinConstraints = true) { content() }
    }
}

@OptIn(InternalComposeUiApi::class)
private class TopWindowInsets(private val base: PlatformWindowInsets, private val topPx: Int) : PlatformWindowInsets by base {
    override val statusBars = withTop(base.statusBars, topPx)
    override val systemBars = withTop(base.systemBars, topPx)

    override fun excluding(safeInsets: Boolean, ime: Boolean): PlatformWindowInsets {
        val rest = base.excluding(safeInsets, ime)
        return if (safeInsets) rest else TopWindowInsets(rest, topPx)
    }
}

private data class TopInsetElement(private val topPx: Int) : ModifierNodeElement<TopInsetNode>() {
    override fun create(): TopInsetNode = TopInsetNode(topPx)

    override fun update(node: TopInsetNode) = node.update(topPx)

    override fun InspectorInfo.inspectableProperties() {
        name = "windowTopInset"
        properties["topPx"] = topPx
    }
}

@OptIn(InternalComposeUiApi::class)
private class TopInsetNode(private var topPx: Int) : PlatformWindowInsetsProviderNode() {
    override fun calculatePlatformInsets(ancestorWindowInsets: PlatformWindowInsets): PlatformWindowInsets =
        TopWindowInsets(ancestorWindowInsets, topPx)

    fun update(topPx: Int) {
        if (this.topPx == topPx) return
        this.topPx = topPx
        windowInsetsInvalidated()
    }
}

@OptIn(InternalComposeUiApi::class)
private fun withTop(base: PlatformInsets, topPx: Int): PlatformInsets = PlatformInsets(
    getLeft = { base.left },
    getTop = { maxOf(base.top, topPx) },
    getRight = { base.right },
    getBottom = { base.bottom },
)
