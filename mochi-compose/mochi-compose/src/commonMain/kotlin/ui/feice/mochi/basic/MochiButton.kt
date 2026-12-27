// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalButtonGroupRowHeight：按钮组内部传递同行目标最小高度

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.supportsShaders

private val DefaultButtonBehavior = MochiButtonDefaults.behavior()
private val DefaultHeroBehavior = MochiButtonDefaults.heroBehavior()

// 宿主没有玻璃、按压高光或跟手形变，显式定制这些效果时仍由 ButtonCore 处理。
@Composable
private fun hostButtonDefaults(
    style: MochiButtonStyle,
    colors: MochiButtonColors,
    behavior: MochiButtonBehavior,
    icon: Boolean,
): MochiButtonColors? {
    if (style.isGlass || LocalBarControlGlass.current != null) return null
    if (behavior != DefaultButtonBehavior && !(icon && behavior == DefaultHeroBehavior)) return null
    val defaults = MochiButtonDefaults.colors(style)
    if (colors.pressedContainer != defaults.pressedContainer || colors.glow != defaults.glow) return null
    if (style != MochiButtonStyle.Outlined && colors.outline != defaults.outline) return null
    return defaults
}

/**
 * 带文字的按钮，用来执行一个需要说清楚的操作，例如「保存音轨」。
 * 图形含义通用的操作（关闭、分享、添加）用 [MochiIconButton]，顶栏里用 [MochiBarButton]。
 *
 * 按下时轻微放大并跟着手指偏移。手指拖出按钮较远再松开不算点击。
 * 放进 [MochiButtonGroup] 时，按下的按钮会和相邻按钮连在一起。
 *
 * ```kotlin
 * MochiButton(onClick = { save() }) {
 *     Text("保存音轨")
 * }
 * ```
 *
 * @param onClick 手指在按钮范围内松开时调用。
 * @param style 决定按钮的强调程度和默认配色。一页里最重要的操作用 [MochiButtonStyle.Filled]。
 * @param colors 默认按 [style] 取主题颜色。
 * @param cornerRadius 圆角半径。传 `null` 时两端是半圆。
 * @param contentPadding 文字到按钮边缘的距离。
 * @param minHeight 最小高度。内容更高时按钮随之变高。
 * @param behavior 按压时放大、偏移和高光的程度。
 * @param content 按钮里的内容，横向排列并居中。
 */
@Composable
public fun MochiButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiButtonStyle = MochiButtonStyle.Filled,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    cornerRadius: Dp? = null,
    contentPadding: PaddingValues = MochiButtonDefaults.ContentPadding,
    minHeight: Dp = MochiButtonDefaults.Height,
    behavior: MochiButtonBehavior = MochiButtonDefaults.behavior(),
    content: @Composable RowScope.() -> Unit,
) {
    val host = LocalMochiHostControls.current
    val defaults = if (host != null) hostButtonDefaults(style, colors, behavior, icon = false) else null
    if (host != null && defaults != null) {
        val groupHeight = LocalButtonGroupRowHeight.current
        val sized = if (minHeight == MochiButtonDefaults.Height) modifier else modifier.defaultMinSize(minHeight = minHeight)
        CompositionLocalProvider(LocalButtonGroupRowHeight provides null, LocalMochiSingleLineButtonText provides true) {
            host.Button(
                onClick = onClick,
                modifier = if (groupHeight == null) sized else sized.then(GroupMinHeightElement(groupHeight)),
                enabled = enabled,
                style = style,
                colors = colors.takeUnless { it == defaults },
                cornerRadius = cornerRadius,
                contentPadding = contentPadding.takeUnless { it === MochiButtonDefaults.ContentPadding },
                content = content,
            )
        }
        return
    }
    MochiButtonImpl(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = style,
        colors = colors,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding,
        minHeight = minHeight,
        behavior = behavior,
        playTapHaptic = true,
        content = content,
    )
}

@Composable
internal fun MochiButtonImpl(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiButtonStyle = MochiButtonStyle.Filled,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    cornerRadius: Dp? = null,
    contentPadding: PaddingValues = MochiButtonDefaults.ContentPadding,
    minHeight: Dp = MochiButtonDefaults.Height,
    behavior: MochiButtonBehavior = MochiButtonDefaults.behavior(),
    playTapHaptic: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val spec = bodyGlassSpec(style, colors, enabled)
    val groupRowHeight = LocalButtonGroupRowHeight.current
    val buttonModifier = modifier
        .defaultMinSize(minHeight = minHeight)
        .then(if (groupRowHeight != null) GroupMinHeightElement(groupRowHeight) else Modifier)
    val contentModifier = when {
        contentPadding === MochiButtonDefaults.ContentPadding -> DefaultElasticButtonPadding
        contentPadding === MochiButtonDefaults.BarContentPadding -> BarElasticButtonPadding
        else -> Modifier.padding(contentPadding)
    }
    CompositionLocalProvider(
        LocalBarControlGlass provides (bodyGlass(spec) ?: LocalBarControlGlass.current),
        LocalMochiSingleLineButtonText provides true,
        LocalButtonGroupRowHeight provides null,
    ) {
        ButtonCore(
            onClick = onClick,
            enabled = enabled,
            colors = colors,
            cornerRadius = cornerRadius,
            behavior = behavior,
            modifier = buttonModifier,
            glassSpec = spec,
            playTapHaptic = playTapHaptic,
        ) {
            MochiButtonContentRow(
                modifier = contentModifier,
                horizontalSpacing = 8.dp,
                centerContent = true,
                content = content,
            )
        }
    }
}

/**
 * 只有图标的按钮，适合关闭、分享、添加这类看图就懂的操作。
 * 需要用文字说明后果时用 [MochiButton]，页面上最重要的那个操作用 [MochiHeroIconButton]，顶栏里用 [MochiBarIconButton]。
 *
 * 图标没有文字，记得给它设置 `contentDescription`，读屏才能念出按钮的用途。
 *
 * @param onClick 手指在按钮范围内松开时调用。
 * @param style 决定按钮的强调程度和默认配色。
 * @param colors 默认按 [style] 取主题颜色。
 * @param cornerRadius 圆角半径。传 `null` 时是圆形。
 * @param size 按钮的边长，图标大小由 [content] 自己决定。
 * @param behavior 按压时放大、偏移和高光的程度。
 * @param content 按钮里的图标，居中显示。
 */
@Composable
public fun MochiIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiButtonStyle = MochiButtonStyle.Tonal,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    cornerRadius: Dp? = null,
    size: Dp = MochiButtonDefaults.IconSize,
    behavior: MochiButtonBehavior = MochiButtonDefaults.behavior(),
    content: @Composable () -> Unit,
) {
    val host = LocalMochiHostControls.current
    val defaults = if (host != null) hostButtonDefaults(style, colors, behavior, icon = true) else null
    if (host != null && defaults != null) {
        host.IconButton(
            onClick = onClick,
            modifier = if (size == MochiButtonDefaults.IconSize) modifier else modifier.size(size),
            enabled = enabled,
            style = style,
            colors = colors.takeUnless { it == defaults },
            cornerRadius = cornerRadius,
            content = content,
        )
        return
    }
    val spec = bodyGlassSpec(style, colors, enabled)
    CompositionLocalProvider(LocalBarControlGlass provides (bodyGlass(spec) ?: LocalBarControlGlass.current)) {
        ButtonCore(onClick, enabled, colors, cornerRadius, behavior, modifier.size(size), spec) {
            Box(contentAlignment = Alignment.Center) { content() }
        }
    }
}

/**
 * 页面主操作用的大号圆形图标按钮，例如播放、开始录音、快门。一页只放一个，旁边的次要操作用较小的 [MochiIconButton]。
 *
 * 按钮跟随页面布局。需要悬浮在滚动内容上方时用 [MochiFloatingActionButton]。
 *
 * @param onClick 手指在按钮范围内松开时调用。
 * @param style 决定按钮的强调程度和默认配色。
 * @param colors 默认按 [style] 取主题颜色。
 * @param size 按钮直径，默认 64dp。全屏播放器这类页面可以传 [MochiButtonDefaults.IconSizeHero]。
 * @param behavior 按压时放大、偏移和高光的程度。
 * @param content 按钮里的图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun MochiHeroIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiButtonStyle = MochiButtonStyle.Filled,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    size: Dp = MochiButtonDefaults.IconSizeLarge,
    behavior: MochiButtonBehavior = MochiButtonDefaults.heroBehavior(),
    content: @Composable () -> Unit,
) {
    MochiIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = style,
        colors = colors,
        cornerRadius = null,
        size = size,
        behavior = behavior,
        content = content,
    )
}

/**
 * 把作用于同一对象的几个按钮排成一排，例如撤销和重做、加粗和斜体。
 * 按下其中一个时，它会放大并与靠得近的按钮连在一起。互不相关的操作分开摆放，不要放进同一组。
 *
 * 组内直接放 [MochiButton] 或 [MochiIconButton]，底色由按钮组统一绘制，所以建议使用不透明的按钮样式。
 *
 * ```kotlin
 * MochiButtonGroup {
 *     MochiIconButton(onClick = { undo() }) { UndoIcon() }
 *     MochiIconButton(onClick = { redo() }) { RedoIcon() }
 * }
 * ```
 *
 * @param spacing 按钮之间的距离。超过 [MochiButtonGroupBehavior.reach] 后按钮不再相连。
 * @param behavior 按下时放大多少、多远以内的按钮会相连。
 * @param content 横向排列的按钮。
 */
@Composable
public fun MochiButtonGroup(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    behavior: MochiButtonGroupBehavior = MochiButtonDefaults.groupBehavior(),
    content: @Composable RowScope.() -> Unit,
) {
    val group = remember { ButtonGroupState() }
    val rowHeight = remember { GroupRowHeightHolder() }
    val renderer = rememberMochiMetaballRenderer()
    val density = LocalDensity.current
    with(density) {
        group.fusePx = behavior.fuseRadius.toPx()
        group.reachPx = behavior.reach.toPx()
        group.attractPx = behavior.attraction.toPx()
        group.acrossKinds = behavior.fuseAcrossKinds
        group.glassMargin = GroupGlassMargin.toPx()
    }
    // 玻璃层要融合形状，只在 Android 13+ 有；栏里的组（按钮已经是栏玻璃）不另画。
    // 组里哪些按钮是玻璃由各自的样式决定（[bodyGlassSpec]），纯色的照常由组画，两种可以混排
    group.glassOn = LocalBarControlGlass.current == null && supportsShaders
    Box(modifier, propagateMinConstraints = true) {
        if (group.glassOn) {
            val materials = group.buttons.mapNotNull { it.groupGlass?.material }.distinct()
            for (m in materials) key(m) { GroupGlassLayer(group, m) }
        }
        MochiButtonGroupRow(
            rowHeight = rowHeight,
            modifier = Modifier
                .onPlaced { group.coords = it }
                .drawBehind { group.draw(this@drawBehind, renderer) },
            spacing = spacing,
        ) {
            CompositionLocalProvider(
                LocalMochiButtonGroup provides group,
                LocalButtonGroupRowHeight provides rowHeight,
            ) {
                content()
            }
        }
    }
}

internal val LocalButtonGroupRowHeight = staticCompositionLocalOf<GroupRowHeightHolder?> { null }

internal data class GroupMinHeightElement(val holder: GroupRowHeightHolder) : ModifierNodeElement<GroupMinHeightNode>() {
    override fun create(): GroupMinHeightNode = GroupMinHeightNode(holder)

    override fun update(node: GroupMinHeightNode) {
        node.holder = holder
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiGroupMinHeight"
    }
}

internal class GroupMinHeightNode(var holder: GroupRowHeightHolder) :
    Modifier.Node(),
    LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val targetMin = maxOf(constraints.minHeight, holder.minHeightPx).coerceAtMost(constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = targetMin))
        return layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        measurable.minIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        measurable.maxIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        measurable.minIntrinsicHeight(width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        measurable.maxIntrinsicHeight(width)
}
