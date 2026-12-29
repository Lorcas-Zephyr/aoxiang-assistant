package cn.nwpu.campus

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.mochiListDivider
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import java.util.Locale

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

private val THEME_SEEDS = persistentListOf(
    parseHexColor("#5F7FE8"),
    parseHexColor("#E53935"),
    parseHexColor("#1E88E5"),
    parseHexColor("#43A047"),
    parseHexColor("#FB8C00"),
    parseHexColor("#8E24AA"),
    parseHexColor("#00ACC1"),
    parseHexColor("#3949AB"),
)

@Composable
fun SettingsScreen(
    ui: CampusUiController,
    onOpenSubpage: (String) -> Unit,
) {
    val snapshot = ui.snapshot
    val p = snapshot.prefs
    var logoutDialogMode by remember { mutableStateOf<String?>(null) }

    val appearanceSummary = when {
        p.monetEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> "壁纸取色"
        p.darkMode -> "深色"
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

    MochiLazyCompactTitleScaffold(title = "设置") {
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
            MochiListSection(header = "功能与数据") {
                MochiListRow(
                    title = "管理",
                    value = "${snapshot.courses.size} 门课",
                    leading = { MochiLucideIcon("layout-grid") },
                    chevron = true,
                    onClick = { onOpenSubpage(ROUTE_SETTINGS_MANAGE) },
                )
                MochiListRow(
                    title = "同步数据",
                    leading = { MochiLucideIcon("download") },
                    chevron = true,
                    onClick = { onOpenSubpage(ROUTE_SETTINGS_SYNC) },
                )
                MochiListRow(
                    title = "自动同步",
                    value = if (autoEnabledCount > 0) "已开 $autoEnabledCount 项" else "未开启",
                    leading = { MochiLucideIcon("refresh-cw") },
                    chevron = true,
                    onClick = { onOpenSubpage(ROUTE_SETTINGS_AUTOSYNC) },
                )
            }
        }
        item(key = "settings-preferences-menu") {
            MochiListSection(header = "偏好与系统") {
                MochiListRow(
                    title = "外观与页面",
                    value = appearanceSummary,
                    leading = { MochiLucideIcon("palette") },
                    chevron = true,
                    onClick = { onOpenSubpage(ROUTE_SETTINGS_APPEARANCE) },
                )
                MochiListRow(
                    title = "通知提醒",
                    value = reminderSummary,
                    leading = { MochiLucideIcon("bell") },
                    chevron = true,
                    onClick = { onOpenSubpage(ROUTE_SETTINGS_NOTIFICATIONS) },
                )
                MochiListRow(
                    title = "系统权限",
                    leading = { MochiLucideIcon("shield") },
                    chevron = true,
                    onClick = { onOpenSubpage(ROUTE_SETTINGS_PERMISSIONS) },
                )
                MochiListRow(
                    title = "关于",
                    value = "v3.0.4",
                    leading = { MochiLucideIcon("info") },
                    chevron = true,
                    onClick = { onOpenSubpage(ROUTE_SETTINGS_ABOUT) },
                )
            }
        }
    }

    val retainedLogoutMode = rememberRetained(logoutDialogMode)
    MochiDialog(
        visible = logoutDialogMode != null,
        onDismissRequest = { logoutDialogMode = null },
        title = if (retainedLogoutMode == "switch") "切换账号？" else "退出登录？",
        message = "将会清除本机保存的校园账号、Cookie 与本地缓存数据。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction(
                if (retainedLogoutMode == "switch") "切换" else "退出",
                MochiDialogActionRole.Destructive,
            ) {
                ui.sendAction(if (retainedLogoutMode == "switch") "switch" else "logout")
            },
        ),
    )
}

@Composable
fun SettingsAppearancePage(
    ui: CampusUiController,
    onBack: () -> Unit,
) {
    val prefs = ui.snapshot.prefs
    var showGlassWarnDialog by remember { mutableStateOf(false) }

    val startupCandidates = remember(prefs.mattersEnabled) {
        listOfNotNull(
            CampusTab.Home,
            CampusTab.Schedule,
            CampusTab.Grades,
            CampusTab.Matters.takeIf { prefs.mattersEnabled },
            CampusTab.Settings,
        )
    }
    val startupLabels = remember(startupCandidates) {
        startupCandidates.map { it.label }.toImmutableList()
    }
    val startupIdx = remember(startupCandidates, prefs.startupTabIndex) {
        val current = CampusTab.fromAndroidIndex(prefs.startupTabIndex)
        startupCandidates.indexOf(current).coerceAtLeast(0)
    }
    val supportsMonet = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val cs = MochiTheme.colorScheme

    MochiLazyCompactTitleScaffold(
        title = "外观与页面",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item(key = "appearance-pages") {
            MochiListSection(header = "页面") {
                MochiListRow(
                    title = "事项页面",
                    leading = { MochiLucideIcon("list-todo") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.mattersEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled && prefs.startupTabIndex == CampusTab.Matters.androidIndex) {
                                    ui.updatePreference("matters_enabled" to false, "startup_tab" to 0)
                                } else {
                                    ui.updatePreference("matters_enabled" to enabled)
                                }
                            },
                        )
                    },
                )
                MochiListRow(
                    title = "课表显示考试",
                    leading = { MochiLucideIcon("calendar-days") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.scheduleShowExams,
                            onCheckedChange = { ui.updatePreference("schedule_show_exams" to it) },
                        )
                    },
                )
                MochiListRow(
                    title = "关闭成绩指示",
                    leading = { MochiLucideIcon("chart-bar") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.gradeIndicatorDisabled,
                            onCheckedChange = { ui.updatePreference("grade_indicator_disabled" to it) },
                        )
                    },
                )
                MochiListPickerRow(
                    title = "打开时进入",
                    options = startupLabels,
                    selectedIndex = startupIdx,
                    leading = { MochiLucideIcon("house") },
                    onSelect = { idx ->
                        startupCandidates.getOrNull(idx)?.let { tab ->
                            ui.updatePreference("startup_tab" to tab.androidIndex)
                        }
                    },
                )
            }
        }
        item(key = "appearance-theme") {
            MochiListSection(header = "主题与材质") {
                MochiListRow(
                    title = "深色外观",
                    leading = { MochiLucideIcon("moon") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.darkMode,
                            onCheckedChange = { ui.updatePreference("schedule_dark_mode" to it) },
                        )
                    },
                )
                if (supportsMonet) {
                    MochiListRow(
                        title = "壁纸动态取色",
                        subtitle = "跟随系统壁纸提取 Material You 配色",
                        leading = { MochiLucideIcon("palette") },
                        trailing = {
                            MochiSwitch(
                                checked = prefs.monetEnabled,
                                onCheckedChange = { ui.updatePreference("mochi_monet_enabled" to it) },
                            )
                        },
                    )
                }
                MochiListRow(
                    title = "液态玻璃材质（实验性）",
                    subtitle = "顶栏、标签栏与弹层实时折射",
                    leading = { MochiLucideIcon("sparkles") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.liquidGlass,
                            onCheckedChange = { want ->
                                if (want) showGlassWarnDialog = true else ui.setLiquidGlass(false)
                            },
                        )
                    },
                )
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
                        style = MochiTheme.textStyles.footnote,
                        color = cs.onSurfaceVariant,
                    )
                    MochiSeedPalette(
                        selected = if (supportsMonet && prefs.monetEnabled) {
                            null
                        } else {
                            parseHexColor(prefs.themeColor)
                        },
                        seeds = THEME_SEEDS,
                        custom = true,
                        onSelect = { picked ->
                            val hex = String.format(Locale.US, "#%06X", picked.toArgb() and 0xFFFFFF)
                            ui.updatePreference(
                                "schedule_theme_color" to hex,
                                "mochi_monet_enabled" to false,
                            )
                        },
                    )
                }
            }
        }
    }

    MochiDialog(
        visible = showGlassWarnDialog,
        onDismissRequest = { showGlassWarnDialog = false },
        title = "启用液态玻璃材质？",
        message = "开启后导航栏、菜单与弹窗每帧都会执行实时背景采样与折射模糊，GPU 负载与耗电量会有所增加。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("启用", MochiDialogActionRole.Primary) {
                ui.setLiquidGlass(true)
            },
        ),
    )
}

@Composable
fun SettingsNotificationsPage(
    ui: CampusUiController,
    onBack: () -> Unit,
) {
    val snapshot = ui.snapshot
    val prefs = snapshot.prefs
    var showThresholdDialog by remember { mutableStateOf(false) }
    var thresholdDraft by remember { mutableStateOf(prefs.electricityThreshold.toString()) }

    val courseLeadLabels = remember { COURSE_LEAD_OPTIONS.map { "提前 $it 分钟" }.toImmutableList() }
    val examLeadLabels = remember { EXAM_LEAD_OPTIONS.map { "提前 $it 分钟" }.toImmutableList() }
    val busLeadLabels = remember { BUS_LEAD_OPTIONS.map { "提前 $it 分钟" }.toImmutableList() }

    val courseLeadIdx = remember(prefs.courseReminderMinutes) {
        closestOptionIndex(COURSE_LEAD_OPTIONS, prefs.courseReminderMinutes)
    }
    val examLeadIdx = remember(prefs.examReminderMinutes) {
        closestOptionIndex(EXAM_LEAD_OPTIONS, prefs.examReminderMinutes)
    }
    val busLeadIdx = remember(prefs.busDepartureReminderMinutes) {
        closestOptionIndex(BUS_LEAD_OPTIONS, prefs.busDepartureReminderMinutes)
    }

    MochiLazyCompactTitleScaffold(
        title = "通知提醒",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item(key = "notify-live-updates") {
            MochiListSection(
                header = "实时日程提醒（Live Updates）",
                footer = "上课、考试与校车发车前将以实时更新样式推送开始时间与地点，并在结束后 5 分钟自动收起。",
            ) {
                if (Build.VERSION.SDK_INT >= 36) {
                    MochiListRow(
                        title = "实时更新（灵动岛）权限",
                        subtitle = "允许状态栏胶囊与锁屏实时展示",
                        value = if (snapshot.promotedNotificationsAllowed) "已允许" else "去开启",
                        leading = { MochiLucideIcon("sparkles") },
                        chevron = true,
                        onClick = { ui.sendAction("promoted_notifications") },
                    )
                }
                MochiListRow(
                    title = "课程上课提醒",
                    subtitle = "课前推送上课时间与地点",
                    leading = { MochiLucideIcon("book-open") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.courseReminderEnabled,
                            onCheckedChange = { ui.updatePreference("course_reminder_enabled" to it) },
                        )
                    },
                )
                if (prefs.courseReminderEnabled) {
                    MochiListPickerRow(
                        title = "上课前提醒时间",
                        options = courseLeadLabels,
                        selectedIndex = courseLeadIdx,
                        leading = { MochiLucideIcon("clock") },
                        onSelect = { idx ->
                            COURSE_LEAD_OPTIONS.getOrNull(idx)?.let { mins ->
                                ui.updatePreference("course_reminder_minutes" to mins)
                            }
                        },
                    )
                }
                MochiListRow(
                    title = "考试提醒",
                    subtitle = "考前推送考试时间与地点",
                    leading = { MochiLucideIcon("graduation-cap") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.examReminderEnabled,
                            onCheckedChange = { ui.updatePreference("exam_reminder_enabled" to it) },
                        )
                    },
                )
                if (prefs.examReminderEnabled) {
                    MochiListPickerRow(
                        title = "考试前提醒时间",
                        options = examLeadLabels,
                        selectedIndex = examLeadIdx,
                        leading = { MochiLucideIcon("clock") },
                        onSelect = { idx ->
                            EXAM_LEAD_OPTIONS.getOrNull(idx)?.let { mins ->
                                ui.updatePreference("exam_reminder_minutes" to mins)
                            }
                        },
                    )
                }
                MochiListRow(
                    title = "校车通知",
                    leading = { MochiLucideIcon("bus") },
                    trailing = {
                        MochiSwitch(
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
                )
                if (prefs.busNotices) {
                    MochiListRow(
                        title = "发车前实时提醒",
                        trailing = {
                            MochiSwitch(
                                checked = prefs.busDepartureReminder,
                                onCheckedChange = { enabled ->
                                    ui.updatePreference(
                                        "bus_pref_departure" to enabled,
                                        "bus_departure_reminder_enabled" to (prefs.busNotices && enabled),
                                    )
                                },
                            )
                        },
                    )
                    if (prefs.busDepartureReminder) {
                        MochiListPickerRow(
                            title = "发车前提醒时间",
                            options = busLeadLabels,
                            selectedIndex = busLeadIdx,
                            leading = { MochiLucideIcon("clock") },
                            onSelect = { idx ->
                                BUS_LEAD_OPTIONS.getOrNull(idx)?.let { mins ->
                                    ui.updatePreference("bus_departure_reminder_minutes" to mins)
                                }
                            },
                        )
                    }
                    MochiListRow(
                        title = "预约状态变化提醒",
                        trailing = {
                            MochiSwitch(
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
            MochiListSection(header = "校园数据变动") {
                MochiListRow(
                    title = "成绩变化通知",
                    leading = { MochiLucideIcon("chart-bar") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.gradeNotices,
                            onCheckedChange = { ui.updatePreference("grade_update_notification_enabled" to it) },
                        )
                    },
                )
                MochiListRow(
                    title = "课表变化通知",
                    leading = { MochiLucideIcon("calendar-days") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.scheduleNotices,
                            onCheckedChange = { ui.updatePreference("schedule_update_notification_enabled" to it) },
                        )
                    },
                )
                MochiListRow(
                    title = "低电量提醒",
                    leading = { MochiLucideIcon("zap") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.electricityNotices,
                            onCheckedChange = { ui.updatePreference("electricity_alert_enabled" to it) },
                        )
                    },
                )
                MochiListRow(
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

    MochiDialog(
        visible = showThresholdDialog,
        onDismissRequest = { showThresholdDialog = false },
        title = "低电量提醒阈值（度）",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("保存", MochiDialogActionRole.Primary) {
                val parsed = thresholdDraft.trim().toDoubleOrNull()
                if (parsed != null && parsed >= 0.0) {
                    ui.updatePreference("electricity_alert_threshold" to parsed.toString())
                } else {
                    ui.notifyToast("请输入有效数字")
                }
            },
        ),
    ) {
        MochiDialogTextField(
            value = thresholdDraft,
            onValueChange = { thresholdDraft = it },
            placeholder = "例如 20",
            autoFocus = false,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
    }
}

@Composable
fun SettingsAutoSyncPage(
    ui: CampusUiController,
    onBack: () -> Unit,
) {
    val prefs = ui.snapshot.prefs
    var intervalTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    val intervalSheet = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Medium))

    MochiLazyCompactTitleScaffold(
        title = "自动同步",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item(key = "autosync-targets") {
            MochiListSection(header = "定时任务") {
                AutoSyncRow(
                    title = "成绩",
                    intervalText = "${prefs.gradeIntervalValue}${prefs.gradeIntervalUnit}",
                    enabled = prefs.autoGrade,
                    onPickInterval = {
                        intervalTarget = "grade" to "成绩"
                        intervalSheet.show()
                    },
                    onToggle = { ui.updatePreference("auto_grade_enabled" to it) },
                )
                AutoSyncRow(
                    title = "课表",
                    intervalText = "${prefs.scheduleIntervalValue}${prefs.scheduleIntervalUnit}",
                    enabled = prefs.autoSchedule,
                    onPickInterval = {
                        intervalTarget = "schedule" to "课表"
                        intervalSheet.show()
                    },
                    onToggle = { ui.updatePreference("auto_schedule_enabled" to it) },
                )
                AutoSyncRow(
                    title = "电费",
                    intervalText = "${prefs.electricityIntervalValue}${prefs.electricityIntervalUnit}",
                    enabled = prefs.autoElectricity,
                    onPickInterval = {
                        intervalTarget = "electricity" to "电费"
                        intervalSheet.show()
                    },
                    onToggle = { ui.updatePreference("auto_electricity_enabled" to it) },
                )
                AutoSyncRow(
                    title = "网费",
                    intervalText = "${prefs.networkFeeIntervalValue}${prefs.networkFeeIntervalUnit}",
                    enabled = prefs.autoNetworkFee,
                    onPickInterval = {
                        intervalTarget = "network_fee" to "网费"
                        intervalSheet.show()
                    },
                    onToggle = { ui.updatePreference("auto_network_fee_enabled" to it) },
                )
                AutoSyncRow(
                    title = "校车",
                    intervalText = "${prefs.busIntervalValue}${prefs.busIntervalUnit}",
                    enabled = prefs.autoBus,
                    onPickInterval = {
                        intervalTarget = "bus" to "校车"
                        intervalSheet.show()
                    },
                    onToggle = { ui.updatePreference("auto_bus_enabled" to it) },
                )
                MochiListRow(
                    title = "开机自动同步",
                    leading = { MochiLucideIcon("power") },
                    trailing = {
                        MochiSwitch(
                            checked = prefs.bootAutoStart,
                            onCheckedChange = { ui.updatePreference("boot_auto_start" to it) },
                        )
                    },
                )
            }
        }
        item(key = "autosync-web") {
            MochiListSection(header = "采集过程显示网页") {
                MochiListRow(
                    title = "成绩采集时显示网页",
                    trailing = {
                        MochiSwitch(
                            checked = prefs.showGradeWeb,
                            onCheckedChange = { ui.updatePreference("show_grade_collection_web" to it) },
                        )
                    },
                )
                MochiListRow(
                    title = "课表采集时显示网页",
                    trailing = {
                        MochiSwitch(
                            checked = prefs.showScheduleWeb,
                            onCheckedChange = { ui.updatePreference("show_schedule_collection_web" to it) },
                        )
                    },
                )
                MochiListRow(
                    title = "电费采集时显示网页",
                    trailing = {
                        MochiSwitch(
                            checked = prefs.showElectricityWeb,
                            onCheckedChange = { ui.updatePreference("show_electricity_collection_web" to it) },
                        )
                    },
                )
                MochiListRow(
                    title = "校车采集时显示网页",
                    trailing = {
                        MochiSwitch(
                            checked = prefs.showBusWeb,
                            onCheckedChange = { ui.updatePreference("show_bus_collection_web" to it) },
                        )
                    },
                )
            }
        }
    }

    SettingsIntervalSheet(
        sheet = intervalSheet,
        target = intervalTarget,
        onPick = { prefix, option ->
            ui.updatePreference(
                "${prefix}_interval_value" to option.value,
                "${prefix}_interval_unit" to option.unit,
            )
        },
    )
}

@Composable
fun SettingsSyncPage(
    ui: CampusUiController,
    onBack: () -> Unit,
) {
    val snapshot = ui.snapshot
    MochiLazyCompactTitleScaffold(
        title = "同步数据",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item(key = "sync-items") {
            MochiListSection(header = "手动同步") {
                MochiListRow(
                    title = "成绩",
                    value = CampusFormatters.formatSyncTime(snapshot.syncTimes["grades"] ?: 0L),
                    leading = { MochiLucideIcon("chart-bar") },
                    chevron = true,
                    onClick = { ui.sendAction("sync", "grades") },
                )
                MochiListRow(
                    title = "课表与考试",
                    value = CampusFormatters.formatSyncTime(snapshot.syncTimes["schedule"] ?: 0L),
                    leading = { MochiLucideIcon("calendar-days") },
                    chevron = true,
                    onClick = { ui.sendAction("sync", "schedule") },
                )
                MochiListRow(
                    title = "宿舍电费",
                    value = CampusFormatters.formatSyncTime(snapshot.syncTimes["electricity"] ?: 0L),
                    leading = { MochiLucideIcon("zap") },
                    chevron = true,
                    onClick = { ui.sendAction("sync", "electricity") },
                )
                MochiListRow(
                    title = "校园网费",
                    value = CampusFormatters.formatSyncTime(snapshot.syncTimes["networkFee"] ?: 0L),
                    leading = { MochiLucideIcon("wifi") },
                    chevron = true,
                    onClick = { ui.sendAction("sync", "networkFee") },
                )
                MochiListRow(
                    title = "校车",
                    value = CampusFormatters.formatSyncTime(snapshot.syncTimes["bus"] ?: 0L),
                    leading = { MochiLucideIcon("bus") },
                    chevron = true,
                    onClick = { ui.sendAction("sync", "bus") },
                )
                MochiListButton(
                    text = "全部更新",
                    onClick = { ui.sendAction("sync", "all") },
                )
            }
        }
    }
}

@Composable
fun SettingsPermissionsPage(
    ui: CampusUiController,
    onBack: () -> Unit,
) {
    val snapshot = ui.snapshot
    MochiLazyCompactTitleScaffold(
        title = "系统权限",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item(key = "permissions-list") {
            MochiListSection(header = "通知与后台运行") {
                MochiListRow(
                    title = "系统通知",
                    value = if (snapshot.notificationsAllowed) "已允许" else "去设置",
                    leading = { MochiLucideIcon("bell") },
                    chevron = true,
                    onClick = { ui.sendAction("notifications") },
                )
                if (Build.VERSION.SDK_INT >= 36) {
                    MochiListRow(
                        title = "实时更新（灵动岛）",
                        value = if (snapshot.promotedNotificationsAllowed) "已允许" else "去设置",
                        leading = { MochiLucideIcon("sparkles") },
                        chevron = true,
                        onClick = { ui.sendAction("promoted_notifications") },
                    )
                }
                MochiListRow(
                    title = "精确闹钟",
                    value = if (snapshot.alarmAllowed) "已允许" else "去设置",
                    leading = { MochiLucideIcon("clock") },
                    chevron = true,
                    onClick = { ui.sendAction("alarm") },
                )
                MochiListRow(
                    title = "电池优化",
                    value = if (snapshot.batteryAllowed) "已允许" else "去设置",
                    leading = { MochiLucideIcon("shield") },
                    chevron = true,
                    onClick = { ui.sendAction("battery") },
                )
                MochiListRow(
                    title = "自启动管理",
                    value = "去设置",
                    leading = { MochiLucideIcon("power") },
                    chevron = true,
                    onClick = { ui.sendAction("startup") },
                )
                MochiListRow(
                    title = "后台运行权限",
                    value = "去设置",
                    leading = { MochiLucideIcon("settings") },
                    chevron = true,
                    onClick = { ui.sendAction("power") },
                )
            }
        }
    }
}

@Composable
fun SettingsAboutPage(
    ui: CampusUiController,
    onBack: () -> Unit,
) {
    val supportSheet = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large))

    MochiLazyCompactTitleScaffold(
        title = "关于",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item(key = "about-list") {
            MochiListSection(header = "翱翔助手") {
                MochiListRow(
                    title = "当前版本",
                    value = "v3.0.4",
                    leading = { MochiLucideIcon("info") },
                )
                MochiListRow(
                    title = "GitHub 仓库",
                    leading = { MochiLucideIcon("external-link") },
                    chevron = true,
                    onClick = { ui.sendAction("github") },
                )
                MochiListRow(
                    title = "GitCode 仓库",
                    leading = { MochiLucideIcon("external-link") },
                    chevron = true,
                    onClick = { ui.sendAction("repository") },
                )
                MochiListRow(
                    title = "用户交流群",
                    value = "450804497",
                    leading = { MochiLucideIcon("users") },
                    chevron = true,
                    onClick = { ui.copyToClipboard("用户交流群", "450804497") },
                )
                MochiListRow(
                    title = "支持开发",
                    value = "赞赏码",
                    leading = { MochiLucideIcon("heart") },
                    chevron = true,
                    onClick = { supportSheet.show() },
                )
                MochiListButton(
                    text = "检查更新",
                    onClick = { ui.sendAction("updates") },
                )
            }
        }
    }

    MochiSheet(state = supportSheet) {
        MochiSheetHeader(
            title = "支持开发",
            navigationIcon = {
                MochiBarIconButton(onClick = { supportSheet.hide() }) {
                    MochiLucideIcon("x", contentDescription = "关闭")
                }
            },
        )
        MochiSheetContent {
            Image(
                painter = painterResource(id = R.drawable.support_qr),
                contentDescription = "赞赏码",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
            )
        }
    }
}

@Composable
private fun SettingsAccountCard(
    snapshot: CampusUiSnapshot,
    onSwitchOrLogin: () -> Unit,
    onRequestSession: () -> Unit,
    onLogout: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    MochiListCard {
        Row(
            modifier = Modifier
                .mochiListDivider(16.dp)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MochiAvatar(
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
                    style = MochiTheme.textStyles.titleMedium.emphasized(),
                    color = cs.onSurface,
                )
                Text(
                    text = if (snapshot.signedIn) {
                        if (snapshot.longSessionReady) "长期会话有效" else "网页认证已就绪"
                    } else "登录统一身份认证以同步课表、成绩与电费",
                    style = MochiTheme.textStyles.footnote,
                    color = cs.onSurfaceVariant,
                )
            }
            MochiButton(onClick = onSwitchOrLogin, style = MochiButtonStyle.Tonal) {
                Text(if (snapshot.signedIn) "切换" else "登录")
            }
        }
        MochiListRow(
            title = snapshot.longSessionActionLabel,
            enabled = !snapshot.longSessionBusy,
            loading = snapshot.longSessionBusy,
            chevron = !snapshot.longSessionBusy,
            onClick = onRequestSession,
        )
        if (snapshot.signedIn) {
            MochiListButton(
                text = "退出登录",
                destructive = true,
                onClick = onLogout,
            )
        }
    }
}

@Composable
private fun SettingsIntervalSheet(
    sheet: MochiSheetState,
    target: Pair<String, String>?,
    onPick: (String, IntervalOption) -> Unit,
) {
    val retainedTarget = rememberRetained(target)
    MochiSheet(state = sheet) {
        MochiSheetHeader(
            title = "${retainedTarget?.second.orEmpty()}自动同步间隔",
            navigationIcon = {
                MochiBarIconButton(onClick = { sheet.hide() }) {
                    MochiLucideIcon("x", contentDescription = "关闭")
                }
            },
        )
        MochiSheetContent {
            MochiListSection {
                INTERVAL_OPTIONS.forEach { option ->
                    MochiListRow(
                        title = option.label,
                        onClick = {
                            retainedTarget?.first?.let { prefix -> onPick(prefix, option) }
                            sheet.hide()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoSyncRow(
    title: String,
    intervalText: String,
    enabled: Boolean,
    onPickInterval: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    MochiListRow(
        title = title,
        subtitle = "同步间隔 $intervalText",
        leading = { MochiLucideIcon("refresh-cw") },
        onClick = onPickInterval,
        trailing = {
            MochiSwitch(checked = enabled, onCheckedChange = onToggle)
        },
    )
}

private fun closestOptionIndex(options: List<Int>, current: Int): Int {
    val exact = options.indexOf(current)
    if (exact >= 0) return exact
    var bestIdx = 0
    var bestDiff = Int.MAX_VALUE
    for (i in options.indices) {
        val diff = kotlin.math.abs(options[i] - current)
        if (diff < bestDiff) {
            bestDiff = diff
            bestIdx = i
        }
    }
    return bestIdx
}
