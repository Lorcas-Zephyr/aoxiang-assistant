// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.demo.tablet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDefaults
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetPresentation
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.demo.catalog.CatalogSearchRoute
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.pages.HapticPreviewRoute
import ui.feice.mochi.demo.theme.GlassPresetRoute
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.navigation.LocalMochiTitleBarReservation
import ui.feice.mochi.theme.LocalContentColor

private val LocalPanelClose = staticCompositionLocalOf<(() -> Unit)?> { null }

internal fun isTabletPanel(route: String): Boolean = when (route) {
    CatalogSearchRoute, "about", GlassPresetRoute, HapticPreviewRoute -> true
    else -> false
}

// 居中面板只有一个停靠位置，不进入手机抽屉的半屏、全屏换档分支。
@Composable
internal fun rememberTabletPanelState(): MochiSheetState = rememberMochiSheetState(listOf(MochiSheetDetent.Medium))

@Composable
internal fun TabletTaskPanel(navigation: TabletNavigation, content: @Composable (String) -> Unit) {
    val sheet = navigation.sheet
    val compact = navigation.panelRoute == HapticPreviewRoute
    MochiSheet(
        state = sheet,
        liftCenteredOnIme = navigation.panelRoute != CatalogSearchRoute,
        onDismiss = navigation::dismissed,
        grabber = false,
        presentation = MochiSheetPresentation.Centered,
        centeredMaxWidth = if (compact) 460.dp else MochiSheetDefaults.CenteredMaxWidth,
        centeredMaxHeight = if (compact) 404.dp else MochiSheetDefaults.CenteredMaxHeight,
    ) {
        val route = navigation.panelRoute ?: return@MochiSheet
        CompositionLocalProvider(
            LocalPanelClose provides sheet::hide,
            LocalMochiTitleBarReservation provides null,
        ) {
            MochiBlurCrossfade(route) { destination -> content(destination) }
        }
    }
}

@Composable
internal fun TabletPanelCloseButton() {
    val close = LocalPanelClose.current ?: return
    MochiBarIconButton(
        onClick = close,
        navId = "panel.close",
        contentKey = DemoIcons.CLOSE,
        modifier = Modifier.semantics { contentDescription = tr("关闭", "Close", "Cerrar") },
    ) { Glyph(DemoIcons.CLOSE, LocalContentColor.current) }
}
