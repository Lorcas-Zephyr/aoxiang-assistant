package cn.nwpu.campus;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class ScheduleStorage {
    private ScheduleStorage() {}

    public static final String KEY_SEMESTERS = "schedule_semesters";
    public static final String KEY_COURSES = "schedule_courses";
    public static final String KEY_SELECTED_SEMESTER = "schedule_selected_semester";
    public static final String KEY_THEME_COLOR = "schedule_theme_color";
    public static final String KEY_DARK_MODE = "schedule_dark_mode";
    public static final String KEY_DARK_MODE_PREF = "dark_mode_pref";

    public static List<ScheduleModels.Semester> loadSemesters(SharedPreferences store) {
        List<ScheduleModels.Semester> semesters = new ArrayList<>();
        try {
            String raw = store.getString(KEY_SEMESTERS, "");
            if (raw == null || raw.isEmpty()) return semesters;
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item != null) semesters.add(ScheduleModels.Semester.from(item));
            }
        } catch (Exception ignored) {}
        return semesters;
    }

    public static void saveSemesters(SharedPreferences store, List<ScheduleModels.Semester> semesters) {
        try {
            JSONArray array = new JSONArray();
            for (ScheduleModels.Semester semester : semesters) array.put(semester.json());
            store.edit().putString(KEY_SEMESTERS, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static List<ScheduleModels.Course> loadCourses(SharedPreferences store) {
        List<ScheduleModels.Course> courses = new ArrayList<>();
        try {
            String raw = store.getString(KEY_COURSES, "");
            if (raw == null || raw.isEmpty()) return courses;
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item != null) {
                    ScheduleModels.Course course = ScheduleModels.Course.from(item);
                    // Normalize schedules saved by older builds where one
                    // continuous meeting could be stored as adjacent slots.
                    course.timeSlots = ScheduleImport.mergeContinuousSlots(course.timeSlots);
                    courses.add(course);
                }
            }
        } catch (Exception ignored) {}
        return courses;
    }

    public static void saveCourses(SharedPreferences store, List<ScheduleModels.Course> courses) {
        try {
            JSONArray array = new JSONArray();
            for (ScheduleModels.Course course : courses) array.put(course.json());
            store.edit().putString(KEY_COURSES, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static String loadSelectedSemester(SharedPreferences store) {
        return store.getString(KEY_SELECTED_SEMESTER, "");
    }

    public static void saveSelectedSemester(SharedPreferences store, String semesterId) {
        store.edit().putString(KEY_SELECTED_SEMESTER, semesterId == null ? "" : semesterId).apply();
    }

    public static String loadThemeColor(SharedPreferences store) {
        return store.getString(KEY_THEME_COLOR, ScheduleModels.DEFAULT_THEME_COLOR);
    }

    public static boolean loadDarkMode(SharedPreferences store) {
        return store.getBoolean(KEY_DARK_MODE, false);
    }

    public static String loadDarkModePref(SharedPreferences store) {
        String pref = store.getString(KEY_DARK_MODE_PREF, null);
        if ("on".equals(pref) || "off".equals(pref) || "system".equals(pref)) {
            return pref;
        }
        return store.getBoolean(KEY_DARK_MODE, false) ? "on" : "off";
    }

    public static boolean isSystemDark(Context context) {
        if (context == null) return false;
        int mask = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    public static boolean resolveDarkMode(Context context, SharedPreferences store) {
        String pref = loadDarkModePref(store);
        if ("on".equals(pref)) return true;
        if ("off".equals(pref)) return false;
        return isSystemDark(context);
    }

    public static void saveTheme(SharedPreferences store, String color, boolean darkMode) {
        store.edit()
                .putString(KEY_THEME_COLOR, color)
                .putBoolean(KEY_DARK_MODE, darkMode)
                .apply();
    }
}
