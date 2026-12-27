// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.SystemClock

/** 命中测试：返回离 [position] 最近的数据下标，-1 = 没有 */
internal fun interface ChartHitTest {
    fun indexAt(position: Offset): Int
}

/**
 * 当前选中的下标。[selected] 松手（不保留时）回到 -1；[shown] 记住最后一个有效下标，
 * 气泡和规则线淡出时内容不变。选中项变化时轻震一下。
 */
@Stable
internal class ChartSelectionState {
    var selected: Int by mutableIntStateOf(-1)
        private set
    var shown: Int by mutableIntStateOf(-1)
        private set
    var haptics: MochiHaptics? = null
    var onChange: ((Int?) -> Unit)? = null
    private var lastSelectAtMs: Long = 0L

    fun select(
        index: Int,
        uptimeMillis: Long = SystemClock.uptimeMillis(),
        isHoldActivation: Boolean = false,
        isUserDeselect: Boolean = false,
    ) {
        if (isHoldActivation && index >= 0) {
            lastSelectAtMs = uptimeMillis
            if (index == selected) {
                haptics?.tick()
                return
            }
            selected = index
            shown = index
            haptics?.tick()
            onChange?.invoke(index)
            return
        }
        if (index == selected) return
        val wasSelected = selected
        selected = index
        if (index >= 0) {
            shown = index
            lastSelectAtMs = uptimeMillis
            haptics?.tick()
        } else {
            lastSelectAtMs = 0L
            if (isUserDeselect && wasSelected >= 0) {
                haptics?.tick()
            }
        }
        onChange?.invoke(index.takeIf { it >= 0 })
    }

    /** 数据换了：选择作废，不震、只通知 */
    fun reset() {
        lastSelectAtMs = 0L
        if (selected >= 0) {
            selected = -1
            onChange?.invoke(null)
        }
        shown = -1
    }
}

/**
 * 图表选择手势（Swift Charts chartXSelection 的手感，按住时长是近似值）：
 * - 按住不动 [HoldMillis] 或横向拖过触摸阈值就开始选择，之后跟手更新最近的数据点；
 * - 先纵向移动则整次手势让给外层列表滚动；
 * - 松手后选择消失；[keep] 时保留，轻点另一个点直接选中，轻点已选中的点取消。
 */
internal fun Modifier.chartSelectionGesture(enabled: Boolean, keep: Boolean, state: ChartSelectionState, hitTest: ChartHitTest): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(keep, state, hitTest) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var claimed = false
                var activatedByHold = false
                var last = down.position
                var lastTime = down.uptimeMillis
                while (!claimed) {
                    val remaining = HoldMillis - (lastTime - down.uptimeMillis)
                    val event = if (remaining > 0) withTimeoutOrNull(remaining) { awaitPointerEvent() } else null
                    if (event == null) {
                        claimed = true
                        activatedByHold = true
                        break
                    }
                    val c = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    lastTime = c.uptimeMillis
                    last = c.position
                    if (!c.pressed) {
                        // 轻点：只有保留选择时才有意义
                        if (keep) {
                            val i = hitTest.indexAt(c.position)
                            val deselecting = i == state.selected && state.selected >= 0
                            state.select(if (deselecting) -1 else i, c.uptimeMillis, isUserDeselect = deselecting)
                            c.consume()
                        }
                        return@awaitEachGesture
                    }
                    if (c.isConsumed) return@awaitEachGesture
                    val dx = c.position.x - down.position.x
                    val dy = c.position.y - down.position.y
                    if (abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) return@awaitEachGesture
                    if (abs(dx) > viewConfiguration.touchSlop) {
                        claimed = true
                        c.consume()
                    }
                }
                state.select(hitTest.indexAt(last), lastTime, isHoldActivation = activatedByHold)
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) {
                        c.consume()
                        break
                    }
                    state.select(hitTest.indexAt(c.position), c.uptimeMillis)
                    c.consume()
                }
                if (!keep) state.select(-1)
            }
        }
    }

/** 气泡里的一行：多系列时每个系列一行 */
internal class AnnotationRow(val color: Color, val name: String, val value: String)

/**
 * 选择气泡：上面类别名（小号次要色），下面数值（单系列一行大字；多系列每行「色点 系列名 数值」）。
 * G2 连续圆角，底色是叠到卡片上的系统填充色。无障碍信息由数据点节点提供，这里清空避免重复朗读。
 */
@Composable
internal fun ChartAnnotation(label: String, rows: List<AnnotationRow>, colors: MochiChartColors, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clearAndSetSemantics { }
            .background(colors.annotationContainer, MochiTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(label, color = colors.annotationLabel, style = MochiTheme.textStyles.footnote, maxLines = 1)
        if (rows.size == 1) {
            Text(rows[0].value, color = colors.annotationValue, style = MochiTheme.textStyles.navTitle, maxLines = 1)
        } else {
            for (row in rows) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).background(row.color, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(row.name, color = colors.annotationLabel, style = MochiTheme.textStyles.footnote, maxLines = 1)
                    Spacer(Modifier.width(10.dp))
                    Text(row.value, color = colors.annotationValue, style = MochiTheme.textStyles.subhead, maxLines = 1)
                }
            }
        }
    }
}

/** 按住多久开始选择（近似：比系统长按短一些，图表里拖动选择更顺手） */
private const val HoldMillis = 300L
