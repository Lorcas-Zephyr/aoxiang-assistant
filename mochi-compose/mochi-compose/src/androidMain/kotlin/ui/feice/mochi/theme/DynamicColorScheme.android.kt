// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import android.R.color as SystemColor
import android.content.res.Resources
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources

@Composable
internal actual fun platformDynamicColors(dark: Boolean): MochiColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val resources = LocalResources.current
    // 换壁纸后 Resources 实例可能不变，配置更新时也要重新读取覆盖后的资源。
    return remember(resources, LocalConfiguration.current, dark) {
        try {
            if (Build.VERSION.SDK_INT >= 34) resources.systemRoles(dark) else resources.systemTones(dark)
        } catch (_: Resources.NotFoundException) {
            null
        }
    }
}

private fun Resources.readColor(id: Int): Color = Color(getColor(id, null))

@RequiresApi(34)
private fun Resources.systemRoles(dark: Boolean): MochiColorScheme {
    fun pick(lightId: Int, darkId: Int) = readColor(if (dark) darkId else lightId)
    val primary = pick(SystemColor.system_primary_light, SystemColor.system_primary_dark)
    val black = readColor(SystemColor.system_neutral1_1000)
    return MochiColorScheme(
        isDark = dark,
        primary = primary,
        onPrimary = pick(SystemColor.system_on_primary_light, SystemColor.system_on_primary_dark),
        primaryContainer = pick(SystemColor.system_primary_container_light, SystemColor.system_primary_container_dark),
        onPrimaryContainer = pick(SystemColor.system_on_primary_container_light, SystemColor.system_on_primary_container_dark),
        inversePrimary = pick(SystemColor.system_primary_dark, SystemColor.system_primary_light),
        secondary = pick(SystemColor.system_secondary_light, SystemColor.system_secondary_dark),
        onSecondary = pick(SystemColor.system_on_secondary_light, SystemColor.system_on_secondary_dark),
        secondaryContainer = pick(SystemColor.system_secondary_container_light, SystemColor.system_secondary_container_dark),
        onSecondaryContainer = pick(SystemColor.system_on_secondary_container_light, SystemColor.system_on_secondary_container_dark),
        tertiary = pick(SystemColor.system_tertiary_light, SystemColor.system_tertiary_dark),
        onTertiary = pick(SystemColor.system_on_tertiary_light, SystemColor.system_on_tertiary_dark),
        tertiaryContainer = pick(SystemColor.system_tertiary_container_light, SystemColor.system_tertiary_container_dark),
        onTertiaryContainer = pick(SystemColor.system_on_tertiary_container_light, SystemColor.system_on_tertiary_container_dark),
        background = pick(SystemColor.system_background_light, SystemColor.system_background_dark),
        onBackground = pick(SystemColor.system_on_background_light, SystemColor.system_on_background_dark),
        surface = pick(SystemColor.system_surface_light, SystemColor.system_surface_dark),
        onSurface = pick(SystemColor.system_on_surface_light, SystemColor.system_on_surface_dark),
        surfaceVariant = pick(SystemColor.system_surface_variant_light, SystemColor.system_surface_variant_dark),
        onSurfaceVariant = pick(SystemColor.system_on_surface_variant_light, SystemColor.system_on_surface_variant_dark),
        surfaceTint = primary,
        inverseSurface = pick(SystemColor.system_surface_dark, SystemColor.system_surface_light),
        inverseOnSurface = pick(SystemColor.system_on_surface_dark, SystemColor.system_on_surface_light),
        error = pick(SystemColor.system_error_light, SystemColor.system_error_dark),
        onError = pick(SystemColor.system_on_error_light, SystemColor.system_on_error_dark),
        errorContainer = pick(SystemColor.system_error_container_light, SystemColor.system_error_container_dark),
        onErrorContainer = pick(SystemColor.system_on_error_container_light, SystemColor.system_on_error_container_dark),
        outline = pick(SystemColor.system_outline_light, SystemColor.system_outline_dark),
        outlineVariant = pick(SystemColor.system_outline_variant_light, SystemColor.system_outline_variant_dark),
        scrim = black,
        shadow = black,
        surfaceBright = pick(SystemColor.system_surface_bright_light, SystemColor.system_surface_bright_dark),
        surfaceDim = pick(SystemColor.system_surface_dim_light, SystemColor.system_surface_dim_dark),
        surfaceContainerLowest = pick(SystemColor.system_surface_container_lowest_light, SystemColor.system_surface_container_lowest_dark),
        surfaceContainerLow = pick(SystemColor.system_surface_container_low_light, SystemColor.system_surface_container_low_dark),
        surfaceContainer = pick(SystemColor.system_surface_container_light, SystemColor.system_surface_container_dark),
        surfaceContainerHigh = pick(SystemColor.system_surface_container_high_light, SystemColor.system_surface_container_high_dark),
        surfaceContainerHighest = pick(
            SystemColor.system_surface_container_highest_light,
            SystemColor.system_surface_container_highest_dark,
        ),
    )
}

// Android 12 和 13 只提供五组色阶。缺少的表面层级在相邻中性色间插值，错误色沿用 Mochi 默认值。
@RequiresApi(31)
private fun Resources.systemTones(dark: Boolean): MochiColorScheme {
    fun pick(lightId: Int, darkId: Int) = readColor(if (dark) darkId else lightId)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val primary = pick(SystemColor.system_accent1_600, SystemColor.system_accent1_200)
    val white = readColor(SystemColor.system_neutral1_0)
    val nearlyWhite = readColor(SystemColor.system_neutral1_10)
    val pale = readColor(SystemColor.system_neutral1_50)
    val light = readColor(SystemColor.system_neutral1_100)
    val dim = readColor(SystemColor.system_neutral1_200)
    val deep = readColor(SystemColor.system_neutral1_800)
    val charcoal = readColor(SystemColor.system_neutral1_900)
    val black = readColor(SystemColor.system_neutral1_1000)
    val surface = if (dark) lerp(black, charcoal, 0.78f) else lerp(nearlyWhite, pale, 0.25f)
    val onSurface = if (dark) light else charcoal
    return base.copy(
        primary = primary,
        onPrimary = pick(SystemColor.system_accent1_0, SystemColor.system_accent1_800),
        primaryContainer = pick(SystemColor.system_accent1_100, SystemColor.system_accent1_700),
        onPrimaryContainer = pick(SystemColor.system_accent1_900, SystemColor.system_accent1_100),
        inversePrimary = pick(SystemColor.system_accent1_200, SystemColor.system_accent1_600),
        secondary = pick(SystemColor.system_accent2_600, SystemColor.system_accent2_200),
        onSecondary = pick(SystemColor.system_accent2_0, SystemColor.system_accent2_800),
        secondaryContainer = pick(SystemColor.system_accent2_100, SystemColor.system_accent2_700),
        onSecondaryContainer = pick(SystemColor.system_accent2_900, SystemColor.system_accent2_100),
        tertiary = pick(SystemColor.system_accent3_600, SystemColor.system_accent3_200),
        onTertiary = pick(SystemColor.system_accent3_0, SystemColor.system_accent3_800),
        tertiaryContainer = pick(SystemColor.system_accent3_100, SystemColor.system_accent3_700),
        onTertiaryContainer = pick(SystemColor.system_accent3_900, SystemColor.system_accent3_100),
        background = surface,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = pick(SystemColor.system_neutral2_100, SystemColor.system_neutral2_700),
        onSurfaceVariant = pick(SystemColor.system_neutral2_700, SystemColor.system_neutral2_200),
        surfaceTint = primary,
        inverseSurface = if (dark) light else deep,
        inverseOnSurface = if (dark) deep else pale,
        outline = pick(SystemColor.system_neutral2_500, SystemColor.system_neutral2_400),
        outlineVariant = pick(SystemColor.system_neutral2_200, SystemColor.system_neutral2_700),
        scrim = black,
        shadow = black,
        surfaceBright = if (dark) lerp(deep, readColor(SystemColor.system_neutral1_700), 0.42f) else surface,
        surfaceDim = if (dark) surface else lerp(light, dim, 0.3f),
        surfaceContainerLowest = if (dark) lerp(black, charcoal, 0.66f) else white,
        surfaceContainerLow = if (dark) charcoal else lerp(nearlyWhite, pale, 0.75f),
        surfaceContainer = if (dark) lerp(charcoal, deep, 0.22f) else lerp(pale, light, 0.2f),
        surfaceContainerHigh = if (dark) lerp(charcoal, deep, 0.72f) else lerp(pale, light, 0.6f),
        surfaceContainerHighest = if (dark) lerp(deep, readColor(SystemColor.system_neutral1_700), 0.22f) else light,
    )
}
