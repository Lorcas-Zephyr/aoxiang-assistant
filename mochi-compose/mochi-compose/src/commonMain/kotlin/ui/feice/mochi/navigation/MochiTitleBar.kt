// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.LocalMochiSheetCorner
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiSheetDefaults
import ui.feice.mochi.basic.isCenteredSheet
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurReveal
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.LocalMochiGlassShadow
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberSolidBackdrop
import ui.feice.mochi.effect.glass.rememberUnderTintBackdrop
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.horizontalSafeInsets
import ui.feice.mochi.utils.LocalMochiIgnoreStatusBarInsets
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsBlur

// 居中面板和已避让系统栏的模拟视口内部，标题栏与正文都从局部顶边排版。
@Composable
internal fun titleIgnoresStatusBars(centered: Boolean): Boolean = centered || LocalMochiIgnoreStatusBarInsets.current

/** Shared defaults for compact titles and the collapsed state of large-title pages. */
public object MochiTitleBarDefaults {
    /** Title-bar height excluding the status-bar inset. */
    public val Height: Dp = 50.dp

    /** 标题和按钮相对顶栏中心向上偏移的距离，让它们离状态栏更近。 */
    public val ContentLift: Dp = 3.dp

    /** 宽屏上正文的默认最大宽度。需要占满宽度时传 `Dp.Unspecified`。 */
    public val MaxContentWidth: Dp = 704.dp

    /**
     * 根据容器宽度计算左右留白，让正文在宽屏上居中，不会过宽。
     *
     * @param containerWidth 容器宽度。
     * @param maxContentWidth 正文最大宽度。
     * @param minPadding 至少留出的距离，窄屏上使用这个值。
     */
    public fun readableHorizontalPadding(containerWidth: Dp, maxContentWidth: Dp = MaxContentWidth, minPadding: Dp = 16.dp): Dp {
        if (!containerWidth.isSpecified || !maxContentWidth.isSpecified || maxContentWidth == Dp.Infinity) {
            return minPadding
        }
        val extra = (containerWidth - maxContentWidth) * 0.5f
        return if (extra > minPadding) extra else minPadding
    }
}

/**
 * 固定在页面顶部的标题栏，用于自己组合的页面，例如网格或地图。
 * 普通页面直接用 [MochiCompactTitleScaffold] 或 [MochiLargeTitleScaffold]，它们已经包含标题栏。
 *
 * 标题栏已经避开状态栏，不要再加状态栏的留白。背景默认始终显示，内容可以滚动时，
 * 把 [backgroundProgress] 设为 `MochiScrollEdgeDefaults.progress(listState)`，否则会遮住内容的第一行。
 *
 * @param title 标题。
 * @param subtitle 标题下方的副标题。
 * @param navigationIcon 左侧按钮，通常是 [MochiBackButton]。
 * @param actions 右侧按钮。
 * @param background 页面底色。
 * @param barHeight 标题栏高度，不含状态栏。
 * @param titleProgress 返回标题的显示程度，范围 `0f` 到 `1f`。
 * @param backgroundProgress 返回背景的显示程度，范围 `0f` 到 `1f`。
 * @param backdrop 标题栏后面的内容，让按钮显示玻璃外观。用 `rememberMochiBarBackdrop()` 创建。
 */
@Composable
public fun MochiTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    background: Color = MochiDefaults.groupedBackground(),
    barHeight: Dp = MochiTitleBarDefaults.Height,
    titleProgress: () -> Float = { 1f },
    backgroundProgress: () -> Float = titleProgress,
    backdrop: MochiBackdrop? = null,
) {
    if (backdrop != null) {
        CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
            MochiTitleBar(title, modifier, subtitle, navigationIcon, actions, background, barHeight, titleProgress, backgroundProgress)
        }
        return
    }
    // 栏的底色固定是页面底色，文字直接用主题色（由 MochiTheme 统一插值，明暗揭开期间一步到位不滞后）
    LocalMochiNavEntry.current?.let { entry ->
        if (entry.pageBackground == Color.Unspecified) entry.pageBackground = background
    }
    val tabSlot = LocalMochiTabPage.current
    val slotProgress by rememberUpdatedState(backgroundProgress)
    if (tabSlot != null) {
        val token = remember { Any() }
        if (tabSlot.topBarOwner == null || tabSlot.topBarOwner === token) {
            tabSlot.topBarOwner = token
            if (!tabSlot.hasTopBar) tabSlot.hasTopBar = true
            if (tabSlot.topBarBackground != background) tabSlot.topBarBackground = background
            if (tabSlot.topBarHeight != barHeight) tabSlot.topBarHeight = barHeight
            tabSlot.topBarProgress = { slotProgress() }
        }
        DisposableEffect(tabSlot, token) {
            onDispose {
                if (tabSlot.topBarOwner === token) {
                    tabSlot.topBarOwner = null
                    tabSlot.hasTopBar = false
                }
            }
        }
    }
    val textColor = MochiTheme.colorScheme.onSurface
    val subColor = MochiTheme.colorScheme.onSurfaceVariant
    // 栏里的玻璃（按钮、搜索框）取样「栏下面实际看到的样子」：底层背景来源 + 顶栏均匀半透明底色。
    // 纯色顶栏完全覆盖（SolidFade 且 backgroundProgress == 1）或无外部背景来源时直接走纯色背景源，
    // 保证毛玻璃与液态玻璃顶栏按钮都不会跳过纯色顶栏，同时命中单 pass 零金字塔快路径
    val hasControls = navigationIcon != null || actions != null
    val controlGlass = hasControls && glassOn(GlassRole.Control)
    val currentGlassSources = LocalGlassSources.current
    val under = if (controlGlass) LocalMochiBackdrop.current?.source ?: currentGlassSources.bar else null
    val barSource = if (controlGlass) {
        val edge = MochiTheme.materials.scrollEdge
        val dark = MochiTheme.colorScheme.isDark
        val tintScale = remember(edge, dark) {
            val canBlur = supportsBlur
            val style = when {
                edge == null -> MochiTopBarStyle.SolidFade
                edge.style.blurs && (!canBlur || edge.blur.value <= 0f) -> MochiTopBarStyle.SolidFade
                else -> edge.style
            }
            val fill = edge?.let { if (dark) it.fillDark else it.fill } ?: 1f
            when (style) {
                MochiTopBarStyle.SolidFade -> 1f
                MochiTopBarStyle.GradientBlur -> fill * 0.8f
                MochiTopBarStyle.Frosted -> fill
                MochiTopBarStyle.TranslucentFade -> fill * 0.5f
            }
        }
        val currentBg by rememberUpdatedState(background)
        val currentBgProgress by rememberUpdatedState(backgroundProgress)
        val currentTintScale by rememberUpdatedState(tintScale)
        val solidOpaque by remember(tintScale) {
            derivedStateOf {
                tintScale >= 0.999f && currentBg.alpha >= 0.999f && currentBgProgress() >= 0.999f
            }
        }
        val solidSource = rememberSolidBackdrop { currentBg }.source
        val underTintSource = if (under != null) {
            val tintProvider = remember {
                {
                    val a = currentBgProgress().coerceIn(0f, 1f) * currentTintScale
                    if (a <= 0.001f) {
                        Color.Unspecified
                    } else {
                        val bg = currentBg
                        bg.copy(alpha = bg.alpha * a)
                    }
                }
            }
            val layer = rememberUnderTintBackdrop(under.layer, tintProvider)
            val face = if (under.face === under.layer) layer else rememberUnderTintBackdrop(under.face, tintProvider)
            remember(layer, face) { GlassSource(layer, face) }
        } else {
            null
        }
        if (underTintSource != null) {
            if (solidOpaque) solidSource else underTintSource
        } else if (background.alpha > 0.001f) {
            solidSource
        } else {
            null
        }
    } else {
        null
    }
    val nav = LocalMochiNavigator.current
    val navEntry = LocalMochiNavEntry.current
    val density = LocalDensity.current
    val verticalShiftPx = with(density) { DesktopVerticalShift.toPx() }
    val shiftMaskSpanPx = with(density) { 8.dp.toPx() }
    val contentShiftY = remember(nav, navEntry, verticalShiftPx) {
        {
            if (nav != null && navEntry != null) desktopVerticalContentShiftY(nav, navEntry, verticalShiftPx) else 0f
        }
    }
    val counterShiftY = remember(contentShiftY) { { -contentShiftY() } }
    val desktopVis = remember(nav, navEntry) {
        {
            if (nav != null && navEntry != null) desktopVerticalLayerVisibility(nav, navEntry) else 1f
        }
    }
    val currentBgProg by rememberUpdatedState(backgroundProgress)
    val effectiveBgProgress = remember(contentShiftY, shiftMaskSpanPx) {
        {
            val shiftUp = -contentShiftY()
            val mask = if (shiftUp > 0f && shiftMaskSpanPx > 0f) smoothstep(0f, shiftMaskSpanPx, shiftUp) else 0f
            maxOf(currentBgProg(), mask)
        }
    }
    val edgeFade = Modifier.mochiScrollEdgeFade(background, alpha = effectiveBgProgress)
    val providedGlassSources = remember(currentGlassSources, barSource) {
        if (barSource != null) currentGlassSources.copy(bar = barSource) else currentGlassSources
    }
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = counterShiftY() }
            .then(edgeFade)
            .windowInsetsPadding(horizontalSafeInsets()),
    ) {
        // 栏里玻璃的外阴影跟着背景渐隐走：内容停在顶部、栏后面只有纯色底时没有阴影，内容滚进栏下面时渐渐出来
        if (hasControls) {
            CompositionLocalProvider(
                LocalTitleBarCounterShiftY provides counterShiftY,
                LocalGlassSources provides providedGlassSources,
                LocalMochiGlassShadow provides backgroundProgress,
            ) {
                TitleBarRow(title, subtitle, navigationIcon, actions, barHeight, titleProgress, desktopVis, textColor, subColor)
            }
        } else {
            TitleBarRow(title, subtitle, null, null, barHeight, titleProgress, desktopVis, textColor, subColor)
        }
    }
}

@Composable
private fun TitleBarRow(
    title: String,
    subtitle: String?,
    navigationIcon: (@Composable () -> Unit)?,
    actions: (@Composable RowScope.() -> Unit)?,
    barHeight: Dp,
    titleProgress: () -> Float,
    desktopVis: () -> Float,
    textColor: Color,
    subColor: Color,
) {
    val transitionBlur = remember(desktopVis) {
        {
            val v = desktopVis().coerceIn(0f, 1f)
            if (v >= 0.99f) 0.dp else (6f * (1f - v)).dp
        }
    }
    val centered = isCenteredSheet()
    val ignoreStatusBars = titleIgnoresStatusBars(centered)
    val reservation = if (LocalMochiSheetCorner.current == null) LocalMochiTitleBarReservation.current else null
    val horizontal = if (centered) {
        MochiSheetDefaults.CenteredCornerRadius - MochiButtonDefaults.BarItemSize / 2
    } else {
        MochiButtonDefaults.BarHorizontalPadding
    }
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (ignoreStatusBars) Modifier else Modifier.statusBarsPadding())
            .height(if (centered) MochiSheetDefaults.CenteredCornerRadius * 2 else barHeight)
            // 只挪绘制位置，不改占位：栏的背景高度、正文的顶部留白都不变；关闭状态栏避让时居中排布防止按钮紧贴屏幕最顶边 0px
            .then(if (ignoreStatusBars) Modifier else Modifier.offset(y = -MochiTitleBarDefaults.ContentLift))
            .padding(horizontal = horizontal),
        content = {
            if (navigationIcon != null) {
                Row(verticalAlignment = Alignment.CenterVertically) { navigationIcon() }
            }
            Column(
                Modifier
                    .mochiBlurReveal(titleProgress, rise = 6.dp)
                    .mochiBlur(radius = transitionBlur),
                horizontalAlignment = if (reservation == null) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                // 标题换了（切换对话、改名）原地模糊替换，不瞬切
                // 页面登记了标题共享 key 时，从来源卡片打开的转场里卡片上的名字飞成这个标题
                val sharedKey = LocalMochiNavTitleSharedKey.current
                MochiBlurText(
                    title,
                    modifier = if (sharedKey != null) {
                        Modifier.mochiNavSharedElement(sharedKey, contentScale = ContentScale.Fit)
                    } else {
                        Modifier
                    },
                    style = MochiTheme.textStyles.navTitle,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    contentAlignment = Alignment.Center,
                )
                if (subtitle != null) {
                    val footnote = MochiTheme.textStyles.footnote
                    val subtitleStyle = remember(footnote) { footnote.copy(fontSize = 12.sp, lineHeight = 14.sp) }
                    MochiBlurText(
                        subtitle,
                        style = subtitleStyle,
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        contentAlignment = Alignment.Center,
                    )
                }
            }
            if (actions != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        var idx = 0
        val nav = if (navigationIcon != null) measurables[idx++].measure(loose) else null
        val titleMeasurable = measurables[idx++]
        val slots = reservation?.let {
            tabletTitleSlots(
                constraints.maxWidth,
                it.leadingWidth.roundToPx(),
                it.centerWidth.roundToPx(),
                it.centerOffset.roundToPx(),
                nav?.width ?: 0,
                horizontal.roundToPx(),
                10.dp.roundToPx(),
            )
        }
        val actionConstraints = if (slots == null) loose else loose.copy(maxWidth = slots.actionsWidth)
        val act = if (actions != null) measurables[idx].measure(actionConstraints) else null
        val navW = nav?.width ?: 0
        val actW = act?.width ?: 0
        val clearGap = TitleBarControlGap.roundToPx()
        val sideInset = maxOf(
            TitleBarMinSideInset.roundToPx(),
            if (navW > 0) navW + clearGap else 0,
            if (actW > 0) actW + clearGap else 0,
        )
        val titleMaxW = slots?.titleWidth ?: (constraints.maxWidth - sideInset * 2).coerceAtLeast(0)
        // 共用顶栏只展示完整标题。按自然宽度测量，空间不够时不摆放，避免绘出省略号。
        val titlePl = titleMeasurable.measure(loose.copy(maxWidth = if (slots == null) titleMaxW else Constraints.Infinity))
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        layout(w, h) {
            nav?.placeRelative(slots?.leading ?: 0, (h - nav.height) / 2)
            if (slots == null || titlePl.width <= titleMaxW) {
                titlePl.placeRelative(slots?.title ?: ((w - titlePl.width) / 2), (h - titlePl.height) / 2)
            }
            act?.placeRelative(w - act.width, (h - act.height) / 2)
        }
    }
}

private val TitleBarMinSideInset = 64.dp
private val TitleBarControlGap = 16.dp
