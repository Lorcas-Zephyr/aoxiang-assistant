// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.menu.ContextMenuMorphTick
import ui.feice.mochi.basic.menu.LocalContextMenuMorphClock
import ui.feice.mochi.basic.menu.menuDampedSpring
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.engine.rememberGlassGlowState
import ui.feice.mochi.effect.glass.glassGlowInput
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glass.resolved
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiIcon
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.SystemClock
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.smoothstep

/** [MochiReactionBar] 里的一个表情回应。 */
@Immutable
public class MochiReactionItem(
    /** 回应的标识，不能重复。 */
    public val id: String,
    /** 读屏念出的名称，例如「赞」。 */
    public val contentDescription: String,
    /** 选中时的颜色。不指定时使用回应条的默认颜色。 */
    public val selectedTint: Color = Color.Unspecified,
    /** 图标，参数表示是否选中。 */
    public val icon: @Composable (selected: Boolean) -> Unit,
)

/** [MochiReactionBar] 的颜色。 */
@Immutable
public data class MochiReactionBarColors(
    /** 回应条底色。 */
    public val container: Color,
    /** 未选中图标的颜色。 */
    public val content: Color,
    /** 选中项的底色。 */
    public val selectedContainer: Color,
    /** 选中图标的颜色。 */
    public val selectedContent: Color,
    /** 「更多」按钮的底色。 */
    public val moreContainer: Color,
    /** 「更多」按钮图标的颜色。 */
    public val moreContent: Color,
    /** 回应条描边的颜色，默认不显示。 */
    public val border: Color,
    /** 回应条阴影的颜色。 */
    public val shadow: Color,
)

/** [MochiReactionBar] 的默认尺寸与配色工厂 */
public object MochiReactionBarDefaults {
    /** 回应条胶囊整体高度 */
    public val BarHeight: Dp = 46.dp

    /** 单个回应圆形热区直径 */
    public val ItemSize: Dp = 38.dp

    /** 相邻回应之间的距离。 */
    public val ItemSpacing: Dp = 4.dp

    /** 回应条左右两侧的留白。 */
    public val HorizontalPadding: Dp = 6.dp

    /** 创建回应条的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.surfaceContainerHigh
        } else {
            MochiTheme.colorScheme.surfaceContainerLowest
        },
        content: Color = MochiTheme.colorScheme.onSurface,
        selectedContainer: Color = MochiDefaults.selectedIndicator(),
        selectedContent: Color = MochiDefaults.selectedContent(),
        moreContainer: Color = MochiDefaults.fill(),
        moreContent: Color = MochiTheme.colorScheme.onSurfaceVariant,
        border: Color = Color.Transparent,
        shadow: Color = MochiTheme.colorScheme.shadow,
    ): MochiReactionBarColors = remember(
        container,
        content,
        selectedContainer,
        selectedContent,
        moreContainer,
        moreContent,
        border,
        shadow,
    ) {
        MochiReactionBarColors(
            container = container,
            content = content,
            selectedContainer = selectedContainer,
            selectedContent = selectedContent,
            moreContainer = moreContainer,
            moreContent = moreContent,
            border = border,
            shadow = shadow,
        )
    }
}

/**
 * 一排快捷表情，用来回应消息或评论。通常放在 [MochiContextMenu] 的 `accessory` 里，长按消息时与菜单一起出现。
 *
 * @param items 可选的回应。
 * @param onSelect 点击一个回应时调用，参数是它在 [items] 里的序号。
 * @param selectedIndex 已经选中的序号。`-1` 表示还没有回应。
 * @param onMoreClick 点击「更多」时调用。传 `null` 时不显示这个按钮。
 */
@Composable
public fun MochiReactionBar(
    items: ImmutableList<MochiReactionItem>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedIndex: Int = -1,
    onMoreClick: (() -> Unit)? = null,
    colors: MochiReactionBarColors = MochiReactionBarDefaults.colors(),
) {
    val glassSource = LocalGlassSources.current.overlay ?: LocalMochiBackdrop.current?.source
    val rawMenuGlass = MochiTheme.materials.menuGlass
    val reactionMaterial = remember(rawMenuGlass) {
        rawMenuGlass?.copy(style = MochiGlassStyle.Frosted, adaptive = false)
    }.resolved()
    val glass = rememberGlassFill(reactionMaterial, glassSource)
    val glow = if (glass != null) rememberGlassGlowState() else null
    val morphClock = LocalContextMenuMorphClock.current
    val dark = MochiTheme.colorScheme.isDark
    val solidDark = colors.container.luminance() < 0.5f
    val shadows = MochiTheme.shadows
    val borderPathCache = remember { G2PathCache() }
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val reduceMotion = mochiReduceMotion()
    val currentItems by rememberUpdatedState(items)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnMoreClick by rememberUpdatedState(onMoreClick)
    val scrollState = rememberScrollState()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var scrubHoveredIndex by remember { mutableIntStateOf(-1) }

    val baseContentColor = if (glass != null) MochiGlassContent.label(dark) else colors.content
    val resolvedMoreContainer = if (glass != null) MochiGlassContent.separator(dark) else colors.moreContainer
    val resolvedMoreContent = if (glass != null) MochiGlassContent.secondary(dark) else colors.moreContent

    fun triggerCellAction(cellIndex: Int) {
        val count = currentItems.size
        if (cellIndex in 0 until count) {
            currentHaptics.confirm()
            currentOnSelect(cellIndex)
        } else if (cellIndex == count && currentOnMoreClick != null) {
            currentOnMoreClick?.invoke()
        }
    }

    Box(
        modifier
            .height(MochiReactionBarDefaults.BarHeight)
            .glassGlowInput(glow)
            .pointerInput(rtl) {
                val padPx = MochiReactionBarDefaults.HorizontalPadding.toPx()
                val itemPx = MochiReactionBarDefaults.ItemSize.toPx()
                val spacingPx = MochiReactionBarDefaults.ItemSpacing.toPx()
                val stepPx = itemPx + spacingPx
                val cancelVerticalMarginPx = 36.dp.toPx()

                fun cellAt(pos: Offset): Int {
                    val total = currentItems.size + if (currentOnMoreClick != null) 1 else 0
                    if (total <= 0) return -1
                    if (pos.y < -cancelVerticalMarginPx || pos.y > size.height + cancelVerticalMarginPx) return -1
                    val contentWidth = padPx * 2f + total * itemPx + (total - 1).coerceAtLeast(0) * spacingPx
                    val contentX = if (rtl) {
                        (size.width - pos.x) + (scrollState.maxValue - scrollState.value)
                    } else {
                        pos.x + scrollState.value
                    }
                    if (contentX < -spacingPx || contentX > contentWidth + spacingPx) return -1
                    return ((contentX - padPx + spacingPx * 0.5f) / stepPx).toInt().coerceIn(0, total - 1)
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val total = currentItems.size + if (currentOnMoreClick != null) 1 else 0
                    if (total <= 0) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    val canScrollHorizontally = scrollState.maxValue > 0
                    val downMs = SystemClock.uptimeMillis()
                    var scrubbing = false
                    var latestPos = down.position
                    try {
                        while (!scrubbing) {
                            val now = SystemClock.uptimeMillis()
                            val holdRemain = if (canScrollHorizontally) {
                                (ReactionScrubHoldMillis - (now - downMs)).coerceAtLeast(1L)
                            } else {
                                null
                            }
                            val ev = if (holdRemain != null) {
                                withTimeoutOrNull(holdRemain) { awaitPointerEvent(PointerEventPass.Initial) }
                            } else {
                                awaitPointerEvent(PointerEventPass.Initial)
                            }
                            if (ev == null) {
                                // 可横向滚动条内按住达标进入滑选放大模式
                                scrubbing = true
                                val initial = cellAt(latestPos)
                                scrubHoveredIndex = initial
                                if (initial >= 0) currentHaptics.tick()
                                break
                            }
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                            if (!c.pressed || c.isConsumed) return@awaitEachGesture
                            latestPos = c.position
                            val dx = latestPos.x - down.position.x
                            val dy = latestPos.y - down.position.y
                            if (!canScrollHorizontally) {
                                if (abs(dy) > slop && abs(dy) > abs(dx)) return@awaitEachGesture
                                if (abs(dx) > slop * 0.6f && abs(dx) >= abs(dy)) {
                                    scrubbing = true
                                    c.consume()
                                    val initial = cellAt(latestPos)
                                    scrubHoveredIndex = initial
                                    if (initial >= 0) currentHaptics.tick()
                                }
                            } else if (hypot(dx, dy) > slop) {
                                // 可滚动条内未满按住时长即快速滑动：放行给 horizontalScroll
                                return@awaitEachGesture
                            }
                        }

                        var committedCell = -1
                        while (scrubbing) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            latestPos = c.position
                            val hit = cellAt(latestPos)
                            for (ch in ev.changes) ch.consume()
                            if (!c.pressed) {
                                committedCell = hit
                                break
                            }
                            if (hit != scrubHoveredIndex) {
                                scrubHoveredIndex = hit
                                if (hit >= 0) currentHaptics.tick()
                            }
                        }
                        scrubHoveredIndex = -1
                        if (committedCell >= 0) {
                            triggerCellAction(committedCell)
                        }
                    } finally {
                        scrubHoveredIndex = -1
                    }
                }
            }
            .then(
                if (glass == null) {
                    Modifier
                        .drawBehind {
                            val rect = Rect(Offset.Zero, size)
                            val radius = size.height * 0.5f
                            drawMochiShadow(
                                rect = rect,
                                cornerRadius = radius,
                                shadow = shadows.raised.resolve(this, solidDark),
                                color = colors.shadow,
                                opaqueInterior = colors.container.alpha >= 1f,
                            )
                        }
                        .background(colors.container, MochiCapsule)
                        .drawWithContent {
                            drawContent()
                            if (colors.border.alpha > 0.004f) {
                                val strokeW = 0.5.dp.toPx()
                                val insetRect = Rect(Offset.Zero, size).deflate(strokeW * 0.5f)
                                if (insetRect.width > 0f && insetRect.height > 0f) {
                                    drawPath(
                                        borderPathCache.get(insetRect, insetRect.height * 0.5f, 1f),
                                        colors.border,
                                        style = Stroke(strokeW),
                                    )
                                }
                            }
                        }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (glass != null) {
            val platterSidePx = with(LocalDensity.current) { MenuPlatterRecipeSide.toPx() }
            GlassSurface(
                fill = glass,
                cornerRadius = null,
                glow = glow,
                modifier = Modifier.matchParentSize(),
                recipeSide = { platterSidePx },
                holdRecipeSide = { platterSidePx },
                shadowScale = { (morphClock?.invoke()?.settled ?: 1f) * ReactionGlassShadowScale },
            )
        }
        Row(
            Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = MochiReactionBarDefaults.HorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(MochiReactionBarDefaults.ItemSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                key(item.id) {
                    val isSelected = index == selectedIndex
                    val customTint = item.selectedTint.takeIf { it.isSpecified }
                    val pillColor = if (isSelected) {
                        customTint?.copy(alpha = if (dark) 0.24f else 0.16f) ?: colors.selectedContainer
                    } else {
                        Color.Transparent
                    }
                    val iconTint = if (isSelected) {
                        customTint ?: colors.selectedContent
                    } else {
                        baseContentColor
                    }
                    ReactionCell(
                        index = index,
                        morphClock = morphClock,
                        reduceMotion = reduceMotion,
                        selected = isSelected,
                        hovered = scrubHoveredIndex == index,
                        pillColor = pillColor,
                        contentDescription = item.contentDescription,
                        onClick = { triggerCellAction(index) },
                    ) {
                        CompositionLocalProvider(LocalContentColor provides iconTint) {
                            item.icon(isSelected)
                        }
                    }
                }
            }
            if (onMoreClick != null) {
                ReactionCell(
                    index = items.size,
                    morphClock = morphClock,
                    reduceMotion = reduceMotion,
                    selected = false,
                    hovered = scrubHoveredIndex == items.size,
                    pillColor = resolvedMoreContainer,
                    contentDescription = "更多表情",
                    onClick = { triggerCellAction(items.size) },
                ) {
                    ReactionPlusGlyph(tint = resolvedMoreContent)
                }
            }
        }
    }
}

@Composable
private fun ReactionCell(
    index: Int,
    morphClock: (() -> ContextMenuMorphTick)?,
    reduceMotion: Boolean,
    selected: Boolean,
    hovered: Boolean,
    pillColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val standaloneScale = if (morphClock == null) remember { Animatable(if (reduceMotion) 1f else 0.4f) } else null
    val standaloneAlpha = if (morphClock == null) remember { Animatable(if (reduceMotion) 1f else 0f) } else null
    val selectedProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MochiMotionTokens.Bounce,
        label = "reactionSelected",
    )
    val hoverProgress by animateFloatAsState(
        targetValue = if (hovered && !reduceMotion) 1f else 0f,
        animationSpec = MochiMotionTokens.PressDown,
        label = "reactionHover",
    )
    if (morphClock == null && standaloneScale != null && standaloneAlpha != null) {
        LaunchedEffect(reduceMotion) {
            if (reduceMotion) {
                standaloneScale.snapTo(1f)
                standaloneAlpha.snapTo(1f)
                return@LaunchedEffect
            }
            if (index > 0) delay(index * 16L)
            launch { standaloneAlpha.animateTo(1f, MochiMotionTokens.Fade) }
            standaloneScale.animateTo(1f, MochiMotionTokens.Bounce)
        }
    }

    Box(
        Modifier
            .size(MochiReactionBarDefaults.ItemSize)
            .graphicsLayer {
                val baseScale: Float
                val baseAlpha: Float
                if (morphClock != null) {
                    val tick = morphClock()
                    if (reduceMotion) {
                        baseScale = 1f
                        baseAlpha = 1f
                    } else if (tick.closing) {
                        baseScale = lerp(0.82f, 1f, tick.reveal)
                        baseAlpha = tick.reveal
                    } else {
                        val itemT = max(0f, tick.openSeconds - 0.015f - index * 0.016f)
                        val itemP = menuDampedSpring(460f, 0.64f, itemT)
                        baseScale = lerp(0.38f, 1f, itemP).coerceAtLeast(0.01f)
                        baseAlpha = smoothstep(0f, 0.25f, itemP)
                    }
                } else {
                    baseScale = standaloneScale?.value ?: 1f
                    baseAlpha = standaloneAlpha?.value ?: 1f
                }
                val s = baseScale * (1f + 0.08f * selectedProgress + 0.24f * hoverProgress)
                compositingStrategy = if (abs(s - 1f) > 0.002f || baseAlpha < 0.999f) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
                scaleX = s
                scaleY = s
                translationY = -4.dp.toPx() * hoverProgress
                alpha = baseAlpha
            }
            .mochiPressDeform(scale = 0.88f, follow = 1.5.dp)
            .background(pillColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private val MenuPlatterRecipeSide = 200.dp
private const val ReactionGlassShadowScale = 0.34f
private const val ReactionScrubHoldMillis = 180L

@Composable
private fun ReactionPlusGlyph(tint: Color, glyphSize: Dp = 16.dp) {
    MochiIcon("plus", Modifier.size(glyphSize), tint = tint) { slot ->
        Spacer(
            slot.drawBehind {
                val strokeW = 1.75.dp.toPx()
                val pad = size.width * (5f / 24f)
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                drawLine(tint, Offset(pad, cy), Offset(size.width - pad, cy), strokeW, StrokeCap.Round)
                drawLine(tint, Offset(cx, pad), Offset(cx, size.height - pad), strokeW, StrokeCap.Round)
            },
        )
    }
}
