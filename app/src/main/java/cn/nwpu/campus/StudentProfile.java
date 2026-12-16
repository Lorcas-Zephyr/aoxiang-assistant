package cn.nwpu.campus;

import android.content.SharedPreferences;
import org.json.JSONObject;

/** The portal owns the display name; missing optional data must not erase it. */
final class StudentProfile {
    static final String KEY = "student_name";

    private StudentProfile() {}

    static boolean missing(SharedPreferences store) {
        return store.getString(KEY, "").isEmpty();
    }

    static void fillFromGrades(SharedPreferences store, JSONObject payload) {
        if (!missing(store)) return;
        String name = PortalApiParsers.studentProfileName(payload.opt("studentProfile"));
        if (name.isEmpty()) name = PortalApiParsers.studentName(payload.opt("gradeResponses"));
        if (!name.isEmpty()) store.edit().putString(KEY, name).apply();
    }

    static void updateFromSchedule(SharedPreferences store, JSONObject schedule) {
        String name = PortalApiParsers.cleanStudentName(schedule.opt("profileName"));
        if (!name.isEmpty() && !name.equals(store.getString(KEY, ""))) {
            store.edit().putString(KEY, name).apply();
        }
    }
}
