package cn.nwpu.campus.shared.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.ExamModel
import cn.nwpu.campus.shared.PlatformBackHandler
import cn.nwpu.campus.shared.currentEpochMillis
import cn.nwpu.campus.shared.currentLocalDate
import cn.nwpu.campus.shared.currentLocalTime
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpEmptyState
import cn.nwpu.campus.shared.ui.MochiKmpRow
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.parseHexColorKmp
import kotlinx.coroutines.delay

private fun ExamModel.timeRange() = listOf(startTime, endTime)
    .filter { it.isNotBlank() }
    .joinToString("–") { CampusSharedFormatters.normalizeClock(it) }

@Composable
internal fun ExamList(exams: List<ExamModel>, onSelect: (ExamModel) -> Unit) {
    if (exams.isEmpty()) {
        MochiKmpEmptyState(title = "暂无考试安排", iconName = "graduation-cap")
        return
    }
    val clock by produceState(currentLocalDate() to currentLocalTime()) {
        while (true) {
            delay(60_000L - currentEpochMillis() % 60_000L)
            value = currentLocalDate() to currentLocalTime()
        }
    }
    val (today, now) = clock
    val sorted = remember(exams, clock) { CampusSharedFormatters.sortedExams(exams, today, now) }
    val accent = remember { parseHexColorKmp(CampusSharedFormatters.EXAM_COLOR_HEX, Color(0xFFE53935)) }
    val muted = MochiKmpTheme.colors.outlineVariant
    MochiKmpSection {
        sorted.forEachIndexed { index, exam ->
            val finished = CampusSharedFormatters.isExamFinished(exam, today, now)
            val subtitle = listOf(
                CampusSharedFormatters.formatExamDateLabel(exam.date),
                exam.timeRange(),
                CampusSharedFormatters.compactLocation(exam.location),
                exam.seat.takeIf { it.isNotBlank() }?.let { "座位 $it" }.orEmpty(),
            ).filter { it.isNotBlank() }.joinToString("  ")
            MochiKmpRow(
                title = exam.name.ifBlank { "考试" },
                subtitle = subtitle,
                value = if (finished) "已结束" else CampusSharedFormatters.examCountdownLabel(exam.date, today)
                    .ifBlank { exam.type.ifBlank { "待考" } },
                leading = {
                    Box(Modifier.width(4.dp).height(28.dp)
                        .background(if (finished) muted else accent, RoundedCornerShape(50)))
                },
                chevron = true,
                showDivider = index < sorted.lastIndex,
                onClick = { onSelect(exam) },
            )
        }
    }
}

// The dialog needs screen constraints, not the list's unbounded scroll height.
@Composable
internal fun ExamDetailsDialog(selected: ExamModel?, onDismiss: () -> Unit) {
    val detail = rememberRetainedValue(selected) ?: return
    PlatformBackHandler(enabled = selected != null, onBack = onDismiss)
    val lines = buildList {
        val date = listOf(detail.date, detail.timeRange()).filter { it.isNotBlank() }.joinToString(" ")
        if (date.isNotBlank()) add("时间：$date")
        if (detail.type.isNotBlank()) add("类型：${detail.type}")
        if (detail.location.isNotBlank()) add("考场：${detail.location}")
        if (detail.seat.isNotBlank()) add("座位：${detail.seat}")
    }
    MochiKmpDialog(
        visible = selected != null,
        title = detail.name.ifBlank { "考试安排" },
        message = lines.joinToString("\n"),
        onDismissRequest = onDismiss,
        buttons = listOf(MochiKmpDialogButton("知道了", primary = true, onClick = onDismiss)),
        dismissOnOutsideTap = true,
    )
}
