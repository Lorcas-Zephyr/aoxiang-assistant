package cn.nwpu.campus.shared.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.GradeModel
import cn.nwpu.campus.shared.formatDecimal
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.MochiKmpBarIconButton
import cn.nwpu.campus.shared.ui.MochiKmpButton
import cn.nwpu.campus.shared.ui.MochiKmpChip
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpDivider
import cn.nwpu.campus.shared.ui.MochiKmpEmptyState
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpPullRefreshBox
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpStat
import cn.nwpu.campus.shared.ui.MochiKmpSyncIcon
import cn.nwpu.campus.shared.ui.MochiKmpTextField
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.mochiOverscroll
import kotlinx.coroutines.delay

private enum class GradeSortMode(val label: String) {
    Date("出分时间"),
    Name("课程名"),
    Score("成绩"),
    Credit("学分"),
}

private enum class GradeIndicatorTier {
    Muted,
    Red,
    Yellow,
    Green,
    Rainbow,
}

private val GRADE_RAINBOW_COLORS = listOf(
    Color(0xFFFF4D6D),
    Color(0xFFFFB703),
    Color(0xFF2EC4B6),
    Color(0xFF3A86FF),
    Color(0xFF9B5DE5),
    Color(0xFFFF4D6D),
)

private val PASS_FAIL_NP_DETAIL = Regex("""(?:^|[\s:：,，;；])(NP|N/P|不通过|不合格|未通过)(?=$|[\s,，;；])""", RegexOption.IGNORE_CASE)
private val PASS_FAIL_P_DETAIL = Regex("""(?:^|[\s:：,，;；])(P|通过|合格)(?=$|[\s,，;；])""", RegexOption.IGNORE_CASE)

private fun detectPassFail(grade: GradeModel): String? {
    val raw = grade.gradeText.trim().uppercase()
    if (raw.isNotEmpty()) {
        if (raw == "NP" || raw == "N/P" || raw == "NO PASS" || raw == "FAIL"
            || raw == "不通过" || raw == "不合格" || raw == "未通过"
        ) return "NP"
        if (raw == "P" || raw == "PASS" || raw == "通过" || raw == "合格") return "P"
    }
    if (grade.score == null && grade.point == null && grade.detail.isNotBlank()) {
        if (PASS_FAIL_NP_DETAIL.containsMatchIn(grade.detail)) return "NP"
        if (PASS_FAIL_P_DETAIL.containsMatchIn(grade.detail)) return "P"
    }
    return null
}

private fun resolveIndicatorTier(grade: GradeModel, disabled: Boolean): GradeIndicatorTier {
    if (disabled) return GradeIndicatorTier.Muted
    val passFail = detectPassFail(grade)
    if (passFail == "P") return GradeIndicatorTier.Green
    if (passFail == "NP") return GradeIndicatorTier.Red

    val score = grade.score
    if (score != null && score.isFinite()) {
        return when {
            score >= 95.0 -> GradeIndicatorTier.Rainbow
            score < 60.0 -> GradeIndicatorTier.Red
            score < 80.0 -> GradeIndicatorTier.Yellow
            else -> GradeIndicatorTier.Green
        }
    }

    val point = grade.point
    if (point != null && point.isFinite()) {
        val eps = 1e-6
        return when {
            point >= 4.0 - eps -> GradeIndicatorTier.Rainbow
            point >= 3.3 - eps -> GradeIndicatorTier.Green
            point >= 1.3 - eps -> GradeIndicatorTier.Yellow
            else -> GradeIndicatorTier.Red
        }
    }

    return GradeIndicatorTier.Muted
}

private fun scoreSortWeight(grade: GradeModel): Double {
    val score = grade.score
    if (score != null && score.isFinite()) return score
    val point = grade.point
    if (point != null && point.isFinite()) return point * 24.0
    return when (detectPassFail(grade)) {
        "P" -> 60.0
        "NP" -> 0.0
        else -> -1.0
    }
}

@Composable
fun GradesScreen(ui: CampusAppController) {
    val snapshot = ui.snapshot
    var query by rememberSaveable { mutableStateOf("") }
    var sortModeName by rememberSaveable { mutableStateOf(GradeSortMode.Date.name) }
    val sortMode = GradeSortMode.entries.firstOrNull { it.name == sortModeName } ?: GradeSortMode.Date
    var selectedGrade by remember { mutableStateOf<GradeModel?>(null) }

    val filtered = remember(snapshot.grades, query, sortMode) {
        val q = query.trim().lowercase()
        val base = snapshot.grades.filter { q.isEmpty() || it.course.lowercase().contains(q) }
        when (sortMode) {
            GradeSortMode.Score -> base.sortedByDescending { scoreSortWeight(it) }
            GradeSortMode.Credit -> base.sortedByDescending { it.credits }
            GradeSortMode.Name -> base.sortedBy { it.course }
            GradeSortMode.Date -> CampusSharedFormatters.newestGradesFirst(base)
        }
    }

    val indicatorDisabled = snapshot.prefs.gradeIndicatorDisabled
    val showDetail = snapshot.prefs.gradeShowDetail
    val hasTopTier = remember(filtered, indicatorDisabled) {
        !indicatorDisabled && filtered.any { resolveIndicatorTier(it, false) == GradeIndicatorTier.Rainbow }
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
    val c = MochiKmpTheme.colors

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            MochiKmpTopBar(
                title = "成绩",
                actions = {
                    MochiKmpBarIconButton(onClick = { ui.sendAction("sync", "grades") }) {
                        MochiKmpSyncIcon(
                            spinning = ui.syncStatus.isNotEmpty(),
                            tint = c.onSurface,
                            size = 18.dp,
                            contentDescription = "更新成绩",
                        )
                    }
                },
            )

            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                MochiKmpTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索课程",
                    leading = { MochiKmpIcon("search", size = 16.dp, tint = c.onSurfaceVariant) },
                    trailing = if (query.isNotEmpty()) {
                        {
                            MochiKmpIcon(
                                "x",
                                size = 16.dp,
                                tint = c.onSurfaceVariant,
                                modifier = Modifier.clickable { query = "" },
                            )
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            MochiKmpPullRefreshBox(
                onRefresh = {
                    ui.sendAction("sync", "grades")
                    delay(500)
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().mochiOverscroll(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 122.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "grades-summary") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            MochiKmpStat(value = snapshot.gpaText, label = "累计平均绩点", large = true)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MochiKmpStat(value = snapshot.weightedText, label = "加权平均", modifier = Modifier.weight(1f))
                                MochiKmpStat(value = snapshot.creditsText, label = "已修学分", modifier = Modifier.weight(1f))
                                MochiKmpStat(
                                    value = snapshot.grades.size.toString(),
                                    label = "已修课程",
                                    unit = "门",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    item(key = "grades-sort") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GradeSortMode.entries) { mode ->
                                MochiKmpChip(
                                    label = mode.label,
                                    selected = sortMode == mode,
                                    onClick = { sortModeName = mode.name },
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "grades-empty") {
                            MochiKmpEmptyState(
                                title = if (query.isNotBlank()) "未找到匹配课程" else "暂无成绩",
                                message = if (query.isNotBlank()) "尝试更换关键词搜索" else "点击右上角同步按钮从教务系统获取成绩",
                                iconName = "graduation-cap",
                                action = if (query.isBlank()) {
                                    { MochiKmpButton(text = "同步成绩", onClick = { ui.sendAction("sync", "grades") }) }
                                } else null,
                            )
                        }
                    } else {
                        item(key = "grades-list") {
                            val showScoreRight = snapshot.prefs.gradeRightDisplay == "score"
                            val rightTextColor = if (c.isDark) Color.White else c.onSurface
                            MochiKmpSection(header = "课程成绩") {
                                filtered.forEachIndexed { idx, grade ->
                                    val passFail = detectPassFail(grade)
                                    val tier = resolveIndicatorTier(grade, indicatorDisabled)
                                    val creditStr = "${formatDecimal(grade.credits, 1)} 学分"
                                    val secondaryMetric = when {
                                        passFail != null -> ""
                                        showScoreRight -> grade.pointText.takeIf { it.isNotBlank() && it != "--" }?.let { "绩点 $it" } ?: ""
                                        grade.score != null -> "得分 ${grade.scoreText}"
                                        grade.gradeText.isNotBlank() -> grade.gradeText
                                        else -> ""
                                    }
                                    val meta = listOf(
                                        grade.category,
                                        creditStr,
                                        grade.rank.takeIf { it.isNotBlank() }?.let { "排名 $it" } ?: "",
                                        secondaryMetric,
                                    ).filter { it.isNotBlank() }.joinToString("  ")
                                    val rightText = when {
                                        passFail != null -> passFail
                                        showScoreRight -> grade.score?.let { grade.scoreText }
                                            ?: grade.gradeText.ifBlank { grade.pointText.ifBlank { "--" } }
                                        else -> grade.point?.let { grade.pointText }
                                            ?: grade.gradeText.ifBlank { grade.scoreText.ifBlank { "--" } }
                                    }
                                    val detailLine = if (showDetail) grade.detail.trim() else ""

                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (!showDetail) {
                                                        Modifier.clickable { selectedGrade = grade }
                                                    } else Modifier
                                                )
                                                .padding(horizontal = 16.dp, vertical = 13.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            GradeScoreIndicatorBar(
                                                tier = tier,
                                                isDark = c.isDark,
                                                mutedColor = c.outlineVariant,
                                                rainbowPhase = rainbowPhase,
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    text = grade.course.ifEmpty { "课程" },
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = c.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (meta.isNotBlank()) {
                                                    Text(
                                                        text = meta,
                                                        fontSize = 12.sp,
                                                        color = c.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                if (detailLine.isNotBlank()) {
                                                    Text(
                                                        text = detailLine,
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.sp,
                                                        color = c.onSurfaceVariant.copy(alpha = 0.85f),
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier.widthIn(min = 44.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = rightText,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = rightTextColor,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        if (idx < filtered.lastIndex) {
                                            MochiKmpDivider(startIndent = 32.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val active = if (showDetail) null else selectedGrade
        val current = rememberRetainedValue(active)
        MochiKmpDialog(
            visible = active != null,
            onDismissRequest = { selectedGrade = null },
            title = current?.course.orEmpty(),
            message = current?.let { g ->
                val pf = detectPassFail(g)
                buildList {
                    if (pf != null) {
                        add("成绩：$pf    学分：${formatDecimal(g.credits, 1)}")
                    } else {
                        val scoreDisplay = g.score?.let { g.scoreText } ?: g.gradeText.ifBlank { "--" }
                        add("绩点：${g.pointText}    成绩：$scoreDisplay    学分：${formatDecimal(g.credits, 1)}")
                    }
                    if (g.rank.isNotBlank()) add("教学班排名：${g.rank}")
                    if (g.publishedAt.isNotBlank()) add("出分时间：${g.publishedAt}")
                    if (g.detail.isNotBlank()) add(g.detail)
                }.joinToString("\n")
            },
            buttons = listOf(MochiKmpDialogButton("关闭", primary = true) { selectedGrade = null }),
            dismissOnOutsideTap = true,
        )
    }
}

@Composable
private fun GradeScoreIndicatorBar(
    tier: GradeIndicatorTier,
    isDark: Boolean,
    mutedColor: Color,
    rainbowPhase: State<Float>,
) {
    val barModifier = Modifier.width(4.dp).height(30.dp)
    val capsule = RoundedCornerShape(50)

    if (tier == GradeIndicatorTier.Muted) {
        Box(modifier = barModifier.clip(capsule).background(mutedColor))
        return
    }

    if (tier == GradeIndicatorTier.Rainbow) {
        Box(
            modifier = barModifier
                .clip(capsule)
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

    val tierColor = when (tier) {
        GradeIndicatorTier.Red -> if (isDark) Color(0xFFEF5350) else Color(0xFFE53935)
        GradeIndicatorTier.Yellow -> if (isDark) Color(0xFFFBBF24) else Color(0xFFF59E0B)
        GradeIndicatorTier.Green -> if (isDark) Color(0xFF34D399) else Color(0xFF22A06B)
        else -> mutedColor
    }
    Box(modifier = barModifier.clip(capsule).background(tierColor))
}
