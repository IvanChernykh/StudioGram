package org.telegram.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;

/** Isolated, app-owned onboarding fixture. It has no Telegram account or service access. */
public final class StudioGramDemoActivity extends Activity {
    private static final String DEMO = "https://appassets.androidplatform.net/assets/studiogram/demo.html";
    private WebView web;
    private TextView status;
    private boolean ready;
    private boolean failed;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        final var root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        } else {
            root.setFitsSystemWindows(true);
        }
        status = new TextView(this);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        status.setPadding(padding, padding, padding, padding);
        status.setText("Fixture loading");
        root.addView(status);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setSupportMultipleWindows(false);
        final var assets = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !DEMO.equals(request.getUrl().toString());
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (DEMO.equals(request.getUrl().toString()) && "GET".equals(request.getMethod())) {
                    return assets.shouldInterceptRequest(request.getUrl());
                }
                return new WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", java.util.Map.of(),
                        new ByteArrayInputStream(new byte[0]));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (DEMO.equals(url) && !failed) {
                    ready = true;
                    status.setText("Fixture loaded");
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    failed = true;
                    status.setText("Fixture load failed");
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage event) {
                if (event.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                    failed = true;
                    status.setText("Fixture runtime error");
                }
                return true;
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        web.loadUrl(DEMO);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String action = intent.getStringExtra("fixture_action");
        if (web == null || !DEMO.equals(web.getUrl())) return;
        if ("reset".equals(action)) {
            ready = false;
            failed = false;
            status.setText("Fixture loading");
            web.reload();
            return;
        }
        if (!ready || failed) return;
        if ("enter".equals(action)) {
            String value = intent.getStringExtra("fixture_text");
            if (value != null && value.matches("[a-zA-Z0-9_-]{1,24}")) {
                web.evaluateJavascript("document.querySelector('#sample').value=" + JSONObject.quote(value), null);
            }
        } else if ("check".equals(action)) {
            web.evaluateJavascript("document.querySelector('#check').click()", null);
        }
    }

    @Override
    protected void onDestroy() {
        ready = false;
        if (web != null) {
            ((LinearLayout) web.getParent()).removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
