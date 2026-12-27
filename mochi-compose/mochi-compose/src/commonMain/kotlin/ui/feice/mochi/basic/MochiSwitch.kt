// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.parts.ControlSmoothing
import ui.feice.mochi.basic.parts.MinTouchTarget
import ui.feice.mochi.basic.parts.controlAlpha
import ui.feice.mochi.basic.parts.drawG2Capsule
import ui.feice.mochi.basic.parts.drawPillThumb
import ui.feice.mochi.basic.parts.mochiPointerInput
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.jellyStretch
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.shape.mochiConcentricOutline
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.shape.mochiKeyboardActivation
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * [MochiSwitch] 的颜色。通常用 [MochiSwitchDefaults.colors] 创建，只改需要的几项。
 *
 * @property checkedTrack 打开时轨道的颜色。
 * @property uncheckedTrack 关闭时轨道的颜色。
 * @property thumb 圆钮的颜色。
 * @property thumbShadow 圆钮阴影的颜色。
 */
@Immutable
public data class MochiSwitchColors(val checkedTrack: Color, val uncheckedTrack: Color, val thumb: Color, val thumbShadow: Color)

/** [MochiSwitch] 的默认配色。 */
public object MochiSwitchDefaults {
    /** iOS 系统开关打开时的绿色。想让开关固定为绿色时，传给 [colors] 的 `checkedTrack`。 */
    public val IosGreen: Color = Color(0xFF34C759)

    /**
     * 创建开关配色。没有传入的颜色取自当前主题。
     *
     * @param checkedTrack 打开时轨道的颜色。
     * @param uncheckedTrack 关闭时轨道的颜色。
     * @param thumb 圆钮的颜色。
     * @param thumbShadow 圆钮阴影的颜色。
     */
    @Composable
    public fun colors(
        checkedTrack: Color = MochiDefaults.switchTrack(),
        uncheckedTrack: Color = MochiDefaults.controlTrack(),
        thumb: Color = MochiDefaults.controlThumb(),
        thumbShadow: Color = MochiTheme.colorScheme.shadow,
    ): MochiSwitchColors = remember(checkedTrack, uncheckedTrack, thumb, thumbShadow) {
        MochiSwitchColors(checkedTrack, uncheckedTrack, thumb, thumbShadow)
    }
}

/**
 * 打开或关闭一项设置，改动立即生效。需要确认后才提交的选择用 [MochiCheckbox]。
 *
 * 开关状态由调用方保存。点击或拖过中线松手时调用 [onCheckedChange]，把新值写回 [checked] 后开关才会停在新位置。
 *
 * 放在列表里时，把它传给 `MochiListRow` 的 `trailing`。
 *
 * ```kotlin
 * var wifi by rememberSaveable { mutableStateOf(true) }
 * MochiSwitch(checked = wifi, onCheckedChange = { wifi = it })
 * ```
 *
 * @param checked 当前是否打开。
 * @param onCheckedChange 用户切换时调用，参数是新值。传 `null` 时只显示状态，点击交给外层处理。
 * @param gel 圆钮滑动时拉长的程度。`0f` 表示不变形，数值越大越明显。
 * @param hapticProfile 切换时的震动方式。
 */
@Composable
public fun MochiSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiSwitchColors = MochiSwitchDefaults.colors(),
    gel: Float = 0.6f,
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    val host = LocalMochiHostControls.current
    if (host != null && gel == 0.6f && hapticProfile == MochiHapticProfile.IosLike) {
        val defaults = MochiSwitchDefaults.colors()
        if (colors.thumbShadow == defaults.thumbShadow) {
            val switchModifier = if (onCheckedChange != null) {
                modifier
            } else {
                modifier.semantics {
                    role = Role.Switch
                    toggleableState = ToggleableState(checked)
                    if (!enabled) disabled()
                }
            }
            host.Switch(checked, onCheckedChange, switchModifier, enabled, colors.takeUnless { it == defaults })
            return
        }
    }
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = mochiReduceMotion()
    val haptics = rememberMochiHaptics(hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val state = remember { SwitchState(if (checked) 1f else 0f, checked, haptics) }
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)
    val glowSpec = MochiGlowDefaults.spec()
    val currentGlowSpec by rememberUpdatedState(glowSpec)
    val scope = rememberCoroutineScope()
    val shadows = MochiTheme.shadows
    val dark = MochiTheme.colorScheme.isDark
    val restShadow = remember(shadows.contact, density, dark) { shadows.contact.resolve(density, dark) }
    val staticGeom = remember(density) { SwitchStaticGeometry.obtain(density) }
    val previewOnly = LocalMochiPreviewOnly.current
    val interactive = enabled && onCheckedChange != null && !previewOnly
    val opacity = controlAlpha(enabled)

    SideEffect {
        state.syncChecked(checked)
        state.reduceMotion = reduce
        state.haptics = haptics
        state.glow?.spec = glowSpec
        val target = state.restTarget()
        if ((state.pos != target || state.hasPending) && !state.isRunning) {
            state.ensureRunning(scope)
        }
    }

    with(density) {
        val inset = staticGeom.inset
        val thumbW = staticGeom.thumbW
        val thumbH = staticGeom.thumbH
        val travel = staticGeom.travel
        androidx.compose.foundation.layout.Box(
            modifier
                .mochiConcentricOutline()
                .size(64.dp, 28.dp)
                .then(if (onCheckedChange != null) Modifier.mochiFocusRing(MochiCapsule, inset = (-2).dp) else Modifier)
                // 不可用：整个开关作为一层淡掉（iOS 的做法）。只给轨道、拇指各自乘透明度时，轨道颜色会透过拇指，拇指发灰发蓝
                .then(
                    if (opacity == 1f) {
                        Modifier
                    } else {
                        Modifier.graphicsLayer {
                            alpha = opacity
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                    },
                )
                .semantics {
                    role = Role.Switch
                    toggleableState = ToggleableState(checked)
                    if (!enabled) disabled()
                    if (interactive) {
                        onClick {
                            val next = !state.effectiveChecked(currentChecked)
                            state.lastDragSide = next
                            state.settle(next)
                            state.ensureRunning(scope)
                            currentHaptics.confirm()
                            currentOnChange?.invoke(next)
                            true
                        }
                    }
                }
                .mochiKeyboardActivation(
                    enabled = interactive,
                    onPressChange = { pressed ->
                        state.held = pressed
                        if (pressed) state.ensureRunning(scope)
                    },
                    onActivate = {
                        val next = !state.effectiveChecked(currentChecked)
                        state.lastDragSide = next
                        state.settle(next)
                        state.ensureRunning(scope)
                        currentHaptics.confirm()
                        currentOnChange?.invoke(next)
                    },
                )
                .then(
                    if (!interactive) {
                        Modifier
                    } else {
                        Modifier.mochiPointerInput(rtl) {
                            val dirSign = if (rtl) -1f else 1f
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (down.isConsumed) return@awaitEachGesture
                                state.held = true
                                state.dragStart = state.pos
                                state.lastDragSide = state.effectiveChecked(currentChecked)
                                state.drag = null
                                state.ensureRunning(scope)
                                val glow = state.obtainGlow(currentGlowSpec, scope)
                                scope.launch {
                                    glow.press(
                                        down.position,
                                        MochiGlowDefaults.radius(androidx.compose.ui.geometry.Size(thumbW, thumbH), this@mochiPointerInput),
                                    )
                                }
                                val slop = viewConfiguration.touchSlop
                                val padX = ((MinTouchTarget.toPx() - size.width) / 2f).coerceAtLeast(0f)
                                val padY = ((MinTouchTarget.toPx() - size.height) / 2f).coerceAtLeast(0f)
                                var dx = 0f
                                var dy = 0f
                                var released = false
                                var dragged = false
                                var cancelled = false
                                try {
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                        if (c.isConsumed) {
                                            cancelled = true
                                            break
                                        }
                                        val delta = c.positionChange()
                                        dx += delta.x * dirSign
                                        dy += delta.y
                                        glow.moveTo(c.position)
                                        if (state.drag == null) {
                                            if (abs(dy) > slop && abs(dy) > abs(dx)) {
                                                cancelled = true
                                                break
                                            }
                                            if (abs(dx) > slop) {
                                                dx -= sign(dx) * slop
                                                state.drag = 0f
                                                dragged = true
                                            }
                                        }
                                        if (state.drag != null) {
                                            state.drag = dx / travel
                                            c.consume()
                                        }
                                        if (!c.pressed) {
                                            val inside = c.position.x in (-padX - slop)..(size.width + padX + slop) &&
                                                c.position.y in (-padY - slop)..(size.height + padY + slop)
                                            if (dragged || inside) {
                                                c.consume()
                                                released = true
                                            } else {
                                                cancelled = true
                                            }
                                            break
                                        }
                                        if (state.drag == null) {
                                            val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                                            val finalChange = finalEvent.changes.firstOrNull { it.id == down.id }
                                            if (finalChange == null || finalChange.isConsumed) {
                                                cancelled = true
                                                break
                                            }
                                        }
                                    }
                                } finally {
                                    state.held = false
                                    state.drag = null
                                    glow.markReleased()
                                    scope.launch { glow.release() }
                                }
                                if (released && !cancelled) {
                                    val activeChecked = state.effectiveChecked(currentChecked)
                                    val target = if (dragged) (state.dragStart + dx / travel) > 0.5f else !activeChecked
                                    state.settle(target)
                                    state.ensureRunning(scope)
                                    if (!dragged) {
                                        state.lastDragSide = target
                                        if (target != activeChecked) {
                                            currentHaptics.confirm()
                                        }
                                    } else if (state.lastDragSide != target) {
                                        state.lastDragSide = target
                                        currentHaptics.confirm()
                                    }
                                    if (target != activeChecked) {
                                        currentOnChange?.invoke(target)
                                    }
                                }
                            }
                        }
                    },
                )
                .drawBehind {
                    val p = state.pos
                    val pc = p.coerceIn(0f, 1f)
                    val track = lerp(colors.uncheckedTrack, colors.checkedTrack, pc)
                    val defaultSize = size.width == staticGeom.trackW && size.height == staticGeom.trackH
                    if (defaultSize) {
                        drawPath(staticGeom.trackPath, track)
                    } else {
                        drawG2Capsule(state.obtainTrackPath(), Rect(Offset.Zero, size), track)
                    }
                    // 拇指：静止且在两端时直接复用按密度共享的 G2 路径，滚动列表中零 G2 曲线重算
                    val k = state.press
                    val s = jellyStretch(state.vel * travel / thumbW) * gel
                    val g = state.glow
                    if (defaultSize && k == 0f && abs(s) < 1e-4f && (p == 0f || p == 1f) &&
                        (g == null || g.intensity <= 0.01f) && MochiGraphics.softShadows
                    ) {
                        val atLeft = (p == 0f) != (layoutDirection == LayoutDirection.Rtl)
                        val thumbRect = if (atLeft) staticGeom.thumbLeftRect else staticGeom.thumbRightRect
                        val thumbG2 = if (atLeft) staticGeom.thumbLeftPath else staticGeom.thumbRightPath
                        if (colors.thumbShadow.alpha > 0f) {
                            drawMochiShadow(
                                thumbRect,
                                staticGeom.thumbR,
                                restShadow,
                                colors.thumbShadow,
                                opaqueInterior = colors.thumb.alpha >= 1f,
                            )
                        }
                        drawPath(thumbG2, colors.thumb)
                        return@drawBehind
                    }
                    // 动画 / 按压态：按下放大到溢出轨道（偏宽），速度大时沿运动方向拉长
                    val w = thumbW * lerp(1f, 1.22f, k) * (1f + abs(s))
                    val h = thumbH * lerp(1f, 1.34f, k) * jellyCrossScale(abs(s))
                    val cx = if (layoutDirection == LayoutDirection.Rtl) {
                        size.width - inset - thumbW / 2f - p * travel
                    } else {
                        inset + thumbW / 2f + p * travel
                    }
                    val cy = size.height / 2f
                    val rect = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                    drawPillThumb(
                        rect,
                        colors.thumb,
                        colors.thumbShadow,
                        k,
                        shadows,
                        g,
                        state.obtainThumbPath(),
                        dark = dark,
                    )
                },
        )
    }
}

/** 按屏幕密度共享的静止开关 G2 路径缓存（64×28dp 轨道 + 38×24dp 左/右拇指） */
private class SwitchStaticGeometry(density: Density) {
    val densityValue: Float = density.density
    val trackW: Float = with(density) { 64.dp.toPx() }
    val trackH: Float = with(density) { 28.dp.toPx() }
    val inset: Float = with(density) { 2.dp.toPx() }
    val thumbW: Float = with(density) { 38.dp.toPx() }
    val thumbH: Float = with(density) { 24.dp.toPx() }
    val thumbR: Float = thumbH / 2f
    val travel: Float = trackW - inset * 2f - thumbW

    val trackPath: Path = Path().apply {
        addG2RoundRect(Rect(0f, 0f, trackW, trackH), trackH / 2f, ControlSmoothing)
    }
    val thumbLeftRect: Rect = Rect(inset, inset, inset + thumbW, inset + thumbH)
    val thumbRightRect: Rect = Rect(inset + travel, inset, inset + travel + thumbW, inset + thumbH)
    val thumbLeftPath: Path = Path().apply {
        addG2RoundRect(thumbLeftRect, thumbR, ControlSmoothing)
    }
    val thumbRightPath: Path = Path().apply {
        addG2RoundRect(thumbRightRect, thumbR, ControlSmoothing)
    }

    companion object {
        @Volatile
        private var cached: SwitchStaticGeometry? = null

        fun obtain(density: Density): SwitchStaticGeometry {
            val existing = cached
            if (existing != null && existing.densityValue == density.density) return existing
            return SwitchStaticGeometry(density).also { cached = it }
        }
    }
}

/** 拇指位置（0 = 关，1 = 开，拖出两端可以略超出）和按压程度；静止时零常驻协程、零 MochiGlowState、零 Snapshot Observer */
@Stable
private class SwitchState(initial: Float, var checked: Boolean, var haptics: MochiHaptics) {
    var pos by mutableFloatStateOf(initial)
        private set
    var vel by mutableFloatStateOf(0f)
        private set
    var press by mutableFloatStateOf(0f)
        private set
    var held = false
    var reduceMotion = false
    var glow: MochiGlowState? = null
        private set
    private var trackPathCache: G2PathCache? = null
    private var thumbPathCache: G2PathCache? = null

    fun obtainGlow(spec: MochiGlowSpec, scope: CoroutineScope): MochiGlowState {
        val existing = glow
        if (existing != null) {
            existing.spec = spec
            return existing
        }
        return MochiGlowState(spec, pointer = null, followScope = scope).also { glow = it }
    }

    fun obtainTrackPath(): G2PathCache = trackPathCache ?: G2PathCache().also { trackPathCache = it }

    fun obtainThumbPath(): G2PathCache = thumbPathCache ?: G2PathCache().also { thumbPathCache = it }

    /** 拖动量（以「拇指行程」为单位）；null = 没在拖 */
    var drag: Float? = null
    var dragStart = 0f
    var lastDragSide: Boolean = checked
    private var pending: Boolean? = null
    private var pendingFrames = 0
    private var loop: Job? = null

    val hasPending: Boolean get() = pending != null
    val isRunning: Boolean get() = loop?.isActive == true

    fun effectiveChecked(fallback: Boolean): Boolean = pending ?: fallback

    fun restTarget(): Float = if (pending ?: checked) 1f else 0f

    fun syncChecked(newChecked: Boolean) {
        if (checked != newChecked) {
            checked = newChecked
            if (!held) lastDragSide = newChecked
            if (pending == newChecked) {
                pending = null
                pendingFrames = 0
            }
        }
    }

    fun settle(target: Boolean) {
        pending = target
        pendingFrames = 8
    }

    fun ensureRunning(scope: CoroutineScope) {
        if (loop?.isActive == true) return
        loop = scope.launch { runLoop() }
    }

    private fun target(): Float {
        val d = drag
        if (held && d != null) {
            val raw = dragStart + d
            val c = raw.coerceIn(0f, 1f)
            // 拖出两端：被橡皮筋拉住
            return c + rubberBand(raw - c, 1f, 0.12f)
        }
        if (held) return pos
        val p = pending
        if (p != null) {
            if (p == checked || pendingFrames-- <= 0) pending = null else return if (p) 1f else 0f
        }
        return if (checked) 1f else 0f
    }

    private suspend fun runLoop() {
        val spring = MochiFollowSpring(0.36f, 0.68f)
        val pressSpring = MochiFollowSpring(0.24f, 0.7f)
        spring.snapTo(Offset(pos, 0f))
        pressSpring.snapTo(Offset(press, 0f))
        var side = pos > 0.5f
        var wasDragging = false
        while (true) {
            val isDragging = held && drag != null
            if (isDragging && !wasDragging) {
                side = lastDragSide
            }
            wasDragging = isDragging
            val t = target()
            if (reduceMotion) {
                pos = t
                vel = 0f
                press = if (held) 1f else 0f
                spring.snapTo(Offset(t, 0f))
                pressSpring.snapTo(Offset(press, 0f))
                val now = pos > 0.5f
                if (isDragging && now != side) {
                    lastDragSide = now
                    haptics.tick()
                }
                side = now
                if (!held && pending == null) break
                spring.awaitFrameDelta()
                continue
            }
            if (!held && pending == null && abs(pos - t) < 0.0005f && abs(spring.velocity.x) < 0.005f && press < 0.001f &&
                abs(pressSpring.velocity.x) < 0.01f
            ) {
                pos = t
                vel = 0f
                press = 0f
                break
            }
            val dt = spring.awaitFrameDelta()
            // 拖动时跟得紧；松手后带速度滑过去、有一点回弹
            spring.response = if (isDragging) 0.12f else 0.36f
            spring.dampingRatio = if (isDragging) 1f else 0.68f
            pos = spring.step(Offset(t, 0f), dt).x
            vel = spring.velocity.x
            press = pressSpring.step(Offset(if (held) 1f else 0f, 0f), dt).x.coerceAtLeast(0f)
            val now = pos > 0.5f
            if (isDragging && now != side) {
                lastDragSide = now
                haptics.tick()
            }
            side = now
        }
    }
}
