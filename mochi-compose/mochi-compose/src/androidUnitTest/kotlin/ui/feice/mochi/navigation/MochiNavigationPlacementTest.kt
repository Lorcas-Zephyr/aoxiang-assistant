// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class MochiNavigationPlacementTest {
    private val resolve = MochiNavigationPlacementDefaults::resolve

    private fun auto(width: Int, directory: Boolean = false) = resolve(width.dp, directory, null, 320.dp)

    @Test
    fun narrowWindowsAlwaysUseTheBottomBar() {
        assertEquals(MochiNavigationPlacement.BottomBar, auto(599, directory = true))
        assertEquals(MochiNavigationPlacement.BottomBar, resolve(400.dp, true, MochiNavigationPlacement.Sidebar, 320.dp))
    }

    @Test
    fun sidebarNeedsADirectoryAndRoomForTwoColumns() {
        assertEquals(MochiNavigationPlacement.Rail, auto(600))
        assertEquals(MochiNavigationPlacement.Rail, auto(1600))
        assertEquals(MochiNavigationPlacement.Rail, auto(1159, directory = true))
        assertEquals(MochiNavigationPlacement.Sidebar, auto(1160, directory = true))
    }

    @Test
    fun applicationChoiceWinsWhenItFits() {
        assertEquals(MochiNavigationPlacement.Rail, resolve(1600.dp, true, MochiNavigationPlacement.Rail, 320.dp))
        assertEquals(MochiNavigationPlacement.Sidebar, resolve(700.dp, false, MochiNavigationPlacement.Sidebar, 320.dp))
        assertEquals(MochiNavigationPlacement.BottomBar, resolve(900.dp, true, MochiNavigationPlacement.BottomBar, 320.dp))
    }
}
