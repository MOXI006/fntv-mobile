package com.fntv.mobile;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import java.io.File;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONObject;

public class MainActivity extends Activity {
    public static final String VERSION = "1.2";
    private static final String TAG = "FntvMain";
    private static final int REQ_FNID = 1001;
    private static final int REQ_PLAYER = 1002;

    private static LocalServer sharedServer;

    private static MainActivity sAlive;

    public static LocalServer proxyServer() {
        return sharedServer;
    }

    private WebView web;
    private LocalServer server;
    private FrameLayout root;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private WebChromeClient chrome;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (sAlive != null && sAlive != this && !sAlive.isDestroyed()) {
            Log.i(TAG, "duplicate MainActivity -> finish self, keep task stack");
            finish();
            return;
        }
        sAlive = this;

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF1E1E21);
        setContentView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        applyImmersive(false);

        server = new LocalServer(this);
        server.start();
        sharedServer = server;

        web = new WebView(this);
        web.setBackgroundColor(0xFF1E1E21);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        configureWebView();
        web.addJavascriptInterface(new Bridge(), "Native");
        WebView.setWebContentsDebuggingEnabled(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url != null && (url.startsWith("http://127.0.0.1") || url.startsWith("file:"))) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);

                pushStatusBarInset();
            }
        });

        chrome = new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, final android.webkit.JsResult result) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton("知道了", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface d, int w) {
                                result.confirm();
                            }
                        })
                        .setCancelable(false)
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, final android.webkit.JsResult result) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton("确定", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface d, int w) {
                                result.confirm();
                            }
                        })
                        .setNegativeButton("取消", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface d, int w) {
                                result.cancel();
                            }
                        })
                        .setCancelable(false)
                        .show();
                return true;
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCallback = callback;
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
                applyImmersive(true);
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) {
                    return;
                }
                root.removeView(customView);
                customView = null;
                web.setVisibility(View.VISIBLE);
                if (customCallback != null) {
                    customCallback.onCustomViewHidden();
                    customCallback = null;
                }
                applyImmersive(false);
            }
        };
        web.setWebChromeClient(chrome);

        int port = server.getPort();
        if (port <= 0) {
            Toast.makeText(this, "本地服务启动失败", Toast.LENGTH_LONG).show();
            return;
        }
        web.loadUrl("http://127.0.0.1:" + port + "/");
    }

    private void configureWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setUserAgentString(s.getUserAgentString() + " FnTvMobile/" + VERSION);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            s.setSafeBrowsingEnabled(false);
        }
    }

    private void applyImmersive(boolean on) {
        View decor = getWindow().getDecorView();
        Window win = getWindow();
        if (on) {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        } else {
            if (Build.VERSION.SDK_INT >= 21) {
                win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                win.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
                win.setStatusBarColor(Color.TRANSPARENT);
            }
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    private float statusBarDp() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int px = id > 0 ? getResources().getDimensionPixelSize(id) : 0;
        return px / getResources().getDisplayMetrics().density;
    }

    private void pushStatusBarInset() {
        if (web == null) {
            return;
        }
        web.evaluateJavascript(
                "document.documentElement.style.setProperty('--sb','" + statusBarDp() + "px')", null);
    }

    private void setLandscape(boolean landscape) {
        setRequestedOrientation(landscape
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    private void setKeepAwake(boolean on) {
        if (on) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            if (chrome != null) {
                chrome.onHideCustomView();
            }
            return;
        }
        web.evaluateJavascript("(function(){try{return (window.__onBack&&window.__onBack())===true}catch(e){return false}})()",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if (!"true".equals(value)) {
                            moveTaskToBack(true);
                        }
                    }
                });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FNID) {
            if (resultCode == RESULT_OK) {
                web.reload();
            }
            return;
        }
        if (requestCode == REQ_PLAYER) {
            if (data != null && data.getBooleanExtra("open_log", false)) {
                web.evaluateJavascript("window.__openLog&&window.__openLog()", null);
            } else if (data != null && data.getBooleanExtra("transcode", false)) {
                int pos = data.getIntExtra("position", 0);
                web.evaluateJavascript("window.__transcode&&window.__transcode(" + pos + ")", null);
            } else {
                web.evaluateJavascript("window.__afterPlay&&window.__afterPlay()", null);
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (sAlive == this) {
            sAlive = null;
        }
        if (server != null) {
            server.stop();
        }
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }

    public class Bridge {
        @JavascriptInterface
        public String getConfig() {
            return Config.snapshot(MainActivity.this).toString();
        }

        @JavascriptInterface
        public void saveConfig(String json) {
            try {
                Config.apply(MainActivity.this, new JSONObject(json));
            } catch (Exception e) {
                Log.w(TAG, "saveConfig: " + e.getMessage());
            }
        }

        @JavascriptInterface
        public void clearConfig() {
            Config.clear(MainActivity.this);
        }

        @JavascriptInterface
        public void setLandscape(final boolean landscape) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.setLandscape(landscape);
                }
            });
        }

        @JavascriptInterface
        public void setKeepAwake(final boolean on) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.setKeepAwake(on);
                }
            });
        }

        @JavascriptInterface
        public void setImmersiveUi(final boolean on) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.applyImmersive(on);
                }
            });
        }

        @JavascriptInterface
        public void startFnIdLogin(final String fnid, final String user, final String pass,
                                   final boolean remember, final boolean silent) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(MainActivity.this, FnIdLoginActivity.class);
                    i.putExtra("fnid", fnid);
                    i.putExtra("user", user);
                    i.putExtra("pass", pass);
                    i.putExtra("remember", remember);
                    i.putExtra("silent", silent);
                    startActivityForResult(i, REQ_FNID);
                }
            });
        }

        @JavascriptInterface
        public void playNative(final String json) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        JSONObject o = new JSONObject(json == null ? "{}" : json);
                        Intent i = new Intent(MainActivity.this, PlayerActivity.class);
                        i.putExtra(PlayerActivity.EXTRA_URL, o.optString("url", ""));
                        i.putExtra(PlayerActivity.EXTRA_TITLE, o.optString("title", ""));
                        i.putExtra(PlayerActivity.EXTRA_POSITION, o.optInt("position", 0));
                        i.putExtra(PlayerActivity.EXTRA_ITEM_GUID, o.optString("item_guid", ""));
                        i.putExtra(PlayerActivity.EXTRA_MEDIA_GUID, o.optString("media_guid", ""));
                        i.putExtra(PlayerActivity.EXTRA_DURATION, o.optInt("duration", 0));
                        i.putExtra(PlayerActivity.EXTRA_SKIP_OPENING, o.optInt("skip_opening", 0));
                        i.putExtra(PlayerActivity.EXTRA_SERIES, o.optString("series", ""));
                        i.putExtra(PlayerActivity.EXTRA_SERIES_GUID, o.optString("series_guid", ""));
                        i.putExtra(PlayerActivity.EXTRA_SEASON_GUID, o.optString("season_guid", ""));
                        i.putExtra(PlayerActivity.EXTRA_EPISODE, o.optInt("episode", 0));
                        i.putExtra(PlayerActivity.EXTRA_SEASON, o.optInt("season", 0));

                        JSONObject h = o.optJSONObject("headers");
                        if (h != null) {
                            i.putExtra(PlayerActivity.EXTRA_HEADERS, h.toString());
                        } else {
                            String hs = o.optString("headers", "");
                            if (hs.startsWith("{")) {
                                i.putExtra(PlayerActivity.EXTRA_HEADERS, hs);
                            }
                        }

                        i.putExtra(PlayerActivity.EXTRA_HW_DECODE, o.optBoolean("hw_decode", false));

                        i.putExtra(PlayerActivity.EXTRA_CLOUD_NICK, o.optString("cloud_nick", ""));
                        i.putExtra(PlayerActivity.EXTRA_CLOUD_NAME, o.optString("cloud_name", ""));
                        i.putExtra(PlayerActivity.EXTRA_CLOUD_VIP, o.optBoolean("cloud_vip", false));
                        i.putExtra(PlayerActivity.EXTRA_PLAY_MODE, o.optString("play_mode", ""));
                        i.putExtra(PlayerActivity.EXTRA_ALT_URL, o.optString("alt_url", ""));

                        i.putExtra(PlayerActivity.EXTRA_CLOUD_LINKS, o.optString("cloud_links", ""));

                        i.putExtra(PlayerActivity.EXTRA_CLOUD_QUALITY, o.optString("cloud_quality", ""));
                        i.putExtra(PlayerActivity.EXTRA_PORT, server.getPort());
                        startActivityForResult(i, REQ_PLAYER);
                    } catch (Exception e) {
                        Log.w(TAG, "playNative: " + e);
                        Toast.makeText(MainActivity.this, "播放器启动失败", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public String canDecode(final String json) {
            return Codec.probe(json);
        }

        @JavascriptInterface
        public String danmuConfig() {
            JSONObject o = new JSONObject();
            try {
                o.put("on", DanmuManager.enabled(MainActivity.this));
                o.put("url", DanmuManager.serverUrl(MainActivity.this));
                o.put("saved", DanmuManager.prefs(MainActivity.this)
                        .getString(DanmuManager.K_URL, ""));
            } catch (Exception ignored) {
            }
            return o.toString();
        }

        @JavascriptInterface
        public void setDanmuConfig(final String json) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        JSONObject o = new JSONObject(json == null ? "{}" : json);
                        if (o.has("on")) {
                            DanmuManager.setEnabled(MainActivity.this, o.optBoolean("on", true));
                        }
                        if (o.has("url")) {
                            DanmuManager.setServerUrl(MainActivity.this, o.optString("url", ""));
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "setDanmuConfig: " + e);
                    }
                }
            });
        }

        @JavascriptInterface
        public void toast(final String msg) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void openExternal(final String url) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception ignored) {
                    }
                }
            });
        }

        @JavascriptInterface
        public void restart() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    web.reload();
                }
            });
        }

        @JavascriptInterface
        public String version() {
            try {
                String v = getPackageManager()
                        .getPackageInfo(getPackageName(), 0).versionName;
                if (v != null && v.length() > 0) {
                    return v;
                }
            } catch (Exception ignored) {
            }
            return VERSION;
        }

        @JavascriptInterface
        public String clearCache() {
            long before = dirSize(getCacheDir()) + dirSize(new File(getFilesDir(), "webview"));
            try {
                web.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            web.clearCache(true);
                        } catch (Exception ignored) {
                        }
                    }
                });
            } catch (Exception ignored) {
            }
            return human(before);
        }

        private long dirSize(File dir) {
            if (dir == null || !dir.exists()) {
                return 0;
            }
            if (dir.isFile()) {
                return dir.length();
            }
            File[] fs = dir.listFiles();
            if (fs == null) {
                return 0;
            }
            long n = 0;
            for (File f : fs) {
                n += dirSize(f);
            }
            return n;
        }

        private String human(long bytes) {
            if (bytes < 1024) {
                return bytes + " B";
            }
            if (bytes < 1024 * 1024) {
                return (bytes / 1024) + " KB";
            }
            return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
        }
    }
}
