// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.glass.GlassMotion
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassScroll
import ui.feice.mochi.effect.glass.LocalGlassMotion
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.engine.BackdropSampler
import ui.feice.mochi.effect.glass.engine.GlassBody
import ui.feice.mochi.effect.glass.engine.GlassGlowState
import ui.feice.mochi.effect.glass.engine.GlassMergeBuffer
import ui.feice.mochi.effect.glass.engine.rememberGlassGlowState
import ui.feice.mochi.effect.glass.hasLiveSource
import ui.feice.mochi.effect.glass.mochiSilentBackdropSource
import ui.feice.mochi.effect.glass.mochiWindowBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.rememberMochiCombinedBackdrop
import ui.feice.mochi.navigation.LocalMochiNavEntry
import ui.feice.mochi.navigation.LocalMochiNavigator
import ui.feice.mochi.navigation.mochiNavOccluder
import ui.feice.mochi.overlay.hasMochiOverlay
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.smoothstep

/**
 * 玻璃标签栏（iOS 26 的 Liquid Glass 标签栏），[MochiTabBar] 在材质是玻璃时用它画：
 *
 * - 底栏是一块液态玻璃胶囊（[GlassBody]：超圆距离场、内外折射、模糊金字塔、面色矩阵、边缘渗色、描边和漫反射高光）；
 *   按下时玻璃里有矩阵层和手指处的光晕
 * - 选中块平时是一块半透明灰胶囊，里面的图标是选中色——颜色变化被选中块的轮廓裁着，滑过去时一半蓝一半黑
 * - 按下（任意位置）：选中块在所点标签上鼓成一颗与底栏同心外扩的透明玻璃泡（[lens]），里面的图标被放大、
 *   染成选中色，四周等宽透出折射背景并带边缘色散；底栏整体微微放大。越过阈值拖动时玻璃泡平滑跟手，按速度横向拉长、纵向压扁；底栏被带着挪一点
 * - 松手：玻璃泡滑到最近的标签，快到时缩回灰色选中块；滑过标签时轻震
 * - 布局和纯色标签栏一样（[tabBarFrame]）：只有图标、只在选中时显示标签（竖排，或只有图标时横排在右边）、
 *   滚动收起成只剩当前图标的小圆、右边的搜索圆钮展开成搜索框、上方的附件条；搜索框和附件条也是同一种玻璃
 *
 * 渲染用 Kyant 的 backdrop：底栏读页面来源；另录一份「选中色图标 + 底栏」给玻璃泡，玻璃泡读两者叠在一起的画面。
 */
@Composable
internal fun MochiGlassTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    items: ImmutableList<MochiTabItem>,
    enabled: Boolean,
    colors: MochiTabBarColors,
    behavior: MochiTabBarBehavior,
    textOnly: Boolean,
    windowInsets: WindowInsets,
    onReselect: ((Int) -> Unit)?,
    scrollBehavior: MochiTabBarScrollBehavior?,
    search: MochiTabBarSearch?,
    accessory: (@Composable (inline: Boolean) -> Unit)?,
    glass: MochiGlass,
    backdrop: MochiBackdrop?,
    modifier: Modifier = Modifier,
    leadingAction: MochiTabBarAction? = null,
    trailingAction: MochiTabBarAction? = null,
    onCapsuleRectChange: ((Rect) -> Unit)? = null,
) {
    val n = items.size
    val view = LocalView.current
    val density = LocalDensity.current
    val currentDensity by rememberUpdatedState(density)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = mochiReduceMotion()
    val haptics = rememberMochiHaptics(behavior.hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val scope = rememberCoroutineScope()
    val selected by rememberUpdatedState(selectedIndex.coerceIn(0, n - 1))
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnReselect by rememberUpdatedState(onReselect)
    val currentLeadingAction by rememberUpdatedState(leadingAction)
    val currentTrailingAction by rememberUpdatedState(trailingAction)
    val currentOnCapsuleRect by rememberUpdatedState(onCapsuleRectChange)
    var pressedSideAction by remember { mutableIntStateOf(0) }
    val state = remember(scope) { GlassTabState(scope, selected.toFloat()) }
    state.last = (n - 1).toFloat()
    state.reduceMotion = reduce
    val inlineFocus = remember { TabInlineFocus(selected) }
    val link = LocalTabBarLink.current
    BindGlassTabMotion(state, link, n, inlineFocus) { selected }

    // 底栏作为 mochiHideWhenCovered 整条刚体下滑浮层直接采样页面自身背景源，转场全程复用静态共享金字塔与烘焙纹理，
    // 消除 NavCoverBackdrop 1 帧滞后拆建金字塔与 CarriedBackdrop 向屏幕底边外越界取样导致的闪烁
    val page: Backdrop = backdrop?.layer ?: emptyBackdrop()
    val pageFace: Backdrop = backdrop?.face ?: page
    // 底栏玻璃本身（不含图标）仅在有背景来源且按压透镜活跃期按需录制：静止与滚动期间零离屏录制
    val barGlass = if (backdrop != null) rememberMochiBackdrop(Color.Transparent) else null
    // 浅色 / 深色玻璃：默认跟 App 深浅色。自适应时每 50ms 取一次栏上方那条背景的平均色（平滑过、带死区），
    // 只有背后特别暗（浅色模式下 < 0.1）或特别亮（深色模式下 > 0.9）、并且连续几次采样都这样才翻到另一种，
    // 回来要越过 0.3 / 0.7；中等亮度的内容按 App 走（同一块内容，浅色模式是浅色玻璃、深色模式是深色玻璃，和 iOS 一致）。
    // 翻转整体过渡 450ms，玻璃和上面的图标一起变，不会停在半深半浅。
    val dark = MochiTheme.colorScheme.isDark
    val toneAnim = remember { Animatable(if (dark) 0f else 1f) }
    // 背后的平均颜色：图标、选中块按配方里的矩阵从「玻璃本身的颜色」算出来（iOS 的 vibrancy）
    val backdropColor = remember { androidx.compose.animation.Animatable(Color(0.5f, 0.5f, 0.5f)) }
    // 背后亮度：取栏上方紧挨着的一条（窗口坐标，栏位置变了就更新）
    val sampler = remember(glass.adaptive, backdrop) { if (glass.adaptive && backdrop != null) BackdropSampler() else null }
    DisposableEffect(sampler) { onDispose { sampler?.release() } }
    var barBounds by remember { mutableStateOf(IntRect.Zero) }
    val sampleSignal = remember { Channel<Unit>(Channel.CONFLATED) }
    val sampleGap = with(density) { 8.dp.roundToPx() }
    val sampleHeight = with(density) { 16.dp.roundToPx() }
    val navigator = LocalMochiNavigator.current
    val navEntry = LocalMochiNavEntry.current
    val outerMotion = LocalGlassMotion.current
    // 独立局部 GlassMotion：仅在底栏自身搜索展开形变期置 active，避免外层导航转场的 NavGlassMotionObserver 误将底栏降 4 倍分辨率
    val barMotion = remember { GlassMotion() }

    // 下面的取样循环和几个 derivedStateOf 只建一次，材质要从这里读最新的（深浅色切换、拖通透度都会换一份材质）。
    // 取样循环要是读启动时捕获的 glass，拖完通透度一滚动就又按旧材质生成配方，预览跳回旧的通透度
    val latestGlass by rememberUpdatedState(glass)
    fun pressProgress(): Float = state.pressProgress
    fun growProgress(): Float = state.growProgress
    fun lensStretch(): Float = state.stretch
    fun light(): Float = toneAnim.value
    fun indicatorColor(): Color = if (glass.adaptive) {
        androidx.compose.ui.graphics.lerp(
            Color.Black.copy(alpha = 0.3f),
            Color.Black.copy(alpha = 0.1f),
            light(),
        )
    } else {
        colors.indicator
    }

    val latestColors by rememberUpdatedState(colors)
    // 玻璃按当前连续明暗画（自适应由这里的取样决定，随 450ms toneAnim 连续插值配方，不在 0.5 处硬切）
    val bodyGlass = remember(glass) { glass.copy(adaptive = false) }
    val glassDark: () -> Boolean = { light() < 0.5f }
    val glassDarkAmount: () -> Float = { (1f - light()).coerceIn(0f, 1f) }
    val fallback = glass.fallbackColor(dark)
    fun resolveContentColor(): Color = if (latestGlass.adaptive) {
        androidx.compose.ui.graphics.lerp(Color.White, Color.Black, light())
    } else {
        latestColors.content
    }
    val accentColor = colors.selectedContent
    // 按压叠加层（矩阵层 + 手指处光晕）画在底栏玻璃里
    val barGlow = rememberGlassGlowState()

    // 搜索展开进度：和纯色标签栏一样，和滚动收起同一种弹簧
    val searchActive = search?.active == true
    val searchProgress = remember { Animatable(if (searchActive) 1f else 0f) }
    if (search != null) BackHandler(enabled = searchActive) { search.onActiveChange(false) }
    val currentSearch by rememberUpdatedState(search)
    val frameCache = remember { TabBarFrameCache() }

    val hPx = with(density) { behavior.height.toPx() }
    val insetPx = with(density) { BarInset.toPx() }
    val gapPx = with(density) { SideGap.toPx() }
    val accPx = with(density) { AccessoryHeight.toPx() }
    val searchSlot = if (search != null) gapPx + hPx else 0f
    val leadSlotPx = if (leadingAction != null) with(density) { TabBarSideActionWidth.toPx() } else 0f
    val trailSlotPx = if (trailingAction != null) with(density) { TabBarSideActionWidth.toPx() } else 0f
    val sideActionsPx = leadSlotPx + trailSlotPx
    // 只有图标、只在选中时显示标签：选中项的标签横排在图标右边，那一格按标签宽度变宽（同纯色标签栏）
    val inlineLabel = !textOnly && !behavior.showLabels && behavior.selectedLabelOnly
    val inlineStyle = if (inlineLabel) rememberTabLabelStyle(inline = true) else null
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val measurer = if (inlineLabel) rememberTextMeasurer() else null
    val extras = remember(items, inlineLabel, density, fontFamilyResolver, inlineStyle, measurer) {
        if (!inlineLabel || measurer == null || inlineStyle == null) {
            FloatArray(n)
        } else {
            val gap = with(density) { InlineLabelGap.toPx() }
            FloatArray(n) {
                measurer.measure(items[it].label, inlineStyle, maxLines = 1, softWrap = false, density = density).size.width + gap
            }
        }
    }
    val maxExtra = extras.maxOrNull() ?: 0f
    val maxBarWidthPx = with(density) { (behavior.itemWidth * n + BarInset * 2).toPx() } + sideActionsPx
    val minBarWidthPx = insetPx * 2f + sideActionsPx + n
    // 有附件条时，标签栏那一行在附件条下面
    val rowTop = if (accessory != null) accPx + gapPx else 0f
    val indicatorHeight = behavior.height - BarInset * 2
    val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
    val lensGrowXPx = with(density) { LensGrowX.toPx() }
    val lensGrowYPx = with(density) { LensGrowY.toPx() }
    val maxBarShiftPx = with(density) { BarMaxDragShift.toPx() }
    val barDragSpanPx = with(density) { BarDragSpan.toPx() }
    // 普通 Layout 在测量闭包写入最大宽度状态，彻底消除 BoxWithConstraints 的 Subcomposition 开销
    var maxPxState by remember { mutableFloatStateOf(0f) }

    // 不算横排标签时的宽度：给最宽的标签留出位置，窄屏下保底每格至少 1px
    fun fullPx(): Float = min(maxPxState - searchSlot - maxExtra, maxBarWidthPx).coerceAtLeast(minBarWidthPx)
    fun tabPx(): Float = ((fullPx() - insetPx * 2f - sideActionsPx) / n).coerceAtLeast(1f)

    fun isSwipingPages(): Boolean = link != null && link.swipe.isFinite()

    fun selectedness(i: Int): Float = if (inlineLabel) {
        inlineFocus.select(i, state.value, n, isSwipingPages())
    } else {
        val pos = state.value.coerceIn(0f, (n - 1).coerceAtLeast(0).toFloat())
        (1f - abs(pos - i)).coerceIn(0f, 1f)
    }

    // 第 i 格的左边和宽度（横排标签时选中的格子变宽；否则等宽），底栏坐标
    fun cellLeft(i: Int): Float {
        var x = insetPx + leadSlotPx + i * tabPx()
        if (inlineLabel) for (j in 0 until i) x += extras[j] * selectedness(j)
        return x
    }

    fun cellWidth(i: Int): Float = tabPx() + if (inlineLabel) extras[i] * selectedness(i) else 0f

    // 展开时整条的宽度：横排标签时跟着选中块连续变化
    fun barW(): Float {
        val base = fullPx()
        if (!inlineLabel) return base
        var w = base
        for (i in 0 until n) w += extras[i] * selectedness(i)
        return w
    }

    // 选中块 / 玻璃泡停在第 x 项（可以是小数）时的宽度和中心：落在两格之间时按比例插值，首尾越界时平滑外延
    fun slotWidth(x: Float): Float {
        if (!inlineLabel) return tabPx()
        val k = x.toInt().coerceIn(0, n - 1)
        val f = (x - k).coerceIn(0f, 1f)
        return if (k + 1 < n && f > 0f) lerp(cellWidth(k), cellWidth(k + 1), f) else cellWidth(k)
    }

    fun slotCenter(x: Float): Float {
        if (!inlineLabel) return insetPx + leadSlotPx + (x + 0.5f) * tabPx()
        val k = if (x < 0f) 0 else x.toInt().coerceAtMost(n - 1)
        val f = x - k
        val a = cellLeft(k) + cellWidth(k) / 2f
        return if (k + 1 < n && f > 0f) lerp(a, cellLeft(k + 1) + cellWidth(k + 1) / 2f, f) else a + f * tabPx()
    }

    // 按住滑选期间单调锁定不高于按下时刻的收起比例，并阻止列表惯性触发收起将玻璃泡裁成两半或引起 RTL 坐标跳变
    val holdMaxCollapse = remember { floatArrayOf(1f) }
    LaunchedEffect(state.held, scrollBehavior?.collapsed) {
        if (state.held && scrollBehavior?.collapsed == true) {
            scrollBehavior.expand()
        }
    }

    fun collapse(): Float {
        val raw = scrollBehavior?.fraction?.value ?: 0f
        if (!state.held) return raw
        val capped = min(raw, holdMaxCollapse[0])
        holdMaxCollapse[0] = capped
        return capped
    }

    // 标签栏收成小圆的程度：滚动收起、进入搜索都会收
    fun barCollapse(): Float = max(collapse(), searchProgress.value)

    fun frame(): TabBarFrame = frameCache.get(
        maxPx = maxPxState,
        barWidth = barW(),
        searchSlot = searchSlot,
        rowTop = rowTop,
        height = hPx,
        gap = gapPx,
        accessoryHeight = accPx,
        hasAccessory = accessory != null,
        hasSearch = search != null,
        collapse = collapse(),
        search = searchProgress.value,
    )

    LaunchedEffect(searchActive, reduce, search != null) {
        val target = if (searchActive) 1f else 0f
        if (reduce || search == null) {
            searchProgress.snapTo(target)
        } else if (abs(searchProgress.value - target) < 1e-4f && !searchProgress.isRunning) {
            searchProgress.snapTo(target)
        } else {
            searchProgress.animateTo(target, MochiMotions.responseSpring(0.42f, 0.82f))
        }
    }

    val barSettledForSample = !outerMotion.active &&
        !barMotion.active &&
        (navEntry == null || navigator?.isMovingOrCovered(navEntry) != true)
    if (glass.adaptive && backdrop != null) {
        LaunchedEffect(selected, accessory != null, barSettledForSample) {
            if (barSettledForSample) sampleSignal.trySend(Unit)
        }
        DisposableEffect(sampleSignal) {
            val watcher: () -> Unit = { if (!GlassScroll.active) sampleSignal.trySend(Unit) }
            GlassScroll.watch(watcher)
            onDispose { GlassScroll.unwatch(watcher) }
        }
    }
    LaunchedEffect(dark, glass.adaptive, backdrop) {
        var flipped = false
        var flipVotes = 0
        var smooth: Color? = null
        if (!glass.adaptive) {
            // 不自适应：图标、选中块的颜色按中灰背后算、定死，不停在关掉之前最后取到的颜色上
            launch { backdropColor.animateTo(Color(0.5f, 0.5f, 0.5f), ColorSpring) }
        }
        toneAnim.animateTo(if (dark) 0f else 1f, tween(ToneMillis))
        if (!glass.adaptive || backdrop == null) return@LaunchedEffect

        fun sampleOnce(): Boolean {
            if (
                GlassScroll.active ||
                outerMotion.active ||
                barMotion.active ||
                (navEntry != null && navigator?.isMovingOrCovered(navEntry) == true)
            ) {
                return false
            }
            if (view.hasMochiOverlay()) return false
            val f = frame()
            val accessoryOverhead = if (accessory != null && f.accessoryAlpha > 0.01f) {
                (f.main.top - f.accessory.top).coerceAtLeast(0f).roundToInt()
            } else {
                0
            }
            val bounds = barBounds
            val top = (bounds.top - accessoryOverhead - sampleGap - sampleHeight).coerceAtLeast(0)
            sampler?.request(view, IntRect(bounds.left, top, bounds.right, top + sampleHeight))
            val raw = sampler?.average ?: return false
            // 防抖：采样先做指数平滑，和当前目标差得不多就不重新起动画（内容滚动时平均色每次都在小幅跳）
            val avg = smooth?.let { androidx.compose.ui.graphics.lerp(it, raw, SampleSmoothing) } ?: raw
            smooth = avg
            val l = 0.2126f * avg.red + 0.7152f * avg.green + 0.0722f * avg.blue
            if (backdropColor.targetValue.distanceTo(avg) > ColorDeadBand) {
                launch { backdropColor.animateTo(avg, ColorSpring) }
            }
            // 网页版（DesignLibrary 的自适应玻璃）的两道迟滞：浅色底 0.1 翻深、0.3 翻回；深色底 0.9 翻浅、0.7 翻回
            val want = if (dark) {
                if (flipped) l > FlipLightBack else l > FlipLight
            } else {
                if (flipped) l < FlipDarkBack else l < FlipDark
            }
            // 深浅翻转要连续几次采样都同意才翻，滑过一小块很亮 / 很暗的内容不会来回闪
            flipVotes = if (want != flipped) flipVotes + 1 else 0
            if (flipVotes >= FlipSamples) {
                flipped = want
                flipVotes = 0
            }
            val target = if (dark != flipped) 0f else 1f
            if (toneAnim.targetValue != target) launch { toneAnim.animateTo(target, tween(ToneMillis)) }
            return flipVotes > 0
        }

        // 纯事件驱动收敛：挂载、切标签、滚动停稳、动效结束、栏位置或附属栏变化时连采几帧收敛，静止时零后台轮询
        sampleSignal.trySend(Unit)
        while (isActive) {
            sampleSignal.receive()
            var remaining = FlipSamples + 2
            while (isActive && remaining-- > 0) {
                delay(SampleMillis.toLong())
                val voting = sampleOnce()
                if (voting && remaining == 0) remaining = 1
            }
        }
    }

    // 展开时的内容（各项图标、选中块、玻璃泡）：收起途中先淡掉，再换成只有当前图标的小圆
    fun expandedAlpha(): Float = 1f - smoothstep(0f, 0.6f, barCollapse())

    // 整条底栏跟着按压放大、被拖动的手指带着阻尼牵引平移并略微横向拉长
    fun barScaleX(): Float = 1f + BarPressScale * state.barProgress + BarDragStretchX * abs(state.panValue) / density.density
    fun barScaleY(): Float = 1f + BarPressScale * state.barProgress - BarDragStretchY * abs(state.panValue) / density.density
    fun barShift(): Float = barDragShiftPx(state.panValue, barDragSpanPx, maxBarShiftPx)

    fun glowPhysX(localX: Float): Float {
        val m = frame().main
        val base = if (rtl) maxPxState - m.right else m.left
        return base + localX + barShift()
    }
    LaunchedEffect(state, barGlow, rtl) {
        snapshotFlow { state.glowProgress > 0.001f && state.held }.collect { on ->
            if (on) barGlow.press(Offset(glowPhysX(state.glowX), 0f)) else barGlow.release()
        }
    }
    LaunchedEffect(state, barGlow, rtl) {
        snapshotFlow { state.glowX }.collect { barGlow.drag(Offset(glowPhysX(it), barGlow.center.y)) }
    }

    val mainHoldCache = remember { MainHoldCache() }
    val flexPadPx = with(density) { 16.dp.toPx() }
    fun mainHold(): Rect? {
        val maxW = maxPxState
        if (maxW <= 0f) return null
        val maxBarW = fullPx() + maxExtra
        val rowW = maxBarW + searchSlot
        val eLeft = ((maxW - rowW) * 0.5f).coerceAtLeast(0f)
        val eRight = (eLeft + maxBarW).coerceAtMost(maxW)
        val minLogicalLeft = if (search != null || accessory != null) 0f else eLeft
        val maxLogicalRight = max(eRight, minLogicalLeft + hPx)
        val physL = if (rtl) maxW - maxLogicalRight else minLogicalLeft
        val physR = if (rtl) maxW - minLogicalLeft else maxLogicalRight
        return mainHoldCache.get(physL - flexPadPx, -flexPadPx, physR + flexPadPx, hPx + flexPadPx)
    }

    fun indexAt(x: Float, width: Float): Float {
        val localX = if (rtl) width - x else x
        val tp = tabPx().coerceAtLeast(1f)
        if (!inlineLabel) return (localX - insetPx - leadSlotPx) / tp - 0.5f
        // 格子不等宽：找到手指所在的格子，按格内位置换算成小数的「第几项」；首尾之外按格宽自然外推供橡皮筋阻尼消费
        for (i in 0 until n) {
            val l = cellLeft(i)
            val w = cellWidth(i).coerceAtLeast(1f)
            if (localX < l + w || i == n - 1) return i + (localX - l) / w - 0.5f
        }
        return n - 1f
    }

    val iconClip = remember { CapsuleClip() }

    // 各项的图标（和标签）：按 cellLeft / cellWidth 排在展开的底栏里，跟着底栏一起放大、平移
    @Composable
    fun Cells(tint: () -> Color, modifier: Modifier = Modifier, cellModifier: (Int) -> Modifier) {
        GlassCells(
            items = items,
            tint = tint,
            behavior = behavior,
            textOnly = textOnly,
            inline = inlineLabel,
            extras = extras,
            colors = colors,
            left = ::cellLeft,
            width = ::cellWidth,
            selectedness = ::selectedness,
            cellModifier = cellModifier,
            modifier = modifier.fillMaxSize().graphicsLayer {
                translationX = barShift()
                scaleX = barScaleX()
                scaleY = barScaleY()
            },
        )
    }

    // 搜索框、附件条的底板：同一份配方、同一个背景来源的玻璃，全程保持 1.0f 真实液态玻璃外观
    val plate = remember(backdrop, page, bodyGlass, pageFace, fallback) {
        TabBarPlate(
            under = {
                if (backdrop != null) {
                    GlassBody(
                        backdrop = page,
                        glass = bodyGlass,
                        faceBackdrop = pageFace,
                        modifier = Modifier.matchParentSize(),
                        dark = glassDark,
                        darkAmount = glassDarkAmount,
                    )
                } else {
                    Box(Modifier.matchParentSize().background(fallback, MochiCapsule))
                }
            },
        )
    }

    CompositionLocalProvider(LocalGlassMotion provides barMotion) {
        GlassMotionWhile(searchProgress.isRunning)
        Layout(
            content = {
                Box(Modifier.fillMaxWidth().height(with(density) { (rowTop + hPx).toDp() })) {
                    if (accessory != null || search != null) {
                        val plateContentColor = resolveContentColor()
                        val plateColors = remember(colors, plateContentColor) {
                            colors.copy(content = plateContentColor, selectedContent = plateContentColor)
                        }
                        if (accessory != null) {
                            TabBarAccessory(
                                rect = { frame().accessory },
                                alpha = { frame().accessoryAlpha },
                                inline = scrollBehavior?.collapsed == true,
                                blocked = searchActive,
                                colors = plateColors,
                                plate = plate,
                                content = accessory,
                            )
                        }
                        if (search != null) {
                            TabBarSearchField(
                                search = search,
                                rect = { frame().search },
                                progress = { searchProgress.value },
                                height = behavior.height,
                                colors = plateColors,
                                plate = plate,
                            )
                        }
                    }
                    // 仅在按下 / 放大 / 松手透镜活跃期捕获底栏玻璃与挂载玻璃泡 drawBackdrop（按下当帧即预录制避免首帧空源闪黑）；
                    // 静止与滚动期间零 barGlass 离屏录制、零隐藏 Cells 子树
                    val lensActiveState = remember { derivedStateOf { state.held || pressProgress() > 0f || growProgress() > 0f } }
                    // 主胶囊玻璃固定在行容器最大尺寸上，通过 hold + fillMerge 传入动态胶囊矩形，
                    // 避免滚动收起或搜索展开时每帧改变 GlassBody 布局宽反复撞穿 bucket64 重建 finishLayer 与 l0
                    if (backdrop != null && barGlass != null) {
                        MainTabBarGlassLayer(
                            rowTop = rowTop,
                            height = behavior.height,
                            heightPx = hPx,
                            barGlass = barGlass,
                            capture = { lensActiveState.value },
                            observeCapture = {
                                frame()
                                barShift()
                                barScaleX()
                                barScaleY()
                                state.glowProgress
                                state.glowX
                                light()
                            },
                            backdrop = page,
                            glass = bodyGlass,
                            faceBackdrop = pageFace,
                            glow = barGlow,
                            dark = glassDark,
                            darkAmount = glassDarkAmount,
                            scaleX = { barScaleX() },
                            scaleY = { barScaleY() },
                            hold = ::mainHold,
                            fillMerge = { buf ->
                                val m = frame().main
                                if (maxPxState <= 0f || m.width <= 0f || m.height <= 0f) {
                                    false
                                } else {
                                    val shift = barShift()
                                    val physL = (if (rtl) maxPxState - m.right else m.left) + shift
                                    val physR = (if (rtl) maxPxState - m.left else m.right) + shift
                                    buf.setMain(physL, 0f, physR, hPx, hPx * 0.5f)
                                    true
                                }
                            },
                        )
                    }
                    Box(
                        Modifier
                            // 收起、进入搜索时宽度连续变窄（只重新布局，不重组）
                            .placedAt { frame().main }
                            .then(
                                if (glass.adaptive && backdrop != null) {
                                    Modifier.onGloballyPositioned {
                                        val b = it.boundsInWindow()
                                        val bounds = IntRect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                        if (barBounds != bounds) {
                                            barBounds = bounds
                                            sampleSignal.trySend(Unit)
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .pointerInput(enabled, n, leadSlotPx, trailSlotPx, inlineLabel, rtl, density) {
                                if (!enabled) return@pointerInput
                                val dragTracker = TabDragTracker(TabDragSlop.toPx(), TabDragHandoffSpan.toPx())
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    if (barCollapse() > 0.5f) {
                                        // 收成小圆时点它：搜索中退出搜索，滚动收起时展开
                                        down.consume()
                                        if (waitForUpOrCancellation() != null) {
                                            val s = currentSearch
                                            if (s != null && s.active) s.onActiveChange(false) else scrollBehavior?.expand()
                                        }
                                        return@awaitEachGesture
                                    }
                                    val localDownX = if (rtl) size.width - down.position.x else down.position.x
                                    val hitLeading = leadSlotPx > 0f && localDownX < insetPx + leadSlotPx
                                    val hitTrailing = !hitLeading && trailSlotPx > 0f && localDownX > size.width - insetPx - trailSlotPx
                                    if (hitLeading || hitTrailing) {
                                        down.consume()
                                        pressedSideAction = if (hitLeading) -1 else 1
                                        barGlow.press(Offset(glowPhysX(down.position.x), 0f))
                                        val up = try {
                                            waitForUpOrCancellation()
                                        } finally {
                                            pressedSideAction = 0
                                            barGlow.release()
                                        }
                                        if (up != null) {
                                            val localUpX = if (rtl) size.width - up.position.x else up.position.x
                                            val inY = up.position.y in -hPx * 0.5f..hPx * 1.5f
                                            val inX = if (hitLeading) {
                                                localUpX <= insetPx + leadSlotPx + 8f
                                            } else {
                                                localUpX >= size.width - insetPx - trailSlotPx - 8f
                                            }
                                            if (inY && inX) {
                                                currentHaptics.tick()
                                                if (hitLeading) {
                                                    currentLeadingAction?.onClick()
                                                } else {
                                                    currentTrailingAction?.onClick()
                                                }
                                            }
                                        }
                                        return@awaitEachGesture
                                    }
                                    holdMaxCollapse[0] = scrollBehavior?.fraction?.value ?: 0f
                                    scrollBehavior?.expand()
                                    val initialTab = dragTracker.onDown(down.position.x, n) { indexAt(it, size.width.toFloat()) }
                                    inlineFocus.retarget(initialTab, state.value, n, isSwipingPages())
                                    state.press(initialTab.toFloat(), down.position.x)
                                    var tick = initialTab
                                    var dragged = false
                                    var released = false
                                    var target = initialTab
                                    try {
                                        while (true) {
                                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                            if (!ch.pressed) {
                                                released = true
                                                break
                                            }
                                            if (scrollBehavior?.collapsed == true) scrollBehavior.expand()
                                            val x = ch.position.x
                                            if (dragTracker.onMove(x) { indexAt(it, size.width.toFloat()) }) {
                                                dragged = true
                                                inlineFocus.beginScrub(state.value, n, isSwipingPages())
                                                state.drag(dragTracker.currentIndex, dragTracker.effectiveDragDx(x), x)
                                                val t = state.target.roundToInt().coerceIn(0, n - 1)
                                                if (t != tick) {
                                                    tick = t
                                                    currentHaptics.tick()
                                                }
                                            }
                                            ch.consume()
                                        }
                                        if (released) target = state.target.roundToInt().coerceIn(0, n - 1)
                                    } finally {
                                        val releaseTarget = if (released) target else selected
                                        inlineFocus.endGesture(releaseTarget, state.value, n, isSwipingPages())
                                        state.release(releaseTarget.toFloat())
                                    }
                                    if (released) {
                                        if (target != selected) {
                                            if (!dragged) currentHaptics.tick()
                                            currentOnSelect(target)
                                        } else {
                                            currentOnReselect?.let { onReselectTab ->
                                                onReselectTab(target)
                                            }
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (backdrop == null) {
                            Box(Modifier.matchParentSize().graphicsLayer { translationX = barShift() }.background(fallback, MochiCapsule))
                        }
                        val lensActive = lensActiveState.value
                        val activeIndex by remember(state, link, n) {
                            derivedStateOf {
                                val shown = link?.shown(n) ?: selected
                                if (shown == selected || abs(state.value - selected) < abs(state.value - shown)) selected else shown
                            }
                        }
                        val settled by remember(state, link, n) {
                            derivedStateOf {
                                isGlassTabSettled(
                                    state = state,
                                    targetIndex = link?.shown(n) ?: selected,
                                    lensActive = lensActiveState.value,
                                    swiping = link != null && !link.swipe.isNaN(),
                                )
                            }
                        }

                        // 展开时的内容：按展开的宽度排版（不跟着变窄重排），收起途中淡掉、裁在变窄的玻璃里
                        Box(
                            Modifier
                                .wrapContentWidth(Alignment.Start, unbounded = true)
                                .layout { measurable, constraints ->
                                    val w = barW().roundToInt().coerceAtLeast(0)
                                    val p = measurable.measure(Constraints.fixed(w, constraints.maxHeight.coerceAtLeast(0)))
                                    layout(w, constraints.maxHeight) { p.place(0, 0) }
                                }
                                .graphicsLayer { alpha = expandedAlpha() }
                                .drawWithContent {
                                    if (expandedAlpha() <= 0.001f) return@drawWithContent
                                    if (barCollapse() > 0f) {
                                        val visibleW = frame().main.width
                                        if (layoutDirection == LayoutDirection.Rtl) {
                                            clipRect(left = size.width - visibleW) { this@drawWithContent.drawContent() }
                                        } else {
                                            clipRect(right = visibleW) { this@drawWithContent.drawContent() }
                                        }
                                    } else {
                                        drawContent()
                                    }
                                },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            fun tabSemantics(i: Int): Modifier = Modifier.clearAndSetSemantics {
                                role = Role.Tab
                                contentDescription = items[i].label
                                this.selected = i == selected
                                if (!enabled) {
                                    disabled()
                                } else {
                                    onClick {
                                        if (i != selected) {
                                            currentHaptics.tick()
                                            currentOnSelect(i)
                                        } else {
                                            currentOnReselect?.invoke(i)
                                        }
                                        true
                                    }
                                }
                            }

                            // 选中块 / 玻璃泡：平时是选中块；按下时横向外扩 LensGrowX、纵向外扩 LensGrowY，里面的选中块按 1 − p 淡掉。
                            // 玻璃泡透镜折射带色散、默认高光、外阴影、内阴影，都乘按压进度 p。
                            // 它在底栏里面，跟着底栏一起放大、平移；自己再按速度拉伸。横排标签时宽度跟着所在的格子
                            val indicatorModifier = Modifier
                                .graphicsLayer {
                                    val bp = barW()
                                    val grow = growProgress().coerceAtLeast(0f)
                                    val w = slotWidth(state.value) + lensGrowXPx * 2f * grow
                                    val rawCenter = slotCenter(state.value)
                                    val x0 = if (rtl) bp - rawCenter else rawCenter
                                    val cx = bp / 2f + (x0 - bp / 2f) * barScaleX() + barShift()
                                    val baseCenter = if (rtl) bp - w / 2f else w / 2f
                                    translationX = cx - baseCenter
                                    if (!lensActive) {
                                        val u = lensStretch()
                                        scaleX = barScaleX() * lensStretchScaleX(u)
                                        scaleY = barScaleY() * lensStretchScaleY(u)
                                    }
                                }
                                .layout { measurable, _ ->
                                    val grow = growProgress().coerceAtLeast(0f)
                                    val gx = lensGrowXPx * grow
                                    val gy = lensGrowYPx * grow
                                    val w = (slotWidth(state.value) + gx * 2f).roundToInt().coerceAtLeast(0)
                                    val h = (indicatorHeightPx + gy * 2f).roundToInt().coerceAtLeast(0)
                                    val placeable = measurable.measure(Constraints.fixed(w, h))
                                    layout(w, h) { placeable.place(0, 0) }
                                }

                            if (settled) {
                                // 静止态单树快路径：选中块在底、仅渲染一棵 SettledGlassCells（选中项直接用选中色），
                                // 彻底消除重复 Cells 子树与每帧 clipPath(capsulePath)
                                Box(
                                    indicatorModifier.drawWithCache {
                                        val outline = MochiCapsule.createOutline(size, layoutDirection, this)
                                        onDrawBehind { drawOutline(outline, indicatorColor()) }
                                    },
                                )
                                SettledGlassCells(
                                    items = items,
                                    selectedIndex = activeIndex,
                                    selectedTint = { accentColor },
                                    unselectedTint = ::resolveContentColor,
                                    behavior = behavior,
                                    textOnly = textOnly,
                                    inline = inlineLabel,
                                    extras = extras,
                                    colors = colors,
                                    left = ::cellLeft,
                                    width = ::cellWidth,
                                    selectedness = ::selectedness,
                                    cellModifier = ::tabSemantics,
                                    modifier = Modifier.fillMaxSize().graphicsLayer {
                                        translationX = barShift()
                                        scaleX = barScaleX()
                                        scaleY = barScaleY()
                                    },
                                )
                            } else {
                                // 仅按当前玻璃泡与格子的重合程度 selectedness(i) 局部放大聚焦项，未选中的邻居标签保持 1.0f 稳定锚定
                                fun cellPressScale(i: Int): Float =
                                    1f + IconPressScale * pressProgress().coerceAtLeast(0f) * selectedness(i)

                                // 未选中色的图标（和选中的一样用实心图标）
                                Cells(
                                    tint = ::resolveContentColor,
                                    modifier = Modifier,
                                    cellModifier = { i ->
                                        tabSemantics(i).graphicsLayer {
                                            val s = cellPressScale(i)
                                            scaleX = s
                                            scaleY = s
                                        }
                                    },
                                )

                                // 仅在按压透镜活跃期按需分配 tabsBackdrop / glassBackdrop，静止与滚动期间零闲置 GraphicsLayer
                                val tabsBackdrop = if (lensActive) rememberMochiBackdrop(Color.Transparent) else null
                                fun effectivePress(): Float {
                                    if (!lensActive) return 0f
                                    val ready = (barGlass == null || barGlass.layer.hasLiveSource()) &&
                                        tabsBackdrop?.layer?.hasLiveSource() == true
                                    return if (ready) pressProgress() else 0f
                                }

                                if (lensActive && tabsBackdrop != null) {
                                    val glassBackdrop = if (barGlass != null) {
                                        rememberMochiCombinedBackdrop(page, barGlass.layer, tabsBackdrop.layer)
                                    } else {
                                        rememberMochiCombinedBackdrop(page, tabsBackdrop.layer)
                                    }
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .sampleOutset()
                                            .clearAndSetSemantics {}
                                            .mochiSilentBackdropSource(
                                                tabsBackdrop,
                                                observeState = {
                                                    state.value
                                                    barW()
                                                    barShift()
                                                    barScaleX()
                                                    barScaleY()
                                                    pressProgress()
                                                },
                                            ),
                                    ) {
                                        Box(Modifier.padding(SampleMargin).fillMaxSize()) {
                                            Cells(
                                                // 透镜内的折射选中图标保持 alpha = 1f，与外层 1 - p 的清晰图标合成恒定 1.0 不透明度，消除中段 25% 变暗凹陷
                                                tint = { accentColor },
                                                modifier = Modifier,
                                                cellModifier = { i ->
                                                    Modifier.graphicsLayer {
                                                        val s = cellPressScale(i)
                                                        scaleX = s
                                                        scaleY = s
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    Box(
                                        indicatorModifier.tabLens(
                                            glassBackdrop,
                                            glass,
                                            ::effectivePress,
                                            ::indicatorColor,
                                            { barScaleX() * lensStretchScaleX(lensStretch()) },
                                            { barScaleY() * lensStretchScaleY(lensStretch()) },
                                            observeBackdrop = {
                                                state.value
                                                barW()
                                                barShift()
                                                barScaleX()
                                                barScaleY()
                                                state.glowProgress
                                                state.glowX
                                                light()
                                            },
                                        ),
                                    )
                                } else {
                                    Box(
                                        indicatorModifier.drawWithCache {
                                            val outline = MochiCapsule.createOutline(size, layoutDirection, this)
                                            onDrawBehind { drawOutline(outline, indicatorColor()) }
                                        },
                                    )
                                }

                                // 平时的选中色图标：画在选中块上面、按选中块（玻璃泡）当前的轮廓裁着。iOS 的选中块模糊在图标后面，图标本身是清楚的；
                                // 按下时淡掉，换成玻璃泡里那份（会被折射）
                                Cells(
                                    tint = { accentColor },
                                    modifier = Modifier
                                        .clearAndSetSemantics {}
                                        .drawWithContent {
                                            if (effectivePress() >= 0.999f) return@drawWithContent
                                            val bp = barW()
                                            val grow = growProgress().coerceAtLeast(0f)
                                            val gx = lensGrowXPx * grow
                                            val gy = lensGrowYPx * grow
                                            val u = lensStretch()
                                            val w = (slotWidth(state.value) + gx * 2f) * barScaleX() * lensStretchScaleX(u)
                                            val h = (indicatorHeightPx + gy * 2f) * barScaleY() * lensStretchScaleY(u)
                                            val rawCenter = slotCenter(state.value)
                                            val x0 = if (layoutDirection == LayoutDirection.Rtl) bp - rawCenter else rawCenter
                                            val cx = bp / 2f + (x0 - bp / 2f) * barScaleX() + barShift()
                                            val clip = iconClip.get(w, h, cx - w / 2f, size.height / 2f - h / 2f)
                                            clipPath(clip) { this@drawWithContent.drawContent() }
                                        }
                                        .graphicsLayer { alpha = (1f - effectivePress()).coerceIn(0f, 1f) },
                                    cellModifier = { i ->
                                        Modifier.graphicsLayer {
                                            val s = cellPressScale(i)
                                            scaleX = s
                                            scaleY = s
                                        }
                                    },
                                )
                            }
                            if (leadingAction != null) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = BarInset)
                                        .size(TabBarSideActionWidth, indicatorHeight)
                                        .graphicsLayer {
                                            translationX = barShift()
                                            scaleX = barScaleX() * (if (pressedSideAction == -1) 0.90f else 1f)
                                            scaleY = barScaleY() * (if (pressedSideAction == -1) 0.90f else 1f)
                                            alpha = if (pressedSideAction == -1) 0.65f else 1f
                                        }
                                        .sideActionSemantics(leadingAction.contentDescription, enabled, leadingAction.onClick),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    leadingAction.icon(resolveContentColor())
                                }
                            }
                            if (trailingAction != null) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = BarInset)
                                        .size(TabBarSideActionWidth, indicatorHeight)
                                        .graphicsLayer {
                                            translationX = barShift()
                                            scaleX = barScaleX() * (if (pressedSideAction == 1) 0.90f else 1f)
                                            scaleY = barScaleY() * (if (pressedSideAction == 1) 0.90f else 1f)
                                            alpha = if (pressedSideAction == 1) 0.65f else 1f
                                        }
                                        .sideActionSemantics(trailingAction.contentDescription, enabled, trailingAction.onClick),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    trailingAction.icon(resolveContentColor())
                                }
                            }
                        }

                        // 收成小圆后：只剩当前项的图标，在圆心
                        val showCollapsed by remember { derivedStateOf { barCollapse() > 0f } }
                        if (showCollapsed) {
                            Box(
                                Modifier
                                    .size(behavior.height)
                                    .graphicsLayer { alpha = smoothstep(0.4f, 1f, barCollapse()) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (textOnly) {
                                    BasicText(
                                        items[activeIndex].label,
                                        style = rememberTabLabelStyle(inline = false, textOnly = true),
                                        color = { accentColor },
                                        maxLines = 1,
                                    )
                                } else {
                                    (items[activeIndex].selectedIcon ?: items[activeIndex].icon)(accentColor)
                                }
                            }
                        }
                    }
                }
            },
            modifier = modifier.mochiNavOccluder().windowInsetsPadding(windowInsets).fillMaxWidth(),
        ) { measurables, constraints ->
            val w = constraints.maxWidth.toFloat()
            if (maxPxState != w) maxPxState = w
            if (w > 0f) currentOnCapsuleRect?.invoke(frame().main)
            state.unitDp = tabPx() / density.density
            val p = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(max(constraints.minWidth, p.width), max(constraints.minHeight, p.height)) {
                p.place(0, 0)
            }
        }
    }
}

/** 静止态单树标签格子：选中项直接着 [selectedTint]，其余项着 [unselectedTint]，避免双树重复组合与胶囊裁切 */
@Composable
private fun SettledGlassCells(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    selectedTint: () -> Color,
    unselectedTint: () -> Color,
    behavior: MochiTabBarBehavior,
    textOnly: Boolean,
    inline: Boolean,
    extras: FloatArray,
    colors: MochiTabBarColors,
    left: (Int) -> Float,
    width: (Int) -> Float,
    selectedness: (Int) -> Float,
    cellModifier: (Int) -> Modifier,
    modifier: Modifier = Modifier,
) {
    val labelStyle = rememberTabLabelStyle(inline, textOnly = textOnly)
    val shift = if (behavior.showLabels && behavior.selectedLabelOnly) LabelShift else 0.dp
    Layout(
        content = {
            items.forEachIndexed { i, item ->
                val isSelected = i == selectedIndex
                val tint = if (isSelected) selectedTint else unselectedTint
                if (textOnly) {
                    Box(cellModifier(i).fillMaxSize(), contentAlignment = Alignment.Center) {
                        BasicText(
                            item.label,
                            style = labelStyle,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                        MochiBadge(item.badge, badgeAnchor(item.badge), colors.badge, colors.onBadge)
                    }
                    return@forEachIndexed
                }
                val icon = @Composable {
                    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                        (item.selectedIcon ?: item.icon)(tint())
                        MochiBadge(item.badge, badgeAnchor(item.badge), colors.badge, colors.onBadge)
                    }
                }
                if (inline) {
                    Box(cellModifier(i).fillMaxSize(), contentAlignment = Alignment.Center) {
                        InlineTabCell(width = { width(i) }, selectedness = { selectedness(i) }, extra = extras[i], icon = icon) {
                            BasicText(
                                item.label,
                                style = labelStyle,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        }
                    }
                } else {
                    Column(
                        cellModifier(i).fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (shift > 0.dp) {
                            Box(Modifier.graphicsLayer { translationY = shift.toPx() * (1f - selectedness(i)) }) { icon() }
                        } else {
                            icon()
                        }
                        if (behavior.showLabels) {
                            val labelModifier = if (shift > 0.dp) {
                                Modifier
                                    .graphicsLayer {
                                        val s = selectedness(i)
                                        mochiBlurAlpha(labelAlpha(s), labelBlur(s))
                                        translationY = shift.toPx() * (1f - s)
                                    }
                                    .mochiBlur { labelBlur(selectedness(i)) }
                            } else {
                                Modifier
                            }
                            BasicText(
                                item.label,
                                style = labelStyle,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                                modifier = labelModifier,
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val h = constraints.maxHeight
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val placeables = measurables.mapIndexed { i, m ->
            m.measure(Constraints.fixed(width(i).roundToInt().coerceAtLeast(0), h.coerceAtLeast(0)))
        }
        layout(constraints.maxWidth, h) {
            placeables.forEachIndexed { i, p ->
                val lx = left(i).roundToInt()
                val x = if (isRtl) constraints.maxWidth - lx - p.width else lx
                p.place(x, 0)
            }
        }
    }
}

/**
 * 主胶囊玻璃独立叶组合：使用稳定最大宽度行容器 + [hold] + [fillMerge] 绘制动态胶囊，
 * 且把 [capture] 读取隔离在叶节点内，避免按压透镜状态切换引起外层附件条或搜索框重组。
 */
@Composable
private fun MainTabBarGlassLayer(
    rowTop: Float,
    height: Dp,
    heightPx: Float,
    barGlass: MochiBackdrop,
    capture: () -> Boolean,
    observeCapture: () -> Unit,
    backdrop: Backdrop,
    glass: MochiGlass,
    faceBackdrop: Backdrop,
    glow: GlassGlowState,
    dark: () -> Boolean,
    darkAmount: () -> Float,
    scaleX: () -> Float,
    scaleY: () -> Float,
    hold: () -> Rect?,
    fillMerge: (GlassMergeBuffer) -> Boolean,
) {
    val activeCapture = capture()
    Box(
        Modifier
            .offset { IntOffset(0, rowTop.roundToInt()) }
            .fillMaxWidth()
            .height(height),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .sampleOutset()
                .mochiWindowBackdropSource(
                    barGlass,
                    capture = activeCapture,
                    bakeOffscreen = true,
                    observeState = if (activeCapture) observeCapture else null,
                ),
        ) {
            GlassBody(
                backdrop = backdrop,
                glass = glass,
                faceBackdrop = faceBackdrop,
                glow = glow,
                dark = dark,
                darkAmount = darkAmount,
                modifier = Modifier
                    .padding(SampleMargin)
                    .fillMaxSize(),
                scaleX = scaleX,
                scaleY = scaleY,
                hold = hold,
                recipeSide = { heightPx },
                fillMerge = fillMerge,
            )
        }
    }
}

private class MainHoldCache {
    private var l = Float.NaN
    private var t = Float.NaN
    private var r = Float.NaN
    private var b = Float.NaN
    private var cached: Rect? = null

    fun get(left: Float, top: Float, right: Float, bottom: Float): Rect {
        val prev = cached
        if (prev != null && left == l && top == t && right == r && bottom == b) return prev
        l = left
        t = top
        r = right
        b = bottom
        return Rect(left, top, right, bottom).also { cached = it }
    }
}

@Composable
internal fun BindGlassTabMotion(
    state: GlassTabState,
    link: TabBarLink?,
    n: Int,
    inlineFocus: TabInlineFocus? = null,
    selected: () -> Int,
) {
    // 外部换了选中项（比如左右滑页面、程序里切标签）：选中块滑过去，不鼓起。
    // 在 MochiTabScaffold 里（有 TabBarLink）：等页面预热完、真正起步才出发，和页面同起同停；
    // 拖页面时跟着拖动进度走，松手接着页面的速度。按住标签栏时的透镜（按下、拖动、松手）照旧立刻跟手指
    val currentSelection by rememberUpdatedState(selected)
    LaunchedEffect(state, link, n, inlineFocus) {
        var wasSwiping = false
        snapshotFlow {
            val swipe = link?.swipe ?: Float.NaN
            val shown = link?.shown(n) ?: currentSelection()
            val pending = link?.pending ?: -1
            Triple(swipe, shown, pending)
        }.collect { (swipe, shown, pending) ->
            val swiping = !swipe.isNaN()
            val handoff = if (wasSwiping && !swiping) link?.handoff else null
            wasSwiping = swiping
            if (state.held) return@collect
            when {
                swiping -> {
                    inlineFocus?.onPageSwipe(state.value, n)
                    state.follow(swipe)
                }

                handoff != null -> {
                    inlineFocus?.retarget(shown, state.value, n, swiping = false)
                    state.slideTo(shown.toFloat(), handoff)
                }

                pending >= 0 && state.target == pending.toFloat() -> Unit

                state.target != shown.toFloat() -> {
                    inlineFocus?.retarget(shown, state.value, n, swiping = false)
                    state.slideTo(shown.toFloat())
                }
            }
        }
    }
}

internal fun Modifier.tabLens(
    glassBackdrop: Backdrop,
    glass: MochiGlass,
    pressProgress: () -> Float,
    indicatorColor: () -> Color,
    stretchX: () -> Float,
    stretchY: () -> Float,
    observeBackdrop: (() -> Unit)? = null,
    shape: () -> Shape = { MochiCapsule },
): Modifier = drawBackdrop(
    backdrop = glassBackdrop,
    shape = shape,
    effects = {
        val p = pressProgress().coerceAtLeast(0f)
        if (p > 0.002f && glass.style != MochiGlassStyle.Frosted) {
            lens(
                LensRefractionHeight.toPx() * p,
                LensRefractionAmount.toPx() * p,
                chromaticAberration = true,
            )
        }
    },
    highlight = {
        val p = pressProgress().coerceIn(0f, 1f)
        if (p > 0.002f) Highlight.Default.copy(alpha = p) else null
    },
    shadow = {
        val p = pressProgress().coerceIn(0f, 1f)
        if (p > 0.002f) Shadow(alpha = p) else null
    },
    innerShadow = {
        val p = pressProgress().coerceIn(0f, 1f)
        if (p > 0.002f) InnerShadow(radius = LensInnerShadow * p, alpha = p) else null
    },
    layerBlock = {
        scaleX = stretchX()
        scaleY = stretchY()
    },
    onDrawSurface = {
        observeBackdrop?.invoke()
        val p = pressProgress().coerceIn(0f, 1f)
        if (p < 0.999f) drawRect(indicatorColor(), alpha = 1f - p)
        if (p > 0.001f) drawRect(Color.Black.copy(alpha = 0.03f * p))
    },
)
