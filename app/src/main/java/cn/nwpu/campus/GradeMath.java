package cn.nwpu.campus;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public final class GradeMath {
    private GradeMath() {}

    static String formatMetric(Double value) {
        return value == null || !Double.isFinite(value) ? "--" : String.format(Locale.US, "%.3f", value);
    }

    static String gpaText(double reported, List<GradeRecord> grades) {
        return formatMetric(Double.isFinite(reported) ? reported : weightedAverage(grades, row -> row.point));
    }

    static String weightedScoreText(List<GradeRecord> grades) {
        return formatMetric(weightedAverage(grades, row -> row.score));
    }

    private static double weightedAverage(List<GradeRecord> grades, Function<GradeRecord, Double> field) {
        double[] credits = new double[grades.size()];
        double[] values = new double[grades.size()];
        for (int i = 0; i < grades.size(); i++) {
            GradeRecord grade = grades.get(i);
            credits[i] = grade.credits;
            Double value = field.apply(grade);
            values[i] = value == null ? Double.NaN : value;
        }
        return weightedAverage(credits, values);
    }

    public static double weightedAverage(double[] credits, double[] values) {
        if (credits == null || values == null || credits.length != values.length) {
            throw new IllegalArgumentException("credits and values must have equal lengths");
        }
        double weighted = 0;
        double includedCredits = 0;
        for (int i = 0; i < credits.length; i++) {
            if (credits[i] > 0 && Double.isFinite(credits[i]) && Double.isFinite(values[i])) {
                weighted += credits[i] * values[i];
                includedCredits += credits[i];
            }
        }
        return includedCredits == 0 ? Double.NaN : weighted / includedCredits;
    }
}
