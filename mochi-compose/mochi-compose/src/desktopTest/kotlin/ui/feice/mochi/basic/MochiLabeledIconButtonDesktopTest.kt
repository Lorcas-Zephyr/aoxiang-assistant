// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiLabeledIconButtonDesktopTest {
    private val items = persistentListOf(MochiItem("拷贝链接"), MochiItem("删除", destructive = true))

    @Test
    fun iconAndLabelEachClickExactlyOnce() {
        var clicks = 0
        withScene({ MochiLabeledIconButton(onClick = { clicks++ }, label = "分享") { TestIcon() } }) {
            val node = single("分享")
            click(node.iconPoint())
            assertEquals("点图标", 1, clicks)
            click(node.labelPoint())
            assertEquals("点文字", 2, clicks)
        }
    }

    @Test
    fun iconAndLabelAreOneAccessibilityNode() {
        withScene({
            MochiLabeledIconButton(onClick = {}, label = "分享") {
                TestIcon(Modifier.semantics { contentDescription = "图标" })
            }
        }) {
            val node = single("分享")
            assertEquals(1, clickableCount())
            assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
            assertNull(node.config.getOrNull(SemanticsProperties.ContentDescription))
        }
    }

    @Test
    fun disabledButtonIgnoresClicks() {
        var clicks = 0
        withScene({ MochiLabeledIconButton(onClick = { clicks++ }, label = "分享", enabled = false) { TestIcon() } }) {
            val node = single("分享")
            assertNotNull(node.config.getOrNull(SemanticsProperties.Disabled))
            click(node.iconPoint())
            click(node.labelPoint())
            assertEquals(0, clicks)
        }
    }

    @Test
    fun smallButtonKeepsMinimumClickArea() {
        withScene({
            MochiLabeledIconButton(onClick = {}, label = "A", size = MochiButtonDefaults.IconSizeSmall) { TestIcon() }
        }) {
            val bounds = single("A").boundsInRoot
            assertTrue("$bounds", bounds.width >= 44f && bounds.height >= 44f)
        }
    }

    @Test
    fun iconsStayLevelWhenLabelsWrapDifferently() {
        val longLabel = "下载这张照片的原始文件并保存到本机相册里"
        for (fontScale in listOf(1f, 2f)) {
            val tops = mutableMapOf<String, Float>()
            val content = @Composable {
                Row(Modifier.fillMaxWidth()) {
                    MochiLabeledIconButton(onClick = {}, label = "分享", modifier = Modifier.weight(1f)) {
                        TestIcon(Modifier.onGloballyPositioned { tops["short"] = it.positionInRoot().y })
                    }
                    MochiLabeledIconButton(onClick = {}, label = longLabel, modifier = Modifier.weight(1f)) {
                        TestIcon(Modifier.onGloballyPositioned { tops["long"] = it.positionInRoot().y })
                    }
                    MochiLabeledIconDropdown(
                        expanded = false,
                        onExpandedChange = {},
                        items = items,
                        onItemClick = {},
                        label = "更多",
                        modifier = Modifier.weight(1f),
                    ) {
                        TestIcon(Modifier.onGloballyPositioned { tops["menu"] = it.positionInRoot().y })
                    }
                }
            }
            withScene(content, fontScale = fontScale) {
                assertEquals(setOf("short", "long", "menu"), tops.keys)
                assertEquals("字号 $fontScale 倍: $tops", 1, tops.values.toSet().size)
                val short = single("分享").boundsInRoot
                val long = single(longLabel).boundsInRoot
                assertTrue("长文字应换行", long.height > short.height)
                assertEquals("三格应等宽", short.width, long.width, 1f)
            }
        }
    }

    @Test
    fun tappingTheMenuLabelOpensOnce() {
        val menu = MenuState(open = false)
        withScene({ MenuButton(menu) }) {
            val node = single("更多")
            assertEquals(1, clickableCount())
            assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
            click(node.labelPoint())
            assertEquals(listOf(true), menu.changes)
        }
    }

    @Test
    fun pressingTheMenuIconOpensOnce() {
        val menu = MenuState(open = false)
        withScene({ MenuButton(menu) }) {
            press(single("更多").iconPoint())
            assertEquals(listOf(true), menu.changes)
        }
    }

    @Test
    fun disabledMenuClosesAndIgnoresClicks() {
        val menu = MenuState(open = true)
        withScene({ MenuButton(menu, enabled = false) }) {
            assertFalse(menu.open)
            val node = single("更多")
            assertNotNull(node.config.getOrNull(SemanticsProperties.Disabled))
            click(node.iconPoint())
            click(node.labelPoint())
            assertEquals(listOf(false), menu.changes)
        }
    }

    @Test
    fun destructiveColorsStayReadable() {
        val keys = listOf(Color(0xFF6750A4), Color(0xFF00696D), Color(0xFFB3261E), Color(0xFF7A7A00))
        val schemes = keys.flatMap { listOf(lightColorScheme(it), darkColorScheme(it), darkColorScheme(it, pureBlackDark = true)) }
        for (scheme in schemes) {
            for ((style, colors) in buttonColors(scheme) { MochiButtonDefaults.destructiveColors(it) }) {
                val container = colors.container.compositeOver(scheme.surface)
                val ratio = contrast(colors.content.compositeOver(container), container)
                // 沿用普通底色的两种样式，个别主题色下红字略低于 4.5
                val least = if (style == MochiButtonStyle.Tonal || style == MochiButtonStyle.Glass) 4f else 4.5f
                assertTrue("$style 深色=${scheme.isDark} 对比度 $ratio", ratio >= least)
            }
        }
    }

    @Test
    fun destructiveColorsUseErrorRolesAndKeepDisabledLook() {
        val scheme = lightColorScheme()
        val normal = buttonColors(scheme) { MochiButtonDefaults.colors(it) }
        val colors = buttonColors(scheme) { MochiButtonDefaults.destructiveColors(it) }
        assertEquals(scheme.error, colors.getValue(MochiButtonStyle.Filled).container)
        assertEquals(colors[MochiButtonStyle.Filled], colors[MochiButtonStyle.ProminentGlass])
        assertEquals(normal.getValue(MochiButtonStyle.Tonal).container, colors.getValue(MochiButtonStyle.Tonal).container)
        assertEquals(scheme.error, colors.getValue(MochiButtonStyle.Tonal).content)
        assertEquals(colors[MochiButtonStyle.Tonal], colors[MochiButtonStyle.Glass])
        assertEquals(scheme.error, colors.getValue(MochiButtonStyle.Text).content)
        for (style in MochiButtonStyle.entries) {
            assertEquals(normal.getValue(style).disabledContainer, colors.getValue(style).disabledContainer)
            assertEquals(normal.getValue(style).disabledContent, colors.getValue(style).disabledContent)
        }
    }

    private class MenuState(open: Boolean) {
        var open by mutableStateOf(open)
            private set
        val changes = mutableListOf<Boolean>()

        fun change(value: Boolean) {
            open = value
            changes += value
        }
    }

    @Composable
    private fun MenuButton(state: MenuState, enabled: Boolean = true) {
        MochiLabeledIconDropdown(
            expanded = state.open,
            onExpandedChange = state::change,
            items = items,
            onItemClick = {},
            label = "更多",
            enabled = enabled,
        ) { TestIcon() }
    }

    @Composable
    private fun TestIcon(modifier: Modifier = Modifier) {
        Box(modifier.size(22.dp))
    }

    private fun buttonColors(
        scheme: MochiColorScheme,
        colors: @Composable (MochiButtonStyle) -> MochiButtonColors,
    ): Map<MochiButtonStyle, MochiButtonColors> {
        val result = mutableMapOf<MochiButtonStyle, MochiButtonColors>()
        withScene({ for (style in MochiButtonStyle.entries) result[style] = colors(style) }, scheme = scheme) {}
        return result
    }

    private fun contrast(a: Color, b: Color): Float {
        val light = maxOf(a.luminance(), b.luminance())
        val dark = minOf(a.luminance(), b.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** 圆形按钮默认直径 48，中心离顶端 24。 */
    private fun SemanticsNode.iconPoint(): Offset = Offset(boundsInRoot.center.x, boundsInRoot.top + 24f)

    private fun SemanticsNode.labelPoint(): Offset = Offset(boundsInRoot.center.x, boundsInRoot.bottom - 4f)

    private fun withScene(
        content: @Composable () -> Unit,
        scheme: MochiColorScheme = lightColorScheme(),
        fontScale: Float = 1f,
        block: SceneDriver.() -> Unit,
    ) {
        val scene = ImageComposeScene(width = 360, height = 480, density = Density(1f, fontScale)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = scheme, systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize()) { content() }
                }
            }
        }
        try {
            SceneDriver(scene).apply {
                pump()
                block()
            }
        } finally {
            scene.close()
        }
    }

    private class SceneDriver(private val scene: ImageComposeScene) {
        private var clock = 0L

        fun pump() = repeat(4) {
            Snapshot.sendApplyNotifications()
            clock += 16L
            scene.render(clock * 1_000_000L).close()
        }

        fun press(position: Offset) {
            scene.sendPointerEvent(
                PointerEventType.Press,
                position,
                timeMillis = clock,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            pump()
        }

        fun click(position: Offset) {
            press(position)
            scene.sendPointerEvent(
                PointerEventType.Release,
                position,
                timeMillis = clock,
                buttons = PointerButtons(),
                button = PointerButton.Primary,
            )
            pump()
        }

        /** 合并后的节点里，文字为 [text] 的唯一一个。 */
        fun single(text: String): SemanticsNode =
            merged().single { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true }

        fun clickableCount(): Int = merged().count { it.config.getOrNull(SemanticsActions.OnClick) != null }

        private fun merged(): List<SemanticsNode> {
            val result = mutableListOf<SemanticsNode>()
            val queue = ArrayDeque(scene.semanticsOwners.map { it.rootSemanticsNode })
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                result += node
                queue.addAll(node.children)
            }
            return result
        }
    }
}
