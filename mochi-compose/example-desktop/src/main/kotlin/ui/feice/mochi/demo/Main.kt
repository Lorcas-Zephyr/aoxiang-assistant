// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.sun.jna.Platform
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import javax.imageio.ImageIO
import kotlin.system.exitProcess
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.demo.catalog.DesktopWindowShortcuts
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopWindow
import ui.feice.mochi.window.MochiWindowControlLabels
import ui.feice.mochi.window.MochiWindowControlsStyle
import ui.feice.mochi.window.MochiWindowScaffold
import ui.feice.mochi.window.MochiWindowTrafficLightOrder
import ui.feice.mochi.window.isMochiNativeWindowsFrameSupported

private val demoWindowAwtIcons by lazy {
    listOf(16, 32, 48, 64, 128, 256).map { size ->
        val url = checkNotNull(DemoAppearance::class.java.getResource("/window/mochi-$size.png"))
        ImageIO.read(url)
    }
}

private fun configureDesktopRuntimeDefaults() {
    if (System.getProperty("skiko.renderApi") == null) {
        System.setProperty("skiko.renderApi", "DIRECT3D")
    }
    if (System.getProperty("skiko.gpu.resourceCacheLimit") == null) {
        System.setProperty("skiko.gpu.resourceCacheLimit", "67108864")
    }
    if (System.getProperty("compose.scrolling.smooth.enabled") == null) {
        System.setProperty("compose.scrolling.smooth.enabled", "false")
    }
    // 默认遵循系统省电策略（Auto）；仅当显式传入 -Dmochi.gpu=discrete 时强制请求独显
    if (System.getProperty("mochi.gpu")?.equals("discrete", ignoreCase = true) == true) {
        System.setProperty("skiko.gpu.priority", "discrete")
        System.setProperty("skiko.directx.gpu.priority", "discrete")
    }
}

@OptIn(InternalComposeUiApi::class)
private fun runCdsWarmup() {
    DemoLanguage.initialize("zh-CN")
    Platform.isWindows()
    isMochiNativeWindowsFrameSupported
    check(catalog.isNotEmpty())
    MochiRoundedRectangle(28.dp)
    MochiWindowControlLabels()
    check(MochiWindowControlsStyle.TrafficLights != MochiWindowControlsStyle.Windows)
    check(MochiWindowTrafficLightOrder.RightAligned != MochiWindowTrafficLightOrder.MacOs)
    val scene = ImageComposeScene(width = 420, height = 840)
    try {
        scene.setContent {
            val appearance = rememberDemoAppearance()
            DemoTheme(appearance) {
                MochiWindowScaffold(
                    title = "Mochi",
                    onClose = {},
                    onMinimize = {},
                    onToggleMaximize = {},
                ) {
                    MochiDesktopTopBar(
                        breadcrumbs = persistentListOf("Mochi"),
                        onMinimize = {},
                        onToggleMaximize = {},
                        onClose = {},
                    )
                    DemoApp(
                        controller = appearance.controller,
                        initialRoute = "home",
                        shortcutsEnabled = false,
                    )
                }
            }
        }
        scene.render(0L).close()
        scene.render(16_000_000L).close()
    } finally {
        scene.close()
    }
}

fun main(args: Array<String>) {
    configureDesktopRuntimeDefaults()
    if ("--cds-warmup" in args) {
        runCdsWarmup()
        exitProcess(0)
    }
    DemoLanguage.initialize()
    val startRoute = StartPageResolver.resolveStartRoute(args)
    val requestedSize = StartPageResolver.resolveWindowSize(args)
    val available = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    application {
        val state = rememberWindowState(
            position = WindowPosition(Alignment.Center),
            width = minOf(requestedSize?.first ?: 420, available.width).dp,
            height = minOf(requestedSize?.second ?: 840, available.height).dp,
        )
        val shell = rememberDemoShellState(startRoute)
        val iconBitmap = remember { demoWindowAwtIcons.last().toComposeImageBitmap() }

        MochiDesktopWindow(
            onCloseRequest = ::exitApplication,
            state = state,
            title = "Mochi",
            awtIcons = demoWindowAwtIcons,
            minimumSize = Dimension(320, 400),
            labels = demoWindowLabels(),
            backEnabled = !shell.covered,
            fallbackOnBack = DesktopWindowShortcuts::invokeRegisteredBack,
            onPreviewKeyEvent = DesktopWindowShortcuts::onPreviewKeyEvent,
            onKeyEvent = DesktopWindowShortcuts::onKeyEvent,
            titleBarIcon = { Image(iconBitmap, contentDescription = null, modifier = Modifier.fillMaxSize()) },
            contentBehindTitleBar = true,
            decorator = { windowContent -> DemoShellDecorator(shell, windowContent) },
        ) {
            DemoShellContent(shell, backState::navigateBack)
        }
    }
}
