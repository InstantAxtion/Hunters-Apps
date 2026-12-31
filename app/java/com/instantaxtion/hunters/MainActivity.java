package com.instantaxtion.hunters;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import java.io.IOException;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private WebView web;
    private Library library;
    private volatile boolean builtInPage;

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("builtInPage", builtInPage);
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        builtInPage = saved != null && saved.getBoolean("builtInPage");
        library = Library.get(this);
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(16,17,22));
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
        }
    }

    private final class Bridge {
        @JavascriptInterface public String state() { return library.snapshot; }
        @JavascriptInterface public void select(String id) { library.select(App.find(id), MainActivity.this); }
        @JavascriptInterface public void update(String id) {
            App target = "all".equals(id) ? null : App.find(id);
            library.io.execute(() -> library.update(target));
        }
        @JavascriptInterface public boolean builtInPage() { return builtInPage; }
        @JavascriptInterface public void pageChanged(boolean internal) { builtInPage = internal; }

        @JavascriptInterface public void addWidget(String key) {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                String result = QuickAccessWidget.request(MainActivity.this, key);
                if ("manual".equals(result) || "exists".equals(result))
                    js("widgetHelp(" + JSONObject.quote(key) + "," + JSONObject.quote(result) + ")");
            });
        }
        @JavascriptInterface public void notes() {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed())
                    startActivity(new Intent(MainActivity.this, com.instantaxtion.hunters.notes.NotesActivity.class));
            });
        }
        @JavascriptInterface public void organizer() {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed())
                    startActivity(new Intent(MainActivity.this, com.instantaxtion.hunters.organizer.OrganizerActivity.class));
            });
        }
        @JavascriptInterface public void downloadHunters() {
            runOnUiThread(() -> {
                String url = "https://github.com/InstantAxtion/Hunters-Apps/raw/refs/heads/main/"
                        + App.HUNTERS.path + "?download=" + System.currentTimeMillis();
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                catch (RuntimeException e) { message("Couldn’t open a browser for the download."); }
            });
        }
        @JavascriptInterface public void check() { library.io.execute(library::checkForUpdates); }
    }

    void js(String script) {
        runOnUiThread(() -> { if (!isDestroyed()) web.evaluateJavascript(script, null); });
    }

    void message(String text) { js("showMessage(" + JSONObject.quote(text) + ")"); }

    void requestInstall() {
        runOnUiThread(() -> {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())), 42);
            } catch (RuntimeException e) {
                message("Couldn’t open Android’s install settings.");
                library.io.execute(() -> library.installPermission(false));
            }
        });
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 42) {
            boolean granted = getPackageManager().canRequestPackageInstalls();
            if (!granted) message("Allow Hunters Everything App to install apps in Settings.");
            library.io.execute(() -> library.installPermission(granted));
        }
    }

    void open(String label, String packageName) {
        runOnUiThread(() -> {
            Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
            if (launch == null) message("Couldn’t open " + label);
            else startActivity(launch);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        library.foreground = this;
        // A check or installer result may have arrived while this WebView was paused.
        js("window.refresh && refresh()");
        library.io.execute(library::resume);
    }

    @Override protected void onPause() {
        if (library.foreground == this) library.foreground = null;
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
