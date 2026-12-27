// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.utils.needsGlBlur

/**
 * 让图标轻轻压缩再弹回一次，用来回应点击或选中。
 *
 * @param trigger 变成新的值时播放。`null`、`false` 和第一次显示时不播放。
 * @param depth 压缩的程度。`0.2f` 表示缩小到 80%。
 */
public fun Modifier.mochiBounce(trigger: Any?, depth: Float = 0.2f): Modifier = this then BounceElement(trigger, depth)

private class BounceElement(val trigger: Any?, val depth: Float) : ModifierNodeElement<BounceNode>() {
    override fun create(): BounceNode = BounceNode(trigger, depth)

    override fun update(node: BounceNode) {
        node.depth = depth
        node.onTrigger(trigger)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiBounce"
        properties["trigger"] = trigger
    }

    override fun equals(other: Any?): Boolean = other is BounceElement && other.trigger == trigger && other.depth == depth

    override fun hashCode(): Int = trigger.hashCode() * 31 + depth.hashCode()
}

private class BounceNode(private var last: Any?, var depth: Float) :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {
    private val scale = Animatable(1f)
    private var active by mutableStateOf(false)
    private var job: Job? = null

    fun onTrigger(t: Any?) {
        if (t == last) return
        last = t
        if (t == null || t == false || !isAttached || isReduceMotion()) return
        job?.cancel()
        job = coroutineScope.launch {
            active = true
            try {
                // 压下去很快，弹回来带一点过冲
                scale.animateTo(1f - depth, tween(70))
                scale.animateTo(1f, MochiMotionTokens.Bounce)
            } finally {
                scale.snapTo(1f)
                active = false
            }
        }
    }

    override fun onDetach() {
        job?.cancel()
        job = null
        active = false
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        return layout(p.width, p.height) {
            if (!active) {
                p.place(0, 0)
            } else {
                p.placeWithLayer(0, 0) {
                    val s = scale.value
                    scaleX = s
                    scaleY = s
                }
            }
        }
    }
}

/**
 * 按进度从模糊、透明变为清晰，适合跟随滚动出现的标题。进度停在哪里，效果就停在哪里。
 * 由状态控制显示和隐藏时用 [MochiBlurVisibility]。
 *
 * @param visible 返回显示的程度，范围 `0f` 到 `1f`，可以逐帧变化。
 * @param blur 完全隐藏时的模糊半径。
 * @param rise 完全隐藏时向下偏移的距离。
 */
public fun Modifier.mochiBlurReveal(visible: () -> Float, blur: Dp = 4.dp, rise: Dp = 0.dp): Modifier = graphicsLayer {
    val v = visible().coerceIn(0f, 1f)
    mochiBlurAlpha(v, mochiRevealBlur(v, blur))
    translationY = (1f - v) * rise.toPx()
}.mochiBlur { mochiRevealBlur(visible(), blur) }

/** [mochiBlurReveal] 这一刻的模糊半径：几乎看不见（< 2%）时不模糊 */
internal fun mochiRevealBlur(visible: Float, blur: Dp): Dp {
    val v = visible.coerceIn(0f, 1f)
    return if (v < 0.02f) 0.dp else blur * (1f - v)
}

/**
 * 在已有的 `graphicsLayer` 里使用的版本。能用 [Modifier.mochiBlurReveal] 时优先用它，移动和缩放时更流畅。
 * Android 10 和 11 上只改变透明度和位置，没有模糊。
 *
 * @param visible 显示的程度，范围 `0f` 到 `1f`。
 * @param blur 完全隐藏时的模糊半径。
 * @param rise 完全隐藏时向下偏移的距离。
 */
public fun GraphicsLayerScope.mochiBlurReveal(visible: Float, blur: Dp = 4.dp, rise: Dp = 0.dp) {
    val v = visible.coerceIn(0f, 1f)
    alpha = v
    translationY = (1f - v) * rise.toPx()
    renderEffect = if (v < 0.02f || needsGlBlur) null else mochiCachedBlur((1f - v) * blur.toPx())
}
