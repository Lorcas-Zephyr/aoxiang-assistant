package cn.nwpu.campus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.list.mochiListDivider
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.picker.MochiColorWell
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateField
import ui.feice.mochi.picker.MochiTime
import ui.feice.mochi.picker.MochiTimeField
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.UUID

private val REMINDER_OPTIONS = listOf(-1, 0, 5, 10, 15, 30, 60, 120, 1440, 2880, 10080)
private val MATTER_COLOR_PRESETS = listOf(
    parseHexColor("#477CDC"),
    parseHexColor("#149885"),
    parseHexColor("#E07839"),
    parseHexColor("#9B65DE"),
    parseHexColor("#DC5775"),
    parseHexColor("#437897"),
)

private fun reminderLabel(minutes: Int): String = when {
    minutes < 0 -> "不提醒"
    minutes == 0 -> "截止时提醒"
    minutes % 1440 == 0 -> "提前 ${minutes / 1440} 天"
    minutes % 60 == 0 -> "提前 ${minutes / 60} 小时"
    else -> "提前 $minutes 分钟"
}

private fun colorToHex(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

@Composable
fun MattersScreen(ui: CampusUiController) {
    val snapshot = ui.snapshot
    var tabIndex by rememberSaveable { mutableIntStateOf(0) } // 0 清单, 1 日程, 2 考试
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val hasAnyDeadline = remember(snapshot.checklists) {
        snapshot.checklists.any { !it.deadline.isNullOrBlank() && !it.allDone() }
    }
    LaunchedEffect(tabIndex, hasAnyDeadline) {
        while (tabIndex == 0 && hasAnyDeadline) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val newTaskInputs = remember { mutableStateMapOf<String, String>() }

    // Task edit dialog state
    var editingTask by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var editingTaskText by remember { mutableStateOf("") }

    // Checklist editor sheet state
    val checklistSheet = rememberMochiSheetState(
        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
        initial = MochiSheetDetent.Large,
    )
    var editChecklistId by remember { mutableStateOf<String?>(null) }
    var clTitle by remember { mutableStateOf("") }
    var clHasDeadline by remember { mutableStateOf(false) }
    var clDate by remember { mutableStateOf(MochiDate.today()) }
    var clTime by remember { mutableStateOf(MochiTime(23, 59)) }
    var clReminderIdx by remember { mutableIntStateOf(5) }
    var clColor by remember { mutableStateOf(MATTER_COLOR_PRESETS.first()) }
    var confirmDeleteChecklistId by remember { mutableStateOf<String?>(null) }

    // Event editor sheet state
    val eventSheet = rememberMochiSheetState(
        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
        initial = MochiSheetDetent.Large,
    )
    var editEventId by remember { mutableStateOf<String?>(null) }
    var evTitle by remember { mutableStateOf("") }
    var evDate by remember { mutableStateOf(MochiDate.today()) }
    var evStart by remember { mutableStateOf(MochiTime(8, 0)) }
    var evEnd by remember { mutableStateOf(MochiTime(9, 0)) }
    var evNote by remember { mutableStateOf("") }
    var evWeekly by remember { mutableStateOf(false) }
    var evRepeatWeeks by remember { mutableStateOf("2") }
    var evColor by remember { mutableStateOf(MATTER_COLOR_PRESETS[2]) }
    var confirmDeleteEventId by remember { mutableStateOf<String?>(null) }
    var pendingConflictEvent by remember { mutableStateOf<Pair<ManualEvent, String>?>(null) }

    fun openChecklistEditor(existing: Checklist?) {
        editChecklistId = existing?.id
        clTitle = existing?.title.orEmpty()
        val existingDl = existing?.deadline
        val hasDl = !existingDl.isNullOrBlank()
        clHasDeadline = hasDl
        if (hasDl) {
            val dt = existing.deadlineTime()
            clDate = MochiDate(dt.year, dt.monthValue, dt.dayOfMonth)
            clTime = MochiTime(dt.hour, dt.minute)
        } else {
            val tomorrow = LocalDate.now().plusDays(1)
            clDate = MochiDate(tomorrow.year, tomorrow.monthValue, tomorrow.dayOfMonth)
            clTime = MochiTime(23, 59)
        }
        clReminderIdx = REMINDER_OPTIONS.indexOf(existing?.reminderMinutes ?: 30).coerceAtLeast(0)
        clColor = parseHexColor(existing?.color, MATTER_COLOR_PRESETS.first())
        checklistSheet.show()
    }

    fun openEventEditor(existing: ManualEvent?) {
        editEventId = existing?.id
        evTitle = existing?.title.orEmpty()
        val d = existing?.localDate() ?: LocalDate.now()
        val st = existing?.localStartTime() ?: LocalTime.of(8, 0)
        val et = existing?.localEndTime() ?: LocalTime.of(9, 0)
        evDate = MochiDate(d.year, d.monthValue, d.dayOfMonth)
        evStart = MochiTime(st.hour, st.minute)
        evEnd = MochiTime(et.hour, et.minute)
        evNote = existing?.note.orEmpty()
        evWeekly = existing?.weekly ?: false
        evRepeatWeeks = (existing?.repeatWeeks ?: 2).toString()
        evColor = parseHexColor(existing?.color, MATTER_COLOR_PRESETS[2])
        eventSheet.show()
    }

    val sortedEvents = remember(snapshot.events) {
        snapshot.events.sortedBy { "${it.date} ${it.startTime}" }
    }
    val sortedExams = remember(snapshot.exams) {
        ExamStorage.sorted(snapshot.exams)
    }
    val reminderLabels = remember { REMINDER_OPTIONS.map(::reminderLabel).toImmutableList() }
    val cs = MochiTheme.colorScheme

    MochiCompactTitleScaffold(
        title = "事项",
        subtitle = "${snapshot.pendingTodoCount} 件待办",
        actions = {
            if (tabIndex != 2) {
                MochiBarIconButton(
                    onClick = {
                        if (tabIndex == 0) openChecklistEditor(null) else openEventEditor(null)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = if (tabIndex == 0) "新建清单" else "新建日程"
                    },
                    navId = "matters.add",
                    contentKey = "plus",
                ) {
                    MochiLucideIcon("plus")
                }
            }
        },
        contentSpacing = 20.dp,
    ) {
        MochiSegmentedControl(
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            items = persistentListOf("清单", "日程", "考试"),
            modifier = Modifier.fillMaxWidth(),
        )

        MochiBlurCrossfade(targetState = tabIndex) { activeTab ->
            when (activeTab) {
                0 -> {
                    if (snapshot.checklists.isEmpty()) {
                        MochiEmptyState(
                            title = "暂无清单",
                            message = "点击右上角加号创建新的待办清单",
                            icon = { MochiLucideIcon("list-todo", size = 36.dp) },
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            snapshot.checklists.forEach { list ->
                                val accent = parseHexColor(list.color, cs.primary)
                                MochiListCard {
                                    Column(
                                        modifier = Modifier
                                            .mochiListDivider(16.dp)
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
                                                    style = MochiTheme.textStyles.titleMedium.emphasized(),
                                                    color = cs.onSurface,
                                                )
                                                if (!list.deadline.isNullOrBlank()) {
                                                    Text(
                                                        text = "${list.deadlineDisplay()}  ${list.reminderLabel()}",
                                                        style = MochiTheme.textStyles.footnote,
                                                        color = cs.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            MochiIconButton(
                                                onClick = { openChecklistEditor(list) },
                                                style = MochiButtonStyle.Tonal,
                                                size = MochiButtonDefaults.IconSizeSmall,
                                            ) {
                                                MochiLucideIcon("pencil", size = 16.dp, contentDescription = "编辑清单")
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "已完成 ${list.doneCount()} / ${list.items.size}",
                                                style = MochiTheme.textStyles.footnote,
                                                color = cs.onSurfaceVariant,
                                            )
                                            if (!list.deadline.isNullOrBlank()) {
                                                Text(
                                                    text = list.compactCountdownText(nowMillis),
                                                    style = MochiTheme.textStyles.footnote.emphasized(),
                                                    color = accent,
                                                )
                                            }
                                        }
                                        MochiProgressBar(progress = list.progress(), color = accent)
                                    }

                                    list.items.forEach { item ->
                                        MochiSwipeRow(
                                            actions = listOf(
                                                MochiSwipeAction(
                                                    label = "删除",
                                                    color = cs.error,
                                                    onClick = { ui.deleteChecklistTask(list.id, item.id) },
                                                    removesRow = true,
                                                ),
                                            ),
                                        ) {
                                            MochiListRow(
                                                title = item.text,
                                                leading = {
                                                    MochiCheckbox(
                                                        checked = item.done,
                                                        onCheckedChange = { ui.toggleChecklistItem(list.id, item.id) },
                                                    )
                                                },
                                                onClick = {
                                                    editingTask = Triple(list.id, item.id, item.text)
                                                    editingTaskText = item.text
                                                },
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val draftText = newTaskInputs[list.id].orEmpty()
                                        MochiTextField(
                                            value = draftText,
                                            onValueChange = { newTaskInputs[list.id] = it },
                                            placeholder = "添加待办项",
                                            modifier = Modifier.weight(1f),
                                            trailing = {
                                                MochiIconButton(
                                                    onClick = {
                                                        ui.addChecklistTask(list.id, draftText)
                                                        newTaskInputs[list.id] = ""
                                                    },
                                                    enabled = draftText.isNotBlank(),
                                                    style = MochiButtonStyle.Filled,
                                                    size = MochiTextFieldDefaults.TrailingButtonSize,
                                                ) {
                                                    MochiLucideIcon("plus", size = 18.dp, contentDescription = "添加")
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
                        MochiEmptyState(
                            title = "暂无手动日程",
                            message = "点击右上角加号添加个人日程安排",
                            icon = { MochiLucideIcon("calendar", size = 36.dp) },
                        )
                    } else {
                        MochiListSection(header = "手动日程") {
                            sortedEvents.forEach { ev ->
                                val sub = listOf(ev.dateLabel(), ev.repeatLabel(), ev.note.orEmpty())
                                    .filter { it.isNotBlank() }
                                    .joinToString("  ")
                                MochiSwipeRow(
                                    actions = listOf(
                                        MochiSwipeAction(
                                            label = "删除",
                                            color = cs.error,
                                            onClick = { ui.deleteEvent(ev.id) },
                                            removesRow = true,
                                        ),
                                    ),
                                ) {
                                    MochiListRow(
                                        title = ev.title,
                                        subtitle = sub,
                                        value = ev.timeRange(),
                                        chevron = true,
                                        onClick = { openEventEditor(ev) },
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (sortedExams.isEmpty()) {
                        MochiEmptyState(
                            title = "暂无考试安排",
                            message = "同步课表后会在此汇总考试时间与考场",
                            icon = { MochiLucideIcon("graduation-cap", size = 36.dp) },
                        )
                    } else {
                        MochiListSection(header = "考试安排") {
                            sortedExams.forEach { exam ->
                                val loc = listOf(exam.location, exam.seat, exam.type)
                                    .filterNotNull()
                                    .filter { it.isNotBlank() }
                                    .joinToString("  ")
                                MochiListRow(
                                    title = exam.name.orEmpty(),
                                    subtitle = listOf(exam.date.orEmpty(), loc).filter { it.isNotBlank() }.joinToString("  "),
                                    value = listOf(exam.startTime, exam.endTime)
                                        .filterNotNull()
                                        .filter { it.isNotBlank() }
                                        .joinToString("–"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Checklist Editor Sheet
    ChecklistEditorSheet(
        sheet = checklistSheet,
        isEditing = editChecklistId != null,
        title = clTitle,
        onTitleChange = { clTitle = it },
        hasDeadline = clHasDeadline,
        onHasDeadlineChange = { clHasDeadline = it },
        date = clDate,
        onDateChange = { clDate = it },
        time = clTime,
        onTimeChange = { clTime = it },
        reminderIdx = clReminderIdx,
        onReminderIdxChange = { clReminderIdx = it },
        reminderLabels = reminderLabels,
        color = clColor,
        onColorChange = { clColor = it },
        onDeleteRequest = { confirmDeleteChecklistId = editChecklistId },
        onSave = {
            val trimmed = clTitle.trim()
            if (trimmed.isEmpty()) {
                ui.notifyToast("请输入清单名称")
                return@ChecklistEditorSheet
            }
            val existing = snapshot.checklists.firstOrNull { it.id == editChecklistId }
            val deadline = if (clHasDeadline) {
                Checklist.formatDeadline(
                    LocalDate.of(clDate.year, clDate.month, clDate.day),
                    LocalTime.of(clTime.hour, clTime.minute),
                )
            } else ""
            val model = Checklist(
                editChecklistId ?: "cl-${UUID.randomUUID().toString().take(8)}",
                trimmed,
                deadline,
                REMINDER_OPTIONS.getOrElse(clReminderIdx) { 30 },
            ).apply {
                color = colorToHex(clColor.toArgb())
                if (existing != null) {
                    createdAt = existing.createdAt
                    items = existing.items
                }
            }
            ui.upsertChecklist(model)
            checklistSheet.hide()
            ui.notifyToast("已保存清单")
        },
    )

    // Event Editor Sheet
    EventEditorSheet(
        sheet = eventSheet,
        isEditing = editEventId != null,
        title = evTitle,
        onTitleChange = { evTitle = it },
        note = evNote,
        onNoteChange = { evNote = it },
        date = evDate,
        onDateChange = { evDate = it },
        start = evStart,
        onStartChange = { evStart = it },
        end = evEnd,
        onEndChange = { evEnd = it },
        weekly = evWeekly,
        onWeeklyChange = { evWeekly = it },
        repeatWeeks = evRepeatWeeks,
        onRepeatWeeksChange = { evRepeatWeeks = it },
        color = evColor,
        onColorChange = { evColor = it },
        onDeleteRequest = { confirmDeleteEventId = editEventId },
        onSave = {
            val trimmed = evTitle.trim()
            if (trimmed.isEmpty()) {
                ui.notifyToast("请输入日程名称")
                return@EventEditorSheet
            }
            val stStr = String.format(Locale.US, "%02d:%02d", evStart.hour, evStart.minute)
            val etStr = String.format(Locale.US, "%02d:%02d", evEnd.hour, evEnd.minute)
            if (stStr >= etStr) {
                ui.notifyToast("结束时间需晚于开始时间")
                return@EventEditorSheet
            }
            val weeks = evRepeatWeeks.toIntOrNull() ?: 1
            if (evWeekly && (weeks < 1 || weeks > 60)) {
                ui.notifyToast("重复周数需在 1 至 60 之间")
                return@EventEditorSheet
            }
            val dateStr = LocalDate.of(evDate.year, evDate.month, evDate.day).toString()
            val model = ManualEvent(
                editEventId ?: "ev-${UUID.randomUUID().toString().take(8)}",
                trimmed,
                dateStr,
                stStr,
                etStr,
            ).apply {
                note = evNote.trim().takeIf { it.isNotEmpty() }
                weekly = evWeekly
                repeatWeeks = if (evWeekly) weeks else 1
                color = colorToHex(evColor.toArgb())
            }
            val conflict = ui.checkEventConflict(model)
            if (conflict != null) {
                pendingConflictEvent = model to conflict
            } else {
                ui.upsertEvent(model)
                eventSheet.hide()
                ui.notifyToast("已保存日程")
            }
        },
    )

    // Dialogs
    val taskEdit = rememberRetained(editingTask)
    MochiDialog(
        visible = editingTask != null,
        onDismissRequest = { editingTask = null },
        title = "编辑待办",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("保存", MochiDialogActionRole.Primary) {
                taskEdit?.let { (listId, itemId, _) ->
                    ui.editChecklistTask(listId, itemId, editingTaskText)
                }
            },
        ),
    ) {
        MochiDialogTextField(
            value = editingTaskText,
            onValueChange = { editingTaskText = it },
            placeholder = "待办内容",
            autoFocus = false,
        )
    }

    val retainedDelChecklistId = rememberRetained(confirmDeleteChecklistId)
    MochiDialog(
        visible = confirmDeleteChecklistId != null,
        onDismissRequest = { confirmDeleteChecklistId = null },
        title = "删除清单？",
        message = "该清单下的所有待办项将被一并清除。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("删除", MochiDialogActionRole.Destructive) {
                retainedDelChecklistId?.let { ui.deleteChecklist(it) }
                checklistSheet.hide()
            },
        ),
    )

    val retainedDelEventId = rememberRetained(confirmDeleteEventId)
    MochiDialog(
        visible = confirmDeleteEventId != null,
        onDismissRequest = { confirmDeleteEventId = null },
        title = "删除日程？",
        message = "删除后无法恢复。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("删除", MochiDialogActionRole.Destructive) {
                retainedDelEventId?.let { ui.deleteEvent(it) }
                eventSheet.hide()
            },
        ),
    )

    val conflictPair = rememberRetained(pendingConflictEvent)
    MochiDialog(
        visible = pendingConflictEvent != null,
        onDismissRequest = { pendingConflictEvent = null },
        title = "时间冲突",
        message = conflictPair?.second,
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("仍保存", MochiDialogActionRole.Primary) {
                conflictPair?.first?.let {
                    ui.upsertEvent(it)
                    eventSheet.hide()
                    ui.notifyToast("已保存日程")
                }
            },
        ),
    )
}

@Composable
private fun ChecklistEditorSheet(
    sheet: ui.feice.mochi.basic.MochiSheetState,
    isEditing: Boolean,
    title: String,
    onTitleChange: (String) -> Unit,
    hasDeadline: Boolean,
    onHasDeadlineChange: (Boolean) -> Unit,
    date: MochiDate,
    onDateChange: (MochiDate) -> Unit,
    time: MochiTime,
    onTimeChange: (MochiTime) -> Unit,
    reminderIdx: Int,
    onReminderIdxChange: (Int) -> Unit,
    reminderLabels: kotlinx.collections.immutable.ImmutableList<String>,
    color: androidx.compose.ui.graphics.Color,
    onColorChange: (androidx.compose.ui.graphics.Color) -> Unit,
    onDeleteRequest: () -> Unit,
    onSave: () -> Unit,
) {
    MochiSheet(state = sheet) {
        MochiSheetHeader(
            title = if (isEditing) "编辑清单" else "新建清单",
            navigationIcon = {
                MochiBarIconButton(onClick = { sheet.hide() }) {
                    MochiLucideIcon("x", contentDescription = "关闭")
                }
            },
            actions = {
                MochiBarIconButton(
                    onClick = onSave,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
                ) {
                    MochiLucideIcon("check", contentDescription = "保存")
                }
            },
        )
        MochiSheetContent {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                MochiTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    placeholder = "清单名称",
                    modifier = Modifier.fillMaxWidth(),
                )
                MochiListSection {
                    MochiListRow(
                        title = "设置截止时间",
                        trailing = { MochiSwitch(checked = hasDeadline, onCheckedChange = onHasDeadlineChange) },
                    )
                    if (hasDeadline) {
                        MochiListRow(
                            title = "日期",
                            trailing = { MochiDateField(date = date, onDateChange = onDateChange) },
                        )
                        MochiListRow(
                            title = "时间",
                            trailing = { MochiTimeField(time = time, onTimeChange = onTimeChange) },
                        )
                        MochiListPickerRow(
                            title = "提醒",
                            options = reminderLabels,
                            selectedIndex = reminderIdx,
                            onSelect = onReminderIdxChange,
                        )
                    }
                    MochiListRow(
                        title = "标签颜色",
                        trailing = { MochiColorWell(color = color, onColorChange = onColorChange, title = "标签颜色") },
                    )
                }
                if (isEditing) {
                    MochiListSection {
                        MochiListButton(
                            text = "删除清单",
                            destructive = true,
                            centered = true,
                            onClick = onDeleteRequest,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventEditorSheet(
    sheet: ui.feice.mochi.basic.MochiSheetState,
    isEditing: Boolean,
    title: String,
    onTitleChange: (String) -> Unit,
    note: String,
    onNoteChange: (String) -> Unit,
    date: MochiDate,
    onDateChange: (MochiDate) -> Unit,
    start: MochiTime,
    onStartChange: (MochiTime) -> Unit,
    end: MochiTime,
    onEndChange: (MochiTime) -> Unit,
    weekly: Boolean,
    onWeeklyChange: (Boolean) -> Unit,
    repeatWeeks: String,
    onRepeatWeeksChange: (String) -> Unit,
    color: androidx.compose.ui.graphics.Color,
    onColorChange: (androidx.compose.ui.graphics.Color) -> Unit,
    onDeleteRequest: () -> Unit,
    onSave: () -> Unit,
) {
    MochiSheet(state = sheet) {
        MochiSheetHeader(
            title = if (isEditing) "编辑日程" else "新建日程",
            navigationIcon = {
                MochiBarIconButton(onClick = { sheet.hide() }) {
                    MochiLucideIcon("x", contentDescription = "关闭")
                }
            },
            actions = {
                MochiBarIconButton(
                    onClick = onSave,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
                ) {
                    MochiLucideIcon("check", contentDescription = "保存")
                }
            },
        )
        MochiSheetContent {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                MochiTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    placeholder = "日程名称",
                    modifier = Modifier.fillMaxWidth(),
                )
                MochiTextField(
                    value = note,
                    onValueChange = onNoteChange,
                    placeholder = "备注（可选）",
                    modifier = Modifier.fillMaxWidth(),
                )
                MochiListSection {
                    MochiListRow(
                        title = "日期",
                        trailing = { MochiDateField(date = date, onDateChange = onDateChange) },
                    )
                    MochiListRow(
                        title = "开始时间",
                        trailing = { MochiTimeField(time = start, onTimeChange = onStartChange) },
                    )
                    MochiListRow(
                        title = "结束时间",
                        trailing = { MochiTimeField(time = end, onTimeChange = onEndChange) },
                    )
                    MochiListRow(
                        title = "每周重复",
                        trailing = { MochiSwitch(checked = weekly, onCheckedChange = onWeeklyChange) },
                    )
                    MochiListRow(
                        title = "标签颜色",
                        trailing = { MochiColorWell(color = color, onColorChange = onColorChange, title = "标签颜色") },
                    )
                }
                MochiBlurVisibility(visible = weekly) {
                    MochiTextField(
                        value = repeatWeeks,
                        onValueChange = { onRepeatWeeksChange(it.filter(Char::isDigit).take(2)) },
                        placeholder = "重复周数（1-60）",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (isEditing) {
                    MochiListSection {
                        MochiListButton(
                            text = "删除日程",
                            destructive = true,
                            centered = true,
                            onClick = onDeleteRequest,
                        )
                    }
                }
            }
        }
    }
}
