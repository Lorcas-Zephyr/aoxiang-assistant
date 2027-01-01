package cn.nwpu.campus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class GradeRecordTest {
    @Test public void keepsHigherScoreForRetakenCourse() {
        List<GradeRecord> result = GradeRecord.keepHighest(Arrays.asList(
                grade("软件工程", 60.0, 1.0),
                grade(" 软件工程 ", 85.0, 3.5)
        ));

        assertEquals(1, result.size());
        assertEquals(85.0, result.get(0).score, 0.001);
    }

    @Test public void usesPointWhenNeitherRecordHasNumericScore() {
        List<GradeRecord> result = GradeRecord.keepHighest(Arrays.asList(
                grade("大学英语", null, 2.0),
                grade("大学英语", null, 3.0)
        ));

        assertEquals(1, result.size());
        assertEquals(3.0, result.get(0).point, 0.001);
    }

    @Test public void doesNotMergeDifferentCourses() {
        List<GradeRecord> result = GradeRecord.keepHighest(Arrays.asList(
                grade("高等数学", 90.0, 4.0),
                grade("线性代数", 80.0, 3.0)
        ));

        assertEquals(2, result.size());
    }

    @Test public void formatsCoursePointToOneDecimalWithoutRoundingStoredPoints() {
        GradeRecord record = grade("课程", 91.0, 3.76);
        assertEquals("3.8", record.pointText());
        assertEquals("3.7", grade("课程", 91.0, 3.65).pointText());
        assertEquals("4.0", grade("课程", 91.0, 4.0).pointText());
        assertEquals("0.0", grade("课程", 50.0, 0.0).pointText());
        assertEquals("3.760", GradeMath.gpaText(Double.NaN, Arrays.asList(record)));
        assertNotEquals(record.diffSignature(), grade("课程", 91.0, 3.8).diffSignature());
    }

    @Test public void formatsMissingCoursePointAsPlaceholder() {
        GradeRecord record = new GradeRecord("课程", 2.0, null, 91.0, "课程", "");
        assertEquals("--", record.pointText());
        assertEquals("--", grade("课程", 91.0, Double.NaN).pointText());
    }

    @Test public void preservesPassFailGradeTextAndPrefersPassOnRetake() throws Exception {
        GradeRecord np = GradeRecord.from(new org.json.JSONArray()
                .put("劳动教育").put(1.0).put(org.json.JSONObject.NULL).put("NP").put("总评:NP"));
        GradeRecord p = GradeRecord.from(new org.json.JSONArray()
                .put("劳动教育").put(1.0).put(org.json.JSONObject.NULL).put("P").put("总评:P"));

        assertEquals("NP", np.gradeText);
        assertEquals("P", p.gradeText);
        GradeRecord roundTripped = GradeRecord.from(p.json());
        assertEquals("P", roundTripped.gradeText);

        List<GradeRecord> best = GradeRecord.keepHighest(Arrays.asList(np, p));
        assertEquals(1, best.size());
        assertEquals("P", best.get(0).gradeText);
    }

    private static GradeRecord grade(String course, Double score, Double point) {
        return new GradeRecord(course, 2.0, point, score, "课程", "");
    }
}
