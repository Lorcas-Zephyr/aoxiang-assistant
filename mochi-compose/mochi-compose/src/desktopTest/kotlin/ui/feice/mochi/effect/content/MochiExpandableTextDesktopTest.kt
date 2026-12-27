// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiExpandableTextDesktopTest {
    private val style = TextStyle(color = Color.Black, fontSize = 16.sp, lineHeight = 24.sp)
    private val paragraph = "The update keeps downloads running in the background and shows how much is left. ".repeat(6)
    private val long = paragraph + "\nEnd"

    private var expanded by mutableStateOf(false)
    private var width by mutableIntStateOf(300)
    private var size = IntSize.Zero
    private var plainSize = IntSize.Zero
    private val changes = mutableListOf<Boolean>()

    @Composable
    private fun Subject(text: String) {
        MochiExpandableText(
            text = text,
            expanded = expanded,
            onExpandedChange = {
                changes += it
                expanded = it
            },
            expandLabel = "More",
            collapseLabel = "Less",
            modifier = Modifier.width(width.dp).onSizeChanged { size = it },
            style = style,
        )
    }

    @Composable
    private fun Plain(text: String, modifier: Modifier = Modifier.width(width.dp)) {
        Text(text, modifier.onSizeChanged { plainSize = it }, style = style)
    }

    @Test
    fun shortTextHasNoButtonAndMatchesPlainText() {
        TestScene { Plain("One\nTwo\nThree") }.use { it.settle() }
        TestScene { Subject("One\nTwo\nThree") }.use { scene ->
            scene.settle()
            assertNull(scene.button("More"))
            assertEquals(plainSize, size)
            scene.click(Offset(290f, plainSize.height - 8f))
            scene.settle()
            assertTrue(changes.isEmpty())
        }
    }

    @Test
    fun expandedHeightEqualsTheFullText() {
        TestScene { Plain(long) }.use { it.settle() }
        TestScene { Subject(long) }.use { scene ->
            scene.settle()
            assertTrue("收起时约三行高: $size", size.height in 66..74)
            expanded = true
            scene.settle()
            assertEquals(plainSize, size)
            assertNotNull(scene.button("Less"))
            assertNull(scene.button("More"))
        }
    }

    @Test
    fun fullLastLineMovesCollapseLabelToANewLine() {
        val line = "mmmmmmmmmmmm"
        TestScene { Plain(line, Modifier) }.use { it.settle() }
        width = plainSize.width
        val text = List(5) { line }.joinToString("\n")
        TestScene { Plain(text) }.use { it.settle() }
        expanded = true
        TestScene { Subject(text) }.use { scene ->
            scene.settle()
            assertTrue("应多出一行: $size / $plainSize", size.height - plainSize.height in 16..32)
            val button = checkNotNull(scene.button("Less"))
            assertEquals(0f, button.left, 1f)
            assertTrue(button.top >= plainSize.height - 1f)
        }
    }

    @Test
    fun labelFollowsAShortLastLine() {
        TestScene { Subject("One\nTwo\nOK\nFour\nFive") }.use { scene ->
            scene.settle()
            val button = checkNotNull(scene.button("More"))
            assertTrue("「展开」应紧跟短行: $button", button.left in 20f..60f)
        }
    }

    @Test
    fun widthChangeUpdatesOverflow() {
        val text = "The update keeps downloads running in the background and shows how much is left."
        width = 120
        TestScene { Subject(text) }.use { scene ->
            scene.settle()
            assertNotNull(scene.button("More"))
            width = 380
            scene.settle()
            assertNull("宽度足够后不再需要「展开」", scene.button("More"))
            width = 120
            scene.settle()
            assertNotNull(scene.button("More"))
        }
    }

    @Test
    fun eachClickReportsOnce() {
        TestScene { Subject(long) }.use { scene ->
            scene.settle()
            scene.click(checkNotNull(scene.button("More")).center)
            scene.settle()
            assertEquals(listOf(true), changes)
            scene.click(checkNotNull(scene.button("Less")).center)
            scene.settle()
            assertEquals(listOf(true, false), changes)
        }
    }

    @Test
    fun reversingMidwayContinuesFromTheCurrentHeight() {
        TestScene { Subject(long) }.use { scene ->
            scene.settle()
            val collapsed = size.height
            expanded = true
            scene.settle()
            val full = size.height
            expanded = false
            scene.settle()

            expanded = true
            repeat(30) { if (size.height < collapsed + (full - collapsed) * 0.3f) scene.frame() }
            val turn = size.height
            expanded = false
            val heights = listOf(turn) + List(90) {
                scene.frame()
                size.height
            }
            val limit = (full - collapsed) * 0.2f
            assertTrue("反向时不能跳变: $heights", heights.zipWithNext().all { (a, b) -> abs(b - a) < limit })
            assertTrue("应带着原来的速度再走一段: $heights", heights.max() > turn)
            assertEquals(collapsed, heights.last())
        }
    }

    @Test
    fun visibleTextDoesNotMoveWhileExpanding() {
        TestScene { Subject(long) }.use { scene ->
            scene.settle()
            val before = scene.frame()
            expanded = true
            repeat(60) { index ->
                val now = scene.frame()
                assertSame("第 $index 帧前两行变了", before, now, 0 until 300, 0 until 42)
                assertSame("第 $index 帧第三行开头变了", before, now, 0 until 150, 42 until 64)
            }
        }
    }

    @Test
    fun newLinesAppearGradually() {
        TestScene { Subject(long) }.use { scene ->
            scene.settle()
            expanded = true
            val ink = List(60) {
                val pixels = scene.frame()
                // 第四行所在区域最深的颜色
                (0 until 300 step 2).minOf { x -> (76 until 92).minOf { y -> pixels[x, y].red } }
            }
            assertTrue("第四行应经过半透明阶段: $ink", ink.any { it > ink.last() + 0.15f && it < 0.85f })
            assertTrue("最后应完全显现: $ink", ink.last() < 0.4f)
        }
    }

    @Test
    fun reducedMotionExpandsAtOnce() {
        TestScene(reduceMotion = true) { Subject(long) }.use { scene ->
            scene.settle()
            val collapsed = size.height
            expanded = true
            val heights = List(10) {
                scene.frame()
                size.height
            }
            assertEquals("不应有中间高度: $heights", 1, heights.filter { it != collapsed }.distinct().size)
        }
    }

    @Test
    fun screenReaderGetsFullTextAndActions() {
        TestScene { Subject(long) }.use { scene ->
            scene.settle()
            val collapsed = checkNotNull(scene.textNode(long))
            assertNotNull(collapsed.config.getOrNull(SemanticsActions.Expand))
            assertNull(collapsed.config.getOrNull(SemanticsActions.Collapse))
            collapsed.config[SemanticsActions.Expand].action?.invoke()
            scene.settle()
            assertEquals(listOf(true), changes)
            assertNotNull(checkNotNull(scene.textNode(long)).config.getOrNull(SemanticsActions.Collapse))
        }
    }

    @Test
    fun onlyVisibleLinksCanBeClicked() {
        val clicks = mutableListOf<String>()
        val text = buildAnnotatedString {
            withLink(LinkAnnotation.Clickable("first") { clicks += "first" }) { append("First link") }
            append("\nTwo\nThree\nFour\n")
            withLink(LinkAnnotation.Clickable("fifth") { clicks += "fifth" }) { append("Fifth link") }
            append("\nSix")
        }
        val content = @Composable {
            MochiExpandableText(text, expanded, { expanded = it }, "More", "Less", Modifier.width(300.dp), style = style)
        }
        TestScene(content = content).use { scene ->
            scene.settle()
            scene.click(Offset(20f, 10f))
            scene.settle()
            scene.click(Offset(20f, 106f))
            scene.settle()
            assertEquals(listOf("first"), clicks)
            expanded = true
            scene.settle()
            scene.click(Offset(20f, 106f))
            scene.settle()
            assertEquals(listOf("first", "fifth"), clicks)
        }
    }

    @Test
    fun rightToLeftPutsTheLabelOnTheLeft() {
        val text = "يستمر التنزيل في الخلفية ويعرض المقدار المتبقي من الملفات. ".repeat(6)
        TestScene(direction = LayoutDirection.Rtl) { Subject(text) }.use { scene ->
            scene.settle()
            // 内容靠右排列，组件左边缘在 400 - 300
            assertEquals(100f, checkNotNull(scene.button("More")).left, 1f)
        }
    }

    @Test
    fun collapsingFromTheEndKeepsTheTextOnScreen() {
        expanded = true
        val list = LazyListState(firstVisibleItemIndex = 1, firstVisibleItemScrollOffset = 600)
        val text = paragraph.repeat(4)
        val content = @Composable {
            LazyColumn(Modifier.fillMaxSize(), list) {
                item { Box(Modifier.height(200.dp)) }
                item { Subject(text) }
                items(20) { Box(Modifier.height(100.dp)) }
            }
        }
        TestScene(content = content).use { scene ->
            scene.settle()
            assertTrue(size.height > 1000)
            expanded = false
            scene.settle()
            val top = checkNotNull(scene.textNode(text)).positionInWindow.y
            assertTrue("收起后开头应仍在屏幕内: $top", top in 0f..320f)
        }
    }

    private fun assertSame(message: String, a: PixelMap, b: PixelMap, columns: IntRange, rows: IntRange) {
        for (y in rows) {
            for (x in columns) {
                assertTrue("$message ($x, $y)", abs(a[x, y].red - b[x, y].red) < 0.02f)
            }
        }
    }

    private class TestScene(
        direction: LayoutDirection = LayoutDirection.Ltr,
        reduceMotion: Boolean = false,
        content: @Composable () -> Unit,
    ) : AutoCloseable {
        private var clock = 0L
        private val scene = ImageComposeScene(width = 400, height = 400, density = Density(1f), layoutDirection = direction) {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White)) { content() }
                }
            }
        }

        fun frame(): PixelMap {
            clock += 16_000_000L
            Snapshot.sendApplyNotifications()
            return scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
        }

        fun settle() = repeat(90) { frame() }

        fun click(position: Offset) {
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = position,
                timeMillis = clock / 1_000_000L,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            frame()
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = position,
                timeMillis = clock / 1_000_000L,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            frame()
        }

        fun button(label: String): Rect? =
            find { label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }?.boundsInWindow

        fun textNode(text: String): SemanticsNode? =
            find { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text } }

        private fun find(matches: (SemanticsNode) -> Boolean): SemanticsNode? {
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val node = queue.removeFirst()
                    if (node.layoutInfo.isPlaced && matches(node)) return node
                    queue.addAll(node.children)
                }
            }
            return null
        }

        override fun close() = scene.close()
    }
}
