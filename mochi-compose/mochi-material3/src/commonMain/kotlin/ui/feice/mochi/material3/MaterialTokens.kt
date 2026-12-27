// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.luminance
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiShapes
import ui.feice.mochi.theme.MochiTextStyles

internal val ColorScheme.isDarkScheme: Boolean
    get() = surface.luminance() < onSurface.luminance()

// 逐项保留宿主已解析的动态色和局部覆盖。仅凭 primary 重新生成色板会丢失这些差异。
internal fun ColorScheme.mochiColors(dark: Boolean): MochiColorScheme = MochiColorScheme(
    isDark = dark,
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    inversePrimary = inversePrimary,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    background = background,
    onBackground = onBackground,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariant,
    surfaceTint = surfaceTint,
    inverseSurface = inverseSurface,
    inverseOnSurface = inverseOnSurface,
    error = error,
    onError = onError,
    errorContainer = errorContainer,
    onErrorContainer = onErrorContainer,
    outline = outline,
    outlineVariant = outlineVariant,
    scrim = scrim,
    // Material 3 没有独立的阴影色，沿用宿主遮罩的色相和透明度。
    shadow = scrim,
    surfaceBright = surfaceBright,
    surfaceDim = surfaceDim,
    surfaceContainerLowest = surfaceContainerLowest,
    surfaceContainerLow = surfaceContainerLow,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest,
)

internal fun Typography.mochiTextStyles(): MochiTextStyles = MochiTextStyles(
    displayLarge = displayLarge,
    displayMedium = displayMedium,
    displaySmall = displaySmall,
    headlineLarge = headlineLarge,
    headlineMedium = headlineMedium,
    headlineSmall = headlineSmall,
    titleLarge = titleLarge,
    titleMedium = titleMedium,
    titleSmall = titleSmall,
    bodyLarge = bodyLarge,
    bodyMedium = bodyMedium,
    bodySmall = bodySmall,
    labelLarge = labelLarge,
    labelMedium = labelMedium,
    labelSmall = labelSmall,
    largeTitle = headlineLarge,
    navTitle = titleMedium,
    body = bodyLarge,
    subhead = bodyMedium,
    footnote = bodySmall,
)

internal fun Shapes.mochiShapes(): MochiShapes = MochiShapes(
    extraSmall = extraSmall,
    small = small,
    medium = medium,
    large = large,
    // Android Material 3 1.4 只公开五档形状，加大档沿用宿主对应的基础形状。
    largeIncreased = large,
    extraLarge = extraLarge,
    extraLargeIncreased = extraLarge,
    extraExtraLarge = extraLarge,
    full = CircleShape,
)
