package com.fntv.mobile;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FnIdLoginActivity extends Activity {
    private static final String TAG = "FntvFnId";

    private static final int BG = 0xFF1E1E21;
    private static final int TEXT = 0xFFE9EDF3;
    private static final int DIM = 0xFF9AA4B2;
    private static final int BLUE = 0xFF3D8BFF;
    private static final int RED = 0xFFFF6B6B;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private String fnid = "";
    private String userName = "";
    private String userPass = "";
    private boolean rememberPass = true;

    private TextView tvStatus;
    private TextView tvError;
    private ProgressBar spinner;
    private LinearLayout buttons;

    private volatile boolean finished;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        fnid = trim(getIntent().getStringExtra("fnid"));
        userName = trim(getIntent().getStringExtra("user"));
        String pass = getIntent().getStringExtra("pass");
        userPass = pass == null ? "" : pass;
        rememberPass = getIntent().getBooleanExtra("remember", Config.remember(this));

        setContentView(buildUi());

        if (fnid.length() < 6) {
            showError("FN ID 不正确", "FN ID 至少 6 个字符，请返回重新填写。");
            return;
        }
        if (userName.length() == 0 || userPass.length() == 0) {
            showError("还缺账号密码", "通过 FN ID 连接需要同时填写飞牛 NAS 的账号和密码，请返回补上。");
            return;
        }
        start();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(28);
        root.setPadding(pad, dp(56), pad, dp(28));

        TextView title = new TextView(this);
        title.setText("通过 FN ID 连接");
        title.setTextColor(TEXT);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText(fnid.length() > 0 ? fnid : "—");
        sub.setTextColor(BLUE);
        sub.setTextSize(14);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(8);
        root.addView(sub, subLp);

        spinner = new ProgressBar(this);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        spLp.topMargin = dp(40);
        root.addView(spinner, spLp);

        tvStatus = new TextView(this);
        tvStatus.setText("正在准备…");
        tvStatus.setTextColor(DIM);
        tvStatus.setTextSize(14);
        tvStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(18);
        root.addView(tvStatus, stLp);

        tvError = new TextView(this);
        tvError.setTextColor(RED);
        tvError.setTextSize(14);
        tvError.setGravity(Gravity.CENTER);
        tvError.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = dp(18);
        root.addView(tvError, errLp);

        buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);
        buttons.setVisibility(View.GONE);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(28);
        root.addView(buttons, btnLp);

        Button retry = pill("重试", false);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!finished) {
                    start();
                }
            }
        });
        Button back = pill("返回", true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        LinearLayout.LayoutParams one = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        one.rightMargin = dp(6);
        buttons.addView(retry, one);
        LinearLayout.LayoutParams two = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        two.leftMargin = dp(6);
        buttons.addView(back, two);

        return root;
    }

    private Button pill(String text, boolean ghost) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(ghost ? DIM : Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(12));
        g.setColor(ghost ? 0x14FFFFFF : BLUE);
        b.setBackground(g);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(46));
        return b;
    }

    private void start() {
        setStatus("正在定位 FN ID…");
        tvError.setVisibility(View.GONE);
        buttons.setVisibility(View.GONE);
        spinner.setVisibility(View.VISIBLE);
        finished = false;

        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    FnConnect.Result r = FnConnect.resolve(fnid);
                    if (aborted()) {
                        return;
                    }
                    setStatus("正在登录…");

                    final String token = FnApi.login(r.relayBase, userName, userPass, r.cookie);
                    if (aborted()) {
                        return;
                    }
                    if (token == null) {
                        fail("登录失败", "账号或密码不对，或者该账号正被临时封禁。\n"
                                + "可以先用浏览器打开 " + r.relayBase + "/v/ 确认一下。");
                        return;
                    }

                    String base = r.relayBase;
                    if (r.lanBase.length() > 0) {
                        setStatus("正在尝试局域网直连…");
                        if (FnApi.verify(r.lanBase, token)) {
                            base = r.lanBase;
                            Log.i(TAG, "局域网可用，落 " + base);
                        } else {
                            Log.i(TAG, "局域网不可达，继续用中转 " + r.relayBase);
                        }
                    }
                    if (aborted()) {
                        return;
                    }
                    succeed(base, token);
                } catch (Exception e) {
                    if (aborted()) {
                        return;
                    }
                    String msg = e.getMessage();
                    fail("连接失败", msg == null || msg.length() == 0 ? "请检查网络后重试。" : msg);
                }
            }
        });
    }

    private boolean aborted() {
        return finished || isFinishing();
    }

    private void succeed(final String base, final String token) {
        finished = true;
        Log.i(TAG, "FN ID 登录成功: " + base);
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) {
                    return;
                }
                String account = userName.length() > 0 ? userName : "FN ID";
                Config.save(FnIdLoginActivity.this, base, token, account, "fnid", fnid);

                if (userPass.length() > 0) {
                    Config.saveCredential(FnIdLoginActivity.this, userPass, rememberPass);
                }
                setStatus("连接成功");
                spinner.setVisibility(View.GONE);
                setResult(RESULT_OK);
                finish();
            }
        });
    }

    private void fail(final String title, final String detail) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) {
                    return;
                }
                showError(title, detail);
            }
        });
    }

    private void showError(String title, String detail) {
        spinner.setVisibility(View.GONE);
        tvStatus.setText(title);
        tvStatus.setTextColor(TEXT);
        tvError.setText(detail);
        tvError.setVisibility(View.VISIBLE);
        buttons.setVisibility(View.VISIBLE);
    }

    private void setStatus(final String text) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing()) {
                    tvStatus.setText(text);
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        finished = true;
        ui.removeCallbacksAndMessages(null);
        worker.shutdownNow();
        super.onDestroy();
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }
}
