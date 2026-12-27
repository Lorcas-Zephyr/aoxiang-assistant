// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiDateRangeFieldDesktopTest {
    private val locale = Locale.getDefault()
    private val picked = mutableListOf<Pair<MochiDate, MochiDate>>()
    private var start by mutableStateOf<MochiDate?>(day(24))
    private var end by mutableStateOf<MochiDate?>(day(28))
    private var enabled by mutableStateOf(true)
    private var clears = 0

    @Before
    fun useEnglish() = Locale.setDefault(Locale.US)

    @After
    fun restoreLocale() = Locale.setDefault(locale)

    @Test
    fun reportsOnlyAfterBothEndsArePicked() = withScene {
        open()
        tap(day(10))
        assertEquals("只选了起点时不应回调", emptyList<Any>(), picked)
        assertTrue("只选了起点时弹层应保持打开", isOpen())
        assertEquals("2026-12-10 – 离开", label())

        tap(day(15))
        assertEquals(listOf(day(10) to day(15)), picked)
        assertEquals("2026-12-10 – 2026-12-15", label())
    }

    @Test
    fun earlierSecondPickIsSorted() = withScene {
        open()
        tap(day(15))
        tap(day(10))
        assertEquals(listOf(day(10) to day(15)), picked)
    }

    @Test
    fun sameDayTwiceIsASingleDay() = withScene {
        open()
        tap(day(15))
        tap(day(15))
        assertEquals(listOf(day(15) to day(15)), picked)
        assertEquals("2026-12-15", label())
    }

    @Test
    fun pickingAgainStartsANewRange() = withScene {
        open()
        for (d in listOf(10, 15, 20, 22)) tap(day(d))
        assertEquals(listOf(day(10) to day(15), day(20) to day(22)), picked)
    }

    @Test
    fun datesOutsideTheLimitsAreIgnored() = withScene {
        open()
        tap(day(4))
        assertEquals("2026-12-24 – 2026-12-28", label())
        tap(day(5))
        tap(day(31))
        assertEquals(emptyList<Any>(), picked)
        assertEquals("2026-12-05 – 离开", label())
        tap(day(30))
        assertEquals(listOf(day(5) to day(30)), picked)
    }

    @Test
    fun closingHalfwayKeepsTheOriginalRange() = withScene {
        for (close in listOf<SceneDriver.() -> Unit>({ toggle() }, { tap(Outside) })) {
            open()
            tap(day(10))
            close()
            assertFalse(isOpen())
            assertEquals(emptyList<Any>(), picked)
            assertEquals("2026-12-24 – 2026-12-28", label())
        }
        // 上次丢掉的起点不会留到下一次
        open()
        tap(day(12))
        assertEquals(emptyList<Any>(), picked)
    }

    @Test
    fun clearResetsAndCloses() = withScene {
        open()
        tap(checkNotNull(find { it.hasText("Clear") }).boundsInWindow.center)
        assertEquals(1, clears)
        assertFalse(isOpen())
        assertEquals("选择日期", label())
    }

    @Test
    fun incompleteValueCountsAsEmpty() {
        end = null
        withScene { assertEquals("选择日期", label()) }
    }

    @Test
    fun reversedValueIsShownInOrder() {
        start = day(28)
        end = day(24)
        withScene { assertEquals("2026-12-24 – 2026-12-28", label()) }
    }

    @Test
    fun disabledFieldDoesNotOpen() {
        enabled = false
        withScene {
            tap(field().boundsInWindow.center)
            assertFalse(isOpen())
        }
    }

    @Test
    fun narrowFieldStaysInsideItsWidth() = withScene(maxWidth = 120.dp) {
        assertTrue(field().boundsInWindow.width <= 120f)
        assertEquals("2026-12-24 – 2026-12-28", label())
    }

    @Test
    fun formatterSkipsRepeatedParts() {
        val cases = listOf(
            Triple("y年M月d日", Locale.CHINA, listOf("12月24日 – 12月28日", "12月30日 – 2027年1月3日", "2027年1月3日 – 1月8日", "12月24日")),
            Triple("MMM d, y", Locale.US, listOf("Dec 24 – 28", "Dec 30 – Jan 3, 2027", "Jan 3 – 8, 2027", "Dec 24")),
            Triple("d MMM y", Locale.US, listOf("24 – 28 Dec", "30 Dec – 3 Jan 2027", "3 – 8 Jan 2027", "24 Dec")),
            Triple("dd.MM.y", Locale.GERMANY, listOf("24.12. – 28.12.", "30.12. – 03.01.2027", "03.01. – 08.01.2027", "24.12.")),
            Triple(
                "d 'de' MMM 'de' y",
                Locale.US,
                listOf("24 – 28 de Dec", "30 de Dec – 3 de Jan de 2027", "3 – 8 de Jan de 2027", "24 de Dec"),
            ),
        )
        for ((pattern, language, expected) in cases) {
            val format = dateRangeFormatter(pattern, language, currentYear = 2026)
            val actual = listOf(
                format(day(24), day(28)),
                format(day(30), MochiDate(2027, 1, 3)),
                format(MochiDate(2027, 1, 3), MochiDate(2027, 1, 8)),
                format(day(24), day(24)),
            )
            assertEquals(pattern, expected, actual)
        }
        val years = dateRangeFormatter("MMM d, y", Locale.US, currentYear = 2026)
        assertEquals("Dec 30, 2027 – Jan 3, 2028", years(MochiDate(2027, 12, 30), MochiDate(2028, 1, 3)))
        assertEquals("Jan 30 – Feb 2, 2027", years(MochiDate(2027, 1, 30), MochiDate(2027, 2, 2)))
    }

    private fun withScene(maxWidth: Dp = Dp.Unspecified, block: SceneDriver.() -> Unit) {
        val scene = ImageComposeScene(width = 400, height = 640, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                        MochiDateRangeField(
                            start = start,
                            end = end,
                            onRangeChange = { from, to ->
                                picked += Pair(from, to)
                                start = from
                                end = to
                            },
                            modifier = Modifier.widthIn(max = maxWidth),
                            enabled = enabled,
                            min = day(5),
                            max = day(30),
                            placeholder = "选择日期",
                            endPlaceholder = "离开",
                            onClear = {
                                clears++
                                start = null
                                end = null
                            },
                            format = { from, to -> if (from == to) "$from" else "$from – $to" },
                        )
                    }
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

        fun pump() = repeat(20) {
            Snapshot.sendApplyNotifications()
            clock += 16L
            scene.render(clock * 1_000_000L).close()
        }

        fun open() {
            toggle()
            assertTrue("弹层应打开", isOpen())
        }

        fun toggle() {
            checkNotNull(field().config[SemanticsActions.OnClick].action).invoke()
            pump()
        }

        fun tap(position: Offset) {
            scene.sendPointerEvent(PointerEventType.Press, position, timeMillis = clock)
            pump()
            scene.sendPointerEvent(PointerEventType.Release, position, timeMillis = clock)
            pump()
        }

        /** 月历整张画在一块画布上，按星期栏的位置推算日期格子 */
        fun tap(date: MochiDate) {
            val header = checkNotNull(find { it.hasText("SUN") }) { "找不到星期栏" }.boundsInWindow
            val (row, column) = CalendarGeometry.cellOf(date, firstDayOfWeek = 7)
            val gridTop = header.center.y + CellHeight * 0.75f / 2f
            tap(Offset(header.left + (column + 0.5f) * header.width, gridTop + (row + 0.5f) * CellHeight))
        }

        fun isOpen(): Boolean = find { it.hasText("SUN") } != null

        fun label(): String = field().config[SemanticsProperties.Text].single().text

        /** 胶囊是唯一自己带文字的按钮，其他按钮的文字在子节点上 */
        fun field(): SemanticsNode = checkNotNull(
            find {
                it.config.getOrNull(SemanticsProperties.Role) == Role.Button && it.config.getOrNull(SemanticsProperties.Text) != null
            },
        )

        fun SemanticsNode.hasText(text: String): Boolean = config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true

        fun find(predicate: (SemanticsNode) -> Boolean): SemanticsNode? {
            val queue = ArrayDeque(scene.semanticsOwners.map { it.unmergedRootSemanticsNode })
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                if (predicate(node)) return node
                queue.addAll(node.children)
            }
            return null
        }
    }

    private companion object {
        val CellHeight = MochiCalendarDefaults.CellHeight.value
        val Outside = Offset(200f, 620f)

        fun day(day: Int) = MochiDate(2026, 12, day)
    }
}
