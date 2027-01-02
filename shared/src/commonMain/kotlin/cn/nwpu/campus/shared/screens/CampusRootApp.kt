package cn.nwpu.campus.shared.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.CampusTabId
import cn.nwpu.campus.shared.MochiGlassMaterial
import cn.nwpu.campus.shared.PlatformBackHandler
import cn.nwpu.campus.shared.mochiGlassBackdropSource
import cn.nwpu.campus.shared.platformSupportsGlassBlur
import cn.nwpu.campus.shared.platformSupportsLiquidGlass
import cn.nwpu.campus.shared.rememberMochiGlassBackdrop
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.LocalMochiDropdownHost
import cn.nwpu.campus.shared.ui.LocalMochiGlassMaterial
import cn.nwpu.campus.shared.ui.LocalMochiModalHost
import cn.nwpu.campus.shared.ui.LocalMochiPortalHost
import cn.nwpu.campus.shared.ui.LocalMochiRootBackdrop
import cn.nwpu.campus.shared.ui.LocalMochiTabBackdrop
import cn.nwpu.campus.shared.ui.MochiDropdownOverlayController
import cn.nwpu.campus.shared.ui.MochiDropdownOverlayHost
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiModalOverlayController
import cn.nwpu.campus.shared.ui.MochiModalOverlayHost
import cn.nwpu.campus.shared.ui.MochiPortalOverlayController
import cn.nwpu.campus.shared.ui.MochiPortalOverlayHost
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpFloatingTabBar
import cn.nwpu.campus.shared.ui.MochiKmpGlassPanel
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpNavContainer
import cn.nwpu.campus.shared.ui.MochiKmpTabContent
import cn.nwpu.campus.shared.ui.MochiKmpTabItem
import cn.nwpu.campus.shared.ui.MochiKmpTextField
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpThemeProvider
import cn.nwpu.campus.shared.ui.MochiKmpToastHost
import cn.nwpu.campus.shared.ui.parseHexColorKmp

private const val ROUTE_TABS = "tabs"
private const val ROUTE_BUS = "bus"
const val ROUTE_SETTINGS_MANAGE = "settings/manage"
const val ROUTE_SETTINGS_APPEARANCE = "settings/appearance"
const val ROUTE_SETTINGS_NOTIFICATIONS = "settings/notifications"
const val ROUTE_SETTINGS_AUTOSYNC = "settings/autosync"
const val ROUTE_SETTINGS_SYNC = "settings/sync"
const val ROUTE_SETTINGS_PERMISSIONS = "settings/permissions"
const val ROUTE_SETTINGS_ABOUT = "settings/about"

/**
 * Shared Compose Multiplatform root UI mounted on BOTH Android (ComposeView) and HarmonyOS (ovCompose ArkUIViewController).
 */
@Composable
fun CampusRootApp(ui: CampusAppController) {
    val snapshot = ui.snapshot
    val prefs = snapshot.prefs
    val seedColor = remember(prefs.themeColor, prefs.monetEnabled, prefs.dynamicAccentArgb) {
        if (prefs.monetEnabled && prefs.dynamicAccentArgb != null) {
            Color(prefs.dynamicAccentArgb)
        } else {
            parseHexColorKmp(prefs.themeColor, Color(0xFF5F7FE8))
        }
    }

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (prefs.darkModePref) {
        "on" -> true
        "off" -> false
        else -> systemDark
    }

    val effectiveGlassMaterial = remember(prefs.glassMaterial) {
        when (MochiGlassMaterial.fromPref(prefs.glassMaterial)) {
            MochiGlassMaterial.Liquid -> when {
                platformSupportsLiquidGlass() -> MochiGlassMaterial.Liquid
                platformSupportsGlassBlur() -> MochiGlassMaterial.Frosted
                else -> MochiGlassMaterial.Default
            }
            MochiGlassMaterial.Frosted -> if (platformSupportsGlassBlur()) {
                MochiGlassMaterial.Frosted
            } else {
                MochiGlassMaterial.Default
            }
            MochiGlassMaterial.Default -> MochiGlassMaterial.Default
        }
    }
    val glassEnabled = effectiveGlassMaterial != MochiGlassMaterial.Default

    MochiKmpThemeProvider(
        seedColor = seedColor,
        darkMode = effectiveDark,
    ) {
        val dropdownHost = remember { MochiDropdownOverlayController() }
        val modalHost = remember { MochiModalOverlayController() }
        val portalHost = remember { MochiPortalOverlayController() }
        val rootBackdrop = rememberMochiGlassBackdrop()
        val tabBackdrop = rememberMochiGlassBackdrop()
        CompositionLocalProvider(
            LocalMochiDropdownHost provides dropdownHost,
            LocalMochiModalHost provides modalHost,
            LocalMochiPortalHost provides portalHost,
            LocalMochiGlassMaterial provides effectiveGlassMaterial,
            LocalMochiRootBackdrop provides rootBackdrop,
            LocalMochiTabBackdrop provides tabBackdrop,
        ) {
        val c = MochiKmpTheme.colors
        var navStack by remember { mutableStateOf(listOf(ROUTE_TABS)) }
        val currentRoute = navStack.lastOrNull() ?: ROUTE_TABS

        val enabledTabs = remember(prefs.mattersEnabled) {
            listOfNotNull(
                CampusTabId.Home,
                CampusTabId.Schedule,
                CampusTabId.Grades,
                CampusTabId.Matters.takeIf { prefs.mattersEnabled },
                CampusTabId.Settings,
            )
        }
        var currentTab by remember {
            val start = CampusTabId.fromAndroidIndex(prefs.startupTabIndex)
            mutableStateOf(if (start in enabledTabs) start else CampusTabId.Home)
        }

        // Keep logical tab stable when Matters tab is toggled on/off
        LaunchedEffect(enabledTabs) {
            if (currentTab !in enabledTabs) {
                currentTab = CampusTabId.Home
            }
        }

        fun pushRoute(route: String) {
            if (navStack.lastOrNull() != route) {
                navStack = navStack + route
            }
        }

        fun popRoute() {
            if (navStack.size > 1) {
                navStack = navStack.dropLast(1)
            }
        }

        fun popToRoot() {
            if (navStack.size > 1) {
                navStack = listOf(ROUTE_TABS)
            }
        }

        PlatformBackHandler(enabled = modalHost.content != null) {
            modalHost.requestDismiss()
        }

        PlatformBackHandler(enabled = modalHost.content == null && dropdownHost.activeRequest != null) {
            dropdownHost.requestClose()
        }

        PlatformBackHandler(enabled = navStack.size > 1 && modalHost.content == null && dropdownHost.activeRequest == null) {
            val leavingBus = currentRoute == ROUTE_BUS
            popRoute()
            if (leavingBus) {
                ui.sendAction("tab", currentTab.androidIndex.toString())
            }
        }

        LaunchedEffect(ui.requestedTabNonce) {
            if (ui.requestedTabNonce > 0 && ui.requestedTab >= 0) {
                val target = CampusTabId.fromAndroidIndex(ui.requestedTab)
                if (target == CampusTabId.Manage) {
                    currentTab = CampusTabId.Settings
                    navStack = listOf(ROUTE_TABS, ROUTE_SETTINGS_MANAGE)
                } else if (target in enabledTabs) {
                    currentTab = target
                    popToRoot()
                }
            }
        }

        LaunchedEffect(ui.openBusNonce) {
            if (ui.openBusNonce > 0) {
                pushRoute(ROUTE_BUS)
            }
        }

        val openTab: (CampusTabId) -> Unit = { target ->
            if (target == CampusTabId.Manage) {
                pushRoute(ROUTE_SETTINGS_MANAGE)
            } else if (target in enabledTabs) {
                currentTab = target
                popToRoot()
                ui.sendAction("tab", target.androidIndex.toString())
            }
        }

        val openBus: () -> Unit = {
            pushRoute(ROUTE_BUS)
            ui.sendAction("tab", "6")
        }

        val pendingBadge = snapshot.pendingTodoCount.takeIf { it > 0 }?.toString()
        val tabItems = remember(enabledTabs, pendingBadge) {
            enabledTabs.map { tab ->
                val iconName = when (tab) {
                    CampusTabId.Home -> "house"
                    CampusTabId.Schedule -> "calendar-days"
                    CampusTabId.Grades -> "chart-bar"
                    CampusTabId.Matters -> "list-todo"
                    CampusTabId.Manage -> "layout-grid"
                    CampusTabId.Settings -> "settings"
                }
                MochiKmpTabItem(
                    label = tab.label,
                    icon = iconName,
                    badge = if (tab == CampusTabId.Matters) pendingBadge else null,
                )
            }
        }
        val selectedTabIdx = enabledTabs.indexOf(currentTab).coerceAtLeast(0)

        val rootOverlayActive = glassEnabled && (
            portalHost.slots.isNotEmpty() ||
                dropdownHost.activeRequest != null ||
                modalHost.content != null ||
                ui.toastEvent != null ||
                ui.syncStatus.isNotEmpty()
            )

        // Keep floating glass tab bar & active overlays synced during tab/theme/route transitions without idle overhead.
        LaunchedEffect(selectedTabIdx, effectiveDark, seedColor, currentRoute, effectiveGlassMaterial, rootOverlayActive) {
            if (!glassEnabled) return@LaunchedEffect
            var startNs = 0L
            while (true) {
                val elapsedMs = withFrameNanos { now ->
                    if (startNs == 0L) startNs = now
                    (now - startNs) / 1_000_000L
                }
                if (navStack.size == 1) tabBackdrop.notifyContentMoved()
                if (rootOverlayActive) rootBackdrop.notifyContentMoved()
                if (elapsedMs >= 260L) break
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            MochiKmpNavContainer(
                currentKey = currentRoute,
                depth = navStack.size,
                modifier = Modifier
                    .fillMaxSize()
                    .mochiGlassBackdropSource(rootBackdrop, enabled = rootOverlayActive),
            ) { route ->
                when (route) {
                    ROUTE_BUS -> BusScreen(
                        ui = ui,
                        onBack = {
                            popRoute()
                            ui.sendAction("tab", currentTab.androidIndex.toString())
                        },
                    )

                    ROUTE_SETTINGS_MANAGE -> ManageScreen(ui = ui, onBack = ::popRoute)
                    ROUTE_SETTINGS_APPEARANCE -> SettingsAppearancePage(ui = ui, onBack = ::popRoute)
                    ROUTE_SETTINGS_NOTIFICATIONS -> SettingsNotificationsPage(ui = ui, onBack = ::popRoute)
                    ROUTE_SETTINGS_AUTOSYNC -> SettingsAutoSyncPage(ui = ui, onBack = ::popRoute)
                    ROUTE_SETTINGS_SYNC -> SettingsSyncPage(ui = ui, onBack = ::popRoute)
                    ROUTE_SETTINGS_PERMISSIONS -> SettingsPermissionsPage(ui = ui, onBack = ::popRoute)
                    ROUTE_SETTINGS_ABOUT -> SettingsAboutPage(ui = ui, onBack = ::popRoute)

                    else -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MochiKmpTabContent(
                                tabIndex = selectedTabIdx,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .mochiGlassBackdropSource(tabBackdrop, enabled = glassEnabled),
                            ) { idx ->
                                when (enabledTabs.getOrNull(idx) ?: CampusTabId.Home) {
                                    CampusTabId.Home -> HomeScreen(
                                        ui = ui,
                                        onOpenTab = openTab,
                                        onOpenBus = openBus,
                                    )

                                    CampusTabId.Schedule -> ScheduleScreen(
                                        ui = ui,
                                        onOpenManage = { pushRoute(ROUTE_SETTINGS_MANAGE) },
                                    )

                                    CampusTabId.Grades -> GradesScreen(ui = ui)
                                    CampusTabId.Matters -> MattersScreen(ui = ui)
                                    CampusTabId.Manage -> ManageScreen(ui = ui)
                                    CampusTabId.Settings -> SettingsScreen(
                                        ui = ui,
                                        onOpenSubpage = ::pushRoute,
                                    )
                                }
                            }

                            MochiKmpFloatingTabBar(
                                items = tabItems,
                                selectedIndex = selectedTabIdx,
                                onSelect = { index ->
                                    val chosen = enabledTabs.getOrNull(index) ?: CampusTabId.Home
                                    currentTab = chosen
                                    ui.sendAction("tab", chosen.androidIndex.toString())
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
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
                AnimatedVisibility(
                    visible = ui.syncStatus.isNotEmpty(),
                    enter = slideInVertically(spring(dampingRatio = 0.70f, stiffness = 420f)) { -it - 24 } +
                        fadeIn() + scaleIn(initialScale = 0.88f),
                    exit = slideOutVertically { -it - 18 } + fadeOut() + scaleOut(targetScale = 0.90f),
                ) {
                    MochiKmpGlassPanel(
                        cornerRadius = 24.dp,
                        fallbackColor = c.primaryContainer,
                        glassTintColor = c.primaryContainer.copy(alpha = if (c.isDark) 0.34f else 0.32f),
                        frostedTintColor = c.primaryContainer.copy(alpha = if (c.isDark) 0.46f else 0.48f),
                        blurRadiusDp = if (effectiveGlassMaterial == MochiGlassMaterial.Liquid) 9f else 18f,
                        refractStrengthDp = 14f,
                        bevelWidthDp = 16f,
                        dispersion = 0.20f,
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { ui.sendAction("cancel") },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = c.onPrimaryContainer,
                            )
                            Text(
                                text = ui.syncStatus,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.onPrimaryContainer,
                            )
                            MochiKmpIcon(
                                name = "x",
                                tint = c.onPrimaryContainer,
                                size = 15.dp,
                                contentDescription = "取消同步",
                            )
                        }
                    }
                }
            }

            // Hoisted in-page dialogs & bottom sheets (rendered above floating tab bar with real glass!)
            MochiPortalOverlayHost(
                controller = portalHost,
                modifier = Modifier.fillMaxSize(),
            )

            // Full-screen root single-capsule Q弹 dropdown overlay
            MochiDropdownOverlayHost(
                controller = dropdownHost,
                modifier = Modifier.fillMaxSize(),
            )

            // Full-screen root modal overlay (2D spectrum color picker, calendar date picker, time picker)
            CompositionLocalProvider(LocalMochiPortalHost provides null) {
                MochiModalOverlayHost(
                    controller = modalHost,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Unified top capsule toast host
            MochiKmpToastHost(
                toast = ui.toastEvent,
                onDismiss = { ui.dismissToast() },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Unified centered IME-safe native modals
            CompositionLocalProvider(LocalMochiPortalHost provides null) {
                NativeDecisionModalHost(ui)
                NativeCredentialsModalHost(ui)
                NativeSmsModalHost(ui)
            }
        }
        }
    }
}

@Composable
private fun NativeDecisionModalHost(ui: CampusAppController) {
    val active = ui.decisionModal
    val modal = rememberRetainedValue(active)
    val buttons = remember(modal) {
        if (modal == null) emptyList()
        else if (modal.secondaryLabel.isNotBlank()) {
            listOf(
                MochiKmpDialogButton(modal.secondaryLabel, onClick = {
                    ui.dismissDecisionModal()
                    modal.onSecondary()
                }),
                MochiKmpDialogButton(modal.primaryLabel, primary = true, onClick = {
                    ui.dismissDecisionModal()
                    modal.onPrimary()
                }),
            )
        } else {
            listOf(
                MochiKmpDialogButton(modal.primaryLabel.ifBlank { "知道了" }, primary = true, onClick = {
                    ui.dismissDecisionModal()
                    modal.onPrimary()
                }),
            )
        }
    }
    val combinedMessage = remember(modal) {
        if (modal == null) null
        else listOf(modal.subtitle, modal.body).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null }
    }
    MochiKmpDialog(
        visible = active != null,
        onDismissRequest = { ui.dismissDecisionModal() },
        title = modal?.title.orEmpty(),
        message = combinedMessage,
        buttons = buttons,
        dismissOnOutsideTap = false,
        content = if (modal?.showSupportImage == true) {
            { ui.bridge.SupportQrContent() }
        } else null,
    )
}

@Composable
private fun NativeCredentialsModalHost(ui: CampusAppController) {
    val active = ui.credentialsModal
    val modal = rememberRetainedValue(active)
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

    MochiKmpDialog(
        visible = active != null,
        onDismissRequest = {
            modal?.onCancel?.invoke()
            ui.dismissCredentialsModal()
        },
        title = modal?.title.orEmpty(),
        message = localError,
        dismissOnOutsideTap = false,
        buttons = listOf(
            MochiKmpDialogButton("取消", onClick = {
                modal?.onCancel?.invoke()
                ui.dismissCredentialsModal()
            }),
            MochiKmpDialogButton(
                label = modal?.positiveLabel?.ifBlank { "登录" } ?: "登录",
                primary = true,
                onClick = {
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
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MochiKmpTextField(
                value = username,
                onValueChange = {
                    username = it
                    localError = null
                },
                placeholder = modal?.usernameHint ?: "统一认证账号",
                modifier = Modifier.fillMaxWidth(),
            )
            MochiKmpTextField(
                value = password,
                onValueChange = {
                    password = it
                    localError = null
                },
                placeholder = "翱翔门户密码",
                secure = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun NativeSmsModalHost(ui: CampusAppController) {
    val active = ui.smsModal
    val modal = rememberRetainedValue(active)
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

    MochiKmpDialog(
        visible = active != null,
        onDismissRequest = {
            modal?.onCancel?.invoke()
            ui.dismissSmsModal()
        },
        title = modal?.title.orEmpty(),
        message = localError ?: modal?.subtitle?.takeIf { it.isNotBlank() },
        dismissOnOutsideTap = false,
        buttons = listOf(
            MochiKmpDialogButton("取消", onClick = {
                modal?.onCancel?.invoke()
                ui.dismissSmsModal()
            }),
            MochiKmpDialogButton(
                label = if (modal?.verifying == true) "验证中…" else "验证",
                primary = true,
                enabled = modal?.verifying != true,
                onClick = {
                    val trimmed = code.trim()
                    if (trimmed.length < 4) {
                        localError = "请输入有效验证码"
                    } else {
                        ui.setSmsVerifying(true)
                        modal?.onSubmit?.invoke(trimmed)
                    }
                },
            ),
        ),
    ) {
        MochiKmpTextField(
            value = code,
            onValueChange = {
                code = it.filter(Char::isDigit).take(8)
                localError = null
            },
            placeholder = "短信验证码",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
