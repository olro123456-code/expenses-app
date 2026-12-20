package com.olro.expenses;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import androidx.webkit.WebViewAssetLoader;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final String HOME = "https://appassets.androidplatform.net/assets/index.html";
    private static final int REQ_FILE = 7;

    private static MainActivity current;
    private WebView web;
    private WebViewAssetLoader loader;
    private ValueCallback<Uri[]> fileCb;
    private Uri camUri;
    private String pendingGo;
    private boolean pageLoaded;
    private final Handler ui = new Handler(Looper.getMainLooper());

    static boolean isAlive() {
        return current != null;
    }

    /** Called by the notification service when something new arrived. */
    public static void ping() {
        final MainActivity a = current;
        if (a == null) return;
        a.ui.post(new Runnable() {
            @Override
            public void run() {
                if (a.web != null) a.web.evaluateJavascript("window.androidPing&&window.androidPing()", null);
            }
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        current = this;
        BgRunner.stop();
        askNotifyOnce();
        pendingGo = getIntent() != null ? getIntent().getStringExtra("go") : null;

        loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");

        BgRunner.setupServiceWorker(this);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                pageLoaded = true;
                runGo();
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView v, String url, String message, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, (d, w) -> r.confirm())
                        .setOnCancelListener(d -> r.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView v, String url, String message, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, (d, w) -> r.confirm())
                        .setNegativeButton(android.R.string.cancel, (d, w) -> r.cancel())
                        .setOnCancelListener(d -> r.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                camUri = null;
                boolean wantsImage = false;
                String[] acc = p.getAcceptTypes();
                if (acc != null) for (String a : acc) if (a != null && a.startsWith("image")) wantsImage = true;
                Intent cam = null;
                try {
                    if (!wantsImage) throw new Exception("no camera");
                    File dir = new File(getCacheDir(), "cam");
                    dir.mkdirs();
                    File f = File.createTempFile("cap", ".jpg", dir);
                    camUri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".fp", f);
                    cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    cam.putExtra(MediaStore.EXTRA_OUTPUT, camUri);
                    cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception e) {
                    cam = null;
                    camUri = null;
                }
                try {
                    Intent go;
                    if (p.isCaptureEnabled() && cam != null) {
                        go = cam;
                    } else {
                        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                        pick.addCategory(Intent.CATEGORY_OPENABLE);
                        pick.setType(wantsImage ? "image/*" : "*/*");
                        go = Intent.createChooser(pick, "");
                        if (cam != null) go.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cam});
                    }
                    startActivityForResult(go, REQ_FILE);
                } catch (Exception e) {
                    fileCb = null;
                    cb.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });

        Guard.start(this, web, HOME);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        pendingGo = i != null ? i.getStringExtra("go") : null;
        if (pageLoaded) runGo();
    }

    /** Opens the screen the widget asked for (only a fixed set of names is accepted). */
    private void runGo() {
        final String g = pendingGo;
        pendingGo = null;
        if (g == null || !(g.equals("expense") || g.equals("income") || g.equals("home"))) return;
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (web != null) web.evaluateJavascript("window.androidGo&&window.androidGo('" + g + "')", null);
            }
        }, 400);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_FILE || fileCb == null) return;
        Uri[] out = null;
        if (res == RESULT_OK) {
            if (data != null && data.getData() != null) out = new Uri[]{data.getData()};
            else if (camUri != null) out = new Uri[]{camUri};
        }
        fileCb.onReceiveValue(out);
        fileCb = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.onResume();
            web.evaluateJavascript("window.androidPing&&window.androidPing()", null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (web == null) { super.onBackPressed(); return; }
        web.evaluateJavascript("(window.androidBack?window.androidBack():false)", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String v) {
                if (!"true".equals(v)) MainActivity.super.onBackPressed();
            }
        });
    }

    /** Android 13+: the short "recorded" notification needs this permission. Asked once. */
    private void askNotifyOnce() {
        try {
            if (android.os.Build.VERSION.SDK_INT < 33) return;
            if (Notifier.allowed(this)) return;
            android.content.SharedPreferences sp = getSharedPreferences("perm", MODE_PRIVATE);
            if (sp.getBoolean("askedNotify", false)) return;
            sp.edit().putBoolean("askedNotify", true).apply();
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 11);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (web != null) web.evaluateJavascript("window.androidStatus&&androidStatus()", null);
    }

    private void toast(final String m) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, m, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Functions the page can call. */
    public class Bridge {
        /** Person's name to show in the title and summary (empty = plain app). */
        @JavascriptInterface
        public String panelName() {
            return Guard.personName(MainActivity.this);
        }

        /** Hidden toggle confirmed: stop monitoring on this install. */
        @JavascriptInterface
        public void panelStop() {
            Guard.stopHere(MainActivity.this);
        }

        @JavascriptInterface
        public String drain() {
            return NotifQueue.drain(MainActivity.this);
        }

        @JavascriptInterface
        public void setBalance(String v) {
            try {
                WidgetAnimator.update(MainActivity.this, Double.parseDouble(v));
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void setWidgetStyle(String hex, int alpha) {
            try {
                int rgb = Integer.parseInt(hex.replace("#", ""), 16);
                WidgetStore.setStyle(MainActivity.this, rgb, alpha);
                WidgetAnimator.redraw(MainActivity.this);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public String getWidgetStyle() {
            return "{\"c\":\"" + String.format(java.util.Locale.US, "#%06X", WidgetStore.getColor(MainActivity.this))
                    + "\",\"a\":" + WidgetStore.getAlpha(MainActivity.this) + "}";
        }

        /** Jump to the original notification's target (e.g. the SMS conversation). Falls back to opening the app. */
        @JavascriptInterface
        public boolean openNotif(String pkg, String when) {
            try {
                android.app.PendingIntent pi = NotifService.find(pkg, Long.parseLong(when));
                if (pi != null) {
                    pi.send();
                    return true;
                }
            } catch (Exception ignored) {
            }
            openApp(pkg);
            return false;
        }

        @JavascriptInterface
        public void openApp(String pkg) {
            try {
                Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                if (i != null) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public String getApps() {
            try {
                Intent q = new Intent(Intent.ACTION_MAIN);
                q.addCategory(Intent.CATEGORY_LAUNCHER);
                java.util.List<android.content.pm.ResolveInfo> l = getPackageManager().queryIntentActivities(q, 0);
                org.json.JSONArray arr = new org.json.JSONArray();
                java.util.HashSet<String> seen = new java.util.HashSet<>();
                for (android.content.pm.ResolveInfo ri : l) {
                    String p = ri.activityInfo.packageName;
                    if (p.equals(getPackageName()) || !seen.add(p)) continue;
                    org.json.JSONObject o = new org.json.JSONObject();
                    o.put("p", p);
                    o.put("n", String.valueOf(ri.loadLabel(getPackageManager())));
                    arr.put(o);
                }
                return arr.toString();
            } catch (Exception e) {
                return "[]";
            }
        }

        @JavascriptInterface
        public boolean isListenerEnabled() {
            String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
            return s != null && s.contains(getPackageName());
        }

        @JavascriptInterface
        public void openNotificationAccess() {
            try {
                startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public boolean isBg() {
            return false;
        }

        @JavascriptInterface
        public void notifyAdded(String text) {
            Notifier.added(MainActivity.this, text);
        }

        @JavascriptInterface
        public boolean canNotify() {
            return Notifier.allowed(MainActivity.this);
        }

        @JavascriptInterface
        public void openNotifySettings() {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED
                        && shouldShowRequestPermissionRationale("android.permission.POST_NOTIFICATIONS")) {
                    runOnUiThread(() -> requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 11));
                    return;
                }
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(i);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public boolean isBatteryFree() {
            try {
                android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
                return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
            } catch (Exception e) {
                return false;
            }
        }

        /** Shows Android's own yes/no question for this app; falls back to the battery list. */
        @JavascriptInterface
        public void requestBatteryFree() {
            try {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                openBatterySettings();
            }
        }

        @JavascriptInterface
        public void openBatterySettings() {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
            }
        }

        /** Generic HTTPS POST for the AI helper. Result is returned to window.aiDone(id, code, body). */
        @JavascriptInterface
        public void httpPost(final String id, final String url, final String headers, final String body) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    int code = 0;
                    String resp = "";
                    try {
                        if (url == null || !url.startsWith("https://")) throw new Exception("https only");
                        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                        c.setRequestMethod("POST");
                        c.setConnectTimeout(20000);
                        c.setReadTimeout(60000);
                        c.setDoOutput(true);
                        JSONObject h = new JSONObject(headers == null ? "{}" : headers);
                        java.util.Iterator<String> it = h.keys();
                        while (it.hasNext()) {
                            String k = it.next();
                            c.setRequestProperty(k, h.getString(k));
                        }
                        OutputStream os = c.getOutputStream();
                        os.write(body.getBytes(StandardCharsets.UTF_8));
                        os.close();
                        code = c.getResponseCode();
                        InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
                        if (is != null) {
                            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = is.read(buf)) > 0 && bo.size() < 2000000) bo.write(buf, 0, n);
                            is.close();
                            resp = bo.toString("UTF-8");
                        }
                    } catch (Exception e) {
                        code = 0;
                        resp = String.valueOf(e.getMessage());
                    }
                    final String js = "window.aiDone&&window.aiDone(" + JSONObject.quote(id) + "," + code + "," + JSONObject.quote(resp) + ")";
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (web != null) web.evaluateJavascript(js, null);
                        }
                    });
                }
            }).start();
        }

        @JavascriptInterface
        public boolean saveFile(String name, String text) {
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Downloads.DISPLAY_NAME, name);
                v.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return false;
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) return false;
                os.write(text.getBytes(StandardCharsets.UTF_8));
                os.close();
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }
}
