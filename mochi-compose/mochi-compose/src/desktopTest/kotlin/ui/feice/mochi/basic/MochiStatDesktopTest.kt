// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/** 数值画成红色，单位和名称是主题里的灰色，靠颜色分开量。 */
@OptIn(ExperimentalComposeUiApi::class)
class MochiStatDesktopTest {
    private val red = TextStyle(color = Color.Red, fontSize = 40.sp, lineHeight = 52.sp)

    @Test
    fun unitSitsOnTheBaselineOfTheValue() {
        StatScene(300, content = { MochiStat("1", "", unit = "E", valueStyle = red) }).use { scene ->
            val pixels = scene.settle()
            assertEquals(pixels.bottom(::isRed).toFloat(), pixels.bottom(::isGray).toFloat(), BaselineTolerance)
            assertTrue("单位应在数值右侧", pixels.left(::isGray) > pixels.right(::isRed))
        }
    }

    @Test
    fun valuesOfDifferentSizesShareOneBaselineInARow() {
        val content = @Composable {
            MochiStatRow {
                MochiStat("1", "", valueStyle = red)
                MochiStat("1", "", valueStyle = red.copy(fontSize = 20.sp, lineHeight = 26.sp))
            }
        }
        StatScene(300, content = content).use { scene ->
            val pixels = scene.settle()
            val first = pixels.bottom(::isRed, 0 until 150)
            val second = pixels.bottom(::isRed, 150 until 300)
            assertTrue("两个数值都应画出来", first > 0 && second > 0)
            assertEquals(first.toFloat(), second.toFloat(), BaselineTolerance)
        }
    }

    @Test
    fun columnsAreEqualAndStartAtTheEdge() {
        StatScene(392, content = { Link() }).use { scene ->
            scene.settle()
            val cells = scene.stats()
            assertEquals(listOf(120f, 120f, 120f), cells.map { it.size.width.toFloat() })
            assertEquals(listOf(0f, 136f, 272f), cells.map { it.positionInWindow.x })
            assertEquals(1, cells.map { it.positionInWindow.y }.distinct().size)
        }
    }

    @Test
    fun rightToLeftStartsOnTheRight() {
        StatScene(392, direction = LayoutDirection.Rtl, content = { Link() }).use { scene ->
            scene.settle()
            assertEquals(listOf(272f, 136f, 0f), scene.stats().map { it.positionInWindow.x })
        }
    }

    @Test
    fun rightToLeftKeepsDigitsInReadingOrder() {
        val value = @Composable { MochiStat("17", "", valueStyle = red) }
        val ltr = StatScene(300, content = value).use { it.settle().inkColumns(::isRed) }
        val rtl = StatScene(300, direction = LayoutDirection.Rtl, content = value).use { it.settle().inkColumns(::isRed) }
        assertEquals("从右到左时数字不能倒过来", ltr, rtl)
    }

    @Test
    fun narrowWidthWrapsIntoBalancedRows() {
        val content = @Composable {
            MochiStatRow { repeat(4) { MochiStat("1,024", "读数 $it") } }
        }
        StatScene(200, content = content).use { scene ->
            scene.settle()
            val cells = scene.stats()
            assertEquals(listOf(0f, 108f, 0f, 108f), cells.map { it.positionInWindow.x })
            assertTrue("后两个应在第二行", cells[2].positionInWindow.y >= cells[0].positionInWindow.y + cells[0].size.height)
        }
    }

    @Test
    fun largeFontWrapsBeforeAnythingIsCut() {
        StatScene(320, fontScale = 2f, content = { Link() }).use { scene ->
            scene.settle()
            val rows = scene.stats().map { it.positionInWindow.y }.distinct()
            assertTrue("大字号下三个读数应换行: $rows", rows.size > 1)
        }
    }

    @Test
    fun balancedColumnsAvoidsALonelyLastItem() {
        assertEquals(4, balancedColumns(items = 4, width = 400, needed = 80, gap = 16))
        assertEquals(2, balancedColumns(items = 4, width = 300, needed = 80, gap = 16))
        assertEquals(3, balancedColumns(items = 5, width = 400, needed = 80, gap = 16))
        assertEquals(1, balancedColumns(items = 3, width = 100, needed = 300, gap = 16))
        assertEquals(3, balancedColumns(items = 3, width = 400, needed = 0, gap = 0))
    }

    @Test
    fun screenReaderReadsOneSentence() {
        var clicks = 0
        val content = @Composable {
            MochiStatRow {
                MochiStat("24", "延迟", unit = "ms")
                MochiStat(null, "丢包", unit = "%")
                MochiStat("128", "关注", onClick = { clicks++ })
            }
        }
        StatScene(392, content = content).use { scene ->
            scene.settle()
            val stats = scene.stats()
            assertEquals(
                listOf("延迟 24 ms", "丢包 – %", "关注 128"),
                stats.map { node -> node.config[SemanticsProperties.Text].single().text },
            )
            assertNull(stats[0].config.getOrNull(SemanticsActions.OnClick))
            assertEquals(Role.Button, stats[2].config.getOrNull(SemanticsProperties.Role))
            assertTrue("点击区域至少高 44", stats[2].size.height >= 44)
            assertTrue(stats[2].config[SemanticsActions.OnClick].action!!.invoke())
            assertEquals(1, clicks)
        }
    }

    @Test
    fun rollingDigitsDoNotMoveTheUnit() {
        var value by mutableStateOf("111")
        StatScene(300, content = { MochiStat(value, "", unit = "E", valueStyle = red) }).use { scene ->
            val start = scene.settle().left(::isGray)
            value = "888"
            val positions = List(60) { scene.frame().left(::isGray) }
            assertTrue("位数不变时单位不能左右抖: $positions", positions.all { it == start })
        }
    }

    @Test
    fun unitSlidesWhenADigitIsAdded() {
        var value by mutableStateOf("99")
        StatScene(300, content = { MochiStat(value, "", unit = "E", valueStyle = red) }).use { scene ->
            val start = scene.settle().left(::isGray)
            value = "100"
            val positions = listOf(start) + List(90) { scene.frame().left(::isGray) }
            val travel = positions.last() - start
            assertTrue("多一位后单位应右移", travel > 10)
            assertTrue("应逐帧平移: $positions", positions.distinct().size >= 6)
            assertTrue("不能一帧跳到: $positions", positions.zipWithNext().maxOf { (a, b) -> abs(b - a) } < travel / 2)
        }
    }

    @Test
    fun reducedMotionMovesTheUnitAtOnce() {
        var value by mutableStateOf("99")
        val content = @Composable { MochiStat(value, "", unit = "E", valueStyle = red) }
        StatScene(300, reduceMotion = true, content = content).use { scene ->
            val start = scene.settle().left(::isGray)
            value = "100"
            val positions = List(30) { scene.frame().left(::isGray) }
            assertTrue("只应出现起点和终点: $positions", (positions + start).distinct().size <= 2)
            assertTrue(positions.last() > start)
        }
    }

    @Test
    fun oversizedValueShrinksInsteadOfBeingCut() {
        val content = @Composable {
            Box(Modifier.width(200.dp)) { MochiStat("123456789012", "", unit = "E", valueStyle = red) }
        }
        StatScene(400, content = content).use { scene ->
            val pixels = scene.settle()
            assertTrue("单位仍应完整可见", pixels.right(::isGray) in 1..200)
            assertTrue(pixels.right(::isRed) < pixels.left(::isGray))
        }
    }

    @Test
    fun columnsDoNotFlipBackAndForthWithTheDigits() {
        val natural = StatScene(600, content = { MochiStat("99999", "读数", valueStyle = red) }).use { scene ->
            scene.settle()
            scene.stats().single().size.width
        }
        var value by mutableStateOf("99999")
        val content = @Composable {
            MochiStatRow { repeat(2) { MochiStat(value, "读数", valueStyle = red) } }
        }
        StatScene(natural * 2 + 16, reduceMotion = true, content = content).use { scene ->
            scene.settle()
            assertEquals("五位数刚好放得下两列", 1, scene.rows())
            value = "999999"
            scene.settle()
            assertEquals(2, scene.rows())
            value = "99999"
            scene.settle()
            assertEquals("只少一位时不应立刻恢复并排", 2, scene.rows())
            value = "9"
            scene.settle()
            assertEquals("空间明显富余时恢复并排", 1, scene.rows())
        }
    }

    @Test
    fun rollDirectionFollowsTheNumber() {
        assertEquals(1, rollDirection("999", "1,024"))
        assertEquals(-1, rollDirection("10", "9.5"))
        assertEquals(1, rollDirection("-5", "-6"))
        assertEquals(0, rollDirection(null, "3"))
        assertEquals(0, rollDirection("12:30", "12:31"))
    }

    @Composable
    private fun Link() {
        MochiStatRow {
            MochiStat("24", "延迟", unit = "ms")
            MochiStat("8.6", "码率", unit = "MB")
            MochiStat("0.3", "丢包", unit = "%")
        }
    }

    private fun isRed(color: Color): Boolean = color.red > 0.8f && color.green < 0.5f

    private fun isGray(color: Color): Boolean =
        color.red < 0.6f && abs(color.red - color.green) < 0.2f && abs(color.red - color.blue) < 0.2f

    private fun PixelMap.columnHas(x: Int, match: (Color) -> Boolean): Boolean = (0 until height).any { match(this[x, it]) }

    private fun PixelMap.left(match: (Color) -> Boolean): Int = (0 until width).first { columnHas(it, match) }

    private fun PixelMap.right(match: (Color) -> Boolean): Int = (0 until width).last { columnHas(it, match) }

    private fun PixelMap.bottom(match: (Color) -> Boolean, columns: IntRange = 0 until width): Int =
        (0 until height).last { y -> columns.any { x -> match(this[x, y]) } }

    /** 每一列有多少墨迹，去掉两侧空白，用来比较字的先后顺序。 */
    private fun PixelMap.inkColumns(match: (Color) -> Boolean): List<Int> =
        (left(match)..right(match)).map { x -> (0 until height).count { y -> match(this[x, y]) } }

    private class StatScene(
        width: Int,
        direction: LayoutDirection = LayoutDirection.Ltr,
        fontScale: Float = 1f,
        reduceMotion: Boolean = false,
        content: @Composable () -> Unit,
    ) : AutoCloseable {
        private var clock = 0L
        private val scene = ImageComposeScene(
            width = width,
            height = 400,
            density = Density(1f, fontScale),
            layoutDirection = direction,
        ) {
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

        fun settle(): PixelMap {
            repeat(60) { frame() }
            return frame()
        }

        /** 按摆放顺序返回每个读数的语义节点。 */
        fun stats(): List<SemanticsNode> {
            val found = mutableListOf<SemanticsNode>()
            fun visit(node: SemanticsNode) {
                if (node.config.getOrNull(SemanticsProperties.Text) != null) found += node
                node.children.forEach(::visit)
            }
            scene.semanticsOwners.forEach { visit(it.rootSemanticsNode) }
            assertFalse("找不到读数", found.isEmpty())
            return found
        }

        fun rows(): Int = stats().map { it.positionInWindow.y }.distinct().size

        override fun close() = scene.close()
    }

    private companion object {
        /** 基线和字形各自取整，不同字体下最多差两个像素；没有对齐时会差十个像素左右。 */
        const val BaselineTolerance = 2f
    }
}
