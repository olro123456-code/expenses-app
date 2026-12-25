package com.olro.expenses;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

/**
 * Records payment notifications while the app is closed: it opens the app page in a hidden
 * WebView for a few seconds, lets the page take the waiting notifications (the same code as
 * when the app is open), then closes it again.
 */
final class BgRunner {
    static final String HOME = "https://appassets.androidplatform.net/assets/index.html";
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final long WAIT_MS = 1500, MAX_MS = 30000, DONE_MS = 4000;

    private static WebView web;
    private static boolean scheduled;
    private static final Runnable STOP = BgRunner::stop;

    private BgRunner() {
    }

    /** The app page and the hidden page use the same asset loader for the service worker too. */
    static void setupServiceWorker(Context ctx) {
        final WebViewAssetLoader l = loader(ctx.getApplicationContext());
        try {
            ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebResourceRequest r) {
                    return l.shouldInterceptRequest(r.getUrl());
                }
            });
        } catch (Exception ignored) {
        }
    }

    static WebViewAssetLoader loader(Context ctx) {
        return new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(ctx))
                .build();
    }

    /** A new notification is waiting. Several arriving together are handled in one go. */
    static void kick(final Context ctx) {
        final Context app = ctx.getApplicationContext();
        UI.post(() -> {
            if (MainActivity.isAlive()) {
                MainActivity.ping();
                return;
            }
            if (web != null) {
                web.evaluateJavascript("window.androidPing&&window.androidPing()", null);
                return;
            }
            if (scheduled) return;
            scheduled = true;
            UI.postDelayed(() -> {
                scheduled = false;
                start(app);
            }, WAIT_MS);
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private static void start(Context app) {
        if (MainActivity.isAlive()) {
            MainActivity.ping();
            return;
        }
        if (web != null) return;
        try {
            setupServiceWorker(app);
            final WebViewAssetLoader l = loader(app);
            web = new WebView(app);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setDatabaseEnabled(true);
            s.setAllowFileAccess(false);
            web.addJavascriptInterface(new Bridge(app), "AndroidBridge");
            web.setWebViewClient(new WebViewClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                    return l.shouldInterceptRequest(r.getUrl());
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                    return true;
                }
            });
            web.loadUrl(HOME + "?bg=1");
            UI.removeCallbacks(STOP);
            UI.postDelayed(STOP, MAX_MS);
        } catch (Exception e) {
            stop();
        }
    }

    /** Closes the hidden page. Called when the app itself opens, so only one page writes at a time. */
    static void stop() {
        UI.removeCallbacks(STOP);
        if (web == null) return;
        try {
            web.stopLoading();
            web.destroy();
        } catch (Exception ignored) {
        }
        web = null;
    }

    static boolean running() {
        return web != null;
    }

    /** What the hidden page may call. */
    static final class Bridge {
        private final Context ctx;

        Bridge(Context c) {
            ctx = c;
        }

        @JavascriptInterface
        public boolean isBg() {
            return true;
        }

        @JavascriptInterface
        public String drain() {
            return NotifQueue.drain(ctx);
        }

        @JavascriptInterface
        public void setBalance(String v) {
            try {
                WidgetAnimator.update(ctx, Double.parseDouble(v));
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void notifyAdded(String text) {
            Notifier.added(ctx, text);
        }

        @JavascriptInterface
        public boolean isListenerEnabled() {
            return true;
        }

        @JavascriptInterface
        public String getWidgetStyle() {
            return "{\"c\":\"" + String.format(java.util.Locale.US, "#%06X", WidgetStore.getColor(ctx))
                    + "\",\"a\":" + WidgetStore.getAlpha(ctx) + "}";
        }

        /** The page took everything that was waiting: close soon, unless more arrives. */
        @JavascriptInterface
        public void bgDone() {
            UI.post(() -> {
                UI.removeCallbacks(STOP);
                UI.postDelayed(STOP, DONE_MS);
            });
        }
    }
}
