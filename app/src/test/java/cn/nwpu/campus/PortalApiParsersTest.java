package cn.nwpu.campus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class PortalApiParsersTest {
    @Test public void mapsPublishedGradesAndPortraitGpa() throws Exception {
        JSONObject grade = new JSONObject()
                .put("published", true)
                .put("course", new JSONObject().put("nameZh", "软件工程").put("credits", 3.0))
                .put("gp", 4.0)
                .put("gaGrade", "95")
                .put("gradeDetail", "期末");
        JSONObject response = new JSONObject().put("semesterId2studentGrades",
                new JSONObject().put("362", new JSONArray().put(grade)));

        JSONArray rows = PortalApiParsers.gradeRows(new JSONArray().put(response));
        double gpa = PortalApiParsers.gpa(new JSONObject().put("stdGpaRankDto",
                new JSONObject().put("gpa", 3.763)));

        assertEquals(1, rows.length());
        assertEquals("软件工程", rows.getJSONArray(0).getString(0));
        assertEquals(95.0, rows.getJSONArray(0).getDouble(3), 0.001);
        assertEquals(3.763, gpa, 0.001);
    }

    @Test public void keepsGradesAvailableBeforeTeachingEvaluation() throws Exception {
        JSONObject grade = new JSONObject()
                .put("published", false)
                .put("course", new JSONObject().put("nameZh", "数据结构").put("credits", 3.0))
                .put("gp", 3.7)
                .put("gaGrade", "86")
                .put("gradeDetail", "未评教");
        JSONObject response = new JSONObject().put("semesterId2studentGrades",
                new JSONObject().put("362", new JSONArray().put(grade)));

        JSONArray rows = PortalApiParsers.gradeRows(new JSONArray().put(response));

        assertEquals(1, rows.length());
        assertEquals("数据结构", rows.getJSONArray(0).getString(0));
        assertEquals(3.7, rows.getJSONArray(0).getDouble(2), 0.001);
        assertEquals(86.0, rows.getJSONArray(0).getDouble(3), 0.001);
        assertEquals("未评教", rows.getJSONArray(0).getString(4));
    }

    @Test public void ignoresEmptyGradePlaceholdersButKeepsZero() throws Exception {
        JSONArray grades = new JSONArray().put(JSONObject.NULL)
                .put(new JSONObject().put("published", false).put("lessonNameZh", "未出分").put("gaGrade", "--"))
                .put(new JSONObject().put("published", false).put("lessonNameZh", "实验").put("gp", "").put("gaGrade", 0))
                .put(new JSONObject().put("published", false).put("lessonNameZh", "劳动实践").put("gp", "").put("gaGrade", "P"));
        JSONObject response = new JSONObject().put("semesterId2studentGrades", new JSONObject().put("362", grades));
        JSONArray rows = PortalApiParsers.gradeRows(new JSONArray().put(response));
        assertEquals(2, rows.length());
        assertEquals("实验", rows.getJSONArray(0).getString(0));
        assertTrue(rows.getJSONArray(0).isNull(2));
        assertEquals(0, rows.getJSONArray(0).getDouble(3), 0.001);
        assertEquals("劳动实践", rows.getJSONArray(1).getString(0));
        assertEquals("P", rows.getJSONArray(1).getString(3));
    }

    @Test public void readsGpaFromWrappedStringFieldAndCleansGradeDetailHtml() throws Exception {
        double gpa = PortalApiParsers.gpa(new JSONObject().put("data",
                new JSONObject().put("cumulative_gpa", "3.76")));
        GradeRecord record = GradeRecord.from(new JSONObject()
                .put("course", "数据库")
                .put("credits", 3)
                .put("point", 4.0)
                .put("score", 95)
                .put("detail", "&lt;span&gt;期末成绩:95&lt;/span&gt;\\n&lt;span&gt;平时成绩:95&lt;/span&gt;"));

        assertEquals(3.76, gpa, 0.001);
        assertEquals("期末成绩:95 平时成绩:95", record.detail);
    }

    @Test public void findsNameOnlyInsideStudentProfileAndNeverUsesTeacherOrCourseName() throws Exception {
        JSONObject profile = new JSONObject().put("student", new JSONObject().put("name", "测试学生"));
        assertEquals("测试学生", PortalApiParsers.studentProfileName(profile));
        JSONObject wrappedProfile = new JSONObject().put("data", new JSONObject()
                .put("student", new JSONObject().put("name", "包装学生")));
        assertEquals("包装学生", PortalApiParsers.studentProfileName(wrappedProfile));

        JSONObject unrelated = new JSONObject().put("course", new JSONObject().put("name", "课程名称"))
                .put("teacher", new JSONObject().put("name", "教师名称"));
        assertEquals("", PortalApiParsers.studentName(unrelated));
    }

    @Test public void takesDisplayNameOnlyFromTheStudentTableOwner() throws Exception {
        JSONObject printData = new JSONObject().put("studentTableVm", new JSONObject()
                .put("id", "student-1").put("name", "测试同学")
                .put("activities", new JSONArray().put(new JSONObject()
                        .put("courseName", "分析课程")
                        .put("teachers", new JSONArray().put(new JSONObject().put("name", "教师姓名"))))));
        JSONObject parsed = PortalApiParsers.schedulePayload(
                new JSONObject().put("id", "s1").put("nameZh", "2026秋"), printData);
        assertEquals("测试同学", parsed.getString("profileName"));
        assertEquals("student-1", parsed.getString("studentId"));
        assertEquals("", PortalApiParsers.cleanStudentName("已登录"));
        assertEquals("", PortalApiParsers.cleanStudentName("20260001"));
    }

    @Test public void mapsScheduleMeetingLocationTeachersAndDisjointWeeks() throws Exception {
        JSONObject activity = new JSONObject()
                .put("courseName", "大学英语")
                .put("courseCode", "U10M11001.01")
                .put("credits", 2.0)
                .put("weekday", 1)
                .put("startUnit", 1)
                .put("endUnit", 2)
                .put("weekIndexes", new JSONArray().put(2).put(3).put(11))
                .put("campus", "长安校区")
                .put("building", "教西")
                .put("room", "B3-101")
                .put("teachers", new JSONArray().put("李彩香").put("赵海霞"));
        JSONObject printData = new JSONObject().put("studentTableVm",
                new JSONObject().put("activities", new JSONArray().put(activity)));
        JSONObject semester = new JSONObject().put("id", 362).put("nameZh", "2026-2027秋")
                .put("startDate", "2026-08-31").put("endDate", "2027-01-17");

        JSONObject payload = PortalApiParsers.schedulePayload(semester, printData);
        JSONObject course = payload.getJSONArray("courses").getJSONObject(0);

        assertEquals("2~3,11周 星期一 1-2节", course.getString("scheduleText"));
        assertEquals("长安校区 教西 B3-101", course.getString("location"));
        assertEquals("李彩香、赵海霞", course.getString("teacher"));
        // 学期结束日期以教务下发为准（含考试周），不按最后一节课推算。
        assertEquals("2027-01-17",
                payload.getJSONArray("semesters").getJSONObject(0).getString("endDate"));
    }

    @Test public void preservesExplicitlyEmptyScheduleForAtLeastTwoWeeks() throws Exception {
        JSONObject semester = new JSONObject().put("id", 361).put("nameZh", "2025-2026夏")
                .put("startDate", "2026-07-06").put("endDate", "2026-07-19");

        JSONObject payload = PortalApiParsers.schedulePayload(semester,
                new JSONObject().put("studentTableVm",
                        new JSONObject().put("activities", new JSONArray())));

        assertEquals(0, payload.getJSONArray("courses").length());
        assertEquals("2026-07-19",
                payload.getJSONArray("semesters").getJSONObject(0).getString("endDate"));
    }

    @Test public void omitsNullCampusValuesFromScheduleLocations() throws Exception {
        JSONObject activity = new JSONObject()
                .put("courseName", "测试课程")
                .put("weekday", 1)
                .put("startUnit", 1)
                .put("endUnit", 2)
                .put("weekIndexes", new JSONArray().put(1))
                .put("campus", JSONObject.NULL)
                .put("building", "教西")
                .put("room", JSONObject.NULL);
        JSONObject printData = new JSONObject().put("studentTableVm",
                new JSONObject().put("activities", new JSONArray().put(activity)));

        JSONObject course = PortalApiParsers.schedulePayload(null, printData)
                .getJSONArray("courses").getJSONObject(0);

        assertEquals("教西", course.getString("location"));
    }

    @Test public void combinesPastCurrentAndFutureSemestersInSchedulePayload() throws Exception {
        JSONObject pastSem = new JSONObject().put("id", 358).put("nameZh", "2025-2026秋")
                .put("startDate", "2025-09-01").put("endDate", "2026-01-18");
        JSONObject pastPrint = new JSONObject().put("studentTableVm", new JSONObject()
                .put("id", "20240001").put("name", "测试同学")
                .put("activities", new JSONArray().put(new JSONObject()
                        .put("courseName", "高等数学")
                        .put("weekday", 1).put("startUnit", 1).put("endUnit", 2)
                        .put("weekIndexes", new JSONArray().put(1).put(2)))));

        JSONObject currSem = new JSONObject().put("id", 362).put("nameZh", "2026-2027秋")
                .put("startDate", "2026-08-31").put("endDate", "2027-01-17");
        JSONObject currPrint = new JSONObject().put("studentTableVm", new JSONObject()
                .put("activities", new JSONArray().put(new JSONObject()
                        .put("courseName", "编译原理")
                        .put("weekday", 3).put("startUnit", 3).put("endUnit", 4)
                        .put("weekIndexes", new JSONArray().put(1).put(2)))));

        JSONObject futureSem = new JSONObject().put("id", 364).put("nameZh", "2026-2027春")
                .put("startDate", "2027-02-22").put("endDate", "2027-07-04");
        JSONObject futurePrint = new JSONObject().put("studentTableVm", new JSONObject()
                .put("activities", new JSONArray().put(new JSONObject()
                        .put("courseName", "操作系统")
                        .put("weekday", 5).put("startUnit", 5).put("endUnit", 6)
                        .put("weekIndexes", new JSONArray().put(1).put(2)))));

        JSONArray semesterPayloads = new JSONArray()
                .put(new JSONObject().put("semester", pastSem).put("printData", pastPrint))
                .put(new JSONObject().put("semester", currSem).put("printData", currPrint))
                .put(new JSONObject().put("semester", futureSem).put("printData", futurePrint));

        JSONObject payload = PortalApiParsers.schedulePayload(semesterPayloads, currSem, currPrint, "362");

        assertEquals("362", payload.getString("primarySemesterId"));
        assertEquals("测试同学", payload.getString("profileName"));
        assertEquals("20240001", payload.getString("studentId"));
        assertEquals(3, payload.getJSONArray("semesters").length());
        assertEquals(3, payload.getJSONArray("courses").length());
        assertEquals("358", payload.getJSONArray("courses").getJSONObject(0).getString("dataSemester"));
        assertEquals("362", payload.getJSONArray("courses").getJSONObject(1).getString("dataSemester"));
        assertEquals("364", payload.getJSONArray("courses").getJSONObject(2).getString("dataSemester"));
    }

    @Test public void readsElectricityBalanceFromApiResponse() throws Exception {
        JSONObject response = new JSONObject().put("map", new JSONObject().put("showData",
                new JSONObject().put("当前剩余电量", "18.52")));

        double balance = PortalApiParsers.electricityBalance(response);

        assertEquals(18.52, balance, 0.001);
        assertTrue(balance >= 0.0);
    }
}
