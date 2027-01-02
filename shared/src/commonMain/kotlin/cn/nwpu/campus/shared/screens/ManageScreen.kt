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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.CourseModel
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.MochiKmpBackButton
import cn.nwpu.campus.shared.ui.MochiKmpBarIconButton
import cn.nwpu.campus.shared.ui.MochiKmpBottomSheet
import cn.nwpu.campus.shared.ui.MochiKmpButton
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpEmptyState
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpListPickerRow
import cn.nwpu.campus.shared.ui.MochiKmpRow
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpSectionCrossfade
import cn.nwpu.campus.shared.ui.MochiKmpSegmentedControl
import cn.nwpu.campus.shared.ui.MochiKmpStat
import cn.nwpu.campus.shared.ui.MochiKmpTextField
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpScreenScaffold
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.mochiOverscroll

@Composable
fun ManageScreen(
    ui: CampusAppController,
    onBack: (() -> Unit)? = null,
) {
    val snapshot = ui.snapshot
    val c = MochiKmpTheme.colors
    var panelIndex by remember { mutableIntStateOf(0) } // 0 学期与课程, 1 数据
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var jsonText by remember { mutableStateOf("") }
    var detailCourse by remember { mutableStateOf<CourseModel?>(null) }

    val semester = snapshot.activeSemester
    val semesterNames = remember(snapshot.semesters) {
        snapshot.semesters.map { it.name.ifEmpty { "学期" } }
    }
    val semesterIdx = remember(snapshot.semesters, semester?.id) {
        snapshot.semesters.indexOfFirst { it.id == semester?.id }.coerceAtLeast(0)
    }
    val courses = remember(snapshot.courses, semester?.id) {
        snapshot.courses
            .filter { semester == null || it.semesterId.isEmpty() || it.semesterId == semester.id }
            .sortedBy { it.timeSlots.firstOrNull()?.classSections?.minOrNull() ?: 0 }
    }

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        MochiKmpScreenScaffold(
            topBar = {
                MochiKmpTopBar(
                    title = "管理",
                    navigationIcon = onBack?.let { back ->
                        { MochiKmpBackButton(onClick = back) }
                    },
                )
            },
        ) { topBarPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topBarPadding + 4.dp,
                    bottom = if (onBack != null) 40.dp else 122.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "manage-panel-switch") {
                    MochiKmpSegmentedControl(
                        items = listOf("学期与课程", "数据"),
                        selectedIndex = panelIndex,
                        onSelect = { panelIndex = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item(key = "manage-panel-body") {
                    MochiKmpSectionCrossfade(targetIndex = panelIndex) { activePanel ->
                        if (activePanel == 0) {
                            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                MochiKmpSection(header = "学期") {
                                    if (semesterNames.isEmpty()) {
                                        MochiKmpRow(title = "暂无学期")
                                    } else {
                                        MochiKmpListPickerRow(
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

                                if (courses.isEmpty()) {
                                    MochiKmpEmptyState(
                                        title = "暂无课程",
                                        message = "同步教务课表或从备份导入后显示",
                                        iconName = "book-open",
                                    )
                                } else {
                                    MochiKmpSection(header = "课程列表") {
                                        courses.forEachIndexed { idx, course ->
                                            val sub = course.timeSlots.firstOrNull()?.formattedSlot?.takeIf { it.isNotBlank() }
                                                ?: listOf(course.teacher, course.location)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" ")
                                            MochiKmpRow(
                                                title = course.name.ifEmpty { "课程" },
                                                subtitle = sub.takeIf { it.isNotBlank() },
                                                value = course.credits?.let { "$it 学分" },
                                                chevron = true,
                                                showDivider = idx < courses.lastIndex,
                                                onClick = { detailCourse = course },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                MochiKmpSection {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                    ) {
                                        MochiKmpStat(
                                            value = snapshot.courses.size.toString(),
                                            label = "课程",
                                            centered = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        MochiKmpStat(
                                            value = snapshot.grades.size.toString(),
                                            label = "成绩",
                                            centered = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        MochiKmpStat(
                                            value = snapshot.exams.size.toString(),
                                            label = "考试",
                                            centered = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (snapshot.prefs.mattersEnabled) {
                                            MochiKmpStat(
                                                value = snapshot.pendingTodoCount.toString(),
                                                label = "待办",
                                                centered = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }

                                MochiKmpSection(
                                    header = "备份与恢复",
                                    footer = "备份包含本地学期、课程、考试、日程与清单数据，不含账号凭证。",
                                ) {
                                    MochiKmpRow(
                                        title = "导出备份",
                                        subtitle = "复制 JSON 或保存到设备文件",
                                        leading = { MochiKmpIcon("upload") },
                                        chevron = true,
                                        showDivider = true,
                                        onClick = { showExportDialog = true },
                                    )
                                    MochiKmpRow(
                                        title = "从文件导入",
                                        subtitle = "选择本地 JSON 备份文件",
                                        leading = { MochiKmpIcon("file-text") },
                                        chevron = true,
                                        showDivider = true,
                                        onClick = { ui.sendAction("import") },
                                    )
                                    MochiKmpRow(
                                        title = "扫描二维码导入",
                                        subtitle = "扫描压缩课表二维码快速导入",
                                        leading = { MochiKmpIcon("qr-code") },
                                        chevron = true,
                                        showDivider = true,
                                        onClick = { ui.sendAction("scan") },
                                    )
                                    MochiKmpRow(
                                        title = "粘贴文本导入",
                                        subtitle = "手动粘贴 JSON 或二维码明文",
                                        leading = { MochiKmpIcon("download") },
                                        chevron = true,
                                        onClick = { showImportSheet = true },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        MochiKmpDialog(
            visible = showExportDialog,
            onDismissRequest = { showExportDialog = false },
            title = "导出备份",
            message = "选择导出方式：",
            buttons = listOf(
                MochiKmpDialogButton("取消", onClick = { showExportDialog = false }),
                MochiKmpDialogButton("复制 JSON", onClick = {
                    showExportDialog = false
                    ui.copyToClipboard("翱翔助手备份", ui.exportBackupJson())
                }),
                MochiKmpDialogButton("保存文件", primary = true, onClick = {
                    showExportDialog = false
                    ui.sendAction("export", ui.exportBackupJson())
                }),
            ),
        )

        MochiKmpBottomSheet(
            visible = showImportSheet,
            onDismissRequest = { showImportSheet = false },
            title = "粘贴文本导入",
            actions = {
                MochiKmpBarIconButton(
                    filled = true,
                    onClick = {
                        ui.importBackupText(jsonText)
                            .onSuccess {
                                jsonText = ""
                                showImportSheet = false
                                ui.notifyToast("导入完成")
                            }
                            .onFailure { err ->
                                importError = err.message ?: "JSON 格式无效"
                            }
                    },
                ) {
                    MochiKmpIcon("check", tint = c.onPrimary, size = 18.dp, contentDescription = "导入")
                }
            },
        ) {
            MochiKmpTextField(
                value = jsonText,
                onValueChange = { jsonText = it },
                placeholder = "粘贴备份 JSON 内容",
                singleLine = false,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MochiKmpButton(
                    text = "选择文件",
                    onClick = {
                        showImportSheet = false
                        ui.sendAction("import")
                    },
                )
                MochiKmpButton(
                    text = "扫描二维码",
                    onClick = {
                        showImportSheet = false
                        ui.sendAction("scan")
                    },
                )
            }
        }

        val retainedImportError = rememberRetainedValue(importError)
        MochiKmpDialog(
            visible = importError != null,
            onDismissRequest = { importError = null },
            title = "导入失败",
            message = retainedImportError,
            buttons = listOf(MochiKmpDialogButton("知道了", primary = true, onClick = { importError = null })),
        )

        val retainedCourse = rememberRetainedValue(detailCourse)
        MochiKmpDialog(
            visible = detailCourse != null,
            onDismissRequest = { detailCourse = null },
            title = retainedCourse?.name.orEmpty(),
            message = retainedCourse?.let { course ->
                buildList {
                    if (course.code.isNotBlank()) add("课程代码：${course.code}")
                    if (course.credits != null) add("学分：${course.credits}")
                    if (course.teacher.isNotBlank()) add("教师：${course.teacher}")
                    if (course.location.isNotBlank()) add("地点：${course.location}")
                    course.timeSlots.forEach { slot ->
                        if (slot.formattedSlot.isNotBlank()) add(slot.formattedSlot)
                    }
                    if (course.notes.isNotBlank()) add("备注：${course.notes}")
                }.joinToString("\n")
            },
            buttons = listOf(MochiKmpDialogButton("关闭", primary = true, onClick = { detailCourse = null })),
        )
    }
}
