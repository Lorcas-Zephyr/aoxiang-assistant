// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.CatalogCascadeSession
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.demoMono
import ui.feice.mochi.demo.mochiCascadeEntrance
import ui.feice.mochi.demo.rememberCascadeSession
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.list.mochiListDivider
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.shape.MochiConcentricContainer
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.MochiSuperellipse
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiIcon
import ui.feice.mochi.theme.MochiTheme

/**
 * 演示页骨架：大标题 + [content] 里的 [DemoSection]，滚过大标题后顶栏出现小标题。
 *
 * 演示页是组件目录，为了展示把多个组件排在一起，不是应用页面模板；开发应用时不要复制它们的版面。
 */
@Composable
internal fun DemoPage(
    entry: CatalogEntry,
    modifier: Modifier = Modifier,
    list: LazyListState = rememberLazyListState(),
    actions: (@Composable RowScope.() -> Unit)? = null,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val cascade = rememberCascadeSession(entry.id)
    Box(
        modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground()),
    ) {
        MochiLazyLargeTitleScaffold(
            title = entry.title,
            listState = list,
            navigationIcon = { DemoNavigationButtons() },
            actions = actions,
            content = {
                DemoCascadeLazyListScope(this, cascade).content()
            },
        )
        if (overlay != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .demoReadableWidth()
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                    .padding(top = MochiTitleBarDefaults.Height),
                content = overlay,
            )
        }
    }
}

/** 自绘顶栏和列表与标题骨架共用正文宽度。 */
@Composable
internal fun Modifier.demoReadableWidth(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    .wrapContentWidth()
    .widthIn(max = LocalMochiContentMaxWidth.current)

/** 内嵌列表自己接管滚动，短窗口要给标题和页边距留出空间，让用户能直接拖到列表两端。 */
@Composable
internal fun demoPreviewHeight(preferred: Dp): Dp {
    val bars = WindowInsets.systemBars.asPaddingValues()
    val density = LocalDensity.current
    val height = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val title = MochiTheme.textStyles.navTitle.lineHeight
    val header = with(density) { if (title.isSp) title.toDp() else MochiListDefaults.SymbolWidth } + MochiListDefaults.HeaderGap
    val room = height - bars.calculateTopPadding() - bars.calculateBottomPadding() - MochiTitleBarDefaults.Height - header
    return (room - MochiDefaults.SectionSpacing).coerceIn(MochiListDefaults.RowMinHeight * 3, preferred)
}

/** 手机按宽高比展示，大屏限制预览区高度，让下方操作仍在首屏内。 */
internal fun Modifier.demoPreviewHeight(ratio: Float, maxHeight: Dp): Modifier = layout { measurable, constraints ->
    val height = constraints.constrainHeight((constraints.maxWidth / ratio).roundToInt().coerceAtMost(maxHeight.roundToPx()))
    val child = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(child.width, child.height) { child.place(0, 0) }
}

private class DemoCascadeLazyListScope(private val delegate: LazyListScope, val session: CatalogCascadeSession) :
    LazyListScope by delegate {
    var nextRank: Int = 0
}

/** 分组容器的圆角（= MochiTheme.shapes.extraLarge） */
internal val SectionCorner = 28.dp

/** 演示页懒加载列表里的一项，一般是一个分组；进入页面时按从上往下顺序依次淡入并从小到大缩放。 */
internal fun LazyListScope.demoItem(key: Any? = null, content: @Composable ColumnScope.() -> Unit) {
    val cascadeScope = this as? DemoCascadeLazyListScope
    val rank = cascadeScope?.nextRank ?: 0
    if (cascadeScope != null) {
        cascadeScope.nextRank = rank + 1
    }
    val session = cascadeScope?.session
    item(key) {
        Column(
            Modifier
                .fillMaxWidth()
                .mochiCascadeEntrance(rank = rank, session = session, minScale = 0.88f, stepMillis = 30L),
            verticalArrangement = Arrangement.spacedBy(MochiDefaults.SectionSpacing),
            content = content,
        )
    }
}

/** 演示页分组：可选小标题、卡片容器与底部说明。 */
@Composable
internal fun DemoSection(
    title: String?,
    modifier: Modifier = Modifier,
    footer: String? = null,
    padding: Dp = 16.dp,
    container: Boolean = true,
    cards: Boolean = false,
    animateHeight: Boolean = false,
    clip: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        // 有卡片（或 [cards]：内容自己就是一张张卡片）时标题缩进到卡片内文字的位置；
        // 没有卡片时标题、内容、说明都贴同一条左边线
        val inset = container || cards
        if (title != null) {
            if (inset) {
                MochiListSectionHeader(title)
            } else {
                Text(
                    title,
                    Modifier.padding(bottom = MochiListDefaults.HeaderGap),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    style = MochiTheme.textStyles.navTitle,
                )
            }
        }
        if (container) {
            DemoCard(padding = padding, animateHeight = animateHeight, clip = clip, content = content)
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        }
        DemoFooterSlot(footer, inset = if (inset) MochiListDefaults.TextRowPadding else 0.dp)
    }
}

@Composable
internal fun DemoFooterSlot(footer: String?, modifier: Modifier = Modifier, inset: Dp = MochiListDefaults.TextRowPadding) {
    var everShown by remember { mutableStateOf(footer != null) }
    if (footer != null) everShown = true
    if (!everShown) return
    var lastText by remember { mutableStateOf(footer.orEmpty()) }
    if (footer != null) lastText = footer
    MochiRoomVisibility(footer != null, modifier = modifier, axis = MochiRoomAxis.Vertical) {
        MochiBlurText(
            lastText,
            style = MochiTheme.textStyles.footnote,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = inset)
                .padding(top = MochiListDefaults.FooterGap),
        )
    }
}

@Composable
internal fun DemoSettingsSection(
    title: String?,
    modifier: Modifier = Modifier,
    footer: String? = null,
    content: @Composable DemoSettingsScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        MochiListSection(header = title) { DemoSettingsScope.content() }
        DemoFooterSlot(footer)
    }
}

internal object DemoSettingsScope {
    @Composable
    fun <T> Toggles(label: String, options: List<Pair<String, T>>, value: T, stackWhenNarrow: Boolean = true, onChange: (T) -> Unit) {
        SettingsToggles(label, options, value, stackWhenNarrow, onChange)
    }
}

@Composable
internal fun DemoCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    animateHeight: Boolean = false,
    corner: Dp = SectionCorner,
    shape: Shape = MochiTheme.shapes.extraLarge,
    clip: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    MochiConcentricContainer(corner, padding) {
        Column(
            modifier
                .fillMaxWidth()
                .background(MochiDefaults.groupedContainer(), shape)
                .then(if (animateHeight) Modifier.mochiAnimateHeight(shape) else Modifier)
                // 无内边距时裁入圆角；内容自带圆角时传 clip = false 省去遮罩重建
                .then(if (padding == 0.dp && clip) Modifier.clip(shape) else Modifier)
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** 目录入口与详情介绍卡片共用的应用图标轮廓。 */
internal val CatalogIconShape: Shape = MochiSuperellipse(5f)

@Immutable
internal class IconColors(val container: Color, val content: Color)

/** 目录里的图标块统一用次色调：第三色调在深色动态取色下接近白色，混在一列里会跳出来 */
@Composable
internal fun catalogIconColors(): IconColors = Tone.Secondary.tile()

/** 图标块：连续曲率圆角方块 + 实心图标（形状和实心图标学 iOS，颜色用 MD3 的容器色） */
@Composable
internal fun AppIcon(
    glyph: DemoIcon,
    colors: IconColors,
    size: Dp,
    modifier: Modifier = Modifier,
    corner: Dp = size * 0.3f,
    shape: Shape? = null,
) {
    val resolvedShape = shape ?: remember(corner) { MochiRoundedRectangle(corner) }
    Box(
        modifier
            .size(size)
            .background(colors.container, resolvedShape),
        contentAlignment = Alignment.Center,
    ) { Glyph(glyph, colors.content, size = (size.value * 0.6f).toInt(), filled = true) }
}

@Composable
internal fun Code(code: String, modifier: Modifier = Modifier) {
    // 不换行、横向滚动，长行不会折出孤零零的「)」；溢出侧平滑渐隐
    val scroll = rememberScrollState()
    val bodySmall = MochiTheme.textStyles.bodySmall
    val codeStyle = remember(bodySmall) {
        bodySmall.copy(
            fontFamily = demoMono,
            lineHeight = TextUnit(20f, TextUnitType.Sp),
        )
    }
    Text(
        code,
        style = codeStyle,
        color = MochiTheme.colorScheme.onSurface,
        softWrap = false,
        modifier = modifier
            .fillMaxWidth()
            .mochiScrollFadeMask(scroll, extent = 16.dp, vertical = false)
            .horizontalScroll(scroll),
    )
}

@Composable
internal fun Tag(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(bg, MochiTheme.shapes.full)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) { Text(text, style = MochiTheme.textStyles.labelSmall, color = fg) }
}

@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MochiTheme.textStyles.bodyMedium, color = MochiTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

/** 设置行：标题 + 行尾分段选择器 */
@Composable
private fun <T> SettingsToggles(label: String, options: List<Pair<String, T>>, value: T, stackWhenNarrow: Boolean, onChange: (T) -> Unit) {
    val labels = remember(options) { options.map { it.first }.toImmutableList() }
    val body = MochiTheme.textStyles.body
    val color = MochiTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val minHeight = maxOf(
        MochiListDefaults.RowMinHeight,
        with(density) { body.lineHeight.takeIf { it.isSp }?.toDp() ?: MochiListDefaults.SymbolWidth } +
            MochiListDefaults.RowVerticalPadding * 2,
    )
    val currentOnChange by rememberUpdatedState(onChange)
    val onSelect = remember(options) { { index: Int -> currentOnChange(options[index].second) } }
    val rowModifier = remember { Modifier.fillMaxWidth().mochiListDivider(MochiListDefaults.TextRowPadding) }
    Layout(
        modifier = rowModifier,
        content = {
            Text(label, style = body, color = color, maxLines = if (stackWhenNarrow) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
            MochiSegmentedControl(
                selectedIndex = options.indexOfFirst { it.second == value }.coerceAtLeast(0),
                onSelect = onSelect,
                items = labels,
                behavior = ToggleBehavior,
            )
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val padH = MochiListDefaults.RowPadding.roundToPx()
        val padV = MochiListDefaults.RowVerticalPadding.roundToPx()
        val gap = 8.dp.roundToPx()
        val contentWidth = (width - padH * 2).coerceAtLeast(0)
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val labelPlaceable = measurables[0].measure(loose.copy(maxWidth = contentWidth))
        val controlMax = (contentWidth - labelPlaceable.width - gap).coerceAtLeast(0)
        // 放不下一行时标题在上、轨道在下，轨道和滑块行一样占满左右行边距之间
        val stacked = stackWhenNarrow && measurables[1].maxIntrinsicWidth(constraints.maxHeight) > controlMax
        val controlPlaceable = measurables[1].measure(
            if (stacked) loose.copy(minWidth = contentWidth, maxWidth = contentWidth) else loose.copy(maxWidth = controlMax),
        )
        val height = constraints.constrainHeight(
            if (stacked) {
                labelPlaceable.height + gap + controlPlaceable.height + padV * 2
            } else {
                maxOf(minHeight.roundToPx(), labelPlaceable.height + padV * 2, controlPlaceable.height + padV)
            },
        )
        layout(width, height) {
            if (stacked) {
                labelPlaceable.placeRelative(padH, padV)
                controlPlaceable.placeRelative(padH, padV + labelPlaceable.height + gap)
            } else {
                labelPlaceable.placeRelative(padH, (height - labelPlaceable.height) / 2)
                controlPlaceable.placeRelative(width - padH - controlPlaceable.width, (height - controlPlaceable.height) / 2)
            }
        }
    }
}

private val ToggleBehavior = MochiSegmentedDefaults.behavior(height = 32.dp, segmentPadding = 12.dp)

@Composable
internal fun Chevron(up: Boolean) {
    val color = LocalContentColor.current
    val rotation = animateFloatAsState(if (up) 180f else 0f, MochiMotionTokens.Settle, label = "chevron")
    val rotated by remember(up) { derivedStateOf { up || rotation.value != 0f } }
    val iconModifier = Modifier
        .size(16.dp)
        .then(if (rotated) Modifier.graphicsLayer { rotationZ = rotation.value } else Modifier)
    MochiIcon("chevron-down", iconModifier, tint = color) { slot ->
        val colorState = rememberUpdatedState(color)
        Spacer(
            slot.drawWithCache {
                val path = Path().apply {
                    moveTo(size.width * 0.25f, size.height * 0.375f)
                    lineTo(size.width * 0.5f, size.height * 0.625f)
                    lineTo(size.width * 0.75f, size.height * 0.375f)
                }
                val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind { drawPath(path, colorState.value, style = stroke) }
            },
        )
    }
}

private val MoreDotFractions = floatArrayOf(5f / 24f, 0.5f, 19f / 24f)

/** 「更多」的三个点（选择列表、导航栏的按钮共用，按 iOS 26 顶栏符号实测点径与点距绘制） */
@Composable
internal fun MoreDots(color: Color = LocalContentColor.current) {
    MochiIcon("ellipsis", Modifier.size(22.dp), tint = color) { slot ->
        Canvas(slot) {
            val r = size.width * (1.65f / 24f)
            val cy = size.height / 2f
            for (x in MoreDotFractions) {
                drawCircle(color, r, Offset(size.width * x, cy))
            }
        }
    }
}
