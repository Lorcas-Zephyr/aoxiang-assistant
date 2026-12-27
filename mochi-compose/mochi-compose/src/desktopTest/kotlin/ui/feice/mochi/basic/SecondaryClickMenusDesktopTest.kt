// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class SecondaryClickMenusDesktopTest {
    private val items = persistentListOf(MochiItem("拷贝"), MochiItem("删除"))
    private val editItems = persistentListOf(MochiEditMenuItem("翻译") {}, MochiEditMenuItem("朗读") {})
    private val longPress = MochiDropdownDefaults.behavior(trigger = MochiTrigger.LongPress)

    /** 入口都放在 (40, 40)，这一点落在每种入口里面 */
    private val anchor = Offset(60f, 60f)
    private val blank = Offset(380f, 500f)

    @Test
    fun editMenuOpensOnRightPressWithoutClickingTheContent() {
        var clicks = 0
        val entries = listOf<@Composable () -> Unit>(
            { Box(Modifier.offset(40.dp, 40.dp).mochiEditMenu(editItems).size(160.dp, 80.dp).clickable { clicks++ }) },
            {
                MochiEditMenuBox(editItems, Modifier.offset(40.dp, 40.dp)) {
                    Box(Modifier.size(160.dp, 80.dp).clickable { clicks++ })
                }
            },
        )
        for (entry in entries) {
            clicks = 0
            withScene(entry) {
                press(anchor)
                assertTrue("松开右键之前菜单就应打开", shows("翻译"))
                release(anchor)
                assertTrue(shows("翻译"))
                rightClick(blank)
                assertFalse("在空白处点右键应收起", shows("翻译"))
                assertEquals("右键不应触发内容的点击", 0, clicks)
                leftClick(anchor)
                assertEquals("左键点击照常", 1, clicks)
                assertFalse(shows("翻译"))
            }
        }
    }

    @Test
    fun editMenuIgnoresRightClickWhenDisabledOrEmpty() {
        for ((enabled, menuItems) in listOf(false to editItems, true to persistentListOf<MochiEditMenuItem>())) {
            withScene({
                Box(Modifier.offset(40.dp, 40.dp).mochiEditMenu(menuItems, enabled = enabled).size(160.dp, 80.dp))
            }) {
                rightClick(anchor)
                assertFalse(shows("翻译"))
            }
        }
    }

    @Test
    fun editMenuLeavesTheRightClickToTextMenusInside() {
        val textMenu = ContextMenuState()
        withScene({
            Box(Modifier.offset(40.dp, 40.dp).mochiEditMenu(editItems).size(240.dp, 80.dp)) {
                ContextMenuArea(items = { listOf(ContextMenuItem("粘贴") {}) }, state = textMenu) {
                    Box(Modifier.size(80.dp))
                }
            }
        }) {
            rightClick(Offset(240f, 60f))
            assertTrue("文字以外的位置打开编辑菜单", shows("翻译"))
            assertTrue(textMenu.status is ContextMenuState.Status.Closed)
            rightClick(blank)
            assertFalse(shows("翻译"))

            press(anchor)
            assertTrue("文字上的右键归它自己的菜单", textMenu.status is ContextMenuState.Status.Open)
            assertFalse(shows("翻译"))
        }
    }

    @Test
    fun longPressDropdownsOpenOnRightPressWithoutRunningOnClick() {
        for (kind in listOf("dropdown", "icon", "tip", "bar")) {
            var clicks = 0
            withScene({ LongPressEntry(kind, enabled = true, onClick = { clicks++ }) }) {
                press(anchor)
                assertTrue("$kind：松开右键之前就应打开", shows("拷贝"))
                release(anchor)
                assertTrue(kind, shows("拷贝"))
                assertEquals("$kind：右键不应执行 onClick", 0, clicks)
                rightClick(blank)
                assertFalse("$kind：在空白处点右键应收起", shows("拷贝"))
                leftClick(anchor)
                assertEquals("$kind：左键仍执行 onClick", 1, clicks)
                assertFalse(kind, shows("拷贝"))
            }
            withScene({ LongPressEntry(kind, enabled = false, onClick = { clicks++ }) }) {
                rightClick(anchor)
                assertFalse("$kind：禁用时不打开", shows("拷贝"))
            }
        }
    }

    @Test
    fun pressDropdownDoesNotOpenOnRightClick() {
        withScene({
            var open by remember { mutableStateOf(false) }
            MochiDropdown(open, { open = it }, items, {}, Modifier.offset(40.dp, 40.dp)) { Text("更多操作") }
        }) {
            rightClick(anchor)
            assertFalse(shows("拷贝"))
        }
    }

    @Test
    fun backButtonShowsHistoryOnRightPress() {
        lateinit var navigator: MochiNavigator
        withScene({
            navigator = rememberMochiNavigator("首页")
            MochiNavHost(navigator) {
                Box(Modifier.fillMaxSize()) {
                    MochiBackButton(Modifier.offset(40.dp, 40.dp), history = { "回到$it" })
                }
            }
        }) {
            navigator.push("详情")
            pump(60)
            rightClick(anchor)
            assertTrue(shows("回到首页"))
            assertEquals("右键不应直接返回", 2, navigator.entries.count { !it.closing })
        }
    }

    @Test
    fun onlyTheInnermostMenuOpensAcrossDifferentKinds() {
        withScene({
            MochiContextMenu(persistentListOf(MochiItem("外层操作")), modifier = Modifier.offset(40.dp, 40.dp)) {
                Box(Modifier.size(240.dp, 120.dp)) {
                    LongPressEntry("dropdown", enabled = true, modifier = Modifier, onClick = {})
                    Box(Modifier.offset(0.dp, 70.dp).mochiEditMenu(editItems).size(80.dp, 40.dp))
                }
            }
        }) {
            rightClick(anchor)
            assertTrue(shows("拷贝"))
            assertFalse(shows("外层操作"))
            rightClick(blank)

            rightClick(Offset(60f, 130f))
            assertTrue(shows("翻译"))
            assertFalse(shows("外层操作"))
            rightClick(blank)

            rightClick(Offset(260f, 140f))
            assertTrue(shows("外层操作"))
            // 浮层里照着内容又画了一份，里面的入口不能在打开的菜单上再弹一层
            rightClick(anchor)
            assertFalse("点在浮起的内容上等于点空白处", shows("外层操作"))
            assertFalse(shows("拷贝"))
        }
    }

    @Test
    fun rightClickOnAnotherEntryClosesTheOpenMenuFirst() {
        val other = Offset(300f, 460f)
        withScene({
            MochiContextMenu(items, modifier = Modifier.offset(40.dp, 40.dp)) { Box(Modifier.size(160.dp, 60.dp)) }
            Box(Modifier.offset(260.dp, 440.dp).mochiEditMenu(editItems).size(100.dp, 60.dp))
        }) {
            rightClick(anchor)
            assertTrue(shows("拷贝"))
            rightClick(other)
            assertFalse("先收起已打开的", shows("拷贝"))
            assertFalse("同一次右键不打开另一个", shows("翻译"))
            rightClick(other)
            assertTrue(shows("翻译"))
            rightClick(anchor)
            assertFalse(shows("翻译"))
            assertFalse(shows("拷贝"))
        }
    }

    @Test
    fun rightClickInsideThePanelKeepsTheMenuOpen() {
        var picked = -1
        withScene({
            MochiContextMenu(items, { picked = it }, Modifier.offset(40.dp, 40.dp)) { Box(Modifier.size(160.dp, 60.dp)) }
        }) {
            rightClick(anchor)
            rightClick(centerOf("拷贝"))
            assertTrue(shows("拷贝"))
            assertEquals(-1, picked)
        }
        withScene({ Box(Modifier.offset(40.dp, 200.dp).mochiEditMenu(editItems).size(160.dp, 60.dp)) }) {
            rightClick(Offset(100f, 230f))
            rightClick(centerOf("翻译"))
            assertTrue(shows("翻译"))
        }
    }

    @Test
    fun rapidRightClicksDuringAnimationLeaveNothingBehind() {
        withScene(
            {
                MochiContextMenu(items, modifier = Modifier.offset(40.dp, 40.dp)) { Box(Modifier.size(160.dp, 60.dp)) }
                LongPressEntry("dropdown", enabled = true, modifier = Modifier.offset(40.dp, 440.dp), onClick = {})
                Box(Modifier.offset(260.dp, 440.dp).mochiEditMenu(editItems).size(100.dp, 60.dp))
            },
            reduceMotion = false,
        ) {
            val spots = listOf(anchor, Offset(60f, 460f), Offset(300f, 460f))
            for (framesBetween in 1..6) {
                repeat(9) { i ->
                    val spot = spots[if (framesBetween % 2 == 0) i % 3 else framesBetween / 2]
                    press(spot, framesBetween)
                    release(spot, framesBetween)
                }
                pump(150)
                assertTrue("间隔 $framesBetween 帧连点后最多留一个菜单", paneCount() + (if (shows("翻译")) 1 else 0) <= 1)
                if (paneCount() > 0 || shows("翻译")) rightClick(blank)
                pump(150)
                assertEquals("收起后不留菜单", 0, paneCount())
                assertFalse(shows("翻译"))
            }
        }
    }

    @Test
    fun rightClickPlaysTheSameFramesAsTheLongPressAction() {
        val entries = listOf<@Composable () -> Unit>(
            {
                MochiContextMenu(items, modifier = Modifier.offset(40.dp, 40.dp)) {
                    Box(Modifier.size(160.dp, 60.dp).background(Color.Red))
                }
            },
            { LongPressEntry("dropdown", enabled = true, onClick = {}) },
        )
        for (entry in entries) {
            val byAction = openingFrames(entry) { longClickAction() }
            val byRightClick = openingFrames(entry) { sendPress(anchor, PointerButton.Secondary) }
            for (i in byAction.indices) {
                assertArrayEquals("第 $i 帧应与长按打开相同", byAction[i], byRightClick[i])
            }
        }
    }

    /** 从画面开始变化的那一帧起取 30 帧 */
    private fun openingFrames(entry: @Composable () -> Unit, open: SceneDriver.() -> Unit): List<IntArray> {
        var frames = emptyList<IntArray>()
        withScene(entry, reduceMotion = false) {
            pump(20)
            val rest = pixels()
            open()
            frames = List(60) { pixels() }.dropWhile { it.contentEquals(rest) }.take(30)
        }
        assertEquals("打开后画面应持续变化", 30, frames.size)
        return frames
    }

    @Composable
    private fun LongPressEntry(kind: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier.offset(40.dp, 40.dp)) {
        var open by remember { mutableStateOf(false) }
        when (kind) {
            "dropdown" -> MochiDropdown(
                expanded = open,
                onExpandedChange = { open = it },
                items = items,
                onItemClick = {},
                modifier = modifier,
                enabled = enabled,
                behavior = longPress,
                onClick = onClick,
            ) { Text("更多操作") }

            "icon" -> MochiIconDropdown(
                expanded = open,
                onExpandedChange = { open = it },
                items = items,
                onItemClick = {},
                modifier = modifier,
                enabled = enabled,
                behavior = longPress,
                onClick = onClick,
            ) { Box(Modifier.size(20.dp)) }

            "tip" -> MochiTipPopover(
                title = "拷贝",
                visible = open,
                onVisibleChange = { open = it },
                modifier = modifier,
                onClick = onClick,
                enabled = enabled,
            ) { Box(Modifier.size(20.dp)) }

            else -> MochiBarGroup(modifier) {
                MochiBarGroupDropdownItem(
                    expanded = open,
                    onExpandedChange = { open = it },
                    items = items,
                    onItemClick = {},
                    onClick = onClick,
                    onDismissComplete = null,
                    enabled = enabled,
                ) { Box(Modifier.size(20.dp)) }
                MochiBarGroupItem(onClick = {}) { Box(Modifier.size(20.dp)) }
            }
        }
    }

    private fun withScene(content: @Composable () -> Unit, reduceMotion: Boolean = true, block: SceneDriver.() -> Unit) {
        val scene = ImageComposeScene(width = 400, height = 520, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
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

        fun pump(frames: Int = 4) = repeat(frames) {
            nextFrame().close()
        }

        fun pixels(): IntArray = nextFrame().use { it.toComposeImageBitmap().toPixelMap().buffer }

        private fun nextFrame(): org.jetbrains.skia.Image {
            Snapshot.sendApplyNotifications()
            clock += 16L
            return scene.render(clock * 1_000_000L)
        }

        fun rightClick(position: Offset) {
            press(position)
            release(position)
        }

        fun leftClick(position: Offset) {
            sendPress(position, PointerButton.Primary)
            pump()
            sendRelease(position, PointerButton.Primary)
            pump()
        }

        fun press(position: Offset, frames: Int = 4) {
            sendPress(position, PointerButton.Secondary)
            pump(frames)
        }

        fun release(position: Offset, frames: Int = 4) {
            sendRelease(position, PointerButton.Secondary)
            pump(frames)
        }

        fun sendPress(position: Offset, button: PointerButton) {
            val buttons = PointerButtons(
                isPrimaryPressed = button == PointerButton.Primary,
                isSecondaryPressed = button == PointerButton.Secondary,
            )
            scene.sendPointerEvent(PointerEventType.Press, position, timeMillis = clock, buttons = buttons, button = button)
        }

        private fun sendRelease(position: Offset, button: PointerButton) {
            scene.sendPointerEvent(PointerEventType.Release, position, timeMillis = clock, buttons = PointerButtons(), button = button)
        }

        fun longClickAction() {
            val node = nodes().first { it.config.getOrNull(SemanticsActions.OnLongClick) != null }
            node.config[SemanticsActions.OnLongClick].action!!.invoke()
        }

        fun shows(text: String): Boolean = nodes().any { it.hasText(text) }

        fun centerOf(text: String): Offset = nodes().first { it.hasText(text) }.boundsInWindow.center

        fun paneCount(): Int = nodes().count { it.config.getOrNull(SemanticsProperties.PaneTitle) != null }

        private fun SemanticsNode.hasText(text: String): Boolean =
            config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true ||
                config.getOrNull(SemanticsProperties.ContentDescription)?.contains(text) == true

        private fun nodes(): List<SemanticsNode> = buildList {
            val queue = ArrayDeque(scene.semanticsOwners.map { it.unmergedRootSemanticsNode })
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                add(node)
                queue.addAll(node.children)
            }
        }
    }
}
