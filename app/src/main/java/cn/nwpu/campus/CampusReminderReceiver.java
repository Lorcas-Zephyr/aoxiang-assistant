package cn.nwpu.campus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * 接收课程/考试/校车实时更新（Live Updates）的定时触发、每分钟进度刷新与手动关闭动作。
 */
public class CampusReminderReceiver extends BroadcastReceiver {
    static final String ACTION_TICK = "cn.nwpu.campus.action.LIVE_REMINDER_TICK";
    static final String ACTION_DISMISS = "cn.nwpu.campus.action.LIVE_REMINDER_DISMISS";
    static final String EXTRA_EVENT_KEY = "event_key";
    static final String EXTRA_NOTIFICATION_ID = "notification_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (ACTION_DISMISS.equals(action)) {
            SharedPreferences store = context.getSharedPreferences("campus_private", Context.MODE_PRIVATE);
            String key = intent.getStringExtra(EXTRA_EVENT_KEY);
            int id = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1);
            if (key != null && !key.isEmpty()) {
                LiveUpdateNotifier.markDismissed(store, key);
                if (id < 0) id = LiveUpdateNotifier.notificationIdFor(key);
            }
            if (id >= 0) LiveUpdateNotifier.cancel(context, store, id);
            CampusReminderScheduler.syncAndSchedule(context);
            return;
        }
        if (ACTION_TICK.equals(action)) {
            CampusReminderScheduler.syncAndSchedule(context);
        }
    }
}
