// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MochiNavigationHistoryTest {
    @Test
    fun menuJumpsToExactVisitsAndClearKeepsOnlyCurrent() {
        val history = MochiNavigationHistory("A", 8)
        listOf("B", "A", "C").forEach { history.navigate(it) }
        assertEquals(listOf("A", "B", "A", "C"), history.entries)
        assertTrue(history.goTo(0))
        assertTrue(history.goTo(2))
        assertEquals("A", history.current)
        assertEquals(2, history.currentIndex)
        assertFalse(history.goTo(-1))
        assertFalse(history.goTo(4))
        assertTrue(history.canGoForward)
        assertTrue(history.goTo(1))
        history.clear()
        assertEquals(listOf("B"), history.entries)
        assertEquals(0, history.currentIndex)
        assertFalse(history.canGoBack)
        assertFalse(history.canGoForward)
        assertTrue(history.navigate("D"))
        assertTrue(history.goBack())
        assertEquals("B", history.current)
    }

    @Test
    fun changingRootContentDropsOpenAndReturningCardsWithoutClosingFrames() {
        val nav = MochiNavigator("home", null, 0)
        assertFalse(nav.popToRootImmediately())
        nav.push("first", from = "first")
        val returning = nav.entries.last()
        nav.pop()
        assertTrue(returning.closing)
        nav.push("second", from = "second")
        val detail = nav.entries.last()
        assertTrue(nav.popToRootImmediately())
        assertEquals(listOf("home"), nav.backStack)
        assertEquals(1, nav.entries.size)
        assertFalse(nav.isTransitioning)
        assertFalse(detail.closing)
        assertEquals(setOf(returning.id, detail.id), nav.orphanedIds.toSet())
        assertFalse(nav.popToRootImmediately())
    }

    @Test
    fun visitsAcrossCategoriesCanBeRetracedInBothDirections() {
        val history = MochiNavigationHistory("home/0", 8)
        assertFalse(history.goBack())
        assertFalse(history.goForward())
        listOf("button", "home/1", "blur-fx").forEach { assertTrue(history.navigate(it)) }
        assertTrue(history.goBack())
        assertEquals("home/1", history.current)
        assertTrue(history.goBack())
        assertEquals("button", history.current)
        assertTrue(history.goForward())
        assertEquals("home/1", history.current)
        assertTrue(history.goForward())
        assertEquals("blur-fx", history.current)
        assertFalse(history.goForward())
    }

    @Test
    fun reselectKeepsForwardBranchButANewVisitReplacesIt() {
        val history = MochiNavigationHistory("home", 4)
        history.navigate("A")
        history.navigate("B")
        history.navigate("A")
        history.goBack()
        history.goBack()
        assertFalse(history.navigate("A"))
        assertTrue(history.canGoForward)
        history.navigate("C")
        assertEquals(listOf("home", "A", "C"), history.routes.toList())
        assertFalse(history.goForward())
        history.goBack()
        assertEquals("A", history.current)
    }

    @Test
    fun evictionAndSinglePageCapacityLeaveAValidCursor() {
        val history = MochiNavigationHistory("home", 2)
        history.navigate("A")
        history.navigate("B")
        assertEquals("B", history.current)
        assertTrue(history.goBack())
        assertEquals("A", history.current)
        assertFalse(history.goBack())
        val single = MochiNavigationHistory("home", 1)
        single.navigate("only")
        assertEquals("only", single.current)
        assertFalse(single.canGoBack)
        assertFalse(single.canGoForward)
    }

    @Test
    fun restorePreservesCurrentPositionAndForwardBranch() {
        val history = MochiNavigationHistory("home", 8)
        history.navigate("A")
        history.navigate("B")
        history.goBack()
        val saver = MochiNavigationHistory.saver(8)
        val saved = with(saver) { SaverScope { true }.save(history) }
        val restored = requireNotNull(saver.restore(requireNotNull(saved)))
        assertEquals("A", restored.current)
        assertTrue(restored.goForward())
        assertEquals("B", restored.current)
        restored.goBack()
        restored.goBack()
        assertEquals("home", restored.current)
    }
}
