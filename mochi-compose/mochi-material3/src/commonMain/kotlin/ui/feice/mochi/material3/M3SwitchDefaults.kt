// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * [M3Switch] 在启用与禁用、选中与未选中下的配色。通常用 [M3SwitchDefaults.colors] 创建，只改需要的几项。
 *
 * @property checkedThumb 选中时拇指的颜色。
 * @property checkedTrack 选中时轨道的颜色。
 * @property checkedBorder 选中时轨道描边的颜色。
 * @property checkedIcon 选中时拇指内图标的颜色。
 * @property uncheckedThumb 未选中时拇指的颜色。
 * @property uncheckedTrack 未选中时轨道的颜色。
 * @property uncheckedBorder 未选中时轨道描边的颜色。
 * @property uncheckedIcon 未选中时拇指内图标的颜色。
 * @property disabledCheckedThumb 禁用且选中时拇指的颜色。
 * @property disabledCheckedTrack 禁用且选中时轨道的颜色。
 * @property disabledCheckedBorder 禁用且选中时轨道描边的颜色。
 * @property disabledCheckedIcon 禁用且选中时拇指内图标的颜色。
 * @property disabledUncheckedThumb 禁用且未选中时拇指的颜色。
 * @property disabledUncheckedTrack 禁用且未选中时轨道的颜色。
 * @property disabledUncheckedBorder 禁用且未选中时轨道描边的颜色。
 * @property disabledUncheckedIcon 禁用且未选中时拇指内图标的颜色。
 */
@Immutable
public data class M3SwitchColors(
    val checkedThumb: Color,
    val checkedTrack: Color,
    val checkedBorder: Color,
    val checkedIcon: Color,
    val uncheckedThumb: Color,
    val uncheckedTrack: Color,
    val uncheckedBorder: Color,
    val uncheckedIcon: Color,
    val disabledCheckedThumb: Color,
    val disabledCheckedTrack: Color,
    val disabledCheckedBorder: Color,
    val disabledCheckedIcon: Color,
    val disabledUncheckedThumb: Color,
    val disabledUncheckedTrack: Color,
    val disabledUncheckedBorder: Color,
    val disabledUncheckedIcon: Color,
) {
    internal fun thumb(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedThumb else disabledUncheckedThumb
        checked -> checkedThumb
        else -> uncheckedThumb
    }

    internal fun track(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedTrack else disabledUncheckedTrack
        checked -> checkedTrack
        else -> uncheckedTrack
    }

    internal fun border(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedBorder else disabledUncheckedBorder
        checked -> checkedBorder
        else -> uncheckedBorder
    }

    internal fun icon(enabled: Boolean, checked: Boolean): Color = when {
        !enabled -> if (checked) disabledCheckedIcon else disabledUncheckedIcon
        checked -> checkedIcon
        else -> uncheckedIcon
    }
}

/** [M3Switch] 的尺寸与默认配色。 */
public object M3SwitchDefaults {
    /** 轨道宽度。 */
    public val TrackWidth: Dp = 52.dp

    /** 轨道高度。 */
    public val TrackHeight: Dp = 32.dp

    /** 未选中时的拇指直径。 */
    public val UncheckedThumbSize: Dp = 16.dp

    /** 选中时的拇指直径。 */
    public val CheckedThumbSize: Dp = 24.dp

    /** 选中时按住的拇指直径。未选中时轨道有描边，按住的拇指再小两个描边宽度。 */
    public val PressedThumbSize: Dp = 28.dp

    /** 旧的圆形按压层的直径。按住时改为手指处发亮，这个值不再使用。 */
    @Deprecated("按住时改为手指处发亮，不再绘制圆形按压层")
    public val StateLayerSize: Dp = 40.dp

    /** 轨道描边宽度，仅未选中时可见。 */
    public val TrackOutlineWidth: Dp = 2.dp

    /** 拇指内图标的边长。 */
    public val IconSize: Dp = 16.dp

    /** 独立开关预留的最小触控高度（轨道宽度已满足横向热区）。 */
    public val TouchHeight: Dp = 44.dp

    /**
     * 创建开关配色。没有传入的颜色取自当前主题的 M3 同名角色，禁用色按 M3 透明度规则合成。
     * 未选中拇指默认取 `outline`，个别主题里它与轨道色对比不足（拇指融进轨道）时自动改用 `onSurfaceVariant`；
     * 图标同理：选中图标对比不足时改用 `primary`，未选中图标改用 `onSurface`。
     *
     * @param checkedThumb 选中时拇指的颜色。
     * @param checkedTrack 选中时轨道的颜色。
     * @param checkedBorder 选中时轨道描边的颜色。
     * @param checkedIcon 选中时拇指内图标的颜色。
     * @param uncheckedThumb 未选中时拇指的颜色。
     * @param uncheckedTrack 未选中时轨道的颜色。未选中拇指的对比守卫按主题默认轨道色复验，自定义此值时需自行保证与拇指的对比。
     * @param uncheckedBorder 未选中时轨道描边的颜色。
     * @param uncheckedIcon 未选中时拇指内图标的颜色。
     * @param disabledCheckedThumb 禁用且选中时拇指的颜色。
     * @param disabledCheckedTrack 禁用且选中时轨道的颜色。
     * @param disabledCheckedBorder 禁用且选中时轨道描边的颜色。
     * @param disabledCheckedIcon 禁用且选中时拇指内图标的颜色。
     * @param disabledUncheckedThumb 禁用且未选中时拇指的颜色。
     * @param disabledUncheckedTrack 禁用且未选中时轨道的颜色。
     * @param disabledUncheckedBorder 禁用且未选中时轨道描边的颜色。
     * @param disabledUncheckedIcon 禁用且未选中时拇指内图标的颜色。
     */
    @Composable
    public fun colors(
        checkedThumb: Color = MochiTheme.colorScheme.onPrimary,
        checkedTrack: Color = MochiTheme.colorScheme.primary,
        checkedBorder: Color = Color.Transparent,
        checkedIcon: Color = MochiTheme.colorScheme.run {
            // 个别主题里 onPrimaryContainer 与选中拇指色接近（图标融进拇指），回退 primary
            onPrimaryContainer.readableOn(checkedThumb) ?: primary
        },
        uncheckedThumb: Color = MochiTheme.colorScheme.run {
            val track = surfaceContainerHighest
            // 含透明度时先合成到轨道上再比，回退色同样复验；都不足时退到 onSurface
            outline.readableOn(track) ?: onSurfaceVariant.readableOn(track) ?: onSurface
        },
        uncheckedTrack: Color = MochiTheme.colorScheme.surfaceContainerHighest,
        uncheckedBorder: Color = MochiTheme.colorScheme.outline,
        uncheckedIcon: Color = MochiTheme.colorScheme.run {
            // 图标坐在未选中拇指上，对比不足时回退 onSurface
            surfaceContainerHighest.readableOn(uncheckedThumb) ?: onSurface
        },
        disabledCheckedThumb: Color = MochiTheme.colorScheme.surface,
        disabledCheckedTrack: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.12f).compositeOver(MochiTheme.colorScheme.surface),
        disabledCheckedBorder: Color = Color.Transparent,
        disabledCheckedIcon: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedThumb: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedTrack: Color = MochiTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = 0.12f,
        ).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.12f).compositeOver(MochiTheme.colorScheme.surface),
        disabledUncheckedIcon: Color = MochiTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = 0.38f,
        ).compositeOver(MochiTheme.colorScheme.surface),
    ): M3SwitchColors = remember(
        checkedThumb,
        checkedTrack,
        checkedBorder,
        checkedIcon,
        uncheckedThumb,
        uncheckedTrack,
        uncheckedBorder,
        uncheckedIcon,
        disabledCheckedThumb,
        disabledCheckedTrack,
        disabledCheckedBorder,
        disabledCheckedIcon,
        disabledUncheckedThumb,
        disabledUncheckedTrack,
        disabledUncheckedBorder,
        disabledUncheckedIcon,
    ) {
        M3SwitchColors(
            checkedThumb,
            checkedTrack,
            checkedBorder,
            checkedIcon,
            uncheckedThumb,
            uncheckedTrack,
            uncheckedBorder,
            uncheckedIcon,
            disabledCheckedThumb,
            disabledCheckedTrack,
            disabledCheckedBorder,
            disabledCheckedIcon,
            disabledUncheckedThumb,
            disabledUncheckedTrack,
            disabledUncheckedBorder,
            disabledUncheckedIcon,
        )
    }
}

// 未选中拇指要求与轨道色拉开亮度差距：个别主题的 outline 接近填充色，直接用它拇指会融进轨道。
// 先按实际颜色合成到轨道上再比对比度，半透明色不会被高估。
private fun Color.readableOn(track: Color): Color? {
    val composited = compositeOver(track)
    return if (contrastRatio(composited, track) >= MinThumbTrackContrast) composited else null
}

private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return if (l1 > l2) (l1 + 0.05f) / (l2 + 0.05f) else (l2 + 0.05f) / (l1 + 0.05f)
}

/** 未选中拇指与轨道色之间的最小亮度对比。M3 浅色的 outline 对轨道约 3.5，iOS 主题的分隔线对填充色约 1.4。 */
private const val MinThumbTrackContrast = 1.75f
