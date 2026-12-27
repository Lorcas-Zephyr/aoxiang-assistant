// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.window.MochiWindowScaffold

/** 正文铺到标题栏后面时，读边距的两种写法都要让开标题栏。 */
@OptIn(ExperimentalComposeUiApi::class)
class TitleBarInsetTest {
    private fun scene(width: Int, glass: Boolean, content: @Composable (DemoAppearance) -> Unit) =
        ImageComposeScene(width, 950, Density(1.25f)).apply {
            setContent {
                val appearance = rememberDemoAppearance()
                appearance.glass = glass
                appearance.topBarStyle = MochiTopBarStyle.Frosted
                DemoTheme(appearance) {
                    MochiWindowScaffold(
                        title = "Mochi",
                        onClose = {},
                        onMinimize = {},
                        onToggleMaximize = {},
                        contentBehindTitleBar = true,
                    ) { content(appearance) }
                }
            }
        }

    @Test
    fun paddingModifierAndInsetsAgree() {
        var read = 0.dp
        var placed = 0f
        val scene = scene(600, false) {
            read = statusTop()
            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                Box(Modifier.fillMaxSize().onGloballyPositioned { placed = it.positionInWindow().y })
            }
        }
        try {
            repeat(4) { scene.render(it * 16_000_000L).close() }
        } finally {
            scene.close()
        }
        assertTrue("标题栏高度应作为状态栏边距下发", read > 0.dp)
        assertEquals(read.value * 1.25f, placed, 1f)
    }

    /** 设了环境变量 `MOCHI_TITLEBAR_SHOTS` 才出图，供人工核对。 */
    @Test
    fun screenshots() {
        val directory = System.getenv("MOCHI_TITLEBAR_SHOTS") ?: return
        DemoLanguage.initialize("zh-CN")
        for ((route, width, glass) in listOf(
            Triple("home", 1250, false),
            Triple("home", 1250, true),
            Triple("theme/Appearance", 1250, false),
            Triple("list", 1250, true),
            Triple("home", 525, false),
        )) {
            val scene = scene(width, glass) {
                DemoApp(controller = it.controller, initialRoute = route, shortcutsEnabled = false)
            }
            var time = 0L
            fun frames(count: Int) = repeat(count) {
                time += 16_000_000L
                scene.render(time).close()
            }
            try {
                frames(40)
                repeat(6) {
                    scene.sendPointerEvent(PointerEventType.Scroll, Offset(width * 0.5f, 700f), scrollDelta = Offset(0f, 1.5f))
                    frames(6)
                }
                frames(40)
                time += 16_000_000L
                val png = scene.render(time).use { checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes }
                File(directory, "${route.replace('/', '-')}-$width-${if (glass) "glass" else "solid"}.png").apply {
                    parentFile.mkdirs()
                }.writeBytes(png)
            } finally {
                scene.close()
            }
        }
    }
}

@Composable
private fun statusTop(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
