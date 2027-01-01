package cn.nwpu.campus;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;

import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 统一的 Android 16 Live Updates（实时更新 / 灵动岛）推送器，
 * 服务于课程上课提醒、考试提醒与校车发车提醒；无进度条与倒计时，仅显示开始时间与精简地点，
 * 结束后 5 分钟自动收起。同时写入 HyperOS 超级岛左右双侧扩展参数以支持双侧分布。
 */
final class LiveUpdateNotifier {
    static final String CHANNEL_ID = "live_updates";
    static final String PREF_MODE = "live_update_mode";
    static final String MODE_DEFAULT = "default";
    static final String MODE_NORMAL = "normal";
    static final String MODE_ISLAND = "island";
    private static final String TEST_EVENT_KEY = "test:live_update_preview";
    private static final String EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing";
    private static final String EXTRA_MIUI_FOCUS_PARAM = "miui.focus.param";
    private static final String EXTRA_MIUI_FOCUS_PICS = "miui.focus.pics";
    private static final String KEY_FOCUS_PIC_ICON = "miui.focus.pic_campus_icon";
    private static final String PREF_ACTIVE_IDS = "live_update_active_ids";
    private static final String PREF_DISMISSED_KEYS = "live_update_dismissed_keys";
    private static final int ID_BASE = 4100;
    private static final int ID_SPAN = 900;

    private LiveUpdateNotifier() {}

    static String normalizeMode(String raw) {
        if (MODE_NORMAL.equals(raw)) return MODE_NORMAL;
        if (MODE_ISLAND.equals(raw)) return MODE_ISLAND;
        return MODE_DEFAULT;
    }

    static String loadMode(SharedPreferences store) {
        if (store == null) return MODE_DEFAULT;
        return normalizeMode(store.getString(PREF_MODE, MODE_DEFAULT));
    }

    /**
     * 判断当前通知样式在当前设备上是否预期以灵动岛 / Live Updates 形态展示。
     */
    static boolean isIslandEffective(Context context, String rawMode) {
        String mode = normalizeMode(rawMode);
        if (MODE_NORMAL.equals(mode)) return false;
        if (MODE_ISLAND.equals(mode)) return true;
        if (Build.VERSION.SDK_INT >= 36) {
            if (isHyperOsDevice()) return true;
            if (context != null) {
                NotificationManager nm = context.getSystemService(NotificationManager.class);
                if (nm != null) {
                    try {
                        return nm.canPostPromotedNotifications();
                    } catch (Exception ignored) {}
                }
            }
        }
        return false;
    }

    private static boolean isHyperOsDevice() {
        String brand = ((Build.BRAND == null ? "" : Build.BRAND) + " "
                + (Build.MANUFACTURER == null ? "" : Build.MANUFACTURER)).toLowerCase(Locale.US);
        return brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco");
    }

    static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "实时日程提醒", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("上课、考试与校车发车实时提醒");
        channel.enableVibration(true);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(channel);
    }

    static int notificationIdFor(String key) {
        int hash = key == null ? 0 : (key.hashCode() & 0x7fffffff);
        return ID_BASE + (hash % ID_SPAN);
    }

    static boolean isDismissed(SharedPreferences store, String key) {
        if (store == null || key == null) return false;
        Set<String> dismissed = store.getStringSet(PREF_DISMISSED_KEYS, null);
        return dismissed != null && dismissed.contains(key);
    }

    static void markDismissed(SharedPreferences store, String key) {
        if (store == null || key == null || key.isEmpty()) return;
        Set<String> prev = store.getStringSet(PREF_DISMISSED_KEYS, null);
        Set<String> next = prev == null ? new HashSet<>() : new HashSet<>(prev);
        if (next.size() >= 48) next.clear();
        next.add(key);
        store.edit().putStringSet(PREF_DISMISSED_KEYS, next).apply();
    }

    static void clearDismissed(SharedPreferences store, String key) {
        if (store == null || key == null || key.isEmpty()) return;
        Set<String> prev = store.getStringSet(PREF_DISMISSED_KEYS, null);
        if (prev == null || !prev.contains(key)) return;
        Set<String> next = new HashSet<>(prev);
        next.remove(key);
        store.edit().putStringSet(PREF_DISMISSED_KEYS, next).apply();
    }

    static boolean post(Context context, SharedPreferences store,
                        CampusReminderPolicy.ReminderEvent event, long now) {
        return postInternal(context, store, event, now, loadMode(store), false);
    }

    static boolean postTest(Context context, SharedPreferences store, String modeOverride) {
        if (context == null || store == null) return false;
        clearDismissed(store, TEST_EVENT_KEY);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.cancel(notificationIdFor(TEST_EVENT_KEY));
        }
        long now = System.currentTimeMillis();
        LocalTime sampleTime = Instant.ofEpochMilli(now + 15L * 60_000L)
                .atZone(ZoneId.systemDefault())
                .toLocalTime();
        String clock = String.format(Locale.US, "%02d:%02d", sampleTime.getHour(), sampleTime.getMinute());
        CampusReminderPolicy.ReminderEvent sample = new CampusReminderPolicy.ReminderEvent(
                TEST_EVENT_KEY,
                CampusReminderPolicy.KIND_COURSE,
                "测试课程提醒",
                clock,
                "教西C3-103",
                now + 15L * 60_000L,
                now + 2L * 60_000L,
                15L * 60_000L,
                1);
        String mode = (modeOverride == null || modeOverride.isEmpty())
                ? loadMode(store)
                : normalizeMode(modeOverride);
        return postInternal(context, store, sample, now, mode, true);
    }

    private static boolean postInternal(Context context, SharedPreferences store,
                                        CampusReminderPolicy.ReminderEvent event, long now,
                                        String rawMode, boolean isTest) {
        if (context == null || store == null || event == null) return false;
        if (!isTest && isDismissed(store, event.key)) return false;
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return false;
        ensureChannel(context);

        String mode = normalizeMode(rawMode);
        boolean normalOnly = MODE_NORMAL.equals(mode);

        int id = notificationIdFor(event.key);
        int accentColor = resolveAccentColor(context, store);
        int iconRes = iconForKind(event.kind);
        Icon whiteIcon = Icon.createWithResource(context, iconRes);
        String leftText = CampusReminderPolicy.islandLeftText(event);
        String rightText = CampusReminderPolicy.islandRightText(event);
        String chipText = CampusReminderPolicy.shortChipText(event);
        String title = CampusReminderPolicy.expandedTitle(event);
        String text = CampusReminderPolicy.expandedText(event);
        String subText = kindBadge(event.kind);

        Intent openIntent = new Intent(context, MainActivity.class)
                .putExtra("start_tab", event.targetTab)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPending = PendingIntent.getActivity(context, id, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);

        builder.setSmallIcon(whiteIcon)
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(subText)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_EVENT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(accentColor)
                .setOnlyAlertOnce(!isTest)
                .setUsesChronometer(false)
                .setContentIntent(contentPending);

        if (normalOnly) {
            builder.setOngoing(false)
                    .setAutoCancel(true)
                    .setShowWhen(true);
        } else {
            Intent dismissIntent = new Intent(context, CampusReminderReceiver.class)
                    .setAction(CampusReminderReceiver.ACTION_DISMISS)
                    .setData(Uri.parse("aoxiang://liveupdate/" + Uri.encode(event.key)))
                    .putExtra(CampusReminderReceiver.EXTRA_EVENT_KEY, event.key)
                    .putExtra(CampusReminderReceiver.EXTRA_NOTIFICATION_ID, id);
            PendingIntent dismissPending = PendingIntent.getBroadcast(context, id + 1000, dismissIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            builder.setOngoing(true)
                    .setAutoCancel(false)
                    .setShowWhen(false)
                    .addAction(new Notification.Action.Builder(
                            Icon.createWithResource(context, R.drawable.ic_arrow_back),
                            "关闭提醒",
                            dismissPending).build());

            Bundle extras = new Bundle();
            if (Build.VERSION.SDK_INT >= 36) {
                extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true);
                builder.setShortCriticalText(chipText);
            } else if (MODE_ISLAND.equals(mode)) {
                extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true);
            }
            String focusParam = buildHyperIslandParam(leftText, rightText, title, text, accentColor);
            if (focusParam != null) {
                extras.putString(EXTRA_MIUI_FOCUS_PARAM, focusParam);
                Bundle pics = new Bundle();
                pics.putParcelable(KEY_FOCUS_PIC_ICON, whiteIcon);
                extras.putBundle(EXTRA_MIUI_FOCUS_PICS, pics);
            }
            builder.addExtras(extras);
        }

        long timeoutMs = isTest ? 2L * 60_000L : (event.windowEndMillis() - now);
        if (Build.VERSION.SDK_INT >= 26 && timeoutMs > 0L) {
            builder.setTimeoutAfter(Math.max(15_000L, timeoutMs));
        }

        manager.notify(id, builder.build());
        if (!isTest) rememberActiveId(store, id);
        return true;
    }

    /**
     * 构建 HyperOS 超级岛左右双侧布局参数：
     * 左侧为 imageTextInfoLeft（图标 + 上课/考试时间或「即将发车」），右侧为 textInfo（精简地点或发车时间）。
     * 未授予小米焦点通知通道时系统会自动忽略此字段并走标准 Android 16 Live Updates。
     */
    private static String buildHyperIslandParam(String leftText, String rightText,
                                                String title, String content, int accentColor) {
        try {
            String hexAccent = String.format(Locale.US, "#%06X", accentColor & 0xFFFFFF);
            JSONObject picInfo = new JSONObject()
                    .put("type", 1)
                    .put("pic", KEY_FOCUS_PIC_ICON);

            JSONObject leftTextInfo = new JSONObject()
                    .put("title", leftText)
                    .put("narrowFontMode", true);

            JSONObject imageTextInfoLeft = new JSONObject()
                    .put("type", 1)
                    .put("picInfo", picInfo)
                    .put("textInfo", leftTextInfo);

            JSONObject rightTextInfo = new JSONObject()
                    .put("title", rightText.isEmpty() ? leftText : rightText)
                    .put("narrowFontMode", true);

            JSONObject bigIslandArea = new JSONObject()
                    .put("imageTextInfoLeft", imageTextInfoLeft)
                    .put("textInfo", rightTextInfo);

            JSONObject smallIslandArea = new JSONObject()
                    .put("picInfo", picInfo);

            JSONObject paramIsland = new JSONObject()
                    .put("islandProperty", 1)
                    .put("highlightColor", hexAccent)
                    .put("bigIslandArea", bigIslandArea)
                    .put("smallIslandArea", smallIslandArea);

            JSONObject paramV2 = new JSONObject()
                    .put("protocol", 1)
                    .put("business", "campus_reminder")
                    .put("enableFloat", true)
                    .put("updatable", true)
                    .put("ticker", title)
                    .put("title", title)
                    .put("content", content)
                    .put("param_island", paramIsland);

            return new JSONObject().put("param_v2", paramV2).toString();
        } catch (Exception ignored) {
            return null;
        }
    }

    static void cancel(Context context, SharedPreferences store, int id) {
        if (context == null) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) manager.cancel(id);
        if (store != null) forgetActiveId(store, id);
    }

    static void cancelAllActive(Context context, SharedPreferences store) {
        if (context == null || store == null) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        Set<String> prev = store.getStringSet(PREF_ACTIVE_IDS, null);
        if (prev != null && manager != null) {
            for (String raw : prev) {
                try {
                    manager.cancel(Integer.parseInt(raw));
                } catch (NumberFormatException ignored) {}
            }
        }
        store.edit().putStringSet(PREF_ACTIVE_IDS, new HashSet<>()).apply();
    }

    static void reconcileActive(Context context, SharedPreferences store, Set<Integer> currentActiveIds) {
        if (context == null || store == null) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        Set<String> prev = store.getStringSet(PREF_ACTIVE_IDS, null);
        if (prev != null && manager != null) {
            for (String raw : prev) {
                try {
                    int id = Integer.parseInt(raw);
                    if (!currentActiveIds.contains(id)) manager.cancel(id);
                } catch (NumberFormatException ignored) {}
            }
        }
        Set<String> next = new HashSet<>();
        for (Integer id : currentActiveIds) next.add(String.valueOf(id));
        store.edit().putStringSet(PREF_ACTIVE_IDS, next).apply();
    }

    private static void rememberActiveId(SharedPreferences store, int id) {
        Set<String> prev = store.getStringSet(PREF_ACTIVE_IDS, null);
        Set<String> next = prev == null ? new HashSet<>() : new HashSet<>(prev);
        next.add(String.valueOf(id));
        store.edit().putStringSet(PREF_ACTIVE_IDS, next).apply();
    }

    private static void forgetActiveId(SharedPreferences store, int id) {
        Set<String> prev = store.getStringSet(PREF_ACTIVE_IDS, null);
        if (prev == null) return;
        Set<String> next = new HashSet<>(prev);
        next.remove(String.valueOf(id));
        store.edit().putStringSet(PREF_ACTIVE_IDS, next).apply();
    }

    private static int iconForKind(String kind) {
        if (CampusReminderPolicy.KIND_BUS.equals(kind)) return R.drawable.ic_notify_bus;
        if (CampusReminderPolicy.KIND_EXAM.equals(kind)) return R.drawable.ic_notify_exam;
        return R.drawable.ic_notify_course;
    }

    private static String kindBadge(String kind) {
        if (CampusReminderPolicy.KIND_BUS.equals(kind)) return "校车";
        if (CampusReminderPolicy.KIND_EXAM.equals(kind)) return "考试";
        return "课程";
    }

    private static int resolveAccentColor(Context context, SharedPreferences store) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && store.getBoolean("mochi_monet_enabled", false)) {
            try {
                return context.getColor(android.R.color.system_accent1_500);
            } catch (Exception ignored) {}
        }
        try {
            return Color.parseColor(ScheduleStorage.loadThemeColor(store));
        } catch (Exception ignored) {
            return Color.parseColor(ScheduleModels.DEFAULT_THEME_COLOR);
        }
    }
}
