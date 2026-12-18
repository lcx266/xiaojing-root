package com.rish.root99490;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class CreditsActivity extends Activity {
    private static final int BG = 0xFFF7F4FE;
    private static final int SURFACE = 0xFFFFFFFF;
    private static final int INK = 0xFF17122B;
    private static final int MUTED = 0xFF7A7391;
    private static final int ACCENT = 0xFF6C4CFF;
    private static final int SOFT = 0xFFF1ECFF;
    private static final int LINE = 0xFFEAE2FC;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private void setElevationCompat(View v, int px) {
        try {
            v.getClass().getMethod("setElevation", float.class).invoke(v, (float) px);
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

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开链接：" + url, Toast.LENGTH_LONG).show();
        }
    }

    private void addSection(LinearLayout root, String text, boolean first) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTextColor(ACCENT);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(first ? 18 : 22);
        lp.bottomMargin = dp(8);
        lp.leftMargin = dp(4);
        root.addView(tv, lp);
    }

    private void addProject(LinearLayout root, String title, String author,
                            String license, String url, String desc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(roundRect(SURFACE, LINE, 1, 18));
        setElevationCompat(card, dp(1));
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openUrl(url); }
        });

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleView.setTextColor(INK);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(titleView, tlp);

        TextView lic = new TextView(this);
        lic.setText(license);
        lic.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lic.setTextColor(ACCENT);
        lic.setPadding(dp(8), dp(3), dp(8), dp(3));
        lic.setBackground(roundRect(SOFT, 0, 0, 999));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.leftMargin = dp(8);
        top.addView(lic, llp);
        card.addView(top);

        TextView authorView = new TextView(this);
        authorView.setText("作者：" + author + "  ·  " + desc);
        authorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        authorView.setTextColor(MUTED);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = dp(8);
        card.addView(authorView, alp);

        TextView urlView = new TextView(this);
        urlView.setText(url + "  →");
        urlView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        urlView.setTextColor(ACCENT);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dp(7);
        card.addView(urlView, ulp);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(10);
        root.addView(card, clp);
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
        root.setPadding(dp(18), dp(14), dp(18), dp(34));
        scroll.addView(root);

        TextView back = new TextView(this);
        back.setText("← 返回");
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        back.setTextColor(ACCENT);
        back.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        back.setPadding(dp(4), dp(6), dp(12), dp(10));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        root.addView(back);

        TextView title = new TextView(this);
        title.setText("开源与致谢");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTextColor(INK);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("本工具用在以下开源项目与公开研究的肩上。点击卡片打开项目页面。");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(MUTED);
        sub.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(8);
        root.addView(sub, slp);

        addSection(root, "漏洞研究", true);
        addProject(root,
                "CVE-2026-99490 Wacom shared->pen UAF · vivo 系适配（Android arm64）",
                "喵咪喵喵喵咪", "AGPL-3.0",
                "https://github.com/mlc727/CVE-2026-99490",
                "vivo 系适配实现（本工具使用）");
        addProject(root,
                "Clean-room CVE-2026-99490 Wacom shared->pen UAF write-study harness（Android arm64）",
                "青木信史", "MPL-2.0",
                "https://github.com/Aoki-Shinshi/CVE-2026-99490",
                "上游漏洞研究 / clean-room harness");

        addSection(root, "Root 框架", false);
        addProject(root,
                "KernelSU",
                "tiann", "GPL-3.0",
                "https://github.com/tiann/KernelSU",
                "内核模块、ksud 与 su 实现");
        addProject(root,
                "SukiSU Ultra / SukiSU Nova",
                "SukiSU-Ultra", "GPL-3.0",
                "https://github.com/SukiSU-Ultra/SukiSU-Ultra",
                "管理器与内核模块");

        addSection(root, "运行时与工具链", false);
        addProject(root,
                "Shizuku",
                "RikkaApps", "Apache-2.0",
                "https://github.com/RikkaApps/Shizuku",
                "以 ADB shell 身份执行提权链");
        addProject(root,
                "Android Open Source Project",
                "Google / AOSP", "Apache-2.0",
                "https://source.android.com",
                "aapt2 / D8 / apksigner 与系统构建基础");

        TextView thanks = new TextView(this);
        thanks.setText("特别感谢青木信史公开 CVE-2026-99490，感谢喵咪喵喵喵咪的 vivo 系适配；感谢 KernelSU、SukiSU、Shizuku 等开源项目。");
        thanks.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        thanks.setTextColor(MUTED);
        thanks.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams thlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        thlp.topMargin = dp(16);
        thlp.leftMargin = dp(4);
        root.addView(thanks, thlp);

        setContentView(scroll);
        scroll.post(new Runnable() {
            public void run() { scroll.scrollTo(0, 0); }
        });
    }
}
