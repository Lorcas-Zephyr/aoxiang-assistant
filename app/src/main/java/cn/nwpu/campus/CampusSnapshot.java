package cn.nwpu.campus;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/** Only these user-facing values cross the native UI boundary. */
final class CampusSnapshot {
    private static final Set<String> ARRAYS = fields("schedule_semesters schedule_courses schedule_exams grades manual_events_v1 checklists_v1");
    private static final Set<String> OBJECTS = fields("grade_class_ranks bus_snapshot");
    private static final Set<String> TEXT = fields("schedule_selected_semester schedule_theme_color schedule_view grade_right_display dark_mode_pref mochi_glass_material live_update_mode portrait_gpa electricity_alert_threshold electricity_balance net_fee_balance");
    private static final Set<String> FLAGS = fields("schedule_dark_mode mochi_monet_enabled grade_indicator_disabled grade_show_detail matters_enabled schedule_show_exams boot_auto_start grade_update_notification_enabled schedule_update_notification_enabled electricity_alert_enabled bus_status_reminder_enabled bus_departure_reminder_enabled bus_notices bus_pref_departure bus_pref_status course_reminder_enabled exam_reminder_enabled");
    private static final Set<String> TIMES = fields("auto_last_grades auto_last_schedule auto_last_electricity auto_last_network_fee auto_last_bus last_success_grades last_success_schedule last_success_electricity last_success_network_fee last_success_bus net_fee_updated bus_last_sync");
    private static final Set<String> NUMBERS = fields("startup_tab course_reminder_minutes exam_reminder_minutes bus_departure_reminder_minutes");
    static {
        for (String prefix : fields("grade schedule electricity bus network_fee")) {
            FLAGS.add("auto_" + prefix + "_enabled");
            FLAGS.add("show_" + prefix + "_collection_web");
            NUMBERS.add(prefix + "_interval_value");
            TEXT.add(prefix + "_interval_unit");
        }
    }
    private static Set<String> fields(String names) { return new HashSet<>(Arrays.asList(names.split(" "))); }
    static boolean visible(String key) {
        return ARRAYS.contains(key) || OBJECTS.contains(key) || TEXT.contains(key) || FLAGS.contains(key)
                || TIMES.contains(key) || NUMBERS.contains(key) || "electricity_balance_source".equals(key)
                || "bus_no".equals(key) || StudentProfile.KEY.equals(key) || "credentials_verified".equals(key) || "grade_interval_seconds".equals(key);
    }
    static void apply(SharedPreferences store, JSONObject changes) throws JSONException {
        SharedPreferences.Editor edit = store.edit();
        Iterator<String> keys = changes.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (ARRAYS.contains(key)) {
                JSONArray rows = changes.getJSONArray(key);
                for (int i = 0; i < rows.length(); i++) rows.getJSONObject(i);
                edit.putString(key, rows.toString());
            } else if (OBJECTS.contains(key)) edit.putString(key, changes.getJSONObject(key).toString());
            else if (FLAGS.contains(key)) edit.putBoolean(key, changes.getBoolean(key));
            else if (NUMBERS.contains(key)) edit.putInt(key, changes.getInt(key));
            else if (TIMES.contains(key)) edit.putLong(key, changes.getLong(key));
            else if (TEXT.contains(key)) {
                if (changes.isNull(key)) edit.remove(key);
                else edit.putString(key, changes.getString(key));
            } else throw new JSONException("无效字段");
        }
        if (changes.has("electricity_balance")) edit.putString("electricity_balance_source", "https://yktapp.nwpu.edu.cn/plat/shouyeUser");
        if (changes.has("grades")) edit.remove(GradeNotificationGate.PREF_KEY);
        if (changes.has("matters_enabled") && !changes.getBoolean("matters_enabled")
                && changes.optInt("startup_tab", store.getInt("startup_tab", 0)) == 5) edit.putInt("startup_tab", 0);
        edit.apply();
    }
}
