package cn.nwpu.campus

import android.app.Activity
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.zip.GZIPInputStream

@Composable
fun <T> rememberRetained(value: T?): T? {
    var retained by remember { mutableStateOf(value) }
    if (value != null) retained = value
    return retained
}

@Immutable
data class CampusToastEvent(
    val seq: Int,
    val title: String,
    val subtitle: String? = null,
    val durationMillis: Long = 2200L,
)

@Immutable
data class NativeDecisionModal(
    val title: String,
    val subtitle: String,
    val body: String,
    val secondaryLabel: String,
    val primaryLabel: String,
    val imageResId: Int,
    val onSecondary: () -> Unit,
    val onPrimary: () -> Unit,
)

@Immutable
data class NativeCredentialsModal(
    val title: String,
    val subtitle: String,
    val usernameHint: String,
    val initialUsername: String,
    val initialPassword: String,
    val positiveLabel: String,
    val onSubmit: (String, String) -> Unit,
    val onCancel: () -> Unit,
)

@Immutable
data class NativeSmsModal(
    val title: String,
    val subtitle: String,
    val verifying: Boolean = false,
    val error: String = "",
    val onSubmit: (String) -> Unit,
    val onCancel: () -> Unit,
)

enum class CampusTab(val id: String, val androidIndex: Int, val label: String) {
    Home("home", 0, "首页"),
    Schedule("schedule", 1, "课表"),
    Grades("grades", 2, "成绩"),
    Matters("matters", 5, "事项"),
    Manage("manage", 3, "管理"),
    Settings("settings", 4, "设置");

    companion object {
        fun fromAndroidIndex(index: Int): CampusTab =
            entries.firstOrNull { it.androidIndex == index } ?: Home
    }
}

@Immutable
data class DayEntry(
    val id: String,
    val name: String,
    val kind: String,
    val date: LocalDate,
    val startTime: String,
    val endTime: String,
    val location: String = "",
    val teacher: String = "",
    val seat: String = "",
    val note: String = "",
    val colorHex: String = "",
    val firstSection: Int = 0,
    val lastSection: Int = 0,
    val courseRef: ScheduleModels.Course? = null,
    val examRef: ScheduleModels.Exam? = null,
    val eventRef: ManualEvent? = null,
)

@Immutable
data class GradeItemUi(
    val course: String,
    val category: String,
    val detail: String,
    val credits: Double,
    val point: Double?,
    val score: Double?,
    val courseId: String,
    val rank: String,
    val publishedAt: String,
    val firstSeenAt: Long,
    val semesterStart: String,
) {
    val pointText: String
        get() = if (point == null || !point.isFinite()) "--" else String.format(Locale.US, "%.1f", point)

    val scoreText: String
        get() = if (score == null || !score.isFinite()) "--" else String.format(Locale.US, "%.0f", score)
}

@Immutable
data class CampusPreferencesUi(
    val mattersEnabled: Boolean = true,
    val darkMode: Boolean = false,
    val monetEnabled: Boolean = false,
    val gradeIndicatorDisabled: Boolean = false,
    val liquidGlass: Boolean = false,
    val themeColor: String = ScheduleModels.DEFAULT_THEME_COLOR,
    val scheduleShowExams: Boolean = true,
    val scheduleView: String = "week",
    val selectedSemesterId: String = "",
    val startupTabIndex: Int = 0,
    val bootAutoStart: Boolean = true,
    val gradeNotices: Boolean = true,
    val scheduleNotices: Boolean = true,
    val electricityNotices: Boolean = true,
    val electricityThreshold: Double = 20.0,
    val busNotices: Boolean = true,
    val busDepartureReminder: Boolean = true,
    val busDepartureReminderMinutes: Int = 30,
    val busStatusReminder: Boolean = true,
    val courseReminderEnabled: Boolean = true,
    val courseReminderMinutes: Int = 15,
    val examReminderEnabled: Boolean = true,
    val examReminderMinutes: Int = 30,
    val autoGrade: Boolean = false,
    val autoSchedule: Boolean = false,
    val autoElectricity: Boolean = false,
    val autoNetworkFee: Boolean = false,
    val autoBus: Boolean = false,
    val showGradeWeb: Boolean = false,
    val showScheduleWeb: Boolean = false,
    val showElectricityWeb: Boolean = false,
    val showBusWeb: Boolean = false,
    val gradeIntervalValue: Int = 10,
    val gradeIntervalUnit: String = "分钟",
    val scheduleIntervalValue: Int = 60,
    val scheduleIntervalUnit: String = "分钟",
    val electricityIntervalValue: Int = 60,
    val electricityIntervalUnit: String = "分钟",
    val networkFeeIntervalValue: Int = 60,
    val networkFeeIntervalUnit: String = "分钟",
    val busIntervalValue: Int = 60,
    val busIntervalUnit: String = "分钟",
)

@Immutable
data class CampusUiSnapshot(
    val signedIn: Boolean = false,
    val profileName: String = "",
    val webSessionReady: Boolean = false,
    val longSessionReady: Boolean = false,
    val longSessionBusy: Boolean = false,
    val alarmAllowed: Boolean = false,
    val batteryAllowed: Boolean = false,
    val notificationsAllowed: Boolean = false,
    val promotedNotificationsAllowed: Boolean = false,
    val portraitGpa: Double = Double.NaN,
    val gpaText: String = "--",
    val weightedText: String = "--",
    val creditsText: String = "0.0",
    val electricityBalance: String? = null,
    val electricityUpdatedAt: Long = 0L,
    val networkFeeBalance: String? = null,
    val networkFeeUpdatedAt: Long = 0L,
    val busSnapshot: BusModels.Snapshot = BusModels.Snapshot(),
    val semesters: List<ScheduleModels.Semester> = emptyList(),
    val courses: List<ScheduleModels.Course> = emptyList(),
    val exams: List<ScheduleModels.Exam> = emptyList(),
    val grades: List<GradeItemUi> = emptyList(),
    val events: List<ManualEvent> = emptyList(),
    val checklists: List<Checklist> = emptyList(),
    val syncTimes: Map<String, Long> = emptyMap(),
    val prefs: CampusPreferencesUi = CampusPreferencesUi(),
) {
    val pendingTodoCount: Int
        get() = checklists.sumOf { it.pendingCount() }

    val activeSemester: ScheduleModels.Semester?
        get() {
            if (semesters.isEmpty()) return null
            return semesters.firstOrNull { it.id == prefs.selectedSemesterId }
                ?: currentSemesterByDate(LocalDate.now())
                ?: semesters.first()
        }

    fun currentSemesterByDate(today: LocalDate): ScheduleModels.Semester? {
        val key = today.toString()
        return semesters.firstOrNull { s ->
            !s.startDate.isNullOrEmpty() && !s.endDate.isNullOrEmpty() &&
                key >= s.startDate && key <= s.endDate
        }
    }

    val longSessionActionLabel: String
        get() = when {
            longSessionBusy -> if (longSessionReady) "正在刷新…" else "正在建立…"
            longSessionReady -> "刷新长期会话"
            else -> "建立长期会话"
        }
}

@Stable
class CampusUiController(
    private val activity: Activity,
    private val store: SharedPreferences,
    private val actionSink: (String, String) -> Unit,
) {
    var snapshot by mutableStateOf(loadSnapshot(false))
        private set
    var syncStatus by mutableStateOf("")
        private set
    var requestedTab by mutableIntStateOf(-1)
        private set
    var requestedTabNonce by mutableIntStateOf(0)
        private set
    var openBusNonce by mutableIntStateOf(0)
        private set
    var toastMessage by mutableStateOf<CampusToastEvent?>(null)
        private set
    var decisionModal by mutableStateOf<NativeDecisionModal?>(null)
        private set
    var credentialsModal by mutableStateOf<NativeCredentialsModal?>(null)
        private set
    var smsModal by mutableStateOf<NativeSmsModal?>(null)
        private set

    private var toastSeq = 0
    private var longSessionBusy = false

    fun showDecisionModal(modal: NativeDecisionModal) {
        decisionModal = modal
    }

    fun dismissDecisionModal() {
        decisionModal = null
    }

    fun showCredentialsModal(modal: NativeCredentialsModal) {
        credentialsModal = modal
    }

    fun dismissCredentialsModal() {
        credentialsModal = null
    }

    fun showSmsModal(modal: NativeSmsModal) {
        smsModal = modal
    }

    fun setSmsVerifying(verifying: Boolean, error: String = "") {
        smsModal = smsModal?.copy(verifying = verifying, error = error)
    }

    fun dismissSmsModal() {
        smsModal = null
    }

    fun refresh() {
        snapshot = loadSnapshot(longSessionBusy)
    }

    fun setLongSessionBusy(busy: Boolean) {
        longSessionBusy = busy
        refresh()
    }

    fun updateSyncStatus(status: String) {
        syncStatus = status
    }

    fun selectAndroidTab(tabIndex: Int) {
        if (tabIndex == 6) {
            openBusNonce++
        } else {
            requestedTab = tabIndex
            requestedTabNonce++
        }
    }

    fun notifyToast(message: String, longDuration: Boolean = false) {
        val cleaned = message.trim()
        if (cleaned.isEmpty()) return
        val (title, subtitle) = splitToastMessage(cleaned)
        val duration = if (longDuration || subtitle != null) 3200L else 2200L
        toastSeq++
        toastMessage = CampusToastEvent(
            seq = toastSeq,
            title = title,
            subtitle = subtitle,
            durationMillis = duration,
        )
    }

    private fun splitToastMessage(message: String): Pair<String, String?> {
        if (message.length <= 18) return message to null
        val delimiters = charArrayOf('，', '；', '：', ',', ';')
        val splitIndex = delimiters
            .map { message.indexOf(it, startIndex = 4) }
            .filter { it in 4..20 }
            .minOrNull()
        if (splitIndex != null && splitIndex + 1 < message.length) {
            val head = message.substring(0, splitIndex).trim()
            val tail = message.substring(splitIndex + 1).trim()
            if (head.isNotEmpty() && tail.isNotEmpty()) return head to tail
        }
        return message to null
    }

    fun sendAction(action: String, value: String = "") {
        actionSink(action, value)
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        notifyToast("已复制")
    }

    fun setLiquidGlass(enabled: Boolean) {
        store.edit().putBoolean("mochi_liquid_glass", enabled).apply()
        refresh()
    }

    fun updatePreference(vararg pairs: Pair<String, Any?>) {
        val delta = JSONObject()
        for ((k, v) in pairs) {
            delta.put(k, v ?: JSONObject.NULL)
        }
        sendAction("save", delta.toString())
        refresh()
    }

    fun saveChecklists(lists: List<Checklist>) {
        val delta = JSONObject().put("checklists_v1", ChecklistStore.toJson(lists))
        sendAction("save", delta.toString())
        refresh()
    }

    fun saveEvents(events: List<ManualEvent>) {
        val delta = JSONObject().put("manual_events_v1", ManualEventStore.toJson(events))
        sendAction("save", delta.toString())
        refresh()
    }

    fun exportBackupJson(): String {
        val s = snapshot
        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAt", LocalDateTime.now().toString())
        val semArr = JSONArray()
        s.semesters.forEach { semArr.put(it.json()) }
        root.put("semesters", semArr)
        val courseArr = JSONArray()
        s.courses.forEach { courseArr.put(it.json()) }
        root.put("courses", courseArr)
        val examArr = JSONArray()
        s.exams.forEach { examArr.put(it.json()) }
        root.put("exams", examArr)
        root.put("events", ManualEventStore.toJson(s.events))
        root.put("checklists", ChecklistStore.toJson(s.checklists))
        return root.toString(2)
    }

    fun importBackupText(rawText: String): Result<String> {
        return runCatching {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) error("内容为空")
            val jsonText = if (trimmed.startsWith("aoxiang-schedule:v1:")) {
                val payload = trimmed.removePrefix("aoxiang-schedule:v1:")
                val compressed = Base64.decode(payload, Base64.DEFAULT)
                GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader().use { it.readText() }
            } else {
                trimmed
            }
            val obj = JSONObject(jsonText)
            val delta = JSONObject()
            val semArr = obj.optJSONArray("semesters") ?: obj.optJSONArray("schedule_semesters")
            val courseArr = obj.optJSONArray("courses") ?: obj.optJSONArray("schedule_courses")
            val examArr = obj.optJSONArray("exams") ?: obj.optJSONArray("schedule_exams")
            val eventArr = obj.optJSONArray("events") ?: obj.optJSONArray("manual_events_v1")
            val listArr = obj.optJSONArray("checklists") ?: obj.optJSONArray("checklists_v1")
            val gradesArr = obj.optJSONArray("grades")
            if (semArr == null && courseArr == null && examArr == null &&
                eventArr == null && listArr == null && gradesArr == null
            ) {
                error("未识别到可导入的校园数据")
            }
            if (semArr != null) delta.put("schedule_semesters", semArr)
            if (courseArr != null) delta.put("schedule_courses", courseArr)
            if (examArr != null) delta.put("schedule_exams", examArr)
            if (eventArr != null) delta.put("manual_events_v1", eventArr)
            if (listArr != null) delta.put("checklists_v1", listArr)
            if (gradesArr != null) delta.put("grades", gradesArr)
            sendAction("save", delta.toString())
            refresh()
            "导入完成"
        }
    }

    fun toggleChecklistItem(checklistId: String, itemId: String) {
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else copyChecklist(list).apply {
                items.forEach { if (it.id == itemId) it.done = !it.done }
            }
        }
        saveChecklists(next)
    }

    fun addChecklistTask(checklistId: String, text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else copyChecklist(list).apply {
                items.add(Checklist.Item("item-${UUID.randomUUID().toString().take(8)}", cleaned))
            }
        }
        saveChecklists(next)
    }

    fun editChecklistTask(checklistId: String, itemId: String, newText: String) {
        val cleaned = newText.trim()
        if (cleaned.isEmpty()) return
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else copyChecklist(list).apply {
                items.forEach { if (it.id == itemId) it.text = cleaned }
            }
        }
        saveChecklists(next)
    }

    fun deleteChecklistTask(checklistId: String, itemId: String) {
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else copyChecklist(list).apply {
                items.removeAll { it.id == itemId }
            }
        }
        saveChecklists(next)
    }

    fun upsertChecklist(checklist: Checklist) {
        val next = snapshot.checklists.toMutableList()
        val idx = next.indexOfFirst { it.id == checklist.id }
        if (idx >= 0) next[idx] = checklist else next.add(checklist)
        saveChecklists(next)
    }

    fun deleteChecklist(checklistId: String) {
        val next = snapshot.checklists.filterNot { it.id == checklistId }
        saveChecklists(next)
    }

    fun upsertEvent(event: ManualEvent) {
        val next = snapshot.events.toMutableList()
        val idx = next.indexOfFirst { it.id == event.id }
        if (idx >= 0) next[idx] = event else next.add(event)
        ManualEventStore.sort(next)
        saveEvents(next)
    }

    fun deleteEvent(eventId: String) {
        val next = snapshot.events.filterNot { it.id == eventId }
        saveEvents(next)
    }

    fun checkEventConflict(candidate: ManualEvent): String? {
        val semester = snapshot.activeSemester
        val sameDayCourses = if (semester != null) {
            val d = candidate.localDate()
            val week = ScheduleUtils.weekNumberForDate(d, semester)
            val dow = d.dayOfWeek.value
            snapshot.courses.filter { it.semesterId.isNullOrEmpty() || it.semesterId == semester.id }
                .flatMap { course ->
                    ScheduleUtils.meetingsForWeekDay(course, week, dow).mapNotNull { slot ->
                        val first = slot.classSections.minOrNull() ?: return@mapNotNull null
                        val last = slot.classSections.maxOrNull() ?: first
                        val loc = slot.location ?: course.location
                        val st = ScheduleModels.sectionTimeFor(semester, loc, d, first)?.start ?: return@mapNotNull null
                        val et = ScheduleModels.sectionTimeFor(semester, loc, d, last)?.end ?: return@mapNotNull null
                        Triple(course.name, st, et)
                    }
                }
        } else emptyList()

        for ((name, st, et) in sameDayCourses) {
            if (candidate.startTime < et && candidate.endTime > st) {
                return "与课程「$name」($st–$et) 时间冲突"
            }
        }
        for (other in snapshot.events) {
            if (other.id == candidate.id) continue
            if (other.occursOn(candidate.localDate()) &&
                candidate.startTime < other.endTime && candidate.endTime > other.startTime
            ) {
                return "与日程「${other.title}」(${other.timeRange()}) 时间冲突"
            }
        }
        return null
    }

    private fun copyChecklist(source: Checklist): Checklist {
        return Checklist.from(source.json()) ?: source
    }

    private fun loadSnapshot(longBusy: Boolean): CampusUiSnapshot {
        val signedIn = PortalSessionPolicy.isAvailable(
            store.getBoolean("credentials_verified", true),
            store.getBoolean("web_session_verified", false),
            store.contains("login_credentials") && store.getString("login_credentials", "").orEmpty().isNotEmpty(),
        )
        val webReady = store.getBoolean("web_session_verified", false) &&
            store.getBoolean("credentials_verified", true)
        val longReady = AxxtSession.hasUsableToken(activity, store)
        val profileName = if (signedIn) store.getString(StudentProfile.KEY, "").orEmpty().trim() else ""

        val rawGrades = loadGradeRecords(store)
        val highestGrades = GradeRecord.keepHighest(rawGrades)
        val ranksJson = runCatching {
            val raw = store.getString(GradeRankStorage.KEY_RANKS, "").orEmpty()
            if (raw.isNotEmpty()) JSONObject(raw) else JSONObject()
        }.getOrDefault(JSONObject())

        val gradeItems = highestGrades.map { g ->
            GradeItemUi(
                course = g.course.orEmpty(),
                category = g.category.orEmpty().ifEmpty { "课程" },
                detail = g.detail.orEmpty(),
                credits = g.credits,
                point = g.point,
                score = g.score,
                courseId = g.courseId.orEmpty(),
                rank = if (g.courseId.isNullOrEmpty()) "" else ranksJson.optString(g.courseId, ""),
                publishedAt = g.publishedAt.orEmpty(),
                firstSeenAt = g.firstSeenAt,
                semesterStart = g.semesterStart.orEmpty(),
            )
        }
        val portraitGpa = store.getString("portrait_gpa", "")?.toDoubleOrNull() ?: Double.NaN
        val gpaText = GradeMath.gpaText(portraitGpa, highestGrades)
        val weightedText = GradeMath.weightedScoreText(highestGrades)
        val totalCredits = highestGrades.filter { it.credits > 0 && it.credits.isFinite() }.sumOf { it.credits }
        val creditsText = String.format(Locale.US, "%.1f", totalCredits)

        val elecRaw = store.getString("electricity_balance", null)?.takeIf { it.isNotBlank() }
        val elecTime = maxOf(
            store.getLong("last_success_electricity", 0L),
            store.getLong("auto_last_electricity", 0L),
        )
        val netRaw = store.getString(NetworkFeeSync.KEY_BALANCE, null)?.takeIf { it.isNotBlank() }
        val netTime = maxOf(
            store.getLong(NetworkFeeSync.KEY_UPDATED, 0L),
            store.getLong("last_success_network_fee", 0L),
        )
        val busSnap = BusStorage.load(store)
        val syncMap = mapOf(
            "grades" to maxOf(store.getLong("last_success_grades", 0L), store.getLong("auto_last_grades", 0L)),
            "schedule" to maxOf(store.getLong("last_success_schedule", 0L), store.getLong("auto_last_schedule", 0L)),
            "electricity" to elecTime,
            "networkFee" to netTime,
            "bus" to maxOf(busSnap.updatedAt, store.getLong("last_success_bus", 0L), store.getLong("bus_last_sync", 0L)),
        )

        val prefs = CampusPreferencesUi(
            mattersEnabled = store.getBoolean("matters_enabled", true),
            darkMode = ScheduleStorage.loadDarkMode(store),
            monetEnabled = store.getBoolean("mochi_monet_enabled", false),
            gradeIndicatorDisabled = store.getBoolean("grade_indicator_disabled", false),
            liquidGlass = store.getBoolean("mochi_liquid_glass", false),
            themeColor = ScheduleStorage.loadThemeColor(store),
            scheduleShowExams = ExamStorage.showExams(store),
            scheduleView = store.getString("schedule_view", "week").orEmpty().ifEmpty { "week" },
            selectedSemesterId = ScheduleStorage.loadSelectedSemester(store),
            startupTabIndex = store.getInt("startup_tab", 0),
            bootAutoStart = store.getBoolean("boot_auto_start", true),
            gradeNotices = store.getBoolean("grade_update_notification_enabled", true),
            scheduleNotices = store.getBoolean("schedule_update_notification_enabled", true),
            electricityNotices = store.getBoolean("electricity_alert_enabled", true),
            electricityThreshold = store.getString("electricity_alert_threshold", "20")?.toDoubleOrNull() ?: 20.0,
            busNotices = store.getBoolean("bus_notices", true),
            busDepartureReminder = store.getBoolean("bus_pref_departure", store.getBoolean("bus_departure_reminder_enabled", true)),
            busDepartureReminderMinutes = store.getInt("bus_departure_reminder_minutes", 30).coerceIn(5, 180),
            busStatusReminder = store.getBoolean("bus_pref_status", store.getBoolean("bus_status_reminder_enabled", true)),
            courseReminderEnabled = store.getBoolean("course_reminder_enabled", true),
            courseReminderMinutes = store.getInt("course_reminder_minutes", 15).coerceIn(5, 180),
            examReminderEnabled = store.getBoolean("exam_reminder_enabled", true),
            examReminderMinutes = store.getInt("exam_reminder_minutes", 30).coerceIn(5, 240),
            autoGrade = store.getBoolean("auto_grade_enabled", false),
            autoSchedule = store.getBoolean("auto_schedule_enabled", false),
            autoElectricity = store.getBoolean("auto_electricity_enabled", false),
            autoNetworkFee = store.getBoolean("auto_network_fee_enabled", false),
            autoBus = store.getBoolean("auto_bus_enabled", false),
            showGradeWeb = store.getBoolean("show_grade_collection_web", false),
            showScheduleWeb = store.getBoolean("show_schedule_collection_web", false),
            showElectricityWeb = store.getBoolean("show_electricity_collection_web", false),
            showBusWeb = store.getBoolean("show_bus_collection_web", false),
            gradeIntervalValue = store.getInt("grade_interval_value", 10).coerceAtLeast(1),
            gradeIntervalUnit = store.getString("grade_interval_unit", "分钟").orEmpty().ifEmpty { "分钟" },
            scheduleIntervalValue = store.getInt("schedule_interval_value", 60).coerceAtLeast(1),
            scheduleIntervalUnit = store.getString("schedule_interval_unit", "分钟").orEmpty().ifEmpty { "分钟" },
            electricityIntervalValue = store.getInt("electricity_interval_value", 60).coerceAtLeast(1),
            electricityIntervalUnit = store.getString("electricity_interval_unit", "分钟").orEmpty().ifEmpty { "分钟" },
            networkFeeIntervalValue = store.getInt("network_fee_interval_value", 60).coerceAtLeast(1),
            networkFeeIntervalUnit = store.getString("network_fee_interval_unit", "分钟").orEmpty().ifEmpty { "分钟" },
            busIntervalValue = store.getInt("bus_interval_value", 60).coerceAtLeast(1),
            busIntervalUnit = store.getString("bus_interval_unit", "分钟").orEmpty().ifEmpty { "分钟" },
        )

        val nm = activity.getSystemService(NotificationManager::class.java)
        val promotedAllowed = if (Build.VERSION.SDK_INT >= 36 && nm != null) {
            runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
        } else {
            nm?.areNotificationsEnabled() ?: true
        }
        return CampusUiSnapshot(
            signedIn = signedIn,
            profileName = profileName,
            webSessionReady = webReady,
            longSessionReady = longReady,
            longSessionBusy = longBusy,
            alarmAllowed = BackgroundPermissionUtils.canScheduleExactAlarms(activity),
            batteryAllowed = BackgroundPermissionUtils.isIgnoringBatteryOptimizations(activity),
            notificationsAllowed = nm?.areNotificationsEnabled() ?: true,
            promotedNotificationsAllowed = promotedAllowed,
            portraitGpa = portraitGpa,
            gpaText = gpaText,
            weightedText = weightedText,
            creditsText = creditsText,
            electricityBalance = elecRaw,
            electricityUpdatedAt = elecTime,
            networkFeeBalance = netRaw,
            networkFeeUpdatedAt = netTime,
            busSnapshot = busSnap,
            semesters = ScheduleStorage.loadSemesters(store),
            courses = ScheduleStorage.loadCourses(store),
            exams = ExamStorage.load(store),
            grades = gradeItems,
            events = ManualEventStore.load(store),
            checklists = ChecklistStore.load(store),
            syncTimes = syncMap,
            prefs = prefs,
        )
    }

    private fun loadGradeRecords(store: SharedPreferences): List<GradeRecord> {
        val result = mutableListOf<GradeRecord>()
        val raw = store.getString("grades", "").orEmpty()
        if (raw.isEmpty()) return result
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i)
                if (obj != null) result.add(GradeRecord.from(obj))
            }
        }
        return result
    }
}

object CampusFormatters {
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
    private val dateTimeFmt = DateTimeFormatter.ofPattern("M/d HH:mm", Locale.CHINA)

    fun formatSyncTime(millis: Long): String {
        if (millis <= 0L) return "未同步"
        val dt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneId.systemDefault())
        return if (dt.toLocalDate() == LocalDate.now()) timeFmt.format(dt) else dateTimeFmt.format(dt)
    }

    fun entriesForDate(
        snapshot: CampusUiSnapshot,
        date: LocalDate,
        semester: ScheduleModels.Semester? = snapshot.activeSemester,
    ): List<DayEntry> {
        val out = mutableListOf<DayEntry>()
        if (semester != null) {
            val week = ScheduleUtils.weekNumberForDate(date, semester)
            val dow = date.dayOfWeek.value
            if (week >= 1) {
                val termCourses = snapshot.courses.filter {
                    it.semesterId.isNullOrEmpty() || it.semesterId == semester.id
                }
                for (course in termCourses) {
                    val meetings = ScheduleUtils.meetingsForWeekDay(course, week, dow)
                    for (slot in meetings) {
                        val first = slot.classSections.minOrNull() ?: continue
                        val last = slot.classSections.maxOrNull() ?: first
                        val loc = slot.location ?: course.location.orEmpty()
                        val st = ScheduleModels.sectionTimeFor(semester, loc, date, first)?.start.orEmpty()
                        val et = ScheduleModels.sectionTimeFor(semester, loc, date, last)?.end.orEmpty()
                        out.add(
                            DayEntry(
                                id = "c-${course.id}-$first-$last",
                                name = course.name.orEmpty(),
                                kind = "课程",
                                date = date,
                                startTime = st,
                                endTime = et,
                                location = loc,
                                teacher = slot.teacher ?: course.teacher.orEmpty(),
                                note = course.notes.orEmpty(),
                                colorHex = course.color.orEmpty(),
                                firstSection = first,
                                lastSection = last,
                                courseRef = course,
                            )
                        )
                    }
                }
            }
        }
        if (snapshot.prefs.scheduleShowExams) {
            for (exam in ExamStorage.examsOnDate(snapshot.exams, date)) {
                val sections = if (semester != null) ExamStorage.examSections(semester, exam, date) else listOf(1)
                out.add(
                    DayEntry(
                        id = "e-${exam.date}-${exam.name}",
                        name = exam.name.orEmpty(),
                        kind = "考试",
                        date = date,
                        startTime = exam.startTime.orEmpty(),
                        endTime = exam.endTime.orEmpty(),
                        location = exam.location.orEmpty(),
                        seat = exam.seat.orEmpty(),
                        note = exam.type.orEmpty(),
                        colorHex = ExamStorage.EXAM_COLOR,
                        firstSection = sections.minOrNull() ?: 1,
                        lastSection = sections.maxOrNull() ?: 1,
                        examRef = exam,
                    )
                )
            }
        }
        if (snapshot.prefs.mattersEnabled) {
            for (ev in ManualEventStore.onDate(snapshot.events, date)) {
                out.add(
                    DayEntry(
                        id = "m-${ev.id}",
                        name = ev.title.orEmpty(),
                        kind = "日程",
                        date = date,
                        startTime = ev.startTime.orEmpty(),
                        endTime = ev.endTime.orEmpty(),
                        note = ev.note.orEmpty(),
                        colorHex = ev.color.orEmpty(),
                        eventRef = ev,
                    )
                )
            }
        }
        return out.sortedWith(compareBy<DayEntry> { it.startTime }.thenBy { it.firstSection })
    }

    fun newestGradesFirst(rows: List<GradeItemUi>): List<GradeItemUi> {
        return rows.sortedWith(
            compareByDescending<GradeItemUi> { parseGradeTimestamp(it.publishedAt) }
                .thenByDescending { it.firstSeenAt }
                .thenByDescending { it.semesterStart }
                .thenBy { it.course }
        )
    }

    private fun parseGradeTimestamp(raw: String): Long {
        val v = raw.trim()
        if (v.isEmpty()) return 0L
        v.toLongOrNull()?.let { num ->
            return if (num > 1_000_000_000_000L) num else num * 1000L
        }
        val cleaned = v.replace('年', '-').replace('月', '-').replace("日", "")
            .replace('/', '-').replace('.', '-').replace('T', ' ')
        return runCatching {
            val datePart = cleaned.substringBefore(' ').split('-')
            if (datePart.size >= 3) {
                val y = datePart[0].toInt()
                val m = datePart[1].toInt()
                val d = datePart[2].toInt()
                val timePart = cleaned.substringAfter(' ', "00:00").substringBefore('+').substringBefore('Z')
                val t = runCatching { LocalTime.parse(timePart.take(5)) }.getOrDefault(LocalTime.MIDNIGHT)
                LocalDateTime.of(LocalDate.of(y, m, d), t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            } else 0L
        }.getOrDefault(0L)
    }

    fun sectionTimesForWeek(
        semester: ScheduleModels.Semester?,
        weekStart: LocalDate,
        weekEntries: List<DayEntry>,
    ): List<ScheduleModels.SectionTime> {
        val count = (semester?.sectionCount ?: 13).coerceIn(1, 24)
        val coursesOnly = weekEntries.filter { it.kind == "课程" }
        val allFriendship = coursesOnly.isNotEmpty() && coursesOnly.all { it.location.contains("友谊") }
        val locHint = if (allFriendship) "友谊" else ""
        return (1..count).map { sec ->
            ScheduleModels.sectionTimeFor(semester, locHint, weekStart, sec)
                ?: ScheduleModels.SectionTime("", "")
        }
    }

    fun semesterWeekLabel(date: LocalDate, semester: ScheduleModels.Semester?): String {
        if (semester == null || semester.startDate.isNullOrEmpty()) return "我的课表"
        val key = date.toString()
        if (key < semester.startDate) return "尚未开学"
        if (!semester.endDate.isNullOrEmpty() && key > semester.endDate) return "学期结束"
        return "第 ${ScheduleUtils.weekNumberForDate(date, semester)} 周"
    }
}
