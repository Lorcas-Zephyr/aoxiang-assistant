// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.effect.content.layerBlurEffect
import ui.feice.mochi.effect.content.scaledBlurRadius
import ui.feice.mochi.theme.LocalMochiColorScheme
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.SystemClock
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsBlur

/**
 * 遮住敏感内容，例如余额、手机号或照片，点击后再显示。遮住时屏幕上不会画出原内容，截图也无法还原，读屏同样读不到。
 *
 * 外层有 `SelectionContainer` 时，隐藏的文字仍可能被选中复制，这种情况改用 [MochiPrivacyBox]。
 * 整个页面在切到后台时遮住，用 [MochiPrivacyScreen]。
 *
 * ```kotlin
 * var hidden by rememberSaveable { mutableStateOf(true) }
 * Text("¥12,480.00", Modifier.mochiPrivacy(hidden, onClick = { hidden = !hidden }))
 * ```
 *
 * @param hidden 是否遮住。
 * @param style 遮挡样式：颗粒、毛玻璃或实色块。
 * @param shape 遮挡区域的形状。
 * @param onClick 点击时调用，在这里切换 [hidden]。传 `null` 时不响应点击。
 * @param hiddenContentDescription 遮住时读屏念出的说明，例如「余额已隐藏」。
 * @param blockTouchesWhenHidden 遮住且没有设置 [onClick] 时，是否阻止点击里面的控件。
 * @param revealOrigin 颗粒从哪里散开，单位为像素。不指定时从点击处散开。
 */
public fun Modifier.mochiPrivacy(
    hidden: Boolean,
    style: MochiPrivacyStyle = MochiPrivacyStyle.Particles,
    shape: Shape = MochiPrivacyDefaults.Shape,
    onClick: (() -> Unit)? = null,
    hiddenContentDescription: String? = null,
    blockTouchesWhenHidden: Boolean = false,
    revealOrigin: Offset = Offset.Unspecified,
): Modifier = this then PrivacyElement(
    hidden = hidden,
    style = style,
    shape = shape,
    onClick = onClick,
    hiddenContentDescription = hiddenContentDescription,
    blockTouchesWhenHidden = blockTouchesWhenHidden,
    revealOrigin = revealOrigin,
)

/**
 * 遮住敏感内容的容器，隐藏时文字不能被选中或复制。不涉及文字选择时，直接用 [Modifier.mochiPrivacy] 更简单。
 *
 * @param hidden 是否遮住。
 * @param style 遮挡样式：颗粒、毛玻璃或实色块。
 * @param shape 遮挡区域的形状。
 * @param onClick 点击时调用，在这里切换 [hidden]。传 `null` 时不响应点击。
 * @param hiddenContentDescription 遮住时读屏念出的说明。
 * @param blockTouchesWhenHidden 遮住且没有设置 [onClick] 时，是否阻止点击里面的控件。
 * @param contentAlignment 内容在容器里的位置。
 * @param content 需要保护的内容。
 */
@Composable
public fun MochiPrivacyBox(
    hidden: Boolean,
    modifier: Modifier = Modifier,
    style: MochiPrivacyStyle = MochiPrivacyStyle.Particles,
    shape: Shape = MochiPrivacyDefaults.Shape,
    onClick: (() -> Unit)? = null,
    hiddenContentDescription: String? = null,
    blockTouchesWhenHidden: Boolean = true,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val currentContent by rememberUpdatedState(content)
    val movableContent = remember {
        movableContentOf<BoxScope> { scope -> currentContent(scope) }
    }
    Box(
        modifier = modifier.mochiPrivacy(
            hidden = hidden,
            style = style,
            shape = shape,
            onClick = onClick,
            hiddenContentDescription = hiddenContentDescription,
            blockTouchesWhenHidden = blockTouchesWhenHidden,
        ),
        contentAlignment = contentAlignment,
    ) {
        if (hidden) {
            DisableSelection { movableContent(this) }
        } else {
            movableContent(this)
        }
    }
}

/**
 * 应用切到后台时遮住这部分内容，回来后恢复。桌面端在窗口失去焦点时遮住。
 * 遮住整个页面时，直接用 [MochiPrivacyScreen]。
 *
 * @param enabled 是否启用。
 * @param style 遮挡样式。
 * @param recentsPolicy 系统最近任务里的缩略图如何保护，只用于 Android。
 * @param shape 遮挡区域的形状。
 * @param onBackgroundPrivacyChange 遮住或恢复时调用。
 */
public fun Modifier.mochiPrivacyOnBackground(
    enabled: Boolean = true,
    style: MochiPrivacyStyle = MochiPrivacyStyle.Particles,
    recentsPolicy: MochiRecentsPolicy = MochiRecentsPolicy.Auto,
    shape: Shape = RectangleShape,
    onBackgroundPrivacyChange: ((Boolean) -> Unit)? = null,
): Modifier = this then BackgroundPrivacyElement(
    enabled = enabled,
    style = style,
    recentsPolicy = recentsPolicy,
    shape = shape,
    onBackgroundPrivacyChange = onBackgroundPrivacyChange,
)

/**
 * 应用切到后台或进入最近任务时遮住整个页面，回来后恢复，适合支付、聊天等页面。离开这个页面后不再生效。
 *
 * @param enabled 是否启用。
 * @param style 遮挡样式。
 * @param recentsPolicy 系统最近任务里的缩略图如何保护。
 * @param onBackgroundPrivacyChange 遮住或恢复时调用。
 * @param content 页面内容。
 */
@Composable
public fun MochiPrivacyScreen(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiPrivacyStyle = MochiPrivacyStyle.Particles,
    recentsPolicy: MochiRecentsPolicy = MochiRecentsPolicy.Auto,
    onBackgroundPrivacyChange: ((Boolean) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var backgroundMasked by remember { mutableStateOf(false) }
    val currentContent by rememberUpdatedState(content)
    val movableContent = remember {
        movableContentOf<BoxScope> { scope -> currentContent(scope) }
    }
    Box(
        modifier = modifier.mochiPrivacyOnBackground(
            enabled = enabled,
            style = style,
            recentsPolicy = recentsPolicy,
            onBackgroundPrivacyChange = { masked ->
                backgroundMasked = masked
                onBackgroundPrivacyChange?.invoke(masked)
            },
        ),
    ) {
        if (backgroundMasked) {
            DisableSelection { movableContent(this) }
        } else {
            movableContent(this)
        }
    }
}

private data class PrivacyElement(
    val hidden: Boolean,
    val style: MochiPrivacyStyle,
    val shape: Shape,
    val onClick: (() -> Unit)?,
    val hiddenContentDescription: String?,
    val blockTouchesWhenHidden: Boolean,
    val revealOrigin: Offset,
) : ModifierNodeElement<PrivacyNode>() {
    override fun create(): PrivacyNode = PrivacyNode(
        hidden = hidden,
        style = style,
        shape = shape,
        onClick = onClick,
        hiddenContentDescription = hiddenContentDescription,
        blockTouchesWhenHidden = blockTouchesWhenHidden,
        revealOrigin = revealOrigin,
    )

    override fun update(node: PrivacyNode) {
        node.update(
            newHidden = hidden,
            newStyle = style,
            newShape = shape,
            newOnClick = onClick,
            newHiddenDescription = hiddenContentDescription,
            newBlockTouches = blockTouchesWhenHidden,
            newRevealOrigin = revealOrigin,
            immediate = false,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiPrivacy"
        properties["hidden"] = hidden
        properties["style"] = style
    }
}

private data class BackgroundPrivacyElement(
    val enabled: Boolean,
    val style: MochiPrivacyStyle,
    val recentsPolicy: MochiRecentsPolicy,
    val shape: Shape,
    val onBackgroundPrivacyChange: ((Boolean) -> Unit)?,
) : ModifierNodeElement<BackgroundPrivacyNode>() {
    override fun create(): BackgroundPrivacyNode = BackgroundPrivacyNode(
        enabled = enabled,
        style = style,
        recentsPolicy = recentsPolicy,
        shape = shape,
        onBackgroundPrivacyChange = onBackgroundPrivacyChange,
    )

    override fun update(node: BackgroundPrivacyNode) {
        node.updateConfig(
            newEnabled = enabled,
            newStyle = style,
            newPolicy = recentsPolicy,
            newShape = shape,
            newCallback = onBackgroundPrivacyChange,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiPrivacyOnBackground"
        properties["enabled"] = enabled
        properties["style"] = style
        properties["recentsPolicy"] = recentsPolicy
    }
}

internal class BackgroundPrivacyNode(
    private var enabled: Boolean,
    private var style: MochiPrivacyStyle,
    private var recentsPolicy: MochiRecentsPolicy,
    private var shape: Shape,
    private var onBackgroundPrivacyChange: ((Boolean) -> Unit)?,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {

    private var inBackground = false

    private val privacyDelegate = delegate(
        PrivacyNode(
            hidden = false,
            style = style,
            shape = shape,
            onClick = null,
            hiddenContentDescription = null,
            blockTouchesWhenHidden = true,
            revealOrigin = Offset.Unspecified,
        ),
    )

    private val observer = PlatformBackgroundPrivacyObserver { backgrounded ->
        applyBackgroundState(backgrounded && enabled)
    }

    override fun onAttach() {
        observeHostState()
    }

    override fun onObservedReadsChanged() {
        observeHostState()
    }

    private fun observeHostState() {
        if (!isAttached) return
        observeReads {
            observer.update(this, enabled, recentsPolicy)
        }
    }

    fun updateConfig(
        newEnabled: Boolean,
        newStyle: MochiPrivacyStyle,
        newPolicy: MochiRecentsPolicy,
        newShape: Shape,
        newCallback: ((Boolean) -> Unit)?,
    ) {
        val enabledTurnedOff = enabled && !newEnabled
        enabled = newEnabled
        style = newStyle
        recentsPolicy = newPolicy
        shape = newShape
        onBackgroundPrivacyChange = newCallback
        if (enabledTurnedOff && inBackground) {
            applyBackgroundState(false)
        } else {
            privacyDelegate.update(
                newHidden = inBackground && enabled,
                newStyle = style,
                newShape = shape,
                newOnClick = null,
                newHiddenDescription = null,
                newBlockTouches = true,
                newRevealOrigin = Offset.Unspecified,
                immediate = false,
            )
        }
        observeHostState()
    }

    private fun applyBackgroundState(masked: Boolean) {
        if (inBackground == masked) return
        inBackground = masked
        // 退入后台瞬间同步一步到位遮盖（不等弹簧），确保暂停帧立即完成打码；回到前台时按样式走弹簧平滑揭开
        privacyDelegate.update(
            newHidden = masked,
            newStyle = style,
            newShape = shape,
            newOnClick = null,
            newHiddenDescription = null,
            newBlockTouches = true,
            newRevealOrigin = Offset.Unspecified,
            immediate = masked,
        )
        onBackgroundPrivacyChange?.invoke(masked)
    }

    override fun onDetach() {
        observer.detach()
        if (inBackground) {
            inBackground = false
            onBackgroundPrivacyChange?.invoke(false)
        }
    }
}

internal class PrivacyNode(
    private var hidden: Boolean,
    private var style: MochiPrivacyStyle,
    private var shape: Shape,
    private var onClick: (() -> Unit)?,
    private var hiddenContentDescription: String?,
    private var blockTouchesWhenHidden: Boolean,
    private var revealOrigin: Offset,
) : DelegatingNode(),
    DrawModifierNode,
    SemanticsModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {

    // 0f = 完全遮盖（零原文像素上屏），1f = 完全揭开；immediateOverride 保证 ON_PAUSE / 减弱动画时同栈零延迟生效
    private val revealAnim = Animatable(if (hidden) 0f else 1f)
    private var immediateOverride: Float = Float.NaN
    private var transitionJob: Job? = null
    private var particleLoopJob: Job? = null
    private var asyncSampleJob: Job? = null

    private var particleTimeSec: Float = 0f
    private var inViewport: Boolean = true
    private var hostActive: Boolean = true
    private var reduceMotion: Boolean = false
    private var currentTheme: PrivacyThemeColors? = null

    private var lastPressOffset: Offset = Offset.Unspecified
    private var lastPressUptimeMs: Long = -10_000L
    private var activeWaveOrigin: Offset = revealOrigin

    private val palette = PrivacyPalette()
    private val sampler = PlatformPaletteSampler()
    private val sampleScratch = IntArray(PrivacyPalette.SampleMaxDim * PrivacyPalette.SampleMaxDim)
    private var sampleLayer: GraphicsLayer? = null
    private var transitionLayer: GraphicsLayer? = null
    private var paletteDirty: Boolean = true
    private var sampledSize: IntSize = IntSize.Zero

    private var shaderRenderer: PrivacyShaderRenderer? = null
    private var fallbackPainter: PrivacyFallbackPainter? = null

    private var cachedOutline: Outline? = null
    private var cachedOutlineSize: Size = Size.Unspecified
    private var cachedOutlineDir: LayoutDirection? = null
    private var cachedOutlineDensity: Float = -1f
    private var cachedOutlineShape: Shape? = null

    private val currentReveal: Float
        get() = (if (!immediateOverride.isNaN()) immediateOverride else revealAnim.value).coerceIn(0f, 1f)

    private val effectivelyHidden: Boolean
        get() = hidden || currentReveal < 0.99f

    override val shouldClearDescendantSemantics: Boolean
        get() = effectivelyHidden

    val pointer = delegate(
        SuspendingPointerInputModifierNode {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                lastPressOffset = down.position
                lastPressUptimeMs = runCatching { SystemClock.uptimeMillis() }.getOrDefault(0L)

                val clickHandler = onClick
                val intercept = clickHandler != null || (effectivelyHidden && blockTouchesWhenHidden)
                if (!intercept) {
                    // 仅记录触点坐标供外层行或按钮切换 hidden 时作为点云散逸起点，不消费任何事件
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press) {
                            event.changes.firstOrNull()?.let { lastPressOffset = it.position }
                        }
                        if (event.changes.none { it.pressed }) break
                    }
                    return@awaitEachGesture
                }

                // 拦截投向被遮子树的手势，但若外层滚动容器接管或移动越过 touchSlop 则立即放行给滚动
                val slop = viewConfiguration.touchSlop
                val downPos = down.position
                val pointerId = down.id
                if (!down.isConsumed) {
                    down.consume()
                }
                var tapValid = true
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                    if (change == null) {
                        tapValid = false
                        break
                    }
                    if (change.isConsumed) {
                        tapValid = false
                    }
                    if ((change.position - downPos).getDistance() > slop) {
                        tapValid = false
                    }
                    if (tapValid) {
                        event.changes.forEach { if (!it.isConsumed) it.consume() }
                    }
                    if (event.changes.none { it.pressed }) {
                        break
                    }
                }
                if (tapValid) {
                    onClick?.invoke()
                }
            }
        },
    )

    override fun onAttach() {
        refreshObservedLocals()
        val target = if (hidden) 0f else 1f
        if (revealAnim.value != target) {
            coroutineScope.launch {
                revealAnim.snapTo(target)
                invalidateDraw()
            }
        }
        syncParticleLoop()
    }

    override fun onObservedReadsChanged() {
        refreshObservedLocals()
        syncParticleLoop()
        invalidateDraw()
    }

    private fun refreshObservedLocals() {
        if (!isAttached) return
        observeReads {
            val nextTheme = PrivacyThemeColors.from(currentValueOf(LocalMochiColorScheme))
            if (nextTheme != currentTheme) {
                currentTheme = nextTheme
                paletteDirty = true
            }
            reduceMotion = isReduceMotion()
            hostActive = isPrivacyHostActive()
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val nextInViewport = if (coordinates.isAttached) {
            val bounds = coordinates.boundsInWindow()
            bounds.width > 0.5f && bounds.height > 0.5f
        } else {
            false
        }
        if (inViewport != nextInViewport) {
            inViewport = nextInViewport
            syncParticleLoop()
        }
    }

    fun update(
        newHidden: Boolean,
        newStyle: MochiPrivacyStyle,
        newShape: Shape,
        newOnClick: (() -> Unit)?,
        newHiddenDescription: String?,
        newBlockTouches: Boolean,
        newRevealOrigin: Offset,
        immediate: Boolean,
    ) {
        val hiddenChanged = hidden != newHidden
        val styleChanged = style != newStyle
        val semanticsChanged = hiddenChanged ||
            hiddenContentDescription != newHiddenDescription ||
            (onClick == null) != (newOnClick == null)
        val pointerModeChanged = (onClick == null) != (newOnClick == null) ||
            blockTouchesWhenHidden != newBlockTouches

        hidden = newHidden
        style = newStyle
        shape = newShape
        onClick = newOnClick
        hiddenContentDescription = newHiddenDescription
        blockTouchesWhenHidden = newBlockTouches
        revealOrigin = newRevealOrigin

        if (styleChanged && newStyle != MochiPrivacyStyle.Redacted) {
            paletteDirty = true
        }
        if (pointerModeChanged) {
            pointer.resetPointerInputHandler()
        }
        if (semanticsChanged && isAttached) {
            invalidateSemantics()
        }

        if (hiddenChanged) {
            if (newHidden) {
                paletteDirty = true
            }
            // 若过渡中途被打断折返，点云散逸圆心优先更新为本次新触点（无新触点则沿用当前圆心保持连续）
            val freshOrigin = resolveWaveOrigin()
            if (freshOrigin != Offset.Unspecified || activeWaveOrigin == Offset.Unspecified) {
                activeWaveOrigin = freshOrigin
            }
            val target = if (newHidden) 0f else 1f
            transitionJob?.cancel()
            transitionJob = null
            if (!isAttached || immediate || reduceMotion) {
                immediateOverride = target
                if (isAttached) {
                    invalidateSemantics()
                    invalidateDraw()
                    transitionJob = coroutineScope.launch {
                        revealAnim.snapTo(target)
                        if (immediateOverride == target) {
                            immediateOverride = Float.NaN
                        }
                        syncParticleLoop()
                        invalidateDraw()
                    }
                }
            } else {
                val startFrom = currentReveal
                immediateOverride = Float.NaN
                val spec = if (newHidden) MochiMotionTokens.Settle else MochiMotionTokens.Page
                transitionJob = coroutineScope.launch {
                    try {
                        if (abs(revealAnim.value - startFrom) > 0.001f) {
                            revealAnim.snapTo(startFrom)
                        }
                        syncParticleLoop()
                        // Animatable.animateTo 自动继承中途折返时的当前进度与弹簧速度，实现零跳变可打断过渡
                        revealAnim.animateTo(target, spec) {
                            invalidateDraw()
                        }
                    } finally {
                        invalidateSemantics()
                        syncParticleLoop()
                        invalidateDraw()
                    }
                }
            }
        }
        syncParticleLoop()
        if (isAttached) {
            invalidateDraw()
        }
    }

    private fun resolveWaveOrigin(): Offset {
        if (revealOrigin != Offset.Unspecified) return revealOrigin
        val now = runCatching { SystemClock.uptimeMillis() }.getOrDefault(0L)
        if (lastPressOffset != Offset.Unspecified && now - lastPressUptimeMs in 0L..650L) {
            return lastPressOffset
        }
        return Offset.Unspecified
    }

    private fun syncParticleLoop() {
        val shouldRun = isAttached &&
            style == MochiPrivacyStyle.Particles &&
            (hidden || currentReveal < 0.999f) &&
            inViewport &&
            hostActive &&
            !reduceMotion
        if (shouldRun) {
            if (particleLoopJob?.isActive == true) return
            particleLoopJob = coroutineScope.launch {
                var lastNanos = -1L
                while (isActive) {
                    withFrameNanos { frameNanos ->
                        if (lastNanos >= 0L) {
                            val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.1f)
                            particleTimeSec = (particleTimeSec + dt) % 3600f
                            invalidateDraw()
                        }
                        lastNanos = frameNanos
                    }
                }
            }
        } else {
            particleLoopJob?.cancel()
            particleLoopJob = null
        }
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        if (effectivelyHidden) {
            val desc = hiddenContentDescription
            if (desc != null) {
                contentDescription = desc
            } else if (onClick == null) {
                hideFromAccessibility()
            }
        }
        val clickHandler = onClick
        if (clickHandler != null) {
            onClick {
                clickHandler()
                true
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val w = size.width
        val h = size.height
        if (w < 1f || h < 1f) {
            if (!hidden) drawContent()
            return
        }

        val reveal = currentReveal
        if (!hidden && reveal >= 0.999f) {
            releaseOffscreenLayers()
            drawContent()
            return
        }
        if (reveal <= 0.001f) {
            releaseTransitionLayer()
        }

        val theme = currentTheme ?: PrivacyThemeColors.from(currentValueOf(LocalMochiColorScheme)).also {
            currentTheme = it
        }
        val intSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))
        if (style != MochiPrivacyStyle.Redacted && (paletteDirty || sampledSize != intSize || palette.generation == 0)) {
            captureLowResPalette(w, h, intSize, theme)
        }

        val outline = obtainOutline()
        val dpPx = density.coerceAtLeast(0.5f)
        val effectiveTime = if (reduceMotion) 0f else particleTimeSec

        when (style) {
            MochiPrivacyStyle.Particles -> drawParticlesStyle(w, h, reveal, outline, theme, dpPx, effectiveTime)
            MochiPrivacyStyle.Frosted -> drawFrostedStyle(reveal, outline, theme, dpPx, effectiveTime)
            MochiPrivacyStyle.Redacted -> drawRedactedStyle(w, reveal, outline, theme)
        }
    }

    /**
     * 样式一（[MochiPrivacyStyle.Particles]）：Telegram 剧透风格稀疏点云，切换显隐时颗粒从点按处向外推开散逸并淡出（遮回反向）。
     */
    private fun ContentDrawScope.drawParticlesStyle(
        w: Float,
        h: Float,
        reveal: Float,
        outline: Outline,
        theme: PrivacyThemeColors,
        dpPx: Float,
        effectiveTime: Float,
    ) {
        val feather = MochiPrivacyDefaults.RevealFeather.toPx()
        val waveCenter: Offset
        val waveRadius: Float
        if (reveal <= 0.001f) {
            // 完全隐藏态：绝不调用屏幕画布的 drawContent()，零原文像素上屏
            waveCenter = Offset.Zero
            waveRadius = -1f
        } else {
            val origin = if (activeWaveOrigin != Offset.Unspecified) {
                Offset(activeWaveOrigin.x.coerceIn(0f, w), activeWaveOrigin.y.coerceIn(0f, h))
            } else {
                Offset(w * 0.5f, h * 0.5f)
            }
            val far = max(
                max(hypot(origin.x, origin.y), hypot(w - origin.x, origin.y)),
                max(hypot(w - origin.x, h - origin.y), hypot(origin.x, h - origin.y)),
            )
            waveCenter = origin
            waveRadius = (far + feather * 1.15f) * reveal - feather * 0.25f
            val fb = obtainFallbackPainter()
            fb.drawRadialRevealedContent(this, outline, waveCenter, waveRadius, feather) {
                this@drawParticlesStyle.drawContent()
            }
        }

        // 随面积亚线性放宽粒子间距：短文本与段落呈现细腻均匀的 TG 单色微粒带，大尺寸照片与整页遮罩保持通透不密集
        val areaDp2 = (w / dpPx) * (h / dpPx)
        val areaRelax = (areaDp2 / 2600f).coerceAtLeast(1f).pow(0.11f) * (1f + 0.24f * palette.mediaRatio)
        val estimatedParticles = (areaDp2 * 0.032f) / (areaRelax * areaRelax)
        val capRelax = if (estimatedParticles > MochiPrivacyDefaults.MaxParticleCount) {
            sqrt(estimatedParticles / MochiPrivacyDefaults.MaxParticleCount)
        } else {
            1f
        }
        val cellScale = (areaRelax * capRelax).coerceIn(1f, 2.8f)

        val sr = obtainShaderRenderer()
        val drawn = sr.draw(
            scope = this,
            outline = outline,
            style = MochiPrivacyStyle.Particles,
            palette = palette,
            theme = theme,
            timeSeconds = effectiveTime,
            dpPx = dpPx,
            cellScale = cellScale,
            waveCenter = waveCenter,
            waveRadius = waveRadius,
            waveFeather = feather,
        )
        if (!drawn) {
            obtainFallbackPainter().drawFallbackMask(
                scope = this,
                outline = outline,
                style = MochiPrivacyStyle.Particles,
                palette = palette,
                theme = theme,
                timeSeconds = effectiveTime,
                dpPx = dpPx,
                cellScale = cellScale,
                waveCenter = waveCenter,
                waveRadius = waveRadius,
                waveFeather = feather,
                sharedBitmap = sr.obtainPaletteBitmap(palette),
            )
        }
    }

    /**
     * 样式二（[MochiPrivacyStyle.Frosted]）：高品质平滑毛玻璃，切换显隐时整体模糊半径随弹簧平滑收回对焦（遮回时反向失焦）。
     */
    private fun ContentDrawScope.drawFrostedStyle(
        reveal: Float,
        outline: Outline,
        theme: PrivacyThemeColors,
        dpPx: Float,
        effectiveTime: Float,
    ) {
        if (reveal <= 0.001f) {
            drawFrostedMaskOverlay(outline, theme, dpPx, effectiveTime, opacity = 1f)
            return
        }

        val maxBlurPx = MochiPrivacyDefaults.FrostedBlurRadius.toPx()
        val rawBlurPx = maxBlurPx * (1f - reveal).pow(1.55f)
        val liveBlurPx = scaledBlurRadius(rawBlurPx)
        val canHardwareBlur = MochiGraphics.blur && supportsBlur
        val fb = obtainFallbackPainter()

        val frostedVeilAlpha: Float
        if (canHardwareBlur) {
            val contentAlpha = if (palette.mediaRatio >= 0.5f) {
                1f
            } else {
                smoothstep(0.02f, 0.36f, reveal)
            }
            frostedVeilAlpha = 1f - smoothstep(0.04f, if (palette.mediaRatio >= 0.5f) 0.54f else 0.64f, reveal)
            if (liveBlurPx >= 0.75f) {
                val tLayer = transitionLayer ?: requireGraphicsContext().createGraphicsLayer().also { transitionLayer = it }
                tLayer.record {
                    this@drawFrostedStyle.drawContent()
                }
                val effect = layerBlurEffect(liveBlurPx, liveBlurPx, TileMode.Clamp)
                fb.drawClippedWithAlpha(this, outline, contentAlpha) {
                    drawFilteredLayer(tLayer, effect)
                }
            } else {
                releaseTransitionLayer()
                fb.drawClippedWithAlpha(this, outline, contentAlpha) {
                    this@drawFrostedStyle.drawContent()
                }
            }
        } else {
            val contentAlpha = smoothstep(0.10f, 0.92f, reveal)
            frostedVeilAlpha = 1f - smoothstep(0.06f, 0.86f, reveal)
            fb.drawClippedWithAlpha(this, outline, contentAlpha) {
                this@drawFrostedStyle.drawContent()
            }
        }

        if (frostedVeilAlpha > 0.003f) {
            drawFrostedMaskOverlay(outline, theme, dpPx, effectiveTime, opacity = frostedVeilAlpha)
        }
    }

    private fun ContentDrawScope.drawFrostedMaskOverlay(
        outline: Outline,
        theme: PrivacyThemeColors,
        dpPx: Float,
        effectiveTime: Float,
        opacity: Float,
    ) {
        val sr = obtainShaderRenderer()
        val drawn = sr.draw(
            scope = this,
            outline = outline,
            style = MochiPrivacyStyle.Frosted,
            palette = palette,
            theme = theme,
            timeSeconds = effectiveTime,
            dpPx = dpPx,
            cellScale = 1f,
            waveCenter = Offset.Zero,
            waveRadius = -1f,
            waveFeather = 1f,
            frostedOpacity = opacity,
        )
        if (!drawn) {
            obtainFallbackPainter().drawFallbackMask(
                scope = this,
                outline = outline,
                style = MochiPrivacyStyle.Frosted,
                palette = palette,
                theme = theme,
                timeSeconds = effectiveTime,
                dpPx = dpPx,
                cellScale = 1f,
                waveCenter = Offset.Zero,
                waveRadius = -1f,
                waveFeather = 1f,
                frostedOpacity = opacity,
                sharedBitmap = sr.obtainPaletteBitmap(palette),
            )
        }
    }

    /**
     * 样式三（[MochiPrivacyStyle.Redacted]）：实色连续圆角涂抹块，切换显隐时像擦除一样从一侧平滑抹开（遮回时反向覆盖）。
     */
    private fun ContentDrawScope.drawRedactedStyle(w: Float, reveal: Float, outline: Outline, theme: PrivacyThemeColors) {
        if (reveal <= 0.001f) {
            drawOutline(outline, color = theme.redacted)
            return
        }
        val wipeFeather = min(MochiPrivacyDefaults.RedactedWipeFeather.toPx(), w * 0.24f).coerceAtLeast(2f)
        val isRtl = layoutDirection == LayoutDirection.Rtl
        obtainFallbackPainter().drawRedactedSideWipe(
            scope = this,
            outline = outline,
            color = theme.redacted,
            reveal = reveal,
            wipeFeather = wipeFeather,
            isRtl = isRtl,
        ) {
            this@drawRedactedStyle.drawContent()
        }
    }

    private fun ContentDrawScope.captureLowResPalette(w: Float, h: Float, intSize: IntSize, theme: PrivacyThemeColors) {
        val (cols, rows) = palette.computeGridSize(w, h, MochiPrivacyDefaults.MinSampleCellSize.toPx())
        val sampleW = (cols * 3).coerceIn(6, PrivacyPalette.SampleMaxDim)
        val sampleH = (rows * 3).coerceIn(6, PrivacyPalette.SampleMaxDim)
        val layer = sampleLayer ?: requireGraphicsContext().createGraphicsLayer().also { sampleLayer = it }
        layer.record(IntSize(sampleW, sampleH)) {
            scale(sampleW / w, sampleH / h, Offset.Zero) {
                this@captureLowResPalette.drawContent()
            }
        }
        sampledSize = intSize
        paletteDirty = false

        val ok = sampler.sampleInto(this, layer, sampleW, sampleH, sampleScratch)
        if (ok) {
            palette.updateFromSample(sampleScratch, sampleW, sampleH, cols, rows, theme)
        } else {
            if (palette.generation == 0) {
                palette.buildThemeFallback(cols, rows, theme)
            }
            asyncSampleJob?.cancel()
            asyncSampleJob = coroutineScope.launch {
                val bmp = runCatching { layer.toImageBitmap() }.getOrNull() ?: return@launch
                val bw = bmp.width
                val bh = bmp.height
                if (bw > 0 && bh > 0 && bw * bh <= sampleScratch.size) {
                    runCatching { bmp.readPixels(sampleScratch, 0, 0, bw, bh) }.onSuccess {
                        palette.updateFromSample(sampleScratch, bw, bh, cols, rows, theme)
                        if (isAttached) invalidateDraw()
                    }
                }
            }
        }
    }

    private fun obtainShaderRenderer(): PrivacyShaderRenderer = shaderRenderer ?: PrivacyShaderRenderer().also { shaderRenderer = it }

    private fun obtainFallbackPainter(): PrivacyFallbackPainter = fallbackPainter ?: PrivacyFallbackPainter().also { fallbackPainter = it }

    private fun ContentDrawScope.obtainOutline(): Outline {
        val existing = cachedOutline
        if (existing != null &&
            cachedOutlineSize == size &&
            cachedOutlineDir == layoutDirection &&
            cachedOutlineDensity == density &&
            cachedOutlineShape == shape
        ) {
            return existing
        }
        return shape.createOutline(size, layoutDirection, this).also {
            cachedOutline = it
            cachedOutlineSize = size
            cachedOutlineDir = layoutDirection
            cachedOutlineDensity = density
            cachedOutlineShape = shape
        }
    }

    private fun releaseTransitionLayer() {
        val layer = transitionLayer ?: return
        if (isAttached) {
            requireGraphicsContext().releaseGraphicsLayer(layer)
        }
        transitionLayer = null
    }

    private fun releaseOffscreenLayers() {
        asyncSampleJob?.cancel()
        asyncSampleJob = null
        releaseTransitionLayer()
        val layer = sampleLayer ?: return
        if (isAttached) {
            requireGraphicsContext().releaseGraphicsLayer(layer)
        }
        sampleLayer = null
    }

    override fun onDetach() {
        transitionJob?.cancel()
        transitionJob = null
        particleLoopJob?.cancel()
        particleLoopJob = null
        releaseOffscreenLayers()
        sampler.release()
        shaderRenderer?.release()
        shaderRenderer = null
        fallbackPainter?.release()
        fallbackPainter = null
        cachedOutline = null
    }
}
