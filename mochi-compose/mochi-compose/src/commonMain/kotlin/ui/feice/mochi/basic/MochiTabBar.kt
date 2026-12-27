// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.jellyStretch
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.resolved
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballRenderer
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.navigation.mochiNavOccluder
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lerp
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.lerpRect
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsShaders

/**
 * 底部标签栏，用来切换应用的几个主要页面，通常放三到五个标签。
 * 页面里切换同类内容用 [MochiTabRow] 或 [MochiSegmentedControl]。
 *
 * 需要保存每个标签的滚动位置，并在宽屏上换成侧栏时，用 `MochiTabScaffold`，它已经包含标签栏。
 * 可以在标签上按住拖动来切换。
 *
 * @param selectedIndex 当前标签的序号，从 0 开始。
 * @param onSelect 切换标签时调用，参数是新的序号。
 * @param items 标签列表。
 * @param scrollBehavior 向下滚动时收成一个小图标，向上滚动时恢复。传 `null` 时始终完整显示。
 * @param behavior 高度、宽度和是否显示文字。只显示图标时用 [MochiTabBarDefaults.iconOnlyBehavior]。
 * @param windowInsets 需要避开的系统区域，默认避开底部导航栏。
 * @param onReselect 点击已经选中的标签时调用，通常用来滚回顶部。
 * @param search 标签栏右侧的搜索按钮，点击后展开成搜索框。
 * @param accessory 标签栏上方的附加内容，例如正在播放的歌曲。参数为 `true` 时空间变窄，应显示精简版。
 * @param material 玻璃材质。传 `null` 时使用纯色背景。
 * @param backdrop 玻璃外观使用的背景内容，通常由外层页面自动提供。
 */
@Composable
public fun MochiTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    items: ImmutableList<MochiTabItem>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollBehavior: MochiTabBarScrollBehavior? = null,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    behavior: MochiTabBarBehavior = MochiTabBarDefaults.behavior(),
    windowInsets: WindowInsets = MochiTabBarDefaults.windowInsets,
    onReselect: ((Int) -> Unit)? = null,
    search: MochiTabBarSearch? = null,
    accessory: (@Composable (inline: Boolean) -> Unit)? = null,
    material: MochiGlass? = MochiTheme.materials.bar,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
) {
    MochiTabBar(
        selectedIndex, onSelect, items, false, modifier, enabled, scrollBehavior, colors, behavior,
        windowInsets, onReselect, search, accessory, material, backdrop,
    )
}

/**
 * 可以只显示文字，并在两端放独立按钮的底部标签栏。基本用法与不带 [textOnly] 的重载相同。
 *
 * @param selectedIndex 当前标签的序号，从 0 开始。
 * @param onSelect 切换标签时调用，参数是新的序号。
 * @param items 标签列表。
 * @param textOnly 是否只显示文字，不显示图标。
 * @param scrollBehavior 向下滚动时收成一个小图标，向上滚动时恢复。传 `null` 时始终完整显示。
 * @param behavior 高度、宽度和是否显示文字。
 * @param windowInsets 需要避开的系统区域，默认避开底部导航栏。
 * @param onReselect 点击已经选中的标签时调用，通常用来滚回顶部。
 * @param search 标签栏右侧的搜索按钮，点击后展开成搜索框。
 * @param accessory 标签栏上方的附加内容。参数为 `true` 时空间变窄，应显示精简版。
 * @param material 玻璃材质。传 `null` 时使用纯色背景。
 * @param backdrop 玻璃外观使用的背景内容，通常由外层页面自动提供。
 * @param leadingAction 标签栏左侧的独立按钮。
 * @param trailingAction 标签栏右侧的独立按钮。
 * @param onCapsuleRectChange 标签栏位置或大小变化时调用，用来让其他元素与它对齐。
 */
@Composable
public fun MochiTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    items: ImmutableList<MochiTabItem>,
    textOnly: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollBehavior: MochiTabBarScrollBehavior? = null,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    behavior: MochiTabBarBehavior = MochiTabBarDefaults.behavior(),
    windowInsets: WindowInsets = MochiTabBarDefaults.windowInsets,
    onReselect: ((Int) -> Unit)? = null,
    search: MochiTabBarSearch? = null,
    accessory: (@Composable (inline: Boolean) -> Unit)? = null,
    material: MochiGlass? = MochiTheme.materials.bar,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    leadingAction: MochiTabBarAction? = null,
    trailingAction: MochiTabBarAction? = null,
    onCapsuleRectChange: ((Rect) -> Unit)? = null,
) {
    val n = items.size
    if (n == 0) return
    val glass = material.resolved()
    if (glass != null) {
        MochiGlassTabBar(
            selectedIndex,
            onSelect,
            items,
            enabled,
            colors,
            behavior,
            textOnly,
            windowInsets,
            onReselect,
            scrollBehavior,
            search,
            accessory,
            glass,
            backdrop,
            modifier,
            leadingAction = leadingAction,
            trailingAction = trailingAction,
            onCapsuleRectChange = onCapsuleRectChange,
        )
        return
    }
    val density = LocalDensity.current
    val currentDensity by rememberUpdatedState(density)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = mochiReduceMotion()
    val dark = MochiTheme.colorScheme.isDark
    val shadows = MochiTheme.shadows
    val raisedShadow = remember(shadows.raised, density, dark) { shadows.raised.resolve(density, dark) }
    val liftedShadow = remember(shadows.lifted, density, dark) { shadows.lifted.resolve(density, dark) }
    val haptics = rememberMochiHaptics(behavior.hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val state = remember { TabBarState(selectedIndex.toFloat()) }
    state.reduceMotion = reduce
    val selected by rememberUpdatedState(selectedIndex.coerceIn(0, n - 1))
    val inlineFocus = remember { TabInlineFocus(selected) }
    // 在 MochiTabScaffold 里：选中块等页面起步再出发、拖页面时跟手（见 TabBarLink）
    val link = LocalTabBarLink.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnReselect by rememberUpdatedState(onReselect)
    val currentSearch by rememberUpdatedState(search)
    val currentLeadingAction by rememberUpdatedState(leadingAction)
    val currentTrailingAction by rememberUpdatedState(trailingAction)
    val currentOnCapsuleRect by rememberUpdatedState(onCapsuleRectChange)
    var pressedSideAction by remember { mutableIntStateOf(0) }
    // 两处光：选中块上一处、底栏上一处（大小不同，半径各按自己算）
    val glow = rememberMochiGlowState()
    val barGlow = rememberMochiGlowState()
    val renderer = rememberMochiMetaballRenderer()
    val linkRenderer = rememberMochiMetaballRenderer()
    val barPath = remember { G2PathCache() }
    val frameCache = remember { TabBarFrameCache() }
    val lift = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    // 搜索展开进度：和滚动收起同一种弹簧
    val searchActive = search?.active == true
    val searchProgress = remember { Animatable(if (searchActive) 1f else 0f) }
    if (search != null) BackHandler(enabled = searchActive) { search.onActiveChange(false) }

    val hPx = with(density) { behavior.height.toPx() }
    val padPx = with(density) { BarPadding.toPx() }
    val gapPx = with(density) { SideGap.toPx() }
    val accPx = with(density) { AccessoryHeight.toPx() }
    val searchSlot = if (search != null) gapPx + hPx else 0f
    val leadSlotPx = if (leadingAction != null) with(density) { TabBarSideActionWidth.toPx() } else 0f
    val trailSlotPx = if (trailingAction != null) with(density) { TabBarSideActionWidth.toPx() } else 0f
    val sideActionsPx = leadSlotPx + trailSlotPx
    // 只有选中项显示标签、且是只有图标的布局时：选中项的标签横排在图标右边，那一格按标签宽度变宽。
    // 每格多出的宽度 = 自己的标签宽 × 选中程度 t（相邻两格的 t 之和是 1），所以选中块滑动时整条宽度连续变化
    val inlineLabel = !textOnly && !behavior.showLabels && behavior.selectedLabelOnly
    val labelStyle = rememberTabLabelStyle(inline = inlineLabel, textOnly = textOnly)
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val measurer = if (inlineLabel) rememberTextMeasurer() else null
    val extras = remember(items, inlineLabel, density, fontFamilyResolver, labelStyle, measurer) {
        if (!inlineLabel || measurer == null) {
            FloatArray(n)
        } else {
            val gap = with(density) { InlineLabelGap.toPx() }
            FloatArray(n) {
                measurer.measure(items[it].label, labelStyle, maxLines = 1, softWrap = false, density = density).size.width + gap
            }
        }
    }
    val maxExtra = extras.maxOrNull() ?: 0f
    val maxBarWidthPx = with(density) { (behavior.itemWidth * n + BarPadding * 2).toPx() } + sideActionsPx
    val minBarWidthPx = padPx * 2f + sideActionsPx + n
    // 有附件条时，标签栏那一行在附件条下面
    val rowTop = if (accessory != null) accPx + gapPx else 0f
    val fusePx = with(density) { behavior.fuseRadius.toPx() }
    val linkFusePx = with(density) { LinkFuse.toPx() }
    val maxShift = with(density) { Offset(6.dp.toPx(), 3.dp.toPx()) }
    // 普通 Layout 在测量闭包写入最大宽度状态，彻底消除 BoxWithConstraints 的 Subcomposition 开销
    var maxPxState by remember { mutableFloatStateOf(0f) }

    // 标签栏不算标签时的宽度：给最宽的标签留出位置，窄屏下保底每格至少 1px
    fun fullPx(): Float = min(maxPxState - searchSlot - maxExtra, maxBarWidthPx).coerceAtLeast(minBarWidthPx)
    fun tabW(): Float = ((fullPx() - padPx * 2f - sideActionsPx) / n).coerceAtLeast(1f)

    fun isSwipingPages(): Boolean = link != null && link.swipe.isFinite()

    fun selectedness(i: Int): Float = if (inlineLabel) {
        inlineFocus.select(i, state.pos, n, isSwipingPages())
    } else {
        val pos = state.pos.coerceIn(0f, (n - 1).coerceAtLeast(0).toFloat())
        (1f - abs(pos - i)).coerceIn(0f, 1f)
    }

    // 第 i 格的左边和宽度（横排标签时选中的格子变宽；否则等宽）
    fun cellLeft(i: Int): Float {
        var x = padPx + leadSlotPx + i * tabW()
        if (inlineLabel) for (j in 0 until i) x += extras[j] * selectedness(j)
        return x
    }

    fun cellWidth(i: Int): Float = tabW() + if (inlineLabel) extras[i] * selectedness(i) else 0f

    // 这一帧标签栏（展开时）的实际宽度
    fun barWidth(): Float {
        val base = fullPx()
        if (!inlineLabel) return base
        var w = base
        for (i in 0 until n) w += extras[i] * selectedness(i)
        return w
    }
    // 按住滑选期间单调锁定不高于按下时刻的收起比例，防止列表惯性触发收起将底栏裁窄或导致 RTL 索引跳变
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

    // 这一帧三块的位置：展开 →（按 collapse）滚动收起 →（按搜索进度）搜索，逐段插值（同帧多次读取走缓存）
    fun frame(): TabBarFrame = frameCache.get(
        maxPx = maxPxState,
        barWidth = barWidth(),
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
            searchProgress.animateTo(target, MochiMotionTokens.Present)
        }
    }

    val motionTarget = link?.let { if (it.pending in 0 until n) it.pending else it.shown(n) } ?: selected
    val swipingPages = isSwipingPages()
    LaunchedEffect(inlineFocus, motionTarget, swipingPages, n) {
        if (swipingPages) {
            inlineFocus.onPageSwipe(state.pos, n)
        } else if (!state.held) {
            inlineFocus.retarget(motionTarget, state.pos, n, swiping = false)
        }
    }
    LaunchedEffect(state, selected) { state.wake() }
    LaunchedEffect(state, n, hPx, link, haptics) {
        state.run(n, { link?.shown(n) ?: selected }, haptics, { Size(fullPx(), hPx) }, maxShift, link)
    }

    // 第 x 项的选中块位置（没变形；收起时过渡到那一个圆，RTL 下按底栏当前宽度镜像）
    fun slot(x: Float, c: Float, mainWidth: Float, isRtl: Boolean): Rect {
        val tw = tabW()
        val r = if (inlineLabel) {
            // 落在两格之间时在两格之间按比例插值；拖出两端时按格宽往外延伸
            val k = if (x < 0f) 0 else x.toInt().coerceAtMost(n - 1)
            val f = x - k
            val a = Rect(cellLeft(k), padPx, cellLeft(k) + cellWidth(k), hPx - padPx)
            if (k + 1 < n && f > 0f) {
                lerpRect(a, Rect(cellLeft(k + 1), padPx, cellLeft(k + 1) + cellWidth(k + 1), hPx - padPx), f)
            } else {
                a.translate(f * tw, 0f)
            }
        } else {
            Rect(padPx + leadSlotPx + x * tw, padPx, padPx + leadSlotPx + (x + 1f) * tw, hPx - padPx)
        }
        val logical = lerpRect(r, Rect(padPx, padPx, hPx - padPx, hPx - padPx), c)
        return if (isRtl) {
            Rect(mainWidth - logical.right, logical.top, mainWidth - logical.left, logical.bottom)
        } else {
            logical
        }
    }

    // 浮在内容上面的栏：从这一页的卡片打开时先盖在变形的容器上再淡掉（mochiNavOccluder）
    Layout(
        content = {
            Box(Modifier.fillMaxWidth().height(with(density) { (rowTop + hPx).toDp() })) {
                // 进入 / 退出搜索的途中，标签栏和搜索框之间拉出融球颈（画在两者下面；静止时没有）
                if (search != null) {
                    Spacer(
                        Modifier.matchParentSize().drawBehind {
                            val s = searchProgress.value.coerceIn(0f, 1f)
                            val envelope = 4f * s * (1f - s)
                            if (envelope > 0.01f && linkFusePx > 0f) {
                                val f = frame()
                                val isRtl = layoutDirection == LayoutDirection.Rtl
                                val mainRect = if (isRtl) {
                                    Rect(size.width - f.main.right, f.main.top, size.width - f.main.left, f.main.bottom)
                                } else {
                                    f.main
                                }
                                val searchRect = if (isRtl) {
                                    Rect(size.width - f.search.right, f.search.top, size.width - f.search.left, f.search.bottom)
                                } else {
                                    f.search
                                }
                                drawMochiMetaball(
                                    linkRenderer,
                                    MochiMetaballFrame(
                                        a = MochiBlob(mainRect, mainRect.height / 2f),
                                        b = MochiBlob(searchRect, searchRect.height / 2f),
                                        fuse = linkFusePx * envelope,
                                        blend = 0f,
                                    ),
                                    MochiMetaballColors(colors.container, colors.container, Color.Transparent),
                                )
                            }
                        },
                    )
                }
                if (accessory != null) {
                    TabBarAccessory(
                        rect = { frame().accessory },
                        alpha = { frame().accessoryAlpha },
                        inline = scrollBehavior?.collapsed == true,
                        blocked = searchActive,
                        colors = colors,
                        plate = solidPlate(colors, dark),
                        content = accessory,
                    )
                }
                if (search != null) {
                    TabBarSearchField(
                        search = search,
                        rect = { frame().search },
                        progress = { searchProgress.value },
                        height = behavior.height,
                        colors = colors,
                        plate = solidPlate(colors, dark),
                    )
                }
                Box(
                    Modifier
                        .offset { IntOffset(frame().main.left.roundToInt(), rowTop.roundToInt()) }
                        // 收起时宽度连续变窄（只重新布局，不重组）
                        .layout { m, _ ->
                            val w = frame().main.width.roundToInt().coerceAtLeast(0)
                            val h = hPx.roundToInt().coerceAtLeast(0)
                            val p = m.measure(Constraints.fixed(w, h))
                            layout(w, h) { p.place(0, 0) }
                        }
                        .drawBehind {
                            val isRtl = layoutDirection == LayoutDirection.Rtl
                            val s = jellyStretch(state.vel) * behavior.gel
                            val lv = lift.value
                            val sy = 1f + (lv - 1f) * 0.35f
                            val c = barCollapse()
                            // 这一帧的选中块和底栏：底栏始终包住选中块（四周留 padPx），竖直范围跟着选中块，所以圆角同心
                            val ind = slot(state.pos, c, size.width, isRtl)
                                .scaleAround((1f + s) * lv, jellyCrossScale(s) * sy)
                                .translate(state.offset)
                            val grow = max(0f, (ind.height - (hPx - padPx * 2f)) / 2f)
                            val base = Rect(-grow, 0f, size.width + grow, hPx).translate(state.offset)
                            val bar = Rect(
                                min(base.left, ind.left - padPx),
                                ind.top - padPx,
                                max(base.right, ind.right + padPx),
                                ind.bottom + padPx,
                            )
                            val barP = barPath.get(bar, bar.height / 2f, 1f)
                            // 柔和的双层投影，跟着变形后的底栏轮廓走；按住浮起时更深更软
                            val raised = if (behavior.pressScale > 1f) {
                                ((lv - 1f) / (behavior.pressScale - 1f)).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val tabShadow = when {
                                raised <= 0f -> raisedShadow
                                raised >= 1f -> liftedShadow
                                else -> lerp(shadows.raised, shadows.lifted, raised).resolve(this, dark)
                            }
                            drawMochiShadow(
                                bar,
                                bar.height / 2f,
                                tabShadow,
                                colors.shadow,
                                opaqueInterior = colors.container.alpha >= 1f,
                            )
                            drawPath(barP, colors.container)
                            if (barGlow.intensity > 0.01f) {
                                drawGlow(barGlow, Outline.Generic(barP), barGlow.center, intensityScale = 0.6f, base = colors.container)
                            }
                            drawTabIndicator(state, ind, tabW(), renderer, colors, glow, fusePx, vertical = false) {
                                slot(it, c, size.width, isRtl).translate(state.offset)
                            }
                        }
                        .pointerInput(enabled, n, padPx, leadSlotPx, trailSlotPx, inlineLabel, rtl) {
                            if (!enabled) return@pointerInput
                            fun indexAt(x: Float): Float {
                                val localX = if (rtl) size.width - x else x
                                val tw = tabW()
                                if (!inlineLabel) return (localX - padPx - leadSlotPx - tw / 2f) / tw
                                // 格子不等宽：找到手指所在的格子，按格内位置换算成小数的「第几项」
                                for (i in 0 until n) {
                                    val l = cellLeft(i)
                                    val w = cellWidth(i).coerceAtLeast(1f)
                                    if (localX < l + w || i == n - 1) return i + (localX - l) / w - 0.5f
                                }
                                return n - 1f
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                if (barCollapse() > 0.5f) {
                                    down.consume()
                                    if (waitForUpOrCancellation() != null) {
                                        // 搜索中点小圆：退出搜索；滚动收起时点它：展开
                                        val s = currentSearch
                                        if (s != null && s.active) s.onActiveChange(false) else scrollBehavior?.expand()
                                    }
                                    return@awaitEachGesture
                                }
                                val localDownX = if (rtl) size.width - down.position.x else down.position.x
                                val hitLeading = leadSlotPx > 0f && localDownX < padPx + leadSlotPx
                                val hitTrailing = !hitLeading && trailSlotPx > 0f && localDownX > size.width - padPx - trailSlotPx
                                if (hitLeading || hitTrailing) {
                                    down.consume()
                                    pressedSideAction = if (hitLeading) -1 else 1
                                    val barGlowR = MochiGlowDefaults.radius(Size(fullPx(), hPx), this)
                                    scope.launch { barGlow.press(down.position, barGlowR) }
                                    val up = try {
                                        waitForUpOrCancellation()
                                    } finally {
                                        pressedSideAction = 0
                                        barGlow.markReleased()
                                        scope.launch { barGlow.release() }
                                    }
                                    if (up != null) {
                                        val localUpX = if (rtl) size.width - up.position.x else up.position.x
                                        val inY = up.position.y in -hPx * 0.5f..hPx * 1.5f
                                        val inX = if (hitLeading) {
                                            localUpX <= padPx + leadSlotPx + 8f
                                        } else {
                                            localUpX >= size.width - padPx - trailSlotPx - 8f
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
                                val indGlowR = MochiGlowDefaults.radius(Size(tabW(), hPx - padPx * 2f), this)
                                val barGlowR = MochiGlowDefaults.radius(Size(fullPx(), hPx), this)
                                val initialTab = snapPressTabIndex(indexAt(down.position.x), n)
                                inlineFocus.retarget(initialTab, state.pos, n, isSwipingPages())
                                state.finger = initialTab.toFloat()
                                state.drag = Offset.Zero
                                state.dragging = false
                                state.held = true
                                scope.launch { glow.press(down.position, indGlowR) }
                                scope.launch { barGlow.press(down.position, barGlowR) }
                                scope.launch { lift.animateTo(behavior.pressScale, MochiMotionTokens.PressDown) }
                                var released = false
                                var dragged = false
                                var target = initialTab
                                val touchSlop = viewConfiguration.touchSlop
                                try {
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) {
                                            released = true
                                            break
                                        }
                                        if (scrollBehavior?.collapsed == true) scrollBehavior.expand()
                                        if (!dragged && (ch.position - down.position).getDistance() > touchSlop) {
                                            dragged = true
                                            state.dragging = true
                                            inlineFocus.beginScrub(state.pos, n, isSwipingPages())
                                        }
                                        if (dragged) {
                                            state.finger = indexAt(ch.position.x)
                                            state.drag = ch.position - down.position
                                        }
                                        glow.moveTo(ch.position)
                                        barGlow.moveTo(ch.position)
                                        ch.consume()
                                    }
                                    target = if (dragged) state.finger.roundToInt().coerceIn(0, n - 1) else initialTab
                                } finally {
                                    val settleTarget = if (released) target else null
                                    inlineFocus.endGesture(settleTarget ?: selected, state.pos, n, isSwipingPages())
                                    state.release(settleTarget)
                                    glow.markReleased()
                                    barGlow.markReleased()
                                    scope.launch { glow.release() }
                                    scope.launch { barGlow.release() }
                                    scope.launch { lift.animateTo(1f, MochiMotionTokens.PressRelease) }
                                }
                                if (released && target != selected) {
                                    if (!dragged) currentHaptics.tick()
                                    currentOnSelect(target)
                                }
                                if (released && target == selected) {
                                    currentOnReselect?.invoke(target)
                                }
                            }
                        },
                ) {
                    val showCollapsed by remember { derivedStateOf { barCollapse() > 0f } }
                    val activeIndex by remember(state, link, n) {
                        derivedStateOf {
                            val shown = link?.shown(n) ?: selected
                            if (shown == selected || abs(state.pos - selected) < abs(state.pos - shown)) selected else shown
                        }
                    }
                    // 静止态单树快路径：非拖动、非切页动画时只组合绘制 1 棵图标子树，省去每项双层图标与多余 graphicsLayer
                    val settled by remember(state, link, n) {
                        derivedStateOf {
                            val target = link?.shown(n) ?: selected
                            !state.held &&
                                (link == null || link.swipe.isNaN()) &&
                                abs(state.pos - target) < 0.001f &&
                                abs(state.tail - target) < 0.001f &&
                                abs(state.vel) < 0.01f &&
                                abs(state.offset.x) < 0.01f &&
                                abs(state.offset.y) < 0.01f
                        }
                    }
                    Row(
                        Modifier
                            .wrapContentWidth(Alignment.Start, unbounded = true)
                            .layout { measurable, constraints ->
                                val w = (fullPx() + maxExtra).roundToInt().coerceAtLeast(0)
                                val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                                layout(w, p.height) { p.place(0, 0) }
                            }
                            .fillMaxHeight()
                            .padding(
                                start = BarPadding + (if (leadingAction != null) TabBarSideActionWidth else 0.dp),
                                end = (if (inlineLabel) 0.dp else BarPadding) +
                                    (if (trailingAction != null) TabBarSideActionWidth else 0.dp),
                            )
                            .then(
                                if (settled && !showCollapsed) {
                                    Modifier
                                } else {
                                    Modifier
                                        .graphicsLayer {
                                            alpha = 1f - smoothstep(0f, 0.6f, barCollapse())
                                            // 跟着底栏一起挪（只平移，不缩放，文字不变形）
                                            translationX = state.offset.x
                                            translationY = state.offset.y
                                        }
                                        .drawWithContent {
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
                                        }
                                },
                            ),
                    ) {
                        items.forEachIndexed { i, item ->
                            val isSelected = activeIndex == i
                            if (textOnly) {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .tabSemantics(item.label, i == selected, enabled) {
                                            if (i != selected) {
                                                currentHaptics.tick()
                                                currentOnSelect(i)
                                            } else {
                                                currentOnReselect?.invoke(i)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (settled) {
                                        Text(
                                            item.label,
                                            color = if (isSelected) colors.selectedContent else colors.content,
                                            style = labelStyle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                        )
                                    } else {
                                        BasicText(
                                            item.label,
                                            style = labelStyle,
                                            color = { lerp(colors.content, colors.selectedContent, selectedness(i)) },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                        )
                                    }
                                    MochiBadge(item.badge, badgeAnchor(item.badge), colors.badge, colors.onBadge)
                                }
                                return@forEachIndexed
                            }
                            val icon = @Composable {
                                // 被选中的那一下，图标弹一下（iOS 26 的标签图标）；静止态单树直绘，运动态双层交叉淡变
                                Box(
                                    Modifier.size(24.dp).mochiBounce(isSelected, depth = 0.16f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val sel = item.selectedIcon
                                    if (settled) {
                                        if (isSelected) {
                                            (sel ?: item.icon)(colors.selectedContent)
                                        } else {
                                            item.icon(colors.content)
                                        }
                                    } else {
                                        Box(
                                            Modifier.graphicsLayer { alpha = 1f - selectedness(i) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            item.icon(colors.content)
                                        }
                                        Box(
                                            Modifier.graphicsLayer { alpha = selectedness(i) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            (sel ?: item.icon)(colors.selectedContent)
                                        }
                                    }
                                    MochiBadge(item.badge, badgeAnchor(item.badge), colors.badge, colors.onBadge)
                                }
                            }
                            if (inlineLabel) {
                                // 图标 + 右边的标签：整体在格子里居中；没选中时标签宽度是 0、图标居中
                                InlineTabCell(
                                    width = { cellWidth(i) },
                                    selectedness = { selectedness(i) },
                                    extra = extras[i],
                                    icon = icon,
                                    modifier = Modifier.tabSemantics(item.label, i == selected, enabled) {
                                        if (i != selected) {
                                            currentHaptics.tick()
                                            currentOnSelect(i)
                                        } else {
                                            currentOnReselect?.invoke(i)
                                        }
                                    },
                                ) {
                                    if (settled) {
                                        Text(
                                            item.label,
                                            color = if (isSelected) colors.selectedContent else colors.content,
                                            style = labelStyle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                        )
                                    } else {
                                        BasicText(
                                            item.label,
                                            style = labelStyle,
                                            color = { lerp(colors.content, colors.selectedContent, selectedness(i)) },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                        )
                                    }
                                }
                            } else {
                                // 只在选中时显示标签：没选中的图标在整格里居中，选中时往上让出标签的位置、标签淡入
                                val shift = if (behavior.showLabels && behavior.selectedLabelOnly) LabelShift else 0.dp
                                Column(
                                    Modifier.weight(1f).fillMaxHeight().tabSemantics(item.label, i == selected, enabled) {
                                        if (i != selected) {
                                            currentHaptics.tick()
                                            currentOnSelect(i)
                                        } else {
                                            currentOnReselect?.invoke(i)
                                        }
                                    },
                                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    if (shift <= 0.dp || (settled && isSelected)) {
                                        icon()
                                    } else if (settled) {
                                        Box(Modifier.offset(y = shift)) { icon() }
                                    } else {
                                        Box(Modifier.graphicsLayer { translationY = shift.toPx() * (1f - selectedness(i)) }) { icon() }
                                    }
                                    // iOS 26 标签文字：10pt Semibold；只有图标的布局不放文字，图标在整格里居中
                                    if (behavior.showLabels) {
                                        val labelModifier = when {
                                            shift <= 0.dp || (settled && isSelected) -> Modifier

                                            settled -> Modifier.drawWithContent {}

                                            else ->
                                                Modifier
                                                    .graphicsLayer {
                                                        val s = selectedness(i)
                                                        mochiBlurAlpha(labelAlpha(s), labelBlur(s))
                                                        translationY = shift.toPx() * (1f - s)
                                                    }
                                                    .mochiBlur { labelBlur(selectedness(i)) }
                                        }
                                        if (settled) {
                                            Text(
                                                item.label,
                                                modifier = labelModifier,
                                                color = if (isSelected) colors.selectedContent else colors.content,
                                                style = labelStyle,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false,
                                            )
                                        } else {
                                            BasicText(
                                                item.label,
                                                style = labelStyle,
                                                color = { lerp(colors.content, colors.selectedContent, selectedness(i)) },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false,
                                                modifier = labelModifier,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (leadingAction != null && !showCollapsed) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = BarPadding)
                                .size(TabBarSideActionWidth, behavior.height - BarPadding * 2)
                                .graphicsLayer {
                                    translationX = state.offset.x
                                    translationY = state.offset.y
                                    if (pressedSideAction == -1) {
                                        alpha = 0.65f
                                        scaleX = 0.92f
                                        scaleY = 0.92f
                                    }
                                }
                                .sideActionSemantics(leadingAction.contentDescription, enabled, leadingAction.onClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            leadingAction.icon(colors.content)
                        }
                    }
                    if (trailingAction != null && !showCollapsed) {
                        Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = BarPadding)
                                .size(TabBarSideActionWidth, behavior.height - BarPadding * 2)
                                .graphicsLayer {
                                    translationX = state.offset.x
                                    translationY = state.offset.y
                                    if (pressedSideAction == 1) {
                                        alpha = 0.65f
                                        scaleX = 0.92f
                                        scaleY = 0.92f
                                    }
                                }
                                .sideActionSemantics(trailingAction.contentDescription, enabled, trailingAction.onClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            trailingAction.icon(colors.content)
                        }
                    }
                    if (showCollapsed) {
                        Box(
                            Modifier
                                .size(behavior.height)
                                .graphicsLayer { alpha = smoothstep(0.4f, 1f, barCollapse()) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (textOnly) {
                                Text(
                                    items[activeIndex].label,
                                    color = colors.selectedContent,
                                    style = labelStyle,
                                    maxLines = 1,
                                )
                            } else {
                                (items[activeIndex].selectedIcon ?: items[activeIndex].icon)(colors.selectedContent)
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
        val p = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(max(constraints.minWidth, p.width), max(constraints.minHeight, p.height)) {
            p.place(0, 0)
        }
    }
}

internal fun Modifier.sideActionSemantics(description: String?, enabled: Boolean, onClick: () -> Unit): Modifier = clearAndSetSemantics {
    role = Role.Button
    if (description != null) contentDescription = description
    if (!enabled) {
        disabled()
    } else {
        onClick {
            onClick()
            true
        }
    }
}

/** 一帧里标签栏、搜索圆钮 / 搜索框、附件条各自的位置（px，相对整个标签栏区域） */
@Immutable
internal class TabBarFrame(val main: Rect, val search: Rect, val accessory: Rect, val accessoryAlpha: Float)

/**
 * 纯色、玻璃标签栏共用的排布：展开 →（按 [collapse]）滚动收起 →（按 [search] 进度）搜索，逐段插值。
 * 标签栏和搜索圆钮之间始终隔 [gap]，所以途中的融球颈长度不变
 */
internal fun tabBarFrame(
    maxPx: Float,
    barWidth: Float,
    searchSlot: Float,
    rowTop: Float,
    height: Float,
    gap: Float,
    accessoryHeight: Float,
    hasAccessory: Boolean,
    hasSearch: Boolean,
    collapse: Float,
    search: Float,
): TabBarFrame {
    val rowW = barWidth + searchSlot
    val left = (maxPx - rowW) / 2f
    val y1 = rowTop + height
    val eMain = Rect(left, rowTop, left + barWidth, y1)
    val eSearch = Rect(eMain.right + gap, rowTop, eMain.right + gap + height, y1)
    val eAcc = Rect(left, 0f, left + rowW, accessoryHeight)
    // 收起：有附件条时小圆贴左、搜索贴右、附件条填满中间；没有附件条时小圆留在原来的左端
    val cLeft = if (hasAccessory) 0f else left
    val cMain = Rect(cLeft, rowTop, cLeft + height, y1)
    val cSearch = if (hasAccessory) {
        Rect(maxPx - height, rowTop, maxPx, y1)
    } else {
        Rect(cMain.right + gap, rowTop, cMain.right + gap + height, y1)
    }
    val cAcc = Rect(cMain.right + gap, rowTop, if (hasSearch) cSearch.left - gap else maxPx, y1)
    val sMain = Rect(0f, rowTop, height, y1)
    val sSearch = Rect(height + gap, rowTop, maxPx, y1)
    return TabBarFrame(
        main = lerpRect(lerpRect(eMain, cMain, collapse), sMain, search),
        search = lerpRect(lerpRect(eSearch, cSearch, collapse), sSearch, search),
        accessory = lerpRect(eAcc, cAcc, collapse),
        accessoryAlpha = (1f - search).coerceIn(0f, 1f),
    )
}

/** 放在 [rect] 给的位置、大小（每帧只重新布局，不重组） */
internal fun Modifier.placedAt(rect: () -> Rect): Modifier = this
    .offset { rect().topLeft.let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
    .layout { m, _ ->
        val r = rect()
        val w = r.width.roundToInt().coerceAtLeast(0)
        val h = r.height.roundToInt().coerceAtLeast(0)
        val p = m.measure(Constraints.fixed(w, h))
        layout(w, h) { p.place(0, 0) }
    }

/** 标签栏和搜索圆钮 / 附件条之间的间距 */
internal val SideGap = 8.dp

/** 附件条展开时的高度 */
internal val AccessoryHeight = 48.dp

/** 进入 / 退出搜索途中，标签栏和搜索框之间融球颈的最大半径 */
private val LinkFuse = 14.dp

private val BarPadding = 4.dp

/** 两种导航共用尾滴比例与融合上限。沿运动方向取步长，沿短轴限制融球颈。 */
internal inline fun DrawScope.drawTabIndicator(
    state: TabBarState,
    ind: Rect,
    step: Float,
    renderer: MochiMetaballRenderer,
    colors: MochiTabBarColors,
    glow: MochiGlowState,
    fusePx: Float,
    vertical: Boolean,
    cornerRadiusPx: Float = Float.NaN,
    tailCell: (Float) -> Rect,
) {
    // 选中块后面拖着的水滴：一开始就比选中块小一圈（藏在选中块里面，探出来时已经是一滴），
    // 离得越远越小，和选中块之间拉出融球颈。
    // smin(a, b, k) 在 |a-b| < k 的地方都会往外胀 (k-|a-b|)²/4k。选中块平直的上下沿外面 |a-b| 恰好是
    // 两者半高差 hd，所以只有 k ≤ hd 才完全不胀，否则点快了交界处会鼓起来。
    // 水滴高度按这一帧选中块的实际高度算（果冻压扁时也跟着变矮），hd 始终够大，颈不会太细
    if (colors.indicator.alpha <= 0.001f) return
    val tailPosition = state.dropletPosition
    val gap = abs(state.pos - tailPosition)
    val activeGlow = glow.intensity > 0.01f
    val maxIndRadius = min(ind.width, ind.height) / 2f
    val indRadius = if (cornerRadiusPx.isNaN()) maxIndRadius else cornerRadiusPx.coerceIn(0f, maxIndRadius)
    val useMetaball = fusePx > 0f &&
        (gap > 0.03f || (activeGlow && supportsShaders && MochiGraphics.shaders))
    if (useMetaball) {
        val k = lerp(0.66f, 0.45f, smoothstep(0.3f, 1.4f, gap))
        val cell = tailCell(tailPosition)
        val hw = (if (vertical) ind.width else cell.width) * k / 2f
        val hh = (if (vertical) cell.height else ind.height) * k / 2f
        val drop = Rect(cell.center.x - hw, cell.center.y - hh, cell.center.x + hw, cell.center.y + hh)
        val maxDropRadius = min(drop.width, drop.height) / 2f
        val dropRadius = if (cornerRadiusPx.isNaN()) maxDropRadius else (indRadius * k).coerceIn(0f, maxDropRadius)
        val fuseCap = max(0f, if (vertical) ind.width - drop.width else ind.height - drop.height) / 2f * 0.95f
        val fuse = fusePx * proximityFuse(drop, ind, step * 1.1f) * smoothstep(0.03f, 0.2f, gap)
        drawMochiMetaball(
            renderer,
            MochiMetaballFrame(
                a = MochiBlob(drop, dropRadius),
                b = MochiBlob(ind, indRadius),
                fuse = min(fuse, fuseCap),
                blend = 0f,
            ),
            MochiMetaballColors(colors.indicator, colors.indicator, Color.Transparent),
            glow = glow,
        )
    } else {
        val path = renderer.pathB.get(ind, indRadius, 1f)
        drawPath(path, colors.indicator)
        if (activeGlow) {
            drawGlow(glow, Outline.Generic(path), glow.center, base = colors.indicator)
        }
    }
}
