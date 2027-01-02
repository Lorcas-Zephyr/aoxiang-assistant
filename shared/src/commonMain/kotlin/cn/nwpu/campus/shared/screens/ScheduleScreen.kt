package cn.nwpu.campus.shared.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.CampusDate
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.CampusSnapshotModel
import cn.nwpu.campus.shared.CourseModel
import cn.nwpu.campus.shared.DayEntryModel
import cn.nwpu.campus.shared.ExamModel
import cn.nwpu.campus.shared.SemesterModel
import cn.nwpu.campus.shared.currentLocalDate
import cn.nwpu.campus.shared.currentLocalTime
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.MochiKmpBarIconButton
import cn.nwpu.campus.shared.ui.MochiKmpBarIconDropdown
import cn.nwpu.campus.shared.ui.MochiKmpButton
import cn.nwpu.campus.shared.ui.MochiKmpCounterText
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpEmptyState
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpRow
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpSectionCrossfade
import cn.nwpu.campus.shared.ui.MochiKmpSegmentedControl
import cn.nwpu.campus.shared.ui.MochiKmpSyncIcon
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpScreenScaffold
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.mochiOverscroll
import cn.nwpu.campus.shared.ui.mochiPressScale
import cn.nwpu.campus.shared.ui.parseHexColorKmp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val entries: List<DayEntryModel>,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScheduleScreen(
    ui: CampusAppController,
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
    val today = remember { currentLocalDate() }
    val todayMonday = remember(today) { today.mondayOnOrBefore() }

    var selectedDate by remember(semester?.id) {
        val s = semester
        val todayIso = today.toIsoString()
        val initial = if (s != null && s.startDate.isNotEmpty() && s.endDate.isNotEmpty() &&
            (todayIso < s.startDate || todayIso > s.endDate)
        ) {
            CampusDate.parseOrNull(s.startDate) ?: today
        } else today
        mutableStateOf(initial)
    }

    val initialPage = remember(selectedDate, todayMonday) {
        val selMonday = selectedDate.mondayOnOrBefore()
        WEEK_PAGER_BASE + (todayMonday.daysUntil(selMonday) / 7L).toInt()
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { WEEK_PAGER_BASE * 2 + 1 })
    val verticalScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pagerFadeAlpha = remember { Animatable(1f) }
    var transitionJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val prevPageRef = remember { intArrayOf(initialPage) }
    val weekDirection = remember { mutableIntStateOf(1) }

    // Update counter slide direction synchronously in the same composition as `pagerState.currentPage`
    // changes so MochiKmpCounterText never animates with a 1-frame stale direction.
    val observedPage = pagerState.currentPage
    if (observedPage != prevPageRef[0]) {
        weekDirection.intValue = if (observedPage > prevPageRef[0]) 1 else -1
        prevPageRef[0] = observedPage
    }

    fun defaultDateForSemester(s: SemesterModel?): CampusDate {
        val todayIso = today.toIsoString()
        return if (s != null && s.startDate.isNotEmpty() && s.endDate.isNotEmpty() &&
            (todayIso < s.startDate || todayIso > s.endDate)
        ) {
            CampusDate.parseOrNull(s.startDate) ?: today
        } else {
            today
        }
    }

    fun pageForDate(date: CampusDate): Int =
        (WEEK_PAGER_BASE + (todayMonday.daysUntil(date.mondayOnOrBefore()) / 7L).toInt())
            .coerceIn(0, WEEK_PAGER_BASE * 2)

    fun jumpWithFade(targetSemesterId: String?, targetDate: CampusDate) {
        val targetPage = pageForDate(targetDate)
        transitionJob?.cancel()
        transitionJob = scope.launch {
            try {
                pagerFadeAlpha.animateTo(0f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
                if (targetSemesterId != null && targetSemesterId != snapshot.prefs.selectedSemesterId) {
                    ui.updatePreference("schedule_selected_semester" to targetSemesterId)
                }
                if (pagerState.currentPage != targetPage) {
                    weekDirection.intValue = if (targetPage >= pagerState.currentPage) 1 else -1
                    prevPageRef[0] = targetPage
                    pagerState.scrollToPage(targetPage)
                }
                selectedDate = targetDate
                withFrameNanos { }
                pagerFadeAlpha.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
            } finally {
                if (pagerFadeAlpha.value < 1f && transitionJob?.isActive != true) {
                    pagerFadeAlpha.snapTo(1f)
                }
            }
        }
    }

    LaunchedEffect(semester?.id) {
        val s = semester ?: return@LaunchedEffect
        if (transitionJob?.isActive == true) return@LaunchedEffect
        val targetDate = defaultDateForSemester(s)
        val targetPage = pageForDate(targetDate)
        if (pagerState.currentPage != targetPage) {
            pagerFadeAlpha.animateTo(0f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
            weekDirection.intValue = if (targetPage >= pagerState.currentPage) 1 else -1
            prevPageRef[0] = targetPage
            pagerState.scrollToPage(targetPage)
            selectedDate = targetDate
            withFrameNanos { }
            pagerFadeAlpha.animateTo(1f, tween(durationMillis = 190, easing = FastOutSlowInEasing))
        } else {
            selectedDate = targetDate
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        val weekOffset = pagerState.currentPage - WEEK_PAGER_BASE
        val targetMonday = todayMonday.plusWeeks(weekOffset)
        if (selectedDate.mondayOnOrBefore() != targetMonday) {
            selectedDate = if (targetMonday == todayMonday) today else targetMonday
        }
    }

    var detailTitle by remember { mutableStateOf("") }
    var detailMessage by remember { mutableStateOf("") }
    var showDetail by remember { mutableStateOf(false) }
    var overlapEntries by remember { mutableStateOf<List<DayEntryModel>>(emptyList()) }

    val termCourses = remember(snapshot.courses, semester?.id) {
        snapshot.courses.filter { semester == null || it.semesterId.isEmpty() || it.semesterId == semester.id }
    }
    val semesterNames = remember(snapshot.semesters) {
        snapshot.semesters.map { it.name.ifEmpty { "学期" } }
    }
    val semesterIdx = remember(snapshot.semesters, semester?.id) {
        snapshot.semesters.indexOfFirst { it.id == semester?.id }.coerceAtLeast(0)
    }

    fun showEntryDetail(entry: DayEntryModel) {
        detailTitle = entry.name
        val lines = mutableListOf<String>()
        lines.add("${entry.date.toIsoString()} ${entry.startTime}–${entry.endTime}".trim())
        if (entry.location.isNotBlank()) lines.add("地点：${entry.location}")
        if (entry.seat.isNotBlank()) lines.add("座位：${entry.seat}")
        if (entry.teacher.isNotBlank()) lines.add("教师：${entry.teacher}")
        entry.courseRef?.let { c ->
            if (c.code.isNotBlank()) lines.add("课程代码：${c.code}")
            if (c.credits != null) lines.add("学分：${c.credits}")
            if (c.assessmentLabel.isNotBlank()) lines.add("考核：${c.assessmentLabel}")
        }
        if (entry.note.isNotBlank()) lines.add("备注：${entry.note}")
        detailMessage = lines.joinToString("\n")
        showDetail = true
    }

    fun showCourseDetail(course: CourseModel) {
        detailTitle = course.name
        val lines = mutableListOf<String>()
        if (course.code.isNotBlank()) lines.add("课程代码：${course.code}")
        if (course.credits != null) lines.add("学分：${course.credits}")
        if (course.teacher.isNotBlank()) lines.add("教师：${course.teacher}")
        if (course.location.isNotBlank()) lines.add("地点：${course.location}")
        if (course.assessmentLabel.isNotBlank()) lines.add("考核：${course.assessmentLabel}")
        course.timeSlots.forEach { slot ->
            val loc = slot.location.ifBlank { course.location }
            val teacher = slot.teacher.ifBlank { course.teacher }
            val extra = listOf(loc, teacher).filter { it.isNotBlank() }.joinToString(" ")
            lines.add(listOf(slot.formattedSlot, extra).filter { it.isNotBlank() }.joinToString(" "))
        }
        if (course.notes.isNotBlank()) lines.add("备注：${course.notes}")
        detailMessage = lines.joinToString("\n")
        showDetail = true
    }

    fun showExamDetail(exam: ExamModel) {
        detailTitle = exam.name.ifBlank { "考试安排" }
        val timeRange = listOf(exam.startTime, exam.endTime).filter { it.isNotBlank() }.joinToString("–")
        val lines = mutableListOf<String>()
        val dateLine = listOf(exam.date, timeRange).filter { it.isNotBlank() }.joinToString(" ")
        if (dateLine.isNotBlank()) lines.add("时间：$dateLine")
        if (exam.type.isNotBlank()) lines.add("类型：${exam.type}")
        if (exam.location.isNotBlank()) lines.add("考场：${exam.location}")
        if (exam.seat.isNotBlank()) lines.add("座位：${exam.seat}")
        detailMessage = lines.joinToString("\n")
        showDetail = true
    }

    val c = MochiKmpTheme.colors

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        MochiKmpScreenScaffold(
            topBar = {
                MochiKmpTopBar(
                    title = "课表",
                    subtitle = semester?.name,
                    actions = {
                        MochiKmpBarIconButton(onClick = { ui.sendAction("sync", "schedule") }) {
                            MochiKmpSyncIcon(
                                spinning = ui.syncStatus.isNotEmpty(),
                                tint = c.onSurface,
                                size = 18.dp,
                                contentDescription = "同步课表与考试",
                            )
                        }
                        if (semesterNames.isNotEmpty()) {
                            MochiKmpBarIconDropdown(
                                options = semesterNames,
                                selectedIndex = semesterIdx,
                                onSelect = { idx ->
                                    snapshot.semesters.getOrNull(idx)?.let { picked ->
                                        if (picked.id != semester?.id) {
                                            jumpWithFade(picked.id, defaultDateForSemester(picked))
                                        }
                                    }
                                },
                            ) {
                                MochiKmpIcon("calendar", tint = c.onSurface, size = 18.dp, contentDescription = "选择学期")
                            }
                        }
                    },
                )
            },
        ) { topBarPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(verticalScrollState) {
                        // Immediately stop lingering vertical fling on touch-down so verticalScroll's
                        // `startDragImmediately` never hijacks a subsequent horizontal week swipe.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (verticalScrollState.isScrollInProgress) {
                                scope.launch {
                                    verticalScrollState.scroll(MutatePriority.UserInput) {}
                                }
                            }
                        }
                    }
                    .mochiOverscroll()
                    .verticalScroll(verticalScrollState)
                    .padding(start = 16.dp, end = 16.dp, top = topBarPadding + 6.dp, bottom = 122.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MochiKmpSegmentedControl(
                    items = listOf("周课表", "考试", "全部课程"),
                    selectedIndex = modeIndex,
                    onSelect = { idx ->
                        val next = when (idx) {
                            1 -> "exam"
                            2 -> "all"
                            else -> "week"
                        }
                        ui.updatePreference("schedule_view" to next)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                MochiKmpSectionCrossfade(targetIndex = modeIndex) { activeIdx ->
                    when (activeIdx) {
                        0 -> {
                            val currentWeekMonday = todayMonday.plusWeeks(pagerState.currentPage - WEEK_PAGER_BASE)
                            val weekCaption = CampusSharedFormatters.semesterWeekLabel(currentWeekMonday, semester)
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
                                        MochiKmpBarIconButton(
                                            onClick = {
                                                val base = if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage
                                                val target = (base - 1).coerceAtLeast(0)
                                                weekDirection.intValue = -1
                                                scope.launch {
                                                    pagerState.animateScrollToPage(target)
                                                }
                                            },
                                        ) {
                                            MochiKmpIcon("chevron-left", tint = c.onSurface, size = 18.dp, contentDescription = "上一周")
                                        }
                                        MochiKmpCounterText(
                                            text = weekCaption,
                                            direction = weekDirection.intValue,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.onSurface,
                                        )
                                        MochiKmpBarIconButton(
                                            onClick = {
                                                val base = if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage
                                                val target = (base + 1).coerceAtMost(WEEK_PAGER_BASE * 2)
                                                weekDirection.intValue = 1
                                                scope.launch {
                                                    pagerState.animateScrollToPage(target)
                                                }
                                            },
                                        ) {
                                            MochiKmpIcon("chevron-right", tint = c.onSurface, size = 18.dp, contentDescription = "下一周")
                                        }
                                    }
                                    MochiKmpButton(
                                        text = "今天",
                                        onClick = {
                                            val todaySem = snapshot.currentSemesterByDate(today)
                                            val switchingSemester = todaySem != null && todaySem.id != semester?.id
                                            val distance = abs(pagerState.currentPage - WEEK_PAGER_BASE)
                                            if (switchingSemester || distance > 4) {
                                                jumpWithFade(todaySem?.id, today)
                                            } else {
                                                selectedDate = today
                                                scope.launch { pagerState.animateScrollToPage(WEEK_PAGER_BASE) }
                                            }
                                        },
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = c.surfaceCard,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pointerInput(pagerState, verticalScrollState) {
                                            // Deterministic directional gesture controller for the week pager:
                                            // HorizontalPager has `userScrollEnabled = false`, so its settle animation
                                            // NEVER hijacks `ACTION_DOWN` or blocks an immediate vertical scroll.
                                            val slop = viewConfiguration.touchSlop * 0.65f
                                            val flingThresholdPxPerSec = with(density) { 360.dp.toPx() }
                                            awaitEachGesture {
                                                val down = awaitFirstDown(
                                                    requireUnconsumed = false,
                                                    pass = PointerEventPass.Initial,
                                                )
                                                val velocityTracker = VelocityTracker()
                                                velocityTracker.addPointerInputChange(down)

                                                var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                                                var startPage = if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage
                                                var totalDragX = 0f
                                                var dragChannel: Channel<Float>? = null
                                                var dragJob: kotlinx.coroutines.Job? = null

                                                try {
                                                    while (true) {
                                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                        if (!change.pressed) {
                                                            if (lockedAxis == 1) change.consume()
                                                            break
                                                        }

                                                        val stepX = change.position.x - change.previousPosition.x
                                                        val stepY = change.position.y - change.previousPosition.y

                                                        if (lockedAxis == 0) {
                                                            val totalDx = abs(change.position.x - down.position.x)
                                                            val totalDy = abs(change.position.y - down.position.y)
                                                            if (totalDx > slop || totalDy > slop) {
                                                                if (totalDx > totalDy * 1.15f) {
                                                                    lockedAxis = 1
                                                                    change.consume()
                                                                    // Ensure parent verticalScroll never competes once horizontal is locked.
                                                                    if (verticalScrollState.isScrollInProgress) {
                                                                        scope.launch {
                                                                            verticalScrollState.scroll(MutatePriority.UserInput) {}
                                                                        }
                                                                    }
                                                                    startPage = if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage
                                                                    val ch = Channel<Float>(Channel.UNLIMITED)
                                                                    dragChannel = ch
                                                                    dragJob = scope.launch {
                                                                        pagerState.scroll(MutatePriority.UserInput) {
                                                                            for (delta in ch) {
                                                                                scrollBy(delta)
                                                                            }
                                                                        }
                                                                    }
                                                                    val initialDx = change.position.x - down.position.x
                                                                    totalDragX = initialDx
                                                                    velocityTracker.addPointerInputChange(change)
                                                                    ch.trySend(-initialDx)
                                                                } else {
                                                                    // Vertical intent: yield immediately without consuming anything so
                                                                    // parent verticalScroll handles every frame with zero delay.
                                                                    lockedAxis = 2
                                                                    break
                                                                }
                                                            } else {
                                                                velocityTracker.addPointerInputChange(change)
                                                            }
                                                        } else if (lockedAxis == 1) {
                                                            change.consume()
                                                            velocityTracker.addPointerInputChange(change)
                                                            if (stepX != 0f || stepY != 0f) {
                                                                totalDragX += stepX
                                                                dragChannel?.trySend(-stepX)
                                                            }
                                                        }
                                                    }
                                                } finally {
                                                    dragChannel?.close()
                                                    if (lockedAxis == 1) {
                                                        val velocityX = velocityTracker.calculateVelocity().x
                                                        val currentExact = pagerState.currentPage + pagerState.currentPageOffsetFraction
                                                        val deltaFromStart = currentExact - startPage
                                                        val targetPage = when {
                                                            velocityX < -flingThresholdPxPerSec -> {
                                                                if (totalDragX > 24f) startPage else startPage + 1
                                                            }
                                                            velocityX > flingThresholdPxPerSec -> {
                                                                if (totalDragX < -24f) startPage else startPage - 1
                                                            }
                                                            deltaFromStart > 0.25f -> startPage + 1
                                                            deltaFromStart < -0.25f -> startPage - 1
                                                            else -> currentExact.roundToInt()
                                                        }.coerceIn(0, WEEK_PAGER_BASE * 2)
                                                        val jobToJoin = dragJob
                                                        scope.launch {
                                                            jobToJoin?.join()
                                                            pagerState.animateScrollToPage(
                                                                page = targetPage,
                                                                animationSpec = spring(
                                                                    dampingRatio = 1f,
                                                                    stiffness = 620f,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        userScrollEnabled = false,
                                        flingBehavior = PagerDefaults.flingBehavior(
                                            state = pagerState,
                                            snapAnimationSpec = spring(dampingRatio = 1f, stiffness = 620f),
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer { alpha = pagerFadeAlpha.value },
                                    ) { page ->
                                        val monday = todayMonday.plusWeeks(page - WEEK_PAGER_BASE)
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

                        1 -> {
                            val nowTime = remember(snapshot.exams) { currentLocalTime() }
                            val sortedExams = remember(snapshot.exams) {
                                CampusSharedFormatters.sortedExams(snapshot.exams)
                            }
                            val upcomingExams = remember(sortedExams, today, nowTime) {
                                sortedExams.filterNot { CampusSharedFormatters.isExamFinished(it, today, nowTime) }
                            }
                            val finishedExams = remember(sortedExams, today, nowTime) {
                                sortedExams.filter { CampusSharedFormatters.isExamFinished(it, today, nowTime) }.reversed()
                            }
                            val examAccent = remember { parseHexColorKmp(CampusSharedFormatters.EXAM_COLOR_HEX, Color(0xFFE53935)) }
                            if (sortedExams.isEmpty()) {
                                MochiKmpEmptyState(
                                    title = "暂无考试安排",
                                    message = "点击右上角刷新同步课表与考试安排",
                                    iconName = "graduation-cap",
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                    if (upcomingExams.isNotEmpty()) {
                                        MochiKmpSection(header = "待考（${upcomingExams.size}）") {
                                            upcomingExams.forEachIndexed { idx, exam ->
                                                val timeRange = listOf(exam.startTime, exam.endTime)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString("–")
                                                val dateDisplay = CampusSharedFormatters.formatExamDateLabel(exam.date)
                                                val loc = CampusSharedFormatters.compactLocation(exam.location)
                                                val seatText = exam.seat.takeIf { it.isNotBlank() }?.let { "座位 $it" }.orEmpty()
                                                val subtitle = listOf(dateDisplay, timeRange, loc, seatText)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString("  ")
                                                val badge = CampusSharedFormatters.examCountdownLabel(exam.date, today)
                                                    .ifBlank { exam.type.ifBlank { "待考" } }
                                                MochiKmpRow(
                                                    title = exam.name.ifBlank { "考试" },
                                                    subtitle = subtitle.takeIf { it.isNotBlank() },
                                                    value = badge,
                                                    leading = {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(4.dp)
                                                                .height(28.dp)
                                                                .clip(RoundedCornerShape(50))
                                                                .background(examAccent),
                                                        )
                                                    },
                                                    chevron = true,
                                                    showDivider = idx < upcomingExams.lastIndex,
                                                    onClick = { showExamDetail(exam) },
                                                )
                                            }
                                        }
                                    }
                                    if (finishedExams.isNotEmpty()) {
                                        MochiKmpSection(header = "已结束（${finishedExams.size}）") {
                                            finishedExams.forEachIndexed { idx, exam ->
                                                val timeRange = listOf(exam.startTime, exam.endTime)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString("–")
                                                val dateDisplay = CampusSharedFormatters.formatExamDateLabel(exam.date)
                                                val loc = CampusSharedFormatters.compactLocation(exam.location)
                                                val subtitle = listOf(dateDisplay, timeRange, loc)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString("  ")
                                                MochiKmpRow(
                                                    title = exam.name.ifBlank { "考试" },
                                                    subtitle = subtitle.takeIf { it.isNotBlank() },
                                                    value = "已结束",
                                                    leading = {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(4.dp)
                                                                .height(28.dp)
                                                                .clip(RoundedCornerShape(50))
                                                                .background(c.outlineVariant),
                                                        )
                                                    },
                                                    chevron = true,
                                                    showDivider = idx < finishedExams.lastIndex,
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
                                MochiKmpEmptyState(
                                    title = "暂无课程",
                                    message = "同步课表或导入备份后在此查看全部课程",
                                    iconName = "book-open",
                                )
                            } else {
                                MochiKmpSection(header = "本学期课程") {
                                    termCourses.forEachIndexed { idx, course ->
                                        val slotSummary = course.timeSlots.firstOrNull()?.formattedSlot?.takeIf { it.isNotBlank() }
                                            ?: listOf(course.teacher, course.location).filter { it.isNotBlank() }.joinToString(" ")
                                        MochiKmpRow(
                                            title = course.name.ifEmpty { "课程" },
                                            subtitle = slotSummary.takeIf { it.isNotBlank() },
                                            value = course.credits?.let { "$it 学分" },
                                            chevron = true,
                                            showDivider = true,
                                            onClick = { showCourseDetail(course) },
                                        )
                                    }
                                    MochiKmpRow(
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
        }

        MochiKmpDialog(
            visible = showDetail,
            onDismissRequest = { showDetail = false },
            title = detailTitle,
            message = detailMessage,
            buttons = listOf(MochiKmpDialogButton("知道了", primary = true) { showDetail = false }),
            dismissOnOutsideTap = true,
        )

        val retainedOverlaps = rememberRetainedValue(overlapEntries.takeIf { it.isNotEmpty() }).orEmpty()
        MochiKmpDialog(
            visible = overlapEntries.isNotEmpty(),
            onDismissRequest = { overlapEntries = emptyList() },
            title = "该时段有多项安排",
            buttons = listOf(MochiKmpDialogButton("取消") { overlapEntries = emptyList() }),
            dismissOnOutsideTap = true,
        ) {
            retainedOverlaps.forEachIndexed { idx, entry ->
                MochiKmpRow(
                    title = entry.name,
                    value = entry.startTime,
                    chevron = true,
                    showDivider = idx < retainedOverlaps.lastIndex,
                    onClick = {
                        overlapEntries = emptyList()
                        showEntryDetail(entry)
                    },
                )
            }
        }
    }
}

@Composable
private fun WeekTimetablePage(
    monday: CampusDate,
    today: CampusDate,
    snapshot: CampusSnapshotModel,
    semester: SemesterModel?,
    courses: List<CourseModel>,
    onBlockClick: (ScheduleBlockGroup) -> Unit,
) {
    val sectionCount = (semester?.sectionCount ?: 13).coerceIn(1, 24)
    val rowHeight = 48.dp
    val headerHeight = 46.dp
    val weekdays = remember { listOf("一", "二", "三", "四", "五", "六", "日") }
    val dates = remember(monday) { (0..6).map { monday.plusDays(it) } }
    val dayEntriesList = remember(snapshot, monday, semester) {
        dates.map { d -> CampusSharedFormatters.entriesForDate(snapshot, d, semester) }
    }
    val sectionTimes = remember(semester) {
        CampusSharedFormatters.sectionTimesForWeek(semester)
    }
    val dayGroups = remember(dayEntriesList, sectionTimes, sectionCount) {
        dayEntriesList.map { entries ->
            val mapped = entries.map { item ->
                val first = if (item.firstSection > 0) item.firstSection else {
                    val idx = sectionTimes.indexOfFirst { it.end > item.startTime }
                    if (idx >= 0) idx + 1 else sectionCount
                }
                val last = if (item.lastSection >= first) item.lastSection else {
                    val after = sectionTimes.indexOfFirst { it.start >= item.endTime }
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

    val c = MochiKmpTheme.colors
    val dividerColor = c.outlineVariant.copy(alpha = 0.45f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .background(c.surfaceContainerLow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.width(38.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "${monday.month}月",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.primary,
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
                        fontSize = 11.sp,
                        color = if (isToday) c.primary else c.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isToday) c.primary else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = d.day.toString(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) c.onPrimary else c.onSurface,
                        )
                    }
                }
            }
        }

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
                    for (col in 0..6) {
                        val x = railPx + col * colW
                        drawLine(dividerColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = strokePx)
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight()
                    .background(c.surfaceContainerLow),
            ) {
                for (n in 1..sectionCount) {
                    val t = sectionTimes.getOrNull(n - 1)
                    Box(
                        modifier = Modifier.fillMaxWidth().height(rowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = n.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.onSurface,
                            )
                            val startClock = t?.start.orEmpty()
                            if (startClock.isNotEmpty()) {
                                Text(
                                    text = startClock,
                                    fontSize = 9.sp,
                                    color = c.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            dates.forEachIndexed { dayIdx, _ ->
                val blocks = dayGroups[dayIdx]
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    blocks.forEach { group ->
                        val head = group.entries.first()
                        val courseIdx = courses.indexOfFirst { it.id == head.courseRef?.id }.coerceAtLeast(0)
                        val baseColor = parseHexColorKmp(
                            head.colorHex,
                            COURSE_FALLBACK_COLORS[courseIdx % COURSE_FALLBACK_COLORS.size],
                        )
                        val bgAlpha = if (c.isDark) 0.30f else 0.16f
                        val span = (group.last - group.first + 1).coerceAtLeast(1)
                        val topOffset = rowHeight * (group.first - 1) + 2.dp
                        val blockHeight = (rowHeight * span - 4.dp).coerceAtLeast(32.dp)
                        val blockInteraction = remember { MutableInteractionSource() }
                        val blockPressed by blockInteraction.collectIsPressedAsState()
                        val compactLoc = remember(head.location) {
                            CampusSharedFormatters.compactLocation(head.location)
                        }
                        val titleFontSize = if (span >= 2) 11.sp else 10.sp
                        val titleLineHeight = if (span >= 2) 13.5.sp else 11.5.sp
                        Box(
                            modifier = Modifier
                                .offset(y = topOffset)
                                .fillMaxWidth()
                                .height(blockHeight)
                                .padding(horizontal = 1.5.dp)
                                .mochiPressScale(blockPressed, 0.93f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(baseColor.copy(alpha = if (blockPressed) bgAlpha + 0.12f else bgAlpha))
                                .clickable(interactionSource = blockInteraction, indication = null) { onBlockClick(group) }
                                .padding(horizontal = 3.dp, vertical = 4.dp),
                        ) {
                            TimetableCardContent(
                                title = head.name,
                                footer = if (group.entries.size > 1) "+${group.entries.size - 1}" else compactLoc,
                                footerIsBadge = group.entries.size > 1,
                                titleFontSize = titleFontSize,
                                titleLineHeight = titleLineHeight,
                                titleColor = if (c.isDark) Color.White else c.onSurface,
                                footerColor = if (group.entries.size > 1) {
                                    c.primary
                                } else if (c.isDark) {
                                    Color.White.copy(alpha = 0.86f)
                                } else {
                                    c.onSurfaceVariant
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableCardContent(
    title: String,
    footer: String,
    footerIsBadge: Boolean,
    titleFontSize: TextUnit,
    titleLineHeight: TextUnit,
    titleColor: Color,
    footerColor: Color,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = LocalTextStyle.current
    SubcomposeLayout(modifier = modifier) { constraints ->
        val maxW = constraints.maxWidth.coerceAtLeast(0)
        val maxH = constraints.maxHeight.coerceAtLeast(0)
        val gap = 2.dp.roundToPx()
        // Keep the original course title size (left-aligned lines inside a horizontally
        // centered text block), while sizing the location footer to 4 CJK chars per line.
        val footerFontPx = if (maxW > 0) {
            (maxW / 4.16f).coerceIn(7.5.dp.toPx(), 10.dp.toPx())
        } else {
            9.dp.toPx()
        }
        val footerFontSize = footerFontPx.toSp()
        val footerLineHeight = (footerFontPx * 1.20f).toSp()
        val titleLinePx = titleLineHeight.toPx().coerceAtLeast(1f)
        val footerLinePx = (footerFontPx * 1.20f).coerceAtLeast(1f)
        val widthOnly = Constraints(maxWidth = maxW)

        val titleStyle = baseStyle.copy(
            fontSize = titleFontSize,
            lineHeight = titleLineHeight,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
            textAlign = TextAlign.Start,
        )
        val footerStyle = baseStyle.copy(
            fontSize = footerFontSize,
            lineHeight = footerLineHeight,
            letterSpacing = 0.sp,
            fontWeight = if (footerIsBadge) FontWeight.Bold else FontWeight.Normal,
            color = footerColor,
            textAlign = TextAlign.Start,
        )

        fun TextLayoutResult.widestLinePx(): Float {
            var widest = 0f
            for (i in 0 until lineCount) {
                val w = getLineRight(i) - getLineLeft(i)
                if (w > widest) widest = w
            }
            return widest
        }

        val fullTitleLayout = textMeasurer.measure(
            text = title,
            style = titleStyle,
            overflow = TextOverflow.Ellipsis,
            constraints = widthOnly,
        )

        if (footer.isBlank()) {
            val titleLines = if (fullTitleLayout.size.height > maxH) {
                (maxH / titleLinePx).toInt().coerceAtLeast(1)
            } else {
                Int.MAX_VALUE
            }
            val finalTitleLayout = if (titleLines == Int.MAX_VALUE) {
                fullTitleLayout
            } else {
                textMeasurer.measure(
                    text = title,
                    style = titleStyle,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = maxW, maxHeight = maxH),
                )
            }
            val titleX = ((maxW - finalTitleLayout.widestLinePx()) / 2f).roundToInt().coerceAtLeast(0)
            val placedTitle = subcompose("title") {
                Text(
                    text = title,
                    style = titleStyle,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }.firstOrNull()?.measure(Constraints(maxWidth = maxW, maxHeight = maxH))
            layout(maxW, maxH) {
                placedTitle?.placeRelative(titleX, 0)
            }
        } else {
            val defaultFooterLines = if (footerIsBadge) 1 else Int.MAX_VALUE
            val fullFooterLayout = textMeasurer.measure(
                text = footer,
                style = footerStyle,
                maxLines = defaultFooterLines,
                overflow = TextOverflow.Ellipsis,
                constraints = widthOnly,
            )

            val naturalTitleH = fullTitleLayout.size.height
            val naturalFooterH = fullFooterLayout.size.height

            val titleLines: Int
            val footerLines: Int
            val finalTitleLayout: TextLayoutResult
            val finalFooterLayout: TextLayoutResult
            val titleMaxH: Int
            val footerMaxH: Int

            if (naturalTitleH + gap + naturalFooterH <= maxH) {
                titleLines = Int.MAX_VALUE
                footerLines = defaultFooterLines
                finalTitleLayout = fullTitleLayout
                finalFooterLayout = fullFooterLayout
                titleMaxH = maxH
                footerMaxH = maxH
            } else {
                val avail = (maxH - gap).coerceAtLeast(0)
                val oneTitlePx = titleLinePx.toInt().coerceAtLeast(1)
                val oneFooterPx = footerLinePx.toInt().coerceAtLeast(1)
                val minTitle = minOf(naturalTitleH, maxOf(oneTitlePx, (avail * 0.55f).toInt()))
                val footerBudget = minOf(naturalFooterH, (avail - minTitle).coerceAtLeast(oneFooterPx))

                footerMaxH = footerBudget
                if (naturalFooterH > footerBudget) {
                    footerLines = if (footerIsBadge) 1 else (footerBudget / footerLinePx).toInt().coerceAtLeast(1)
                    finalFooterLayout = textMeasurer.measure(
                        text = footer,
                        style = footerStyle,
                        maxLines = footerLines,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxW, maxHeight = footerBudget),
                    )
                } else {
                    footerLines = defaultFooterLines
                    finalFooterLayout = fullFooterLayout
                }

                val remainingTitle = (avail - finalFooterLayout.size.height).coerceAtLeast(oneTitlePx)
                titleMaxH = remainingTitle
                if (naturalTitleH > remainingTitle) {
                    titleLines = (remainingTitle / titleLinePx).toInt().coerceAtLeast(1)
                    finalTitleLayout = textMeasurer.measure(
                        text = title,
                        style = titleStyle,
                        maxLines = titleLines,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxW, maxHeight = remainingTitle),
                    )
                } else {
                    titleLines = Int.MAX_VALUE
                    finalTitleLayout = fullTitleLayout
                }
            }

            val titleX = ((maxW - finalTitleLayout.widestLinePx()) / 2f).roundToInt().coerceAtLeast(0)
            val footerX = ((maxW - finalFooterLayout.widestLinePx()) / 2f).roundToInt().coerceAtLeast(0)

            val placedTitle = subcompose("title") {
                Text(
                    text = title,
                    style = titleStyle,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }.firstOrNull()?.measure(Constraints(maxWidth = maxW, maxHeight = titleMaxH))
            val placedFooter = subcompose("footer") {
                Text(
                    text = footer,
                    style = footerStyle,
                    maxLines = footerLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }.firstOrNull()?.measure(Constraints(maxWidth = maxW, maxHeight = footerMaxH))

            layout(maxW, maxH) {
                placedTitle?.placeRelative(titleX, 0)
                if (placedFooter != null) {
                    val minY = (placedTitle?.height ?: 0) + gap
                    val footerY = (maxH - placedFooter.height).coerceAtLeast(minY)
                    placedFooter.placeRelative(footerX, footerY)
                }
            }
        }
    }
}
