package cn.nwpu.campus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.theme.prominent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

private const val WEEK_PAGER_BASE = 500
private val COURSE_FALLBACK_COLORS = listOf(
    Color(0xFF3B6CE2),
    Color(0xFF00897B),
    Color(0xFF8E54E9),
    Color(0xFFD97706),
    Color(0xFF476A9B),
    Color(0xFFD84A7E),
)

private data class ScheduleBlockGroup(
    val first: Int,
    val last: Int,
    val entries: List<DayEntry>,
)

@Composable
fun ScheduleScreen(
    ui: CampusUiController,
    onOpenManage: () -> Unit,
) {
    val snapshot = ui.snapshot
    val semester = snapshot.activeSemester
    val mode = when (snapshot.prefs.scheduleView) {
        "month", "exam" -> "exam"
        "all" -> "all"
        else -> "week"
    }
    val modeIndex = when (mode) {
        "exam" -> 1
        "all" -> 2
        else -> 0
    }
    val today = remember { LocalDate.now() }
    val todayMonday = remember(today) { ScheduleUtils.mondayOnOrBefore(today) }

    var selectedDate by remember(semester?.id) {
        val s = semester
        val initial = if (s != null && !s.startDate.isNullOrEmpty() && !s.endDate.isNullOrEmpty() &&
            (today.toString() < s.startDate || today.toString() > s.endDate)
        ) {
            runCatching { LocalDate.parse(s.startDate) }.getOrDefault(today)
        } else {
            today
        }
        mutableStateOf(initial)
    }

    val initialPage = remember(selectedDate, todayMonday) {
        val selMonday = ScheduleUtils.mondayOnOrBefore(selectedDate)
        WEEK_PAGER_BASE + ChronoUnit.WEEKS.between(todayMonday, selMonday).toInt()
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { WEEK_PAGER_BASE * 2 + 1 })
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        val weekOffset = pagerState.currentPage - WEEK_PAGER_BASE
        val targetMonday = todayMonday.plusWeeks(weekOffset.toLong())
        if (ScheduleUtils.mondayOnOrBefore(selectedDate) != targetMonday) {
            selectedDate = if (targetMonday == todayMonday) today else targetMonday
        }
    }

    var semesterMenuOpen by remember { mutableStateOf(false) }
    var detailTitle by remember { mutableStateOf("") }
    var detailMessage by remember { mutableStateOf("") }
    var showDetail by remember { mutableStateOf(false) }
    var overlapEntries by remember { mutableStateOf<List<DayEntry>>(emptyList()) }

    val termCourses = remember(snapshot.courses, semester?.id) {
        snapshot.courses.filter { semester == null || it.semesterId.isNullOrEmpty() || it.semesterId == semester.id }
    }
    val semesterItems = remember(snapshot.semesters) {
        snapshot.semesters.map { MochiItem(it.name.orEmpty().ifEmpty { "学期" }) }.toImmutableList()
    }
    val semesterIdx = remember(snapshot.semesters, semester?.id) {
        snapshot.semesters.indexOfFirst { it.id == semester?.id }.coerceAtLeast(0)
    }

    fun showEntryDetail(entry: DayEntry) {
        detailTitle = entry.name
        val lines = mutableListOf<String>()
        lines.add("${entry.date} ${entry.startTime}–${entry.endTime}".trim())
        if (entry.location.isNotBlank()) lines.add("地点：${entry.location}")
        if (entry.seat.isNotBlank()) lines.add("座位：${entry.seat}")
        if (entry.teacher.isNotBlank()) lines.add("教师：${entry.teacher}")
        entry.courseRef?.let { c ->
            if (!c.code.isNullOrBlank()) lines.add("课程代码：${c.code}")
            if (c.credits != null) lines.add("学分：${c.credits}")
            if (c.assessmentMethod != null) lines.add("考核：${c.assessmentMethod.label}")
        }
        if (entry.note.isNotBlank()) lines.add("备注：${entry.note}")
        detailMessage = lines.joinToString("\n")
        showDetail = true
    }

    fun showCourseDetail(course: ScheduleModels.Course) {
        detailTitle = course.name.orEmpty()
        val lines = mutableListOf<String>()
        if (!course.code.isNullOrBlank()) lines.add("课程代码：${course.code}")
        if (course.credits != null) lines.add("学分：${course.credits}")
        if (!course.teacher.isNullOrBlank()) lines.add("教师：${course.teacher}")
        if (!course.location.isNullOrBlank()) lines.add("地点：${course.location}")
        if (course.assessmentMethod != null) lines.add("考核：${course.assessmentMethod.label}")
        course.timeSlots?.forEach { slot ->
            val loc = slot.location ?: course.location.orEmpty()
            val teacher = slot.teacher ?: course.teacher.orEmpty()
            val extra = listOf(loc, teacher).filter { it.isNotBlank() }.joinToString(" ")
            lines.add(listOf(ScheduleUtils.formatSlot(slot), extra).filter { it.isNotBlank() }.joinToString(" "))
        }
        if (!course.notes.isNullOrBlank()) lines.add("备注：${course.notes}")
        detailMessage = lines.joinToString("\n")
        showDetail = true
    }

    fun showExamDetail(exam: ScheduleModels.Exam) {
        detailTitle = exam.name.orEmpty().ifBlank { "考试安排" }
        val timeRange = listOf(exam.startTime.orEmpty(), exam.endTime.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString("–")
        val lines = mutableListOf<String>()
        val dateLine = listOf(exam.date.orEmpty(), timeRange)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (dateLine.isNotBlank()) lines.add("时间：$dateLine")
        if (!exam.type.isNullOrBlank()) lines.add("类型：${exam.type}")
        if (!exam.location.isNullOrBlank()) lines.add("考场：${exam.location}")
        if (!exam.seat.isNullOrBlank()) lines.add("座位：${exam.seat}")
        detailMessage = lines.joinToString("\n")
        showDetail = true
    }

    MochiCompactTitleScaffold(
        title = "课表",
        subtitle = semester?.name,
        actions = {
            MochiBarIconButton(
                onClick = { ui.sendAction("sync", "schedule") },
                navId = "schedule.sync",
                contentKey = "sync",
            ) {
                MochiLucideIcon("refresh-cw", contentDescription = "同步课表与考试")
            }
            if (semesterItems.isNotEmpty()) {
                MochiBarIconDropdown(
                    expanded = semesterMenuOpen,
                    onExpandedChange = { semesterMenuOpen = it },
                    items = semesterItems,
                    selectedIndex = semesterIdx,
                    onItemClick = { idx ->
                        snapshot.semesters.getOrNull(idx)?.id?.let { id ->
                            ui.updatePreference("schedule_selected_semester" to id)
                        }
                    },
                ) {
                    MochiLucideIcon("calendar", contentDescription = "选择学期")
                }
            }
        },
        contentSpacing = 18.dp,
    ) {
        MochiSegmentedControl(
            selectedIndex = modeIndex,
            onSelect = { idx ->
                val next = when (idx) {
                    1 -> "exam"
                    2 -> "all"
                    else -> "week"
                }
                ui.updatePreference("schedule_view" to next)
            },
            items = persistentListOf("周课表", "考试", "全部课程"),
            modifier = Modifier.fillMaxWidth(),
        )

        MochiBlurCrossfade(targetState = mode) { activeMode ->
            when (activeMode) {
                "week" -> {
                    val currentWeekMonday = todayMonday.plusWeeks((pagerState.currentPage - WEEK_PAGER_BASE).toLong())
                    val weekCaption = CampusFormatters.semesterWeekLabel(currentWeekMonday, semester)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MochiIconButton(
                                    onClick = {
                                        scope.launch {
                                            pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                        }
                                    },
                                    style = MochiButtonStyle.Tonal,
                                    size = MochiButtonDefaults.IconSizeSmall,
                                ) {
                                    MochiLucideIcon("chevron-left", size = 18.dp, contentDescription = "上一周")
                                }
                                Text(
                                    text = weekCaption,
                                    style = MochiTheme.textStyles.titleMedium.emphasized(),
                                    color = MochiTheme.colorScheme.onSurface,
                                )
                                MochiIconButton(
                                    onClick = {
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                (pagerState.currentPage + 1).coerceAtMost(WEEK_PAGER_BASE * 2)
                                            )
                                        }
                                    },
                                    style = MochiButtonStyle.Tonal,
                                    size = MochiButtonDefaults.IconSizeSmall,
                                ) {
                                    MochiLucideIcon("chevron-right", size = 18.dp, contentDescription = "下一周")
                                }
                            }
                            MochiButton(
                                onClick = {
                                    selectedDate = today
                                    snapshot.currentSemesterByDate(today)?.id?.let { id ->
                                        if (id != snapshot.prefs.selectedSemesterId) {
                                            ui.updatePreference("schedule_selected_semester" to id)
                                        }
                                    }
                                    scope.launch { pagerState.animateScrollToPage(WEEK_PAGER_BASE) }
                                },
                                style = MochiButtonStyle.Tonal,
                            ) {
                                Text("今天")
                            }
                        }

                        MochiListCard(animateHeight = false) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxWidth(),
                            ) { page ->
                                val monday = todayMonday.plusWeeks((page - WEEK_PAGER_BASE).toLong())
                                WeekTimetablePage(
                                    monday = monday,
                                    today = today,
                                    snapshot = snapshot,
                                    semester = semester,
                                    courses = termCourses,
                                    onBlockClick = { group ->
                                        if (group.entries.size == 1) {
                                            showEntryDetail(group.entries.first())
                                        } else {
                                            overlapEntries = group.entries
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                "exam" -> {
                    val now = remember(snapshot.exams) { LocalDateTime.now() }
                    val sortedExams = remember(snapshot.exams) {
                        ExamStorage.sorted(snapshot.exams)
                    }
                    val upcomingExams = remember(sortedExams, now) {
                        sortedExams.filterNot { ExamStorage.isFinished(it, now) }
                    }
                    val finishedExams = remember(sortedExams, now) {
                        sortedExams.filter { ExamStorage.isFinished(it, now) }.reversed()
                    }
                    val examAccent = remember { parseHexColor(ExamStorage.EXAM_COLOR, Color(0xFFE53935)) }
                    val cs = MochiTheme.colorScheme
                    if (sortedExams.isEmpty()) {
                        MochiEmptyState(
                            title = "暂无考试安排",
                            message = "点击右上角刷新同步课表与考试安排",
                            icon = { MochiLucideIcon("graduation-cap", size = 36.dp) },
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            if (upcomingExams.isNotEmpty()) {
                                MochiListSection(header = "待考（${upcomingExams.size}）") {
                                    upcomingExams.forEach { exam ->
                                        val timeRange = listOf(exam.startTime.orEmpty(), exam.endTime.orEmpty())
                                            .filter { it.isNotBlank() }
                                            .joinToString("–")
                                        val dateDisplay = formatExamDateLabel(exam.date.orEmpty())
                                        val loc = CampusReminderPolicy.compactLocation(exam.location.orEmpty())
                                        val seatText = exam.seat.orEmpty().takeIf { it.isNotBlank() }?.let { "座位 $it" }.orEmpty()
                                        val subtitle = listOf(dateDisplay, timeRange, loc, seatText)
                                            .filter { it.isNotBlank() }
                                            .joinToString("  ")
                                        val badge = examCountdownLabel(exam.date.orEmpty(), today)
                                            .ifBlank { exam.type.orEmpty().ifBlank { "待考" } }
                                        MochiListRow(
                                            title = exam.name.orEmpty().ifBlank { "考试" },
                                            subtitle = subtitle.takeIf { it.isNotBlank() },
                                            value = badge,
                                            leading = {
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(28.dp)
                                                        .background(examAccent, MochiCapsule),
                                                )
                                            },
                                            chevron = true,
                                            onClick = { showExamDetail(exam) },
                                        )
                                    }
                                }
                            }
                            if (finishedExams.isNotEmpty()) {
                                MochiListSection(header = "已结束（${finishedExams.size}）") {
                                    finishedExams.forEach { exam ->
                                        val timeRange = listOf(exam.startTime.orEmpty(), exam.endTime.orEmpty())
                                            .filter { it.isNotBlank() }
                                            .joinToString("–")
                                        val dateDisplay = formatExamDateLabel(exam.date.orEmpty())
                                        val loc = CampusReminderPolicy.compactLocation(exam.location.orEmpty())
                                        val subtitle = listOf(dateDisplay, timeRange, loc)
                                            .filter { it.isNotBlank() }
                                            .joinToString("  ")
                                        MochiListRow(
                                            title = exam.name.orEmpty().ifBlank { "考试" },
                                            subtitle = subtitle.takeIf { it.isNotBlank() },
                                            value = "已结束",
                                            leading = {
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(28.dp)
                                                        .background(cs.outlineVariant, MochiCapsule),
                                                )
                                            },
                                            chevron = true,
                                            onClick = { showExamDetail(exam) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (termCourses.isEmpty()) {
                        MochiEmptyState(
                            title = "暂无课程",
                            message = "同步课表或导入备份后在此查看全部课程",
                            icon = { MochiLucideIcon("book-open", size = 36.dp) },
                        )
                    } else {
                        MochiListSection(header = "本学期课程") {
                            termCourses.forEach { course ->
                                val slotSummary = course.timeSlots?.firstOrNull()?.let { ScheduleUtils.formatSlot(it) }
                                    ?: listOf(course.teacher, course.location).filterNotNull().filter { it.isNotBlank() }.joinToString(" ")
                                MochiListRow(
                                    title = course.name.orEmpty().ifEmpty { "课程" },
                                    subtitle = slotSummary.takeIf { it.isNotBlank() },
                                    value = course.credits?.let { "$it 学分" },
                                    chevron = true,
                                    onClick = { showCourseDetail(course) },
                                )
                            }
                            MochiListRow(
                                title = "管理学期与课表",
                                chevron = true,
                                onClick = onOpenManage,
                            )
                        }
                    }
                }
            }
        }
    }

    MochiDialog(
        visible = showDetail,
        onDismissRequest = { showDetail = false },
        title = detailTitle,
        message = detailMessage,
        actions = persistentListOf(
            MochiDialogAction("知道了", MochiDialogActionRole.Primary),
        ),
        dismissOnOutsideTap = true,
    )

    val retainedOverlaps = rememberRetained(overlapEntries.takeIf { it.isNotEmpty() }).orEmpty()
    MochiDialog(
        visible = overlapEntries.isNotEmpty(),
        onDismissRequest = { overlapEntries = emptyList() },
        title = "该时段有多项安排",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
        ),
        dismissOnOutsideTap = true,
    ) {
        retainedOverlaps.forEach { entry ->
            MochiListRow(
                title = entry.name,
                value = entry.startTime,
                chevron = true,
                onClick = {
                    overlapEntries = emptyList()
                    showEntryDetail(entry)
                },
            )
        }
    }
}

@Composable
private fun WeekTimetablePage(
    monday: LocalDate,
    today: LocalDate,
    snapshot: CampusUiSnapshot,
    semester: ScheduleModels.Semester?,
    courses: List<ScheduleModels.Course>,
    onBlockClick: (ScheduleBlockGroup) -> Unit,
) {
    val sectionCount = (semester?.sectionCount ?: 13).coerceIn(1, 24)
    val rowHeight = 48.dp
    val headerHeight = 46.dp
    val weekdays = remember { listOf("一", "二", "三", "四", "五", "六", "日") }
    val dates = remember(monday) { (0..6).map { monday.plusDays(it.toLong()) } }
    val dayEntriesList = remember(snapshot, monday, semester) {
        dates.map { d -> CampusFormatters.entriesForDate(snapshot, d, semester) }
    }
    val sectionTimes = remember(dayEntriesList, monday, semester) {
        CampusFormatters.sectionTimesForWeek(semester, monday, dayEntriesList.flatten())
    }
    val dayGroups = remember(dayEntriesList, sectionTimes, sectionCount) {
        dayEntriesList.map { entries ->
            val mapped = entries.map { item ->
                val first = if (item.firstSection > 0) item.firstSection else {
                    val idx = sectionTimes.indexOfFirst { it.end.orEmpty() > item.startTime }
                    if (idx >= 0) idx + 1 else sectionCount
                }
                val last = if (item.lastSection >= first) item.lastSection else {
                    val after = sectionTimes.indexOfFirst { it.start.orEmpty() >= item.endTime }
                    if (item.endTime.isNotBlank()) maxOf(first, if (after == -1) sectionCount else after) else first
                }
                Triple(first.coerceIn(1, sectionCount), last.coerceIn(1, sectionCount), item)
            }.sortedBy { it.first }

            val groups = mutableListOf<ScheduleBlockGroup>()
            for ((f, l, entry) in mapped) {
                val prev = groups.lastOrNull()
                if (prev != null && prev.last >= f) {
                    groups[groups.lastIndex] = prev.copy(
                        last = maxOf(prev.last, l),
                        entries = prev.entries + entry,
                    )
                } else {
                    groups.add(ScheduleBlockGroup(f, l, listOf(entry)))
                }
            }
            groups
        }
    }

    val cs = MochiTheme.colorScheme
    val dividerColor = cs.outlineVariant.copy(alpha = 0.45f)
    val sectionLabels = remember(sectionCount) { (1..sectionCount).map { "$it" } }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .background(cs.surfaceContainerLow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.width(38.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${monday.monthValue}月",
                    style = MochiTheme.textStyles.labelSmall.emphasized(),
                    color = cs.primary,
                )
            }
            dates.forEachIndexed { idx, d ->
                val isToday = d == today
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = weekdays[idx],
                        style = MochiTheme.textStyles.labelSmall,
                        color = if (isToday) cs.primary else cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(
                                if (isToday) cs.primary else Color.Transparent,
                                MochiCapsule,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiCounterText(
                            value = d.dayOfMonth.toLong(),
                            style = MochiTheme.textStyles.labelSmall.emphasized(),
                            color = if (isToday) cs.onPrimary else cs.onSurface,
                        )
                    }
                }
            }
        }

        // Body grid (single drawBehind pass for all grid lines instead of 91+ Box nodes)
        val gridHeight = rowHeight * sectionCount
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight)
                .drawBehind {
                    val strokePx = 0.5.dp.toPx()
                    val rowPx = rowHeight.toPx()
                    val railPx = 38.dp.toPx()
                    for (i in 0 until sectionCount) {
                        val y = i * rowPx
                        drawLine(dividerColor, Offset(0f, y), Offset(size.width, y), strokeWidth = strokePx)
                    }
                    val colW = (size.width - railPx) / 7f
                    for (c in 0..6) {
                        val x = railPx + c * colW
                        drawLine(dividerColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = strokePx)
                    }
                },
        ) {
            // Section time rail
            Column(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight()
                    .background(cs.surfaceContainerLow),
            ) {
                for (n in 1..sectionCount) {
                    val t = sectionTimes.getOrNull(n - 1)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = sectionLabels[n - 1],
                                style = MochiTheme.textStyles.labelSmall.prominent(),
                                color = cs.onSurface,
                            )
                            val startClock = t?.start.orEmpty()
                            if (startClock.isNotEmpty()) {
                                Text(
                                    text = startClock,
                                    style = MochiTheme.textStyles.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    minFontScale = 0.7f,
                                )
                            }
                        }
                    }
                }
            }

            // 7 Day Columns
            dates.forEachIndexed { dayIdx, _ ->
                val blocks = dayGroups[dayIdx]
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    // Course blocks
                    blocks.forEach { group ->
                        val head = group.entries.first()
                        val courseIdx = courses.indexOfFirst { it.id == head.courseRef?.id }.coerceAtLeast(0)
                        val baseColor = parseHexColor(
                            head.colorHex,
                            COURSE_FALLBACK_COLORS[courseIdx % COURSE_FALLBACK_COLORS.size],
                        )
                        val bgAlpha = if (cs.isDark) 0.30f else 0.16f
                        val topOffset = rowHeight * (group.first - 1) + 2.dp
                        val blockHeight = (rowHeight * (group.last - group.first + 1) - 4.dp).coerceAtLeast(32.dp)
                        val blockShape = MochiRoundedRectangle(10.dp)
                        Box(
                            modifier = Modifier
                                .offset(y = topOffset)
                                .fillMaxWidth()
                                .height(blockHeight)
                                .padding(horizontal = 1.5.dp)
                                .background(baseColor.copy(alpha = bgAlpha), blockShape)
                                .clickable(
                                    interactionSource = remember(group) { MutableInteractionSource() },
                                    indication = mochiPressIndication(blockShape),
                                    role = Role.Button,
                                    onClick = { onBlockClick(group) },
                                )
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = head.name,
                                    style = MochiTheme.textStyles.labelSmall.emphasized(),
                                    color = if (cs.isDark) Color.White else cs.onSurface,
                                    maxLines = if (group.last > group.first) 3 else 2,
                                    overflow = TextOverflow.Ellipsis,
                                    minFontScale = 0.8f,
                                )
                                if (group.entries.size > 1) {
                                    Text(
                                        text = "+${group.entries.size - 1}",
                                        style = MochiTheme.textStyles.labelSmall.prominent(),
                                        color = cs.primary,
                                        maxLines = 1,
                                    )
                                } else if (head.location.isNotBlank()) {
                                    Text(
                                        text = head.location,
                                        style = MochiTheme.textStyles.labelSmall,
                                        color = if (cs.isDark) Color.White.copy(alpha = 0.82f) else cs.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        minFontScale = 0.78f,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatExamDateLabel(rawDate: String): String {
    val parsed = runCatching { LocalDate.parse(rawDate.trim()) }.getOrNull() ?: return rawDate.trim()
    val weekdays = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")
    return "${parsed.monthValue}月${parsed.dayOfMonth}日 ${weekdays[parsed.dayOfWeek.value]}"
}

private fun examCountdownLabel(rawDate: String, today: LocalDate): String {
    val parsed = runCatching { LocalDate.parse(rawDate.trim()) }.getOrNull() ?: return ""
    val days = ChronoUnit.DAYS.between(today, parsed)
    return when {
        days < 0L -> "已结束"
        days == 0L -> "今天"
        days == 1L -> "明天"
        days == 2L -> "后天"
        else -> "${days}天后"
    }
}
