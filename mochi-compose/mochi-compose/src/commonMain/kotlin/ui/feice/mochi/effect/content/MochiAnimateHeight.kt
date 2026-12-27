// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.effect.glass.LocalGlassMotion
import ui.feice.mochi.utils.SystemClock

/**
 * 内容高度变化时平滑改变大小，例如展开说明文字。第一次显示时没有动画，宽度变化不受影响。
 *
 * 背景写在它前面，内边距和固定高度写在它后面。内容自己已经有高度动画时，把 [enabled] 设为 `false`，避免两个动画叠加。
 *
 * @param shape 动画过程中裁切内容的形状，应与背景形状相同。
 * @param enabled 是否启用动画。
 * @param animationSpec 使用的动画。
 */
public fun Modifier.mochiAnimateHeight(
    shape: Shape = RectangleShape,
    enabled: Boolean = true,
    animationSpec: AnimationSpec<Float> = DefaultHeightSpring,
): Modifier = this then AnimateHeightElement(shape, enabled, animationSpec)

internal fun Modifier.mochiTrackAnimatedHeight(shape: Shape, onMotionChanged: (Boolean) -> Unit): Modifier =
    this then AnimateHeightElement(shape, true, DefaultHeightSpring, onMotionChanged)

private val DefaultHeightSpring = MochiMotionTokens.Settle.forPixels()

private data class AnimateHeightElement(
    val shape: Shape,
    val enabled: Boolean,
    val spec: AnimationSpec<Float>,
    val onMotionChanged: ((Boolean) -> Unit)? = null,
) : ModifierNodeElement<AnimateHeightNode>() {
    override fun create(): AnimateHeightNode = AnimateHeightNode(shape, enabled, spec, onMotionChanged)

    override fun update(node: AnimateHeightNode) {
        node.shape = shape
        node.enabled = enabled
        node.spec = spec
        node.onMotionChanged = onMotionChanged
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiAnimateHeight"
        properties["enabled"] = enabled
        properties["shape"] = shape
    }
}

private class AnimateHeightNode(
    var shape: Shape,
    var enabled: Boolean,
    var spec: AnimationSpec<Float>,
    var onMotionChanged: ((Boolean) -> Unit)?,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {
    private var animation: Animatable<Float, AnimationVector1D>? = null
    private var target = -1
    private var job: Job? = null

    // 第一次测量的时间和宽度：刚出现那几帧里的高度变化（文字度量第二帧才定、转场里页面刚排好）不是内容变了，不做动画
    private var bornAt = -1L
    private var lastWidth = -1
    private var cachedClipShape: HeightClipShape? = null

    override fun onDetach() {
        job?.cancel()
        job = null
        animation = null
        target = -1
        bornAt = -1L
        lastWidth = -1
        cachedClipShape = null
        onMotionChanged?.invoke(false)
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        if (isLookingAhead) return layout(p.width, p.height) { p.place(0, 0) }
        var a = animation
        val now = SystemClock.uptimeMillis()
        if (bornAt < 0L) bornAt = now
        // 刚出现 SettleMs 以内、宽度变了（重新排版，不是内容变）、页面转场期间、或减弱动态效果时直接跳到新高度
        val settling = now - bornAt < SettleMs ||
            (lastWidth >= 0 && lastWidth != p.width) ||
            currentValueOf(LocalGlassMotion).active ||
            isReduceMotion()
        lastWidth = p.width
        if (a == null || !enabled || (settling && (target != p.height || job?.isActive == true))) {
            if (a == null || target != p.height || job?.isActive == true) {
                job?.cancel()
                job = null
                a = Animatable(p.height.toFloat())
                animation = a
            }
            target = p.height
        } else if (target != p.height) {
            val initialVelocity = a.velocity
            target = p.height
            job?.cancel()
            job = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                a.animateTo(p.height.toFloat(), spec, initialVelocity = initialVelocity)
            }
        }
        val height = constraints.constrainHeight(a.value.roundToInt().coerceAtLeast(0))
        val resizing = enabled && (a.isRunning || abs(a.value - target) > 0.5f)
        onMotionChanged?.invoke(resizing)
        return layout(p.width, height) {
            if (!resizing) {
                // 静止态不挂载硬件图层，按压和高光不会被硬边截住，长列表每张卡片零图层开销
                p.place(0, 0)
            } else {
                val h = height.toFloat()
                // 高度动画全程保持原始 G2 平滑连续圆角裁切，不再中途降级为普通圆弧 RoundedCornerShape
                val surface = this@AnimateHeightNode.shape
                val clipShape = cachedClipShape?.takeIf { it.surface == surface && it.height == h }
                    ?: HeightClipShape(surface, h).also { cachedClipShape = it }
                p.placeWithLayer(0, 0) {
                    clip = true
                    this.shape = clipShape
                }
            }
        }
    }
}

/** 出现后这么久以内的高度变化直接跳过去，不做动画 */
private const val SettleMs = 500L

private data class HeightClipShape(val surface: Shape, val height: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        surface.createOutline(Size(size.width, height), layoutDirection, density)
}

/** 把进度用的弹簧（阈值 0.0005）换成按像素的阈值，高度动画不在看不出变化的尾巴上多跑几十帧 */
internal fun AnimationSpec<Float>.forPixels(): AnimationSpec<Float> =
    if (this is SpringSpec<Float>) spring(dampingRatio, stiffness, visibilityThreshold = 0.5f) else this
