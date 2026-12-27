// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.navigation.MochiScreenCorners
import ui.feice.mochi.navigation.rememberMochiScreenCorners
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.RuntimeBrush
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsShaders
import ui.feice.mochi.utils.usesGlsl

/**
 * 主题揭开转场的状态：[reveal] 先拍下当前画面，再执行改主题，新主题从手指处（或给定的点）揭开。
 * 用 [rememberMochiThemeRevealState] 创建，交给 [MochiThemeRevealHost]。
 */
@Stable
public class MochiThemeRevealState internal constructor(private val scope: CoroutineScope) {
    internal var view: HostView? = null
    internal var captureLayer: GraphicsLayer? = null
    internal var bounds: Rect = Rect.Zero
    internal var lastPress: Offset? = null
    internal var corners: MochiScreenCorners = MochiScreenCorners.None
    internal var reduceMotion: Boolean = false

    internal var frozen by mutableStateOf<ImageBitmap?>(null)
    internal var origin by mutableStateOf(Offset.Zero)
    internal var fromScale by mutableStateOf(StartScale)

    /** 这一次是模糊交叉淡化（[crossfade]），不是揭开 */
    internal var crossfading by mutableStateOf(false)
    internal val progress = Animatable(1f)

    // 每次点一下 +1；拍照回来时已经有更新的点击，就把自己的改动交给最新的那次一起做
    private var generation = 0
    private val pending = mutableListOf<() -> Unit>()
    private var capturing: Job? = null
    private var running: Job? = null

    /**
     * 正在揭开：这期间改的配色应当一步到位（[ui.feice.mochi.theme.animateMochiColorScheme] 的 animate = false），
     * 否则洞里露出来的是还在插值的半旧颜色。连续切换时一直为 true，直到最后一次揭完。
     */
    public var isRevealing: Boolean by mutableStateOf(false)
        private set

    /**
     * 拍下当前画面 → 执行 [change] → 从 [origin]（默认是最近一次按下的位置）揭开新主题。
     *
     * - 拍照、换主题、开始动画分在不同的帧：盖上截图一帧、换主题（整页重新排版的重活）一帧、之后才开始计时，
     *   重活那一帧不会让画面「抽一下」，动画也不会因为长帧直接跳过开头；
     * - 揭开途中再切：上一次的揭开先接着走，等新的截图（屏幕上一半旧一半新的样子）回来才无缝接上，不会先跳到揭完。
     */
    public fun reveal(origin: Offset? = null, change: () -> Unit) {
        start(origin, fade = false, change)
    }

    /**
     * 执行 [change] 更换主题，整个画面从旧样式模糊过渡到新样式。适合同时更换字体和图标的整套主题。
     * 想让新主题从手指处展开时用 [reveal]。
     *
     * @param change 在这里修改主题设置。
     */
    public fun crossfade(change: () -> Unit) {
        start(null, fade = true, change)
    }

    internal fun abortOnResize() {
        generation++
        capturing?.cancel()
        capturing = null
        running?.cancel()
        running = null
        frozen = null
        isRevealing = false
        flush()
    }

    private fun start(origin: Offset?, fade: Boolean, change: () -> Unit) {
        val view = view
        val b = bounds
        if (view == null || reduceMotion || !view.canCaptureReveal() || (!fade && !MochiGraphics.reveal) ||
            b.width < 1f || b.height < 1f
        ) {
            flush()
            change()
            return
        }
        val from = origin ?: lastPress ?: Offset(b.width / 2f, b.height / 2f)
        val gen = ++generation
        pending += change
        // 立刻取消上一轮尚未完成的截屏请求，避免连点时排队积压多张整屏位图
        capturing?.cancel()
        var enteredTry = false
        capturing = scope.launch {
            enteredTry = true
            // try/finally 包住整个截屏、上屏与等待阶段，确保任何协程取消都不会永久残留 frozen 或漏掉待执行变更
            try {
                val shot = captureWindow(view, b, captureLayer)
                if (gen != generation) {
                    // 这张截图已被更新的点击取代且从未赋给 frozen 上屏，安全立即回收底层硬件缓冲
                    shot?.recycleSafely()
                    return@launch
                }
                capturing = null
                running?.cancel()
                running = coroutineContext[Job]
                if (shot == null) {
                    return@launch
                }
                val chained = frozen != null
                crossfading = fade
                // 两种转场期间配色都一步到位：新画面盖在截图下面，不需要再插值
                isRevealing = true
                frozen = shot
                this@MochiThemeRevealState.origin = from
                fromScale = if (chained) ChainScale else StartScale
                progress.snapTo(0f)
                withFrameNanos { }
                flush()
                withFrameNanos { }
                withFrameNanos { }
                val millis = if (fade) {
                    FadeMillis
                } else if (chained) {
                    ChainMillis
                } else {
                    RevealMillis
                }
                progress.animateTo(1f, tween(millis, easing = if (fade) FadeEasing else RevealEasing))
            } finally {
                if (gen == generation) {
                    capturing = null
                    running = null
                    flush()
                    frozen = null
                    isRevealing = false
                }
            }
        }.also { job ->
            job.invokeOnCompletion { cause ->
                if (!enteredTry && cause != null && gen == generation) {
                    capturing = null
                    running = null
                    flush()
                    frozen = null
                    isRevealing = false
                }
            }
        }
    }

    private fun flush() {
        if (pending.isEmpty()) return
        val changes = pending.toList()
        pending.clear()
        changes.forEach { it() }
    }
}

@Composable
internal expect fun rememberRevealLayer(): GraphicsLayer?

internal expect fun Modifier.recordRevealLayer(layer: GraphicsLayer?): Modifier

internal expect fun HostView.canCaptureReveal(): Boolean

internal expect suspend fun captureWindow(view: HostView, bounds: Rect, layer: GraphicsLayer?): ImageBitmap?

internal expect fun ImageBitmap.recycleSafely()

internal expect fun MochiRuntimeShader.bindRevealShot(shot: ImageBitmap?): Boolean

internal expect fun applyRevealFeather(hole: Paint, glow: Paint, radius: Float): Boolean

/**
 * 更换主题时调用：有 [MochiThemeRevealHost] 时播放展开动画，状态为 `null` 时直接执行 [change]。
 *
 * @param origin 展开的起点，通常是手指位置。
 * @param change 在这里修改主题设置。
 */
public fun MochiThemeRevealState?.revealOrChange(origin: Offset? = null, change: () -> Unit) {
    if (this == null) change() else reveal(origin, change)
}

/**
 * 只有深浅色真的改变时才播放展开动画，否则直接执行 [change]。例如系统是浅色时，从「浅色」切换到「自动」不会播放。
 *
 * @param fromDark 切换前是否为深色。
 * @param toDark 切换后是否为深色。可以用 [ui.feice.mochi.theme.ColorSchemeMode.isDark] 计算。
 * @param origin 展开的起点，通常是手指位置。
 * @param change 在这里修改主题设置。
 */
public fun MochiThemeRevealState?.revealIfShadeChanges(fromDark: Boolean, toDark: Boolean, origin: Offset? = null, change: () -> Unit) {
    if (fromDark != toDark) revealOrChange(origin, change) else change()
}

/** 换整套风格（字体、图标、外观都变）：有状态就原位模糊交叉（[MochiThemeRevealState.crossfade]），没有就直接改 */
public fun MochiThemeRevealState?.crossfadeOrChange(change: () -> Unit) {
    if (this == null) change() else crossfade(change)
}

/** 创建并记住主题切换动画的状态，传给 [MochiThemeRevealHost]。系统关闭动画或减弱动态效果时，切换会立即完成。 */
@Composable
public fun rememberMochiThemeRevealState(): MochiThemeRevealState {
    val scope = rememberCoroutineScope()
    return remember(scope) { MochiThemeRevealState(scope) }
}

/**
 * 切换深浅色或整套主题时，让新画面从手指处展开。包在整个应用外面，通过 [state] 触发。
 *
 * 只改变主题色时不需要它，用 [ui.feice.mochi.theme.animateMochiColorScheme] 让颜色平滑变化即可。
 * Android 8.0 以下没有动画，直接切换。
 *
 * ```kotlin
 * val reveal = rememberMochiThemeRevealState()
 * MochiThemeRevealHost(reveal) {
 *     AppContent(onDarkChange = { dark -> reveal.reveal { settings.dark = dark } })
 * }
 * ```
 *
 * @param state 用来触发切换的状态。
 * @param content 整个应用的内容。
 */
@Composable
public fun MochiThemeRevealHost(state: MochiThemeRevealState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val currentView = LocalView.current
    val layer = rememberRevealLayer()
    state.view = currentView
    state.corners = rememberMochiScreenCorners()
    state.reduceMotion = mochiReduceMotion()
    DisposableEffect(state, currentView, layer) {
        state.view = currentView
        state.captureLayer = layer
        onDispose {
            if (state.view === currentView) {
                state.view = null
                state.captureLayer = null
                state.abortOnResize()
            }
        }
    }
    val revealShader = remember(supportsShaders, usesGlsl) {
        if (supportsShaders) runCatching { RevealShader() }.getOrNull() else null
    }
    val fallbackPainter = remember { FallbackRevealPainter() }
    Box(
        modifier
            .recordRevealLayer(layer)
            .onGloballyPositioned { coords ->
                val nextBounds = coords.boundsInWindow()
                val shot = state.frozen
                // 旋转屏幕、折叠屏展开或分屏调整大小时旧截图坐标已失配，立即结束残影防半屏撕裂
                if (shot != null && (abs(nextBounds.width - shot.width) > 2f || abs(nextBounds.height - shot.height) > 2f)) {
                    state.abortOnResize()
                }
                state.bounds = nextBounds
            }
            .pointerInput(state) {
                // 只记住按下的位置，不消费：揭开的中心默认就在手指那里
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.type == PointerEventType.Press) e.changes.firstOrNull()?.let { state.lastPress = it.position }
                    }
                }
            }
            .drawWithContent {
                val shot = state.frozen
                if (shot == null || state.crossfading) {
                    revealShader?.clearShot()
                    drawContent()
                    return@drawWithContent
                }
                val w = size.width
                val h = size.height
                if (abs(w - shot.width) > 2f || abs(h - shot.height) > 2f) {
                    drawContent()
                    return@drawWithContent
                }
                val p = state.progress.value
                val s = state.fromScale + (1f - state.fromScale) * p
                scale(s, s) { this@drawWithContent.drawContent() }

                val o = state.origin
                val c = state.corners
                val dTl = hypot(o.x, o.y)
                val dTr = hypot(w - o.x, o.y)
                val dBr = hypot(w - o.x, h - o.y)
                val dBl = hypot(o.x, h - o.y)
                val far = max(max(dTl, dTr), max(dBr, dBl))
                val r = far * p
                // 圆的外接方框，碰到屏幕边就贴边
                val rect = Rect(max(0f, o.x - r), max(0f, o.y - r), min(w, o.x + r), min(h, o.y + r))
                if (rect.width <= 0.5f || rect.height <= 0.5f) {
                    drawImage(shot)
                    return@drawWithContent
                }

                val halfMin = min(rect.width, rect.height) / 2f

                // 每个角：洞还没够到那个屏幕角时是圆（半径 r），越接近越收成屏幕的圆角
                fun cornerPx(d: Float, screen: Float): Float {
                    val k = smoothstep(0f, 1f, (r - d * 0.55f) / (d * 0.45f + 1f))
                    return (r + (screen - r) * k).coerceIn(0f, halfMin)
                }

                val tl = cornerPx(dTl, c.topLeft)
                val tr = cornerPx(dTr, c.topRight)
                val br = cornerPx(dBr, c.bottomRight)
                val bl = cornerPx(dBl, c.bottomLeft)
                // 羽化随进度收掉：最后一刻边缘是清楚的，正好就是屏幕的轮廓；图形档位「中」是硬边无光晕
                val soft = MochiGraphics.softReveal
                val feather = if (soft) 20.dp.toPx() * (1f - p) else 0f
                val glow = if (soft && feather > 1f) 0.16f * (1f - p) else 0f

                val brush = if (MochiGraphics.shaders && revealShader != null &&
                    revealShader.update(shot, rect, tl, tr, br, bl, feather, glow)
                ) {
                    revealShader.brush.forBounds(this, 0f, 0f, size.width, size.height)
                } else {
                    null
                }
                if (brush != null) {
                    drawRect(brush = brush)
                } else {
                    fallbackPainter.draw(this, shot, w, h, rect, tl, tr, br, bl, feather, glow)
                }
            },
    ) {
        content()
        // 模糊交叉淡化：底层新主题直接显现（零全屏实时模糊）；
        // 顶层旧截图仅烘焙 1 次静态低清模糊纹理（continuous = false），剩余帧纯 GPU alpha + 微缩放淡出
        val shot = state.frozen
        if (shot != null && state.crossfading) {
            if (MochiGraphics.blur) {
                Canvas(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val p = state.progress.value
                            val s = 1f + CrossfadeScaleDelta * p
                            scaleX = s
                            scaleY = s
                            val a1 = crossfadeBlurredAlpha(p)
                            mochiBlurAlpha(a1, FadeOutBlur)
                        }
                        .mochiBlur(continuous = false) { FadeOutBlur },
                ) { drawImage(shot) }
                Canvas(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val p = state.progress.value
                            val s = 1f + CrossfadeScaleDelta * p
                            scaleX = s
                            scaleY = s
                            alpha = crossfadeSharpAlpha(p)
                        },
                ) { drawImage(shot) }
            } else {
                Canvas(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val p = state.progress.value
                            val s = 1f + CrossfadeScaleDelta * p
                            scaleX = s
                            scaleY = s
                            alpha = (1f - p).coerceIn(0f, 1f)
                        },
                ) { drawImage(shot) }
            }
        }
    }
}

/** 采样旧画面，按四角圆角矩形的距离场挖洞并叠加柔光。 */
private class RevealShader {
    private val shader = MochiRuntimeShader(REVEAL_HOLE_AGSL)
    private var runtimeBrush: RuntimeBrush? = null
    val brush get() = checkNotNull(runtimeBrush)
    private var boundShot: ImageBitmap? = null

    fun update(shot: ImageBitmap, rect: Rect, tl: Float, tr: Float, br: Float, bl: Float, feather: Float, glow: Float): Boolean {
        if (boundShot !== shot) {
            if (!shader.bindRevealShot(shot)) return false
            boundShot = shot
            runtimeBrush = RuntimeBrush(shader)
        }
        shader.setFloatUniform("uRect", rect.left, rect.top, rect.right, rect.bottom)
        shader.setFloatUniform("uCorners", tl, tr, br, bl)
        shader.setFloatUniform("uFeatherGlow", feather, glow)
        return true
    }

    fun clearShot() {
        if (boundShot != null) {
            boundShot = null
            // Skia 的画刷保留了最后一帧的着色器快照，解绑输入时也要释放画刷引用。
            runtimeBrush = null
            shader.bindRevealShot(null)
        }
    }
}

internal const val REVEAL_HOLE_AGSL = """
uniform shader uShot;
uniform float4 uRect;
uniform float4 uCorners;
uniform float2 uFeatherGlow;

half4 main(float2 fragCoord) {
    float2 center = 0.5 * (uRect.xy + uRect.zw);
    float2 halfSize = 0.5 * (uRect.zw - uRect.xy);
    float2 rel = fragCoord - center;
    float r = rel.x > 0.0
        ? (rel.y > 0.0 ? uCorners.z : uCorners.y)
        : (rel.y > 0.0 ? uCorners.w : uCorners.x);
    float2 q = abs(rel) - halfSize + r;
    float d = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;

    float feather = uFeatherGlow.x;
    float halfBand = max(feather * 1.15, 0.5);
    float shotMask = smoothstep(-halfBand, halfBand, d);

    float glowPeak = uFeatherGlow.y;
    float glowA = 0.0;
    if (glowPeak > 0.005 && feather > 1.0) {
        float t = clamp(1.0 - abs(d) / (feather * 1.35), 0.0, 1.0);
        glowA = glowPeak * 0.65 * t * t * (3.0 - 2.0 * t);
    }
    if (shotMask <= 0.0005 && glowA <= 0.0005) {
        return half4(0.0);
    }
    half4 base = uShot.eval(fragCoord) * half(shotMask);
    half ga = half(glowA);
    return half4(ga) + base * (half(1.0) - ga);
}
"""

/** 无着色器时使用 G2 连续圆角路径，洞口与光晕共用量化后的羽化半径。 */
private class FallbackRevealPainter {
    private val layerPaint = Paint()
    private val holePaint = Paint().apply { blendMode = BlendMode.DstOut }
    private val glowPaint = Paint().apply { style = PaintingStyle.Stroke }
    private val hole = Path()
    private var cachedMaskRadius = -1f
    private var hasFeather = false

    fun draw(
        scope: androidx.compose.ui.graphics.drawscope.DrawScope,
        shot: ImageBitmap,
        w: Float,
        h: Float,
        rect: Rect,
        tl: Float,
        tr: Float,
        br: Float,
        bl: Float,
        feather: Float,
        glow: Float,
    ) {
        hole.reset()
        hole.addG2RoundRect(rect, tl, tr, br, bl)
        val radius = if (feather > 0.5f) (feather * 4f).roundToInt() / 4f else 0f
        if (radius != cachedMaskRadius) {
            cachedMaskRadius = radius
            hasFeather = applyRevealFeather(holePaint, glowPaint, radius)
        }
        scope.drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
            scope.drawImage(shot)
            if (!hole.isEmpty) {
                canvas.drawPath(hole, holePaint)
            }
            canvas.restore()
            if (!hole.isEmpty && glow > 0.005f && hasFeather) {
                glowPaint.color = Color.White.copy(alpha = glow)
                glowPaint.strokeWidth = feather
                canvas.drawPath(hole, glowPaint)
            }
        }
    }
}

private const val RevealMillis = 640
private const val FadeMillis = 500
private val FadeOutBlur = 18.dp
private const val CrossfadeBlurInEnd = 0.35f
private const val CrossfadeScaleDelta = 0.015f

internal fun crossfadeSharpAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val blurIn = smoothstep(0f, CrossfadeBlurInEnd, p)
    return ((1f - p) * (1f - blurIn)).coerceIn(0f, 1f)
}

internal fun crossfadeBlurredAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val a2 = crossfadeSharpAlpha(p)
    return (((1f - p) - a2) / (1f - a2).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
}

// 模糊交叉淡化：和配色插值（420ms FastOutSlowIn）差不多的节奏
private val FadeEasing = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)
private const val ChainMillis = 500
private const val StartScale = 0.97f
private const val ChainScale = 0.99f

// 起步快、收尾很长：先冲出去，最后贴着屏幕轮廓慢慢收
private val RevealEasing = CubicBezierEasing(0.3f, 0f, 0.12f, 1f)
