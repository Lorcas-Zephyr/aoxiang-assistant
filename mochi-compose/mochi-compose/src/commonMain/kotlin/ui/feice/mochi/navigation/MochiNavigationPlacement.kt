// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiDefaults

/** 应用的主导航放在哪里、占多少地方。 */
public enum class MochiNavigationPlacement {
    /** 底部标签栏，适合手机和较窄的窗口。 */
    BottomBar,

    /** 窄侧栏 [MochiNavigationRail]，只显示几个主要页面。 */
    Rail,

    /** 宽侧栏，可以显示完整目录。 */
    Sidebar,
}

/** 按场景挑选主导航的规则。 */
public object MochiNavigationPlacementDefaults {
    /** 计算是否放得下宽侧栏时使用的默认宽度，已包含两侧留白。 */
    public val SidebarWidth: Dp = 320.dp

    /**
     * 根据窗口宽度决定主要导航放在哪里：窄屏用底栏，较宽时用窄侧栏，空间充足且目录需要一直显示时用宽侧栏。
     *
     * @param availableWidth 可用宽度，应减去左右安全区，可以用 [MochiDefaults.availableWidth]。
     * @param hasDirectory 除主要页面外，是否还有需要随时切换的目录，例如邮件文件夹或播放列表。
     * @param preferred 应用指定的位置。空间不足时仍会使用底栏。
     * @param sidebarWidth 宽侧栏需要的宽度。
     */
    public fun resolve(
        availableWidth: Dp,
        hasDirectory: Boolean = false,
        preferred: MochiNavigationPlacement? = null,
        sidebarWidth: Dp = SidebarWidth,
    ): MochiNavigationPlacement = when {
        availableWidth < MochiDefaults.MediumWidth -> MochiNavigationPlacement.BottomBar
        preferred != null -> preferred
        hasDirectory && availableWidth - sidebarWidth >= MochiDefaults.ExpandedWidth -> MochiNavigationPlacement.Sidebar
        else -> MochiNavigationPlacement.Rail
    }
}
