// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlinx.coroutines.ExperimentalCoroutinesApi::class,
    kotlinx.coroutines.InternalCoroutinesApi::class,
)

package ui.feice.mochi.nativewin

import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import platform.windows.GetCurrentThreadId
import platform.windows.HWND
import platform.windows.LARGE_INTEGER
import platform.windows.PostMessageW
import platform.windows.PostThreadMessageW
import platform.windows.QueryPerformanceCounter
import platform.windows.QueryPerformanceFrequency
import platform.windows.WM_APP

/**
 * Custom Win32 message-queue message ID used to wake a sleeping Win32 UI loop immediately
 * when coroutines dispatch work from background threads or schedule a timer.
 */
internal val WM_APP_DISPATCH: UInt = (WM_APP + 1).toUInt()

/**
 * High-resolution monotonic clock backed by Win32 `QueryPerformanceCounter`.
 */
object Win32MonotonicClock {
    private val frequency: Long = memScoped {
        val freq = alloc<LARGE_INTEGER>()
        QueryPerformanceFrequency(freq.ptr)
        freq.QuadPart.takeIf { it > 0L } ?: 1_000_000L
    }

    fun nanoTime(): Long = memScoped {
        val counter = alloc<LARGE_INTEGER>()
        QueryPerformanceCounter(counter.ptr)
        val ticks = counter.QuadPart
        val seconds = ticks / frequency
        val remainder = ticks % frequency
        seconds * 1_000_000_000L + (remainder * 1_000_000_000L) / frequency
    }

    fun uptimeMillis(): Long = nanoTime() / 1_000_000L
}

/**
 * Self-developed Win32 main-thread coroutine dispatcher (`Dispatchers.Main` equivalent on `mingwX64`).
 *
 * - Queues cross-thread and non-immediate tasks onto an unbounded lock-free [Channel] and wakes the
 *   Win32 message loop immediately via `PostMessageW` / `PostThreadMessageW` (0% idle CPU).
 * - Implements [Delay] (`delay`, `withTimeout`) against [Win32MonotonicClock] so timers integrate
 *   directly with `MsgWaitForMultipleObjects`.
 * - Provides a true [immediate] view that executes inline when `GetCurrentThreadId() == mainThreadId`,
 *   satisfying `LifecycleRegistry`'s main-thread assertions without deadlocking composition.
 */
class Win32MainDispatcher :
    MainCoroutineDispatcher(),
    Delay {
    val mainThreadId: UInt = GetCurrentThreadId()

    private val taskQueue = Channel<Runnable>(Channel.UNLIMITED)
    private val wakePending = atomic(false)
    private val timerLock = SynchronizedObject()
    private val timers = ArrayList<ScheduledTimer>()
    private val nextTimerSeq = atomic(0L)

    @Volatile
    private var attachedHwnd: HWND? = null

    private class ScheduledTimer(val deadlineMillis: Long, val sequence: Long, val block: Runnable) : Comparable<ScheduledTimer> {
        @Volatile
        var cancelled: Boolean = false

        override fun compareTo(other: ScheduledTimer): Int {
            val cmp = deadlineMillis.compareTo(other.deadlineMillis)
            return if (cmp != 0) cmp else sequence.compareTo(other.sequence)
        }
    }

    override val immediate: MainCoroutineDispatcher = ImmediateView()

    fun attachWindow(hwnd: HWND?) {
        attachedHwnd = hwnd
    }

    fun isMainThread(): Boolean = GetCurrentThreadId() == mainThreadId

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        taskQueue.trySend(block)
        requestWake()
    }

    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) {
        val handle = scheduleTimer(timeMillis) {
            with(continuation) { resumeUndispatched(Unit) }
        }
        continuation.invokeOnCancellation { handle.dispose() }
    }

    override fun invokeOnTimeout(timeMillis: Long, block: Runnable, context: CoroutineContext): DisposableHandle =
        scheduleTimer(timeMillis, block)

    private fun scheduleTimer(delayMillis: Long, block: Runnable): DisposableHandle {
        val clamped = delayMillis.coerceAtLeast(0L)
        val now = Win32MonotonicClock.uptimeMillis()
        val deadline = if (Long.MAX_VALUE - now < clamped) Long.MAX_VALUE else now + clamped
        val entry = ScheduledTimer(deadline, nextTimerSeq.incrementAndGet(), block)
        val isEarliest = synchronized(timerLock) {
            timers.add(entry)
            timers.sort()
            timers.firstOrNull() === entry
        }
        if (isEarliest) {
            requestWake()
        }
        return DisposableHandle {
            entry.cancelled = true
        }
    }

    private fun requestWake() {
        if (wakePending.compareAndSet(expect = false, update = true)) {
            val hwnd = attachedHwnd
            if (hwnd != null) {
                PostMessageW(hwnd, WM_APP_DISPATCH, 0u, 0L)
            } else {
                PostThreadMessageW(mainThreadId, WM_APP_DISPATCH, 0u, 0L)
            }
        }
    }

    /**
     * Drains all due timers and queued tasks on the Win32 UI thread.
     *
     * @return milliseconds until the next scheduled timer (`0L` if work is already due,
     *   or `Long.MAX_VALUE` if no timers are pending).
     */
    fun drainPending(maxTasks: Int = 4096): Long {
        wakePending.value = false
        var executed = 0

        while (executed < maxTasks) {
            val now = Win32MonotonicClock.uptimeMillis()
            val dueTimer = synchronized(timerLock) {
                while (timers.isNotEmpty() && timers[0].cancelled) {
                    timers.removeAt(0)
                }
                if (timers.isNotEmpty() && timers[0].deadlineMillis <= now) {
                    timers.removeAt(0)
                } else {
                    null
                }
            }
            if (dueTimer != null) {
                if (!dueTimer.cancelled) {
                    runCatching { dueTimer.block.run() }.onFailure { err ->
                        err.printStackTrace()
                    }
                    executed++
                }
                continue
            }

            val queued = taskQueue.tryReceive().getOrNull() ?: break
            runCatching { queued.run() }.onFailure { err ->
                err.printStackTrace()
            }
            executed++
        }

        if (executed >= maxTasks) {
            requestWake()
            return 0L
        }

        val now = Win32MonotonicClock.uptimeMillis()
        return synchronized(timerLock) {
            while (timers.isNotEmpty() && timers[0].cancelled) {
                timers.removeAt(0)
            }
            val next = timers.firstOrNull() ?: return@synchronized Long.MAX_VALUE
            (next.deadlineMillis - now).coerceAtLeast(0L)
        }
    }

    fun close() {
        attachedHwnd = null
        taskQueue.close()
        synchronized(timerLock) {
            timers.clear()
        }
    }

    override fun toString(): String = "Win32MainDispatcher(thread=$mainThreadId)"

    private inner class ImmediateView :
        MainCoroutineDispatcher(),
        Delay by this@Win32MainDispatcher {
        override val immediate: MainCoroutineDispatcher get() = this

        override fun isDispatchNeeded(context: CoroutineContext): Boolean = !isMainThread()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            this@Win32MainDispatcher.dispatch(context, block)
        }

        override fun toString(): String = "Win32MainDispatcher.immediate"
    }
}

/**
 * Installs a [Win32MainDispatcher] as `Dispatchers.Main` for the duration of [block].
 */
inline fun <T> withWin32MainDispatcher(block: (Win32MainDispatcher) -> T): T {
    val dispatcher = Win32MainDispatcher()
    Dispatchers.setMain(dispatcher)
    return try {
        block(dispatcher)
    } finally {
        Dispatchers.resetMain()
        dispatcher.close()
    }
}
