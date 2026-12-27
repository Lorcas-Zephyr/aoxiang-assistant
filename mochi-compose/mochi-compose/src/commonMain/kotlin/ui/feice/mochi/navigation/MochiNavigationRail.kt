// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.BindGlassTabMotion
import ui.feice.mochi.basic.GlassTabState
import ui.feice.mochi.basic.LocalTabBarLink
import ui.feice.mochi.basic.MochiBadgedBox
import ui.feice.mochi.basic.MochiTabBarBehavior
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.TabBarState
import ui.feice.mochi.basic.drawTabIndicator
import ui.feice.mochi.basic.labelAlpha
import ui.feice.mochi.basic.scaleAround
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.jellyStretch
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.barGlassSource
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glass.rememberSolidBackdrop
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 固定在屏幕侧边的导航栏，适合平板和横屏，用来切换几个主要页面。
 * 窄屏上用 [ui.feice.mochi.basic.MochiTabBar]。想自动切换两者时用 `MochiTabScaffold`。
 *
 * @param items 导航项。
 * @param selectedIndex 当前项的序号，从 0 开始。
 * @param onSelect 切换时调用，参数是新的序号。
 * @param behavior 尺寸、文字显示方式和动画。
 * @param style 紧贴屏幕边缘还是浮在内容旁边。
 * @param indicator 选中背景的形状。
 * @param solidSelected 选中项是否有底色。为 `false` 时只改变图标和文字颜色。
 * @param dividersAfter 在哪些序号的后面显示分隔线，用来分组。
 * @param footer 固定在底部的内容，例如设置入口，使用 [MochiNavigationRailItem]。
 */
@Composable
public fun MochiNavigationRail(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    behavior: MochiTabBarBehavior = MochiNavigationRailDefaults.behavior(),
    style: MochiNavigationRailStyle = MochiNavigationRailDefaults.Style,
    indicator: MochiNavigationRailIndicator = MochiNavigationRailDefaults.Indicator,
    solidSelected: Boolean = MochiNavigationRailDefaults.SolidSelected,
    colors: MochiTabBarColors = MochiNavigationRailDefaults.colors(solidSelected = solidSelected, style = style),
    dividersAfter: Set<Int> = emptySet(),
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    NavigationRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        enabled = enabled,
        behavior = behavior,
        style = style,
        indicator = indicator,
        solidSelected = solidSelected,
        colors = colors,
        dividersAfter = dividersAfter,
        footer = footer,
        modifier = modifier,
    )
}

/**
 * 使用一套现成样式的侧边导航栏，可选样式见 [MochiNavigationRailDefaults]。
 *
 * @param items 导航项。
 * @param selectedIndex 当前项的序号，从 0 开始。
 * @param onSelect 切换时调用，参数是新的序号。
 * @param preset 样式，包含形状、尺寸和选中效果。
 * @param dividersAfter 在哪些序号的后面显示分隔线，用来分组。
 * @param footer 固定在底部的内容，例如设置入口，使用 [MochiNavigationRailItem]。
 */
@Composable
public fun MochiNavigationRail(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    preset: MochiNavigationRailPreset,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiTabBarColors = MochiNavigationRailDefaults.colors(solidSelected = preset.solidSelected, style = preset.style),
    dividersAfter: Set<Int> = emptySet(),
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    NavigationRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        enabled = enabled,
        behavior = preset.behavior,
        style = preset.style,
        indicator = preset.indicator,
        solidSelected = preset.solidSelected,
        colors = colors,
        dividersAfter = dividersAfter,
        footer = footer,
        modifier = modifier,
    )
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiNavigationRail(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showLabels: Boolean = true,
    colors: MochiTabBarColors = MochiNavigationRailDefaults.colors(),
) {
    MochiNavigationRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        enabled = enabled,
        behavior = if (showLabels) MochiNavigationRailDefaults.behavior() else MochiTabBarDefaults.iconOnlyBehavior(),
        colors = colors,
    )
}

/**
 * 侧边导航栏底部的单个按钮，例如设置或账号。放在 [MochiNavigationRail] 的 `footer` 里。
 *
 * @param item 图标和文字。
 * @param onClick 点击时执行的操作。
 * @param selected 是否为当前页面。
 * @param behavior 尺寸和文字显示方式，应与导航栏相同。
 * @param indicator 选中背景的形状，应与导航栏相同。
 * @param solidSelected 选中时是否有底色，应与导航栏相同。
 */
@Composable
public fun MochiNavigationRailItem(
    item: MochiTabItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    behavior: MochiTabBarBehavior = MochiNavigationRailDefaults.behavior(),
    indicator: MochiNavigationRailIndicator = MochiNavigationRailDefaults.Indicator,
    solidSelected: Boolean = MochiNavigationRailDefaults.SolidSelected,
    colors: MochiTabBarColors = MochiNavigationRailDefaults.colors(solidSelected = solidSelected),
) {
    val density = LocalDensity.current
    val reduce = mochiReduceMotion()
    val hasAnyLabel = behavior.showLabels || behavior.selectedLabelOnly
    val onlySelectedLabel = behavior.selectedLabelOnly
    val spatialSpec = if (reduce) snap() else MochiMotionTokens.Control
    val isTile = indicator == MochiNavigationRailIndicator.Tile
    val targetRowHeight = railTargetRowHeight(isTile = isTile, hasAnyLabel = hasAnyLabel, density = density)
    val rowHeightPx by animateFloatAsState(
        targetValue = with(density) { targetRowHeight.toPx() },
        animationSpec = spatialSpec,
        label = "railFooterRowHeight",
    )
    val labelVis by animateFloatAsState(
        targetValue = when {
            !hasAnyLabel -> 0f
            onlySelectedLabel -> if (selected) 1f else 0f
            else -> 1f
        },
        animationSpec = spatialSpec,
        label = "railFooterLabelVis",
    )
    val targetGeometry =
        railTargetIndicatorGeometry(isTile = isTile, hasAnyLabel = hasAnyLabel, rowHeightPx = rowHeightPx, density = density)
    val indWidthPx by animateFloatAsState(targetGeometry.widthPx, spatialSpec, label = "railFooterIndW")
    val indHeightPx by animateFloatAsState(targetGeometry.heightPx, spatialSpec, label = "railFooterIndH")
    val indTopPx by animateFloatAsState(targetGeometry.topPx, spatialSpec, label = "railFooterIndTop")
    val indRadiusPx by animateFloatAsState(targetGeometry.radiusPx, spatialSpec, label = "railFooterIndR")

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val highlight by animateFloatAsState(
        targetValue = when {
            selected -> 1f
            pressed -> 0.55f
            else -> 0f
        },
        animationSpec = if (reduce) snap() else MochiMotionTokens.PressRelease,
        label = "railFooterHighlight",
    )
    val colorSpec = remember(reduce) { if (reduce) snap() else MochiMotionTokens.controlReset<Color>() }
    val contentColor by animateColorAsState(colors.content, colorSpec, label = "railFooterContent")
    val selectedContentColor by animateColorAsState(colors.selectedContent, colorSpec, label = "railFooterSelectedContent")
    val indicatorColor by animateColorAsState(colors.indicator, colorSpec, label = "railFooterIndColor")

    val tint = lerp(contentColor, selectedContentColor, if (selected) 1f else 0f)
    val previewOnly = LocalMochiPreviewOnly.current
    val focusShape = remember {
        RailIndicatorFocusShape(
            indWidthPx = { indWidthPx },
            indHeightPx = { indHeightPx },
            indTopPx = { indTopPx },
            indRadiusPx = { indRadiusPx },
        )
    }
    val indPath = remember { G2PathCache() }
    val rowHeightDp = with(density) { rowHeightPx.toDp() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeightDp)
            .alpha(if (enabled) 1f else MochiDefaults.DisabledAlpha)
            .then(if (previewOnly) Modifier else Modifier.mochiFocusRing(focusShape, inset = 0.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && !previewOnly,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { if (!hasAnyLabel) contentDescription = item.label }
            .drawBehind {
                if (highlight <= 0.005f) return@drawBehind
                val left = (size.width - indWidthPx) * 0.5f
                val rect = Rect(left, indTopPx, left + indWidthPx, indTopPx + indHeightPx)
                val maxR = min(rect.width, rect.height) * 0.5f
                val radius = indRadiusPx.coerceIn(0f, maxR)
                val baseFillColor = if (indicatorColor.alpha > 0.001f) {
                    indicatorColor
                } else {
                    selectedContentColor.copy(alpha = 0.16f)
                }
                val fillAlpha = when {
                    selected -> indicatorColor.alpha * highlight
                    else -> baseFillColor.alpha * 0.7f * highlight
                }
                if (fillAlpha > 0.001f) {
                    val path = indPath.get(rect, radius, 1f)
                    drawPath(path, baseFillColor.copy(alpha = 1f), alpha = fillAlpha)
                }
            },
    ) {
        RailCellContent(
            item = item,
            useFilled = selected,
            isTile = isTile,
            indTopPx = indTopPx,
            indHeightPx = indHeightPx,
            tint = tint,
            colors = colors,
            composeLabel = hasAnyLabel || labelVis > 0.001f,
            labelVisibility = { labelVis },
        )
    }
}

private class IndicatorGeometry(val widthPx: Float, val heightPx: Float, val topPx: Float, val radiusPx: Float)

/**
 * 由内层选中块圆角与运行时测得的实际水平/顶部最小间距推导悬浮外框同心圆角半径（px），
 * 确保 `outerRadius = innerRadius + min(actualHorizGap, actualTopGap)`，不依赖写死常量。
 */
internal fun deriveConcentricOuterCornerPx(
    innerCornerRadiusPx: Float,
    containerWidthPx: Float,
    indicatorWidthPx: Float,
    topPadPx: Float,
    indicatorTopOffsetPx: Float,
): Float {
    val actualHorizGap = ((containerWidthPx - indicatorWidthPx) * 0.5f).coerceAtLeast(0f)
    val actualTopGap = (topPadPx + indicatorTopOffsetPx).coerceAtLeast(0f)
    val minGap = min(actualHorizGap, actualTopGap)
    return (innerCornerRadiusPx + minGap).coerceAtMost((containerWidthPx * 0.5f).coerceAtLeast(0f))
}

private class RailIndicatorFocusShape(
    private val indWidthPx: () -> Float,
    private val indHeightPx: () -> Float,
    private val indTopPx: () -> Float,
    private val indRadiusPx: () -> Float,
) : Shape {
    private val cache = G2PathCache()

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val outset = with(density) { 2.dp.toPx() }
        val w = indWidthPx()
        val h = indHeightPx()
        val top = indTopPx()
        val left = (size.width - w) * 0.5f
        val maxHorizOutset = left.coerceAtLeast(0f)
        val maxTopOutset = top.coerceAtLeast(0f)
        val maxBottomOutset = (size.height - (top + h)).coerceAtLeast(0f)
        val actualOutset = min(outset, min(maxHorizOutset, min(maxTopOutset, maxBottomOutset)))
        val rect = Rect(
            left = left - actualOutset,
            top = top - actualOutset,
            right = left + w + actualOutset,
            bottom = top + h + actualOutset,
        )
        val maxR = min(rect.width, rect.height) * 0.5f
        val concentricR = (indRadiusPx() + actualOutset).coerceIn(0f, maxR)
        return Outline.Generic(cache.get(rect, concentricR, 1f))
    }
}

private fun railTargetRowHeight(
    isTile: Boolean,
    hasAnyLabel: Boolean,
    density: Density,
    lineHeightSp: androidx.compose.ui.unit.TextUnit,
): Dp = when {
    isTile && hasAnyLabel -> with(density) { maxOf(64.dp, 48.dp + (if (lineHeightSp.isSp) lineHeightSp else 16.sp).toDp()) }

    isTile -> TileIconOnlyRowHeight

    // 胶囊样式严格恢复 d547dfb 原尺寸：带字行高 maxOf(60.dp, 42.dp + lineHeight)，仅图标行高 MinItemHeight (52.dp)
    hasAnyLabel -> with(density) { maxOf(60.dp, 42.dp + (if (lineHeightSp.isSp) lineHeightSp else 16.sp).toDp()) }

    else -> MochiNavigationRailDefaults.MinItemHeight
}

@Composable
private fun railTargetRowHeight(isTile: Boolean, hasAnyLabel: Boolean, density: Density): Dp =
    railTargetRowHeight(isTile, hasAnyLabel, density, MochiTheme.textStyles.labelMedium.lineHeight)

private fun railTargetIndicatorGeometry(isTile: Boolean, hasAnyLabel: Boolean, rowHeightPx: Float, density: Density): IndicatorGeometry =
    with(density) {
        if (isTile) {
            val w = MochiNavigationRailDefaults.TileWidth.toPx()
            val inset = TileVerticalInset.toPx()
            val h = (rowHeightPx - inset * 2f).coerceAtLeast(MochiNavigationRailDefaults.TileIconOnlyHeight.toPx())
            val top = (rowHeightPx - h) * 0.5f
            val r = MochiNavigationRailDefaults.TileCornerRadius.toPx()
            IndicatorGeometry(w, h, top, r)
        } else {
            // d547dfb 胶囊原尺寸：56.dp × 32.dp（带字，距行顶 4.dp） / 56.dp × 36.dp（仅图标，行内居中），圆角 = 半高全胶囊
            val w = MochiNavigationRailDefaults.IndicatorWidth.toPx()
            if (hasAnyLabel) {
                val h = MochiNavigationRailDefaults.IndicatorHeight.toPx()
                val top = DockedIndicatorTop.toPx()
                IndicatorGeometry(w, h, top, h * 0.5f)
            } else {
                val h = DockedIconOnlyIndicatorHeight.toPx()
                val top = (rowHeightPx - h) * 0.5f
                IndicatorGeometry(w, h, top, h * 0.5f)
            }
        }
    }

@Composable
internal fun NavigationRail(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean,
    behavior: MochiTabBarBehavior,
    style: MochiNavigationRailStyle = MochiNavigationRailDefaults.Style,
    indicator: MochiNavigationRailIndicator = MochiNavigationRailDefaults.Indicator,
    solidSelected: Boolean = MochiNavigationRailDefaults.SolidSelected,
    colors: MochiTabBarColors = MochiNavigationRailDefaults.colors(solidSelected = solidSelected, style = style),
    dividersAfter: Set<Int> = emptySet(),
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val count = items.size
    if (count == 0) return
    val docked = style == MochiNavigationRailStyle.Docked
    val isTile = indicator == MochiNavigationRailIndicator.Tile
    val hasAnyLabel = behavior.showLabels || behavior.selectedLabelOnly
    val onlySelectedLabel = behavior.selectedLabelOnly

    val scroll = rememberScrollState()
    val overscroll = rememberMochiOverscrollEffect()
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    val selected by rememberUpdatedState(selectedIndex)
    val valid = selected in items.indices
    val select by rememberUpdatedState(onSelect)
    val link = LocalTabBarLink.current
    val reduce = mochiReduceMotion()
    val density = LocalDensity.current

    val spatialSpec = if (reduce) snap() else MochiMotionTokens.Control
    val settleSpec = if (reduce) snap() else MochiMotionTokens.Settle
    val colorSpec = remember(reduce) { if (reduce) snap() else MochiMotionTokens.controlReset<Color>() }

    val floatingProgress by animateFloatAsState(
        targetValue = if (docked) 0f else 1f,
        animationSpec = spatialSpec,
        label = "railFloating",
    )
    val allLabelsProgress by animateFloatAsState(
        targetValue = if (hasAnyLabel && !onlySelectedLabel) 1f else 0f,
        animationSpec = spatialSpec,
        label = "railAllLabels",
    )
    val anyLabelProgress by animateFloatAsState(
        targetValue = if (hasAnyLabel) 1f else 0f,
        animationSpec = spatialSpec,
        label = "railAnyLabel",
    )
    val targetRowHeight = railTargetRowHeight(isTile = isTile, hasAnyLabel = hasAnyLabel, density = density)
    val step by animateFloatAsState(
        targetValue = with(density) { targetRowHeight.toPx() },
        animationSpec = spatialSpec,
        label = "railRowHeight",
    )
    val rowHeightDp = with(density) { step.toDp() }

    val targetGeometry = railTargetIndicatorGeometry(isTile = isTile, hasAnyLabel = hasAnyLabel, rowHeightPx = step, density = density)
    val indicatorWidthPx by animateFloatAsState(targetGeometry.widthPx, spatialSpec, label = "railIndW")
    val indicatorHeightPx by animateFloatAsState(targetGeometry.heightPx, spatialSpec, label = "railIndH")
    val indicatorTopOffsetPx by animateFloatAsState(targetGeometry.topPx, spatialSpec, label = "railIndTop")
    val indicatorCornerRadiusPx by animateFloatAsState(targetGeometry.radiusPx, spatialSpec, label = "railIndR")

    val outerPadPx = with(density) { MochiNavigationRailDefaults.Padding.toPx() }
    var measuredRailWidthPx by remember(density) {
        mutableFloatStateOf(with(density) { MochiNavigationRailDefaults.Width.toPx() })
    }
    val floatingContainerWidthPx = (measuredRailWidthPx - outerPadPx * 2f).coerceAtLeast(0f)
    val actualHorizGapPx = ((floatingContainerWidthPx - indicatorWidthPx) * 0.5f).coerceAtLeast(0f)
    // 让悬浮外框顶部到首项选中块的实际垂直间距与左右水平间距相等，四边留白对齐后再由运行时最小间距推导外框同心圆角
    val dockedPadPx = outerPadPx
    val floatingPadPx = (actualHorizGapPx - indicatorTopOffsetPx).coerceAtLeast(0f)
    val padPx = lerp(dockedPadPx, floatingPadPx, floatingProgress)
    val verticalPadDp = with(density) { padPx.toDp() }
    val floatingCornerRadiusPx = deriveConcentricOuterCornerPx(
        innerCornerRadiusPx = indicatorCornerRadiusPx,
        containerWidthPx = floatingContainerWidthPx,
        indicatorWidthPx = indicatorWidthPx,
        topPadPx = floatingPadPx,
        indicatorTopOffsetPx = indicatorTopOffsetPx,
    )
    val floatingCornerRadius = with(density) { floatingCornerRadiusPx.toDp() }

    val animContainerColor by animateColorAsState(colors.container, colorSpec, label = "railContainerColor")
    val animIndicatorColor by animateColorAsState(colors.indicator, colorSpec, label = "railIndColor")
    val animSelectedContentColor by animateColorAsState(colors.selectedContent, colorSpec, label = "railSelContentColor")
    val animContentColor by animateColorAsState(colors.content, colorSpec, label = "railContentColor")
    val animatedColors = remember(
        colors,
        animContainerColor,
        animIndicatorColor,
        animSelectedContentColor,
        animContentColor,
    ) {
        colors.copy(
            container = animContainerColor,
            indicator = animIndicatorColor,
            selectedContent = animSelectedContentColor,
            content = animContentColor,
        )
    }

    val dividerSlotMaxPx = with(density) { RailDividerSlotHeight.roundToPx().toFloat() }
    val dividerFractions = FloatArray((count - 1).coerceAtLeast(0))
    for (i in 0 until count - 1) {
        val active = i in dividersAfter
        val frac by animateFloatAsState(
            targetValue = if (active) 1f else 0f,
            animationSpec = settleSpec,
            label = "railDivider",
        )
        dividerFractions[i] = frac
    }

    // 只有选中项带文字时，其余项收紧。文字出现就把上下邻项推开，离开后再合拢
    val roomPx = with(density) { RailLabelRoom.toPx() }
    val collapsedRoomPx = roomPx * anyLabelProgress * (1f - allLabelsProgress)
    val totalContentHeightPx = padPx * 2f + step * count - collapsedRoomPx * (count - 1) + dividerSlotMaxPx * dividerFractions.sum()

    val haptics = rememberMochiHaptics(behavior.hapticProfile)
    val scope = rememberCoroutineScope()
    // 贴边时背后没有可折射的内容：与页面、横跨的顶栏共用一块底面，选中块也用实色；浮起来才是玻璃。
    val glass = glassOn(GlassRole.Bar) && (!docked || floatingProgress > 0.001f)
    val fill = if (glass) {
        val base = MochiDefaults.groupedBackground()
        rememberGlassFill(GlassRole.Bar, barGlassSource() ?: rememberSolidBackdrop { base }.source)
    } else {
        null
    }
    val solid = if (fill == null) remember { TabBarState(selected.coerceIn(0, count - 1).toFloat()) } else null
    val lens = if (fill != null) remember(scope) { GlassTabState(scope, selected.coerceIn(0, count - 1).toFloat()) } else null
    if (solid != null) {
        solid.reduceMotion = reduce
        LaunchedEffect(solid, selected) { solid.wake() }
        LaunchedEffect(solid, count, step, link, haptics) {
            solid.run(
                count,
                { link?.shown(count) ?: selected.coerceIn(0, count - 1) },
                haptics,
                { Size(step * count, step) },
                Offset.Zero,
                link,
            )
        }
    }
    if (lens != null) {
        lens.last = (count - 1).toFloat()
        lens.unitDp = (step / density.density).coerceAtLeast(1f)
        lens.reduceMotion = reduce
        BindGlassTabMotion(lens, link, count) { selected.coerceIn(0, count - 1) }
    }
    val glow = rememberMochiGlowState()
    val renderer = rememberMochiMetaballRenderer()
    val held = solid?.held ?: (lens?.held == true)
    val lift by animateFloatAsState(
        if (solid != null && held && !reduce) behavior.pressScale else 1f,
        if (reduce) {
            snap()
        } else if (held) {
            MochiMotionTokens.PressDown
        } else {
            MochiMotionTokens.PressRelease
        },
        label = "railPress",
    )

    fun position() = solid?.pos ?: checkNotNull(lens).value

    /** 这一项此刻占的高度，跟着选中块的位置连续变化。只在布局、绘制和手势里读，不触发重组。 */
    fun rowHeight(index: Int): Float {
        if (collapsedRoomPx <= 0f) return step
        return step - collapsedRoomPx * abs(position().coerceIn(0f, (count - 1).toFloat()) - index).coerceIn(0f, 1f)
    }

    fun itemOffset(index: Int): Float {
        var y = padPx
        for (i in 0 until index) y += rowHeight(i) + dividerSlotMaxPx * dividerFractions[i]
        return y
    }

    /** 选中 [target] 并停稳后，第 [index] 项的位置。 */
    fun restOffset(index: Int, target: Int): Float {
        var y = padPx + step * index - collapsedRoomPx * (if (target < index) index - 1 else index)
        for (i in 0 until index) y += dividerSlotMaxPx * dividerFractions[i]
        return y
    }

    // 选中块和手势共用分段线性偏移与实际滚动量，跨分组分隔线及滚动后均保持零偏差对齐。
    fun top(index: Float): Float {
        val origin = -scroll.value.toFloat()
        if (count <= 1) return origin + padPx + index * step
        val clamped = index.coerceIn(0f, (count - 1).toFloat())
        val lo = clamped.toInt().coerceIn(0, count - 1)
        val hi = (lo + 1).coerceAtMost(count - 1)
        val base = if (lo == hi) {
            itemOffset(lo) + (index - lo) * step
        } else {
            itemOffset(lo) + (itemOffset(hi) - itemOffset(lo)) * (clamped - lo)
        }
        return origin + base
    }

    fun indexAt(y: Float): Float {
        val localY = y + scroll.value.toFloat()
        val firstCenter = padPx + rowHeight(0) * 0.5f
        if (localY <= firstCenter || count <= 1) return (localY - firstCenter) / step
        val lastCenter = itemOffset(count - 1) + rowHeight(count - 1) * 0.5f
        if (localY >= lastCenter) return (count - 1) + (localY - lastCenter) / step
        for (i in 0 until count - 1) {
            val c0 = itemOffset(i) + rowHeight(i) * 0.5f
            val c1 = itemOffset(i + 1) + rowHeight(i + 1) * 0.5f
            if (localY <= c1) {
                return i + (localY - c0) / (c1 - c0).coerceAtLeast(1f)
            }
        }
        return (count - 1).toFloat()
    }

    val selectedTopPx = if (valid) restOffset(selected, selected).roundToInt() else 0
    val selectedBottomPx = if (valid) (restOffset(selected, selected) + step).roundToInt() else 0
    LaunchedEffect(scroll, selected, valid, viewportHeightPx, selectedTopPx, selectedBottomPx) {
        if (!valid || viewportHeightPx <= 0) return@LaunchedEffect
        if (selectedTopPx < scroll.value) {
            scroll.scrollTo(selectedTopPx)
        } else if (selectedBottomPx > scroll.value + viewportHeightPx) {
            scroll.scrollTo((selectedBottomPx - viewportHeightPx).coerceAtLeast(0))
        }
    }

    val cs = MochiTheme.colorScheme
    val dividerColor = cs.outlineVariant
    val hairlineColor = dividerColor.copy(alpha = 0.45f)
    val floatingClipShape = remember(floatingCornerRadius) { MochiRoundedRectangle(floatingCornerRadius) }

    var lastFooter by remember { mutableStateOf(footer) }
    if (footer != null) {
        SideEffect { lastFooter = footer }
    }

    Column(
        modifier = modifier
            .width(MochiNavigationRailDefaults.Width)
            .fillMaxHeight()
            .alpha(if (enabled || link != null) 1f else MochiDefaults.DisabledAlpha),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Layout(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            content = {
                Box {
                    RailSurface(
                        floatingProgress = floatingProgress,
                        floatingCornerRadius = floatingCornerRadius,
                        fill = fill,
                        colors = animatedColors,
                        hairlineColor = hairlineColor,
                    ) { cellColors ->
                        val viewportClip = if (floatingProgress > 0.01f) floatingClipShape else RectangleShape
                        Box(
                            Modifier
                                .fillMaxSize()
                                .selectableGroup()
                                .then(
                                    if (enabled) {
                                        Modifier.railGestures(
                                            solid = solid,
                                            lens = lens,
                                            scroll = scroll,
                                            count = count,
                                            step = step,
                                            haptics = haptics,
                                            indexAt = ::indexAt,
                                            selected = { selected },
                                            onSelect = { select(it) },
                                            totalContentHeightPx = totalContentHeightPx,
                                            glow = if (solid != null) glow else null,
                                            glowScope = scope,
                                            indicatorSize = { Size(indicatorWidthPx, indicatorHeightPx) },
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            RailGlassLens(
                                floatingProgress = floatingProgress,
                                clipShape = floatingClipShape,
                                fill = fill,
                                lens = lens,
                                solidSelected = solidSelected,
                                colors = animatedColors,
                                indicatorWidthPx = indicatorWidthPx,
                                indicatorHeightPx = indicatorHeightPx,
                                indicatorTopOffsetPx = indicatorTopOffsetPx,
                                indicatorCornerRadiusPx = indicatorCornerRadiusPx,
                                showLens = valid || held,
                                top = ::top,
                            )
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .clip(viewportClip)
                                    .drawBehind {
                                        if (solid == null || (!valid && !held && glow.intensity <= 0.01f)) return@drawBehind
                                        fun cell(index: Float): Rect {
                                            val left = (size.width - indicatorWidthPx) * 0.5f
                                            val y = top(index) + indicatorTopOffsetPx
                                            return Rect(left, y, left + indicatorWidthPx, y + indicatorHeightPx)
                                        }
                                        val stretch = jellyStretch(solid.vel) * behavior.gel
                                        val cross = jellyCrossScale(stretch) * (1f + (lift - 1f) * 0.35f)
                                        val rect = cell(solid.pos).scaleAround(cross, (1f + stretch) * lift)
                                        if (animatedColors.indicator.alpha > 0.001f) {
                                            if (valid || held) {
                                                drawTabIndicator(
                                                    state = solid,
                                                    ind = rect,
                                                    step = step,
                                                    renderer = renderer,
                                                    colors = animatedColors,
                                                    glow = glow,
                                                    fusePx = behavior.fuseRadius.toPx(),
                                                    vertical = true,
                                                    cornerRadiusPx = indicatorCornerRadiusPx,
                                                    tailCell = ::cell,
                                                )
                                            }
                                        } else if (glow.intensity > 0.01f) {
                                            val maxR = min(rect.width, rect.height) * 0.5f
                                            val indRadius = indicatorCornerRadiusPx.coerceIn(0f, maxR)
                                            val path = renderer.pathB.get(rect, indRadius, 1f)
                                            drawGlow(glow, Outline.Generic(path), glow.center)
                                        }
                                    },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(scroll, enabled = enabled)
                                        .mochiContainedScroll(overscroll)
                                        .padding(vertical = verticalPadDp),
                                ) {
                                    for (index in 0 until count) {
                                        fun selectedness(): Float = if (valid || held) 1f - abs(position() - index).coerceIn(0f, 1f) else 0f
                                        RailDestination(
                                            item = items[index],
                                            selected = index == selected,
                                            enabled = enabled,
                                            hasAnyLabel = hasAnyLabel,
                                            composeLabel = hasAnyLabel || anyLabelProgress > 0.001f,
                                            isTile = isTile,
                                            indWidthPx = { indicatorWidthPx },
                                            indHeightPx = { indicatorHeightPx },
                                            indTopPx = { indicatorTopOffsetPx },
                                            indRadiusPx = { indicatorCornerRadiusPx },
                                            colors = cellColors,
                                            filledIcons = glass,
                                            selectedness = ::selectedness,
                                            labelVisibility = {
                                                (anyLabelProgress * max(allLabelsProgress, selectedness())).coerceIn(0f, 1f)
                                            },
                                            onClick = { select(index) },
                                            modifier = Modifier.fillMaxWidth().layout { measurable, constraints ->
                                                // 按累计位置取整，各项之间不积累误差，选中块始终对得上
                                                val y = itemOffset(index)
                                                val height = (y + rowHeight(index)).roundToInt() - y.roundToInt()
                                                val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                                                layout(placeable.width, height) { placeable.place(0, 0) }
                                            },
                                        )
                                        if (index < count - 1) {
                                            val divFrac = dividerFractions[index]
                                            if (divFrac > 0.001f) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(RailDividerSlotHeight * divFrac),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Box(
                                                        Modifier
                                                            .size(MochiNavigationRailDefaults.DividerWidth, 1.dp)
                                                            .background(dividerColor.copy(alpha = dividerColor.alpha * divFrac)),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val maxW = constraints.maxWidth
            val maxH = constraints.maxHeight
            if (measuredRailWidthPx != maxW.toFloat()) {
                measuredRailWidthPx = maxW.toFloat()
            }
            val fp = floatingProgress.coerceIn(0f, 1f)
            val horizInset = (outerPadPx * fp).roundToInt()
            val containerW = (maxW - horizInset * 2).coerceAtLeast(0)
            val floatingH = min(maxH.toFloat(), totalContentHeightPx)
            val containerH = lerp(maxH.toFloat(), floatingH, fp).roundToInt().coerceAtLeast(0)
            val floatingTop = ((maxH - floatingH) * 0.5f).coerceAtLeast(0f)
            val containerTop = (floatingTop * fp).roundToInt()
            if (viewportHeightPx != containerH) {
                viewportHeightPx = containerH
            }
            val placeable = measurables[0].measure(Constraints.fixed(containerW, containerH))
            layout(maxW, maxH) {
                placeable.place(horizInset, containerTop)
            }
        }
        MochiBlurVisibility(visible = footer != null, modifier = Modifier.fillMaxWidth()) {
            val activeFooter = footer ?: lastFooter
            if (activeFooter != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = MochiNavigationRailDefaults.Padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = activeFooter,
                )
            }
        }
    }
}

internal val RailInset = 4.dp
private val TileVerticalInset = 2.dp
private val TileIconOnlyRowHeight = 60.dp
private val DockedIndicatorTop = 4.dp
private val DockedLabelGap = 4.dp
private val DockedIconOnlyIndicatorHeight = 36.dp
private val RailLabelDrift = 8.dp

/** 没选中的项收起文字后让出来的高度，剩下的不小于 [MochiNavigationRailDefaults.MinItemHeight] */
private val RailLabelRoom = 8.dp
private val RailDividerSlotHeight = 17.dp

@Composable
private fun RailDestination(
    item: MochiTabItem,
    selected: Boolean,
    enabled: Boolean,
    hasAnyLabel: Boolean,
    composeLabel: Boolean,
    isTile: Boolean,
    indWidthPx: () -> Float,
    indHeightPx: () -> Float,
    indTopPx: () -> Float,
    indRadiusPx: () -> Float,
    colors: MochiTabBarColors,
    filledIcons: Boolean,
    selectedness: () -> Float,
    labelVisibility: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = selectedness()
    val tint = lerp(colors.content, colors.selectedContent, fraction)
    val active = fraction >= 0.5f
    val previewOnly = LocalMochiPreviewOnly.current
    val focusShape = remember {
        RailIndicatorFocusShape(
            indWidthPx = indWidthPx,
            indHeightPx = indHeightPx,
            indTopPx = indTopPx,
            indRadiusPx = indRadiusPx,
        )
    }
    Box(
        modifier = modifier
            .then(if (previewOnly) Modifier else Modifier.mochiFocusRing(focusShape, inset = 0.dp))
            .selectable(selected, null, null, enabled && !previewOnly, Role.Tab, onClick)
            .semantics { if (!hasAnyLabel) contentDescription = item.label },
    ) {
        RailCellContent(
            item = item,
            useFilled = active || filledIcons,
            isTile = isTile,
            indTopPx = indTopPx(),
            indHeightPx = indHeightPx(),
            tint = tint,
            colors = colors,
            composeLabel = composeLabel,
            labelVisibility = labelVisibility,
        )
    }
}

@Composable
private fun RailCellContent(
    item: MochiTabItem,
    useFilled: Boolean,
    isTile: Boolean,
    indTopPx: Float,
    indHeightPx: Float,
    tint: Color,
    colors: MochiTabBarColors,
    composeLabel: Boolean,
    labelVisibility: () -> Float,
) {
    val vis = labelVisibility().coerceIn(0f, 1f)
    val settledVisible = vis >= 0.999f
    val settledHidden = vis <= 0.001f
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            Box(contentAlignment = Alignment.Center) {
                RailIconContent(
                    item = item,
                    useFilled = useFilled,
                    tint = tint,
                    colors = colors,
                )
            }
            if (composeLabel) {
                Box(
                    when {
                        settledVisible -> Modifier
                        settledHidden -> Modifier.drawWithContent {}
                        else -> Modifier.clipToBounds()
                    },
                ) {
                    MochiBlurText(
                        item.label,
                        color = tint,
                        style = MochiTheme.textStyles.labelMedium.copy(textAlign = TextAlign.Center),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        contentAlignment = Alignment.Center,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        val loose = Constraints(minWidth = 0, maxWidth = maxW, minHeight = 0, maxHeight = maxH)
        val iconPlaceable = measurables[0].measure(loose)
        val labelMaxW = (maxW - 8.dp.roundToPx()).coerceAtLeast(0)
        val labelPlaceable = measurables.getOrNull(1)?.measure(loose.copy(maxWidth = labelMaxW))
        val gapPx = DockedLabelGap.toPx()
        val driftPx = RailLabelDrift.toPx()
        val liveVis = labelVisibility().coerceIn(0f, 1f)
        val labelH = labelPlaceable?.height ?: 16.dp.roundToPx()
        val labeledIconTop: Float
        val baseLabelTop: Float
        if (isTile) {
            val totalLabeledH = iconPlaceable.height + gapPx + labelH
            labeledIconTop = indTopPx + (indHeightPx - totalLabeledH) * 0.5f - 0.5.dp.toPx()
            baseLabelTop = labeledIconTop + iconPlaceable.height + gapPx
        } else {
            // 胶囊样式严格对齐 d547dfb：图标在 32.dp 胶囊正中，标签紧跟在胶囊底边下方 4.dp
            labeledIconTop = indTopPx + (indHeightPx - iconPlaceable.height) * 0.5f
            baseLabelTop = indTopPx + indHeightPx + gapPx
        }
        val centeredIconTop = (maxH - iconPlaceable.height) * 0.5f
        val iconTop = lerp(centeredIconTop, labeledIconTop, liveVis).roundToInt()
        val iconX = (maxW - iconPlaceable.width) / 2
        layout(maxW, maxH) {
            iconPlaceable.place(iconX, iconTop)
            if (labelPlaceable != null) {
                val labelX = (maxW - labelPlaceable.width) / 2
                // 从图标下面滑出来，不模糊
                val labelTop = (baseLabelTop - (1f - liveVis) * driftPx).roundToInt()
                if (liveVis <= 0.001f || liveVis >= 0.999f) {
                    // settledHidden 时外层 Box 已用 drawWithContent {} 抑制绘制；仍执行 place 以保留语义树文本与无障碍可读性
                    labelPlaceable.place(labelX, labelTop)
                } else {
                    labelPlaceable.placeWithLayer(labelX, labelTop) {
                        alpha = labelAlpha(liveVis)
                    }
                }
            }
        }
    }
}

@Composable
private fun RailIconContent(item: MochiTabItem, useFilled: Boolean, tint: Color, colors: MochiTabBarColors) {
    MochiBadgedBox(item.badge, color = colors.badge, contentColor = colors.onBadge) {
        val vectors = item.vectors
        when {
            vectors != null -> MochiMorphIcon(
                if (useFilled) vectors.selectedIcon else vectors.icon,
                tint = tint,
                size = vectors.size,
            )

            item.selectedIcon == null -> item.icon(tint)

            else -> MochiBlurCrossfade(useFilled) { filled ->
                (if (filled) item.selectedIcon else item.icon)(tint)
            }
        }
    }
}
