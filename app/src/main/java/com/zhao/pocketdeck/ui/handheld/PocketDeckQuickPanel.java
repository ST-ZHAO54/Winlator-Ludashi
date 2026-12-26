package com.zhao.pocketdeck.ui.handheld;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Refactored PocketDeck in-game frosted-glass sidebar menu.
 * Features real Android 12+ background blur (RenderEffect on underlying game view),
 * live metric stat tiles, 2 ergonomic tabs (快捷控制 / 画面工具), gamepad focus rings,
 * and pinned Continue / Exit actions.
 */
public final class PocketDeckQuickPanel {
    public interface Host {
        void onQuickFpsChanged(int limitFps, boolean thermalScaling);
        int getQuickCurrentFpsLimit();
        boolean isQuickThermalScalingEnabled();
        @Nullable float[] getQuickHudSummary(); // [avgFps, avgPowerW, peakTempC]
        @Nullable View getQuickBlurTargetView();
        boolean isQuickHudEnabled();
        void onQuickSetHudEnabled(boolean enabled);
        boolean isQuickTouchControlsVisible();
        void onQuickSetTouchControlsVisible(boolean visible);
        void onQuickToggleKeyboard();
        void onQuickResetControllers();
        void onQuickOpenFullDrawer();
        void onQuickExitGame();
    }

    private static final int COLOR_ACCENT = Color.parseColor("#62D6FF");
    private static final int COLOR_ACCENT_DARK = Color.parseColor("#0A0D14");
    private static final int COLOR_PANEL_BG = Color.parseColor("#C4101624");
    private static final int COLOR_PANEL_STROKE = Color.parseColor("#4DFFFFFF");
    private static final int COLOR_CARD_BG = Color.parseColor("#26FFFFFF");
    private static final int COLOR_CARD_SUBTLE = Color.parseColor("#1AFFFFFF");
    private static final int COLOR_DANGER_BG = Color.parseColor("#4DFF5252");
    private static final int COLOR_DANGER_TEXT = Color.parseColor("#FFB4AB");
    private static final int COLOR_OK_BG = Color.parseColor("#2E7CE38B");
    private static final int COLOR_OK_TEXT = Color.parseColor("#7CE38B");

    private final Activity activity;
    private final Host host;
    private FrameLayout overlay;
    private View blurredTarget;

    private int activeTab = 0; // 0 = 快捷控制, 1 = 画面工具
    private TextView tabQuickBtn;
    private TextView tabToolsBtn;
    private LinearLayout quickTabBody;
    private LinearLayout toolsTabBody;

    private TextView statFpsValue;
    private TextView statPowerValue;
    private TextView statTempValue;
    private TextView statBatteryValue;

    private TextView brightnessValueLabel;
    private TextView volumeValueLabel;

    private final int[] fpsValues = new int[] { 20, 30, 40, 45, 60, 0 };
    private final String[] fpsLabels = new String[] { "20", "30", "40", "45", "60", "不限" };
    private final TextView[] fpsChips = new TextView[6];
    private final TextView[] modeChips = new TextView[3];

    private TextView hudToggleBadge;
    private TextView touchToggleBadge;
    private TextView thermalToggleBadge;

    public PocketDeckQuickPanel(@NonNull Activity activity, @NonNull Host host) {
        this.activity = activity;
        this.host = host;
    }

    public boolean isShowing() {
        return overlay != null && overlay.getParent() != null && overlay.getVisibility() == View.VISIBLE;
    }

    public void toggle() {
        if (isShowing()) dismiss();
        else show();
    }

    public void dismiss() {
        clearBackdropBlur();
        if (overlay != null && overlay.getParent() instanceof ViewGroup) {
            ((ViewGroup) overlay.getParent()).removeView(overlay);
        }
        overlay = null;
    }

    private void applyBackdropBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        View target = host.getQuickBlurTargetView();
        if (target == null) return;
        try {
            target.setRenderEffect(RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP));
            blurredTarget = target;
        } catch (Throwable ignored) {}
    }

    private void clearBackdropBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        if (blurredTarget != null) {
            try {
                blurredTarget.setRenderEffect(null);
            } catch (Throwable ignored) {}
            blurredTarget = null;
        }
    }

    public void show() {
        if (isShowing()) {
            refreshState();
            return;
        }
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;

        applyBackdropBlur();

        overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(Color.parseColor("#5C060910"));
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setAlpha(0f);
        overlay.setOnClickListener(v -> dismiss());
        overlay.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN &&
                    (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B)) {
                dismiss();
                return true;
            }
            return false;
        });

        // Floating frosted-glass sidebar card on the right
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(COLOR_PANEL_BG);
        panelBg.setCornerRadius(dp(22));
        panelBg.setStroke(dp(1), COLOR_PANEL_STROKE);
        panel.setBackground(panelBg);
        panel.setClickable(true);

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(activity);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(COLOR_ACCENT);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(9), dp(9));
        dotLp.rightMargin = dp(8);
        header.addView(dot, dotLp);

        TextView title = makeText("PocketDeck", 15, Color.WHITE, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeBtn = makeFocusableChip("×", false, 14);
        closeBtn.setOnClickListener(v -> dismiss());
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(dp(32), dp(32));
        header.addView(closeBtn, closeLp);
        panel.addView(header);

        // Live metrics 4-tile grid
        LinearLayout statsRow = new LinearLayout(activity);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statFpsValue = makeStatTile(statsRow, "均帧", "—", false);
        statPowerValue = makeStatTile(statsRow, "功耗", "—", true);
        statTempValue = makeStatTile(statsRow, "峰值温", "—", true);
        statBatteryValue = makeStatTile(statsRow, "电量", "—", true);
        panel.addView(statsRow, rowParams(0, dp(10), 0, dp(10)));

        // Segmented tab pill
        LinearLayout tabBar = new LinearLayout(activity);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(dp(4), dp(4), dp(4), dp(4));
        GradientDrawable tabBarBg = new GradientDrawable();
        tabBarBg.setColor(COLOR_CARD_SUBTLE);
        tabBarBg.setCornerRadius(dp(99));
        tabBar.setBackground(tabBarBg);

        tabQuickBtn = makeFocusableChip("快捷控制", activeTab == 0, 12);
        tabQuickBtn.setOnClickListener(v -> switchTab(0));
        tabToolsBtn = makeFocusableChip("画面工具", activeTab == 1, 12);
        tabToolsBtn.setOnClickListener(v -> switchTab(1));
        tabBar.addView(tabQuickBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams t2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        t2Lp.leftMargin = dp(4);
        tabBar.addView(tabToolsBtn, t2Lp);
        panel.addView(tabBar, rowParams(0, 0, 0, dp(10)));

        // Scrollable tab content
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout bodyHolder = new FrameLayout(activity);
        quickTabBody = buildQuickTab();
        toolsTabBody = buildToolsTab();
        bodyHolder.addView(quickTabBody);
        bodyHolder.addView(toolsTabBody);
        scroll.addView(bodyHolder);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Pinned footer bar
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        TextView resumeBtn = makeActionBtn("继续游戏", COLOR_ACCENT, COLOR_ACCENT_DARK);
        resumeBtn.setOnClickListener(v -> dismiss());
        TextView exitBtn = makeActionBtn("退出游戏", COLOR_DANGER_BG, COLOR_DANGER_TEXT);
        exitBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickExitGame();
        });
        footer.addView(resumeBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        exLp.leftMargin = dp(8);
        footer.addView(exitBtn, exLp);
        panel.addView(footer, rowParams(0, dp(10), 0, 0));

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(dp(332), ViewGroup.LayoutParams.MATCH_PARENT);
        panelLp.gravity = Gravity.END;
        panelLp.setMargins(dp(14), dp(12), dp(14), dp(12));
        overlay.addView(panel, panelLp);

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        switchTab(activeTab);
        refreshState();
        overlay.animate().alpha(1f).setDuration(180L).start();
        resumeBtn.requestFocus();
    }

    private LinearLayout buildQuickTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        // Brightness card
        LinearLayout brightCard = makeGlassCard();
        LinearLayout brightTop = new LinearLayout(activity);
        brightTop.setOrientation(LinearLayout.HORIZONTAL);
        brightTop.addView(makeSectionLabel("屏幕亮度"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        float currentBright = activity.getWindow().getAttributes().screenBrightness;
        int initBright = currentBright >= 0f ? Math.round(currentBright * 100f) : 70;
        brightnessValueLabel = makeText(initBright + "%", 11, COLOR_ACCENT, true);
        brightTop.addView(brightnessValueLabel);
        brightCard.addView(brightTop);
        SeekBar brightnessBar = makeStyledSeekBar(100, initBright, p -> {
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.05f, p / 100f);
            activity.getWindow().setAttributes(lp);
            if (brightnessValueLabel != null) brightnessValueLabel.setText(p + "%");
        });
        brightCard.addView(brightnessBar, rowParams(0, dp(4), 0, 0));
        col.addView(brightCard, rowParams(0, 0, 0, dp(8)));

        // Volume card
        LinearLayout volCard = makeGlassCard();
        LinearLayout volTop = new LinearLayout(activity);
        volTop.setOrientation(LinearLayout.HORIZONTAL);
        volTop.addView(makeSectionLabel("媒体音量"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        AudioManager am = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        int maxVol = am != null ? Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) : 15;
        int curVol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : maxVol / 2;
        int initVolPct = Math.round(curVol * 100f / maxVol);
        volumeValueLabel = makeText(initVolPct + "%", 11, COLOR_ACCENT, true);
        volTop.addView(volumeValueLabel);
        volCard.addView(volTop);
        SeekBar volumeBar = makeStyledSeekBar(maxVol, curVol, p -> {
            if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0);
            if (volumeValueLabel != null) volumeValueLabel.setText(Math.round(p * 100f / maxVol) + "%");
        });
        volCard.addView(volumeBar, rowParams(0, dp(4), 0, 0));
        col.addView(volCard, rowParams(0, 0, 0, dp(8)));

        // FPS cap card
        LinearLayout fpsCard = makeGlassCard();
        fpsCard.addView(makeSectionLabel("帧率上限"));
        LinearLayout fpsRow = new LinearLayout(activity);
        fpsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < fpsValues.length; i++) {
            final int limit = fpsValues[i];
            TextView chip = makeFocusableChip(fpsLabels[i], false, 11);
            chip.setPadding(dp(4), dp(7), dp(4), dp(7));
            chip.setOnClickListener(v -> {
                host.onQuickFpsChanged(limit, host.isQuickThermalScalingEnabled());
                refreshState();
            });
            fpsChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            fpsRow.addView(chip, lp);
        }
        fpsCard.addView(fpsRow, rowParams(0, dp(6), 0, 0));
        col.addView(fpsCard, rowParams(0, 0, 0, dp(8)));

        // Power modes card
        LinearLayout modeCard = makeGlassCard();
        modeCard.addView(makeSectionLabel("一键能耗模式"));
        LinearLayout modeRow = new LinearLayout(activity);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] modeLabels = new String[] { "续航\n30+温控", "均衡\n45+温控", "性能\n不限帧" };
        final int[] modeFps = new int[] { 30, 45, 0 };
        final boolean[] modeThermal = new boolean[] { true, true, false };
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView chip = makeFocusableChip(modeLabels[i], false, 11);
            chip.setPadding(dp(6), dp(8), dp(6), dp(8));
            chip.setOnClickListener(v -> {
                host.onQuickFpsChanged(modeFps[idx], modeThermal[idx]);
                refreshState();
            });
            modeChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            modeRow.addView(chip, lp);
        }
        modeCard.addView(modeRow, rowParams(0, dp(6), 0, 0));
        col.addView(modeCard, rowParams(0, 0, 0, dp(8)));

        // Quick actions row
        LinearLayout quickActions = new LinearLayout(activity);
        quickActions.setOrientation(LinearLayout.HORIZONTAL);
        TextView shotBtn = makeActionBtn("一键截屏", COLOR_CARD_BG, Color.WHITE);
        shotBtn.setOnClickListener(v -> {
            dismiss();
            new Handler(Looper.getMainLooper()).postDelayed(this::takeScreenshot, 140L);
        });
        TextView drawerBtn = makeActionBtn("完整高级菜单", COLOR_CARD_BG, Color.WHITE);
        drawerBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickOpenFullDrawer();
        });
        quickActions.addView(shotBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        drLp.leftMargin = dp(8);
        quickActions.addView(drawerBtn, drLp);
        col.addView(quickActions);

        return col;
    }

    private LinearLayout buildToolsTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        hudToggleBadge = addToggleRow(col, "性能监控浮窗（HUD）", "实时显示帧率、功耗与温度", () -> {
            host.onQuickSetHudEnabled(!host.isQuickHudEnabled());
            refreshState();
        });
        touchToggleBadge = addToggleRow(col, "触屏手柄按键", "显示或隐藏屏幕虚拟按键", () -> {
            host.onQuickSetTouchControlsVisible(!host.isQuickTouchControlsVisible());
            refreshState();
        });
        thermalToggleBadge = addToggleRow(col, "智能温控降频", "高温自动保护并延迟恢复", () -> {
            host.onQuickFpsChanged(host.getQuickCurrentFpsLimit(), !host.isQuickThermalScalingEnabled());
            refreshState();
        });

        TextView kbBtn = makeActionBtn("呼出虚拟键盘", COLOR_CARD_BG, Color.WHITE);
        kbBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickToggleKeyboard();
        });
        col.addView(kbBtn, rowParams(0, dp(4), 0, dp(8)));

        TextView resetPadBtn = makeActionBtn("重置手柄输入通道", COLOR_CARD_BG, Color.WHITE);
        resetPadBtn.setOnClickListener(v -> {
            host.onQuickResetControllers();
            Toast.makeText(activity, "已重置手柄输入状态", Toast.LENGTH_SHORT).show();
        });
        col.addView(resetPadBtn, rowParams(0, 0, 0, dp(8)));

        TextView fullBtn = makeActionBtn("打开完整高级菜单（驱动 / 滤镜 / 插帧）", COLOR_CARD_BG, COLOR_ACCENT);
        fullBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickOpenFullDrawer();
        });
        col.addView(fullBtn);

        return col;
    }

    private TextView addToggleRow(LinearLayout parent, String title, String subtitle, Runnable onClick) {
        LinearLayout card = makeGlassCard();
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(v -> onClick.run());

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.addView(makeText(title, 13, Color.WHITE, true));
        TextView sub = makeText(subtitle, 10, Color.parseColor("#A6FFFFFF"), false);
        sub.setPadding(0, dp(2), 0, 0);
        textCol.addView(sub);
        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = makeText("关", 11, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        card.addView(badge, marginStart(dp(8)));

        parent.addView(card, rowParams(0, 0, 0, dp(8)));
        return badge;
    }

    private void switchTab(int tab) {
        activeTab = tab;
        if (quickTabBody != null) quickTabBody.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        if (toolsTabBody != null) toolsTabBody.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        styleChip(tabQuickBtn, tab == 0);
        styleChip(tabToolsBtn, tab == 1);
    }

    private void refreshState() {
        int fps = host.getQuickCurrentFpsLimit();
        boolean thermal = host.isQuickThermalScalingEnabled();
        for (int i = 0; i < fpsValues.length; i++) {
            styleChip(fpsChips[i], fps == fpsValues[i]);
        }
        styleChip(modeChips[0], fps == 30 && thermal);
        styleChip(modeChips[1], fps == 45 && thermal);
        styleChip(modeChips[2], fps == 0 && !thermal);

        styleToggleBadge(hudToggleBadge, host.isQuickHudEnabled());
        styleToggleBadge(touchToggleBadge, host.isQuickTouchControlsVisible());
        styleToggleBadge(thermalToggleBadge, thermal);

        float[] summary = host.getQuickHudSummary();
        if (statFpsValue != null) {
            statFpsValue.setText(summary != null && summary.length > 0 && summary[0] > 0f
                    ? String.format(Locale.US, "%.0f", summary[0]) : "—");
        }
        if (statPowerValue != null) {
            statPowerValue.setText(summary != null && summary.length > 1 && summary[1] > 0f
                    ? String.format(Locale.US, "%.1fW", summary[1]) : "—");
        }
        if (statTempValue != null) {
            statTempValue.setText(summary != null && summary.length > 2 && summary[2] > 0f
                    ? String.format(Locale.US, "%.0f°", summary[2]) : "—");
        }
        if (statBatteryValue != null) {
            int batt = readBatteryPercent();
            statBatteryValue.setText(batt >= 0 ? batt + "%" : "—");
        }
    }

    private void styleToggleBadge(TextView badge, boolean on) {
        if (badge == null) return;
        badge.setText(on ? "开" : "关");
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(on ? COLOR_OK_BG : COLOR_CARD_BG);
        bg.setCornerRadius(dp(99));
        bg.setStroke(dp(1), on ? Color.parseColor("#807CE38B") : Color.parseColor("#28FFFFFF"));
        badge.setBackground(bg);
        badge.setTextColor(on ? COLOR_OK_TEXT : Color.parseColor("#B0FFFFFF"));
    }

    private void takeScreenshot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(activity, "当前系统版本不支持快捷截屏", Toast.LENGTH_SHORT).show();
            return;
        }
        View decor = activity.getWindow().getDecorView();
        int w = decor.getWidth();
        int h = decor.getHeight();
        if (w <= 0 || h <= 0) return;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            PixelCopy.request(activity.getWindow(), bmp, copyResult -> {
                if (copyResult == PixelCopy.SUCCESS) saveBitmapToPictures(bmp);
                else {
                    bmp.recycle();
                    Toast.makeText(activity, "截屏失败 (" + copyResult + ")", Toast.LENGTH_SHORT).show();
                }
            }, new Handler(Looper.getMainLooper()));
        } catch (Throwable t) {
            bmp.recycle();
            Toast.makeText(activity, "截屏失败: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveBitmapToPictures(@NonNull Bitmap bmp) {
        new Thread(() -> {
            String name = "PocketDeck_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".png";
            boolean ok = false;
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    android.content.ContentValues values = new android.content.ContentValues();
                    values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PocketDeck");
                    android.net.Uri uri = activity.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                    if (uri != null) {
                        try (OutputStream out = activity.getContentResolver().openOutputStream(uri)) {
                            if (out != null) ok = bmp.compress(Bitmap.CompressFormat.PNG, 95, out);
                        }
                    }
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "PocketDeck");
                    if (!dir.exists()) dir.mkdirs();
                    File outFile = new File(dir, name);
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        ok = bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
                    }
                }
            } catch (Throwable ignored) {
                ok = false;
            } finally {
                bmp.recycle();
            }
            final boolean saved = ok;
            activity.runOnUiThread(() -> Toast.makeText(
                    activity,
                    saved ? "已保存截屏至 Pictures/PocketDeck" : "保存截屏失败",
                    Toast.LENGTH_SHORT
            ).show());
        }).start();
    }

    private int readBatteryPercent() {
        try {
            Intent batt = activity.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (batt == null) return -1;
            int level = batt.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batt.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) return Math.round(level * 100f / scale);
        } catch (Throwable ignored) {}
        return -1;
    }

    private TextView makeStatTile(LinearLayout row, String label, String value, boolean withMargin) {
        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(4), dp(7), dp(4), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_CARD_SUBTLE);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor("#24FFFFFF"));
        tile.setBackground(bg);

        TextView val = makeText(value, 13, Color.WHITE, true);
        TextView lbl = makeText(label, 9, Color.parseColor("#99FFFFFF"), false);
        tile.addView(val);
        tile.addView(lbl);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (withMargin) lp.leftMargin = dp(6);
        row.addView(tile, lp);
        return val;
    }

    private LinearLayout makeGlassCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_CARD_SUBTLE);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), Color.parseColor("#26FFFFFF"));
        card.setBackground(bg);
        return card;
    }

    private SeekBar makeStyledSeekBar(int max, int progress, SimpleSeekListener.OnChange onChange) {
        SeekBar bar = new SeekBar(activity);
        bar.setMax(max);
        bar.setProgress(progress);
        bar.setProgressTintList(ColorStateList.valueOf(COLOR_ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        bar.setOnSeekBarChangeListener(new SimpleSeekListener(onChange));
        return bar;
    }

    private TextView makeSectionLabel(String text) {
        return makeText(text, 11, Color.parseColor("#CCFFFFFF"), true);
    }

    private TextView makeText(String text, int sp, int color, boolean bold) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
        return tv;
    }

    private TextView makeFocusableChip(String text, boolean active, int sp) {
        TextView tv = makeText(text, sp, Color.WHITE, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(7), dp(8), dp(7));
        tv.setFocusable(true);
        styleChip(tv, active);
        return tv;
    }

    private void styleChip(TextView tv, boolean active) {
        if (tv == null) return;
        tv.setBackground(makeFocusableBg(active ? COLOR_ACCENT : COLOR_CARD_BG, dp(99), active));
        tv.setTextColor(active ? COLOR_ACCENT_DARK : Color.WHITE);
    }

    private TextView makeActionBtn(String text, int bgColor, int fgColor) {
        TextView tv = makeText(text, 12, fgColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(10), dp(10), dp(10));
        tv.setFocusable(true);
        tv.setBackground(makeFocusableBg(bgColor, dp(12), false));
        return tv;
    }

    private StateListDrawable makeFocusableBg(int fillColor, int cornerRadius, boolean active) {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(fillColor);
        normal.setCornerRadius(cornerRadius);
        normal.setStroke(dp(1), active ? Color.parseColor("#99FFFFFF") : Color.parseColor("#22FFFFFF"));

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(fillColor);
        focused.setCornerRadius(cornerRadius);
        focused.setStroke(dp(2), COLOR_ACCENT);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[] { android.R.attr.state_focused }, focused);
        sld.addState(new int[] { android.R.attr.state_pressed }, focused);
        sld.addState(new int[] {}, normal);
        return sld;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, activity.getResources().getDisplayMetrics()));
    }

    private LinearLayout.LayoutParams rowParams(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(l, t, r, b);
        return lp;
    }

    private LinearLayout.LayoutParams marginStart(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = px;
        return lp;
    }

    private static final class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        interface OnChange { void onChange(int progress); }
        private final OnChange onChange;
        SimpleSeekListener(OnChange onChange) { this.onChange = onChange; }
        @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            if (fromUser) onChange.onChange(progress);
        }
        @Override public void onStartTrackingTouch(SeekBar seekBar) {}
        @Override public void onStopTrackingTouch(SeekBar seekBar) {}
    }
}
