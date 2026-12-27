// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package java.time

// 公共接口里日期、时间与 java.time 互转用到的最小子集。

public data class LocalDate(val year: Int, val monthValue: Int, val dayOfMonth: Int) {
    public companion object {
        public fun of(year: Int, month: Int, day: Int): LocalDate = LocalDate(year, month, day)
    }
}

public data class LocalTime(val hour: Int, val minute: Int, val second: Int) {
    public companion object {
        public fun of(hour: Int, minute: Int, second: Int): LocalTime = LocalTime(hour, minute, second)
    }
}
