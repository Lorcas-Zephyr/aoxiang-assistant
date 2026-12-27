// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.utils.SystemClock

/** 从提示入场结束开始计时。只有带倒计时的提示才需要逐帧读取剩余时间。 */
internal class ToastTimeout(durationMillis: Long) {
    internal var left: Long = durationMillis
        private set
    private var fraction = 1f

    internal fun fractionAfter(elapsed: Long): Float {
        if (left <= 0L) return 0f
        val remaining = (left - elapsed.coerceAtLeast(0L)).coerceAtLeast(0L)
        return fraction * (remaining.toFloat() / left.toFloat())
    }

    internal fun pauseAfter(elapsed: Long) {
        // 临近结束时，松手后仍给 800ms。按住时保留圆环长度，把剩余弧度摊到新的时长上。
        fraction = fractionAfter(elapsed)
        left = (left - elapsed.coerceAtLeast(0L)).coerceAtLeast(800L)
    }

    internal suspend fun await(held: () -> Boolean, onProgress: ((Float) -> Unit)?) {
        while (left > 0L) {
            if (held()) {
                snapshotFlow(held).first { !it }
                left = left.coerceAtLeast(800L)
            }
            val start = SystemClock.uptimeMillis()
            val pressed = withTimeoutOrNull(left) {
                val ticker = onProgress?.let { report ->
                    launch {
                        while (true) {
                            withFrameNanos { report(fractionAfter(SystemClock.uptimeMillis() - start)) }
                        }
                    }
                }
                try {
                    snapshotFlow(held).first { it }
                } finally {
                    ticker?.cancel()
                }
            }
            if (pressed == null) break
            pauseAfter(SystemClock.uptimeMillis() - start)
            onProgress?.invoke(fraction)
        }
        onProgress?.invoke(0f)
    }
}
