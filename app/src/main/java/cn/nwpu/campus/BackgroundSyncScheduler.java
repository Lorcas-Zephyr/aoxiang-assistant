package cn.nwpu.campus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.time.LocalDateTime;
import java.time.ZoneId;

final class BackgroundSyncScheduler {
    static final String ACTION_WAKE = "cn.nwpu.campus.action.BACKGROUND_WAKE";
    static final String TARGET_BUS_REMINDER = "bus_departure";
    private static final int REQUEST_CODE = 1005;

    private BackgroundSyncScheduler() {}

    static void schedule(Context context) {
        schedule(context, 1500L);
    }

    static void schedule(Context context, long minimumDelayMillis) {
        Context app = context.getApplicationContext();
        SharedPreferences store = app.getSharedPreferences("campus_private", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        boolean exactAlarmAllowed = BackgroundPermissionUtils.canScheduleExactAlarms(app);
        // An inexact alarm cannot grant permission to start a foreground service.
        // Keep network-fee HTTP work in a system job when exact alarms are unavailable.
        if (!exactAlarmAllowed && store.getBoolean(NetworkFeeSync.KEY_READY, false)
                && isEnabled(store, NetworkFeeSync.TARGET)) {
            long last = store.getLong("auto_last_" + NetworkFeeSync.TARGET, 0L);
            long dueAt = last == 0L ? now : last + intervalMillis(store, NetworkFeeSync.TARGET);
            NetworkFeeJobService.schedule(app, Math.max(dueAt, now + minimumDelayMillis));
        } else {
            NetworkFeeJobService.cancel(app);
        }
        NextUpdate next = nextUpdate(app, store, now, exactAlarmAllowed);
        if (next == null) {
            cancel(app);
            return;
        }
        long triggerAt = Math.max(next.dueAt, now + Math.max(1000L, minimumDelayMillis));
        AlarmManager manager = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) {
            try {
                if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(app));
                } else {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(app));
                }
            } catch (SecurityException ignored) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(app));
            }
        }
    }

    static void cancel(Context context) {
        Context app = context.getApplicationContext();
        AlarmManager manager = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) manager.cancel(pendingIntent(app));
    }

    static NextUpdate nextUpdate(Context context, SharedPreferences store, long now) {
        return nextUpdate(context, store, now, true);
    }

    private static NextUpdate nextUpdate(Context context, SharedPreferences store, long now,
                                         boolean includeNetworkFee) {
        NextUpdate next = null;
        if (hasCredentials(store)) {
            String[] targets = {"grades", "electricity", "schedule", "bus"};
            for (String target : targets) {
                if (!isEnabled(store, target)) continue;
                long last = store.getLong("auto_last_" + target, 0L);
                long dueAt = last == 0L ? now : last + intervalMillis(store, target);
                if ("electricity".equals(target)) {
                    dueAt = SyncTimePolicy.deferElectricityDueAt(dueAt, now);
                }
                if (next == null || dueAt < next.dueAt) next = new NextUpdate(target, dueAt);
            }
        }
        if (includeNetworkFee && store.getBoolean(NetworkFeeSync.KEY_READY, false)
                && isEnabled(store, NetworkFeeSync.TARGET)) {
            long last = store.getLong("auto_last_" + NetworkFeeSync.TARGET, 0L);
            long dueAt = last == 0L ? now : last + intervalMillis(store, NetworkFeeSync.TARGET);
            if (next == null || dueAt < next.dueAt) {
                next = new NextUpdate(NetworkFeeSync.TARGET, dueAt);
            }
        }
        long reminderAt = nextBusReminderAt(context, store, now);
        if (reminderAt >= 0L && (next == null || reminderAt < next.dueAt)) {
            next = new NextUpdate(TARGET_BUS_REMINDER, reminderAt);
        }
        return next;
    }

    private static long nextBusReminderAt(Context context, SharedPreferences store, long now) {
        if (!store.getBoolean("bus_departure_reminder_enabled", true)
                || (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED)) return -1L;
        long next = Long.MAX_VALUE;
        BusModels.Snapshot snapshot = BusStorage.load(store);
        for (BusModels.Reservation reservation : snapshot.reservations) {
            if (reservation.rejected()) continue;
            LocalDateTime departure = reservation.departureAt();
            if (departure == null) continue;
            long departureAt = departure.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if (departureAt < now) continue;
            String key = BusReminderPolicy.departureKey(reservation);
            if (BusStorage.isReminded(store, key)) continue;
            long leadMs = Math.max(1, store.getInt("bus_departure_reminder_minutes",
                    CampusReminderPolicy.DEFAULT_BUS_LEAD_MINUTES)) * 60_000L;
            long dueAt = Math.max(now, departureAt - leadMs);
            if (dueAt < next) next = dueAt;
        }
        return next == Long.MAX_VALUE ? -1L : next;
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, UpdateAlarmReceiver.class).setAction(ACTION_WAKE);
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static boolean hasCredentials(SharedPreferences store) {
        String credentials = store.getString("login_credentials", "");
        return PortalSessionPolicy.isAvailable(
                store.getBoolean("credentials_verified", true),
                store.getBoolean("web_session_verified", false),
                credentials != null && !credentials.isEmpty());
    }

    static boolean isEnabled(SharedPreferences store, String target) {
        String key = "auto_" + target.replace("grades", "grade") + "_enabled";
        return store.getBoolean(key, !"bus".equals(target));
    }

    static int intervalValue(SharedPreferences store, String target) {
        String prefix = "grades".equals(target) ? "grade" : target;
        int fallback = "schedule".equals(target) || "bus".equals(target) ? 60 : 10;
        if ("grade".equals(prefix)) {
            int seconds = Math.max(60, store.getInt("grade_interval_seconds", 600));
            fallback = (seconds - 1) / 60 + 1;
        }
        return Math.max(1, store.getInt(prefix + "_interval_value", fallback));
    }

    private static long intervalMillis(SharedPreferences store, String target) {
        String prefix = "grades".equals(target) ? "grade" : target;
        int value = intervalValue(store, target);
        String unit = store.getString(prefix + "_interval_unit", "分钟");
        long multiplier = "天".equals(unit) ? 86_400_000L
                : "小时".equals(unit) ? 3_600_000L : 60_000L;
        return value * multiplier;
    }

    static final class NextUpdate {
        final String target;
        final long dueAt;

        NextUpdate(String target, long dueAt) {
            this.target = target;
            this.dueAt = dueAt;
        }
    }
}
