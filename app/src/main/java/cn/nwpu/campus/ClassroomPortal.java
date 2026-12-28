package cn.nwpu.campus;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Separate school window. No CampusApp bridge, credentials or arbitrary scripts from the UI. */
final class ClassroomPortal {
    static final String URL = "https://idle-classroom.nwpu.edu.cn/h5/";
    private final FrameLayout root;
    private final CampusShell shell;
    private final LinearLayout panel;
    private final WebView web;
    private final String script;
    private boolean closed;
    private boolean evaluating;

    @SuppressLint("SetJavaScriptEnabled")
    ClassroomPortal(FrameLayout root, CampusShell shell, String script) {
        this.root = root;
        this.shell = shell;
        this.script = script;
        panel = new LinearLayout(root.getContext());
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xffffffff);
        TextView back = new TextView(root.getContext());
        back.setText("‹  返回      校园认证");
        back.setTextSize(17);
        back.setTextColor(0xff365695);
        back.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Math.round(16 * root.getResources().getDisplayMetrics().density);
        back.setPadding(pad, pad, pad, pad);
        back.setOnClickListener(v -> cancel());
        panel.addView(back);
        web = new WebView(root.getContext());
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                return !"https".equals(uri.getScheme()) || uri.getHost() == null
                        || !uri.getHost().endsWith(".nwpu.edu.cn");
            }
        });
        panel.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        panel.setVisibility(View.INVISIBLE);
        root.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        web.loadUrl(URL);
    }

    void query(String json) throws org.json.JSONException {
        if (closed || evaluating || json.length() > 4096) return;
        String url = web.getUrl();
        if (url == null || url.equals("about:blank")) return;
        if (!url.startsWith(URL)) {
            shell.dispatch("classroomResult", new JSONObject().put("id", new JSONObject(json).getInt("id"))
                    .put("phase", "login").toString());
            return;
        }
        evaluating = true;
        web.evaluateJavascript(script + "(JSON.parse(" + JSONObject.quote(json) + "))", raw -> {
            evaluating = false;
            if (closed || raw == null || "null".equals(raw)) return;
            try {
                Object message = new JSONTokener(raw).nextValue();
                if (message instanceof String) shell.dispatch("classroomResult", (String) message);
            } catch (Exception ignored) { /* The page may be navigating to CAS. */ }
        });
    }

    void show(boolean visible) {
        panel.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
        if (visible) panel.bringToFront();
    }

    void cancel() {
        shell.dispatch(panel.getVisibility() == View.VISIBLE ? "classroomCancel" : "classroomBack", "");
    }

    void close() {
        closed = true;
        root.removeView(panel);
        panel.removeView(web);
        web.stopLoading();
        web.destroy();
    }
}
