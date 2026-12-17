package cn.nwpu.campus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class GradeMathTest {
    @Test public void usesReportedGpaAndWeightsOnlyNumericResults() {
        List<GradeRecord> grades = Arrays.asList(
                new GradeRecord("A", 1, 3.5, 89.0, "", ""),
                new GradeRecord("B", 2, 4.0, 90.0, "", ""),
                new GradeRecord("C", 2, null, null, "", ""));
        assertEquals("3.697", GradeMath.gpaText(3.697, grades));
        assertEquals("3.833", GradeMath.gpaText(Double.NaN, grades));
        assertEquals("89.667", GradeMath.weightedScoreText(grades));
        assertEquals("0.000", GradeMath.gpaText(0, grades));
        assertEquals("--", GradeMath.weightedScoreText(Collections.emptyList()));
    }

    @Test public void computesCreditWeightedAverage() {
        assertEquals(86.25, GradeMath.weightedAverage(
                new double[]{2, 4, 2}, new double[]{75, 97, 76}), 0.001);
    }

    @Test public void excludesPassFailAndInvalidCredits() {
        assertEquals(90, GradeMath.weightedAverage(
                new double[]{2, 1, 0}, new double[]{90, Double.NaN, 100}), 0.001);
    }

    @Test public void returnsNanWhenNoNumericGradeExists() {
        assertTrue(Double.isNaN(GradeMath.weightedAverage(
                new double[]{1, 2}, new double[]{Double.NaN, Double.NaN})));
    }

    @Test public void rejectsMismatchedArrays() {
        assertThrows(IllegalArgumentException.class,
                () -> GradeMath.weightedAverage(new double[]{1}, new double[]{}));
    }
}
