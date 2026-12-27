// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.basic.MochiItem

class MenuWindowTest {
    @Test
    fun slotOffsetsIncludeDividerInFollowingRow() {
        val items = List(200) { MochiItem("Item $it", divider = it % 3 == 0) }
        val slots = items.menuSlotOffsets(44f, 8f)
        for (i in items.indices) {
            assertEquals(items.itemSlotTopPx(i, 44f, 8f), slots[i], 0f)
            assertEquals(items.itemTopPx(i, 44f, 8f), slots[i + 1] - 44f, 0f)
            assertEquals(i, slots.firstMenuSlot(slots[i]))
            assertEquals(i, slots.firstMenuSlot(slots[i + 1] - 0.5f))
        }
        assertEquals(items.itemsContentHeightPx(44f, 8f), slots.last(), 0f)
        assertEquals(0, slots.firstMenuSlot(-120f))
        assertEquals(items.lastIndex, slots.firstMenuSlot(slots.last() + 120f))
        assertEquals(0, emptyList<MochiItem>().menuSlotOffsets(44f, 8f).firstMenuSlot(10f))
    }

    @Test
    fun fractionalSpacingDoesNotAccumulateRoundingError() {
        val items = List(10_000) { MochiItem("Item $it", divider = it % 4 == 0) }
        val slots = items.menuSlotOffsets(44.3f, 8.2f)
        for (i in listOf(101, 1_001, 9_999)) {
            val top = items.itemTopPx(i, 44.3f, 8.2f)
            assertEquals(top, slots[i], 0f)
            assertEquals(i, slots.firstMenuSlot(top))
        }
        assertEquals(items.itemsContentHeightPx(44.3f, 8.2f), slots.last(), 0f)
    }

    @Test
    fun scrollingDoesNotRereadItemsAfterIndexing() {
        var reads = 0
        val row = MochiItem("Menu")
        val items = object : AbstractList<MochiItem>() {
            override val size = 10_000

            override fun get(index: Int): MochiItem {
                reads++
                return row
            }
        }
        val slots = items.menuSlotOffsets(44f, 8f)
        reads = 0
        repeat(120) { frame ->
            val index = 9_000 + frame
            val first = slots.firstMenuSlot(index * 44f + 1f)
            assertEquals(index, first)
            assertEquals(index * 44f, slots[first], 0f)
        }
        assertEquals(0, reads)
    }
}
