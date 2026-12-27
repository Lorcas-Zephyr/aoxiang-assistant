// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Image as SkiaImage
import ui.feice.mochi.demo.catalog.DesktopWindowShortcuts
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.nativecompat.use
import ui.feice.mochi.nativewin.Win32WindowScope
import ui.feice.mochi.nativewin.nativeResourceBytes
import ui.feice.mochi.nativewin.win32ComposeApplication
import ui.feice.mochi.window.MochiNativeWindowFrame

internal fun runDemo(args: Array<String>) {
    DemoLanguage.initialize()
    val startRoute = StartPageResolver.resolveStartRoute(args)
    val size = StartPageResolver.resolveWindowSize(args)
    win32ComposeApplication(
        title = "Mochi",
        size = DpSize((size?.first ?: 420).dp, (size?.second ?: 840).dp),
        minimumSize = DpSize(320.dp, 400.dp),
        integratedTitleBar = true,
    ) {
        DemoWindow(startRoute)
    }
}

@Composable
internal fun Win32WindowScope.DemoWindow(startRoute: String?) {
    val shell = rememberDemoShellState(startRoute)
    val icon = remember {
        SkiaImage.makeFromEncoded(nativeResourceBytes("window/mochi-256.png")).use { it.toComposeImageBitmap() }
    }
    DemoShellDecorator(shell) {
        MochiNativeWindowFrame(
            window = window,
            labels = demoWindowLabels(),
            backEnabled = !shell.covered,
            fallbackOnBack = DesktopWindowShortcuts::invokeRegisteredBack,
            onPreviewKeyEvent = DesktopWindowShortcuts::onPreviewKeyEvent,
            onKeyEvent = DesktopWindowShortcuts::onKeyEvent,
            contentBehindTitleBar = true,
            titleBarIcon = { Image(icon, contentDescription = null, modifier = Modifier.fillMaxSize()) },
        ) {
            DemoShellContent(shell, backState::navigateBack)
        }
    }
}

/** 自检：首次启动的引导页，再逐页打开同一份示例目录，每页画够若干帧后截图。 */
internal fun runPageSweep(outputDirectory: String) {
    DemoLanguage.initialize("zh-CN")
    val routes = listOf(null, "home", "about", "theme/Appearance") + catalog.map { it.id }
    var index by mutableIntStateOf(0)
    var shownAt = 0L
    var frames = 0
    win32ComposeApplication(
        title = "Mochi",
        size = DpSize(420.dp, 840.dp),
        integratedTitleBar = true,
        onAfterFrame = { _, scope ->
            if (frames++ == 0) shownAt = elapsedMillis()
            if (frames > PageMinFrames && elapsedMillis() - shownAt >= PageDwellMillis) {
                val name = routes[index] ?: "first-run"
                scope.captureClientPng("$outputDirectory/${index.toString().padStart(2, '0')}-${name.replace('/', '-')}.png")
                println(name)
                frames = 0
                if (index == routes.lastIndex) scope.requestClose() else index++
            }
        },
    ) {
        key(index) { DemoWindow(routes[index]) }
        KeepFrames()
    }
}

/** 静态页面不会自己出帧，自检期间保持每帧重画。 */
@Composable
private fun KeepFrames() {
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { }
    }
}

private const val PageDwellMillis = 600L
private const val PageMinFrames = 12
