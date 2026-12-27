// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile

/**
 * 列表卡片里的滑块行，适合音量、亮度等设置。两端可以放图标；一张卡片有多个滑块时，用 [title] 说明各自的作用。
 * 滑块的行为与 [MochiSlider] 相同。
 *
 * @param value 当前值，应在 [valueRange] 内。
 * @param onValueChange 拖动时持续调用。
 * @param valueRange 数值范围。
 * @param steps 两端之间的停顿点数量。`0` 表示可以停在任意位置。
 * @param leading 滑块左侧的图标。
 * @param trailing 滑块右侧的图标。
 * @param origin 从哪个值开始填充，用于有正负的调节。
 * @param gel 圆钮移动时拉长的程度。`0f` 表示不变形。
 * @param detents 需要特别标出的值，拖到附近会轻轻吸住。
 * @param title 滑块上方的标题。
 * @param valueText 标题右侧的当前值，由调用方加上单位，例如「45%」。
 * @param supportingText 滑块下方的说明。
 * @param onValueChangeFinished 手指松开后调用。保存设置放在这里。
 * @param hapticProfile 到达两端和经过刻度时的震动方式。
 */
@Composable
public fun MochiListSliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    colors: MochiListColors = MochiListDefaults.colors(),
    origin: Float? = null,
    gel: Float = 0.6f,
    detents: List<Float> = emptyList(),
    title: String? = null,
    valueText: String? = null,
    supportingText: String? = null,
    onValueChangeFinished: (() -> Unit)? = null,
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    val info = remember { ListItemInfo(MochiListDefaults.RowPadding) }
    val grouped = LocalListCardClip.current != null
    if (title != null || supportingText != null) {
        TitledSliderRow(
            value, onValueChange, valueRange, steps, enabled, leading, trailing, colors, origin, gel, detents, title,
            valueText, supportingText, onValueChangeFinished, hapticProfile, info, grouped, modifier,
        )
        return
    }
    info.ownsVerticalInsets = grouped
    Row(
        modifier
            .layoutId(info)
            .fillMaxWidth()
            .defaultMinSize(
                minHeight = if (grouped) {
                    maxOf(
                        MochiListDefaults.RowMinHeight,
                        MochiListDefaults.SectionCorner * 2,
                    )
                } else {
                    MochiListDefaults.RowMinHeight
                },
            )
            .padding(horizontal = MochiListDefaults.RowPadding)
            .shiftByRowCenter(info),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.secondary) {
            leading?.invoke()
            MochiSlider(
                value,
                onValueChange,
                Modifier.weight(1f),
                enabled = enabled,
                valueRange = valueRange,
                steps = steps,
                origin = origin,
                detents = detents,
                onValueChangeFinished = onValueChangeFinished,
                gel = gel,
                hapticProfile = hapticProfile,
            )
            trailing?.invoke()
        }
    }
}

/** 带标题的滑块行：上面「标题 ⋯ 数值」，中间滑块，下面说明；上下留白和普通行一样是 [MochiListDefaults.RowVerticalPadding] */
@Composable
private fun TitledSliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    leading: (@Composable () -> Unit)?,
    trailing: (@Composable () -> Unit)?,
    colors: MochiListColors,
    origin: Float?,
    gel: Float,
    detents: List<Float>,
    title: String?,
    valueText: String?,
    supportingText: String?,
    onValueChangeFinished: (() -> Unit)?,
    hapticProfile: MochiHapticProfile,
    info: ListItemInfo,
    grouped: Boolean,
    modifier: Modifier = Modifier,
) {
    // 自己带完整的上下留白（文字行 15、说明下 15），卡片不再按锚点补首末白
    info.ownsVerticalInsets = grouped
    val alpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
    val body = MochiTheme.textStyles.body
    val valueStyle = remember(body) { body.copy(fontFeatureSettings = "tnum") }
    Column(
        modifier
            .layoutId(info)
            .fillMaxWidth()
            .padding(horizontal = MochiListDefaults.RowPadding)
            .shiftByRowCenter(info),
    ) {
        Spacer(Modifier.height(MochiListDefaults.RowVerticalPadding))
        if (title != null) {
            Row(Modifier.fillMaxWidth()) {
                ListText(
                    title,
                    style = body,
                    color = colors.content.copy(alpha = alpha),
                    maxLines = 1,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                )
                if (valueText != null) {
                    Text(
                        valueText,
                        style = valueStyle,
                        color = colors.secondary.copy(alpha = alpha),
                        maxLines = 1,
                        modifier = Modifier.padding(start = MainToTailGap).alignByBaseline(),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.secondary) {
                leading?.invoke()
                MochiSlider(
                    value,
                    onValueChange,
                    Modifier.weight(1f),
                    enabled = enabled,
                    valueRange = valueRange,
                    steps = steps,
                    origin = origin,
                    detents = detents,
                    onValueChangeFinished = onValueChangeFinished,
                    gel = gel,
                    hapticProfile = hapticProfile,
                )
                trailing?.invoke()
            }
        }
        if (supportingText != null) {
            ListText(
                supportingText,
                style = MochiTheme.textStyles.footnote,
                color = colors.secondary.copy(alpha = alpha),
                maxLines = 3,
            )
            Spacer(Modifier.height(MochiListDefaults.RowVerticalPadding))
        } else {
            // 滑块本身 44 高、滑块圆钮上下各有一段透明的触摸区，再补一点就和顶上的 15 看起来一样
            Spacer(Modifier.height(SliderBottomPadding))
        }
    }
}

/** 带标题的滑块行没有说明时，滑块下面补的留白（滑块触摸区上下各约 10dp 透明） */
private val SliderBottomPadding = 5.dp

private fun Modifier.shiftByRowCenter(info: ListItemInfo): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    layout(p.width, p.height) {
        p.place(0, info.contentCenterOffset().roundToInt())
    }
}
