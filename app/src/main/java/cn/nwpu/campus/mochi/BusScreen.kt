package cn.nwpu.campus

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import java.time.LocalDate

@Composable
fun BusScreen(
    ui: CampusUiController,
    onBack: () -> Unit,
) {
    val bus = ui.snapshot.busSnapshot
    var dayIndex by rememberSaveable { mutableIntStateOf(0) }
    var routeIndex by rememberSaveable { mutableIntStateOf(0) }
    var routeDropdownOpen by remember { mutableStateOf(false) }
    var detailTitle by remember { mutableStateOf("") }
    var detailMessage by remember { mutableStateOf("") }
    var showDetail by remember { mutableStateOf(false) }

    val targetDate = remember(dayIndex) { LocalDate.now().plusDays(dayIndex.toLong()).toString() }
    val routesWithAll = remember(bus.routes) {
        listOf(null) + bus.routes
    }
    val safeRouteIdx = routeIndex.coerceIn(0, (routesWithAll.size - 1).coerceAtLeast(0))
    val routeItems = remember(routesWithAll) {
        routesWithAll.map { MochiItem(it?.name ?: "全部线路") }.toImmutableList()
    }
    val bookings = remember(bus.reservations) {
        bus.reservations.sortedByDescending { "${it.date} ${it.departTime}" }
    }
    val trips = remember(bus.trips, targetDate, safeRouteIdx, routesWithAll) {
        val selectedRouteId = routesWithAll.getOrNull(safeRouteIdx)?.objId
        bus.trips
            .filter { it.date == targetDate && (selectedRouteId == null || it.routeId == selectedRouteId) }
            .sortedBy { it.departTime }
    }

    MochiLazyCompactTitleScaffold(
        title = "校车",
        navigationIcon = { MochiBackButton(onClick = onBack) },
        actions = {
            MochiBarIconButton(
                onClick = { ui.sendAction("sync", "bus") },
                modifier = Modifier.semantics { contentDescription = "更新校车信息" },
                navId = "bus.sync",
                contentKey = "sync",
            ) {
                MochiLucideIcon("refresh-cw")
            }
        },
        onRefresh = {
            ui.sendAction("sync", "bus")
            delay(500)
        },
    ) {
        item(key = "bus-bookings") {
            MochiListSection(header = "我的预约") {
                if (bookings.isEmpty()) {
                    MochiListRow(title = "暂无预约记录")
                } else {
                    bookings.forEach { row ->
                        MochiListRow(
                            title = row.routeName.ifEmpty { row.summary.ifEmpty { "校车预约" } },
                            subtitle = "${row.date} ${row.departTime}".trim(),
                            value = row.status.ifEmpty { null },
                            chevron = true,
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MochiSegmentedControl(
                    selectedIndex = dayIndex,
                    onSelect = { dayIndex = it },
                    items = persistentListOf("今天", "明天"),
                    modifier = Modifier.weight(1f),
                )
                MochiDropdown(
                    expanded = routeDropdownOpen,
                    onExpandedChange = { routeDropdownOpen = it },
                    items = routeItems,
                    selectedIndex = safeRouteIdx,
                    onItemClick = { routeIndex = it },
                ) {
                    Text(routeItems.getOrNull(safeRouteIdx)?.label ?: "全部线路")
                }
            }
        }

        if (trips.isEmpty()) {
            item(key = "bus-trips-empty") {
                MochiListSection(header = "班次时刻") {
                    MochiListRow(title = "暂无班次数据")
                }
            }
        } else {
            mochiListSection(key = "bus-trips", header = "班次时刻") {
                rows(trips, key = { "${it.objId}-${it.departTime}-${it.routeId}" }) { trip ->
                    val statusLine = listOf(if (trip.open) "可预约" else "未开放", trip.hint)
                        .filter { it.isNotBlank() }
                        .joinToString("  ")
                    MochiListRow(
                        title = "${trip.departTime}  ${trip.routeName}",
                        subtitle = statusLine,
                        value = if (trip.remaining >= 0) "余 ${trip.remaining} 座" else "—",
                        chevron = true,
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

        if (bus.routes.isNotEmpty()) {
            mochiListSection(key = "bus-routes", header = "运营线路") {
                rows(bus.routes, key = { it.objId.ifEmpty { it.name } }) { r ->
                    MochiListRow(
                        title = r.name,
                        subtitle = r.stationText().takeIf { it.isNotBlank() },
                        chevron = true,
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

    MochiDialog(
        visible = showDetail,
        onDismissRequest = { showDetail = false },
        title = detailTitle,
        message = detailMessage,
        actions = persistentListOf(MochiDialogAction("关闭", MochiDialogActionRole.Primary)),
        dismissOnOutsideTap = true,
    )
}
