// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // Deliberate theme token, alongside LocalMochiColorScheme.

package ui.feice.mochi.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 制作外观主题时，单独指定开关、滑块和列表等控件的颜色。没有指定的使用默认颜色。
 *
 * @property thumb 开关圆钮的颜色。
 * @property inactiveTrack 开关关闭时和滑块未填充部分的颜色。
 * @property sliderThumb 滑块圆钮的颜色。
 * @property listChevron 列表行尾箭头的颜色。
 * @property switchTrack 开关打开时的底色。
 * @property fill 分段选择等控件的底色。
 * @property listDivider 列表分隔线的颜色。
 * @property tabSelected 标签栏选中项的图标和文字颜色。
 */
@Immutable
public data class MochiControlPalette(
    val thumb: Color,
    val inactiveTrack: Color = Color.Unspecified,
    val sliderThumb: Color = thumb,
    /** List row chevron; unspecified keeps the translucent Mochi tint. */
    val listChevron: Color = Color.Unspecified,
    /** Switch on-track; unspecified keeps the primary color (iOS uses its own green here). */
    val switchTrack: Color = Color.Unspecified,
    /** Translucent fill behind controls ([MochiDefaults.fill]); unspecified keeps the onSurface-based Mochi fill. */
    val fill: Color = Color.Unspecified,
    /** List row divider; unspecified keeps 60% outlineVariant. Translucent native separators can be supplied as-is. */
    val listDivider: Color = Color.Unspecified,
    /** Selected tab icon and label; unspecified keeps onSecondaryContainer on solid bars and primary on glass bars. */
    val tabSelected: Color = Color.Unspecified,
)

/** Appearance override for control defaults; null preserves the original Mochi colors. */
public val LocalMochiControlPalette: androidx.compose.runtime.ProvidableCompositionLocal<MochiControlPalette?> =
    staticCompositionLocalOf { null }
