// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

/** Neutral surfaces with red emphasis for primary actions and selected controls. */
public object NothingColors {
    /** Nothing 的红色，用于主要操作和选中状态。 */
    public val Accent: Color = Color(0xFFD71921)
}

private val NothingControlDark = MochiControlPalette(
    thumb = Color.White,
    inactiveTrack = Color(0xFF666666),
    sliderThumb = Color.White,
    listChevron = Color(0xFFA8A8A8),
    tabSelected = NothingColors.Accent,
)

private val NothingControlLight = MochiControlPalette(
    thumb = Color.White,
    listChevron = Color(0xFF666666),
    tabSelected = NothingColors.Accent,
)

/** White knobs remain distinct on red active tracks and neutral inactive tracks; selected tabs use the red accent. */
public fun nothingControlPalette(isDark: Boolean): MochiControlPalette = if (isDark) NothingControlDark else NothingControlLight

/**
 * 创建 Nothing 风格的配色，不受壁纸影响。使用 [MochiNothingTheme] 时已经设置好。
 *
 * @param isDark 是否为深色。
 * @param pureBlackDark 深色时背景是否使用纯黑。为 `false` 时使用深灰。
 */
public fun nothingColorScheme(isDark: Boolean, pureBlackDark: Boolean = false): MochiColorScheme = when {
    !isDark -> NothingLight
    pureBlackDark -> NothingDarkPureBlack
    else -> NothingDark
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
public fun nothingColorScheme(isDark: Boolean): MochiColorScheme = nothingColorScheme(isDark, pureBlackDark = false)

private val NothingLight: MochiColorScheme by lazy(LazyThreadSafetyMode.PUBLICATION) {
    lightColorScheme().copy(
        primary = NothingColors.Accent, onPrimary = Color.White,
        primaryContainer = Color(0xFFE4E4E4), onPrimaryContainer = Color(0xFF1C1C1C), inversePrimary = Color(0xFFFFB3B7),
        secondary = Color(0xFF454545), onSecondary = Color.White,
        secondaryContainer = Color(0xFFE9E9E9), onSecondaryContainer = Color(0xFF252525),
        tertiary = NothingColors.Accent, onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE4E4E4), onTertiaryContainer = Color(0xFF1C1C1C),
        background = Color(0xFFF2F2F2), onBackground = Color(0xFF151515),
        surface = Color(0xFFF2F2F2), onSurface = Color(0xFF151515),
        surfaceVariant = Color(0xFFE4E4E4), onSurfaceVariant = Color(0xFF666666), surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFF1C1C1C), inverseOnSurface = Color(0xFFF2F2F2),
        outline = Color(0xFF777777), outlineVariant = Color(0xFFD7D7D7), scrim = Color.Black, shadow = Color.Black,
        surfaceBright = Color.White, surfaceDim = Color(0xFFE4E4E4), surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF8F8F8), surfaceContainer = Color(0xFFF2F2F2),
        surfaceContainerHigh = Color(0xFFE9E9E9), surfaceContainerHighest = Color(0xFFE0E0E0),
    )
}

private val NothingDark: MochiColorScheme by lazy(LazyThreadSafetyMode.PUBLICATION) {
    darkColorScheme().copy(
        primary = NothingColors.Accent, onPrimary = Color.White,
        primaryContainer = Color(0xFF353535), onPrimaryContainer = Color(0xFFF2F2F2), inversePrimary = Color(0xFF9F1017),
        secondary = Color(0xFFD0D0D0), onSecondary = Color(0xFF151515),
        secondaryContainer = Color(0xFF303030), onSecondaryContainer = Color(0xFFE5E5E5),
        tertiary = Color(0xFFFFB3B7), onTertiary = Color(0xFF680A10),
        tertiaryContainer = Color(0xFF353535), onTertiaryContainer = Color(0xFFF2F2F2),
        background = Color(0xFF131313), onBackground = Color(0xFFF2F2F2),
        surface = Color(0xFF131313), onSurface = Color(0xFFF2F2F2),
        surfaceVariant = Color(0xFF363636), onSurfaceVariant = Color(0xFFA8A8A8), surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFFF2F2F2), inverseOnSurface = Color(0xFF1C1C1C),
        outline = Color(0xFF888888), outlineVariant = Color(0xFF424242), scrim = Color.Black, shadow = Color.Black,
        surfaceBright = Color(0xFF3B3B3B), surfaceDim = Color(0xFF131313), surfaceContainerLowest = Color(0xFF0D0D0D),
        surfaceContainerLow = Color(0xFF1B1B1B), surfaceContainer = Color(0xFF212121),
        surfaceContainerHigh = Color(0xFF2B2B2B), surfaceContainerHighest = Color(0xFF363636),
    )
}

private val NothingDarkPureBlack: MochiColorScheme by lazy(LazyThreadSafetyMode.PUBLICATION) {
    NothingDark.withPureBlackDark(enabled = true)
}
