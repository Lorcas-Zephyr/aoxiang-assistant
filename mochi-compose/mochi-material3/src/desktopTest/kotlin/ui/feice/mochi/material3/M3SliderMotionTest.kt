// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion

/** 手柄画成红色，按像素量它的位置和宽度。白背景下光晕被钳到白色，不干扰取样。 */
@OptIn(ExperimentalComposeUiApi::class)
class M3SliderMotionTest {
    private var value by mutableFloatStateOf(0.5f)
    private var steps by mutableIntStateOf(0)

    @Test
    fun pressNarrowsTheHandle() = withScene { frame, scene ->
        repeat(5) { frame() }
        val rest = frame().handle()
        assertTrue(abs(rest.width - 4 * Scale.toInt()) <= 2, "手柄静置时宽 4dp，实际 ${rest.width / Scale} dp")
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        send(PointerEventType.Press, TrackLeft + TrackWidth / 2f)
        val pressed = List(40) { frame().handle() }.last()
        assertTrue(pressed.width <= 3 * Scale.toInt(), "按住时收窄到 2dp，实际 ${pressed.width / Scale} dp")
        send(PointerEventType.Release, TrackLeft + TrackWidth / 2f)
        repeat(40) { frame() }
        assertTrue(abs(frame().handle().width - 4 * Scale.toInt()) <= 2, "松开后回到 4dp")
    }

    @Test
    fun scrollingPastDoesNotShowTheHeldLook() = withScene { frame, scene ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, y: Float) = scene.sendPointerEvent(
            type,
            Offset(TrackLeft + TrackWidth / 2f, y),
            timeMillis = time,
            type = PointerType.Touch,
        ).also { time += 16 }
        // 手指按在手柄上，紧接着往上滑去滚动页面
        send(PointerEventType.Press, RowY.toFloat())
        frame()
        send(PointerEventType.Move, RowY - 60f * Scale)
        val widths = List(40) { frame().handle().width }
        send(PointerEventType.Release, RowY - 60f * Scale)
        assertTrue(widths.all { abs(it - 4 * Scale.toInt()) <= 2 }, "滚动经过时手柄不该收窄，实际最窄 ${widths.min() / Scale} dp")
    }

    @Test
    fun tapJumpsWithSpringOvershoot() = withScene { frame, scene ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 点按轨道 0.8 处：手柄弹簧跳过去
        val tapX = TrackLeft + TrackWidth * 0.8f
        send(PointerEventType.Press, tapX)
        send(PointerEventType.Release, tapX)
        val centers = List(90) { frame().handle().center }
        val target = tapX
        val past = (centers.max() - target) / Scale
        assertTrue(past in 0.5f..12f, "跳到触点应带一点过冲，实际 $past dp")
        assertTrue(centers.takeLast(20).all { abs(it - target) < 2f }, "停下后不能再晃")
        assertEquals(0.8f, value, 0.02f)
    }

    @Test
    fun handleStretchesOnlyWhileMoving() = withScene { frame, scene ->
        repeat(5) { frame() }
        val rest = frame().handle()
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        val tapX = TrackLeft + TrackWidth * 0.95f
        send(PointerEventType.Press, tapX)
        send(PointerEventType.Release, tapX)
        val handles = List(90) { frame().handle() }
        val widest = handles.maxOf { it.width }
        // 拉长与运动模糊共用同一速度源，红色域在飞行中应明显变宽
        assertTrue(widest > rest.width + Scale.toInt(), "快速滑动时应拉长，最宽 ${widest / Scale} dp")
        assertTrue(abs(handles.last().width - 4 * Scale.toInt()) <= 2, "停下后回到 4dp")
    }

    @Test
    fun draggingPastTheEndPullsTheWholeTrack() = withScene { frame, scene ->
        value = 0.5f
        repeat(5) { frame() }
        val rest = frame().track()
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        send(PointerEventType.Press, TrackLeft + TrackWidth / 2f)
        for (step in 1..40) {
            send(PointerEventType.Move, TrackLeft + TrackWidth / 2f + step * 20f)
            frame()
        }
        val pulled = frame().track()
        // 拉右端时整条轨道被带走并拉长，左缘跟着往右移（左缘远离手柄，不受运动模糊干扰）
        val trail = (pulled.first - rest.first) / Scale
        // 实测带出约 3dp；下限留出抗锯齿余量，不带轨道的变异值为 0
        assertTrue(trail in 2f..12f, "拖出右端时整条轨道应跟着走，左缘移动 $trail dp")
        send(PointerEventType.Release, TrackLeft + TrackWidth / 2f + 800f)
        repeat(120) { frame() }
        val settled = frame().track()
        assertEquals(rest.first, settled.first, "松手后左缘要弹回原位")
        // 手柄停在右端点上，轨道让出手柄半宽（2dp）与一侧间隙（6dp），不再有越界位移
        assertTrue(
            abs(settled.last - (rest.last - 8 * Scale.toInt())) <= 3,
            "松手后轨道应停在端点间隙处，实际右缘 ${settled.last}",
        )
        assertEquals(1f, value, 0.001f)
    }

    @Test
    fun dragReleaseStaysWhereTheFingerLeft() = withScene { frame, scene ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 按住手柄往右拖：从手柄起拖要先走完触摸阈值，之后手柄相对手指的位置保持不变
        val startX = TrackLeft + TrackWidth / 2f
        send(PointerEventType.Press, startX)
        for (step in 1..6) {
            send(PointerEventType.Move, startX + step * 20f)
            frame()
        }
        val expected = startX + 120f - TouchSlop
        send(PointerEventType.Release, startX + 120f)
        val centers = List(60) { frame().handle().center }
        // 拖动中位置由用户的手决定，松手就停在原地：不弹簧滑向别处，也不过冲
        assertTrue(centers.all { abs(it - expected) <= Scale }, "松手后应停在手指留下的位置 $expected，实际 ${centers.min()}..${centers.max()}")
        assertEquals((expected - TrackLeft) / TrackWidth, value, 0.01f)
    }

    @Test
    fun steppedHandleFollowsFingerUntilRelease() = withScene { frame, scene ->
        steps = 3
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        val startX = TrackLeft + TrackWidth / 2f
        send(PointerEventType.Press, startX)
        for (step in 1..4) {
            send(PointerEventType.Move, startX + step * 20f)
            frame()
        }
        // 手指把柄带到约 0.655：不在刻度上。按住期间手柄一直跟在手指处，不吸附到 0.75
        val fingerX = startX + 80f - TouchSlop
        val held = List(20) { frame().handle().center }
        assertTrue(held.all { abs(it - fingerX) <= Scale }, "拖动中手柄应跟在手指处 $fingerX，实际 ${held.min()}..${held.max()}")
        send(PointerEventType.Release, startX + 80f)
        repeat(60) { frame() }
        assertEquals(TrackLeft + TrackWidth * 0.75f, frame().handle().center, Scale, "松手后吸附到 0.75 刻度")
        assertEquals(0.75f, value, 0.001f)
    }

    @Test
    fun rangeDragBlursOnlyTheMovingHandle() = withRangeScene { frame, scene, _, _ ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 快速拖动终点手柄（初始 0.7）：被拖的那只带着运动模糊变宽，停在 0.3 的起点手柄保持 4dp
        val endX = TrackLeft + TrackWidth * 0.7f
        val startCx = TrackLeft + TrackWidth * 0.3f
        send(PointerEventType.Press, endX)
        val staticWidths = mutableListOf<Int>()
        val movingWidths = mutableListOf<Int>()
        for (step in 1..5) {
            val fingerX = endX + step * 30f
            send(PointerEventType.Move, fingerX)
            val pixels = frame()
            val movingCx = fingerX - TouchSlop
            staticWidths += pixels.redRun(startCx - 24f, startCx + 24f)
            movingWidths += pixels.redRun(movingCx - 24f, movingCx + 24f)
        }
        send(PointerEventType.Release, endX + 150f)
        assertTrue(staticWidths.all { it <= 4 * Scale + 1 }, "没被拖的手柄不该模糊，宽度 $staticWidths")
        // 速度是平滑升上去的，起步第一帧还看不出来；之后被拖的手柄明显比静止的那只宽
        assertTrue(movingWidths.drop(1).min() > staticWidths.max() + 8, "被拖的手柄应带运动模糊，静止 ${staticWidths.max()} 移动 $movingWidths")
    }

    @Test
    fun stepsSettleOnTickPosition() = withScene { frame, scene ->
        steps = 3
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 刻度在 0.25 / 0.5 / 0.75：从轨道 0.6 处起拖，手柄直接跟到手指处（拖动中不吸附），松手时吸附到最近的 0.5
        send(PointerEventType.Press, TrackLeft + TrackWidth * 0.6f)
        for (step in 1..5) {
            send(PointerEventType.Move, TrackLeft + TrackWidth * 0.6f - step * 4f)
            frame()
        }
        send(PointerEventType.Release, TrackLeft + TrackWidth * 0.6f - 20f)
        repeat(90) { frame() }
        val settled = frame().handle().center
        assertEquals(TrackLeft + TrackWidth / 2f, settled, 2f * Scale, "应停在 0.5 刻度上")
        assertEquals(0.5f, value, 0.001f)
    }

    @Test
    fun rangeHandleOvershootNeverCrossesTheOtherHandle() = withRangeScene(0f..1f) { frame, _, current, update ->
        repeat(5) { frame() }
        // 起点手柄从最左端弹到 0.98：弹簧过冲会冲到 1.1 左右，必须贴在 1.0 的终点手柄上，不能飞过去
        update(0.98f..1f)
        val endRight = TrackLeft + TrackWidth + 2 * Scale
        val frames = List(30) { frame().redRight() }
        val farthest = frames.max()
        // 撞上终点手柄的那一帧还带着运动模糊拖尾，最多超出一个模糊半径（3dp）
        assertTrue(farthest <= endRight + 3 * Scale, "过冲的起点手柄不应飞过终点手柄，最远到 ${(farthest - endRight) / Scale} dp 之外")
        // 贴住之后没有位移，不该继续拖着模糊尾巴
        val pinned = frames.drop(12).max()
        assertTrue(pinned <= endRight, "被挡住的手柄不该有模糊拖尾，最右到 ${(pinned - endRight) / Scale} dp 之外")
        repeat(90) { frame() }
        assertEquals(0.98f, current().start, 0.001f)
    }

    @Test
    fun rangeDragDuringOtherHandleOvershootKeepsWorking() = withRangeScene(0f..1f) { frame, scene, current, update ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 起点手柄冲过 1.0 的那段时间里去拖终点手柄：此刻两只手柄贴在一起，往右拖取终点手柄再拖回来
        update(0.98f..1f)
        repeat(12) { frame() }
        // 按在组件右缘以内：恰好在边缘的触点落在布局范围之外，不会被命中
        val endX = TrackLeft + TrackWidth - 1f
        send(PointerEventType.Press, endX)
        for (step in 1..4) {
            send(PointerEventType.Move, endX + step * 20f)
            frame()
        }
        for (step in 1..20) {
            send(PointerEventType.Move, endX + 80f - step * 12f)
            frame()
        }
        send(PointerEventType.Release, endX - 160f)
        repeat(120) { frame() }
        val range = current()
        assertTrue(range.endInclusive < 1f, "拖动应照常生效，实际范围 $range")
        assertTrue(range.start <= range.endInclusive, "范围不能颠倒：$range")
    }

    private class Handle(val left: Int, val right: Int) {
        val width get() = right - left + 1
        val center get() = (left + right) / 2f
    }

    /** 手柄在轨道中线上的横向范围：红色域（含运动模糊拖尾），阈值放宽容忍横向模糊。 */
    private fun PixelMap.handle(): Handle {
        fun red(x: Int) = this[x, RowY].let { it.red > 0.5f && it.red - it.green > 0.08f }
        val left = (0 until width).firstOrNull(::red) ?: 0
        val right = (0 until width).lastOrNull(::red) ?: 0
        return Handle(left, right)
    }

    /** 轨道中线上 [from, to] 之内红色域的宽度（像素），没有红色时为 0。 */
    private fun PixelMap.redRun(from: Float, to: Float): Int {
        val xs = (ceil(from).toInt().coerceAtLeast(0) until ceil(to).toInt().coerceAtMost(width)).filter { isRed(it) }
        return if (xs.isEmpty()) 0 else xs.last() - xs.first() + 1
    }

    /** 轨道中线上最靠右的红色像素横坐标，没有红色时为 -1。 */
    private fun PixelMap.redRight(): Int = (0 until width).lastOrNull { isRed(it) } ?: -1

    private fun PixelMap.isRed(x: Int): Boolean = this[x, RowY].let { it.red > 0.5f && it.red - it.green > 0.08f }

    /** 轨道在中线上占的横向范围：背景是白色，红色手柄不算作轨道。 */
    private fun PixelMap.track(): IntRange {
        fun inside(x: Int) = this[x, RowY].let { it.green < 0.7f && it.red - it.green <= 0.08f }
        return (0 until width).first(::inside)..(0 until width).last(::inside)
    }

    private fun withScene(block: (frame: () -> PixelMap, scene: ImageComposeScene) -> Unit) {
        val scene = ImageComposeScene(width = 512, height = 336, density = Density(Scale)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                            M3Slider(
                                value,
                                { value = it },
                                Modifier.width(100.dp),
                                steps = steps,
                                colors = M3SliderDefaults.colors(
                                    handle = Color.Red,
                                    activeTrack = Color(0xFF406080),
                                    inactiveTrack = Color(0xFF406080),
                                ),
                            )
                        }
                    }
                }
            }
        }
        var time = 0L
        scene.use {
            block(
                {
                    Snapshot.sendApplyNotifications()
                    time += 16_666_667L
                    val image = scene.render(time)
                    image.toComposeImageBitmap().toPixelMap().also { image.close() }
                },
                scene,
            )
        }
    }

    private fun withRangeScene(
        initial: ClosedFloatingPointRange<Float> = 0.3f..0.7f,
        block: (
            frame: () -> PixelMap,
            scene: ImageComposeScene,
            current: () -> ClosedFloatingPointRange<Float>,
            update: (ClosedFloatingPointRange<Float>) -> Unit,
        ) -> Unit,
    ) {
        var range by mutableStateOf(initial)
        val scene = ImageComposeScene(width = 512, height = 336, density = Density(Scale)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                            M3RangeSlider(
                                range,
                                { range = it },
                                Modifier.width(100.dp),
                                colors = M3SliderDefaults.colors(
                                    handle = Color.Red,
                                    activeTrack = Color(0xFF406080),
                                    inactiveTrack = Color(0xFF406080),
                                ),
                            )
                        }
                    }
                }
            }
        }
        var time = 0L
        scene.use {
            block(
                {
                    Snapshot.sendApplyNotifications()
                    time += 16_666_667L
                    val image = scene.render(time)
                    image.toComposeImageBitmap().toPixelMap().also { image.close() }
                },
                scene,
                { range },
                { range = it },
            )
        }
    }

    private companion object {
        const val Scale = 4f

        /** 桌面场景的触摸阈值固定为 18px，不随密度换算；从手柄起拖时手指先走完这段，手柄才跟着动。 */
        const val TouchSlop = 18f

        /** 100dp 轨道在 512px 场景居中：左缘与宽度（像素）。 */
        const val TrackLeft = (512f - 100 * Scale) / 2f
        const val TrackWidth = 100 * Scale

        /** 轨道中线（像素）：84dp 总高的底部 44dp 手柄区里，轨道中心 = 40 + 22 = 62dp。 */
        const val RowY = 62 * 4
    }
}
