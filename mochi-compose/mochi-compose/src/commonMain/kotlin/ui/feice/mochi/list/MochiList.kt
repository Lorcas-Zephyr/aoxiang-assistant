// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.list

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiTransition
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.shape.ConcentricBottom
import ui.feice.mochi.shape.ConcentricTop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.LocalMochiSymbolWeight
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** Override the title-to-subtitle gap for a group of list rows. */
public val LocalMochiListSupportingTextGap: ProvidableCompositionLocal<Dp> =
    staticCompositionLocalOf { MochiListDefaults.SupportingTextGap }

/** 列表卡片和行的颜色。 */
@Immutable
public class MochiListColors(
    /** 卡片底色。 */
    public val container: Color,
    /** 标题的颜色。 */
    public val content: Color,
    /** 副标题和行尾数值的颜色。 */
    public val secondary: Color,
    /** 分隔线的颜色。 */
    public val divider: Color,
    /** 按下时叠加的颜色。 */
    public val highlight: Color,
    /** 强调操作和行首图标的颜色。 */
    public val accent: Color,
    /** 删除等危险操作的颜色。 */
    public val destructive: Color,
    /** 行尾箭头的颜色。 */
    public val chevron: Color = secondary.copy(alpha = 0.7f),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiListColors) return false
        return container == other.container &&
            content == other.content &&
            secondary == other.secondary &&
            divider == other.divider &&
            highlight == other.highlight &&
            accent == other.accent &&
            destructive == other.destructive &&
            chevron == other.chevron
    }

    override fun hashCode(): Int {
        var result = container.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + secondary.hashCode()
        result = 31 * result + divider.hashCode()
        result = 31 * result + highlight.hashCode()
        result = 31 * result + accent.hashCode()
        result = 31 * result + destructive.hashCode()
        result = 31 * result + chevron.hashCode()
        return result
    }
}

/**
 * 行首图标的样式，决定图标占用的空间和文字的起始位置。
 *
 * - [MochiListLeadingStyle.Tile]：带底色的方形图标，适合设置首页这类顶层目录，搭配 `MochiListIconTile`。
 * - [MochiListLeadingStyle.Symbol]：没有底色的单色图标，适合大多数列表。
 */
public enum class MochiListLeadingStyle { Tile, Symbol }

/** 列表行和分组卡片的默认尺寸与配色。 */
public object MochiListDefaults {
    /** 行的最小高度（默认字号下：正文行高 22 + 上下各 [RowVerticalPadding]） */
    public val RowMinHeight: Dp = 52.dp

    /** 行左右的边距：行首图标、纯文字行的文字、行尾的值和控件都离卡片边这么远 */
    public val RowPadding: Dp = 16.dp

    /** 没有图标的行，文字到卡片左边缘的距离。分组标题也使用它。 */
    public val TextRowPadding: Dp = 16.dp

    /** 带底色图标的边长。 */
    public val LeadingSize: Dp = 28.dp

    /** 带底色图标的圆角半径。 */
    public val LeadingCorner: Dp = 6.25.dp

    /** 带底色图标到文字的距离。 */
    public val LeadingGap: Dp = 15.dp

    /** 单色图标占用的宽度，会随系统字号变化。 */
    public val SymbolWidth: Dp = 24.dp

    /** 单色图标到文字的距离。 */
    public val SymbolGap: Dp = 16.dp

    /** 标题到副标题的距离。 */
    public val SupportingTextGap: Dp = 4.dp

    /** 行内内容上下的留白 */
    public val RowVerticalPadding: Dp = 15.dp

    /** 分组卡片的圆角半径。 */
    public val SectionCorner: Dp = 26.dp

    /** 分组和分组之间的距离（页面级的节奏，大标题页面、演示页、面板内容都用它） */
    public val SectionSpacing: Dp = 28.dp

    /** 分组标题到卡片的距离。 */
    public val HeaderGap: Dp = 10.dp

    /** 卡片到下方说明的距离。 */
    public val FooterGap: Dp = 8.dp

    /** 创建列表的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = MochiDefaults.groupedContainer(),
        content: Color = MochiTheme.colorScheme.onSurface,
        secondary: Color = MochiTheme.colorScheme.onSurfaceVariant,
        divider: Color = LocalMochiControlPalette.current?.listDivider
            ?.takeUnless { it == Color.Unspecified }
            ?: MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        highlight: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.1f),
        accent: Color = MochiTheme.colorScheme.primary,
        destructive: Color = MochiTheme.colorScheme.error,
        chevron: Color = LocalMochiControlPalette.current?.listChevron
            ?.takeUnless { it == Color.Unspecified }
            ?: MochiTheme.colorScheme.onSurface.copy(alpha = 0.3f),
    ): MochiListColors = remember(container, content, secondary, divider, highlight, accent, destructive, chevron) {
        MochiListColors(container, content, secondary, divider, highlight, accent, destructive, chevron)
    }
}

/**
 * 分组卡片内部的高度动画协调上下文。卡片内容始终由卡片自身的 G2 形状统一裁切，
 * 子行已有逐帧高度动画（如滑动删除收起）时通过 [heightAnimations] 通知当前卡片直接跟随，其他卡片不受影响。
 */
@Stable
internal class ListCardClip {
    /** 子行已有逐帧高度动画时，当前卡片直接跟随；其他卡片不受影响。 */
    var heightAnimations by mutableIntStateOf(0)
}

// 卡片内部的布局协作：子行删除时只通知最近的卡片，避免全局关闭其他卡片的高度动画。
internal val LocalListCardClip = staticCompositionLocalOf<ListCardClip?> { null }

// Swipe wrappers and inner rows share grouping/highlight metadata and publish measured insets.
internal val LocalListRowGeometry = staticCompositionLocalOf<ListItemInfo?> { null }

/**
 * 每一项告诉分组：分隔线从哪开始画、自己现在按下高亮到什么程度（按着时上下两条线跟着高亮一起淡出、淡回来，
 * 和 iOS 一样；不是一按就消失、松手淡完才一下出现）
 */
@Stable
internal class ListItemInfo(inset: Dp, var leading: Boolean = false, var end: Dp = 0.dp, val heightScale: (() -> Float)? = null) {
    var inset: Dp by mutableStateOf(inset)

    /** 自带收起动画的行报告未折叠高度，避免分组把收起中的行误当成矮行并补出留白。 */
    var fullHeight: Int = 0

    /** Standard rows include corner safety in every row's own height, not only the shell edges. */
    var ownsVerticalInsets: Boolean = false

    /** 按下高亮的强度 0..1：首次按下时才懒创建 Animatable，静止列表行零 Animatable / MutatorMutex 分配 */
    private var pressAnim: Animatable<Float, AnimationVector1D>? by mutableStateOf(null)

    /** 按压手势写入与旧调用方入口；首次访问时创建 Animatable */
    val press: Animatable<Float, AnimationVector1D>
        get() = pressAnim ?: Animatable(0f).also { pressAnim = it }

    /** 零分配只读高亮值：未按下过的行直接返回 0f，不触发 Animatable 分配 */
    val pressValue: Float
        get() = pressAnim?.value ?: 0f

    var activeKey: Key? = null

    // 行被禁用时，旧手势的淡出也会取消。列表分隔线和下一次按压都不再读旧动画。
    fun clearPress() {
        activeKey = null
        pressAnim = null
    }

    /** 卡片在这一项上方 / 下方额外留的白（首末行离圆角远一点），按下高亮要一起盖住（px） */
    var extraTop by mutableFloatStateOf(0f)
    var extraBottom by mutableFloatStateOf(0f)

    /** 这一项贴着卡片的上 / 下圆角：按下高亮自己按圆角画，不靠卡片裁切（卡片裁切只在左滑等场景兜底） */
    var roundTop by mutableStateOf(false)
    var roundBottom by mutableStateOf(false)

    // The visible option includes shell whitespace. Move its entire content together,
    // never an individual control; read during placement after the card resolves its edges.
    fun contentCenterOffset(): Float = (extraBottom - extraTop) / 2f

    // Natural measured control bounds. The card resolves one horizontal gutter for the group;
    // it never changes any row's vertical control placement.
    var controlBaseEnd: Int = -1
    var controlBudget: Int = 0
    var controlTop: Int = 0
    var controlBottom: Int = 0
    var resolvedControlEnd by mutableIntStateOf(-1)
}

/**
 * 左滑行一次只开一行（iOS）：开始拖一行时，让之前打开的那行收回。
 * 同一时间只有一个页面在交互，所以全局一个就够了。
 */
internal object SwipeRowGroup {
    private var openClose: (() -> Unit)? = null

    /** 现在有几行左滑行是打开的（分组卡片据此决定要不要按圆角裁切，见 ListCardClip） */
    var openCount by mutableIntStateOf(0)

    fun opened(close: () -> Unit) {
        val prev = openClose
        openClose = close
        if (prev != null && prev !== close) prev()
    }

    fun closed(close: () -> Unit) {
        if (openClose === close) openClose = null
    }
}

/**
 * 分组卡片里放自定义内容时，用它说明分隔线从哪开始（默认 16dp）。
 * MochiListRow 自己会设，不用再加。
 */
public fun Modifier.mochiListDivider(inset: Dp): Modifier = layoutId(ListItemInfo(inset))

/**
 * 把相关的设置或信息放进一张圆角卡片，每项一行，中间有分隔线。可以在上方加标题，在下方加说明。
 * 行数很多时用 [mochiListSection]，它只创建屏幕附近的行。
 *
 * 里面通常放 [MochiListRow]，也可以放其他内容，此时用 [mochiListDivider] 设置分隔线从哪里开始。
 *
 * ```kotlin
 * MochiListSection(header = "通知", footer = "关闭后仍会在应用内显示。") {
 *     MochiListRow("横幅", trailing = { MochiSwitch(banner, { banner = it }) })
 *     MochiListRow("提示音", value = "默认", chevron = true, onClick = openSounds)
 * }
 * ```
 *
 * @param header 卡片上方的标题。
 * @param footer 卡片下方的说明。
 * @param animateHeight 内容增减时是否平滑改变高度。内容自己已经有高度动画时传 `false`。
 * @param content 卡片里的行。
 */
@Composable
public fun MochiListSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    colors: MochiListColors = MochiListDefaults.colors(),
    animateHeight: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (header != null) MochiListSectionHeader(header, color = colors.secondary)
        MochiListCard(colors = colors, animateHeight = animateHeight, content = content)
        if (footer != null) MochiListSectionFooter(footer, color = colors.secondary)
    }
}

/**
 * 分组卡片上方的标题。[MochiListSection] 已经自带，只有自己组合卡片时才需要。
 *
 * @param text 标题文字。
 * @param color 文字颜色。
 */
@Composable
public fun MochiListSectionHeader(text: String, modifier: Modifier = Modifier, color: Color = MochiTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        // iOS 26 的分组小标题：和行文字一样大（17）、半粗、次要色
        style = MochiTheme.textStyles.navTitle,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(horizontal = MochiListDefaults.TextRowPadding)
            .padding(bottom = MochiListDefaults.HeaderGap),
    )
}

/**
 * 分组卡片下方的说明。[MochiListSection] 已经自带，只有自己组合卡片时才需要。
 *
 * @param text 说明文字。
 * @param color 文字颜色。
 */
@Composable
public fun MochiListSectionFooter(text: String, modifier: Modifier = Modifier, color: Color = MochiTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        style = MochiTheme.textStyles.footnote,
        color = color,
        modifier = modifier
            .padding(horizontal = MochiListDefaults.TextRowPadding)
            .padding(top = MochiListDefaults.FooterGap),
    )
}

/**
 * 没有标题和说明的分组卡片。需要标题时用 [MochiListSection]。
 *
 * @param showDividers 是否在行之间显示分隔线。
 * @param animateHeight 内容增减时是否平滑改变高度。内容自己已经有高度动画时传 `false`。
 * @param content 卡片里的行。
 */
@Composable
public fun MochiListCard(
    modifier: Modifier = Modifier,
    colors: MochiListColors = MochiListDefaults.colors(),
    showDividers: Boolean = true,
    animateHeight: Boolean = true,
    content: @Composable () -> Unit,
) {
    ListCardImpl(colors, showDividers, animateHeight, ListCardShape, modifier, content = content)
}

private val ListCardShape: Shape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)

/**
 * 卡片的实现。懒加载分组（[mochiListSection]）里每一行是卡片的一段：[topEdge] / [bottomEdge] 只在首段 / 末段留首末白，
 * [link] 非空时在这一段底下画和下一段之间的分隔线（下一段那行按下时一起淡出）。
 */
@Composable
internal fun ListCardImpl(
    colors: MochiListColors,
    showDividers: Boolean,
    animateHeight: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
    topEdge: Boolean = true,
    bottomEdge: Boolean = true,
    staticDividers: Boolean = false,
    link: SectionSegmentLink? = null,
    content: @Composable () -> Unit,
) {
    // 拖动排序时分隔线淡出，不横在浮起的行上；静态卡片在 showDividers 未变更前直接返回常量，零 Animatable / LaunchedEffect 开销
    val dividerHolder = if (staticDividers) null else remember { DividerAlphaHolder(showDividers) }
    val dividerAnim = if (dividerHolder != null && (dividerHolder.anim != null || showDividers != dividerHolder.initial)) {
        dividerHolder.anim ?: Animatable(if (dividerHolder.initial) 1f else 0f).also { dividerHolder.anim = it }
    } else {
        null
    }
    if (dividerAnim != null) {
        LaunchedEffect(showDividers) {
            dividerAnim.animateTo(if (showDividers) 1f else 0f, MochiMotionTokens.lineFade)
        }
    }
    val staticDividerAlpha = if (showDividers) 1f else 0f
    val lines = remember { DividerLines() }
    val divider = colors.divider
    val density = LocalDensity.current
    val cornerPx = with(density) { MochiListDefaults.SectionCorner.toPx() }
    val maxEdgePx = with(density) { MaxEdgeInset.toPx() }
    val padPx = with(density) { MochiListDefaults.RowPadding.toPx() }
    val leadPx = with(density) { MochiListDefaults.LeadingSize.toPx() }
    val needsClip = shape !== RectangleShape || animateHeight
    val clip = if (needsClip) remember { ListCardClip() } else null
    val heightModifier = if (animateHeight && clip != null) {
        val heightSpec = MochiTransition.current.spatial.let { remember(it) { it.forPixels() } }
        Modifier.mochiAnimateHeight(shape, enabled = clip.heightAnimations == 0, animationSpec = heightSpec)
    } else {
        Modifier
    }
    Layout(
        content = {
            if (clip != null) {
                CompositionLocalProvider(LocalListCardClip provides clip, LocalListRowGeometry provides null, content = content)
            } else if (LocalListRowGeometry.current != null) {
                CompositionLocalProvider(LocalListRowGeometry provides null, content = content)
            } else {
                content()
            }
        },
        modifier = modifier
            .fillMaxWidth()
            // 列表卡片内容一律按卡片自身的 G2 形状裁切（懒加载中间矩形分段用轴对齐裁切），从结构上杜绝任何行内或行外按压、选中、左滑绘制溢出圆角
            .then(if (shape === RectangleShape) Modifier.clipToBounds() else Modifier.clip(shape))
            .background(colors.container)
            // 高度用这一层的转场（默认 Settle），和展开箭头等同一次变化的参与者同起同停
            .then(heightModifier)
            // 分隔线画在内容上面：左滑行之类自带不透明底色的行不会把线盖住
            .drawWithContent {
                drawContent()
                val dividerAlpha = dividerAnim?.value ?: staticDividerAlpha
                if (dividerAlpha <= 0f) return@drawWithContent
                val w = 0.5.dp.toPx()
                val isRtl = layoutDirection == LayoutDirection.Rtl
                val items = lines.items
                for (idx in items.indices) {
                    val l = items[idx]
                    val hidden = max(l.above?.pressValue ?: 0f, l.below?.pressValue ?: 0f)
                    if (hidden >= 0.999f) continue
                    val scaleAlpha = min(l.above?.heightScale?.invoke() ?: 1f, l.below?.heightScale?.invoke() ?: 1f).coerceIn(0f, 1f)
                    val a = (1f - hidden) * dividerAlpha * scaleAlpha
                    // 分隔线从文字起点开始，右端到卡片边（iOS；RTL 下左右镜像）
                    val startPx = (l.above?.inset ?: l.inset).toPx()
                    val endPx = (l.above?.end ?: 0.dp).toPx()
                    val left = if (isRtl) endPx else startPx
                    val right = if (isRtl) size.width - startPx else size.width - endPx
                    if (right > left && a > 0.001f) {
                        drawRect(divider, Offset(left, l.y - w / 2f), Size(right - left, w), alpha = a)
                    }
                }
                // 懒加载分组：和下一段之间的线画在这一段底边，起点跟这一段最后一行的文字
                if (link != null && link.hasNext) {
                    val above = lines.last
                    val nextInfo = link.next()
                    val hidden = max(above?.pressValue ?: 0f, nextInfo?.pressValue ?: 0f)
                    val scaleAlpha = min(above?.heightScale?.invoke() ?: 1f, nextInfo?.heightScale?.invoke() ?: 1f).coerceIn(0f, 1f)
                    val a = (1f - hidden) * dividerAlpha * scaleAlpha
                    val startPx = (above?.inset ?: MochiListDefaults.RowPadding).toPx()
                    val endPx = (above?.end ?: 0.dp).toPx()
                    val left = if (isRtl) endPx else startPx
                    val right = if (isRtl) size.width - startPx else size.width - endPx
                    if (a > 0.001f && right > left) {
                        drawRect(divider, Offset(left, size.height - w), Size(right - left, w), alpha = a)
                    }
                }
            },
    ) { measurables, constraints ->
        val n = measurables.size
        val c = constraints.copy(minHeight = 0)
        val width = constraints.maxWidth
        // 懒加载分组中间行单子项零分配快路径：不分配数组 / 列表，不写 clip.infos
        if (n == 1 && clip == null && !topEdge && !bottomEdge) {
            val m0 = measurables[0]
            val p0 = m0.measure(c)
            val info0 = m0.layoutId as? ListItemInfo
            if (info0 == null || info0.controlBaseEnd < 0) {
                if (info0 != null) {
                    info0.extraTop = 0f
                    info0.extraBottom = 0f
                    info0.roundTop = false
                    info0.roundBottom = false
                    info0.resolvedControlEnd = -1
                }
                if (lines.items.isNotEmpty()) lines.items = emptyList()
                lines.last = info0
                link?.publish(info0)
                val height = p0.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                return@Layout layout(width, height) { p0.place(0, 0) }
            }
        }
        val placeables = arrayOfNulls<Placeable>(n)
        var first = -1
        var last = -1
        var activeCount = 0
        var childrenHeight = 0
        var allOwnInsets = true
        var hasControls = false
        for (i in 0 until n) {
            val m = measurables[i]
            val p = m.measure(c)
            placeables[i] = p
            val info = m.layoutId as? ListItemInfo
            if (p.height > 0) {
                if (first < 0) first = i
                last = i
                activeCount++
                childrenHeight += p.height
            }
            if (p.height > 0 || info?.heightScale != null) {
                if (info?.ownsVerticalInsets != true) allOwnInsets = false
            }
            if (info != null && info.controlBaseEnd >= 0) hasControls = true
        }
        val infos = List(n) { measurables[it].layoutId as? ListItemInfo }

        val top: Int
        val bottom: Int
        if (n == 0 || (allOwnInsets && !hasControls)) {
            // 标准行自带完整上下留白且无自定义边缘控件预算：零数组分配快路径
            top = 0
            bottom = 0
            var absentBefore = 1f
            for (i in 0 until n) {
                val info = infos[i]
                val p = placeables[i]!!
                val s = info?.heightScale?.invoke()?.coerceIn(0f, 1f) ?: if (p.height > 0) 1f else 0f
                if (info != null) {
                    info.extraTop = 0f
                    info.extraBottom = 0f
                    info.roundTop = topEdge && s > 0f && absentBefore > 0.001f
                    info.resolvedControlEnd = -1
                }
                absentBefore *= 1f - s
            }
            var absentAfter = 1f
            for (i in n - 1 downTo 0) {
                val info = infos[i]
                val p = placeables[i]!!
                val s = info?.heightScale?.invoke()?.coerceIn(0f, 1f) ?: if (p.height > 0) 1f else 0f
                if (info != null) {
                    info.roundBottom = bottomEdge && s > 0f && absentAfter > 0.001f
                }
                absentAfter *= 1f - s
            }
        } else {
            // A multiline text block has two optical anchors; a centered switch and a leading tile
            // have different corner centers. Read actual child guides, including through swipe wrappers.
            fun edge(i: Int, isBottom: Boolean): Int {
                val info = infos[i]
                if (info?.ownsVerticalInsets == true) return 0
                val p = placeables[i]!!
                val h = if (info?.heightScale != null) info.fullHeight else p.height
                val anchor = p[if (isBottom) ConcentricBottom else ConcentricTop]
                if (anchor != AlignmentLine.Unspecified) {
                    val distance = if (isBottom) h - anchor else anchor
                    return ceil((cornerPx - distance).coerceAtLeast(0f)).toInt()
                }
                // Arbitrary custom content keeps the legacy fallback; standard rows publish guides.
                val fallback = if (info?.leading == true) padPx - (h - leadPx) / 2f else cornerPx - h / 2f
                return fallback.coerceIn(0f, maxEdgePx).roundToInt()
            }
            val scales = List(n) { i ->
                infos[i]?.heightScale?.invoke()?.coerceIn(0f, 1f) ?: if (placeables[i]!!.height > 0) 1f else 0f
            }
            val topEdges = List(n) { edge(it, false) }
            val bottomEdges = List(n) { edge(it, true) }
            val (naturalTop, naturalBottom) = listCardEdgeInsets(topEdges, scales, bottomEdges)
            var controlEnd = -1
            var topGap = 0
            var bottomGap = 0
            var topControlWeight = 0f
            var bottomControlWeight = 0f
            if (hasControls) {
                var maxBaseEnd = 0
                var minBudget = Int.MAX_VALUE
                val topControlGaps = List(n) { i ->
                    val info = infos[i]
                    if (info != null && info.controlBaseEnd >= 0) {
                        maxBaseEnd = max(maxBaseEnd, info.controlBaseEnd)
                        minBudget = min(minBudget, info.controlBudget)
                        naturalTop + info.controlTop
                    } else {
                        0
                    }
                }
                val bottomControlGaps = List(n) { i ->
                    val info = infos[i]
                    if (info != null && info.controlBaseEnd >= 0) {
                        val h = if (info.heightScale != null) info.fullHeight else placeables[i]!!.height
                        naturalBottom + h - info.controlBottom
                    } else {
                        0
                    }
                }
                val gaps = listCardEdgeInsets(topControlGaps, scales, bottomControlGaps)
                topGap = gaps.first
                bottomGap = gaps.second
                var absentBefore = 1f
                for (i in 0 until n) {
                    val info = infos[i]
                    if (info != null && info.controlBaseEnd >= 0) topControlWeight += scales[i] * absentBefore
                    absentBefore *= 1f - scales[i]
                }
                var absentAfter = 1f
                for (i in n - 1 downTo 0) {
                    val info = infos[i]
                    if (info != null && info.controlBaseEnd >= 0) bottomControlWeight += scales[i] * absentAfter
                    absentAfter *= 1f - scales[i]
                }
                controlEnd = max(max(topGap, bottomGap), maxBaseEnd).coerceAtMost(minBudget)
            }
            // Keep all rows on their own centerline. Match boundary whitespace by extending the
            // shell and resolving one shared end gutter, instead of moving first/last controls.
            top = if (!topEdge || infos.getOrNull(first)?.ownsVerticalInsets == true) {
                0
            } else {
                naturalTop + (controlEnd * topControlWeight - topGap).coerceAtLeast(0f).roundToInt()
            }
            bottom = if (!bottomEdge || infos.getOrNull(last)?.ownsVerticalInsets == true) {
                0
            } else {
                naturalBottom + (controlEnd * bottomControlWeight - bottomGap).coerceAtLeast(0f).roundToInt()
            }
            var absentBefore = 1f
            for (i in 0 until n) {
                val info = infos[i]
                val s = scales[i]
                if (info != null) {
                    info.extraTop = if (info.ownsVerticalInsets || s <= 0f) 0f else top * absentBefore
                    info.roundTop = topEdge && s > 0f && absentBefore > 0.001f
                    info.resolvedControlEnd = if (info.controlBaseEnd >= 0) controlEnd else -1
                }
                absentBefore *= 1f - s
            }
            var absentAfter = 1f
            for (i in n - 1 downTo 0) {
                val info = infos[i]
                val s = scales[i]
                if (info != null) {
                    info.extraBottom = if (info.ownsVerticalInsets || s <= 0f) 0f else bottom * absentAfter
                    info.roundBottom = bottomEdge && s > 0f && absentAfter > 0.001f
                }
                absentAfter *= 1f - s
            }
        }
        val height = (childrenHeight + top + bottom).coerceIn(constraints.minHeight, constraints.maxHeight)
        if (activeCount <= 1) {
            if (lines.items.isNotEmpty()) lines.items = emptyList()
        } else {
            val list = ArrayList<DividerLine>(activeCount - 1)
            var y = top
            var prev = -1
            for (i in 0 until n) {
                val p = placeables[i]!!
                if (p.height > 0) {
                    if (prev >= 0) {
                        val above = infos[prev]
                        list += DividerLine(y.toFloat(), above?.inset ?: MochiListDefaults.RowPadding, above, infos[i])
                    }
                    prev = i
                }
                y += p.height
            }
            if (list != lines.items) lines.items = list
        }
        lines.last = infos.getOrNull(last) ?: infos.lastOrNull()
        link?.publish(infos.getOrNull(first) ?: infos.firstOrNull())
        layout(width, height) {
            var at = top
            for (i in 0 until n) {
                val p = placeables[i]!!
                p.place(0, at)
                at += p.height
            }
        }
    }
}

@Stable
private class DividerAlphaHolder(val initial: Boolean) {
    var anim: Animatable<Float, AnimationVector1D>? = null
}

private data class DividerLine(val y: Float, val inset: Dp, val above: ListItemInfo?, val below: ListItemInfo?)

@Stable
private class DividerLines {
    var items by mutableStateOf(emptyList<DividerLine>())

    /** 最后一行（懒加载分组画段间分隔线用） */
    var last: ListItemInfo? = null
}

/** 文字到行尾（iOS 内容和附件之间 16） */
internal val MainToTailGap = 16.dp

/** 卡片给首末行多留的白最多多少 */
private val MaxEdgeInset = 8.dp
