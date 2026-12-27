// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiMessageBubbleDesktopTest {
    @Test
    fun sentStaysAtTheEndAndReceivedAtTheStart() {
        for (direction in LayoutDirection.entries) {
            for (outgoing in listOf(true, false)) {
                MessageScene(direction = direction) {
                    MochiMessageRow(outgoing) { MochiMessageBubble("Hello", outgoing, colors = Solid) }
                }.use { scene ->
                    val bubble = scene.settle().bubbles().single()
                    if (outgoing == (direction == LayoutDirection.Ltr)) {
                        assertEquals("$direction $outgoing", 360, bubble.right)
                        assertTrue(bubble.left > 180)
                    } else {
                        assertEquals("$direction $outgoing", 0, bubble.left)
                        assertTrue(bubble.right < 180)
                    }
                }
            }
        }
    }

    @Test
    fun longMessagesAreLimitedInNarrowAndWideWindows() {
        // 窄窗口按比例收窄，宽窗口用固定上限
        for ((window, limit) in listOf(360 to 288, 1000 to 420)) {
            for (direction in LayoutDirection.entries) {
                val bubble = bubbleOf("word ".repeat(60).trim(), window, direction)
                assertTrue("$window: $bubble", bubble.width in (limit - 60)..limit)
                assertTrue("应当换行: $bubble", bubble.height > 60)
            }
        }
    }

    @Test
    fun shortMessagesWrapTheirTextAndNeverGetNarrowerThanACircle() {
        val single = bubbleOf("i")
        assertEquals(40, single.width)
        assertEquals(40, single.height)
        assertTrue(bubbleOf("Hello").width in 41..120)
    }

    @Test
    fun wrappedTextLeavesNoEmptySpaceBesideTheLongestLine() {
        val word = "m".repeat(12)
        for (direction in LayoutDirection.entries) {
            val one = bubbleOf(word, direction = direction)
            val two = bubbleOf("$word $word", direction = direction)
            assertTrue("两个词应当分成两行", two.height > one.height)
            assertEquals("$direction", one.width.toFloat(), two.width.toFloat(), 2f)
        }
    }

    @Test
    fun onlyTheCornersNextToTheSameSenderGetSmaller() {
        for (direction in LayoutDirection.entries) {
            for (outgoing in listOf(true, false)) {
                for (position in MochiMessagePosition.entries) {
                    val corners = cornersOf(outgoing, position, direction)
                    val onRight = outgoing == (direction == LayoutDirection.Ltr)
                    val top = position == MochiMessagePosition.Middle || position == MochiMessagePosition.Last
                    val bottom = position == MochiMessagePosition.Middle || position == MochiMessagePosition.First
                    val expected = SmallCorners(
                        topLeft = top && !onRight,
                        topRight = top && onRight,
                        bottomRight = bottom && onRight,
                        bottomLeft = bottom && !onRight,
                    )
                    assertEquals("$direction outgoing=$outgoing $position", expected, corners)
                }
            }
        }
    }

    @Test
    fun positionFollowsTheNeighbours() {
        assertEquals(MochiMessagePosition.Single, MochiMessagePosition.of(joinsPrevious = false, joinsNext = false))
        assertEquals(MochiMessagePosition.First, MochiMessagePosition.of(joinsPrevious = false, joinsNext = true))
        assertEquals(MochiMessagePosition.Middle, MochiMessagePosition.of(joinsPrevious = true, joinsNext = true))
        assertEquals(MochiMessagePosition.Last, MochiMessagePosition.of(joinsPrevious = true, joinsNext = false))
    }

    @Test
    fun menuShapeMatchesTheBubble() {
        for (position in MochiMessagePosition.entries) {
            val bubble = MessageScene { FixedBubble(outgoing = true, position = position) }.use { it.settle() }
            val shape = MessageScene {
                Box(Modifier.size(100.dp, 60.dp).background(Color.Red, MochiMessageBubbleDefaults.shape(true, position)))
            }.use { it.settle() }
            // 边缘像素允许有取整误差
            val different = (0 until 80).any { y -> (0 until 120).any { x -> abs(bubble[x, y].green - shape[x, y].green) > 0.08f } }
            assertFalse("$position 的形状与气泡不同", different)
        }
    }

    @Test
    fun cornersMoveSmoothlyWhenAnotherMessageFollows() {
        for (reduce in listOf(false, true)) {
            var position by mutableStateOf(MochiMessagePosition.Single)
            MessageScene(reduceMotion = reduce) { FixedBubble(outgoing = true, position = position) }.use { scene ->
                val before = scene.settle().buffer
                position = MochiMessagePosition.First
                val frames = List(4) { scene.frame().buffer }
                val after = scene.settle().buffer
                assertFalse(before.contentEquals(after))
                assertEquals("减弱动态效果时应直接到位", reduce, frames.last().contentEquals(after))
            }
        }
    }

    @Test
    fun sameSenderIsCloserThanAnotherSender() {
        MessageScene {
            Column {
                Message(true, MochiMessagePosition.First)
                Message(true, MochiMessagePosition.Last)
                Message(false, MochiMessagePosition.Single)
            }
        }.use { scene ->
            val bubbles = scene.settle().bubbles()
            assertEquals(3, bubbles.size)
            val same = bubbles[1].top - bubbles[0].bottom
            val other = bubbles[2].top - bubbles[1].bottom
            assertEquals(3, same)
            assertEquals(12, other)
        }
    }

    @Test
    fun statusLinesUpWithTheMessageTextAndTakesNoRoomWhenAbsent() {
        for (direction in LayoutDirection.entries) {
            for (outgoing in listOf(true, false)) {
                var status by mutableStateOf<String?>(null)
                MessageScene(direction = direction) {
                    Column {
                        MochiMessageRow(outgoing, status = status) { MochiMessageBubble("See you tomorrow", outgoing, colors = Solid) }
                        Message(!outgoing, MochiMessagePosition.Single)
                    }
                }.use { scene ->
                    val before = scene.settle().bubbles()
                    assertEquals("没有状态时不应占位", 12, before[1].top - before[0].bottom)
                    status = "Read"
                    val after = scene.settle().bubbles()
                    assertEquals("气泡本身不应移动", before[0], after[0])
                    assertTrue(after[1].top - after[0].bottom > 24)
                    val message = scene.textBounds("See you tomorrow")
                    val label = scene.textBounds("Read")
                    if (outgoing == (direction == LayoutDirection.Ltr)) {
                        assertEquals(message.right, label.right, 1f)
                    } else {
                        assertEquals(message.left, label.left, 1f)
                    }
                    status = null
                    assertEquals(before, scene.settle().bubbles())
                }
            }
        }
    }

    @Test
    fun screenReadersGetOneItemWithMessageStatusAndMenu() {
        MessageScene {
            MochiMessageRow(outgoing = true, status = "Read") {
                MochiContextMenu(items = persistentListOf(MochiItem("Copy")), shape = MochiMessageBubbleDefaults.shape(true)) {
                    MochiMessageBubble("See you", outgoing = true)
                }
            }
        }.use { scene ->
            scene.settle()
            val nodes = scene.nodes(merged = true).filter { SemanticsProperties.Text in it.config }
            assertEquals(1, nodes.size)
            val item = nodes.single().config
            assertEquals(listOf("See you", "Read"), item.getOrNull(SemanticsProperties.Text)?.map { it.text })
            assertTrue("长按菜单应挂在同一条上", SemanticsActions.OnLongClick in item)
        }
    }

    @Test
    fun defaultColorsAreOpaqueReadableAndDistinct() {
        val schemes = listOf(lightColorScheme(), darkColorScheme()).flatMap { scheme ->
            // 有的外观使用半透明的 primaryContainer
            listOf(scheme, scheme.copy(primaryContainer = Color.Gray.copy(alpha = 0.16f)))
        }
        for (scheme in schemes) {
            lateinit var sent: MochiMessageBubbleColors
            lateinit var received: MochiMessageBubbleColors
            MessageScene(colors = scheme) {
                sent = MochiMessageBubbleDefaults.colors(outgoing = true)
                received = MochiMessageBubbleDefaults.colors(outgoing = false)
            }.use { it.settle() }
            for (colors in listOf(sent, received)) {
                assertEquals(1f, colors.container.alpha, 0f)
                assertTrue("文字对比不足: $colors", contrast(colors.container, colors.content) >= 4.5f)
            }
            assertTrue(sent.container != received.container)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val first = a.luminance() + 0.05f
        val second = b.luminance() + 0.05f
        return max(first, second) / min(first, second)
    }

    private fun bubbleOf(text: String, window: Int = 360, direction: LayoutDirection = LayoutDirection.Ltr): Bounds =
        MessageScene(window, direction) {
            MochiMessageRow(outgoing = true) { MochiMessageBubble(text, outgoing = true, colors = Solid) }
        }.use { it.settle().bubbles().single() }

    private data class SmallCorners(val topLeft: Boolean, val topRight: Boolean, val bottomRight: Boolean, val bottomLeft: Boolean)

    /** 离角 3 像素的点：小圆角时在气泡里，大圆角时在外面。 */
    private fun cornersOf(outgoing: Boolean, position: MochiMessagePosition, direction: LayoutDirection): SmallCorners =
        MessageScene(direction = direction) { FixedBubble(outgoing, position) }.use { scene ->
            val pixels = scene.settle()
            val bubble = pixels.bubbles().single()
            val left = bubble.left + 3
            val right = bubble.right - 4
            val top = bubble.top + 3
            val bottom = bubble.bottom - 4
            SmallCorners(
                topLeft = pixels.isRed(left, top),
                topRight = pixels.isRed(right, top),
                bottomRight = pixels.isRed(right, bottom),
                bottomLeft = pixels.isRed(left, bottom),
            )
        }

    @Composable
    private fun FixedBubble(outgoing: Boolean, position: MochiMessagePosition) {
        MochiMessageBubble(outgoing, position = position, colors = Solid, contentPadding = PaddingValues(0.dp)) {
            Box(Modifier.size(100.dp, 60.dp))
        }
    }

    @Composable
    private fun Message(outgoing: Boolean, position: MochiMessagePosition) {
        MochiMessageRow(outgoing, position = position) { FixedBubble(outgoing, position) }
    }

    /** 右边和下边不包含在内。 */
    private data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
    }

    private class MessageScene(
        width: Int = 360,
        direction: LayoutDirection = LayoutDirection.Ltr,
        reduceMotion: Boolean = false,
        colors: MochiColorScheme = lightColorScheme(),
        content: @Composable () -> Unit,
    ) : AutoCloseable {
        private var clock = 0L
        private val scene = ImageComposeScene(width, 700, Density(1f), direction) {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(colors = colors, systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.TopStart) { content() }
                }
            }
        }

        fun frame(): PixelMap {
            clock += 16_000_000L
            Snapshot.sendApplyNotifications()
            return scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
        }

        fun settle(): PixelMap {
            repeat(90) { frame() }
            return frame()
        }

        fun nodes(merged: Boolean): List<SemanticsNode> {
            val queue = ArrayDeque(scene.semanticsOwners.map { if (merged) it.rootSemanticsNode else it.unmergedRootSemanticsNode })
            val found = mutableListOf<SemanticsNode>()
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                found += node
                queue.addAll(node.children)
            }
            return found
        }

        fun textBounds(text: String): Rect = nodes(merged = false)
            .first { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true }
            .boundsInRoot

        override fun close() = scene.close()
    }

    private companion object {
        /** 文字与底色同色，按颜色找到的就是整个气泡。 */
        val Solid = MochiMessageBubbleColors(Color.Red, Color.Red)

        fun PixelMap.isRed(x: Int, y: Int): Boolean = this[x, y].let { it.red > 0.8f && it.green < 0.5f && it.blue < 0.5f }

        /** 从上到下找出每个气泡。 */
        fun PixelMap.bubbles(): List<Bounds> {
            val found = mutableListOf<Bounds>()
            var top = -1
            for (y in 0..height) {
                val filled = y < height && (0 until width).any { isRed(it, y) }
                if (filled && top < 0) top = y
                if (!filled && top >= 0) {
                    val columns = (0 until width).filter { x -> (top until y).any { isRed(x, it) } }
                    found += Bounds(columns.first(), top, columns.last() + 1, y)
                    top = -1
                }
            }
            return found
        }
    }
}
