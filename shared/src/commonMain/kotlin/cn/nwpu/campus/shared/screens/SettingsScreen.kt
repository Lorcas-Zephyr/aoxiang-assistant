package cn.nwpu.campus.shared.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.CampusSnapshotModel
import cn.nwpu.campus.shared.CampusTabId
import cn.nwpu.campus.shared.currentLocalDate
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.MochiKmpAvatar
import cn.nwpu.campus.shared.ui.MochiKmpBackButton
import cn.nwpu.campus.shared.ui.MochiKmpBottomSheet
import cn.nwpu.campus.shared.ui.MochiKmpButton
import cn.nwpu.campus.shared.ui.MochiKmpColorPalette
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpDivider
import cn.nwpu.campus.shared.ui.MochiKmpExpandable
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpListButton
import cn.nwpu.campus.shared.ui.MochiKmpListPickerRow
import cn.nwpu.campus.shared.ui.MochiKmpPickerSheet
import cn.nwpu.campus.shared.ui.MochiKmpRow
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpSwitch
import cn.nwpu.campus.shared.ui.MochiKmpTextField
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.colorToHexKmp
import cn.nwpu.campus.shared.ui.mochiOverscroll
import cn.nwpu.campus.shared.ui.parseHexColorKmp
import kotlin.math.abs

private data class IntervalOption(val label: String, val value: Int, val unit: String)

private val INTERVAL_OPTIONS = listOf(
    IntervalOption("5 分钟", 5, "分钟"),
    IntervalOption("10 分钟", 10, "分钟"),
    IntervalOption("15 分钟", 15, "分钟"),
    IntervalOption("30 分钟", 30, "分钟"),
    IntervalOption("1 小时", 1, "小时"),
    IntervalOption("2 小时", 2, "小时"),
    IntervalOption("6 小时", 6, "小时"),
    IntervalOption("12 小时", 12, "小时"),
    IntervalOption("1 天", 1, "天"),
)

private val COURSE_LEAD_OPTIONS = listOf(5, 10, 15, 20, 30, 45, 60)
private val EXAM_LEAD_OPTIONS = listOf(15, 30, 45, 60, 90, 120)
private val BUS_LEAD_OPTIONS = listOf(10, 15, 20, 30, 45, 60)

private val THEME_SEEDS = listOf(
    Color(0xFF5F7FE8),
    Color(0xFFE53935),
    Color(0xFF1E88E5),
    Color(0xFF43A047),
    Color(0xFFFB8C00),
    Color(0xFF8E24AA),
    Color(0xFF00ACC1),
    Color(0xFF3949AB),
)

@Composable
fun SettingsScreen(
    ui: CampusAppController,
    onOpenSubpage: (String) -> Unit,
) {
    val snapshot = ui.snapshot
    val p = snapshot.prefs
    val c = MochiKmpTheme.colors
    var logoutDialogMode by remember { mutableStateOf<String?>(null) }

    val appearanceSummary = when {
        p.monetEnabled && snapshot.supportsDynamicColor -> "壁纸取色"
        p.darkModePref == "system" -> "跟随系统"
        p.darkModePref == "on" || p.darkMode -> "深色"
        else -> "浅色"
    }
    val autoEnabledCount = listOf(
        p.autoGrade,
        p.autoSchedule,
        p.autoElectricity,
        p.autoNetworkFee,
        p.autoBus,
    ).count { it }
    val reminderSummary = buildList {
        if (p.courseReminderEnabled) add("上课")
        if (p.examReminderEnabled) add("考试")
        if (p.busNotices && p.busDepartureReminder) add("校车")
    }.takeIf { it.isNotEmpty() }?.joinToString("、") ?: "未开启"

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            MochiKmpTopBar(title = "设置")

            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 122.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "settings-account") {
                    SettingsAccountCard(
                        snapshot = snapshot,
                        onSwitchOrLogin = {
                            if (snapshot.signedIn) logoutDialogMode = "switch" else ui.sendAction("login")
                        },
                        onRequestSession = { ui.sendAction("session") },
                        onLogout = { logoutDialogMode = "logout" },
                    )
                }

                item(key = "settings-core-menu") {
                    MochiKmpSection(header = "功能与数据") {
                        MochiKmpRow(
                            title = "管理",
                            value = "${snapshot.courses.size} 门课",
                            leading = { MochiKmpIcon("layout-grid") },
                            chevron = true,
                            showDivider = true,
                            onClick = { onOpenSubpage(ROUTE_SETTINGS_MANAGE) },
                        )
                        MochiKmpRow(
                            title = "同步数据",
                            leading = { MochiKmpIcon("download") },
                            chevron = true,
                            showDivider = true,
                            onClick = { onOpenSubpage(ROUTE_SETTINGS_SYNC) },
                        )
                        MochiKmpRow(
                            title = "自动同步",
                            value = if (autoEnabledCount > 0) "已开 $autoEnabledCount 项" else "未开启",
                            leading = { MochiKmpIcon("refresh-cw") },
                            chevron = true,
                            onClick = { onOpenSubpage(ROUTE_SETTINGS_AUTOSYNC) },
                        )
                    }
                }

                item(key = "settings-preferences-menu") {
                    MochiKmpSection(header = "偏好与系统") {
                        MochiKmpRow(
                            title = "外观与页面",
                            value = appearanceSummary,
                            leading = { MochiKmpIcon("palette") },
                            chevron = true,
                            showDivider = true,
                            onClick = { onOpenSubpage(ROUTE_SETTINGS_APPEARANCE) },
                        )
                        MochiKmpRow(
                            title = "通知提醒",
                            value = reminderSummary,
                            leading = { MochiKmpIcon("bell") },
                            chevron = true,
                            showDivider = true,
                            onClick = { onOpenSubpage(ROUTE_SETTINGS_NOTIFICATIONS) },
                        )
                        MochiKmpRow(
                            title = "系统权限",
                            leading = { MochiKmpIcon("shield") },
                            chevron = true,
                            showDivider = true,
                            onClick = { onOpenSubpage(ROUTE_SETTINGS_PERMISSIONS) },
                        )
                        MochiKmpRow(
                            title = "关于",
                            value = "v3.0.4",
                            leading = { MochiKmpIcon("info") },
                            chevron = true,
                            onClick = { onOpenSubpage(ROUTE_SETTINGS_ABOUT) },
                        )
                    }
                }
            }
        }

        val retainedMode = rememberRetainedValue(logoutDialogMode)
        MochiKmpDialog(
            visible = logoutDialogMode != null,
            onDismissRequest = { logoutDialogMode = null },
            title = if (retainedMode == "switch") "切换账号？" else "退出登录？",
            message = "将会清除本机保存的校园账号、Cookie 与本地缓存数据。",
            buttons = listOf(
                MochiKmpDialogButton("取消", onClick = { logoutDialogMode = null }),
                MochiKmpDialogButton(
                    label = if (retainedMode == "switch") "切换" else "退出",
                    destructive = true,
                    onClick = {
                        val action = if (retainedMode == "switch") "switch" else "logout"
                        logoutDialogMode = null
                        ui.sendAction(action)
                    },
                ),
            ),
        )
    }
}

@Composable
fun SettingsAppearancePage(
    ui: CampusAppController,
    onBack: () -> Unit,
) {
    val snapshot = ui.snapshot
    val prefs = snapshot.prefs
    val c = MochiKmpTheme.colors

    val startupCandidates = remember(prefs.mattersEnabled) {
        listOfNotNull(
            CampusTabId.Home,
            CampusTabId.Schedule,
            CampusTabId.Grades,
            CampusTabId.Matters.takeIf { prefs.mattersEnabled },
            CampusTabId.Settings,
        )
    }
    val startupLabels = remember(startupCandidates) { startupCandidates.map { it.label } }
    val startupIdx = remember(startupCandidates, prefs.startupTabIndex) {
        val current = CampusTabId.fromAndroidIndex(prefs.startupTabIndex)
        startupCandidates.indexOf(current).coerceAtLeast(0)
    }
    val supportsMonet = snapshot.supportsDynamicColor

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            MochiKmpTopBar(
                title = "外观与页面",
                navigationIcon = { MochiKmpBackButton(onClick = onBack) },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "appearance-pages") {
                    MochiKmpSection(header = "页面") {
                        MochiKmpRow(
                            title = "事项页面",
                            leading = { MochiKmpIcon("list-todo") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.mattersEnabled,
                                    onCheckedChange = { enabled ->
                                        if (!enabled && prefs.startupTabIndex == CampusTabId.Matters.androidIndex) {
                                            ui.updatePreference("matters_enabled" to false, "startup_tab" to 0)
                                        } else {
                                            ui.updatePreference("matters_enabled" to enabled)
                                        }
                                    },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "课表显示考试",
                            leading = { MochiKmpIcon("calendar-days") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.scheduleShowExams,
                                    onCheckedChange = { ui.updatePreference("schedule_show_exams" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "关闭成绩指示",
                            leading = { MochiKmpIcon("chart-bar") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.gradeIndicatorDisabled,
                                    onCheckedChange = { ui.updatePreference("grade_indicator_disabled" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpListPickerRow(
                            title = "成绩右侧显示",
                            options = listOf("绩点", "得分"),
                            selectedIndex = if (prefs.gradeRightDisplay == "score") 1 else 0,
                            leading = { MochiKmpIcon("graduation-cap") },
                            showDivider = true,
                            onSelect = { idx ->
                                ui.updatePreference("grade_right_display" to if (idx == 1) "score" else "gpa")
                            },
                        )
                        MochiKmpListPickerRow(
                            title = "打开时进入",
                            options = startupLabels,
                            selectedIndex = startupIdx,
                            leading = { MochiKmpIcon("house") },
                            onSelect = { idx ->
                                startupCandidates.getOrNull(idx)?.let { tab ->
                                    ui.updatePreference("startup_tab" to tab.androidIndex)
                                }
                            },
                        )
                    }
                }

                item(key = "appearance-theme") {
                    val systemDark = isSystemInDarkTheme()
                    val darkModeIdx = when (prefs.darkModePref) {
                        "on" -> 1
                        "system" -> 2
                        else -> 0
                    }
                    MochiKmpSection(header = "主题与配色") {
                        MochiKmpListPickerRow(
                            title = "深色外观",
                            options = listOf("关闭", "开启", "跟随系统"),
                            selectedIndex = darkModeIdx,
                            leading = { MochiKmpIcon("moon") },
                            showDivider = true,
                            onSelect = { idx ->
                                val (pref, resolved) = when (idx) {
                                    1 -> "on" to true
                                    2 -> "system" to systemDark
                                    else -> "off" to false
                                }
                                ui.updatePreference(
                                    "dark_mode_pref" to pref,
                                    "schedule_dark_mode" to resolved,
                                )
                            },
                        )
                        if (supportsMonet) {
                            MochiKmpRow(
                                title = "壁纸动态取色",
                                subtitle = "跟随系统壁纸提取 Material You 配色",
                                leading = { MochiKmpIcon("palette") },
                                trailing = {
                                    MochiKmpSwitch(
                                        checked = prefs.monetEnabled,
                                        onCheckedChange = { ui.updatePreference("mochi_monet_enabled" to it) },
                                    )
                                },
                                showDivider = true,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (supportsMonet && prefs.monetEnabled) {
                                    "主题配色（已启用壁纸取色，点选色板将切换为固定颜色）"
                                } else {
                                    "主题配色"
                                },
                                fontSize = 12.sp,
                                color = c.onSurfaceVariant,
                            )
                            MochiKmpColorPalette(
                                colors = THEME_SEEDS,
                                selected = if (supportsMonet && prefs.monetEnabled) null else parseHexColorKmp(prefs.themeColor),
                                custom = true,
                                onSelect = { picked ->
                                    ui.updatePreference(
                                        "schedule_theme_color" to colorToHexKmp(picked),
                                        "mochi_monet_enabled" to false,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsNotificationsPage(
    ui: CampusAppController,
    onBack: () -> Unit,
) {
    val snapshot = ui.snapshot
    val prefs = snapshot.prefs
    val c = MochiKmpTheme.colors

    var showThresholdDialog by remember { mutableStateOf(false) }
    var thresholdDraft by remember { mutableStateOf(prefs.electricityThreshold.toString()) }

    val courseLeadLabels = remember { COURSE_LEAD_OPTIONS.map { "提前 $it 分钟" } }
    val examLeadLabels = remember { EXAM_LEAD_OPTIONS.map { "提前 $it 分钟" } }
    val busLeadLabels = remember { BUS_LEAD_OPTIONS.map { "提前 $it 分钟" } }
    val liveModeOptions = remember { listOf("默认", "普通通知", "灵动岛通知") }
    val liveModeValues = remember { listOf("default", "normal", "island") }

    val courseLeadIdx = remember(prefs.courseReminderMinutes) {
        closestOptionIndex(COURSE_LEAD_OPTIONS, prefs.courseReminderMinutes)
    }
    val examLeadIdx = remember(prefs.examReminderMinutes) {
        closestOptionIndex(EXAM_LEAD_OPTIONS, prefs.examReminderMinutes)
    }
    val busLeadIdx = remember(prefs.busDepartureReminderMinutes) {
        closestOptionIndex(BUS_LEAD_OPTIONS, prefs.busDepartureReminderMinutes)
    }
    val liveModeIdx = remember(prefs.liveUpdateMode) {
        liveModeValues.indexOf(prefs.liveUpdateMode).coerceAtLeast(0)
    }

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            MochiKmpTopBar(
                title = "通知提醒",
                navigationIcon = { MochiKmpBackButton(onClick = onBack) },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "notify-live-updates") {
                    MochiKmpSection(
                        header = "实时日程提醒（Live Updates）",
                    ) {
                        if (snapshot.supportsPromotedNotifications) {
                            MochiKmpRow(
                                title = "实时更新（灵动岛）权限",
                                value = if (snapshot.promotedNotificationsAllowed) "已允许" else "去开启",
                                leading = { MochiKmpIcon("shield") },
                                chevron = true,
                                showDivider = true,
                                onClick = { ui.sendAction("promoted_notifications") },
                            )
                        }
                        MochiKmpListPickerRow(
                            title = "通知样式",
                            options = liveModeOptions,
                            selectedIndex = liveModeIdx,
                            leading = { MochiKmpIcon("sparkles") },
                            showDivider = true,
                            onSelect = { idx ->
                                liveModeValues.getOrNull(idx)?.let { mode ->
                                    ui.updatePreference("live_update_mode" to mode)
                                }
                            },
                        )
                        MochiKmpRow(
                            title = "测试通知效果",
                            leading = { MochiKmpIcon("send") },
                            trailing = {
                                MochiKmpButton(
                                    text = "发送通知",
                                    onClick = { ui.sendAction("test_live_notification", prefs.liveUpdateMode) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "课程上课提醒",
                            leading = { MochiKmpIcon("book-open") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.courseReminderEnabled,
                                    onCheckedChange = { ui.updatePreference("course_reminder_enabled" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpExpandable(visible = prefs.courseReminderEnabled) {
                            MochiKmpListPickerRow(
                                title = "上课前提醒时间",
                                options = courseLeadLabels,
                                selectedIndex = courseLeadIdx,
                                leading = { MochiKmpIcon("clock") },
                                showDivider = true,
                                onSelect = { idx ->
                                    COURSE_LEAD_OPTIONS.getOrNull(idx)?.let { ui.updatePreference("course_reminder_minutes" to it) }
                                },
                            )
                        }
                        MochiKmpRow(
                            title = "考试提醒",
                            leading = { MochiKmpIcon("graduation-cap") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.examReminderEnabled,
                                    onCheckedChange = { ui.updatePreference("exam_reminder_enabled" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpExpandable(visible = prefs.examReminderEnabled) {
                            MochiKmpListPickerRow(
                                title = "考试前提醒时间",
                                options = examLeadLabels,
                                selectedIndex = examLeadIdx,
                                leading = { MochiKmpIcon("clock") },
                                showDivider = true,
                                onSelect = { idx ->
                                    EXAM_LEAD_OPTIONS.getOrNull(idx)?.let { ui.updatePreference("exam_reminder_minutes" to it) }
                                },
                            )
                        }
                        MochiKmpRow(
                            title = "校车通知",
                            leading = { MochiKmpIcon("bus") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.busNotices,
                                    onCheckedChange = { enabled ->
                                        ui.updatePreference(
                                            "bus_notices" to enabled,
                                            "bus_departure_reminder_enabled" to (enabled && prefs.busDepartureReminder),
                                            "bus_status_reminder_enabled" to (enabled && prefs.busStatusReminder),
                                        )
                                    },
                                )
                            },
                            showDivider = prefs.busNotices,
                        )
                        MochiKmpExpandable(visible = prefs.busNotices) {
                            MochiKmpRow(
                                title = "发车前实时提醒",
                                leading = { MochiKmpIcon("bell") },
                                trailing = {
                                    MochiKmpSwitch(
                                        checked = prefs.busDepartureReminder,
                                        onCheckedChange = { enabled ->
                                            ui.updatePreference(
                                                "bus_pref_departure" to enabled,
                                                "bus_departure_reminder_enabled" to (prefs.busNotices && enabled),
                                            )
                                        },
                                    )
                                },
                                showDivider = true,
                            )
                            MochiKmpExpandable(visible = prefs.busDepartureReminder) {
                                MochiKmpListPickerRow(
                                    title = "发车前提醒时间",
                                    options = busLeadLabels,
                                    selectedIndex = busLeadIdx,
                                    leading = { MochiKmpIcon("clock") },
                                    showDivider = true,
                                    onSelect = { idx ->
                                        BUS_LEAD_OPTIONS.getOrNull(idx)?.let { ui.updatePreference("bus_departure_reminder_minutes" to it) }
                                    },
                                )
                            }
                            MochiKmpRow(
                                title = "预约状态变化提醒",
                                leading = { MochiKmpIcon("refresh-cw") },
                                trailing = {
                                    MochiKmpSwitch(
                                        checked = prefs.busStatusReminder,
                                        onCheckedChange = { enabled ->
                                            ui.updatePreference(
                                                "bus_pref_status" to enabled,
                                                "bus_status_reminder_enabled" to (prefs.busNotices && enabled),
                                            )
                                        },
                                    )
                                },
                            )
                        }
                    }
                }

                item(key = "notify-campus-changes") {
                    MochiKmpSection(header = "校园数据变动") {
                        MochiKmpRow(
                            title = "成绩变化通知",
                            leading = { MochiKmpIcon("chart-bar") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.gradeNotices,
                                    onCheckedChange = { ui.updatePreference("grade_update_notification_enabled" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "课表变化通知",
                            leading = { MochiKmpIcon("calendar-days") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.scheduleNotices,
                                    onCheckedChange = { ui.updatePreference("schedule_update_notification_enabled" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "低电量提醒",
                            leading = { MochiKmpIcon("zap") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.electricityNotices,
                                    onCheckedChange = { ui.updatePreference("electricity_alert_enabled" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "低电量阈值",
                            value = "${prefs.electricityThreshold.toInt()} 度",
                            chevron = true,
                            onClick = {
                                thresholdDraft = if (prefs.electricityThreshold % 1.0 == 0.0) {
                                    prefs.electricityThreshold.toInt().toString()
                                } else prefs.electricityThreshold.toString()
                                showThresholdDialog = true
                            },
                        )
                    }
                }
            }
        }

        MochiKmpDialog(
            visible = showThresholdDialog,
            onDismissRequest = { showThresholdDialog = false },
            title = "低电量提醒阈值（度）",
            buttons = listOf(
                MochiKmpDialogButton("取消", onClick = { showThresholdDialog = false }),
                MochiKmpDialogButton("保存", primary = true, onClick = {
                    val parsed = thresholdDraft.trim().toDoubleOrNull()
                    if (parsed != null && parsed >= 0.0) {
                        ui.updatePreference("electricity_alert_threshold" to parsed.toString())
                        showThresholdDialog = false
                    } else {
                        ui.notifyToast("请输入有效数字")
                    }
                }),
            ),
        ) {
            MochiKmpTextField(
                value = thresholdDraft,
                onValueChange = { thresholdDraft = it },
                placeholder = "例如 20",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun SettingsAutoSyncPage(
    ui: CampusAppController,
    onBack: () -> Unit,
) {
    val prefs = ui.snapshot.prefs
    val c = MochiKmpTheme.colors
    val autoSyncOptions = remember { listOf("关闭") + INTERVAL_OPTIONS.map { it.label } }

    fun selectedAutoSyncIndex(enabled: Boolean, value: Int, unit: String): Int =
        if (!enabled) 0 else 1 + closestIntervalOptionIndex(value, unit)

    fun applyAutoSyncSelection(prefix: String, idx: Int) {
        if (idx <= 0) {
            ui.updatePreference("auto_${prefix}_enabled" to false)
        } else {
            val opt = INTERVAL_OPTIONS.getOrNull(idx - 1) ?: return
            ui.updatePreference(
                "auto_${prefix}_enabled" to true,
                "${prefix}_interval_value" to opt.value,
                "${prefix}_interval_unit" to opt.unit,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            MochiKmpTopBar(
                title = "自动同步",
                navigationIcon = { MochiKmpBackButton(onClick = onBack) },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "autosync-targets") {
                    MochiKmpSection(header = "定时任务") {
                        MochiKmpListPickerRow(
                            title = "成绩",
                            options = autoSyncOptions,
                            selectedIndex = selectedAutoSyncIndex(prefs.autoGrade, prefs.gradeIntervalValue, prefs.gradeIntervalUnit),
                            leading = { MochiKmpIcon("chart-bar") },
                            showDivider = true,
                            onSelect = { applyAutoSyncSelection("grade", it) },
                        )
                        MochiKmpListPickerRow(
                            title = "课表",
                            options = autoSyncOptions,
                            selectedIndex = selectedAutoSyncIndex(prefs.autoSchedule, prefs.scheduleIntervalValue, prefs.scheduleIntervalUnit),
                            leading = { MochiKmpIcon("calendar-days") },
                            showDivider = true,
                            onSelect = { applyAutoSyncSelection("schedule", it) },
                        )
                        MochiKmpListPickerRow(
                            title = "电费",
                            options = autoSyncOptions,
                            selectedIndex = selectedAutoSyncIndex(prefs.autoElectricity, prefs.electricityIntervalValue, prefs.electricityIntervalUnit),
                            leading = { MochiKmpIcon("zap") },
                            showDivider = true,
                            onSelect = { applyAutoSyncSelection("electricity", it) },
                        )
                        MochiKmpListPickerRow(
                            title = "网费",
                            options = autoSyncOptions,
                            selectedIndex = selectedAutoSyncIndex(prefs.autoNetworkFee, prefs.networkFeeIntervalValue, prefs.networkFeeIntervalUnit),
                            leading = { MochiKmpIcon("wifi") },
                            showDivider = true,
                            onSelect = { applyAutoSyncSelection("network_fee", it) },
                        )
                        MochiKmpListPickerRow(
                            title = "校车",
                            options = autoSyncOptions,
                            selectedIndex = selectedAutoSyncIndex(prefs.autoBus, prefs.busIntervalValue, prefs.busIntervalUnit),
                            leading = { MochiKmpIcon("bus") },
                            showDivider = true,
                            onSelect = { applyAutoSyncSelection("bus", it) },
                        )
                        MochiKmpRow(
                            title = "开机自动同步",
                            leading = { MochiKmpIcon("power") },
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.bootAutoStart,
                                    onCheckedChange = { ui.updatePreference("boot_auto_start" to it) },
                                )
                            },
                        )
                    }
                }

                item(key = "autosync-web") {
                    MochiKmpSection(header = "采集过程显示网页") {
                        MochiKmpRow(
                            title = "成绩采集时显示网页",
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.showGradeWeb,
                                    onCheckedChange = { ui.updatePreference("show_grade_collection_web" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "课表采集时显示网页",
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.showScheduleWeb,
                                    onCheckedChange = { ui.updatePreference("show_schedule_collection_web" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "电费采集时显示网页",
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.showElectricityWeb,
                                    onCheckedChange = { ui.updatePreference("show_electricity_collection_web" to it) },
                                )
                            },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "校车采集时显示网页",
                            trailing = {
                                MochiKmpSwitch(
                                    checked = prefs.showBusWeb,
                                    onCheckedChange = { ui.updatePreference("show_bus_collection_web" to it) },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSyncPage(
    ui: CampusAppController,
    onBack: () -> Unit,
) {
    val snapshot = ui.snapshot
    val c = MochiKmpTheme.colors
    val today = remember(snapshot) { currentLocalDate() }

    Column(modifier = Modifier.fillMaxSize().background(c.background)) {
        MochiKmpTopBar(
            title = "同步数据",
            navigationIcon = { MochiKmpBackButton(onClick = onBack) },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().mochiOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "sync-items") {
                MochiKmpSection(header = "手动同步") {
                    MochiKmpRow(
                        title = "成绩",
                        value = CampusSharedFormatters.formatSyncTime(snapshot.syncTimes["grades"] ?: 0L, today),
                        leading = { MochiKmpIcon("chart-bar") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("sync", "grades") },
                    )
                    MochiKmpRow(
                        title = "课表与考试",
                        value = CampusSharedFormatters.formatSyncTime(snapshot.syncTimes["schedule"] ?: 0L, today),
                        leading = { MochiKmpIcon("calendar-days") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("sync", "schedule") },
                    )
                    MochiKmpRow(
                        title = "宿舍电费",
                        value = CampusSharedFormatters.formatSyncTime(snapshot.syncTimes["electricity"] ?: 0L, today),
                        leading = { MochiKmpIcon("zap") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("sync", "electricity") },
                    )
                    MochiKmpRow(
                        title = "校园网费",
                        value = CampusSharedFormatters.formatSyncTime(snapshot.syncTimes["networkFee"] ?: 0L, today),
                        leading = { MochiKmpIcon("wifi") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("sync", "networkFee") },
                    )
                    MochiKmpRow(
                        title = "校车",
                        value = CampusSharedFormatters.formatSyncTime(snapshot.syncTimes["bus"] ?: 0L, today),
                        leading = { MochiKmpIcon("bus") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("sync", "bus") },
                    )
                    MochiKmpListButton(
                        text = "全部更新",
                        onClick = { ui.sendAction("sync", "all") },
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsPermissionsPage(
    ui: CampusAppController,
    onBack: () -> Unit,
) {
    val snapshot = ui.snapshot
    val c = MochiKmpTheme.colors

    Column(modifier = Modifier.fillMaxSize().background(c.background)) {
        MochiKmpTopBar(
            title = "系统权限",
            navigationIcon = { MochiKmpBackButton(onClick = onBack) },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().mochiOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "permissions-list") {
                MochiKmpSection(header = "通知与后台运行") {
                    MochiKmpRow(
                        title = "系统通知",
                        value = if (snapshot.notificationsAllowed) "已允许" else "去设置",
                        leading = { MochiKmpIcon("bell") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("notifications") },
                    )
                    if (snapshot.supportsPromotedNotifications) {
                        MochiKmpRow(
                            title = "实时更新（灵动岛）",
                            value = if (snapshot.promotedNotificationsAllowed) "已允许" else "去设置",
                            leading = { MochiKmpIcon("sparkles") },
                            chevron = true,
                            showDivider = true,
                            onClick = { ui.sendAction("promoted_notifications") },
                        )
                    }
                    MochiKmpRow(
                        title = "精确闹钟",
                        value = if (snapshot.alarmAllowed) "已允许" else "去设置",
                        leading = { MochiKmpIcon("clock") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("alarm") },
                    )
                    MochiKmpRow(
                        title = "电池优化",
                        value = if (snapshot.batteryAllowed) "已允许" else "去设置",
                        leading = { MochiKmpIcon("shield") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("battery") },
                    )
                    MochiKmpRow(
                        title = "自启动管理",
                        value = "去设置",
                        leading = { MochiKmpIcon("power") },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("startup") },
                    )
                    MochiKmpRow(
                        title = "后台运行权限",
                        value = "去设置",
                        leading = { MochiKmpIcon("settings") },
                        chevron = true,
                        onClick = { ui.sendAction("power") },
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsAboutPage(
    ui: CampusAppController,
    onBack: () -> Unit,
) {
    val c = MochiKmpTheme.colors
    var showSupportSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            MochiKmpTopBar(
                title = "关于",
                navigationIcon = { MochiKmpBackButton(onClick = onBack) },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "about-list") {
                    MochiKmpSection(header = "翱翔助手") {
                        MochiKmpRow(
                            title = "当前版本",
                            value = "v3.0.4",
                            leading = { MochiKmpIcon("info") },
                            showDivider = true,
                        )
                        MochiKmpRow(
                            title = "GitHub 仓库",
                            leading = { MochiKmpIcon("external-link") },
                            chevron = true,
                            showDivider = true,
                            onClick = { ui.sendAction("github") },
                        )
                        MochiKmpRow(
                            title = "GitCode 仓库",
                            leading = { MochiKmpIcon("external-link") },
                            chevron = true,
                            showDivider = true,
                            onClick = { ui.sendAction("repository") },
                        )
                        MochiKmpRow(
                            title = "用户交流群",
                            value = "450804497",
                            leading = { MochiKmpIcon("users") },
                            chevron = true,
                            showDivider = true,
                            onClick = { ui.copyToClipboard("用户交流群", "450804497") },
                        )
                        MochiKmpRow(
                            title = "支持开发",
                            value = "赞赏码",
                            leading = { MochiKmpIcon("heart") },
                            chevron = true,
                            showDivider = true,
                            onClick = { showSupportSheet = true },
                        )
                        MochiKmpListButton(
                            text = "检查更新",
                            onClick = { ui.sendAction("updates") },
                        )
                    }
                }
            }
        }

        MochiKmpBottomSheet(
            visible = showSupportSheet,
            onDismissRequest = { showSupportSheet = false },
            title = "支持开发",
        ) {
            ui.bridge.SupportQrContent()
        }
    }
}

@Composable
private fun SettingsAccountCard(
    snapshot: CampusSnapshotModel,
    onSwitchOrLogin: () -> Unit,
    onRequestSession: () -> Unit,
    onLogout: () -> Unit,
) {
    val c = MochiKmpTheme.colors
    MochiKmpSection {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MochiKmpAvatar(
                initials = if (snapshot.signedIn) {
                    snapshot.profileName.take(1).ifEmpty { "我" }
                } else "N",
                size = 48.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (snapshot.signedIn) {
                        snapshot.profileName.ifEmpty { "已登录校园账号" }
                    } else "未登录",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.onSurface,
                )
                Text(
                    text = if (snapshot.signedIn) {
                        if (snapshot.longSessionReady) "长期会话有效" else "网页认证已就绪"
                    } else "登录统一身份认证以同步课表、成绩与电费",
                    fontSize = 12.sp,
                    color = c.onSurfaceVariant,
                )
            }
            MochiKmpButton(
                text = if (snapshot.signedIn) "切换" else "登录",
                onClick = onSwitchOrLogin,
            )
        }
        MochiKmpDivider()
        MochiKmpRow(
            title = snapshot.longSessionActionLabel,
            enabled = !snapshot.longSessionBusy,
            loading = snapshot.longSessionBusy,
            chevron = !snapshot.longSessionBusy,
            showDivider = snapshot.signedIn,
            onClick = onRequestSession,
        )
        if (snapshot.signedIn) {
            MochiKmpListButton(
                text = "退出登录",
                destructive = true,
                onClick = onLogout,
            )
        }
    }
}

private fun intervalToMinutes(value: Int, unit: String): Int = when (unit) {
    "天" -> value * 1440
    "小时" -> value * 60
    else -> value
}

private fun closestIntervalOptionIndex(value: Int, unit: String): Int {
    val targetMinutes = intervalToMinutes(value, unit)
    val optionMinutes = INTERVAL_OPTIONS.map { intervalToMinutes(it.value, it.unit) }
    return closestOptionIndex(optionMinutes, targetMinutes)
}

private fun closestOptionIndex(options: List<Int>, current: Int): Int {
    val exact = options.indexOf(current)
    if (exact >= 0) return exact
    var bestIdx = 0
    var bestDiff = Int.MAX_VALUE
    for (i in options.indices) {
        val diff = abs(options[i] - current)
        if (diff < bestDiff) {
            bestDiff = diff
            bestIdx = i
        }
    }
    return bestIdx
}
