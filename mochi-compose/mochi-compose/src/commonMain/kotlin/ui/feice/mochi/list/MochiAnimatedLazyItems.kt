// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.theme.LocalMochiReflowSpec

/**
 * 懒加载列表的默认动画：新增的项目淡入，其他项目平滑移开，删除的项目直接消失。
 * Mochi 的懒加载页面骨架默认使用它。第一次显示和滚动时没有动画。
 */
public object MochiLazyItemDefaults {
    /** 向已显示的列表插入条目时使用的淡入动画。 */
    public val FadeIn: FiniteAnimationSpec<Float> = tween(220)

    /** 移除时的淡出：默认 null，不淡出（见上） */
    public val FadeOut: FiniteAnimationSpec<Float>? = null

    /** 条目让位时采用临界阻尼，减少跟随卡片高度变化时的滞后。 */
    public val Placement: FiniteAnimationSpec<IntOffset> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset(1, 1))
}

/** 把 [this] 包一层：里面加的每个条目都自动带 [LazyItemScope.animateItem]。 */
public fun LazyListScope.withMochiItemAnimation(): LazyListScope = if (this is AnimatedLazyListScope) this else AnimatedLazyListScope(this)

private class AnimatedLazyListScope(private val delegate: LazyListScope) : LazyListScope {
    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        delegate.item(key, contentType) { Animated { content() } }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        delegate.items(count, key, contentType) { index ->
            Animated(fade = contentType(index) !is SectionRowType) { itemContent(index) }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    override fun stickyHeader(key: Any?, contentType: Any?, content: @Composable LazyItemScope.(Int) -> Unit) {
        delegate.stickyHeader(key, contentType, content)
    }
}

@Composable
private inline fun LazyItemScope.Animated(fade: Boolean = true, content: @Composable () -> Unit) {
    // 标题骨架已经包裹了列表项，直接为外层指定位置弹簧，避免重复绑定 animateItem。
    val reflow = LocalMochiReflowSpec.current as? SpringSpec<Float>
    val placement = when {
        reflow == null -> MochiLazyItemDefaults.Placement
        mochiReduceMotion() -> null
        else -> remember(reflow) { spring(reflow.dampingRatio, reflow.stiffness, IntOffset(1, 1)) }
    }
    Box(
        Modifier.animateItem(
            fadeInSpec = if (fade) MochiLazyItemDefaults.FadeIn else null,
            placementSpec = placement,
            fadeOutSpec = MochiLazyItemDefaults.FadeOut,
        ),
    ) { content() }
}
