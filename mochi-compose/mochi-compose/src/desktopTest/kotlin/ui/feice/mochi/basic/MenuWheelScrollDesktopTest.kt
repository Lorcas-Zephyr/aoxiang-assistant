// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class MenuWheelScrollDesktopTest {
    @Test
    fun wheelScrollsLongDesktopDropdownAndSelectsBottomItem() {
        var expanded by mutableStateOf(true)
        var selected by mutableIntStateOf(0)
        val items = (1..15).map { i -> MochiItem("选项 $i") }.toImmutableList()

        val scene = ImageComposeScene(width = 400, height = 520, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().padding(top = 24.dp), contentAlignment = Alignment.TopCenter) {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = { selected = it },
                            selectedIndex = selected,
                        ) { Text("选择") }
                    }
                }
            }
        }
        try {
            fun pump(timeNanos: Long) {
                Snapshot.sendApplyNotifications()
                scene.render(timeNanos).close()
            }

            fun findNode(predicate: (SemanticsNode) -> Boolean): SemanticsNode? {
                for (owner in scene.semanticsOwners) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(owner.unmergedRootSemanticsNode)
                    while (queue.isNotEmpty()) {
                        val node = queue.removeFirst()
                        if (predicate(node)) return node
                        queue.addAll(node.children)
                    }
                }
                return null
            }

            fun findNodeByText(text: String): SemanticsNode? = findNode { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
            }

            pump(0L)
            pump(16_000_000L)
            pump(32_000_000L)
            pump(48_000_000L)

            val firstBefore = findNodeByText("选项 1")
            assertNotNull("初始应显示选项 1", firstBefore)
            assertFalse("初始不应组合到底部选项 15", findNodeByText("选项 15") != null)

            val paneNode = findNode { it.config.getOrNull(SemanticsProperties.PaneTitle) != null }
            assertNotNull("应存在菜单面板语义节点", paneNode)
            val panelCenter = paneNode!!.boundsInWindow.center
            repeat(6) { step ->
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = panelCenter,
                    scrollDelta = Offset(0f, 1f),
                    timeMillis = 100L + step * 16L,
                )
                pump((100L + step * 16L) * 1_000_000L)
            }

            val lastNode = findNodeByText("选项 15")
            assertNotNull("向下滚轮后应显示选项 15", lastNode)
            assertTrue(lastNode!!.boundsInWindow.bottom <= paneNode.boundsInWindow.bottom)
            assertFalse("滚到底部后首项应已滚出窗口", findNodeByText("选项 1") != null)

            val clickPos = lastNode.boundsInWindow.center
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = clickPos,
                timeMillis = 300L,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            pump(300_000_000L)
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = clickPos,
                timeMillis = 320L,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            pump(320_000_000L)

            assertEquals(14, selected)
            assertFalse(expanded)
        } finally {
            scene.close()
        }
    }

    @Test
    fun wheelScrollsLongDesktopSubmenuAndSelectsBottomLeaf() {
        var expanded by mutableStateOf(true)
        var pickedLeaf = ""
        val subItems = (1..15).map { i ->
            MochiItem("子项 $i", onClick = { pickedLeaf = "子项 $i" })
        }.toImmutableList()
        val rootItems = buildList {
            add(MochiItem("更多操作", submenu = subItems))
            for (i in 2..15) add(MochiItem("父项 $i"))
        }.toImmutableList()

        val scene = ImageComposeScene(width = 400, height = 520, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().padding(top = 24.dp), contentAlignment = Alignment.TopCenter) {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = rootItems,
                            onItemClick = {},
                        ) { Text("打开菜单") }
                    }
                }
            }
        }
        try {
            fun pump(timeNanos: Long) {
                Snapshot.sendApplyNotifications()
                scene.render(timeNanos).close()
            }

            fun findNode(predicate: (SemanticsNode) -> Boolean): SemanticsNode? {
                for (owner in scene.semanticsOwners) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(owner.unmergedRootSemanticsNode)
                    while (queue.isNotEmpty()) {
                        val node = queue.removeFirst()
                        if (predicate(node)) return node
                        queue.addAll(node.children)
                    }
                }
                return null
            }

            fun findNodeByText(text: String): SemanticsNode? = findNode { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
            }

            pump(0L)
            pump(16_000_000L)
            pump(32_000_000L)
            pump(48_000_000L)

            val triggerRow = findNodeByText("更多操作")
            assertNotNull(triggerRow)
            val openPos = triggerRow!!.boundsInWindow.center
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = openPos,
                timeMillis = 80L,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            pump(80_000_000L)
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = openPos,
                timeMillis = 100L,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            pump(100_000_000L)
            pump(116_000_000L)

            assertNotNull("打开子菜单后应显示子项 1", findNodeByText("子项 1"))
            val submenuPane = findNode { it.config.getOrNull(SemanticsProperties.PaneTitle) != null }
            assertNotNull("应存在子菜单面板语义节点", submenuPane)
            val submenuCenter = submenuPane!!.boundsInWindow.center

            repeat(7) { step ->
                val t = 150L + step * 16L
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = submenuCenter,
                    scrollDelta = Offset(0f, 1f),
                    timeMillis = t,
                )
                pump(t * 1_000_000L)
            }

            val lastChild = findNodeByText("子项 15")
            assertNotNull("子菜单滚轮后应显示子项 15", lastChild)
            val leafPos = lastChild!!.boundsInWindow.center
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = leafPos,
                timeMillis = 360L,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            pump(360_000_000L)
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = leafPos,
                timeMillis = 380L,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            pump(380_000_000L)

            assertEquals("子项 15", pickedLeaf)
        } finally {
            scene.close()
        }
    }
}
