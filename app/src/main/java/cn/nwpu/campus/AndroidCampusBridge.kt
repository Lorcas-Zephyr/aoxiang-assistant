package cn.nwpu.campus

import android.app.Activity
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cn.nwpu.campus.shared.BusReservationModel
import cn.nwpu.campus.shared.BusRouteModel
import cn.nwpu.campus.shared.BusSnapshotModel
import cn.nwpu.campus.shared.BusTripModel
import cn.nwpu.campus.shared.CampusPlatformBridge
import cn.nwpu.campus.shared.CampusPrefsModel
import cn.nwpu.campus.shared.CampusSnapshotModel
import cn.nwpu.campus.shared.ChecklistItemModel
import cn.nwpu.campus.shared.ChecklistModel
import cn.nwpu.campus.shared.CourseModel
import cn.nwpu.campus.shared.CourseSlotModel
import cn.nwpu.campus.shared.EventModel
import cn.nwpu.campus.shared.ExamModel
import cn.nwpu.campus.shared.GradeModel
import cn.nwpu.campus.shared.SectionTimeModel
import cn.nwpu.campus.shared.SemesterModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import java.util.zip.GZIPInputStream

internal class AndroidCampusBridge(
    private val activity: Activity,
    private val store: SharedPreferences,
    private val actionSink: (String, String) -> Unit,
) : CampusPlatformBridge {

    override fun sendAction(action: String, value: String) {
        actionSink(action, value)
    }

    override fun updatePreferences(pairs: Map<String, Any?>) {
        val delta = JSONObject()
        for ((k, v) in pairs) {
            delta.put(k, v ?: JSONObject.NULL)
        }
        sendAction("save", delta.toString())
    }

    override fun saveChecklists(lists: List<ChecklistModel>) {
        val javaLists = lists.map { cl ->
            Checklist(cl.id, cl.title, cl.deadline, cl.reminderMinutes).apply {
                color = cl.colorHex
                createdAt = cl.createdAt
                items = ArrayList(cl.items.map { item ->
                    Checklist.Item(item.id, item.text).apply { done = item.done }
                })
            }
        }
        val delta = JSONObject().put("checklists_v1", ChecklistStore.toJson(javaLists))
        sendAction("save", delta.toString())
    }

    override fun saveEvents(events: List<EventModel>) {
        val javaEvents = ArrayList(events.map { ev ->
            ManualEvent(ev.id, ev.title, ev.date, ev.startTime, ev.endTime).apply {
                note = ev.note.takeIf { it.isNotBlank() }
                weekly = ev.weekly
                repeatWeeks = ev.repeatWeeks
                color = ev.colorHex
            }
        })
        ManualEventStore.sort(javaEvents)
        val delta = JSONObject().put("manual_events_v1", ManualEventStore.toJson(javaEvents))
        sendAction("save", delta.toString())
    }

    override fun copyToClipboard(label: String, text: String) {
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    override fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAt", LocalDateTime.now().toString())
        val semArr = JSONArray()
        ScheduleStorage.loadSemesters(store).forEach { semArr.put(it.json()) }
        root.put("semesters", semArr)
        val courseArr = JSONArray()
        ScheduleStorage.loadCourses(store).forEach { courseArr.put(it.json()) }
        root.put("courses", courseArr)
        val examArr = JSONArray()
        ExamStorage.load(store).forEach { examArr.put(it.json()) }
        root.put("exams", examArr)
        root.put("events", ManualEventStore.toJson(ManualEventStore.load(store)))
        root.put("checklists", ChecklistStore.toJson(ChecklistStore.load(store)))
        return root.toString(2)
    }

    override fun importBackupText(rawText: String): Result<String> {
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
            "导入完成"
        }
    }

    override fun checkEventConflict(candidate: EventModel): String? {
        val d = runCatching { LocalDate.parse(candidate.date) }.getOrNull() ?: return null
        val semesters = ScheduleStorage.loadSemesters(store)
        val selectedId = ScheduleStorage.loadSelectedSemester(store)
        val semester = semesters.firstOrNull { it.id == selectedId }
            ?: semesters.firstOrNull { s ->
                !s.startDate.isNullOrEmpty() && !s.endDate.isNullOrEmpty() &&
                    d.toString() >= s.startDate && d.toString() <= s.endDate
            }
            ?: semesters.firstOrNull()

        if (semester != null) {
            val week = ScheduleUtils.weekNumberForDate(d, semester)
            val dow = d.dayOfWeek.value
            val courses = ScheduleStorage.loadCourses(store)
            for (course in courses) {
                if (!course.semesterId.isNullOrEmpty() && course.semesterId != semester.id) continue
                for (slot in ScheduleUtils.meetingsForWeekDay(course, week, dow)) {
                    val first = slot.classSections.minOrNull() ?: continue
                    val last = slot.classSections.maxOrNull() ?: first
                    val loc = slot.location ?: course.location
                    val st = ScheduleModels.sectionTimeFor(semester, loc, d, first)?.start ?: continue
                    val et = ScheduleModels.sectionTimeFor(semester, loc, d, last)?.end ?: continue
                    if (candidate.startTime < et && candidate.endTime > st) {
                        return "与课程「${course.name}」($st–$et) 时间冲突"
                    }
                }
            }
        }
        for (other in ManualEventStore.load(store)) {
            if (other.id == candidate.id) continue
            if (other.occursOn(d) &&
                candidate.startTime < other.endTime && candidate.endTime > other.startTime
            ) {
                return "与日程「${other.title}」(${other.timeRange()}) 时间冲突"
            }
        }
        return null
    }

    @Composable
    override fun SupportQrContent() {
        Image(
            painter = painterResource(id = R.drawable.support_qr),
            contentDescription = "赞赏码",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
        )
    }

    override fun loadSnapshot(longSessionBusy: Boolean): CampusSnapshotModel {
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

        val gradeModels = highestGrades.map { g ->
            GradeModel(
                course = g.course.orEmpty(),
                category = g.category.orEmpty().ifEmpty { "课程" },
                detail = g.detail.orEmpty(),
                credits = g.credits,
                point = g.point,
                score = g.score,
                gradeText = g.gradeText.orEmpty(),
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

        val javaBus = BusStorage.load(store)
        val busModel = BusSnapshotModel(
            updatedAt = javaBus.updatedAt,
            routes = javaBus.routes.orEmpty().map { r ->
                BusRouteModel(
                    objId = r.objId.orEmpty(),
                    name = r.name.orEmpty(),
                    startStation = r.startStation.orEmpty(),
                    endStation = r.endStation.orEmpty(),
                    studentCharge = r.studentCharge.orEmpty(),
                    staffCharge = r.staffCharge.orEmpty(),
                )
            },
            trips = javaBus.trips.orEmpty().map { t ->
                BusTripModel(
                    objId = t.objId.orEmpty(),
                    date = t.date.orEmpty(),
                    routeId = t.routeId.orEmpty(),
                    routeName = t.routeName.orEmpty(),
                    departTime = t.departTime.orEmpty(),
                    deadline = t.deadline.orEmpty(),
                    hint = t.hint.orEmpty(),
                    note = t.note.orEmpty(),
                    capacity = t.capacity,
                    booked = t.booked,
                    remaining = t.remaining,
                    open = t.open,
                )
            },
            reservations = javaBus.reservations.orEmpty().map { r ->
                BusReservationModel(
                    orderNo = r.orderNo.orEmpty(),
                    status = r.status.orEmpty(),
                    reviewer = r.reviewer.orEmpty(),
                    routeName = r.routeName.orEmpty(),
                    date = r.date.orEmpty(),
                    departTime = r.departTime.orEmpty(),
                    fee = r.fee.orEmpty(),
                    driverPhone = r.driverPhone.orEmpty(),
                    summary = r.summary.orEmpty(),
                )
            },
        )

        val syncMap = mapOf(
            "grades" to maxOf(store.getLong("last_success_grades", 0L), store.getLong("auto_last_grades", 0L)),
            "schedule" to maxOf(store.getLong("last_success_schedule", 0L), store.getLong("auto_last_schedule", 0L)),
            "electricity" to elecTime,
            "networkFee" to netTime,
            "bus" to maxOf(javaBus.updatedAt, store.getLong("last_success_bus", 0L), store.getLong("bus_last_sync", 0L)),
        )

        val today = LocalDate.now()
        val javaSemesters = ScheduleStorage.loadSemesters(store)
        val semesterModels = javaSemesters.map { sem ->
            val count = sem.sectionCount.coerceIn(1, 24)
            val times = (1..count).map { sec ->
                val t = ScheduleModels.sectionTimeFor(sem, "", today, sec)
                SectionTimeModel(t?.start.orEmpty(), t?.end.orEmpty())
            }
            SemesterModel(
                id = sem.id.orEmpty(),
                name = sem.name.orEmpty(),
                startDate = sem.startDate.orEmpty(),
                endDate = sem.endDate.orEmpty(),
                weekCount = sem.weekCount,
                sectionCount = count,
                sectionTimes = times,
            )
        }

        val courseModels = ScheduleStorage.loadCourses(store).map { course ->
            CourseModel(
                id = course.id.orEmpty(),
                name = course.name.orEmpty(),
                semesterId = course.semesterId.orEmpty(),
                code = course.code.orEmpty(),
                credits = course.credits,
                teacher = course.teacher.orEmpty(),
                location = course.location.orEmpty(),
                assessmentLabel = course.assessmentMethod?.label.orEmpty(),
                notes = course.notes.orEmpty(),
                colorHex = course.color.orEmpty(),
                timeSlots = course.timeSlots.orEmpty().map { slot ->
                    CourseSlotModel(
                        weekRange = slot.weekRange.orEmpty(),
                        repeatRule = slot.repeatRule?.name ?: "ALL",
                        dayOfWeek = slot.dayOfWeek,
                        classSections = slot.classSections.orEmpty().toList(),
                        teacher = slot.teacher.orEmpty(),
                        location = slot.location.orEmpty(),
                        formattedSlot = ScheduleUtils.formatSlot(slot).orEmpty(),
                    )
                },
            )
        }

        val examModels = ExamStorage.load(store).map { ex ->
            ExamModel(
                name = ex.name.orEmpty(),
                type = ex.type.orEmpty(),
                date = ex.date.orEmpty(),
                startTime = ex.startTime.orEmpty(),
                endTime = ex.endTime.orEmpty(),
                location = ex.location.orEmpty(),
                seat = ex.seat.orEmpty(),
                semesterId = ex.semesterId.orEmpty(),
            )
        }

        val eventModels = ManualEventStore.load(store).map { ev ->
            EventModel(
                id = ev.id.orEmpty(),
                title = ev.title.orEmpty(),
                date = ev.date.orEmpty(),
                startTime = ev.startTime.orEmpty(),
                endTime = ev.endTime.orEmpty(),
                note = ev.note.orEmpty(),
                weekly = ev.weekly,
                repeatWeeks = ev.repeatWeeks,
                colorHex = ev.color.orEmpty().ifBlank { "#E07839" },
            )
        }

        val checklistModels = ChecklistStore.load(store).map { cl ->
            ChecklistModel(
                id = cl.id.orEmpty(),
                title = cl.title.orEmpty(),
                deadline = cl.deadline.orEmpty(),
                reminderMinutes = cl.reminderMinutes,
                colorHex = cl.color.orEmpty().ifBlank { "#477CDC" },
                createdAt = cl.createdAt,
                items = cl.items.orEmpty().map { it ->
                    ChecklistItemModel(
                        id = it.id.orEmpty(),
                        text = it.text.orEmpty(),
                        done = it.done,
                    )
                },
            )
        }

        val supportsMonet = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val monetEnabled = store.getBoolean("mochi_monet_enabled", false)
        val dynamicAccentArgb = if (supportsMonet && monetEnabled) {
            runCatching { activity.getColor(android.R.color.system_accent1_500) }.getOrNull()
        } else null

        val storedGlass = store.getString("mochi_glass_material", null)
        val glassMaterial = when (storedGlass) {
            "default", "frosted", "liquid" -> storedGlass
            else -> if (store.getBoolean("mochi_liquid_glass", false)) "liquid" else "default"
        }

        val prefs = CampusPrefsModel(
            mattersEnabled = store.getBoolean("matters_enabled", true),
            darkMode = ScheduleStorage.resolveDarkMode(activity, store),
            darkModePref = ScheduleStorage.loadDarkModePref(store),
            glassMaterial = glassMaterial,
            monetEnabled = monetEnabled,
            gradeIndicatorDisabled = store.getBoolean("grade_indicator_disabled", false),
            gradeShowDetail = store.getBoolean("grade_show_detail", true),
            gradeRightDisplay = store.getString("grade_right_display", "gpa").orEmpty().ifEmpty { "gpa" },
            themeColor = ScheduleStorage.loadThemeColor(store),
            dynamicAccentArgb = dynamicAccentArgb,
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
            liveUpdateMode = LiveUpdateNotifier.loadMode(store),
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
        val supportsPromoted = Build.VERSION.SDK_INT >= 36
        val promotedAllowed = if (supportsPromoted && nm != null) {
            runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
        } else {
            nm?.areNotificationsEnabled() ?: true
        }

        return CampusSnapshotModel(
            signedIn = signedIn,
            profileName = profileName,
            webSessionReady = webReady,
            longSessionReady = longReady,
            longSessionBusy = longSessionBusy,
            alarmAllowed = BackgroundPermissionUtils.canScheduleExactAlarms(activity),
            batteryAllowed = BackgroundPermissionUtils.isIgnoringBatteryOptimizations(activity),
            notificationsAllowed = nm?.areNotificationsEnabled() ?: true,
            promotedNotificationsAllowed = promotedAllowed,
            supportsDynamicColor = supportsMonet,
            supportsPromotedNotifications = supportsPromoted,
            gpaText = gpaText,
            weightedText = weightedText,
            creditsText = creditsText,
            electricityBalance = elecRaw,
            electricityUpdatedAt = elecTime,
            networkFeeBalance = netRaw,
            networkFeeUpdatedAt = netTime,
            busSnapshot = busModel,
            semesters = semesterModels,
            courses = courseModels,
            exams = examModels,
            grades = gradeModels,
            events = eventModels,
            checklists = checklistModels,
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
