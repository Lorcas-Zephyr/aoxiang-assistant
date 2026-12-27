// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import java.awt.Image as AwtImage
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import kotlinx.coroutines.delay
import ui.feice.mochi.theme.MochiDefaults

/**
 * [MochiDesktopWindow] 与 [MochiDesktopWindowFrame] 提供给自定义顶栏与页面正文的窗口控制上下文。
 */
@Stable
public interface MochiDesktopWindowScope {
    /** 当前窗口。 */
    public val window: ComposeWindow

    /** 窗口的大小、位置和状态。 */
    public val state: WindowState

    /** 窗口是否已经最大化。 */
    public val maximized: Boolean

    /** 窗口是否为当前窗口。 */
    public val windowActive: Boolean

    /** 窗口的返回操作。 */
    public val backState: MochiWindowBackState

    /** 顶栏里按钮的位置，用来区分点击和拖动窗口。 */
    public val hitRegions: MochiWindowHitRegions

    /** 加在自定义顶栏的空白处，让它可以拖动窗口。 */
    public val dragModifier: Modifier

    /** 是否正在使用 Windows 系统提供的窗口动画和贴边功能。 */
    public val isNativeWindowsFrameActive: Boolean

    /** 最小化窗口。 */
    public fun minimize()

    /** 最大化窗口，已经最大化时还原。 */
    public fun toggleMaximize()

    /** 请求关闭窗口。 */
    public fun close()
}

private class DesktopWindowScopeImpl(
    override val window: ComposeWindow,
    override val state: WindowState,
    override val backState: MochiWindowBackState,
    override val hitRegions: MochiWindowHitRegions,
    override val dragModifier: Modifier,
    override val isNativeWindowsFrameActive: Boolean,
    private val gestures: MochiWindowGestures,
    private val closeHandler: () -> Unit,
) : MochiDesktopWindowScope {
    override var maximized: Boolean by mutableStateOf(state.placement == WindowPlacement.Maximized)
    override var windowActive: Boolean by mutableStateOf(window.isActive)

    override fun minimize() {
        gestures.minimize()
    }

    override fun toggleMaximize() {
        gestures.toggleMaximize()
    }

    override fun close() {
        closeHandler()
    }
}

/** 当前系统是否支持 Windows 的窗口动画和贴边功能。为 `false` 时，拖动和调整大小由库自己处理。 */
public val isMochiNativeWindowsFrameSupported: Boolean
    get() = WindowsNativeFrame.isSupported

/**
 * 使用 Mochi 标题栏的桌面窗口，代替 Compose 的 `Window`。拖动、最大化、贴边、鼠标侧键返回和 `Alt+←` 都已经处理。
 *
 * ```kotlin
 * fun main() = application {
 *     MochiDesktopWindow(onCloseRequest = ::exitApplication, title = "笔记") {
 *         MochiTheme { App() }
 *     }
 * }
 * ```
 *
 * @param onCloseRequest 关闭窗口时调用，通常是 `exitApplication`。
 * @param state 窗口的大小和位置。
 * @param visible 是否显示窗口。
 * @param title 窗口标题，也显示在任务栏。
 * @param icon 窗口图标。
 * @param awtIcons 不同尺寸的窗口图标，让任务栏图标更清楚。
 * @param resizable 是否可以调整大小。
 * @param minimumSize 窗口的最小尺寸。
 * @param controlsStyle 窗口按钮使用红绿灯还是 Windows 样式。
 * @param trafficLightOrder 红绿灯的排列顺序。
 * @param labels 窗口按钮的读屏名称和悬停说明。
 * @param backEnabled 是否支持鼠标侧键和快捷键返回。
 * @param fallbackOnBack 没有页面处理返回时调用，返回 `true` 表示已经处理。
 * @param onPreviewKeyEvent 在页面收到按键前调用，返回 `true` 时不再传给页面。
 * @param onKeyEvent 页面没有处理按键时调用。
 * @param titleBarIcon 标题栏里的图标。
 * @param decorator 包住整个窗口内容，可以在这里提供主题，让标题栏也使用它。
 * @param topBar 自定义顶栏，例如 [MochiDesktopTopBar]。传 `null` 时使用默认标题栏。
 * @param contentBehindTitleBar 页面是否延伸到标题栏后面，让应用顶栏与标题栏连成一片。
 * @param content 窗口内容。
 */
@Composable
public fun MochiDesktopWindow(
    onCloseRequest: () -> Unit,
    state: WindowState = rememberWindowState(),
    visible: Boolean = true,
    title: String = "Mochi",
    icon: Painter? = null,
    awtIcons: List<AwtImage> = emptyList(),
    resizable: Boolean = true,
    minimumSize: Dimension = Dimension(320, 400),
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    backEnabled: Boolean = true,
    fallbackOnBack: (() -> Boolean)? = null,
    onPreviewKeyEvent: (KeyEvent) -> Boolean = { false },
    onKeyEvent: (KeyEvent) -> Boolean = { false },
    titleBarIcon: @Composable () -> Unit = {},
    decorator: @Composable (@Composable () -> Unit) -> Unit = { it() },
    topBar: (@Composable MochiDesktopWindowScope.() -> Unit)? = null,
    contentBehindTitleBar: Boolean = false,
    content: @Composable MochiDesktopWindowScope.() -> Unit,
) {
    ensureComposeBuiltinWheelSmoothingDisabled()
    var registeredBackDispatcher by remember { mutableStateOf<(() -> Boolean)?>(null) }
    Window(
        onCloseRequest = onCloseRequest,
        state = state,
        visible = visible,
        title = title,
        icon = icon,
        undecorated = true,
        resizable = resizable,
        onPreviewKeyEvent = onPreviewKeyEvent,
        onKeyEvent = { event ->
            if (onKeyEvent(event)) {
                true
            } else if (backEnabled && isMochiWindowBackShortcut(event)) {
                registeredBackDispatcher?.invoke() == true
            } else {
                false
            }
        },
    ) {
        decorator {
            MochiDesktopWindowFrameImpl(
                window = window,
                state = state,
                onCloseRequest = onCloseRequest,
                title = title,
                awtIcons = awtIcons,
                resizable = resizable,
                minimumSize = minimumSize,
                controlsStyle = controlsStyle,
                trafficLightOrder = trafficLightOrder,
                labels = labels,
                backEnabled = backEnabled,
                fallbackOnBack = fallbackOnBack,
                onBindBackDispatcher = { registeredBackDispatcher = it },
                titleBarIcon = titleBarIcon,
                topBar = topBar,
                contentBehindTitleBar = contentBehindTitleBar,
                content = content,
            )
        }
    }
}

/**
 * 为已有的窗口加上 Mochi 的标题栏和窗口操作。新建窗口时直接用 [MochiDesktopWindow]。
 *
 * @param window 已有的窗口，需要去掉系统标题栏。
 * @param state 窗口的大小和位置。
 * @param onCloseRequest 关闭窗口时调用。
 * @param title 窗口标题。
 * @param awtIcons 不同尺寸的窗口图标。
 * @param resizable 是否可以调整大小。
 * @param minimumSize 窗口的最小尺寸。
 * @param controlsStyle 窗口按钮使用红绿灯还是 Windows 样式。
 * @param trafficLightOrder 红绿灯的排列顺序。
 * @param trafficLightColors 红绿灯的颜色。
 * @param labels 窗口按钮的读屏名称和悬停说明。
 * @param backEnabled 是否支持鼠标侧键和快捷键返回。
 * @param fallbackOnBack 没有页面处理返回时调用，返回 `true` 表示已经处理。
 * @param backState 窗口的返回操作。
 * @param hitRegions 记录按钮位置，避免点击按钮时被当成拖动窗口。
 * @param titleBarIcon 标题栏里的图标。
 * @param topBar 自定义顶栏。传 `null` 时使用默认标题栏。
 * @param contentBehindTitleBar 页面是否延伸到标题栏后面。
 * @param content 窗口内容。
 */
@Composable
public fun MochiDesktopWindowFrame(
    window: ComposeWindow,
    state: WindowState,
    onCloseRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = window.title.ifBlank { "Mochi" },
    awtIcons: List<AwtImage> = emptyList(),
    resizable: Boolean = window.isResizable,
    minimumSize: Dimension = Dimension(320, 400),
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    backEnabled: Boolean = true,
    fallbackOnBack: (() -> Boolean)? = null,
    backState: MochiWindowBackState = rememberMochiWindowBackState(
        enabled = backEnabled,
        window = window,
        fallbackOnBack = fallbackOnBack,
    ),
    hitRegions: MochiWindowHitRegions = remember { MochiWindowHitRegions() },
    titleBarIcon: @Composable () -> Unit = {},
    topBar: (@Composable MochiDesktopWindowScope.() -> Unit)? = null,
    contentBehindTitleBar: Boolean = false,
    content: @Composable MochiDesktopWindowScope.() -> Unit,
) {
    MochiDesktopWindowFrameImpl(
        window = window,
        state = state,
        onCloseRequest = onCloseRequest,
        modifier = modifier,
        title = title,
        awtIcons = awtIcons,
        resizable = resizable,
        minimumSize = minimumSize,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        labels = labels,
        backState = backState,
        hitRegions = hitRegions,
        onBindBackDispatcher = null,
        titleBarIcon = titleBarIcon,
        topBar = topBar,
        contentBehindTitleBar = contentBehindTitleBar,
        content = content,
    )
}

@Composable
internal fun MochiDesktopWindowFrameImpl(
    window: ComposeWindow,
    state: WindowState,
    onCloseRequest: () -> Unit,
    title: String,
    awtIcons: List<AwtImage>,
    resizable: Boolean,
    minimumSize: Dimension,
    controlsStyle: MochiWindowControlsStyle,
    trafficLightOrder: MochiWindowTrafficLightOrder,
    labels: MochiWindowControlLabels,
    onBindBackDispatcher: (((() -> Boolean)?) -> Unit)?,
    titleBarIcon: @Composable () -> Unit,
    topBar: (@Composable MochiDesktopWindowScope.() -> Unit)?,
    contentBehindTitleBar: Boolean,
    modifier: Modifier = Modifier,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    backEnabled: Boolean = true,
    fallbackOnBack: (() -> Boolean)? = null,
    backState: MochiWindowBackState = rememberMochiWindowBackState(
        enabled = backEnabled,
        window = window,
        fallbackOnBack = fallbackOnBack,
    ),
    hitRegions: MochiWindowHitRegions = remember { MochiWindowHitRegions() },
    content: @Composable MochiDesktopWindowScope.() -> Unit,
) {
    val active = rememberComposeWindowActive(window)
    val maximized = state.placement == WindowPlacement.Maximized
    val gestures = remember(window, state, resizable) { MochiWindowGestures(window, state, resizable) }
    val nativeActive = WindowsNativeFrame.isSupported
    val dragMod = if (nativeActive) Modifier else gestures.dragModifier()
    val currentOnClose by rememberUpdatedState(onCloseRequest)
    val handleClose: () -> Unit = remember(window) {
        {
            if (!WindowsNativeFrame.requestCloseWithAnimation(window)) {
                currentOnClose()
            }
        }
    }

    InstallMochiSystemWindowChrome(
        window = window,
        state = state,
        hitRegions = hitRegions,
        resizable = resizable,
        minimumSize = minimumSize,
        awtIcons = awtIcons,
    )

    DisposableEffect(backState, onBindBackDispatcher) {
        onBindBackDispatcher?.invoke(backState::navigateBack)
        onDispose {
            onBindBackDispatcher?.invoke(null)
        }
    }

    val scope = remember(window, state, backState, hitRegions, dragMod, nativeActive, gestures, handleClose) {
        DesktopWindowScopeImpl(
            window = window,
            state = state,
            backState = backState,
            hitRegions = hitRegions,
            dragModifier = dragMod,
            isNativeWindowsFrameActive = nativeActive,
            gestures = gestures,
            closeHandler = handleClose,
        )
    }
    scope.maximized = maximized
    scope.windowActive = active

    Box(modifier.fillMaxSize()) {
        MochiWindowScaffoldLayout(
            onMinimize = scope::minimize,
            onToggleMaximize = scope::toggleMaximize,
            onClose = scope::close,
            window = window,
            maximized = maximized,
            windowActive = active,
            controlsStyle = controlsStyle,
            trafficLightOrder = trafficLightOrder,
            trafficLightColors = trafficLightColors,
            backState = backState,
            labels = labels,
            hitRegions = hitRegions,
            contentBehindTitleBar = contentBehindTitleBar,
            topBar = {
                if (topBar != null) {
                    scope.topBar()
                } else {
                    MochiWindowTitleBar(
                        title = title,
                        onMinimize = scope::minimize,
                        onToggleMaximize = scope::toggleMaximize,
                        onClose = scope::close,
                        maximized = maximized,
                        windowActive = active,
                        controlsStyle = controlsStyle,
                        trafficLightOrder = trafficLightOrder,
                        trafficLightColors = trafficLightColors,
                        canNavigateBack = backState.canNavigateBack,
                        onNavigateBack = backState::navigateBack,
                        labels = labels,
                        hitRegions = hitRegions,
                        dragModifier = dragMod,
                        icon = titleBarIcon,
                    )
                }
            },
        ) {
            scope.content()
        }
        if (!nativeActive && resizable && state.placement != WindowPlacement.Maximized) {
            MochiWindowResizeHandles(window, gestures)
        }
    }
}

@Composable
private fun rememberComposeWindowActive(window: ComposeWindow): Boolean {
    var active by remember(window) { mutableStateOf(window.isActive) }
    DisposableEffect(window) {
        active = window.isActive
        val listener = object : WindowFocusListener {
            override fun windowGainedFocus(e: WindowEvent?) {
                active = true
            }

            override fun windowLostFocus(e: WindowEvent?) {
                active = false
            }
        }
        window.addWindowFocusListener(listener)
        onDispose { window.removeWindowFocusListener(listener) }
    }
    return active
}

@Composable
private fun InstallMochiSystemWindowChrome(
    window: ComposeWindow,
    state: WindowState,
    hitRegions: MochiWindowHitRegions,
    resizable: Boolean,
    minimumSize: Dimension,
    awtIcons: List<AwtImage>,
) {
    val bgArgb = MochiDefaults.groupedBackground().toArgb()
    SideEffect {
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb)
        if (WindowsNativeFrame.isSupported) {
            WindowsNativeFrame.updateBackground(window, bgArgb)
        }
        if (window.minimumSize != minimumSize) window.minimumSize = minimumSize
    }
    LaunchedEffect(window) {
        window.undecoratedResizerThickness = 0.dp
    }
    DisposableEffect(window, state, hitRegions, resizable, awtIcons) {
        if (window.jMenuBar != null) window.jMenuBar = null
        if (awtIcons.isNotEmpty()) {
            window.iconImages = awtIcons
        }
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb)
        val display = HierarchyListener {
            if (it.changeFlags and HierarchyEvent.DISPLAYABILITY_CHANGED.toLong() != 0L && window.isDisplayable) {
                DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb)
                WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            }
        }
        if (WindowsNativeFrame.isSupported) {
            window.contentPane.addHierarchyListener(display)
            if (window.isDisplayable) {
                WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            }
        }
        onDispose {
            window.contentPane.removeHierarchyListener(display)
            DesktopSkiaLayerBridge.detach(window)
            WindowsNativeFrame.uninstall(window)
        }
    }
    LaunchedEffect(window) {
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb)
        if (WindowsNativeFrame.isSupported && window.isDisplayable) {
            WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            WindowsNativeFrame.refreshChildren(window)
        }
        delay(120)
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb)
        if (WindowsNativeFrame.isSupported && window.isDisplayable) {
            WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            WindowsNativeFrame.refreshChildren(window)
        }
    }
}
