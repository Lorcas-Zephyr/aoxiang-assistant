// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // Deliberate theme token, like LocalMochiControlPalette.

package ui.feice.mochi.ios

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette

/**
 * iOS 系统颜色，名称与 UIKit 的系统颜色对应。在 [MochiIosTheme] 里用 [LocalIosPalette] 读取。
 *
 * 大多数情况使用 `MochiTheme.colorScheme` 即可，只有需要系统红、系统蓝等具体颜色时才用它。
 * 分隔线、填充色和次要文字是半透明的，叠在不同背景上会有不同效果。
 */
@Immutable
public data class IosPalette(
    /** 系统色（systemRed …） */
    val red: Color,
    val orange: Color,
    val yellow: Color,
    val green: Color,
    val mint: Color,
    val teal: Color,
    val cyan: Color,
    val blue: Color,
    val indigo: Color,
    val purple: Color,
    val pink: Color,
    val brown: Color,
    /** 灰阶（systemGray … systemGray6） */
    val gray: Color,
    val gray2: Color,
    val gray3: Color,
    val gray4: Color,
    val gray5: Color,
    val gray6: Color,
    /** 默认强调色（tintColor，就是系统蓝） */
    val tint: Color,
    /** 文字四级：label、secondaryLabel、tertiaryLabel、quaternaryLabel（后三级半透明） */
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val quaternaryLabel: Color,
    /** 输入框占位文字 */
    val placeholderText: Color,
    /** 链接（还是旧的 #007AFF） */
    val link: Color,
    /** 分隔线：半透明的 separator、不透明的 opaqueSeparator */
    val separator: Color,
    val opaqueSeparator: Color,
    /** 普通页面背景三级（systemBackground …） */
    val background: Color,
    val secondaryBackground: Color,
    val tertiaryBackground: Color,
    /** 分组页面背景三级（systemGroupedBackground …） */
    val groupedBackground: Color,
    val secondaryGroupedBackground: Color,
    val tertiaryGroupedBackground: Color,
    /** 填充四级（systemFill … quaternarySystemFill，都半透明） */
    val fill: Color,
    val secondaryFill: Color,
    val tertiaryFill: Color,
    val quaternaryFill: Color,
) {
    /** 按深浅色和对比度取得系统颜色。 */
    public companion object {
        /** 浅色外观的标准色板。 */
        public val Light: IosPalette = IosPalette(
            red = Color(0xFFFF383C),
            orange = Color(0xFFFF8D28),
            yellow = Color(0xFFFFCC00),
            green = Color(0xFF34C759),
            mint = Color(0xFF00C8B3),
            teal = Color(0xFF00C3D0),
            cyan = Color(0xFF00C0E8),
            blue = Color(0xFF0088FF),
            indigo = Color(0xFF6155F5),
            purple = Color(0xFFCB30E0),
            pink = Color(0xFFFF2D55),
            brown = Color(0xFFAC7F5E),
            gray = Color(0xFF8E8E93),
            gray2 = Color(0xFFAEAEB2),
            gray3 = Color(0xFFC7C7CC),
            gray4 = Color(0xFFD1D1D6),
            gray5 = Color(0xFFE5E5EA),
            gray6 = Color(0xFFF2F2F7),
            tint = Color(0xFF0088FF),
            label = Color(0xFF000000),
            secondaryLabel = Color(0x993C3C43),
            tertiaryLabel = Color(0x4C3C3C43),
            quaternaryLabel = Color(0x2D3C3C43),
            placeholderText = Color(0x4C3C3C43),
            link = Color(0xFF007AFF),
            separator = Color(0x1F3C3C43),
            opaqueSeparator = Color(0xFFC6C6C8),
            background = Color(0xFFFFFFFF),
            secondaryBackground = Color(0xFFF2F2F7),
            tertiaryBackground = Color(0xFFFFFFFF),
            groupedBackground = Color(0xFFF2F2F7),
            secondaryGroupedBackground = Color(0xFFFFFFFF),
            tertiaryGroupedBackground = Color(0xFFF2F2F7),
            fill = Color(0x33787880),
            secondaryFill = Color(0x29787880),
            tertiaryFill = Color(0x1F767680),
            quaternaryFill = Color(0x14747480),
        )

        /** 深色外观的基础表面色板。 */
        public val Dark: IosPalette = IosPalette(
            red = Color(0xFFFF4245),
            orange = Color(0xFFFF9230),
            yellow = Color(0xFFFFD600),
            green = Color(0xFF30D158),
            mint = Color(0xFF00DAC3),
            teal = Color(0xFF00D2E0),
            cyan = Color(0xFF3CD3FE),
            blue = Color(0xFF0091FF),
            indigo = Color(0xFF6D7CFF),
            purple = Color(0xFFDB34F2),
            pink = Color(0xFFFF375F),
            brown = Color(0xFFB78A66),
            gray = Color(0xFF8E8E93),
            gray2 = Color(0xFF636366),
            gray3 = Color(0xFF48484A),
            gray4 = Color(0xFF3A3A3C),
            gray5 = Color(0xFF2C2C2E),
            gray6 = Color(0xFF1C1C1E),
            tint = Color(0xFF0091FF),
            label = Color(0xFFFFFFFF),
            secondaryLabel = Color(0x99EBEBF5),
            tertiaryLabel = Color(0x4CEBEBF5),
            quaternaryLabel = Color(0x28EBEBF5),
            placeholderText = Color(0x4CEBEBF5),
            link = Color(0xFF0984FF),
            separator = Color(0x80545458),
            opaqueSeparator = Color(0xFF38383A),
            background = Color(0xFF000000),
            secondaryBackground = Color(0xFF1C1C1E),
            tertiaryBackground = Color(0xFF2C2C2E),
            groupedBackground = Color(0xFF000000),
            secondaryGroupedBackground = Color(0xFF1C1C1E),
            tertiaryGroupedBackground = Color(0xFF2C2C2E),
            fill = Color(0x5C787880),
            secondaryFill = Color(0x52787880),
            tertiaryFill = Color(0x3D767680),
            quaternaryFill = Color(0x2E767680),
        )

        /** 深色外观中用于浮层的色板。 */
        public val DarkElevated: IosPalette = IosPalette(
            red = Color(0xFFFF4245),
            orange = Color(0xFFFF9230),
            yellow = Color(0xFFFFD600),
            green = Color(0xFF30D158),
            mint = Color(0xFF00DAC3),
            teal = Color(0xFF00D2E0),
            cyan = Color(0xFF3CD3FE),
            blue = Color(0xFF0091FF),
            indigo = Color(0xFF6D7CFF),
            purple = Color(0xFFDB34F2),
            pink = Color(0xFFFF375F),
            brown = Color(0xFFB78A66),
            gray = Color(0xFF8E8E93),
            gray2 = Color(0xFF636366),
            gray3 = Color(0xFF48484A),
            gray4 = Color(0xFF3A3A3C),
            gray5 = Color(0xFF2C2C2E),
            gray6 = Color(0xFF1C1C1E),
            tint = Color(0xFF0091FF),
            label = Color(0xFFFFFFFF),
            secondaryLabel = Color(0x99EBEBF5),
            tertiaryLabel = Color(0x4CEBEBF5),
            quaternaryLabel = Color(0x28EBEBF5),
            placeholderText = Color(0x4CEBEBF5),
            link = Color(0xFF0984FF),
            separator = Color(0x80545458),
            opaqueSeparator = Color(0xFF38383A),
            background = Color(0xFF1C1C1E),
            secondaryBackground = Color(0xFF2C2C2E),
            tertiaryBackground = Color(0xFF3A3A3C),
            groupedBackground = Color(0xFF1C1C1E),
            secondaryGroupedBackground = Color(0xFF2C2C2E),
            tertiaryGroupedBackground = Color(0xFF3A3A3C),
            fill = Color(0x5C787880),
            secondaryFill = Color(0x52787880),
            tertiaryFill = Color(0x3D767680),
            quaternaryFill = Color(0x2E767680),
        )

        /** 浅色外观启用高对比度时的色板。 */
        public val LightHighContrast: IosPalette = IosPalette(
            red = Color(0xFFE9152D),
            orange = Color(0xFFC55300),
            yellow = Color(0xFFA16A00),
            green = Color(0xFF008932),
            mint = Color(0xFF008575),
            teal = Color(0xFF008198),
            cyan = Color(0xFF007EAE),
            blue = Color(0xFF1E6EF4),
            indigo = Color(0xFF564ADE),
            purple = Color(0xFFB02FC2),
            pink = Color(0xFFE7124D),
            brown = Color(0xFF956D51),
            gray = Color(0xFF6C6C70),
            gray2 = Color(0xFF8E8E93),
            gray3 = Color(0xFFAEAEB2),
            gray4 = Color(0xFFBCBCC0),
            gray5 = Color(0xFFD8D8DC),
            gray6 = Color(0xFFEBEBF0),
            tint = Color(0xFF1E6EF4),
            label = Color(0xFF000000),
            secondaryLabel = Color(0xCC3C3C43),
            tertiaryLabel = Color(0xB23C3C43),
            quaternaryLabel = Color(0x8C3C3C43),
            placeholderText = Color(0xB23C3C43),
            link = Color(0xFF007AFF),
            separator = Color(0x1F3C3C43),
            opaqueSeparator = Color(0xFFC6C6C8),
            background = Color(0xFFFFFFFF),
            secondaryBackground = Color(0xFFEBEBF0),
            tertiaryBackground = Color(0xFFFFFFFF),
            groupedBackground = Color(0xFFEBEBF0),
            secondaryGroupedBackground = Color(0xFFFFFFFF),
            tertiaryGroupedBackground = Color(0xFFEBEBF0),
            fill = Color(0x47787880),
            secondaryFill = Color(0x3D787880),
            tertiaryFill = Color(0x33767680),
            quaternaryFill = Color(0x29747480),
        )

        /** 深色外观启用高对比度时的基础表面色板。 */
        public val DarkHighContrast: IosPalette = IosPalette(
            red = Color(0xFFFF6165),
            orange = Color(0xFFFFA056),
            yellow = Color(0xFFFEDF43),
            green = Color(0xFF4AD968),
            mint = Color(0xFF54DFCB),
            teal = Color(0xFF3BDDEC),
            cyan = Color(0xFF6DD9FF),
            blue = Color(0xFF5CB8FF),
            indigo = Color(0xFFA7AAFF),
            purple = Color(0xFFEA8DFF),
            pink = Color(0xFFFF8AC4),
            brown = Color(0xFFDBA679),
            gray = Color(0xFFAEAEB2),
            gray2 = Color(0xFF7C7C80),
            gray3 = Color(0xFF545456),
            gray4 = Color(0xFF444446),
            gray5 = Color(0xFF363638),
            gray6 = Color(0xFF242426),
            tint = Color(0xFF5CB8FF),
            label = Color(0xFFFFFFFF),
            secondaryLabel = Color(0xB2EBEBF5),
            tertiaryLabel = Color(0x8CEBEBF5),
            quaternaryLabel = Color(0x66EBEBF5),
            placeholderText = Color(0x8CEBEBF5),
            link = Color(0xFF0984FF),
            separator = Color(0x80545458),
            opaqueSeparator = Color(0xFF38383A),
            background = Color(0xFF000000),
            secondaryBackground = Color(0xFF242426),
            tertiaryBackground = Color(0xFF363638),
            groupedBackground = Color(0xFF000000),
            secondaryGroupedBackground = Color(0xFF242426),
            tertiaryGroupedBackground = Color(0xFF363638),
            fill = Color(0x70787880),
            secondaryFill = Color(0x66787880),
            tertiaryFill = Color(0x52767680),
            quaternaryFill = Color(0x42767680),
        )

        /** 深色外观启用高对比度时的浮层色板。 */
        public val DarkHighContrastElevated: IosPalette = IosPalette(
            red = Color(0xFFFF6165),
            orange = Color(0xFFFFA056),
            yellow = Color(0xFFFEDF43),
            green = Color(0xFF4AD968),
            mint = Color(0xFF54DFCB),
            teal = Color(0xFF3BDDEC),
            cyan = Color(0xFF6DD9FF),
            blue = Color(0xFF5CB8FF),
            indigo = Color(0xFFA7AAFF),
            purple = Color(0xFFEA8DFF),
            pink = Color(0xFFFF8AC4),
            brown = Color(0xFFDBA679),
            gray = Color(0xFFAEAEB2),
            gray2 = Color(0xFF7C7C80),
            gray3 = Color(0xFF545456),
            gray4 = Color(0xFF444446),
            gray5 = Color(0xFF363638),
            gray6 = Color(0xFF242426),
            tint = Color(0xFF5CB8FF),
            label = Color(0xFFFFFFFF),
            secondaryLabel = Color(0xB2EBEBF5),
            tertiaryLabel = Color(0x8CEBEBF5),
            quaternaryLabel = Color(0x66EBEBF5),
            placeholderText = Color(0x8CEBEBF5),
            link = Color(0xFF0984FF),
            separator = Color(0x80545458),
            opaqueSeparator = Color(0xFF38383A),
            background = Color(0xFF242426),
            secondaryBackground = Color(0xFF363638),
            tertiaryBackground = Color(0xFF444446),
            groupedBackground = Color(0xFF242426),
            secondaryGroupedBackground = Color(0xFF363638),
            tertiaryGroupedBackground = Color(0xFF444446),
            fill = Color(0x70787880),
            secondaryFill = Color(0x66787880),
            tertiaryFill = Color(0x52767680),
            quaternaryFill = Color(0x42767680),
        )

        /**
         * 取得一套系统颜色。
         *
         * @param isDark 是否为深色。
         * @param highContrast 是否使用高对比度版本。
         * @param elevated 是否用于面板、菜单等浮起的界面，深色时背景会更亮一些。
         * @param pureBlackDark 深色时背景是否使用纯黑。
         */
        public fun of(
            isDark: Boolean,
            highContrast: Boolean = false,
            elevated: Boolean = false,
            pureBlackDark: Boolean = true,
        ): IosPalette = when {
            !isDark -> if (highContrast) LightHighContrast else Light

            highContrast -> when {
                elevated -> DarkHighContrastElevated
                pureBlackDark -> DarkHighContrast
                else -> DarkHighContrastLayered
            }

            else -> when {
                elevated -> DarkElevated
                pureBlackDark -> Dark
                else -> DarkLayered
            }
        }

        @Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
        public fun of(isDark: Boolean, highContrast: Boolean = false, elevated: Boolean = false): IosPalette =
            of(isDark = isDark, highContrast = highContrast, elevated = elevated, pureBlackDark = true)
    }
}

private val DarkLayered: IosPalette = IosPalette.Dark.copy(
    background = Color(0xFF131316),
    secondaryBackground = Color(0xFF222225),
    tertiaryBackground = Color(0xFF2C2C2E),
    groupedBackground = Color(0xFF131316),
    secondaryGroupedBackground = Color(0xFF222225),
    tertiaryGroupedBackground = Color(0xFF2C2C2E),
)

private val DarkHighContrastLayered: IosPalette = IosPalette.DarkHighContrast.copy(
    background = Color(0xFF151518),
    secondaryBackground = Color(0xFF27272A),
    tertiaryBackground = Color(0xFF363638),
    groupedBackground = Color(0xFF151518),
    secondaryGroupedBackground = Color(0xFF27272A),
    tertiaryGroupedBackground = Color(0xFF363638),
)

/** 当前主题的 iOS 系统颜色，由 [MochiIosTheme] 提供。 */
public val LocalIosPalette: androidx.compose.runtime.ProvidableCompositionLocal<IosPalette> = staticCompositionLocalOf { IosPalette.Light }

/** iOS 三种常用按钮的底色：强调色、浅强调色和灰色。 */
public object IosButtonColors {
    /** 按强调色 [color] 生成按钮底色，浅色不透明度为 18%，深色为 25%。 */
    public fun tinted(color: Color, isDark: Boolean): Color = color.copy(alpha = if (isDark) 0.25f else 0.18f)
}

/** 开关：白色拇指，打开是系统绿，关闭是浅灰轨道；控件底槽用 tertiarySystemFill */
public fun iosControlPalette(isDark: Boolean, highContrast: Boolean = false): MochiControlPalette = when {
    !isDark -> if (highContrast) IosControlLightHighContrast else IosControlLight
    highContrast -> IosControlDarkHighContrast
    else -> IosControlDark
}

private fun buildIosControlPalette(isDark: Boolean, highContrast: Boolean): MochiControlPalette {
    val p = IosPalette.of(isDark, highContrast)
    return MochiControlPalette(
        thumb = Color.White,
        inactiveTrack = if (isDark) Color(0xFF39393D) else Color(0xFFE9E9EA),
        switchTrack = p.green,
        fill = p.tertiaryFill,
        listDivider = p.separator,
    )
}

private val IosControlLight = buildIosControlPalette(isDark = false, highContrast = false)
private val IosControlDark = buildIosControlPalette(isDark = true, highContrast = false)
private val IosControlLightHighContrast = buildIosControlPalette(isDark = false, highContrast = true)
private val IosControlDarkHighContrast = buildIosControlPalette(isDark = true, highContrast = true)

/**
 * 用 iOS 系统颜色创建 Mochi 的配色。使用 [MochiIosTheme] 时已经设置好，自己组合主题时才需要。
 *
 * @param isDark 是否为深色。
 * @param highContrast 是否使用高对比度版本。
 * @param pureBlackDark 深色时背景是否使用纯黑。为 `false` 时使用深灰。
 */
public fun iosColorScheme(isDark: Boolean, highContrast: Boolean = false, pureBlackDark: Boolean = true): MochiColorScheme = when {
    !isDark -> if (highContrast) IosSchemeLightHighContrast else IosSchemeLight
    highContrast -> if (pureBlackDark) IosSchemeDarkHighContrast else IosSchemeDarkHighContrastLayered
    else -> if (pureBlackDark) IosSchemeDark else IosSchemeDarkLayered
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
public fun iosColorScheme(isDark: Boolean, highContrast: Boolean = false): MochiColorScheme =
    iosColorScheme(isDark = isDark, highContrast = highContrast, pureBlackDark = true)

private val IosSchemeLight = buildIosColorScheme(isDark = false, highContrast = false, pureBlackDark = true)
private val IosSchemeDark = buildIosColorScheme(isDark = true, highContrast = false, pureBlackDark = true)
private val IosSchemeDarkLayered = buildIosColorScheme(isDark = true, highContrast = false, pureBlackDark = false)
private val IosSchemeLightHighContrast = buildIosColorScheme(isDark = false, highContrast = true, pureBlackDark = true)
private val IosSchemeDarkHighContrast = buildIosColorScheme(isDark = true, highContrast = true, pureBlackDark = true)
private val IosSchemeDarkHighContrastLayered = buildIosColorScheme(isDark = true, highContrast = true, pureBlackDark = false)

private fun buildIosColorScheme(isDark: Boolean, highContrast: Boolean, pureBlackDark: Boolean): MochiColorScheme {
    val p = IosPalette.of(isDark, highContrast, elevated = false, pureBlackDark = pureBlackDark)
    val e = IosPalette.of(isDark, highContrast, elevated = true, pureBlackDark = pureBlackDark)
    val other = IosPalette.of(!isDark, highContrast, elevated = false, pureBlackDark = true)
    return MochiColorScheme(
        isDark = isDark,
        primary = p.tint,
        onPrimary = Color.White,
        primaryContainer = p.secondaryFill,
        onPrimaryContainer = p.label,
        inversePrimary = other.tint,
        secondary = p.gray,
        onSecondary = Color.White,
        secondaryContainer = p.secondaryFill,
        onSecondaryContainer = p.label,
        tertiary = p.indigo,
        onTertiary = Color.White,
        tertiaryContainer = p.tertiaryFill,
        onTertiaryContainer = p.label,
        background = p.groupedBackground,
        onBackground = p.label,
        surface = p.background,
        onSurface = p.label,
        surfaceVariant = p.secondaryBackground,
        onSurfaceVariant = p.secondaryLabel,
        surfaceTint = Color.Transparent,
        inverseSurface = other.secondaryGroupedBackground,
        inverseOnSurface = other.label,
        error = p.red,
        onError = Color.White,
        errorContainer = p.secondaryFill,
        onErrorContainer = p.red,
        outline = p.opaqueSeparator,
        outlineVariant = p.separator,
        scrim = Color.Black,
        shadow = Color.Black,
        surfaceBright = when {
            !isDark -> e.tertiaryBackground
            pureBlackDark -> e.tertiaryBackground
            highContrast -> Color(0xFF545456)
            else -> Color(0xFF48484A)
        },
        surfaceDim = if (isDark) p.background else p.gray5,
        // 分组规则：浅色 底 = surfaceContainer、卡片 = surfaceContainerLowest；深色 底 = background、卡片 = surfaceContainer
        surfaceContainerLowest = when {
            !isDark -> p.secondaryGroupedBackground
            pureBlackDark -> p.groupedBackground
            highContrast -> Color(0xFF0E0E10)
            else -> Color(0xFF0D0D0F)
        },
        surfaceContainerLow = when {
            !isDark -> e.background
            pureBlackDark -> e.background
            highContrast -> Color(0xFF202023)
            else -> Color(0xFF1C1C1E)
        },
        surfaceContainer = if (isDark) p.secondaryGroupedBackground else p.groupedBackground,
        surfaceContainerHigh = if (isDark) e.secondaryBackground else p.tertiaryGroupedBackground,
        surfaceContainerHighest = if (isDark) e.tertiaryBackground else p.gray5,
    )
}
