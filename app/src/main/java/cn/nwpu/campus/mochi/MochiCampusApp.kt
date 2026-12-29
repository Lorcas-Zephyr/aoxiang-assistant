package cn.nwpu.campus

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogDismissReason
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.mochiGlassMaterials

private const val ROUTE_TABS = "tabs"
private const val ROUTE_BUS = "bus"
const val ROUTE_SETTINGS_MANAGE = "settings/manage"
const val ROUTE_SETTINGS_APPEARANCE = "settings/appearance"
const val ROUTE_SETTINGS_NOTIFICATIONS = "settings/notifications"
const val ROUTE_SETTINGS_AUTOSYNC = "settings/autosync"
const val ROUTE_SETTINGS_SYNC = "settings/sync"
const val ROUTE_SETTINGS_PERMISSIONS = "settings/permissions"
const val ROUTE_SETTINGS_ABOUT = "settings/about"

@Composable
fun MochiCampusApp(ui: CampusUiController) {
    val snapshot = ui.snapshot
    val seedColor = remember(snapshot.prefs.themeColor) {
        parseHexColor(snapshot.prefs.themeColor, Color(0xFF2F80ED))
    }
    val colorSchemeMode = when {
        snapshot.prefs.monetEnabled && snapshot.prefs.darkMode -> ColorSchemeMode.MonetDark
        snapshot.prefs.monetEnabled -> ColorSchemeMode.MonetLight
        snapshot.prefs.darkMode -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.Light
    }
    val themeController = remember {
        ThemeController(
            colorSchemeMode = colorSchemeMode,
            keyColor = seedColor,
        )
    }
    LaunchedEffect(colorSchemeMode, seedColor) {
        themeController.colorSchemeMode = colorSchemeMode
        themeController.keyColor = seedColor
    }

    val materials = remember(snapshot.prefs.liquidGlass) {
        if (snapshot.prefs.liquidGlass) mochiGlassMaterials() else MochiMaterials()
    }

    MochiTheme(
        controller = themeController,
        materials = materials,
    ) {
        val nav = rememberMochiNavigator(ROUTE_TABS)
        val toast = rememberMochiToastState()

        val enabledTabs = remember(snapshot.prefs.mattersEnabled) {
            listOfNotNull(
                CampusTab.Home,
                CampusTab.Schedule,
                CampusTab.Grades,
                CampusTab.Matters.takeIf { snapshot.prefs.mattersEnabled },
                CampusTab.Settings,
            )
        }
        val initialTab = remember {
            val start = CampusTab.fromAndroidIndex(snapshot.prefs.startupTabIndex)
            if (start in enabledTabs) start else CampusTab.Home
        }
        var currentTab by rememberSaveable { mutableStateOf(initialTab) }
        val initialTabIdx = remember {
            enabledTabs.indexOf(initialTab).coerceAtLeast(0)
        }
        val tabState = rememberMochiTabScaffoldState(initialIndex = initialTabIdx)

        // 当开关「事项页面」动态增删底栏项时，按逻辑标签对齐索引，防止跳到其他页或重载。
        LaunchedEffect(enabledTabs) {
            val targetIdx = enabledTabs.indexOf(currentTab)
            if (targetIdx >= 0 && tabState.selectedIndex != targetIdx) {
                tabState.select(targetIdx)
            } else if (targetIdx < 0) {
                currentTab = CampusTab.Home
                if (tabState.selectedIndex != 0) tabState.select(0)
            }
        }

        LaunchedEffect(ui.toastMessage) {
            ui.toastMessage?.let { event ->
                toast.show(
                    title = event.title,
                    subtitle = event.subtitle,
                    durationMillis = event.durationMillis,
                )
            }
        }

        val openSettingsRoute: (String) -> Unit = remember(nav) {
            { route ->
                if (nav.current != route) {
                    nav.push(route)
                }
            }
        }
        val popNav: () -> Unit = remember(nav) { { nav.pop() } }

        LaunchedEffect(ui.requestedTabNonce) {
            if (ui.requestedTabNonce > 0 && ui.requestedTab >= 0) {
                val target = CampusTab.fromAndroidIndex(ui.requestedTab)
                if (target == CampusTab.Manage) {
                    val settingsIdx = enabledTabs.indexOf(CampusTab.Settings).coerceAtLeast(0)
                    currentTab = CampusTab.Settings
                    tabState.select(settingsIdx)
                    if (nav.current != ROUTE_TABS) nav.popTo(0)
                    nav.push(ROUTE_SETTINGS_MANAGE)
                } else {
                    val idx = enabledTabs.indexOf(target)
                    if (idx >= 0) {
                        currentTab = target
                        if (nav.current != ROUTE_TABS) nav.popTo(0)
                        tabState.select(idx)
                    }
                }
            }
        }

        LaunchedEffect(ui.openBusNonce) {
            if (ui.openBusNonce > 0 && nav.current != ROUTE_BUS) {
                nav.push(ROUTE_BUS)
            }
        }

        val openTab: (CampusTab) -> Unit = remember(enabledTabs, nav, tabState, ui) {
            { target ->
                if (target == CampusTab.Manage) {
                    openSettingsRoute(ROUTE_SETTINGS_MANAGE)
                } else {
                    val idx = enabledTabs.indexOf(target)
                    if (idx >= 0) {
                        currentTab = target
                        if (nav.current != ROUTE_TABS) nav.popTo(0)
                        tabState.select(idx)
                        ui.sendAction("tab", target.androidIndex.toString())
                    }
                }
            }
        }

        val openBus: () -> Unit = remember(nav, ui) {
            {
                if (nav.current != ROUTE_BUS) {
                    nav.push(ROUTE_BUS)
                    ui.sendAction("tab", "6")
                }
            }
        }

        val openManageFromSchedule: () -> Unit = remember(openSettingsRoute) {
            { openSettingsRoute(ROUTE_SETTINGS_MANAGE) }
        }

        val pendingBadge = snapshot.pendingTodoCount.takeIf { it > 0 }?.toString()
        val tabItems = remember(enabledTabs, pendingBadge) {
            enabledTabs.map { tab ->
                val iconName = when (tab) {
                    CampusTab.Home -> "house"
                    CampusTab.Schedule -> "calendar-days"
                    CampusTab.Grades -> "chart-bar"
                    CampusTab.Matters -> "list-todo"
                    CampusTab.Manage -> "layout-grid"
                    CampusTab.Settings -> "settings"
                }
                MochiTabItem(
                    label = tab.label,
                    selectedIcon = { tint ->
                        MochiLucideIcon(iconName, tint = tint, style = MochiIconStyle.Filled)
                    },
                    badge = if (tab == CampusTab.Matters) pendingBadge else null,
                ) { tint ->
                    MochiLucideIcon(iconName, tint = tint)
                }
            }.toImmutableList()
        }

        ProvideMochiOverscroll {
            Box(Modifier.fillMaxSize()) {
                MochiNavHost(
                    navigator = nav,
                    modifier = Modifier.fillMaxSize(),
                    windowGlass = snapshot.prefs.liquidGlass,
                ) { route ->
                    when (route) {
                        ROUTE_BUS -> BusScreen(
                            ui = ui,
                            onBack = {
                                nav.pop()
                                ui.sendAction("tab", currentTab.androidIndex.toString())
                            },
                        )

                        ROUTE_SETTINGS_MANAGE -> ManageScreen(
                            ui = ui,
                            onBack = popNav,
                        )

                        ROUTE_SETTINGS_APPEARANCE -> SettingsAppearancePage(
                            ui = ui,
                            onBack = popNav,
                        )

                        ROUTE_SETTINGS_NOTIFICATIONS -> SettingsNotificationsPage(
                            ui = ui,
                            onBack = popNav,
                        )

                        ROUTE_SETTINGS_AUTOSYNC -> SettingsAutoSyncPage(
                            ui = ui,
                            onBack = popNav,
                        )

                        ROUTE_SETTINGS_SYNC -> SettingsSyncPage(
                            ui = ui,
                            onBack = popNav,
                        )

                        ROUTE_SETTINGS_PERMISSIONS -> SettingsPermissionsPage(
                            ui = ui,
                            onBack = popNav,
                        )

                        ROUTE_SETTINGS_ABOUT -> SettingsAboutPage(
                            ui = ui,
                            onBack = popNav,
                        )

                        else -> MochiTabScaffold(
                            items = tabItems,
                            state = tabState,
                            swipeBetweenTabs = false,
                            collapseOnScroll = false,
                            onSelect = { index ->
                                val selected = enabledTabs.getOrNull(index) ?: CampusTab.Home
                                currentTab = selected
                                ui.sendAction("tab", selected.androidIndex.toString())
                            },
                        ) { index ->
                            when (enabledTabs.getOrNull(index) ?: CampusTab.Home) {
                                CampusTab.Home -> HomeScreen(
                                    ui = ui,
                                    onOpenTab = openTab,
                                    onOpenBus = openBus,
                                )

                                CampusTab.Schedule -> ScheduleScreen(
                                    ui = ui,
                                    onOpenManage = openManageFromSchedule,
                                )

                                CampusTab.Grades -> GradesScreen(ui = ui)

                                CampusTab.Matters -> MattersScreen(ui = ui)

                                CampusTab.Manage -> ManageScreen(ui = ui)

                                CampusTab.Settings -> SettingsScreen(
                                    ui = ui,
                                    onOpenSubpage = openSettingsRoute,
                                )
                            }
                        }
                    }
                }

                // Floating Sync Status Pill
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp),
                ) {
                    MochiBlurVisibility(visible = ui.syncStatus.isNotEmpty()) {
                        MochiSurface(
                            shape = MochiCapsule,
                            color = MochiTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = mochiPressIndication(MochiCapsule),
                                role = Role.Button,
                                onClick = { ui.sendAction("cancel") },
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MochiActivityIndicator(
                                    color = MochiTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = ui.syncStatus,
                                    style = MochiTheme.textStyles.footnote,
                                    color = MochiTheme.colorScheme.onPrimaryContainer,
                                )
                                MochiLucideIcon(
                                    name = "x",
                                    tint = MochiTheme.colorScheme.onPrimaryContainer,
                                    size = 16.dp,
                                    contentDescription = "取消同步",
                                )
                            }
                        }
                    }
                }

                MochiToastHost(toast)

                // Unified Mochi Dialogs for native MainActivity prompts (Update, Permissions, Account Locked, Login, SMS)
                NativeDecisionModalHost(ui)
                NativeCredentialsModalHost(ui)
                NativeSmsModalHost(ui)
            }
        }
    }
}

@Composable
private fun NativeDecisionModalHost(ui: CampusUiController) {
    val active = ui.decisionModal
    val modal = rememberRetained(active)
    val actions = remember(modal) {
        if (modal == null) {
            persistentListOf()
        } else if (modal.secondaryLabel.isNotBlank()) {
            persistentListOf(
                MochiDialogAction(modal.secondaryLabel, MochiDialogActionRole.Cancel) {
                    modal.onSecondary()
                },
                MochiDialogAction(modal.primaryLabel, MochiDialogActionRole.Primary) {
                    modal.onPrimary()
                },
            )
        } else {
            persistentListOf(
                MochiDialogAction(modal.primaryLabel.ifBlank { "知道了" }, MochiDialogActionRole.Primary) {
                    modal.onPrimary()
                },
            )
        }
    }
    val combinedMessage = remember(modal) {
        if (modal == null) null
        else listOf(modal.subtitle, modal.body).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null }
    }
    MochiDialog(
        visible = active != null,
        onDismissRequest = { ui.dismissDecisionModal() },
        title = modal?.title.orEmpty(),
        message = combinedMessage,
        actions = actions,
        dismissOnOutsideTap = false,
        content = if (modal != null && modal.imageResId != 0) {
            {
                Image(
                    painter = painterResource(id = modal.imageResId),
                    contentDescription = "赞赏码",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                )
            }
        } else null,
    )
}

@Composable
private fun NativeCredentialsModalHost(ui: CampusUiController) {
    val active = ui.credentialsModal
    val modal = rememberRetained(active)
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(active) {
        if (active != null) {
            username = active.initialUsername
            password = active.initialPassword
            localError = active.subtitle.takeIf { it.isNotBlank() }
        }
    }

    MochiDialog(
        visible = active != null,
        title = modal?.title.orEmpty(),
        message = localError,
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel) {
                modal?.onCancel?.invoke()
                ui.dismissCredentialsModal()
            },
            MochiDialogAction(modal?.positiveLabel?.ifBlank { "登录" } ?: "登录", MochiDialogActionRole.Primary) {
                val u = username.trim()
                val p = password
                if (u.isEmpty() || p.isEmpty()) {
                    localError = "请输入账号和密码"
                } else {
                    ui.dismissCredentialsModal()
                    modal?.onSubmit?.invoke(u, p)
                }
            },
        ),
        onDismiss = { reason ->
            if (reason != MochiDialogDismissReason.Action) {
                modal?.onCancel?.invoke()
                ui.dismissCredentialsModal()
            }
        },
        dismissOnOutsideTap = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MochiDialogTextField(
                value = username,
                onValueChange = {
                    username = it
                    localError = null
                },
                placeholder = modal?.usernameHint ?: "统一认证账号",
                autoFocus = false,
            )
            MochiDialogTextField(
                value = password,
                onValueChange = {
                    password = it
                    localError = null
                },
                placeholder = "翱翔门户密码",
                secure = true,
                autoFocus = false,
            )
        }
    }
}

@Composable
private fun NativeSmsModalHost(ui: CampusUiController) {
    val active = ui.smsModal
    val modal = rememberRetained(active)
    var code by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(active?.title, active?.subtitle, active?.error) {
        if (active != null) {
            if (active.error.isNotBlank()) {
                localError = active.error
                code = ""
            } else if (!active.verifying) {
                localError = null
            }
        }
    }

    MochiDialog(
        visible = active != null,
        title = modal?.title.orEmpty(),
        message = localError ?: modal?.subtitle?.takeIf { it.isNotBlank() },
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel) {
                modal?.onCancel?.invoke()
                ui.dismissSmsModal()
            },
            MochiDialogAction(
                label = if (modal?.verifying == true) "验证中…" else "验证",
                role = MochiDialogActionRole.Primary,
                enabled = modal?.verifying != true,
            ) {
                val trimmed = code.trim()
                if (trimmed.length < 4) {
                    localError = "请输入有效验证码"
                } else {
                    ui.setSmsVerifying(true)
                    modal?.onSubmit?.invoke(trimmed)
                }
            },
        ),
        onDismiss = { reason ->
            if (reason != MochiDialogDismissReason.Action) {
                modal?.onCancel?.invoke()
                ui.dismissSmsModal()
            }
        },
        dismissOnOutsideTap = false,
    ) {
        MochiDialogTextField(
            value = code,
            onValueChange = {
                code = it.filter(Char::isDigit).take(8)
                localError = null
            },
            placeholder = "短信验证码",
            autoFocus = false,
            error = localError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}
