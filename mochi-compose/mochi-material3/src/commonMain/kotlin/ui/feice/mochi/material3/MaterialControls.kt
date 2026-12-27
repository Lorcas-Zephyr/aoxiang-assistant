// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButtonColors
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiHostControls
import ui.feice.mochi.basic.MochiSliderColors
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.basic.MochiSwitchColors
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.theme.LocalContentColor as LocalMochiContentColor
import ui.feice.mochi.theme.LocalTextStyle as LocalMochiTextStyle

internal object MaterialControls : MochiHostControls {
    @Composable
    override fun Button(
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        style: MochiButtonStyle,
        colors: MochiButtonColors?,
        cornerRadius: Dp?,
        contentPadding: PaddingValues?,
        content: @Composable RowScope.() -> Unit,
    ) {
        val shape = remember(cornerRadius) { cornerRadius?.let { RoundedCornerShape(it) } }
        val palette = remember(colors) {
            colors?.let { ButtonColors(it.container, it.content, it.disabledContainer, it.disabledContent) }
        }
        val padding = contentPadding ?: when (style) {
            MochiButtonStyle.Text -> ButtonDefaults.TextButtonContentPadding
            else -> ButtonDefaults.ContentPadding
        }
        val slot: @Composable RowScope.() -> Unit = { MaterialContent { content() } }
        when (style) {
            MochiButtonStyle.Filled, MochiButtonStyle.ProminentGlass -> MaterialButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: ButtonDefaults.shape,
                colors = palette ?: ButtonDefaults.buttonColors(),
                contentPadding = padding,
                content = slot,
            )

            MochiButtonStyle.Tonal, MochiButtonStyle.Glass -> FilledTonalButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: ButtonDefaults.filledTonalShape,
                colors = palette ?: ButtonDefaults.filledTonalButtonColors(),
                contentPadding = padding,
                content = slot,
            )

            MochiButtonStyle.Outlined -> OutlinedButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: ButtonDefaults.outlinedShape,
                colors = palette ?: ButtonDefaults.outlinedButtonColors(),
                border = if (colors == null) ButtonDefaults.outlinedButtonBorder(enabled) else colors.border(),
                contentPadding = padding,
                content = slot,
            )

            MochiButtonStyle.Text -> TextButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: ButtonDefaults.textShape,
                colors = palette ?: ButtonDefaults.textButtonColors(),
                contentPadding = padding,
                content = slot,
            )
        }
    }

    @Composable
    override fun IconButton(
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        style: MochiButtonStyle,
        colors: MochiButtonColors?,
        cornerRadius: Dp?,
        content: @Composable () -> Unit,
    ) {
        val shape = remember(cornerRadius) { cornerRadius?.let { RoundedCornerShape(it) } }
        val palette = remember(colors) {
            colors?.let { IconButtonColors(it.container, it.content, it.disabledContainer, it.disabledContent) }
        }
        val slot: @Composable () -> Unit = { MaterialContent(content) }
        when (style) {
            MochiButtonStyle.Filled, MochiButtonStyle.ProminentGlass -> FilledIconButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: IconButtonDefaults.filledShape,
                colors = palette ?: IconButtonDefaults.filledIconButtonColors(),
                content = slot,
            )

            MochiButtonStyle.Tonal, MochiButtonStyle.Glass -> FilledTonalIconButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: IconButtonDefaults.filledShape,
                colors = palette ?: IconButtonDefaults.filledTonalIconButtonColors(),
                content = slot,
            )

            MochiButtonStyle.Outlined -> OutlinedIconButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: IconButtonDefaults.outlinedShape,
                colors = palette ?: IconButtonDefaults.outlinedIconButtonColors(),
                border = if (colors == null) IconButtonDefaults.outlinedIconButtonBorder(enabled) else colors.border(),
                content = slot,
            )

            MochiButtonStyle.Text -> MaterialIconButton(
                onClick,
                modifier,
                enabled,
                shape = shape ?: IconButtonDefaults.standardShape,
                colors = palette ?: IconButtonDefaults.iconButtonColors(),
                content = slot,
            )
        }
    }

    @Composable
    override fun Switch(
        checked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: MochiSwitchColors?,
    ) {
        val defaults = SwitchDefaults.colors()
        val palette = if (colors == null) {
            defaults
        } else {
            val base = MochiSwitchDefaults.colors()
            remember(defaults, colors, base) {
                defaults.copy(
                    checkedThumbColor = colors.thumb.overrideOf(base.thumb),
                    uncheckedThumbColor = colors.thumb.overrideOf(base.thumb),
                    checkedTrackColor = colors.checkedTrack.overrideOf(base.checkedTrack),
                    uncheckedTrackColor = colors.uncheckedTrack.overrideOf(base.uncheckedTrack),
                )
            }
        }
        MaterialSwitch(checked, onCheckedChange, modifier, enabled = enabled, colors = palette)
    }

    @Composable
    override fun Slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: (() -> Unit)?,
        colors: MochiSliderColors?,
    ) {
        val defaults = SliderDefaults.colors()
        val palette = if (colors == null) {
            defaults
        } else {
            val base = MochiSliderDefaults.colors()
            remember(defaults, colors, base) {
                defaults.copy(
                    thumbColor = colors.thumb.overrideOf(base.thumb),
                    activeTrackColor = colors.activeTrack.overrideOf(base.activeTrack),
                    inactiveTrackColor = colors.inactiveTrack.overrideOf(base.inactiveTrack),
                    activeTickColor = colors.tick.overrideOf(base.tick),
                    inactiveTickColor = colors.tick.overrideOf(base.tick),
                )
            }
        }
        MaterialSlider(
            value = value,
            onValueChange = { if (enabled) onValueChange(it) },
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = if (enabled) onValueChangeFinished else null,
            colors = palette,
        )
    }
}

private fun MochiButtonColors.border(): BorderStroke? = if (outline.alpha > 0f) BorderStroke(1.dp, outline) else null

// Material 将选中和未选中的颜色分开，未改动的字段沿用各自的默认值。
private fun Color.overrideOf(default: Color): Color = if (this == default) Color.Unspecified else this

// 在 Material 按钮内部读取，才能拿到当前样式和禁用状态对应的内容色。
@Composable
private fun MaterialContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalMochiContentColor provides LocalContentColor.current,
        LocalMochiTextStyle provides LocalTextStyle.current,
        content = content,
    )
}
