package cn.nwpu.campus;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Presentation;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class BackgroundSyncService extends Service {
    private static final String TAG = "AoxiangAssistant";
    private static final String EDUCATION_SSO = "https://jwxt.nwpu.edu.cn/student/sso-login";
    private static final String STUDENT_PORTRAIT =
            "https://jwxt.nwpu.edu.cn/student/for-std/student-portrait";
    private static final String ELECTRICITY_HOME = "https://yktapp.nwpu.edu.cn/plat/shouyeUser";
    private static final String ELECTRICITY_SSO = "https://yktapp.nwpu.edu.cn/berserker-auth/cas/login/supwisdom?targetUrl=https%3A%2F%2Fyktapp.nwpu.edu.cn%2Fplat";
    private static final String BUS_SSO = "https://hq-bus.nwpu.edu.cn/h5/";
    private static final String CREDENTIAL_KEY = "campus_login_credentials";
    private static final String CREDENTIAL_FAILURE_COUNT = "credential_failure_count";
    private static final String INTERACTIVE_AUTH_REQUIRED = "interactive_auth_required";
    private static final String INTERACTIVE_AUTH_TARGET = "interactive_auth_target";
    private static final String PORTRAIT_GPA = "portrait_gpa";
    private static final String SERVICE_CHANNEL = "background_sync";
    private static final String GRADE_CHANNEL = "grade_updates";
    private static final String SCHEDULE_CHANNEL = "schedule_updates";
    private static final String ELECTRICITY_CHANNEL = "electricity_alerts";
    private static final String AUTHENTICATION_CHANNEL = "authentication";
    private static final int SERVICE_NOTIFICATION_ID = 1004;
    private static final long RETRY_DELAY_MS = 5 * 60_000L;
    private static final long PORTRAIT_TIMEOUT_MS = 15_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final UnifiedAuthTracker unifiedAuthTracker = new UnifiedAuthTracker();
    private SharedPreferences store;
    private FrameLayout webHost;
    private WebView web;
    private Presentation webPresentation;
    private VirtualDisplay webVirtualDisplay;
    private ImageReader webImageReader;
    private String script;
    private String apiScript;
    private String target;
    private Runnable collectTask;
    private boolean running;
    private boolean tokenScheduleAttempted;
    private PowerManager.WakeLock wakeLock;

    @Override public void onCreate() {
        super.onCreate();
        store = getSharedPreferences("campus_private", MODE_PRIVATE);
        createChannels();
        startForeground(SERVICE_NOTIFICATION_ID, serviceNotification("正在准备自动更新"));
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        if (power != null) {
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AoxiangAssistant:BackgroundSync");
            wakeLock.acquire(4 * 60_000L);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (running) return START_STICKY;
        if (MainActivity.isActivityVisible()) {
            BackgroundSyncScheduler.schedule(this, 60_000L);
            finishService();
            return START_NOT_STICKY;
        }
        BackgroundSyncScheduler.NextUpdate next = BackgroundSyncScheduler.nextUpdate(
                this, store, System.currentTimeMillis());
        if (next == null) {
            BackgroundSyncScheduler.cancel(this);
            finishService();
            return START_NOT_STICKY;
        }
        long now = System.currentTimeMillis();
        if (next.dueAt > now + 15_000L) {
            BackgroundSyncScheduler.schedule(this);
            finishService();
            return START_NOT_STICKY;
        }
        target = next.target;
        if ("electricity".equals(target) && SyncTimePolicy.isElectricitySettlementTime(now)) {
            BackgroundSyncScheduler.schedule(this);
            finishService();
            return START_NOT_STICKY;
        }
        running = true;
        // Preserve a retry wake if the process is killed during network collection.
        BackgroundSyncScheduler.schedule(this, RETRY_DELAY_MS);
        startForeground(SERVICE_NOTIFICATION_ID, serviceNotification("正在更新" + label(target)));
        if (BackgroundSyncScheduler.TARGET_BUS_REMINDER.equals(target)) {
            CampusReminderScheduler.syncAndSchedule(this);
            BackgroundSyncScheduler.schedule(this);
            finishService();
            return START_NOT_STICKY;
        }
        beginCollection();
        return START_STICKY;
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        // Some vendor ROMs stop an app's process when its task is swiped away.
        // Keep an alarm armed so the receiver can recreate this service later.
        BackgroundSyncScheduler.schedule(this, RETRY_DELAY_MS);
        super.onTaskRemoved(rootIntent);
    }

    @Override public void onDestroy() {
        destroyWebView();
        releaseWakeLock();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void beginCollection() {
        if (NetworkFeeSync.TARGET.equals(target)) {
            new Thread(() -> {
                NetworkFeeSync.Result result = NetworkFeeSync.fetch(store);
                handler.post(() -> {
                    if (!running) return;
                    if (!store.getBoolean(NetworkFeeSync.KEY_READY, false)) {
                        finishService();
                        return;
                    }
                    if (result.success()) {
                        NetworkFeeSync.save(this, store, result.balance);
                    } else if (result.loginRequired) {
                        store.edit().putBoolean(NetworkFeeSync.KEY_READY, false).apply();
                    }
                    // Failed network requests must not starve the other update targets.
                    long attemptedAt = System.currentTimeMillis();
                    SharedPreferences.Editor timeEditor = store.edit()
                            .putLong("auto_last_" + target, attemptedAt);
                    if (result.success()) timeEditor.putLong("last_success_" + target, attemptedAt);
                    timeEditor.apply();
                    finishAttempt(result.success());
                });
            }, "AoxiangNetworkFeeSync").start();
            return;
        }
        if ("schedule".equals(target) && !tokenScheduleAttempted
                && AxxtSession.hasUsableToken(this, store)
                && !ExamStorage.needsWebRefresh(store, System.currentTimeMillis())) {
            tokenScheduleAttempted = true;
            ScheduleModels.Semester localSemester = null;
            List<ScheduleModels.Semester> savedSemesters = ScheduleStorage.loadSemesters(store);
            String selectedId = ScheduleStorage.loadSelectedSemester(store);
            for (ScheduleModels.Semester semester : savedSemesters) {
                if (semester.id.equals(selectedId)) {
                    localSemester = semester;
                    break;
                }
            }
            final ScheduleModels.Semester selectedSemester = localSemester;
                new Thread(() -> {
                AxxtSession.ScheduleResult result = AxxtSession.fetchSchedule(
                        this, store, selectedSemester);
                handler.post(() -> {
                    if (!running) return;
                    if (result.success()) {
                        // 长会话直连只覆盖课表，考试数据由 WebView 采集链路补充。
                        saveSchedule(result.payload, null, "", false);
                    } else {
                        Log.w(TAG, "Background long session schedule failed, falling back: "
                                + result.error);
                        beginCollection();
                    }
                });
            }, "AoxiangAxxtSchedule").start();
            return;
        }
        beginWebViewCollection();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void beginWebViewCollection() {
        unifiedAuthTracker.reset();
        String[] credentials = readCredentials();
        if (!PortalSessionPolicy.isAvailable(
                store.getBoolean("credentials_verified", true),
                store.getBoolean("web_session_verified", false),
                !credentials[0].isEmpty() && !credentials[1].isEmpty())) {
            finishAttempt(false);
            return;
        }
        script = loadAsset("auto_collect.js");
        apiScript = loadAsset("api_collect.js");
        prepareHeadlessDisplay();
        web = new WebView(webPresentation == null ? this : webPresentation.getContext());
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        // CAS authentication crosses the uis.nwpu.edu.cn and target service
        // domains. Explicitly allow those cookies in the headless WebView.
        cookies.setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                unifiedAuthTracker.record(url);
                String fallback = !credentials[0].isEmpty()
                        ? credentials[0] : AxxtSession.readAccountFromToken(BackgroundSyncService.this, store);
                injectBusIdentity(view, url, BusStorage.resolveIdentity(store, fallback));
                super.onPageStarted(view, url, favicon);
            }

            @Override public void onPageFinished(WebView view, String url) {
                unifiedAuthTracker.record(url);
                String fallback = !credentials[0].isEmpty()
                        ? credentials[0] : AxxtSession.readAccountFromToken(BackgroundSyncService.this, store);
                injectBusIdentity(view, url, BusStorage.resolveIdentity(store, fallback));
                layoutHeadlessWebView();
                super.onPageFinished(view, url);
            }

            @Override public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                unifiedAuthTracker.record(url);
                super.doUpdateVisitedHistory(view, url, isReload);
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                unifiedAuthTracker.record(url);
                try {
                    String host = Uri.parse(url).getHost();
                    return host == null || !(host.equals("nwpu.edu.cn") || host.endsWith(".nwpu.edu.cn"));
                } catch (Exception ignored) {
                    return true;
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsAlert(WebView view, String url, String message,
                    JsResult result) {
                if (message != null
                        && message.matches(".*(用户不存在|工号不存在|未找到用户|未找到该用户|账号不存在).*$")) {
                    result.cancel();
                    return true;
                }
                return super.onJsAlert(view, url, message, result);
            }
        });
        attachHeadlessWebView();
        web.onResume();
        web.resumeTimers();
        startCollector(credentials);
        String serviceUrl = "bus".equals(target) ? BUS_SSO
                : "electricity".equals(target) ? ELECTRICITY_SSO : EDUCATION_SSO;
        web.loadUrl(AxxtSession.authenticatedServiceUrl(this, store, serviceUrl));
    }

    /**
     * The bus H5 page reads localStorage.NO during its own startup, before the
     * collector script gets a chance to run. Seed the current account at the
     * earliest WebView callbacks so that the page's first request uses it too.
     */
    private void injectBusIdentity(WebView view, String url, String account) {
        if (view == null || !"bus".equals(target) || account == null || account.trim().isEmpty()) return;
        try {
            String host = Uri.parse(url).getHost();
            if (host == null || !(host.equals("hq-bus.nwpu.edu.cn") || host.endsWith(".hq-bus.nwpu.edu.cn"))) return;
            String value = JSONObject.quote(account.trim());
            view.evaluateJavascript("(function(){try{if(!localStorage.getItem('NO'))localStorage.setItem('NO',"
                    + value + ");window.__aoxiangBusNo=" + value + "}catch(e){}})();", null);
        } catch (Exception ignored) {}
    }

    private void startCollector(String[] credentials) {
        final int[] attempts = {0};
        final long[] gradeReadyAt = {0L};
        final long[] portraitStartedAt = {0L};
        final long[] navigationCooldownUntil = {0L};
        final long[] credentialsSubmittedAt = {0L};
        final boolean[] credentialsSubmitted = {false};
        final int[] authRequiredStreak = {0};
        final JSONArray[] collectedGradeRows = {null};
        final Object[] collectedRankResponse = {null};
        final long busApiReadyAt = "bus".equals(target)
                ? System.currentTimeMillis() + 5000L : 0L;
        collectTask = new Runnable() {
            @Override public void run() {
                if (!running || web == null) return;
                unifiedAuthTracker.record(web.getUrl());
                if (collectedGradeRows[0] != null && portraitStartedAt[0] > 0L
                        && System.currentTimeMillis() - portraitStartedAt[0] >= PORTRAIT_TIMEOUT_MS) {
                    saveGrades(collectedGradeRows[0], Double.NaN, collectedRankResponse[0]);
                    return;
                }
                if (++attempts[0] > 180) {
                    finishAttempt(false);
                    return;
                }
                if (web.getProgress() < 60) {
                    handler.postDelayed(this, 1000L);
                    return;
                }
                if ("bus".equals(target) && System.currentTimeMillis() < busApiReadyAt) {
                    handler.postDelayed(this, 1000L);
                    return;
                }
                layoutHeadlessWebView();
                String source = script.replace("__MODE__", target)
                        .replace("__ALLOW_NAV__", Boolean.toString(System.currentTimeMillis() >= navigationCooldownUntil[0]))
                        .replace("__AUTH_EXITED__", Boolean.toString(unifiedAuthTracker.hasExited()))
                        .replace("__USERNAME__", JSONObject.quote(credentials[0]))
                        .replace("__PASSWORD__", JSONObject.quote(credentials[1]))
                        .replace("__SMS_CODE__", JSONObject.quote(""))
                        .replace("__AXXT_TOKEN__", JSONObject.quote(AxxtSession.readUsableToken(BackgroundSyncService.this, store)))
                        .replace("__CAN_AUTOFILL__", Boolean.toString(!credentialsSubmitted[0]))
                        .replace("__CAN_FILL_SMS__", "false")
                        .replace("__HEADLESS__", "true");
                final String legacySource = source;
                android.webkit.ValueCallback<String> resultHandler = result -> {
                    if (!running) return;
                    try {
                        String raw = new JSONArray("[" + result + "]").getString(0);
                        JSONObject payload = new JSONObject(raw);
                        String phase = payload.optString("phase");
                        // 锁定后不要再走普通重试流程，后台任务到此为止。
                        if ("account_locked".equals(phase)) {
                            handleAccountLocked();
                            return;
                        }
                        if ("credentials_pending".equals(phase)) {
                            if (AuthenticationPolicy.shouldWaitForCredentialRedirect(
                                    phase, credentialsSubmittedAt[0], System.currentTimeMillis())) {
                                if (running) handler.postDelayed(this, 1000L);
                                return;
                            }
                            phase = "credentials_required";
                        }
                        if (AuthenticationPolicy.requiresInteractiveCollectionLogin(target, phase)) {
                            if ("credentials_required".equals(phase) && ++authRequiredStreak[0] < 2) {
                                if (running) handler.postDelayed(this, 1000L);
                                return;
                            }
                            authRequiredStreak[0] = 0;
                            requireInteractiveLogin();
                            return;
                        }
                        authRequiredStreak[0] = 0;
                        if ("credentials_submitting".equals(phase)) {
                            credentialsSubmitted[0] = true;
                            credentialsSubmittedAt[0] = System.currentTimeMillis();
                        } else if ("clicked".equals(phase)) {
                            navigationCooldownUntil[0] = System.currentTimeMillis() + 2500L;
                        } else if ("page".equals(phase)) {
                            navigationCooldownUntil[0] = System.currentTimeMillis() + 1500L;
                        } else if ("target_error".equals(phase)) {
                            finishAttempt(false);
                            return;
                        } else if ("grade_api_raw".equals(phase) && "grades".equals(target)) {
                            if (!payload.optBoolean("complete", true)) {
                                // Never overwrite a complete local transcript with a
                                // partial response, which would create false updates.
                                finishAttempt(false);
                                return;
                            }
                            JSONArray gradeResponses = payload.optJSONArray("gradeResponses");
                            JSONArray rows = PortalApiParsers.gradeRows(gradeResponses);
                            if (rows.length() > 0) {
                                String code = BusStorage.cleanIdentity(payload.opt("studentCode"));
                                if (!code.isEmpty()) BusStorage.rememberIdentity(store, code);
                                else BusStorage.rememberFallbackIdentity(store, payload.opt("studentId"));
                            }
                            double gpa = PortalApiParsers.gpa(payload.optJSONObject("gpaResponse"));
                            if (rows.length() > 0) {
                                StudentProfile.fillFromGrades(store, payload);
                                if (!Double.isNaN(gpa)) {
                                    saveGrades(rows, gpa, payload.opt("rankResponse"));
                                } else {
                                    // Keep the API grade rows and use the portrait page as the
                                    // fallback source when getMyGpa is empty for this account.
                                    collectedGradeRows[0] = rows;
                                    collectedRankResponse[0] = payload.opt("rankResponse");
                                    portraitStartedAt[0] = System.currentTimeMillis();
                                    navigationCooldownUntil[0] = System.currentTimeMillis() + 2000L;
                                    web.loadUrl(STUDENT_PORTRAIT);
                                    if (running) handler.postDelayed(this, 1000L);
                                }
                                return;
                            }
                        } else if ("schedule_api_raw".equals(phase) && "schedule".equals(target)) {
                            JSONObject semester = payload.optJSONObject("semester");
                            JSONArray examRows = payload.optJSONArray("examRows");
                            String examSemesterId = "";
                            if (semester != null) {
                                examSemesterId = semester.optString("id", "").trim();
                                if (examSemesterId.isEmpty()) examSemesterId = semester.optString("code", "").trim();
                            }
                            if (examSemesterId.isEmpty()) examSemesterId = "current";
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
                            JSONArray parsedSemesters = schedulePayload.optJSONArray("semesters");
                            Log.i(TAG, "Background schedule sync semesters="
                                    + (parsedSemesters == null ? 0 : parsedSemesters.length())
                                    + " exams=" + (examRows == null ? "null" : examRows.length())
                                    + " diag=" + payload.optString("examDiag", ""));
                            saveSchedule(schedulePayload, examRows, examSemesterId, false);
                            return;
                        } else if ("electricity_api_raw".equals(phase) && "electricity".equals(target)) {
                            double balance = PortalApiParsers.electricityBalance(payload.optJSONObject("response"));
                            if (!Double.isNaN(balance) && balance >= 0.0) {
                                saveElectricity(balance);
                                return;
                            }
                        } else if ("bus_api_raw".equals(phase) && "bus".equals(target)) {
                            saveBus(payload);
                            return;
                        } else if ("data".equals(phase) && "grades".equals(target)) {
                            if (gradeReadyAt[0] == 0L) gradeReadyAt[0] = System.currentTimeMillis() + 5000L;
                            if (System.currentTimeMillis() >= gradeReadyAt[0]
                                    && collectedGradeRows[0] == null) {
                                JSONArray rows = payload.optJSONArray("rows");
                                if (rows != null && rows.length() > 0) {
                                    if (!GradeNotificationGate.coversSavedCourses(store.getString("grades", "[]"), rows)) {
                                        finishAttempt(false);
                                        return;
                                    }
                                    collectedGradeRows[0] = rows;
                                    navigationCooldownUntil[0] = System.currentTimeMillis() + 2000L;
                                    portraitStartedAt[0] = System.currentTimeMillis();
                                    web.loadUrl(STUDENT_PORTRAIT);
                                }
                            }
                        } else if ("portrait_data".equals(phase) && "grades".equals(target)
                                && collectedGradeRows[0] != null) {
                            double gpa = payload.optDouble("gpa", Double.NaN);
                            if (!Double.isNaN(gpa)) {
                                saveGrades(collectedGradeRows[0], gpa, collectedRankResponse[0]);
                                return;
                            }
                        } else if ("schedule_data".equals(phase) && "schedule".equals(target)) {
                            // 页面回退采集不包含考试数据，保留已有考试安排。
                            saveSchedule(payload.optJSONObject("payload"), null, "", true);
                            return;
                        } else if ("electricity_data".equals(phase) && "electricity".equals(target)) {
                            saveElectricity(payload.optDouble("balance", Double.NaN));
                            return;
                        }
                    } catch (Exception ignored) {}
                    if (running) handler.postDelayed(this, 1000L);
                };
        String busFallback = !credentials[0].isEmpty()
                ? credentials[0] : AxxtSession.readAccountFromToken(BackgroundSyncService.this, store);
        if (!apiScript.isEmpty()) {
                    String apiSource = apiScript.replace("__MODE__", target)
                            .replace("__NEEDS_PROFILE__", Boolean.toString(StudentProfile.missing(store)))
                            .replace("__BUS_NO__", JSONObject.quote(
                                    BusStorage.resolveIdentity(store, busFallback)))
                            .replace("__AXXT_TOKEN__", JSONObject.quote(AxxtSession.readUsableToken(BackgroundSyncService.this, store)))
                            .replace("__ALLOW_NAV__", Boolean.toString(
                                    System.currentTimeMillis() >= navigationCooldownUntil[0]));
                    web.evaluateJavascript(apiSource, apiResult -> {
                        if (!running) return;
                        try {
                            String apiRaw = new JSONArray("[" + apiResult + "]").getString(0);
                            JSONObject apiPayload = new JSONObject(apiRaw);
                            String apiPhase = apiPayload.optString("phase");
                            if (PortalApiParsers.useApiResult(target, apiPhase)) {
                                resultHandler.onReceiveValue(apiResult);
                                return;
                            }
                        } catch (Exception ignored) {}
                        if (running) web.evaluateJavascript(legacySource, resultHandler);
                    });
                } else {
                    web.evaluateJavascript(legacySource, resultHandler);
                }
            }
        };
        handler.postDelayed(collectTask, 700L);
    }

    private void saveGrades(JSONArray rows, double gpa, Object rankResponse) {
        if (rows == null) {
            finishAttempt(false);
            return;
        }
        List<GradeRecord> records = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONArray row = rows.optJSONArray(i);
            if (row == null || row.length() < 4) continue;
            records.add(GradeRecord.from(row));
        }
        records = GradeRecord.keepHighest(records);
        JSONObject rankMap = PortalApiParsers.classRanks(rankResponse);
        if (rankMap != null) GradeRankStorage.save(store, rankMap);
        if (records.isEmpty()) {
            finishAttempt(false);
            return;
        }
        String previous = store.getString("grades", "");
        List<GradeRecord> before = new ArrayList<>();
        try {
            JSONArray saved = new JSONArray(previous);
            for (int i = 0; i < saved.length(); i++) before.add(GradeRecord.from(saved.getJSONObject(i)));
        } catch (Exception malformed) { before.clear(); }
        GradeRecord.mergeChronology(before, records, System.currentTimeMillis());
        JSONArray updated = new JSONArray();
        for (GradeRecord record : records) updated.put(record.json());
        List<String> changedCourses = GradeNotificationGate.changes(before, records);
        SharedPreferences.Editor editor = store.edit().putString("grades", updated.toString());
        if (!Double.isNaN(gpa)) editor.putString(PORTRAIT_GPA, Double.toString(gpa));
        editor.apply();
        ScheduleWidgetUpdater.updateAll(this);
        DataUpdateSignal.publish(this, DataUpdateSignal.TARGET_GRADES);
        markCredentialsVerified();
        if (GradeNotificationGate.claim(store, records) && !changedCourses.isEmpty()
                && store.getBoolean("grade_update_notification_enabled", true)) {
            sendChangeNotification(true, changedCourses);
        }
        finishAttempt(true);
    }

    private void saveSchedule(JSONObject payload, JSONArray examRows, String examSemesterId, boolean pageOnly) {
        if (payload == null) {
            finishAttempt(false);
            return;
        }
        ScheduleImport.ParsedData parsed = ScheduleImport.parsePayload(payload);
        List<ScheduleModels.Semester> semesters = ScheduleStorage.loadSemesters(store);
        List<ScheduleModels.Course> courses = ScheduleStorage.loadCourses(store);
        List<UpdateDiff.Item> previousItems = UpdateDiff.scheduleItems(courses);
        int importedCount = 0;
        String primaryImportedId = "";
        String fallbackImportedId = "";
        boolean importedEmptySchedule = false;

        for (ScheduleImport.RawSemester rawSemester : parsed.semesters) {
            List<ScheduleModels.Course> imported = ScheduleImport.convertToCourses(
                    parsed.courses, "", rawSemester.dataSemester);
            boolean isPrimary = !parsed.primaryDataSemester.isEmpty()
                    && parsed.primaryDataSemester.equals(rawSemester.dataSemester);
            if (imported.isEmpty()) {
                if (isPrimary && !pageOnly) {
                    int index = ScheduleImport.findSemesterIndex(semesters, rawSemester);
                    ScheduleModels.Semester semester;
                    if (index >= 0) {
                        semester = semesters.get(index);
                        ScheduleImport.updateTerm(semester, rawSemester, new ArrayList<>());
                    } else {
                        semester = ScheduleImport.createImportedSemester(rawSemester, new ArrayList<>());
                        semesters.add(semester);
                    }
                    primaryImportedId = semester.id;
                    importedEmptySchedule = true;
                }
                continue;
            }
            int index = ScheduleImport.findSemesterIndex(semesters, rawSemester);
            ScheduleModels.Semester semester;
            if (index >= 0) {
                semester = semesters.get(index);
                ScheduleImport.updateTerm(semester, rawSemester, imported);
            } else {
                semester = ScheduleImport.createImportedSemester(rawSemester, imported);
                semesters.add(semester);
            }
            ScheduleImport.mergeCourses(courses, semester.id, imported, pageOnly);
            if (isPrimary) primaryImportedId = semester.id;
            fallbackImportedId = semester.id;
            importedCount += imported.size();
        }
        if (importedCount == 0 && !parsed.courses.isEmpty()) {
            ScheduleModels.Semester semester = ScheduleImport.createImportedSemester(parsed.semesters.get(0), new ArrayList<>());
            List<ScheduleModels.Course> imported = ScheduleImport.convertToCourses(parsed.courses, semester.id, "");
            if (!imported.isEmpty()) {
                semesters.add(semester);
                courses.addAll(imported);
                fallbackImportedId = semester.id;
                importedCount = imported.size();
            }
        }
        if (!pageOnly && importedCount == 0 && !importedEmptySchedule && !parsed.semesters.isEmpty()) {
            ScheduleImport.RawSemester rawSemester = parsed.semesters.get(0);
            int index = ScheduleImport.findSemesterIndex(semesters, rawSemester);
            ScheduleModels.Semester semester;
            if (index >= 0) {
                semester = semesters.get(index);
                ScheduleImport.updateTerm(semester, rawSemester, new ArrayList<>());
            } else {
                semester = ScheduleImport.createImportedSemester(rawSemester, new ArrayList<>());
                semesters.add(semester);
            }
            primaryImportedId = semester.id;
            importedEmptySchedule = true;
        }
        if (importedCount > 0 || importedEmptySchedule) {
            ScheduleImport.sortSemesters(semesters);
            StudentProfile.updateFromSchedule(store, payload);
            String code = BusStorage.cleanIdentity(payload.opt("studentCode"));
            if (!code.isEmpty()) BusStorage.rememberIdentity(store, code);
            else BusStorage.rememberFallbackIdentity(store, payload.opt("studentId"));
            List<String> changedCourses = UpdateDiff.changedNames(
                    previousItems, UpdateDiff.scheduleItems(courses));
            ScheduleStorage.saveSemesters(store, semesters);
            ScheduleStorage.saveCourses(store, courses);
            String targetSelectedId = !primaryImportedId.isEmpty() ? primaryImportedId : fallbackImportedId;
            if (!targetSelectedId.isEmpty()) ScheduleStorage.saveSelectedSemester(store, targetSelectedId);
            ScheduleWidgetUpdater.updateAll(this);
            DataUpdateSignal.publish(this, DataUpdateSignal.TARGET_SCHEDULE);
            if (!changedCourses.isEmpty() && store.getBoolean("schedule_update_notification_enabled", true)) {
                sendChangeNotification(false, changedCourses);
            }
            markCredentialsVerified();
        }
        applyExamUpdate(examRows, examSemesterId);
        CampusReminderScheduler.syncAndSchedule(this);
        finishAttempt(importedCount > 0 || importedEmptySchedule);
    }

    /**
     * 保存考试安排。行数组缺失（本次未取得页面）时保留旧数据；为空数组时
     * 覆盖为空列表，表示当前没有考试安排。
     */
    private void applyExamUpdate(JSONArray examRows, String semesterId) {
        if (examRows == null) return;
        ExamStorage.saveRows(store, examRows, semesterId);
        ScheduleWidgetUpdater.updateAll(this);
    }

    private void normalizeSemesterDates(ScheduleModels.Semester semester) {
        try {
            java.time.LocalDate start = ScheduleUtils.mondayOnOrBefore(
                    java.time.LocalDate.parse(semester.startDate));
            semester.startDate = start.toString();
            semester.endDate = start.plusWeeks(Math.max(1, semester.weekCount))
                    .minusDays(1).toString();
        } catch (Exception ignored) {
            java.time.LocalDate start = ScheduleUtils.mondayOnOrBefore(java.time.LocalDate.now());
            semester.startDate = start.toString();
            semester.endDate = start.plusWeeks(Math.max(1, semester.weekCount))
                    .minusDays(1).toString();
        }
    }

    private void saveElectricity(double balance) {
        boolean valid = !Double.isNaN(balance) && balance >= 0.0;
        if (valid) {
            store.edit().putString("electricity_balance", Double.toString(balance))
                    .putString("electricity_balance_source", ELECTRICITY_HOME).apply();
            ScheduleWidgetUpdater.updateAll(this);
            DataUpdateSignal.publish(this, DataUpdateSignal.TARGET_ELECTRICITY);
            updateElectricityAlert(balance);
            markCredentialsVerified();
        }
        finishAttempt(valid);
    }

    private void saveBus(JSONObject payload) {
        BusSyncData.Result result = BusSyncData.merge(payload, BusStorage.load(store),
                System.currentTimeMillis(), java.time.LocalDate.now());
        if (!result.hasUpdate()) {
            finishAttempt(false);
            return;
        }
        BusNotifications.notifyChanges(this, store, result.snapshot, System.currentTimeMillis());
        BusStorage.save(store, result.snapshot);
        if (result.reservationsComplete) {
            BusStorage.saveStatuses(store, result.snapshot.reservations);
        }
        String no = payload.optString("no", "").trim();
        SharedPreferences.Editor editor = store.edit()
                .putLong(BusStorage.KEY_LAST_SYNC, result.snapshot.updatedAt);
        if (!no.isEmpty()) editor.putString(BusStorage.KEY_NO, no);
        editor.apply();
        CampusReminderScheduler.syncAndSchedule(this);
        DataUpdateSignal.publish(this, DataUpdateSignal.TARGET_BUS);
        markCredentialsVerified();
        finishAttempt(true);
    }

    private void finishAttempt(boolean success) {
        if (!running) return;
        if (success) {
            long now = System.currentTimeMillis();
            store.edit().putLong("auto_last_" + target, now)
                    .putLong("last_success_" + target, now).apply();
            BackgroundSyncScheduler.schedule(this);
        } else {
            BackgroundSyncScheduler.schedule(this, RETRY_DELAY_MS);
        }
        finishService();
    }

    private void finishService() {
        running = false;
        destroyWebView();
        releaseWakeLock();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        wakeLock = null;
    }

    private void prepareHeadlessDisplay() {
        int width = Math.max(360, getResources().getDisplayMetrics().widthPixels);
        int height = Math.max(640, getResources().getDisplayMetrics().heightPixels);
        int density = Math.max(160, getResources().getDisplayMetrics().densityDpi);
        try {
            webImageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
            webImageReader.setOnImageAvailableListener(reader -> {
                Image image = null;
                try {
                    image = reader.acquireLatestImage();
                } catch (Exception ignored) {
                } finally {
                    if (image != null) image.close();
                }
            }, handler);
            DisplayManager displays = (DisplayManager) getSystemService(DISPLAY_SERVICE);
            if (displays == null) throw new IllegalStateException("Display service unavailable");
            int flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                    | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION;
            webVirtualDisplay = displays.createVirtualDisplay("AoxiangBackgroundWeb", width, height,
                    density, webImageReader.getSurface(), flags);
            if (webVirtualDisplay == null || webVirtualDisplay.getDisplay() == null) {
                throw new IllegalStateException("Virtual display unavailable");
            }
            webPresentation = new Presentation(this, webVirtualDisplay.getDisplay());
            webPresentation.setCancelable(false);
        } catch (Exception ignored) {
            releaseHeadlessDisplay();
        }
    }

    private void attachHeadlessWebView() {
        if (webPresentation != null) {
            try {
                webHost = new FrameLayout(webPresentation.getContext());
                webHost.addView(web, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                webPresentation.setContentView(webHost);
                webPresentation.show();
                layoutHeadlessWebView();
                return;
            } catch (Exception ignored) {
                if (web != null && web.getParent() instanceof ViewGroup) {
                    ((ViewGroup) web.getParent()).removeView(web);
                }
                releaseHeadlessDisplay();
            }
        }
        webHost = new FrameLayout(this);
        webHost.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        layoutHeadlessWebView();
    }

    private void releaseHeadlessDisplay() {
        if (webPresentation != null) {
            try {
                webPresentation.dismiss();
            } catch (Exception ignored) {}
            webPresentation = null;
        }
        if (webVirtualDisplay != null) {
            webVirtualDisplay.release();
            webVirtualDisplay = null;
        }
        if (webImageReader != null) {
            webImageReader.close();
            webImageReader = null;
        }
    }

    private void layoutHeadlessWebView() {
        if (web == null || webHost == null) return;
        int width = Math.max(360, getResources().getDisplayMetrics().widthPixels);
        int height = Math.max(640, getResources().getDisplayMetrics().heightPixels);
        int widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY);
        webHost.measure(widthSpec, heightSpec);
        webHost.layout(0, 0, width, height);
        web.measure(widthSpec, heightSpec);
        web.layout(0, 0, width, height);
    }

    private void destroyWebView() {
        if (collectTask != null) handler.removeCallbacks(collectTask);
        collectTask = null;
        if (web != null) {
            web.onPause();
            web.stopLoading();
            if (web.getParent() instanceof ViewGroup) {
                ((ViewGroup) web.getParent()).removeView(web);
            }
            web.destroy();
            web = null;
        }
        webHost = null;
        releaseHeadlessDisplay();
        unifiedAuthTracker.reset();
    }

    private int findSemesterIndex(List<ScheduleModels.Semester> semesters, String name) {
        for (int i = 0; i < semesters.size(); i++) {
            if (semesters.get(i).name.equals(name)) return i;
        }
        return -1;
    }

    private void sendChangeNotification(boolean grades, List<String> changedCourses) {
        Intent intent = new Intent(this, MainActivity.class).putExtra("start_tab", grades ? 2 : 1);
        PendingIntent pending = PendingIntent.getActivity(this, grades ? 0 : 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String channel = grades ? GRADE_CHANNEL : SCHEDULE_CHANNEL;
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, channel) : new Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(grades ? "成绩有更新" : "课表有更新")
                .setContentText(UpdateDiff.notificationText(changedCourses, grades))
                .setAutoCancel(true).setContentIntent(pending);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(grades ? 1001 : 1003, builder.build());
    }

    private void sendAuthenticationNotification(String message) {
        Intent intent = new Intent(this, MainActivity.class).putExtra("start_tab", 4);
        PendingIntent pending = PendingIntent.getActivity(this, 6, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, AUTHENTICATION_CHANNEL) : new Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("登录验证失败")
                .setContentText(message)
                .setAutoCancel(true)
                .setContentIntent(pending);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(1006, builder.build());
    }

    /**
     * 锁定后把状态落盘：关掉自动更新、把凭据标记为未验证，
     * 发一条通知再停服务。用户要先去官方渠道解锁，才能重新登录。
     */
    private void handleAccountLocked() {
        store.edit()
                .putBoolean("credentials_verified", false)
                .putBoolean(INTERACTIVE_AUTH_REQUIRED, true)
                .putString(INTERACTIVE_AUTH_TARGET, target == null ? "validate" : target)
                .putBoolean("auto_grade_enabled", false)
                .putBoolean("auto_schedule_enabled", false)
                .putBoolean("auto_electricity_enabled", false)
                .putBoolean("auto_bus_enabled", false)
                .apply();
        BackgroundSyncScheduler.cancel(this);
        sendAuthenticationNotification("账号已被锁定，自动更新已暂停，请等待解锁后用官方 App 登录");
        running = false;
        destroyWebView();
        releaseWakeLock();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void requireInteractiveLogin() {
        if (!AuthenticationPolicy.shouldInvalidateGlobalSession(
                target, store.getBoolean("web_session_verified", false))) {
            Log.w(TAG, "Auxiliary target " + target + " needs CAS auth in background; keeping primary session");
            finishAttempt(false);
            return;
        }
        store.edit()
                .putBoolean("credentials_verified", false)
                .putBoolean(INTERACTIVE_AUTH_REQUIRED, true)
                .putString(INTERACTIVE_AUTH_TARGET, target == null ? "validate" : target)
                .apply();
        sendAuthenticationNotification("自动更新需要统一认证，请打开翱翔助手完成登录");
        finishAttempt(false);
    }

    private void markCredentialsVerified() {
        CookieManager.getInstance().flush();
        store.edit().putBoolean("credentials_verified", true)
                .putInt(CREDENTIAL_FAILURE_COUNT, 0)
                .remove(INTERACTIVE_AUTH_REQUIRED)
                .remove(INTERACTIVE_AUTH_TARGET)
                .apply();
    }

    private void updateElectricityAlert(double balance) {
        boolean enabled = store.getBoolean("electricity_alert_enabled", true);
        double threshold = parseNumber(store.getString("electricity_alert_threshold", "20"), 20.0);
        boolean active = store.getBoolean("electricity_alert_active", false);
        boolean low = enabled && balance < threshold;
        if (low && !active) {
            Intent intent = new Intent(this, MainActivity.class);
            PendingIntent pending = PendingIntent.getActivity(this, 2, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, ELECTRICITY_CHANNEL) : new Notification.Builder(this);
            builder.setSmallIcon(R.drawable.ic_launcher).setContentTitle("电费余额不足")
                    .setContentText("剩余 " + new DecimalFormat("0.00").format(balance)
                            + " 度，低于 " + new DecimalFormat("0.00").format(threshold) + " 度")
                    .setAutoCancel(true).setContentIntent(pending);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.notify(1002, builder.build());
        }
        store.edit().putBoolean("electricity_alert_active", low).apply();
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel service = new NotificationChannel(SERVICE_CHANNEL, "后台同步", NotificationManager.IMPORTANCE_LOW);
        service.setDescription("数据更新期间显示同步状态");
        service.setShowBadge(false);
        manager.createNotificationChannel(service);
        manager.createNotificationChannel(channel(GRADE_CHANNEL, "成绩更新", "检测到成绩变化时通知"));
        manager.createNotificationChannel(channel(SCHEDULE_CHANNEL, "课表更新", "检测到课表变化时通知"));
        manager.createNotificationChannel(channel(ELECTRICITY_CHANNEL, "电费提醒", "剩余电费低于设定余量时通知"));
        manager.createNotificationChannel(channel(AUTHENTICATION_CHANNEL, "登录验证", "登录密码或验证码需要重新验证时通知"));
        BusNotifications.ensureChannel(this);
    }

    private NotificationChannel channel(String id, String name, String description) {
        NotificationChannel channel = new NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(description);
        return channel;
    }

    private Notification serviceNotification(String status) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 4, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, SERVICE_CHANNEL) : new Notification.Builder(this);
        return builder.setSmallIcon(R.drawable.ic_launcher).setContentTitle("翱翔助手")
                .setContentText(status).setCategory(Notification.CATEGORY_SERVICE)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setContentIntent(pending).build();
    }

    private String[] readCredentials() {
        try {
            String value = store.getString("login_credentials", "");
            if (value == null || value.isEmpty()) return new String[]{"", ""};
            String[] parts = value.split(":", 2);
            if (parts.length != 2) return new String[]{"", ""};
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, credentialKey(),
                    new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            String decoded = new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
            String[] account = decoded.split("\n", 2);
            return account.length == 2 ? account : new String[]{"", ""};
        } catch (Exception ignored) {
            return new String[]{"", ""};
        }
    }

    private SecretKey credentialKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (!keyStore.containsAlias(CREDENTIAL_KEY)) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(CREDENTIAL_KEY,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        return ((KeyStore.SecretKeyEntry) keyStore.getEntry(CREDENTIAL_KEY, null)).getSecretKey();
    }

    private String loadAsset(String name) {
        try (InputStream input = getAssets().open(name); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return output.toString(StandardCharsets.UTF_8.name());
        } catch (Exception error) {
            return "";
        }
    }

    private void putNullableNumber(JSONObject object, String key, String raw) throws Exception {
        double value = parseNumber(raw, Double.NaN);
        object.put(key, Double.isNaN(value) ? JSONObject.NULL : value);
    }

    private double parseNumber(String raw, double fallback) {
        try {
            if (raw == null) return fallback;
            String cleaned = raw.replaceAll("[^0-9.\\-]", "");
            return cleaned.isEmpty() ? fallback : Double.parseDouble(cleaned);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String label(String value) {
        if (NetworkFeeSync.TARGET.equals(value)) return "网费";
        if ("schedule".equals(value)) return "课表";
        if ("electricity".equals(value)) return "电费";
        if ("bus".equals(value) || BackgroundSyncScheduler.TARGET_BUS_REMINDER.equals(value)) return "校车";
        return "成绩";
    }
}
