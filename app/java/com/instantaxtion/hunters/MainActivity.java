package com.instantaxtion.hunters;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import java.io.IOException;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private WebView web;
    private Library library;
    private App pending;
    static volatile boolean visible;
    private boolean updates;
    private final Runnable onChange = () -> js("window.refresh && refresh()");

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        library = Library.get(this);
        if (saved != null && saved.containsKey("pending")) pending = App.find(saved.getString("pending"));
        updates = getIntent().getBooleanExtra("updates", false);
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(9,13,20));
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setJavaScriptEnabled(true);

        web.setWebViewClient(new LocalAssets());
        web.addJavascriptInterface(new Bridge(), "Hunters");
        FrameLayout frame = new FrameLayout(this);
        frame.addView(web);
        if (Build.VERSION.SDK_INT >= 35) {
            frame.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(frame);
        web.loadUrl("https://hunters.invalid/index.html");
    }

    private final class LocalAssets extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) { return true; }
        @Override public WebResourceResponse shouldInterceptRequest(WebView w, WebResourceRequest r) {
            Uri uri = r.getUrl();
            if ("https".equals(uri.getScheme()) && "hunters.invalid".equals(uri.getHost())) {
                String path = uri.getPath();
                String mime = null;
                switch (path) {
                    case "/index.html": mime = "text/html"; break;
                    case "/style.css": mime = "text/css"; break;
                    case "/app.js": case "/icons.js": mime = "application/javascript"; break;
                    case "/DMSans.ttf": mime = "font/ttf"; break;
                    case "/summit.webp": mime = "image/webp"; break;
                }
                if (mime != null) try {
                    return new WebResourceResponse(mime, "UTF-8", getAssets().open(path.substring(1)));
                } catch (IOException ignored) {}
            }
            return new WebResourceResponse("text/plain", "UTF-8", null);
        }
        @Override public void onPageFinished(WebView view, String url) {
            js("refresh()");
            if (updates) { js("showPage('updates')"); updates = false; }
        }
    }

    private final class Bridge {
        @JavascriptInterface public String state() { return library.snapshot; }
        @JavascriptInterface public void select(String id) { library.select(App.find(id), MainActivity.this); }
        @JavascriptInterface public void check() { library.io.execute(() -> library.sync(null)); }
        @JavascriptInterface public void automatic(boolean enabled) {
            library.io.execute(() -> library.automatic(enabled));
            if (enabled) runOnUiThread(MainActivity.this::notifications);
        }
        @JavascriptInterface public void connect() { runOnUiThread(MainActivity.this::credentials); }
        @JavascriptInterface public void disconnect() { library.io.execute(() -> library.disconnect(MainActivity.this)); }
    }

    private void credentials() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        input.setHint("Fine-grained token");
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Connect GitHub")
                .setMessage("Use a fine-grained token with read-only Contents access to Drift, WIMPD, "
                        + "Account-information-saver and Hunters-Apps. It stays encrypted on this device.")
                .setView(input).setNegativeButton("Cancel", null)
                .setNeutralButton("Create token", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/settings/personal-access-tokens/new"))))
                .setPositiveButton("Connect", (d, w) -> {
                    String token = input.getText().toString().trim();
                    input.setText("");
                    if (!token.startsWith("github_pat_")) { message("Enter a fine-grained GitHub token."); return; }
                    notifications();
                    js("showPage('updates')");
                    library.io.execute(() -> library.connect(token, this));
                }).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }

    private void notifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 9);
    }

    void js(String script) {
        runOnUiThread(() -> { if (!isDestroyed()) web.evaluateJavascript(script, null); });
    }

    void message(String text) { js("showMessage(" + JSONObject.quote(text) + ")"); }

    void requestInstall(App app) {
        runOnUiThread(() -> {
            pending = app;
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())), 42);
            } catch (RuntimeException e) { pending = null; message("Allow Hunters All in One App to install apps in Settings."); }
        });
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (pending != null) state.putString("pending", pending.id);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 42 && pending != null) {
            if (getPackageManager().canRequestPackageInstalls()) library.select(pending, this);
            else message("Installation permission was not granted.");
            pending = null;
        }
    }

    void open(App a) {
        runOnUiThread(() -> {
            Intent launch = getPackageManager().getLaunchIntentForPackage(a.pkg);
            if (launch == null) message("Couldn’t open " + a.label);
            else startActivity(launch);
        });
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra("updates", false)) js("showPage('updates')");
    }

    @Override protected void onResume() {
        super.onResume();
        visible = true;
        library.listener = onChange;
        library.io.execute(library::publish);
    }

    @Override protected void onPause() {
        visible = false;
        library.listener = null;
        super.onPause();
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("back()", handled -> { if (!"true".equals(handled)) finish(); });
    }

    @Override protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
