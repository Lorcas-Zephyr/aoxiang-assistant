package cn.nwpu.campus.shared

import androidx.compose.runtime.Immutable

/**
 * Pure Kotlin Multiplatform calendar date (ISO-8601 yyyy-MM-dd) with zero java.time dependency
 * so the entire UI & formatting layer compiles identically for Android and HarmonyOS (ohosArm64).
 */
@Immutable
data class CampusDate(val year: Int, val month: Int, val day: Int) : Comparable<CampusDate> {
    override fun compareTo(other: CampusDate): Int =
        compareValuesBy(this, other, { it.year }, { it.month }, { it.day })

    fun toIsoString(): String =
        "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    /** 1 = Monday .. 7 = Sunday */
    fun dayOfWeek(): Int {
        val d = toEpochDay()
        return (((d + 3L) % 7L + 7L) % 7L).toInt() + 1
    }

    fun toEpochDay(): Long {
        val y = year.toLong()
        val m = month.toLong()
        val d = day.toLong()
        var total = 365L * y
        if (y >= 0) {
            total += (y + 3) / 4 - (y + 99) / 100 + (y + 399) / 400
        } else {
            total -= y / -4 - y / -100 + y / -400
        }
        total += (367 * m - 362) / 12
        total += d - 1
        if (m > 2) {
            total--
            if (!isLeapYear(year)) total--
        }
        return total - 719528L
    }

    fun plusDays(days: Int): CampusDate = fromEpochDay(toEpochDay() + days)

    fun plusWeeks(weeks: Int): CampusDate = plusDays(weeks * 7)

    fun mondayOnOrBefore(): CampusDate = plusDays(-(dayOfWeek() - 1))

    fun daysUntil(other: CampusDate): Long = other.toEpochDay() - toEpochDay()

    companion object {
        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 30
        }

        fun parseOrNull(iso: String?): CampusDate? {
            if (iso.isNullOrBlank()) return null
            val parts = iso.trim().substringBefore(' ').substringBefore('T').split('-')
            if (parts.size < 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return CampusDate(y, m, d)
        }

        fun fromEpochDay(epochDay: Long): CampusDate {
            var zeroDay = epochDay + 719528L - 60L
            var adjust = 0L
            if (zeroDay < 0) {
                val adjustCycles = (zeroDay + 1) / 146097L - 1
                adjust = adjustCycles * 400L
                zeroDay += -adjustCycles * 146097L
            }
            var yearEst = (400L * zeroDay + 591L) / 146097L
            var doyEst = zeroDay - (365L * yearEst + yearEst / 4L - yearEst / 100L + yearEst / 400L)
            if (doyEst < 0) {
                yearEst--
                doyEst = zeroDay - (365L * yearEst + yearEst / 4L - yearEst / 100L + yearEst / 400L)
            }
            yearEst += adjust
            val marchDoy0 = doyEst.toInt()
            val marchMonth0 = (marchDoy0 * 5 + 2) / 153
            val month = (marchMonth0 + 2) % 12 + 1
            val dom = marchDoy0 - (marchMonth0 * 306 + 5) / 10 + 1
            val year = (yearEst + marchMonth0 / 10).toInt()
            return CampusDate(year, month, dom)
        }
    }
}

@Immutable
data class CampusTime(val hour: Int, val minute: Int) : Comparable<CampusTime> {
    override fun compareTo(other: CampusTime): Int =
        compareValuesBy(this, other, { it.hour }, { it.minute })

    fun toHHmm(): String =
        "${hour.coerceIn(0, 23).toString().padStart(2, '0')}:${minute.coerceIn(0, 59).toString().padStart(2, '0')}"

    fun toMinutes(): Int = hour * 60 + minute

    companion object {
        fun parseOrNull(raw: String?): CampusTime? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.trim().split(':')
            if (parts.size < 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].take(2).toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return CampusTime(h, m)
        }
    }
}

enum class CampusTabId(val androidIndex: Int, val label: String) {
    Home(0, "首页"),
    Schedule(1, "课表"),
    Grades(2, "成绩"),
    Matters(5, "事项"),
    Manage(3, "管理"),
    Settings(4, "设置");

    companion object {
        fun fromAndroidIndex(index: Int): CampusTabId =
            entries.firstOrNull { it.androidIndex == index } ?: Home
    }
}

@Immutable
data class SectionTimeModel(val start: String, val end: String)

@Immutable
data class SemesterModel(
    val id: String,
    val name: String,
    val startDate: String,
    val endDate: String,
    val weekCount: Int,
    val sectionCount: Int,
    val sectionTimes: List<SectionTimeModel>,
)

@Immutable
data class CourseSlotModel(
    val weekRange: String,
    val repeatRule: String, // "ALL", "ODD", "EVEN"
    val dayOfWeek: Int,
    val classSections: List<Int>,
    val teacher: String = "",
    val location: String = "",
    val formattedSlot: String = "",
)

@Immutable
data class CourseModel(
    val id: String,
    val name: String,
    val semesterId: String,
    val code: String = "",
    val credits: Double? = null,
    val teacher: String = "",
    val location: String = "",
    val assessmentLabel: String = "",
    val notes: String = "",
    val colorHex: String = "",
    val timeSlots: List<CourseSlotModel> = emptyList(),
)

@Immutable
data class ExamModel(
    val name: String,
    val type: String = "",
    val date: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val location: String = "",
    val seat: String = "",
    val semesterId: String = "",
)

@Immutable
data class GradeModel(
    val course: String,
    val category: String,
    val detail: String,
    val credits: Double,
    val point: Double?,
    val score: Double?,
    val gradeText: String = "",
    val courseId: String,
    val rank: String,
    val publishedAt: String,
    val firstSeenAt: Long,
    val semesterStart: String,
) {
    val pointText: String
        get() = if (point == null || !point.isFinite()) "--" else formatDecimal(point, 1)

    val scoreText: String
        get() = if (score == null || !score.isFinite()) "--" else formatDecimal(score, 0)
}

@Immutable
data class EventModel(
    val id: String,
    val title: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val note: String = "",
    val weekly: Boolean = false,
    val repeatWeeks: Int = 1,
    val colorHex: String = "#E07839",
) {
    fun timeRange(): String = listOf(startTime, endTime).filter { it.isNotBlank() }.joinToString("–")

    fun dateLabel(): String {
        val d = CampusDate.parseOrNull(date) ?: return date
        val w = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")[d.dayOfWeek()]
        return "${d.month}月${d.day}日 $w"
    }

    fun repeatLabel(): String = if (weekly && repeatWeeks > 1) "每周重复 ${repeatWeeks}周" else ""

    fun occursOn(target: CampusDate): Boolean {
        val start = CampusDate.parseOrNull(date) ?: return false
        val diff = start.daysUntil(target)
        if (diff == 0L) return true
        if (!weekly || diff < 0L) return false
        return diff % 7L == 0L && (diff / 7L) < repeatWeeks.coerceAtLeast(1)
    }
}

@Immutable
data class ChecklistItemModel(
    val id: String,
    val text: String,
    val done: Boolean = false,
)

@Immutable
data class ChecklistModel(
    val id: String,
    val title: String,
    val deadline: String = "",
    val reminderMinutes: Int = 30,
    val colorHex: String = "#477CDC",
    val createdAt: Long = 0L,
    val items: List<ChecklistItemModel> = emptyList(),
) {
    fun doneCount(): Int = items.count { it.done }
    fun pendingCount(): Int = items.count { !it.done }
    fun allDone(): Boolean = items.isNotEmpty() && items.all { it.done }
    fun progress(): Float = if (items.isEmpty()) 0f else doneCount().toFloat() / items.size.toFloat()
}

@Immutable
data class BusRouteModel(
    val objId: String = "",
    val name: String = "",
    val startStation: String = "",
    val endStation: String = "",
    val studentCharge: String = "",
    val staffCharge: String = "",
) {
    fun stationText(): String =
        if (startStation.isNotBlank() && endStation.isNotBlank()) "$startStation → $endStation"
        else startStation.ifBlank { endStation }
}

@Immutable
data class BusTripModel(
    val objId: String = "",
    val date: String = "",
    val routeId: String = "",
    val routeName: String = "",
    val departTime: String = "",
    val deadline: String = "",
    val hint: String = "",
    val note: String = "",
    val capacity: Int = 0,
    val booked: Int = 0,
    val remaining: Int = -1,
    val open: Boolean = false,
)

@Immutable
data class BusReservationModel(
    val orderNo: String = "",
    val status: String = "",
    val reviewer: String = "",
    val routeName: String = "",
    val date: String = "",
    val departTime: String = "",
    val fee: String = "",
    val driverPhone: String = "",
    val summary: String = "",
)

@Immutable
data class BusSnapshotModel(
    val updatedAt: Long = 0L,
    val routes: List<BusRouteModel> = emptyList(),
    val trips: List<BusTripModel> = emptyList(),
    val reservations: List<BusReservationModel> = emptyList(),
)

@Immutable
data class DayEntryModel(
    val id: String,
    val name: String,
    val kind: String,
    val date: CampusDate,
    val startTime: String,
    val endTime: String,
    val location: String = "",
    val teacher: String = "",
    val seat: String = "",
    val note: String = "",
    val colorHex: String = "",
    val firstSection: Int = 0,
    val lastSection: Int = 0,
    val courseRef: CourseModel? = null,
    val examRef: ExamModel? = null,
    val eventRef: EventModel? = null,
)

@Immutable
data class CampusPrefsModel(
    val mattersEnabled: Boolean = true,
    val darkMode: Boolean = false,
    val darkModePref: String = "off",
    val monetEnabled: Boolean = false,
    val gradeIndicatorDisabled: Boolean = false,
    val gradeShowDetail: Boolean = true,
    val gradeRightDisplay: String = "gpa",
    val themeColor: String = "#5F7FE8",
    val dynamicAccentArgb: Int? = null,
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
    val liveUpdateMode: String = "default",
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
data class CampusSnapshotModel(
    val versionLabel: String? = null,
    val signedIn: Boolean = false,
    val profileName: String = "",
    val webSessionReady: Boolean = false,
    val longSessionReady: Boolean = false,
    val longSessionBusy: Boolean = false,
    val alarmAllowed: Boolean = false,
    val batteryAllowed: Boolean = false,
    val notificationsAllowed: Boolean = false,
    val promotedNotificationsAllowed: Boolean = false,
    val supportsDynamicColor: Boolean = false,
    val supportsPromotedNotifications: Boolean = false,
    val gpaText: String = "--",
    val weightedText: String = "--",
    val creditsText: String = "0.0",
    val electricityBalance: String? = null,
    val electricityUpdatedAt: Long = 0L,
    val networkFeeBalance: String? = null,
    val networkFeeUpdatedAt: Long = 0L,
    val busSnapshot: BusSnapshotModel = BusSnapshotModel(),
    val semesters: List<SemesterModel> = emptyList(),
    val courses: List<CourseModel> = emptyList(),
    val exams: List<ExamModel> = emptyList(),
    val grades: List<GradeModel> = emptyList(),
    val events: List<EventModel> = emptyList(),
    val checklists: List<ChecklistModel> = emptyList(),
    val syncTimes: Map<String, Long> = emptyMap(),
    val prefs: CampusPrefsModel = CampusPrefsModel(),
) {
    val pendingTodoCount: Int
        get() = checklists.sumOf { it.pendingCount() }

    val activeSemester: SemesterModel?
        get() {
            if (semesters.isEmpty()) return null
            return semesters.firstOrNull { it.id == prefs.selectedSemesterId }
                ?: currentSemesterByDate(currentLocalDate())
                ?: semesters.first()
        }

    fun currentSemesterByDate(today: CampusDate): SemesterModel? {
        val key = today.toIsoString()
        return semesters.firstOrNull { s ->
            s.startDate.isNotEmpty() && s.endDate.isNotEmpty() &&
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

@Immutable
data class CampusToastModel(
    val seq: Int,
    val title: String,
    val subtitle: String? = null,
    val durationMillis: Long = 2200L,
)

@Immutable
data class NativeDecisionModalModel(
    val title: String,
    val subtitle: String,
    val body: String,
    val secondaryLabel: String,
    val primaryLabel: String,
    val showSupportImage: Boolean = false,
    val onSecondary: () -> Unit = {},
    val onPrimary: () -> Unit = {},
)

@Immutable
data class NativeCredentialsModalModel(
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
data class NativeSmsModalModel(
    val title: String,
    val subtitle: String,
    val verifying: Boolean = false,
    val error: String = "",
    val onSubmit: (String) -> Unit,
    val onCancel: () -> Unit,
)

fun formatDecimal(value: Double, decimals: Int): String {
    if (!value.isFinite()) return "--"
    if (decimals <= 0) return kotlin.math.round(value).toLong().toString()
    var factor = 1L
    repeat(decimals) { factor *= 10L }
    val scaled = kotlin.math.round(value * factor).toLong()
    val sign = if (scaled < 0) "-" else ""
    val absVal = kotlin.math.abs(scaled)
    val whole = absVal / factor
    val frac = (absVal % factor).toString().padStart(decimals, '0')
    return "$sign$whole.$frac"
}

object CampusSharedFormatters {
    const val EXAM_COLOR_HEX = "#E53935"

    private val defaultSectionStarts = listOf(
        "08:30" to "09:15",
        "09:25" to "10:10",
        "10:30" to "11:15",
        "11:25" to "12:10",
        "12:20" to "13:05",
        "13:05" to "13:50",
        "14:00" to "14:45",
        "14:55" to "15:40",
        "16:00" to "16:45",
        "16:55" to "17:40",
        "19:00" to "19:45",
        "19:55" to "20:40",
        "20:40" to "21:25",
    )

    fun compactLocation(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""
        val lines = cleaned.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val lastLine = lines.lastOrNull() ?: cleaned
        val roomMatch = Regex("""(?:教[东西南北中]?|启真楼|启翔楼|实验楼|翼鲲楼|诚字楼|勇字楼|毅字楼|公字楼)?\s*[A-Za-z]?\d{1,2}\s*[-—]\s*\d{2,4}""").find(lastLine)
        if (roomMatch != null) return roomMatch.value.replace(Regex("""\s+"""), "")
        val tokens = lastLine.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.size >= 2) {
            val last = tokens.last()
            if (last.any { it in '\u4E00'..'\u9FFF' }) return last
            val prev = tokens[tokens.size - 2]
            if (!prev.endsWith("校区")) return prev + last
            return last
        }
        return lastLine
    }

    fun isExamFinished(exam: ExamModel, today: CampusDate, nowTime: CampusTime): Boolean {
        val d = CampusDate.parseOrNull(exam.date) ?: return false
        if (d < today) return true
        if (d > today) return false
        val end = CampusTime.parseOrNull(exam.endTime) ?: return false
        return nowTime >= end
    }

    fun sortedExams(exams: List<ExamModel>, today: CampusDate, now: CampusTime): List<ExamModel> {
        val (finished, upcoming) = exams.partition { isExamFinished(it, today, now) }
        val byStart = compareBy<ExamModel> { it.date }
            .thenBy { normalizeClock(it.startTime.ifBlank { it.endTime }) }
        val byEnd = compareByDescending<ExamModel> { it.date }
            .thenByDescending { normalizeClock(it.endTime.ifBlank { it.startTime }) }
            .thenByDescending { normalizeClock(it.startTime) }
        return upcoming.sortedWith(byStart) + finished.sortedWith(byEnd)
    }

    fun normalizeClock(raw: String): String {
        val t = CampusTime.parseOrNull(raw) ?: return raw.trim()
        return t.toHHmm()
    }

    fun formatExamDateLabel(rawDate: String): String {
        val d = CampusDate.parseOrNull(rawDate) ?: return rawDate.trim()
        val weekdays = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")
        return "${d.month}月${d.day}日 ${weekdays[d.dayOfWeek()]}"
    }

    fun examCountdownLabel(rawDate: String, today: CampusDate): String {
        val d = CampusDate.parseOrNull(rawDate) ?: return ""
        val days = today.daysUntil(d)
        return when {
            days < 0L -> "已结束"
            days == 0L -> "今天"
            days == 1L -> "明天"
            days == 2L -> "后天"
            else -> "${days}天后"
        }
    }

    fun weekNumberForDate(date: CampusDate, semester: SemesterModel?): Int {
        val start = CampusDate.parseOrNull(semester?.startDate)?.mondayOnOrBefore() ?: return 0
        val diff = start.daysUntil(date)
        return if (diff < 0L) 0 else (diff / 7L).toInt() + 1
    }

    fun semesterWeekLabel(date: CampusDate, semester: SemesterModel?): String {
        if (semester == null || semester.startDate.isEmpty()) return "我的课表"
        val key = date.toIsoString()
        if (key < semester.startDate) return "尚未开学"
        if (semester.endDate.isNotEmpty() && key > semester.endDate) return "学期结束"
        return "第 ${weekNumberForDate(date, semester)} 周"
    }

    fun isWeekInRange(week: Int, rangeText: String): Boolean {
        if (week < 1 || rangeText.isBlank()) return false
        val cleaned = rangeText.replace("周", "").replace("单", "").replace("双", "")
            .replace("(", "").replace(")", "").replace("（", "").replace("）", "")
        for (segment in cleaned.split(',', '，', '、')) {
            val trimmed = segment.trim()
            if (trimmed.isEmpty()) continue
            val bounds = trimmed.split('-', '~', '至', '—', '–')
            if (bounds.size == 1) {
                if (bounds[0].trim().toIntOrNull() == week) return true
            } else if (bounds.size >= 2) {
                val a = bounds[0].trim().toIntOrNull()
                val b = bounds[1].trim().toIntOrNull()
                if (a != null && b != null && week in a..b) return true
            }
        }
        return false
    }

    fun matchesRepeat(week: Int, rule: String): Boolean = when (rule.uppercase()) {
        "ODD" -> week % 2 == 1
        "EVEN" -> week % 2 == 0
        else -> true
    }

    fun sectionTimeFor(semester: SemesterModel?, section: Int): SectionTimeModel {
        val idx = section - 1
        if (semester != null && idx in semester.sectionTimes.indices) {
            return semester.sectionTimes[idx]
        }
        val fallback = defaultSectionStarts.getOrNull(idx)
        return if (fallback != null) SectionTimeModel(fallback.first, fallback.second)
        else SectionTimeModel("", "")
    }

    fun sectionTimesForWeek(semester: SemesterModel?): List<SectionTimeModel> {
        val count = (semester?.sectionCount ?: 13).coerceIn(1, 24)
        return (1..count).map { sec -> sectionTimeFor(semester, sec) }
    }

    fun examSections(semester: SemesterModel?, exam: ExamModel): List<Int> {
        val start = CampusTime.parseOrNull(exam.startTime) ?: return listOf(1)
        val end = CampusTime.parseOrNull(exam.endTime)
        val count = (semester?.sectionCount ?: 13).coerceIn(1, 24)
        val out = mutableListOf<Int>()
        var nearest = 1
        var nearestGap = Int.MAX_VALUE
        for (sec in 1..count) {
            val t = sectionTimeFor(semester, sec)
            val from = CampusTime.parseOrNull(t.start) ?: continue
            val to = CampusTime.parseOrNull(t.end) ?: continue
            val gap = when {
                start < from -> from.toMinutes() - start.toMinutes()
                start > to -> start.toMinutes() - to.toMinutes()
                else -> 0
            }
            if (gap < nearestGap) {
                nearestGap = gap
                nearest = sec
            }
            val overlaps = if (end == null) {
                start >= from && start < to
            } else {
                start < to && end > from
            }
            if (overlaps) out.add(sec)
        }
        if (out.isEmpty()) out.add(nearest)
        return out
    }

    fun entriesForDate(
        snapshot: CampusSnapshotModel,
        date: CampusDate,
        semester: SemesterModel? = snapshot.activeSemester,
    ): List<DayEntryModel> {
        val out = mutableListOf<DayEntryModel>()
        val iso = date.toIsoString()
        if (semester != null) {
            val week = weekNumberForDate(date, semester)
            val dow = date.dayOfWeek()
            if (week >= 1) {
                val termCourses = snapshot.courses.filter {
                    it.semesterId.isEmpty() || it.semesterId == semester.id
                }
                for (course in termCourses) {
                    for (slot in course.timeSlots) {
                        if (slot.dayOfWeek != dow) continue
                        if (!isWeekInRange(week, slot.weekRange) || !matchesRepeat(week, slot.repeatRule)) continue
                        val first = slot.classSections.minOrNull() ?: continue
                        val last = slot.classSections.maxOrNull() ?: first
                        val st = sectionTimeFor(semester, first).start
                        val et = sectionTimeFor(semester, last).end
                        out.add(
                            DayEntryModel(
                                id = "c-${course.id}-$first-$last",
                                name = course.name,
                                kind = "课程",
                                date = date,
                                startTime = st,
                                endTime = et,
                                location = slot.location.ifBlank { course.location },
                                teacher = slot.teacher.ifBlank { course.teacher },
                                note = course.notes,
                                colorHex = course.colorHex,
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
            for (exam in snapshot.exams) {
                if (exam.date != iso) continue
                val secs = examSections(semester, exam)
                out.add(
                    DayEntryModel(
                        id = "e-${exam.date}-${exam.name}",
                        name = exam.name,
                        kind = "考试",
                        date = date,
                        startTime = normalizeClock(exam.startTime),
                        endTime = normalizeClock(exam.endTime),
                        location = exam.location,
                        seat = exam.seat,
                        note = exam.type,
                        colorHex = EXAM_COLOR_HEX,
                        firstSection = secs.minOrNull() ?: 1,
                        lastSection = secs.maxOrNull() ?: 1,
                        examRef = exam,
                    )
                )
            }
        }
        if (snapshot.prefs.mattersEnabled) {
            for (ev in snapshot.events) {
                if (!ev.occursOn(date)) continue
                out.add(
                    DayEntryModel(
                        id = "m-${ev.id}",
                        name = ev.title,
                        kind = "日程",
                        date = date,
                        startTime = ev.startTime,
                        endTime = ev.endTime,
                        note = ev.note,
                        colorHex = ev.colorHex,
                        eventRef = ev,
                    )
                )
            }
        }
        return out.sortedWith(compareBy<DayEntryModel> { it.startTime }.thenBy { it.firstSection })
    }

    fun newestGradesFirst(rows: List<GradeModel>): List<GradeModel> =
        rows.sortedWith(
            compareByDescending<GradeModel> { parseGradeSortKey(it.publishedAt) }
                .thenByDescending { it.firstSeenAt }
                .thenByDescending { it.semesterStart }
                .thenBy { it.course }
        )

    private fun parseGradeSortKey(raw: String): Long {
        val v = raw.trim()
        if (v.isEmpty()) return 0L
        v.toLongOrNull()?.let { n -> return if (n > 1_000_000_000_000L) n else n * 1000L }
        val cleaned = v.replace('年', '-').replace('月', '-').replace("日", "")
            .replace('/', '-').replace('.', '-').replace('T', ' ')
        val d = CampusDate.parseOrNull(cleaned.substringBefore(' ')) ?: return 0L
        val t = CampusTime.parseOrNull(cleaned.substringAfter(' ', "00:00")) ?: CampusTime(0, 0)
        return d.toEpochDay() * 86_400_000L + t.toMinutes() * 60_000L
    }

    fun formatSyncTime(millis: Long, today: CampusDate): String {
        if (millis <= 0L) return "未同步"
        // Convert UTC+8 local time (standard CN campus timezone fallback for pure KMP)
        val localSec = millis / 1000L + 8 * 3600L
        val epochDay = kotlin.math.floor(localSec / 86400.0).toLong()
        val secOfDay = ((localSec % 86400L) + 86400L) % 86400L
        val h = (secOfDay / 3600L).toInt()
        val m = ((secOfDay % 3600L) / 60L).toInt()
        val hm = CampusTime(h, m).toHHmm()
        val d = CampusDate.fromEpochDay(epochDay)
        return if (d == today) hm else "${d.month}/${d.day} $hm"
    }

    fun reminderLabel(minutes: Int): String = when {
        minutes < 0 -> "不提醒"
        minutes == 0 -> "截止时提醒"
        minutes % 1440 == 0 -> "提前 ${minutes / 1440} 天"
        minutes % 60 == 0 -> "提前 ${minutes / 60} 小时"
        else -> "提前 $minutes 分钟"
    }

    fun checklistCountdownText(deadline: String, nowMillis: Long): String {
        if (deadline.isBlank()) return ""
        val cleaned = deadline.trim().replace('T', ' ')
        val d = CampusDate.parseOrNull(cleaned.substringBefore(' ')) ?: return deadline
        val t = CampusTime.parseOrNull(cleaned.substringAfter(' ', "23:59")) ?: CampusTime(23, 59)
        val targetMillis = (d.toEpochDay() * 86400L + t.toMinutes() * 60L - 8 * 3600L) * 1000L
        val remainSec = (targetMillis - nowMillis) / 1000L
        if (remainSec <= 0L) return "已截止"
        val days = remainSec / 86400L
        val hours = (remainSec % 86400L) / 3600L
        val mins = (remainSec % 3600L) / 60L
        return when {
            days > 0 -> "剩 ${days}天${hours}时"
            hours > 0 -> "剩 ${hours}时${mins}分"
            else -> "剩 ${mins.coerceAtLeast(1)}分"
        }
    }
}
