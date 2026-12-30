package cn.nwpu.campus;

import android.content.SharedPreferences;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SyncPreferencesTest {
    private final Map<String, Object> values = new HashMap<>();
    private final SharedPreferences store = (SharedPreferences) Proxy.newProxyInstance(
            SharedPreferences.class.getClassLoader(), new Class<?>[]{SharedPreferences.class},
            (proxy, method, args) -> values.getOrDefault(args[0], args[1]));

    @Test public void defaultIntervalsMatchPreUpgradeSettings() {
        for (String target : new String[]{"grades", "electricity", "network_fee", "schedule"}) {
            assertTrue(BackgroundSyncScheduler.isEnabled(store, target));
            assertEquals("schedule".equals(target) ? 60 : 10,
                    BackgroundSyncScheduler.intervalValue(store, target));
        }
        assertFalse(BackgroundSyncScheduler.isEnabled(store, "bus"));
        assertEquals(60, BackgroundSyncScheduler.intervalValue(store, "bus"));
    }

    @Test public void legacyIntervalsAndExplicitChoicesSurviveUpgrade() {
        values.put("grade_interval_seconds", 901);
        assertEquals(16, BackgroundSyncScheduler.intervalValue(store, "grades"));
        values.put("grade_interval_value", 7);
        values.put("auto_grade_enabled", false);
        values.put("auto_bus_enabled", true);
        assertEquals(7, BackgroundSyncScheduler.intervalValue(store, "grades"));
        assertFalse(BackgroundSyncScheduler.isEnabled(store, "grades"));
        assertTrue(BackgroundSyncScheduler.isEnabled(store, "bus"));
    }
}
