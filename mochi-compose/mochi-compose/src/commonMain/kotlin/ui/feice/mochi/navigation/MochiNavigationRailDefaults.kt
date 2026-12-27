// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiTabBarBehavior
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiTheme

/** 常驻侧栏的容器与排布样式。 */
public enum class MochiNavigationRailStyle {
    /** 紧贴屏幕边缘，占满整个高度。 */
    Docked,

    /** 浮在内容旁边，垂直居中。 */
    Floating,
}

/** 常驻侧栏的选中块形状。 */
public enum class MochiNavigationRailIndicator {
    /** 方块，包住图标和文字。 */
    Tile,

    /** 胶囊，只包住图标。 */
    Pill,
}

/**
 * 侧边导航栏的一套样式。常用的几种见 [MochiNavigationRailDefaults]。
 *
 * @property style 紧贴屏幕边缘还是浮在内容旁边。
 * @property indicator 选中背景只包住图标，还是同时包住图标和文字。
 * @property solidSelected 选中项是否有底色。为 `false` 时只改变图标和文字颜色。
 * @property behavior 尺寸、文字显示方式和动画。
 */
@Immutable
public data class MochiNavigationRailPreset(
    val style: MochiNavigationRailStyle,
    val indicator: MochiNavigationRailIndicator,
    val solidSelected: Boolean,
    val behavior: MochiTabBarBehavior,
)

/** 常驻侧栏的几何尺寸、具名预设、默认外观与配色。 */
public object MochiNavigationRailDefaults {
    /** 默认样式，紧贴屏幕边缘。 */
    public val Style: MochiNavigationRailStyle = MochiNavigationRailStyle.Docked

    /** 默认选中块形状（与底栏同源的原尺寸胶囊）。 */
    public val Indicator: MochiNavigationRailIndicator = MochiNavigationRailIndicator.Pill

    /** 默认是否采用与底栏一致的实心 `secondaryContainer` 底块表达选中项。 */
    public const val SolidSelected: Boolean = true

    /**
     * 常驻侧栏默认交互与文字显示配置：默认仅选中项显示标签（`selectedLabelOnly = true`），
     * 物理拉伸与触感规则直接复用 [MochiTabBarDefaults.behavior]。
     */
    public fun behavior(showLabels: Boolean = true, selectedLabelOnly: Boolean = true): MochiTabBarBehavior = if (showLabels) {
        MochiTabBarDefaults.behavior(selectedLabelOnly = selectedLabelOnly)
    } else {
        MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = false)
    }

    /** 预设 1（默认）：底栏同款胶囊——贴边通高、`56×32dp` 原尺寸胶囊、实心选中底块、仅选中项显示文字。 */
    public val PillPreset: MochiNavigationRailPreset = MochiNavigationRailPreset(
        style = MochiNavigationRailStyle.Docked,
        indicator = MochiNavigationRailIndicator.Pill,
        solidSelected = true,
        behavior = behavior(showLabels = true, selectedLabelOnly = true),
    )

    /** 选中背景为方块，同时包住图标和文字，所有项都显示文字。 */
    public val TilePreset: MochiNavigationRailPreset = MochiNavigationRailPreset(
        style = MochiNavigationRailStyle.Docked,
        indicator = MochiNavigationRailIndicator.Tile,
        solidSelected = true,
        behavior = behavior(showLabels = true, selectedLabelOnly = false),
    )

    /** 预设 3：悬浮包裹——垂直居中的悬浮同心容器（与底栏共用 `raised` 阴影或液态玻璃材质）+ 底栏同款胶囊 + 仅选中项显示文字。 */
    public val FloatingPreset: MochiNavigationRailPreset = MochiNavigationRailPreset(
        style = MochiNavigationRailStyle.Floating,
        indicator = MochiNavigationRailIndicator.Pill,
        solidSelected = true,
        behavior = behavior(showLabels = true, selectedLabelOnly = true),
    )

    /** 预设 4：纯图标——贴边通高、原尺寸胶囊居中、隐藏全部标签文字。 */
    public val IconOnlyPreset: MochiNavigationRailPreset = MochiNavigationRailPreset(
        style = MochiNavigationRailStyle.Docked,
        indicator = MochiNavigationRailIndicator.Pill,
        solidSelected = true,
        behavior = MochiTabBarDefaults.iconOnlyBehavior(),
    )

    /** 预设 5：强调色文字无底块——贴边通高、不绘制选中底块、以强调色高亮选中图标与文字。 */
    public val AccentOnlyPreset: MochiNavigationRailPreset = MochiNavigationRailPreset(
        style = MochiNavigationRailStyle.Docked,
        indicator = MochiNavigationRailIndicator.Pill,
        solidSelected = false,
        behavior = behavior(showLabels = true, selectedLabelOnly = true),
    )

    /** 默认预设（[PillPreset]）。 */
    public val DefaultPreset: MochiNavigationRailPreset = PillPreset

    /** 默认宽度，可用外层 width 调整。 */
    public val Width: Dp = 88.dp

    /** 每个目的地的最小高度。 */
    public val MinItemHeight: Dp = 52.dp

    /** 方块选中指示器的宽度。 */
    public val TileWidth: Dp = 64.dp

    /** 带文字时方块选中指示器的基准高度。 */
    public val TileHeight: Dp = 60.dp

    /** 仅图标时方块选中指示器的高度。 */
    public val TileIconOnlyHeight: Dp = 56.dp

    /** 方块选中背景的圆角半径。 */
    public val TileCornerRadius: Dp = 18.dp

    /** 胶囊选中指示器的宽度。 */
    public val IndicatorWidth: Dp = 56.dp

    /** 胶囊选中指示器的高度。 */
    public val IndicatorHeight: Dp = 32.dp

    /** 分组分隔线的宽度。 */
    public val DividerWidth: Dp = 32.dp

    /** 侧栏内容与边界的距离。 */
    public val Padding: Dp = 8.dp

    /**
     * 创建侧边导航栏的配色，默认与底部标签栏一致。
     *
     * @param solidSelected 选中项是否有底色。
     * @param style 紧贴边缘还是浮在内容旁边。
     */
    @Composable
    public fun colors(
        solidSelected: Boolean = SolidSelected,
        @Suppress("UNUSED_PARAMETER") style: MochiNavigationRailStyle = Style,
        container: Color = Color.Unspecified,
        indicator: Color = Color.Unspecified,
        selectedContent: Color = Color.Unspecified,
        content: Color = Color.Unspecified,
        shadow: Color = Color.Unspecified,
        badge: Color = Color.Unspecified,
        onBadge: Color = Color.Unspecified,
    ): MochiTabBarColors {
        val base = MochiTabBarDefaults.colors()
        val accent = LocalMochiControlPalette.current?.tabSelected?.takeIf { it.isSpecified }
            ?: MochiTheme.colorScheme.primary
        val resolvedContainer = if (container.isSpecified) container else base.container
        val resolvedIndicator = when {
            indicator.isSpecified -> indicator
            solidSelected -> base.indicator
            else -> Color.Transparent
        }
        val resolvedSelectedContent = when {
            selectedContent.isSpecified -> selectedContent
            solidSelected -> base.selectedContent
            else -> accent
        }
        val resolvedContent = if (content.isSpecified) content else base.content
        val resolvedShadow = if (shadow.isSpecified) shadow else base.shadow
        val resolvedBadge = if (badge.isSpecified) badge else base.badge
        val resolvedOnBadge = if (onBadge.isSpecified) onBadge else base.onBadge
        return remember(
            resolvedContainer,
            resolvedIndicator,
            resolvedSelectedContent,
            resolvedContent,
            resolvedShadow,
            resolvedBadge,
            resolvedOnBadge,
        ) {
            MochiTabBarColors(
                container = resolvedContainer,
                indicator = resolvedIndicator,
                selectedContent = resolvedSelectedContent,
                content = resolvedContent,
                shadow = resolvedShadow,
                badge = resolvedBadge,
                onBadge = resolvedOnBadge,
            )
        }
    }
}
