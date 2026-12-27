// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class MochiStreamingTextTest {
    @OptIn(ExperimentalTestApi::class)
    @get:Rule
    val rule = createComposeRule(
        effectContext = object : MotionDurationScale {
            override val scaleFactor = 1f
        },
    )

    @Test
    fun batchesKeepTheClockAndAnIdleGapDoesNotReleaseTheWholeNextBatch() {
        val cursor = StreamCursor(streamGroups("A"))
        assertEquals("A", cursor.prefixOf().joinToString(""))
        assertFalse(cursor.pending)
        cursor.update(streamGroups("ABC"), reduce = false)
        fun expectAt(time: Long, text: String) {
            cursor.advance(time, intervalMillis = 45)
            assertEquals("at $time ms", text, cursor.prefixOf().joinToString(""))
        }
        expectAt(1000, "AB")
        cursor.update(streamGroups("ABCDEFG"), reduce = false)
        expectAt(1044, "AB")
        expectAt(1048, "ABC")
        expectAt(1090, "ABCD")
        expectAt(1184, "ABCDEF")
        expectAt(1230, "ABCDEFG")
        assertFalse(cursor.pending)
        cursor.update(streamGroups("ABCDEFGHIJ"), reduce = false)
        expectAt(5000, "ABCDEFGH")
        expectAt(5044, "ABCDEFGH")
        expectAt(5045, "ABCDEFGHI")
    }

    @Test
    fun correctionsReplacePendingContentAndClearingCancelsIt() {
        val cursor = StreamCursor(streamGroups("C"))
        cursor.update(streamGroups("Cats"), reduce = false)
        cursor.advance(1000, 45)
        assertEquals("Ca", cursor.prefixOf().joinToString(""))
        cursor.update(streamGroups("Coat"), reduce = false)
        assertEquals("Co", cursor.prefixOf().joinToString(""))
        cursor.advance(1045, 45)
        assertEquals("Coa", cursor.prefixOf().joinToString(""))
        cursor.update(streamGroups("X"), reduce = false)
        assertEquals("X", cursor.prefixOf().joinToString(""))
        assertFalse(cursor.pending)
        cursor.update(streamGroups("XYZ"), reduce = false)
        cursor.update(emptyList(), reduce = false)
        cursor.advance(1090, 45)
        assertTrue(cursor.prefixOf().isEmpty())
        assertFalse(cursor.pending)
        cursor.update(streamGroups("New"), reduce = false)
        cursor.advance(1091, 45)
        assertEquals("N", cursor.prefixOf().joinToString(""))
    }

    @Test
    fun commonGraphemesAreReleasedTogetherAcrossInputBoundaries() {
        val groups = listOf(
            "e\u0301",
            "\uD840\uDC00",
            "\uD83D\uDC69\uD83C\uDFFD\u200D\uD83D\uDCBB",
            "\uD83C\uDDFA\uD83C\uDDF8",
            "\u2764\uFE0F",
        )
        assertEquals(groups, streamGroups(groups.joinToString("")))
        assertEquals("A B", completeStreamLine("A\r\nB\uD840"))
        assertEquals(groups[2].take(4), completeStreamLine(groups[2].take(6)))
        val cursor = StreamCursor(streamGroups("e"))
        cursor.update(streamGroups(groups.joinToString("")), reduce = false)
        assertEquals(groups.take(1), cursor.prefixOf())
        cursor.advance(1000, 45)
        assertEquals(groups.take(2), cursor.prefixOf())
    }

    @Test
    fun theLineStartsFullAndSemanticsStayCurrentWhileLayoutIsPaced() {
        var line by mutableStateOf("MM")
        var reduce by mutableStateOf(false)
        var width = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                MochiStreamingText(
                    line,
                    Modifier.onSizeChanged { width = it.width },
                    style = TextStyle(fontSize = 16.sp),
                    intervalMillis = 120,
                )
            }
        }
        fun advance(update: () -> Unit) {
            rule.runOnIdle {
                update()
                Snapshot.sendApplyNotifications()
            }
            repeat(6) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
            }
        }
        val original = rule.runOnIdle { width }
        assertTrue(original > 0)
        advance { line = "MMMMMMMMMM" }
        rule.onNodeWithText(line).assertExists()
        val partial = width
        assertTrue(partial > original && partial < original * 2)
        advance { reduce = true }
        val full = width
        assertTrue(full > original * 4)
        advance { reduce = false }
        assertEquals(full, width)
        advance { line = "" }
        assertEquals(0, width)
    }
}
