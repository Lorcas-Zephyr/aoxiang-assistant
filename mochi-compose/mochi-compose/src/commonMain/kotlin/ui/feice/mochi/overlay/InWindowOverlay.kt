// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.effect.glass.GlassMotion
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.GlassSources
import ui.feice.mochi.effect.glass.LocalGlassMotion
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.WindowBackdropDemand
import ui.feice.mochi.effect.glass.mochiWindowBackdropSource
import ui.feice.mochi.effect.glass.overlayBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.rememberMochiCombinedBackdrop
import ui.feice.mochi.navigation.LocalMochiNavEntry
import ui.feice.mochi.utils.HostView

/**
 * [leaving]：前景开始离开（关闭动画一开始）就返回 true。从这一刻起新按下的手指整个手势都直接落到下面的页面上，
 * 浮层只管把收起动画画完，不再拦着等动画结束；已经按在浮层上的那一下（比如拖着面板往下甩）照常走完。
 * [needsBackdrop]：纯色浮层（如 Toast、纯色面板）传 false，避免唤醒底下页面的全屏背景离屏录制。
 */
@Composable
internal fun InWindowOverlay(leaving: () -> Boolean = { false }, needsBackdrop: Boolean = true, content: @Composable () -> Unit) {
    WindowSurface(leaving, needsBackdrop, nonModal = false) { content() }
}

/** 用 [content] 收到的 Modifier 标明提示本身，其他位置继续交给下面的页面。 */
@Composable
internal fun InWindowBanner(leaving: () -> Boolean, needsBackdrop: Boolean, content: @Composable (Modifier) -> Unit) {
    WindowSurface(leaving, needsBackdrop, nonModal = true, content)
}

/** 追踪当前在场模态浮层数量，供底层页面在弹窗/面板打开时暂停 IME 避让，避免背景跟着跳动。 */
internal object MochiModalOverlayState {
    var activeModalCount by mutableIntStateOf(0)
        internal set
}

@Composable
private fun WindowSurface(leaving: () -> Boolean, needsBackdrop: Boolean, nonModal: Boolean, content: @Composable (Modifier) -> Unit) {
    val source = if (needsBackdrop) overlayBackdropSource() else null
    val demand = source?.demand
    DisposableEffect(demand) {
        demand?.acquire()
        onDispose { demand?.release() }
    }
    if (!nonModal) {
        DisposableEffect(Unit) {
            MochiModalOverlayState.activeModalCount++
            onDispose {
                MochiModalOverlayState.activeModalCount = (MochiModalOverlayState.activeModalCount - 1).coerceAtLeast(0)
            }
        }
    }
    PlatformWindowOverlay(leaving, source, nonModal, content)
}

@Composable
internal expect fun PlatformWindowOverlay(
    leaving: () -> Boolean,
    source: GlassSource?,
    nonModal: Boolean,
    content: @Composable (Modifier) -> Unit,
)

internal expect fun HostView.hasMochiOverlay(): Boolean

@Composable
internal fun OverlayContent(under: GlassSource?, motion: GlassMotion, content: @Composable () -> Unit) {
    // 背景源切换时，内容会移入或移出录制层，保留浮层内的输入和动画状态。
    val currentContent by rememberUpdatedState(content)
    val renderContent = remember { movableContentOf { currentContent() } }
    // 浮层保留导航器，但按钮和共享元素不能登记到原页面，也不能取样被盖住的顶栏。
    CompositionLocalProvider(
        LocalGlassMotion provides motion,
        LocalMochiNavEntry provides null,
        LocalMochiBackdrop provides null,
    ) {
        if (under == null) {
            CompositionLocalProvider(LocalGlassSources provides GlassSources()) {
                renderContent()
            }
        } else {
            // 懒分配 ownBackdrop：绝大多数浮层不会再叠第二层玻璃浮层，只有在嵌套浮层真正 acquire() 时才创建
            // LayerBackdrop / MochiCombinedBackdrop 与录制层，避免每次开浮层白建离屏背景对象。
            val ownDemand = remember { WindowBackdropDemand() }
            val ownBackdrop = if (ownDemand.hasReaders) rememberMochiBackdrop(Color.Transparent) else null
            val chain = if (ownBackdrop != null) {
                val own = ownBackdrop.layer
                val layer = rememberMochiCombinedBackdrop(under.layer, own)
                val face = rememberMochiCombinedBackdrop(under.face, own)
                remember(layer, face, ownDemand) { GlassSource(layer, face, ownDemand) }
            } else {
                remember(under, ownDemand) { GlassSource(under.layer, under.face, ownDemand) }
            }
            val sources = remember(under, chain) { GlassSources(overlay = under, window = chain, bar = null, page = null) }
            Box(Modifier.fillMaxSize().mochiWindowBackdropSource(ownBackdrop, ownDemand.hasReaders)) {
                CompositionLocalProvider(LocalGlassSources provides sources) {
                    renderContent()
                }
            }
        }
    }
}
