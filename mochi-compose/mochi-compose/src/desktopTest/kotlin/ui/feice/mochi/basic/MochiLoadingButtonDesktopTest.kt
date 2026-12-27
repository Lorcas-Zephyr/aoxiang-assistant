// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiLoadingButtonDesktopTest {
    @Test
    fun clicksAreIgnoredWhileLoadingAndWorkAgainAfterwards() {
        var loading by mutableStateOf(false)
        var clicks = 0
        ButtonScene {
            MochiLoadingButton(
                onClick = {
                    clicks++
                    loading = true
                },
                text = "Send",
                loading = loading,
            )
        }.use { scene ->
            scene.settle()
            scene.click()
            assertEquals(1, clicks)
            assertTrue(loading)
            scene.settle()
            repeat(3) { scene.click() }
            assertEquals("加载时点击不能触发", 1, clicks)
            loading = false
            scene.settle()
            scene.click()
            assertEquals("完成后应恢复点击", 2, clicks)
        }
    }

    @Test
    fun pressFeedbackOnlyAppearsWhenIdle() {
        var loading by mutableStateOf(false)
        ButtonScene {
            MochiLoadingButton({}, "Send", loading, colors = testColors())
        }.use { scene ->
            scene.settle()
            assertTrue("空闲时按下应放大", scene.growsWhenPressed())
            loading = true
            scene.settle()
            assertFalse("加载时按下不应有反馈", scene.growsWhenPressed())
        }
    }

    @Test
    fun idleButtonLooksAndPressesLikeMochiButton() {
        val expected = ButtonScene { MochiButton({}) { Text("Send") } }.use { it.pressFrames() }
        val actual = ButtonScene { MochiLoadingButton({}, "Send", loading = false) }.use { it.pressFrames() }
        expected.zip(actual).forEachIndexed { i, (a, b) -> assertTrue("第 $i 帧与 MochiButton 不同", a.contentEquals(b)) }
    }

    @Test
    fun quickWorkNeverShowsTheIndicator() {
        for (loadingText in listOf(null, "Sending")) {
            var loading by mutableStateOf(false)
            ButtonScene { MochiLoadingButton({}, "Send", loading, loadingText = loadingText) }.use { scene ->
                val idle = scene.settle().buffer
                loading = true
                val frames = List(5) { scene.frame().buffer }
                loading = false
                val after = List(40) { scene.frame().buffer }
                assertTrue("80ms 内完成时画面不应变化", (frames + after).all { it.contentEquals(idle) })
            }
        }
    }

    @Test
    fun indicatorStaysLongEnoughOnceShown() {
        var loading by mutableStateOf(false)
        ButtonScene(reduceMotion = true) { MochiLoadingButton({}, "Send", loading) }.use { scene ->
            val idle = scene.settle().buffer
            loading = true
            repeat(16) { scene.frame() }
            assertFalse("此时应已显示转圈", scene.frame().buffer.contentEquals(idle))
            loading = false
            repeat(12) { assertFalse("转圈不能刚出现就消失", scene.frame().buffer.contentEquals(idle)) }
            assertTrue(SemanticsProperties.Disabled in scene.button().config)
            assertTrue("最后应完全恢复", scene.settle().buffer.contentEquals(idle))
            assertFalse(SemanticsProperties.Disabled in scene.button().config)
        }
    }

    @Test
    fun sizeStaysTheSameOnEveryFrame() {
        for (reduceMotion in listOf(false, true)) {
            for (style in MochiButtonStyle.entries) {
                for (loadingText in listOf(null, "Go", "Sent now", "Sending the code")) {
                    var loading by mutableStateOf(false)
                    val sizes = mutableSetOf<IntSize>()
                    ButtonScene(reduceMotion) {
                        MochiLoadingButton(
                            onClick = {},
                            text = "Get code",
                            loading = loading,
                            modifier = Modifier.onSizeChanged { sizes += it },
                            loadingText = loadingText,
                            style = style,
                        )
                    }.use { scene ->
                        scene.settle()
                        loading = true
                        scene.settle()
                        loading = false
                        scene.settle()
                    }
                    assertEquals("$style $loadingText 切换时尺寸变了: $sizes", 1, sizes.size)
                }
            }
        }
    }

    @Test
    fun containerKeepsItsColorInEveryStyle() {
        for (style in MochiButtonStyle.entries) {
            var loading by mutableStateOf(false)
            ButtonScene(reduceMotion = true) {
                MochiLoadingButton({}, "Send", loading, style = style)
            }.use { scene ->
                val idle = scene.settle()[SceneWidth / 2, ButtonTop + 4]
                loading = true
                assertEquals("$style 加载时底色变了", idle, scene.settle()[SceneWidth / 2, ButtonTop + 4])
            }
        }
    }

    @Test
    fun indicatorUsesTheContentColor() {
        ButtonScene(reduceMotion = true) {
            MochiLoadingButton({}, "Send", loading = true, colors = testColors())
        }.use { scene ->
            val pixels = scene.settle()
            val red = (0 until SceneWidth).any { x ->
                (0 until SceneHeight).any { y -> pixels[x, y].let { it.red > 0.4f && it.blue < 0.7f && it.red > it.green + 0.2f } }
            }
            assertTrue("转圈应使用内容颜色", red)
        }
    }

    @Test
    fun semanticsKeepTheNameAndReportProgress() {
        var loading by mutableStateOf(false)
        var loadingText by mutableStateOf<String?>(null)
        ButtonScene {
            MochiLoadingButton({}, "Send", loading, loadingText = loadingText)
        }.use { scene ->
            scene.settle()
            assertEquals(listOf("Send"), scene.names())
            assertNull(scene.button().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo))
            assertFalse(SemanticsProperties.Disabled in scene.button().config)

            loading = true
            scene.frame()
            assertEquals("过渡途中名称不能重复", listOf("Send"), scene.names())
            scene.settle()
            assertEquals(listOf("Send"), scene.names())
            assertEquals(
                ProgressBarRangeInfo.Indeterminate,
                scene.button().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo),
            )
            assertTrue(SemanticsProperties.Disabled in scene.button().config)

            loadingText = "Sending"
            scene.settle()
            assertEquals(listOf("Send"), scene.names())
            assertEquals("Sending", scene.button().config.getOrNull(SemanticsProperties.StateDescription))

            loading = false
            scene.settle()
            assertNull(scene.button().config.getOrNull(SemanticsProperties.StateDescription))
            assertNull(scene.button().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo))
            assertFalse(SemanticsProperties.Disabled in scene.button().config)
        }
    }

    @Composable
    private fun testColors() = MochiButtonDefaults.colors().copy(container = Color.Blue, content = Color.Red)

    private class ButtonScene(reduceMotion: Boolean = false, content: @Composable () -> Unit) : AutoCloseable {
        private var clock = 0L
        private val scene = ImageComposeScene(width = SceneWidth, height = SceneHeight, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) { content() }
                }
            }
        }

        fun frame(): PixelMap {
            clock += 16_000_000L
            Snapshot.sendApplyNotifications()
            return scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
        }

        fun settle(): PixelMap {
            repeat(80) { frame() }
            return frame()
        }

        /** 静止、按住、松开各阶段的画面。 */
        fun pressFrames(): List<IntArray> {
            val frames = mutableListOf(settle().buffer)
            pointer(PointerEventType.Press, pressed = true)
            repeat(20) { frames += frame().buffer }
            pointer(PointerEventType.Release, pressed = false)
            repeat(40) { frames += frame().buffer }
            return frames
        }

        fun click() {
            pointer(PointerEventType.Press, pressed = true)
            frame()
            pointer(PointerEventType.Release, pressed = false)
            frame()
        }

        /** 按住一会儿，看按钮上边缘外的一行像素有没有被放大后的按钮盖住。 */
        fun growsWhenPressed(): Boolean {
            pointer(PointerEventType.Press, pressed = true)
            val grown = List(20) { frame()[SceneWidth / 2, ButtonTop - 1] }.any { it.red < 0.9f }
            pointer(PointerEventType.Release, pressed = false)
            settle()
            return grown
        }

        fun button(): SemanticsNode = nodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }

        fun names(): List<String> = button().config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

        private fun nodes(): List<SemanticsNode> {
            val found = mutableListOf<SemanticsNode>()
            val queue = ArrayDeque(scene.semanticsOwners.map { it.rootSemanticsNode })
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                found += node
                queue.addAll(node.children)
            }
            return found
        }

        private fun pointer(type: PointerEventType, pressed: Boolean) {
            scene.sendPointerEvent(
                eventType = type,
                position = Offset(SceneWidth / 2f, SceneHeight / 2f),
                timeMillis = clock / 1_000_000L,
                buttons = PointerButtons(isPrimaryPressed = pressed),
                button = PointerButton.Primary,
            )
        }

        override fun close() = scene.close()
    }

    private companion object {
        const val SceneWidth = 300
        const val SceneHeight = 100

        /** 按钮高 48，在场景里垂直居中。 */
        const val ButtonTop = 26
    }
}
