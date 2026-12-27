// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletTitleLayoutTest {
    @Test
    fun collapsedTitleFitsBetweenHistoryAndTabsWithRoomForTrailingActions() {
        for (pane in listOf(744, 811, 1133)) {
            val width = pane - 32
            val slots = tabletTitleSlots(width, 108, 336, 0, 0, 16, 10)
            assertEquals(118, slots.title + 16)
            assertTrue(slots.titleWidth >= 76)
            assertTrue(slots.title + slots.titleWidth + 10 <= (width - 336) / 2)
            assertTrue(slots.actionsWidth >= 144)
            val child = tabletTitleSlots(width, 108, 336, 0, 44, 16, 10)
            assertEquals(slots.titleWidth - 54, child.titleWidth)
        }
    }
}
