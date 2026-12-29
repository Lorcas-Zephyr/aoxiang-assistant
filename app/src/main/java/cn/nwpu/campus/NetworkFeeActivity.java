package cn.nwpu.campus;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import org.json.JSONArray;

/** 优先用已保存的独立网费会话同步；需要验证码时显示 Mochi 风格的校方登录页。 */
public class NetworkFeeActivity extends ComponentActivity {
    // 自助首页和提取脚本。余额面板可能在 iframe 里，所以脚本要遍历子 frame。
    private static final String URL = NetworkFeeSync.HOME;
    private static final String BALANCE_JS =
            "(function(){var t=document.body?document.body.innerText:'';" +
            "for(var i=0;i<window.frames.length;i++){try{var d=window.frames[i].document;" +
            "if(d&&d.body)t+='\\n'+d.body.innerText;}catch(e){}}return t;})()";
    private final Handler handler = new Handler(Looper.getMainLooper());

    // 页面是异步加载的，第一次 onPageFinished 不一定有余额，最多重试几次。
    private final Runnable captureTask = new Runnable() {
        @Override public void run() {
            captureBalance();
            if (!completed && ++captureAttempts < 12) handler.postDelayed(this, 2000L);
        }
    };
    private WebView web;
    private TextView topToastView;
    private Runnable hideTopToastTask;
    private SharedPreferences prefs;
    private int captureAttempts;
    private boolean completed;
    private boolean capturing;
    private boolean destroyed;
    private long sessionGeneration;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle state) {
        MochiEdgeToEdgeBridge.enable(this);
        super.onCreate(state);
        prefs = getSharedPreferences("campus_private", MODE_PRIVATE);
        sessionGeneration = NetworkFeeSession.generation(prefs);
        boolean dark = ScheduleStorage.loadDarkMode(prefs);
        int accent = resolveAccentColor(prefs);

        int background = dark ? Color.rgb(17, 19, 24) : Color.rgb(248, 250, 253);
        int surface = dark ? Color.rgb(24, 27, 34) : Color.rgb(244, 246, 250);
        int cardBg = dark ? Color.rgb(32, 36, 46) : Color.WHITE;
        int ink = dark ? Color.rgb(235, 238, 245) : Color.rgb(26, 28, 30);
        int muted = dark ? Color.rgb(170, 176, 190) : Color.rgb(92, 97, 110);
        int pillBg = dark ? Color.rgb(42, 47, 58) : Color.rgb(230, 234, 242);
        int accentContainer = blendRgb(surface, accent, dark ? 0.24f : 0.14f);
        int accentInk = dark ? blendRgb(accent, Color.WHITE, 0.35f) : accent;

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(!dark);
            controller.setAppearanceLightNavigationBars(!dark);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(surface);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(surface);
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));

        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_arrow_back);
        back.setColorFilter(ink);
        back.setPadding(dp(9), dp(9), dp(9), dp(9));
        back.setBackground(pill(pillBg, 19));
        back.setContentDescription("返回");
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(38), dp(38)));
        bar.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("校园网费");
        title.setTextSize(17);
        title.setTextColor(ink);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titles.addView(title);
        TextView subtitle = new TextView(this);
        subtitle.setText("网络自助 · 余额、套餐与上网明细");
        subtitle.setTextSize(12);
        subtitle.setTextColor(muted);
        titles.addView(subtitle);
        bar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));

        ImageView reload = new ImageView(this);
        reload.setImageResource(R.drawable.ic_sync);
        reload.setColorFilter(ink);
        reload.setPadding(dp(9), dp(9), dp(9), dp(9));
        reload.setBackground(pill(pillBg, 19));
        reload.setContentDescription("刷新页面");
        reload.setOnClickListener(v -> {
            if (web == null) return;
            subtitle.setText("正在重新加载…");
            if (web.getUrl() != null && !web.getUrl().isEmpty() && !"about:blank".equals(web.getUrl())) {
                web.reload();
            } else {
                web.loadUrl(URL);
            }
        });
        bar.addView(reload, new LinearLayout.LayoutParams(dp(38), dp(38)));
        bar.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));

        TextView sync = new TextView(this);
        sync.setText("同步");
        sync.setTextSize(13);
        sync.setTextColor(accentInk);
        sync.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sync.setGravity(Gravity.CENTER);
        sync.setBackground(pill(accentContainer, 19));
        sync.setPadding(dp(14), 0, dp(14), 0);
        sync.setOnClickListener(v -> {
            captureAttempts = 0;
            handler.removeCallbacks(captureTask);
            handler.post(captureTask);
            showTopCapsuleToast("正在读取当前页面余额…");
        });
        bar.addView(sync, new LinearLayout.LayoutParams(-2, dp(38)));
        root.addView(bar);

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(accent));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(pillBg));
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        FrameLayout webHost = new FrameLayout(this);
        webHost.setBackgroundColor(background);
        web = new WebView(this);
        web.setBackgroundColor(background);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request == null ? null : request.getUrl();
                return handleUrlLoading(uri == null ? "" : uri.toString());
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrlLoading(url);
            }

            private boolean handleUrlLoading(String url) {
                if (isCampusUrl(url)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {}
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                subtitle.setText("正在加载校方自助页面…");
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                subtitle.setText(isBalancePage(url)
                        ? "已登录 · 正在读取网费余额"
                        : "请使用校园网账号完成登录");
                captureAttempts = 0;
                handler.removeCallbacks(captureTask);
                handler.post(captureTask);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame()) {
                    subtitle.setText("页面加载失败，请点击右上角刷新重试");
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.INVISIBLE : View.VISIBLE);
            }
        });
        webHost.addView(web, new FrameLayout.LayoutParams(-1, -1));
        root.addView(webHost, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView hint = new TextView(this);
        hint.setText("使用校园网账号登录；会话会加密保存，失效后请重新完成验证码登录。");
        hint.setTextSize(11);
        hint.setTextColor(muted);
        hint.setGravity(Gravity.CENTER);
        hint.setBackgroundColor(surface);
        hint.setPadding(dp(16), dp(8), dp(16), dp(10));
        root.addView(hint);

        FrameLayout container = new FrameLayout(this);
        container.addView(root, new FrameLayout.LayoutParams(-1, -1));

        topToastView = new TextView(this);
        topToastView.setTextSize(14);
        topToastView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        topToastView.setTextColor(dark ? Color.rgb(26, 28, 30) : Color.WHITE);
        topToastView.setBackground(pill(dark ? Color.rgb(235, 238, 245) : Color.rgb(28, 31, 38), 22));
        topToastView.setPadding(dp(20), dp(10), dp(20), dp(10));
        topToastView.setElevation(dp(8));
        topToastView.setVisibility(View.GONE);
        topToastView.setAlpha(0f);
        FrameLayout.LayoutParams toastLp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        container.addView(topToastView, toastLp);

        setContentView(container);
        ViewCompat.setOnApplyWindowInsetsListener(container, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            root.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) topToastView.getLayoutParams();
            lp.topMargin = bars.top + dp(8);
            topToastView.setLayoutParams(lp);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(container);

        if (prefs.getBoolean(NetworkFeeSync.KEY_READY, false)) {
            web.setVisibility(View.INVISIBLE);
            FrameLayout loadingOverlay = new FrameLayout(this);
            loadingOverlay.setBackgroundColor(background);

            LinearLayout loadingCard = new LinearLayout(this);
            loadingCard.setOrientation(LinearLayout.VERTICAL);
            loadingCard.setGravity(Gravity.CENTER);
            loadingCard.setBackground(pill(cardBg, 24));
            loadingCard.setPadding(dp(28), dp(24), dp(28), dp(24));

            ProgressBar spinner = new ProgressBar(this);
            spinner.setIndeterminateTintList(ColorStateList.valueOf(accent));
            loadingCard.addView(spinner, new LinearLayout.LayoutParams(dp(36), dp(36)));

            TextView loadingText = new TextView(this);
            loadingText.setText("正在更新校园网费…");
            loadingText.setTextColor(ink);
            loadingText.setTextSize(14);
            loadingText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            loadingText.setPadding(0, dp(14), 0, 0);
            loadingCard.addView(loadingText);

            FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
            loadingOverlay.addView(loadingCard, cardLp);
            webHost.addView(loadingOverlay, new FrameLayout.LayoutParams(-1, -1));

            new Thread(() -> {
                NetworkFeeSync.Result result = NetworkFeeSync.fetch(prefs);
                handler.post(() -> {
                    if (destroyed || isFinishing()) return;
                    if (result.success()) {
                        completeSync(result.balance);
                    } else {
                        webHost.removeView(loadingOverlay);
                        web.setVisibility(View.VISIBLE);
                        if (result.loginRequired) {
                            subtitle.setText("会话已过期，请重新登录");
                            hint.setText("网费登录已过期，请完成验证码登录；成功后自动同步并返回。");
                        }
                        web.loadUrl(URL);
                    }
                });
            }, "NetworkFeeManualSync").start();
        } else {
            NetworkFeeSession.restore(prefs, false);
            web.loadUrl(URL);
        }
    }

    private int resolveAccentColor(SharedPreferences store) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && store.getBoolean("mochi_monet_enabled", false)) {
            try {
                return getColor(android.R.color.system_accent1_500);
            } catch (Exception ignored) {}
        }
        try {
            return Color.parseColor(ScheduleStorage.loadThemeColor(store));
        } catch (Exception ignored) {
            return Color.parseColor(ScheduleModels.DEFAULT_THEME_COLOR);
        }
    }

    private GradientDrawable pill(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private int blendRgb(int base, int tint, float ratio) {
        int r = Math.round(Color.red(base) * (1f - ratio) + Color.red(tint) * ratio);
        int g = Math.round(Color.green(base) * (1f - ratio) + Color.green(tint) * ratio);
        int b = Math.round(Color.blue(base) * (1f - ratio) + Color.blue(tint) * ratio);
        return Color.rgb(r, g, b);
    }

    private boolean isCampusUrl(String value) {
        try {
            Uri uri = Uri.parse(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && host != null
                    && ("nwpu.edu.cn".equalsIgnoreCase(host)
                    || host.toLowerCase(java.util.Locale.ROOT).endsWith(".nwpu.edu.cn"));
        } catch (Exception ignored) {
            return false;
        }
    }

    /** 先让 WebView 处理返回键，方便在自助站里返回。 */
    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    // ---- 余额抓取 ----

    /** 读取到可信余额即保存并返回；余额未变化也视为同步成功。 */
    private void captureBalance() {
        if (web == null || completed || capturing || isFinishing()
                || !isBalancePage(web.getUrl())) return;
        capturing = true;
        web.evaluateJavascript(BALANCE_JS, result -> {
            capturing = false;
            if (completed || isFinishing()) return;
            try {
                String text = new JSONArray("[" + result + "]").getString(0);
                String value = NetworkFeeSync.parseBalance(text);
                if (value == null) return;
                completeSync(value);
            } catch (Exception ignored) {
            }
        });
    }

    private boolean isBalancePage(String value) {
        try {
            Uri uri = Uri.parse(value == null ? "" : value);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && "zizhu.nwpu.edu.cn".equalsIgnoreCase(uri.getHost())
                    && uri.getPort() == 8900 && "/home".equals(uri.getPath());
        } catch (Exception ignored) {
            return false;
        }
    }

    private void completeSync(String value) {
        if (sessionGeneration != NetworkFeeSession.generation(prefs)) {
            finish();
            return;
        }
        completed = true;
        handler.removeCallbacks(captureTask);
        NetworkFeeSync.save(this, prefs, value);
        BackgroundSyncScheduler.schedule(this);
        CampusShell.enqueuePendingToast("网费余额已同步：" + value + " 元", false);
        finish();
    }

    private void showTopCapsuleToast(String message) {
        if (topToastView == null || message == null || message.trim().isEmpty()) return;
        if (hideTopToastTask != null) handler.removeCallbacks(hideTopToastTask);
        topToastView.animate().cancel();
        topToastView.setText(message.trim());
        topToastView.setVisibility(View.VISIBLE);
        topToastView.setTranslationY(-dp(24));
        topToastView.setAlpha(0f);
        topToastView.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(220L)
                .start();
        hideTopToastTask = () -> {
            if (topToastView == null) return;
            topToastView.animate()
                    .translationY(-dp(20))
                    .alpha(0f)
                    .setDuration(180L)
                    .withEndAction(() -> {
                        if (topToastView != null) topToastView.setVisibility(View.GONE);
                    })
                    .start();
        };
        handler.postDelayed(hideTopToastTask, 2200L);
    }

    @Override
    protected void onPause() {
        captureBalance();
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacks(captureTask);
        if (web != null) {
            web.stopLoading();
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
