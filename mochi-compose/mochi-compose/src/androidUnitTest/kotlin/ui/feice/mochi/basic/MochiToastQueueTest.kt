// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MochiToastQueueTest {
    @Test
    fun queuedToastsWaitForImmediateMessagesAndKeepArrivalOrder() = runBlocking {
        val state = MochiToastState()
        val clicks = mutableListOf<String>()
        state.show("visible")
        val jobs = listOf("one", "two", "three").map { title ->
            launch(start = CoroutineStart.UNDISPATCHED) {
                state.enqueue(title) { clicks += title }
            }
        }
        assertEquals("visible", state.current?.title)
        state.dismiss()
        yield()
        val first = checkNotNull(state.current)
        assertEquals("one", first.title)
        assertTrue(state.finish(first, clicked = true))
        jobs.first().join()
        yield()
        assertEquals("two", state.current?.title)
        state.show("urgent")
        jobs[1].join()
        yield()
        assertEquals("urgent", state.current?.title)
        state.dismiss()
        yield()
        assertEquals("three", state.current?.title)
        state.dismiss()
        jobs.last().join()
        assertNull(state.current)
        assertEquals(listOf("one"), clicks)
    }

    @Test
    fun cancellationRemovesOnlyTheCallersOwnMessage() = runBlocking {
        val state = MochiToastState()
        val first = launch(start = CoroutineStart.UNDISPATCHED) { state.enqueue("first") }
        val second = launch(start = CoroutineStart.UNDISPATCHED) { state.enqueue("second") }
        val third = launch(start = CoroutineStart.UNDISPATCHED) { state.enqueue("third") }
        second.cancelAndJoin()
        assertEquals("first", state.current?.title)
        first.cancelAndJoin()
        yield()
        assertEquals("third", state.current?.title)
        state.show("replacement")
        third.cancelAndJoin()
        assertEquals("replacement", state.current?.title)
        state.dismiss()
        assertNull(state.current)
    }

    @Test
    fun cancellationWhileWaitingForAnUndoDoesNotDismissIt() = runBlocking {
        val state = MochiToastState()
        state.showUndo("removed", "Undo") { error("unexpected undo") }
        val visible = state.current
        val first = launch(start = CoroutineStart.UNDISPATCHED) { state.enqueue("first") }
        val second = launch(start = CoroutineStart.UNDISPATCHED) { state.enqueue("second") }
        first.cancelAndJoin()
        assertSame(visible, state.current)
        state.dismiss()
        yield()
        assertEquals("second", state.current?.title)
        second.cancelAndJoin()
        assertNull(state.current)
    }

    @Test
    fun replacingInsideTheCallbackLeavesTheNewMessageVisible() {
        val state = MochiToastState()
        var count = 0
        state.showUndo("removed", "Undo") {
            count++
            state.show("restored")
        }
        val undo = checkNotNull(state.current)
        assertEquals(MochiUndoToastDefaults.DurationMillis, undo.durationMillis)
        assertTrue(state.finish(undo, clicked = true))
        assertFalse(state.finish(undo, clicked = true))
        assertFalse(state.finish(undo))
        assertEquals(1, count)
        assertEquals("restored", state.current?.title)
        state.show("copy") { state.show("copied") }
        assertTrue(state.finish(checkNotNull(state.current), clicked = true))
        assertEquals("copied", state.current?.title)
    }

    @Test
    fun pausedRingKeepsItsLengthWhileTheRemainingTimeIsExtended() {
        val timer = ToastTimeout(5000L)
        assertEquals(1f, timer.fractionAfter(0L), 0f)
        timer.pauseAfter(2000L)
        assertEquals(3000L, timer.left)
        assertEquals(0.6f, timer.fractionAfter(0L), 0.0001f)
        timer.pauseAfter(2750L)
        assertEquals(800L, timer.left)
        assertEquals(0.05f, timer.fractionAfter(0L), 0.0001f)
        assertEquals(0.025f, timer.fractionAfter(400L), 0.0001f)
        assertEquals(0f, timer.fractionAfter(850L), 0f)
    }
}
