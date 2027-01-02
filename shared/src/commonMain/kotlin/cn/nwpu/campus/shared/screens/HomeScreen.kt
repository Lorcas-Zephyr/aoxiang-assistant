package cn.nwpu.campus.shared.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.CampusTabId
import cn.nwpu.campus.shared.currentLocalDate
import cn.nwpu.campus.shared.ui.MochiKmpBarIconButton
import cn.nwpu.campus.shared.ui.MochiKmpButton
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpPullRefreshBox
import cn.nwpu.campus.shared.ui.MochiKmpRow
import cn.nwpu.campus.shared.ui.MochiKmpScreenScaffold
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpStat
import cn.nwpu.campus.shared.ui.MochiKmpSyncIcon
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.mochiOverscroll
import cn.nwpu.campus.shared.ui.parseHexColorKmp
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    ui: CampusAppController,
    onOpenTab: (CampusTabId) -> Unit,
    onOpenBus: () -> Unit,
) {
    val snapshot = ui.snapshot
    val today = remember { currentLocalDate() }
    val weekdayName = remember(today) {
        val names = arrayOf("", "一", "二", "三", "四", "五", "六", "日")
        "星期${names[today.dayOfWeek()]}"
    }
    val dateSubtitle = remember(today, weekdayName) {
        "${today.month}月${today.day}日 $weekdayName"
    }
    val semester = snapshot.currentSemesterByDate(today) ?: snapshot.activeSemester
    val entries = remember(snapshot, today, semester) {
        CampusSharedFormatters.entriesForDate(snapshot, today, semester)
    }
    val courseSectionCount = remember(entries) {
        entries.filter { it.kind == "课程" }.sumOf { (it.lastSection - it.firstSection + 1).coerceAtLeast(1) }
    }
    val weekLabel = remember(today, semester) {
        CampusSharedFormatters.semesterWeekLabel(today, semester)
    }
    val nextExamLabel = remember(snapshot.exams, today) {
        val todayKey = today.toIsoString()
        val next = snapshot.exams
            .filter { it.date.isNotEmpty() && it.date >= todayKey }
            .minByOrNull { it.date }
        when {
            next == null -> "近期暂无考试"
            next.date == todayKey -> "今日有考试"
            else -> {
                val parsed = cn.nwpu.campus.shared.CampusDate.parseOrNull(next.date)
                if (parsed != null) "${parsed.month}月${parsed.day}日考试" else "近期有考试"
            }
        }
    }
    val activeBookings = remember(snapshot.busSnapshot.reservations, today) {
        val todayKey = today.toIsoString()
        snapshot.busSnapshot.reservations
            .filter { it.date.isEmpty() || it.date >= todayKey }
            .filter { !Regex("取消|拒绝|失效|驳回").containsMatchIn(it.status) }
            .sortedBy { "${it.date} ${it.departTime}" }
    }
    val nextTrip = activeBookings.firstOrNull()
    val c = MochiKmpTheme.colors

    MochiKmpScreenScaffold(
        topBar = {
            MochiKmpTopBar(
                title = "翱翔助手",
                subtitle = dateSubtitle,
                actions = {
                    MochiKmpBarIconButton(onClick = { ui.sendAction("sync", "all") }) {
                        MochiKmpSyncIcon(
                            spinning = ui.syncStatus.isNotEmpty(),
                            tint = c.onSurface,
                            size = 18.dp,
                            contentDescription = "同步全部数据",
                        )
                    }
                },
            )
        },
    ) { topBarPadding ->
        MochiKmpPullRefreshBox(
            onRefresh = {
                ui.sendAction("sync", "all")
                delay(500)
            },
            indicatorTopPadding = topBarPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topBarPadding + 8.dp, bottom = 122.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
            item(key = "home-hero") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = semester?.name?.takeIf { it.isNotBlank() } ?: "本学期",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.primary,
                        )
                        Text(
                            text = weekLabel,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.onSurface,
                        )
                        Text(
                            text = "今日 $courseSectionCount 节课，$nextExamLabel",
                            fontSize = 14.sp,
                            color = c.onSurfaceVariant,
                        )
                    }
                    MochiKmpButton(
                        text = "课表",
                        onClick = { onOpenTab(CampusTabId.Schedule) },
                    )
                }
            }

            item(key = "home-stats") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MochiKmpStat(
                        value = snapshot.gpaText,
                        label = "平均绩点",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab(CampusTabId.Grades) },
                    )
                    MochiKmpStat(
                        value = snapshot.weightedText,
                        label = "加权成绩",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab(CampusTabId.Grades) },
                    )
                    MochiKmpStat(
                        value = snapshot.creditsText,
                        label = "已修学分",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab(CampusTabId.Grades) },
                    )
                }
            }

            item(key = "home-agenda") {
                MochiKmpSection(
                    header = "今日安排",
                    footer = if (snapshot.prefs.mattersEnabled && snapshot.pendingTodoCount > 0) {
                        "当前有 ${snapshot.pendingTodoCount} 项待办事项"
                    } else null,
                ) {
                    if (entries.isEmpty()) {
                        MochiKmpRow(
                            title = "今天暂无课程或日程",
                            chevron = true,
                            showDivider = snapshot.prefs.mattersEnabled,
                            onClick = { onOpenTab(CampusTabId.Schedule) },
                        )
                    } else {
                        entries.forEachIndexed { idx, entry ->
                            val accentColor = parseHexColorKmp(entry.colorHex, c.primary)
                            val detailLine = listOf(entry.location, entry.teacher, entry.seat, entry.note)
                                .filter { it.isNotBlank() }
                                .joinToString("  ")
                            MochiKmpRow(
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
                                            .clip(RoundedCornerShape(50))
                                            .background(accentColor),
                                    )
                                },
                                chevron = true,
                                showDivider = idx < entries.lastIndex || snapshot.prefs.mattersEnabled,
                                onClick = {
                                    onOpenTab(if (entry.kind == "日程") CampusTabId.Matters else CampusTabId.Schedule)
                                },
                            )
                        }
                    }
                    if (snapshot.prefs.mattersEnabled) {
                        MochiKmpRow(
                            title = "查看全部事项",
                            value = if (snapshot.pendingTodoCount > 0) "${snapshot.pendingTodoCount} 待办" else null,
                            chevron = true,
                            onClick = { onOpenTab(CampusTabId.Matters) },
                        )
                    }
                }
            }

            item(key = "home-services") {
                MochiKmpSection(
                    header = "校园服务",
                    footer = nextTrip?.let { "下一班预约校车：${it.departTime} ${it.routeName}" },
                ) {
                    MochiKmpRow(
                        title = "宿舍电量",
                        subtitle = if (snapshot.electricityUpdatedAt > 0L) {
                            "更新于 ${CampusSharedFormatters.formatSyncTime(snapshot.electricityUpdatedAt, today)}"
                        } else "轻触同步宿舍电量",
                        value = snapshot.electricityBalance?.let { "$it 度" } ?: "—",
                        leading = { MochiKmpIcon("zap", tint = c.primary) },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("sync", "electricity") },
                    )
                    MochiKmpRow(
                        title = "校园网费",
                        subtitle = if (snapshot.networkFeeUpdatedAt > 0L) {
                            "更新于 ${CampusSharedFormatters.formatSyncTime(snapshot.networkFeeUpdatedAt, today)}"
                        } else "轻触查询网费余额",
                        value = snapshot.networkFeeBalance?.let { "$it 元" } ?: "—",
                        leading = { MochiKmpIcon("wifi", tint = c.primary) },
                        chevron = true,
                        showDivider = true,
                        onClick = { ui.sendAction("sync", "networkFee") },
                    )
                    MochiKmpRow(
                        title = "校车出行",
                        subtitle = nextTrip?.let { "${it.departTime} ${it.routeName}" } ?: "查看班次与我的预约",
                        value = "${activeBookings.size} 预约",
                        leading = { MochiKmpIcon("bus", tint = c.primary) },
                        chevron = true,
                        onClick = onOpenBus,
                    )
                }
            }

            item { Spacer(Modifier.height(4.dp)) }
            }
        }
    }
}
