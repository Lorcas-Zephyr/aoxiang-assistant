package cn.nwpu.campus

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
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
import ui.feice.mochi.shape.MochiCapsule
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

    val indicatorDisabled = snapshot.prefs.gradeIndicatorDisabled
    val hasTopTier = remember(filtered, indicatorDisabled) {
        !indicatorDisabled && filtered.any { (it.score ?: Double.NaN) >= 95.0 }
    }
    val rainbowPhase: State<Float> = if (hasTopTier) {
        val transition = rememberInfiniteTransition(label = "gradeRainbow")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "gradeRainbowPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val cs = MochiTheme.colorScheme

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
                            GradeScoreIndicatorBar(
                                score = grade.score,
                                disabled = indicatorDisabled,
                                isDark = cs.isDark,
                                mutedColor = cs.outlineVariant,
                                rainbowPhase = rainbowPhase,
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

private val GRADE_RAINBOW_COLORS = listOf(
    Color(0xFFFF4D6D),
    Color(0xFFFFB703),
    Color(0xFF2EC4B6),
    Color(0xFF3A86FF),
    Color(0xFF9B5DE5),
    Color(0xFFFF4D6D),
)

@Composable
private fun GradeScoreIndicatorBar(
    score: Double?,
    disabled: Boolean,
    isDark: Boolean,
    mutedColor: Color,
    rainbowPhase: State<Float>,
) {
    val barModifier = Modifier
        .width(4.dp)
        .height(28.dp)

    if (disabled || score == null || !score.isFinite()) {
        Box(modifier = barModifier.background(mutedColor, MochiCapsule))
        return
    }

    if (score >= 95.0) {
        Box(
            modifier = barModifier
                .clip(MochiCapsule)
                .drawBehind {
                    val vx = size.width * 3f
                    val vy = size.height * 0.95f
                    val p = rainbowPhase.value
                    val ox = vx * p
                    val oy = vy * p
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = GRADE_RAINBOW_COLORS,
                            start = Offset(ox - vx, oy - vy),
                            end = Offset(ox, oy),
                            tileMode = TileMode.Repeated,
                        ),
                    )
                },
        )
        return
    }

    val tierColor = when {
        score < 60.0 -> if (isDark) Color(0xFFEF5350) else Color(0xFFE53935)
        score < 80.0 -> if (isDark) Color(0xFFFBBF24) else Color(0xFFF59E0B)
        else -> if (isDark) Color(0xFF34D399) else Color(0xFF22A06B)
    }
    Box(modifier = barModifier.background(tierColor, MochiCapsule))
}
