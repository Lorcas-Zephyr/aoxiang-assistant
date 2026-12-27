// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.time.TimeSource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import ui.feice.mochi.shape.FocusOutlineBuilder
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 圆形图标按钮，下面带一行小字，适合把几个常用操作并排放在一起，例如「分享」「下载」。
 * 图形一看就懂时用 [MochiIconButton]，只有一个需要文字说明的操作时用 [MochiButton]，点击后弹出菜单时用 [MochiLabeledIconDropdown]。
 *
 * 点图标和点文字效果相同，读屏也只读一次。并排摆放时给每个按钮设置 `Modifier.weight(1f)`，
 * 并保持 `Row` 默认的顶部对齐，文字行数不同时图标仍然在同一高度。
 *
 * ```kotlin
 * Row(Modifier.fillMaxWidth()) {
 *     MochiLabeledIconButton(onClick = { share() }, label = "分享", modifier = Modifier.weight(1f)) { ShareIcon() }
 *     MochiLabeledIconButton(onClick = { download() }, label = "下载", modifier = Modifier.weight(1f)) { DownloadIcon() }
 * }
 * ```
 *
 * @param onClick 点击图标或文字时调用。
 * @param label 图标下面的文字，也是读屏念出的名称。最多显示两行，放不下时末尾显示省略号。颜色跟随 [LocalContentColor]。
 * @param enabled 是否可以点击。为 `false` 时图标和文字一起变淡。
 * @param style 决定圆形按钮的强调程度和默认配色。
 * @param colors 圆形按钮的颜色，默认按 [style] 取主题颜色。
 * @param size 圆形按钮的直径，不包含文字。
 * @param icon 按钮里的图标，居中显示。名称由 [label] 提供，图标自己的 `contentDescription` 不会被读出。
 */
@Composable
public fun MochiLabeledIconButton(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiButtonStyle = MochiButtonStyle.Tonal,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    size: Dp = MochiButtonDefaults.IconSize,
    icon: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val press = remember { ButtonSlideHandle() }
    val previewOnly = LocalMochiPreviewOnly.current
    val sizePx = with(LocalDensity.current) { size.toPx() }
    val currentSizePx by rememberUpdatedState(sizePx)
    var cellWidth by remember { mutableIntStateOf(0) }

    // 点击归整格，圆形只负责画按下的样子；按在文字上时高光落在圆的边缘
    LaunchedEffect(interaction, press) {
        var pressedAt = TimeSource.Monotonic.markNow()
        interaction.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> {
                    val circle = currentSizePx
                    press.finger = Offset(
                        (event.pressPosition.x - (cellWidth - circle) / 2f).coerceIn(0f, circle),
                        event.pressPosition.y.coerceIn(0f, circle),
                    )
                    press.held = true
                    pressedAt = TimeSource.Monotonic.markNow()
                }

                is PressInteraction.Release -> {
                    // 滚动容器里的快速轻点会同时发出按下和松开，补足时间才看得到反馈
                    delay(MinPressMillis - pressedAt.elapsedNow().inWholeMilliseconds)
                    press.held = false
                }

                is PressInteraction.Cancel -> press.held = false
            }
        }
    }

    Column(
        modifier
            .defaultMinSize(minWidth = MinCellWidth)
            .mochiFocusRing(outlineBuilder = rememberCircleOutline(sizePx))
            .then(if (previewOnly) Modifier.focusProperties { canFocus = false } else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .onSizeChanged { cellWidth = it.width },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CompositionLocalProvider(LocalMochiButtonGroup provides null) {
            val spec = bodyGlassSpec(style, colors, enabled)
            CompositionLocalProvider(LocalBarControlGlass provides (bodyGlass(spec) ?: LocalBarControlGlass.current)) {
                ButtonCore(
                    onClick = onClick,
                    enabled = enabled,
                    colors = colors,
                    cornerRadius = null,
                    behavior = MochiButtonDefaults.behavior(),
                    // 名称、角色和点击都由整格提供
                    modifier = Modifier.size(size).clearAndSetSemantics {},
                    glassSpec = spec,
                    slide = press,
                ) {
                    Box(contentAlignment = Alignment.Center) { icon() }
                }
            }
        }
        IconLabel(label, enabled)
    }
}

/**
 * 点击后弹出菜单的 [MochiLabeledIconButton]，常用作一排操作里的最后一个「更多」。
 * 两者的尺寸和默认配色相同，可以直接并排。不需要文字时用 [MochiIconDropdown]。
 *
 * 菜单从圆形按钮展开，点下面的文字也能打开。菜单是否打开由调用方保存。
 *
 * ```kotlin
 * var open by remember { mutableStateOf(false) }
 * MochiLabeledIconDropdown(
 *     expanded = open,
 *     onExpandedChange = { open = it },
 *     items = items,
 *     onItemClick = { index -> run(index) },
 *     label = "更多",
 *     modifier = Modifier.weight(1f),
 * ) { MoreIcon() }
 * ```
 *
 * @param expanded 菜单是否打开。
 * @param onExpandedChange 需要打开或关闭时调用，把新值写回 [expanded]。
 * @param items 菜单项。
 * @param onItemClick 选中一项时调用，参数是它在 [items] 里的序号。
 * @param label 图标下面的文字，也是读屏念出的名称。最多显示两行，放不下时末尾显示省略号。
 * @param enabled 是否可以点击。变为 `false` 时会关闭已经打开的菜单。
 * @param style 决定圆形按钮的强调程度和默认配色。
 * @param colors 圆形按钮的颜色，默认按 [style] 取主题颜色。菜单面板使用主题的菜单颜色。
 * @param size 圆形按钮的直径，不包含文字。
 * @param icon 按钮里的图标，居中显示。名称由 [label] 提供，图标自己的 `contentDescription` 不会被读出。
 */
@Composable
public fun MochiLabeledIconDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiButtonStyle = MochiButtonStyle.Tonal,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    size: Dp = MochiButtonDefaults.IconSize,
    icon: @Composable () -> Unit,
) {
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    if (!enabled) {
        LaunchedEffect(expanded) {
            if (expanded) currentOnExpandedChange(false)
        }
        // 菜单按钮禁用时是整体半透明，和旁边按钮的禁用配色不同，所以直接画成禁用的普通按钮
        MochiLabeledIconButton(
            onClick = {},
            label = label,
            modifier = modifier,
            enabled = false,
            style = style,
            colors = colors,
            size = size,
            icon = icon,
        )
        return
    }

    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val openMenu = remember {
        {
            currentHaptics.tapOpen()
            currentOnExpandedChange(true)
        }
    }
    // 菜单按钮只接受不透明底色，先按页面底色合成，和旁边直接叠在页面上的半透明按钮同色
    val page = MochiDefaults.groupedBackground()
    val container = if (page.alpha < 1f) colors.container else opaqueButtonColor(colors.container, page)
    val outline = colors.outline

    Column(
        modifier
            .defaultMinSize(minWidth = MinCellWidth)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    openMenu()
                    true
                }
            }
            // 圆形按钮会消费自己的按下，这里只会收到文字和两侧空白处的点击
            .pointerInput(Unit) { detectTapGestures(onTap = { openMenu() }) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CompositionLocalProvider(LocalMochiButtonGroup provides null, LocalButtonGroupRowHeight provides null) {
            val glass = bodyGlass(bodyGlassSpec(style, colors, enabled = true))
            CompositionLocalProvider(LocalBarControlGlass provides (glass ?: LocalBarControlGlass.current)) {
                MochiIconDropdown(
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    items = items,
                    onItemClick = onItemClick,
                    colors = MochiDropdownDefaults.iconDropdownColors(buttonColor = container, buttonContentColor = colors.content),
                    size = size,
                ) {
                    Box(
                        Modifier
                            .size(size)
                            .clearAndSetSemantics {}
                            .drawBehind {
                                if (outline.alpha > 0f) {
                                    drawOutline(MochiContinuity.createCapsuleOutline(this.size), outline, style = Stroke(1.dp.toPx()))
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { icon() }
                }
            }
        }
        IconLabel(label, enabled = true)
    }
}

@Composable
private fun IconLabel(label: String, enabled: Boolean) {
    val base = MochiTheme.textStyles.footnote
    val style = remember(base) { base.copy(textAlign = TextAlign.Center) }
    val color = LocalContentColor.current
    Text(
        label,
        Modifier.padding(start = LabelSidePadding, top = LabelGap, end = LabelSidePadding),
        color = if (enabled) color else color.copy(alpha = color.alpha * DisabledLabelAlpha),
        style = style,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 焦点环只围住顶部居中的圆，不围整格 */
@Composable
private fun rememberCircleOutline(diameterPx: Float): FocusOutlineBuilder = remember<FocusOutlineBuilder>(diameterPx) {
    { strokePx, insetPx ->
        val delta = insetPx + strokePx / 2f
        val ring = diameterPx - 2f * delta
        if (ring <= 0f) {
            null
        } else {
            Offset((size.width - diameterPx) / 2f + delta, delta) to MochiContinuity.createCapsuleOutline(Size(ring, ring))
        }
    }
}

/** 圆形按钮很小、文字很短时，整格仍保留的最小点击宽度 */
private val MinCellWidth = 44.dp

private val LabelGap = 6.dp

/** 相邻两格的文字都占满时，中间仍留出间隔 */
private val LabelSidePadding = 4.dp

private const val DisabledLabelAlpha = 0.38f

private const val MinPressMillis = 90L
