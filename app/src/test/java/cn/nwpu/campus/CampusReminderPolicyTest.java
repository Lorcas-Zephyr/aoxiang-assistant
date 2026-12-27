package cn.nwpu.campus;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CampusReminderPolicyTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Test
    public void compactsClassroomLocationToFinalClassroomToken() {
        assertEquals("教西C3-103", CampusReminderPolicy.compactLocation("长安校区 教学西楼C座 教西C3-103"));
        assertEquals("教西C3-103", CampusReminderPolicy.compactLocation("长安校区 教学西楼C座 教西 C3-103"));
        assertEquals("教西C3-103", CampusReminderPolicy.compactLocation("长安校区\n教学西楼C座\n教西C3-103"));
        assertEquals("教东A101", CampusReminderPolicy.compactLocation("长安校区 教学东楼A座 教东A101"));
        assertEquals("公字楼322", CampusReminderPolicy.compactLocation("友谊校区 公字楼 322"));
        assertEquals("云天苑操场", CampusReminderPolicy.compactLocation("云天苑操场"));
        assertEquals("", CampusReminderPolicy.compactLocation("   "));
    }

    @Test
    public void formatsIslandSidesExpandedTextAndDismissesFiveMinutesAfterEnd() {
        LocalDate monday = LocalDate.of(2026, 3, 2);
        ScheduleModels.Semester semester = new ScheduleModels.Semester(
                "sem-1", "2026春", "2026-03-02", "2026-06-28", 17, 13,
                ScheduleModels.buildDefaultSectionTimes(13));
        // Section 1-2: 08:30 - 10:10
        ScheduleModels.TimeSlot slot = new ScheduleModels.TimeSlot(
                "1-16", ScheduleModels.RepeatRule.ALL, 1, Arrays.asList(1, 2), "张老师", "长安校区 教学西楼C座 教西C3-103");
        ScheduleModels.Course course = new ScheduleModels.Course(
                "c-1", "高等数学", "sem-1", Collections.singletonList(slot));

        ScheduleModels.Exam exam = new ScheduleModels.Exam(
                "大学物理", "期末考试", "2026-03-02", "14:00", "16:00", "长安校区 教学西楼D座 教西D100", "18", "sem-1");

        BusModels.Snapshot busSnap = new BusModels.Snapshot();
        BusModels.Reservation res = new BusModels.Reservation();
        res.routeName = "长安至友谊";
        res.date = "2026-03-02";
        res.departTime = "17:30";
        res.status = "已预约";
        busSnap.reservations.add(res);

        long now = LocalDateTime.of(monday.getYear(), monday.getMonthValue(), monday.getDayOfMonth(), 8, 20)
                .atZone(ZONE).toInstant().toEpochMilli();

        List<CampusReminderPolicy.ReminderEvent> events = CampusReminderPolicy.collectUpcoming(
                Collections.singletonList(semester),
                "sem-1",
                Collections.singletonList(course),
                Collections.singletonList(exam),
                busSnap,
                true, 15,
                true, 30,
                true, 20,
                now,
                ZONE);

        assertTrue(events.size() >= 3);

        // Course: left="08:30", right="教西C3-103", expanded="高等数学" / "上课时间 08:30 · 教西C3-103"
        CampusReminderPolicy.ReminderEvent courseEvent = events.get(0);
        assertEquals(CampusReminderPolicy.KIND_COURSE, courseEvent.kind);
        assertTrue(courseEvent.isActive(now));
        assertEquals("08:30", CampusReminderPolicy.islandLeftText(courseEvent));
        assertEquals("教西C3-103", CampusReminderPolicy.islandRightText(courseEvent));
        assertEquals("08:30 教西C3-103", CampusReminderPolicy.shortChipText(courseEvent));
        assertEquals("高等数学", CampusReminderPolicy.expandedTitle(courseEvent));
        assertEquals("上课时间 08:30 · 教西C3-103", CampusReminderPolicy.expandedText(courseEvent));
        long expectedCourseEnd = LocalDateTime.of(2026, 3, 2, 10, 15).atZone(ZONE).toInstant().toEpochMilli();
        assertEquals(expectedCourseEnd, courseEvent.windowEndMillis());
        assertTrue(courseEvent.isActive(LocalDateTime.of(2026, 3, 2, 10, 14).atZone(ZONE).toInstant().toEpochMilli()));
        assertFalse(courseEvent.isActive(expectedCourseEnd));

        // Exam: left="14:00", right="教西D100"
        CampusReminderPolicy.ReminderEvent examEvent = events.stream()
                .filter(e -> CampusReminderPolicy.KIND_EXAM.equals(e.kind))
                .findFirst().orElseThrow(AssertionError::new);
        assertEquals("14:00", CampusReminderPolicy.islandLeftText(examEvent));
        assertEquals("教西D100", CampusReminderPolicy.islandRightText(examEvent));
        assertEquals("14:00 教西D100", CampusReminderPolicy.shortChipText(examEvent));
        assertEquals("大学物理", CampusReminderPolicy.expandedTitle(examEvent));
        assertEquals("考试时间 14:00 · 教西D100", CampusReminderPolicy.expandedText(examEvent));
        long expectedExamEnd = LocalDateTime.of(2026, 3, 2, 16, 5).atZone(ZONE).toInstant().toEpochMilli();
        assertEquals(expectedExamEnd, examEvent.windowEndMillis());

        // Bus: left="即将发车", right="17:30"
        CampusReminderPolicy.ReminderEvent busEvent = events.stream()
                .filter(e -> CampusReminderPolicy.KIND_BUS.equals(e.kind))
                .findFirst().orElseThrow(AssertionError::new);
        assertEquals("即将发车", CampusReminderPolicy.islandLeftText(busEvent));
        assertEquals("17:30", CampusReminderPolicy.islandRightText(busEvent));
        assertEquals("即将发车 17:30", CampusReminderPolicy.shortChipText(busEvent));
        assertEquals("即将发车", CampusReminderPolicy.expandedTitle(busEvent));
        assertEquals("发车时间 17:30", CampusReminderPolicy.expandedText(busEvent));
        long expectedBusEnd = LocalDateTime.of(2026, 3, 2, 17, 35).atZone(ZONE).toInstant().toEpochMilli();
        assertEquals(expectedBusEnd, busEvent.windowEndMillis());

        assertEquals(expectedCourseEnd, CampusReminderPolicy.nextAlarmAt(events, now));
    }

    @Test
    public void respectsDisabledReminderToggles() {
        LocalDate monday = LocalDate.of(2026, 3, 2);
        ScheduleModels.Semester semester = new ScheduleModels.Semester(
                "sem-1", "2026春", "2026-03-02", "2026-06-28", 17, 13,
                ScheduleModels.buildDefaultSectionTimes(13));
        ScheduleModels.TimeSlot slot = new ScheduleModels.TimeSlot(
                "1-16", ScheduleModels.RepeatRule.ALL, 1, Arrays.asList(1, 2));
        ScheduleModels.Course course = new ScheduleModels.Course(
                "c-1", "高等数学", "sem-1", Collections.singletonList(slot));
        long now = LocalDateTime.of(monday.getYear(), monday.getMonthValue(), monday.getDayOfMonth(), 8, 20)
                .atZone(ZONE).toInstant().toEpochMilli();

        List<CampusReminderPolicy.ReminderEvent> events = CampusReminderPolicy.collectUpcoming(
                Collections.singletonList(semester),
                "sem-1",
                Collections.singletonList(course),
                Collections.emptyList(),
                new BusModels.Snapshot(),
                false, 15,
                false, 30,
                false, 30,
                now,
                ZONE);
        assertTrue(events.isEmpty());
        assertEquals(-1L, CampusReminderPolicy.nextAlarmAt(events, now));
    }
}
