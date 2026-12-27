// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlin.native.runtime.NativeRuntimeApi::class)

package ui.feice.mochi.nativewin

import kotlin.native.runtime.GC
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.invoke
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.windows.GetCurrentProcess
import platform.windows.GetModuleHandleW
import platform.windows.GetProcAddress
import platform.windows.HANDLE

/**
 * 控制图形对象占用的内存。
 *
 * 图片、绘制记录与纹理在 Kotlin 堆里只是几十字节的外壳，垃圾回收器看不到背后的几 MB，
 * 不会主动回收；外壳不回收，显存就一直占着。这里按进程实际占用决定何时回收，并在停下来后归还缓存。
 * 只在界面线程使用。
 */
internal class Win32MemoryKeeper(private val trimGraphics: () -> Unit, private val drainDriver: () -> Unit) {
    private var baselineBytes = 0L
    private var checkedNanos = 0L
    private var frameNanos = 0L

    /** 已回收、等待清理线程放掉图形对象的起点；0 表示没有在等。 */
    private var collectedNanos = 0L
    private var trimmed = true
    private var roundsLeft = 0
    private var pressureRounds = 0
    private var waitMillis = CleanupMillis

    init {
        // 默认 5 MB 起步的触发线会让滚动时每秒回收两三次，回收期间分配与写引用都变慢。
        GC.minHeapBytes = maxOf(GC.minHeapBytes, MinHeapBytes)
    }

    fun onFrame(now: Long) {
        frameNanos = now
        trimmed = false
        collectedNanos = 0L
        if (now - checkedNanos < CheckNanos) return
        checkedNanos = now
        val used = committedBytes()
        if (baselineBytes == 0L || used < baselineBytes) baselineBytes = used
        if (used - baselineBytes > GrowthBytes) {
            // 并发回收，不阻塞当前帧；下一轮检查用回收后的占用作基准。
            GC.schedule()
            baselineBytes = 0L
            pressureRounds = DrainRounds
        } else if (pressureRounds > 0) {
            pressureRounds--
            drainDriver()
        }
    }

    /** 返回最多还能等多少毫秒。 */
    fun onIdle(now: Long): UInt {
        if (trimmed) return UInt.MAX_VALUE
        if (collectedNanos == 0L) {
            val left = IdleNanos - (now - frameNanos)
            if (left > 0L) return (left / 1_000_000L + 1L).toUInt()
            GC.collect()
            collectedNanos = now
            roundsLeft = DrainRounds
            waitMillis = CleanupMillis
            return waitMillis
        }
        val left = waitMillis.toLong() - (now - collectedNanos) / 1_000_000L
        if (left > 0L) return left.toUInt()
        trimGraphics()
        if (roundsLeft > 0) {
            roundsLeft--
            drainDriver()
            collectedNanos = now
            waitMillis = DrainMillis
            return waitMillis
        }
        trimmed = true
        baselineBytes = 0L
        return UInt.MAX_VALUE
    }

    /** 平台库没带 psapi 的声明，按 PROCESS_MEMORY_COUNTERS 的布局读：9 个 8 字节，第 8 个是提交量。 */
    private fun committedBytes(): Long {
        val query = memoryInfo ?: return 0L
        val counters = LongArray(9)
        counters[0] = CountersBytes.toLong()
        val ok = counters.usePinned { query(GetCurrentProcess(), it.addressOf(0), CountersBytes) }
        return if (ok != 0) counters[7] else 0L
    }

    private companion object {
        val memoryInfo: CPointer<CFunction<(HANDLE?, COpaquePointer?, UInt) -> Int>>? by lazy {
            GetModuleHandleW("kernel32.dll")?.let { GetProcAddress(it, "K32GetProcessMemoryInfo") }?.reinterpret()
        }
        const val CountersBytes = 72u

        /** 驱动手里的纹理要闲置几秒才肯放，实测每秒推一次、七八次放完。 */
        const val DrainRounds = 9
        const val DrainMillis = 1_000u
        const val CheckNanos = 1_000_000_000L
        const val IdleNanos = 2_000_000_000L
        const val CleanupMillis = 300u
        const val MinHeapBytes = 32L * 1024 * 1024
        const val GrowthBytes = 48L * 1024 * 1024
    }
}
