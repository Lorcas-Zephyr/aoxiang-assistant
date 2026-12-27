package cn.nwpu.campus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiStat
import ui.feice.mochi.basic.MochiStatRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.prominent
import java.time.LocalDate

@Composable
fun HomeScreen(
    ui: CampusUiController,
    onOpenTab: (CampusTab) -> Unit,
    onOpenBus: () -> Unit,
) {
    val snapshot = ui.snapshot
    val today = remember { LocalDate.now() }
    val weekdayName = remember(today) {
        val names = arrayOf("", "一", "二", "三", "四", "五", "六", "日")
        "星期${names[today.dayOfWeek.value]}"
    }
    val dateSubtitle = remember(today, weekdayName) {
        "${today.monthValue}月${today.dayOfMonth}日 $weekdayName"
    }
    val semester = snapshot.activeSemester
    val entries = remember(snapshot, today, semester) {
        CampusFormatters.entriesForDate(snapshot, today, semester)
    }
    val courseSectionCount = remember(entries) {
        entries.filter { it.kind == "课程" }.sumOf { (it.lastSection - it.firstSection + 1).coerceAtLeast(1) }
    }
    val weekLabel = remember(today, semester) {
        CampusFormatters.semesterWeekLabel(today, semester)
    }
    val nextExamLabel = remember(snapshot.exams, today) {
        val todayKey = today.toString()
        val next = snapshot.exams
            .filter { !it.date.isNullOrEmpty() && it.date >= todayKey }
            .minByOrNull { it.date }
        when {
            next == null -> "近期暂无考试"
            next.date == todayKey -> "今日有考试"
            else -> {
                val parsed = runCatching { LocalDate.parse(next.date) }.getOrNull()
                if (parsed != null) "${parsed.monthValue}月${parsed.dayOfMonth}日考试" else "近期有考试"
            }
        }
    }
    val activeBookings = remember(snapshot.busSnapshot.reservations, today) {
        val todayKey = today.toString()
        snapshot.busSnapshot.reservations
            .filter { it.date.isNullOrEmpty() || it.date >= todayKey }
            .filter { !Regex("取消|拒绝|失效|驳回").containsMatchIn(it.status.orEmpty()) }
            .sortedBy { "${it.date} ${it.departTime}" }
    }
    val nextTrip = activeBookings.firstOrNull()
    val cs = MochiTheme.colorScheme

    MochiLazyCompactTitleScaffold(
        title = "翱翔助手",
        subtitle = dateSubtitle,
        actions = {
            MochiBarIconButton(
                onClick = { ui.sendAction("sync", "all") },
                modifier = Modifier.semantics { contentDescription = "同步全部数据" },
                navId = "home.sync",
                contentKey = "sync",
            ) {
                MochiLucideIcon("refresh-cw")
            }
        },
        onRefresh = {
            ui.sendAction("sync", "all")
            delay(500)
        },
    ) {
        // Focal Hero Stage directly on canvas (no boxed card)
        item(key = "home-hero") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = semester?.name?.takeIf { it.isNotBlank() } ?: "本学期",
                        style = MochiTheme.textStyles.footnote,
                        color = cs.primary,
                    )
                    Text(
                        text = weekLabel,
                        style = MochiTheme.textStyles.displaySmall.prominent(),
                        color = cs.onSurface,
                    )
                    Text(
                        text = "今日 $courseSectionCount 节课，$nextExamLabel",
                        style = MochiTheme.textStyles.subhead,
                        color = cs.onSurfaceVariant,
                    )
                }
                MochiButton(
                    onClick = { onOpenTab(CampusTab.Schedule) },
                    style = MochiButtonStyle.Tonal,
                ) {
                    Text("课表")
                }
            }
        }

        // Academic Stat Row directly on canvas with rolling digit transitions
        item(key = "home-stats") {
            MochiStatRow {
                MochiStat(
                    value = snapshot.gpaText,
                    label = "平均绩点",
                    onClick = { onOpenTab(CampusTab.Grades) },
                )
                MochiStat(
                    value = snapshot.weightedText,
                    label = "加权成绩",
                    onClick = { onOpenTab(CampusTab.Grades) },
                )
                MochiStat(
                    value = snapshot.creditsText,
                    label = "已修学分",
                    onClick = { onOpenTab(CampusTab.Grades) },
                )
            }
        }

        // Today's Agenda Section
        item(key = "home-agenda") {
            MochiListSection(
                header = "今日安排",
                footer = if (snapshot.prefs.mattersEnabled && snapshot.pendingTodoCount > 0) {
                    "当前有 ${snapshot.pendingTodoCount} 项待办事项"
                } else {
                    null
                },
            ) {
                if (entries.isEmpty()) {
                    MochiListRow(
                        title = "今天暂无课程或日程",
                        chevron = true,
                        onClick = { onOpenTab(CampusTab.Schedule) },
                    )
                } else {
                    entries.forEach { entry ->
                        val accentColor = parseHexColor(entry.colorHex, cs.primary)
                        val detailLine = listOf(entry.location, entry.teacher, entry.seat, entry.note)
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        MochiListRow(
                            title = entry.name,
                            subtitle = detailLine.ifEmpty { entry.kind },
                            value = listOf(entry.startTime, entry.endTime)
                                .filter { it.isNotBlank() }
                                .joinToString("–"),
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(28.dp)
                                        .background(accentColor, MochiCapsule),
                                )
                            },
                            chevron = true,
                            onClick = {
                                onOpenTab(if (entry.kind == "日程") CampusTab.Matters else CampusTab.Schedule)
                            },
                        )
                    }
                }
                if (snapshot.prefs.mattersEnabled) {
                    MochiListRow(
                        title = "查看全部事项",
                        value = if (snapshot.pendingTodoCount > 0) "${snapshot.pendingTodoCount} 待办" else null,
                        chevron = true,
                        onClick = { onOpenTab(CampusTab.Matters) },
                    )
                }
            }
        }

        // Campus Services Section
        item(key = "home-services") {
            MochiListSection(
                header = "校园服务",
                footer = nextTrip?.let { "下一班预约校车：${it.departTime} ${it.routeName}" },
            ) {
                MochiListRow(
                    title = "宿舍电量",
                    subtitle = if (snapshot.electricityUpdatedAt > 0L) {
                        "更新于 ${CampusFormatters.formatSyncTime(snapshot.electricityUpdatedAt)}"
                    } else {
                        "轻触同步宿舍电量"
                    },
                    value = snapshot.electricityBalance?.let { "$it 度" } ?: "—",
                    leading = { MochiLucideIcon("zap") },
                    chevron = true,
                    onClick = { ui.sendAction("sync", "electricity") },
                )
                MochiListRow(
                    title = "校园网费",
                    subtitle = if (snapshot.networkFeeUpdatedAt > 0L) {
                        "更新于 ${CampusFormatters.formatSyncTime(snapshot.networkFeeUpdatedAt)}"
                    } else {
                        "轻触查询网费余额"
                    },
                    value = snapshot.networkFeeBalance?.let { "$it 元" } ?: "—",
                    leading = { MochiLucideIcon("wifi") },
                    chevron = true,
                    onClick = { ui.sendAction("sync", "networkFee") },
                )
                MochiListRow(
                    title = "校车出行",
                    subtitle = nextTrip?.let { "${it.departTime} ${it.routeName}" } ?: "查看班次与我的预约",
                    value = "${activeBookings.size} 预约",
                    leading = { MochiLucideIcon("bus") },
                    chevron = true,
                    onClick = onOpenBus,
                )
            }
        }
    }
}
