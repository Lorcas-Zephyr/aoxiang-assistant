// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateRangeField

/** 选一段日期：已有日期的住宿，和可以清除的请假 */
@Composable
internal fun DateRangeFieldDemo() {
    var checkIn by rememberSaveable { mutableStateOf(MochiDate(2026, 12, 24).epochDay) }
    var checkOut by rememberSaveable { mutableStateOf(MochiDate(2026, 12, 28).epochDay) }
    var leaveFrom by rememberSaveable { mutableStateOf<Long?>(null) }
    var leaveTo by rememberSaveable { mutableStateOf<Long?>(null) }

    MochiListSection(header = tr("一段日期", "Date range", "Intervalo de fechas")) {
        MochiListRow(
            tr("住宿", "Stay", "Estancia"),
            trailing = {
                MochiDateRangeField(
                    start = MochiDate.ofEpochDay(checkIn),
                    end = MochiDate.ofEpochDay(checkOut),
                    onRangeChange = { start, end ->
                        checkIn = start.epochDay
                        checkOut = end.epochDay
                    },
                    endPlaceholder = tr("离开", "Check-out", "Salida"),
                )
            },
        )
        MochiListRow(
            tr("请假", "Leave", "Permiso"),
            trailing = {
                MochiDateRangeField(
                    start = leaveFrom?.let { MochiDate.ofEpochDay(it) },
                    end = leaveTo?.let { MochiDate.ofEpochDay(it) },
                    onRangeChange = { start, end ->
                        leaveFrom = start.epochDay
                        leaveTo = end.epochDay
                    },
                    placeholder = tr("选择日期", "Select dates", "Elegir fechas"),
                    endPlaceholder = tr("最后一天", "Last day", "Último día"),
                    onClear = {
                        leaveFrom = null
                        leaveTo = null
                    },
                )
            },
        )
    }
}
