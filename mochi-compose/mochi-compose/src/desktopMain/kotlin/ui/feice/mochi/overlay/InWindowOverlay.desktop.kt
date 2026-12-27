// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.kyant.backdrop.Backdrop
import java.util.IdentityHashMap
import kotlin.math.roundToInt
import ui.feice.mochi.effect.glass.GlassMotion
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.MotionKeyedBackdrop
import ui.feice.mochi.effect.glass.motionKey
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.window.LocalDesktopModalWindowControls
import ui.feice.mochi.window.LocalDesktopWindowGlassSource

private val overlayCounts = IdentityHashMap<WindowInfo, Int>()
private val modalStacks = IdentityHashMap<WindowInfo, MutableList<Any>>()

// Skiko 每个 Popup 都有独立的 GraphicsContext。后打开的浮层可以取同一张底图，
// 但模糊图集要随自己的 Popup 创建和释放，否则前一层退场后缩放窗口会访问已关闭的上下文。
private class PopupFace(private val source: Backdrop) :
    Backdrop by source,
    MotionKeyedBackdrop {
    override fun motionKey(coordinates: LayoutCoordinates, out: MutableList<Any>): Boolean = source.motionKey(coordinates, out)
}

internal actual fun HostView.hasMochiOverlay(): Boolean = synchronized(overlayCounts) { overlayCounts.containsKey(window) }

private object WindowOrigin : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

// 窗口层只接收提示矩形里的新手势。正文仍按原窗口排版，玻璃取样和退场动画的坐标保持不变。
private class BannerRegion : PopupPositionProvider {
    var host: LayoutCoordinates? = null
    var bounds by mutableStateOf(IntRect.Zero)
        private set

    val target = Modifier.onGloballyPositioned { node ->
        val root = host
        if (root != null && root.isAttached && node.isAttached) {
            val rect = root.localBoundingBoxOf(node, clipBounds = false)
            bounds = IntRect(rect.left.roundToInt(), rect.top.roundToInt(), rect.right.roundToInt(), rect.bottom.roundToInt())
        }
    }

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = bounds.topLeft
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal actual fun PlatformWindowOverlay(
    leaving: () -> Boolean,
    source: GlassSource?,
    nonModal: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    val window = LocalWindowInfo.current
    val token = remember { Any() }
    val windowGlassSource = LocalDesktopWindowGlassSource.current
    val modalWindowControls = LocalDesktopModalWindowControls.current
    // 若外层由 MochiWindowScaffold 托管且当前浮层需要背景，优先采用包含标题栏与正文的一体化窗口背景录制源
    val effectiveSource = if (source != null && windowGlassSource != null) windowGlassSource else source
    val extraDemand = if (effectiveSource === windowGlassSource && source !== windowGlassSource) windowGlassSource?.demand else null

    DisposableEffect(window, extraDemand, nonModal) {
        extraDemand?.acquire()
        synchronized(overlayCounts) {
            overlayCounts[window] = (overlayCounts[window] ?: 0) + 1
            if (!nonModal) {
                modalStacks.getOrPut(window) { mutableStateListOf() }.add(token)
            }
        }
        onDispose {
            extraDemand?.release()
            synchronized(overlayCounts) {
                val remaining = overlayCounts.getValue(window) - 1
                if (remaining == 0) overlayCounts.remove(window) else overlayCounts[window] = remaining
                if (!nonModal) {
                    val stack = modalStacks[window]
                    stack?.remove(token)
                    if (stack != null && stack.isEmpty()) modalStacks.remove(window)
                }
            }
        }
    }

    // Skiko 的 Popup 使用场景图层。坐标从窗口原点算，系统栏和键盘边距由浮层内容处理。
    val closing = leaving()
    val region = remember(nonModal) { if (nonModal) BannerRegion() else null }
    // 可聚焦的 Popup 即使关闭 dismissOnBackPress 也会拦截返回。只隔离它自己的处理器，
    // 让菜单触发器、面板和内嵌导航继续按宿主的注册顺序处理返回。
    val hostOwner = LocalNavigationEventDispatcherOwner.current
    val popupOwner = rememberNavigationEventDispatcherOwner(parent = null)
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides popupOwner) {
        Popup(
            popupPositionProvider = region ?: WindowOrigin,
            properties = PopupProperties(
                focusable = !closing && !nonModal,
                consumePointerInputOutside = !closing && !nonModal,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                clippingEnabled = false,
                usePlatformInsets = false,
            ),
        ) {
            val separate = remember(window) { synchronized(overlayCounts) { (overlayCounts[window] ?: 0) > 1 } }
            val localSource = remember(effectiveSource, separate) {
                if (effectiveSource != null && separate) {
                    GlassSource(effectiveSource.layer, PopupFace(effectiveSource.face), effectiveSource.demand)
                } else {
                    effectiveSource
                }
            }
            val isTopModal = !nonModal && !closing && modalStacks[window]?.lastOrNull() === token
            // 场景按 Popup 报告的范围分派新手势。退场时清空命中范围，子树仍按原尺寸绘制并接收已按下的手势。
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val child = measurable.measure(constraints)
                        val rect = region?.bounds ?: IntRect(0, 0, child.width, child.height)
                        layout(if (closing) 0 else rect.width, if (closing) 0 else rect.height) {
                            child.place(-rect.left, -rect.top)
                        }
                    }
                    .then(if (region != null) Modifier.onPlaced { region.host = it } else Modifier)
                    .fillMaxSize(),
            ) {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides (hostOwner ?: popupOwner)) {
                    OverlayContent(localSource, remember { GlassMotion() }) { content(region?.target ?: Modifier) }
                }
                if (isTopModal && modalWindowControls != null) {
                    modalWindowControls()
                }
            }
        }
    }
}
