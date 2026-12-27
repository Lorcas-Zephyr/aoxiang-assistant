// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalChipGroup：一组芯片共用的出场状态，只在本文件里用

package ui.feice.mochi.basic

import androidx.compose.animation.Animatable as ColorAnimatable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.snap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import kotlin.math.roundToInt
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.effect.content.MochiDrawIcon
import ui.feice.mochi.effect.content.MochiMorphIconDefaults
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.effect.content.mochiShift
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.stringResource

/**
 * [MochiChip] 的颜色。
 *
 * @property container 未选中时的底色。
 * @property content 未选中时文字和图标的颜色。
 * @property selectedContainer 选中时的底色。
 * @property selectedContent 选中时文字和图标的颜色。
 * @property disabledContainer 禁用时的底色。
 * @property disabledContent 禁用时文字和图标的颜色。
 */
@Immutable
public data class MochiChipColors(
    val container: Color,
    val content: Color,
    val selectedContainer: Color,
    val selectedContent: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
)

/** 选择芯片的尺寸、间距和配色。 */
public object MochiChipDefaults {
    /** 芯片的默认高度。 */
    public val Height: Dp = 34.dp

    /** 芯片内文字两侧的默认留白。 */
    public val ContentPadding: PaddingValues = PaddingValues(horizontal = 14.dp)

    /** 芯片之间的默认间距。 */
    public val Spacing: Dp = 8.dp

    /** 返回芯片的默认配色。 */
    @Composable
    public fun colors(): MochiChipColors {
        val cs = MochiTheme.colorScheme
        // 筛选芯片常横排钉在列表上面，底色不透明才不会透出滚过去的内容
        val container = MochiDefaults.solidFill(cs.onSurfaceVariant.copy(alpha = if (cs.isDark) 0.18f else 0.10f))
        return remember(cs, container) {
            MochiChipColors(
                container = container,
                content = cs.onSurface,
                selectedContainer = cs.primary,
                selectedContent = cs.onPrimary,
                disabledContainer = cs.onSurface.copy(alpha = 0.08f),
                disabledContent = cs.onSurface.copy(alpha = 0.38f),
            )
        }
    }
}

/**
 * 可以选中的短标签，用于筛选条件或兴趣标签，通常放在 [MochiChipGroup] 里。
 * 只有两到五个选项、每次选一个时用 [MochiSegmentedControl]，已经添加的条件用 [MochiRemovableChip]。
 *
 * @param label 标签文字，保持简短。
 * @param selected 是否选中。
 * @param onClick 点击时调用，由调用方更新 [selected]。
 * @param showCheck 选中时是否在文字前显示对勾。可以多选时设为 `true`，更容易看出选了哪些。
 * @param leadingIcon 文字前的小图标，建议 16 到 18dp。
 */
@Composable
public fun MochiChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showCheck: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    colors: MochiChipColors = MochiChipDefaults.colors(),
) {
    ChipCore(
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        enabled = enabled,
        colors = colors,
    ) { contentColorState ->
        MochiButtonContentRow(horizontalSpacing = 0.dp, centerContent = true) {
            if (showCheck || leadingIcon != null) {
                ChipLeading(showCheck, selected, leadingIcon, if (enabled) contentColorState else null)
            }
            ChipLabelText(label, chipTextStyle(), if (enabled) contentColorState else null)
        }
    }
}

/**
 * 可以移除的标签，用于已经生效的筛选条件或已添加的收件人。点击标签任意位置都会移除。
 *
 * @param label 标签文字。
 * @param onRemove 点击时调用，由调用方把对应数据删掉。
 * @param removeDescription 读屏念出的内容。
 */
@Composable
public fun MochiRemovableChip(
    label: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    removeDescription: String = stringResource(MochiString.RemoveLabel, label),
    colors: MochiChipColors = MochiChipDefaults.colors(),
) {
    ChipCore(
        selected = false,
        onClick = onRemove,
        modifier = modifier.semantics { contentDescription = removeDescription },
        enabled = enabled,
        colors = colors,
        contentPadding = RemovableChipPadding,
        animateSelection = false,
    ) { _ ->
        Text(label, maxLines = 1, style = chipTextStyle())
        MochiGlyphs.Close(LocalContentColor.current.copy(alpha = 0.6f), size = 9.dp)
    }
}

/**
 * 排列一组 [MochiChip] 或 [MochiRemovableChip]。增加或移除标签时，其余标签会滑到新位置。
 * 标签会增减时，给每个标签套上 `key(...)`。
 *
 * @param wrap 放不下时是否换行。为 `false` 时排成一行，可以横向滑动。
 * @param contentPadding 首尾留白，横向滑动时标签可以滑到这块区域里。
 * @param spacing 标签之间的距离。
 * @param bleed 横向滑动区域向两侧超出父布局的距离，用于抵消父布局的边距，让标签能滑到屏幕边缘。[wrap] 为 `true` 时无效。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("ktlint:compose:content-slot-reused") // 两个分支互斥，由参数决定、不会在同一个实例里来回切
public fun MochiChipGroup(
    modifier: Modifier = Modifier,
    wrap: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = MochiDefaults.PageHorizontalPadding),
    spacing: Dp = MochiChipDefaults.Spacing,
    bleed: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val group = remember { ChipGroupMotion() }
    LaunchedEffect(group) {
        withFrameNanos { }
        group.settled = true
    }
    if (wrap) {
        FlowRow(
            // 少了或多了一行时，下面的内容跟着平移，不跳一下
            modifier.mochiAnimateHeight().padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) { CompositionLocalProvider(LocalChipGroup provides group, content) }
    } else {
        val overscroll = rememberMochiOverscrollEffect()
        val scroll = rememberScrollState()
        Row(
            modifier
                // 往两边伸出 bleed，报给父布局的宽度不变；上下多量出 PressRoom、报的高度也不变：
                // 渐隐遮罩是按自己矩形裁切的离屏图层，芯片按下放大、长出来的部分要留在这一层里面
                .layout { measurable, constraints ->
                    val b = bleed.roundToPx()
                    val r = PressRoom.roundToPx()
                    val wide = if (constraints.hasBoundedWidth) {
                        constraints.copy(minWidth = constraints.minWidth + b * 2, maxWidth = constraints.maxWidth + b * 2)
                    } else {
                        constraints
                    }
                    val p = measurable.measure(wide.offset(vertical = r * 2))
                    layout((p.width - b * 2).coerceAtLeast(0), (p.height - r * 2).coerceAtLeast(0)) { p.place(-b, -r) }
                }
                .mochiScrollFadeMask(scroll, vertical = false)
                .horizontalScroll(scroll, overscrollEffect = overscroll)
                .padding(horizontal = bleed, vertical = PressRoom)
                .padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) { CompositionLocalProvider(LocalChipGroup provides group, content) }
    }
}

/** 首帧之后加入这一组的芯片才播放出场，进页面时整组直接就位 */
private class ChipGroupMotion {
    var settled = false
}

private val LocalChipGroup = staticCompositionLocalOf<ChipGroupMotion?> { null }

/** 横排上下给按压放大留的余量（芯片按下最多长 4dp、放大 6%） */
private val PressRoom = 6.dp

private val RemovableChipPadding = PaddingValues(start = 14.dp, end = 10.dp)

private val ChipBehavior = MochiButtonDefaults.behavior(pressScale = 1.06f, maxGrow = 4.dp, yieldToScroll = true)

@Composable
private fun ChipCore(
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    colors: MochiChipColors,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = MochiChipDefaults.ContentPadding,
    animateSelection: Boolean = true,
    content: @Composable RowScope.((() -> Color)?) -> Unit,
) {
    val targetContainer = if (selected) colors.selectedContainer else colors.container
    val targetText = if (selected) colors.selectedContent else colors.content
    // 静态芯片在 selected 未切换前零 Animatable 分配；切换后才懒创建颜色动画并延后读取，避免逐帧重组内容子树
    val animHolder = if (animateSelection) remember { ChipColorAnimHolder(selected, targetContainer, targetText) } else null
    val containerAnim: Animatable<Color, AnimationVector4D>?
    val contentAnim: Animatable<Color, AnimationVector4D>?
    if (animHolder != null && (animHolder.containerAnim != null || selected != animHolder.lastSelected)) {
        containerAnim = animHolder.containerAnim ?: ColorAnimatable(animHolder.lastContainer).also { animHolder.containerAnim = it }
        contentAnim = animHolder.contentAnim ?: ColorAnimatable(animHolder.lastContent).also { animHolder.contentAnim = it }
        animHolder.lastSelected = selected
    } else {
        containerAnim = null
        contentAnim = null
        if (animHolder != null) {
            animHolder.lastSelected = selected
            animHolder.lastContainer = targetContainer
            animHolder.lastContent = targetText
        }
    }
    if (containerAnim != null) {
        LaunchedEffect(targetContainer) {
            containerAnim.animateTo(targetContainer)
        }
    }
    if (contentAnim != null) {
        LaunchedEffect(targetText) {
            contentAnim.animateTo(targetText)
        }
    }
    val containerColorProvider: (() -> Color)? = remember(containerAnim) {
        containerAnim?.let { anim -> { anim.value } }
    }
    val contentColorProvider: (() -> Color)? = remember(contentAnim) {
        contentAnim?.let { anim -> { anim.value } }
    }
    val isDark = MochiTheme.colorScheme.isDark
    val body: @Composable RowScope.() -> Unit = {
        MochiButtonContentRow(horizontalSpacing = 6.dp, centerContent = true) {
            content(contentColorProvider)
        }
    }
    ChipButton(
        onClick = onClick,
        enabled = enabled,
        containerColorProvider = containerColorProvider,
        fallbackContainer = targetContainer,
        staticContentColor = targetText,
        disabledContainer = colors.disabledContainer,
        disabledContent = colors.disabledContent,
        isDark = isDark,
        contentPadding = contentPadding,
        modifier = modifier,
        content = body,
    )
}

@Composable
private fun ChipButton(
    onClick: () -> Unit,
    enabled: Boolean,
    containerColorProvider: (() -> Color)?,
    fallbackContainer: Color,
    staticContentColor: Color,
    disabledContainer: Color,
    disabledContent: Color,
    isDark: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val container = containerColorProvider?.invoke() ?: fallbackContainer
    val buttonColors = remember(container, staticContentColor, disabledContainer, disabledContent, isDark) {
        MochiButtonColors(
            container = container,
            content = staticContentColor,
            outline = Color.Transparent,
            pressedContainer = Color.Transparent,
            glow = Color.White.copy(alpha = if (isDark) 0.16f else 0.28f),
            disabledContainer = disabledContainer,
            disabledContent = disabledContent,
        )
    }
    val group = LocalChipGroup.current
    // 组里后来加进来的芯片：先占好位置把旁边推开，自己从小变大
    val arrival = remember { Animatable(if (group?.settled == true) 0f else 1f) }
    val reduce = mochiReduceMotion()
    LaunchedEffect(Unit) { if (arrival.value < 1f) arrival.animateTo(1f, if (reduce) snap() else MochiMotionTokens.Pop) }
    MochiButtonImpl(
        onClick = onClick,
        modifier = if (group == null) {
            modifier
        } else {
            Modifier
                .mochiShift()
                .graphicsLayer {
                    val p = arrival.value
                    if (p != 1f) {
                        alpha = (p * 2f).coerceIn(0f, 1f)
                        scaleX = 0.7f + 0.3f * p
                        scaleY = scaleX
                    }
                }
                .then(modifier)
        },
        enabled = enabled,
        colors = buttonColors,
        contentPadding = contentPadding,
        minHeight = MochiChipDefaults.Height,
        // 芯片常排在横向滑动的一行里：手指一过阈值就让给外层滚动，不跟手
        behavior = ChipBehavior,
        playTapHaptic = false,
        content = content,
    )
}

@Composable
private fun ChipLeading(
    showCheck: Boolean,
    selected: Boolean,
    leadingIcon: (@Composable () -> Unit)?,
    contentColorProvider: (() -> Color)?,
) {
    val color = contentColorProvider?.invoke() ?: LocalContentColor.current
    CompositionLocalProvider(LocalContentColor provides color) {
        if (showCheck) CheckSlot(selected)
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(6.dp))
        }
    }
}

@Composable
private fun ChipLabelText(label: String, style: TextStyle, contentColorProvider: (() -> Color)?) {
    if (contentColorProvider == null || LocalMochiFontCrossfade.current || style.brush != null) {
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            style = style,
            color = contentColorProvider?.invoke() ?: Color.Unspecified,
        )
        return
    }
    val size = style.fontSize
    val autoSize = if (LocalMochiSingleLineButtonText.current && size.isSp && size.value > 0f) {
        val minFontSize = size * ButtonTextMinFontScale
        remember(minFontSize, size) { MochiScaleAutoSize(minFontSize = minFontSize, maxFontSize = size) }
    } else {
        null
    }
    val producer = remember(contentColorProvider) { ColorProducer { contentColorProvider() } }
    BasicText(
        text = label,
        style = style,
        color = producer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        autoSize = autoSize,
    )
}

@Stable
private class ChipColorAnimHolder(var lastSelected: Boolean, var lastContainer: Color, var lastContent: Color) {
    var containerAnim: Animatable<Color, AnimationVector4D>? = null
    var contentAnim: Animatable<Color, AnimationVector4D>? = null
}

/** 选中时对勾一笔画出来、占的宽度（对勾 + 到文字的间距）同步长出来；取消时原路擦掉、宽度收回，文字跟着平移不跳 */
@Composable
private fun CheckSlot(selected: Boolean) {
    val p = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected) {
        val target = if (selected) 1f else 0f
        if (p.value != target) p.animateTo(target, MochiMorphIconDefaults.Spring)
    }
    Box(
        Modifier
            .clipToBounds()
            .layout { m, c ->
                val placeable = m.measure(c)
                val full = placeable.width + 6.dp.roundToPx()
                layout((full * p.value.coerceIn(0f, 1f)).roundToInt(), placeable.height) { placeable.place(0, 0) }
            },
    ) {
        MochiDrawIcon(CheckVector, drawn = selected, size = 16.dp)
    }
}

@Composable
private fun chipTextStyle() = MochiTheme.textStyles.subhead.let { base ->
    remember(base) { base.copy(fontWeight = FontWeight.Medium) }
}

/** 对勾（24 视口，半粗线宽） */
private val CheckVector: ImageVector by lazy {
    ImageVector.Builder("chip-check", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = PathParser().parsePathString("M5 12.5l4.5 4.5L19 7.5").toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.4f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
