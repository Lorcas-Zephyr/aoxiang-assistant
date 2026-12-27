// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 让位的方向：在一行里撑开宽度，还是在一列里撑开高度。 */
public enum class MochiRoomAxis {
    Horizontal,
    Vertical,
}

/** 移位、让位和滚动换字共用的曲线。三者一起出现时步调一致。 */
public object MochiDisplacementDefaults {
    /** 元素移动到新位置的默认动画，到达时略微回弹。 */
    public val ShiftSpec: FiniteAnimationSpec<Offset> = spring(ShiftDamping, ShiftStiffness, Offset(0.5f, 0.5f))

    /** 撑开和收回空间的默认动画。 */
    public val RoomSpec: FiniteAnimationSpec<Float> = MochiMotionTokens.Control
}

/**
 * 元素位置改变时，从旧位置滑到新位置。适合标签换行、删除前面的项目或调整顺序。
 *
 * 加在每个子项上，并用 `key` 标识子项。第一次出现时没有动画。懒加载列表使用自带的 `Modifier.animateItem()`。
 *
 * @param enabled 是否启用动画。
 * @param animationSpec 移动使用的动画。
 */
public fun Modifier.mochiShift(
    enabled: Boolean = true,
    animationSpec: AnimationSpec<Offset> = MochiDisplacementDefaults.ShiftSpec,
): Modifier = this then ShiftElement(enabled, animationSpec)

private data class ShiftElement(val enabled: Boolean, val spec: AnimationSpec<Offset>) : ModifierNodeElement<ShiftNode>() {
    override fun create(): ShiftNode = ShiftNode(enabled, spec)

    override fun update(node: ShiftNode) {
        node.enabled = enabled
        node.spec = spec
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiShift"
        properties["enabled"] = enabled
    }
}

private class ShiftNode(var enabled: Boolean, var spec: AnimationSpec<Offset>) :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {
    private val offset = Animatable<Offset, AnimationVector2D>(Offset.Zero, Offset.VectorConverter)
    private var last: Offset? = null
    private var job: Job? = null

    override fun onDetach() {
        job?.cancel()
        job = null
        last = null
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val jump = ShiftThreshold.toPx()
        return layout(placeable.width, placeable.height) {
            val now = if (isLookingAhead) null else coordinates?.positionInParent()
            if (now != null) {
                val before = last
                last = now
                if (before != null && (before - now).getDistance() > jump) {
                    if (enabled && !isReduceMotion()) glideFrom(before - now) else stop()
                }
            }
            val shift = offset.value
            placeable.place(shift.x.roundToInt(), shift.y.roundToInt())
        }
    }

    /** 从此刻看到的位置接着走，动画途中再次换位也不跳。 */
    private fun glideFrom(delta: Offset) {
        val start = offset.value + delta
        val velocity = offset.velocity
        job?.cancel()
        job = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            offset.snapTo(start)
            offset.animateTo(Offset.Zero, spec, initialVelocity = velocity)
        }
    }

    private fun stop() {
        job?.cancel()
        job = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(Offset.Zero) }
    }
}

/**
 * 显示内容时先把旁边的内容推开，隐藏时再合拢。适合一排按钮或标签里增减一项。
 * 希望使用模糊过渡时用 [MochiBlurVisibility]。
 *
 * 与旁边内容的间距写在 [content] 里，例如 `Modifier.padding(start = 8.dp)`，否则隐藏后会留下空隙。
 *
 * @param visible 是否显示。
 * @param axis 撑开的方向。放在 `Row` 里用横向，放在 `Column` 里用竖向。
 * @param animationSpec 撑开和收回空间的动画。
 * @param content 要显示或隐藏的内容。
 */
@Composable
public fun MochiRoomVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    axis: MochiRoomAxis = MochiRoomAxis.Horizontal,
    animationSpec: FiniteAnimationSpec<Float> = MochiDisplacementDefaults.RoomSpec,
    content: @Composable () -> Unit,
) {
    val reduce = mochiReduceMotion()
    val room = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible, reduce) {
        val target = if (visible) 1f else 0f
        if (room.value != target || room.isRunning) room.animateTo(target, if (reduce) snap() else animationSpec)
    }
    val present by remember { derivedStateOf { room.value > 0.001f } }
    val moving by remember { derivedStateOf { room.value < 0.999f } }
    if (!visible && !present) return
    Box(
        modifier
            .then(if (moving) Modifier.clipToBounds() else Modifier)
            .layout { measurable, constraints ->
                val horizontal = axis == MochiRoomAxis.Horizontal
                // 按自然大小测量。空间还没撑开时不能把文字挤到换行
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val open = room.value.coerceAtLeast(0f)
                val width = if (horizontal) (placeable.width * open).roundToInt() else placeable.width
                val height = if (horizontal) placeable.height else (placeable.height * open).roundToInt()
                layout(width, height) { placeable.placeRelative(0, 0) }
            }
            .graphicsLayer {
                val entered = smoothstep(EnterFrom, 1f, room.value)
                alpha = entered
                val scale = lerp(EnterScale, 1f, entered)
                scaleX = scale
                scaleY = scale
            },
    ) { content() }
}

/**
 * 文字变化时，旧文字向上滚出，新文字从下方进入。适合有前后顺序的内容，例如切换日期或上一步、下一步。
 * 没有顺序的替换用 [MochiBlurText]，数字用 [MochiCounterText]。
 *
 * @param text 当前文字。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param forward 是否为前进。为 `false` 时滚动方向相反。
 */
@Composable
public fun MochiRollText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    forward: Boolean = true,
) {
    if (mochiReduceMotion()) {
        Text(text, modifier, color = color, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = {
            val sign = if (forward) 1 else -1
            (slideInVertically(RollSpec) { it * sign } + fadeIn(MochiMotionTokens.Fade))
                .togetherWith(slideOutVertically(RollSpec) { -it * sign } + fadeOut(MochiMotionTokens.FadeOut))
                .using(SizeTransform(clip = true) { _, _ -> RollSizeSpec })
        },
        label = "mochiRollText",
    ) {
        Text(it, color = color, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

// 与 MochiMotionTokens.Control 相同：response 0.34s，阻尼比 0.86
private const val ShiftDamping = 0.86f
private const val ShiftStiffness = 341.5f

/** 一次挪动超过这么多才算换位置；更小的是旁边元素逐帧变宽推过来的 */
private val ShiftThreshold = 12.dp

private const val EnterFrom = 0.35f
private const val EnterScale = 0.86f

private val RollSpec = spring(1f, ShiftStiffness, IntOffset(1, 1))
private val RollSizeSpec = spring(1f, ShiftStiffness, IntSize(1, 1))
