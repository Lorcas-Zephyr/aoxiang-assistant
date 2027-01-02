package cn.nwpu.campus.shared.screens

import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import cn.nwpu.campus.shared.CampusDate
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.CampusTime
import cn.nwpu.campus.shared.ChecklistModel
import cn.nwpu.campus.shared.EventModel
import cn.nwpu.campus.shared.currentEpochMillis
import cn.nwpu.campus.shared.currentLocalDate
import cn.nwpu.campus.shared.currentLocalTime
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.MochiKmpBarIconButton
import cn.nwpu.campus.shared.ui.MochiKmpBottomSheet
import cn.nwpu.campus.shared.ui.MochiKmpCheckbox
import cn.nwpu.campus.shared.ui.MochiKmpColorWell
import cn.nwpu.campus.shared.ui.MochiKmpDateField
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpDivider
import cn.nwpu.campus.shared.ui.MochiKmpEmptyState
import cn.nwpu.campus.shared.ui.MochiKmpExpandable
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpListButton
import cn.nwpu.campus.shared.ui.MochiKmpListPickerRow
import cn.nwpu.campus.shared.ui.MochiKmpProgressBar
import cn.nwpu.campus.shared.ui.MochiKmpRow
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpSectionCrossfade
import cn.nwpu.campus.shared.ui.MochiKmpSegmentedControl
import cn.nwpu.campus.shared.ui.MochiKmpSwipeRow
import cn.nwpu.campus.shared.ui.MochiKmpSwitchRow
import cn.nwpu.campus.shared.ui.MochiKmpTextField
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpTimeField
import cn.nwpu.campus.shared.ui.MochiKmpScreenScaffold
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.colorToHexKmp
import cn.nwpu.campus.shared.ui.mochiOverscroll
import cn.nwpu.campus.shared.ui.parseHexColorKmp
import kotlinx.coroutines.delay

private val REMINDER_OPTIONS = listOf(-1, 0, 5, 10, 15, 30, 60, 120, 1440, 2880, 10080)
private val MATTER_COLOR_PRESETS = listOf(
    Color(0xFF477CDC),
    Color(0xFF149885),
    Color(0xFFE07839),
    Color(0xFF9B65DE),
    Color(0xFFDC5775),
    Color(0xFF437897),
)

@Composable
fun MattersScreen(ui: CampusAppController) {
    val snapshot = ui.snapshot
    val c = MochiKmpTheme.colors
    var tabIndex by remember { mutableIntStateOf(0) } // 0 清单, 1 日程, 2 考试
    var nowMillis by remember { mutableLongStateOf(currentEpochMillis()) }
    val hasAnyDeadline = remember(snapshot.checklists) {
        snapshot.checklists.any { it.deadline.isNotBlank() && !it.allDone() }
    }
    LaunchedEffect(tabIndex, hasAnyDeadline) {
        while (tabIndex == 0 && hasAnyDeadline) {
            nowMillis = currentEpochMillis()
            delay(1000L)
        }
    }

    val newTaskInputs = remember { mutableStateMapOf<String, String>() }

    // Task edit dialog state
    var editingTask by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var editingTaskText by remember { mutableStateOf("") }

    // Checklist editor sheet state
    var showChecklistSheet by remember { mutableStateOf(false) }
    var editChecklistId by remember { mutableStateOf<String?>(null) }
    var clTitle by remember { mutableStateOf("") }
    var clHasDeadline by remember { mutableStateOf(false) }
    var clDate by remember { mutableStateOf(currentLocalDate().plusDays(1)) }
    var clTime by remember { mutableStateOf(CampusTime(23, 59)) }
    var clReminderIdx by remember { mutableIntStateOf(5) }
    var clColor by remember { mutableStateOf(MATTER_COLOR_PRESETS.first()) }
    var confirmDeleteChecklistId by remember { mutableStateOf<String?>(null) }

    // Event editor sheet state
    var showEventSheet by remember { mutableStateOf(false) }
    var editEventId by remember { mutableStateOf<String?>(null) }
    var evTitle by remember { mutableStateOf("") }
    var evDate by remember { mutableStateOf(currentLocalDate()) }
    var evStart by remember { mutableStateOf(CampusTime(8, 0)) }
    var evEnd by remember { mutableStateOf(CampusTime(9, 0)) }
    var evNote by remember { mutableStateOf("") }
    var evWeekly by remember { mutableStateOf(false) }
    var evRepeatWeeks by remember { mutableStateOf("2") }
    var evColor by remember { mutableStateOf(MATTER_COLOR_PRESETS[2]) }
    var confirmDeleteEventId by remember { mutableStateOf<String?>(null) }
    var pendingConflictEvent by remember { mutableStateOf<Pair<EventModel, String>?>(null) }

    fun openChecklistEditor(existing: ChecklistModel?) {
        editChecklistId = existing?.id
        clTitle = existing?.title.orEmpty()
        val hasDl = !existing?.deadline.isNullOrBlank()
        clHasDeadline = hasDl
        if (hasDl) {
            val cleaned = existing!!.deadline.trim().replace('T', ' ')
            clDate = CampusDate.parseOrNull(cleaned.substringBefore(' ')) ?: currentLocalDate().plusDays(1)
            clTime = CampusTime.parseOrNull(cleaned.substringAfter(' ', "23:59")) ?: CampusTime(23, 59)
        } else {
            clDate = currentLocalDate().plusDays(1)
            clTime = CampusTime(23, 59)
        }
        clReminderIdx = REMINDER_OPTIONS.indexOf(existing?.reminderMinutes ?: 30).coerceAtLeast(0)
        clColor = parseHexColorKmp(existing?.colorHex, MATTER_COLOR_PRESETS.first())
        showChecklistSheet = true
    }

    fun openEventEditor(existing: EventModel?) {
        editEventId = existing?.id
        evTitle = existing?.title.orEmpty()
        evDate = CampusDate.parseOrNull(existing?.date) ?: currentLocalDate()
        evStart = CampusTime.parseOrNull(existing?.startTime) ?: CampusTime(8, 0)
        evEnd = CampusTime.parseOrNull(existing?.endTime) ?: CampusTime(9, 0)
        evNote = existing?.note.orEmpty()
        evWeekly = existing?.weekly ?: false
        evRepeatWeeks = (existing?.repeatWeeks ?: 2).toString()
        evColor = parseHexColorKmp(existing?.colorHex, MATTER_COLOR_PRESETS[2])
        showEventSheet = true
    }

    val sortedEvents = remember(snapshot.events) {
        snapshot.events.sortedWith(compareBy<EventModel> { it.date }.thenBy { it.startTime })
    }
    val today = remember(snapshot) { currentLocalDate() }
    val nowTime = remember(snapshot) { currentLocalTime() }
    val sortedExams = remember(snapshot.exams) { CampusSharedFormatters.sortedExams(snapshot.exams) }
    val upcomingExams = remember(sortedExams, today, nowTime) {
        sortedExams.filterNot { CampusSharedFormatters.isExamFinished(it, today, nowTime) }
    }
    val finishedExams = remember(sortedExams, today, nowTime) {
        sortedExams.filter { CampusSharedFormatters.isExamFinished(it, today, nowTime) }.reversed()
    }
    val reminderLabels = remember { REMINDER_OPTIONS.map(CampusSharedFormatters::reminderLabel) }

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        MochiKmpScreenScaffold(
            topBar = {
                MochiKmpTopBar(
                    title = "事项",
                    subtitle = "${snapshot.pendingTodoCount} 件待办",
                    actions = {
                        if (tabIndex != 2) {
                            MochiKmpBarIconButton(
                                onClick = {
                                    if (tabIndex == 0) openChecklistEditor(null) else openEventEditor(null)
                                },
                            ) {
                                MochiKmpIcon(
                                    "plus",
                                    tint = c.onSurface,
                                    size = 18.dp,
                                    contentDescription = if (tabIndex == 0) "新建清单" else "新建日程",
                                )
                            }
                        }
                    },
                )
            },
        ) { topBarPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topBarPadding + 4.dp, bottom = 122.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "matters-seg") {
                    MochiKmpSegmentedControl(
                        items = listOf("清单", "日程", "考试"),
                        selectedIndex = tabIndex,
                        onSelect = { tabIndex = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item(key = "matters-content") {
                    MochiKmpSectionCrossfade(targetIndex = tabIndex) { activeTab ->
                        when (activeTab) {
                            0 -> {
                                if (snapshot.checklists.isEmpty()) {
                                    MochiKmpEmptyState(
                                        title = "暂无清单",
                                        message = "点击右上角加号创建新的待办清单",
                                        iconName = "list-todo",
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                        snapshot.checklists.forEach { list ->
                                            val accent = parseHexColorKmp(list.colorHex, c.primary)
                                            MochiKmpSection {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = list.title,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = c.onSurface,
                                                            )
                                                            if (list.deadline.isNotBlank()) {
                                                                Text(
                                                                    text = "${list.deadline.replace('T', ' ')}  ${CampusSharedFormatters.reminderLabel(list.reminderMinutes)}",
                                                                    fontSize = 12.sp,
                                                                    color = c.onSurfaceVariant,
                                                                )
                                                            }
                                                        }
                                                        MochiKmpBarIconButton(onClick = { openChecklistEditor(list) }) {
                                                            MochiKmpIcon("pencil", size = 16.dp, tint = c.onSurface)
                                                        }
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                    ) {
                                                        Text(
                                                            text = "已完成 ${list.doneCount()} / ${list.items.size}",
                                                            fontSize = 12.sp,
                                                            color = c.onSurfaceVariant,
                                                        )
                                                        if (list.deadline.isNotBlank()) {
                                                            Text(
                                                                text = CampusSharedFormatters.checklistCountdownText(list.deadline, nowMillis),
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = accent,
                                                            )
                                                        }
                                                    }
                                                    MochiKmpProgressBar(progress = list.progress(), color = accent)
                                                }

                                                if (list.items.isNotEmpty()) {
                                                    MochiKmpDivider()
                                                }

                                                list.items.forEachIndexed { idx, item ->
                                                    MochiKmpSwipeRow(
                                                        onDelete = { ui.deleteChecklistTask(list.id, item.id) },
                                                    ) {
                                                        MochiKmpRow(
                                                            title = item.text,
                                                            leading = {
                                                                MochiKmpCheckbox(
                                                                    checked = item.done,
                                                                    onCheckedChange = { ui.toggleChecklistItem(list.id, item.id) },
                                                                )
                                                            },
                                                            showDivider = idx < list.items.lastIndex,
                                                            onClick = {
                                                                editingTask = Triple(list.id, item.id, item.text)
                                                                editingTaskText = item.text
                                                            },
                                                        )
                                                    }
                                                }

                                                MochiKmpDivider()
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    val draftText = newTaskInputs[list.id].orEmpty()
                                                    MochiKmpTextField(
                                                        value = draftText,
                                                        onValueChange = { newTaskInputs[list.id] = it },
                                                        placeholder = "添加待办项",
                                                        modifier = Modifier.weight(1f),
                                                        trailing = {
                                                            MochiKmpBarIconButton(
                                                                onClick = {
                                                                    if (draftText.isNotBlank()) {
                                                                        ui.addChecklistTask(list.id, draftText)
                                                                        newTaskInputs[list.id] = ""
                                                                    }
                                                                },
                                                                filled = draftText.isNotBlank(),
                                                            ) {
                                                                MochiKmpIcon(
                                                                    "plus",
                                                                    size = 16.dp,
                                                                    tint = if (draftText.isNotBlank()) c.onPrimary else c.onSurfaceVariant,
                                                                )
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            1 -> {
                                if (sortedEvents.isEmpty()) {
                                    MochiKmpEmptyState(
                                        title = "暂无手动日程",
                                        message = "点击右上角加号添加个人日程安排",
                                        iconName = "calendar",
                                    )
                                } else {
                                    MochiKmpSection(header = "手动日程") {
                                        sortedEvents.forEachIndexed { idx, ev ->
                                            val sub = listOf(ev.dateLabel(), ev.repeatLabel(), ev.note)
                                                .filter { it.isNotBlank() }
                                                .joinToString("  ")
                                            MochiKmpSwipeRow(
                                                onDelete = { ui.deleteEvent(ev.id) },
                                            ) {
                                                MochiKmpRow(
                                                    title = ev.title,
                                                    subtitle = sub,
                                                    value = ev.timeRange(),
                                                    chevron = true,
                                                    showDivider = idx < sortedEvents.lastIndex,
                                                    onClick = { openEventEditor(ev) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                if (sortedExams.isEmpty()) {
                                    MochiKmpEmptyState(
                                        title = "暂无考试安排",
                                        message = "同步课表后会在此汇总考试时间与考场",
                                        iconName = "graduation-cap",
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        if (upcomingExams.isNotEmpty()) {
                                            MochiKmpSection(header = "待考 (${upcomingExams.size})") {
                                                upcomingExams.forEachIndexed { idx, exam ->
                                                    val loc = listOf(
                                                        CampusSharedFormatters.compactLocation(exam.location),
                                                        exam.seat.takeIf { it.isNotBlank() }?.let { "座$it" }.orEmpty(),
                                                    ).filter { it.isNotBlank() }.joinToString("  ")
                                                    MochiKmpRow(
                                                        title = exam.name,
                                                        subtitle = listOf(
                                                            CampusSharedFormatters.formatExamDateLabel(exam.date),
                                                            loc,
                                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                                        value = listOf(
                                                            CampusSharedFormatters.normalizeClock(exam.startTime),
                                                            CampusSharedFormatters.normalizeClock(exam.endTime),
                                                        ).filter { it.isNotBlank() }.joinToString("–"),
                                                        showDivider = idx < upcomingExams.lastIndex,
                                                    )
                                                }
                                            }
                                        }
                                        if (finishedExams.isNotEmpty()) {
                                            MochiKmpSection(header = "已结束 (${finishedExams.size})") {
                                                finishedExams.forEachIndexed { idx, exam ->
                                                    val loc = CampusSharedFormatters.compactLocation(exam.location)
                                                    MochiKmpRow(
                                                        title = exam.name,
                                                        subtitle = listOf(
                                                            CampusSharedFormatters.formatExamDateLabel(exam.date),
                                                            loc,
                                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                                        value = listOf(
                                                            CampusSharedFormatters.normalizeClock(exam.startTime),
                                                            CampusSharedFormatters.normalizeClock(exam.endTime),
                                                        ).filter { it.isNotBlank() }.joinToString("–"),
                                                        showDivider = idx < finishedExams.lastIndex,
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
            }
        }

        // Checklist Editor Sheet (1:1 with main: DateField, TimeField, ListPickerRow, ColorWell)
        MochiKmpBottomSheet(
            visible = showChecklistSheet,
            onDismissRequest = { showChecklistSheet = false },
            title = if (editChecklistId != null) "编辑清单" else "新建清单",
            actions = {
                MochiKmpBarIconButton(
                    filled = true,
                    onClick = {
                        val trimmed = clTitle.trim()
                        if (trimmed.isEmpty()) {
                            ui.notifyToast("请输入清单名称")
                            return@MochiKmpBarIconButton
                        }
                        val deadline = if (clHasDeadline) {
                            "${clDate.toIsoString()} ${clTime.toHHmm()}"
                        } else ""
                        val existing = snapshot.checklists.firstOrNull { it.id == editChecklistId }
                        val model = ChecklistModel(
                            id = editChecklistId ?: "cl-${currentEpochMillis()}",
                            title = trimmed,
                            deadline = deadline,
                            reminderMinutes = REMINDER_OPTIONS.getOrElse(clReminderIdx) { 30 },
                            colorHex = colorToHexKmp(clColor),
                            createdAt = existing?.createdAt ?: currentEpochMillis(),
                            items = existing?.items ?: emptyList(),
                        )
                        ui.upsertChecklist(model)
                        showChecklistSheet = false
                        ui.notifyToast("已保存清单")
                    },
                ) {
                    MochiKmpIcon("check", tint = c.onPrimary, size = 18.dp, contentDescription = "保存")
                }
            },
        ) {
            MochiKmpTextField(
                value = clTitle,
                onValueChange = { clTitle = it },
                placeholder = "清单名称",
                modifier = Modifier.fillMaxWidth(),
            )
            MochiKmpSection {
                MochiKmpSwitchRow(
                    title = "设置截止时间",
                    checked = clHasDeadline,
                    onCheckedChange = { clHasDeadline = it },
                    showDivider = true,
                )
                MochiKmpExpandable(visible = clHasDeadline) {
                    MochiKmpRow(
                        title = "日期",
                        trailing = { MochiKmpDateField(date = clDate, onDateChange = { clDate = it }) },
                        showDivider = true,
                    )
                    MochiKmpRow(
                        title = "时间",
                        trailing = { MochiKmpTimeField(time = clTime, onTimeChange = { clTime = it }) },
                        showDivider = true,
                    )
                    MochiKmpListPickerRow(
                        title = "提醒",
                        options = reminderLabels,
                        selectedIndex = clReminderIdx,
                        onSelect = { clReminderIdx = it },
                        showDivider = true,
                    )
                }
                MochiKmpRow(
                    title = "标签颜色",
                    trailing = {
                        MochiKmpColorWell(
                            color = clColor,
                            presets = MATTER_COLOR_PRESETS,
                            onColorChange = { clColor = it },
                            title = "标签颜色",
                        )
                    },
                )
            }
            if (editChecklistId != null) {
                MochiKmpSection {
                    MochiKmpListButton(
                        text = "删除清单",
                        destructive = true,
                        centered = true,
                        onClick = { confirmDeleteChecklistId = editChecklistId },
                    )
                }
            }
        }

        // Event Editor Sheet (1:1 with main: DateField, TimeField, Switch, ColorWell)
        MochiKmpBottomSheet(
            visible = showEventSheet,
            onDismissRequest = { showEventSheet = false },
            title = if (editEventId != null) "编辑日程" else "新建日程",
            actions = {
                MochiKmpBarIconButton(
                    filled = true,
                    onClick = {
                        val trimmed = evTitle.trim()
                        if (trimmed.isEmpty()) {
                            ui.notifyToast("请输入日程名称")
                            return@MochiKmpBarIconButton
                        }
                        if (evStart >= evEnd) {
                            ui.notifyToast("结束时间需晚于开始时间")
                            return@MochiKmpBarIconButton
                        }
                        val weeks = evRepeatWeeks.toIntOrNull() ?: 1
                        if (evWeekly && weeks !in 1..60) {
                            ui.notifyToast("重复周数需在 1 至 60 之间")
                            return@MochiKmpBarIconButton
                        }
                        val model = EventModel(
                            id = editEventId ?: "ev-${currentEpochMillis()}",
                            title = trimmed,
                            date = evDate.toIsoString(),
                            startTime = evStart.toHHmm(),
                            endTime = evEnd.toHHmm(),
                            note = evNote.trim(),
                            weekly = evWeekly,
                            repeatWeeks = if (evWeekly) weeks else 1,
                            colorHex = colorToHexKmp(evColor),
                        )
                        val conflict = ui.checkEventConflict(model)
                        if (conflict != null) {
                            pendingConflictEvent = model to conflict
                        } else {
                            ui.upsertEvent(model)
                            showEventSheet = false
                            ui.notifyToast("已保存日程")
                        }
                    },
                ) {
                    MochiKmpIcon("check", tint = c.onPrimary, size = 18.dp, contentDescription = "保存")
                }
            },
        ) {
            MochiKmpTextField(
                value = evTitle,
                onValueChange = { evTitle = it },
                placeholder = "日程名称",
                modifier = Modifier.fillMaxWidth(),
            )
            MochiKmpTextField(
                value = evNote,
                onValueChange = { evNote = it },
                placeholder = "备注（可选）",
                modifier = Modifier.fillMaxWidth(),
            )
            MochiKmpSection {
                MochiKmpRow(
                    title = "日期",
                    trailing = { MochiKmpDateField(date = evDate, onDateChange = { evDate = it }) },
                    showDivider = true,
                )
                MochiKmpRow(
                    title = "开始时间",
                    trailing = { MochiKmpTimeField(time = evStart, onTimeChange = { evStart = it }) },
                    showDivider = true,
                )
                MochiKmpRow(
                    title = "结束时间",
                    trailing = { MochiKmpTimeField(time = evEnd, onTimeChange = { evEnd = it }) },
                    showDivider = true,
                )
                MochiKmpSwitchRow(
                    title = "每周重复",
                    checked = evWeekly,
                    onCheckedChange = { evWeekly = it },
                    showDivider = true,
                )
                MochiKmpExpandable(visible = evWeekly) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        MochiKmpTextField(
                            value = evRepeatWeeks,
                            onValueChange = { evRepeatWeeks = it.filter(Char::isDigit).take(2) },
                            placeholder = "重复周数（1-60）",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiKmpDivider()
                }
                MochiKmpRow(
                    title = "标签颜色",
                    trailing = {
                        MochiKmpColorWell(
                            color = evColor,
                            presets = MATTER_COLOR_PRESETS,
                            onColorChange = { evColor = it },
                            title = "标签颜色",
                        )
                    },
                )
            }
            if (editEventId != null) {
                MochiKmpSection {
                    MochiKmpListButton(
                        text = "删除日程",
                        destructive = true,
                        centered = true,
                        onClick = { confirmDeleteEventId = editEventId },
                    )
                }
            }
        }

        // Dialogs
        val taskEdit = rememberRetainedValue(editingTask)
        MochiKmpDialog(
            visible = editingTask != null,
            onDismissRequest = { editingTask = null },
            title = "编辑待办",
            buttons = listOf(
                MochiKmpDialogButton("取消", onClick = { editingTask = null }),
                MochiKmpDialogButton("保存", primary = true, onClick = {
                    taskEdit?.let { (listId, itemId, _) ->
                        ui.editChecklistTask(listId, itemId, editingTaskText)
                    }
                    editingTask = null
                }),
            ),
        ) {
            MochiKmpTextField(
                value = editingTaskText,
                onValueChange = { editingTaskText = it },
                placeholder = "待办内容",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val retainedDelCl = rememberRetainedValue(confirmDeleteChecklistId)
        MochiKmpDialog(
            visible = confirmDeleteChecklistId != null,
            onDismissRequest = { confirmDeleteChecklistId = null },
            title = "删除清单？",
            message = "该清单下的所有待办项将被一并清除。",
            buttons = listOf(
                MochiKmpDialogButton("取消", onClick = { confirmDeleteChecklistId = null }),
                MochiKmpDialogButton("删除", destructive = true, onClick = {
                    retainedDelCl?.let { ui.deleteChecklist(it) }
                    confirmDeleteChecklistId = null
                    showChecklistSheet = false
                }),
            ),
        )

        val retainedDelEv = rememberRetainedValue(confirmDeleteEventId)
        MochiKmpDialog(
            visible = confirmDeleteEventId != null,
            onDismissRequest = { confirmDeleteEventId = null },
            title = "删除日程？",
            message = "删除后无法恢复。",
            buttons = listOf(
                MochiKmpDialogButton("取消", onClick = { confirmDeleteEventId = null }),
                MochiKmpDialogButton("删除", destructive = true, onClick = {
                    retainedDelEv?.let { ui.deleteEvent(it) }
                    confirmDeleteEventId = null
                    showEventSheet = false
                }),
            ),
        )

        val conflictPair = rememberRetainedValue(pendingConflictEvent)
        MochiKmpDialog(
            visible = pendingConflictEvent != null,
            onDismissRequest = { pendingConflictEvent = null },
            title = "时间冲突",
            message = conflictPair?.second,
            buttons = listOf(
                MochiKmpDialogButton("取消", onClick = { pendingConflictEvent = null }),
                MochiKmpDialogButton("仍保存", primary = true, onClick = {
                    conflictPair?.first?.let {
                        ui.upsertEvent(it)
                        showEventSheet = false
                        ui.notifyToast("已保存日程")
                    }
                    pendingConflictEvent = null
                }),
            ),
        )
    }
}
