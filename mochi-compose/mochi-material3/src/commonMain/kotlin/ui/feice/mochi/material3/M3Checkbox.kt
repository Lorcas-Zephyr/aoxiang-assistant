// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.floor
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.material3.parts.G2OutlineCache
import ui.feice.mochi.material3.parts.M3ColorSpring
import ui.feice.mochi.material3.parts.M3EmphasizedAccelerateEasing
import ui.feice.mochi.material3.parts.M3EmphasizedDecelerateEasing
import ui.feice.mochi.material3.parts.M3StandardEasing
import ui.feice.mochi.material3.parts.m3ReduceMotion
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * Material 3 风格的勾选框，用来从一组选项里选任意多个，或确认「不再提示」这类附加选项。
 * 需要 Material 3 的外观与动效时使用；不需要 M3 几何与动效时用 [MochiCheckbox]。
 * 只能选一个时用 [MochiRadioButton]，需要「部分选中」时用 [M3TriStateCheckbox]。
 *
 * 勾选状态由调用方保存。点击时调用 [onCheckedChange]，把新值写回 [checked] 后盒子才会填上颜色。
 * 切换时框体先压扁再回弹（不超出原尺寸），对勾从一半大小描画进入、以回弹弹簧到位；取消时先轻微回顶再加速缩出。
 * 旁边有文字时让整行可点：外层处理点击，这里的 [onCheckedChange] 传 `null`。
 *
 * ```kotlin
 * var dontAskAgain by rememberSaveable { mutableStateOf(false) }
 * M3Checkbox(checked = dontAskAgain, onCheckedChange = { dontAskAgain = it })
 * ```
 *
 * @param checked 当前是否选中。
 * @param onCheckedChange 用户点击时调用，参数是新值。传 `null` 时只显示状态，点击交给外层处理。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param colors 各状态下的配色。
 */
@Composable
public fun M3Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3CheckboxColors = M3CheckboxDefaults.colors(),
) {
    M3CheckboxImpl(
        state = ToggleableState(checked),
        onClick = if (onCheckedChange != null) ({ onCheckedChange(!checked) }) else null,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
    )
}

/**
 * Material 3 风格的三态勾选框，可以表示「部分选中」，用于全选一组选项。每一项自己使用 [M3Checkbox]。
 * 需要 Material 3 的外观与动效时使用；不需要 M3 几何与动效时用 [MochiCheckbox]。
 *
 * 状态由调用方根据下面的选项计算并保存。点击时调用 [onClick]，由调用方决定改成全选还是清空。
 * 对勾与居中横线之间以回弹弹簧形变，框体同样压扁回弹，标记整体以模糊过渡进出。
 * 放在列表行尾时让整行可点：给行传 `onClick`、`toggleableState` 和 `role = Role.Checkbox`，这里的 [onClick] 传 `null`。
 *
 * ```kotlin
 * val state = when (selected) {
 *     0 -> ToggleableState.Off
 *     total -> ToggleableState.On
 *     else -> ToggleableState.Indeterminate
 * }
 * M3TriStateCheckbox(state = state, onClick = { onSelectAll(state != ToggleableState.On) })
 * ```
 *
 * @param state 全选、部分选中或未选中。
 * @param onClick 点击时调用。传 `null` 时只显示状态，点击交给外层处理。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param colors 各状态下的配色。
 */
@Composable
public fun M3TriStateCheckbox(
    state: ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3CheckboxColors = M3CheckboxDefaults.colors(),
) {
    M3CheckboxImpl(state = state, onClick = onClick, modifier = modifier, enabled = enabled, colors = colors)
}

@Composable
private fun M3CheckboxImpl(
    state: ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3CheckboxColors = M3CheckboxDefaults.colors(),
) {
    val reduce = m3ReduceMotion()
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val currentOnClick by rememberUpdatedState(onClick)
    val interactionSource = remember { MutableInteractionSource() }
    val motion = remember { CheckMotion(state) }
    LaunchedEffect(state) {
        val from = motion.state
        if (from == state) return@LaunchedEffect
        motion.state = state
        if (reduce) {
            motion.trim.snapTo(if (state == ToggleableState.Off) 0f else 1f)
            motion.scale.snapTo(1f)
            motion.boxScale.snapTo(1f)
            motion.gravitation.snapTo(if (state == ToggleableState.Indeterminate) 1f else 0f)
            return@LaunchedEffect
        }
        // 框体果冻：任何状态变化都先压扁再冲回原尺寸，从不放大
        launch {
            motion.boxScale.snapTo(BoxSquashScale)
            motion.boxScale.animateTo(1f, MochiMotionTokens.Bounce)
        }
        when (state) {
            ToggleableState.Off -> {
                // 先轻微回顶再加速缩出，缩出结束后重置笔形供下一次从头描画
                motion.scale.animateTo(AnticipationScale, tween(AnticipationMillis, easing = M3StandardEasing))
                motion.scale.animateTo(ExitScale, tween(CheckOutMillis, easing = M3EmphasizedAccelerateEasing))
                motion.trim.snapTo(0f)
            }

            ToggleableState.On, ToggleableState.Indeterminate -> {
                val target = if (state == ToggleableState.Indeterminate) 1f else 0f
                if (from == ToggleableState.Off) {
                    // 从一半大小描画进入；对勾顶点只占盒宽一半，回弹过冲也不出盒界
                    motion.scale.snapTo(EnterScale)
                    launch { motion.trim.animateTo(1f, tween(CheckDrawInMillis, easing = M3EmphasizedDecelerateEasing)) }
                    launch { motion.scale.animateTo(1f, MochiMotionTokens.Bounce) }
                    motion.gravitation.snapTo(target)
                } else {
                    launch { motion.gravitation.animateTo(target, MochiMotionTokens.Bounce) }
                    // 上一次的描画和放大可能还没播完就被这次切换取消，从当前进度继续补完，否则标记会停在半截
                    if (motion.trim.value < 1f) {
                        launch { motion.trim.animateTo(1f, tween(CheckDrawInMillis, easing = M3EmphasizedDecelerateEasing)) }
                    }
                    if (motion.scale.value != 1f) {
                        launch { motion.scale.animateTo(1f, MochiMotionTokens.Bounce) }
                    }
                }
            }
        }
    }

    // 盒与描边颜色：启用态随状态用 Mochi 弹簧过渡，禁用与减弱动态时直接到位
    val boxTarget = colors.box(enabled, state)
    val borderTarget = colors.border(enabled, state)
    val checkTarget = colors.check(enabled, state)
    val boxColor by if (enabled &&
        !reduce
    ) {
        animateColorAsState(boxTarget, M3ColorSpring, label = "box")
    } else {
        rememberUpdatedState(boxTarget)
    }
    val borderColor by if (enabled && !reduce) {
        animateColorAsState(
            borderTarget,
            M3ColorSpring,
            label = "border",
        )
    } else {
        rememberUpdatedState(borderTarget)
    }
    val checkColor by if (enabled &&
        !reduce
    ) {
        animateColorAsState(checkTarget, M3ColorSpring, label = "check")
    } else {
        rememberUpdatedState(checkTarget)
    }

    val interactive = onClick != null
    val input = if (!interactive) {
        Modifier.semantics {
            role = Role.Checkbox
            toggleableState = state
            if (!enabled) disabled()
        }
    } else {
        Modifier
            .sizeIn(minWidth = M3CheckboxDefaults.TouchSize, minHeight = M3CheckboxDefaults.TouchSize)
            .mochiFocusRing(MochiCapsule, inset = 4.dp)
            .triStateToggleable(
                state = state,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = mochiPressIndication(MochiCapsule),
            ) {
                currentHaptics.confirm()
                currentOnClick?.invoke()
            }
    }

    // 内嵌的 Mochi 效果（对勾模糊过渡、按压反馈等）与组件本体读同一个减弱值
    CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
        Box(modifier.then(input), contentAlignment = Alignment.Center) {
            Spacer(
                Modifier
                    .graphicsLayer {
                        // 只压扁不放大，盒子任何时刻都不超出原有边界
                        val s = motion.boxScale.value.coerceAtMost(1f)
                        scaleX = s
                        scaleY = s
                    }
                    .size(M3CheckboxDefaults.Size)
                    .drawCheckboxBox(boxColor, borderColor),
            )
            // 对勾 / 横线以模糊过渡进出；对勾几何只占盒子中间一半，弹簧过冲也不出盒界
            MochiBlurVisibility(visible = state != ToggleableState.Off, transition = MochiBlurTransitions.Subtle) {
                Spacer(
                    Modifier
                        .size(M3CheckboxDefaults.Size)
                        .drawCheckMark(motion.trim, motion.scale, motion.gravitation, checkColor),
                )
            }
        }
    }
}

/** 对勾描画、缩放、横线形变与框体果冻的四路进度，[state] 记录上一次驱动动画的状态。 */
private class CheckMotion(state: ToggleableState) {
    var state: ToggleableState = state
    val boxScale = Animatable(1f)
    val trim = Animatable(if (state == ToggleableState.Off) 0f else 1f)
    val scale = Animatable(1f)
    val gravitation = Animatable(if (state == ToggleableState.Indeterminate) 1f else 0f)
}

/** 18dp G2 圆角盒与描边。 */
private fun Modifier.drawCheckboxBox(boxColor: Color, borderColor: Color): Modifier = drawWithCache {
    val strokePx = floor(M3CheckboxDefaults.StrokeWidth.toPx())
    val cornerPx = M3CheckboxDefaults.CornerRadius.toPx()
    val boxCache = G2OutlineCache()
    val borderCache = G2OutlineCache()
    onDrawBehind {
        val side = size.minDimension
        if (boxColor == borderColor) {
            if (boxColor.alpha > 0f) drawOutline(boxCache.get(side, side, cornerPx), boxColor)
        } else {
            if (boxColor.alpha > 0f) {
                val inner = side - strokePx * 2f
                translate(strokePx, strokePx) {
                    drawOutline(boxCache.get(inner, inner, (cornerPx - strokePx).coerceAtLeast(0f)), boxColor)
                }
            }
            if (borderColor.alpha > 0f) {
                val half = strokePx / 2f
                val outer = side - strokePx
                translate(half, half) {
                    drawOutline(
                        borderCache.get(outer, outer, (cornerPx - half).coerceAtLeast(0f)),
                        borderColor,
                        style = Stroke(strokePx),
                    )
                }
            }
        }
    }
}

/** 对勾描画：按 [trim] 截出路径前缀，整体按 [scale] 缩放；顶点在部分选中时向中线收拢成横线。 */
private fun Modifier.drawCheckMark(
    trim: Animatable<Float, AnimationVector1D>,
    scaleAnim: Animatable<Float, AnimationVector1D>,
    gravitation: Animatable<Float, AnimationVector1D>,
    checkColor: Color,
): Modifier = drawWithCache {
    val strokePx = floor(M3CheckboxDefaults.StrokeWidth.toPx())
    val fullCheck = Path()
    val measure = PathMeasure()
    val segment = Path()
    onDrawBehind {
        val t = trim.value
        if (t <= 0f) return@onDrawBehind
        val side = size.minDimension
        val g = gravitation.value
        // 顶点：(0.25, 0.5) → (0.4, 0.65) → (0.75, 0.3)；部分选中时向中线收拢
        fullCheck.rewind()
        fullCheck.moveTo(side * 0.25f, side * 0.5f)
        fullCheck.lineTo(side * lerp(0.4f, 0.5f, g), side * lerp(0.65f, 0.5f, g))
        fullCheck.lineTo(side * 0.75f, side * lerp(0.3f, 0.5f, g))
        measure.setPath(fullCheck, false)
        segment.rewind()
        measure.getSegment(0f, measure.length * t, segment, true)
        // 缩放以盒中心为轴；顶点只占盒宽一半，过冲仍留在盒内
        scale(scaleAnim.value.coerceAtLeast(0f), scaleAnim.value.coerceAtLeast(0f), pivot = size.center) {
            drawPath(segment, checkColor, style = Stroke(strokePx, cap = StrokeCap.Square))
        }
    }
}

/** 框体果冻压扁到的比例。 */
private const val BoxSquashScale = 0.85f

/** 对勾进入时的起始比例。 */
private const val EnterScale = 0.5f

/** 对勾退出前先回顶到的比例。 */
private const val AnticipationScale = 1.06f

/** 回顶的时长。 */
private const val AnticipationMillis = 60

/** 对勾退出时缩小到的比例。 */
private const val ExitScale = 0.6f

/** 对勾退出的缩小时长。 */
private const val CheckOutMillis = 150

/** 对勾进入的描画时长。 */
private const val CheckDrawInMillis = 250
