// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativewin

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.PlatformPrefetchRequest
import androidx.compose.ui.platform.PlatformPrefetchRequestScope
import androidx.compose.ui.platform.PlatformPrefetchScheduler

/**
 * 懒加载列表的预取：在两帧之间的空档提前组合即将滚进来的条目。
 *
 * 没有它，每个新条目都在露出来的那一帧里现组合，滚动时就会隔一会儿顿一下。
 * 只在界面线程使用。
 */
@OptIn(InternalComposeUiApi::class)
internal class Win32PrefetchScheduler : PlatformPrefetchScheduler {
    private val high = ArrayDeque<PlatformPrefetchRequest>()
    private val low = ArrayDeque<PlatformPrefetchRequest>()
    private var deadlineNanos = 0L
    private val scope = object : PlatformPrefetchRequestScope {
        override fun availableTimeNanos(): Long =
            if (deadlineNanos == Long.MAX_VALUE) Long.MAX_VALUE else (deadlineNanos - Win32MonotonicClock.nanoTime()).coerceAtLeast(0L)
    }

    val hasWork: Boolean get() = high.isNotEmpty() || low.isNotEmpty()

    override fun scheduleHighPriorityPrefetch(request: PlatformPrefetchRequest) {
        high.addLast(request)
    }

    override fun scheduleLowPriorityPrefetch(request: PlatformPrefetchRequest) {
        low.addLast(request)
    }

    /** 下一帧还在等着画时，用到 [deadlineNanos] 为止。 */
    fun runUntil(deadlineNanos: Long) {
        this.deadlineNanos = deadlineNanos
        while (scope.availableTimeNanos() > 0L) if (!runNext()) return
    }

    /** 没有帧要画：不限时，但一次只做一项，好让输入及时插进来。 */
    fun runIdle() {
        deadlineNanos = Long.MAX_VALUE
        runNext()
    }

    /** 返回 false 表示没有任务，或者队首任务觉得时间不够、留到下一帧。 */
    private fun runNext(): Boolean {
        val queue = if (high.isNotEmpty()) high else low
        val request = queue.firstOrNull() ?: return false
        val unfinished = with(request) { scope.execute() }
        if (unfinished) return false
        // 执行中可能又排进新任务，只移除刚做完的这一项。
        queue.remove(request)
        return true
    }
}
