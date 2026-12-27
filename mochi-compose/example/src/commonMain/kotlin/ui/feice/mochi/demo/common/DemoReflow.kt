// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.mochiReduceMotion

// 与平板首页及侧栏同一条临界阻尼曲线。阈值随进度、像素或 dp 的单位改变。
internal const val ReflowResponse = 0.35f

internal fun <T> reflowSpring(threshold: T): SpringSpec<T> = spring(
    dampingRatio = 1f,
    stiffness = MochiMotions.stiffnessFor(ReflowResponse),
    visibilityThreshold = threshold,
)

internal val DemoReflowSpring = reflowSpring(0.0005f)
internal val DemoItemPlacement = reflowSpring(IntOffset(1, 1))

/** 目录卡片和自适应面板都只给网格传位置弹簧。 */
internal fun Modifier.gridPlacement(scope: LazyGridItemScope, spec: SpringSpec<IntOffset>?): Modifier = with(scope) {
    this@gridPlacement.animateItem(fadeInSpec = null, placementSpec = spec, fadeOutSpec = null)
}

/**
 * 自定义 Layout 内的子项没有 LazyGridItemScope。记录每个稳定槽位的上次位置，
 * 直接按新约束测量，只有图层读取弹簧的实时偏移。中途换向从当前位置接着走。
 */
internal class ReflowPlacement(private val scope: CoroutineScope, private val reduce: Boolean, private val rtl: Boolean) {
    private class Slot(var target: IntOffset) {
        val position = Animatable(target, IntOffset.VectorConverter)
    }

    private val slots = mutableMapOf<Int, Slot>()

    fun place(placement: Placeable.PlacementScope, child: Placeable, id: Int, x: Int, y: Int) {
        with(placement) {
            if (reduce) {
                child.placeRelative(x, y)
                return
            }
            val target = IntOffset(x, y)
            val slot = slots.getOrPut(id) { Slot(target) }
            if (slot.target != target) {
                slot.target = target
                scope.launch { slot.position.animateTo(target, DemoItemPlacement) }
            }
            child.placeRelativeWithLayer(x, y) {
                val delta = slot.position.value - target
                translationX = (if (rtl) -delta.x else delta.x).toFloat()
                translationY = delta.y.toFloat()
            }
        }
    }
}

@Composable
internal fun rememberReflowPlacement(): ReflowPlacement {
    val scope = rememberCoroutineScope()
    val reduce = mochiReduceMotion()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return remember(scope, reduce, rtl) { ReflowPlacement(scope, reduce, rtl) }
}

/** 图标与形状按行懒加载。只保留上次列数，按组内序号还原可见格子在换列前的位置。 */
internal class GalleryReflow(private val from: Int, private val to: Int) {
    val progress = Animatable(if (from == to) 1f else 0f)

    fun place(scope: Placeable.PlacementScope, cells: List<Placeable>, row: Int, firstRow: Int, width: Int, tile: Int, stride: Int) {
        val fraction = progress.value.coerceIn(0f, 1f)
        val first = firstRow.coerceIn(0, row)
        val oldAnchor = first * to / from
        val oldStep = (width - tile) / (from - 1f).coerceAtLeast(1f)
        val step = (width - tile) / (to - 1f).coerceAtLeast(1f)
        with(scope) {
            cells.forEachIndexed { index, cell ->
                val id = row * to + index
                val oldX = (id % from) * oldStep
                val newX = index * step
                val oldY = (id / from - oldAnchor - (row - first)) * stride
                val x = lerp(oldX, newX, fraction) + (tile - cell.width) / 2f
                cell.placeRelative(x.roundToInt(), lerp(oldY, 0, fraction))
            }
        }
    }
}

@Composable
internal fun rememberGalleryReflow(columns: Int): GalleryReflow {
    var previous by rememberSaveable { mutableIntStateOf(columns) }
    val reduce = mochiReduceMotion()
    val movement = remember(columns, reduce) { GalleryReflow(if (reduce) columns else previous, columns) }
    LaunchedEffect(movement) {
        previous = columns
        if (movement.progress.value != 1f) movement.progress.animateTo(1f, DemoReflowSpring)
    }
    return movement
}
