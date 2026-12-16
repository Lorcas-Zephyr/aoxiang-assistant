package cn.nwpu.campus;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Deduplicates a grade-change notification when foreground and background sync overlap. */
final class GradeNotificationGate {
    static final String PREF_KEY = "grade_notification_last_snapshot";
    private static final Object LOCK = new Object();

    private GradeNotificationGate() {}

    static List<String> changes(List<GradeRecord> before, List<GradeRecord> after) {
        List<UpdateDiff.Item> previous = items(before);
        List<UpdateDiff.Item> current = items(after);
        if (previous.isEmpty() || current.isEmpty()) return Collections.emptyList();
        return UpdateDiff.changedNames(previous, current);
    }

    private static List<UpdateDiff.Item> items(List<GradeRecord> rows) {
        List<UpdateDiff.Item> items = new ArrayList<>();
        for (GradeRecord grade : GradeRecord.keepHighest(rows)) {
            items.add(new UpdateDiff.Item(grade.diffKey(), grade.course, grade.diffSignature()));
        }
        return items;
    }

    // The HTML fallback may only contain the currently expanded term.
    static boolean coversSavedCourses(String saved, JSONArray rows) {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONArray cells = rows.optJSONArray(i);
            if (cells != null && cells.length() >= 4) keys.add(GradeRecord.normalizeCourseName(cells.optString(0)));
        }
        try {
            JSONArray previous = new JSONArray(saved);
            for (int i = 0; i < previous.length(); i++) {
                String key = GradeRecord.normalizeCourseName(previous.getJSONObject(i).optString("course"));
                if (!key.isEmpty() && !keys.contains(key)) return false;
            }
        } catch (Exception ignored) { /* no usable baseline */ }
        return true;
    }

    static boolean claim(SharedPreferences store, List<GradeRecord> grades) {
        String current = fingerprint(grades);
        if (current.isEmpty()) return false;
        synchronized (LOCK) {
            String previous = store.getString(PREF_KEY, "");
            if (!isNewSnapshot(previous, current)) return false;
            // apply updates the in-memory preference atomically before returning and avoids
            // blocking the UI thread while Android flushes the small fingerprint to disk.
            store.edit().putString(PREF_KEY, current).apply();
            return true;
        }
    }

    static boolean isNewSnapshot(String previous, String current) {
        return current != null && !current.isEmpty() && !current.equals(previous);
    }

    static String fingerprint(List<GradeRecord> grades) {
        if (grades == null || grades.isEmpty()) return "";
        List<String> rows = new ArrayList<>();
        for (GradeRecord grade : GradeRecord.keepHighest(grades)) {
            if (grade == null || grade.diffKey().isEmpty()) continue;
            rows.add(grade.diffKey() + "=" + grade.diffSignature());
        }
        if (rows.isEmpty()) return "";
        Collections.sort(rows);
        String canonical = String.join("\n", rows);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            char[] hex = new char[digest.length * 2];
            final char[] alphabet = "0123456789abcdef".toCharArray();
            for (int i = 0; i < digest.length; i++) {
                int value = digest[i] & 0xff;
                hex[i * 2] = alphabet[value >>> 4];
                hex[i * 2 + 1] = alphabet[value & 0x0f];
            }
            return new String(hex);
        } catch (Exception ignored) {
            return Integer.toHexString(canonical.hashCode());
        }
    }
}
