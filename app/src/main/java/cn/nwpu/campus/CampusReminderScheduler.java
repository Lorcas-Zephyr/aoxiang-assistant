package cn.nwpu.campus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 统一调度课程上课、考试与校车发车的 Live Update 实时提醒闹钟。
 */
final class CampusReminderScheduler {
    private static final int REQUEST_CODE = 4201;

    private CampusReminderScheduler() {}

    static int syncAndSchedule(Context context) {
        if (context == null) return 0;
        Context app = context.getApplicationContext();
        SharedPreferences store = app.getSharedPreferences("campus_private", Context.MODE_PRIVATE);
        LiveUpdateNotifier.ensureChannel(app);

        long now = System.currentTimeMillis();
        boolean courseEnabled = store.getBoolean("course_reminder_enabled", true);
        int courseLead = store.getInt("course_reminder_minutes",
                CampusReminderPolicy.DEFAULT_COURSE_LEAD_MINUTES);
        boolean examEnabled = store.getBoolean("exam_reminder_enabled", true);
        int examLead = store.getInt("exam_reminder_minutes",
                CampusReminderPolicy.DEFAULT_EXAM_LEAD_MINUTES);
        boolean busEnabled = store.getBoolean("bus_notices", true)
                && store.getBoolean("bus_departure_reminder_enabled", true);
        int busLead = store.getInt("bus_departure_reminder_minutes",
                CampusReminderPolicy.DEFAULT_BUS_LEAD_MINUTES);

        List<CampusReminderPolicy.ReminderEvent> events = CampusReminderPolicy.collectUpcoming(
                ScheduleStorage.loadSemesters(store),
                ScheduleStorage.loadSelectedSemester(store),
                ScheduleStorage.loadCourses(store),
                ExamStorage.load(store),
                BusStorage.load(store),
                courseEnabled,
                courseLead,
                examEnabled,
                examLead,
                busEnabled,
                busLead,
                now,
                ZoneId.systemDefault());

        Set<Integer> activeIds = new HashSet<>();
        int posted = 0;
        for (CampusReminderPolicy.ReminderEvent event : events) {
            if (!event.isActive(now)) continue;
            if (LiveUpdateNotifier.isDismissed(store, event.key)) continue;
            if (LiveUpdateNotifier.post(app, store, event, now)) {
                activeIds.add(LiveUpdateNotifier.notificationIdFor(event.key));
                posted++;
            }
        }
        LiveUpdateNotifier.reconcileActive(app, store, activeIds);

        long nextAt = CampusReminderPolicy.nextAlarmAt(events, now);
        scheduleAlarm(app, nextAt, now);
        return posted;
    }

    static void cancel(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        AlarmManager manager = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) manager.cancel(tickPendingIntent(app));
    }

    private static void scheduleAlarm(Context app, long triggerAt, long now) {
        AlarmManager manager = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        PendingIntent pending = tickPendingIntent(app);
        if (triggerAt <= 0L) {
            manager.cancel(pending);
            return;
        }
        long safeAt = Math.max(triggerAt, now + 5_000L);
        try {
            if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeAt, pending);
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeAt, pending);
            }
        } catch (SecurityException ignored) {
            try {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeAt, pending);
            } catch (Exception ignoredAgain) {}
        } catch (Exception ignored) {
            try {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeAt, pending);
            } catch (Exception ignoredAgain) {}
        }
    }

    private static PendingIntent tickPendingIntent(Context app) {
        Intent intent = new Intent(app, CampusReminderReceiver.class)
                .setAction(CampusReminderReceiver.ACTION_TICK);
        return PendingIntent.getBroadcast(app, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
