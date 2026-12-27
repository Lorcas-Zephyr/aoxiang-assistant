// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiAxisBlur
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.material3.parts.G2OutlineCache
import ui.feice.mochi.material3.parts.m3ReduceMotion
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * Material 3 风格的开关，用来打开或关闭一项设置并立即生效。需要 Material 3 的外观与动效时使用；
 * 不需要 M3 几何与形变时用 [MochiSwitch]。提交后才生效的多选用 [M3Checkbox]。
 *
 * 开关状态由调用方保存。点击或按住拇指横向拖动都会调用 [onCheckedChange]，把新值写回 [checked] 后开关才停在新位置。
 * 拖动时拇指实时跟手，松手按越过中点或甩动方向结算到一侧。切换时拇指加速滑过去，冲过终点时把轨道也往外带一点，再一起弹回。
 * 拖到头继续往外拖时，整个开关也跟着被拉过去，越远越拉不动。
 * 按住期间拇指变大，手指处发亮。
 * 系统关闭动画时，位移、形变与按压直接到位。
 *
 * ```kotlin
 * var wifi by rememberSaveable { mutableStateOf(true) }
 * M3Switch(checked = wifi, onCheckedChange = { wifi = it })
 * ```
 *
 * @param checked 当前是否打开。
 * @param onCheckedChange 用户切换时调用，参数是新值。传 `null` 时只显示状态，点击交给外层处理。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param colors 各状态下的配色。
 * @param hapticProfile 切换时的震动方式。
 */
@Composable
public fun M3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3SwitchColors = M3SwitchDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    M3Switch(checked, onCheckedChange, modifier, enabled, colors, hapticProfile, null)
}

/**
 * Material 3 风格的开关，拇指里可以带一枚图标（通常是选中侧的打勾）。
 * 不需要 M3 几何与形变时用 [MochiSwitch]。
 *
 * 开关状态由调用方保存。[thumbContent] 只在选中侧显示，随选中以模糊过渡进出；拇指大小与无图标时一致（未选中 16dp、选中 24dp）。
 * 拖动切换与按压反馈与无图标重载一致。
 *
 * ```kotlin
 * var wifi by rememberSaveable { mutableStateOf(true) }
 * M3Switch(checked = wifi, onCheckedChange = { wifi = it }) {
 *     MochiLucideIcon("check", size = M3SwitchDefaults.IconSize, contentDescription = null)
 * }
 * ```
 *
 * @param checked 当前是否打开。
 * @param onCheckedChange 用户切换时调用，参数是新值。传 `null` 时只显示状态，点击交给外层处理。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param colors 各状态下的配色。
 * @param hapticProfile 切换时的震动方式。
 * @param thumbContent 拇指中心的内容，应为单色，边长取 [M3SwitchDefaults.IconSize]。传 `null` 时拇指无图标。
 */
@Composable
public fun M3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3SwitchColors = M3SwitchDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
    thumbContent: (@Composable () -> Unit)?,
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = m3ReduceMotion()
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics(hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)

    val interactionSource = remember { MutableInteractionSource() }
    // 位移带回弹，中途反向从当前速度衔接；拖动时改用 snapTo 跟手
    val position = remember { MochiSpringState(if (checked) 1f else 0f) }
    // 按压：拇指变大的程度
    val press = remember { MochiSpringState(0f) }
    val glow = rememberMochiGlowState()
    // 手指按住（含拖动全程）；键盘按住由 interactionSource 提供
    var held by remember { mutableStateOf(false) }
    val keyboardPressed by interactionSource.collectIsPressedAsState()
    val pressed = held || keyboardPressed
    val currentHeld by rememberUpdatedState(held)
    val currentReduce by rememberUpdatedState(reduce)

    // 运动模糊速度源：绘制位置的帧间速度（拖动 / 点击 / 甩动一致生效，拇指停住即归零）
    val thumbSpeedPx = remember { mutableFloatStateOf(0f) }
    // 整个开关的软弹拉伸：被拇指带出去时拉长，回来后再软软晃一下才停
    val jelly = remember { mutableFloatStateOf(0f) }
    // 几何（像素）常数：52×32 轨道，拇指中心在 16 / 36 两处
    val geom = remember(density) { SwitchGeometry(density) }
    LaunchedEffect(reduce, geom) {
        thumbSpeedPx.floatValue = 0f
        jelly.floatValue = 0f
        if (reduce) return@LaunchedEffect
        val wobble = MochiFollowSpring(JellyResponse, JellyDamping)
        // 只在拇指活动或余晃没停时逐帧计算，静止时没有帧回调
        while (true) {
            snapshotFlow { position.isRunning || held }.first { it }
            var lastP = position.value
            var lastT = withFrameNanos { it }
            wobble.snapTo(Offset(jelly.floatValue, 0f))
            while (true) {
                val now = withFrameNanos { it }
                val p = position.value
                val dt = ((now - lastT) / 1e9f).coerceIn(1e-4f, 0.05f)
                val inst = abs(p - lastP) * geom.travel / dt
                // 平滑升得快降得更快，与滚动速度模糊同一手感
                val prev = thumbSpeedPx.floatValue
                val tau = if (inst >= prev) BlurSpeedTauUp else BlurSpeedTauDown
                thumbSpeedPx.floatValue = prev + (inst - prev) * (1f - exp(-dt / tau))
                lastP = p
                lastT = now
                val target = geom.stretchFor(p)
                jelly.floatValue = wobble.step(Offset(target, 0f), dt).x
                val settled = target == 0f && abs(jelly.floatValue) < 5e-4f && abs(wobble.velocity.x) < 5e-3f
                if (settled && !position.isRunning && !held) break
            }
            thumbSpeedPx.floatValue = 0f
            jelly.floatValue = 0f
        }
    }

    LaunchedEffect(checked, reduce) {
        val target = if (checked) 1f else 0f
        if (reduce) {
            position.snapTo(target)
        } else if (position.targetValue != target) {
            // 拖动松手的结算动画已带甩动速度出发，目标一致时不再重新驱动
            position.animateTo(target, SlideSpring)
        }
    }
    LaunchedEffect(pressed, reduce) {
        val target = if (pressed) 1f else 0f
        if (reduce) press.snapTo(target) else press.animateTo(target, MochiMotionTokens.Settle)
    }

    val interactive = onCheckedChange != null
    val input = if (!interactive) {
        Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
            if (!enabled) disabled()
        }
    } else {
        Modifier
            .sizeIn(minWidth = M3SwitchDefaults.TrackWidth, minHeight = M3SwitchDefaults.TouchHeight)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
            ) {
                currentHaptics.confirm()
                currentOnChange?.invoke(it)
            }
            .then(
                if (enabled) {
                    Modifier.m3ThumbDrag(
                        rtl = rtl,
                        geom = geom,
                        position = position,
                        scope = scope,
                        haptics = { currentHaptics },
                        checked = { currentChecked },
                        held = { currentHeld },
                        reduce = { currentReduce },
                        onHeldChange = { held = it },
                        onToggle = { target ->
                            currentHaptics.confirm()
                            currentOnChange?.invoke(target)
                        },
                    )
                } else {
                    Modifier
                },
            )
    }

    // 拇指滑动的快慢，0 为静止或低速，1 为最快。拉长和运动模糊都由它决定，所以与滑动同时开始、同时停下
    val slideRate: () -> Float = remember(density) {
        {
            val speed = with(density) { thumbSpeedPx.floatValue.toDp() }
            val t = ((speed - SlideRateMinSpeed) / (SlideRateFullSpeed - SlideRateMinSpeed)).coerceIn(0f, 1f)
            t * t * (3f - 2f * t)
        }
    }
    val blurRadiusX: () -> Dp = remember(slideRate) { { ThumbBlurMax * slideRate() } }

    // 内嵌的 Mochi 效果（图标模糊过渡、按压反馈等）与组件本体读同一个减弱值
    CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
        Box(modifier.then(input), contentAlignment = Alignment.Center) {
            val trackCache = remember { G2OutlineCache() }
            val borderCache = remember { G2OutlineCache() }
            val thumbCache = remember { G2OutlineCache() }
            Box(
                Modifier
                    .size(M3SwitchDefaults.TrackWidth, M3SwitchDefaults.TrackHeight)
                    // 轨道、拇指和高光是同一块软的东西，一起移动和拉长，边距始终同心
                    .graphicsLayer {
                        val rect = geom.track(position.value, jelly.floatValue, rtl)
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = rect.left
                        translationY = rect.top
                        scaleX = rect.width / geom.trackWidth
                        scaleY = rect.height / geom.trackHeight
                    }
                    .then(if (interactive) Modifier.mochiFocusRing(MochiCapsule, inset = (-2).dp) else Modifier)
                    .drawBehind {
                        // 轨道与描边不参与运动模糊，边缘始终清晰
                        val p = colorProgress(position.value)
                        val trackColor = if (enabled) lerp(colors.uncheckedTrack, colors.checkedTrack, p) else colors.track(false, checked)
                        val borderColor = if (enabled) colors.uncheckedBorder else colors.border(false, checked)
                        val borderAlpha = if (enabled) 1f - p else 1f
                        drawOutline(trackCache.capsule(size.width, size.height), trackColor)
                        if (borderAlpha > 0f && borderColor.alpha > 0f) {
                            // 描边收进轨道边界：内缩半个线宽后沿线居中描画，外缘与轨道对齐
                            translate(geom.outline / 2f, geom.outline / 2f) {
                                drawOutline(
                                    borderCache.capsule(size.width - geom.outline, size.height - geom.outline),
                                    borderColor,
                                    alpha = borderAlpha * borderColor.alpha,
                                    style = Stroke(geom.outline),
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                // 只有拇指参与横向运动模糊，overflow 让出模糊半径
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .mochiAxisBlur(overflow = ThumbBlurMax, radiusX = blurRadiusX, radiusY = { 0.dp })
                        .drawBehind {
                            val p = position.value.coerceIn(0f, 1f)
                            val k = press.value.coerceIn(0f, 1f)
                            // 颜色随拇指位置逐帧插值；禁用时不走动画，直接取禁用配色
                            val thumbColor = if (enabled) {
                                lerp(colors.uncheckedThumb, colors.checkedThumb, colorProgress(position.value))
                            } else {
                                colors.thumb(false, checked)
                            }
                            val cx = geom.thumbCenter(position.value, rtl)
                            // 大小跟着位置走，拉长跟着速度走：停在两端时总是正圆
                            val diameter = lerp(
                                lerp(geom.uncheckedThumb, geom.checkedThumb, p),
                                lerp(geom.uncheckedPressedThumb, geom.pressedThumb, p),
                                k,
                            )
                            val stretch = ThumbStretch * slideRate()
                            val w = diameter * (1f + stretch)
                            val h = diameter * jellyCrossScale(stretch)
                            translate(cx - w / 2f, (size.height - h) / 2f) {
                                drawOutline(thumbCache.capsule(w, h), thumbColor)
                            }
                        },
                )
                if (thumbContent != null) {
                    Box(
                        Modifier
                            .graphicsLayer {
                                val p = colorProgress(position.value)
                                val cx = geom.thumbCenter(position.value, rtl)
                                // CenterStart 在 RTL 下把盒子排在轨道右缘，偏移要减去这个起点
                                val origin = if (rtl) geom.trackWidth - geom.thumbBox else 0f
                                translationX = cx - geom.thumbBox / 2f - origin
                                val iconColor = if (enabled) {
                                    lerp(colors.uncheckedIcon, colors.checkedIcon, p)
                                } else {
                                    colors.icon(false, checked)
                                }
                                colorFilter = ColorFilter.tint(iconColor)
                            }
                            .size(M3SwitchDefaults.CheckedThumbSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurVisibility(visible = checked, transition = MochiBlurTransitions.Subtle) {
                            thumbContent()
                        }
                    }
                }
                if (interactive && enabled) {
                    // 盖在轨道和拇指上面一起照亮，光只裁在轨道外形上，拇指边缘不会出现接缝
                    Spacer(Modifier.fillMaxSize().mochiPressGlow(glow, MochiCapsule))
                }
            }
        }
    }
}

/** 按住拇指横向拖动的手势：跟手、过半或甩动方向结算；纵向越过阈值或事件被抢时交还外层。 */
private fun Modifier.m3ThumbDrag(
    rtl: Boolean,
    geom: SwitchGeometry,
    position: MochiSpringState,
    scope: CoroutineScope,
    haptics: () -> MochiHaptics,
    checked: () -> Boolean,
    held: () -> Boolean,
    reduce: () -> Boolean,
    onHeldChange: (Boolean) -> Unit,
    onToggle: (Boolean) -> Unit,
): Modifier = pointerInput(rtl, geom) {
    val dirSign = if (rtl) -1f else 1f
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed) return@awaitEachGesture
        onHeldChange(true)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        val slop = viewConfiguration.touchSlop
        var dx = 0f
        var dy = 0f
        var dragged = false
        var canceled = false
        var released = false
        var dragBase = position.value
        var side = dragBase > 0.5f
        // 最后一次跟手位置，松手结算读它（snapTo 是异步投递的）
        var dragTarget = dragBase
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) {
                    canceled = true
                    break
                }
                if (!change.pressed) {
                    // 抬起：已在拖动则消费并结算；从未拖动则原样留给点击，避免一次手势触发两次
                    if (dragged) {
                        change.consume()
                        released = true
                    }
                    break
                }
                val delta = change.positionChange()
                dx += delta.x * dirSign
                dy += delta.y
                tracker.addPosition(change.uptimeMillis, change.position)
                if (!dragged) {
                    // 纵向意图明确时不拦截，让滚动容器接管
                    if (abs(dy) > slop && abs(dy) > abs(dx)) {
                        canceled = true
                        break
                    }
                    if (abs(dx) > slop) {
                        dx -= sign(dx) * slop
                        dragged = true
                        // 以拖动起点处的实际位置为基准，避免未播完的动画把拇指拽回按下时刻
                        dragBase = position.value
                        dragTarget = dragBase
                        side = dragBase > 0.5f
                    }
                }
                if (dragged) {
                    // 消耗事件后 toggleable 自动放弃本次点击；拇指逐事件跟手
                    change.consume()
                    val raw = dragBase + dx / geom.travel
                    val target = if (reduce()) raw.coerceIn(0f, 1f) else geom.dragProgress(raw)
                    dragTarget = target
                    // 手势作用域不能调用挂起函数，跟手位移投递给弹簧队列
                    scope.launch { position.snapTo(target) }
                    val now = target > 0.5f
                    if (now != side) {
                        side = now
                        haptics().tick()
                    }
                }
            }
        } finally {
            onHeldChange(false)
        }
        when {
            released && !canceled -> {
                // 甩动初速限幅，高速甩动不会一帧瞬移到位
                val velocityPx = tracker.calculateVelocity().x * dirSign
                val speed = (velocityPx / geom.travel).coerceIn(-FlingMaxVelocity, FlingMaxVelocity)
                // 已经拖出两端时拇指本来就比手指慢，松手的速度同样要打折
                val velocity = if (dragTarget in 0f..1f) speed else speed * PulledVelocityScale
                val target = when {
                    velocityPx > geom.flingVelocity -> true
                    velocityPx < -geom.flingVelocity -> false
                    else -> dragTarget > 0.5f
                }
                if (target != checked()) onToggle(target)
                // 甩动速度交给弹簧，松手后顺势冲到一侧；减弱动态效果时直接到位
                scope.launch {
                    if (reduce()) {
                        position.snapTo(if (target) 1f else 0f)
                    } else {
                        position.animateTo(if (target) 1f else 0f, SlideSpring, initialVelocity = velocity)
                    }
                }
                // 乐观结算：几帧内回调没被写回说明被否决，弹回原侧；期间再次按住则取消调和
                scope.launch {
                    repeat(PendingWriteBackFrames) { withFrameNanos { } }
                    val back = checked()
                    if (!held() && back != target) {
                        if (reduce()) {
                            position.snapTo(if (back) 1f else 0f)
                        } else {
                            position.animateTo(if (back) 1f else 0f, SlideSpring)
                        }
                    }
                }
            }

            dragged -> {
                // 已拖动但手势被取消（指针丢失、滚动接管）：按当前状态回弹
                scope.launch {
                    if (reduce()) {
                        position.snapTo(if (checked()) 1f else 0f)
                    } else {
                        position.animateTo(if (checked()) 1f else 0f, SlideSpring)
                    }
                }
            }
        }
    }
}

/** 按密度换算一次的像素几何（52×32 轨道，拇指中心在 16 / 36 两处）。 */
private class SwitchGeometry(density: Density) {
    val trackWidth: Float = with(density) { 52.dp.toPx() }
    val trackHeight: Float = with(density) { 32.dp.toPx() }

    /** 拇指和轨道最多被带出多远。 */
    private val maxPull: Float = with(density) { 14.dp.toPx() }

    /** 拇指越界后先贴近轨道边缘的距离，之后轨道才完全跟上。 */
    private val pullSlack: Float = with(density) { 0.3.dp.toPx() }
    val outline: Float = with(density) { 2.dp.toPx() }
    val uncheckedThumb: Float = with(density) { 16.dp.toPx() }
    val checkedThumb: Float = with(density) { 24.dp.toPx() }
    val pressedThumb: Float = with(density) { M3SwitchDefaults.PressedThumbSize.toPx() }

    /** 未选中时轨道有描边，按住的拇指要小一圈，和描边之间留出与选中时相同的空隙。 */
    val uncheckedPressedThumb: Float = pressedThumb - outline * 2f
    val thumbCenterStart: Float = with(density) { 16.dp.toPx() }
    val thumbCenterEnd: Float = with(density) { 36.dp.toPx() }
    val thumbBox: Float = with(density) { 24.dp.toPx() }

    /** 拇指中心从一侧到另一侧的行程。 */
    val travel: Float = thumbCenterEnd - thumbCenterStart

    /** 松手速度超过它时按甩动方向而不是位置结算。 */
    val flingVelocity: Float = with(density) { FlingVelocityThreshold.toPx() }

    /** 拇指越过终点的距离，带方向（向右为正）。没有越界时为 0。 */
    private fun overshoot(progress: Float, rtl: Boolean): Float {
        val over = ((progress - progress.coerceIn(0f, 1f)) * travel).coerceIn(-maxPull, maxPull)
        return if (rtl) -over else over
    }

    /** 轨道被带出的距离。越界的拇指先吃掉一点空隙，再逐渐把轨道带走，起步不会顿一下。 */
    private fun pull(over: Float): Float = over * abs(over) / (abs(over) + pullSlack)

    /** 越界时轨道应拉长的比例，不论往哪边都为正。 */
    fun stretchFor(progress: Float): Float = abs(pull(overshoot(progress, false))) * PullStretch / trackWidth

    /** 轨道当前的位置和大小。拇指所在的那一头跟着拇指走，另一头被 [jelly] 软软地拖着；拉长时变矮，压短时变高。 */
    fun track(progress: Float, jelly: Float, rtl: Boolean): Rect {
        val p = progress.coerceIn(0f, 1f)
        val anchor = trackWidth * if (rtl) 1f - p else p
        val scaleX = 1f + jelly
        val left = pull(overshoot(progress, rtl)) + anchor * (1f - scaleX)
        val height = trackHeight / (1f + jelly * JellyCross)
        val top = (trackHeight - height) / 2f
        return Rect(left, top, left + trackWidth * scaleX, top + height)
    }

    /** 拇指中心在轨道自身坐标里的位置，轨道的移动和拉伸由外层统一施加。 */
    fun thumbCenter(progress: Float, rtl: Boolean): Float {
        val center = lerp(thumbCenterStart, thumbCenterEnd, progress.coerceIn(0f, 1f))
        val over = overshoot(progress, rtl)
        return (if (rtl) trackWidth - center else center) + over - pull(over)
    }

    /** 手指拖到的进度换成拇指的进度：两端以内跟手，拖出去后越远越拉不动。 */
    fun dragProgress(raw: Float): Float {
        val inside = raw.coerceIn(0f, 1f)
        return inside + rubberBand((raw - inside) * travel, trackWidth, maxPull) / travel
    }
}

/** 位置对应的变色进度。拇指和轨道的颜色对调，途中必然有一刻相近，集中在滑得最快的中段换完，拇指不会像消失了一样。 */
private fun colorProgress(position: Float): Float {
    val t = ((position - ColorChangeStart) / (1f - ColorChangeStart * 2f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private const val ColorChangeStart = 0.22f

/** 拇指滑动：冲过终点一成多后弹回，拖动松手时带着甩动速度出发。 */
private val SlideSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.52f, stiffness = MochiMotions.stiffnessFor(0.36f), visibilityThreshold = 0.0005f)

/** 轨道被带出的距离里有多少变成拉长，其余是整体移动。 */
private const val PullStretch = 0.7f

/** 整个开关软弹拉伸的快慢（秒）和阻尼，阻尼低所以停下前会多晃一下。 */
private const val JellyResponse = 0.32f
private const val JellyDamping = 0.38f

/** 横向拉长时高度收缩的程度，看起来体积不变。 */
private const val JellyCross = 0.8f

/** 滑得最快时拇指拉长的比例。 */
private const val ThumbStretch = 0.14f

/** 甩动结算的速度阈值。 */
private val FlingVelocityThreshold: Dp = 300.dp

/** 松手交给弹簧的最大初速（每秒进度），超出按瞬移处理。 */
private const val FlingMaxVelocity = 12f

/** 拖出两端后松手，保留多少手指速度。 */
private const val PulledVelocityScale = 0.3f

/** 拖动乐观结算后等待回调写回的帧数，超时未写回视为否决。 */
private const val PendingWriteBackFrames = 8

/** 拇指横向运动模糊的峰值半径。 */
private val ThumbBlurMax: Dp = 3.dp

/** 低于这个速度（每秒）时拇指不拉长也不模糊。 */
private val SlideRateMinSpeed: Dp = 24.dp

/** 达到这个速度（每秒）时拉长和模糊最明显，比点击切换的最高速度略高。 */
private val SlideRateFullSpeed: Dp = 240.dp

/** 拇指速度平滑的时间常数：变快时跟踪快。 */
private const val BlurSpeedTauUp = 0.022f

/** 拇指速度平滑的时间常数：变慢时衰减更快，停下立即清晰。 */
private const val BlurSpeedTauDown = 0.010f
