package cn.nwpu.campus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiStat
import ui.feice.mochi.basic.MochiStatRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import java.util.Locale

private enum class GradeSortMode(val label: String) {
    Date("出分时间"),
    Name("课程名"),
    Score("成绩"),
    Credit("学分"),
}

@Composable
fun GradesScreen(ui: CampusUiController) {
    val snapshot = ui.snapshot
    var query by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf(GradeSortMode.Date) }
    var selectedGrade by remember { mutableStateOf<GradeItemUi?>(null) }

    val filtered = remember(snapshot.grades, query, sortMode) {
        val q = query.trim().lowercase(Locale.ROOT)
        val base = snapshot.grades.filter { q.isEmpty() || it.course.lowercase(Locale.ROOT).contains(q) }
        when (sortMode) {
            GradeSortMode.Score -> base.sortedByDescending { it.score ?: -1.0 }
            GradeSortMode.Credit -> base.sortedByDescending { it.credits }
            GradeSortMode.Name -> base.sortedBy { it.course }
            GradeSortMode.Date -> CampusFormatters.newestGradesFirst(base)
        }
    }

    MochiLazyCompactTitleScaffold(
        title = "成绩",
        actions = {
            MochiBarIconButton(
                onClick = { ui.sendAction("sync", "grades") },
                modifier = Modifier.semantics { contentDescription = "更新成绩" },
                navId = "grades.sync",
                contentKey = "sync",
            ) {
                MochiLucideIcon("refresh-cw")
            }
        },
        searchBar = {
            MochiSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "搜索课程",
            )
        },
        onRefresh = {
            ui.sendAction("sync", "grades")
            delay(500)
        },
    ) {
        // Focal GPA readout + supporting stats directly on page canvas
        item(key = "grades-summary") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                MochiStat(
                    value = snapshot.gpaText,
                    label = "累计平均绩点",
                    valueStyle = MochiTheme.textStyles.displayLarge,
                )
                MochiStatRow {
                    MochiStat(value = snapshot.weightedText, label = "加权平均")
                    MochiStat(value = snapshot.creditsText, label = "已修学分")
                    MochiStat(value = snapshot.grades.size.toString(), label = "已修课程", unit = "门")
                }
            }
        }

        // Sort filter chips
        item(key = "grades-sort") {
            MochiChipGroup(
                contentPadding = PaddingValues(0.dp),
                bleed = 16.dp,
            ) {
                GradeSortMode.entries.forEach { mode ->
                    MochiChip(
                        label = mode.label,
                        selected = sortMode == mode,
                        onClick = { sortMode = mode },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "grades-empty") {
                MochiEmptyState(
                    title = if (query.isNotBlank()) "未找到匹配课程" else "暂无成绩",
                    message = if (query.isNotBlank()) "尝试更换关键词搜索" else "点击右上角同步按钮从教务系统获取成绩",
                    icon = { MochiLucideIcon("graduation-cap", size = 36.dp) },
                    action = if (query.isBlank()) {
                        {
                            MochiButton(
                                onClick = { ui.sendAction("sync", "grades") },
                                style = MochiButtonStyle.Tonal,
                            ) {
                                Text("同步成绩")
                            }
                        }
                    } else null,
                )
            }
        } else {
            mochiListSection(
                key = "grades-list",
                header = "课程成绩",
            ) {
                rows(
                    items = filtered,
                    key = { "${it.courseId}-${it.course}-${it.credits}" },
                ) { grade ->
                    val creditStr = String.format(Locale.US, "%.1f 学分", grade.credits)
                    val meta = listOf(
                        grade.category,
                        creditStr,
                        grade.rank.takeIf { it.isNotBlank() }?.let { "排名 $it" } ?: "",
                        grade.score?.let { "得分 ${grade.scoreText}" } ?: "",
                    ).filter { it.isNotBlank() }.joinToString("  ")

                    MochiListRow(
                        title = grade.course.ifEmpty { "课程" },
                        subtitle = meta,
                        value = grade.pointText,
                        leading = {
                            MochiAvatar(
                                initials = grade.course.take(1).ifEmpty { "课" },
                                size = 34.dp,
                            )
                        },
                        chevron = true,
                        onClick = { selectedGrade = grade },
                    )
                }
            }
        }
    }

    val active = selectedGrade
    val current = rememberRetained(active)
    MochiDialog(
        visible = active != null,
        onDismissRequest = { selectedGrade = null },
        title = current?.course.orEmpty(),
        message = current?.let { g ->
            buildList {
                add("绩点：${g.pointText}    成绩：${g.scoreText}    学分：${String.format(Locale.US, "%.1f", g.credits)}")
                if (g.rank.isNotBlank()) add("教学班排名：${g.rank}")
                if (g.publishedAt.isNotBlank()) add("出分时间：${g.publishedAt}")
                if (g.detail.isNotBlank()) add(g.detail)
            }.joinToString("\n")
        },
        actions = persistentListOf(
            MochiDialogAction("关闭", MochiDialogActionRole.Primary),
        ),
        dismissOnOutsideTap = true,
    )
}
