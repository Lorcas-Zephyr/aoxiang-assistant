package cn.nwpu.campus

import cn.nwpu.campus.shared.CampusDate
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.CampusTime
import cn.nwpu.campus.shared.ExamModel
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamListOrderTest {
    private val today = CampusDate(2026, 12, 31)
    private val tomorrow = ExamModel("次日", date = "2027-01-01", startTime = "08:00", endTime = "10:00")

    @Test
    fun finishedExamsFollowAllUpcomingExamsInOrderOfEndTime() {
        val last = ExamModel("昨日", date = "2026-12-30", startTime = "18:00", endTime = "20:00")
        val early = ExamModel("早场", date = today.toIsoString(), startTime = "8:00", endTime = "11:00:00")
        val short = ExamModel("短场", date = early.date, startTime = "9:00", endTime = "9:40")
        val late = ExamModel("下午", date = early.date, startTime = "14:00", endTime = "16:00")
        val exams = listOf(last, tomorrow, short, late, early)
        assertEquals(listOf(early, late, tomorrow, short, last),
            CampusSharedFormatters.sortedExams(exams, today, CampusTime(10, 59)))
        assertEquals(listOf(late, tomorrow, early, short, last),
            CampusSharedFormatters.sortedExams(exams, today, CampusTime(11, 0)))
    }

    @Test
    fun missingEndTimeStaysCurrentUntilMidnight() {
        val open = ExamModel("待定", date = today.toIsoString(), startTime = "8:00")
        val exams = listOf(tomorrow, open)
        assertEquals(listOf(open, tomorrow),
            CampusSharedFormatters.sortedExams(exams, today, CampusTime(23, 59)))
        assertEquals(listOf(tomorrow, open),
            CampusSharedFormatters.sortedExams(exams, today.plusDays(1), CampusTime(0, 0)))
    }
}
