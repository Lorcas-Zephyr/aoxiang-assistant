// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.anim.animateToSteady
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.WindowBackdropDemand
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.mochiWindowBackdropSource
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.BackEventCompat
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.PredictiveBackHandler

// 来源变形（卡片打开整页）的四条弹簧，数值与 0.4.0 相同。收回带一点点回弹。
private val SourceOpenSpring: AnimationSpec<Float> = MochiSprings.smooth(350, visibilityThreshold = 0.0002f)
private val SourceOpenMoveSpring: AnimationSpec<Float> = MochiSprings.smooth(375, visibilityThreshold = 0.0002f)
private val SourceCloseSpring: AnimationSpec<Float> = MochiSprings.smooth(350, extraBounce = 0.1, visibilityThreshold = 0.00002f)

/** 圆角单独走的弹簧：不回弹。 */
private val DefaultClipSpring: AnimationSpec<Float> = MochiSprings.smooth(350, visibilityThreshold = 0.0002f)

/**
 * 打开、返回和取消返回时的动画参数。只需要更换动画样式时，用 [MochiPageTransition]。
 *
 * @property open 从卡片展开成页面时，大小变化的动画。
 * @property close 页面缩回卡片时，大小变化的动画。
 * @property cancel 取消返回手势后，页面恢复原位的动画。
 * @property underScale 从卡片展开时，下面的页面缩到多大。`1f` 表示不缩小。
 * @property backScale 返回手势拖到底时，页面缩到多大。
 * @property scrim 普通打开时，盖在下面页面上的颜色。
 * @property backdrop 从卡片展开时，露出的底色。
 * @property push 普通打开和返回的动画。
 * @property pushBackdrop 普通打开时，露出的底色。
 * @property openMove 从卡片展开成页面时，位置变化的动画。
 * @property closeMove 页面缩回卡片时，位置变化的动画。
 * @property sourceScrim 从卡片展开时，盖在下面页面上的颜色。
 */
@Immutable
public data class MochiNavSpec(
    val open: AnimationSpec<Float>,
    val close: AnimationSpec<Float>,
    val cancel: AnimationSpec<Float>,
    val underScale: Float = 1f,
    val backScale: Float = 0.86f,
    val scrim: Color = Color.Black.copy(alpha = 0.18f),
    val backdrop: Color = Color.Black,
    val push: AnimationSpec<Float> = MochiMotionTokens.Page,
    val pushBackdrop: Color = Color.Unspecified,
    val openMove: AnimationSpec<Float> = SourceOpenMoveSpring,
    val closeMove: AnimationSpec<Float> = SourceCloseSpring,
    val sourceScrim: Color = Color.Black.copy(alpha = 0.36f),
)

/** 页面打开、返回及手势取消时的转场参数。 */
public object MochiNavDefaults {
    /** 创建页面动画的参数，默认颜色取自当前主题。每一项的含义见 [MochiNavSpec]。 */
    @Composable
    public fun spec(
        open: AnimationSpec<Float> = SourceOpenSpring,
        close: AnimationSpec<Float> = SourceCloseSpring,
        cancel: AnimationSpec<Float> = MochiMotions.responseSpring(0.35f, 1f),
        underScale: Float = 1f,
        backScale: Float = 0.86f,
        scrim: Color = Color.Black.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.4f else 0.18f),
        backdrop: Color = Color.Black,
        push: AnimationSpec<Float> = MochiMotionTokens.Page,
        pushBackdrop: Color = MochiDefaults.groupedBackground(),
        openMove: AnimationSpec<Float> = SourceOpenMoveSpring,
        closeMove: AnimationSpec<Float> = SourceCloseSpring,
        sourceScrim: Color = Color.Black.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.6f else 0.36f),
    ): MochiNavSpec = remember(
        open, close, cancel, underScale, backScale, scrim, backdrop, push, pushBackdrop, openMove, closeMove, sourceScrim,
    ) {
        MochiNavSpec(open, close, cancel, underScale, backScale, scrim, backdrop, push, pushBackdrop, openMove, closeMove, sourceScrim)
    }

    /** 当前运行平台的默认页面转场预设（Android 与 Desktop 均为 [MochiPageTransition.IosPush]）。 */
    public fun defaultTransition(): MochiPageTransition = MochiPageTransition.PlatformDefault
}

/**
 * 显示 [navigator] 当前的页面，并处理打开、返回和返回手势的动画。通常在应用根部、`MochiTheme` 里面使用一次。
 * 想自己保存页面列表，或用数据类表示页面时，用 [MochiNavDisplay]。
 *
 * ```kotlin
 * val navigator = rememberMochiNavigator("home")
 * MochiNavHost(navigator) { route ->
 *     when (route) {
 *         "home" -> HomePage(onOpenSettings = { navigator.push("settings") })
 *         "settings" -> SettingsPage()
 *     }
 * }
 * ```
 *
 * @param navigator 保存页面列表，并用来打开和返回页面。
 * @param spec 打开和返回的动画参数。
 * @param corners 屏幕的圆角。传 `null` 时自动获取。
 * @param predictiveBack 返回手势是否实时跟随手指。
 * @param windowGlass 菜单和面板的玻璃是否取用整页画面。页面里有 `WebView` 等原生视图时传 `false`，否则部分设备会崩溃。
 * @param content 根据路由显示页面。
 */
@Composable
public fun MochiNavHost(
    navigator: MochiNavigator,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    content: @Composable (route: String) -> Unit,
) {
    MochiNavHostImpl(
        navigator = navigator,
        defaultTransition = MochiNavDefaults.defaultTransition(),
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        durationScale = 1f,
        pageTransition = null,
        content = content,
    )
}

/**
 * 可以为不同页面指定不同动画的 [MochiNavHost]。
 *
 * @param navigator 保存页面列表，并用来打开和返回页面。
 * @param pageTransition 根据路由返回动画。返回 `null` 时使用 [defaultTransition]。
 * @param spec 打开和返回的动画参数。
 * @param corners 屏幕的圆角。传 `null` 时自动获取。
 * @param predictiveBack 返回手势是否实时跟随手指。
 * @param windowGlass 菜单和面板的玻璃是否取用整页画面。页面里有 `WebView` 等原生视图时传 `false`，否则部分设备会崩溃。
 * @param defaultTransition 默认的页面动画。
 * @param durationScale 动画时长的倍数，`2f` 表示放慢一倍。
 * @param content 根据路由显示页面。
 */
@Composable
public fun MochiNavHost(
    navigator: MochiNavigator,
    pageTransition: (route: String) -> MochiPageTransition?,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    defaultTransition: MochiPageTransition = MochiNavDefaults.defaultTransition(),
    durationScale: Float = 1f,
    content: @Composable (route: String) -> Unit,
) {
    MochiNavHostImpl(
        navigator = navigator,
        defaultTransition = defaultTransition,
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        durationScale = durationScale,
        pageTransition = pageTransition,
        content = content,
    )
}

/**
 * 可以更换默认动画的 [MochiNavHost]。
 *
 * @param navigator 保存页面列表，并用来打开和返回页面。
 * @param defaultTransition 默认的页面动画。
 * @param spec 打开和返回的动画参数。
 * @param corners 屏幕的圆角。传 `null` 时自动获取。
 * @param predictiveBack 返回手势是否实时跟随手指。
 * @param windowGlass 菜单和面板的玻璃是否取用整页画面。页面里有 `WebView` 等原生视图时传 `false`，否则部分设备会崩溃。
 * @param durationScale 动画时长的倍数，`2f` 表示放慢一倍。
 * @param pageTransition 根据路由返回动画。返回 `null` 时使用 [defaultTransition]。
 * @param content 根据路由显示页面。
 */
@Composable
public fun MochiNavHost(
    navigator: MochiNavigator,
    defaultTransition: MochiPageTransition,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    durationScale: Float = 1f,
    pageTransition: ((route: String) -> MochiPageTransition?)? = null,
    content: @Composable (route: String) -> Unit,
) {
    MochiNavHostImpl(
        navigator = navigator,
        defaultTransition = defaultTransition,
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        durationScale = durationScale,
        pageTransition = pageTransition,
        content = content,
    )
}

@Composable
internal fun MochiNavHostImpl(
    navigator: MochiNavigator,
    defaultTransition: MochiPageTransition,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    durationScale: Float = 1f,
    pageTransition: ((route: String) -> MochiPageTransition?)? = null,
    keyedContent: (@Composable (key: Any) -> Unit)? = null,
    content: @Composable (route: String) -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    val screenCorners = rememberMochiScreenCorners()
    val surface = LocalMochiNavSurface.current
    val scope = rememberCoroutineScope()
    val graphicsContext = LocalGraphicsContext.current
    val geo = remember(navigator) { NavGeometry(navigator) }
    geo.spec = spec
    geo.isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    navigator.hostDefaultTransition = defaultTransition
    navigator.hostPageTransition = pageTransition
    SideEffect {
        navigator.hostDefaultTransition = defaultTransition
        navigator.hostPageTransition = pageTransition
    }
    val effectiveDurationScale by rememberUpdatedState(
        (if (durationScale.isFinite()) durationScale.coerceAtLeast(0f) else 1f) * navigator.durationScale,
    )
    val framePeriod = rememberFramePeriodNanos()
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val isDarkTheme = MochiTheme.colorScheme.isDark
    val pushBackdrop = spec.pushBackdrop.takeOrElse { MochiDefaults.groupedBackground() }
    val density = LocalDensity.current
    val contentBlurPx = with(density) { ContentBlur.toPx() }
    geo.defaultCorners = corners ?: screenCorners
    geo.enclosingCorners = if (corners == null) surface?.corners else null
    geo.glassOpaque = surface?.takeIf { it.glass != null }?.opaque
    geo.inPanel = surface != null
    geo.fallbackCorner = if (corners == null && surface == null && platformUsesSlideFallbackCorner) {
        with(density) { SlideFallbackCorner.toPx() }
    } else {
        0f
    }

    DisposableEffect(navigator, graphicsContext) {
        onDispose {
            navigator.entries.forEach { it.callerSnapshot?.dispose(graphicsContext) }
            geo.hostCoords = null
        }
    }

    NavOrphanStateCleaner(navigator, holder)
    // 嵌套宿主：所在的页被盖住或正在退场时让出返回，否则它会抢走上面那页的返回手势
    val outerNavigator = LocalMochiNavigator.current
    val outerEntry = LocalMochiNavEntry.current
    val outerActive = LocalNavPageActive.current
    val hostActive by remember(outerNavigator, outerEntry, outerActive) {
        derivedStateOf {
            outerActive() &&
                (outerNavigator == null || outerEntry == null || outerNavigator.entries.lastOrNull { !it.closing } === outerEntry)
        }
    }
    val pageActive = remember { { hostActive } }
    val canPop by remember(navigator) { derivedStateOf { hostActive && navigator.canPop } }
    BackHandler(enabled = !predictiveBack && canPop) { navigator.pop() }
    PredictiveBackHandler(enabled = predictiveBack && canPop) { events ->
        val e = navigator.entries.lastOrNull { !it.closing }
        if (e == null || navigator.under(e) == null) {
            events.collect { }
            return@PredictiveBackHandler
        }
        val leaving = navigator.entries.lastOrNull()?.takeIf { it.closing }
        val queued = leaving != null && (leaving.source != null || e.source != null)
        val hasSource = e.source != null
        val sharedBarSlide = !hasSource && !queued && navigator.effectiveTransition(e).usesSharedTopBar
        var initialized = false
        var startY = Float.NaN
        var lastP = 0f
        var lastT = 0L
        var vel = 0f
        e.backActive = true
        try {
            events.collect { ev ->
                if (!initialized) {
                    initialized = true
                    startY = ev.touchY
                    if (!queued) {
                        if (sharedBarSlide) {
                            e.beginBarMotion(returning = true)
                            e.barMotion.takeOver(slideProgress(e))
                        } else if (!hasSource) {
                            e.beginSlideMotion(returning = true)
                        }
                    }
                }
                e.backEdge = ev.swipeEdge
                e.backDy = ev.touchY - startY
                val p = ev.progress.coerceIn(0f, 1f)
                val t = System.nanoTime()
                if (lastT != 0L) {
                    val dt = (t - lastT) / 1e9f
                    if (dt > 0f && dt <= 0.2f) {
                        vel = ui.feice.mochi.utils.lerp(vel, (p - lastP) / dt, 0.5f)
                    } else if (dt > 0.2f) {
                        vel = 0f
                    }
                }
                lastP = p
                lastT = t
                if (!queued) {
                    e.back.snapTo(p)
                    if (sharedBarSlide) {
                        e.barMotion.dragTo(slideProgress(e))
                    }
                }
            }
            if (e in navigator.entries && !e.closing) {
                if (!hasSource && !queued) {
                    val pv = slideProgress(e)
                    e.progress.snapTo(pv)
                    e.back.snapTo(0f)
                    val activeVel = if (lastT != 0L && (System.nanoTime() - lastT) <= 120_000_000L) {
                        vel.coerceAtLeast(0f)
                    } else {
                        0f
                    }
                    e.releaseVelocity = -SlideBackFollow * activeVel
                }
                navigator.pop()
                if (!e.closing) scope.launch { reopenIfKept(e, navigator, geo, framePeriod, effectiveDurationScale, reduceMotion) }
            }
        } catch (c: CancellationException) {
            if (!queued && e in navigator.entries && !e.closing) {
                val mult = effectiveDurationScale
                val instant = reduceMotion || mult <= 0f
                scope.launch {
                    e.beginAnimating()
                    try {
                        coroutineScope {
                            if (sharedBarSlide) {
                                launch {
                                    e.barMotion.animateTo(1f, framePeriod, durationMultiplier = mult)
                                }
                            }
                            if (instant) {
                                e.back.snapTo(0f)
                            } else {
                                e.back.animateWallClock(0f, geo.spec.cancel, durationMultiplier = mult)
                            }
                        }
                    } finally {
                        e.endAnimating()
                    }
                }
            }
            throw c
        } finally {
            e.backActive = false
        }
    }

    val windowBackdrop = if (windowGlass && surface == null && LocalGlassSources.current.window == null && MochiTheme.materials.anyGlass) {
        rememberMochiBackdrop(MochiDefaults.groupedBackground())
    } else {
        null
    }
    val demand = remember(windowBackdrop) { WindowBackdropDemand() }
    val windowSource = remember(windowBackdrop, demand) { windowBackdrop?.let { GlassSource(it.layer, it.face, demand) } }
    val currentGlassSources = LocalGlassSources.current
    val providedGlassSources = remember(currentGlassSources, windowSource) {
        currentGlassSources.copy(window = windowSource ?: currentGlassSources.window)
    }
    val barScratch = remember(navigator) { SharedBarScratch() }
    val barFrameState = remember(navigator, contentBlurPx, barScratch) {
        derivedStateOf {
            val w = geo.size.width
            if (w <= 0f || !navigator.hasSlideTransition) null else sharedBarFrame(navigator, w, contentBlurPx, barScratch)
        }
    }

    CompositionLocalProvider(
        LocalMochiNavigator provides navigator,
        LocalMochiNavSurface provides null,
        LocalMochiPredictiveBack provides predictiveBack,
        LocalGlassSources provides providedGlassSources,
    ) {
        Box(
            modifier
                .fillMaxSize()
                .onGloballyPositioned { geo.hostCoords = it }
                .then(
                    if (surface == null) {
                        Modifier.drawWithContent {
                            if (navigator.isTransitioning) {
                                clipRect { this@drawWithContent.drawContent() }
                            } else {
                                drawContent()
                            }
                        }
                    } else {
                        Modifier
                            .layout { measurable, constraints ->
                                val h = if (navigator.isTransitioning) surface.height() else constraints.maxHeight
                                val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                                layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
                            }
                            .drawWithContent {
                                if (!navigator.isTransitioning) {
                                    drawContent()
                                    return@drawWithContent
                                }
                                val visibleH = surface.height().toFloat()
                                if (visibleH < size.height - 0.5f) {
                                    clipRect(bottom = visibleH) { this@drawWithContent.drawContent() }
                                } else {
                                    drawContent()
                                }
                            }
                    },
                )
                .onSizeChanged { geo.size = it.toSize() }
                .drawBehind {
                    val hasStackedSheet = navigator.entries.any {
                        it.source == null && navigator.under(it) != null && !navigator.effectiveTransition(it).hidesUnderlyingAtRest
                    }
                    if (!navigator.isTransitioning && !hasStackedSheet) return@drawBehind
                    drawRect(
                        resolveNavCanvasColor(
                            navigator = navigator,
                            geo = geo,
                            pushBackdrop = pushBackdrop,
                            isDarkTheme = isDarkTheme,
                            hasStackedSheet = hasStackedSheet,
                        ),
                    )
                },
        ) {
            WindowBackdropHost(
                backdrop = windowBackdrop,
                demand = demand,
                navigator = navigator,
                geo = geo,
                pushBackdrop = pushBackdrop,
                isDarkTheme = isDarkTheme,
            ) {
                val entries = navigator.entries
                val n = entries.size
                var first = (n - 2).coerceAtLeast(0)
                while (first > 0 &&
                    (entries[first + 1].inTransition || !navigator.effectiveTransition(entries[first + 1]).hidesUnderlyingAtRest)
                ) {
                    first--
                }
                for (i in 0 until n) {
                    val e = entries[i]
                    key(e.id) {
                        val steadyVel = e.steadyVel
                        LaunchedEffect(e) {
                            snapshotFlow { e.backActive }.collect { active ->
                                if (active) steadyVel.fill(0f)
                            }
                        }
                        if (i >= first) {
                            if (e.source != null) {
                                val showSourceScrim by remember(e, geo) {
                                    derivedStateOf { !e.callerTargetLost && !geo.isHidden(e) && geo.nav.under(e) != null }
                                }
                                if (showSourceScrim) {
                                    Spacer(
                                        Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {}
                                            .drawBehind { geo.drawSourceScrimUnder(e, this) },
                                    )
                                }
                            }
                            EntryLayer(e, geo, surface, framePeriod, pushBackdrop) {
                                holder.SaveableStateProvider(e.id) {
                                    CompositionLocalProvider(LocalMochiNavEntry provides e, LocalNavPageActive provides pageActive) {
                                        val pageKey = e.pageKey
                                        if (keyedContent != null && pageKey != null) keyedContent(pageKey) else content(e.route)
                                    }
                                }
                            }
                            val showSlideScrim by remember(e, geo) {
                                derivedStateOf { !geo.inPanel && !geo.isHidden(e) && geo.hasActiveSlideScrimOver(e) }
                            }
                            if (showSlideScrim) {
                                Spacer(
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { geo.applySlideScrimLayer(e, this) }
                                        .drawBehind { geo.drawSlideScrimOverlay(e, this) },
                                )
                            }
                        }
                        LaunchedEffect(e, e.closing, e.callerTargetLost) {
                            val slide = e.source == null
                            val tr = navigator.effectiveTransition(e)
                            val useSharedBar = slide && tr.usesSharedTopBar
                            val isMaterialMorph = !slide && tr == MochiPageTransition.MaterialContainerTransform
                            val isCardLiftMorph = !slide && tr == MochiPageTransition.MochiCardLift
                            val openScaleSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Present
                                else -> geo.spec.open
                            }
                            val closeScaleSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                else -> geo.spec.close
                            }
                            val openMoveSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Present
                                else -> geo.spec.openMove
                            }
                            val closeMoveSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                else -> geo.spec.closeMove
                            }
                            val turnV = if (e.turnVelocity != 0f) e.turnVelocity else steadyVel[0]
                            val turnMoveV = if (e.turnMoveVelocity != 0f) e.turnMoveVelocity else steadyVel[1]
                            val turnClipV = if (e.turnClipVelocity != 0f) e.turnClipVelocity else steadyVel[2]
                            e.turnVelocity = 0f
                            e.turnMoveVelocity = 0f
                            e.turnClipVelocity = 0f
                            val openClipSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                geo.spec.open is SpringSpec<*> -> DefaultClipSpring
                                else -> geo.spec.open
                            }
                            val closeClipSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                geo.spec.close is SpringSpec<*> -> DefaultClipSpring
                                else -> geo.spec.close
                            }

                            if (!e.closing) {
                                if (e.progress.value == 0f && !e.started && !reduceMotion) {
                                    // 来源变形的时钟自己不跳帧，等一帧回稳即可；侧推按墙上时间走，要多等一会儿
                                    if (slide) awaitNavFrameSettle(framePeriod) else awaitFrameSettle(framePeriod)
                                }
                                if (e.closing) return@LaunchedEffect
                                if (useSharedBar) {
                                    e.beginBarMotion(returning = false)
                                } else if (slide) {
                                    e.beginSlideMotion(returning = false)
                                    e.barMotion.snapTo(1f)
                                }
                                e.started = true
                                if (!slide) geo.ensureCallerSnapshot(e)
                                val mult = effectiveDurationScale
                                if (reduceMotion || mult <= 0f) {
                                    steadyVel.fill(0f)
                                    e.move.snapTo(1f)
                                    e.clip.snapTo(1f)
                                    e.progress.snapTo(1f)
                                    if (slide) e.barMotion.snapTo(1f)
                                    e.clipIndependent = false
                                    return@LaunchedEffect
                                }
                                e.beginAnimating()
                                try {
                                    if (slide) {
                                        val enterSpec = tr.enterSpring(geo.spec)
                                        if (e.progress.value != 1f || (useSharedBar && !e.barMotion.atRest(1f)) || turnV != 0f) {
                                            coroutineScope {
                                                if (useSharedBar) {
                                                    launch {
                                                        e.barMotion.animateTo(1f, framePeriod, durationMultiplier = mult)
                                                    }
                                                }
                                                e.progress.animateWallClock(
                                                    targetValue = 1f,
                                                    animationSpec = enterSpec,
                                                    initialVelocity = turnV,
                                                    durationMultiplier = mult,
                                                )
                                            }
                                        }
                                        if (!e.closing && !e.backActive && e.progress.value == 1f &&
                                            (!useSharedBar || e.barMotion.atRest(1f))
                                        ) {
                                            steadyVel.fill(0f)
                                        }
                                    } else {
                                        if (!e.clipIndependent) {
                                            e.clip.snapTo(effectiveClip(e))
                                            e.clipIndependent = true
                                        }
                                        val reversingFade = e.fadeClosing
                                        if (reversingFade) {
                                            geo.turnFade(e, closing = false)
                                            e.fade.snapTo(0f)
                                        }
                                        coroutineScope {
                                            if (reversingFade) {
                                                launch {
                                                    e.fade.animateWallClock(
                                                        targetValue = 1f,
                                                        animationSpec = MochiMotionTokens.Fade,
                                                        durationMultiplier = mult,
                                                    )
                                                }
                                            }
                                            if (e.move.value != 1f || turnMoveV != 0f) {
                                                launch {
                                                    e.move.animateToSteady(
                                                        1f,
                                                        openMoveSpec,
                                                        turnMoveV,
                                                        framePeriod,
                                                        durationMultiplier = mult,
                                                    ) {
                                                        steadyVel[1] = it
                                                    }
                                                }
                                            }
                                            if (e.clip.value != 1f || turnClipV != 0f) {
                                                launch {
                                                    e.clip.animateToSteady(
                                                        1f,
                                                        openClipSpec,
                                                        turnClipV,
                                                        framePeriod,
                                                        durationMultiplier = mult,
                                                    ) {
                                                        steadyVel[2] = it
                                                    }
                                                }
                                            }
                                            if (e.progress.value != 1f || turnV != 0f) {
                                                e.progress.animateToSteady(
                                                    1f,
                                                    openScaleSpec,
                                                    turnV,
                                                    framePeriod,
                                                    durationMultiplier = mult,
                                                ) {
                                                    steadyVel[0] = it
                                                }
                                            }
                                        }
                                        if (!e.closing && !e.backActive &&
                                            e.progress.value == 1f && e.move.value == 1f && e.clip.value == 1f
                                        ) {
                                            steadyVel.fill(0f)
                                            e.clipIndependent = false
                                        }
                                    }
                                } finally {
                                    if (e.backActive) steadyVel.fill(0f)
                                    e.endAnimating()
                                }
                                return@LaunchedEffect
                            }

                            val mult = effectiveDurationScale
                            if (reduceMotion || mult <= 0f) {
                                steadyVel.fill(0f)
                                e.progress.snapTo(0f)
                                if (slide) e.barMotion.snapTo(0f)
                                e.move.snapTo(0f)
                                e.clip.snapTo(0f)
                                e.back.snapTo(0f)
                                if (!e.closing) return@LaunchedEffect
                                navigator.remove(e)
                                holder.removeState(e.id)
                                navigator.onClosed()
                                return@LaunchedEffect
                            }
                            if (slide) {
                                val v = e.releaseVelocity
                                e.releaseVelocity = 0f
                                val initV = if (v != 0f) v else turnV
                                val exitSpec = tr.exitSpring(geo.spec)
                                e.beginAnimating()
                                try {
                                    coroutineScope {
                                        if (useSharedBar) {
                                            launch {
                                                e.barMotion.animateTo(0f, framePeriod, v, durationMultiplier = mult)
                                            }
                                        } else {
                                            e.barMotion.snapTo(0f)
                                        }
                                        e.progress.animateWallClock(0f, exitSpec, initialVelocity = initV, durationMultiplier = mult)
                                    }
                                } finally {
                                    e.endAnimating()
                                }
                                if (!e.closing) return@LaunchedEffect
                                navigator.remove(e)
                                holder.removeState(e.id)
                                navigator.onClosed()
                                return@LaunchedEffect
                            }

                            if (e.callerTargetLost) {
                                steadyVel.fill(0f)
                                e.progress.snapTo(0f)
                                e.move.snapTo(0f)
                                e.clip.snapTo(0f)
                                e.back.snapTo(0f)
                                e.callerReturnStarted = false
                                snapshotFlow { !e.callerGestureActive || !e.closing }.first { it }
                                if (!e.closing) return@LaunchedEffect
                                navigator.remove(e)
                                holder.removeState(e.id)
                                navigator.onClosed()
                                return@LaunchedEffect
                            }

                            val snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
                            var side = e.callerSideExit
                            if (side == null && !e.callerReturnStarted) {
                                if (snap != null) {
                                    if (!snap.hasVisibleCaller(geo.size)) {
                                        withFrameNanos { }
                                    }
                                    if (!e.closing) return@LaunchedEffect
                                    if (!snap.hasVisibleCaller(geo.size)) {
                                        side = CallerSideExit(e.move.value, e.progress.value, effectiveClip(e)).also {
                                            e.callerSideExit = it
                                        }
                                    } else {
                                        snap.beginReturn(e.move.value, geo.currentVisualTopLeft(e))
                                        e.callerReturnStarted = true
                                    }
                                } else {
                                    side = CallerSideExit(e.move.value, e.progress.value, effectiveClip(e)).also {
                                        e.callerSideExit = it
                                    }
                                }
                            }

                            e.beginAnimating()
                            try {
                                if (side != null) {
                                    val sv = e.sideExitVelocity
                                    e.sideExitVelocity = 0f
                                    side.progress.animateWallClock(1f, geo.spec.push, initialVelocity = sv, durationMultiplier = mult)
                                } else {
                                    if (!e.clipIndependent) {
                                        e.clip.snapTo(effectiveClip(e))
                                        e.clipIndependent = true
                                    }
                                    geo.turnFade(e, closing = true)
                                    e.fade.snapTo(0f)
                                    coroutineScope {
                                        launch {
                                            e.fade.animateWallClock(
                                                targetValue = 1f,
                                                animationSpec = MochiMotionTokens.Fade,
                                                durationMultiplier = mult,
                                            )
                                        }
                                        if (e.back.value != 0f) {
                                            launch {
                                                e.back.animateWallClock(0f, closeScaleSpec, durationMultiplier = mult)
                                            }
                                        }
                                        launch {
                                            e.move.animateToSteady(0f, closeMoveSpec, turnMoveV, framePeriod, durationMultiplier = mult) {
                                                steadyVel[1] = it
                                            }
                                        }
                                        launch {
                                            e.clip.animateToSteady(0f, closeClipSpec, turnClipV, framePeriod, durationMultiplier = mult) {
                                                steadyVel[2] = it
                                            }
                                        }
                                        e.progress.animateToSteady(0f, closeScaleSpec, turnV, framePeriod, durationMultiplier = mult) {
                                            steadyVel[0] = it
                                        }
                                    }
                                }
                            } finally {
                                e.endAnimating()
                            }

                            snapshotFlow { !e.callerGestureActive || !e.closing }.first { it }
                            if (!e.closing) return@LaunchedEffect
                            navigator.remove(e)
                            holder.removeState(e.id)
                            navigator.onClosed()
                        }
                    }
                }
            }
            val barGlass = rememberGlassFill(GlassRole.Control, windowSource)
            val barFrameProvider = remember(barFrameState) { { barFrameState.value } }
            NavGlassMotionObserver(navigator)
            NavSharedBarGlassHost(barFrameProvider, barGlass)
            val barPaths = remember { BarPathCache() }
            Spacer(
                Modifier.fillMaxSize().drawBehind {
                    geo.drawShared(this)
                    geo.drawOccluders(this)
                    drawSharedBarFrame(barFrameState.value, barPaths, glass = true)
                },
            )
        }
    }
}

/** 应用拦下返回、没有从列表里移除这一页时，把跟手拖开的页面弹回原位。列表可能晚一两帧才变，先等一下 */
internal suspend fun reopenIfKept(
    e: MochiNavEntry,
    navigator: MochiNavigator,
    geo: NavGeometry,
    framePeriodNanos: Long,
    durationMultiplier: Float,
    reduceMotion: Boolean,
) {
    repeat(KeptPageWaitFrames) { withFrameNanos { } }
    if (e.closing || e.backActive || e !in navigator.entries) return
    e.releaseVelocity = 0f
    e.beginAnimating()
    try {
        if (reduceMotion || durationMultiplier <= 0f) {
            if (e.source == null) {
                e.progress.snapTo(1f)
                e.barMotion.snapTo(1f)
            }
            e.back.snapTo(0f)
            return
        }
        coroutineScope {
            if (e.source == null) {
                val transition = navigator.effectiveTransition(e)
                if (transition.usesSharedTopBar) {
                    launch { e.barMotion.animateTo(1f, framePeriodNanos, durationMultiplier = durationMultiplier) }
                }
                launch { e.progress.animateWallClock(1f, transition.enterSpring(geo.spec), durationMultiplier = durationMultiplier) }
            }
            launch { e.back.animateWallClock(0f, geo.spec.cancel, durationMultiplier = durationMultiplier) }
        }
    } finally {
        e.endAnimating()
    }
}

private const val KeptPageWaitFrames = 3

/** 按墙钟时间推进原生 [Animatable.animateTo]（不限单帧步长，掉帧不变慢），同时支持 [durationMultiplier] 慢放倍率。 */
internal suspend fun Animatable<Float, AnimationVector1D>.animateWallClock(
    targetValue: Float,
    animationSpec: AnimationSpec<Float>,
    initialVelocity: Float = 0f,
    durationMultiplier: Float = 1f,
) {
    val safeVel = if (initialVelocity.isFinite()) initialVelocity else 0f
    val mult = if (durationMultiplier.isFinite()) durationMultiplier.coerceAtLeast(0f) else 1f
    val baseScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
    val effectiveScale = baseScale * mult
    if (effectiveScale <= 0f) {
        snapTo(targetValue)
        return
    }
    if (mult == 1f) {
        animateTo(targetValue, animationSpec, initialVelocity = safeVel)
    } else {
        withContext(NavWallClockDurationScale(effectiveScale)) {
            animateTo(targetValue, animationSpec, initialVelocity = safeVel)
        }
    }
}

private class NavWallClockDurationScale(override val scaleFactor: Float) : MotionDurationScale

private suspend fun awaitNavFrameSettle(framePeriodNanos: Long) {
    if ((currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f) return
    val steady = framePeriodNanos * 3 / 2
    val start = withFrameNanos { it }
    var last = start
    var frames = 0
    while (true) {
        val t = withFrameNanos { it }
        frames++
        val dt = t - last
        last = t
        if (frames >= NavSettleMinFrames && (dt <= steady || t - start >= NavSettleMaxNanos)) return
    }
}

private const val NavSettleMinFrames = 1
private const val NavSettleMaxNanos = 48_000_000L

@Composable
private fun NavOrphanStateCleaner(navigator: MochiNavigator, holder: SaveableStateHolder) {
    LaunchedEffect(navigator, holder) {
        snapshotFlow { navigator.orphanedIds.size }.collect { count ->
            if (count > 0) {
                val ids = navigator.orphanedIds.toList()
                navigator.orphanedIds.clear()
                for (id in ids) holder.removeState(id)
            }
        }
    }
}

@Composable
private fun NavGlassMotionObserver(navigator: MochiNavigator) {
    GlassMotionWhile(navigator.isTransitioning)
}

@Composable
private fun NavSharedBarGlassHost(barFrame: () -> SharedBarFrame?, barGlass: GlassFill?) {
    if (glassOn(GlassRole.Control)) SharedBarGlass(barFrame, barGlass)
}

private fun resolveNavCanvasColor(
    navigator: MochiNavigator,
    geo: NavGeometry,
    pushBackdrop: Color,
    isDarkTheme: Boolean,
    hasStackedSheet: Boolean,
): Color {
    val entries = navigator.entries
    val topEntry = entries.lastOrNull()
    val topTr = topEntry?.let { navigator.effectiveTransition(it) }
    val useBlackRecess = hasStackedSheet ||
        (
            entries.any { it.source != null && it.inTransition } &&
                (geo.spec.underScale < 0.999f || topTr == MochiPageTransition.IosZoom)
            )
    if (useBlackRecess) return geo.spec.backdrop
    if (topEntry == null || topTr == null) return pushBackdrop
    if (topEntry.source == null && (
            topTr == MochiPageTransition.IosPush ||
                topTr == MochiPageTransition.DesktopVertical ||
                topTr == MochiPageTransition.IosCover ||
                topTr == MochiPageTransition.IosZoom
            )
    ) {
        return pushBackdrop
    }
    val underEntry = navigator.under(topEntry)
    val underBg = underEntry?.pageBackground?.takeOrElse { pushBackdrop } ?: pushBackdrop
    val topBg = topEntry.pageBackground.takeOrElse { pushBackdrop }
    if (topEntry.source == null && underEntry != null && topTr.recessesUnderlyingInDepth) {
        return lerp(underBg, Color.Black, if (isDarkTheme) 0.42f else 0.14f)
    }
    val cover = if (underEntry != null) slideProgress(topEntry).coerceIn(0f, 1f) else 1f
    return lerp(underBg, topBg, cover)
}

@Composable
private fun WindowBackdropHost(
    backdrop: MochiBackdrop?,
    demand: WindowBackdropDemand,
    navigator: MochiNavigator,
    geo: NavGeometry,
    pushBackdrop: Color,
    isDarkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val capture = backdrop != null && (
        demand.hasReaders ||
            (navigator.hasSlideTransition && glassOn(GlassRole.Control) && navigator.hasSharedBarGlassInSlideChain())
        )
    val density = LocalDensity.current
    val statusBars = WindowInsets.statusBars
    val extraBarStripPx = with(density) { 148.dp.roundToPx() }
    val captureMaxHeightPx = remember(demand, density, statusBars, extraBarStripPx) {
        {
            if (demand.hasReaders) Int.MAX_VALUE else statusBars.getTop(density) + extraBarStripPx
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .mochiWindowBackdropSource(backdrop, capture, captureMaxHeightPx)
            .drawBehind {
                if (!capture || !navigator.isTransitioning) return@drawBehind
                val topEntry = navigator.entries.lastOrNull() ?: return@drawBehind
                val topTr = navigator.effectiveTransition(topEntry)
                val needsCanvasInBackdrop = topEntry.source == null && (
                    topTr == MochiPageTransition.MaterialFadeThrough ||
                        topTr == MochiPageTransition.MaterialSharedAxisX ||
                        topTr == MochiPageTransition.MaterialSharedAxisY ||
                        topTr == MochiPageTransition.MaterialSharedAxisZ
                    )
                if (!needsCanvasInBackdrop) return@drawBehind
                drawRect(
                    resolveNavCanvasColor(
                        navigator = navigator,
                        geo = geo,
                        pushBackdrop = pushBackdrop,
                        isDarkTheme = isDarkTheme,
                        hasStackedSheet = false,
                    ),
                )
            },
    ) {
        content()
    }
}

@Composable
private fun EntryLayer(
    e: MochiNavEntry,
    geo: NavGeometry,
    surface: MochiNavSurface?,
    framePeriod: Long,
    pushBackdrop: Color,
    content: @Composable () -> Unit,
) {
    val graphicsContext = LocalGraphicsContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val defaultPageBackdrop = MochiDefaults.groupedBackground()
    val revealShapePair = remember { RevealBoundsShapePair() }

    val hasCoverReaders by remember(e, geo) {
        derivedStateOf {
            e.source != null && e.inTransition &&
                !e.callerTargetLost && e.callerSideExit == null &&
                (geo.nav.under(e)?.coverReaderCount ?: 0) > 0 &&
                geo.needsCover(e)
        }
    }
    val cover = if (hasCoverReaders && glassOn(GlassRole.Bar)) rememberGraphicsLayer() else null
    val hasHiddenBars by remember(e, geo) { derivedStateOf { geo.nav.hasHiddenHandlesFor(e) } }
    val showOverLayer by remember(e, geo) {
        derivedStateOf {
            e.inTransition ||
                geo.nav.above(e)?.let { it.inTransition || !geo.nav.effectiveTransition(it).hidesUnderlyingAtRest } == true ||
                (e.source == null && geo.nav.under(e) != null && !geo.nav.effectiveTransition(e).hidesUnderlyingAtRest)
        }
    }

    if (e.source != null && geo.nav.under(e) != null) {
        LaunchedEffect(e, e.source) {
            var snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
            if (snap == null) {
                withFrameNanos { }
                snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
            }
            val resolved = snap ?: return@LaunchedEffect
            val h = resolved.liveHandle ?: return@LaunchedEffect
            h.layerRecorded.await()
            withFrameNanos { }
            resolved.freezeBitmap(graphicsContext, density, layoutDirection)
        }

        LaunchedEffect(e, e.closing, e.callerSideExit, e.callerGestureActive) {
            if (!e.closing || e.callerSideExit != null || e.callerGestureActive) return@LaunchedEffect
            val snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e) ?: return@LaunchedEffect
            if (snap.followsCaller) return@LaunchedEffect
            snapshotFlow {
                val target = snap.targetBounds()
                geo.size.width > 0f &&
                    target != null &&
                    snap.hasVisibleCaller(geo.size) &&
                    navCallerWithinFollowDistance(
                        snap.revealFrame(geo.size, e.move.value, e.progress.value, effectiveClip(e)),
                        target,
                        CallerDefaultFollowDistance,
                    )
            }.first { it }
            snap.followCaller(e.progress.value, effectiveClip(e).coerceIn(0f, 1f), geo.size)
        }

        LaunchedEffect(e, e.closing, e.callerSideExit, e.callerReturnStarted) {
            if (!e.closing || e.callerSideExit != null || !e.callerReturnStarted) return@LaunchedEffect
            val snap = e.callerSnapshot ?: return@LaunchedEffect
            snapshotFlow { snap.hasVisibleCaller(geo.size) }.first { !it }
            if (e.closing && e.callerSideExit == null) {
                e.callerTargetLost = true
            }
        }
    }

    DisposableEffect(e) {
        onDispose {
            e.coverLayer = null
            e.coverCoords = null
            e.contentCoords = null
            e.callerGestureActive = false
        }
    }
    DisposableEffect(e, cover) {
        onDispose {
            if (e.coverLayer === cover) e.coverLayer = null
        }
    }

    val returnInputModifier = if (e.source != null && e.closing && e.callerSideExit == null) {
        Modifier.navCallerReturnInput(
            onGestureActiveChanged = { e.callerGestureActive = it },
            onReopen = {
                // 栈在应用手里时不能替它把页加回去
                if (e.closing && geo.nav.external == null) {
                    val explicit = e.explicitTransition
                    if (explicit != null) geo.nav.push(e.route, explicit, e.source) else geo.nav.push(e.route, e.source)
                }
            },
        )
    } else {
        Modifier
    }

    Box(
        Modifier
            .fillMaxSize()
            .onPlaced { e.coverCoords = it }
            .drawWithContent {
                val shouldRecordCover = cover != null && e.source != null && e.inTransition &&
                    !e.callerTargetLost && e.callerSideExit == null &&
                    (geo.nav.under(e)?.coverReaderCount ?: 0) > 0 && geo.needsCover(e) &&
                    size.width >= 1f && size.height >= 1f
                if (shouldRecordCover) {
                    cover.record {
                        this@drawWithContent.drawContent()
                    }
                    if (e.coverLayer !== cover) e.coverLayer = cover
                    drawLayer(cover)
                } else {
                    if (e.coverLayer != null) e.coverLayer = null
                    drawContent()
                }
            }
            .graphicsLayer {
                if (geo.isSourceMorphing(e)) {
                    val f = geo.frame(e)
                    val snap = e.callerSnapshot
                    val sideX = e.callerSideExit?.let { geo.size.width * it.progress.value } ?: 0f
                    val pres = if (e.callerSideExit == null) snap?.presentation(f.rect.topLeft) else null
                    alpha = if (e.callerTargetLost) 0f else f.alpha
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = (pres?.position?.x ?: f.rect.left) + sideX
                    translationY = pres?.position?.y ?: f.rect.top
                    scaleX = pres?.scaleX ?: 1f
                    scaleY = pres?.scaleY ?: 1f
                    rotationZ = pres?.rotationZ ?: 0f
                    compositingStrategy = CompositingStrategy.Offscreen
                    clip = true
                    shape = revealShapePair.shapeFor(f.rect.size)
                } else {
                    compositingStrategy = CompositingStrategy.Auto
                    geo.applyLayer(e, this)
                }
            }
            .drawWithContent {
                if (geo.isHidden(e)) return@drawWithContent
                if (geo.isSourceMorphing(e)) {
                    val f = geo.frame(e)
                    val localBounds = Rect(Offset.Zero, f.rect.size)
                    if (localBounds.width <= 0f || localBounds.height <= 0f) return@drawWithContent
                    val sourceAlpha = f.sourceAlpha.coerceIn(0f, 1f)
                    val pageAlpha = f.pageAlpha.coerceIn(0f, 1f)
                    val opaqueCover = f.srcColor.alpha >= 0.999f || surface?.glass == null
                    clipRect(0f, 0f, localBounds.width, localBounds.height) {
                        val destFillColor: Color
                        val destBaseAlpha: Float
                        if (surface != null) {
                            destFillColor = surface.color
                            destBaseAlpha = if (surface.glass == null) 1f else surface.opaque()
                        } else {
                            destFillColor = e.pageBackground.takeOrElse {
                                geo.spec.pushBackdrop.takeOrElse { defaultPageBackdrop }
                            }
                            destBaseAlpha = 1f
                        }
                        val destSolid = destFillColor.copy(alpha = (destFillColor.alpha * destBaseAlpha).coerceIn(0f, 1f))
                        val srcSolid = if (f.srcColor.alpha > 0f) f.srcColor else destSolid

                        val snap = if (sourceAlpha > 0.004f) e.callerSnapshot ?: geo.ensureCallerSnapshot(e) else null
                        val srcLayer = if (sourceAlpha > 0.004f) {
                            snap?.activeLayer ?: e.source?.let { geo.nav.source(it)?.layer }
                        } else {
                            null
                        }
                        val srcSize = snap?.activeLayerSize ?: e.source?.let { geo.nav.source(it)?.size } ?: Size.Zero
                        // 已经缩回原尺寸：来源图层自带底色。手指按住时卡片还会在图层里缩小，再铺一层原尺寸底色就会露出一圈边。
                        val sourceOnly = srcLayer != null && sourceAlpha >= 0.999f && pageAlpha <= 0.001f &&
                            abs(localBounds.width - srcSize.width) <= 1f && abs(localBounds.height - srcSize.height) <= 1f

                        if (sourceOnly) {
                            Unit
                        } else if (opaqueCover) {
                            if (destSolid.alpha > 0f) {
                                drawRect(destSolid, size = localBounds.size)
                            }
                            if (pageAlpha > 0.001f) {
                                this@drawWithContent.drawContent()
                            }
                            val cover = (1f - pageAlpha).coerceIn(0f, 1f)
                            if (cover > 0.001f) {
                                drawRect(srcSolid.copy(alpha = (srcSolid.alpha * cover).coerceIn(0f, 1f)), size = localBounds.size)
                            }
                        } else {
                            val containerBg = lerp(srcSolid, destSolid, f.bgMix.coerceIn(0f, 1f))
                            if (containerBg.alpha > 0f) {
                                drawRect(containerBg, size = localBounds.size)
                            }
                            this@drawWithContent.drawContent()
                        }

                        if (sourceAlpha > 0.004f) {
                            if (srcLayer == null) {
                                geo.nav.overlayLayerVersion
                            } else if (srcSize.width > 0f && srcSize.height > 0f) {
                                val kCard = localBounds.width / srcSize.width
                                srcLayer.alpha = 1f
                                if (sourceAlpha >= 0.999f) {
                                    scale(kCard, kCard, pivot = Offset.Zero) {
                                        drawLayer(srcLayer)
                                    }
                                } else {
                                    val cardBounds = Rect(
                                        0f,
                                        0f,
                                        localBounds.width,
                                        (srcSize.height * kCard).coerceAtMost(localBounds.height),
                                    )
                                    drawIntoCanvas { canvas ->
                                        canvas.saveLayer(cardBounds, Paint().apply { alpha = sourceAlpha })
                                        try {
                                            scale(kCard, kCard, pivot = Offset.Zero) {
                                                drawLayer(srcLayer)
                                            }
                                        } finally {
                                            canvas.restore()
                                        }
                                    }
                                }
                            }
                        }

                        if (!f.outline.isRectangular) {
                            drawG2CornerMasks(localBounds, f.tl, f.tr, f.br, f.bl)
                        }
                    }
                } else if (geo.clipsSlide(e)) {
                    clipRect {
                        if (surface != null && showOverLayer) {
                            val a = if (surface.glass == null) 1f else surface.opaque()
                            if (a > 0f) drawRect(surface.color, alpha = a)
                        } else if (surface == null && showOverLayer) {
                            val bg = e.pageBackground.takeOrElse { pushBackdrop }
                            if (bg.alpha > 0f) drawRect(bg)
                        }
                        this@drawWithContent.drawContent()
                        val maskOutline = geo.slideG2CornerOutline(e, this@drawWithContent)
                        if (maskOutline != null) {
                            drawG2CornerMasks(maskOutline.rect, maskOutline.tl, maskOutline.tr, maskOutline.br, maskOutline.bl)
                        }
                    }
                } else {
                    if (surface != null && showOverLayer) {
                        val a = if (surface.glass == null) 1f else surface.opaque()
                        if (a > 0f) drawRect(surface.color, alpha = a)
                    } else if (surface == null && showOverLayer) {
                        val bg = e.pageBackground.takeOrElse { pushBackdrop }
                        if (bg.alpha > 0f) drawRect(bg)
                    }
                    drawContent()
                    val maskOutline = geo.slideG2CornerOutline(e, this)
                    if (maskOutline != null) {
                        drawG2CornerMasks(maskOutline.rect, maskOutline.tl, maskOutline.tr, maskOutline.br, maskOutline.bl)
                    }
                }
            }
            .then(returnInputModifier),
    ) {
        val scope = rememberCoroutineScope()
        val isModalSheetPage = e.source == null &&
            geo.nav.under(e) != null &&
            geo.nav.effectiveTransition(e) == MochiPageTransition.IosModal
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (geo.isSourceMorphing(e) && size.width > 0f) {
                        val f = geo.frame(e)
                        val k = (f.rect.width / size.width).coerceAtLeast(1e-3f)
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = k
                        scaleY = k
                        translationY = 0f
                    } else {
                        val cs = geo.slideContentScale(e)
                        if (cs != 1f) transformOrigin = TransformOrigin.Center
                        scaleX = cs
                        scaleY = cs
                        translationY = desktopVerticalContentShiftY(geo.nav, e, DesktopVerticalShift.toPx())
                    }
                }
                .graphicsLayer {
                    val morphing = geo.isSourceMorphing(e)
                    val above = geo.nav.above(e)
                    val f = if (morphing) geo.frame(e) else null
                    val translucentMorph = f != null && f.srcColor.alpha < 0.999f && surface?.glass != null
                    val slideContentAlpha = if (morphing) 1f else geo.slideContentAlpha(e)
                    val needOffscreen = translucentMorph ||
                        slideContentAlpha < 0.999f ||
                        (above != null && above.source != null && above.inTransition)
                    compositingStrategy = if (needOffscreen) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    alpha = when {
                        translucentMorph -> checkNotNull(f).pageAlpha
                        morphing -> 1f
                        else -> slideContentAlpha
                    }
                }
                .drawWithContent {
                    if (surface != null && geo.isSourceMorphing(e)) {
                        val a = if (surface.glass == null) 1f else surface.opaque()
                        if (a > 0f) drawRect(surface.color, alpha = a)
                    }
                    drawContent()
                }
                .then(
                    if (surface != null) {
                        Modifier.layout { measurable, constraints ->
                            val h = surface.contentHeight()
                            val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                            layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
                        }
                    } else if (isModalSheetPage) {
                        Modifier.layout { measurable, constraints ->
                            val gap = min(ModalTopRestGap.roundToPx(), (constraints.maxHeight * 0.08f).roundToInt())
                            val h = (constraints.maxHeight - gap).coerceAtLeast(0)
                            val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                            layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
                        }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (!e.closing) {
                        Modifier
                            .pointerInput(e) { fullSwipeBack(e, geo, scope, framePeriod) { reduceMotion } }
                            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                    } else {
                        Modifier
                    },
                )
                .onPlaced { e.contentCoords = it },
        ) { content() }

        // 常驻挂载隐藏底栏代画层（在 drawBehind 内判断 isCarriedUnderSource），消除转场起止瞬间的 1 帧组合滞后真空
        if (hasHiddenBars) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {}
                    .drawBehind {
                        if (geo.nav.isCarriedUnderSource(e)) {
                            geo.drawCarriedBars(e, this)
                        }
                    },
            )
        }

        // 侧推页正在退出时拦截该页仍可见区域的触摸防止误触按钮；来源页退出由根 Box 的 navCallerReturnInput 接管共享
        if (e.closing && (e.source == null || e.callerSideExit != null)) {
            val hit = if (e.source != null) Modifier.visibleHitArea(e, geo) else Modifier
            Spacer(
                hit
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                for (ch in ev.changes) ch.consume()
                            }
                        }
                    },
            )
        }
    }
}

private class MutableRevealBoundsShape : Shape {
    var revealSize: Size = Size.Unspecified
    private var cachedOutline: Outline.Rectangle = Outline.Rectangle(Rect.Zero)

    fun update(newSize: Size) {
        if (revealSize != newSize) {
            revealSize = newSize
            cachedOutline = Outline.Rectangle(Rect(Offset.Zero, newSize))
        }
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = cachedOutline
}

/** 双缓冲乒乓 Shape：尺寸不变时零重算，尺寸变化时切换实例使 OutlineResolver 100% 感知更新且零每帧 Shape 分配 */
private class RevealBoundsShapePair {
    private val first = MutableRevealBoundsShape()
    private val second = MutableRevealBoundsShape()
    private var useSecond = false

    fun shapeFor(revealSize: Size): Shape {
        val current = if (useSecond) second else first
        if (current.revealSize == revealSize) return current
        useSecond = !useSecond
        val next = if (useSecond) second else first
        next.update(revealSize)
        return next
    }
}

private fun Modifier.visibleHitArea(e: MochiNavEntry, geo: NavGeometry): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val h = ceil(geo.visibleHeight(e)).toInt().coerceIn(constraints.minHeight, p.height)
    layout(p.width, h) { p.place(0, 0) }
}

/** 侧推时下层页往左退多少（屏宽的比例，iOS 约 0.3） */
internal const val SlideUnderShift = 0.3f

/** 兼容外部测试直接改 e.back 时的折扣比例 */
private const val SlideBackFollow = 0.9f

/** 屏幕没有物理圆角时侧推用的圆角 */
internal val SlideFallbackCorner = 28.dp

/** 侧推页此刻的可见打开程度 */
internal fun slideProgress(e: MochiNavEntry): Float =
    if (e.back.value == 0f) e.progress.value else 1f - max(1f - e.progress.value, SlideBackFollow * e.back.value)
