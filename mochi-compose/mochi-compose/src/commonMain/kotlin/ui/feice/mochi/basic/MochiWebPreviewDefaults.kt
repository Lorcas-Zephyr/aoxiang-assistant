// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * [MochiWebPreviewCard] 的配色令牌。
 *
 * @property container 网页视口区域的不透明底色
 * @property header 顶部紧凑地址头栏底色
 * @property domain 顶栏主域名文字颜色
 * @property subtitle 顶栏页面标题文字颜色
 * @property securityIcon HTTPS 加密锁与内联地球图标颜色
 * @property warningIcon 明文 HTTP 连接提示图标颜色
 * @property divider 顶栏底部分隔细线颜色
 * @property progress 顶栏加载进度条颜色
 */
@Immutable
public data class MochiWebPreviewColors(
    /** 卡片底色。 */
    public val container: Color,
    /** 顶部地址栏的底色。 */
    public val header: Color,
    /** 网站域名的颜色。 */
    public val domain: Color,
    /** 网页标题的颜色。 */
    public val subtitle: Color,
    /** 连接安全时图标的颜色。 */
    public val securityIcon: Color,
    /** 连接不安全时图标的颜色。 */
    public val warningIcon: Color,
    /** 地址栏下方分隔线的颜色。 */
    public val divider: Color,
    /** 加载进度条的颜色。 */
    public val progress: Color,
)

/** [MochiWebPreviewCard] 的默认尺寸与配色工厂 */
public object MochiWebPreviewDefaults {
    /** 卡片的默认宽度。 */
    public val Width: Dp = 348.dp

    /** 下方实时网页视口默认高度 */
    public val ViewportHeight: Dp = 400.dp

    /** 卡片的默认圆角半径。 */
    public val CornerRadius: Dp = 24.dp

    /** 顶部紧凑 Safari 风格地址栏高度 */
    public val HeaderHeight: Dp = 42.dp

    /** 顶栏底部加载进度条高度 */
    public val ProgressHeight: Dp = 2.dp

    /** 创建网页预览卡片的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.run {
            if (isDark) surfaceContainerLow else surfaceContainerLowest
        },
        header: Color = MochiTheme.colorScheme.run {
            if (isDark) surfaceContainer else surfaceContainerLow
        },
        domain: Color = MochiTheme.colorScheme.onSurface,
        subtitle: Color = MochiTheme.colorScheme.onSurfaceVariant,
        securityIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        warningIcon: Color = MochiTheme.colorScheme.error,
        divider: Color = MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        progress: Color = MochiTheme.colorScheme.primary,
    ): MochiWebPreviewColors = remember(
        container,
        header,
        domain,
        subtitle,
        securityIcon,
        warningIcon,
        divider,
        progress,
    ) {
        MochiWebPreviewColors(
            container = container,
            header = header,
            domain = domain,
            subtitle = subtitle,
            securityIcon = securityIcon,
            warningIcon = warningIcon,
            divider = divider,
            progress = progress,
        )
    }
}
