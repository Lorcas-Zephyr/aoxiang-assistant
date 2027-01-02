package cn.nwpu.campus.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeArkUIViewController
import cn.nwpu.campus.shared.screens.CampusRootApp
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.initMainHandler
import platform.ohos.napi_env
import platform.ohos.napi_value
import kotlin.experimental.ExperimentalNativeApi

/**
 * HarmonyOS (ohosArm64) platform bridge backed by in-memory state + ArkTS NAPI callbacks.
 * ArkTS side can push synced snapshots and handle native actions (SSO WebView, Preferences, Live View).
 */
class OhosCampusBridge(
    private val actionHandler: ((action: String, value: String) -> Unit)? = null,
) : CampusPlatformBridge {
    private var state by mutableStateOf(CampusSnapshotModel())

    fun replaceSnapshot(snapshot: CampusSnapshotModel) {
        state = snapshot
    }

    override fun loadSnapshot(longSessionBusy: Boolean): CampusSnapshotModel =
        state.copy(longSessionBusy = longSessionBusy)

    override fun sendAction(action: String, value: String) {
        actionHandler?.invoke(action, value)
    }

    override fun updatePreferences(pairs: Map<String, Any?>) {
        var p = state.prefs
        for ((k, v) in pairs) {
            when (k) {
                "matters_enabled" -> if (v is Boolean) p = p.copy(mattersEnabled = v)
                "schedule_dark_mode" -> if (v is Boolean) p = p.copy(darkMode = v)
                "dark_mode_pref" -> if (v is String) p = p.copy(darkModePref = v)
                "mochi_glass_material" -> if (v is String) p = p.copy(glassMaterial = v)
                "grade_right_display" -> if (v is String) p = p.copy(gradeRightDisplay = v)
                "mochi_monet_enabled" -> if (v is Boolean) p = p.copy(monetEnabled = v)
                "grade_indicator_disabled" -> if (v is Boolean) p = p.copy(gradeIndicatorDisabled = v)
                "grade_show_detail" -> if (v is Boolean) p = p.copy(gradeShowDetail = v)
                "schedule_theme_color" -> if (v is String) p = p.copy(themeColor = v)
                "schedule_show_exams" -> if (v is Boolean) p = p.copy(scheduleShowExams = v)
                "schedule_view" -> if (v is String) p = p.copy(scheduleView = v)
                "schedule_selected_semester" -> if (v is String) p = p.copy(selectedSemesterId = v)
                "startup_tab" -> if (v is Int) p = p.copy(startupTabIndex = v)
                "course_reminder_enabled" -> if (v is Boolean) p = p.copy(courseReminderEnabled = v)
                "course_reminder_minutes" -> if (v is Int) p = p.copy(courseReminderMinutes = v)
                "exam_reminder_enabled" -> if (v is Boolean) p = p.copy(examReminderEnabled = v)
                "exam_reminder_minutes" -> if (v is Int) p = p.copy(examReminderMinutes = v)
                "live_update_mode" -> if (v is String) p = p.copy(liveUpdateMode = v)
                "bus_notices" -> if (v is Boolean) p = p.copy(busNotices = v)
                "bus_pref_departure" -> if (v is Boolean) p = p.copy(busDepartureReminder = v)
                "bus_departure_reminder_minutes" -> if (v is Int) p = p.copy(busDepartureReminderMinutes = v)
                "bus_pref_status" -> if (v is Boolean) p = p.copy(busStatusReminder = v)
                "auto_grade_enabled" -> if (v is Boolean) p = p.copy(autoGrade = v)
                "auto_schedule_enabled" -> if (v is Boolean) p = p.copy(autoSchedule = v)
                "auto_electricity_enabled" -> if (v is Boolean) p = p.copy(autoElectricity = v)
                "auto_network_fee_enabled" -> if (v is Boolean) p = p.copy(autoNetworkFee = v)
                "auto_bus_enabled" -> if (v is Boolean) p = p.copy(autoBus = v)
                "grade_interval_value" -> if (v is Int) p = p.copy(gradeIntervalValue = v)
                "grade_interval_unit" -> if (v is String) p = p.copy(gradeIntervalUnit = v)
                "schedule_interval_value" -> if (v is Int) p = p.copy(scheduleIntervalValue = v)
                "schedule_interval_unit" -> if (v is String) p = p.copy(scheduleIntervalUnit = v)
                "electricity_interval_value" -> if (v is Int) p = p.copy(electricityIntervalValue = v)
                "electricity_interval_unit" -> if (v is String) p = p.copy(electricityIntervalUnit = v)
                "network_fee_interval_value" -> if (v is Int) p = p.copy(networkFeeIntervalValue = v)
                "network_fee_interval_unit" -> if (v is String) p = p.copy(networkFeeIntervalUnit = v)
                "bus_interval_value" -> if (v is Int) p = p.copy(busIntervalValue = v)
                "bus_interval_unit" -> if (v is String) p = p.copy(busIntervalUnit = v)
            }
        }
        state = state.copy(prefs = p)
        actionHandler?.invoke("prefs", pairs.entries.joinToString("&") { "${it.key}=${it.value}" })
    }

    override fun saveChecklists(lists: List<ChecklistModel>) {
        state = state.copy(checklists = lists)
    }

    override fun saveEvents(events: List<EventModel>) {
        state = state.copy(events = events)
    }

    override fun copyToClipboard(label: String, text: String) {
        actionHandler?.invoke("clipboard", text)
    }

    override fun exportBackupJson(): String = "{}"

    override fun importBackupText(rawText: String): Result<String> =
        Result.failure(IllegalStateException("请通过鸿蒙原生存储桥接导入备份"))

    override fun checkEventConflict(candidate: EventModel): String? {
        for (other in state.events) {
            if (other.id == candidate.id) continue
            val d = CampusDate.parseOrNull(candidate.date) ?: continue
            if (other.occursOn(d) && candidate.startTime < other.endTime && candidate.endTime > other.startTime) {
                return "与日程「${other.title}」(${other.timeRange()}) 时间冲突"
            }
        }
        return null
    }

    @Composable
    override fun SupportQrContent() {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "感谢支持翱翔助手开发",
                fontSize = 14.sp,
                color = MochiKmpTheme.colors.onSurfaceVariant,
            )
        }
    }
}

private val ohosBridge = OhosCampusBridge()
private val ohosController = CampusAppController(ohosBridge)

/**
 * Exported HarmonyOS ArkUI entry point for Tencent ovCompose (`libkn.so`).
 * Call `MainArkUIViewController(env)` from `entry/src/main/cpp/napi_init.cpp` to mount the shared Compose UI.
 */
@OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)
@CName("MainArkUIViewController")
fun MainArkUIViewController(env: napi_env): napi_value {
    initMainHandler(env)
    return ComposeArkUIViewController(env) {
        CampusRootApp(ui = ohosController)
    }
}
