// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.engine.GlassGlowState
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.overlay.InWindowBanner
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.rememberSafeStatusBarTopPx
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.stringResource

/** 正在显示的一条短提示。用 [MochiToastState.show] 创建，不需要自己构造。 */
@Immutable
public class MochiToastData internal constructor(
    /** 提示文字。 */
    public val title: String,
    /** 第二行的补充文字。 */
    public val subtitle: String?,
    /** 图标。参数是应使用的颜色。 */
    public val icon: (@Composable (tint: Color) -> Unit)?,
    /** 显示多久，单位为毫秒。 */
    public val durationMillis: Long,
    /** 点击提示时执行的操作。 */
    public val onClick: (() -> Unit)?,
    internal val id: Long,
    internal val actionLabel: String? = null,
    internal val onProgress: ((Float) -> Unit)? = null,
)

/** 顶部胶囊提示状态控制器，通过 [show] 触发，由 [MochiToastHost] 渲染。 */
@Stable
public class MochiToastState internal constructor() {
    internal var current: MochiToastData? by mutableStateOf(null)
        private set
    private var seq = 0L
    private val queue = Mutex()
    private var changed: CompletableDeferred<Unit>? = null

    /**
     * 显示一条短提示。已经有提示时会直接替换它，需要逐条显示时用 [enqueue]。
     *
     * @param title 提示文字，例如「已复制」。
     * @param subtitle 第二行的补充文字。
     * @param icon 图标，参数是应使用的颜色。
     * @param durationMillis 显示多久，单位为毫秒。
     * @param onClick 点击提示时执行的操作，随后提示会收起。传 `null` 时点击只收起提示。
     */
    public fun show(
        title: String,
        subtitle: String? = null,
        icon: (@Composable (tint: Color) -> Unit)? = null,
        durationMillis: Long = 2200,
        onClick: (() -> Unit)? = null,
    ) {
        replace(MochiToastData(title, subtitle, icon, durationMillis, onClick, ++seq))
    }

    /**
     * 操作完成后显示带撤销按钮的提示，例如删除或归档之后。倒计时结束、被划掉或被新提示替换时，不会撤销。
     *
     * @param title 已经完成的操作，例如「已删除 2 项」。
     * @param actionLabel 撤销按钮的文字。
     * @param durationMillis 可以撤销多久，单位为毫秒。
     * @param onUndo 点击提示时调用，在这里恢复原来的数据。
     */
    public fun showUndo(
        title: String,
        actionLabel: String,
        durationMillis: Long = MochiUndoToastDefaults.DurationMillis,
        onUndo: () -> Unit,
    ) {
        require(actionLabel.isNotBlank()) { "actionLabel must not be blank" }
        require(durationMillis > 0L) { "durationMillis must be positive" }
        val remaining = mutableFloatStateOf(1f)
        replace(
            MochiToastData(
                title = title,
                subtitle = null,
                icon = { tint ->
                    MochiProgressRing(
                        progress = { remaining.floatValue },
                        modifier = Modifier.size(MochiUndoToastDefaults.RingSize).clearAndSetSemantics {},
                        color = tint,
                        strokeWidth = MochiUndoToastDefaults.RingStrokeWidth,
                    )
                },
                durationMillis = durationMillis,
                onClick = onUndo,
                id = ++seq,
                actionLabel = actionLabel,
                onProgress = { remaining.floatValue = it },
            ),
        )
    }

    /**
     * 排队显示一条短提示，前面的提示结束后才会出现。自己的提示结束或被替换后返回。
     * 取消协程会移除这条提示。
     *
     * @param title 提示文字。
     * @param subtitle 第二行的补充文字。
     * @param icon 图标，参数是应使用的颜色。
     * @param durationMillis 显示多久，单位为毫秒。
     * @param onClick 点击提示时执行的操作，随后提示会收起。
     */
    public suspend fun enqueue(
        title: String,
        subtitle: String? = null,
        icon: (@Composable (tint: Color) -> Unit)? = null,
        durationMillis: Long = 2200,
        onClick: (() -> Unit)? = null,
    ) {
        // Mutex 按等待顺序恢复，只有队首监听变化。立即显示的消息也要等它结束。
        queue.withLock {
            while (current != null) awaitChange()
            currentCoroutineContext().ensureActive()
            val toast = MochiToastData(title, subtitle, icon, durationMillis, onClick, ++seq)
            replace(toast)
            try {
                awaitChange()
            } finally {
                finish(toast)
            }
        }
    }

    private suspend fun awaitChange() {
        val signal = CompletableDeferred<Unit>()
        changed = signal
        try {
            signal.await()
        } finally {
            if (changed === signal) changed = null
        }
    }

    private fun replace(toast: MochiToastData?) {
        val previous = changed
        changed = null
        current = toast
        previous?.complete(Unit)
    }

    // 退出帧的点击和旧计时器只能结束自己的提示。回调里也可能已经显示了下一条。
    internal fun finish(toast: MochiToastData, clicked: Boolean = false): Boolean {
        if (current !== toast) return false
        try {
            if (clicked) toast.onClick?.invoke()
        } finally {
            if (current === toast) dismiss()
        }
        return true
    }

    /** 收起当前提示，轮到下一条排队消息。 */
    public fun dismiss() {
        replace(null)
    }
}

/** 创建并记住短提示的状态，传给 [MochiToastHost]。 */
@Composable
public fun rememberMochiToastState(): MochiToastState = remember { MochiToastState() }

/**
 * [MochiToastHost] 使用纯色外观时的颜色。
 *
 * @property container 提示的底色。
 * @property content 主要文字和图标的颜色。
 * @property secondary 第二行文字的颜色。
 * @property glow 按下时高光的颜色。
 */
@Immutable
public data class MochiToastColors(val container: Color, val content: Color, val secondary: Color, val glow: Color)

/** 顶部胶囊提示默认尺寸与配色。 */
public object MochiToastDefaults {
    /** 紧凑提示的参考宽度。组件会按内容自动决定宽度，新代码不需要使用它。 */
    public val IslandWidth: Dp = 120.dp

    /** 紧凑提示的参考高度。组件会按内容自动决定高度，新代码不需要使用它。 */
    public val IslandHeight: Dp = 36.dp

    /** 创建短提示的配色，默认与页面背景形成较强对比。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.inverseSurface,
        content: Color = toastContentColor(container, MochiTheme.colorScheme.inverseOnSurface),
        secondary: Color = content.copy(alpha = 0.86f),
        glow: Color = Color.White.copy(alpha = 0.22f),
    ): MochiToastColors = remember(container, content, secondary, glow) { MochiToastColors(container, content, secondary, glow) }
}

/**
 * 显示从顶部出现、几秒后自动消失的短提示，用来反馈操作结果，例如「已保存」。整个应用放一个，通常放在根布局最上层。
 * 需要用户做决定时用 [MochiDialog]，消息类通知用 [MochiNotificationHost]。
 *
 * ```kotlin
 * val toast = rememberMochiToastState()
 * MochiButton(onClick = { copy(); toast.show("已复制") }) { Text("复制链接") }
 * MochiToastHost(toast)
 * ```
 *
 * @param state 用来显示提示的状态。
 */
@Composable
public fun MochiToastHost(state: MochiToastState, modifier: Modifier = Modifier, colors: MochiToastColors = MochiToastDefaults.colors()) {
    var shown by remember { mutableStateOf<MochiToastData?>(null) }
    var closing by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    val presence = remember { Animatable(0f) }
    val drag = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    var held by remember { mutableStateOf(false) }
    var boxWidthPx by remember { mutableFloatStateOf(0f) }
    var boxHeightPx by remember { mutableFloatStateOf(0f) }
    val haptics = rememberMochiHaptics()
    val reduceMotion = mochiReduceMotion()
    val framePeriod = rememberFramePeriodNanos()

    val requested = state.current
    LaunchedEffect(state, requested, reduceMotion) {
        val t = requested
        if (t != null) {
            val fresh = shown == null || presence.value <= 0.01f
            shown = t
            closing = false
            settled = false
            haptics.tick()
            if (reduceMotion) {
                drag.snapTo(0f)
                presence.snapTo(1f)
                settled = true
            } else {
                if (fresh) {
                    awaitFrameSettle(framePeriod)
                }
                coroutineScope {
                    launch { drag.animateTo(0f, TopBannerDragResetSpring) }
                    launch { presence.animateTo(1f, TopBannerEnterSpring) }
                }
                settled = true
            }
        } else if (shown != null) {
            closing = true
            settled = false
            if (reduceMotion) {
                presence.snapTo(0f)
            } else {
                presence.animateTo(0f, TopBannerExitSpec)
            }
            shown = null
            closing = false
            drag.snapTo(0f)
        }
    }

    // 宿主只有一份倒计时。中途切换减弱动画不重新计时，替换消息则立即取消旧时钟。
    LaunchedEffect(state, requested) {
        val toast = requested ?: return@LaunchedEffect
        snapshotFlow { shown === toast && settled }.first { it }
        ToastTimeout(toast.durationMillis).await({ held }, toast.onProgress)
        state.finish(toast)
    }

    val dismissLabel = stringResource(MochiString.DismissToast)
    val toast = shown ?: return
    val needsBackdrop = glassOn(GlassRole.Sheet)
    InWindowBanner(leaving = { closing || state.current !== toast }, needsBackdrop = needsBackdrop) { inputTarget ->
        DisposableEffect(state, toast.id) { onDispose { held = false } }
        val density = LocalDensity.current
        val dark = MochiTheme.colorScheme.isDark
        val topMargin = 8.dp
        val statusTopPx = rememberSafeStatusBarTopPx()
        val topInsetPx = statusTopPx.toFloat() + with(density) { topMargin.toPx() }
        val holdReachPx = with(density) { 48.dp.toPx() }
        val minRecipeSidePx = with(density) { 76.dp.toPx() }

        val glass = rememberGlassFill(GlassRole.Sheet)
        if (glass != null) {
            GlassMotionWhile(active = !settled || drag.value != 0f)
        }

        val resolvedColors = if (glass != null) {
            val defaults = MochiToastDefaults.colors()
            if (colors == defaults) {
                val label = MochiGlassContent.label(dark)
                val secondary = MochiGlassContent.secondary(dark)
                remember(colors, label, secondary) {
                    colors.copy(content = label, secondary = secondary)
                }
            } else {
                colors
            }
        } else {
            colors
        }

        val shadowColor = MochiTheme.colorScheme.shadow
        val shadow = MochiTheme.shadows.lifted
        val scope = rememberCoroutineScope()
        val glassGlow = remember(scope) { GlassGlowState(scope) }
        val solidGlow = rememberMochiGlowState(remember(resolvedColors.glow) { MochiGlowSpec(resolvedColors.glow) })
        val titleBase = MochiTheme.textStyles.labelLarge
        val titleStyle = remember(titleBase) { titleBase.copy(fontWeight = FontWeight.SemiBold) }

        fun scaleX(): Float = if (reduceMotion) 1f else (lerp(TopBannerStartScaleX, 1f, presence.value) * press.value).coerceAtLeast(0.2f)
        fun scaleY(): Float = if (reduceMotion) 1f else (lerp(TopBannerStartScaleY, 1f, presence.value) * press.value).coerceAtLeast(0.2f)
        fun translationY(): Float {
            val h = boxHeightPx
            if (reduceMotion || h <= 0f) return drag.value
            val startShiftY = -(topInsetPx + 0.5f * h * (1f + TopBannerStartScaleY))
            return drag.value + startShiftY * (1f - presence.value)
        }
        fun alpha(): Float {
            val p = presence.value.coerceIn(0f, 1f)
            return if (reduceMotion) p else smoothstep(0f, 0.30f, p)
        }
        fun inMotion(): Boolean = presence.isRunning ||
            drag.isRunning ||
            press.isRunning ||
            abs(presence.value - 1f) > 0.001f ||
            abs(drag.value) > 0.1f ||
            abs(press.value - 1f) > 0.001f

        Box(
            modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = topMargin, start = 16.dp, end = 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                inputTarget
                    .onSizeChanged {
                        boxWidthPx = it.width.toFloat()
                        boxHeightPx = it.height.toFloat()
                    }
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        if (toast.onClick != null) {
                            role = Role.Button
                            onClick(label = toast.actionLabel) { state.finish(toast, clicked = true) }
                        } else {
                            onClick(label = dismissLabel) { state.finish(toast) }
                        }
                        if (toast.actionLabel != null) {
                            dismiss(label = dismissLabel) { state.finish(toast) }
                        }
                    }
                    .pointerInput(state, toast.id, reduceMotion, glass != null) {
                        val dismissPx = 24.dp.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            held = true
                            val ty0 = translationY()
                            if (glass != null) {
                                glassGlow.press(down.position + Offset(0f, ty0))
                            }
                            if (!reduceMotion) {
                                scope.launch { press.animateTo(1.04f, TopBannerPressDownSpring) }
                            }
                            val release = try {
                                dragTopBanner(
                                    down,
                                    scope,
                                    drag,
                                    reduceMotion,
                                    dismissPx,
                                    14.dp,
                                    1.5f,
                                ) { position ->
                                    if (glass != null) glassGlow.drag(position + Offset(0f, translationY()))
                                }
                            } finally {
                                held = false
                                glassGlow.release()
                                scope.launch { press.animateTo(1f, TopBannerPressReleaseSpring) }
                            }
                            if (release != TopBannerRelease.Return) {
                                state.finish(toast, clicked = release == TopBannerRelease.Tap)
                            }
                        }
                    },
            ) {
                if (glass != null) {
                    GlassSurface(
                        fill = glass,
                        cornerRadius = null,
                        glow = glassGlow,
                        modifier = Modifier.matchParentSize(),
                        scaleX = ::scaleX,
                        scaleY = ::scaleY,
                        alpha = ::alpha,
                        recipeSide = {
                            val w = boxWidthPx
                            val h = boxHeightPx
                            max(min(w, h), minRecipeSidePx)
                        },
                        hold = {
                            val w = boxWidthPx
                            val h = boxHeightPx
                            if (w <= 0f || h <= 0f) null else Rect(0f, -topInsetPx - h, w, max(h + holdReachPx, h))
                        },
                        fillMerge = { buf ->
                            val w = boxWidthPx
                            val h = boxHeightPx
                            if (w <= 0f || h <= 0f) {
                                false
                            } else {
                                val ty = translationY()
                                buf.setMain(0f, ty, w, ty + h, min(w, h) * 0.5f)
                                true
                            }
                        },
                    )
                    ToastCapsuleContent(
                        toast = toast,
                        titleStyle = titleStyle,
                        colors = resolvedColors,
                        modifier = Modifier.graphicsLayer {
                            scaleX = scaleX()
                            scaleY = scaleY()
                            translationY = translationY()
                            alpha = alpha()
                            transformOrigin = TransformOrigin.Center
                            compositingStrategy = if (inMotion()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                        },
                    )
                } else {
                    Box(
                        Modifier
                            .graphicsLayer {
                                scaleX = scaleX()
                                scaleY = scaleY()
                                translationY = translationY()
                                alpha = alpha()
                                transformOrigin = TransformOrigin.Center
                            }
                            .drawBehind {
                                drawMochiShadow(
                                    size.toRect(),
                                    size.minDimension / 2f,
                                    shadow.resolve(density, dark, alpha()),
                                    shadowColor,
                                    opaqueInterior = resolvedColors.container.alpha >= 1f,
                                )
                            }
                            .clip(MochiCapsule)
                            .background(resolvedColors.container, MochiCapsule)
                            .mochiPressGlow(solidGlow, MochiCapsule),
                    ) {
                        ToastCapsuleContent(
                            toast = toast,
                            titleStyle = titleStyle,
                            colors = resolvedColors,
                            modifier = Modifier.graphicsLayer {
                                compositingStrategy = if (inMotion()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToastCapsuleContent(toast: MochiToastData, titleStyle: TextStyle, colors: MochiToastColors, modifier: Modifier = Modifier) {
    // 图标框与内容等高，距左、上、下各 10dp，与胶囊圆头保持同心
    Row(
        modifier
            .widthIn(max = 360.dp)
            .height(IntrinsicSize.Min)
            .padding(end = 20.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiBlurCrossfade(
            toast.icon,
            modifier = Modifier.fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) { icon ->
            if (icon != null) {
                Box(
                    Modifier
                        .padding(start = 10.dp, end = 12.dp)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 28.dp)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true),
                    contentAlignment = Alignment.Center,
                ) {
                    icon(colors.content)
                }
            } else {
                Box(Modifier.width(20.dp))
            }
        }
        Column(Modifier.weight(1f, fill = false)) {
            MochiBlurText(
                toast.title,
                style = titleStyle,
                color = colors.content,
                maxLines = 1,
            )
            MochiBlurCrossfade(toast.subtitle, contentAlignment = Alignment.CenterStart) { subtitle ->
                if (subtitle != null) {
                    Text(subtitle, style = MochiTheme.textStyles.bodySmall, color = colors.secondary, maxLines = 1)
                }
            }
        }
        MochiBlurCrossfade(toast.actionLabel, contentAlignment = Alignment.CenterEnd) { label ->
            if (label != null) {
                Text(
                    label,
                    modifier = Modifier.padding(start = MochiUndoToastDefaults.ActionSpacing),
                    color = colors.content,
                    style = titleStyle,
                    maxLines = 1,
                )
            }
        }
    }
}
