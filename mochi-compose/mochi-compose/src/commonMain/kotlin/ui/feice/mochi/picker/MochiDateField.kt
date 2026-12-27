// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Calendar
import java.util.Locale
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiPopoverButton
import ui.feice.mochi.basic.opaqueButtonColor
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * [MochiDateField] 和 [MochiTimeField] 的颜色。
 *
 * @property container 底色。
 * @property content 文字颜色。
 * @property activeContent 面板打开时的文字颜色。
 */
@Immutable
public data class MochiDateFieldColors(
    val container: Color,
    val content: Color,
    /** 弹出层打开时胶囊里的文字颜色 */
    val activeContent: Color,
)

/** 紧凑日期 / 时间胶囊的默认值 */
public object MochiDateFieldDefaults {
    /** 创建日期和时间按钮的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = MochiDefaults.fill(),
        content: Color = MochiTheme.colorScheme.onSurface,
        activeContent: Color = MochiTheme.colorScheme.primary,
    ): MochiDateFieldColors = remember(container, content, activeContent) { MochiDateFieldColors(container, content, activeContent) }

    /** 文字到按钮边缘的距离。 */
    public val ContentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp)

    /** 按系统语言显示日期的默认格式。 */
    @Composable
    public fun dateFormatter(): (MochiDate) -> String {
        val locale = currentLocale()
        return remember(locale) {
            val f = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
            val cal = Calendar.getInstance(locale)
            return@remember { d: MochiDate ->
                cal.clear()
                cal.set(d.year, d.month - 1, d.day)
                f.format(cal.time)
            }
        }
    }

    /** 按系统的 12 或 24 小时设置显示时间的默认格式。 */
    @Composable
    public fun timeFormatter(): (MochiTime) -> String {
        val formatter = currentTimeFormatter()
        return remember(formatter) {
            val f = formatter
            val cal = Calendar.getInstance()
            return@remember { t: MochiTime ->
                cal.clear()
                cal.set(2000, 0, 1, t.hour, t.minute, 0)
                f.format(cal.time)
            }
        }
    }
}

/**
 * 显示日期的小按钮，点击后弹出月历。适合放在列表行尾，或与 [MochiTimeField] 并排。
 * 需要一直显示月历时用 [MochiCalendar]。
 *
 * @param date 当前日期。
 * @param onDateChange 选择日期后调用。
 * @param min 最早可以选择的日期。
 * @param max 最晚可以选择的日期。
 * @param format 把日期转成显示的文字。
 */
@Composable
public fun MochiDateField(
    date: MochiDate,
    onDateChange: (MochiDate) -> Unit,
    modifier: Modifier = Modifier,
    min: MochiDate = MochiDate(1900, 1, 1),
    max: MochiDate = MochiDate(2100, 12, 31),
    format: (MochiDate) -> String = MochiDateFieldDefaults.dateFormatter(),
    colors: MochiDateFieldColors = MochiDateFieldDefaults.colors(),
) {
    var open by remember { mutableStateOf(false) }
    val text = remember(date, format) { format(date) }
    FieldButton(text, open, {
        open = it
    }, colors, modifier = modifier, width = 344.dp, contentPadding = DatePopoverPadding) {
        MochiCalendar(
            selection = MochiDateSelection.Single(date),
            onSelectionChange = { s -> (s as? MochiDateSelection.Single)?.date?.let(onDateChange) },
            min = min,
            max = max,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * 显示时间的小按钮，点击后弹出时间滚轮。需要一直显示滚轮时用 [MochiTimePicker]。
 *
 * @param time 当前时间。
 * @param onTimeChange 时间变化时调用。
 * @param minuteInterval 分钟的间隔，例如 `5` 只显示 00、05、10。
 * @param format 把时间转成显示的文字。
 */
@Composable
public fun MochiTimeField(
    time: MochiTime,
    onTimeChange: (MochiTime) -> Unit,
    modifier: Modifier = Modifier,
    minuteInterval: Int = 1,
    format: (MochiTime) -> String = MochiDateFieldDefaults.timeFormatter(),
    colors: MochiDateFieldColors = MochiDateFieldDefaults.colors(),
) {
    var open by remember { mutableStateOf(false) }
    val text = remember(time, format) { format(time) }
    FieldButton(text, open, { open = it }, colors, modifier = modifier, width = 260.dp, contentPadding = TimePopoverPadding) {
        MochiTimePicker(time, onTimeChange, Modifier.fillMaxWidth(), minuteInterval = minuteInterval)
    }
}

@Composable
private fun FieldButton(
    text: String,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    colors: MochiDateFieldColors,
    width: Dp,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    popover: @Composable ColumnScope.() -> Unit,
) {
    val colorState = animateColorAsState(if (open) colors.activeContent else colors.content, label = "chip")
    // 胶囊在列表卡片里：半透明的灰先合成到卡片底色上，融色引擎拿到的是不透明色（见 opaqueButtonColor）
    val chip = opaqueButtonColor(colors.container, MochiDefaults.groupedContainer())
    val bodyStyle = MochiTheme.textStyles.body
    MochiPopoverButton(
        expanded = open,
        onExpandedChange = onOpenChange,
        popover = popover,
        modifier = modifier,
        width = width,
        contentPadding = contentPadding,
        colors = MochiDropdownDefaults.dropdownColors(buttonColor = chip, buttonContentColor = colors.content),
        behavior = MochiDropdownDefaults.behavior(align = MochiAlign.End),
        buttonPadding = MochiDateFieldDefaults.ContentPadding,
        buttonMinHeight = 34.dp,
    ) {
        MochiBlurCrossfade(text, transition = MochiBlurTransitions.Replace, contentAlignment = Alignment.CenterStart) { value ->
            BasicText(
                value,
                style = bodyStyle,
                color = { colorState.value },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val DatePopoverPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
private val TimePopoverPadding = PaddingValues(12.dp)
