package com.rish.root99490;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.text.method.ScrollingMovementMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;

public class MainActivity extends Activity {
    private static final int BG = 0xFFF7F4FE;
    private static final int SURFACE = 0xFFFFFFFF;
    private static final int INK = 0xFF17122B;
    private static final int MUTED = 0xFF7A7391;
    private static final int ACCENT = 0xFF6C4CFF;
    private static final int ACCENT_LIGHT = 0xFF9A82FF;
    private static final int ACCENT_SOFT = 0xFFF1ECFF;
    private static final int LOG_BG = 0xFF17132E;
    private static final int LINE = 0xFFEAE2FC;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView statusView;
    private TextView statusChip;
    private TextView timeView;
    private TextView logView;
    private ScrollView logScroll;
    private Button authBtn, startBtn, refreshBtn;
    private RadioGroup managerGroup;
    private RadioButton rbNova, rbKsu;
    private volatile boolean running = false;
    private final StringBuilder logBuf = new StringBuilder();
    private Runnable ticker;

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
            new Shizuku.OnRequestPermissionResultListener() {
                @Override
                public void onRequestPermissionResult(final int requestCode, final int grantResult) {
                    handler.post(new Runnable() {
                        public void run() {
                            refreshStatus();
                            toast(requestCode == 0 && grantResult == 0
                                    ? "Shizuku 权限已授权" : "Shizuku 权限被拒绝");
                        }
                    });
                }
            };

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private void setElevationCompat(View v, int px) {
        try {
            v.getClass().getMethod("setElevation", float.class).invoke(v, (float) px);
        } catch (Throwable ignore) {}
    }

    private void setLetterSpacingCompat(TextView v, float spacing) {
        try {
            v.getClass().getMethod("setLetterSpacing", float.class).invoke(v, spacing);
        } catch (Throwable ignore) {}
    }

    private void setButtonTintCompat(RadioButton rb, ColorStateList csl) {
        try {
            rb.getClass().getMethod("setButtonTintList", ColorStateList.class).invoke(rb, csl);
        } catch (Throwable ignore) {}
    }

    private void setWindowBarColor(String method, int color) {
        try {
            getWindow().getClass().getMethod(method, int.class).invoke(getWindow(), color);
        } catch (Throwable ignore) {}
    }

    private GradientDrawable roundRect(int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(roundRect(SURFACE, LINE, 1, 20));
        setElevationCompat(card, dp(1));
        return card;
    }

    private TextView makeLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTextColor(INK);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return tv;
    }

    private LinearLayout makeInfoRow(String label, String value, int valueColor) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        l.setTextColor(MUTED);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(70),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(l, llp);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        v.setTextColor(valueColor);
        v.setGravity(Gravity.END);
        v.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(v, vlp);
        return row;
    }

    private void setChip(TextView chip, String text, int bg, int fg) {
        chip.setText(text);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        chip.setTextColor(fg);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setPadding(dp(10), dp(4), dp(10), dp(4));
        chip.setBackground(roundRect(bg, 0, 0, 999));
    }

    private void stylePrimary(Button b) {
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{ACCENT, ACCENT_LIGHT});
        g.setCornerRadius(dp(18));
        b.setBackground(g);
        setElevationCompat(b, dp(2));
        b.setPadding(dp(16), dp(4), dp(16), dp(4));
    }

    private void styleSecondary(Button b) {
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(ACCENT);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setBackground(roundRect(0xFFF3EEFF, 0xFFE4DBFF, 1, 14));
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setWindowBarColor("setStatusBarColor", BG);
        setWindowBarColor("setNavigationBarColor", BG);
        getWindow().getDecorView().setSystemUiVisibility(0x2000 | 0x10);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(28));
        scroll.addView(root);

        // ── Header ──
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("小鲸提权 · PD2463");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 27);
        title.setTextColor(INK);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        header.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("CVE-2026-99490 · v1.8\n6.6.127-android15-8-g74f250df7ca1 · 适配 SukiSU Nova / KernelSU 官方");
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        subtitle.setTextColor(MUTED);
        subtitle.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(6);
        header.addView(subtitle, subLp);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(4);
        root.addView(header, hlp);

        // ── Shizuku status card ──
        LinearLayout statusCard = makeCard();
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView statusLabel = makeLabel("Shizuku 服务");
        statusLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusRow.addView(statusLabel);
        statusChip = new TextView(this);
        statusRow.addView(statusChip);
        statusCard.addView(statusRow);

        statusView = new TextView(this);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusView.setTextColor(INK);
        statusView.setLineSpacing(dp(3), 1f);
        statusView.setText("正在检查 Shizuku…");
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svlp.topMargin = dp(10);
        statusCard.addView(statusView, svlp);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(14);
        root.addView(statusCard, slp);

        // ── Device info card ──
        LinearLayout devCard = makeCard();
        devCard.setPadding(dp(18), dp(10), dp(18), dp(10));
        String kernelVer = System.getProperty("os.version");
        if (kernelVer == null || kernelVer.length() == 0) kernelVer = "—";
        boolean kernelMatch = kernelVer.contains("g74f250df7ca1");
        devCard.addView(makeInfoRow("机型", Build.MANUFACTURER + " " + Build.MODEL, INK));
        devCard.addView(makeInfoRow("内核", kernelVer, INK));
        devCard.addView(makeInfoRow("profile", kernelMatch ? "PD2463 · 匹配" : "PD2463 · 内核不匹配",
                kernelMatch ? ACCENT : 0xFFB42318));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(12);
        root.addView(devCard, dlp);

        // ── Run time card ──
        LinearLayout timeCard = makeCard();
        timeCard.addView(makeLabel("提权记录"));
        timeView = new TextView(this);
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        timeView.setTextColor(INK);
        timeView.setLineSpacing(dp(3), 1f);
        timeView.setText("提权时间：—");
        LinearLayout.LayoutParams tvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvlp.topMargin = dp(10);
        timeCard.addView(timeView, tvlp);
        LinearLayout.LayoutParams tclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tclp.topMargin = dp(12);
        root.addView(timeCard, tclp);

        // ── Manager card ──
        LinearLayout mgrCard = makeCard();
        mgrCard.addView(makeLabel("内核管理器"));
        TextView mgrHint = new TextView(this);
        mgrHint.setText("选择已安装的管理器（uapi7）");
        mgrHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        mgrHint.setTextColor(MUTED);
        LinearLayout.LayoutParams mhlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mhlp.topMargin = dp(6);
        mgrCard.addView(mgrHint, mhlp);

        managerGroup = new RadioGroup(this);
        managerGroup.setOrientation(RadioGroup.HORIZONTAL);
        managerGroup.setPadding(0, dp(4), 0, 0);
        ColorStateList radioText = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{ACCENT, INK});
        ColorStateList radioTint = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{ACCENT, 0xFF94A3B8});
        rbNova = new RadioButton(this);
        rbNova.setText("SukiSU Nova");
        rbNova.setId(1001);
        rbKsu = new RadioButton(this);
        rbKsu.setText("KernelSU 官方");
        rbKsu.setId(1002);
        for (RadioButton rb : new RadioButton[]{rbNova, rbKsu}) {
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            rb.setTextColor(radioText);
            setButtonTintCompat(rb, radioTint);
            rb.setPadding(0, dp(4), 0, dp(4));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            managerGroup.addView(rb, rlp);
        }
        managerGroup.check(rbNova.getId());
        mgrCard.addView(managerGroup);

        LinearLayout.LayoutParams mclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mclp.topMargin = dp(12);
        root.addView(mgrCard, mclp);

        // ── Actions ──
        startBtn = new Button(this);
        startBtn.setText("开始提权");
        stylePrimary(startBtn);
        startBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startChain(); }
        });
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        sblp.topMargin = dp(16);
        root.addView(startBtn, sblp);

        LinearLayout secondaryRow = new LinearLayout(this);
        secondaryRow.setOrientation(LinearLayout.HORIZONTAL);
        authBtn = new Button(this);
        authBtn.setText("请求 Shizuku 权限");
        styleSecondary(authBtn);
        authBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { requestShizukuPermission(); }
        });
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        ablp.rightMargin = dp(5);
        secondaryRow.addView(authBtn, ablp);

        refreshBtn = new Button(this);
        refreshBtn.setText("刷新状态");
        styleSecondary(refreshBtn);
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { refreshStatus(); }
        });
        LinearLayout.LayoutParams rblp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        rblp.leftMargin = dp(5);
        secondaryRow.addView(refreshBtn, rblp);

        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srlp.topMargin = dp(10);
        root.addView(secondaryRow, srlp);

        // ── Credits link ──
        TextView credits = new TextView(this);
        credits.setText("开源与致谢 · 查看用到的开源项目 →");
        credits.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        credits.setTextColor(ACCENT);
        credits.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        credits.setPadding(dp(4), dp(12), dp(4), dp(4));
        credits.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CreditsActivity.class));
            }
        });
        root.addView(credits);

        // ── Log card ──
        LinearLayout logCard = makeCard();
        LinearLayout logHeader = new LinearLayout(this);
        logHeader.setOrientation(LinearLayout.HORIZONTAL);
        logHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView logLabel = makeLabel("运行日志");
        logLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        logHeader.addView(logLabel);
        TextView liveChip = new TextView(this);
        setChip(liveChip, "实时输出", ACCENT_SOFT, ACCENT);
        logHeader.addView(liveChip);
        logCard.addView(logHeader);

        logScroll = new ScrollView(this);
        logScroll.setBackground(roundRect(LOG_BG, 0, 0, 16));
        logScroll.setPadding(dp(12), dp(10), dp(12), dp(10));
        logScroll.setFillViewport(false);

        logView = new TextView(this);
        logView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextColor(0xFFEDE8FF);
        logView.setLineSpacing(dp(2), 1f);
        logView.setText("等待开始…\n");
        logView.setMovementMethod(new ScrollingMovementMethod());
        logScroll.addView(logView);

        LinearLayout.LayoutParams lslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(280));
        lslp.topMargin = dp(10);
        logCard.addView(logScroll, lslp);

        LinearLayout.LayoutParams lclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lclp.topMargin = dp(14);
        root.addView(logCard, lclp);

        // ── Footer hint ──
        TextView foot = new TextView(this);
        foot.setText("临时 root：重启后消失，每次开机重新点一次。\n"
                + "需 Shizuku 常驻（ADB / 无线调试）。\n"
                + "会走 CVE-2026-99490 内核漏洞路径，失败/成功后不建议同 boot 重试，不确定就重启。");
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        foot.setTextColor(MUTED);
        foot.setGravity(Gravity.START);
        foot.setLineSpacing(dp(3), 1f);
        foot.setPadding(dp(4), 0, dp(4), 0);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(16);
        root.addView(foot, flp);

        setContentView(scroll);
        scroll.setFocusableInTouchMode(true);
        scroll.requestFocus();
        scroll.post(new Runnable() {
            public void run() { scroll.scrollTo(0, 0); }
        });
        try {
            Shizuku.addRequestPermissionResultListener(permissionListener);
        } catch (Throwable ignore) {
        }
        refreshStatus();
    }

    @Override
    protected void onDestroy() {
        if (ticker != null) handler.removeCallbacks(ticker);
        try {
            Shizuku.removeRequestPermissionResultListener(permissionListener);
        } catch (Throwable ignore) {
        }
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private void requestShizukuPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                toast("Shizuku 服务未连接：请先启动 Shizuku（需 ADB/无线调试模式）");
                return;
            }
            if (Shizuku.checkSelfPermission() == 0) {
                toast("Shizuku 权限已授权");
                refreshStatus();
                return;
            }
            Shizuku.requestPermission(0);
            toast("请在 Shizuku 弹窗中允许权限");
        } catch (Throwable t) {
            toast("请求权限失败：" + t);
        }
    }

    private void refreshStatus() {
        try {
            if (Shizuku.pingBinder()) {
                int uid = Shizuku.getUid();
                int ver = Shizuku.getVersion();
                String ctx = "";
                try { ctx = Shizuku.getSELinuxContext(); } catch (Throwable ignore) {}
                boolean granted = false;
                try { granted = (Shizuku.checkSelfPermission() == 0); } catch (Throwable ignore) {}
                String mode;
                if (uid == 2000) {
                    mode = "shell (ADB) 可用";
                    setChip(statusChip, "已连接", 0xFFDCFCE7, 0xFF166534);
                } else {
                    mode = "非 shell（请用无线调试重新启动 Shizuku）";
                    setChip(statusChip, "已连接", 0xFFFEF3C7, 0xFF92400E);
                }
                statusView.setText("服务 uid=" + uid + "  ·  版本=" + ver
                        + "\ncontext=" + (ctx.isEmpty() ? "—" : ctx)
                        + "\n权限：" + (granted ? "已授权" : "未授权") + "  ·  模式：" + mode);
                authBtn.setEnabled(!granted && !running);
                startBtn.setEnabled(granted && uid == 2000 && !running);
                authBtn.setAlpha(authBtn.isEnabled() ? 1f : 0.55f);
                startBtn.setAlpha(startBtn.isEnabled() ? 1f : 0.40f);
            } else {
                setChip(statusChip, "未连接", 0xFFFEE2E2, 0xFF991B1B);
                statusView.setText("请先启动 Shizuku（需通过 ADB 或无线调试启动）。\n当前未检测到 Shizuku 服务。");
                authBtn.setEnabled(true);
                startBtn.setEnabled(false);
                authBtn.setAlpha(1f);
                startBtn.setAlpha(0.40f);
            }
        } catch (Throwable t) {
            setChip(statusChip, "异常", 0xFFFEE2E2, 0xFF991B1B);
            statusView.setText("Shizuku 状态查询失败\n" + t);
            startBtn.setEnabled(false);
            startBtn.setAlpha(0.40f);
        }
    }

    private String selectedManager() {
        return managerGroup.getCheckedRadioButtonId() == rbKsu.getId()
                ? "me.weishu.kernelsu" : "com.sukisu.nova";
    }

    private void setButtonsEnabled(boolean enabled) {
        startBtn.setEnabled(enabled);
        refreshBtn.setEnabled(enabled);
        authBtn.setEnabled(enabled);
        managerGroup.setEnabled(enabled);
        rbNova.setEnabled(enabled);
        rbKsu.setEnabled(enabled);
        startBtn.setAlpha(enabled ? 1f : 0.40f);
        authBtn.setAlpha(enabled ? 1f : 0.55f);
        refreshBtn.setAlpha(enabled ? 1f : 0.55f);
        rbNova.setAlpha(enabled ? 1f : 0.55f);
        rbKsu.setAlpha(enabled ? 1f : 0.55f);
    }

    private void appendLog(final String s) {
        handler.post(new Runnable() {
            public void run() {
                logBuf.append(s);
                logView.setText(logBuf.toString());
                logScroll.post(new Runnable() {
                    public void run() { logScroll.fullScroll(View.FOCUS_DOWN); }
                });
            }
        });
    }

    private Thread readStream(final ParcelFileDescriptor pfd, final boolean isErr) {
        if (pfd == null) return null;
        // Keep the ParcelFileDescriptor alive via AutoCloseInputStream; using
        // new FileInputStream(pfd.getFileDescriptor()) lets the PFD be GC'd
        // and closed mid-run, killing the child with SIGPIPE (exit 141).
        final InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd);
        Thread t = new Thread(new Runnable() {
            public void run() {
                char[] buf = new char[1024];
                int n;
                try {
                    Reader r = new InputStreamReader(in, "UTF-8");
                    while ((n = r.read(buf)) > 0) {
                        final String s = new String(buf, 0, n);
                        appendLog(isErr ? "[err] " + s : s);
                    }
                } catch (Throwable ignore) {
                } finally {
                    try { in.close(); } catch (Throwable ignore) {}
                }
            }
        });
        t.start();
        return t;
    }

    private void startChain() {
        if (running) return;
        try {
            if (!Shizuku.pingBinder()) {
                toast("Shizuku 服务未连接");
                return;
            }
            int perm = Shizuku.checkSelfPermission();
            if (perm != 0) {
                Shizuku.requestPermission(0);
                toast("需要先授予 Shizuku 权限，允许后再点开始");
                return;
            }
        } catch (Throwable t) {
            toast("Shizuku 状态异常：" + t);
            return;
        }

        final String manager = selectedManager();
        final String appPkg = getPackageName();
        final String runner = getApplicationInfo().nativeLibraryDir + "/librunner.so";
        final String[] cmd = new String[]{"sh", runner, manager, appPkg};
        final String[] env = new String[]{
                "PATH=/system/bin:/system/xbin:/data/local/tmp",
                "TMPDIR=/data/local/tmp",
                "HOME=/data/local/tmp"
        };

        running = true;
        setButtonsEnabled(false);
        logBuf.setLength(0);
        logBuf.append("开始提权：管理器=").append(manager).append("\n");
        logView.setText(logBuf.toString());
        appendLog("sh " + runner + " " + manager + " " + appPkg + "\n\n");

        final long startedNs = System.nanoTime();
        final String startedText = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                Locale.getDefault()).format(new Date());
        timeView.setText("提权时间：" + startedText + "\n已用时：0.0 秒");
        if (ticker != null) handler.removeCallbacks(ticker);
        ticker = new Runnable() {
            public void run() {
                if (!running) return;
                double sec = (System.nanoTime() - startedNs) / 1e9;
                timeView.setText("提权时间：" + startedText + "\n已用时："
                        + String.format(Locale.US, "%.1f", sec) + " 秒");
                handler.postDelayed(this, 200);
            }
        };
        handler.post(ticker);

        new Thread(new Runnable() {
            public void run() {
                try {
                    IBinder binder = Shizuku.getBinder();
                    if (binder == null) throw new IllegalStateException("Shizuku binder 为空");
                    IShizukuService svc = IShizukuService.Stub.asInterface(
                            new ShizukuBinderWrapper(binder));
                    IRemoteProcess proc = svc.newProcess(cmd, env, "/data/local/tmp");
                    Thread outT = readStream(proc.getInputStream(), false);
                    Thread errT = readStream(proc.getErrorStream(), true);
                    int rc = proc.waitFor();
                    if (outT != null) outT.join();
                    if (errT != null) errT.join();
                    final int frc = rc;
                    appendLog("\n[退出码 " + frc + "]\n");
                    if (frc == 0) {
                        appendLog("\n完成。若显示 RESULT_OK，内核 root 已就绪；请重启手机并按正常方式授权应用 su。\n");
                    }
                } catch (final Throwable t) {
                    appendLog("\n[错误] " + t.getClass().getSimpleName() + ": " + t.getMessage() + "\n");
                } finally {
                    final double elapsedSec = (System.nanoTime() - startedNs) / 1e9;
                    final String elapsedText = String.format(Locale.US, "%.2f", elapsedSec);
                    appendLog("\n[提权耗时 " + elapsedText + " 秒]\n");
                    running = false;
                    handler.post(new Runnable() {
                        public void run() {
                            if (ticker != null) {
                                handler.removeCallbacks(ticker);
                                ticker = null;
                            }
                            timeView.setText("提权时间：" + startedText + "\n耗时："
                                    + elapsedText + " 秒");
                            setButtonsEnabled(true);
                            refreshStatus();
                        }
                    });
                }
            }
        }).start();
    }
}
