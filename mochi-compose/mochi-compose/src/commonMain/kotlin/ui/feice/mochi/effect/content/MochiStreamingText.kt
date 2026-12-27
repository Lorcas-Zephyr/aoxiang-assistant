// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.BreakIterator
import java.util.Locale
import kotlinx.coroutines.flow.first
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.theme.LocalTextStyle

/**
 * 把一次收到一大段的文字按固定节奏逐步显示，适合语音转写和生成的回答。只显示一行。
 * 文字本来就是一点点到达、不需要控制节奏时，直接用 [MochiFlyInText]。
 *
 * 读屏会直接读到已经收到的全部文字。系统减弱动态效果时立即显示全文。
 *
 * @param text 目前收到的全部文字，不是新增的部分。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param leadingGap 有文字时左侧的空隙。没有文字时不占位置。
 * @param motionBlur 文字飞入时是否带模糊。
 * @param intervalMillis 每隔多久显示下一组文字，单位为毫秒。
 */
@Composable
public fun MochiStreamingText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    leadingGap: Dp = 0.dp,
    motionBlur: Boolean = true,
    intervalMillis: Int = MochiStreamingTextDefaults.IntervalMillis,
) {
    require(intervalMillis > 0) { "intervalMillis must be positive" }
    val line = remember(text) { completeStreamLine(text) }
    val groups = remember(line) { streamGroups(line) }
    val visible = rememberStreamPrefix(groups, intervalMillis)
    FlyInLine(line, color, style, leadingGap, motionBlur, modifier, paced = visible)
}

@Composable
internal fun rememberStreamPrefix(groups: List<String>, intervalMillis: Int): List<String> {
    val cursor = remember { StreamCursor(groups) }
    val interval by rememberUpdatedState(intervalMillis)
    val reduce = mochiReduceMotion()
    SideEffect { cursor.update(groups, reduce) }
    // 追加内容只更新缓冲区，等候下一次输出的协程保持原有帧时钟。追上输入后停止申请帧。
    LaunchedEffect(cursor) {
        while (true) {
            snapshotFlow { cursor.pending }.first { it }
            while (cursor.pending) {
                withFrameMillis { now -> cursor.advance(now, interval) }
            }
        }
    }
    // 用这一帧收到的文本取前缀，撤回、纠错和清空都无需等候下一个输出时刻。
    return if (reduce) groups else cursor.prefixOf(groups)
}

internal class StreamCursor(initial: List<String>) {
    private var target = initial
    private var lastRelease: Long? = null
    private var idle = true
    private var released by mutableIntStateOf(initial.size)
    var pending: Boolean by mutableStateOf(false)
        private set

    fun prefixOf(groups: List<String> = target): List<String> = if (released >= groups.size) groups else groups.subList(0, released)

    fun update(groups: List<String>, reduce: Boolean) {
        if (target === groups && !reduce) return
        target = groups
        if (reduce || groups.isEmpty()) {
            released = groups.size
            lastRelease = null
        } else {
            // 保持已输出的字数。撤回或纠正的部分不再从旧队列里吐出来。
            released = minOf(released, groups.size)
        }
        pending = released < target.size
        if (!pending) idle = true
    }

    fun advance(now: Long, intervalMillis: Int) {
        if (!pending) return
        val last = lastRelease
        val elapsed = if (last == null) 0L else now - last
        if (last != null && elapsed < intervalMillis) return
        // 以计划时间累加，保留不足一帧的余量。新批次只释放一组，不把等待输入的时间兑换成字符。
        val count = if (idle) 1L else elapsed / intervalMillis
        released = minOf(target.size.toLong(), released + count).toInt()
        lastRelease = if (last == null || (idle && elapsed >= 2L * intervalMillis)) now else last + count * intervalMillis
        pending = released < target.size
        idle = !pending
    }
}

/** 分片以代理对的前半段或连接符结束时，等下一片把它补全。 */
internal fun completeStreamLine(text: String): String {
    val line = text.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')
    return line.trimEnd { it.isHighSurrogate() || it == '\u200D' }
}

/** 由平台处理字符边界，补齐旧版分词器会拆开的连接符序列、肤色修饰符和成对的地区标识符。 */
internal fun streamGroups(line: String): List<String> {
    if (line.isEmpty()) return emptyList()
    val boundaries = BreakIterator.getCharacterInstance(Locale.ROOT)
    boundaries.setText(line)
    val out = ArrayList<String>()
    var start = boundaries.first()
    var end = boundaries.next()
    while (end != BreakIterator.DONE) {
        if (end == line.length || !line.joinsStreamGroup(start, end)) {
            out += line.substring(start, end)
            start = end
        }
        end = boundaries.next()
    }
    return out
}

private fun String.joinsStreamGroup(start: Int, end: Int): Boolean {
    val next = codePointAt(end)
    if (this[end - 1] == '\u200D' || next == 0x200D || next in 0x1F3FB..0x1F3FF) return true
    if (next in 0x1F1E6..0x1F1FF && end - start == 2 && codePointAt(start) in 0x1F1E6..0x1F1FF) return true
    return when (Character.getType(next)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }
}
