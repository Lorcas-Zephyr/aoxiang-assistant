// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.supportsWallpaperColors
import ui.feice.mochi.demo.theme.ThemeColorPalette
import ui.feice.mochi.demo.theme.ThemeSurfaceLevels
import ui.feice.mochi.demo.tr
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.dynamicMochiColorScheme
import ui.feice.mochi.theme.lightColorScheme

/** 对比系统资源和默认色板，预览不改变应用配色。 */
@Composable
fun ColorMigrationPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var source by rememberSaveable { mutableIntStateOf(if (supportsWallpaperColors) 0 else 1) }
    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSettingsSection(title = null) {
                Toggles(
                    tr("配色"),
                    buildList {
                        if (supportsWallpaperColors) add(tr("壁纸取色") to 0)
                        add("Mochi" to 1)
                        add(tr("当前主题", "Current theme", "Tema actual") to 2)
                    },
                    source,
                    stackWhenNarrow = true,
                ) { source = it }
            }
        }
        panel {
            val current = MochiTheme.colorScheme
            val target = when (source) {
                0 -> dynamicMochiColorScheme(current.isDark)
                1 -> if (current.isDark) darkColorScheme() else lightColorScheme()
                else -> current
            }
            MochiHostTheme(
                colors = animateMochiColorScheme(target, animate = !mochiReduceMotion()),
                textStyles = MochiTheme.textStyles,
                shapes = MochiTheme.shapes,
            ) {
                ThemeColorPalette(tr("主题色板"))
                ThemeSurfaceLevels(tr("表面层级"))
            }
        }
    }
}
