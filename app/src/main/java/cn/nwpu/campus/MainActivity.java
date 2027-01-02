package cn.nwpu.campus;

import android.annotation.SuppressLint;
import androidx.activity.ComponentActivity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebStorage;
import android.widget.Button;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.text.DecimalFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Locale;
import java.util.Set;
import java.time.LocalDateTime;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class MainActivity extends ComponentActivity {
    private static final String TAG = "AoxiangAssistant";
    private static final String EDUCATION_SSO = "https://jwxt.nwpu.edu.cn/student/sso-login";
    private static final String STUDENT_PORTRAIT =
            "https://jwxt.nwpu.edu.cn/student/for-std/student-portrait";
    private static final String ELECTRICITY_HOME = "https://yktapp.nwpu.edu.cn/plat/shouyeUser";
    private static final String ELECTRICITY_SSO = "https://yktapp.nwpu.edu.cn/berserker-auth/cas/login/supwisdom?targetUrl=https%3A%2F%2Fyktapp.nwpu.edu.cn%2Fplat";
    private static final String EXTRA_START_TAB = "start_tab";
    private static final String SERVICE_CHANNEL = "background_sync";
    private static final String GRADE_CHANNEL = "grade_updates";
    private static final String SCHEDULE_CHANNEL = "schedule_updates";
    private static final String ELECTRICITY_CHANNEL = "electricity_alerts";
    /** 校车 H5 入口；身份参数 no 由页面 localStorage.NO 或原生注入提供。 */
    private static final String BUS_SSO = "https://hq-bus.nwpu.edu.cn/h5/";
    private static final String AUTHENTICATION_CHANNEL = "authentication";
    private static final String CREDENTIAL_KEY = "campus_login_credentials";
    private static final String CREDENTIAL_FAILURE_COUNT = "credential_failure_count";
    private static final String INTERACTIVE_AUTH_REQUIRED = "interactive_auth_required";
    private static final String INTERACTIVE_AUTH_TARGET = "interactive_auth_target";
    private static final String PORTRAIT_GPA = "portrait_gpa";
    private static final String STARTUP_TAB = "startup_tab";
    private static final String GITCODE_LATEST_RELEASE_API =
            "https://gitcode.com/api/v5/repos/lorcas/aoxiang-assistant/releases/latest";
    private static final String USER_GROUP_NUMBER = "450804497";
    private static final String DONATION_PROMPT_SHOWN = "donation_prompt_shown_v1";
    private static final int REQUEST_EXPORT_JSON = 11;
    private static final int REQUEST_IMPORT_JSON = 12;
    private static final int REQUEST_SCAN_QR = 13;
    private static final int REQUEST_CAMERA_PERMISSION = 14;
    private static final int REQUEST_EXACT_ALARM = 21;
    private static final int REQUEST_BATTERY_OPTIMIZATION = 22;
    private static final int REQUEST_AUTOSTART_SETTINGS = 23;
    private static final int REQUEST_BACKGROUND_POWER_SETTINGS = 24;
    private static final int AUTO_UPDATE_NOTIFICATION_ID = 1004;
    private static final String BACKGROUND_PERMISSION_PROMPT_SHOWN = "background_permission_prompt_shown";
    private static final String BACKGROUND_PERMISSION_FLOW_STEP = "background_permission_flow_step";
    private static final String AUTOSTART_SETTINGS_REQUESTED = "autostart_settings_requested";
    private static final String BACKGROUND_POWER_SETTINGS_REQUESTED =
            "background_power_settings_requested";
    private static final int TAB_HOME = 0;
    private static final int TAB_SCHEDULE = 1;
    private static final int TAB_GRADES = 2;
    private static final int TAB_MANAGE = 3;
    private static final int TAB_SETTINGS = 4;
    private static final int TAB_MATTERS = 5;
    private static final int TAB_COUNT = 6;
    // Keep existing saved tab IDs and notification destinations stable.
    private static final int[] NAV_TABS = {TAB_HOME, TAB_SCHEDULE, TAB_GRADES,
            TAB_MATTERS, TAB_MANAGE, TAB_SETTINGS};
    private static final String UNIT_MINUTES = "分钟";
    private static final String UNIT_HOURS = "小时";
    private static final String UNIT_DAYS = "天";
    private static final long PORTRAIT_TIMEOUT_MS = 15_000L;
    private static final long COLLECTION_RETRY_DELAY_MS = 5 * 60_000L;
    private static final int SCHEDULE_SECTION_HEIGHT_DP = 48;

    private static volatile boolean activityVisible;

    public static boolean isActivityVisible() {
        return activityVisible;
    }

    private final DecimalFormat scoreDf = new DecimalFormat("0.00");
    private final Handler automationHandler = new Handler(Looper.getMainLooper());
    private final UnifiedAuthTracker unifiedAuthTracker = new UnifiedAuthTracker();
    private final DateTimeFormatter monthDayFormatter = DateTimeFormatter.ofPattern("M/d", Locale.CHINA);

    private SharedPreferences store;
    private CampusShell campusShell;
    private FrameLayout root;
    private FrameLayout content;
    private FrameLayout automationHost;
    private LinearLayout mainShell;
    private LinearLayout bottom;
    private View pendingPreviousMainShell;
    private View pendingPreviousAutomationHost;
    private ScrollView currentPage;
    private WebView automationWeb;
    private Dialog loginDialog;
    private Dialog informationDialog;

    private boolean loginPromptVisible;
    private boolean updateCheckRunning;
    private boolean backgroundPermissionPromptPending;
    private boolean backgroundPermissionActivityPending;
    private TextView notificationPermissionStatusView;
    private TextView exactAlarmPermissionStatusView;
    private TextView batteryPermissionStatusView;
    private TextView autostartPermissionStatusView;
    private boolean autoGradeEnabled;
    private boolean autoScheduleEnabled;
    private boolean autoElectricityEnabled;
    private boolean electricityAlertEnabled;
    private boolean gradeUpdateNotificationEnabled;
    private boolean scheduleUpdateNotificationEnabled;
    private boolean mattersEnabled;
    private boolean bootAutoStart;
    private boolean showElectricityCollectionWeb;
    private boolean showGradeCollectionWeb;
    private boolean showScheduleCollectionWeb;
    private boolean automaticRun;
    private boolean automaticUpdateNotificationShown;
    private boolean silentBoot;
    private boolean darkMode;
    private boolean scheduleShowMonth;
    private boolean scheduleShowAllCourses;
    private int gradeIntervalValue;
    private int scheduleIntervalValue;
    private int electricityIntervalValue;
    private int currentTab;
    private final int[] tabScrollPositions = new int[TAB_COUNT];
    private int automationGeneration;
    private int scheduleWeekOffset;
    private View scheduleContentView;
    private FrameLayout scheduleViewport;
    private View scheduleNavigationRow;
    private View scheduleSwipeIncoming;
    private int scheduleSwipeDirection;
    private int scheduleSwipeWidth;
    private boolean scheduleSwipeAnimating;
    private boolean initialSyncInProgress;
    private boolean initialElectricityDeferred;
    private boolean dataUpdateReceiverRegistered;
    private final List<String> initialSyncTargets = new ArrayList<>();
    private final List<String> initialSyncFailures = new ArrayList<>();
    private String automationTarget = "";
    private String pendingSmsCode = "";
    private boolean axxtLoginRunning;
    private Thread axxtLoginTask;
    private String autoCollectScript = "";
    private String apiCollectScript = "";
    private String themeColor = ScheduleModels.DEFAULT_THEME_COLOR;
    private String selectedSemesterId = "";
    private String pendingExportJson = "";
    private String gradeIntervalUnit = UNIT_MINUTES;
    private String scheduleIntervalUnit = UNIT_MINUTES;
    private String electricityIntervalUnit = UNIT_MINUTES;
    private String settingsPanel = "";
    private String interactiveResumeTarget = "validate";
    private boolean interactiveResumeAutomatic;
    private String lastBootstrapPassedTarget = "";
    private long lastBootstrapPassedAt;
    private boolean bootstrapPreservedVerifiedSession;
    private double electricityBalance = Double.NaN;
    private double electricityAlertThreshold = 20.0;
    private double portraitGpa = Double.NaN;
    private long gradesDataRevision;
    private long scheduleDataRevision;
    private long electricityDataRevision;
    private long busDataRevision;
    private long networkFeeDataRevision;
    private boolean autoBusEnabled;
    private boolean busDepartureReminderEnabled;
    private boolean busStatusReminderEnabled;
    private boolean showBusCollectionWeb;
    private int busIntervalValue;
    private String busIntervalUnit = UNIT_MINUTES;
    private BusModels.Snapshot busSnapshot = new BusModels.Snapshot();
    private boolean netFeeHttpFetching;

    private Runnable automationTask;
    private Runnable scheduledUpdateTask;

    private List<GradeRecord> grades = new ArrayList<>();
    private List<ManualEvent> manualEvents = new ArrayList<>();
    private List<Checklist> checklists = new ArrayList<>();
    private final List<Checklist> checklistCountdownModels = new ArrayList<>();
    private final List<TextView> checklistCountdownViews = new ArrayList<>();
    private final Runnable checklistTicker = new Runnable() {
        @Override public void run() {
            updateChecklistCountdowns();
            if (root != null && !checklistCountdownViews.isEmpty()) root.postDelayed(this, 1000L);
        }
    };
    private List<ScheduleModels.Semester> semesters = new ArrayList<>();
    private List<ScheduleModels.Course> courses = new ArrayList<>();
    private LocalDate scheduleMonthAnchor = LocalDate.now();

    private final BroadcastReceiver dataUpdateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (!DataUpdateSignal.ACTION_DATA_UPDATED.equals(intent.getAction())) return;
            handlePersistedDataUpdate(intent.getStringExtra(DataUpdateSignal.EXTRA_TARGET));
        }
    };

    private interface SemesterCallback {
        void onPick(ScheduleModels.Semester semester);
    }

    @Override
    protected void onCreate(Bundle state) {
        MochiEdgeToEdgeBridge.enable(this);
        super.onCreate(state);
        store = getSharedPreferences("campus_private", MODE_PRIVATE);
        themeColor = ScheduleStorage.loadThemeColor(store);
        darkMode = ScheduleStorage.resolveDarkMode(this, store);
        if (store.getBoolean(ScheduleStorage.KEY_DARK_MODE, false) != darkMode) {
            store.edit().putBoolean(ScheduleStorage.KEY_DARK_MODE, darkMode).apply();
        }
        autoCollectScript = loadAsset("auto_collect.js");
        apiCollectScript = loadAsset("api_collect.js");
        grades = loadGrades();
        portraitGpa = parseStoredDouble(PORTRAIT_GPA, Double.NaN);
        semesters = ScheduleStorage.loadSemesters(store);
        courses = ScheduleStorage.loadCourses(store);
        manualEvents = ManualEventStore.load(store);
        checklists = ChecklistStore.load(store);
        ChecklistReminderScheduler.ensureChannel(this);
        ChecklistReminderScheduler.rescheduleAll(this);
        CampusReminderScheduler.syncAndSchedule(this);
        if (normalizeSemesterSectionTimes() | normalizeSemesterStartDates()) {
            ScheduleStorage.saveSemesters(store, semesters);
        }
        selectedSemesterId = ScheduleStorage.loadSelectedSemester(store);
        readSyncSettings();
        busSnapshot = BusStorage.load(store);
        if (!store.contains(NetworkFeeSync.KEY_READY)
                && !store.getString(NetworkFeeSync.KEY_BALANCE, "").isEmpty()) {
            store.edit().putBoolean(NetworkFeeSync.KEY_READY, true).apply();
        }
        captureDataRevisions();
        silentBoot = getIntent().getBooleanExtra("silent_boot", false);
        ensureSelectedSemester();
        applyWindowTheme();

        root = new FrameLayout(this);
        root.setBackgroundColor(backgroundColor());
        setContentView(root);
        campusShell = new CampusShell(this, store, this::handleCampusAction);
        automationHost = new FrameLayout(this);
        automationHost.setVisibility(View.GONE);
        applyAutomationHostInsets();
        root.addView(campusShell.view(), new FrameLayout.LayoutParams(-1, -1));
        root.addView(automationHost, new FrameLayout.LayoutParams(-1, -1));
        createNotificationChannel();
        showTab(startTabFromIntent(getIntent()));
        if (autoGradeEnabled || autoScheduleEnabled || autoElectricityEnabled || autoBusEnabled
                || electricityAlertEnabled || busDepartureReminderEnabled
                || busStatusReminderEnabled) {
            requestNotificationPermission();
        }
        scheduleAllAutomaticUpdates(1500);
        syncBackgroundService();
        scheduleBackgroundPermissionPrompt(1600L);
        if (silentBoot) {
            root.postDelayed(() -> moveTaskToBack(true), 300);
        } else {
            root.postDelayed(this::checkForUpdates, 900L);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        activityVisible = true;
        registerDataUpdateReceiver();
        refreshChangedPersistedData();
        if (root != null) {
            if (axxtLoginRunning || initialSyncInProgress) {
                stopBackgroundService();
                if (!axxtLoginRunning) openNextInitialSyncTarget();
            } else {
                scheduleAllAutomaticUpdates(500L);
                syncBackgroundService();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (campusShell != null) {
            campusShell.scheduleRefresh();
            campusShell.flushPendingToasts();
        }
        if (!silentBoot && root != null) root.postDelayed(this::openRequiredInteractiveLogin, 250L);
        refreshAutomaticUpdatePanelIfVisible();
        refreshCustomData();
        refreshNetworkFeeFromSession();
        ChecklistReminderScheduler.deliverPending(this);
        checkBusDepartureReminders();
        CampusReminderScheduler.syncAndSchedule(this);
        if (root != null && backgroundPermissionActivityPending) {
            backgroundPermissionActivityPending = false;
            root.postDelayed(this::continueBackgroundPermissionFlow, 350L);
        } else if (root != null && store.getInt(BACKGROUND_PERMISSION_FLOW_STEP, 0) > 0) {
            root.postDelayed(this::continueBackgroundPermissionFlow, 500L);
        }
    }

    @Override
    protected void onStop() {
        unregisterDataUpdateReceiver();
        if (root != null) root.removeCallbacks(checklistTicker);
        activityVisible = false;
        cancelScheduledUpdates();
        // Keep the paused queue while the user switches to Messages. Leave a
        // fallback alarm in case Android reclaims the activity in the meantime.
        if (axxtLoginRunning) {
            BackgroundSyncScheduler.schedule(this, 60_000L);
        } else {
            if (initialSyncInProgress) cancelInitialSync();
            if (automaticRun || automationWeb != null) cancelAutomation();
            syncBackgroundService();
        }
        super.onStop();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 7) {
            refreshAutomaticUpdatePanelIfVisible();
            checkBusDepartureReminders();
            syncBackgroundService();
            if (store.getInt(BACKGROUND_PERMISSION_FLOW_STEP, 0) > 0) {
                root.postDelayed(this::continueBackgroundPermissionFlow, 250L);
            }
        } else if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startQrImport();
            } else {
                showToast("未授予相机权限，无法扫码导入", true);
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        refreshChangedPersistedData();
        if (axxtLoginRunning) return;
        if (intent.hasExtra(EXTRA_START_TAB)) {
            cancelInitialSync();
            cancelAutomation();
            showTab(validTab(intent.getIntExtra(EXTRA_START_TAB, TAB_HOME)));
            return;
        }
        if (Intent.ACTION_MAIN.equals(intent.getAction()) && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            silentBoot = false;
            cancelInitialSync();
            cancelAutomation();
            showTab(startupTab());
            root.postDelayed(this::checkForUpdates, 700L);
            root.postDelayed(this::openRequiredInteractiveLogin, 250L);
        }
    }

    @Override
    protected void onDestroy() {
        resetLongSessionAttempt();
        dismissLoginDialog();
        unregisterDataUpdateReceiver();
        cancelScheduledUpdates();
        cancelAutomation();
        if (informationDialog != null) informationDialog.dismiss();
        activityVisible = false;
        if (campusShell != null) campusShell.destroy();
        super.onDestroy();
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void registerDataUpdateReceiver() {
        if (dataUpdateReceiverRegistered) return;
        IntentFilter filter = new IntentFilter(DataUpdateSignal.ACTION_DATA_UPDATED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dataUpdateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(dataUpdateReceiver, filter);
        }
        dataUpdateReceiverRegistered = true;
    }

    private void unregisterDataUpdateReceiver() {
        if (!dataUpdateReceiverRegistered) return;
        unregisterReceiver(dataUpdateReceiver);
        dataUpdateReceiverRegistered = false;
    }

    private void captureDataRevisions() {
        gradesDataRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_GRADES);
        scheduleDataRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_SCHEDULE);
        electricityDataRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_ELECTRICITY);
        busDataRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_BUS);
        networkFeeDataRevision = DataUpdateSignal.revision(store, NetworkFeeSync.TARGET);
    }

    private void refreshChangedPersistedData() {
        long nextGradesRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_GRADES);
        long nextScheduleRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_SCHEDULE);
        long nextElectricityRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_ELECTRICITY);
        long nextBusRevision = DataUpdateSignal.revision(store, DataUpdateSignal.TARGET_BUS);
        long nextNetworkFeeRevision = DataUpdateSignal.revision(store, NetworkFeeSync.TARGET);
        boolean gradesChanged = nextGradesRevision != gradesDataRevision;
        boolean scheduleChanged = nextScheduleRevision != scheduleDataRevision;
        boolean electricityChanged = nextElectricityRevision != electricityDataRevision;
        boolean busChanged = nextBusRevision != busDataRevision;
        boolean networkFeeChanged = nextNetworkFeeRevision != networkFeeDataRevision;
        if (!gradesChanged && !scheduleChanged && !electricityChanged && !busChanged
                && !networkFeeChanged) return;

        gradesDataRevision = nextGradesRevision;
        scheduleDataRevision = nextScheduleRevision;
        electricityDataRevision = nextElectricityRevision;
        busDataRevision = nextBusRevision;
        networkFeeDataRevision = nextNetworkFeeRevision;
        if (gradesChanged) reloadPersistedData(DataUpdateSignal.TARGET_GRADES);
        if (scheduleChanged) reloadPersistedData(DataUpdateSignal.TARGET_SCHEDULE);
        if (electricityChanged) reloadPersistedData(DataUpdateSignal.TARGET_ELECTRICITY);
        if (busChanged) reloadPersistedData(DataUpdateSignal.TARGET_BUS);

        boolean visible = currentTab == TAB_HOME
                || (gradesChanged && currentTab == TAB_GRADES)
                || (scheduleChanged && (currentTab == TAB_SCHEDULE || currentTab == TAB_MANAGE
                    || currentTab == TAB_MATTERS));
        if (visible && root != null) showTab(currentTab);
    }

    private void handlePersistedDataUpdate(String target) {
        if (!DataUpdateSignal.isValidTarget(target)) return;
        long revision = DataUpdateSignal.revision(store, target);
        if (revision == dataRevision(target)) return;
        setDataRevision(target, revision);
        reloadPersistedData(target);
        if (root != null) refreshDataPage(target);
    }

    private long dataRevision(String target) {
        if (NetworkFeeSync.TARGET.equals(target)) return networkFeeDataRevision;
        if (DataUpdateSignal.TARGET_GRADES.equals(target)) return gradesDataRevision;
        if (DataUpdateSignal.TARGET_SCHEDULE.equals(target)) return scheduleDataRevision;
        if (DataUpdateSignal.TARGET_BUS.equals(target)) return busDataRevision;
        return electricityDataRevision;
    }

    private void setDataRevision(String target, long revision) {
        if (NetworkFeeSync.TARGET.equals(target)) networkFeeDataRevision = revision;
        else if (DataUpdateSignal.TARGET_GRADES.equals(target)) gradesDataRevision = revision;
        else if (DataUpdateSignal.TARGET_SCHEDULE.equals(target)) scheduleDataRevision = revision;
        else if (DataUpdateSignal.TARGET_BUS.equals(target)) busDataRevision = revision;
        else electricityDataRevision = revision;
    }

    private void reloadPersistedData(String target) {
        if (NetworkFeeSync.TARGET.equals(target)) return; // 网费卡片直接读取本地余额。
        if (DataUpdateSignal.TARGET_GRADES.equals(target)) {
            grades = loadGrades();
            portraitGpa = parseStoredDouble(PORTRAIT_GPA, Double.NaN);
            return;
        }
        if (DataUpdateSignal.TARGET_BUS.equals(target)) {
            busSnapshot = BusStorage.load(store);
            checkBusDepartureReminders();
            return;
        }
        if (DataUpdateSignal.TARGET_SCHEDULE.equals(target)) {
            semesters = ScheduleStorage.loadSemesters(store);
            courses = ScheduleStorage.loadCourses(store);
            selectedSemesterId = ScheduleStorage.loadSelectedSemester(store);
            if (normalizeSemesterSectionTimes() | normalizeSemesterStartDates()) {
                ScheduleStorage.saveSemesters(store, semesters);
            }
            ensureSelectedSemester();
            return;
        }
        electricityBalance = ELECTRICITY_HOME.equals(store.getString("electricity_balance_source", ""))
                ? parseStoredDouble("electricity_balance", Double.NaN) : Double.NaN;
    }

    private boolean isPortalOverlayVisible() {
        return automationHost != null
                && automationHost.getVisibility() == View.VISIBLE
                && automationHost.isClickable();
    }

    @Override
    public void onBackPressed() {
        if (loginPromptVisible && loginDialog != null) {
            loginDialog.cancel();
            return;
        }
        if (campusShell != null && (campusShell.isLoginDialogShowing() || campusShell.isDecisionDialogShowing())) {
            super.onBackPressed();
            return;
        }
        // Only let Back dismiss the portal WebView when its full-screen overlay is actually visible
        // in front of the app (interactive login or "show web during collection"). When syncing
        // silently behind the Compose shell, system edge-swipe Back must navigate within the app
        // without interrupting the active sync.
        if (isPortalOverlayVisible()) {
            if (axxtLoginRunning) {
                finishLongSessionAttempt();
                return;
            }
            if (automationWeb != null) {
                dismissPortal();
                return;
            }
        }
        if (getOnBackPressedDispatcher().hasEnabledCallbacks()) {
            super.onBackPressed();
            return;
        }
        if (axxtLoginRunning) {
            finishLongSessionAttempt();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_EXACT_ALARM || requestCode == REQUEST_BATTERY_OPTIMIZATION
                || requestCode == REQUEST_AUTOSTART_SETTINGS) {
            refreshAutomaticUpdatePanelIfVisible();
            if (requestCode == REQUEST_EXACT_ALARM) syncBackgroundService();
            return;
        }
        if (requestCode == REQUEST_SCAN_QR) {
            if (resultCode == RESULT_OK && data != null) {
                campusShell.dispatch("import", data.getStringExtra("qr_text"));
            }
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQUEST_EXPORT_JSON) {
            writeExportJson(uri);
        } else if (requestCode == REQUEST_IMPORT_JSON) {
            importBackupJson(uri);
        }
    }

    private int startTabFromIntent(Intent intent) {
        if (intent != null && intent.hasExtra(EXTRA_START_TAB)) {
            return validTab(intent.getIntExtra(EXTRA_START_TAB, TAB_HOME));
        }
        return startupTab();
    }

    private int startupTab() {
        return validTab(store.getInt(STARTUP_TAB, TAB_HOME));
    }

    private int validTab(int tab) {
        if (tab < TAB_HOME || tab >= TAB_COUNT) return TAB_HOME;
        return tab == TAB_MATTERS && !mattersEnabled ? TAB_HOME : tab;
    }

    private void readSyncSettings() {
        autoGradeEnabled = store.getBoolean("auto_grade_enabled", true);
        autoScheduleEnabled = store.getBoolean("auto_schedule_enabled", true);
        autoElectricityEnabled = store.getBoolean("auto_electricity_enabled", true);
        electricityAlertEnabled = store.getBoolean("electricity_alert_enabled", true);
        gradeUpdateNotificationEnabled = store.getBoolean("grade_update_notification_enabled", true);
        scheduleUpdateNotificationEnabled = store.getBoolean("schedule_update_notification_enabled", true);
        mattersEnabled = store.getBoolean("matters_enabled", true);
        bootAutoStart = store.getBoolean("boot_auto_start", true);
        showElectricityCollectionWeb = store.getBoolean("show_electricity_collection_web", false);
        showGradeCollectionWeb = store.getBoolean("show_grade_collection_web", false);
        showScheduleCollectionWeb = store.getBoolean("show_schedule_collection_web", false);
        int legacyGradeSeconds = Math.max(60, store.getInt("grade_interval_seconds", 600));
        gradeIntervalValue = Math.max(1, store.getInt("grade_interval_value", (legacyGradeSeconds + 59) / 60));
        scheduleIntervalValue = Math.max(1, store.getInt("schedule_interval_value", 60));
        electricityIntervalValue = Math.max(1, store.getInt("electricity_interval_value", 10));
        gradeIntervalUnit = loadIntervalUnit("grade_interval_unit", UNIT_MINUTES);
        scheduleIntervalUnit = loadIntervalUnit("schedule_interval_unit", UNIT_MINUTES);
        electricityIntervalUnit = loadIntervalUnit("electricity_interval_unit", UNIT_MINUTES);
        electricityBalance = ELECTRICITY_HOME.equals(store.getString("electricity_balance_source", ""))
                ? parseStoredDouble("electricity_balance", Double.NaN) : Double.NaN;
        electricityAlertThreshold = parseStoredDouble("electricity_alert_threshold", 20.0);
        autoBusEnabled = store.getBoolean("auto_bus_enabled", false);
        busDepartureReminderEnabled = store.getBoolean("bus_departure_reminder_enabled", true);
        busStatusReminderEnabled = store.getBoolean("bus_status_reminder_enabled", true);
        showBusCollectionWeb = store.getBoolean("show_bus_collection_web", false);
        busIntervalValue = Math.max(1, store.getInt("bus_interval_value", 60));
        busIntervalUnit = loadIntervalUnit("bus_interval_unit", UNIT_MINUTES);
    }

    private void handleCampusAction(String action, String value) {
        try {
            switch (action) {
                case "tab": currentTab = "6".equals(value) ? TAB_COUNT : validTab(Integer.parseInt(value)); break;
                case "save": saveCampusChanges(new JSONObject(value)); break;
                case "login": beginInteractiveLogin("validate", false); break;
                case "logout": signOut(); break;
                case "switch": switchAccount(); break;
                case "session": requestLongSession(); break;
                case "sync":
                    if (axxtLoginRunning || loginPromptVisible) break;
                    if ("networkFee".equals(value)) { openNetworkFee(); break; }
                    if (initialSyncInProgress || automationWeb != null) {
                        showToast("正在同步");
                    } else if ("all".equals(value)) {
                        if (hasCredentials()) {
                            handleCredentialsValidated();
                            refreshNetworkFeeFromSession();
                        } else beginInteractiveLogin("validate", false);
                    } else if (Arrays.asList("grades", "schedule", "electricity", "bus").contains(value)) {
                        openPortal(value, false);
                    }
                    break;
                case "cancel": dismissPortal(); break;
                case "scan": startQrImport(); break;
                case "import": requestImportBackup(); break;
                case "export":
                    pendingExportJson = value;
                    Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/json").putExtra(Intent.EXTRA_TITLE, "翱翔助手-" + LocalDate.now() + ".json");
                    startActivityForResult(save, REQUEST_EXPORT_JSON);
                    break;
                case "updates": checkForUpdates(true); break;
                case "github": startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Lorcas-Zephyr/aoxiang-assistant"))); break;
                case "repository": startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://gitcode.com/lorcas/aoxiang-assistant"))); break;
                case "notifications":
                    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) requestNotificationPermission();
                    else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
                    break;
                case "promoted_notifications":
                    try {
                        if (Build.VERSION.SDK_INT >= 36) {
                            startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
                        } else {
                            startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
                        }
                    } catch (Exception ignored) {
                        startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
                    }
                    break;
                case "test_live_notification": {
                    if (Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                            != PackageManager.PERMISSION_GRANTED) {
                        requestNotificationPermission();
                        showToast("请先开启通知权限");
                        break;
                    }
                    String mode = (value == null || value.isEmpty())
                            ? LiveUpdateNotifier.loadMode(store)
                            : LiveUpdateNotifier.normalizeMode(value);
                    boolean sent = LiveUpdateNotifier.postTest(this, store, mode);
                    if (!sent) {
                        showToast("发送通知失败，请检查通知权限");
                    } else if (LiveUpdateNotifier.isIslandEffective(this, mode)) {
                        showToast("灵动岛通知可能需要退出APP才能显示", true);
                    } else {
                        showToast("已发送测试通知");
                    }
                    break;
                }
                case "alarm": requestExactAlarmPermission(); break;
                case "battery": requestBatteryOptimizationPermission(); break;
                case "startup": requestAutostartSettings(); break;
                case "power": requestBackgroundPowerSettings(); break;
            }
        } catch (Exception error) {
            campusShell.scheduleRefresh();
            showToast("操作失败");
        }
    }

    private void saveCampusChanges(JSONObject delta) throws Exception {
        CampusSnapshot.apply(store, delta);
        readSyncSettings();
        if (delta.has("schedule_theme_color") || delta.has("schedule_dark_mode") || delta.has("dark_mode_pref")) {
            themeColor = ScheduleStorage.loadThemeColor(store);
            darkMode = ScheduleStorage.resolveDarkMode(this, store);
            if (store.getBoolean(ScheduleStorage.KEY_DARK_MODE, false) != darkMode) {
                store.edit().putBoolean(ScheduleStorage.KEY_DARK_MODE, darkMode).apply();
            }
            applyWindowTheme();
        }
        if (delta.has("grades") || delta.has("portrait_gpa")) reloadPersistedData("grades");
        if (delta.has("bus_snapshot")) {
            busSnapshot = BusStorage.load(store);
            BusStorage.saveStatuses(store, busSnapshot.reservations);
        }
        if (delta.has("schedule_semesters") || delta.has("schedule_courses") || delta.has("schedule_selected_semester")) {
            semesters = ScheduleStorage.loadSemesters(store);
            courses = ScheduleStorage.loadCourses(store);
            selectedSemesterId = ScheduleStorage.loadSelectedSemester(store);
            ensureSelectedSemester();
        }
        if (delta.has("manual_events_v1")) manualEvents = ManualEventStore.load(store);
        if (delta.has("checklists_v1") || delta.has("matters_enabled")) {
            for (Checklist old : checklists) ChecklistReminderScheduler.cancel(this, old.id);
            checklists = ChecklistStore.load(store);
            ChecklistReminderScheduler.rescheduleAll(this);
            ChecklistReminderScheduler.deliverPending(this);
        }
        if (delta.has("electricity_alert_threshold") || delta.has("electricity_alert_enabled")) {
            if (!electricityAlertEnabled) store.edit().putBoolean("electricity_alert_active", false).apply();
            else if (!Double.isNaN(electricityBalance)) updateElectricityAlert(electricityBalance);
        }
        ScheduleWidgetUpdater.updateAll(this);
        if (delta.has(LiveUpdateNotifier.PREF_MODE)) {
            LiveUpdateNotifier.cancelAllActive(this, store);
        }
        CampusReminderScheduler.syncAndSchedule(this);
        if (automationWeb == null) scheduleAllAutomaticUpdates(1500L);
        syncBackgroundService();
    }

    private void buildShell() {
        View previousMainShell = mainShell;
        View previousAutomationHost = automationHost;

        mainShell = new LinearLayout(this);
        mainShell.setOrientation(LinearLayout.VERTICAL);
        mainShell.setBackgroundColor(backgroundColor());

        content = new FrameLayout(this);
        mainShell.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(dp(8), dp(5), dp(8), dp(6));
        bottom.setBackground(border(panelColor(), lineColor(), 0));
        bottom.setElevation(dp(5));
        mainShell.addView(bottom, new LinearLayout.LayoutParams(-1, dp(62)));

        String[] labels = {"首页", "课表", "成绩", "事项", "管理", "设置"};
        int[] icons = {R.drawable.ic_nav_home, R.drawable.ic_nav_schedule, R.drawable.ic_nav_grades,
                R.drawable.ic_nav_matters, R.drawable.ic_nav_manage, R.drawable.ic_nav_settings};
        for (int i = 0; i < labels.length; i++) {
            final int tab = NAV_TABS[i];
            if (tab == TAB_MATTERS && !mattersEnabled) continue;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            ImageView icon = new ImageView(this);
            icon.setImageResource(icons[i]);
            icon.setColorFilter(currentTab == tab ? primaryColor() : mutedColor());
            icon.setContentDescription(labels[i]);
            icon.setPadding(dp(8), dp(4), dp(8), dp(3));
            TextView text = label(labels[i], 10, currentTab == tab ? primaryColor() : mutedColor());
            text.setGravity(Gravity.CENTER);
            if (currentTab == tab) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            if (currentTab == tab) item.setBackground(bg(primaryColorWithAlpha(24), 7));
            item.addView(icon, new LinearLayout.LayoutParams(-1, dp(29)));
            item.addView(text, new LinearLayout.LayoutParams(-1, dp(19)));
            item.setOnClickListener(v -> {
                if (tab == TAB_SETTINGS) {
                    settingsPanel = "";
                    if (currentTab == TAB_SETTINGS && currentPage != null) currentPage.scrollTo(0, 0);
                }
                showTab(tab);
            });
            bottom.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
        }

        automationHost = new FrameLayout(this);
        automationHost.setBackgroundColor(backgroundColor());
        // Consume touches that are not handled by the update UI. Without this, an empty area
        // in the full-screen overlay can dispatch the same gesture to course cards underneath.
        automationHost.setClickable(true);
        automationHost.setFocusable(true);
        automationHost.setVisibility(View.GONE);

        root.addView(mainShell, 0, new FrameLayout.LayoutParams(-1, -1));
        root.addView(automationHost, 1, new FrameLayout.LayoutParams(-1, -1));
        pendingPreviousMainShell = previousMainShell;
        pendingPreviousAutomationHost = previousAutomationHost;
    }

    private void applyAutomationHostInsets() {
        if (Build.VERSION.SDK_INT < 21 || automationHost == null) return;
        automationHost.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        automationHost.requestApplyInsets();
    }

    private void applySystemBarInsets() {
        if (Build.VERSION.SDK_INT < 21) return;
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        root.requestApplyInsets();
    }

    private void showTab(int tab) {
        showTab(tab, false);
    }

    private void showTab(int tab, boolean forceShellRebuild) {
        tab = validTab(tab);
        if (campusShell != null) {
            currentTab = tab;
            campusShell.select(tab);
            return;
        }
        int previousTab = currentTab;
        if (currentPage != null && currentTab >= TAB_HOME && currentTab < TAB_COUNT) {
            tabScrollPositions[currentTab] = currentPage.getScrollY();
        }
        root.removeCallbacks(checklistTicker);
        checklistCountdownModels.clear();
        checklistCountdownViews.clear();
        boolean reuseShell = !forceShellRebuild && previousTab == tab && mainShell != null
                && content != null && mainShell.getParent() == root;
        List<View> previousPages = new ArrayList<>();
        if (reuseShell) {
            for (int i = 0; i < content.getChildCount(); i++) {
                previousPages.add(content.getChildAt(i));
            }
        }
        currentPage = null;
        currentTab = tab;
        if (!reuseShell) buildShell();
        switch (tab) {
            case TAB_SCHEDULE:
                schedulePage();
                break;
            case TAB_GRADES:
                gradesPage();
                break;
            case TAB_MATTERS:
                mattersPage();
                break;
            case TAB_MANAGE:
                managePage();
                break;
            case TAB_SETTINGS:
                settingsPage();
                break;
            default:
                homePage();
                break;
        }
        for (View previousPage : previousPages) {
            if (previousPage != currentPage && previousPage.getParent() == content) {
                content.removeView(previousPage);
            }
        }
        ScrollView renderedPage = currentPage;
        int scrollPosition = tabScrollPositions[tab];
        if (renderedPage != null && scrollPosition > 0) {
            renderedPage.post(() -> {
                if (currentPage == renderedPage) renderedPage.scrollTo(0, scrollPosition);
            });
        }
        removePendingShellViews();
    }

    private void removePendingShellViews() {
        if (pendingPreviousMainShell != null) root.removeView(pendingPreviousMainShell);
        if (pendingPreviousAutomationHost != null) root.removeView(pendingPreviousAutomationHost);
        pendingPreviousMainShell = null;
        pendingPreviousAutomationHost = null;
    }

    private void homePage() {
        ScrollView scroll = page();
        LinearLayout l = column();
        scroll.addView(l);
        content.addView(scroll);

        ScheduleModels.Semester semester = selectedSemester();
        String subtitle = semester == null ? "" : semester.name + "  第 "
                + currentScheduleWeek(semester) + " 周";
        LinearLayout homeHeader = pageHeader("翱翔助手", subtitle);
        ImageView themeToggle = iconButton(R.drawable.ic_theme,
                darkMode ? "切换浅色模式" : "切换深色模式");
        themeToggle.setOnClickListener(v -> {
            darkMode = !darkMode;
            saveTheme();
            applyWindowTheme();
            showTab(TAB_HOME, true);
        });
        homeHeader.addView(themeToggle, new LinearLayout.LayoutParams(dp(40), dp(40)));
        l.addView(homeHeader);
        LinearLayout overviewHeader = sectionHeader("数据概览");
        Button gradeUpdate = syncButton("成绩", "更新成绩");
        gradeUpdate.setOnClickListener(v -> openPortal("grades", false));
        overviewHeader.addView(gradeUpdate, new LinearLayout.LayoutParams(dp(70), dp(36)));
        addHorizontalGap(overviewHeader, 6);
        Button electricityUpdate = syncButton("电费", "更新电费");
        electricityUpdate.setOnClickListener(v -> openPortal("electricity", false));
        overviewHeader.addView(electricityUpdate, new LinearLayout.LayoutParams(dp(70), dp(36)));
        addHorizontalGap(overviewHeader, 6);
        Button networkFeeUpdate = syncButton("网费", "更新网费");
        networkFeeUpdate.setOnClickListener(v -> openNetworkFee());
        overviewHeader.addView(networkFeeUpdate, new LinearLayout.LayoutParams(dp(70), dp(36)));
        l.addView(overviewHeader);

        LinearLayout summary = card(panelColor());
        LinearLayout firstMetrics = new LinearLayout(this);
        firstMetrics.addView(metric("GPA", portraitGpaText(), "绩点"), new LinearLayout.LayoutParams(0, dp(70), 1));
        firstMetrics.addView(metricDivider());
        firstMetrics.addView(metric("加权成绩", grades.isEmpty() ? "--" : weightedScore(), "分"), new LinearLayout.LayoutParams(0, dp(70), 1));
        summary.addView(firstMetrics);
        View divider = new View(this);
        divider.setBackgroundColor(lineColor());
        summary.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        LinearLayout secondMetrics = new LinearLayout(this);
        String networkBalance = store.getString(NetworkFeeSync.KEY_BALANCE, "");
        secondMetrics.addView(metric("网费余额", networkBalance == null || networkBalance.trim().isEmpty()
                ? "--" : networkBalance.trim(), "元"), new LinearLayout.LayoutParams(0, dp(70), 1));
        secondMetrics.addView(metricDivider());
        secondMetrics.addView(metric("剩余电费", Double.isNaN(electricityBalance) ? "--" : scoreDf.format(electricityBalance), "度"), new LinearLayout.LayoutParams(0, dp(70), 1));
        summary.addView(secondMetrics);
        l.addView(summary);

        ScheduleModels.Semester todaySemester = selectedSemester();
        LocalDate today = LocalDate.now();
        List<CourseMeeting> todayMeetings = new ArrayList<>();
        if (todaySemester != null) {
            List<ScheduleModels.Course> todayCourses = coursesForSemester(todaySemester.id);
            todayCourses.addAll(ExamStorage.examCoursesOnDate(
                    ExamStorage.load(store), today, todaySemester));
            todayMeetings = courseMeetingsForDate(todayCourses, todaySemester, today);
        }
        LinearLayout todayHeader = sectionHeader("今日课程和考试");
        if (!todayMeetings.isEmpty()) {
            TextView count = label(todayMeetings.size() + " 项", 11, mutedColor());
            count.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            todayHeader.addView(count, new LinearLayout.LayoutParams(dp(48), dp(54)));
        }
        l.addView(todayHeader);
        if (todayMeetings.isEmpty()) {
            l.addView(emptyHint("今天没有课程和考试"));
        } else {
            for (CourseMeeting meeting : todayMeetings) l.addView(schedulePreviewRow(meeting, today));
        }

        LinearLayout busHeader = sectionHeader("校车出行");
        Button busUpdate = syncButton("校车", "更新校车数据");
        busUpdate.setOnClickListener(v -> openPortal("bus", false));
        busHeader.addView(busUpdate, new LinearLayout.LayoutParams(dp(82), dp(36)));
        l.addView(busHeader);
        l.addView(busCard());
    }

    private void mattersPage() {
        ScrollView scroll = page();
        LinearLayout l = column();
        scroll.addView(l);
        content.addView(scroll);
        l.addView(pageHeader("事项", "考试、日程与清单"));

        List<ScheduleModels.Exam> exams = ExamStorage.sorted(ExamStorage.load(store));
        LocalDateTime now = LocalDateTime.now();
        exams.removeIf(exam -> ExamStorage.isFinished(exam, now));
        LinearLayout examHeader = sectionHeader("考试信息");
        Button showAllExams = syncButton("全部", "查看全部考试");
        showAllExams.setOnClickListener(v ->
                startActivity(new Intent(this, ExamListActivity.class)));
        examHeader.addView(showAllExams, new LinearLayout.LayoutParams(dp(64), dp(36)));
        l.addView(examHeader);
        if (exams.isEmpty()) {
            l.addView(emptyHint("暂无未结束的考试"));
        } else {
            for (ScheduleModels.Exam exam : exams) l.addView(examRow(exam));
        }
        addMattersManualEvents(l);
        addMattersChecklists(l);
    }

    /** 从编辑页回来时重新读取本地数据。 */
    private void refreshCustomData() {
        manualEvents = ManualEventStore.load(store);
        checklists = ChecklistStore.load(store);
        if (root != null && !silentBoot
                && (currentTab == TAB_MATTERS || currentTab == TAB_SCHEDULE)) {
            showTab(currentTab);
        }
    }

    /** 打开手动日程页。 */
    private void openManualEvents() {
        startActivity(new Intent(this, ManualEventActivity.class));
    }

    private void addMattersManualEvents(LinearLayout parent) {
        List<ManualEvent> todayEvents = ManualEventStore.onDate(manualEvents, LocalDate.now());
        LinearLayout header = sectionHeader("今日日程");
        Button all = syncButton("全部", "管理手动日程");
        all.setOnClickListener(v -> openManualEvents());
        header.addView(all, new LinearLayout.LayoutParams(dp(64), dp(36)));
        parent.addView(header);
        if (todayEvents.isEmpty()) {
            LinearLayout empty = card(panelColor());
            empty.addView(label("今天没有日程", 13, mutedColor()));
            addGap(empty, 8);
            Button add = action("添加日程", false);
            add.setOnClickListener(v -> openManualEvents());
            empty.addView(add, new LinearLayout.LayoutParams(-1, dp(40)));
            parent.addView(empty);
            return;
        }
        for (ManualEvent event : todayEvents) parent.addView(manualEventHomeRow(event));
    }

    /** 打开清单页。 */
    private void openChecklists() {
        startActivity(new Intent(this, ChecklistActivity.class));
    }

    private void addMattersChecklists(LinearLayout parent) {
        checklists = ChecklistStore.load(store);
        LinearLayout header = sectionHeader("清单倒计时");
        Button all = syncButton("全部", "管理清单");
        all.setOnClickListener(v -> openChecklists());
        header.addView(all, new LinearLayout.LayoutParams(dp(64), dp(36)));
        parent.addView(header);
        checklistCountdownModels.clear();
        checklistCountdownViews.clear();
        if (checklists.isEmpty()) {
            LinearLayout empty = card(panelColor());
            empty.addView(label("还没有清单", 13, mutedColor()));
            addGap(empty, 8);
            Button add = action("新建清单", false);
            add.setOnClickListener(v -> openChecklists());
            empty.addView(add, new LinearLayout.LayoutParams(-1, dp(40)));
            parent.addView(empty);
            return;
        }
        for (Checklist checklist : checklists) addChecklistHomeCard(parent, checklist);
        startChecklistTicker();
    }

    private View manualEventHomeRow(ManualEvent event) {
        LinearLayout row = card(panelColor());
        row.setPadding(dp(14), dp(10), dp(12), dp(10));
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView dot = label("●", 11, parseColorSafe(event.color, Color.parseColor(ManualEvent.DEFAULT_COLOR)));
        titleRow.addView(dot, new LinearLayout.LayoutParams(dp(18), -2));
        TextView title = label(event.title, 14, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView time = label(event.timeRange(), 11, primaryColor());
        titleRow.addView(time);
        row.addView(titleRow);
        TextView meta = label(event.repeatLabel() + (event.note == null || event.note.trim().isEmpty()
                ? "" : " · " + event.note.trim()), 11, mutedColor());
        meta.setPadding(dp(18), dp(4), 0, 0);
        row.addView(meta);
        row.setOnClickListener(v -> openManualEvents());
        return row;
    }

    private void addManualEventOverlays(FrameLayout dayFrame, LocalDate date,
                                        ScheduleModels.Semester semester, int sectionHeight) {
        List<ManualEvent> events = ManualEventStore.onDate(manualEvents, date);
        if (events.isEmpty()) return;
        for (ManualEvent event : events) {
            float axisHeight = semester.sectionCount * (float) sectionHeight;
            float startOffset = ScheduleTimeLayout.offsetPx(semester, date, null,
                    event.localStartTime(), sectionHeight);
            float endOffset = ScheduleTimeLayout.offsetPx(semester, date, null,
                    event.localEndTime(), sectionHeight);
            int top = Math.round(clamp(startOffset, 0f, axisHeight));
            int height = Math.max(dp(2), Math.round(clamp(endOffset, 0f, axisHeight) - top));
            LinearLayout block = new LinearLayout(this);
            block.setOrientation(LinearLayout.VERTICAL);
            block.setPadding(dp(4), dp(2), dp(4), dp(2));
            int color = parseColorSafe(event.color, Color.parseColor(ManualEvent.DEFAULT_COLOR));
            block.setBackground(border(colorWithAlpha(color, 190), color, 5));
            block.setAlpha(0.94f);
            TextView title = label("日程 · " + event.title, 8, Color.WHITE);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            block.addView(title);
            if (height >= dp(30)) block.addView(label(event.timeRange(), 7, Color.WHITE));
            block.setOnClickListener(v -> openManualEvents());
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, height);
            params.topMargin = top;
            params.leftMargin = dp(1);
            params.rightMargin = dp(1);
            dayFrame.addView(block, params);
        }
    }

    private void addExamOverlays(FrameLayout dayFrame, LocalDate date,
                                 ScheduleModels.Semester semester, int sectionHeight) {
        if (!ExamStorage.showExams(store)) return;
        float axisHeight = semester.sectionCount * (float) sectionHeight;
        for (ScheduleModels.Exam exam : ExamStorage.examsOnDate(ExamStorage.load(store), date)) {
            List<Integer> sections = ExamStorage.examSections(semester, exam, date);
            LocalTime startTime = parseExamTime(exam.startTime);
            LocalTime endTime = parseExamTime(exam.endTime);
            float startOffset = startTime == null
                    ? ((sections.isEmpty() ? 0 : sections.get(0) - 1) * (float) sectionHeight)
                    : ScheduleTimeLayout.offsetPx(semester, date, exam.location,
                            startTime, sectionHeight);
            float endOffset = endTime == null
                    ? ((sections.isEmpty() ? 1 : sections.get(sections.size() - 1))
                            * (float) sectionHeight)
                    : ScheduleTimeLayout.offsetPx(semester, date, exam.location,
                            endTime, sectionHeight);
            int top = Math.round(clamp(startOffset, 0f, axisHeight));
            int height = Math.max(dp(2), Math.round(clamp(endOffset, 0f, axisHeight) - top));

            LinearLayout block = new LinearLayout(this);
            block.setOrientation(LinearLayout.VERTICAL);
            block.setPadding(dp(4), dp(2), dp(4), dp(2));
            int color = Color.parseColor(ExamStorage.EXAM_COLOR);
            block.setBackground(border(colorWithAlpha(color, 210), color, 5));
            TextView title = label(exam.name, 9, Color.WHITE);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            title.setMaxLines(Integer.MAX_VALUE);
            title.setEllipsize(null);
            block.addView(title);
            String time = exam.startTime;
            if (!exam.endTime.isEmpty()) time += "–" + exam.endTime;
            TextView timeLabel = label(time, 7, Color.WHITE);
            block.addView(timeLabel);
            TextView locationLabel = label(exam.location, 7, Color.WHITE);
            if (!exam.location.isEmpty()) block.addView(locationLabel);
            int widthSpec = View.MeasureSpec.makeMeasureSpec(allCoursesDayWidth(),
                    View.MeasureSpec.EXACTLY);
            int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            block.measure(widthSpec, heightSpec);
            if (block.getMeasuredHeight() > height) block.removeView(locationLabel);
            block.measure(widthSpec, heightSpec);
            if (block.getMeasuredHeight() > height) block.removeView(timeLabel);
            fitCourseMeetingTitle(block, allCoursesDayWidth(), height);
            block.setOnClickListener(v -> showExamDetailDialog(exam));
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, height);
            params.topMargin = top;
            params.leftMargin = dp(1);
            params.rightMargin = dp(1);
            dayFrame.addView(block, params);
        }
    }

    private float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    private LocalTime parseExamTime(String value) {
        try {
            String cleaned = value == null ? "" : value.trim();
            if (cleaned.length() >= 8) cleaned = cleaned.substring(0, 5);
            return cleaned.isEmpty() ? null : LocalTime.parse(cleaned);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void addChecklistHomeCard(LinearLayout parent, Checklist checklist) {
        LinearLayout card = card(panelColor());
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(checklist.title, 14, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView countdown = label(checklist.compactCountdownText(System.currentTimeMillis()),
                11, deadlineColor(checklist));
        titleRow.addView(countdown);
        card.addView(titleRow);
        TextView meta = label(checklist.doneCount() + "/" + checklist.items.size()
                + " 已完成 · 截止 " + checklist.deadlineDisplay(), 10, mutedColor());
        meta.setPadding(0, dp(4), 0, 0);
        card.addView(meta);
        addGap(card, 7);
        card.addView(checklistProgressBar(checklist.progress()),
                new LinearLayout.LayoutParams(-1, dp(5)));
        addGap(card, 7);
        card.addView(checklistItemPreview(checklist));
        card.setOnClickListener(v -> openChecklists());
        checklistCountdownModels.add(checklist);
        checklistCountdownViews.add(countdown);
        parent.addView(card);
    }

    private LinearLayout checklistItemPreview(Checklist checklist) {
        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.VERTICAL);
        if (checklist.items.isEmpty()) {
            preview.addView(label("还没有事项，点开清单添加", 11, mutedColor()));
            return preview;
        }
        int shown = Math.min(3, checklist.items.size());
        for (int i = 0; i < shown; i++) {
            Checklist.Item item = checklist.items.get(i);
            TextView row = label((item.done ? "☑ " : "☐ ") + item.text, 11,
                    item.done ? mutedColor() : textColor());
            row.setPadding(0, dp(2), 0, dp(2));
            preview.addView(row);
        }
        if (checklist.items.size() > shown) {
            preview.addView(label("还有 " + (checklist.items.size() - shown) + " 项", 10, mutedColor()));
        }
        return preview;
    }

    private View checklistProgressBar(float fraction) {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(Math.round(Math.max(0f, Math.min(1f, fraction)) * 100f));
        return bar;
    }

    private void startChecklistTicker() {
        if (root == null) return;
        root.removeCallbacks(checklistTicker);
        if (!checklistCountdownViews.isEmpty()) root.postDelayed(checklistTicker, 1000L);
    }

    private void updateChecklistCountdowns() {
        long now = System.currentTimeMillis();
        for (int i = 0; i < checklistCountdownViews.size()
                && i < checklistCountdownModels.size(); i++) {
            TextView view = checklistCountdownViews.get(i);
            Checklist checklist = checklistCountdownModels.get(i);
            if (view == null || checklist == null || view.getParent() == null) continue;
            view.setText(checklist.compactCountdownText(now));
            view.setTextColor(deadlineColor(checklist));
        }
    }

    private int deadlineColor(Checklist checklist) {
        if (checklist.allDone()) return Color.parseColor("#2E7D32");
        if (checklist.deadlineMillis() <= System.currentTimeMillis()) return Color.parseColor("#D32F2F");
        return mutedColor();
    }

    /** 打开网络自助页。 */
    private void openNetworkFee() {
        startActivity(new Intent(this, NetworkFeeActivity.class));
    }

    /** 与后台使用同一网费请求；只复用网费自己的会话，不传入门户密码。 */
    private void refreshNetworkFeeFromSession() {
        if (netFeeHttpFetching || !store.getBoolean(NetworkFeeSync.KEY_READY, false)
                || !isAutomaticEnabled(NetworkFeeSync.TARGET)) return;
        long now = System.currentTimeMillis();
        if (now - store.getLong("auto_last_" + NetworkFeeSync.TARGET, 0L)
                < intervalMillis(NetworkFeeSync.TARGET)) return;
        netFeeHttpFetching = true;
        new Thread(() -> {
            NetworkFeeSync.Result result = NetworkFeeSync.fetch(store);
            runOnUiThread(() -> {
                netFeeHttpFetching = false;
                if (!store.getBoolean(NetworkFeeSync.KEY_READY, false)) return;
                if (result.success()) {
                    NetworkFeeSync.save(this, store, result.balance);
                } else if (result.loginRequired) {
                    store.edit().putBoolean(NetworkFeeSync.KEY_READY, false).apply();
                }
                long attemptedAt = System.currentTimeMillis();
                SharedPreferences.Editor timeEditor = store.edit()
                        .putLong("auto_last_" + NetworkFeeSync.TARGET, attemptedAt);
                if (result.success()) timeEditor.putLong("last_success_" + NetworkFeeSync.TARGET, attemptedAt);
                timeEditor.apply();
                if (activityVisible) scheduleAllAutomaticUpdates(0L);
                syncBackgroundService();
            });
        }, "NetworkFeeBalance").start();
    }

    private void schedulePage() {
        scheduleContentView = null;
        scheduleViewport = null;
        scheduleSwipeIncoming = null;
        ScrollView scroll = page();
        LinearLayout l = column();
        // Keep the app bar baseline aligned with the other top-level pages.
        l.setPadding(dp(8), dp(14), dp(8), dp(26));
        scroll.addView(l);
        content.addView(scroll);

        LinearLayout header = pageHeader("课表", "一周课程总览");
        header.setPadding(dp(8), 0, dp(8), dp(12));
        ImageView updateSchedule = iconButton(R.drawable.ic_sync, "手动更新课表");
        updateSchedule.setOnClickListener(v -> openPortal("schedule", false));
        header.addView(updateSchedule, new LinearLayout.LayoutParams(dp(40), dp(40)));
        l.addView(header);

        if (semesters.isEmpty()) {
            l.addView(emptyHint("还没有课表数据"));
            addGap(l, 10);
            Button importButton = action("导入课表", true);
            importButton.setOnClickListener(v -> openPortal("schedule", false));
            l.addView(importButton, new LinearLayout.LayoutParams(-1, dp(46)));
            return;
        }

        ScheduleModels.Semester semester = selectedSemester();
        if (semester == null) {
            l.addView(emptyHint("请选择学期"));
            return;
        }

        LinearLayout tools = card(panelColor());
        LinearLayout topRow = new LinearLayout(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        Button semesterButton = action(semester.name, false);
        styleScheduleToolbarButton(semesterButton, false);
        semesterButton.setOnClickListener(v -> showSemesterPicker("选择学期", picked -> {
            selectedSemesterId = picked.id;
            ScheduleStorage.saveSelectedSemester(store, selectedSemesterId);
            scheduleWeekOffset = 0;
            scheduleMonthAnchor = LocalDate.parse(picked.startDate);
            semesterButton.setText(picked.name);
            replaceScheduleContent(picked);
        }));
        topRow.addView(semesterButton, new LinearLayout.LayoutParams(0, dp(42), 1));
        tools.addView(topRow);

        addGap(tools, 8);
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        modeRow.setPadding(dp(3), dp(3), dp(3), dp(3));
        modeRow.setBackground(border(colorWithAlpha(primaryColor(), 10), lineColor(), 8));
        Button weekMode = scheduleModeButton("本周", !scheduleShowMonth && !scheduleShowAllCourses);
        Button allMode = scheduleModeButton("全部课程", !scheduleShowMonth && scheduleShowAllCourses);
        Button monthMode = scheduleModeButton("月历", scheduleShowMonth);
        weekMode.setOnClickListener(v -> {
            scheduleShowMonth = false;
            scheduleShowAllCourses = false;
            refreshScheduleModeButtons(weekMode, allMode, monthMode);
            if (scheduleNavigationRow != null) scheduleNavigationRow.setVisibility(View.VISIBLE);
            replaceScheduleContent(selectedSemester());
        });
        allMode.setOnClickListener(v -> {
            scheduleShowMonth = false;
            scheduleShowAllCourses = true;
            refreshScheduleModeButtons(weekMode, allMode, monthMode);
            if (scheduleNavigationRow != null) scheduleNavigationRow.setVisibility(View.GONE);
            replaceScheduleContent(selectedSemester());
        });
        monthMode.setOnClickListener(v -> {
            ScheduleModels.Semester active = selectedSemester();
            scheduleShowMonth = true;
            scheduleShowAllCourses = false;
            scheduleMonthAnchor = weekStartForCurrentSelection(active);
            refreshScheduleModeButtons(weekMode, allMode, monthMode);
            if (scheduleNavigationRow != null) scheduleNavigationRow.setVisibility(View.VISIBLE);
            replaceScheduleContent(active);
        });
        modeRow.addView(weekMode, new LinearLayout.LayoutParams(0, dp(38), 1));
        addHorizontalGap(modeRow, 4);
        modeRow.addView(allMode, new LinearLayout.LayoutParams(0, dp(38), 1));
        addHorizontalGap(modeRow, 4);
        modeRow.addView(monthMode, new LinearLayout.LayoutParams(0, dp(38), 1));
        tools.addView(modeRow);
        addGap(tools, 8);
        LinearLayout switchRow = new LinearLayout(this);
        scheduleNavigationRow = switchRow;
        switchRow.setGravity(Gravity.CENTER_VERTICAL);
        Button prev = stepButton("‹");
        Button next = stepButton("›");
        Button today = action("本周", false);
        styleScheduleToolbarButton(prev, false);
        styleScheduleToolbarButton(next, false);
        styleScheduleToolbarButton(today, false);
        today.setOnClickListener(v -> {
            ScheduleModels.Semester active = selectedSemester();
            scheduleWeekOffset = 0;
            scheduleMonthAnchor = weekStartForCurrentSelection(active);
            replaceScheduleContent(active);
        });
        prev.setOnClickListener(v -> {
            animateSchedulePosition(semester, -1);
        });
        next.setOnClickListener(v -> {
            animateSchedulePosition(semester, 1);
        });
        switchRow.setVisibility(scheduleShowAllCourses && !scheduleShowMonth ? View.GONE : View.VISIBLE);
        switchRow.addView(prev, new LinearLayout.LayoutParams(dp(40), dp(38)));
        addHorizontalGap(switchRow, 8);
        switchRow.addView(today, new LinearLayout.LayoutParams(0, dp(38), 1));
        addHorizontalGap(switchRow, 8);
        switchRow.addView(next, new LinearLayout.LayoutParams(dp(40), dp(38)));
        tools.addView(switchRow);
        addGap(tools, 8);
        Switch examSwitch = settingSwitch("显示考试安排", ExamStorage.showExams(store));
        examSwitch.setOnCheckedChangeListener((button, checked) -> {
            store.edit().putBoolean(ExamStorage.SHOW_EXAMS_KEY, checked).apply();
            replaceScheduleContent(selectedSemester());
        });
        tools.addView(examSwitch);
        l.addView(tools);


        addGap(l, 12);
        scheduleViewport = new FrameLayout(this);
        scheduleViewport.setClipChildren(true);
        scheduleViewport.setClipToPadding(true);
        scheduleContentView = scheduleShowMonth ? buildMonthCalendar(semester) : buildWeekSchedule(semester);
        scheduleViewport.addView(scheduleContentView, new FrameLayout.LayoutParams(-1, -2));
        l.addView(scheduleViewport, new LinearLayout.LayoutParams(-1, -2));
    }

    private void gradesPage() {
        ScrollView scroll = page();
        LinearLayout l = column();
        scroll.addView(l);
        content.addView(scroll);

        LinearLayout header = pageHeader("成绩", "共 " + grades.size() + " 门课程");
        ImageView update = iconButton(R.drawable.ic_sync, "手动更新成绩");
        update.setOnClickListener(v -> openPortal("grades", false));
        header.addView(update, new LinearLayout.LayoutParams(dp(40), dp(40)));
        l.addView(header);

        LinearLayout summary = card(panelColor());
        summary.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout gpaMetric = new LinearLayout(this);
        gpaMetric.setOrientation(LinearLayout.VERTICAL);
        gpaMetric.setGravity(Gravity.CENTER_VERTICAL);
        gpaMetric.setPadding(dp(8), dp(4), dp(8), dp(4));
        gpaMetric.addView(label("总 GPA", 11, mutedColor()));
        TextView gpaValue = label(portraitGpaText(), 30, primaryColor());
        gpaValue.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        gpaMetric.addView(gpaValue);
        gpaMetric.addView(label("学生画像数据", 10, mutedColor()));
        summary.addView(gpaMetric, new LinearLayout.LayoutParams(0, dp(94), 6));
        View summaryDivider = new View(this);
        summaryDivider.setBackgroundColor(lineColor());
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(dp(1), dp(72));
        dividerParams.gravity = Gravity.CENTER_VERTICAL;
        summary.addView(summaryDivider, dividerParams);
        LinearLayout secondaryMetrics = new LinearLayout(this);
        secondaryMetrics.setOrientation(LinearLayout.VERTICAL);
        secondaryMetrics.addView(compactMetric("加权成绩",
                grades.isEmpty() ? "--" : weightedScore(), "分"),
                new LinearLayout.LayoutParams(-1, 0, 1));
        secondaryMetrics.addView(compactMetric("课程",
                String.valueOf(grades.size()), "门"),
                new LinearLayout.LayoutParams(-1, 0, 1));
        summary.addView(secondaryMetrics, new LinearLayout.LayoutParams(0, dp(94), 5));
        l.addView(summary);

        l.addView(section("成绩明细"));
        if (grades.isEmpty()) {
            l.addView(emptyHint("还没有成绩"));
        } else {
            LinearLayout gradeList = card(panelColor());
            gradeList.setPadding(dp(14), 0, dp(14), 0);
            for (GradeRecord grade : grades) gradeList.addView(gradeRow(grade));
            l.addView(gradeList);
        }
    }

    private void managePage() {
        ScrollView scroll = page();
        LinearLayout l = column();
        scroll.addView(l);
        content.addView(scroll);

        l.addView(pageHeader("管理", "课程、学期与数据工具"));

        l.addView(section("校园网费"));
        LinearLayout customCard = card(panelColor());
        customCard.setPadding(dp(14), 0, dp(8), 0);
        addActionNavigation(customCard, "校园网费", "余额、套餐和上网明细",
                R.drawable.ic_sync, this::openNetworkFee, false);
        l.addView(customCard);

        l.addView(section("课程数据"));
        LinearLayout syncCard = card(panelColor());
        syncCard.setPadding(dp(14), 0, dp(8), 0);
        addActionNavigation(syncCard, "手动更新课表", "从教务系统读取当前学期",
                R.drawable.ic_sync, () -> openPortal("schedule", false), false);
        l.addView(syncCard);

        LinearLayout semesterHeader = sectionHeader("学期");
        l.addView(semesterHeader);
        if (semesters.isEmpty()) {
            l.addView(emptyHint("还没有学期"));
        } else {
            LinearLayout semesterList = card(panelColor());
            semesterList.setPadding(dp(14), 0, dp(8), 0);
            for (int i = 0; i < semesters.size(); i++) {
                ScheduleModels.Semester value = semesters.get(i);
                semesterList.addView(semesterManageRow(value));
                if (i < semesters.size() - 1) semesterList.addView(settingDivider());
            }
            l.addView(semesterList);
        }

        LinearLayout courseHeader = sectionHeader("课程");
        l.addView(courseHeader);
        ScheduleModels.Semester semester = selectedSemester();
        if (semester == null) {
            l.addView(emptyHint("请选择学期后再管理课程"));
        } else {
            Button picker = action("当前学期：" + semester.name, false);
            picker.setOnClickListener(v -> showSemesterPicker("切换学期", picked -> {
                selectedSemesterId = picked.id;
                ScheduleStorage.saveSelectedSemester(store, selectedSemesterId);
                showTab(TAB_MANAGE);
            }));
            l.addView(picker, new LinearLayout.LayoutParams(-1, dp(42)));
            addGap(l, 8);
            List<ScheduleModels.Course> semesterCourses = sortedCourses(coursesForSemester(semester.id));
            if (semesterCourses.isEmpty()) {
                l.addView(emptyHint("该学期还没有课程"));
            } else {
                LinearLayout courseList = card(panelColor());
                courseList.setPadding(dp(14), 0, dp(8), 0);
                for (int i = 0; i < semesterCourses.size(); i++) {
                    courseList.addView(courseManageRow(semesterCourses.get(i)));
                    if (i < semesterCourses.size() - 1) courseList.addView(settingDivider());
                }
                l.addView(courseList);
            }
        }

    }

    private void settingsPage() {
        ScrollView scroll = page();
        LinearLayout l = column();
        scroll.addView(l);
        content.addView(scroll);

        if (settingsPanel.isEmpty()) {
            l.addView(pageHeader("设置", "账号、同步与显示"));
            addSettingsRoot(l);
            return;
        }

        String title;
        String subtitle;
        switch (settingsPanel) {
            case "account":
                title = "账号";
                subtitle = "统一身份认证账号";
                break;
            case "updates":
                title = "自动更新";
                subtitle = "后台同步频率与运行方式";
                break;
            case "manual_updates":
                title = "手动更新";
                subtitle = "采集过程中的网页显示";
                break;
            case "notifications":
                title = "通知";
                subtitle = "数据变化时提醒";
                break;
            case "electricity":
                title = "电费提醒";
                subtitle = "余额不足阈值";
                break;
            case "bus":
                title = "校车提醒";
                subtitle = "预约状态与发车前提醒";
                break;
            case "appearance":
                title = "外观";
                subtitle = "主题与显示模式";
                break;
            case "data":
                title = "数据";
                subtitle = "课表备份与恢复";
                break;
            default:
                title = "关于";
                subtitle = "应用信息与许可";
                break;
        }
        l.addView(settingsPanelHeader(title, subtitle));
        switch (settingsPanel) {
            case "account":
                addAccountSettings(l);
                break;
            case "updates":
                addUpdateSettings(l);
                break;
            case "manual_updates":
                addManualUpdateSettings(l);
                break;
            case "notifications":
                addNotificationSettings(l);
                break;
            case "electricity":
                addElectricitySettings(l);
                break;
            case "bus":
                addBusSettings(l);
                break;
            case "appearance":
                addAppearanceSettings(l);
                break;
            case "data":
                addDataSettings(l);
                break;
            default:
                addAboutSettings(l);
                break;
        }
    }

    private void addSettingsRoot(LinearLayout parent) {
        String[] credentials = readCredentials();
        String accountSummary = credentials[0].isEmpty() ? "尚未登录"
                : store.getBoolean("credentials_verified", true) ? maskAccount(credentials[0]) : "登录验证失败";
        parent.addView(section("账户与同步"));
        LinearLayout sync = card(panelColor());
        sync.setPadding(dp(14), 0, dp(8), 0);
        addSettingNavigation(sync, "账号", accountSummary, "account", true);
        addSettingNavigation(sync, "自动更新", automaticUpdateSummary(), "updates", true);
        addSettingNavigation(sync, "手动更新", manualUpdateSummary(), "manual_updates", true);
        addSettingNavigation(sync, "通知", notificationSummary(), "notifications", true);
        addSettingNavigation(sync, "校车提醒", busReminderSummary(), "bus", false);
        parent.addView(sync);

        parent.addView(section("偏好"));
        LinearLayout preferences = card(panelColor());
        preferences.setPadding(dp(14), 0, dp(8), 0);
        addSettingNavigation(preferences, "电费提醒",
                electricityAlertEnabled ? "低于 " + scoreDf.format(electricityAlertThreshold) + " 度时提醒" : "已关闭",
                "electricity", true);
        addSettingNavigation(preferences, "外观", darkMode ? "深色模式" : "浅色模式", "appearance", false);
        preferences.addView(settingDivider());
        Switch mattersSwitch = settingSwitch("显示事项页面", mattersEnabled);
        mattersSwitch.setOnCheckedChangeListener((button, checked) -> {
            mattersEnabled = checked;
            store.edit().putBoolean("matters_enabled", checked).apply();
            showTab(checked ? currentTab : validTab(currentTab), true);
        });
        preferences.addView(mattersSwitch, new LinearLayout.LayoutParams(-1, dp(48)));
        parent.addView(preferences);

        parent.addView(section("其他"));
        LinearLayout other = card(panelColor());
        other.setPadding(dp(14), 0, dp(8), 0);
        addSettingNavigation(other, "数据", "导入或导出课表数据", "data", true);
        addSettingNavigation(other, "关于", "翱翔助手 " + appVersion(), "about", false);
        parent.addView(other);
    }

    private void addAccountSettings(LinearLayout parent) {
        String[] credentials = readCredentials();
        boolean verified = store.getBoolean("credentials_verified", true);
        LinearLayout account = card(panelColor());
        boolean webSessionVerified = store.getBoolean("web_session_verified", false)
                && store.getBoolean("credentials_verified", true);
        String accountText = credentials[0].isEmpty()
                ? (webSessionVerified ? "统一认证已登录" : "尚未登录") : maskAccount(credentials[0]);
        TextView accountTitle = label(accountText, 15, textColor());
        accountTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        account.addView(accountTitle);
        if (!credentials[0].isEmpty() && !verified) {
            account.addView(label("账号尚未通过登录验证", 12, Color.rgb(196, 72, 72)));
        }
        addGap(account, 10);
        LinearLayout actions = new LinearLayout(this);
        String signInText = credentials[0].isEmpty()
                ? (webSessionVerified ? "更换账号" : "登录") : verified ? "更换账号" : "重新登录";
        Button signIn = action(signInText, true);
        signIn.setOnClickListener(v -> {
            if (credentials[0].isEmpty() || !verified) beginInteractiveLogin("validate", false);
            else switchAccount();
        });
        Button signOut = action("退出登录", false);
        signOut.setEnabled(!credentials[0].isEmpty() || webSessionVerified);
        signOut.setOnClickListener(v -> signOut());
        actions.addView(signIn, new LinearLayout.LayoutParams(0, dp(42), 1));
        addHorizontalGap(actions, 8);
        actions.addView(signOut, new LinearLayout.LayoutParams(0, dp(42), 1));
        account.addView(actions);
        addGap(account, 10);
        boolean longSessionReady = AxxtSession.hasUsableToken(this, store);
        Button sessionButton = action(longSessionReady ? "刷新长期会话" : "建立长期会话", true);
        sessionButton.setEnabled(!axxtLoginRunning);
        sessionButton.setOnClickListener(v -> requestLongSession());
        account.addView(sessionButton, new LinearLayout.LayoutParams(-1, dp(42)));
        parent.addView(account);
    }

    private void addUpdateSettings(LinearLayout parent) {
        addAutomaticUpdateControls(parent, "成绩", "grades");
        addAutomaticUpdateControls(parent, "课表", "schedule");
        addAutomaticUpdateControls(parent, "电费", "electricity");
        addAutomaticUpdateControls(parent, "校车", "bus");
        addAutomaticUpdateControls(parent, "网费", NetworkFeeSync.TARGET);

        parent.addView(section("运行"));
        LinearLayout runCard = card(panelColor());
        Switch bootSwitch = settingSwitch("开机后恢复自动更新", bootAutoStart);
        bootSwitch.setOnCheckedChangeListener((button, checked) -> {
            bootAutoStart = checked;
            store.edit().putBoolean("boot_auto_start", checked).apply();
            if (checked) scheduleBackgroundPermissionPrompt(250L);
        });
        runCard.addView(bootSwitch, new LinearLayout.LayoutParams(-1, dp(48)));
        parent.addView(runCard);

        parent.addView(section("后台权限"));
        LinearLayout permissionCard = card(panelColor());
        addBackgroundPermissionRow(permissionCard, "通知",
                hasNotificationPermission() ? "已授权" : "未授权，后台结果可能无法提醒",
                this::requestNotificationPermission, true);
        addBackgroundPermissionRow(permissionCard, "定时唤醒",
                BackgroundPermissionUtils.canScheduleExactAlarms(this) ? "已授权" : "未授权，将使用延迟唤醒",
                this::requestExactAlarmPermission, true);
        addBackgroundPermissionRow(permissionCard, "后台运行",
                BackgroundPermissionUtils.isIgnoringBatteryOptimizations(this) ? "已允许" : "受电池优化限制",
                this::requestBatteryOptimizationPermission, true);
        boolean hasBackgroundPowerSettings =
                BackgroundPermissionUtils.hasDedicatedBackgroundPowerSettings(this);
        addBackgroundPermissionRow(permissionCard, "自启动与后台启动",
                "无法检测，请自行确认",
                this::requestAutostartSettings, hasBackgroundPowerSettings);
        if (hasBackgroundPowerSettings) {
            addBackgroundPermissionRow(permissionCard, "后台耗电",
                    "无法检测，请选择“允许后台耗电”",
                    this::requestBackgroundPowerSettings, false);
        }
        parent.addView(permissionCard);
    }

    private void addBackgroundPermissionRow(LinearLayout parent, String heading, String summary,
                                            Runnable action, boolean divider) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(heading, 14, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.addView(title);
        TextView status = label(summary, 11, mutedColor());
        text.addView(status);
        if ("通知".equals(heading)) notificationPermissionStatusView = status;
        else if ("定时唤醒".equals(heading)) exactAlarmPermissionStatusView = status;
        else if ("后台运行".equals(heading)) batteryPermissionStatusView = status;
        else if ("自启动与后台启动".equals(heading)) autostartPermissionStatusView = status;
        row.addView(text, new LinearLayout.LayoutParams(0, dp(58), 1));
        Button open = action("设置", false);
        open.setOnClickListener(v -> action.run());
        row.setOnClickListener(v -> action.run());
        row.addView(open, new LinearLayout.LayoutParams(dp(76), dp(38)));
        parent.addView(row);
        if (divider) parent.addView(settingDivider());
    }

    private void addManualUpdateSettings(LinearLayout parent) {
        LinearLayout browserCard = card(panelColor());
        Switch electricityBrowser = settingSwitch("更新电费时显示网页", showElectricityCollectionWeb);
        electricityBrowser.setOnCheckedChangeListener((button, checked) -> {
            showElectricityCollectionWeb = checked;
            store.edit().putBoolean("show_electricity_collection_web", checked).apply();
        });
        browserCard.addView(electricityBrowser, new LinearLayout.LayoutParams(-1, dp(48)));
        browserCard.addView(settingDivider());

        Switch gradeBrowser = settingSwitch("更新成绩时显示网页", showGradeCollectionWeb);
        gradeBrowser.setOnCheckedChangeListener((button, checked) -> {
            showGradeCollectionWeb = checked;
            store.edit().putBoolean("show_grade_collection_web", checked).apply();
        });
        browserCard.addView(gradeBrowser, new LinearLayout.LayoutParams(-1, dp(48)));
        browserCard.addView(settingDivider());

        Switch scheduleBrowser = settingSwitch("更新课表时显示网页", showScheduleCollectionWeb);
        scheduleBrowser.setOnCheckedChangeListener((button, checked) -> {
            showScheduleCollectionWeb = checked;
            store.edit().putBoolean("show_schedule_collection_web", checked).apply();
        });
        browserCard.addView(scheduleBrowser, new LinearLayout.LayoutParams(-1, dp(48)));
        browserCard.addView(settingDivider());

        Switch busBrowser = settingSwitch("更新校车时显示网页", showBusCollectionWeb);
        busBrowser.setOnCheckedChangeListener((button, checked) -> {
            showBusCollectionWeb = checked;
            store.edit().putBoolean("show_bus_collection_web", checked).apply();
        });
        browserCard.addView(busBrowser, new LinearLayout.LayoutParams(-1, dp(48)));
        parent.addView(browserCard);
    }

    private void addNotificationSettings(LinearLayout parent) {
        LinearLayout notificationCard = card(panelColor());
        Switch gradeNotice = settingSwitch("成绩有更新时通知", gradeUpdateNotificationEnabled);
        gradeNotice.setOnCheckedChangeListener((button, checked) -> {
            gradeUpdateNotificationEnabled = checked;
            store.edit().putBoolean("grade_update_notification_enabled", checked).apply();
            if (checked) requestNotificationPermission();
            else getSystemService(NotificationManager.class).cancel(1001);
        });
        notificationCard.addView(gradeNotice, new LinearLayout.LayoutParams(-1, dp(48)));
        notificationCard.addView(settingDivider());
        Switch scheduleNotice = settingSwitch("课表有更新时通知", scheduleUpdateNotificationEnabled);
        scheduleNotice.setOnCheckedChangeListener((button, checked) -> {
            scheduleUpdateNotificationEnabled = checked;
            store.edit().putBoolean("schedule_update_notification_enabled", checked).apply();
            if (checked) requestNotificationPermission();
            else getSystemService(NotificationManager.class).cancel(1003);
        });
        notificationCard.addView(scheduleNotice, new LinearLayout.LayoutParams(-1, dp(48)));
        parent.addView(notificationCard);
    }

    private void addBusSettings(LinearLayout parent) {
        LinearLayout card = card(panelColor());
        Switch statusSwitch = settingSwitch("预约状态变化时通知", busStatusReminderEnabled);
        statusSwitch.setOnCheckedChangeListener((button, checked) -> {
            busStatusReminderEnabled = checked;
            store.edit().putBoolean("bus_status_reminder_enabled", checked).apply();
            if (checked) requestNotificationPermission();
        });
        card.addView(statusSwitch, new LinearLayout.LayoutParams(-1, dp(48)));
        card.addView(settingDivider());

        Switch departureSwitch = settingSwitch("发车前 30 分钟提醒", busDepartureReminderEnabled);
        departureSwitch.setOnCheckedChangeListener((button, checked) -> {
            busDepartureReminderEnabled = checked;
            store.edit().putBoolean("bus_departure_reminder_enabled", checked).apply();
            if (checked) requestNotificationPermission();
            checkBusDepartureReminders();
            syncBackgroundService();
        });
        card.addView(departureSwitch, new LinearLayout.LayoutParams(-1, dp(48)));
        parent.addView(card);

        LinearLayout summary = card(panelColor());
        summary.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView current = label(busSyncSummary(), 12, mutedColor());
        current.setLineSpacing(dp(2), 1f);
        summary.addView(current);
        addGap(summary, 10);
        LinearLayout actions = new LinearLayout(this);
        Button details = action("查看班次", false);
        details.setOnClickListener(v -> showBusDetails());
        actions.addView(details, new LinearLayout.LayoutParams(0, dp(40), 1));
        addHorizontalGap(actions, 8);
        Button update = action("立即更新", false);
        update.setOnClickListener(v -> openPortal("bus", false));
        actions.addView(update, new LinearLayout.LayoutParams(0, dp(40), 1));
        summary.addView(actions);
        parent.addView(summary);

        LinearLayout hint = card(panelColor());
        hint.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView note = label("发车提醒会在预约班次前 30 分钟由系统唤醒；"
                + "自动更新间隔可在「自动更新 → 校车」中调整。", 11, mutedColor());
        note.setLineSpacing(dp(3), 1f);
        hint.addView(note);
        parent.addView(hint);
    }

    private String busReminderSummary() {
        if (busDepartureReminderEnabled && busStatusReminderEnabled) return "状态变化与发车前 30 分钟";
        if (busDepartureReminderEnabled) return "发车前 30 分钟";
        if (busStatusReminderEnabled) return "仅状态变化";
        return "已关闭";
    }

    private void addElectricitySettings(LinearLayout parent) {
        LinearLayout electricityCard = card(panelColor());
        LinearLayout alertRow = new LinearLayout(this);
        alertRow.setGravity(Gravity.CENTER_VERTICAL);
        Switch alertSwitch = settingSwitch("余额不足提醒", electricityAlertEnabled);
        alertRow.addView(alertSwitch, new LinearLayout.LayoutParams(0, dp(52), 1));
        EditText thresholdInput = new EditText(this);
        thresholdInput.setSingleLine(true);
        thresholdInput.setGravity(Gravity.CENTER);
        thresholdInput.setIncludeFontPadding(false);
        thresholdInput.setTextSize(16);
        thresholdInput.setPadding(dp(8), 0, dp(8), dp(1));
        thresholdInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        thresholdInput.setText(scoreDf.format(electricityAlertThreshold));
        thresholdInput.setBackground(border(surfaceColor(), lineColor(), 5));
        alertRow.addView(thresholdInput, new LinearLayout.LayoutParams(dp(84), dp(42)));
        TextView unit = label("度", 13, mutedColor());
        unit.setGravity(Gravity.CENTER);
        alertRow.addView(unit, new LinearLayout.LayoutParams(dp(28), dp(38)));
        electricityCard.addView(alertRow);
        alertSwitch.setOnCheckedChangeListener((button, checked) -> {
            electricityAlertEnabled = checked;
            store.edit().putBoolean("electricity_alert_enabled", checked).apply();
            if (checked) requestNotificationPermission();
            else store.edit().putBoolean("electricity_alert_active", false).apply();
        });
        LinearLayout electricityActions = new LinearLayout(this);
        Button saveThreshold = action("保存余量", false);
        saveThreshold.setOnClickListener(v -> saveElectricityThreshold(thresholdInput));
        Button updateElectricity = action("立即更新", false);
        updateElectricity.setOnClickListener(v -> openPortal("electricity", false));
        electricityActions.addView(saveThreshold, new LinearLayout.LayoutParams(0, dp(40), 1));
        addHorizontalGap(electricityActions, 8);
        electricityActions.addView(updateElectricity, new LinearLayout.LayoutParams(0, dp(40), 1));
        electricityCard.addView(electricityActions);
        parent.addView(electricityCard);
    }

    private void addAppearanceSettings(LinearLayout parent) {
        LinearLayout appearance = card(panelColor());
        Switch darkSwitch = settingSwitch("深色模式", darkMode);
        darkSwitch.setOnCheckedChangeListener((button, checked) -> {
            darkMode = checked;
            saveTheme();
            applyWindowTheme();
            showTab(TAB_SETTINGS, true);
        });
        appearance.addView(darkSwitch, new LinearLayout.LayoutParams(-1, dp(48)));
        appearance.addView(settingDivider());
        LinearLayout startupRow = new LinearLayout(this);
        startupRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView startupTitle = label("打开 App 时进入", 14, textColor());
        startupRow.addView(startupTitle, new LinearLayout.LayoutParams(0, dp(52), 1));
        List<Integer> availableTabs = new ArrayList<>();
        List<String> availableLabels = new ArrayList<>();
        String[] allStartupLabels = {"首页", "课表", "成绩", "事项", "管理", "设置"};
        for (int index = 0; index < NAV_TABS.length; index++) {
            if (NAV_TABS[index] == TAB_MATTERS && !mattersEnabled) continue;
            availableTabs.add(NAV_TABS[index]);
            availableLabels.add(allStartupLabels[index]);
        }
        Spinner startupPicker = new Spinner(this);
        ArrayAdapter<String> startupAdapter = themedSpinnerAdapter(availableLabels.toArray(new String[0]));
        startupPicker.setAdapter(startupAdapter);
        for (int index = 0; index < availableTabs.size(); index++) {
            if (availableTabs.get(index) == startupTab()) startupPicker.setSelection(index);
        }
        final boolean[] startupInitialized = {false};
        startupPicker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                                 int position, long id) {
                if (!startupInitialized[0]) {
                    startupInitialized[0] = true;
                    return;
                }
                if (position >= 0 && position < availableTabs.size()) {
                    store.edit().putInt(STARTUP_TAB, availableTabs.get(position)).apply();
                }
            }

            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        startupRow.addView(startupPicker, new LinearLayout.LayoutParams(dp(132), dp(48)));
        appearance.addView(startupRow);
        appearance.addView(settingDivider());
        addGap(appearance, 10);
        LinearLayout swatchRow = new LinearLayout(this);
        swatchRow.setGravity(Gravity.CENTER_VERTICAL);
        for (String color : ScheduleModels.PRESET_COLORS) {
            View swatch = colorSwatch(color, themeColor.equals(color));
            swatch.setOnClickListener(v -> {
                themeColor = color;
                saveTheme();
                applyWindowTheme();
                showTab(TAB_SETTINGS, true);
            });
            swatchRow.addView(swatch);
            addHorizontalGap(swatchRow, 8);
        }
        appearance.addView(swatchRow);
        parent.addView(appearance);
    }

    private void addDataSettings(LinearLayout parent) {
        LinearLayout dataCard = card(panelColor());
        LinearLayout dataActions = new LinearLayout(this);
        Button export = action("导出课表数据", false);
        export.setOnClickListener(v -> exportBackup());
        Button importData = action("导入课表数据", false);
        importData.setOnClickListener(v -> showImportOptions());
        dataActions.addView(export, new LinearLayout.LayoutParams(0, dp(42), 1));
        addHorizontalGap(dataActions, 8);
        dataActions.addView(importData, new LinearLayout.LayoutParams(0, dp(42), 1));
        dataCard.addView(dataActions);
        parent.addView(dataCard);
    }

    /** 导入入口提供文件与扫码两种方式。 */
    private void showImportOptions() {
        String[] options = {"从文件导入", "扫描二维码导入"};
        new AlertDialog.Builder(this)
                .setTitle("导入课表数据")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) requestImportBackup();
                    else startQrImport();
                })
                .show();
    }

    private void startQrImport() {
        if (checkSelfPermission(android.Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION);
            return;
        }
        startActivityForResult(new Intent(this, QrScanActivity.class), REQUEST_SCAN_QR);
    }

    private void addAboutSettings(LinearLayout parent) {
        LinearLayout identity = card(panelColor());
        TextView name = label("翱翔助手", 20, textColor());
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        identity.addView(name);
        identity.addView(label("版本 " + appVersion(), 13, mutedColor()));
        addGap(identity, 12);
        identity.addView(label("包名", 11, mutedColor()));
        identity.addView(label(getPackageName(), 13, textColor()));
        addGap(identity, 12);
        identity.addView(label("用户群号", 11, mutedColor()));
        TextView groupNumber = label(USER_GROUP_NUMBER, 15, textColor());
        groupNumber.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        groupNumber.setTextIsSelectable(true);
        identity.addView(groupNumber);
        parent.addView(identity);

        parent.addView(section("项目"));
        LinearLayout project = card(panelColor());
        TextView repository = label("项目仓库", 14, textColor());
        repository.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        project.addView(repository);
        project.addView(label("GitHub 与 GitCode 同步发布", 12, mutedColor()));
        addGap(project, 10);
        Button checkUpdate = action("检查更新", true);
        checkUpdate.setOnClickListener(v -> checkForUpdates(true));
        project.addView(checkUpdate, new LinearLayout.LayoutParams(-1, dp(42)));
        addGap(project, 8);
        Button openRepository = action("打开 GitCode", false);
        openRepository.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://gitcode.com/lorcas/aoxiang-assistant"))));
        project.addView(openRepository, new LinearLayout.LayoutParams(-1, dp(42)));
        parent.addView(project);

        parent.addView(section("支持开发"));
        LinearLayout support = card(panelColor());
        TextView supportTitle = label("如果翱翔助手对你有帮助", 15, textColor());
        supportTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        support.addView(supportTitle);
        TextView supportBody = label(
                "翱翔助手持续免费、无广告。赞赏完全自愿，将用于持续开发、维护，不影响任何功能。感谢你的使用与反馈。主包真的没钱用GPT开发了🥺🥺",
                12, mutedColor());
        supportBody.setLineSpacing(dp(2), 1.08f);
        support.addView(supportBody);
        addGap(support, 12);
        ImageView donationCode = new ImageView(this);
        donationCode.setImageResource(R.drawable.support_wechat);
        donationCode.setScaleType(ImageView.ScaleType.FIT_CENTER);
        donationCode.setAdjustViewBounds(true);
        donationCode.setContentDescription("微信赞赏码");
        donationCode.setBackground(bg(Color.WHITE, 12));
        support.addView(donationCode, new LinearLayout.LayoutParams(-1, dp(360)));
        parent.addView(support);

        parent.addView(section("说明"));
        LinearLayout notice = card(panelColor());
        notice.addView(label("本应用不是西北工业大学官方应用。", 13, textColor()));
        addGap(notice, 8);
        notice.addView(label("课表功能参考 Whippap/soaring-schedule-remake。", 12, mutedColor()));
        parent.addView(notice);
    }

    private View buildWeekSchedule(ScheduleModels.Semester semester) {
        SwipeLayout wrap = new SwipeLayout(this, semester, false);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(bg(surfaceColor(), 5));
        wrap.setPadding(dp(4), dp(10), dp(4), dp(10));

        int week = currentScheduleWeek(semester);
        LocalDate weekStart = weekStartForSelection(semester, week);
        int sectionHeight = scheduleSectionHeightPx(semester);
        TextView caption = label(semester.name + (scheduleShowAllCourses ? " · 全部课程" : " · 第" + week + "周"), 14, textColor());
        caption.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        wrap.addView(caption);
        addGap(wrap, 8);

        LinearLayout board = new LinearLayout(this);
        board.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(dayHeader("", ""), new LinearLayout.LayoutParams(dp(44), dp(48)));
        for (int day = 1; day <= 7; day++) {
            LocalDate date = weekStart.plusDays(day - 1);
            View dayHeader = dayHeader(dayLabel(day).substring(1),
                    scheduleShowAllCourses ? "" : monthDayFormatter.format(date));
            if (date.equals(LocalDate.now()) && !scheduleShowAllCourses) {
                dayHeader.setBackground(border(primaryColorWithAlpha(24), primaryColorWithAlpha(88), 6));
            }
            head.addView(dayHeader, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        board.addView(head);

        List<ScheduleModels.Course> weekCourses = coursesForWeek(semester, week);
        if (scheduleShowAllCourses) {
            board.addView(buildAllCoursesWeekBody(semester, sectionHeight));
            wrap.addView(board, new LinearLayout.LayoutParams(-1, -2));
            return wrap;
        }

        LinearLayout body = new LinearLayout(this);
        body.setGravity(Gravity.TOP);
        boolean friendshipOnly = ScheduleUtils.allMeetingsUseFriendshipCampus(weekCourses, week);
        LocalDate axisDate = friendshipOnly
                ? firstMeetingDateForWeek(weekCourses, semester, week)
                : null;
        LinearLayout timeColumn = new LinearLayout(this);
        timeColumn.setOrientation(LinearLayout.VERTICAL);
        for (int section = 1; section <= semester.sectionCount; section++) {
            timeColumn.addView(sectionLabel(semester, section,
                            friendshipOnly ? "友谊" : null, axisDate),
                    new LinearLayout.LayoutParams(-1, sectionHeight));
        }
        body.addView(timeColumn, new LinearLayout.LayoutParams(dp(44), -2));

        for (int day = 1; day <= 7; day++) {
            LinearLayout dayColumn = new LinearLayout(this);
            dayColumn.setOrientation(LinearLayout.VERTICAL);
            int section = 1;
            while (section <= semester.sectionCount) {
                ScheduleModels.Course starting = courseStartingAt(weekCourses, week, day, section);
                if (starting == null) {
                    dayColumn.addView(emptyCell(), new LinearLayout.LayoutParams(-1, sectionHeight));
                    section++;
                } else {
                    int span = spanForCourse(starting, week, day, section);
                    View block = courseBlock(starting, week, day, section);
                    dayColumn.addView(block,
                            new LinearLayout.LayoutParams(-1, sectionHeight * span));
                    section += span;
                }
            }
            FrameLayout dayFrame = new FrameLayout(this);
            dayFrame.addView(dayColumn, new FrameLayout.LayoutParams(-1, -2));
            // 把当天的日程叠在课程格子上。
            LocalDate date = weekStart.plusDays(day - 1);
            addManualEventOverlays(dayFrame, date, semester, sectionHeight);
            addExamOverlays(dayFrame, date, semester, sectionHeight);
            body.addView(dayFrame, new LinearLayout.LayoutParams(0, -2, 1));
        }
        board.addView(body);
        wrap.addView(board, new LinearLayout.LayoutParams(-1, -2));
        return wrap;
    }

    private View buildAllCoursesWeekBody(ScheduleModels.Semester semester, int sectionHeight) {
        LinearLayout body = new LinearLayout(this);
        body.setGravity(Gravity.TOP);
        List<ScheduleModels.Course> allCourses = sortedCourses(coursesForSemester(semester.id));
        boolean friendshipOnly = allCoursesUseFriendshipCampus(allCourses);
        LocalDate axisDate = friendshipOnly ? firstMeetingDateForAllCourses(allCourses, semester) : null;
        LinearLayout timeColumn = new LinearLayout(this);
        timeColumn.setOrientation(LinearLayout.VERTICAL);
        for (int section = 1; section <= semester.sectionCount; section++) {
            timeColumn.addView(sectionLabel(semester, section, friendshipOnly ? "友谊" : null, axisDate),
                    new LinearLayout.LayoutParams(-1, sectionHeight));
        }
        body.addView(timeColumn, new LinearLayout.LayoutParams(dp(44), -2));

        for (int day = 1; day <= 7; day++) {
            LinearLayout dayColumn = new LinearLayout(this);
            dayColumn.setOrientation(LinearLayout.VERTICAL);
            int section = 1;
            while (section <= semester.sectionCount) {
                List<CourseMeeting> meetings = allMeetingsStartingAt(allCourses, day, section);
                if (meetings.isEmpty()) {
                    dayColumn.addView(emptyCell(), new LinearLayout.LayoutParams(-1, sectionHeight));
                    section++;
                    continue;
                }
                int span = 1;
                for (CourseMeeting meeting : meetings) {
                    span = Math.max(span, Collections.max(meeting.slot.classSections) - section + 1);
                }
                View block = allCourseBlock(meetings, sectionHeight, span, semester, day);
                dayColumn.addView(block, new LinearLayout.LayoutParams(-1, block.getTag() instanceof Integer
                        ? (Integer) block.getTag() : sectionHeight * span));
                section += span;
            }
            body.addView(dayColumn, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return body;
    }

    private View allCourseBlock(List<CourseMeeting> meetings, int sectionHeight, int span,
                                ScheduleModels.Semester semester, int day) {
        int blockHeight = sectionHeight * span;
        int perCourseHeight = Math.max(1, blockHeight / meetings.size());
        int dayWidth = allCoursesDayWidth();
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setBackgroundColor(Color.TRANSPARENT);
        for (CourseMeeting meeting : meetings) {
            View full = courseMeetingBlock(meeting, semester, day, 2);
            full.measure(View.MeasureSpec.makeMeasureSpec(dayWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            View child;
            if (full.getMeasuredHeight() <= perCourseHeight) {
                child = full;
            } else {
                View normal = courseMeetingBlock(meeting, semester, day, 1);
                normal.measure(View.MeasureSpec.makeMeasureSpec(dayWidth, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                child = normal.getMeasuredHeight() <= perCourseHeight
                        ? normal : courseMeetingBlock(meeting, semester, day, 0);
            }
            fitCourseMeetingTitle(child, dayWidth, perCourseHeight);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, perCourseHeight);
            block.addView(child, params);
        }
        block.setTag(blockHeight);
        return block;
    }

    private View courseMeetingBlock(CourseMeeting meeting, ScheduleModels.Semester semester,
                                    int day, int detailLevel) {
        ScheduleModels.Course course = meeting.course;
        ScheduleModels.TimeSlot slot = meeting.slot;
        int fill = scheduleCourseFill(course.color);
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setBackground(border(fill, lineColor(), 5));
        block.setPadding(dp(3), dp(3), dp(3), dp(3));

        int textColor = scheduleCourseTextColor();
        TextView title = label(course.name, 8, textColor);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        // Long course names must wrap instead of being silently clipped in the
        // narrow all-courses columns. The surrounding block still keeps its
        // fixed height; secondary details are reduced first when space is tight.
        title.setMaxLines(Integer.MAX_VALUE);
        title.setEllipsize(null);
        title.setHorizontallyScrolling(false);
        block.addView(title);
        if (detailLevel >= 1) {
            String location = slot.location != null ? slot.location : course.location;
            String time = allCourseMeetingTime(semester, slot, day);
            if (detailLevel == 1) {
                int weekBreak = time.indexOf('\n');
                if (weekBreak >= 0) {
                    int end = time.indexOf('\n', weekBreak + 1);
                    time = end >= 0 ? time.substring(0, end) : time;
                }
            }
            if (!time.isEmpty()) block.addView(scheduleCourseLabel(time, 8));
            if (location != null && !location.trim().isEmpty()) {
                block.addView(scheduleCourseLabel(location, 8));
            }
            if (detailLevel < 2) return attachCourseClick(block, course, slot);
            String teacher = slot.teacher != null ? slot.teacher : course.teacher;
            if (teacher != null && !teacher.trim().isEmpty()) {
                block.addView(scheduleCourseLabel(teacher, 8));
            }
        }
        return attachCourseClick(block, course, slot);
    }

    private void fitCourseMeetingTitle(View block, int width, int height) {
        if (!(block instanceof LinearLayout)) return;
        LinearLayout layout = (LinearLayout) block;
        if (layout.getChildCount() == 0 || !(layout.getChildAt(0) instanceof TextView)) return;
        TextView title = (TextView) layout.getChildAt(0);
        float size = 8f;
        while (size >= 5f) {
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
            block.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            if (block.getMeasuredHeight() <= height) return;
            size -= 0.5f;
        }
        // Keep the smallest readable size if an unusually long name still
        // cannot fit alongside its secondary details.
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 5f);
    }

    private View attachCourseClick(View block, ScheduleModels.Course course, ScheduleModels.TimeSlot slot) {
        block.setOnClickListener(v -> showCourseMeetingDetailDialog(course, slot));
        return block;
    }

    private String allCourseMeetingTime(ScheduleModels.Semester semester,
                                        ScheduleModels.TimeSlot slot, int day) {
        if (slot == null || slot.classSections == null || slot.classSections.isEmpty()) return "";
        int week = 1;
        List<Integer> weeks = ScheduleUtils.parseWeeks(slot.weekRange);
        for (Integer candidate : weeks) {
            if (ScheduleUtils.matchesRepeatRule(candidate, slot.repeatRule)) {
                week = candidate;
                break;
            }
        }
        LocalDate date = weekStartForSelection(semester, week).plusDays(day - 1L);
        String location = slot.location;
        String range = ScheduleUtils.meetingTimeRange(semester, slot, location, date);
        String result = ScheduleUtils.formatSections(slot.classSections);
        if (!range.isEmpty()) result += "\n" + range;
        String weeksText = slot.weekRange == null || slot.weekRange.trim().isEmpty()
                ? "" : slot.weekRange + "周";
        if (slot.repeatRule != ScheduleModels.RepeatRule.ALL) weeksText += slot.repeatRule.label;
        if (!weeksText.isEmpty()) result += "\n" + weeksText;
        return result;
    }

    private int allCoursesDayWidth() {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int boardWidth = Math.max(dp(44 + 7 * 32), screenWidth - dp(24));
        return Math.max(dp(32), (boardWidth - dp(44)) / 7);
    }

    private List<CourseMeeting> allMeetingsStartingAt(List<ScheduleModels.Course> allCourses, int day, int section) {
        List<CourseMeeting> out = new ArrayList<>();
        int clusterEnd = section - 1;
        List<ScheduleModels.TimeSlot> candidates = new ArrayList<>();
        for (ScheduleModels.Course course : allCourses) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                if (slot.dayOfWeek != day || slot.classSections == null || slot.classSections.isEmpty()) continue;
                int start = Collections.min(slot.classSections);
                int end = Collections.max(slot.classSections);
                if (start == section) {
                    candidates.add(slot);
                    clusterEnd = Math.max(clusterEnd, end);
                }
            }
        }
        // Include another course whose meeting starts inside an already occupied span.
        boolean expanded;
        do {
            expanded = false;
            for (ScheduleModels.Course course : allCourses) {
                for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                    if (slot.dayOfWeek != day || slot.classSections == null || slot.classSections.isEmpty()
                            || candidates.contains(slot)) continue;
                    int start = Collections.min(slot.classSections);
                    int end = Collections.max(slot.classSections);
                    if (start > section && start <= clusterEnd && end >= section) {
                        candidates.add(slot);
                        if (end > clusterEnd) {
                            clusterEnd = end;
                            expanded = true;
                        }
                    }
                }
            }
        } while (expanded);
        for (ScheduleModels.Course course : allCourses) {
            ScheduleModels.TimeSlot selected = null;
            for (ScheduleModels.TimeSlot slot : candidates) {
                if (slot.dayOfWeek == day && course.timeSlots.contains(slot)) {
                    if (selected == null || slot.classSections.size() > selected.classSections.size()) selected = slot;
                }
            }
            if (selected != null) out.add(new CourseMeeting(course, selected));
        }
        return out;
    }

    private boolean allCoursesUseFriendshipCampus(List<ScheduleModels.Course> allCourses) {
        boolean found = false;
        for (ScheduleModels.Course course : allCourses) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                if (slot.classSections == null || slot.classSections.isEmpty()) continue;
                found = true;
                String location = slot.location == null ? course.location : slot.location;
                if (!ScheduleModels.isFriendshipCampus(location)) return false;
            }
        }
        return found;
    }

    private LocalDate firstMeetingDateForAllCourses(List<ScheduleModels.Course> allCourses,
                                                     ScheduleModels.Semester semester) {
        int firstWeek = Integer.MAX_VALUE;
        int firstDay = 7;
        for (ScheduleModels.Course course : allCourses) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                if (slot.classSections == null || slot.classSections.isEmpty()) continue;
                List<Integer> weeks = ScheduleUtils.parseWeeks(slot.weekRange);
                if (weeks.isEmpty()) continue;
                int week = Collections.min(weeks);
                if (week < firstWeek || (week == firstWeek && slot.dayOfWeek < firstDay)) {
                    firstWeek = week;
                    firstDay = Math.max(1, Math.min(7, slot.dayOfWeek));
                }
            }
        }
        return firstWeek == Integer.MAX_VALUE ? null : weekStartForSelection(semester, firstWeek).plusDays(firstDay - 1L);
    }

    private static final class CourseMeeting {
        final ScheduleModels.Course course;
        final ScheduleModels.TimeSlot slot;

        CourseMeeting(ScheduleModels.Course course, ScheduleModels.TimeSlot slot) {
            this.course = course;
            this.slot = slot;
        }
    }

    private View buildMonthCalendar(ScheduleModels.Semester semester) {
        LocalDate monthStart = normalizedScheduleMonthStart(semester);
        LocalDate gridStart = monthStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        SwipeLayout wrap = new SwipeLayout(this, semester, true);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(bg(surfaceColor(), 5));
        wrap.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView title = label(monthStart.getYear() + "年" + monthStart.getMonthValue() + "月", 15, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        wrap.addView(title);
        addGap(wrap, 8);

        LinearLayout weekHeader = new LinearLayout(this);
        String[] names = {"一", "二", "三", "四", "五", "六", "日"};
        for (String name : names) {
            TextView day = label(name, 12, mutedColor());
            day.setGravity(Gravity.CENTER);
            weekHeader.addView(day, new LinearLayout.LayoutParams(0, dp(24), 1));
        }
        wrap.addView(weekHeader);

        LocalDate cursor = gridStart;
        for (int row = 0; row < 6; row++) {
            LinearLayout line = new LinearLayout(this);
            for (int col = 0; col < 7; col++) {
                final LocalDate date = cursor;
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setPadding(dp(6), dp(6), dp(6), dp(6));
                cell.setBackground(border(backgroundColor(), lineColor()));
                TextView day = label(String.valueOf(date.getDayOfMonth()), 12, date.getMonthValue() == monthStart.getMonthValue() ? textColor() : mutedColor());
                day.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                cell.addView(day);
                List<ScheduleModels.Course> daily = coursesForDate(date, semester);
                appendExamCourses(daily, semester, date, 1);
                if (!daily.isEmpty()) {
                    LinearLayout dots = new LinearLayout(this);
                    dots.setOrientation(LinearLayout.HORIZONTAL);
                    dots.setGravity(Gravity.CENTER_VERTICAL);
                    dots.setPadding(0, dp(8), 0, 0);
                    for (ScheduleModels.Course course : sortedCourses(daily)) {
                        View dot = new View(this);
                        dot.setContentDescription(course.name);
                        dot.setBackground(bg(scheduleCourseFill(course.color), 5));
                        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(9), dp(9));
                        dotParams.setMarginEnd(dp(4));
                        dots.addView(dot, dotParams);
                    }
                    cell.addView(dots, new LinearLayout.LayoutParams(-1, dp(18)));
                }
                cell.setOnClickListener(v -> showDailyCoursesDialog(semester, date));
                line.addView(cell, new LinearLayout.LayoutParams(0, dp(86), 1));
                cursor = cursor.plusDays(1);
            }
            wrap.addView(line);
        }
        return wrap;
    }

    private void prepareScheduleSwipe(SwipeLayout source, float dx) {
        if (scheduleSwipeAnimating || scheduleSwipeIncoming != null || source != scheduleContentView
                || scheduleViewport == null) return;
        int width = source.getWidth();
        if (width <= 0) width = getResources().getDisplayMetrics().widthPixels;
        scheduleSwipeWidth = width;
        scheduleSwipeDirection = dx < 0 ? 1 : -1;
        if (!canMoveSchedule(source.semester, source.monthView, scheduleSwipeDirection)) return;

        int previousWeekOffset = scheduleWeekOffset;
        LocalDate previousMonthAnchor = scheduleMonthAnchor;
        if (source.monthView) {
            if (scheduleMonthAnchor == null) scheduleMonthAnchor = weekStartForCurrentSelection(source.semester);
            scheduleMonthAnchor = scheduleMonthAnchor.plusMonths(scheduleSwipeDirection > 0 ? 1 : -1);
        } else {
            scheduleWeekOffset += scheduleSwipeDirection;
        }
        View incoming = source.monthView ? buildMonthCalendar(source.semester) : buildWeekSchedule(source.semester);
        scheduleWeekOffset = previousWeekOffset;
        scheduleMonthAnchor = previousMonthAnchor;

        scheduleSwipeIncoming = incoming;
        scheduleViewport.addView(incoming, new FrameLayout.LayoutParams(-1, -2));
        float clampedDx = clampSwipeTranslation(dx);
        source.setTranslationX(clampedDx);
        incoming.setTranslationX(scheduleSwipeDirection * scheduleSwipeWidth + clampedDx);
    }

    private void animateSchedulePosition(ScheduleModels.Semester semester, int direction) {
        if (!(scheduleContentView instanceof SwipeLayout) || scheduleSwipeAnimating) return;
        SwipeLayout source = (SwipeLayout) scheduleContentView;
        float initialDx = direction > 0 ? -dp(100) : dp(100);
        prepareScheduleSwipe(source, initialDx);
        if (scheduleSwipeIncoming != null) finishScheduleSwipe(source, initialDx);
    }

    private void replaceScheduleContent(ScheduleModels.Semester semester) {
        if (semester == null || scheduleViewport == null || scheduleSwipeAnimating) return;
        View outgoing = scheduleContentView;
        View incoming = scheduleShowMonth ? buildMonthCalendar(semester) : buildWeekSchedule(semester);
        scheduleViewport.addView(incoming, 0, new FrameLayout.LayoutParams(-1, -2));
        if (outgoing != null) scheduleViewport.removeView(outgoing);
        scheduleContentView = incoming;
        scheduleSwipeIncoming = null;
    }

    private void updateScheduleSwipe(SwipeLayout source, float dx) {
        if (scheduleSwipeIncoming == null) {
            prepareScheduleSwipe(source, dx);
        }
        if (scheduleSwipeIncoming != null) {
            float clampedDx = clampSwipeTranslation(dx);
            source.setTranslationX(clampedDx);
            scheduleSwipeIncoming.setTranslationX(scheduleSwipeDirection * scheduleSwipeWidth + clampedDx);
        }
    }

    private void finishScheduleSwipe(SwipeLayout source, float dx) {
        if (scheduleSwipeIncoming == null) {
            source.animate().translationX(0f).setDuration(120).start();
            return;
        }
        float clampedDx = clampSwipeTranslation(dx);
        boolean sameDirection = (scheduleSwipeDirection > 0 && clampedDx < 0)
                || (scheduleSwipeDirection < 0 && clampedDx > 0);
        // Keep the gesture threshold usable on wide screens while requiring a deliberate drag.
        int commitDistance = Math.min(dp(96), Math.max(dp(72), scheduleSwipeWidth / 4));
        if (!sameDirection || Math.abs(clampedDx) < commitDistance) {
            cancelScheduleSwipe(source);
            return;
        }
        final int direction = scheduleSwipeDirection;
        final int width = scheduleSwipeWidth;
        final View incoming = scheduleSwipeIncoming;
        scheduleSwipeAnimating = true;
        source.animate()
                .translationX(-direction * width)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    commitSchedulePosition(source.semester, source.monthView, direction);
                    if (scheduleViewport != null) {
                        scheduleViewport.removeView(source);
                        incoming.setTranslationX(0f);
                        scheduleContentView = incoming;
                    }
                    scheduleSwipeIncoming = null;
                    scheduleSwipeAnimating = false;
                })
                .start();
        incoming.animate()
                .translationX(0f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void cancelScheduleSwipe(SwipeLayout source) {
        if (scheduleSwipeIncoming == null) {
            source.animate().translationX(0f).setDuration(120).start();
            return;
        }
        final View incoming = scheduleSwipeIncoming;
        final int direction = scheduleSwipeDirection;
        scheduleSwipeAnimating = true;
        source.animate()
                .translationX(0f)
                .setDuration(150)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    if (scheduleViewport != null) scheduleViewport.removeView(incoming);
                    scheduleSwipeIncoming = null;
                    scheduleSwipeAnimating = false;
                })
                .start();
        incoming.animate()
                .translationX(direction * scheduleSwipeWidth)
                .setDuration(150)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private float clampSwipeTranslation(float dx) {
        float width = Math.max(1, scheduleSwipeWidth);
        return Math.max(-width, Math.min(width, dx));
    }

    private void commitSchedulePosition(ScheduleModels.Semester semester, boolean monthView, int direction) {
        if (!canMoveSchedule(semester, monthView, direction)) return;
        if (monthView) {
            scheduleMonthAnchor = normalizedScheduleMonthStart(semester).plusMonths(direction > 0 ? 1 : -1);
        } else {
            int targetWeek = currentScheduleWeek(semester) + (direction > 0 ? 1 : -1);
            scheduleWeekOffset = targetWeek - baseScheduleWeek(semester);
        }
    }

    private boolean canMoveSchedule(ScheduleModels.Semester semester, boolean monthView, int direction) {
        if (semester == null || direction == 0) return false;
        if (!monthView && scheduleShowAllCourses) return false;
        if (!monthView) {
            int week = currentScheduleWeek(semester);
            return direction > 0 ? week < effectiveWeekCount(semester) : week > 1;
        }
        LocalDate currentMonth = normalizedScheduleMonthStart(semester);
        LocalDate firstMonth = semesterFirstMonth(semester);
        LocalDate lastMonth = semesterLastMonth(semester);
        return direction > 0 ? currentMonth.isBefore(lastMonth) : currentMonth.isAfter(firstMonth);
    }

    private LocalDate normalizedScheduleMonthStart(ScheduleModels.Semester semester) {
        LocalDate firstMonth = semesterFirstMonth(semester);
        LocalDate lastMonth = semesterLastMonth(semester);
        LocalDate month = scheduleMonthAnchor == null
                ? weekStartForCurrentSelection(semester).withDayOfMonth(1)
                : scheduleMonthAnchor.withDayOfMonth(1);
        if (month.isBefore(firstMonth)) month = firstMonth;
        if (month.isAfter(lastMonth)) month = lastMonth;
        scheduleMonthAnchor = month;
        return month;
    }

    private LocalDate semesterFirstMonth(ScheduleModels.Semester semester) {
        return LocalDate.parse(semester.startDate).withDayOfMonth(1);
    }

    private LocalDate semesterLastMonth(ScheduleModels.Semester semester) {
        LocalDate last = LocalDate.parse(semester.startDate)
                .plusWeeks(effectiveWeekCount(semester) - 1L)
                .plusDays(6);
        return last.withDayOfMonth(1);
    }

    private void showDailyCoursesDialog(ScheduleModels.Semester semester, LocalDate date) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(12));
        List<CourseMeeting> meetings = new ArrayList<>();
        if (semester != null) {
            List<ScheduleModels.Course> dayCourses = coursesForSemester(semester.id);
            appendExamCourses(dayCourses, semester, date, 1);
            meetings = courseMeetingsForDate(dayCourses, semester, date);
        }
        if (meetings.isEmpty()) {
            box.addView(label("没有课程", 14, mutedColor()));
        } else {
            for (CourseMeeting meeting : meetings) {
                ScheduleModels.Course course = meeting.course;
                String time = ScheduleUtils.formatMeetingTime(
                        semester, meeting.slot, course.location, date);
                TextView item = label(course.name + "\n" + time, 13, textColor());
                item.setPadding(0, dp(8), 0, dp(8));
                box.addView(item);
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(date.toString())
                .setView(box)
                .setPositiveButton("关闭", null)
                .show();
    }

    /** Handles only clear horizontal gestures, leaving taps and vertical scrolling to children. */
    private class SwipeLayout extends LinearLayout {
        private final ScheduleModels.Semester semester;
        private final boolean monthView;
        private final int touchSlop;
        private float downX;
        private float downY;
        private boolean interceptingSwipe;

        SwipeLayout(Context context, ScheduleModels.Semester semester, boolean monthView) {
            super(context);
            this.semester = semester;
            this.monthView = monthView;
            this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            setClickable(true);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX();
                    downY = event.getRawY();
                    interceptingSwipe = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!interceptingSwipe) {
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) >= touchSlop && Math.abs(dx) > Math.abs(dy) * 1.08f) {
                            interceptingSwipe = true;
                            getParent().requestDisallowInterceptTouchEvent(true);
                            prepareScheduleSwipe(this, dx);
                        }
                    }
                    if (interceptingSwipe) {
                        updateScheduleSwipe(this, event.getRawX() - downX);
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    if (interceptingSwipe) {
                        float dx = event.getRawX() - downX;
                        interceptingSwipe = false;
                        getParent().requestDisallowInterceptTouchEvent(false);
                        finishScheduleSwipe(this, dx);
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                    if (interceptingSwipe) {
                        interceptingSwipe = false;
                        getParent().requestDisallowInterceptTouchEvent(false);
                        cancelScheduleSwipe(this);
                        return true;
                    }
                    break;
                default:
                    break;
            }
            if (interceptingSwipe) return true;
            return super.dispatchTouchEvent(event);
        }
    }

    private void showToast(String message) {
        showToast(message, false);
    }

    private void showToast(String message, boolean longDuration) {
        if (message == null || message.trim().isEmpty()) return;
        if (campusShell != null) {
            campusShell.showToast(message, longDuration);
        } else {
            CampusShell.enqueuePendingToast(message, longDuration);
        }
    }

    private void showSemesterPicker(String title, SemesterCallback callback) {
        if (semesters.isEmpty()) {
            showToast("还没有学期");
            return;
        }
        String[] names = new String[semesters.size()];
        for (int i = 0; i < semesters.size(); i++) names[i] = semesters.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(names, (dialog, which) -> callback.onPick(semesters.get(which)))
                .show();
    }

    private void showSemesterDialog(ScheduleModels.Semester editing) {
        final boolean isEdit = editing != null;
        final ScheduleModels.Semester base = editing == null ? defaultEditableSemester() : editing;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), 0, dp(24), 0);

        EditText nameInput = new EditText(this);
        nameInput.setHint("学期名称");
        nameInput.setText(base.name);
        form.addView(nameInput, new LinearLayout.LayoutParams(-1, dp(58)));

        String normalizedBaseStart = normalizeSemesterStartDate(base.startDate);
        Button startDateButton = action(normalizedBaseStart, false);
        form.addView(startDateButton, new LinearLayout.LayoutParams(-1, dp(46)));
        addGap(form, 8);

        EditText weekCountInput = new EditText(this);
        weekCountInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        weekCountInput.setHint("周数");
        weekCountInput.setText(String.valueOf(base.weekCount));
        form.addView(weekCountInput, new LinearLayout.LayoutParams(-1, dp(58)));

        EditText sectionCountInput = new EditText(this);
        sectionCountInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        sectionCountInput.setHint("每天节次数");
        sectionCountInput.setText(String.valueOf(base.sectionCount));
        form.addView(sectionCountInput, new LinearLayout.LayoutParams(-1, dp(58)));

        final String[] chosenDate = {normalizedBaseStart};
        startDateButton.setOnClickListener(v -> showDatePicker(chosenDate[0], value -> {
            chosenDate[0] = normalizeSemesterStartDate(value);
            startDateButton.setText(chosenDate[0]);
        }));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEdit ? "编辑学期" : "新增学期")
                .setView(form)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", null)
                .create();
        dialog.setOnShowListener(view -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            int weekCount = parseInt(weekCountInput.getText().toString().trim(), 17);
            int sectionCount = parseInt(sectionCountInput.getText().toString().trim(), 13);
            if (name.isEmpty()) {
                showToast("请输入学期名称");
                return;
            }
            chosenDate[0] = normalizeSemesterStartDate(chosenDate[0]);
            ScheduleModels.Semester semester = new ScheduleModels.Semester(
                    isEdit ? base.id : "semester-" + System.currentTimeMillis(),
                    name,
                    chosenDate[0],
                    LocalDate.parse(chosenDate[0]).plusWeeks(Math.max(1, weekCount)).minusDays(1).toString(),
                    Math.max(1, weekCount),
                    Math.max(1, sectionCount),
                    ScheduleModels.buildDefaultSectionTimes(Math.max(1, sectionCount))
            );
            if (hasSemesterOverlap(semester, isEdit ? base.id : null)) {
                showToast("学期时间范围与现有学期重叠", true);
                return;
            }
            saveSemester(semester, isEdit);
            dialog.dismiss();
            showTab(TAB_MANAGE);
        }));
        dialog.show();
    }

    private void showCourseDialog(ScheduleModels.Course editing) {
        ScheduleModels.Semester semester = selectedSemester();
        if (semester == null) {
            showToast("请先新增或选择学期");
            return;
        }
        final boolean isEdit = editing != null;
        final ScheduleModels.Course base = editing == null ? defaultEditableCourse(semester.id) : editing;

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), 0, dp(24), 0);
        scroll.addView(form);

        EditText nameInput = field(form, "课程名称", base.name);
        EditText codeInput = field(form, "课程代码", base.code);
        EditText teacherInput = field(form, "教师", base.teacher);
        EditText locationInput = field(form, "地点", base.location);
        EditText assessmentInput = field(form, "考核方式", base.assessmentMethod == null ? "" : base.assessmentMethod.label);
        EditText notesInput = field(form, "备注", base.notes);
        EditText slotInput = field(form, "上课时间（每行一条）", joinSlots(base.timeSlots));
        slotInput.setHint("例如：1-17周 周一 第1-2节");
        slotInput.setMinLines(4);
        slotInput.setGravity(Gravity.TOP);

        TextView colorTitle = label("课程颜色", 14, textColor());
        colorTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        form.addView(colorTitle);
        addGap(form, 8);
        LinearLayout swatches = new LinearLayout(this);
        final String[] chosenColor = {base.color == null ? ScheduleModels.PRESET_COLORS.get(0) : base.color};
        for (String value : ScheduleModels.PRESET_COLORS) {
            View swatch = colorSwatch(value, value.equals(chosenColor[0]));
            swatch.setOnClickListener(v -> {
                chosenColor[0] = value;
                showCourseDialogRefresh(form, swatches, chosenColor[0]);
            });
            swatches.addView(swatch);
            addHorizontalGap(swatches, 8);
        }
        form.addView(swatches);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEdit ? "编辑课程" : "新增课程")
                .setView(scroll)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", null)
                .create();
        dialog.setOnShowListener(view -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) {
                showToast("请输入课程名称");
                return;
            }
            List<ScheduleModels.TimeSlot> timeSlots = parseManualSlots(slotInput.getText().toString());
            if (timeSlots.isEmpty()) {
                showToast("请至少输入一条上课时间", true);
                return;
            }
            ScheduleModels.Course course = new ScheduleModels.Course(
                    isEdit ? base.id : "course-" + System.currentTimeMillis(),
                    name,
                    base.semesterId,
                    timeSlots
            );
            course.code = emptyToNull(codeInput.getText().toString());
            course.credits = base.credits;
            course.teacher = emptyToNull(teacherInput.getText().toString());
            course.location = emptyToNull(locationInput.getText().toString());
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                slot.teacher = course.teacher;
                slot.location = course.location;
            }
            course.assessmentMethod = ScheduleModels.AssessmentMethod.fromLabel(assessmentInput.getText().toString().trim());
            course.notes = emptyToNull(notesInput.getText().toString());
            course.color = chosenColor[0];
            String conflict = ScheduleUtils.findConflictDescription(course, courses, isEdit ? base.id : null);
            if (conflict != null) {
                showToast(conflict, true);
                return;
            }
            saveCourse(course, isEdit);
            dialog.dismiss();
            showTab(TAB_MANAGE);
        }));
        dialog.show();
    }

    private void showCourseDetailDialog(ScheduleModels.Course course) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(detailRow("时间", ScheduleUtils.formatCourseTime(course)));
        box.addView(detailRow("地点", course.location == null ? "--" : course.location));
        box.addView(detailRow("教师", course.teacher == null ? "--" : course.teacher));
        box.addView(detailRow("代码", course.code == null ? "--" : course.code));
        if (course.assessmentMethod != null) box.addView(detailRow("考核", course.assessmentMethod.label));
        if (course.notes != null) box.addView(detailRow("备注", course.notes));
        showCoursePanel("课程详情", course.name, box, dp(680));
    }

    private void showCourseMeetingDetailDialog(ScheduleModels.Course course, ScheduleModels.TimeSlot slot) {
        if (ExamStorage.isExamCourse(course)) {
            showExamDetailDialog(course);
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        String location = slot != null && slot.location != null ? slot.location : course.location;
        String teacher = slot != null && slot.teacher != null ? slot.teacher : course.teacher;
        box.addView(detailRow("地点", location == null ? "--" : location));
        box.addView(detailRow("教师", teacher == null ? "--" : teacher));
        showCoursePanel("本节课", course.name, box, dp(380));
    }

    /** 展示考试详情；详情内容来自虚拟课程 notes 中的考试 JSON。 */
    private void showExamDetailDialog(ScheduleModels.Course course) {
        ScheduleModels.Exam exam = ExamStorage.examFromCourse(course);
        if (exam == null) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.addView(detailRow("时间", "--"));
            showCoursePanel("考试详情", course.name, box, dp(380));
            return;
        }
        showExamDetailDialog(exam);
    }

    private void showExamDetailDialog(ScheduleModels.Exam exam) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        String time = exam.date;
        if (!exam.startTime.isEmpty()) {
            time += " " + exam.startTime
                    + (exam.endTime.isEmpty() ? "" : "-" + exam.endTime);
        }
        box.addView(detailRow("时间", time));
        if (!exam.type.isEmpty()) box.addView(detailRow("类型", exam.type));
        box.addView(detailRow("地点", exam.location.isEmpty() ? "--" : exam.location));
        if (!exam.seat.isEmpty()) box.addView(detailRow("座位", exam.seat));
        showCoursePanel("考试详情", exam.name, box, dp(380));
    }

    private void showCoursePanel(String eyebrowText, String heading, View details, int preferredHeight) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(22), dp(20), dp(22), dp(16));
        shell.setBackground(bg(panelColor(), 16));
        applyRoundedOutline(shell, 16, 0);

        TextView eyebrow = label(eyebrowText, 11, primaryColor());
        eyebrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        shell.addView(eyebrow, new LinearLayout.LayoutParams(-1, dp(24)));

        TextView title = label(heading, 21, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(2);
        shell.addView(title, new LinearLayout.LayoutParams(-1, -2));

        View accent = new View(this);
        accent.setBackground(bg(primaryColor(), 2));
        LinearLayout.LayoutParams accentParams = new LinearLayout.LayoutParams(dp(42), dp(3));
        accentParams.topMargin = dp(12);
        accentParams.bottomMargin = dp(8);
        shell.addView(accent, accentParams);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, dp(2), 0, dp(2));
        scroll.addView(details);
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        Button close = action("关闭", true);
        close.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-1, dp(44));
        closeParams.topMargin = dp(10);
        shell.addView(close, closeParams);

        dialog.setContentView(shell);
        dialog.setCanceledOnTouchOutside(true);
        configureCustomDialogWindow(dialog, preferredHeight);
        dialog.show();
        configureCustomDialogWindow(dialog, preferredHeight);
    }

    private void configureCustomDialogWindow(Dialog dialog, int preferredHeight) {
        Window window = dialog.getWindow();
        if (window == null) return;
        int width = getResources().getDisplayMetrics().widthPixels;
        int height = getResources().getDisplayMetrics().heightPixels;
        int dialogWidth = Math.min(width - dp(32), dp(440));
        int dialogHeight = Math.min(height - dp(96), preferredHeight);
        window.setGravity(Gravity.CENTER);
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        window.getDecorView().setElevation(0f);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams params = window.getAttributes();
        params.width = dialogWidth;
        params.height = dialogHeight;
        params.dimAmount = 0.34f;
        window.setAttributes(params);
        window.setLayout(dialogWidth, dialogHeight);
    }

    private View detailRow(String heading, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        TextView caption = label(heading, 11, mutedColor());
        caption.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(caption, new LinearLayout.LayoutParams(-1, dp(22)));
        TextView content = label(value == null || value.isEmpty() ? "--" : value, 14, textColor());
        content.setGravity(Gravity.TOP | Gravity.START);
        content.setLineSpacing(0, 1.08f);
        row.addView(content, new LinearLayout.LayoutParams(-1, -2));
        View divider = new View(this);
        divider.setBackgroundColor(lineColor());
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.topMargin = dp(8);
        row.addView(divider, dividerParams);
        return row;
    }

    private void styleDialogInput(EditText input) {
        input.setTextColor(textColor());
        input.setHintTextColor(mutedColor());
        input.setPadding(dp(14), 0, dp(14), 0);
        input.setBackground(border(surfaceColor(), lineColor(), 8));
    }

    private void showDatePicker(String currentValue, java.util.function.Consumer<String> consumer) {
        LocalDate base = currentValue == null || currentValue.isEmpty() ? LocalDate.now() : LocalDate.parse(currentValue);
        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) ->
                consumer.accept(LocalDate.of(year, month + 1, day).toString()),
                base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth());
        picker.show();
    }

    private void showCredentialsDialog(boolean invalid, boolean sessionOnly) {
        String resumeTarget = automationWeb != null && !automationTarget.isEmpty()
                && !"validate".equals(automationTarget) ? automationTarget : "validate";
        boolean resumeInBackground = initialSyncInProgress || automaticRun;
        if (loginPromptVisible) return;
        loginPromptVisible = true;
        bringAppToFront();
        String[] saved = sessionOnly ? new String[]{"", ""} : readCredentials();
        String heading = sessionOnly ? (AxxtSession.hasUsableToken(this, store)
                ? "刷新长期会话" : "建立长期会话") : "登录翱翔门户";
        String subtitle = invalid ? "账号或密码错误" : "";
        String usernameHint = sessionOnly ? "统一认证账号" : "学号";
        String positiveLabel = sessionOnly ? "下一步" : "登录";
        campusShell.showCredentialsDialog(
                heading,
                subtitle,
                usernameHint,
                saved[0],
                invalid ? "" : saved[1],
                positiveLabel,
                (account, secret) -> {
                    loginPromptVisible = false;
                    if (sessionOnly) {
                        beginAxxtSessionLogin(new String[]{account, secret});
                        return;
                    }
                    if (!saveCredentials(account, secret)) return;
                    store.edit().remove(INTERACTIVE_AUTH_REQUIRED)
                            .remove(INTERACTIVE_AUTH_TARGET).apply();
                    pendingSmsCode = "";
                    refreshAccountPageIfVisible();
                    stopBackgroundService();
                    CookieManager.getInstance().flush();
                    openPortal(resumeTarget, resumeInBackground);
                },
                () -> {
                    loginPromptVisible = false;
                    if (sessionOnly) {
                        finishLongSessionAttempt();
                        return;
                    }
                    cancelInitialSync();
                    if (automationWeb != null) cancelAutomation();
                }
        );
    }

    private void beginInteractiveLogin(String resumeTarget, boolean resumeAutomatic) {
        if ("bootstrap".equals(automationTarget) || loginPromptVisible || axxtLoginRunning) return;
        // A session setup is only resumed for the user's current explicit request.
        interactiveResumeTarget = "session".equals(resumeTarget) ? resumeTarget : validAutomationTarget(resumeTarget);
        interactiveResumeAutomatic = resumeAutomatic;
        boolean webVerified = store.getBoolean("web_session_verified", false);
        boolean currentlyVerified = webVerified && store.getBoolean("credentials_verified", true);
        bootstrapPreservedVerifiedSession = currentlyVerified && isCollectionTarget(interactiveResumeTarget);
        if (AuthenticationPolicy.shouldInvalidateGlobalSession(interactiveResumeTarget, webVerified)) {
            rememberInteractiveLoginRequired(interactiveResumeTarget);
        }
        cancelScheduledUpdates();
        stopBackgroundService();
        CookieManager cookies = CookieManager.getInstance();
        cookies.flush();
        if (!isFinishing()) openPortal("bootstrap", false);
    }

    private String bootstrapServiceUrl() {
        if ("electricity".equals(interactiveResumeTarget)) return ELECTRICITY_SSO;
        if ("bus".equals(interactiveResumeTarget)) return BUS_SSO;
        return EDUCATION_SSO;
    }

    private void openRequiredInteractiveLogin() {
        if (!activityVisible || !store.getBoolean(INTERACTIVE_AUTH_REQUIRED, false)
                || loginPromptVisible || axxtLoginRunning || automationWeb != null) return;
        beginInteractiveLogin(store.getString(INTERACTIVE_AUTH_TARGET, "validate"), false);
    }

    private String validAutomationTarget(String target) {
        return isCollectionTarget(target) ? target : "validate";
    }

    private boolean isCollectionTarget(String target) {
        return "grades".equals(target) || "schedule".equals(target)
                || "electricity".equals(target) || "bus".equals(target);
    }

    private void rememberInteractiveLoginRequired(String resumeTarget) {
        store.edit()
                .putBoolean(INTERACTIVE_AUTH_REQUIRED, true)
                .putString(INTERACTIVE_AUTH_TARGET, validAutomationTarget(resumeTarget))
                .putBoolean("credentials_verified", false)
                .apply();
        refreshAccountPageIfVisible();
    }

    private void requireInteractiveLoginForCollection(String target, TextView status) {
        status.setText("需要在统一认证页完成登录");
        long now = System.currentTimeMillis();
        if (AuthenticationPolicy.shouldBreakBootstrapLoop(
                target, lastBootstrapPassedTarget, lastBootstrapPassedAt, now)) {
            Log.w(TAG, "Breaking repeated bootstrap login loop for target=" + target);
            boolean wasAutomatic = automaticRun;
            cancelAutomation();
            if (store.getBoolean("web_session_verified", false)) {
                store.edit().putBoolean("credentials_verified", true)
                        .remove(INTERACTIVE_AUTH_REQUIRED)
                        .remove(INTERACTIVE_AUTH_TARGET)
                        .apply();
                refreshAccountPageIfVisible();
            }
            if (initialSyncInProgress) {
                finishInitialSyncStep(target, false);
                return;
            }
            if (wasAutomatic) {
                recordAutomaticAttempt(target, true);
                return;
            }
            showTab(currentTab);
            showToast(automationLabel(target) + "认证暂未生效，请稍后重试", true);
            return;
        }
        if (automaticRun && !initialSyncInProgress) {
            if (AuthenticationPolicy.shouldInvalidateGlobalSession(
                    target, store.getBoolean("web_session_verified", false))) {
                rememberInteractiveLoginRequired(target);
                sendAuthenticationNotification("自动更新需要统一认证，请打开翱翔助手完成登录");
            } else {
                Log.w(TAG, "Auxiliary target " + target + " needs CAS auth during automatic sync; keeping primary session");
            }
            cancelAutomaticAttempt(target);
            return;
        }
        showToast("请在统一认证页完成登录", true);
        beginInteractiveLogin(target, automaticRun || initialSyncInProgress);
    }

    private void handleInteractiveLoginPassed() {
        String resumeTarget = interactiveResumeTarget;
        boolean resumeAutomatic = interactiveResumeAutomatic || initialSyncInProgress;
        bootstrapPreservedVerifiedSession = false;
        lastBootstrapPassedTarget = resumeTarget;
        lastBootstrapPassedAt = System.currentTimeMillis();
        cancelAutomation();
        CookieManager.getInstance().flush();
        markCredentialsVerified();
        if ("session".equals(resumeTarget)) requestLongSession();
        else if ("validate".equals(resumeTarget)) handleCredentialsValidated();
        else openPortal(resumeTarget, resumeAutomatic);
    }

    private void dismissLoginDialog() {
        loginPromptVisible = false;
        if (loginDialog != null) loginDialog.dismiss();
        loginDialog = null;
        if (campusShell != null) campusShell.dismissLoginDialogs();
    }

    private void showSmsDialog(boolean invalid, Runnable submittedAction, Runnable canceledAction) {
        if (loginPromptVisible) return;
        new SmsPrompt().show(invalid ? "验证码错误或已失效，请重新输入" : "", value -> {
            pendingSmsCode = value;
            dismissLoginDialog();
            submittedAction.run();
        }, canceledAction);
    }

    private final class SmsPrompt {
        void show(String hint, java.util.function.Consumer<String> submit, Runnable cancel) {
            loginPromptVisible = true;
            if (activityVisible) bringAppToFront();
            campusShell.showSmsDialog(
                    "输入短信验证码",
                    hint == null ? "" : hint,
                    submit,
                    () -> {
                        loginPromptVisible = false;
                        cancel.run();
                    }
            );
        }

        void retry(String message) {
            campusShell.retrySmsDialog(message == null || message.isEmpty() ? "验证码错误，请重试" : message);
        }
    }

    private Button showLoginActionPanel(Dialog dialog, String eyebrowText, String heading, String subtitle,
                                        View content, int height, String positiveText, Runnable positiveAction,
                                        Runnable cancelAction) {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(22), dp(20), dp(22), dp(16));
        shell.setBackground(bg(panelColor(), 16));
        applyRoundedOutline(shell, 16, 0);

        TextView eyebrow = label(eyebrowText, 11, primaryColor());
        eyebrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        shell.addView(eyebrow, new LinearLayout.LayoutParams(-1, dp(24)));
        TextView title = label(heading, 21, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        shell.addView(title, new LinearLayout.LayoutParams(-1, -2));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView hint = label(subtitle, 12, mutedColor());
            hint.setPadding(0, dp(6), 0, dp(4));
            shell.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        }
        View accent = new View(this);
        accent.setBackground(bg(primaryColor(), 2));
        LinearLayout.LayoutParams accentParams = new LinearLayout.LayoutParams(dp(42), dp(3));
        accentParams.topMargin = dp(8);
        accentParams.bottomMargin = dp(8);
        shell.addView(accent, accentParams);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout actions = new LinearLayout(this);
        Button cancel = action("取消", false);
        Button confirm = action(positiveText, true);
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(44), 1));
        addHorizontalGap(actions, 10);
        actions.addView(confirm, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, dp(44));
        actionParams.topMargin = dp(12);
        shell.addView(actions, actionParams);

        cancel.setOnClickListener(v -> dialog.cancel());
        confirm.setOnClickListener(v -> {
            if (dialog.isShowing() && loginDialog == dialog && v.isEnabled()) positiveAction.run();
        });
        dialog.setContentView(shell);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnCancelListener(ignored -> {
            if (loginDialog == dialog) cancelAction.run();
        });
        dialog.setOnDismissListener(ignored -> {
            if (loginDialog == dialog) loginDialog = null;
        });
        if (dialog.getWindow() != null) dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        configureCustomDialogWindow(dialog, height);
        dialog.show();
        configureCustomDialogWindow(dialog, height);
        return confirm;
    }

    private boolean deferElectricitySyncIfSettling(String target, boolean automatic) {
        if (!"electricity".equals(target)
                || !SyncTimePolicy.isElectricitySettlementTime(System.currentTimeMillis())) return false;
        if (!automatic) {
            showToast("电费系统正在结算，请在 1:00 后更新", true);
        }
        if (initialSyncInProgress) {
            initialElectricityDeferred = true;
            store.edit().putLong("auto_last_electricity", System.currentTimeMillis()).apply();
            root.post(this::openNextInitialSyncTarget);
        } else if (automatic) {
            scheduleAllAutomaticUpdates(0L);
            syncBackgroundService();
        }
        return true;
    }

    private void openPortal(String target, boolean automatic) {
        openPortal(target, automatic, true);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void openPortal(String target, boolean automatic, boolean allowTokenSchedule) {
        if (axxtLoginRunning) return;
        if (!"bootstrap".equals(target) && !hasCredentials()) {
            if (!automatic) beginInteractiveLogin(validAutomationTarget(target), false);
            return;
        }
        if (deferElectricitySyncIfSettling(target, automatic)) return;
        cancelScheduledUpdates();
        cancelAutomation();
        automationTarget = target;
        if (!automatic || activityVisible || initialSyncInProgress) {
            campusShell.dispatch("status", "正在更新" + automationLabel(target));
        }
        automaticRun = automatic;
        if (automatic) showAutomaticUpdateNotification("正在更新" + automationLabel(target));
        unifiedAuthTracker.reset();
        if (allowTokenSchedule && automatic && !activityVisible && "schedule".equals(target)
                && AxxtSession.hasUsableToken(this, store)
                && !ExamStorage.needsWebRefresh(store, System.currentTimeMillis())) {
            startTokenScheduleCollection(automatic);
            return;
        }
        boolean hideBrowser = !"bootstrap".equals(target);
        boolean showBrowser = !hideBrowser || !automatic && showCollectionWeb(target);

        int portalBg = backgroundColor();
        int portalSurface = darkMode ? Color.rgb(24, 27, 34) : Color.rgb(244, 246, 250);
        int portalInk = darkMode ? Color.rgb(235, 238, 245) : Color.rgb(26, 28, 30);
        int portalMuted = darkMode ? Color.rgb(170, 176, 190) : Color.rgb(92, 97, 110);
        int portalPillBg = darkMode ? Color.rgb(42, 47, 58) : Color.rgb(230, 234, 242);

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(portalBg);
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(portalBg);
        shell.setClickable(true);
        shell.setFocusable(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(portalSurface);
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));

        ImageView backBtn = new ImageView(this);
        backBtn.setImageResource(R.drawable.ic_arrow_back);
        backBtn.setColorFilter(portalInk);
        backBtn.setPadding(dp(9), dp(9), dp(9), dp(9));
        backBtn.setBackground(bg(portalPillBg, 19));
        backBtn.setContentDescription("返回");
        backBtn.setOnClickListener(v -> dismissPortal());
        bar.addView(backBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));
        addHorizontalGap(bar, 12);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        String targetLabel = "bootstrap".equals(target) ? "统一身份认证" : automationLabel(target);
        String actionLabel = "bootstrap".equals(target) ? "" : "validate".equals(target) ? "验证"
                : "schedule".equals(target) ? "导入" : "更新";
        TextView heading = label(actionLabel + targetLabel, 17, portalInk);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        TextView status = label("正在连接校方认证页面…", 12, portalMuted);
        titles.addView(heading);
        if (showBrowser) titles.addView(status);
        bar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));

        ImageView reloadBtn = new ImageView(this);
        reloadBtn.setImageResource(R.drawable.ic_sync);
        reloadBtn.setColorFilter(portalInk);
        reloadBtn.setPadding(dp(9), dp(9), dp(9), dp(9));
        reloadBtn.setBackground(bg(portalPillBg, 19));
        reloadBtn.setContentDescription("刷新页面");
        bar.addView(reloadBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));
        shell.addView(bar);

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(primaryColor()));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(portalPillBg));
        shell.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        WebView web = new WebView(this);
        automationWeb = web;
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if ("bootstrap".equals(target)) {
            web.clearCache(true);
        }
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        // The unified authentication cookie is set on uis.nwpu.edu.cn and
        // then consumed by JWXT/YKT on another subdomain.
        cookies.setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new SafeClient(status));
        reloadBtn.setOnClickListener(v -> {
            status.setText("正在重新加载…");
            if (web.getUrl() != null && !web.getUrl().isEmpty() && !"about:blank".equals(web.getUrl())) {
                web.reload();
            } else {
                String fallbackUrl = "bootstrap".equals(target) ? bootstrapServiceUrl()
                        : "bus".equals(target) ? BUS_SSO
                        : "electricity".equals(target) ? ELECTRICITY_SSO : EDUCATION_SSO;
                web.loadUrl("bootstrap".equals(target)
                        ? fallbackUrl
                        : AxxtSession.authenticatedServiceUrl(this, store, fallbackUrl));
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.INVISIBLE : View.VISIBLE);
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message,
                    android.webkit.JsResult result) {
                if ("bus".equals(automationTarget)
                        && message != null
                        && message.matches(".*(用户不存在|工号不存在|未找到用户|未找到该用户|账号不存在).*$")) {
                    result.cancel();
                    return true;
                }
                return super.onJsAlert(view, url, message, result);
            }
        });

        if (showBrowser) {
            shell.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
            overlay.addView(shell, new FrameLayout.LayoutParams(-1, -1));
        }

        automationHost.removeAllViews();
        automationHost.setVisibility(View.VISIBLE);
        automationHost.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        automationHost.setBackgroundColor(showBrowser ? portalSurface : Color.TRANSPARENT);
        automationHost.setClickable(showBrowser);
        automationHost.setFocusable(showBrowser);
        if (showBrowser) {
            automationHost.setAlpha(0f);
            automationHost.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
            automationHost.bringToFront();
            automationHost.requestApplyInsets();
            automationHost.animate().alpha(1f).setDuration(180L).start();
        } else {
            // An alpha-zero WebView can still consume swipes and taps. Keep it
            // full-sized for layout, behind the app until collection finishes.
            web.setAlpha(0f);
            web.setFocusable(false);
            web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            automationHost.addView(web, new FrameLayout.LayoutParams(-1, -1));
            campusShell.view().bringToFront();
        }
        startAutomation(web, status);
        String serviceUrl = "bootstrap".equals(target) ? bootstrapServiceUrl()
                : "bus".equals(target) ? BUS_SSO
                : "electricity".equals(target) ? ELECTRICITY_SSO : EDUCATION_SSO;
        // Interactive login ("bootstrap") must always load clean SSO without any stale idToken.
        String launchUrl = "bootstrap".equals(target)
                ? serviceUrl
                : AxxtSession.authenticatedServiceUrl(this, store, serviceUrl);
        web.loadUrl(launchUrl);
    }

    private void startTokenScheduleCollection(boolean automatic) {
        final int generation = ++automationGeneration;
        final TextView progressStatus = automatic ? null : showTokenScheduleProgress();
        final ScheduleModels.Semester localSemester = selectedSemester();
        new Thread(() -> {
            AxxtSession.ScheduleResult result = AxxtSession.fetchSchedule(
                    this, store, localSemester, (completed, total) -> runOnUiThread(() -> {
                        if (generation == automationGeneration && progressStatus != null) {
                            progressStatus.setText("已读取 " + completed + "/" + total + " 周课程");
                        }
                    }));
            runOnUiThread(() -> {
                if (generation != automationGeneration) return;
                if (result.success()) {
                    handleCollectedSchedule(result.payload, false);
                    return;
                }
                Log.w(TAG, "Long session schedule failed, falling back: " + result.error);
                openPortal("schedule", automatic, false);
            });
        }, "AoxiangAxxtSchedule").start();
    }

    private TextView showTokenScheduleProgress() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(backgroundColor());
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(backgroundColor());

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), 0, dp(12), 0);
        TextView back = label("‹", 32, textColor());
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> {
            cancelAutomation();
            showTab(currentTab);
        });
        bar.addView(back, new LinearLayout.LayoutParams(dp(40), dp(52)));
        TextView heading = label("导入课表", 16, textColor());
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        bar.addView(heading, new LinearLayout.LayoutParams(0, dp(52), 1));
        shell.addView(bar);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setPadding(dp(20), dp(20), dp(20), dp(20));
        ProgressBar spinner = new ProgressBar(this);
        center.addView(spinner, new LinearLayout.LayoutParams(dp(42), dp(42)));
        addGap(center, 16);
        LinearLayout card = card(surfaceColor());
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        TextView title = label("正在通过长期会话导入课表", 16, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(title);
        addGap(card, 8);
        TextView status = label("正在并行读取课程，通常几秒即可完成…", 11, mutedColor());
        card.addView(status);
        center.addView(card, new LinearLayout.LayoutParams(-1, -2));
        shell.addView(center, new LinearLayout.LayoutParams(-1, 0, 1));
        overlay.addView(shell, new FrameLayout.LayoutParams(-1, -1));

        automationHost.removeAllViews();
        automationHost.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        automationHost.setBackgroundColor(backgroundColor());
        automationHost.setClickable(true);
        automationHost.setFocusable(true);
        automationHost.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        automationHost.setVisibility(View.VISIBLE);
        automationHost.bringToFront();
        return status;
    }

    private void startAutomation(WebView web, TextView status) {
        final int generation = ++automationGeneration;
        final int[] attempts = {0};
        final long[] gradeReadyAt = {0};
        final long[] portraitStartedAt = {0};
        final long[] navigationCooldownUntil = {0};
        final long[] credentialsSubmittedAt = {0};
        final JSONArray[] collectedGradeRows = {null};
        final Object[] collectedRankResponse = {null};
        final boolean[] credentialsSubmitted = {false};
        final boolean[] smsSubmitted = {false};
        final int[] authRequiredStreak = {0};
        final String target = automationTarget;
        final long busApiReadyAt = "bus".equals(target)
                ? System.currentTimeMillis() + 5000L : 0L;

        automationTask = new Runnable() {
            @Override
            public void run() {
                if (generation != automationGeneration || web.getParent() == null) return;
                unifiedAuthTracker.record(web.getUrl());
                if (collectedGradeRows[0] != null && portraitStartedAt[0] > 0L
                        && System.currentTimeMillis() - portraitStartedAt[0] >= PORTRAIT_TIMEOUT_MS) {
                    handleCollectedGrades(collectedGradeRows[0], portraitGpa, false,
                            collectedRankResponse[0]);
                    return;
                }
                if (++attempts[0] > 180) {
                    boolean wasAutomatic = automaticRun;
                    if (!wasAutomatic) showToast("自动采集超时，请稍后重试", true);
                    cancelAutomation();
                    if (initialSyncInProgress) {
                        finishInitialSyncStep(target, false);
                        return;
                    }
                    recordAutomaticAttempt(target, wasAutomatic);
                    return;
                }
                if (web.getProgress() < 60) {
                    automationHandler.postDelayed(this, 1000);
                    return;
                }
                if ("bus".equals(target) && System.currentTimeMillis() < busApiReadyAt) {
                    automationHandler.postDelayed(this, 1000);
                    return;
                }
                String script = autoCollectScript
                        .replace("__MODE__", target)
                        .replace("__ALLOW_NAV__", Boolean.toString(System.currentTimeMillis() >= navigationCooldownUntil[0]))
                        .replace("__AUTH_EXITED__", Boolean.toString(unifiedAuthTracker.hasExited()));
                String[] credentials = readCredentials();
                script = script.replace("__USERNAME__", JSONObject.quote(credentials[0]))
                        .replace("__PASSWORD__", JSONObject.quote(credentials[1]))
                        .replace("__SMS_CODE__", JSONObject.quote(pendingSmsCode))
                        .replace("__AXXT_TOKEN__", JSONObject.quote(AxxtSession.readUsableToken(MainActivity.this, store)))
                        .replace("__CAN_AUTOFILL__", Boolean.toString(!"bootstrap".equals(target)
                                && !credentialsSubmitted[0] && !credentials[0].isEmpty() && !credentials[1].isEmpty()))
                        .replace("__CAN_FILL_SMS__", Boolean.toString(!smsSubmitted[0] && !pendingSmsCode.isEmpty()))
                        .replace("__HEADLESS__", "false");
                final String legacyScript = script;
                android.webkit.ValueCallback<String> resultHandler = result -> {
                    if (generation != automationGeneration) return;
                    try {
                        String raw = new JSONArray("[" + result + "]").getString(0);
                        JSONObject payload = new JSONObject(raw);
                        String phase = payload.optString("phase");
                        // 账号锁定不是普通的登录失败，不能再继续试密码；
                        // 先停掉自动更新，再提示用户去解锁。
                        if ("account_locked".equals(phase)) {
                            pauseAutomaticUpdatesForAccountLock();
                            cancelAutomation();
                            showAccountLockedDialog();
                            return;
                        }
                        if ("credentials_pending".equals(phase)) {
                            if (AuthenticationPolicy.shouldWaitForCredentialRedirect(
                                    phase, credentialsSubmittedAt[0], System.currentTimeMillis())) {
                                status.setText("正在验证账号…");
                                if (generation == automationGeneration) {
                                    automationHandler.postDelayed(this, 1000);
                                }
                                return;
                            }
                            phase = "credentials_required";
                        }
                        if ("bootstrap".equals(target)) {
                            if ("credentials_valid".equals(phase)) {
                                handleInteractiveLoginPassed();
                                return;
                            }
                            status.setText("请在统一认证页面完成登录");
                            if (generation == automationGeneration) automationHandler.postDelayed(this, 1000);
                            return;
                        }
                        if (AuthenticationPolicy.requiresInteractiveCollectionLogin(target, phase)) {
                            if ("credentials_required".equals(phase) && ++authRequiredStreak[0] < 2) {
                                status.setText("正在确认登录状态…");
                                if (generation == automationGeneration) {
                                    automationHandler.postDelayed(this, 1000);
                                }
                                return;
                            }
                            authRequiredStreak[0] = 0;
                            requireInteractiveLoginForCollection(target, status);
                            return;
                        }
                        authRequiredStreak[0] = 0;
                        if ("credentials_required".equals(phase) || "credentials_error".equals(phase)) {
                            boolean rejected = AuthenticationPolicy.isExplicitCredentialError(phase);
                            store.edit().putBoolean("credentials_verified", false).apply();
                            int failureCount = rejected ? recordCredentialFailure() : 0;
                            if (failureCount >= 2) {
                                status.setText("需要重新通过统一认证");
                                showToast("连续两次登录失败，请先完成统一认证", true);
                                beginInteractiveLogin(target, automaticRun || initialSyncInProgress);
                                return;
                            }
                            if (automaticRun && !initialSyncInProgress) {
                                sendAuthenticationNotification(rejected
                                        ? "账号或翱翔门户密码错误，请重新登录"
                                        : "登录信息已失效，请打开翱翔助手重新登录");
                                cancelAutomaticAttempt(target);
                                return;
                            }
                            status.setText(rejected ? "账号或翱翔门户密码错误" : "需要教务账号");
                            if (!loginPromptVisible) {
                                showToast(rejected
                                        ? "账号或翱翔门户密码错误"
                                        : "登录信息已失效，请重新登录", true);
                                showCredentialsDialog(rejected, false);
                            }
                        } else if ("credentials_submitting".equals(phase)) {
                            credentialsSubmitted[0] = true;
                            credentialsSubmittedAt[0] = System.currentTimeMillis();
                            status.setText("正在登录…");
                        } else if ("sms_required".equals(phase)) {
                            if (automaticRun && !initialSyncInProgress) {
                                sendAuthenticationNotification("统一认证需要验证码，请打开翱翔助手完成验证");
                                cancelAutomaticAttempt(target);
                                return;
                            }
                            status.setText("需要短信验证码");
                            if (!loginPromptVisible) showSmsDialog(false, () -> smsSubmitted[0] = false, MainActivity.this::dismissPortal);
                        } else if ("sms_error".equals(phase)) {
                            pendingSmsCode = "";
                            if (automaticRun && !initialSyncInProgress) {
                                sendAuthenticationNotification("统一认证验证码错误或已失效，请重新验证");
                                cancelAutomaticAttempt(target);
                                return;
                            }
                            status.setText("验证码错误或已失效");
                            if (!loginPromptVisible) {
                                showToast("验证码错误或已失效", true);
                                showSmsDialog(true, () -> smsSubmitted[0] = false, MainActivity.this::dismissPortal);
                            }
                        } else if ("sms_submitting".equals(phase)) {
                            smsSubmitted[0] = true;
                            status.setText("正在登录…");
                        } else if ("clicked".equals(phase)) {
                            navigationCooldownUntil[0] = System.currentTimeMillis() + 2500L;
                            status.setText("正在打开目标页面…");
                        } else if ("page".equals(phase)) {
                            navigationCooldownUntil[0] = System.currentTimeMillis() + 1500L;
                            status.setText("正在读取数据…");
                        } else if ("waiting".equals(phase) || "api_waiting".equals(phase)) {
                            status.setText("正在读取数据…");
                        } else if ("target_error".equals(phase)) {
                            String message = payload.optString("message", "接口读取失败，请稍后重试");
                            String urlHost = "";
                            try {
                                String curUrl = web.getUrl();
                                if (curUrl != null) urlHost = String.valueOf(Uri.parse(curUrl).getHost());
                            } catch (Exception ignoredHost) {}
                            Log.w(TAG, "Target error target=" + target
                                    + " host=" + urlHost
                                    + " busNoLen=" + busIdentity().length()
                                    + " msg=" + message
                                    + " diag=" + payload.optString("diag", ""));
                            if (initialSyncInProgress) {
                                cancelAutomation();
                                finishInitialSyncStep(target, false);
                                return;
                            }
                            if (automaticRun) {
                                cancelAutomaticAttempt(target);
                                return;
                            }
                            status.setText(message);
                            cancelAutomation();
                            showTab(currentTab);
                            showToast(message, true);
                        } else if ("credentials_valid".equals(phase) && "validate".equals(target)) {
                            handleCredentialsValidated();
                            return;
                        } else if ("grade_api_raw".equals(phase) && "grades".equals(target)) {
                            if (!payload.optBoolean("complete", true)) {
                                if (initialSyncInProgress) {
                                    cancelAutomation();
                                    finishInitialSyncStep(target, false);
                                    return;
                                }
                                status.setText("成绩数据暂时不完整，请稍后重试");
                                boolean wasAutomatic = automaticRun;
                                cancelAutomation();
                                if (wasAutomatic) {
                                    // Keep the retry delay in both the in-process scheduler and
                                    // the alarm-backed scheduler. A missing timestamp means
                                    // "due now" to BackgroundSyncScheduler, so removing it here
                                    // would immediately start another collection attempt.
                                    long retryAt = System.currentTimeMillis()
                                            + COLLECTION_RETRY_DELAY_MS;
                                    store.edit().putLong("auto_last_grades",
                                            retryAt - intervalMillis("grades")).apply();
                                    scheduleAllAutomaticUpdates(0L);
                                    syncBackgroundService();
                                }
                                if (!wasAutomatic) {
                                    showTab(currentTab);
                                    showToast("成绩数据暂时不完整，本次未更新，请稍后重试", true);
                                }
                                return;
                            }
                            JSONArray gradeResponses = payload.optJSONArray("gradeResponses");
                            JSONArray rows = PortalApiParsers.gradeRows(gradeResponses);
                            if (rows.length() > 0) {
                                String code = BusStorage.cleanIdentity(payload.opt("studentCode"));
                                if (!code.isEmpty()) BusStorage.rememberIdentity(store, code);
                                else BusStorage.rememberFallbackIdentity(store, payload.opt("studentId"));
                            }
                            double apiGpa = PortalApiParsers.gpa(payload.optJSONObject("gpaResponse"));
                            if (rows.length() > 0) {
                                StudentProfile.fillFromGrades(store, payload);
                                if (!Double.isNaN(apiGpa)) {
                                    handleCollectedGrades(rows, apiGpa, true, payload.opt("rankResponse"));
                                } else {
                                    // Some accounts return the grade rows but leave getMyGpa empty.
                                    // Continue through the student portrait DOM/API fallback instead
                                    // of completing the update with a missing GPA.
                                    collectedGradeRows[0] = rows;
                                    collectedRankResponse[0] = payload.opt("rankResponse");
                                    portraitStartedAt[0] = System.currentTimeMillis();
                                    navigationCooldownUntil[0] = System.currentTimeMillis() + 2000L;
                                    status.setText("正在读取学生画像 GPA…");
                                    web.loadUrl(STUDENT_PORTRAIT);
                                    if (generation == automationGeneration) {
                                        automationHandler.postDelayed(this, 1000L);
                                    }
                                }
                                return;
                            }
                        } else if ("schedule_api_raw".equals(phase) && "schedule".equals(target)) {
                            JSONObject semester = payload.optJSONObject("semester");
                            JSONObject schedulePayload = PortalApiParsers.schedulePayload(
                                    payload.optJSONArray("semesterPayloads"),
                                    semester,
                                    payload.optJSONObject("printData"),
                                    payload.optString("primarySemesterId", ""));
                            if (schedulePayload.optString("studentCode", "").isEmpty()) {
                                String code = BusStorage.cleanIdentity(payload.opt("studentCode"));
                                if (!code.isEmpty()) schedulePayload.put("studentCode", code);
                            }
                            if (schedulePayload.optString("studentId", "").isEmpty()) {
                                String sid = BusStorage.cleanIdentity(payload.opt("studentId"));
                                if (!sid.isEmpty()) schedulePayload.put("studentId", sid);
                            }
                            JSONArray examRows = payload.optJSONArray("examRows");
                            String examSemesterId = "";
                            if (semester != null) {
                                examSemesterId = semester.optString("id", "").trim();
                                if (examSemesterId.isEmpty()) examSemesterId = semester.optString("code", "").trim();
                            }
                            if (examSemesterId.isEmpty()) examSemesterId = "current";
                            JSONArray parsedSemesters = schedulePayload.optJSONArray("semesters");
                            Log.i(TAG, "Schedule sync semesters="
                                    + (parsedSemesters == null ? 0 : parsedSemesters.length())
                                    + " exams=" + (examRows == null ? "null" : examRows.length())
                                    + " diag=" + payload.optString("examDiag", ""));
                            applyExamUpdate(examRows, examSemesterId);
                            handleCollectedSchedule(schedulePayload, false,
                                    examRows == null ? -1 : examRows.length());
                            return;
                        } else if ("electricity_api_raw".equals(phase) && "electricity".equals(target)) {
                            double balance = PortalApiParsers.electricityBalance(payload.optJSONObject("response"));
                            if (!Double.isNaN(balance) && balance >= 0) {
                                handleCollectedElectricity(balance);
                                return;
                            }
                        } else if ("bus_api_raw".equals(phase) && "bus".equals(target)) {
                            if (handleCollectedBus(payload)) return;
                            boolean wasAutomatic = automaticRun;
                            String error = payload.optString("reservationError", "").trim();
                            String message = error.isEmpty()
                                    ? "校车数据读取失败，已保留上次数据"
                                    : "校车系统：" + error;
                            status.setText(message);
                            cancelAutomation();
                            if (initialSyncInProgress) {
                                finishInitialSyncStep("bus", false);
                                return;
                            }
                            if (!wasAutomatic) {
                                showTab(currentTab);
                                showToast(message, true);
                            }
                            recordAutomaticAttempt("bus", wasAutomatic);
                            return;
                        } else if ("data".equals(phase) && "grades".equals(target)) {
                            JSONArray rows = payload.optJSONArray("rows");
                            if (rows != null && collectedGradeRows[0] == null) {
                                if (gradeReadyAt[0] == 0) gradeReadyAt[0] = System.currentTimeMillis() + 5000L;
                                if (System.currentTimeMillis() < gradeReadyAt[0]) {
                                    status.setText("正在读取数据…");
                                } else if (rows.length() > 0) {
                                    if (!GradeNotificationGate.coversSavedCourses(store.getString("grades", "[]"), rows)) {
                                        boolean initial = initialSyncInProgress;
                                        boolean auto = automaticRun;
                                        cancelAutomation();
                                        if (initial) finishInitialSyncStep("grades", false);
                                        else if (auto) recordAutomaticAttempt("grades", true);
                                        else showToast("成绩数据暂不完整");
                                        return;
                                    }
                                    collectedGradeRows[0] = rows;
                                    navigationCooldownUntil[0] = System.currentTimeMillis() + 2000L;
                                    portraitStartedAt[0] = System.currentTimeMillis();
                                    status.setText("正在读取学生画像 GPA…");
                                    web.loadUrl(STUDENT_PORTRAIT);
                                }
                            }
                        } else if ("portrait_page".equals(phase) && "grades".equals(target)) {
                            status.setText("正在读取学生画像 GPA…");
                        } else if ("portrait_data".equals(phase) && "grades".equals(target)
                                && collectedGradeRows[0] != null) {
                            double gpa = payload.optDouble("gpa", Double.NaN);
                            if (!Double.isNaN(gpa)) {
                                handleCollectedGrades(collectedGradeRows[0], gpa, true,
                                        collectedRankResponse[0]);
                                return;
                            }
                        } else if ("schedule_data".equals(phase) && "schedule".equals(target)) {
                            JSONObject schedulePayload = payload.optJSONObject("payload");
                            if (schedulePayload != null) {
                                handleCollectedSchedule(schedulePayload, true);
                                return;
                            }
                        } else if ("electricity_data".equals(phase) && "electricity".equals(target)) {
                            double balance = payload.optDouble("balance", Double.NaN);
                            if (!Double.isNaN(balance) && balance >= 0) {
                                handleCollectedElectricity(balance);
                                return;
                            }
                        }
                    } catch (Exception ignored) {
                        status.setText("正在读取数据…");
                    }
                    if (generation == automationGeneration) automationHandler.postDelayed(this, 1000);
                };
                if (isCollectionTarget(target) && !apiCollectScript.isEmpty()) {
                    String apiSource = apiCollectScript
                            .replace("__MODE__", target)
                            .replace("__NEEDS_PROFILE__", Boolean.toString(StudentProfile.missing(store)))
                            .replace("__BUS_NO__", JSONObject.quote(busIdentity()))
                        .replace("__AXXT_TOKEN__", JSONObject.quote(AxxtSession.readUsableToken(MainActivity.this, store)))
                            .replace("__ALLOW_NAV__", Boolean.toString(
                                    System.currentTimeMillis() >= navigationCooldownUntil[0]));
                    web.evaluateJavascript(apiSource, apiResult -> {
                        if (generation != automationGeneration) return;
                        try {
                            String apiRaw = new JSONArray("[" + apiResult + "]").getString(0);
                            JSONObject apiPayload = new JSONObject(apiRaw);
                            String apiPhase = apiPayload.optString("phase");
                            if (PortalApiParsers.useApiResult(target, apiPhase)) {
                                resultHandler.onReceiveValue(apiResult);
                                return;
                            }
                        } catch (Exception ignored) {}
                        if (generation == automationGeneration) {
                            web.evaluateJavascript(legacyScript, resultHandler);
                        }
                    });
                } else {
                    web.evaluateJavascript(legacyScript, resultHandler);
                }
            }
        };
        automationHandler.postDelayed(automationTask, 700);
    }

    private void handleCollectedGrades(JSONArray array, double gpa, boolean gpaUpdated,
                                       Object rankResponse) {
        if (array == null) return;
        List<GradeRecord> out = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONArray row = array.optJSONArray(i);
            if (row != null && row.length() >= 4) out.add(GradeRecord.from(row));
        }
        out = GradeRecord.keepHighest(out);
        if (out.isEmpty()) return;
        JSONObject rankMap = PortalApiParsers.classRanks(rankResponse);
        if (rankMap != null) GradeRankStorage.save(store, rankMap);
        List<GradeRecord> previous = loadGrades();
        GradeRecord.mergeChronology(previous, out, System.currentTimeMillis());
        List<String> changedCourses = GradeNotificationGate.changes(previous, out);
        boolean wasAutomatic = automaticRun;
        markCredentialsVerified();
        grades = out;
        if (!Double.isNaN(gpa)) portraitGpa = gpa;
        saveGrades();
        boolean newSnapshot = GradeNotificationGate.claim(store, out);
        refreshDataPage("grades");
        cancelAutomation();
        if (initialSyncInProgress) {
            finishInitialSyncStep("grades", true);
            return;
        }
        if (wasAutomatic) {
            if (gradeUpdateNotificationEnabled && !changedCourses.isEmpty()
                    && newSnapshot) {
                sendGradeNotification(changedCourses);
            }
        } else {
            String message = "已更新 " + out.size() + " 门成绩";
            if (!gpaUpdated) message += "，GPA 读取失败，已保留原数据";
            showToast(message, !gpaUpdated);
        }
        recordSuccessfulSync("grades", wasAutomatic);
    }

    private void handleCollectedSchedule(JSONObject payload, boolean pageOnly) {
        handleCollectedSchedule(payload, pageOnly, -1);
    }

    private void handleCollectedSchedule(JSONObject payload, boolean pageOnly, int syncedExams) {
        if (payload == null) return;
        boolean wasAutomatic = automaticRun;
        markCredentialsVerified();
        List<UpdateDiff.Item> previousItems = UpdateDiff.scheduleItems(courses);
        ScheduleImport.ParsedData parsed = ScheduleImport.parsePayload(payload);
        int importedCount = 0;
        int importedSemesters = 0;
        String primaryImportedId = "";
        String fallbackImportedId = "";
        boolean importedEmptySchedule = false;

        List<ScheduleModels.Semester> updatedSemesters = new ArrayList<>(semesters);
        List<ScheduleModels.Course> updatedCourses = new ArrayList<>(courses);

        for (ScheduleImport.RawSemester rawSemester : parsed.semesters) {
            List<ScheduleModels.Course> semesterCourses = ScheduleImport.convertToCourses(parsed.courses, "", rawSemester.dataSemester);
            boolean isPrimary = !parsed.primaryDataSemester.isEmpty()
                    && parsed.primaryDataSemester.equals(rawSemester.dataSemester);
            if (semesterCourses.isEmpty()) {
                if (isPrimary && !pageOnly) {
                    int semesterIndex = ScheduleImport.findSemesterIndex(updatedSemesters, rawSemester);
                    ScheduleModels.Semester semester;
                    if (semesterIndex >= 0) {
                        semester = updatedSemesters.get(semesterIndex);
                        ScheduleImport.updateTerm(semester, rawSemester, new ArrayList<>());
                    } else {
                        semester = ScheduleImport.createImportedSemester(rawSemester, new ArrayList<>());
                        updatedSemesters.add(semester);
                    }
                    primaryImportedId = semester.id;
                    importedEmptySchedule = true;
                }
                continue;
            }
            int semesterIndex = ScheduleImport.findSemesterIndex(updatedSemesters, rawSemester);
            ScheduleModels.Semester semester;
            if (semesterIndex >= 0) {
                semester = updatedSemesters.get(semesterIndex);
                ScheduleImport.updateTerm(semester, rawSemester, semesterCourses);
            } else {
                semester = ScheduleImport.createImportedSemester(rawSemester, semesterCourses);
                updatedSemesters.add(semester);
            }
            ScheduleImport.mergeCourses(updatedCourses, semester.id, semesterCourses, pageOnly);
            if (isPrimary) primaryImportedId = semester.id;
            fallbackImportedId = semester.id;
            importedSemesters++;
            importedCount += semesterCourses.size();
        }

        if (importedCount == 0 && !parsed.courses.isEmpty()) {
            ScheduleModels.Semester semester = ScheduleImport.createImportedSemester(parsed.semesters.get(0), new ArrayList<>());
            List<ScheduleModels.Course> semesterCourses = ScheduleImport.convertToCourses(parsed.courses, semester.id, "");
            if (!semesterCourses.isEmpty()) {
                updatedSemesters.add(semester);
                updatedCourses.addAll(semesterCourses);
                fallbackImportedId = semester.id;
                importedSemesters = 1;
                importedCount = semesterCourses.size();
            }
        }

        if (!pageOnly && importedCount == 0 && !importedEmptySchedule && !parsed.semesters.isEmpty()) {
            ScheduleImport.RawSemester rawSemester = parsed.semesters.get(0);
            int semesterIndex = ScheduleImport.findSemesterIndex(updatedSemesters, rawSemester);
            ScheduleModels.Semester semester;
            if (semesterIndex >= 0) {
                semester = updatedSemesters.get(semesterIndex);
                ScheduleImport.updateTerm(semester, rawSemester, new ArrayList<>());
            } else {
                semester = ScheduleImport.createImportedSemester(rawSemester, new ArrayList<>());
                updatedSemesters.add(semester);
            }
            primaryImportedId = semester.id;
            importedEmptySchedule = true;
        }

        if (importedCount == 0 && !importedEmptySchedule) {
            cancelAutomation();
            if (initialSyncInProgress) {
                finishInitialSyncStep("schedule", false);
                return;
            }
            if (!wasAutomatic) {
                showTab(currentTab);
                showToast("没有解析到课表数据，请进入“全部课程”页面后重试", true);
            }
            recordAutomaticAttempt("schedule", wasAutomatic);
            return;
        }

        ScheduleImport.sortSemesters(updatedSemesters);
        StudentProfile.updateFromSchedule(store, payload);
        String scheduleStudentCode = BusStorage.cleanIdentity(payload.opt("studentCode"));
        if (!scheduleStudentCode.isEmpty()) BusStorage.rememberIdentity(store, scheduleStudentCode);
        else BusStorage.rememberFallbackIdentity(store, payload.opt("studentId"));
        semesters = updatedSemesters;
        courses = updatedCourses;
        List<String> changedCourses = UpdateDiff.changedNames(
                previousItems, UpdateDiff.scheduleItems(courses));
        String targetSelectedId = !primaryImportedId.isEmpty() ? primaryImportedId : fallbackImportedId;
        if (!targetSelectedId.isEmpty()) selectedSemesterId = targetSelectedId;
        saveScheduleState();
        CampusReminderScheduler.syncAndSchedule(this);
        scheduleShowMonth = false;
        scheduleWeekOffset = 0;
        refreshDataPage("schedule");
        cancelAutomation();
        if (initialSyncInProgress) {
            finishInitialSyncStep("schedule", true);
            return;
        }
        if (wasAutomatic) {
            if (scheduleUpdateNotificationEnabled && !changedCourses.isEmpty()) {
                sendScheduleNotification(changedCourses);
            }
        } else {
            String message;
            if (importedCount == 0 && importedEmptySchedule) {
                message = "当前课表为空，已更新学期信息";
            } else if (importedSemesters > 1) {
                message = "已导入 " + importedSemesters + " 个学期共 " + importedCount + " 门课程";
            } else {
                message = "已导入 " + importedCount + " 门课程";
            }
            if (syncedExams > 0) message += "，" + syncedExams + " 场考试";
            showToast(message, true);
        }
        recordSuccessfulSync("schedule", wasAutomatic);
    }

    private void handleCollectedElectricity(double balance) {
        if (Double.isNaN(balance) || balance < 0) return;
        boolean wasAutomatic = automaticRun;
        markCredentialsVerified();
        electricityBalance = balance;
        store.edit()
                .putString("electricity_balance", Double.toString(balance))
                .putString("electricity_balance_source", ELECTRICITY_HOME)
                .apply();
        ScheduleWidgetUpdater.updateAll(this);
        updateElectricityAlert(balance);
        refreshDataPage("electricity");
        cancelAutomation();
        if (initialSyncInProgress) {
            finishInitialSyncStep("electricity", true);
            return;
        }
        if (!wasAutomatic) showToast("剩余电费 " + scoreDf.format(balance) + " 度");
        recordSuccessfulSync("electricity", wasAutomatic);
    }

    /** 校车身份参数：优先用已保存账号或长期会话学号，否则回退到已确认或缓存的校车身份。 */
    private String busIdentity() {
        String[] credentials = readCredentials();
        String fallback = !credentials[0].isEmpty()
                ? credentials[0] : AxxtSession.readAccountFromToken(this, store);
        return BusStorage.resolveIdentity(store, fallback);
    }

    /**
     * 处理 bus 模式采集结果：落盘、刷新界面并触发提醒。
     * 返回 true 表示本次采集有效（调用方应结束自动化流程）。
     */
    private boolean handleCollectedBus(JSONObject payload) {
        BusSyncData.Result result = BusSyncData.merge(
                payload, busSnapshot, System.currentTimeMillis(), LocalDate.now());
        Log.i(TAG, "Bus sync routes=" + result.snapshot.routes.size()
                + " trips=" + result.snapshot.trips.size()
                + " reservations=" + result.snapshot.reservations.size()
                + " routesOk=" + result.routesComplete
                + " tripsOk=" + result.tripsComplete
                + " resOk=" + result.reservationsComplete
                + " err=" + payload.optString("reservationError", "")
                + " diag=" + payload.optString("reservationDiag", ""));
        if (!result.hasUpdate()) return false;
        BusModels.Snapshot next = result.snapshot;
        String reservationError = payload.optString("reservationError", "").trim();

        boolean wasAutomatic = automaticRun;
        markCredentialsVerified();
        BusStorage.rememberIdentity(store, payload.opt("no"));
        notifyBusChanges(next);
        BusStorage.save(store, next);
        if (result.reservationsComplete) BusStorage.saveStatuses(store, next.reservations);
        busSnapshot = next;
        store.edit().putLong(BusStorage.KEY_LAST_SYNC, next.updatedAt).apply();

        refreshDataPage("bus");
        cancelAutomation();
        if (initialSyncInProgress) {
            finishInitialSyncStep("bus", true);
            return true;
        }
        if (!wasAutomatic) {
            String message = reservationError.isEmpty()
                    ? busSummaryText() : "校车系统：" + reservationError;
            showToast(message, true);
        }
        recordSuccessfulSync("bus", wasAutomatic);
        return true;
    }

    /** 状态变化与发车提醒；每个键只提醒一次。 */
    private void notifyBusChanges(BusModels.Snapshot next) {
        BusNotifications.notifyChanges(this, store, next, System.currentTimeMillis());
    }

    /** 应用回到前台时补判一次，后台闹钟也会在发车前 30 分钟准时唤醒。 */
    private void checkBusDepartureReminders() {
        BusNotifications.notifyDueDepartures(
                this, store, busSnapshot, System.currentTimeMillis());
        BackgroundSyncScheduler.schedule(this);
    }

    /** 首页/提示条上的一句话校车摘要。 */
    private String busSummaryText() {
        if (busSnapshot == null || busSnapshot.updatedAt == 0L) return "校车数据尚未同步";
        BusModels.Reservation reservation = busSnapshot.nextReservation();
        if (reservation != null) {
            String when = reservation.whenText();
            String status = reservation.status.isEmpty() ? "已预约" : reservation.status;
            return when.isEmpty() ? reservation.title() + " · " + status
                    : when + " " + reservation.title() + " · " + status;
        }
        BusModels.Trip trip = busSnapshot.nextOpenTrip();
        if (trip != null) {
            String extra = BusReminderPolicy.scarceSeatText(trip);
            return extra.isEmpty()
                    ? "最近可约 " + BusModels.displayDate(trip.date) + " " + trip.departTime
                    : extra;
        }
        return "暂无预约，也暂无可约班次";
    }

    private String busSyncSummary() {
        if (busSnapshot == null || busSnapshot.updatedAt == 0L) return "尚未同步";
        return busSummaryText();
    }

    // -------------------------------------------------------------- 校车 UI --

    /** 首页「校车」卡片：我的预约与最近可约班次。 */
    private LinearLayout busCard() {
        LinearLayout card = card(panelColor());
        card.setPadding(dp(14), dp(14), dp(14), dp(14));

        BusModels.Reservation reservation = busSnapshot == null ? null : busSnapshot.nextReservation();
        TextView caption = label(reservation == null ? "班次预览" : "最近预约", 11, primaryColor());
        caption.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(caption);

        if (reservation == null) {
            addGap(card, 7);
            addBusPreview(card);
        } else {
            addGap(card, 5);
            TextView status = label(busSummaryText(), 15, textColor());
            status.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            status.setLineSpacing(dp(3), 1f);
            card.addView(status);
        }

        if (reservation != null && !reservation.displaySummary().isEmpty()) {
            addGap(card, 6);
            TextView detail = label(reservation.displaySummary(), 11, mutedColor());
            detail.setLineSpacing(dp(2), 1f);
            card.addView(detail);
        }

        if (busSnapshot != null && busSnapshot.updatedAt > 0L) {
            addGap(card, 6);
            card.addView(label("更新于 " + new java.text.SimpleDateFormat("M月d日 HH:mm",
                    java.util.Locale.CHINA).format(new java.util.Date(busSnapshot.updatedAt)),
                    11, mutedColor()));
        }

        addGap(card, 10);
        LinearLayout actions = new LinearLayout(this);
        Button trips = action("查看班次", false);
        trips.setOnClickListener(v -> showBusDetails());
        actions.addView(trips, new LinearLayout.LayoutParams(0, dp(40), 1));
        addHorizontalGap(actions, 8);
        Button mine = action("我的预约", false);
        mine.setOnClickListener(v -> showBusReservations());
        actions.addView(mine, new LinearLayout.LayoutParams(0, dp(40), 1));
        card.addView(actions);
        return card;
    }

    /** 首页班次预览：两条线路各占一列，中间固定分割线。 */
    private void addBusPreview(LinearLayout card) {
        List<BusModels.Trip> changAnToYouYi = new ArrayList<>();
        List<BusModels.Trip> youYiToChangAn = new ArrayList<>();
        if (busSnapshot != null) {
            for (BusModels.Trip trip : busSnapshot.trips) {
                if (busIsChangAnToYouYi(trip)) changAnToYouYi.add(trip);
                else youYiToChangAn.add(trip);
            }
        }
        Comparator<BusModels.Trip> byDeparture = (left, right) -> {
            LocalDateTime leftAt = left.departureAt();
            LocalDateTime rightAt = right.departureAt();
            if (leftAt == null && rightAt == null) return left.departTime.compareTo(right.departTime);
            if (leftAt == null) return 1;
            if (rightAt == null) return -1;
            return leftAt.compareTo(rightAt);
        };
        Collections.sort(changAnToYouYi, byDeparture);
        Collections.sort(youYiToChangAn, byDeparture);

        LinearLayout columns = new LinearLayout(this);
        columns.setGravity(Gravity.TOP);
        columns.addView(busPreviewColumn("长安 → 友谊", changAnToYouYi),
                new LinearLayout.LayoutParams(0, -2, 1));
        View divider = new View(this);
        divider.setBackgroundColor(lineColor());
        columns.addView(divider, new LinearLayout.LayoutParams(dp(1), dp(78)));
        columns.addView(busPreviewColumn("友谊 → 长安", youYiToChangAn),
                new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(columns, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout busPreviewColumn(String title, List<BusModels.Trip> trips) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(8), 0, dp(8), 0);
        TextView heading = label(title, 12, textColor());
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER_HORIZONTAL);
        column.addView(heading, new LinearLayout.LayoutParams(-1, dp(24)));
        if (trips.isEmpty()) {
            TextView empty = label("暂无班次", 11, mutedColor());
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            column.addView(empty, new LinearLayout.LayoutParams(-1, dp(34)));
            return column;
        }
        int shown = Math.min(3, trips.size());
        for (int i = 0; i < shown; i++) {
            BusModels.Trip trip = trips.get(i);
            String date = BusModels.displayDate(trip.date);
            String seats = "余 " + Math.max(0, trip.remaining);
            String text = (date.isEmpty() ? "" : date + " ") + trip.departTime
                    + " · " + seats;
            TextView time = label(text, 12, textColor());
            time.setGravity(Gravity.CENTER_HORIZONTAL);
            column.addView(time, new LinearLayout.LayoutParams(-1, dp(20)));
        }
        if (trips.size() > shown) {
            TextView more = label("还有 " + (trips.size() - shown) + " 班", 10, mutedColor());
            more.setGravity(Gravity.CENTER_HORIZONTAL);
            column.addView(more, new LinearLayout.LayoutParams(-1, dp(18)));
        }
        return column;
    }

    /** 班次详情：按方向分成「长安 → 友谊」「友谊 → 长安」两个标签页，各自再按日期分组。 */
    private void showBusDetails() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (busSnapshot == null || busSnapshot.trips.isEmpty()) {
            box.addView(emptyHint("暂无班次数据，先点「更新校车」"));
            showCoursePanel("校车", "可预约班次", box, dp(420));
            return;
        }

        List<BusModels.Trip> changAnToYouYi = new ArrayList<>();
        List<BusModels.Trip> youYiToChangAn = new ArrayList<>();
        for (BusModels.Trip trip : busSnapshot.trips) {
            if (busIsChangAnToYouYi(trip)) changAnToYouYi.add(trip);
            else youYiToChangAn.add(trip);
        }

        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        final Button tabCA = busDirectionTab("长安 → 友谊");
        final Button tabYY = busDirectionTab("友谊 → 长安");
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabRow.setBackground(border(colorWithAlpha(primaryColor(), 10), lineColor(), 8));
        tabRow.addView(tabCA, new LinearLayout.LayoutParams(0, dp(42), 1));
        tabRow.addView(tabYY, new LinearLayout.LayoutParams(0, dp(42), 1));
        box.addView(tabRow);

        addGap(box, 6);
        box.addView(content);

        tabCA.setOnClickListener(v -> {
            styleBusDirectionTab(tabCA, true);
            styleBusDirectionTab(tabYY, false);
            renderBusTrips(content, changAnToYouYi);
        });
        tabYY.setOnClickListener(v -> {
            styleBusDirectionTab(tabCA, false);
            styleBusDirectionTab(tabYY, true);
            renderBusTrips(content, youYiToChangAn);
        });
        styleBusDirectionTab(tabCA, true);
        styleBusDirectionTab(tabYY, false);
        renderBusTrips(content, changAnToYouYi);

        showCoursePanel("校车", "可预约班次", box, dp(460));
    }

    /** 某班次是否属于「长安 → 友谊」方向；判定不出来时默认归入「长安 → 友谊」。 */
    private boolean busIsChangAnToYouYi(BusModels.Trip trip) {
        BusModels.Route route = busRouteById(trip.routeId);
        if (route != null) {
            String start = route.startStation;
            if (!start.isEmpty()) return start.contains("长安");
            if (!route.name.isEmpty()) return busRouteNameIsChangAnToYouYi(route.name);
        }
        return busRouteNameIsChangAnToYouYi(trip.routeName);
    }

    private boolean busRouteNameIsChangAnToYouYi(String routeName) {
        int ca = routeName.indexOf("长安");
        int yy = routeName.indexOf("友谊");
        if (ca >= 0 && yy >= 0) return ca < yy;
        return true;
    }

    private BusModels.Route busRouteById(String routeId) {
        if (routeId == null || busSnapshot == null) return null;
        for (BusModels.Route route : busSnapshot.routes) {
            if (route.objId.equals(routeId)) return route;
        }
        return null;
    }

    /** 方向标签按钮：与课表视图切换使用同一组选中态。 */
    private Button busDirectionTab(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(13);
        button.setPadding(dp(4), dp(8), dp(4), dp(8));
        button.setMinWidth(0);
        button.setMinHeight(0);
        button.setAllCaps(false);
        button.setSingleLine(true);
        button.setStateListAnimator(null);
        return button;
    }

    private void styleBusDirectionTab(Button button, boolean selected) {
        button.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        button.setTextColor(selected ? primaryColor() : mutedColor());
        button.setBackground(border(selected ? panelColor() : Color.TRANSPARENT,
                selected ? lineColor() : Color.TRANSPARENT, 6));
        applyRoundedOutline(button, 6, selected ? 2 : 0);
    }

    /** 把某个方向的班次按日期分组填充进内容区。 */
    private void renderBusTrips(LinearLayout content, List<BusModels.Trip> trips) {
        content.removeAllViews();
        if (trips.isEmpty()) {
            content.addView(emptyHint("该方向当前暂无班次"));
            return;
        }
        List<String> dates = new ArrayList<>();
        for (BusModels.Trip trip : trips) {
            if (!dates.contains(trip.date)) dates.add(trip.date);
        }
        java.util.Collections.sort(dates);
        for (String date : dates) {
            TextView day = label(BusModels.displayDate(date), 12, primaryColor());
            day.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            LinearLayout.LayoutParams dayParams = new LinearLayout.LayoutParams(-1, dp(30));
            dayParams.topMargin = dp(6);
            content.addView(day, dayParams);
            boolean firstTrip = true;
            for (BusModels.Trip trip : trips) {
                if (!trip.date.equals(date)) continue;
                if (!firstTrip) content.addView(settingDivider());
                content.addView(busTripRow(trip));
                firstTrip = false;
            }
        }
    }

    private LinearLayout busTripRow(BusModels.Trip trip) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));

        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        String route = trip.routeName.isEmpty() ? "" : trip.routeName + "  ";
        TextView left = label(route + trip.departTime, 14, textColor());
        left.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        line.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        TextView right = label(trip.seatText(), 12,
                trip.scarce() ? busAccentColor() : trip.open ? primaryColor() : mutedColor());
        line.addView(right);
        row.addView(line);

        List<String> notes = new ArrayList<>();
        if (!trip.deadline.isEmpty()) notes.add(trip.deadline);
        if (!trip.note.isEmpty()) notes.add(trip.note);
        if (!notes.isEmpty()) {
            addGap(row, 3);
            row.addView(label(String.join(" · ", notes), 11, mutedColor()));
        }
        return row;
    }

    private void showBusReservations() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (busSnapshot == null || busSnapshot.reservations.isEmpty()) {
            box.addView(emptyHint("当前没有校车预约"));
        } else {
            boolean firstReservation = true;
            for (BusModels.Reservation reservation : busSnapshot.reservations) {
                if (!firstReservation) box.addView(settingDivider());
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setPadding(0, dp(8), 0, dp(8));
                LinearLayout line = new LinearLayout(this);
                line.setGravity(Gravity.CENTER_VERTICAL);
                TextView name = label(reservation.title(), 14, textColor());
                name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                line.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                TextView status = label(reservation.status.isEmpty() ? "待核验" : reservation.status,
                        11, reservation.rejected() ? mutedColor() : primaryColor());
                status.setGravity(Gravity.CENTER);
                status.setPadding(dp(9), dp(3), dp(9), dp(3));
                int statusColor = reservation.rejected() ? mutedColor() : primaryColor();
                status.setBackground(border(colorWithAlpha(statusColor, 18),
                        colorWithAlpha(statusColor, 64), 10));
                line.addView(status);
                item.addView(line);
                String when = reservation.whenText();
                if (!when.isEmpty()) {
                    addGap(item, 3);
                    item.addView(label(when, 12, mutedColor()));
                }
                if (!reservation.displaySummary().isEmpty()) {
                    addGap(item, 3);
                    TextView summary = label(reservation.displaySummary(), 11, mutedColor());
                    summary.setLineSpacing(dp(2), 1f);
                    item.addView(summary);
                }
                box.addView(item);
                firstReservation = false;
            }
        }
        showCoursePanel("校车", "我的预约", box, dp(460));
    }

    private void refreshDataPage(String target) {
        if (campusShell != null) {
            campusShell.scheduleRefresh();
            return;
        }
        boolean visible = currentTab == TAB_HOME
                || ("grades".equals(target) && currentTab == TAB_GRADES)
                || ("schedule".equals(target)
                    && (currentTab == TAB_SCHEDULE || currentTab == TAB_MANAGE
                        || currentTab == TAB_MATTERS))
                || ("bus".equals(target) && currentTab == TAB_HOME);
        if (visible) showTab(currentTab);
    }

    private void handleCredentialsValidated() {
        markCredentialsVerified();
        cancelAutomation();
        initialSyncInProgress = true;
        initialElectricityDeferred = false;
        initialSyncTargets.clear();
        initialSyncFailures.clear();
        // On first login the timetable supplies the verified name without an extra request.
        boolean needsProfile = StudentProfile.missing(store);
        initialSyncTargets.add(needsProfile ? "schedule" : "grades");
        initialSyncTargets.add(needsProfile ? "grades" : "schedule");
        initialSyncTargets.add("electricity");
        initialSyncTargets.add("bus");
        showToast("登录验证成功，正在后台同步全部信息");
        openNextInitialSyncTarget();
    }

    private void markCredentialsVerified() {
        CookieManager.getInstance().flush();
        boolean changed = !store.getBoolean("credentials_verified", true)
                || store.getInt(CREDENTIAL_FAILURE_COUNT, 0) != 0
                || store.getBoolean(INTERACTIVE_AUTH_REQUIRED, false)
                || !store.getBoolean("web_session_verified", false);
        store.edit().putBoolean("credentials_verified", true)
                .putBoolean("web_session_verified", true)
                .putInt(CREDENTIAL_FAILURE_COUNT, 0)
                .remove(INTERACTIVE_AUTH_REQUIRED)
                .remove(INTERACTIVE_AUTH_TARGET)
                .apply();
        if (changed) {
            refreshAccountPageIfVisible();
            scheduleBackgroundPermissionPrompt(700L);
        }
    }

    private int recordCredentialFailure() {
        int count = Math.min(2, store.getInt(CREDENTIAL_FAILURE_COUNT, 0) + 1);
        SharedPreferences.Editor editor = store.edit()
                .putInt(CREDENTIAL_FAILURE_COUNT, count)
                .putBoolean("credentials_verified", false);
        if (count >= 2) {
            editor.putBoolean(INTERACTIVE_AUTH_REQUIRED, true)
                    .putString(INTERACTIVE_AUTH_TARGET, validAutomationTarget(automationTarget));
        }
        editor.apply();
        refreshAccountPageIfVisible();
        return count;
    }

    private void refreshAccountPageIfVisible() {
        if (currentTab != TAB_SETTINGS || !"account".equals(settingsPanel)) return;
        tabScrollPositions[TAB_SETTINGS] = 0;
        showTab(TAB_SETTINGS);
    }

    private void finishInitialSyncStep(String target, boolean success) {
        if (!initialSyncInProgress) return;
        SharedPreferences.Editor editor = store.edit();
        long now = System.currentTimeMillis();
        if (success) {
            editor.putLong("auto_last_" + target, now)
                    .putLong("last_success_" + target, now);
        } else {
            editor.putLong("auto_last_" + target, now);
            initialSyncFailures.add(automationLabel(target));
        }
        editor.apply();
        openNextInitialSyncTarget();
    }

    private void openNextInitialSyncTarget() {
        if (!initialSyncInProgress || axxtLoginRunning || !activityVisible) return;
        if (!initialSyncTargets.isEmpty()) {
            // Keep the next item queued while a manual verification is in progress.
            int generation = automationGeneration;
            root.postDelayed(() -> {
                if (generation == automationGeneration && initialSyncInProgress && !axxtLoginRunning
                        && !initialSyncTargets.isEmpty()) openPortal(initialSyncTargets.remove(0), true);
            }, 250L);
            return;
        }
        initialSyncInProgress = false;
        scheduleAllAutomaticUpdates(30_000L);
        syncBackgroundService();
        if (currentTab != TAB_SETTINGS) showTab(currentTab);
        String message;
        if (initialSyncFailures.isEmpty()) {
            message = initialElectricityDeferred
                    ? "登录成功，成绩、课表和校车已同步；电费系统正在结算，将在 1:00 后自动更新"
                    : "登录成功，成绩、课表、电费和校车已同步";
        } else {
            message = "登录成功，以下信息同步失败：" + String.join("、", initialSyncFailures);
            if (initialElectricityDeferred) message += "；电费将在 1:00 后自动更新";
        }
        showToast(message, true);
        initialSyncFailures.clear();
        initialElectricityDeferred = false;
    }

    private void cancelInitialSync() {
        initialSyncInProgress = false;
        initialElectricityDeferred = false;
        initialSyncTargets.clear();
        initialSyncFailures.clear();
    }

    private void dismissPortal() {
        if ("bootstrap".equals(automationTarget)) {
            // Dismiss only the pending prompt; restore verified flag if the user was already
            // signed in before this re-auth check triggered so account state does not flip to logged out.
            SharedPreferences.Editor editor = store.edit()
                    .remove(INTERACTIVE_AUTH_REQUIRED)
                    .remove(INTERACTIVE_AUTH_TARGET);
            if (bootstrapPreservedVerifiedSession && store.getBoolean("web_session_verified", false)) {
                editor.putBoolean("credentials_verified", true);
            }
            editor.apply();
            bootstrapPreservedVerifiedSession = false;
            refreshAccountPageIfVisible();
        }
        cancelInitialSync();
        cancelAutomation();
        showTab(currentTab);
        scheduleAllAutomaticUpdates(30_000L);
    }

    private void cancelAutomation() {
        automationGeneration++;
        if (automationTask != null) automationHandler.removeCallbacks(automationTask);
        automationTask = null;
        cancelAutomaticUpdateNotification();
        if (automationWeb != null) {
            WebView web = automationWeb;
            automationWeb = null;
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && web.getWindowToken() != null) {
                imm.hideSoftInputFromWindow(web.getWindowToken(), 0);
            }
            if (web.getParent() instanceof ViewGroup) {
                ((ViewGroup) web.getParent()).removeView(web);
            }
            web.stopLoading();
            web.destroy();
        }
        automationHost.removeAllViews();
        automationHost.setVisibility(View.GONE);
        automationHost.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        if (campusShell != null) campusShell.dispatch("status", "");
        automationTarget = "";
        automaticRun = false;
        unifiedAuthTracker.reset();
        pendingSmsCode = "";
    }

    private void scheduleAllAutomaticUpdates(long minimumDelayMillis) {
        cancelScheduledUpdates();
        if (axxtLoginRunning || initialSyncInProgress) return;
        boolean portalReady = hasCredentials();
        long now = System.currentTimeMillis();
        String nextTarget = null;
        long nextAt = Long.MAX_VALUE;
        String[] targets = {"grades", "electricity", "schedule", "bus", NetworkFeeSync.TARGET};
        for (String target : targets) {
            if (NetworkFeeSync.TARGET.equals(target)) {
                if (!store.getBoolean(NetworkFeeSync.KEY_READY, false) || netFeeHttpFetching) continue;
            } else if (!portalReady) continue;
            if (!isAutomaticEnabled(target)) continue;
            long lastAttempt = store.getLong("auto_last_" + target, 0L);
            long dueAt = lastAttempt == 0L ? now + Math.max(0, minimumDelayMillis)
                    : lastAttempt + intervalMillis(target);
            if ("electricity".equals(target)) {
                dueAt = SyncTimePolicy.deferElectricityDueAt(dueAt, now);
            }
            if (dueAt < nextAt) {
                nextAt = dueAt;
                nextTarget = target;
            }
        }
        if (nextTarget == null) return;
        final String target = nextTarget;
        scheduledUpdateTask = () -> {
            scheduledUpdateTask = null;
            if (NetworkFeeSync.TARGET.equals(target)) refreshNetworkFeeFromSession();
            else if (automationWeb == null) openPortal(target, true);
            else scheduleAllAutomaticUpdates(30_000L);
        };
        automationHandler.postDelayed(scheduledUpdateTask, Math.max(0L, nextAt - now));
    }

    private void syncBackgroundService() {
        if ((axxtLoginRunning || initialSyncInProgress) && activityVisible) return;
        if (!autoGradeEnabled && !autoScheduleEnabled && !autoElectricityEnabled
                && !autoBusEnabled && !busDepartureReminderEnabled
                && !(isAutomaticEnabled(NetworkFeeSync.TARGET)
                    && store.getBoolean(NetworkFeeSync.KEY_READY, false))) {
            stopBackgroundService();
            return;
        }
        BackgroundSyncScheduler.schedule(this);
    }

    private void stopBackgroundService() {
        BackgroundSyncScheduler.cancel(this);
        stopService(new Intent(this, BackgroundSyncService.class));
    }

    private void cancelScheduledUpdates() {
        if (scheduledUpdateTask != null) automationHandler.removeCallbacks(scheduledUpdateTask);
        scheduledUpdateTask = null;
    }

    private void recordAutomaticAttempt(String target, boolean wasAutomatic) {
        store.edit().putLong("auto_last_" + target, System.currentTimeMillis()).apply();
        scheduleAllAutomaticUpdates(0L);
        syncBackgroundService();
    }

    private void recordSuccessfulSync(String target, boolean wasAutomatic) {
        long now = System.currentTimeMillis();
        store.edit().putLong("last_success_" + target, now)
                .putLong("auto_last_" + target, now).apply();
        scheduleAllAutomaticUpdates(0L);
        syncBackgroundService();
    }

    private void cancelAutomaticAttempt(String target) {
        cancelAutomation();
        recordAutomaticAttempt(target, true);
    }

    private void exportBackup() {
        JSONObject backup = new JSONObject();
        try {
            backup.put("version", "2.0");
            backup.put("exportDate", LocalDate.now().toString());
            JSONArray courseArray = new JSONArray();
            for (ScheduleModels.Course course : courses) courseArray.put(course.json());
            backup.put("courses", courseArray);
            JSONArray gradesArray = new JSONArray(store.getString("grades", "[]"));
            backup.put("grades", gradesArray);
            JSONArray examsArray = new JSONArray();
            for (ScheduleModels.Exam exam : ExamStorage.load(store)) examsArray.put(exam.json());
            backup.put("exams", examsArray);
            JSONArray eventsArray = new JSONArray();
            for (ManualEvent event : ManualEventStore.load(store)) eventsArray.put(event.json());
            backup.put("events", eventsArray);
            JSONArray checklistsArray = new JSONArray();
            for (Checklist checklist : ChecklistStore.load(store)) checklistsArray.put(checklist.json());
            backup.put("checklists", checklistsArray);
            JSONObject profile = new JSONObject();
            String savedGpa = store.getString(PORTRAIT_GPA, "");
            if (!savedGpa.isEmpty()) profile.put("gpa", Double.parseDouble(savedGpa));
            backup.put("profile", profile);
            JSONObject settings = new JSONObject();
            JSONArray semestersArray = new JSONArray();
            for (ScheduleModels.Semester semester : semesters) semestersArray.put(semester.json());
            settings.put("semesters", semestersArray);
            settings.put("themeColor", themeColor);
            settings.put("darkMode", darkMode);
            backup.put("settings", settings);
            pendingExportJson = backup.toString(2);
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, "soaring-schedule-" + LocalDate.now() + ".json");
            startActivityForResult(intent, REQUEST_EXPORT_JSON);
        } catch (Exception e) {
            showToast("导出失败");
        }
    }

    private void writeExportJson(Uri uri) {
        try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
            if (stream == null) throw new IllegalStateException();
            stream.write(pendingExportJson.getBytes(StandardCharsets.UTF_8));
            stream.flush();
            showToast("导出成功");
        } catch (Exception e) {
            showToast("导出失败");
        }
    }

    private void requestImportBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        startActivityForResult(intent, REQUEST_IMPORT_JSON);
    }

    private void importBackupJson(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) builder.append(line).append('\n');
            campusShell.dispatch("import", builder.toString());
        } catch (Exception e) {
            showToast("导入失败", true);
        }
    }

    /**
     * 解析扫码得到的内容并导入。约定内容为 {@code aoxiang-schedule:v1:<base64(gzip(备份JSON))>}，
     * 同时兼容未经压缩的备份 JSON 明文，便于外部工具生成。
     */
    private void applyBackupText(String raw) {
        String text = raw == null ? "" : raw.trim();
        try {
            if (text.startsWith("aoxiang-schedule:")) {
                String payload = text.substring(text.indexOf(':') + 1);
                if (payload.startsWith("v1:")) payload = payload.substring(3);
                byte[] jsonBytes = inflateGzip(Base64.decode(payload, Base64.NO_WRAP));
                if (jsonBytes == null) throw new IllegalStateException();
                text = new String(jsonBytes, StandardCharsets.UTF_8);
            }
            applyBackupJson(new JSONObject(text));
        } catch (Exception e) {
            showToast("无法识别的课表二维码", true);
        }
    }

    private byte[] inflateGzip(byte[] compressed) {
        try (java.util.zip.GZIPInputStream input = new java.util.zip.GZIPInputStream(
                new java.io.ByteArrayInputStream(compressed));
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return output.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private void applyBackupJson(JSONObject parsed) {
        try {
            JSONArray courseArray = parsed.optJSONArray("courses");
            JSONObject settings = parsed.optJSONObject("settings");
            if (courseArray == null || settings == null) throw new IllegalStateException();

            List<ScheduleModels.Course> importedCourses = new ArrayList<>();
            for (int i = 0; i < courseArray.length(); i++) {
                JSONObject item = courseArray.optJSONObject(i);
                if (item != null) {
                    ScheduleModels.Course course = ScheduleModels.Course.from(item);
                    course.timeSlots = ScheduleImport.mergeContinuousSlots(course.timeSlots);
                    importedCourses.add(course);
                }
            }
            List<ScheduleModels.Semester> importedSemesters = new ArrayList<>();
            JSONArray semesterArray = settings.optJSONArray("semesters");
            if (semesterArray != null) {
                for (int i = 0; i < semesterArray.length(); i++) {
                    JSONObject item = semesterArray.optJSONObject(i);
                    if (item != null) importedSemesters.add(ScheduleModels.Semester.from(item));
                }
            }
            courses = importedCourses;
            semesters = importedSemesters;
            normalizeSemesterSectionTimes();
            themeColor = settings.optString("themeColor", ScheduleModels.DEFAULT_THEME_COLOR);
            darkMode = settings.optBoolean("darkMode", false);
            ensureSelectedSemester();
            saveScheduleState();
            applyWindowTheme();
            showTab(TAB_SETTINGS, true);
            showToast("导入成功");
        } catch (Exception e) {
            showToast("导入失败", true);
        }
    }

    private void saveScheduleState() {
        ensureSelectedSemester();
        ScheduleStorage.saveSemesters(store, semesters);
        ScheduleStorage.saveCourses(store, courses);
        ScheduleStorage.saveSelectedSemester(store, selectedSemesterId);
        ScheduleStorage.saveTheme(store, themeColor, darkMode);
        ScheduleWidgetUpdater.updateAll(this);
    }

    private boolean normalizeSemesterSectionTimes() {
        boolean changed = false;
        for (ScheduleModels.Semester semester : semesters) {
            List<ScheduleModels.SectionTime> expected = ScheduleModels.buildDefaultSectionTimes(semester.sectionCount);
            if (semester.sectionTimes == null || semester.sectionTimes.isEmpty()) {
                semester.sectionTimes = expected;
                changed = true;
            }
        }
        return changed;
    }

    private boolean normalizeSemesterStartDates() {
        boolean changed = false;
        for (ScheduleModels.Semester semester : semesters) {
            String start = normalizeSemesterStartDate(semester.startDate);
            String end = semester.endDate;
            try {
                if (!start.equals(semester.startDate)) throw new IllegalArgumentException();
                if (LocalDate.parse(end).isBefore(LocalDate.parse(start))) throw new IllegalArgumentException();
            } catch (Exception ignored) {
                end = LocalDate.parse(start)
                        .plusWeeks(Math.max(1, semester.weekCount)).minusDays(1).toString();
            }
            int weekCount = ScheduleUtils.weekCountForRange(LocalDate.parse(start), LocalDate.parse(end));
            if (!start.equals(semester.startDate) || !end.equals(semester.endDate)
                    || weekCount != semester.weekCount) {
                semester.startDate = start;
                semester.endDate = end;
                semester.weekCount = weekCount;
                changed = true;
            }
        }
        return changed;
    }

    private String normalizeSemesterStartDate(String value) {
        try {
            return ScheduleUtils.mondayOnOrBefore(LocalDate.parse(value)).toString();
        } catch (Exception ignored) {
            return ScheduleUtils.mondayOnOrBefore(LocalDate.now()).toString();
        }
    }

    private boolean sameSectionTimes(List<ScheduleModels.SectionTime> first, List<ScheduleModels.SectionTime> second) {
        if (first == null || first.size() != second.size()) return false;
        for (int i = 0; i < first.size(); i++) {
            ScheduleModels.SectionTime left = first.get(i);
            ScheduleModels.SectionTime right = second.get(i);
            if (!left.start.equals(right.start) || !left.end.equals(right.end)) return false;
        }
        return true;
    }

    private void saveTheme() {
        ScheduleStorage.saveTheme(store, themeColor, darkMode);
        ScheduleWidgetUpdater.updateAll(this);
    }

    private void saveSemester(ScheduleModels.Semester semester, boolean isEdit) {
        semester.startDate = normalizeSemesterStartDate(semester.startDate);
        semester.endDate = LocalDate.parse(semester.startDate)
                .plusWeeks(Math.max(1, semester.weekCount)).minusDays(1).toString();
        if (isEdit) {
            for (int i = 0; i < semesters.size(); i++) {
                if (semesters.get(i).id.equals(semester.id)) {
                    adjustCoursesForSemester(semester.id, semester.weekCount, semester.sectionCount);
                    semesters.set(i, semester);
                    break;
                }
            }
        } else {
            semesters.add(semester);
        }
        selectedSemesterId = semester.id;
        saveScheduleState();
    }

    private void saveCourse(ScheduleModels.Course course, boolean isEdit) {
        if (isEdit) {
            for (int i = 0; i < courses.size(); i++) {
                if (courses.get(i).id.equals(course.id)) {
                    courses.set(i, course);
                    saveScheduleState();
                    return;
                }
            }
        }
        courses.add(course);
        saveScheduleState();
    }

    private void signOut() {
        resetLongSessionAttempt();
        dismissLoginDialog();
        pendingSmsCode = "";
        cancelInitialSync();
        cancelScheduledUpdates();
        cancelAutomation();
        stopBackgroundService();
        grades = new ArrayList<>();
        semesters = new ArrayList<>();
        courses = new ArrayList<>();
        selectedSemesterId = "";
        electricityBalance = Double.NaN;
        portraitGpa = Double.NaN;
        busSnapshot = new BusModels.Snapshot();
        scheduleWeekOffset = 0;
        scheduleMonthAnchor = LocalDate.now();
        Arrays.fill(tabScrollPositions, 0);
        AxxtSession.clearToken(this, store);
        NetworkFeeSession.clear(store);
        store.edit()
                .remove("login_credentials")
                .remove("credentials_verified")
                .remove("web_session_verified")
                .remove(StudentProfile.KEY)
                .remove("grades")
                .remove(GradeNotificationGate.PREF_KEY)
                .remove(PORTRAIT_GPA)
                .remove(CREDENTIAL_FAILURE_COUNT)
                .remove(INTERACTIVE_AUTH_REQUIRED)
                .remove(INTERACTIVE_AUTH_TARGET)
                .remove(ScheduleStorage.KEY_SEMESTERS)
                .remove(ScheduleStorage.KEY_COURSES)
                .remove(ScheduleStorage.KEY_SELECTED_SEMESTER)
                .remove(ExamStorage.KEY_EXAMS)
                .remove(GradeRankStorage.KEY_RANKS)
                .remove("electricity_balance")
                .remove("electricity_balance_source")
                .remove("electricity_alert_active")
                .remove("net_fee_balance")
                .remove("net_fee_updated")
                .remove(NetworkFeeSync.KEY_READY)
                .remove("auto_last_" + NetworkFeeSync.TARGET)
                .remove("auto_last_grades")
                .remove("auto_last_schedule")
                .remove("auto_last_electricity")
                .remove("auto_last_bus")
                .remove("last_success_grades")
                .remove("last_success_schedule")
                .remove("last_success_electricity")
                .remove("last_success_bus")
                .remove("last_success_" + NetworkFeeSync.TARGET)
                .remove(BusStorage.KEY_SNAPSHOT)
                .remove(BusStorage.KEY_STATUSES)
                .remove(BusStorage.KEY_REMINDED)
                .remove(BusStorage.KEY_LAST_SYNC)
                .remove(BusStorage.KEY_NO)
                .apply();
        NotificationManager notifications = getSystemService(NotificationManager.class);
        if (notifications != null) notifications.cancelAll();
        CookieManager cookies = CookieManager.getInstance();
        cookies.removeAllCookies(null);
        cookies.flush();
        // CookieManager does not clear WebView localStorage. The bus site keeps
        // its identity in localStorage.NO, so remove that origin on logout to
        // prevent the next account from querying with the previous user's NO.
        WebStorage.getInstance().deleteOrigin("https://hq-bus.nwpu.edu.cn");
        WebStorage.getInstance().deleteOrigin("https://zizhu.nwpu.edu.cn:8900");
        ScheduleWidgetUpdater.updateAll(this);
        settingsPanel = "account";
        tabScrollPositions[TAB_SETTINGS] = 0;
        showTab(TAB_SETTINGS);
        showToast("已退出登录并清除成绩、课表、电费和校车数据");
    }

    private void requestLongSession() {
        if (axxtLoginRunning || loginPromptVisible) return;
        if (automationWeb != null && !(automaticRun && isCollectionTarget(automationTarget))) {
            showToast("正在同步，请稍后重试");
            return;
        }
        if (!hasCredentials()) {
            beginInteractiveLogin("session", false);
            return;
        }
        if (initialSyncInProgress || automaticRun) {
            if (initialSyncInProgress && automaticRun && isCollectionTarget(automationTarget)) {
                initialSyncTargets.add(0, automationTarget);
            }
            cancelAutomation();
        }
        cancelScheduledUpdates();
        stopBackgroundService();
        axxtLoginRunning = true;
        if (campusShell != null) campusShell.setLongSessionBusy(true);
        String[] credentials = readCredentials();
        if (credentials[0].isEmpty() || credentials[1].isEmpty()) {
            showCredentialsDialog(false, true);
            return;
        }
        beginAxxtSessionLogin(credentials);
    }

    private void beginAxxtSessionLogin(String[] credentials) {
        runLongSessionStep(credentials, null, "", null);
    }

    private void runLongSessionStep(String[] credentials, AxxtSession.LoginStart challenge,
                                    String code, SmsPrompt prompt) {
        if (!axxtLoginRunning || axxtLoginTask != null) return;
        axxtLoginTask = new Thread(() -> {
            Thread request = Thread.currentThread();
            AxxtSession.LoginResult result = challenge == null
                    ? AxxtSession.startPasswordLogin(credentials[0], credentials[1])
                    : AxxtSession.finishPasswordLogin(credentials[0], credentials[1], challenge, code);
            runOnUiThread(() -> {
                if (request != axxtLoginTask || isFinishing() || isDestroyed()) return;
                axxtLoginTask = null;
                if (result.needsMfa()) {
                    if (prompt != null) {
                        prompt.retry(result.error);
                    } else {
                        SmsPrompt sms = new SmsPrompt();
                        sms.show(result.pending.phoneHint,
                                value -> runLongSessionStep(credentials, result.pending, value, sms),
                                this::finishLongSessionAttempt);
                    }
                    return;
                }
                String message;
                if (result.success()) {
                    try {
                        AxxtSession.saveToken(this, store, result.token);
                        message = "长期会话已建立";
                    } catch (Exception error) {
                        message = "长期会话保存失败，请重试";
                    }
                } else {
                    message = result.error.isEmpty() ? "长期会话验证失败" : result.error;
                }
                finishLongSessionAttempt();
                showToast(message, true);
            });
        }, "AoxiangAxxtLogin");
        axxtLoginTask.start();
    }

    private void resetLongSessionAttempt() {
        if (axxtLoginTask != null) axxtLoginTask.interrupt();
        axxtLoginTask = null;
        axxtLoginRunning = false;
        if (campusShell != null) campusShell.setLongSessionBusy(false);
    }

    private void finishLongSessionAttempt() {
        if (!axxtLoginRunning) return;
        resetLongSessionAttempt();
        dismissLoginDialog();
        refreshAccountPageIfVisible();
        if (initialSyncInProgress && activityVisible) {
            openNextInitialSyncTarget();
            return;
        }
        if (activityVisible) scheduleAllAutomaticUpdates(30_000L);
        syncBackgroundService();
    }

    private void switchAccount() {
        signOut();
        CookieManager cookies = CookieManager.getInstance();
        cookies.removeAllCookies(ignored -> {
            cookies.flush();
            if (root != null && !isFinishing() && !isDestroyed()) {
                root.post(() -> beginInteractiveLogin("validate", false));
            }
        });
    }

    private SecretKey credentialKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias(CREDENTIAL_KEY)) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(CREDENTIAL_KEY, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build());
            generator.generateKey();
        }
        return ((KeyStore.SecretKeyEntry) store.getEntry(CREDENTIAL_KEY, null)).getSecretKey();
    }

    private boolean saveCredentials(String username, String password) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, credentialKey());
            String payload = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":" +
                    Base64.encodeToString(cipher.doFinal((username + "\n" + password).getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
            boolean saved = store.edit()
                    .putString("login_credentials", payload)
                    .putBoolean("credentials_verified", false)
                    .remove(INTERACTIVE_AUTH_REQUIRED)
                    .remove(INTERACTIVE_AUTH_TARGET)
                    .commit();
            if (!saved) {
                showToast("无法安全保存账号，请重试", true);
            }
            return saved;
        } catch (Exception error) {
            showToast("无法安全保存账号，请重试", true);
            return false;
        }
    }

    private String[] readCredentials() {
        try {
            String value = store.getString("login_credentials", "");
            if (value == null || value.isEmpty()) return new String[]{"", ""};
            String[] parts = value.split(":", 2);
            if (parts.length != 2) return new String[]{"", ""};
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, credentialKey(), new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            String[] account = new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8).split("\n", 2);
            return account.length == 2 ? account : new String[]{"", ""};
        } catch (Exception ignored) {
            return new String[]{"", ""};
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel service = new NotificationChannel(SERVICE_CHANNEL, "后台同步", NotificationManager.IMPORTANCE_LOW);
            service.setDescription("数据更新期间显示同步状态");
            service.setShowBadge(false);
            getSystemService(NotificationManager.class).createNotificationChannel(service);
            NotificationChannel channel = new NotificationChannel(GRADE_CHANNEL, "成绩更新", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("检测到成绩变化时通知");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
            NotificationChannel schedule = new NotificationChannel(SCHEDULE_CHANNEL, "课表更新", NotificationManager.IMPORTANCE_HIGH);
            schedule.setDescription("检测到课表变化时通知");
            getSystemService(NotificationManager.class).createNotificationChannel(schedule);
            NotificationChannel electricity = new NotificationChannel(ELECTRICITY_CHANNEL, "电费提醒", NotificationManager.IMPORTANCE_HIGH);
            electricity.setDescription("剩余电费低于设定余量时通知");
            getSystemService(NotificationManager.class).createNotificationChannel(electricity);
            NotificationChannel authentication = new NotificationChannel(AUTHENTICATION_CHANNEL, "登录验证", NotificationManager.IMPORTANCE_HIGH);
            authentication.setDescription("登录密码或验证码需要重新验证时通知");
            getSystemService(NotificationManager.class).createNotificationChannel(authentication);
            BusNotifications.ensureChannel(this);
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        } else {
            refreshAutomaticUpdatePanelIfVisible();
        }
    }

    private boolean hasNotificationPermission() {
        return Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasEnabledAutomaticUpdates() {
        return autoGradeEnabled || autoScheduleEnabled || autoElectricityEnabled || autoBusEnabled;
    }

    private boolean hasCoreBackgroundPermissions() {
        return hasNotificationPermission()
                && BackgroundPermissionUtils.canScheduleExactAlarms(this)
                && BackgroundPermissionUtils.isIgnoringBatteryOptimizations(this);
    }

    private void scheduleBackgroundPermissionPrompt(long delayMillis) {
        if (root == null || backgroundPermissionPromptPending) return;
        backgroundPermissionPromptPending = true;
        root.postDelayed(() -> {
            backgroundPermissionPromptPending = false;
            promptBackgroundPermissionsIfNeeded();
        }, delayMillis);
    }

    private void promptBackgroundPermissionsIfNeeded() {
        boolean backgroundPowerPending =
                BackgroundPermissionUtils.hasDedicatedBackgroundPowerSettings(this)
                        && !store.getBoolean(BACKGROUND_POWER_SETTINGS_REQUESTED, false);
        if (silentBoot || isFinishing() || isDestroyed() || !hasCredentials()
                || !hasEnabledAutomaticUpdates()
                || (store.getBoolean(BACKGROUND_PERMISSION_PROMPT_SHOWN, false)
                        && !backgroundPowerPending)) return;
        if (hasCoreBackgroundPermissions()
                && store.getBoolean(AUTOSTART_SETTINGS_REQUESTED, false)
                && !backgroundPowerPending) {
            store.edit().putBoolean(BACKGROUND_PERMISSION_PROMPT_SHOWN, true).apply();
            return;
        }
        if (axxtLoginRunning || loginPromptVisible || automationWeb != null
                || (informationDialog != null && informationDialog.isShowing())
                || (campusShell != null && campusShell.isDecisionDialogShowing())) {
            scheduleBackgroundPermissionPrompt(600L);
            return;
        }
        showDecisionDialog("后台更新", "允许后台自动更新", "需要完成系统授权",
                "翱翔助手会申请通知、定时唤醒和忽略电池优化，并打开系统的自启动、后台启动及后台耗电设置。完成后，关闭应用界面也能继续按设定时间检查数据。",
                "稍后", () -> store.edit()
                        .putBoolean(BACKGROUND_PERMISSION_PROMPT_SHOWN, true)
                        .putBoolean(BACKGROUND_POWER_SETTINGS_REQUESTED, true)
                        .apply(),
                "开始授权", this::startBackgroundPermissionFlow, dp(420));
    }

    private void startBackgroundPermissionFlow() {
        store.edit()
                .putBoolean(BACKGROUND_PERMISSION_PROMPT_SHOWN, true)
                .putInt(BACKGROUND_PERMISSION_FLOW_STEP, 1)
                .apply();
        continueBackgroundPermissionFlow();
    }

    private void continueBackgroundPermissionFlow() {
        if (root == null || isFinishing() || isDestroyed()) return;
        if (axxtLoginRunning || loginPromptVisible || automationWeb != null
                || informationDialog != null && informationDialog.isShowing()) {
            root.postDelayed(this::continueBackgroundPermissionFlow, 500L);
            return;
        }
        while (true) {
            int step = store.getInt(BACKGROUND_PERMISSION_FLOW_STEP, 0);
            if (step <= 0) {
                refreshAutomaticUpdatePanelIfVisible();
                syncBackgroundService();
                return;
            }
            if (step == 1) {
                store.edit().putInt(BACKGROUND_PERMISSION_FLOW_STEP, 2).apply();
                if (!hasNotificationPermission()) {
                    requestNotificationPermission();
                    return;
                }
                continue;
            }
            if (step == 2) {
                store.edit().putInt(BACKGROUND_PERMISSION_FLOW_STEP, 3).apply();
                if (!BackgroundPermissionUtils.canScheduleExactAlarms(this)) {
                    requestExactAlarmPermission();
                    if (backgroundPermissionActivityPending) return;
                }
                continue;
            }
            if (step == 3) {
                store.edit().putInt(BACKGROUND_PERMISSION_FLOW_STEP, 4).apply();
                if (!BackgroundPermissionUtils.isIgnoringBatteryOptimizations(this)) {
                    requestBatteryOptimizationPermission();
                    if (backgroundPermissionActivityPending) return;
                }
                continue;
            }
            if (step == 4) {
                store.edit().putInt(BACKGROUND_PERMISSION_FLOW_STEP, 5).apply();
                if (!store.getBoolean(AUTOSTART_SETTINGS_REQUESTED, false)) {
                    requestAutostartSettings();
                    return;
                }
                continue;
            }
            store.edit().putInt(BACKGROUND_PERMISSION_FLOW_STEP, 0).apply();
            if (BackgroundPermissionUtils.hasDedicatedBackgroundPowerSettings(this)
                    && !store.getBoolean(BACKGROUND_POWER_SETTINGS_REQUESTED, false)) {
                requestBackgroundPowerSettings();
                return;
            }
            continue;
        }
    }

    private void requestExactAlarmPermission() {
        if (BackgroundPermissionUtils.canScheduleExactAlarms(this)) {
            refreshAutomaticUpdatePanelIfVisible();
            return;
        }
        startBackgroundPermissionActivity(BackgroundPermissionUtils.exactAlarmPermissionIntent(this),
                REQUEST_EXACT_ALARM);
    }

    private void requestBatteryOptimizationPermission() {
        if (BackgroundPermissionUtils.isIgnoringBatteryOptimizations(this)) {
            refreshAutomaticUpdatePanelIfVisible();
            return;
        }
        startBackgroundPermissionActivity(BackgroundPermissionUtils.batteryOptimizationPermissionIntent(this),
                REQUEST_BATTERY_OPTIMIZATION);
    }

    private void requestAutostartSettings() {
        Intent intent = BackgroundPermissionUtils.autostartSettingsIntent(this);
        if (startBackgroundPermissionActivity(intent, REQUEST_AUTOSTART_SETTINGS)) {
            store.edit().putBoolean(AUTOSTART_SETTINGS_REQUESTED, true).apply();
            showToast(BackgroundPermissionUtils.hasDedicatedAutostartSettings(this)
                    ? "请允许翱翔助手自启动和后台启动" : "请允许后台运行并取消电池限制", true);
        }
    }

    private void requestBackgroundPowerSettings() {
        Intent intent = BackgroundPermissionUtils.backgroundPowerSettingsIntent(this);
        if (startBackgroundPermissionActivity(intent, REQUEST_BACKGROUND_POWER_SETTINGS)) {
            store.edit().putBoolean(BACKGROUND_POWER_SETTINGS_REQUESTED, true).apply();
            showToast(BackgroundPermissionUtils.hasDedicatedBackgroundPowerSettings(this)
                    ? "请选择翱翔助手，并设为允许后台耗电"
                    : "请允许后台运行并取消电池限制", true);
        }
    }

    private boolean startBackgroundPermissionActivity(Intent intent, int requestCode) {
        try {
            backgroundPermissionActivityPending = true;
            startActivityForResult(intent, requestCode);
            return true;
        } catch (Exception ignored) {
            backgroundPermissionActivityPending = false;
            try {
                startActivityForResult(BackgroundPermissionUtils.applicationDetailsIntent(this), requestCode);
                backgroundPermissionActivityPending = true;
                return true;
            } catch (Exception unavailable) {
                showToast("无法打开系统权限设置", true);
                return false;
            }
        }
    }

    private void refreshAutomaticUpdatePanelIfVisible() {
        if (currentTab == TAB_SETTINGS && "updates".equals(settingsPanel)) {
            updateBackgroundPermissionStatusViews();
        }
    }

    private void updateBackgroundPermissionStatusViews() {
        if (notificationPermissionStatusView != null) {
            notificationPermissionStatusView.setText(hasNotificationPermission()
                    ? "已授权" : "未授权，后台结果可能无法提醒");
        }
        if (exactAlarmPermissionStatusView != null) {
            exactAlarmPermissionStatusView.setText(BackgroundPermissionUtils.canScheduleExactAlarms(this)
                    ? "已授权" : "未授权，将使用延迟唤醒");
        }
        if (batteryPermissionStatusView != null) {
            batteryPermissionStatusView.setText(BackgroundPermissionUtils.isIgnoringBatteryOptimizations(this)
                    ? "已允许" : "受电池优化限制");
        }
        if (autostartPermissionStatusView != null) {
            autostartPermissionStatusView.setText("无法检测，请自行确认");
        }
    }

    private void showAutomaticUpdateNotification(String status) {
        if (!automaticRun || !isCollectionTarget(automationTarget)) return;
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 4, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        android.app.Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, SERVICE_CHANNEL)
                : new android.app.Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("翱翔助手")
                .setContentText(status)
                .setCategory(android.app.Notification.CATEGORY_SERVICE)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setContentIntent(pending);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(AUTO_UPDATE_NOTIFICATION_ID, builder.build());
            automaticUpdateNotificationShown = true;
        }
    }

    private void cancelAutomaticUpdateNotification() {
        if (!automaticUpdateNotificationShown) return;
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.cancel(AUTO_UPDATE_NOTIFICATION_ID);
        automaticUpdateNotificationShown = false;
    }

    private void sendGradeNotification(List<String> changedCourses) {
        Intent intent = new Intent(this, MainActivity.class).putExtra(EXTRA_START_TAB, TAB_GRADES);
        PendingIntent pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        android.app.Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, GRADE_CHANNEL)
                : new android.app.Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("成绩有更新")
                .setContentText(UpdateDiff.notificationText(changedCourses, true))
                .setAutoCancel(true)
                .setContentIntent(pending);
        getSystemService(NotificationManager.class).notify(1001, builder.build());
    }

    private void sendScheduleNotification(List<String> changedCourses) {
        Intent intent = new Intent(this, MainActivity.class).putExtra(EXTRA_START_TAB, TAB_SCHEDULE);
        PendingIntent pending = PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        android.app.Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, SCHEDULE_CHANNEL)
                : new android.app.Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("课表有更新")
                .setContentText(UpdateDiff.notificationText(changedCourses, false))
                .setAutoCancel(true)
                .setContentIntent(pending);
        getSystemService(NotificationManager.class).notify(1003, builder.build());
    }

    /**
     * SSO 提示账号锁定后，停掉所有自动更新。
     * 手动页面还能用，但清掉“已验证”标记，下次登录重新走认证。
     */
    private void pauseAutomaticUpdatesForAccountLock() {
        autoGradeEnabled = false;
        autoScheduleEnabled = false;
        autoElectricityEnabled = false;
        autoBusEnabled = false;
        store.edit()
                .putBoolean("auto_grade_enabled", false)
                .putBoolean("auto_schedule_enabled", false)
                .putBoolean("auto_electricity_enabled", false)
                .putBoolean("auto_bus_enabled", false)
                .putBoolean("credentials_verified", false)
                .apply();
        cancelScheduledUpdates();
        syncBackgroundService();
        sendAuthenticationNotification("账号已被锁定，自动更新已暂停");
    }

    /** 在前台时提示用户账号已被锁定。 */
    private void showAccountLockedDialog() {
        if (!activityVisible || isFinishing()) return;
        campusShell.showDecisionDialog(
                "账号已被锁定",
                "自动更新已暂停",
                "学校统一认证提示账号锁定。为避免继续触发锁定，成绩、课表、电费和校车自动更新已暂停。\n\n"
                        + "请先停止本应用，等待至少 6 分钟，再用学校官方 App 登录一次；不要连续重试。"
                        + "如果仍然锁定，请通过翱翔门户找回密码或联系学校信息化中心。",
                "", null, "知道了", null, 0
        );
    }

    private void sendAuthenticationNotification(String message) {
        requestNotificationPermission();
        Intent intent = new Intent(this, MainActivity.class).putExtra(EXTRA_START_TAB, TAB_SETTINGS);
        PendingIntent pending = PendingIntent.getActivity(this, 6, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        android.app.Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, AUTHENTICATION_CHANNEL)
                : new android.app.Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("登录验证失败")
                .setContentText(message)
                .setAutoCancel(true)
                .setContentIntent(pending);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(1006, builder.build());
    }

    private void applyWindowTheme() {
        int bg = backgroundColor();
        if (root != null) root.setBackgroundColor(bg);
    }

    private int blendRgb(int base, int tint, float ratio) {
        int r = Math.round(Color.red(base) * (1f - ratio) + Color.red(tint) * ratio);
        int g = Math.round(Color.green(base) * (1f - ratio) + Color.green(tint) * ratio);
        int b = Math.round(Color.blue(base) * (1f - ratio) + Color.blue(tint) * ratio);
        return Color.rgb(r, g, b);
    }

    private int backgroundColor() {
        return darkMode
                ? blendRgb(Color.rgb(17, 19, 24), primaryColor(), 0.04f)
                : blendRgb(Color.rgb(248, 250, 253), primaryColor(), 0.03f);
    }

    private int navigationBarSurfaceColor() {
        return darkMode
                ? blendRgb(Color.rgb(30, 34, 42), primaryColor(), 0.08f)
                : blendRgb(Color.rgb(238, 242, 248), primaryColor(), 0.06f);
    }

    private int surfaceColor() {
        return darkMode ? Color.rgb(24, 34, 44) : Color.rgb(232, 240, 246);
    }

    private int panelColor() {
        // Keep panels slightly separated from the page so the native layout
        // has a glass-like hierarchy without requiring a device blur API.
        return darkMode ? Color.rgb(27, 38, 49) : Color.rgb(252, 254, 255);
    }

    private int textColor() {
        return darkMode ? Color.rgb(245, 248, 252) : Color.rgb(25, 50, 77);
    }

    private int mutedColor() {
        return darkMode ? Color.rgb(156, 176, 199) : Color.rgb(94, 113, 133);
    }

    private int lineColor() {
        return darkMode ? Color.rgb(53, 62, 74) : Color.rgb(220, 227, 235);
    }

    private int primaryColor() {
        try {
            return Color.parseColor(themeColor);
        } catch (Exception ignored) {
            return Color.rgb(47, 128, 237);
        }
    }

    private int electricityAccentColor() {
        return darkMode ? Color.rgb(91, 192, 145) : Color.rgb(39, 124, 90);
    }

    private int busAccentColor() {
        return darkMode ? Color.rgb(120, 170, 240) : Color.rgb(43, 96, 170);
    }

    private int colorWithAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)),
                Color.red(color), Color.green(color), Color.blue(color));
    }

    /** Use a soft course tint while keeping course-block text consistently white. */
    private int scheduleCourseFill(String value) {
        int base = parseColorSafe(value, primaryColor());
        return colorWithAlpha(base, 128);
    }

    private int scheduleCourseTextColor() {
        return Color.rgb(255, 255, 255);
    }

    private TextView scheduleCourseLabel(String value, float size) {
        TextView view = label(value, size, scheduleCourseTextColor());
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private ScrollView page() {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setBackgroundColor(backgroundColor());
        s.setSaveEnabled(false);
        currentPage = s;
        return s;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(14), dp(16), dp(24));
        return l;
    }

    private TextView label(String text, float size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private TextView title(String text) {
        TextView t = label(text, 24, textColor());
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(5), 0, dp(2));
        return t;
    }

    private TextView section(String text) {
        TextView t = label(text, 14, textColor());
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(18), 0, dp(8));
        return t;
    }

    private LinearLayout pageHeader(String heading, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, dp(12));
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(title(heading));
        if (subtitle != null && !subtitle.isEmpty()) text.addView(label(subtitle, 12, mutedColor()));
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private LinearLayout settingsPanelHeader(String heading, String subtitle) {
        LinearLayout row = pageHeader(heading, subtitle);
        ImageView back = iconButton(R.drawable.ic_arrow_back, "返回设置");
        back.setOnClickListener(v -> {
            settingsPanel = "";
            if (currentPage != null) currentPage.scrollTo(0, 0);
            tabScrollPositions[TAB_SETTINGS] = 0;
            showTab(TAB_SETTINGS);
        });
        row.addView(back, 0, new LinearLayout.LayoutParams(dp(40), dp(40)));
        ((LinearLayout.LayoutParams) back.getLayoutParams()).setMarginEnd(dp(10));
        return row;
    }

    private void addSettingNavigation(LinearLayout parent, String heading, String summary,
                                      String panel, boolean divider) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        ImageView leading = new ImageView(this);
        leading.setImageResource(settingsPanelIcon(panel));
        leading.setColorFilter(primaryColor());
        leading.setPadding(dp(9), dp(9), dp(9), dp(9));
        leading.setBackground(bg(primaryColorWithAlpha(22), 7));
        leading.setContentDescription(null);
        row.addView(leading, new LinearLayout.LayoutParams(dp(36), dp(36)));
        addHorizontalGap(row, 11);
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(heading, 14, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.addView(title);
        if (summary != null && !summary.isEmpty()) text.addView(label(summary, 11, mutedColor()));
        row.addView(text, new LinearLayout.LayoutParams(0, dp(54), 1));
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_chevron_right);
        arrow.setColorFilter(mutedColor());
        arrow.setContentDescription("打开" + heading);
        arrow.setPadding(dp(7), dp(7), dp(7), dp(7));
        row.addView(arrow, new LinearLayout.LayoutParams(dp(32), dp(32)));
        row.setOnClickListener(v -> {
            settingsPanel = panel;
            if (currentPage != null) currentPage.scrollTo(0, 0);
            tabScrollPositions[TAB_SETTINGS] = 0;
            showTab(TAB_SETTINGS);
        });
        parent.addView(row);
        if (divider) parent.addView(settingDivider());
    }

    private void addActionNavigation(LinearLayout parent, String heading, String summary,
                                     int icon, Runnable action, boolean divider) {
        LinearLayout row = navigationRow(heading, summary, icon);
        row.setOnClickListener(v -> action.run());
        parent.addView(row);
        if (divider) parent.addView(settingDivider());
    }

    private LinearLayout navigationRow(String heading, String summary, int icon) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        ImageView leading = new ImageView(this);
        leading.setImageResource(icon);
        leading.setColorFilter(primaryColor());
        leading.setPadding(dp(9), dp(9), dp(9), dp(9));
        leading.setBackground(bg(primaryColorWithAlpha(22), 7));
        row.addView(leading, new LinearLayout.LayoutParams(dp(36), dp(36)));
        addHorizontalGap(row, 11);
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(heading, 14, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.addView(title);
        if (summary != null && !summary.isEmpty()) {
            TextView note = label(summary, 11, mutedColor());
            note.setMaxLines(2);
            note.setEllipsize(TextUtils.TruncateAt.END);
            text.addView(note);
        }
        row.addView(text, new LinearLayout.LayoutParams(0, dp(58), 1));
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_chevron_right);
        arrow.setColorFilter(mutedColor());
        arrow.setPadding(dp(7), dp(7), dp(7), dp(7));
        row.addView(arrow, new LinearLayout.LayoutParams(dp(32), dp(32)));
        return row;
    }

    private String automaticUpdateSummary() {
        int enabled = (autoGradeEnabled ? 1 : 0) + (autoScheduleEnabled ? 1 : 0)
                + (autoElectricityEnabled ? 1 : 0) + (autoBusEnabled ? 1 : 0);
        if (enabled == 0) return "全部关闭";
        String summary = "已开启 " + enabled + " 项";
        return hasCoreBackgroundPermissions() ? summary : summary + " · 权限待完善";
    }

    private String manualUpdateSummary() {
        int visible = (showElectricityCollectionWeb ? 1 : 0) + (showGradeCollectionWeb ? 1 : 0)
                + (showScheduleCollectionWeb ? 1 : 0) + (showBusCollectionWeb ? 1 : 0);
        return visible == 0 ? "网页全部隐藏" : "显示 " + visible + " 项网页";
    }

    private boolean showCollectionWeb(String target) {
        if ("electricity".equals(target)) return showElectricityCollectionWeb;
        if ("grades".equals(target)) return showGradeCollectionWeb;
        if ("schedule".equals(target)) return showScheduleCollectionWeb;
        if ("bus".equals(target)) return showBusCollectionWeb;
        return false;
    }

    private String notificationSummary() {
        if (gradeUpdateNotificationEnabled && scheduleUpdateNotificationEnabled) return "成绩与课表变化";
        if (gradeUpdateNotificationEnabled) return "仅成绩变化";
        if (scheduleUpdateNotificationEnabled) return "仅课表变化";
        return "已关闭";
    }

    private String appVersion() {
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            long versionCode = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            return info.versionName + " (" + versionCode + ")";
        } catch (Exception ignored) {
            return "1.9.1 (12)";
        }
    }

    private String appVersionName() {
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "0" : info.versionName;
        } catch (Exception ignored) {
            return "0";
        }
    }

    private void showUserGroupPrompt() {
        if (silentBoot || isFinishing() || store.getBoolean("user_group_prompt_disabled", false)) return;
        if (loginPromptVisible || automationWeb != null || informationDialog != null && informationDialog.isShowing()) {
            return;
        }
        showDecisionDialog("交流与反馈", "加入翱翔助手用户群",
                "用户群号 " + USER_GROUP_NUMBER,
                "使用问题、同步异常和功能建议都可以在群内反馈。",
                "不再提示", () -> store.edit().putBoolean("user_group_prompt_disabled", true).apply(),
                "知道了", () -> {}, dp(350));
    }

    private void showDonationPrompt() {
        if (silentBoot || isFinishing() || store.getBoolean(DONATION_PROMPT_SHOWN, false)) return;
        if (loginPromptVisible || automationWeb != null || informationDialog != null && informationDialog.isShowing()) {
            return;
        }
        store.edit().putBoolean(DONATION_PROMPT_SHOWN, true).apply();
        showDecisionDialog("支持开发", "请翱翔助手喝杯咖啡",
                "完全自愿，不影响任何功能",
                "如果翱翔助手给你的学习生活带来了便利，欢迎通过赞赏码支持后续维护。赞赏将用于持续开发、维护；不赞赏也可以继续完整使用全部功能。感谢你的使用与反馈。主包真的没钱用GPT开发了🥺🥺",
                "暂不", () -> {}, "知道了", () -> {}, dp(590), R.drawable.support_wechat);
    }

    private void checkForUpdates() {
        checkForUpdates(false);
    }

    private void checkForUpdates(boolean manual) {
        if (isFinishing() || !manual && silentBoot) return;
        if (updateCheckRunning) {
            if (manual) showToast("正在检查更新");
            return;
        }
        updateCheckRunning = true;
        new Thread(() -> {
            ReleaseInfo release = null;
            boolean failed = false;
            try {
                release = loadLatestRelease();
            } catch (Exception ignored) {
                failed = true;
            }
            ReleaseInfo result = release;
            boolean requestFailed = failed;
            runOnUiThread(() -> {
                updateCheckRunning = false;
                if (result == null) {
                    if (manual) showToast(requestFailed
                            ? "检查更新失败，请检查网络后重试"
                            : "暂未读取到 GitCode 发布版本", true);
                    return;
                }
                if (!VersionUtils.isNewer(result.version, appVersionName())) {
                    if (manual) showToast("当前已是最新版本");
                    return;
                }
                if (!manual && result.version.equals(store.getString("update_skipped_version", ""))) return;
                showUpdateDialogWhenReady(result);
            });
        }, "GitCode update check").start();
    }

    private ReleaseInfo loadLatestRelease() throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(GITCODE_LATEST_RELEASE_API).openConnection();
        connection.setConnectTimeout(8_000);
        connection.setReadTimeout(8_000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Referer", "https://gitcode.com/lorcas/aoxiang-assistant");
        connection.setRequestProperty("User-Agent", "AoxiangAssistant/" + appVersionName() + " Android");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) return null;
            StringBuilder raw = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null && raw.length() < 131_072) raw.append(line).append('\n');
            }
            if (raw.toString().trim().isEmpty()) return null;
            JSONObject envelope = new JSONObject(raw.toString());
            JSONObject release = envelope.optJSONObject("data");
            if (release == null) release = envelope;
            if (release.optJSONObject("release") != null) release = release.optJSONObject("release");
            String version = VersionUtils.firstNonBlank(release.optString("tag_name"), release.optString("tagName"),
                    release.optString("version"));
            if (version.isEmpty()) version = VersionUtils.extractVersion(release.optString("name"));
            version = VersionUtils.extractVersion(version);
            if (version.isEmpty()) return null;
            String notes = VersionUtils.firstNonBlank(release.optString("description"), release.optString("body"),
                    release.optString("release_notes"), release.optString("content"));
            if (notes.isEmpty()) notes = "请前往 GitCode 发布页查看本次更新内容。";
            else notes = android.text.Html.fromHtml(notes, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim();
            return new ReleaseInfo(version, notes);
        } finally {
            connection.disconnect();
        }
    }

    private void showUpdateDialogWhenReady(ReleaseInfo release) {
        if (isFinishing() || isDestroyed()) return;
        if (loginPromptVisible || automationWeb != null
                || (informationDialog != null && informationDialog.isShowing())
                || (campusShell != null && campusShell.isDecisionDialogShowing())) {
            root.postDelayed(() -> showUpdateDialogWhenReady(release), 600L);
            return;
        }
        showDecisionDialog("发现新版本", "翱翔助手 v" + release.version,
                "当前版本 " + appVersionName(), release.notes,
                "跳过此版本", () -> store.edit().putString("update_skipped_version", release.version).apply(),
                "更新", () -> startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(VersionUtils.gitCodeApkDownloadUrl(release.version)))), dp(460));
    }

    private void showDecisionDialog(String eyebrowText, String heading, String subtitle, String bodyText,
                                    String secondaryText, Runnable secondaryAction,
                                    String primaryText, Runnable primaryAction, int preferredHeight) {
        showDecisionDialog(eyebrowText, heading, subtitle, bodyText, secondaryText, secondaryAction,
                primaryText, primaryAction, preferredHeight, 0);
    }

    private void showDecisionDialog(String eyebrowText, String heading, String subtitle, String bodyText,
                                    String secondaryText, Runnable secondaryAction,
                                    String primaryText, Runnable primaryAction, int preferredHeight,
                                    int imageResource) {
        if (campusShell != null) {
            campusShell.showDecisionDialog(
                    heading,
                    subtitle == null ? "" : subtitle,
                    bodyText == null ? "" : bodyText,
                    secondaryText == null ? "" : secondaryText,
                    secondaryAction,
                    primaryText == null ? "知道了" : primaryText,
                    primaryAction,
                    imageResource == R.drawable.support_wechat ? R.drawable.support_qr : imageResource
            );
            return;
        }
        Dialog dialog = new Dialog(this);
        informationDialog = dialog;
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(22), dp(20), dp(22), dp(16));
        shell.setBackground(bg(panelColor(), 16));
        applyRoundedOutline(shell, 16, 0);

        TextView eyebrow = label(eyebrowText, 11, primaryColor());
        eyebrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        shell.addView(eyebrow, new LinearLayout.LayoutParams(-1, dp(24)));
        TextView title = label(heading, 21, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        shell.addView(title);
        TextView subtitleView = label(subtitle, 13, mutedColor());
        subtitleView.setPadding(0, dp(7), 0, dp(8));
        subtitleView.setTextIsSelectable(true);
        shell.addView(subtitleView);

        ScrollView scroll = new ScrollView(this);
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        TextView body = label(bodyText, 13, textColor());
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setLineSpacing(dp(2), 1.08f);
        body.setTextIsSelectable(true);
        details.addView(body, new LinearLayout.LayoutParams(-1, -2));
        if (imageResource != 0) {
            addGap(details, 14);
            ImageView image = new ImageView(this);
            image.setImageResource(imageResource);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setAdjustViewBounds(true);
            image.setMaxHeight(dp(400));
            image.setContentDescription("微信赞赏码");
            image.setBackground(bg(Color.WHITE, 12));
            details.addView(image, new LinearLayout.LayoutParams(-1, -2));
        }
        scroll.addView(details, new ScrollView.LayoutParams(-1, -2));
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout actions = new LinearLayout(this);
        Button secondary = action(secondaryText, false);
        Button primary = action(primaryText, true);
        actions.addView(secondary, new LinearLayout.LayoutParams(0, dp(44), 1));
        addHorizontalGap(actions, 10);
        actions.addView(primary, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, dp(44));
        actionParams.topMargin = dp(14);
        shell.addView(actions, actionParams);

        secondary.setOnClickListener(v -> {
            dialog.dismiss();
            secondaryAction.run();
        });
        primary.setOnClickListener(v -> {
            dialog.dismiss();
            primaryAction.run();
        });
        dialog.setContentView(shell);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(ignored -> {
            if (informationDialog == dialog) informationDialog = null;
        });
        configureCustomDialogWindow(dialog, preferredHeight);
        dialog.show();
        configureCustomDialogWindow(dialog, preferredHeight);
    }

    private static final class ReleaseInfo {
        final String version;
        final String notes;

        ReleaseInfo(String version, String notes) {
            this.version = version;
            this.notes = notes;
        }
    }

    private LinearLayout sectionHeader(String heading) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView text = section(heading);
        row.addView(text, new LinearLayout.LayoutParams(0, dp(54), 1));
        return row;
    }

    private LinearLayout metric(String caption, String value, String unit) {
        LinearLayout metric = new LinearLayout(this);
        metric.setOrientation(LinearLayout.VERTICAL);
        metric.setGravity(Gravity.CENTER_VERTICAL);
        metric.setPadding(dp(8), dp(4), dp(8), dp(4));
        metric.addView(label(caption, 11, mutedColor()));
        LinearLayout valueRow = new LinearLayout(this);
        valueRow.setGravity(Gravity.BOTTOM);
        TextView number = label(value, 23, textColor());
        number.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        valueRow.addView(number);
        TextView suffix = label(" " + unit, 10, mutedColor());
        suffix.setPadding(0, 0, 0, dp(3));
        valueRow.addView(suffix);
        metric.addView(valueRow);
        return metric;
    }

    private View metricDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(lineColor());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(1), dp(48));
        params.gravity = Gravity.CENTER_VERTICAL;
        divider.setLayoutParams(params);
        return divider;
    }

    private LinearLayout compactMetric(String caption, String value, String unit) {
        LinearLayout metric = new LinearLayout(this);
        metric.setGravity(Gravity.CENTER_VERTICAL);
        metric.setPadding(dp(12), dp(2), dp(4), dp(2));
        TextView label = label(caption, 10, mutedColor());
        metric.addView(label, new LinearLayout.LayoutParams(0, -1, 1));
        TextView number = label(value + " " + unit, 15, textColor());
        number.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        number.setSingleLine(true);
        metric.addView(number);
        return metric;
    }

    private ImageView iconButton(int resource, String description) {
        ImageView button = new ImageView(this);
        button.setImageResource(resource);
        button.setColorFilter(primaryColor());
        button.setContentDescription(description);
        button.setPadding(dp(9), dp(9), dp(9), dp(9));
        button.setBackground(border(panelColor(), lineColor(), 8));
        applyRoundedOutline(button, 8, 2);
        return button;
    }

    private Button syncButton(String text, String description) {
        Button button = action(text, false);
        boolean electricity = "电费".equals(text);
        boolean bus = "校车".equals(text);
        boolean networkFee = "网费".equals(text);
        int accent = electricity ? electricityAccentColor() : bus ? busAccentColor() : primaryColor();
        int iconResource = electricity ? R.drawable.ic_electricity
                : bus ? R.drawable.ic_bus : networkFee ? R.drawable.ic_network : R.drawable.ic_grades;
        android.graphics.drawable.Drawable icon = getDrawable(iconResource);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(accent);
            icon.setBounds(0, 0, dp(16), dp(16));
            button.setCompoundDrawables(icon, null, null, null);
            button.setCompoundDrawablePadding(dp(4));
        }
        button.setTextColor(accent);
        button.setBackgroundTintList(null);
        button.setBackground(border(colorWithAlpha(accent, 20), colorWithAlpha(accent, 76), 7));
        button.setStateListAnimator(null);
        applyRoundedOutline(button, 7, 0);
        button.setContentDescription(description);
        button.setMinWidth(0);
        button.setPadding(dp(7), 0, dp(7), 0);
        return button;
    }

    private Switch settingSwitch(String text, boolean checked) {
        Switch value = new Switch(this);
        value.setText(text);
        value.setTextSize(13);
        value.setTextColor(textColor());
        value.setChecked(checked);
        value.setGravity(Gravity.CENTER_VERTICAL);
        return value;
    }

    private ArrayAdapter<String> themedSpinnerAdapter(String[] values) {
        return new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, values) {
            {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            }

            private View style(View view, boolean dropdown) {
                if (view instanceof TextView) {
                    TextView text = (TextView) view;
                    text.setTextColor(textColor());
                    text.setTextSize(13);
                    text.setGravity(Gravity.CENTER_VERTICAL);
                    if (dropdown) {
                        text.setBackgroundColor(panelColor());
                        text.setPadding(dp(14), dp(10), dp(14), dp(10));
                    }
                }
                return view;
            }

            @Override public View getView(int position, View convertView, ViewGroup parent) {
                return style(super.getView(position, convertView, parent), false);
            }

            @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
                return style(super.getDropDownView(position, convertView, parent), true);
            }
        };
    }

    private int settingsPanelIcon(String panel) {
        switch (panel) {
            case "account": return R.drawable.ic_account;
            case "updates": return R.drawable.ic_sync;
            case "manual_updates": return R.drawable.ic_nav_schedule;
            case "notifications": return R.drawable.ic_notifications;
            case "electricity": return R.drawable.ic_electricity;
            case "bus": return R.drawable.ic_bus;
            case "appearance": return R.drawable.ic_palette;
            case "data": return R.drawable.ic_data;
            default: return R.drawable.ic_info;
        }
    }

    private View settingDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(lineColor());
        divider.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1)));
        return divider;
    }

    private LinearLayout card(int color) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(border(color, lineColor(), 8));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setElevation(dp(2));
        applyRoundedOutline(c, 8, 2);
        return c;
    }

    private GradientDrawable bg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable border(int fill, int stroke) {
        return border(fill, stroke, 5);
    }

    private GradientDrawable border(int fill, int stroke, int radiusDp) {
        GradientDrawable d = bg(fill, radiusDp);
        d.setStroke(dp(1), stroke);
        return d;
    }

    private Button action(String text, boolean filled) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setTextColor(filled ? Color.WHITE : primaryColor());
        b.setMinHeight(dp(42));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setBackgroundTintList(null);
        b.setBackground(border(filled ? primaryColor() : surfaceColor(), filled ? primaryColor() : lineColor(), 7));
        applyRoundedButtonOutline(b, 7);
        return b;
    }

    private Button scheduleModeButton(String text, boolean selected) {
        Button button = action(text, false);
        styleScheduleModeButton(button, selected);
        return button;
    }

    private void styleScheduleToolbarButton(Button button, boolean selected) {
        button.setBackgroundTintList(null);
        button.setTextColor(selected ? primaryColor() : primaryColor());
        button.setBackground(border(selected ? panelColor() : surfaceColor(),
                selected ? primaryColorWithAlpha(70) : lineColor(), 7));
        button.setStateListAnimator(null);
        applyRoundedOutline(button, 7, 0);
    }

    private void refreshScheduleModeButtons(Button week, Button all, Button month) {
        styleScheduleModeButton(week, !scheduleShowMonth && !scheduleShowAllCourses);
        styleScheduleModeButton(all, !scheduleShowMonth && scheduleShowAllCourses);
        styleScheduleModeButton(month, scheduleShowMonth);
    }

    private void styleScheduleModeButton(Button button, boolean selected) {
        button.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        button.setTextColor(selected ? primaryColor() : mutedColor());
        button.setBackground(border(selected ? panelColor() : Color.TRANSPARENT,
                selected ? lineColor() : Color.TRANSPARENT, 6));
        applyRoundedOutline(button, 6, selected ? 2 : 0);
    }

    private Button stepButton(String mark) {
        Button b = new Button(this);
        b.setText(mark);
        b.setTextSize(20);
        b.setTextColor(primaryColor());
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setBackgroundTintList(null);
        b.setBackground(border(surfaceColor(), lineColor(), 7));
        applyRoundedButtonOutline(b, 7);
        return b;
    }

    private void applyRoundedButtonOutline(Button button, int radiusDp) {
        button.setStateListAnimator(null);
        applyRoundedOutline(button, radiusDp, 1);
    }

    private void applyRoundedOutline(View view, int radiusDp, int elevationDp) {
        // Native elevation shadows are much darker and sharper than the
        // light glass surfaces used by the app. Keep only a restrained lift;
        // the border and surface contrast provide the primary separation.
        view.setElevation(elevationDp <= 0 ? 0f : dp(elevationDp) * 0.35f);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View target, Outline outline) {
                if (target.getWidth() > 0 && target.getHeight() > 0) {
                    outline.setRoundRect(0, 0, target.getWidth(), target.getHeight(), dp(radiusDp));
                }
            }
        });
        view.setClipToOutline(true);
    }

    private View colorSwatch(String value, boolean selected) {
        View swatch = new View(this);
        GradientDrawable d = bg(Color.parseColor(value), 10);
        d.setStroke(dp(selected ? 3 : 1), selected ? textColor() : lineColor());
        swatch.setBackground(d);
        swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
        return swatch;
    }

    private TextView emptyHint(String text) {
        TextView t = label(text, 14, mutedColor());
        t.setGravity(Gravity.CENTER);
        t.setBackground(border(panelColor(), lineColor(), 5));
        t.setPadding(dp(14), dp(18), dp(14), dp(18));
        return t;
    }

    private LinearLayout gradeRow(GradeRecord grade) {
        LinearLayout row = new LinearLayout(this);
        row.setBaselineAligned(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView name = label(grade.course, 15, textColor());
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        left.addView(name);
        String rankText = GradeRankStorage.rankText(store, grade.courseId);
        String meta = grade.category + " · " + grade.credits + " 学分"
                + (rankText.isEmpty() ? "" : " · 排名 " + rankText);
        TextView category = label(meta, 11, mutedColor());
        category.setSingleLine(true);
        category.setEllipsize(TextUtils.TruncateAt.END);
        left.addView(category);
        if (!grade.detail.isEmpty()) {
            TextView detail = label(grade.detail, 10, mutedColor());
            detail.setSingleLine(true);
            detail.setEllipsize(TextUtils.TruncateAt.END);
            left.addView(detail);
        }
        row.addView(left, new LinearLayout.LayoutParams(0, dp(68), 1));
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER);
        right.setPadding(dp(8), dp(5), dp(8), dp(5));
        right.setBackground(border(primaryColorWithAlpha(20), primaryColorWithAlpha(72), 8));
        TextView pointLabel = label("绩点", 10, mutedColor());
        pointLabel.setGravity(Gravity.CENTER);
        right.addView(pointLabel, new LinearLayout.LayoutParams(-1, dp(16)));
        TextView point = label(grade.pointText(), 22, primaryColor());
        point.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        point.setMaxLines(1);
        point.setAutoSizeTextTypeUniformWithConfiguration(12, 22, 1, TypedValue.COMPLEX_UNIT_SP);
        point.setGravity(Gravity.CENTER);
        right.addView(point, new LinearLayout.LayoutParams(-1, dp(29)));
        TextView score = label("分数 " + grade.scoreText(), 10, mutedColor());
        score.setSingleLine(true);
        score.setGravity(Gravity.CENTER);
        right.addView(score, new LinearLayout.LayoutParams(-1, dp(16)));
        row.addView(right, new LinearLayout.LayoutParams(dp(82), dp(68)));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(row);
        View line = new View(this);
        line.setBackgroundColor(lineColor());
        wrap.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        return wrap;
    }

    /** 首页考试信息行：样式与今日课程卡片一致，考试用固定红色强调条区分。 */
    private LinearLayout examRow(ScheduleModels.Exam exam) {
        LinearLayout examCard = card(panelColor());
        examCard.setOrientation(LinearLayout.HORIZONTAL);
        examCard.setGravity(Gravity.CENTER_VERTICAL);
        examCard.setPadding(dp(10), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(7);
        examCard.setLayoutParams(cardParams);

        View accent = new View(this);
        accent.setBackground(bg(Color.parseColor(ExamStorage.EXAM_COLOR), 3));
        examCard.addView(accent, new LinearLayout.LayoutParams(dp(4), dp(46)));
        addHorizontalGap(examCard, 10);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        TextView name = label(exam.name, 15, textColor());
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        details.addView(name);
        String meta = exam.date;
        if (!exam.startTime.isEmpty()) {
            meta += " " + exam.startTime + (exam.endTime.isEmpty() ? "" : "-" + exam.endTime);
        }
        if (!exam.type.isEmpty()) meta += " · " + exam.type;
        TextView metaText = label(meta, 11, mutedColor());
        metaText.setSingleLine(true);
        metaText.setEllipsize(TextUtils.TruncateAt.END);
        details.addView(metaText);
        if (!exam.location.isEmpty()) {
            TextView locationLine = label(exam.location, 11, mutedColor());
            locationLine.setSingleLine(true);
            locationLine.setEllipsize(TextUtils.TruncateAt.END);
            details.addView(locationLine);
        }
        examCard.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        examCard.setOnClickListener(v -> showExamDetailDialog(exam));
        return examCard;
    }

    private LinearLayout schedulePreviewRow(CourseMeeting meeting, LocalDate date) {
        ScheduleModels.Course course = meeting.course;
        ScheduleModels.TimeSlot slot = meeting.slot;
        LinearLayout card = card(panelColor());
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(7);
        card.setLayoutParams(cardParams);

        int fill = scheduleCourseFill(course.color);
        View accent = new View(this);
        accent.setBackground(bg(fill, 3));
        card.addView(accent, new LinearLayout.LayoutParams(dp(4), dp(46)));
        addHorizontalGap(card, 10);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        TextView name = label(course.name, 15, textColor());
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        details.addView(name);
        ScheduleModels.Semester semester = selectedSemester();
        String location = slot.location != null ? slot.location : course.location;
        TextView meetingTime = label(ScheduleUtils.formatMeetingTime(
                semester, slot, course.location, date), 11, mutedColor());
        meetingTime.setSingleLine(true);
        meetingTime.setEllipsize(TextUtils.TruncateAt.END);
        details.addView(meetingTime);
        String teacher = slot.teacher != null ? slot.teacher : course.teacher;
        String place = location == null ? "" : location.trim();
        if (teacher != null && !teacher.trim().isEmpty()) {
            place += (place.isEmpty() ? "" : " · ") + teacher.trim();
        }
        if (!place.isEmpty()) {
            TextView locationLine = label(place, 11, mutedColor());
            locationLine.setSingleLine(true);
            locationLine.setEllipsize(TextUtils.TruncateAt.END);
            details.addView(locationLine);
        }
        card.addView(details, new LinearLayout.LayoutParams(0, -2, 1));

        String start = "";
        if (semester != null && slot.classSections != null && !slot.classSections.isEmpty()) {
            int first = Collections.min(slot.classSections);
            ScheduleModels.SectionTime time = ScheduleModels.sectionTimeFor(
                    semester, location, date, first);
            if (time != null) start = time.start;
        }
        TextView startTime = label(start, 11, primaryColor());
        startTime.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        startTime.setGravity(Gravity.CENTER | Gravity.END);
        card.addView(startTime, new LinearLayout.LayoutParams(dp(50), dp(40)));
        card.setOnClickListener(v -> showCourseMeetingDetailDialog(course, slot));
        return card;
    }

    private LinearLayout semesterCard(ScheduleModels.Semester semester) {
        LinearLayout card = card(surfaceColor());
        TextView title = label(semester.name, 15, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(title);
        card.addView(label(semester.startDate + " 至 " + semester.endDate, 12, mutedColor()));
        card.addView(label(semester.weekCount + " 周 · " + semester.sectionCount + " 节", 12, mutedColor()));
        addGap(card, 10);
        LinearLayout actions = new LinearLayout(this);
        Button select = action(selectedSemesterId.equals(semester.id) ? "当前学期" : "切换", false);
        select.setOnClickListener(v -> {
            selectedSemesterId = semester.id;
            ScheduleStorage.saveSelectedSemester(store, selectedSemesterId);
            showTab(TAB_MANAGE);
        });
        actions.addView(select, new LinearLayout.LayoutParams(-1, dp(42)));
        card.addView(actions);
        return card;
    }

    private LinearLayout semesterManageRow(ScheduleModels.Semester semester) {
        String summary = semester.startDate + " 至 " + semester.endDate + " · "
                + semester.weekCount + " 周";
        LinearLayout row = navigationRow(semester.name, summary, R.drawable.ic_nav_schedule);
        if (selectedSemesterId.equals(semester.id)) {
            TextView status = label("当前", 10, primaryColor());
            status.setGravity(Gravity.CENTER);
            status.setBackground(bg(primaryColorWithAlpha(22), 6));
            row.addView(status, row.getChildCount() - 1,
                    new LinearLayout.LayoutParams(dp(46), dp(28)));
        }
        row.setOnClickListener(v -> {
            selectedSemesterId = semester.id;
            ScheduleStorage.saveSelectedSemester(store, selectedSemesterId);
            showTab(TAB_MANAGE);
        });
        return row;
    }

    private LinearLayout courseManageCard(ScheduleModels.Course course) {
        LinearLayout card = card(surfaceColor());
        TextView title = label(course.name, 15, textColor());
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(title);
        card.addView(label(ScheduleUtils.formatCourseTime(course), 12, mutedColor()));
        if (course.location != null) card.addView(label(course.location, 12, mutedColor()));
        if (course.teacher != null) card.addView(label(course.teacher, 12, mutedColor()));
        addGap(card, 10);
        LinearLayout actions = new LinearLayout(this);
        Button detail = action("详情", false);
        detail.setOnClickListener(v -> showCourseDetailDialog(course));
        actions.addView(detail, new LinearLayout.LayoutParams(-1, dp(42)));
        card.addView(actions);
        return card;
    }

    private LinearLayout courseManageRow(ScheduleModels.Course course) {
        StringBuilder summary = new StringBuilder(ScheduleUtils.formatCourseTime(course));
        if (course.location != null && !course.location.trim().isEmpty()) {
            summary.append("\n").append(course.location.trim());
        }
        if (course.teacher != null && !course.teacher.trim().isEmpty()) {
            summary.append(" · ").append(course.teacher.trim());
        }
        LinearLayout row = navigationRow(course.name, summary.toString(), R.drawable.ic_nav_schedule);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(2);
        params.bottomMargin = dp(2);
        row.setLayoutParams(params);
        row.setOnClickListener(v -> showCourseDetailDialog(course));
        return row;
    }

    private View dayHeader(String top, String bottom) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setBackground(border(backgroundColor(), lineColor(), 5));
        TextView t1 = label(top, 11, textColor());
        t1.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t1.setGravity(Gravity.CENTER);
        TextView t2 = label(bottom, 9, mutedColor());
        t2.setGravity(Gravity.CENTER);
        cell.addView(t1);
        cell.addView(t2);
        return cell;
    }

    private View sectionLabel(ScheduleModels.Semester semester, int section) {
        return sectionLabel(semester, section, null, null);
    }

    private View sectionLabel(ScheduleModels.Semester semester, int section,
                              String location, LocalDate date) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setBackground(border(backgroundColor(), lineColor(), 5));
        TextView name = label(String.valueOf(section), 10, textColor());
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setGravity(Gravity.CENTER);
        cell.addView(name);
        ScheduleModels.SectionTime time = ScheduleModels.sectionTimeFor(
                semester, location, date, section);
        if (time != null) {
            TextView range = label(time.start + "\n" + time.end, 8, mutedColor());
            range.setGravity(Gravity.CENTER);
            cell.addView(range);
        }
        return cell;
    }

    private View emptyCell() {
        View cell = new View(this);
        cell.setBackground(border(backgroundColor(), lineColor(), 5));
        return cell;
    }

    private View courseBlock(ScheduleModels.Course course, int week, int day, int section) {
        ScheduleModels.TimeSlot slot = matchingSlot(course, week, day, section);
        return courseBlock(course, slot, week, day, mergedSectionsForCourse(course, week, day, section));
    }

    private View courseBlock(ScheduleModels.Course course, ScheduleModels.TimeSlot slot, int week, int day) {
        List<Integer> sections = slot == null
                ? Collections.emptyList()
                : new ArrayList<>(slot.classSections);
        return courseBlock(course, slot, week, day, sections);
    }

    private View courseBlock(ScheduleModels.Course course, ScheduleModels.TimeSlot slot,
                             int week, int day, List<Integer> sections) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        int fill = scheduleCourseFill(course.color);
        block.setBackground(border(fill, lineColor(), 5));
        block.setPadding(dp(3), dp(3), dp(3), dp(3));
        int textColor = scheduleCourseTextColor();
        TextView title = label(course.name, 10, textColor);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        block.addView(title);
        String meetingTime = dayPrimarySectionLabel(course, week, day);
        ScheduleModels.Semester semester = selectedSemester();
        if (slot != null && semester != null) {
            LocalDate date = weekStartForSelection(semester, week).plusDays(day - 1L);
            String range = ScheduleUtils.meetingTimeRange(semester, slot, course.location, date);
            if (sections == null || sections.isEmpty()) sections = slot.classSections;
            meetingTime = ScheduleUtils.formatSections(sections);
            if (!range.isEmpty() && sections.size() != slot.classSections.size()) {
                int first = Collections.min(sections);
                int last = Collections.max(sections);
                ScheduleModels.TimeSlot merged = new ScheduleModels.TimeSlot(
                        slot.weekRange, slot.repeatRule, slot.dayOfWeek,
                        Arrays.asList(first, last), slot.teacher, slot.location);
                range = ScheduleUtils.meetingTimeRange(semester, merged, course.location, date);
            }
            meetingTime += range.isEmpty() ? "" : "\n" + range;
        }
        TextView time = scheduleCourseLabel(meetingTime, 8);
        time.setMaxLines(2);
        block.addView(time);
        String slotLocation = slot != null && slot.location != null ? slot.location : course.location;
        if (slotLocation != null) {
            TextView location = scheduleCourseLabel(slotLocation, 8);
            block.addView(location);
        }
        block.setOnClickListener(v -> showCourseMeetingDetailDialog(course, slot));
        return block;
    }

    private int scheduleSectionHeightPx(ScheduleModels.Semester semester) {
        int minimum = dp(SCHEDULE_SECTION_HEIGHT_DP);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int boardWidth = Math.max(dp(44 + 7 * 32), screenWidth - dp(24));
        int dayWidth = Math.max(dp(32), (boardWidth - dp(44)) / 7);
        int required = minimum;
        int widthSpec = View.MeasureSpec.makeMeasureSpec(dayWidth, View.MeasureSpec.EXACTLY);
        int timeWidthSpec = View.MeasureSpec.makeMeasureSpec(dp(44), View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);

        for (int section = 1; section <= semester.sectionCount; section++) {
            View sample = sectionLabel(semester, section);
            sample.measure(timeWidthSpec, heightSpec);
            required = Math.max(required, sample.getMeasuredHeight());
        }

        for (ScheduleModels.Course course : coursesForSemester(semester.id)) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                if (slot.classSections == null || slot.classSections.isEmpty()) continue;
                int sampleWeek = firstWeekForSlot(slot);
                List<Integer> merged = mergedSectionsForCourse(course, sampleWeek,
                        slot.dayOfWeek, Collections.min(slot.classSections));
                View sample = courseBlock(course, slot, sampleWeek, slot.dayOfWeek, merged);
                sample.measure(widthSpec, heightSpec);
                int span = Math.max(1, merged.size());
                int perSection = (sample.getMeasuredHeight() + span - 1) / span;
                required = Math.max(required, perSection);
            }
        }
        return required;
    }

    private TextView infoLine(String labelText, String value) {
        TextView view = label(labelText + "：\n" + value, 13, textColor());
        view.setPadding(0, dp(6), 0, dp(6));
        return view;
    }

    private EditText field(LinearLayout parent, String hint, String value) {
        EditText input = new EditText(this);
        input.setHint(hint);
        if (value != null) input.setText(value);
        parent.addView(input, new LinearLayout.LayoutParams(-1, dp(58)));
        return input;
    }

    private void showCourseDialogRefresh(LinearLayout form, LinearLayout container, String chosen) {
        container.removeAllViews();
        for (String value : ScheduleModels.PRESET_COLORS) {
            View swatch = colorSwatch(value, value.equals(chosen));
            container.addView(swatch);
            addHorizontalGap(container, 8);
        }
    }

    private void deleteSemester(ScheduleModels.Semester semester) {
        semesters.remove(semester);
        List<ScheduleModels.Course> remaining = new ArrayList<>();
        for (ScheduleModels.Course course : courses) {
            if (!course.semesterId.equals(semester.id)) remaining.add(course);
        }
        courses = remaining;
        if (semester.id.equals(selectedSemesterId)) selectedSemesterId = "";
        saveScheduleState();
        showTab(TAB_MANAGE);
    }

    private void deleteCourse(ScheduleModels.Course course) {
        courses.remove(course);
        saveScheduleState();
        showTab(TAB_MANAGE);
    }

    private void ensureSelectedSemester() {
        if (!selectedSemesterId.isEmpty()) {
            for (ScheduleModels.Semester semester : semesters) {
                if (semester.id.equals(selectedSemesterId)) return;
            }
        }
        selectedSemesterId = semesters.isEmpty() ? "" : semesters.get(0).id;
    }

    private ScheduleModels.Semester selectedSemester() {
        ensureSelectedSemester();
        for (ScheduleModels.Semester semester : semesters) {
            if (semester.id.equals(selectedSemesterId)) return semester;
        }
        return null;
    }

    private ScheduleModels.Semester defaultEditableSemester() {
        LocalDate now = ScheduleUtils.mondayOnOrBefore(LocalDate.now());
        return new ScheduleModels.Semester(
                "semester-" + System.currentTimeMillis(),
                now.getYear() + "-" + (now.getYear() + 1) + " 学年",
                now.withMonth(9).withDayOfMonth(1).toString(),
                now.withMonth(9).withDayOfMonth(1).plusWeeks(17).minusDays(1).toString(),
                17,
                13,
                ScheduleModels.buildDefaultSectionTimes(13)
        );
    }

    private ScheduleModels.Course defaultEditableCourse(String semesterId) {
        ScheduleModels.Course course = new ScheduleModels.Course(
                "course-" + System.currentTimeMillis(),
                "",
                semesterId,
                Arrays.asList(new ScheduleModels.TimeSlot("1-17", ScheduleModels.RepeatRule.ALL, 1, Arrays.asList(1, 2)))
        );
        course.color = ScheduleModels.PRESET_COLORS.get(0);
        return course;
    }

    private List<ScheduleModels.Course> coursesForSemester(String semesterId) {
        List<ScheduleModels.Course> out = new ArrayList<>();
        for (ScheduleModels.Course course : courses) if (course.semesterId.equals(semesterId)) out.add(course);
        return out;
    }

    /** 保存随课表采集到的考试安排；行数组缺失（本次未取得页面）时保留旧数据。 */
    private void applyExamUpdate(org.json.JSONArray examRows, String semesterId) {
        if (examRows == null) return;
        ExamStorage.saveRows(store, examRows, semesterId);
        ScheduleWidgetUpdater.updateAll(this);
        CampusReminderScheduler.syncAndSchedule(this);
    }

    /**
     * 把 startDate 起连续 days 天的考试转换为虚拟课程并追加到列表，
     * 复用课程渲染管线；设置关闭时不注入。
     */
    private void appendExamCourses(List<ScheduleModels.Course> target,
                                   ScheduleModels.Semester semester,
                                   LocalDate startDate, int days) {
        if (semester == null || !ExamStorage.showExams(store)) return;
        List<ScheduleModels.Exam> exams = ExamStorage.load(store);
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            target.addAll(ExamStorage.examCoursesOnDate(exams, date, semester));
        }
    }

    private List<ScheduleModels.Course> sortedCourses(List<ScheduleModels.Course> input) {
        List<ScheduleModels.Course> out = new ArrayList<>(input);
        out.sort(Comparator.comparingInt((ScheduleModels.Course course) -> firstDay(course))
                .thenComparingInt(ScheduleModels.Course::startSection)
                .thenComparing(course -> course.name));
        return out;
    }

    private List<ScheduleModels.Course> coursesForWeek(ScheduleModels.Semester semester, int week) {
        List<ScheduleModels.Course> out = new ArrayList<>();
        for (ScheduleModels.Course course : coursesForSemester(semester.id)) {
            boolean matches = false;
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                if (ScheduleUtils.isWeekInRange(week, slot.weekRange) && ScheduleUtils.matchesRepeatRule(week, slot.repeatRule)) {
                    matches = true;
                    break;
                }
            }
            if (matches) out.add(course);
        }
        return sortedCourses(out);
    }

    private LocalDate firstMeetingDateForWeek(List<ScheduleModels.Course> weekCourses,
                                              ScheduleModels.Semester semester,
                                              int week) {
        int firstDay = 7;
        boolean found = false;
        for (ScheduleModels.Course course : weekCourses) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                if (!ScheduleUtils.isWeekInRange(week, slot.weekRange)
                        || !ScheduleUtils.matchesRepeatRule(week, slot.repeatRule)
                        || slot.classSections == null || slot.classSections.isEmpty()) continue;
                firstDay = Math.min(firstDay, Math.max(1, Math.min(7, slot.dayOfWeek)));
                found = true;
            }
        }
        return found ? weekStartForSelection(semester, week).plusDays(firstDay - 1L) : null;
    }

    private List<ScheduleModels.Course> coursesForDate(LocalDate date, ScheduleModels.Semester semester) {
        List<ScheduleModels.Course> out = new ArrayList<>();
        if (semester == null) return out;
        int week = ScheduleUtils.weekNumberForDate(date, semester);
        int day = date.getDayOfWeek().getValue();
        for (ScheduleModels.Course course : coursesForWeek(semester, week)) {
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                if (slot.dayOfWeek == day && ScheduleUtils.isWeekInRange(week, slot.weekRange) && ScheduleUtils.matchesRepeatRule(week, slot.repeatRule)) {
                    out.add(course);
                    break;
                }
            }
        }
        return sortedCourses(out);
    }

    /**
     * Every meeting that happens on {@code date}, ordered by class section. A course taught twice on
     * the same day contributes two entries, so listings show each meeting instead of only the first.
     */
    private static List<CourseMeeting> courseMeetingsForDate(List<ScheduleModels.Course> semesterCourses,
                                                             ScheduleModels.Semester semester,
                                                             LocalDate date) {
        List<CourseMeeting> out = new ArrayList<>();
        if (semester == null || date == null) return out;
        int week = ScheduleUtils.weekNumberForDate(date, semester);
        int day = date.getDayOfWeek().getValue();
        for (ScheduleModels.Course course : semesterCourses) {
            for (ScheduleModels.TimeSlot slot : ScheduleUtils.meetingsForWeekDay(course, week, day)) {
                out.add(new CourseMeeting(course, slot));
            }
        }
        out.sort(Comparator.comparingInt((CourseMeeting meeting) -> Collections.min(meeting.slot.classSections))
                .thenComparingInt(meeting -> Collections.max(meeting.slot.classSections))
                .thenComparing(meeting -> meeting.course.name == null ? "" : meeting.course.name));
        return out;
    }

    private int currentScheduleWeek(ScheduleModels.Semester semester) {
        int baseWeek = baseScheduleWeek(semester);
        int weekCount = effectiveWeekCount(semester);
        int selectedWeek = Math.max(1, Math.min(weekCount, baseWeek + scheduleWeekOffset));
        scheduleWeekOffset = selectedWeek - baseWeek;
        return selectedWeek;
    }

    private int baseScheduleWeek(ScheduleModels.Semester semester) {
        int weekCount = effectiveWeekCount(semester);
        int current = ScheduleUtils.weekNumberForDate(LocalDate.now(), semester);
        return Math.max(1, Math.min(weekCount, current == 0 ? 1 : current));
    }

    /**
     * 课表导入的学期结束日期取最后一门课，考试常排在它之后；把可浏览的
     * 周次上限放宽到最晚考试所在周，保证考试周可达。
     */
    private int effectiveWeekCount(ScheduleModels.Semester semester) {
        int weekCount = Math.max(1, semester.weekCount);
        if (!ExamStorage.showExams(store)) return weekCount;
        int examWeek = ExamStorage.maxExamWeek(ExamStorage.load(store), semester);
        return Math.max(weekCount, examWeek);
    }

    private LocalDate weekStartForCurrentSelection(ScheduleModels.Semester semester) {
        return weekStartForSelection(semester, currentScheduleWeek(semester));
    }

    private LocalDate weekStartForSelection(ScheduleModels.Semester semester, int week) {
        return LocalDate.parse(semester.startDate).plusWeeks(week - 1L);
    }

    private ScheduleModels.Course courseStartingAt(List<ScheduleModels.Course> weekCourses, int week, int day, int section) {
        for (ScheduleModels.Course course : weekCourses) {
            ScheduleModels.TimeSlot current = matchingSlot(course, week, day, section);
            if (current == null) continue;
            ScheduleModels.TimeSlot previous = matchingSlot(course, week, day, section - 1);
            if (previous == null || !sameMeetingSlot(current, previous)) return course;
        }
        return null;
    }

    private int spanForCourse(ScheduleModels.Course course, int week, int day, int section) {
        return mergedSectionsForCourse(course, week, day, section).size();
    }

    /**
     * Returns every occupied section in the contiguous run beginning at section.
     * The portal may represent one meeting as several adjacent slots, so the
     * run must be calculated across slots instead of using only one slot's size.
     */
    private List<Integer> mergedSectionsForCourse(ScheduleModels.Course course, int week,
                                                  int day, int section) {
        ScheduleModels.TimeSlot base = matchingSlot(course, week, day, section);
        if (base == null) return new ArrayList<>();
        Set<Integer> occupied = new HashSet<>();
        for (ScheduleModels.TimeSlot slot : course.timeSlots) {
            if (slot.dayOfWeek == day
                    && ScheduleUtils.isWeekInRange(week, slot.weekRange)
                    && ScheduleUtils.matchesRepeatRule(week, slot.repeatRule)
                    && slot.classSections != null
                    && sameMeetingSlot(base, slot)) {
                for (Integer value : slot.classSections) {
                    if (value != null && value >= 1) occupied.add(value);
                }
            }
        }
        List<Integer> merged = new ArrayList<>();
        if (section < 1 || !occupied.contains(section)) return merged;
        for (int value = section; occupied.contains(value); value++) merged.add(value);
        return merged;
    }

    private boolean sameMeetingSlot(ScheduleModels.TimeSlot first, ScheduleModels.TimeSlot second) {
        return first != null && second != null
                && first.dayOfWeek == second.dayOfWeek
                && first.repeatRule == second.repeatRule
                && TextUtils.equals(first.teacher, second.teacher)
                && TextUtils.equals(first.location, second.location);
    }

    private int firstDay(ScheduleModels.Course course) {
        int day = 7;
        for (ScheduleModels.TimeSlot slot : course.timeSlots) day = Math.min(day, slot.dayOfWeek);
        return day;
    }

    private ScheduleModels.TimeSlot matchingSlot(ScheduleModels.Course course, int week, int day, int section) {
        for (ScheduleModels.TimeSlot slot : course.timeSlots) {
            if (slot.dayOfWeek == day
                    && ScheduleUtils.isWeekInRange(week, slot.weekRange)
                    && ScheduleUtils.matchesRepeatRule(week, slot.repeatRule)
                    && !slot.classSections.isEmpty()
                    && slot.classSections.contains(section)) return slot;
        }
        return null;
    }

    private int firstWeekForSlot(ScheduleModels.TimeSlot slot) {
        List<Integer> weeks = ScheduleUtils.parseWeeks(slot.weekRange);
        return weeks.isEmpty() ? 1 : weeks.get(0);
    }

    private String dayPrimarySectionLabel(ScheduleModels.Course course, int week, int day) {
        for (ScheduleModels.TimeSlot slot : course.timeSlots) {
            if (slot.dayOfWeek == day
                    && ScheduleUtils.isWeekInRange(week, slot.weekRange)
                    && ScheduleUtils.matchesRepeatRule(week, slot.repeatRule)) {
                return ScheduleUtils.formatSections(slot.classSections);
            }
        }
        return ScheduleUtils.formatCourseTime(course);
    }

    private boolean hasSemesterOverlap(ScheduleModels.Semester candidate, String excludeId) {
        for (ScheduleModels.Semester semester : semesters) {
            if (semester.id.equals(excludeId)) continue;
            if (candidate.startDate.compareTo(semester.endDate) <= 0 && semester.startDate.compareTo(candidate.endDate) <= 0) return true;
        }
        return false;
    }

    private void adjustCoursesForSemester(String semesterId, int maxWeek, int maxSection) {
        List<ScheduleModels.Course> updated = new ArrayList<>();
        for (ScheduleModels.Course course : courses) {
            if (!course.semesterId.equals(semesterId)) {
                updated.add(course);
                continue;
            }
            List<ScheduleModels.TimeSlot> slots = new ArrayList<>();
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                List<Integer> weeks = new ArrayList<>();
                for (Integer week : ScheduleUtils.parseWeeks(slot.weekRange)) if (week <= maxWeek) weeks.add(week);
                List<Integer> sections = new ArrayList<>();
                for (Integer section : slot.classSections) if (section <= maxSection) sections.add(section);
                if (weeks.isEmpty() || sections.isEmpty()) continue;
                slot.weekRange = weeks.get(0).equals(weeks.get(weeks.size() - 1)) ? String.valueOf(weeks.get(0)) : weeks.get(0) + "-" + weeks.get(weeks.size() - 1);
                slot.classSections = sections;
                slots.add(slot);
            }
            course.timeSlots = slots;
            updated.add(course);
        }
        courses = updated;
    }

    private int findSemesterIndexByName(List<ScheduleModels.Semester> values, String name) {
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i).name.equals(name)) return i;
        }
        return -1;
    }

    private List<ScheduleModels.TimeSlot> parseManualSlots(String raw) {
        List<ScheduleModels.TimeSlot> slots = new ArrayList<>();
        for (String line : raw.split("\n")) {
            slots.addAll(ScheduleImport.parseScheduleText(line.trim()));
        }
        return slots;
    }

    private String joinSlots(List<ScheduleModels.TimeSlot> slots) {
        List<String> values = new ArrayList<>();
        for (ScheduleModels.TimeSlot slot : slots) values.add(ScheduleUtils.formatSlot(slot));
        return ScheduleUtils.join(values, "\n");
    }

    private String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private Double parseDoubleOrNull(String value) {
        try {
            return value == null || value.trim().isEmpty() ? null : Double.parseDouble(value.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void addGap(LinearLayout layout, int heightDp) {
        View v = new View(this);
        layout.addView(v, new LinearLayout.LayoutParams(1, dp(heightDp)));
    }

    private void addHorizontalGap(LinearLayout layout, int widthDp) {
        View v = new View(this);
        layout.addView(v, new LinearLayout.LayoutParams(dp(widthDp), 1));
    }

    private int primaryColorWithAlpha(int alpha) {
        int base = primaryColor();
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(base), Color.green(base), Color.blue(base));
    }

    private int parseColorSafe(String value, int fallback) {
        try {
            return value == null ? fallback : Color.parseColor(value);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private int contrastText(int background) {
        double luminance = (0.2126 * Color.red(background) + 0.7152 * Color.green(background) + 0.0722 * Color.blue(background)) / 255.0;
        return luminance > 0.68 ? Color.rgb(25, 50, 77) : Color.WHITE;
    }

    private String weightedScore() {
        return GradeMath.weightedScoreText(grades);
    }

    private String portraitGpaText() {
        return GradeMath.gpaText(portraitGpa, grades);
    }

    private String gradeSignature(List<GradeRecord> values) {
        List<String> rows = new ArrayList<>();
        for (GradeRecord g : values) rows.add(g.course + "|" + g.credits + "|" + g.point + "|" + g.score + "|" + g.detail);
        Collections.sort(rows);
        return rows.toString();
    }

    private List<UpdateDiff.Item> gradeDiffItems(List<GradeRecord> values) {
        List<UpdateDiff.Item> items = new ArrayList<>();
        for (GradeRecord grade : values) {
            items.add(new UpdateDiff.Item(grade.diffKey(), grade.course, grade.diffSignature()));
        }
        return items;
    }

    private String scheduleSignature(List<ScheduleModels.Course> values) {
        List<String> rows = new ArrayList<>();
        for (ScheduleModels.Course course : values) {
            List<String> slots = new ArrayList<>();
            for (ScheduleModels.TimeSlot slot : course.timeSlots) {
                slots.add(slot.weekRange + ":" + slot.repeatRule.name() + ":" + slot.dayOfWeek + ":" + slot.classSections);
            }
            Collections.sort(slots);
            rows.add(course.semesterId + "|" + course.name + "|" + course.code + "|" + course.location + "|" + slots);
        }
        Collections.sort(rows);
        return rows.toString();
    }

    private List<GradeRecord> loadGrades() {
        try {
            String raw = store.getString("grades", "");
            if (raw == null || raw.isEmpty()) return new ArrayList<>();
            JSONArray array = new JSONArray(raw);
            List<GradeRecord> out = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) out.add(GradeRecord.from(array.getJSONObject(i)));
            return GradeRecord.keepHighest(out);
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    private void saveGrades() {
        try {
            JSONArray array = new JSONArray();
            for (GradeRecord grade : grades) array.put(grade.json());
            SharedPreferences.Editor editor = store.edit().putString("grades", array.toString());
            if (Double.isNaN(portraitGpa)) editor.remove(PORTRAIT_GPA);
            else editor.putString(PORTRAIT_GPA, Double.toString(portraitGpa));
            editor.apply();
            ScheduleWidgetUpdater.updateAll(this);
        } catch (Exception ignored) {}
    }

    private void addAutomaticUpdateControls(LinearLayout parent, String title, String target) {
        parent.addView(section(title));
        LinearLayout control = card(surfaceColor());
        Switch enabled = new Switch(this);
        enabled.setText("自动更新");
        enabled.setTextColor(textColor());
        enabled.setChecked(isAutomaticEnabled(target));
        control.addView(enabled, new LinearLayout.LayoutParams(-1, dp(48)));

        LinearLayout intervalRow = new LinearLayout(this);
        intervalRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView intervalTitle = label("更新间隔", 13, mutedColor());
        intervalRow.addView(intervalTitle, new LinearLayout.LayoutParams(0, dp(44), 1));

        Button less = stepButton("−");
        EditText valueInput = new EditText(this);
        valueInput.setSingleLine(true);
        valueInput.setSelectAllOnFocus(true);
        valueInput.setGravity(Gravity.CENTER);
        valueInput.setIncludeFontPadding(false);
        valueInput.setTextSize(14);
        valueInput.setTextColor(textColor());
        valueInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        valueInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        valueInput.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3)});
        valueInput.setPadding(dp(4), 0, dp(4), dp(1));
        valueInput.setBackground(border(panelColor(), lineColor(), 5));
        valueInput.setText(String.valueOf(intervalValue(target)));
        Button more = stepButton("+");
        Spinner unit = new Spinner(this);
        String[] units = {UNIT_MINUTES, UNIT_HOURS, UNIT_DAYS};
        ArrayAdapter<String> adapter = themedSpinnerAdapter(units);
        unit.setAdapter(adapter);
        unit.setSelection(Arrays.asList(units).indexOf(intervalUnit(target)));
        intervalRow.addView(less, new LinearLayout.LayoutParams(dp(38), dp(38)));
        addHorizontalGap(intervalRow, 4);
        intervalRow.addView(valueInput, new LinearLayout.LayoutParams(dp(54), dp(38)));
        addHorizontalGap(intervalRow, 4);
        intervalRow.addView(more, new LinearLayout.LayoutParams(dp(38), dp(38)));
        addHorizontalGap(intervalRow, 8);
        intervalRow.addView(unit, new LinearLayout.LayoutParams(dp(104), dp(44)));
        control.addView(intervalRow);
        parent.addView(control);

        enabled.setOnCheckedChangeListener((button, checked) -> {
            setAutomaticEnabled(target, checked);
            if (checked) {
                requestNotificationPermission();
                scheduleBackgroundPermissionPrompt(300L);
            }
            if (!checked && target.equals(automationTarget) && automaticRun) cancelAutomation();
            store.edit().remove("auto_last_" + target).apply();
            scheduleAllAutomaticUpdates(0L);
            syncBackgroundService();
        });
        less.setOnClickListener(v -> {
            setIntervalValue(target, Math.max(1, intervalValue(target) - 1));
            valueInput.setText(String.valueOf(intervalValue(target)));
            saveInterval(target);
        });
        more.setOnClickListener(v -> {
            setIntervalValue(target, Math.min(999, intervalValue(target) + 1));
            valueInput.setText(String.valueOf(intervalValue(target)));
            saveInterval(target);
        });
        valueInput.setOnFocusChangeListener((view, hasFocus) -> {
            if (!hasFocus) commitIntervalInput(valueInput, target, false);
        });
        valueInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return false;
            commitIntervalInput(valueInput, target, true);
            valueInput.clearFocus();
            android.view.inputmethod.InputMethodManager keyboard =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(valueInput.getWindowToken(), 0);
            return true;
        });
        final boolean[] unitInitialized = {false};
        unit.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (!unitInitialized[0]) {
                    unitInitialized[0] = true;
                    return;
                }
                if (units[position].equals(intervalUnit(target))) return;
                setIntervalUnit(target, units[position]);
                saveInterval(target);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    }

    private void commitIntervalInput(EditText input, String target, boolean showError) {
        int parsed;
        try {
            parsed = Integer.parseInt(input.getText().toString().trim());
        } catch (Exception ignored) {
            parsed = -1;
        }
        if (parsed < 1 || parsed > 999) {
            input.setText(String.valueOf(intervalValue(target)));
            if (showError) showToast("更新间隔请输入 1 到 999");
            return;
        }
        input.setText(String.valueOf(parsed));
        if (parsed == intervalValue(target)) return;
        setIntervalValue(target, parsed);
        saveInterval(target);
    }

    private boolean isAutomaticEnabled(String target) {
        if (NetworkFeeSync.TARGET.equals(target)) return store.getBoolean("auto_network_fee_enabled", true);
        if ("schedule".equals(target)) return autoScheduleEnabled;
        if ("electricity".equals(target)) return autoElectricityEnabled;
        if ("bus".equals(target)) return autoBusEnabled;
        return autoGradeEnabled;
    }

    private void setAutomaticEnabled(String target, boolean enabled) {
        if ("schedule".equals(target)) autoScheduleEnabled = enabled;
        else if ("electricity".equals(target)) autoElectricityEnabled = enabled;
        else if ("bus".equals(target)) autoBusEnabled = enabled;
        else if ("grades".equals(target)) autoGradeEnabled = enabled;
        store.edit().putBoolean("auto_" + target.replace("grades", "grade") + "_enabled", enabled).apply();
    }

    private int intervalValue(String target) {
        if (NetworkFeeSync.TARGET.equals(target)) return Math.max(1, store.getInt("network_fee_interval_value", 10));
        if ("schedule".equals(target)) return scheduleIntervalValue;
        if ("electricity".equals(target)) return electricityIntervalValue;
        if ("bus".equals(target)) return busIntervalValue;
        return gradeIntervalValue;
    }

    private void setIntervalValue(String target, int value) {
        if (NetworkFeeSync.TARGET.equals(target)) store.edit().putInt("network_fee_interval_value", value).apply();
        else if ("schedule".equals(target)) scheduleIntervalValue = value;
        else if ("electricity".equals(target)) electricityIntervalValue = value;
        else if ("bus".equals(target)) busIntervalValue = value;
        else gradeIntervalValue = value;
    }

    private String intervalUnit(String target) {
        if (NetworkFeeSync.TARGET.equals(target)) return loadIntervalUnit("network_fee_interval_unit", UNIT_MINUTES);
        if ("schedule".equals(target)) return scheduleIntervalUnit;
        if ("electricity".equals(target)) return electricityIntervalUnit;
        if ("bus".equals(target)) return busIntervalUnit;
        return gradeIntervalUnit;
    }

    private void setIntervalUnit(String target, String unit) {
        if (NetworkFeeSync.TARGET.equals(target)) store.edit().putString("network_fee_interval_unit", unit).apply();
        else if ("schedule".equals(target)) scheduleIntervalUnit = unit;
        else if ("electricity".equals(target)) electricityIntervalUnit = unit;
        else if ("bus".equals(target)) busIntervalUnit = unit;
        else gradeIntervalUnit = unit;
    }

    private void saveInterval(String target) {
        String prefix = target.equals("grades") ? "grade" : target;
        store.edit()
                .putInt(prefix + "_interval_value", intervalValue(target))
                .putString(prefix + "_interval_unit", intervalUnit(target))
                .remove("auto_last_" + target)
                .apply();
        scheduleAllAutomaticUpdates(0L);
        syncBackgroundService();
    }

    private long intervalMillis(String target) {
        long multiplier = UNIT_DAYS.equals(intervalUnit(target)) ? 86_400_000L
                : UNIT_HOURS.equals(intervalUnit(target)) ? 3_600_000L : 60_000L;
        return Math.max(1, intervalValue(target)) * multiplier;
    }

    private String loadIntervalUnit(String key, String fallback) {
        String value = store.getString(key, fallback);
        return UNIT_MINUTES.equals(value) || UNIT_HOURS.equals(value) || UNIT_DAYS.equals(value) ? value : fallback;
    }

    private double parseStoredDouble(String key, double fallback) {
        try {
            return Double.parseDouble(store.getString(key, Double.toString(fallback)));
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String automationLabel(String target) {
        if ("validate".equals(target)) return "账号";
        if ("schedule".equals(target)) return "课表";
        if ("electricity".equals(target)) return "电费";
        if ("bus".equals(target)) return "校车";
        return "成绩";
    }

    private void saveElectricityThreshold(EditText input) {
        Double parsed = parseDoubleOrNull(input.getText().toString());
        if (parsed == null || parsed < 0) {
            showToast("请输入有效报警余量");
            return;
        }
        electricityAlertThreshold = parsed;
        store.edit().putString("electricity_alert_threshold", Double.toString(parsed))
                .putBoolean("electricity_alert_active", false).apply();
        showToast("报警余量已保存");
        if (!Double.isNaN(electricityBalance)) updateElectricityAlert(electricityBalance);
    }

    private void updateElectricityAlert(double balance) {
        boolean active = store.getBoolean("electricity_alert_active", false);
        boolean low = electricityAlertEnabled && balance < electricityAlertThreshold;
        if (low && !active) {
            Intent intent = new Intent(this, MainActivity.class);
            PendingIntent pending = PendingIntent.getActivity(this, 2, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            android.app.Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(this, ELECTRICITY_CHANNEL)
                    : new android.app.Notification.Builder(this);
            builder.setSmallIcon(R.drawable.ic_launcher)
                    .setContentTitle("电费余额不足")
                    .setContentText("剩余 " + scoreDf.format(balance) + " 度，低于 " + scoreDf.format(electricityAlertThreshold) + " 度")
                    .setAutoCancel(true)
                    .setContentIntent(pending);
            getSystemService(NotificationManager.class).notify(1002, builder.build());
        }
        store.edit().putBoolean("electricity_alert_active", low).apply();
    }

    private boolean hasCredentials() {
        String[] credentials = readCredentials();
        return PortalSessionPolicy.isAvailable(store.getBoolean("credentials_verified", true),
                store.getBoolean("web_session_verified", false),
                !credentials[0].isEmpty() && !credentials[1].isEmpty());
    }

    private void bringAppToFront() {
        silentBoot = false;
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        if (manager != null) manager.moveTaskToFront(getTaskId(), ActivityManager.MOVE_TASK_WITH_HOME);
    }

    private String maskAccount(String account) {
        return account.length() <= 4 ? account : account.substring(0, 2) + "***" + account.substring(account.length() - 2);
    }

    private String loadAsset(String name) {
        try (InputStream input = getAssets().open(name); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return output.toString(StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            throw new IllegalStateException("Missing automation asset", e);
        }
    }

    private String dayLabel(int value) {
        String[] values = {"", "周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        return values[Math.max(1, Math.min(7, value))];
    }

    private class SafeClient extends WebViewClient {
        private final TextView statusView;

        SafeClient(TextView statusView) {
            this.statusView = statusView;
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            unifiedAuthTracker.record(url);
            injectBusIdentity(view, url);
            installBusErrorDialogGuard(view, url);
            super.onPageStarted(view, url, favicon);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            unifiedAuthTracker.record(url);
            injectBusIdentity(view, url);
            installBusErrorDialogGuard(view, url);
            super.onPageFinished(view, url);
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            unifiedAuthTracker.record(url);
            super.doUpdateVisitedHistory(view, url, isReload);
        }

        @Override
        public void onReceivedError(WebView view, android.webkit.WebResourceRequest request,
                                    android.webkit.WebResourceError error) {
            super.onReceivedError(view, request, error);
            if (request != null && request.isForMainFrame() && statusView != null) {
                CharSequence desc = error != null ? error.getDescription() : "";
                statusView.setText("页面加载失败，可点击右上角刷新" + (desc != null && desc.length() > 0 ? "（" + desc + "）" : ""));
            }
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
            String url = request != null && request.getUrl() != null ? request.getUrl().toString() : "";
            return shouldOverrideUrlLoading(view, url);
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            unifiedAuthTracker.record(url);
            try {
                String host = Uri.parse(url).getHost();
                if (host != null && (host.equals("nwpu.edu.cn") || host.endsWith(".nwpu.edu.cn"))) return false;
            } catch (Exception ignored) {}
            if (!automaticRun && !"bus".equals(automationTarget)) {
                showToast("已拦截非西工大页面");
            }
            return true;
        }
    }

    /** Seed localStorage.NO before the bus page runs its own initialization. */
    private void injectBusIdentity(WebView view, String url) {
        if (view == null || !"bus".equals(automationTarget)) return;
        try {
            String host = Uri.parse(url).getHost();
            if (host == null || !(host.equals("hq-bus.nwpu.edu.cn") || host.endsWith(".hq-bus.nwpu.edu.cn"))) return;
            String account = busIdentity();
            if (account.isEmpty()) return;
            String value = JSONObject.quote(account);
            view.evaluateJavascript("(function(){try{if(!localStorage.getItem('NO'))localStorage.setItem('NO',"
                    + value + ");window.__aoxiangBusNo=" + value + "}catch(e){}})();", null);
        } catch (Exception ignored) {}
    }

    /** Close the H5 app's Vant error dialog; API collection continues independently. */
    private void installBusErrorDialogGuard(WebView view, String url) {
        if (view == null || !"bus".equals(automationTarget)) return;
        try {
            String host = Uri.parse(url).getHost();
            if (host == null || !(host.equals("hq-bus.nwpu.edu.cn")
                    || host.endsWith(".hq-bus.nwpu.edu.cn"))) return;
            view.evaluateJavascript("(function(){"
                    + "if(window.__aoxiangBusDialogGuard)return;"
                    + "window.__aoxiangBusDialogGuard=1;"
                    + "var close=function(){"
                    + "document.querySelectorAll('.van-dialog,[role=dialog]').forEach(function(d){"
                    + "var t=(d.innerText||d.textContent||'').replace(/\\s/g,'');"
                    + "if(/用户不存在|工号不存在|未找到用户|未找到该用户|账号不存在/.test(t)){"
                    + "var b=d.querySelector('.van-dialog__confirm,.van-button');"
                    + "if(b)b.click();else d.remove();"
                    + "document.querySelectorAll('.van-overlay').forEach(function(o){o.remove()});"
                    + "}})};"
                    + "close();"
                    + "new MutationObserver(close).observe(document.documentElement||document,{childList:true,subtree:true});"
                    + "})();", null);
        } catch (Exception ignored) {}
    }

}
