// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 包内部传递，不对外公开

package ui.feice.mochi.list

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.MochiTransition
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiCheckCircle
import ui.feice.mochi.basic.MochiCheckboxColors
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.opaqueButtonColor
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 带彩色底的方形图标，放在列表行首，适合设置首页这类需要靠颜色区分的顶层目录。
 * 行需要同时设置 `leadingStyle = MochiListLeadingStyle.Tile`。普通列表直接把单色图标传给 [MochiListRow] 即可。
 *
 * @param containerColor 底色。
 * @param contentColor 图标颜色。
 * @param size 边长。
 * @param cornerRadius 圆角半径。
 * @param content 图标。
 */
@Composable
public fun MochiListIconTile(
    containerColor: Color,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White,
    size: Dp = MochiListDefaults.LeadingSize,
    cornerRadius: Dp = size * 0.2237f,
    content: @Composable () -> Unit,
) {
    val shape = remember(cornerRadius) { MochiRoundedRectangle(cornerRadius) }
    Box(
        modifier = modifier
            .size(size)
            .background(containerColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor, content = content)
    }
}

/**
 * 点击后在下方展开更多行的列表行，适合收起不常用的选项。放在 [MochiListSection] 或 [MochiListCard] 里。
 * 内容较多时，更适合打开新页面。
 *
 * @param title 标题。
 * @param expanded 是否展开，由调用方保存。
 * @param onExpandedChange 点击时调用，把新值写回 [expanded]。
 * @param subtitle 标题下方的说明。
 * @param value 行尾的文字，例如当前设置。
 * @param leading 行首图标。
 * @param leadingStyle 行首图标的样式。
 * @param leadingSize 行首图标的大小，用于带底色的样式。
 * @param content 展开后显示的行。
 */
@Composable
public fun MochiListDisclosure(
    title: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    colors: MochiListColors = MochiListDefaults.colors(),
    leadingStyle: MochiListLeadingStyle = MochiListLeadingStyle.Symbol,
    leadingSize: Dp = MochiListDefaults.LeadingSize,
    content: @Composable () -> Unit,
) {
    val reduce = mochiReduceMotion()
    val transition = MochiTransition.current
    val collapsedAngle = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 180f else 0f
    val angleState = animateFloatAsState(
        if (expanded) 90f else collapsedAngle,
        if (reduce) snap() else transition.spatial,
        label = "disclosure",
    )
    val currentExpanded by rememberUpdatedState(expanded)
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    // tracker[0]: 上次同步的 expanded (0/1)；tracker[1]: 待生效的 pending (-1 = 无, 0 = false, 1 = true)
    val clickState = remember { intArrayOf(if (expanded) 1 else 0, -1) }
    val pendingAtMs = remember { longArrayOf(0L) }
    SideEffect {
        val cur = if (expanded) 1 else 0
        if (clickState[0] != cur) {
            clickState[0] = cur
            if (clickState[1] == cur) clickState[1] = -1
        } else if (clickState[1] == cur) {
            clickState[1] = -1
        }
    }

    MochiListRow(
        title,
        modifier,
        onClick = {
            val now = ui.feice.mochi.utils.SystemClock.uptimeMillis()
            val pending = clickState[1]
            val effective = if (pending >= 0 && now - pendingAtMs[0] <= 100L) {
                pending == 1
            } else {
                clickState[1] = -1
                currentExpanded
            }
            val next = !effective
            clickState[1] = if (next) 1 else 0
            pendingAtMs[0] = now
            currentOnExpandedChange(next)
        },
        subtitle = subtitle,
        value = value,
        leading = leading,
        trailing = { MochiGlyphs.Chevron(colors.chevron, size = 14.dp, rotation = { angleState.value }) },
        colors = colors,
        leadingStyle = leadingStyle,
        leadingSize = leadingSize,
    )
    // 子行展开时淡入；收起时先淡出再移除，卡片高度随后用同一档收起；快速双击反转时与卡片剩余开合度同步，避免空白闪烁
    val fadeAnim = remember { Animatable(if (expanded) 1f else 0f) }
    val cardExpansion = remember { MochiSpringState(if (expanded) 1f else 0f) }
    val showChildren by remember(fadeAnim) { derivedStateOf { fadeAnim.value > 0f } }
    val mounted = expanded || showChildren

    LaunchedEffect(expanded, reduce) {
        if (expanded) {
            val start = max(fadeAnim.value, if (fadeAnim.value == 0f) cardExpansion.value else 0f).coerceIn(0f, 1f)
            if (start > fadeAnim.value) fadeAnim.snapTo(start)
            val spec = MochiMotionTokens.fadeIn(1f - start)
            if (reduce || spec.durationMillis == 0) {
                fadeAnim.snapTo(1f)
            } else {
                fadeAnim.animateTo(1f, spec)
            }
        } else {
            val spec = MochiMotionTokens.fadeOut(fadeAnim.value, cardExpansion.value)
            if (reduce || spec.durationMillis == 0) {
                fadeAnim.snapTo(0f)
            } else {
                fadeAnim.animateTo(0f, spec)
            }
        }
    }

    LaunchedEffect(mounted, reduce, transition.spatial) {
        val goal = if (mounted) 1f else 0f
        if (reduce) {
            cardExpansion.snapTo(goal)
        } else if (cardExpansion.value != goal || cardExpansion.velocity != 0f) {
            cardExpansion.animateTo(goal, transition.spatial)
        }
    }

    if (mounted) {
        // 只在绘制阶段读透明度，淡入淡出不让子行重组；收起未完重开首帧直接对齐当前卡片开合比例，消除单帧全透明闪白
        val read: () -> Float = remember(fadeAnim, cardExpansion) {
            {
                val f = fadeAnim.value
                if (currentExpanded && f == 0f && cardExpansion.value > 0f) {
                    cardExpansion.value.coerceIn(0f, 1f)
                } else {
                    f.coerceIn(0f, 1f)
                }
            }
        }
        CompositionLocalProvider(LocalListDisclosureFade provides read) { content() }
    }
}

/** 展开行子行的透明度（绘制阶段读）；null = 不在展开行里 */
internal val LocalListDisclosureFade = staticCompositionLocalOf<(() -> Float)?> { null }

/** 列表编辑状态：是否在编辑、选中了哪些行（按 key） */
@Stable
public class MochiListEditState internal constructor(editing: Boolean, selected: List<Any>) {
    /** 在编辑：行首出现勾选圈，点行 = 勾选 */
    public var editing: Boolean by mutableStateOf(editing)

    private val keys: SnapshotStateList<Any> = selected.distinct().toMutableStateList()
    private val keySet: SnapshotStateMap<Any, Unit> = mutableStateMapOf()

    init {
        for (k in keys) keySet[k] = Unit
    }

    /** 选中的 key（按勾选顺序） */
    public val selected: List<Any> get() = keys

    /** 按条目的稳定键 [key] 查询选中状态。 */
    public fun isSelected(key: Any): Boolean = keySet.containsKey(key)

    /** 切换 [key] 的选中状态，重新选中时排在末尾。 */
    public fun toggle(key: Any) {
        if (keySet.remove(key) != null) {
            keys.remove(key)
        } else {
            keySet[key] = Unit
            keys.add(key)
        }
    }

    /** 用 [all] 替换选中项，重复键只保留首次出现的位置。 */
    public fun selectAll(all: Collection<Any>) {
        keys.clear()
        keySet.clear()
        for (k in all) {
            if (keySet.put(k, Unit) == null) keys.add(k)
        }
    }

    /** 清空选中项，保持当前编辑模式。 */
    public fun clear() {
        keys.clear()
        keySet.clear()
    }
}

/**
 * 创建并记住列表的多选状态，同一个列表的所有 [MochiSelectableRow] 共用一个。
 *
 * @param editing 开始时是否处于多选状态。
 */
@Composable
public fun rememberMochiListEditState(editing: Boolean = false): MochiListEditState = remember { MochiListEditState(editing, emptyList()) }

/**
 * 可以多选的列表行。进入多选状态后，行首出现勾选圈，点击改为选中或取消；平时点击执行 [onClick]。
 * 多选时的操作按钮可以放在 [ui.feice.mochi.basic.MochiSelectionToolbar]。
 *
 * @param state 列表共用的多选状态。
 * @param key 这一行的标识，应跟随数据，不要使用序号。
 * @param title 标题。
 * @param onClick 不在多选状态时，点击执行的操作。
 * @param subtitle 标题下方的说明。
 * @param value 行尾的文字。
 * @param leading 行首图标。
 * @param leadingStyle 行首图标的样式。
 * @param leadingSize 行首图标的大小，用于带底色的样式。
 */
@Composable
public fun MochiSelectableRow(
    state: MochiListEditState,
    key: Any,
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    subtitle: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    colors: MochiListColors = MochiListDefaults.colors(),
    leadingStyle: MochiListLeadingStyle = MochiListLeadingStyle.Symbol,
    leadingSize: Dp = MochiListDefaults.LeadingSize,
) {
    val haptics = rememberMochiHaptics()
    val editState = animateFloatAsState(if (state.editing) 1f else 0f, MochiMotionTokens.Control, label = "edit")
    val showPrefix by remember(state, editState) { derivedStateOf { state.editing || editState.value > 0.001f } }
    val checked = if (showPrefix) state.isSelected(key) else false
    val checkState = animateFloatAsState(if (checked) 1f else 0f, MochiMotionTokens.Settle, label = "check")
    val checkColors = remember(colors.accent, colors.secondary) {
        MochiCheckboxColors(colors.accent, Color.White, colors.secondary.copy(alpha = 0.45f))
    }
    ListRowImpl(
        title,
        modifier,
        onClick = if (state.editing || onClick != null) {
            {
                if (state.editing) {
                    haptics.confirm()
                    state.toggle(key)
                } else {
                    onClick?.invoke()
                }
            }
        } else {
            null
        },
        subtitle = subtitle,
        value = value,
        leading = leading,
        colors = colors,
        leadingStyle = leadingStyle,
        leadingSize = leadingSize,
        prefixWidth = if (state.editing) CheckSlot else 0.dp,
        prefix = if (showPrefix) {
            {
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val w = (CheckSlot.toPx() * editState.value).roundToInt().coerceAtLeast(0)
                            val p = measurable.measure(constraints.copy(minWidth = 0))
                            val h = p.height.coerceAtLeast(constraints.minHeight)
                            layout(w, h) { p.placeRelative(0, (h - p.height) / 2) }
                        }
                        .clipToBounds(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    MochiCheckCircle(
                        { checkState.value },
                        checkColors,
                        Modifier.graphicsLayer { alpha = editState.value },
                    )
                }
            }
        } else {
            null
        },
        playTapHaptic = !state.editing,
    )
}

/**
 * 行尾带下拉菜单的列表行，适合从几个选项里选一个，例如默认画质。
 * 选项很多或需要说明时，更适合打开新页面。
 *
 * @param title 标题。
 * @param options 选项文字。
 * @param selectedIndex 选中项的序号，从 0 开始。
 * @param onSelect 选择变化时调用，参数是新的序号。
 * @param leading 行首图标。
 * @param leadingStyle 行首图标的样式。
 * @param leadingSize 行首图标的大小，用于带底色的样式。
 * @param titleTrailing 标题后面的附加内容，例如帮助按钮。
 */
@Composable
public fun MochiListPickerRow(
    title: String,
    options: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: MochiListColors = MochiListDefaults.colors(),
    leadingStyle: MochiListLeadingStyle = MochiListLeadingStyle.Symbol,
    leadingSize: Dp = MochiListDefaults.LeadingSize,
    titleTrailing: (@Composable () -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    val items = remember(options) { options.map { MochiItem(it) }.toImmutableList() }
    MochiListRow(
        title,
        modifier,
        leading = leading,
        titleTrailing = titleTrailing,
        leadingStyle = leadingStyle,
        leadingSize = leadingSize,
        enabled = enabled,
        colors = colors,
        trailing = {
            MochiDropdown(
                expanded = open,
                onExpandedChange = { open = it },
                items = items,
                onItemClick = onSelect,
                enabled = enabled,
                selectedIndex = selectedIndex,
                colors = MochiDropdownDefaults.dropdownColors(
                    // 半透明的灰合成到卡片底色上：融色引擎的按钮色要不透明
                    buttonColor = opaqueButtonColor(MochiDefaults.fill(), MochiDefaults.groupedContainer()),
                    buttonContentColor = colors.content,
                ),
                // 玻璃时也不包裹：列表在胶囊下面长出来，胶囊留在原处（和纯色一致）
                behavior = MochiDropdownDefaults.behavior(align = MochiAlign.End, liquidCover = false),
                buttonMinHeight = PickerChipHeight,
                buttonPadding = PaddingValues(start = 12.dp, end = 10.dp),
            ) {
                MochiBlurText(
                    options.getOrElse(selectedIndex) { "" },
                    modifier = Modifier.weight(1f, fill = false),
                    style = MochiTheme.textStyles.body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                MochiGlyphs.UpDown(colors.secondary, size = 13.dp)
            }
        },
    )
}

/** 菜单式选择行的胶囊高度（和紧凑日期胶囊一致） */
private val PickerChipHeight = 34.dp

private val CheckSlot = 40.dp
