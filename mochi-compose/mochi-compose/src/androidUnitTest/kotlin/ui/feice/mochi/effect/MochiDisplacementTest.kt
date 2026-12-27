// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiRemovableChip
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.effect.content.mochiShift
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
class MochiDisplacementTest {
    @get:Rule
    val rule = createComposeRule()

    private fun left(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot().left.value

    private fun top(text: String) = rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().top.value

    /** 停住时钟时，状态改动要自己通知出去，下一帧才会重组 */
    private fun change(block: () -> Unit) = rule.runOnUiThread {
        block()
        Snapshot.sendApplyNotifications()
    }

    private fun frames(count: Int) = repeat(count) { rule.mainClock.advanceTimeByFrame() }

    @Test
    fun roomPushesTheNeighbourGraduallyAndGivesTheSpaceBack() {
        var shown by mutableStateOf(false)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                Row {
                    MochiRoomVisibility(shown) { Spacer(Modifier.size(60.dp)) }
                    Spacer(Modifier.size(20.dp).testTag("neighbour"))
                }
            }
        }
        assertEquals(0f, left("neighbour"), 0.5f)
        rule.mainClock.autoAdvance = false
        change { shown = true }
        frames(6)
        assertTrue("空间应逐帧撑开，实际 ${left("neighbour")}", left("neighbour") in 2f..58f)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(60f, left("neighbour"), 0.5f)
        change { shown = false }
        rule.waitForIdle()
        assertEquals(0f, left("neighbour"), 0.5f)
    }

    @Test
    fun shiftStartsFromTheOldPlaceAndSettlesAtTheNewOne() {
        var order by mutableStateOf(listOf("a", "b", "c"))
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                Column {
                    for (id in order) key(id) { Spacer(Modifier.mochiShift().size(50.dp).testTag(id)) }
                }
            }
        }
        fun y() = rule.onNodeWithTag("a").getUnclippedBoundsInRoot().top.value
        assertEquals(0f, y(), 0.5f)
        rule.mainClock.autoAdvance = false
        change { order = listOf("b", "c", "a") }
        frames(5)
        assertTrue("换位途中应在两处之间，实际 ${y()}", y() in 1f..95f)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(100f, y(), 0.5f)
    }

    @Test
    fun removingAChipSlidesTheRestIntoPlace() {
        var labels by mutableStateOf(listOf("甲甲甲甲", "乙乙", "丙丙"))
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiChipGroup(Modifier.width(400.dp), wrap = true) {
                    labels.forEach { key(it) { MochiRemovableChip(it, onRemove = {}, modifier = Modifier.testTag(it)) } }
                }
            }
        }
        val before = left("乙乙")
        val first = left("甲甲甲甲")
        rule.mainClock.autoAdvance = false
        change { labels = labels.drop(1) }
        frames(5)
        assertTrue("应从旧位置滑过来，实际 ${left("乙乙")}", left("乙乙") > first + 1f && left("乙乙") < before - 1f)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(first, left("乙乙"), 0.5f)
    }

    @Test
    fun selectedRailLabelMakesRoomWithoutChangingTheTotalHeight() {
        var selected by mutableIntStateOf(0)
        val items = persistentListOf(MochiTabItem("一") {}, MochiTabItem("二") {}, MochiTabItem("三") {}, MochiTabItem("四") {})
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiNavigationRail(items, selected, { selected = it }, Modifier.height(400.dp))
            }
        }
        val second = top("二")
        val last = top("四")
        change { selected = 3 }
        rule.waitForIdle()
        // 首项让出文字的位置后，第二项上移；末项展开后停在原处
        assertEquals(second - 8f, top("二"), 1f)
        assertTrue(kotlin.math.abs(last - top("四")) < 9f)
    }
}
