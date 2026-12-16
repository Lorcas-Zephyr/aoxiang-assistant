package cn.nwpu.campus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;
import org.json.JSONArray;

public class UpdateDiffTest {
    @Test public void returnsNoNamesWhenNothingChanged() {
        List<UpdateDiff.Item> values = Collections.singletonList(item("math", "高等数学", "90"));
        assertTrue(UpdateDiff.changedNames(values, values).isEmpty());
    }

    @Test public void detectsChangedAddedAndRemovedCourses() {
        List<UpdateDiff.Item> before = Arrays.asList(
                item("math", "高等数学", "90"),
                item("english", "大学英语", "80"));
        List<UpdateDiff.Item> after = Arrays.asList(
                item("math", "高等数学", "95"),
                item("physics", "大学物理", "88"));

        assertEquals(Arrays.asList("大学物理", "大学英语", "高等数学"),
                UpdateDiff.changedNames(before, after));
    }

    @Test public void treatsAFullImportAfterLocalDeletionAsAddedCourses() {
        List<UpdateDiff.Item> imported = Arrays.asList(
                item("math", "高等数学", "周一1-2节"),
                item("english", "大学英语", "周三3-4节"));

        assertEquals(Arrays.asList("大学英语", "高等数学"),
                UpdateDiff.changedNames(Collections.emptyList(), imported));
    }

    @Test public void formatsAFullGradeImportAfterLocalDeletionAsAnUpdate() {
        List<String> changed = UpdateDiff.changedNames(Collections.emptyList(), Arrays.asList(
                item("math", "高等数学", "90"),
                item("english", "大学英语", "85"),
                item("physics", "大学物理", "88")));

        assertEquals("大学物理、大学英语等 3 门成绩有更新",
                UpdateDiff.notificationText(changed, true));
    }

    @Test public void formatsCourseSpecificNotifications() {
        assertEquals("离散数学成绩有更新",
                UpdateDiff.notificationText(Collections.singletonList("离散数学"), true));
        assertEquals("大学英语、离散数学成绩有更新",
                UpdateDiff.notificationText(Arrays.asList("大学英语", "离散数学"), true));
        assertEquals("大学英语、离散数学等 3 门排课有更新",
                UpdateDiff.notificationText(Arrays.asList("大学英语", "离散数学", "高等数学"), false));
    }

    @Test public void ignoresCourseWhitespaceAndEquivalentDetailFormatting() throws Exception {
        GradeRecord before = GradeRecord.from(new JSONObject()
                .put("course", " 数据库 ")
                .put("credits", 3)
                .put("point", 4)
                .put("score", 95)
                .put("detail", "<span>期末成绩:95</span>"));
        GradeRecord after = GradeRecord.from(new JSONObject()
                .put("course", "数据库")
                .put("credits", 3.0)
                .put("point", 4.0)
                .put("score", 95.0)
                .put("detail", "&lt;span&gt;期末成绩:95&lt;/span&gt;"));

        assertTrue(UpdateDiff.changedNames(
                Collections.singletonList(new UpdateDiff.Item(before.diffKey(), before.course,
                        before.diffSignature())),
                Collections.singletonList(new UpdateDiff.Item(after.diffKey(), after.course,
                        after.diffSignature()))).isEmpty());
    }

    @Test public void ignoresChangingComponentScoreMarkupButDetectsFinalGradeChanges() throws Exception {
        GradeRecord before = GradeRecord.from(new JSONObject()
                .put("course", "线性代数").put("credits", 3).put("point", 4)
                .put("score", 90).put("detail", "平时成绩:90;期末成绩:90"));
        GradeRecord reformatted = GradeRecord.from(new JSONObject()
                .put("course", "线性代数").put("credits", 3).put("point", 4)
                .put("score", 90).put("detail", "期末成绩：90 / 平时成绩：90"));
        GradeRecord updated = GradeRecord.from(new JSONObject()
                .put("course", "线性代数").put("credits", 3).put("point", 4.5)
                .put("score", 95).put("detail", "平时成绩:95;期末成绩:95"));

        assertTrue(UpdateDiff.changedNames(
                Collections.singletonList(new UpdateDiff.Item(before.diffKey(), before.course,
                        before.diffSignature())),
                Collections.singletonList(new UpdateDiff.Item(reformatted.diffKey(), reformatted.course,
                        reformatted.diffSignature()))).isEmpty());
        assertEquals(Collections.singletonList("线性代数"), UpdateDiff.changedNames(
                Collections.singletonList(new UpdateDiff.Item(before.diffKey(), before.course,
                        before.diffSignature())),
                Collections.singletonList(new UpdateDiff.Item(updated.diffKey(), updated.course,
                        updated.diffSignature()))));
    }

    @Test public void gradeNotificationGateClaimsEachSnapshotOnlyOnce() throws Exception {
        GradeRecord first = GradeRecord.from(new JSONObject()
                .put("course", "高等数学").put("credits", 5).put("point", 4).put("score", 90));
        GradeRecord second = GradeRecord.from(new JSONObject()
                .put("course", "大学英语").put("credits", 3).put("point", 3.5).put("score", 85));
        String snapshot = GradeNotificationGate.fingerprint(Arrays.asList(first, second));

        assertTrue(GradeNotificationGate.isNewSnapshot("", snapshot));
        assertTrue(!GradeNotificationGate.isNewSnapshot(snapshot, snapshot));
        assertTrue(GradeNotificationGate.isNewSnapshot(snapshot, snapshot + "\nphysics"));
    }

    @Test public void scheduleDiffIsStableWhenPortalSplitsAndReordersRows() {
        ScheduleModels.Course before = course("数据库", "CS101", "1-4", "李老师", "教西B3-101");
        ScheduleModels.Course beforeSecondRow = course("数据库", "CS101", "5-8", "王老师", "教西B3-101");
        ScheduleModels.Course after = course("数据库", "CS101", "5-8", "王老师", "教西B3-101");
        ScheduleModels.Course afterSecondRow = course("数据库", "CS101", "1-4", "李老师", "教西B3-101");

        assertTrue(UpdateDiff.changedNames(
                UpdateDiff.scheduleItems(Arrays.asList(before, beforeSecondRow)),
                UpdateDiff.scheduleItems(Arrays.asList(after, afterSecondRow))).isEmpty());
    }

    @Test public void scheduleDiffDoesNotNotifyAgainForEquivalentWeekSets() {
        ScheduleModels.Course before = course("高等数学", "MATH101", "1-3", "张老师", "长安校区 教西B3-101");
        ScheduleModels.Course after = course("高等数学", "MATH101", "1,2,3", "张老师", "长安校区 教西B3-101");

        assertTrue(UpdateDiff.changedNames(
                UpdateDiff.scheduleItems(Collections.singletonList(before)),
                UpdateDiff.scheduleItems(Collections.singletonList(after))).isEmpty());
    }

    @Test public void scheduleDiffIgnoresPortalRowSplitsAndEquivalentRepeatEncoding() {
        ScheduleModels.Course before = course("离散数学", "MATH202", "1-17",
                "张老师", "长安校区 教西B3-101");
        before.timeSlots.get(0).repeatRule = ScheduleModels.RepeatRule.ODD;
        before.timeSlots.get(0).dayOfWeek = 2;
        before.timeSlots.get(0).classSections = Arrays.asList(1, 2);

        List<ScheduleModels.TimeSlot> explicitOddWeeks = Arrays.asList(
                new ScheduleModels.TimeSlot("1,3,5,7,9,11,13,15,17", ScheduleModels.RepeatRule.ALL,
                        2, Collections.singletonList(1), " 张老师 ", "长安校区   教西B3-101"),
                new ScheduleModels.TimeSlot("1,3,5,7,9,11,13,15,17", ScheduleModels.RepeatRule.ALL,
                        2, Collections.singletonList(2), "张老师", "长安校区 教西B3-101"));
        ScheduleModels.Course after = new ScheduleModels.Course(
                "new-id", "离散数学", "semester-1", explicitOddWeeks);
        after.code = "math202";

        assertTrue(UpdateDiff.changedNames(
                UpdateDiff.scheduleItems(Collections.singletonList(before)),
                UpdateDiff.scheduleItems(Collections.singletonList(after))).isEmpty());
    }

    @Test public void scheduleDiffStillDetectsRealRoomChanges() {
        ScheduleModels.Course before = course("线性代数", "MATH301", "1-16", "王老师", "教西B3-101");
        ScheduleModels.Course after = course("线性代数", "MATH301", "1-16", "王老师", "教西B3-102");

        assertEquals(Collections.singletonList("线性代数"), UpdateDiff.changedNames(
                UpdateDiff.scheduleItems(Collections.singletonList(before)),
                UpdateDiff.scheduleItems(Collections.singletonList(after))));
    }

    @Test public void scheduleDiffStillDetectsRealTimeChanges() {
        ScheduleModels.Course before = course("线性代数", "MATH301", "1-16", "王老师", "教西B3-101");
        ScheduleModels.Course after = course("线性代数", "MATH301", "1-16", "王老师", "教西B3-101");
        after.timeSlots.get(0).dayOfWeek = 2;

        assertEquals(Collections.singletonList("线性代数"), UpdateDiff.changedNames(
                UpdateDiff.scheduleItems(Collections.singletonList(before)),
                UpdateDiff.scheduleItems(Collections.singletonList(after))));
    }

    @Test public void firstSyncRetakesAndReorderedGradesAreQuiet() throws Exception {
        GradeRecord math = new GradeRecord("数学", 3, 4.1, 91.0, "", "");
        GradeRecord low = new GradeRecord(" 数学 ", 3, 3.1, 81.0, "", "");
        GradeRecord physics = new GradeRecord("物理", 2, 3.7, 87.0, "", "");
        List<GradeRecord> saved = Arrays.asList(math, physics);
        assertTrue(GradeNotificationGate.changes(Collections.emptyList(), saved).isEmpty());
        assertTrue(GradeNotificationGate.changes(saved, Arrays.asList(low, physics, math)).isEmpty());
        GradeRecord improved = new GradeRecord("数学", 3, 4.2, 92.0, "", "");
        assertEquals(Collections.singletonList("数学"), GradeNotificationGate.changes(saved,
                Arrays.asList(low, improved, physics)));
        String json = new JSONArray().put(math.json()).put(physics.json()).toString();
        JSONArray rows = new JSONArray().put(new JSONArray().put("数学").put(3).put(4.1).put(91));
        assertTrue(!GradeNotificationGate.coversSavedCourses(json, rows));
        rows.put(new JSONArray().put(" 物理 ").put(2).put(3.7).put(87));
        assertTrue(GradeNotificationGate.coversSavedCourses(json, rows));
    }

    @Test public void portalGpaSupportsStudentPortraitField() throws Exception {
        JSONObject response = new JSONObject().put("stdGpaRankDto", new JSONObject().put("avGpa", "3.72"));
        assertEquals(3.72, PortalApiParsers.gpa(response), 0.00001);
    }

    @Test public void scheduleSyncPreservesLocalCoursesAndIncompleteFallback() {
        ScheduleModels.Course manual = course("自习", "", "1-6", "", "图书馆");
        manual.source = "manual";
        ScheduleModels.Course old = course("物理", "P1", "1-16", "张老师", "西楼");
        old.source = "portal";
        old.notes = "笔记";
        ScheduleModels.Course other = course("数学", "M1", "1-12", "", "东楼");
        other.source = "portal";
        List<ScheduleModels.Course> saved = new java.util.ArrayList<>(Arrays.asList(manual, old, other));
        ScheduleModels.Course incoming = course("物理", "P1", "1-16", "张老师", "北楼");
        ScheduleImport.mergeCourses(saved, "semester-1", Collections.singletonList(incoming), true);
        assertEquals(3, saved.size());
        assertTrue(saved.contains(other));
        assertEquals("笔记", incoming.notes);
        ScheduleImport.mergeCourses(saved, "semester-1", Collections.emptyList(), false);
        assertEquals(3, saved.size());
        ScheduleImport.mergeCourses(saved, "semester-1", Collections.singletonList(incoming), false);
        assertEquals(2, saved.size());
        assertTrue(saved.contains(manual));
        assertEquals("manual", ScheduleModels.Course.from(manual.json()).source);
    }

    @Test public void termUpdateRetainsEditedSectionTimesAndCustomDates() {
        ScheduleModels.Semester saved = new ScheduleModels.Semester("s", "春", "2026-02-23", "2026-06-28", 18, 1,
                Collections.singletonList(new ScheduleModels.SectionTime("08:20", "09:10")));
        saved.customDates = true;
        ScheduleImport.updateTerm(saved, new ScheduleImport.RawSemester("春", "42", "2026-03-02", "2026-06-30"), Collections.emptyList());
        ScheduleModels.Semester restored = ScheduleModels.Semester.from(saved.json());
        assertEquals("08:20", restored.sectionTimes.get(0).start);
        assertEquals("2026-02-23", restored.startDate);
        assertEquals("42", restored.dataSemester);
        assertTrue(restored.customDates);
    }

    private static ScheduleModels.Course course(String name, String code, String weeks,
                                                 String teacher, String location) {
        ScheduleModels.Course course = new ScheduleModels.Course(
                name + "-id", name, "semester-1",
                Collections.singletonList(new ScheduleModels.TimeSlot(
                        weeks, ScheduleModels.RepeatRule.ALL, 1,
                        Collections.singletonList(1), teacher, location)));
        course.code = code;
        course.teacher = teacher;
        course.location = location;
        return course;
    }

    private static UpdateDiff.Item item(String key, String name, String signature) {
        return new UpdateDiff.Item(key, name, signature);
    }
}
