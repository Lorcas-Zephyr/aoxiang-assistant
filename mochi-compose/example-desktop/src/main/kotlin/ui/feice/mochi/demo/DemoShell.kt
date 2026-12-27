// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import ui.feice.mochi.demo.catalog.DesktopWindowShortcuts
import ui.feice.mochi.demo.onboarding.OnboardingLayer
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.window.MochiWindowControlLabels

/** 桌面示例窗口的外壳状态，JVM 版与 Windows 原生版共用。 */
@Stable
internal class DemoShellState(val appearance: DemoAppearance, val reveal: MochiThemeRevealState, val startRoute: String?) {
    var noticeDismissed by mutableStateOf(false)

    val showNotice: Boolean
        get() = !noticeDismissed && !appearance.hideNotice && !appearance.onboarding

    /** 引导或提示盖住正文时，正文不接收焦点与快捷键。 */
    val covered: Boolean
        get() = startRoute == null && (appearance.onboarding || showNotice)
}

@Composable
internal fun rememberDemoShellState(startRoute: String?): DemoShellState {
    val appearance = rememberDemoAppearance()
    if (startRoute != null && appearance.onboarding) {
        appearance.onboarding = false
        appearance.hideNotice = true
    }
    val reveal = rememberMochiThemeRevealState()
    appearance.reveal = reveal
    return remember(appearance, reveal, startRoute) { DemoShellState(appearance, reveal, startRoute) }
}

@Composable
internal fun demoWindowLabels(): MochiWindowControlLabels = key(DemoLanguage.locale) {
    MochiWindowControlLabels(
        back = tr("返回"),
        close = tr("关闭", "Close", "Cerrar"),
        minimize = tr("最小化", "Minimize", "Minimizar"),
        maximize = tr("最大化", "Maximize", "Maximizar"),
        restore = tr("还原", "Restore", "Restaurar"),
    )
}

/** 揭开转场包在主题与窗口外壳最外层，换主题时整窗（含标题栏、红绿灯与引导层）同步揭开。 */
@Composable
internal fun DemoShellDecorator(shell: DemoShellState, content: @Composable () -> Unit) {
    MochiThemeRevealHost(shell.reveal, Modifier.fillMaxSize()) {
        DemoTheme(shell.appearance) {
            content()
        }
    }
}

@Composable
internal fun DemoShellContent(shell: DemoShellState, navigateBack: () -> Boolean) {
    LaunchedEffect(Unit) {
        MochiLucide.preload()
    }
    SideEffect {
        DesktopWindowShortcuts.bindWindowBack(navigateBack)
    }
    val covered = shell.covered
    Box(Modifier.fillMaxSize()) {
        key(DemoLanguage.locale) {
            DemoApp(
                controller = shell.appearance.controller,
                modifier = if (covered) {
                    Modifier.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()
                } else {
                    Modifier
                },
                initialRoute = shell.startRoute ?: "home",
                shortcutsEnabled = !covered,
            )
            if (shell.startRoute == null) {
                OnboardingLayer(shell.appearance)
                DemoNotice(shell.appearance, shell.showNotice) { shell.noticeDismissed = true }
            }
        }
    }
}
