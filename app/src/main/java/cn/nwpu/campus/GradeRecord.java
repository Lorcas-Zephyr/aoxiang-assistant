package cn.nwpu.campus;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class GradeRecord {
    String course;
    String category;
    String detail;
    double credits;
    Double point;
    Double score;
    /** 非百分制原始等级文本（如 P / NP / 通过 / 不通过 / 优秀）。 */
    String gradeText = "";
    /** 教务系统内部课程 ID，用于匹配教学班排名；旧数据与页面采集为空。 */
    String courseId = "";
    String publishedAt = "";
    String semesterStart = "";
    String gradeId = "";
    long firstSeenAt;

    // `published` is a visibility flag. Creation, audit and semester dates
    // also have separate meanings and must never become publication times.
    private static final String[] PUBLICATION_KEYS = {
            "publishedAt", "publishTime", "publishDate", "publishedTime", "publishedDate",
            "publishDateTime", "publishedDateTime", "gradePublishTime", "gradePublishDate",
            "releaseTime", "releasedAt", "announcementTime", "announceTime", "成绩发布时间",
            "公布时间", "发布时间", "出分时间", "gradeDate", "resultTime", "scoreTime", "scoreDate"
    };
    private static final Pattern DATE_VALUE = Pattern.compile(
            "(?:\\d{10}|\\d{13}|\\d{4}[-./年]\\d{1,2}[-./月]\\d{1,2}日?(?:[T ]\\d{1,2}:\\d{2}(?::\\d{2}(?:\\.\\d+)?)?(?:Z|[+-]\\d{2}:?\\d{2})?)?)");

    static String publication(JSONObject object) {
        for (String key : PUBLICATION_KEYS) {
            String date = cleanDate(object.opt(key));
            if (!date.isEmpty()) return date;
        }
        return "";
    }

    private static String cleanDate(Object raw) {
        if (!(raw instanceof String || raw instanceof Number)) return "";
        String value = raw.toString().trim();
        return DATE_VALUE.matcher(value).matches() ? value : "";
    }

    static void mergeChronology(List<GradeRecord> previous, List<GradeRecord> next, long now) {
        Map<String, GradeRecord> saved = new LinkedHashMap<>();
        for (GradeRecord old : keepHighest(previous)) saved.put(old.diffKey(), old);
        for (GradeRecord row : next) {
            GradeRecord old = saved.get(row.diffKey());
            if (old == null || (!old.gradeId.isEmpty() && !row.gradeId.isEmpty()
                    && !row.gradeId.equals(old.gradeId))) {
                // First import is a historical baseline, not a batch of new results.
                if (!saved.isEmpty()) row.firstSeenAt = now;
                continue;
            }
            row.firstSeenAt = old.firstSeenAt;
            if (row.publishedAt.isEmpty()) row.publishedAt = old.publishedAt;
            if (row.semesterStart.isEmpty()) row.semesterStart = old.semesterStart;
            if (row.gradeId.isEmpty()) row.gradeId = old.gradeId;
        }
    }

    GradeRecord(String course, double credits, Double point, Double score, String category, String detail) {
        this.course = course;
        this.credits = credits;
        this.point = point;
        this.score = score;
        this.category = category;
        this.detail = detail;
    }

    String pointText() {
        return point == null || !Double.isFinite(point) ? "--" : String.format(Locale.US, "%.1f", point);
    }

    String scoreText() {
        return score == null ? "--" : String.format(Locale.US, "%.0f", score);
    }

    /** Values used for change detection, independent of portal formatting. */
    String diffKey() {
        return normalizeCourseName(course);
    }

    String diffSignature() {
        // Component-score markup can be reformatted or reordered by the portal on every
        // fetch. Only stable final grade fields participate in update notifications.
        String base = diffKey() + "|" + numberSignature(credits) + "|"
                + numberSignature(point) + "|" + numberSignature(score);
        return gradeText == null || gradeText.isEmpty() ? base : base + "|" + gradeText;
    }

    JSONObject json() {
        JSONObject object = new JSONObject();
        try {
            object.put("course", course)
                    .put("credits", credits)
                    .put("point", point == null ? JSONObject.NULL : point)
                    .put("score", score == null ? JSONObject.NULL : score)
                    .put("category", category)
                    .put("detail", detail)
                    .put("courseId", courseId)
                    .put("publishedAt", publishedAt)
                    .put("firstSeenAt", firstSeenAt)
                    .put("semesterStart", semesterStart)
                    .put("gradeId", gradeId);
            if (gradeText != null && !gradeText.isEmpty()) object.put("gradeText", gradeText);
        } catch (Exception ignored) {}
        return object;
    }

    static GradeRecord from(JSONObject object) {
        GradeRecord record = new GradeRecord(
                object.optString("course"),
                object.optDouble("credits", 0),
                object.isNull("point") ? null : object.optDouble("point"),
                object.isNull("score") ? null : object.optDouble("score"),
                object.optString("category", "课程"),
                cleanDetail(object.optString("detail", ""))
        );
        record.gradeText = cleanGradeText(object.optString("gradeText", ""), record.score);
        record.courseId = object.optString("courseId", "");
        record.publishedAt = publication(object);
        record.firstSeenAt = object.optLong("firstSeenAt", 0L);
        record.semesterStart = object.optString("semesterStart", "");
        record.gradeId = object.optString("gradeId", "");
        return record;
    }

    static GradeRecord from(JSONArray cells) {
        String course = cells.optString(0);
        double credits = parse(cells.optString(1));
        double point = parse(cells.optString(2));
        String rawScore = cells.optString(3, "");
        double score = parse(rawScore);
        GradeRecord record = new GradeRecord(course, Double.isNaN(credits) ? 0 : credits,
                Double.isNaN(point) ? null : point, Double.isNaN(score) ? null : score,
                "课程", cleanDetail(cells.optString(4)));
        record.gradeText = cleanGradeText(rawScore, record.score);
        // 第 6 格为课程 ID；页面采集的旧行没有该格。
        record.courseId = cells.optString(5);
        record.publishedAt = cleanDate(cells.opt(6));
        record.semesterStart = cells.optString(7, "");
        record.gradeId = cells.optString(8, "");
        return record;
    }

    static List<GradeRecord> keepHighest(List<GradeRecord> records) {
        Map<String, GradeRecord> bestByCourse = new LinkedHashMap<>();
        for (GradeRecord candidate : records) {
            if (candidate == null) continue;
            String key = normalizeCourseName(candidate.course);
            if (key.isEmpty()) continue;
            GradeRecord current = bestByCourse.get(key);
            if (current == null || isHigher(candidate, current)) bestByCourse.put(key, candidate);
        }
        return new ArrayList<>(bestByCourse.values());
    }

    static String normalizeCourseName(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String cleanDetail(String raw) {
        String value = raw == null ? "" : raw;
        // The grade endpoint returns escaped HTML spans for the component scores.
        for (int pass = 0; pass < 2; pass++) {
            value = value.replace("&nbsp;", " ")
                    .replace("&quot;", "\"")
                    .replace("&#39;", "'")
                    .replace("&#x27;", "'")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&amp;", "&");
            value = value.replaceAll("(?i)<br\\s*/?>", " ")
                    .replaceAll("(?s)<[^>]*>", " ");
        }
        return value.replace("\\n", " ").replace("\\r", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static String cleanGradeText(String raw, Double parsedScore) {
        if (parsedScore != null || raw == null) return "";
        String value = raw.trim();
        if (value.isEmpty() || "--".equals(value) || "-".equals(value)
                || "null".equalsIgnoreCase(value) || "undefined".equalsIgnoreCase(value)) {
            return "";
        }
        return value;
    }

    private static int passFailRank(String text) {
        if (text == null) return 0;
        String upper = text.trim().toUpperCase(Locale.ROOT);
        if (upper.equals("P") || upper.equals("PASS") || upper.equals("通过") || upper.equals("合格")) return 2;
        if (upper.equals("NP") || upper.equals("N/P") || upper.equals("NO PASS")
                || upper.equals("FAIL") || upper.equals("不通过") || upper.equals("不合格")) return 1;
        return 0;
    }

    private static boolean isHigher(GradeRecord candidate, GradeRecord current) {
        if (candidate.score != null || current.score != null) {
            if (candidate.score == null) return false;
            if (current.score == null) return true;
            int scoreComparison = Double.compare(candidate.score, current.score);
            if (scoreComparison != 0) return scoreComparison > 0;
        }
        if (candidate.point != null || current.point != null) {
            if (candidate.point == null) return false;
            if (current.point == null) return true;
            int pointComparison = Double.compare(candidate.point, current.point);
            if (pointComparison != 0) return pointComparison > 0;
        }
        return passFailRank(candidate.gradeText) > passFailRank(current.gradeText);
    }

    private static String numberSignature(Double value) {
        return value == null ? "" : String.format(Locale.US, "%.6f", value);
    }

    private static String numberSignature(double value) {
        return String.format(Locale.US, "%.6f", value);
    }

    private static double parse(String value) {
        try {
            return Double.parseDouble(value.replaceAll("[^0-9.\\-]", ""));
        } catch (Exception ignored) {
            return Double.NaN;
        }
    }
}
