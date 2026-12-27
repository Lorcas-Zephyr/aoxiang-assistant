// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class ContextMenuRightClickDesktopTest {
    private val items = persistentListOf(MochiItem("拷贝"), MochiItem("删除"))
    private val card = Offset(100f, 80f)

    @Test
    fun rightPressOpensAtOnceAndNeverReachesTheContent() {
        var clicks = 0
        var leaked = 0
        withScene({
            MochiContextMenu(items = items, modifier = Modifier.offset(40.dp, 40.dp)) {
                Box(
                    Modifier
                        .size(160.dp, 80.dp)
                        .clickable { clicks++ }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    if (awaitPointerEvent().changes.any { it.changedToDown() || it.changedToUp() }) leaked++
                                }
                            }
                        },
                )
            }
        }) {
            assertFalse(shows("拷贝"))
            press(card, PointerButton.Secondary)
            assertTrue("松开右键之前菜单就应打开", shows("拷贝"))
            release(card, PointerButton.Secondary)
            assertTrue("松开右键后菜单应保持打开", shows("拷贝"))
            assertEquals("右键不应触发内容的点击", 0, clicks)
            assertEquals("内容不应收到未消费的右键", 0, leaked)
        }
    }

    @Test
    fun rightPressOpensTheMenuWithPreviewAndAccessory() {
        withScene({
            MochiContextMenu(
                items = items,
                modifier = Modifier.offset(40.dp, 40.dp),
                preview = { Box(Modifier.size(240.dp, 120.dp)) { Text("预览") } },
                accessory = { Text("附加控件") },
            ) { Box(Modifier.size(160.dp, 80.dp)) }
        }) {
            press(card, PointerButton.Secondary)
            release(card, PointerButton.Secondary)
            assertTrue(shows("拷贝"))
            assertTrue(shows("预览"))
            assertTrue(shows("附加控件"))
        }
    }

    @Test
    fun leftClickStillClicksAndLeftLongPressStillOpens() {
        var clicks = 0
        withScene({
            MochiContextMenu(items = items, modifier = Modifier.offset(40.dp, 40.dp)) {
                Box(Modifier.size(160.dp, 80.dp).clickable { clicks++ })
            }
        }) {
            press(card, PointerButton.Primary)
            release(card, PointerButton.Primary)
            assertEquals(1, clicks)
            assertFalse("左键点击不应打开菜单", shows("拷贝"))

            press(card, PointerButton.Primary)
            Thread.sleep(650)
            pump()
            release(card, PointerButton.Primary)
            assertTrue("左键长按应打开菜单", shows("拷贝"))
            assertEquals("长按打开后松手不应算点击", 1, clicks)
        }
    }

    @Test
    fun rightClickDoesNothingWhenDisabledOrEmpty() {
        for ((enabled, menuItems) in listOf(false to items, true to persistentListOf<MochiItem>())) {
            var clicks = 0
            withScene({
                MochiContextMenu(items = menuItems, modifier = Modifier.offset(40.dp, 40.dp), enabled = enabled) {
                    Box(Modifier.size(160.dp, 80.dp).clickable { clicks++ })
                }
            }) {
                press(card, PointerButton.Secondary)
                release(card, PointerButton.Secondary)
                assertFalse(shows("拷贝"))
                assertFalse("不应出现菜单面板", hasPane())
                press(card, PointerButton.Primary)
                release(card, PointerButton.Primary)
                assertEquals("内容自己的点击仍然有效", 1, clicks)
            }
        }
    }

    @Test
    fun nestedMenusOpenOnlyTheInnermostEnabledOne() {
        val inner = Offset(80f, 80f)
        val outer = Offset(200f, 80f)
        // 右键位置、里层是否可用、应打开的菜单、不应打开的菜单
        val cases = listOf(
            NestedCase(inner, true, "里层操作", "外层操作"),
            NestedCase(outer, true, "外层操作", "里层操作"),
            NestedCase(inner, false, "外层操作", "里层操作"),
        )
        for (case in cases) {
            withScene({
                MochiContextMenu(items = persistentListOf(MochiItem("外层操作")), modifier = Modifier.offset(40.dp, 40.dp)) {
                    Box(Modifier.size(200.dp, 80.dp)) {
                        MochiContextMenu(items = persistentListOf(MochiItem("里层操作")), enabled = case.innerEnabled) {
                            Box(Modifier.size(80.dp))
                        }
                    }
                }
            }) {
                press(case.position, PointerButton.Secondary)
                release(case.position, PointerButton.Secondary)
                assertTrue("$case", shows(case.opened))
                assertFalse("$case", shows(case.closed))
            }
        }
    }

    private data class NestedCase(val position: Offset, val innerEnabled: Boolean, val opened: String, val closed: String)

    private fun withScene(content: @Composable () -> Unit, block: SceneDriver.() -> Unit) {
        val scene = ImageComposeScene(width = 400, height = 520, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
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

        fun press(position: Offset, button: PointerButton) {
            val buttons = PointerButtons(
                isPrimaryPressed = button == PointerButton.Primary,
                isSecondaryPressed = button == PointerButton.Secondary,
            )
            scene.sendPointerEvent(PointerEventType.Press, position, timeMillis = clock, buttons = buttons, button = button)
            pump()
        }

        fun release(position: Offset, button: PointerButton) {
            scene.sendPointerEvent(PointerEventType.Release, position, timeMillis = clock, buttons = PointerButtons(), button = button)
            pump()
        }

        fun shows(text: String): Boolean = anyNode { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
        }

        fun hasPane(): Boolean = anyNode { it.config.getOrNull(SemanticsProperties.PaneTitle) != null }

        private fun anyNode(predicate: (SemanticsNode) -> Boolean): Boolean {
            val queue = ArrayDeque(scene.semanticsOwners.map { it.unmergedRootSemanticsNode })
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                if (predicate(node)) return true
                queue.addAll(node.children)
            }
            return false
        }
    }
}
