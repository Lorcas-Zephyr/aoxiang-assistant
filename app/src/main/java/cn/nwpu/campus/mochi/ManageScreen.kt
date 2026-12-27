package cn.nwpu.campus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiStat
import ui.feice.mochi.basic.MochiStatRow
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold

@Composable
fun ManageScreen(
    ui: CampusUiController,
    onBack: (() -> Unit)? = null,
) {
    val snapshot = ui.snapshot
    var panelIndex by rememberSaveable { mutableIntStateOf(0) } // 0 学期与课程, 1 数据
    var showExportDialog by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var jsonText by remember { mutableStateOf("") }
    var detailCourse by remember { mutableStateOf<ScheduleModels.Course?>(null) }

    val importSheet = rememberMochiSheetState(
        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
        initial = MochiSheetDetent.Large,
    )

    val semester = snapshot.activeSemester
    val semesterNames = remember(snapshot.semesters) {
        snapshot.semesters.map { it.name.orEmpty().ifEmpty { "学期" } }.toImmutableList()
    }
    val semesterIdx = remember(snapshot.semesters, semester?.id) {
        snapshot.semesters.indexOfFirst { it.id == semester?.id }.coerceAtLeast(0)
    }
    val courses = remember(snapshot.courses, semester?.id) {
        snapshot.courses
            .filter { semester == null || it.semesterId.isNullOrEmpty() || it.semesterId == semester.id }
            .sortedBy { it.timeSlots?.firstOrNull()?.classSections?.minOrNull() ?: 0 }
    }

    MochiLazyCompactTitleScaffold(
        title = "管理",
        navigationIcon = onBack?.let { back ->
            { MochiBackButton(onClick = back) }
        },
        contentSpacing = 22.dp,
    ) {
        item(key = "manage-panel-switch") {
            MochiSegmentedControl(
                selectedIndex = panelIndex,
                onSelect = { panelIndex = it },
                items = persistentListOf("学期与课程", "数据"),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (panelIndex == 0) {
            item(key = "manage-semester-picker") {
                MochiListSection(header = "学期") {
                    if (semesterNames.isEmpty()) {
                        MochiListRow(title = "暂无学期")
                    } else {
                        MochiListPickerRow(
                            title = "当前学期",
                            options = semesterNames,
                            selectedIndex = semesterIdx,
                            onSelect = { idx ->
                                snapshot.semesters.getOrNull(idx)?.id?.let { id ->
                                    ui.updatePreference("schedule_selected_semester" to id)
                                }
                            },
                        )
                    }
                }
            }

            if (courses.isEmpty()) {
                item(key = "manage-courses-empty") {
                    MochiEmptyState(
                        title = "暂无课程",
                        message = "同步教务课表或从备份导入后显示",
                        icon = { MochiLucideIcon("book-open", size = 36.dp) },
                    )
                }
            } else {
                mochiListSection(key = "manage-courses", header = "课程列表") {
                    rows(courses, key = { it.id ?: it.name.orEmpty() }) { course ->
                        val sub = course.timeSlots?.firstOrNull()?.let { ScheduleUtils.formatSlot(it) }
                            ?: listOf(course.teacher, course.location).filterNotNull().filter { it.isNotBlank() }.joinToString(" ")
                        MochiListRow(
                            title = course.name.orEmpty().ifEmpty { "课程" },
                            subtitle = sub.takeIf { it.isNotBlank() },
                            value = course.credits?.let { "$it 学分" },
                            chevron = true,
                            onClick = { detailCourse = course },
                        )
                    }
                }
            }
        } else {
            item(key = "manage-data-stats") {
                MochiStatRow(modifier = Modifier.fillMaxWidth()) {
                    MochiStat(
                        value = snapshot.courses.size.toString(),
                        label = "课程",
                        horizontalAlignment = Alignment.CenterHorizontally,
                    )
                    MochiStat(
                        value = snapshot.grades.size.toString(),
                        label = "成绩",
                        horizontalAlignment = Alignment.CenterHorizontally,
                    )
                    MochiStat(
                        value = snapshot.exams.size.toString(),
                        label = "考试",
                        horizontalAlignment = Alignment.CenterHorizontally,
                    )
                    if (snapshot.prefs.mattersEnabled) {
                        MochiStat(
                            value = snapshot.pendingTodoCount.toString(),
                            label = "待办",
                            horizontalAlignment = Alignment.CenterHorizontally,
                        )
                    }
                }
            }

            item(key = "manage-data-backup") {
                MochiListSection(
                    header = "备份与恢复",
                    footer = "备份包含本地学期、课程、考试、日程与清单数据，不含账号凭证。",
                ) {
                    MochiListRow(
                        title = "导出备份",
                        subtitle = "复制 JSON 或保存到设备文件",
                        leading = { MochiLucideIcon("upload") },
                        chevron = true,
                        onClick = { showExportDialog = true },
                    )
                    MochiListRow(
                        title = "从文件导入",
                        subtitle = "选择本地 JSON 备份文件",
                        leading = { MochiLucideIcon("file-text") },
                        chevron = true,
                        onClick = { ui.sendAction("import") },
                    )
                    MochiListRow(
                        title = "扫描二维码导入",
                        subtitle = "扫描压缩课表二维码快速导入",
                        leading = { MochiLucideIcon("qr-code") },
                        chevron = true,
                        onClick = { ui.sendAction("scan") },
                    )
                    MochiListRow(
                        title = "粘贴文本导入",
                        subtitle = "手动粘贴 JSON 或二维码明文",
                        leading = { MochiLucideIcon("download") },
                        chevron = true,
                        onClick = { importSheet.show() },
                    )
                }
            }
        }
    }

    MochiDialog(
        visible = showExportDialog,
        onDismissRequest = { showExportDialog = false },
        title = "导出备份",
        message = "选择导出方式：",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("复制 JSON", MochiDialogActionRole.Default) {
                ui.copyToClipboard("翱翔助手备份", ui.exportBackupJson())
            },
            MochiDialogAction("保存文件", MochiDialogActionRole.Primary) {
                ui.sendAction("export", ui.exportBackupJson())
            },
        ),
        dismissOnOutsideTap = true,
    )

    MochiSheet(state = importSheet) {
        MochiSheetHeader(
            title = "粘贴文本导入",
            navigationIcon = {
                MochiBarIconButton(onClick = { importSheet.hide() }) {
                    MochiLucideIcon("x", contentDescription = "关闭")
                }
            },
            actions = {
                MochiBarIconButton(
                    onClick = {
                        ui.importBackupText(jsonText)
                            .onSuccess {
                                jsonText = ""
                                importSheet.hide()
                                ui.notifyToast("导入完成")
                            }
                            .onFailure { err ->
                                importError = err.message ?: "JSON 格式无效"
                            }
                    },
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
                ) {
                    MochiLucideIcon("check", contentDescription = "导入")
                }
            },
        )
        MochiSheetContent {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                MochiTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    placeholder = "粘贴备份 JSON 内容",
                    singleLine = false,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MochiButton(
                        onClick = {
                            importSheet.hide()
                            ui.sendAction("import")
                        },
                        style = MochiButtonStyle.Tonal,
                    ) {
                        Text("选择文件")
                    }
                    MochiButton(
                        onClick = {
                            importSheet.hide()
                            ui.sendAction("scan")
                        },
                        style = MochiButtonStyle.Tonal,
                    ) {
                        Text("扫描二维码")
                    }
                }
            }
        }
    }

    val retainedImportError = rememberRetained(importError)
    MochiDialog(
        visible = importError != null,
        onDismissRequest = { importError = null },
        title = "导入失败",
        message = retainedImportError,
        actions = persistentListOf(MochiDialogAction("知道了", MochiDialogActionRole.Primary)),
        dismissOnOutsideTap = true,
    )

    val c = rememberRetained(detailCourse)
    MochiDialog(
        visible = detailCourse != null,
        onDismissRequest = { detailCourse = null },
        title = c?.name.orEmpty(),
        message = c?.let { course ->
            buildList {
                if (!course.code.isNullOrBlank()) add("课程代码：${course.code}")
                if (course.credits != null) add("学分：${course.credits}")
                if (!course.teacher.isNullOrBlank()) add("教师：${course.teacher}")
                if (!course.location.isNullOrBlank()) add("地点：${course.location}")
                course.timeSlots?.forEach { slot -> add(ScheduleUtils.formatSlot(slot)) }
                if (!course.notes.isNullOrBlank()) add("备注：${course.notes}")
            }.joinToString("\n")
        },
        actions = persistentListOf(MochiDialogAction("关闭", MochiDialogActionRole.Primary)),
        dismissOnOutsideTap = true,
    )
}
