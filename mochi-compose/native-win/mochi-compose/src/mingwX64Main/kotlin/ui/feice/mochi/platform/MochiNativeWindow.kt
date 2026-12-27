// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import ui.feice.mochi.nativewin.Win32ComposeWindow
import ui.feice.mochi.nativewin.Win32HitArea
import ui.feice.mochi.utils.OffscreenSurfaces

/** 原生版始终由系统处理拖拽、贴边与边缘缩放。 */
public val isMochiNativeWindowsFrameSupported: Boolean get() = true

/** 与桌面端同名的窗口控制上下文，供自定义顶栏与页面正文使用。 */
@Stable
public interface MochiDesktopWindowScope {
    public val window: Win32ComposeWindow
    public val maximized: Boolean
    public val windowActive: Boolean
    public val backState: MochiWindowBackState
    public val hitRegions: MochiWindowHitRegions
    public val dragModifier: Modifier

    public fun minimize()
    public fun toggleMaximize()
    public fun close()
}

private class NativeWindowScope(
    override val window: Win32ComposeWindow,
    override val backState: MochiWindowBackState,
    override val hitRegions: MochiWindowHitRegions,
) : MochiDesktopWindowScope {
    override val maximized: Boolean get() = window.isMaximized
    override val windowActive: Boolean get() = window.isActive

    /** 拖拽由系统按命中区处理。 */
    override val dragModifier: Modifier get() = Modifier

    override fun minimize() = window.minimize()
    override fun toggleMaximize() = window.toggleMaximize()
    override fun close() = window.requestClose()
}

/**
 * Windows 原生窗口的一体式外壳：标题栏、红绿灯、返回键、悬浮提示与模态压暗都用桌面端同一份组件，
 * 这里只把拖拽区、窗口命令与按键接到 Win32。窗口须以 `integratedTitleBar = true` 创建。
 */
@Composable
public fun MochiNativeWindowFrame(
    window: Win32ComposeWindow,
    modifier: Modifier = Modifier,
    title: String = "Mochi",
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    backEnabled: Boolean = true,
    fallbackOnBack: (() -> Boolean)? = null,
    onPreviewKeyEvent: (KeyEvent) -> Boolean = { false },
    onKeyEvent: (KeyEvent) -> Boolean = { false },
    titleBarIcon: @Composable () -> Unit = {},
    contentBehindTitleBar: Boolean = false,
    content: @Composable MochiDesktopWindowScope.() -> Unit,
) {
    val hitRegions = remember { MochiWindowHitRegions() }
    val backState = rememberMochiWindowBackState(enabled = backEnabled, window = window, fallbackOnBack = fallbackOnBack)
    val currentPreview by rememberUpdatedState(onPreviewKeyEvent)
    val currentKey by rememberUpdatedState(onKeyEvent)
    DisposableEffect(window) {
        OffscreenSurfaces.gpu = window::makeOffscreenSurface
        onDispose { OffscreenSurfaces.gpu = null }
    }
    DisposableEffect(window, hitRegions, backState) {
        window.hitTester = { x, y ->
            when {
                hitRegions.isInteractiveArea(x, y) -> Win32HitArea.Interactive
                hitRegions.isCaptionArea(x, y) -> Win32HitArea.Caption
                else -> Win32HitArea.Content
            }
        }
        window.onPreviewKeyEvent = { currentPreview(it) }
        window.onKeyEvent = { event ->
            currentKey(event) || (backState.enabled && isMochiWindowBackShortcut(event) && backState.navigateBack())
        }
        onDispose {
            window.hitTester = null
            window.onPreviewKeyEvent = null
            window.onKeyEvent = null
        }
    }
    val scope = remember(window, backState, hitRegions) { NativeWindowScope(window, backState, hitRegions) }
    MochiWindowScaffold(
        title = title,
        onMinimize = window::minimize,
        onToggleMaximize = window::toggleMaximize,
        onClose = window::requestClose,
        modifier = modifier,
        window = window,
        maximized = window.isMaximized,
        windowActive = window.isActive,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        backState = backState,
        labels = labels,
        hitRegions = hitRegions,
        icon = titleBarIcon,
        contentBehindTitleBar = contentBehindTitleBar,
    ) {
        scope.content()
    }
}
