package cn.nwpu.campus;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** The privileged bridge is installed only on the bundled UI, never a portal WebView. */
final class CampusShell {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private final WebView view;
    private final Activity activity;
    private final SharedPreferences store;
    private final Actions actions;
    private int tab;
    private boolean ready, closed;
    private volatile boolean longSessionBusy;
    private final Runnable refresh = () -> dispatch("refresh", "");
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (prefs, key) -> {
        if (key == null || CampusSnapshot.visible(key)) scheduleRefresh();
    };

    interface Actions {
        void run(String action, String value);
    }

    @SuppressLint("SetJavaScriptEnabled")
    CampusShell(Activity activity, SharedPreferences store, Actions actions) {
        this.activity = activity;
        this.store = store;
        this.actions = actions;
        view = new WebView(activity);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.getSettings().setBlockNetworkLoads(true);
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView web, WebResourceRequest request) {
                return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView web, WebResourceRequest request) {
                Uri url = request.getUrl();
                String path = url.getPath();
                if ("https".equals(url.getScheme()) && "appassets.androidplatform.net".equals(url.getAuthority())
                        && path != null && path.matches("/[a-zA-Z0-9_./-]+") && !path.contains("..")) {
                    String mime = path.endsWith(".js") ? "application/javascript" : path.endsWith(".css") ? "text/css"
                            : path.endsWith(".svg") ? "image/svg+xml" : path.endsWith(".png") ? "image/png" : "text/html";
                    try {
                        Map<String, String> headers = new HashMap<>();
                        headers.put("Content-Security-Policy", "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self' 'unsafe-inline' 'unsafe-eval'; connect-src 'none'; frame-src 'none'; object-src 'none'");
                        headers.put("Access-Control-Allow-Origin", "*");
                        headers.put("Access-Control-Allow-Methods", "GET, OPTIONS");
                        headers.put("Cache-Control", "no-store");
                        return new WebResourceResponse(mime, "UTF-8", 200, "OK", headers,
                            activity.getAssets().open("campus" + path));
                    } catch (IOException ignored) { }
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null,
                        new ByteArrayInputStream(new byte[0]));
            }

        });
        view.addJavascriptInterface(new Bridge(), "CampusApp");
        store.registerOnSharedPreferenceChangeListener(changes);
        view.loadUrl(ORIGIN + "/index.html");
    }

    WebView view() { return view; }
    void select(int id) {
        tab = id;
        dispatch("tab", Integer.toString(id));
    }
    void scheduleRefresh() {
        view.removeCallbacks(refresh);
        if (ready && !closed) view.postDelayed(refresh, 60);
    }
    void setLongSessionBusy(boolean busy) {
        longSessionBusy = busy;
        scheduleRefresh();
    }
    void dispatch(String event, String value) {
        if (ready && !closed) view.evaluateJavascript("window.campusEvent && window.campusEvent("
                + JSONObject.quote(event) + "," + JSONObject.quote(value) + ")", null);
    }
    void destroy() {
        closed = true;
        store.unregisterOnSharedPreferenceChangeListener(changes);
        view.removeCallbacks(refresh);
        view.removeJavascriptInterface("CampusApp");
        view.destroy();
    }

    private final class Bridge {
        @JavascriptInterface public String snapshot() {
            Map<String, ?> all = store.getAll();
            JSONObject data = new JSONObject();
            try {
                for (Map.Entry<String, ?> entry : all.entrySet()) {
                    if (CampusSnapshot.visible(entry.getKey()) && !StudentProfile.KEY.equals(entry.getKey())) {
                        data.put(entry.getKey(), entry.getValue());
                    }
                }
                data.put("signedIn", PortalSessionPolicy.isAvailable(
                        store.getBoolean("credentials_verified", true),
                        store.getBoolean("web_session_verified", false),
                        store.contains("login_credentials")
                                && !store.getString("login_credentials", "").isEmpty()));
                data.put("webSessionReady", store.getBoolean("web_session_verified", false)
                        && store.getBoolean("credentials_verified", true));
                data.put("longSessionReady", AxxtSession.hasUsableToken(activity, store));
                data.put("longSessionBusy", longSessionBusy);
                data.put("profileName", data.getBoolean("signedIn") ? store.getString(StudentProfile.KEY, "") : "");
                data.put("alarmAllowed", BackgroundPermissionUtils.canScheduleExactAlarms(activity));
                data.put("batteryAllowed", BackgroundPermissionUtils.isIgnoringBatteryOptimizations(activity));
                data.put("notificationsAllowed", activity.getSystemService(android.app.NotificationManager.class).areNotificationsEnabled());
            } catch (Exception ignored) { }
            return data.toString();
        }
        @JavascriptInterface public void send(String action, String value) {
            activity.runOnUiThread(() -> {
                if (closed || activity.isFinishing()) return;
                if ("ready".equals(action)) {
                    ready = true;
                    select(tab);
                    scheduleRefresh();
                } else actions.run(action, value);
            });
        }
    }
}
