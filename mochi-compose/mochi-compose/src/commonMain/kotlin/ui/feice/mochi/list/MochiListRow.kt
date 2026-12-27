// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.LocalMochiHostControls
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.parts.LocalDisabledAlphaApplied
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.basic.platform.compactPlatformTextStyle
import ui.feice.mochi.shape.ConcentricTop
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.shape.mochiConcentricPoint
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalMochiSymbolWeight
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiIcon
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.rememberCapBand

/**
 * 列表里的一行，放在 `MochiListSection` 里使用。可以显示图标、标题、说明和行尾的值或控件。
 *
 * 标题只显示一行，放不下时省略；[subtitle] 最多两行。简短的数量或状态放 [value]，需要补充说明时才用 [subtitle]。
 * 行尾放开关时，把 [ui.feice.mochi.basic.MochiSwitch] 传给 [trailing]。纯文字的操作行用 [MochiListButton]。
 *
 * ```kotlin
 * MochiListSection {
 *     MochiListRow(
 *         title = "语言",
 *         value = "简体中文",
 *         chevron = true,
 *         onClick = { openLanguage() },
 *     )
 * }
 * ```
 *
 * @param title 主标题。
 * @param onClick 点击整行时调用。传 `null` 时这一行不可点击。
 * @param subtitle 标题下方的补充说明。
 * @param value 行尾的灰色文字，例如当前选项。
 * @param leading 行首的图标，外观由 [leadingStyle] 决定。
 * @param trailing 行尾的自定义内容，例如开关或按钮。
 * @param chevron 是否在行尾显示「›」，表示点击后进入下一页。
 * @param checked 是否在行尾显示对勾，用于单选列表。
 * @param loading 是否在行尾显示转圈，表示这一行正在加载。
 * @param destructive 标题是否使用警示色，用于退出登录、删除等操作。
 * @param titleTrailing 紧跟在标题后面的小标记，例如「新」。
 * @param status 副标题右侧的状态标签。没有副标题时显示在标题下方。
 * @param leadingStyle [leading] 的显示方式：单色符号，或带彩色底块的图标。
 * @param leadingSize 图标底块的边长，只在 [leadingStyle] 为 [MochiListLeadingStyle.Tile] 时有效。
 * @param selected 整行作为单选项时是否选中，供读屏使用，不会显示对勾。需要对勾时用 [checked]。
 * @param toggleableState 整行作为复选项时的状态，供读屏使用。
 * @param role 读屏如何描述这一行。传 `null` 时，设置了 [toggleableState] 视为复选框，否则视为按钮。
 */
@Composable
public fun MochiListRow(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    subtitle: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    checked: Boolean = false,
    loading: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
    colors: MochiListColors = MochiListDefaults.colors(),
    titleTrailing: (@Composable () -> Unit)? = null,
    status: (@Composable () -> Unit)? = null,
    leadingStyle: MochiListLeadingStyle = MochiListLeadingStyle.Symbol,
    leadingSize: Dp = MochiListDefaults.LeadingSize,
    selected: Boolean? = null,
    toggleableState: ToggleableState? = null,
    role: Role? = null,
) {
    ListRowImpl(
        title = title,
        modifier = modifier,
        onClick = onClick,
        subtitle = subtitle,
        value = value,
        leading = leading,
        trailing = trailing,
        chevron = chevron,
        checked = checked,
        loading = loading,
        enabled = enabled,
        destructive = destructive,
        colors = colors,
        titleTrailing = titleTrailing,
        status = status,
        leadingStyle = leadingStyle,
        leadingSize = leadingSize,
        selected = selected,
        toggleableState = toggleableState,
        role = role,
    )
}

/**
 * 列表里的一行，不含单选和复选的读屏状态。行尾有单选按钮或复选框时，使用带 `selected`、`toggleableState` 参数的重载。
 *
 * @param title 主标题，只显示一行。
 * @param onClick 点击整行时调用。传 `null` 时这一行不可点击。
 * @param subtitle 标题下方的补充说明，最多两行。
 * @param value 行尾的灰色文字，例如当前选项。
 * @param leading 行首的图标，外观由 [leadingStyle] 决定。
 * @param trailing 行尾的自定义内容，例如开关或按钮。
 * @param chevron 是否在行尾显示「›」，表示点击后进入下一页。
 * @param checked 是否在行尾显示对勾，用于单选列表。
 * @param loading 是否在行尾显示转圈，表示这一行正在加载。
 * @param destructive 标题是否使用警示色，用于退出登录、删除等操作。
 * @param titleTrailing 紧跟在标题后面的小标记，例如「新」。
 * @param status 副标题右侧的状态标签。没有副标题时显示在标题下方。
 * @param leadingStyle [leading] 的显示方式：单色符号，或带彩色底块的图标。
 * @param leadingSize 图标底块的边长，只在 [leadingStyle] 为 [MochiListLeadingStyle.Tile] 时有效。
 */
@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiListRow(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    subtitle: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    checked: Boolean = false,
    loading: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
    colors: MochiListColors = MochiListDefaults.colors(),
    titleTrailing: (@Composable () -> Unit)? = null,
    status: (@Composable () -> Unit)? = null,
    leadingStyle: MochiListLeadingStyle = MochiListLeadingStyle.Symbol,
    leadingSize: Dp = MochiListDefaults.LeadingSize,
) {
    MochiListRow(
        title = title,
        modifier = modifier,
        onClick = onClick,
        subtitle = subtitle,
        value = value,
        leading = leading,
        trailing = trailing,
        chevron = chevron,
        checked = checked,
        loading = loading,
        enabled = enabled,
        destructive = destructive,
        colors = colors,
        titleTrailing = titleTrailing,
        status = status,
        leadingStyle = leadingStyle,
        leadingSize = leadingSize,
        selected = null,
        toggleableState = null,
        role = null,
    )
}

/**
 * [MochiListRow] 的实现。[prefix] 是行首最前面的一段（编辑模式的勾选圈，[MochiSelectableRow] 用）：
 * 它属于这一行，按下高亮、点击区域、分隔线起点都把它算进去；[prefixWidth] 是它展开后的宽度（算分隔线起点用）。
 */
@Composable
internal fun ListRowImpl(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    subtitle: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    checked: Boolean = false,
    loading: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
    colors: MochiListColors = MochiListDefaults.colors(),
    titleTrailing: (@Composable () -> Unit)? = null,
    status: (@Composable () -> Unit)? = null,
    leadingStyle: MochiListLeadingStyle = MochiListLeadingStyle.Symbol,
    leadingSize: Dp = MochiListDefaults.LeadingSize,
    prefixWidth: Dp = 0.dp,
    prefix: (@Composable () -> Unit)? = null,
    playTapHaptic: Boolean = true,
    selected: Boolean? = null,
    toggleableState: ToggleableState? = null,
    role: Role? = null,
) {
    val density = LocalDensity.current
    val body = MochiTheme.textStyles.body
    // 符号图标的位置跟着字号缩放（iOS 用 UIFontMetrics 缩放 24 宽，高取正文行高）
    val symbol = leading != null && leadingStyle == MochiListLeadingStyle.Symbol
    val symbolWidth = with(density) { MochiListDefaults.SymbolWidth.value.sp.toDp() }
    val symbolHeight = with(density) { body.lineHeight.takeIf { it.isSp }?.toDp() ?: MochiListDefaults.SymbolWidth }
    val leadWidth = when {
        leading == null -> 0.dp
        symbol -> symbolWidth + MochiListDefaults.SymbolGap
        else -> leadingSize + MochiListDefaults.LeadingGap
    }
    // 分隔线从文字起点开始，右端到卡片边
    val inset = prefixWidth + MochiListDefaults.RowPadding + leadWidth
    val ownInfo = remember { ListItemInfo(inset, leading != null) }
    val sectionInfo = LocalListRowGeometry.current
    val inSection = LocalListCardClip.current != null || sectionInfo != null
    val info = sectionInfo ?: ownInfo
    info.inset = inset
    info.leading = leading != null
    val host = LocalMochiHostControls.current != null
    val previewOnly = LocalMochiPreviewOnly.current
    val clickable = onClick != null && enabled && !previewOnly
    val scope = if (clickable && !host) rememberCoroutineScope() else null
    val handleTap by rememberUpdatedState {
        onClick?.invoke()
    }
    val alpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
    val capHeight = if (chevron) rememberCapBand(body).capHeight else 0f
    val hasSupporting = subtitle != null || status != null
    val titleStyle = if (hasSupporting) remember(body) { body.listSupportingStyle() } else body
    val subhead = MochiTheme.textStyles.subhead
    val supportingStyle = if (hasSupporting) remember(subhead) { subhead.listSupportingStyle() } else subhead
    val inlineValue = value != null && hasSupporting
    val hasGlyph = loading || checked || chevron
    val glyphModifier = if (hasGlyph) Modifier.mochiConcentricPoint() else Modifier
    // 最小高度 = 正文行高 + 上下留白（字号变大时一起变高）
    val minHeight = maxOf(if (host) 56.dp else MochiListDefaults.RowMinHeight, symbolHeight + MochiListDefaults.RowVerticalPadding * 2)
    // 展开行里的子行：跟着展开 / 收起淡入淡出（见 MochiListDisclosure）
    val disclosureFade = LocalListDisclosureFade.current
    val titleColor = (if (destructive) colors.destructive else colors.content).copy(alpha = alpha)
    Layout(
        modifier = modifier
            .layoutId(info)
            .fillMaxWidth()
            .then(if (disclosureFade != null) Modifier.graphicsLayer { this.alpha = disclosureFade() } else Modifier)
            .then(if (clickable && !host) Modifier.drawRowHighlight(info, colors.highlight) else Modifier)
            .rowTapAndSemantics(
                host = host,
                clickable = clickable,
                enabled = enabled,
                checked = checked,
                selected = selected,
                toggleableState = toggleableState,
                role = role,
                inSection = inSection,
                scope = scope,
                info = info,
                onTap = { handleTap() },
            ),
        content = {
            Row(Modifier.layoutId(ListRowSlot.Main), verticalAlignment = Alignment.CenterVertically) {
                prefix?.invoke()
                if (leading != null) {
                    if (symbol) {
                        // 符号图标：强调色，描边粗细跟标题字重（iOS 的符号按旁边文字的字体取字重）
                        Box(
                            Modifier
                                .size(symbolWidth, symbolHeight)
                                .disabledAlpha(alpha),
                            contentAlignment = Alignment.Center,
                        ) {
                            CompositionLocalProvider(
                                LocalContentColor provides colors.accent,
                                LocalMochiSymbolWeight provides (titleStyle.fontWeight ?: FontWeight.Normal),
                            ) { leading() }
                        }
                        Spacer(Modifier.width(MochiListDefaults.SymbolGap))
                    } else {
                        // 禁用时图标块和文字一起变淡（iOS）
                        Box(
                            Modifier
                                .size(leadingSize)
                                .disabledAlpha(alpha),
                            contentAlignment = Alignment.Center,
                        ) { leading() }
                        Spacer(Modifier.width(MochiListDefaults.LeadingGap))
                    }
                }
                if (!hasSupporting && titleTrailing == null) {
                    // 单行纯标题快路径：省去 Column + 双层 Row 3 个布局节点，测量约束与基线完全等价
                    ListText(
                        title,
                        style = titleStyle,
                        color = titleColor,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                } else {
                    // 右侧文字和标题共用基线；有副标题或状态时，值缩小并放进标题行
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LocalMochiListSupportingTextGap.current)) {
                        if (titleTrailing == null && !inlineValue) {
                            ListText(
                                title,
                                style = titleStyle,
                                color = titleColor,
                                maxLines = 1,
                            )
                        } else {
                            Row {
                                Row(
                                    Modifier.weight(1f).alignByBaseline(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ListText(
                                        title,
                                        style = titleStyle,
                                        color = titleColor,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (titleTrailing != null) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(Modifier.disabledAlpha(alpha)) {
                                            if (LocalContentColor.current == colors.content) {
                                                titleTrailing()
                                            } else {
                                                CompositionLocalProvider(LocalContentColor provides colors.content) { titleTrailing() }
                                            }
                                        }
                                    }
                                }
                                if (inlineValue) {
                                    // 值换掉时模糊替换（全局规范：内容变化不瞬切）
                                    ListBlurText(
                                        value,
                                        style = supportingStyle,
                                        color = colors.secondary.copy(alpha = alpha),
                                        modifier = Modifier
                                            .padding(start = 8.dp)
                                            .alignByBaseline(),
                                    )
                                }
                            }
                        }
                        if (subtitle != null || status != null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                                if (subtitle != null) {
                                    ListText(
                                        subtitle,
                                        modifier = Modifier.weight(1f),
                                        style = supportingStyle,
                                        color = colors.secondary.copy(alpha = alpha),
                                        maxLines = 2,
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                if (status != null) {
                                    Box(Modifier.padding(start = 8.dp).disabledAlpha(alpha)) {
                                        if (LocalContentColor.current == colors.content) {
                                            status()
                                        } else {
                                            CompositionLocalProvider(LocalContentColor provides colors.content) { status() }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (value != null && !inlineValue) {
                ListBlurText(
                    value,
                    style = body,
                    color = colors.secondary.copy(alpha = alpha),
                    modifier = Modifier.layoutId(ListRowSlot.Value).widthIn(max = 168.dp),
                )
            }
            if (loading) {
                MochiActivityIndicator(glyphModifier.layoutId(ListRowSlot.Indicator), color = colors.secondary)
            }
            if (trailing != null) {
                Box(Modifier.layoutId(ListRowSlot.Control).disabledAlpha(alpha)) {
                    CompositionLocalProvider(
                        LocalContentColor provides colors.content,
                        LocalDisabledAlphaApplied provides (!enabled || LocalDisabledAlphaApplied.current),
                        content = trailing,
                    )
                }
            }
            if (checked) {
                MochiGlyphs.Check(colors.accent.copy(alpha = alpha), glyphModifier.layoutId(ListRowSlot.Check))
            }
            if (chevron) {
                ChevronGlyph(
                    colors.chevron.copy(alpha = colors.chevron.alpha * alpha),
                    capHeight,
                    glyphModifier.layoutId(ListRowSlot.Chevron),
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val tailCount = measurables.size - 1
        var tailP0: Placeable? = null
        var tailP1: Placeable? = null
        var tailS0: ListRowSlot? = null
        var tailS1: ListRowSlot? = null
        val extraTailPlaceables = if (tailCount > 2) arrayOfNulls<Placeable>(tailCount) else null
        val extraTailSlots = if (tailCount > 2) arrayOfNulls<ListRowSlot>(tailCount) else null
        // 每一行都自己带上下留白，卡片不给首末行另外加；分隔线跟文字起点，右端到卡片边
        info.ownsVerticalInsets = true
        info.controlBaseEnd = -1
        info.end = 0.dp
        val start = MochiListDefaults.RowPadding.roundToPx()
        val end = MochiListDefaults.RowPadding.roundToPx()
        val gap = TailGap.roundToPx()
        var tailWidth = if (tailCount > 1) gap * (tailCount - 1) else 0
        var tallestTail = 0
        for (i in 0 until tailCount) {
            val m = measurables[i + 1]
            val p = m.measure(loose)
            val slot = m.layoutId as ListRowSlot
            if (extraTailPlaceables != null) {
                extraTailPlaceables[i] = p
                extraTailSlots!![i] = slot
            } else if (i == 0) {
                tailP0 = p
                tailS0 = slot
            } else {
                tailP1 = p
                tailS1 = slot
            }
            tailWidth += p.width
            if (p.height > tallestTail) tallestTail = p.height
        }
        val mainGap = if (tailCount == 0) 0 else MainToTailGap.roundToPx()
        val available = (width - start - end - tailWidth - mainGap).coerceAtLeast(0)
        val main = measurables[0].measure(loose.copy(minWidth = available, maxWidth = available))
        val vertical = MochiListDefaults.RowVerticalPadding.roundToPx()
        val height = constraints.constrainHeight(maxOf(minHeight.roundToPx(), main.height + vertical * 2, tallestTail + vertical))
        val mainY = (height - main.height) / 2f

        layout(width, height) {
            val contentY = info.contentCenterOffset()
            main.placeRelative(start, (mainY + contentY).roundToInt())
            if (tailCount > 0) {
                // 基线 / 墨迹中心这些对齐线只在摆放时读，测量时不读：懒加载列表预取时只测量不摆放，
                // 这时读一个有子节点的 placeable 的对齐线会把还没挂上的子树提前摆放，Compose 1.10+ 会崩（LayoutNode not found in RectList）
                val baseline = main[FirstBaseline].takeIf { it != AlignmentLine.Unspecified }?.let { mainY + it }
                var x = width - end - tailWidth
                for (i in 0 until tailCount) {
                    val p = when {
                        extraTailPlaceables != null -> extraTailPlaceables[i]!!
                        i == 0 -> tailP0!!
                        else -> tailP1!!
                    }
                    val slot = when {
                        extraTailSlots != null -> extraTailSlots[i]!!
                        i == 0 -> tailS0!!
                        else -> tailS1!!
                    }
                    val centered = (height - p.height) / 2f
                    // 值和标题共用基线；导航 / 选中 / 加载这些符号按墨迹中心在整行居中
                    val y = when (slot) {
                        ListRowSlot.Value -> {
                            val valueBaseline = p[FirstBaseline]
                            if (baseline != null && valueBaseline != AlignmentLine.Unspecified) baseline - valueBaseline else centered
                        }

                        ListRowSlot.Indicator, ListRowSlot.Check, ListRowSlot.Chevron -> {
                            val inkCenter = p[ConcentricTop]
                            if (inkCenter != AlignmentLine.Unspecified) height / 2f - inkCenter else centered
                        }

                        else -> centered
                    }
                    p.placeRelative(x.coerceAtLeast(0), (y + contentY).roundToInt())
                    x += p.width + gap
                }
            }
        }
    }
}

/**
 * 只有文字的操作行，例如「添加指纹…」或「退出登录」。点击后直接执行操作，不进入下一页。
 * 需要图标、说明或行尾内容时用 [MochiListRow]。
 *
 * @param text 操作名称，用「动词 + 宾语」写清楚。
 * @param onClick 点击整行时调用。
 * @param destructive 是否使用警示色，用于不可撤销或影响较大的操作。
 * @param centered 文字是否居中。单独成组的「退出登录」适合居中，和其他行放在一起时保持靠左。
 */
@Composable
public fun MochiListButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    centered: Boolean = false,
    colors: MochiListColors = MochiListDefaults.colors(),
) {
    val density = LocalDensity.current
    val body = MochiTheme.textStyles.body
    val symbolHeight = with(density) { body.lineHeight.takeIf { it.isSp }?.toDp() ?: MochiListDefaults.SymbolWidth }
    val minHeight = maxOf(MochiListDefaults.RowMinHeight, symbolHeight + MochiListDefaults.RowVerticalPadding * 2)
    val ownInfo = remember { ListItemInfo(MochiListDefaults.TextRowPadding) }
    val sectionInfo = LocalListRowGeometry.current
    val inSection = LocalListCardClip.current != null || sectionInfo != null
    val info = sectionInfo ?: ownInfo
    info.inset = MochiListDefaults.TextRowPadding
    info.leading = false
    info.ownsVerticalInsets = true
    val host = LocalMochiHostControls.current != null
    val previewOnly = LocalMochiPreviewOnly.current
    val clickable = !previewOnly
    val scope = if (!clickable || host) null else rememberCoroutineScope()
    val handleTap by rememberUpdatedState {
        onClick()
    }
    val disclosureFade = LocalListDisclosureFade.current
    val textStyle = if (centered) remember(body) { body.copy(textAlign = TextAlign.Center) } else body
    Box(
        modifier = modifier
            .layoutId(info)
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .then(if (disclosureFade != null) Modifier.graphicsLayer { this.alpha = disclosureFade() } else Modifier)
            .then(if (host || !clickable) Modifier else Modifier.drawRowHighlight(info, colors.highlight))
            .rowTapAndSemantics(
                host = host,
                clickable = clickable,
                enabled = true,
                checked = false,
                selected = null,
                toggleableState = null,
                role = null,
                inSection = inSection,
                scope = scope,
                info = info,
                onTap = { handleTap() },
            )
            .padding(horizontal = MochiListDefaults.TextRowPadding, vertical = MochiListDefaults.RowVerticalPadding),
        contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
    ) {
        Text(
            text,
            style = textStyle,
            color = if (destructive) colors.destructive else colors.accent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                val offset = info.contentCenterOffset().roundToInt()
                layout(p.width, p.height) { p.place(0, offset) }
            },
        )
    }
}

private fun Modifier.disabledAlpha(alpha: Float): Modifier = if (alpha < 1f) graphicsLayer { this.alpha = alpha } else this

private fun Modifier.drawRowHighlight(info: ListItemInfo, highlightColor: Color): Modifier = drawWithCache {
    val r = MochiListDefaults.SectionCorner
    var cachedTop = false
    var cachedBottom = false
    var cachedW = -1f
    var cachedH = -1f
    var cachedOutline: Outline? = null
    onDrawBehind {
        val a = info.pressValue
        if (a > 0f) {
            val h = size.height + info.extraTop + info.extraBottom
            if (info.roundTop || info.roundBottom) {
                // 首末行的高亮按卡片圆角画：不依赖卡片的按需裁切，任何情况下都不会露出直角
                if (cachedOutline == null ||
                    cachedTop != info.roundTop ||
                    cachedBottom != info.roundBottom ||
                    cachedW != size.width ||
                    cachedH != h
                ) {
                    cachedTop = info.roundTop
                    cachedBottom = info.roundBottom
                    cachedW = size.width
                    cachedH = h
                    val t = if (cachedTop) r else 0.dp
                    val b = if (cachedBottom) r else 0.dp
                    cachedOutline = ContinuousRoundedRectangle(t, t, b, b, MochiContinuity)
                        .createOutline(Size(size.width, h), layoutDirection, this)
                }
                translate(0f, -info.extraTop) { drawOutline(cachedOutline, highlightColor, alpha = a) }
            } else {
                drawRect(highlightColor, Offset(0f, -info.extraTop), Size(size.width, h), alpha = a)
            }
        }
    }
}

private fun Modifier.rowFocusRing(info: ListItemInfo, inSection: Boolean): Modifier = mochiFocusRing { strokePx, insetPx ->
    val delta = insetPx + strokePx / 2f
    val totalH = size.height + info.extraTop + info.extraBottom
    val innerW = (size.width - 2f * delta).coerceAtLeast(0f)
    val innerH = (totalH - 2f * delta).coerceAtLeast(0f)
    if (innerW <= 0f || innerH <= 0f) return@mochiFocusRing null
    val outerTop = when {
        !inSection -> 12.dp.toPx()
        info.roundTop -> MochiListDefaults.SectionCorner.toPx()
        else -> 0f
    }
    val outerBottom = when {
        !inSection -> 12.dp.toPx()
        info.roundBottom -> MochiListDefaults.SectionCorner.toPx()
        else -> 0f
    }
    val topR = if (outerTop > 0f) (outerTop - delta).coerceAtLeast(2.dp.toPx()) else 0f
    val bottomR = if (outerBottom > 0f) (outerBottom - delta).coerceAtLeast(2.dp.toPx()) else 0f
    val outline = MochiContinuity.createRoundedRectangleOutline(
        Size(innerW, innerH),
        topLeft = topR,
        topRight = topR,
        bottomRight = bottomR,
        bottomLeft = bottomR,
    )
    Offset(delta, -info.extraTop + delta) to outline
}

private fun Modifier.rowTapAndSemantics(
    host: Boolean,
    clickable: Boolean,
    enabled: Boolean,
    checked: Boolean,
    selected: Boolean?,
    toggleableState: ToggleableState?,
    role: Role?,
    inSection: Boolean,
    scope: CoroutineScope?,
    info: ListItemInfo,
    onTap: () -> Unit,
): Modifier {
    val effectiveRole = role ?: if (toggleableState != null) Role.Checkbox else Role.Button
    val explicitSemantics = role != null || selected != null || toggleableState != null || checked
    return if (host && clickable) {
        rowFocusRing(info, inSection)
            .clickable(interactionSource = null, indication = null, role = effectiveRole, onClick = onTap)
            .semantics {
                when {
                    toggleableState != null -> this.toggleableState = toggleableState
                    selected != null -> this.selected = selected
                    checked -> this.selected = true
                }
            }
    } else if (clickable && scope != null) {
        pointerHoverIcon(PointerIcon.Hand)
            .rowFocusRing(info, inSection)
            .pointerInput(info) {
                try {
                    detectTapGestures(
                        onPress = {
                            val highlight = info.press
                            // 等滚动手势有机会接管，避免划过列表时闪一下。
                            val lit = scope.launch {
                                delay(HighlightDelayMillis)
                                highlight.snapTo(1f)
                            }
                            val released = try {
                                tryAwaitRelease()
                            } finally {
                                lit.cancel()
                            }
                            if (released) highlight.snapTo(1f)
                            scope.launch {
                                highlight.animateTo(0f, MochiMotionTokens.highlightFade(released))
                            }
                        },
                        onTap = { onTap() },
                    )
                } finally {
                    info.clearPress()
                }
            }
            .onFocusChanged { state ->
                if (!state.isFocused && info.activeKey != null) {
                    info.activeKey = null
                    scope.launch {
                        info.press.animateTo(0f, MochiMotionTokens.highlightFade(released = false))
                    }
                }
            }
            .onKeyEvent { event ->
                val k = event.key
                val isActivation = k == Key.Enter || k == Key.NumPadEnter || k == Key.Spacebar || k == Key.DirectionCenter
                if (!isActivation || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
                    return@onKeyEvent false
                }
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (info.activeKey == null) {
                            info.activeKey = k
                            scope.launch { info.press.snapTo(1f) }
                        }
                        true
                    }

                    KeyEventType.KeyUp -> {
                        if (info.activeKey == k) {
                            info.activeKey = null
                            scope.launch {
                                info.press.animateTo(0f, MochiMotionTokens.highlightFade(released = true))
                            }
                            onTap()
                            true
                        } else {
                            false
                        }
                    }

                    else -> false
                }
            }
            .semantics(mergeDescendants = true) {
                this.role = effectiveRole
                when {
                    toggleableState != null -> this.toggleableState = toggleableState
                    selected != null -> this.selected = selected
                    checked -> this.selected = true
                }
                onClick {
                    onTap()
                    true
                }
            }
            .focusable()
    } else {
        semantics(mergeDescendants = true) {
            if (explicitSemantics) {
                this.role = effectiveRole
                when {
                    toggleableState != null -> this.toggleableState = toggleableState
                    selected != null -> this.selected = selected
                    checked -> this.selected = true
                }
            }
            if (!enabled) disabled()
        }
    }
}

@Composable
private fun ChevronGlyph(color: Color, capHeight: Float, modifier: Modifier = Modifier) {
    val h = with(LocalDensity.current) { capHeight.toDp() }
    // 行尾右折角 › ：保持大写字母高度与 0.6 倍宽槽位，线宽对齐 Lucide 1.65dp 圆角描边
    MochiIcon("list.chevron", modifier.size(width = h * 0.6f, height = h), tint = color) { slot ->
        Spacer(
            slot.drawWithCache {
                val w = 1.65.dp.toPx()
                val p = Path().apply {
                    if (layoutDirection == LayoutDirection.Rtl) {
                        moveTo(size.width - w / 2f, w / 2f)
                        lineTo(w / 2f, size.height / 2f)
                        lineTo(size.width - w / 2f, size.height - w / 2f)
                    } else {
                        moveTo(w / 2f, w / 2f)
                        lineTo(size.width - w / 2f, size.height / 2f)
                        lineTo(w / 2f, size.height - w / 2f)
                    }
                }
                val stroke = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    drawPath(p, color, style = stroke)
                }
            },
        )
    }
}

private enum class ListRowSlot { Main, Value, Indicator, Control, Check, Chevron }

/** 行尾几样东西之间（值和 ›） */
private val TailGap = 8.dp

// Trim only the line-height leading at block edges, not font ink or wrapped-line spacing.
// Keeping the theme's font and size avoids solving compact spacing by shrinking readable text.
private fun TextStyle.listSupportingStyle(): TextStyle = copy(
    platformStyle = compactPlatformTextStyle,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)

private const val HighlightDelayMillis = 70L
