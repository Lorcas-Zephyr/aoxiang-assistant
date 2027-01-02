package cn.nwpu.campus.shared.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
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
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.currentLocalDate
import cn.nwpu.campus.shared.ui.MochiKmpBackButton
import cn.nwpu.campus.shared.ui.MochiKmpBarIconButton
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpDropdownButton
import cn.nwpu.campus.shared.ui.MochiKmpPullRefreshBox
import cn.nwpu.campus.shared.ui.MochiKmpRow
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpSectionCrossfade
import cn.nwpu.campus.shared.ui.MochiKmpSegmentedControl
import cn.nwpu.campus.shared.ui.MochiKmpSyncIcon
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpScreenScaffold
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.mochiOverscroll
import kotlinx.coroutines.delay

@Composable
fun BusScreen(
    ui: CampusAppController,
    onBack: () -> Unit,
) {
    val bus = ui.snapshot.busSnapshot
    var dayIndex by rememberSaveable { mutableIntStateOf(0) }
    var routeIndex by rememberSaveable { mutableIntStateOf(0) }
    var detailTitle by remember { mutableStateOf("") }
    var detailMessage by remember { mutableStateOf("") }
    var showDetail by remember { mutableStateOf(false) }

    val targetDate = remember(dayIndex) { currentLocalDate().plusDays(dayIndex).toIsoString() }
    val routesWithAll = remember(bus.routes) { listOf(null) + bus.routes }
    val safeRouteIdx = routeIndex.coerceIn(0, (routesWithAll.size - 1).coerceAtLeast(0))
    val routeLabels = remember(routesWithAll) { routesWithAll.map { it?.name ?: "全部线路" } }
    val bookings = remember(bus.reservations) {
        bus.reservations.sortedByDescending { "${it.date} ${it.departTime}" }
    }
    val trips = remember(bus.trips, targetDate, safeRouteIdx, routesWithAll) {
        val selectedRouteId = routesWithAll.getOrNull(safeRouteIdx)?.objId
        bus.trips
            .filter { it.date == targetDate && (selectedRouteId == null || it.routeId == selectedRouteId) }
            .sortedBy { it.departTime }
    }
    val c = MochiKmpTheme.colors

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        MochiKmpScreenScaffold(
            topBar = {
                MochiKmpTopBar(
                    title = "校车",
                    navigationIcon = { MochiKmpBackButton(onClick = onBack) },
                    actions = {
                        MochiKmpBarIconButton(onClick = { ui.sendAction("sync", "bus") }) {
                            MochiKmpSyncIcon(
                                spinning = ui.syncStatus.isNotEmpty(),
                                tint = c.onSurface,
                                size = 18.dp,
                                contentDescription = "更新校车信息",
                            )
                        }
                    },
                )
            },
        ) { topBarPadding ->
            MochiKmpPullRefreshBox(
                onRefresh = {
                    ui.sendAction("sync", "bus")
                    delay(500)
                },
                indicatorTopPadding = topBarPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().mochiOverscroll(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topBarPadding + 8.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                item(key = "bus-bookings") {
                    MochiKmpSection(header = "我的预约") {
                        if (bookings.isEmpty()) {
                            MochiKmpRow(title = "暂无预约记录")
                        } else {
                            bookings.forEachIndexed { idx, row ->
                                MochiKmpRow(
                                    title = row.routeName.ifEmpty { row.summary.ifEmpty { "校车预约" } },
                                    subtitle = "${row.date} ${row.departTime}".trim(),
                                    value = row.status.ifEmpty { null },
                                    chevron = true,
                                    showDivider = idx < bookings.lastIndex,
                                    onClick = {
                                        detailTitle = row.routeName.ifEmpty { "校车预约" }
                                        detailMessage = buildList {
                                            if (row.status.isNotBlank()) add("状态：${row.status}")
                                            if (row.date.isNotBlank()) add("乘车日期：${row.date}")
                                            if (row.departTime.isNotBlank()) add("发车时间：${row.departTime}")
                                            if (row.orderNo.isNotBlank()) add("预约单号：${row.orderNo}")
                                            if (row.reviewer.isNotBlank()) add("审核人：${row.reviewer}")
                                            if (row.fee.isNotBlank()) add("费用：${row.fee}")
                                            if (row.driverPhone.isNotBlank()) add("司机电话：${row.driverPhone}")
                                        }.joinToString("\n")
                                        showDetail = true
                                    },
                                )
                            }
                        }
                    }
                }

                item(key = "bus-filters") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MochiKmpSegmentedControl(
                            items = listOf("今天", "明天"),
                            selectedIndex = dayIndex,
                            onSelect = { dayIndex = it },
                            modifier = Modifier.weight(1f),
                        )
                        MochiKmpDropdownButton(
                            options = routeLabels,
                            selectedIndex = safeRouteIdx,
                            onSelect = { routeIndex = it },
                            fallbackLabel = "全部线路",
                        )
                    }
                }

                item(key = "bus-trips") {
                    MochiKmpSectionCrossfade(targetIndex = dayIndex) {
                        MochiKmpSection(header = "班次时刻") {
                            if (trips.isEmpty()) {
                                MochiKmpRow(title = "暂无班次数据")
                            } else {
                                trips.forEachIndexed { idx, trip ->
                                    val statusLine = listOf(if (trip.open) "可预约" else "未开放", trip.hint)
                                        .filter { it.isNotBlank() }
                                        .joinToString("  ")
                                    MochiKmpRow(
                                        title = "${trip.departTime}  ${trip.routeName}",
                                        subtitle = statusLine,
                                        value = if (trip.remaining >= 0) "余 ${trip.remaining} 座" else "—",
                                        chevron = true,
                                        showDivider = idx < trips.lastIndex,
                                        onClick = {
                                            detailTitle = trip.routeName.ifEmpty { "班次详情" }
                                            detailMessage = buildList {
                                                add("发车：${trip.date} ${trip.departTime}")
                                                add("状态：${if (trip.open) "可预约" else "未开放"}")
                                                if (trip.capacity > 0) add("总座位：${trip.capacity}  已预约：${trip.booked}")
                                                if (trip.deadline.isNotBlank()) add("预约截止：${trip.deadline}")
                                                if (trip.hint.isNotBlank()) add("说明：${trip.hint}")
                                                if (trip.note.isNotBlank()) add("备注：${trip.note}")
                                            }.joinToString("\n")
                                            showDetail = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (bus.routes.isNotEmpty()) {
                    item(key = "bus-routes") {
                        MochiKmpSection(header = "运营线路") {
                            bus.routes.forEachIndexed { idx, r ->
                                MochiKmpRow(
                                    title = r.name,
                                    subtitle = r.stationText().takeIf { it.isNotBlank() },
                                    chevron = true,
                                    showDivider = idx < bus.routes.lastIndex,
                                    onClick = {
                                        detailTitle = r.name
                                        detailMessage = buildList {
                                            if (r.startStation.isNotBlank()) add("起点：${r.startStation}")
                                            if (r.endStation.isNotBlank()) add("终点：${r.endStation}")
                                            if (r.studentCharge.isNotBlank()) add("学生票：${r.studentCharge}")
                                            if (r.staffCharge.isNotBlank()) add("教职工票：${r.staffCharge}")
                                        }.joinToString("\n")
                                        showDetail = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        MochiKmpDialog(
            visible = showDetail,
            onDismissRequest = { showDetail = false },
            title = detailTitle,
            message = detailMessage,
            buttons = listOf(MochiKmpDialogButton("关闭", primary = true) { showDetail = false }),
            dismissOnOutsideTap = true,
        )
    }
}
