package com.zhao.pocketdeck.ui.handheld;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
 * Native handheld-style frosted-glass quick-access side panel shown over the running game.
 * Gives one-tap access to live metrics, brightness, volume, FPS cap, power modes, screenshot,
 * full classic drawer, and exit — fully usable with both touch and gamepad D-pad/A/B.
 */
public final class PocketDeckQuickPanel {
    public interface Host {
        void onQuickFpsChanged(int limitFps, boolean thermalScaling);
        int getQuickCurrentFpsLimit();
        boolean isQuickThermalScalingEnabled();
        @Nullable float[] getQuickHudSummary(); // [avgFps, avgPowerW, peakTempC]
        void onQuickOpenFullDrawer();
        void onQuickExitGame();
    }

    private static final int COLOR_ACCENT = Color.parseColor("#62D6FF");
    private static final int COLOR_PANEL_BG = Color.parseColor("#E6101521");
    private static final int COLOR_CARD_BG = Color.parseColor("#33FFFFFF");
    private static final int COLOR_CARD_ACTIVE = Color.parseColor("#62D6FF");
    private static final int COLOR_DANGER_BG = Color.parseColor("#44FF5252");

    private final Activity activity;
    private final Host host;
    private FrameLayout overlay;
    private TextView statsLine;
    private final TextView[] fpsChips = new TextView[4];
    private final int[] fpsValues = new int[] { 30, 45, 60, 0 };
    private final String[] fpsLabels = new String[] { "30", "45", "60", "不限" };
    private final TextView[] modeChips = new TextView[3];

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
        if (overlay != null && overlay.getParent() instanceof ViewGroup) {
            ((ViewGroup) overlay.getParent()).removeView(overlay);
        }
        overlay = null;
    }

    public void show() {
        if (isShowing()) {
            refreshState();
            return;
        }
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;

        overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(Color.parseColor("#7306080D"));
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setOnClickListener(v -> dismiss());
        overlay.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN &&
                    (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B)) {
                dismiss();
                return true;
            }
            return false;
        });

        // Right-side glass panel
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(COLOR_PANEL_BG);
        panelBg.setCornerRadius(dp(18));
        panelBg.setStroke(dp(1), Color.parseColor("#38FFFFFF"));
        panel.setBackground(panelBg);
        panel.setClickable(true);

        // Title row
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = makeText("PocketDeck 快捷面板", 15, Color.WHITE, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeBtn = makeChip("×", false);
        closeBtn.setOnClickListener(v -> dismiss());
        header.addView(closeBtn, marginStart(dp(8)));
        panel.addView(header);

        // Live metrics readout
        statsLine = makeText("采样中…", 11, Color.parseColor("#B8FFFFFF"), false);
        statsLine.setPadding(0, dp(6), 0, dp(10));
        panel.addView(statsLine);

        // Brightness slider
        panel.addView(makeSectionLabel("屏幕亮度"));
        SeekBar brightnessBar = new SeekBar(activity);
        brightnessBar.setMax(100);
        float currentBright = activity.getWindow().getAttributes().screenBrightness;
        brightnessBar.setProgress(currentBright >= 0f ? Math.round(currentBright * 100f) : 70);
        brightnessBar.setOnSeekBarChangeListener(new SimpleSeekListener(p -> {
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.05f, p / 100f);
            activity.getWindow().setAttributes(lp);
        }));
        panel.addView(brightnessBar, rowParams(0, dp(2), 0, dp(8)));

        // Volume slider
        panel.addView(makeSectionLabel("媒体音量"));
        AudioManager am = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        int maxVol = am != null ? Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) : 15;
        int curVol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : maxVol / 2;
        SeekBar volumeBar = new SeekBar(activity);
        volumeBar.setMax(maxVol);
        volumeBar.setProgress(curVol);
        volumeBar.setOnSeekBarChangeListener(new SimpleSeekListener(p -> {
            if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0);
        }));
        panel.addView(volumeBar, rowParams(0, dp(2), 0, dp(10)));

        // FPS quick chips
        panel.addView(makeSectionLabel("帧率上限"));
        LinearLayout fpsRow = new LinearLayout(activity);
        fpsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < fpsValues.length; i++) {
            final int limit = fpsValues[i];
            TextView chip = makeChip(fpsLabels[i], false);
            chip.setOnClickListener(v -> {
                host.onQuickFpsChanged(limit, host.isQuickThermalScalingEnabled());
                refreshState();
            });
            fpsChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            fpsRow.addView(chip, lp);
        }
        panel.addView(fpsRow, rowParams(0, dp(4), 0, dp(10)));

        // Power modes
        panel.addView(makeSectionLabel("一键能耗模式"));
        LinearLayout modeRow = new LinearLayout(activity);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] modeLabels = new String[] { "续航", "均衡", "性能" };
        final int[] modeFps = new int[] { 30, 45, 0 };
        final boolean[] modeThermal = new boolean[] { true, true, false };
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView chip = makeChip(modeLabels[i], false);
            chip.setOnClickListener(v -> {
                host.onQuickFpsChanged(modeFps[idx], modeThermal[idx]);
                refreshState();
            });
            modeChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            modeRow.addView(chip, lp);
        }
        panel.addView(modeRow, rowParams(0, dp(4), 0, dp(12)));

        // Action row 1: Screenshot + Full menu
        LinearLayout actionRow1 = new LinearLayout(activity);
        actionRow1.setOrientation(LinearLayout.HORIZONTAL);
        TextView shotBtn = makeActionBtn("截屏", COLOR_CARD_BG, Color.WHITE);
        shotBtn.setOnClickListener(v -> {
            dismiss();
            new Handler(Looper.getMainLooper()).postDelayed(this::takeScreenshot, 120L);
        });
        TextView drawerBtn = makeActionBtn("完整菜单", COLOR_CARD_BG, Color.WHITE);
        drawerBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickOpenFullDrawer();
        });
        actionRow1.addView(shotBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        drLp.leftMargin = dp(8);
        actionRow1.addView(drawerBtn, drLp);
        panel.addView(actionRow1, rowParams(0, 0, 0, dp(8)));

        // Action row 2: Resume + Exit
        LinearLayout actionRow2 = new LinearLayout(activity);
        actionRow2.setOrientation(LinearLayout.HORIZONTAL);
        TextView resumeBtn = makeActionBtn("继续游戏", COLOR_CARD_ACTIVE, Color.parseColor("#0A0D14"));
        resumeBtn.setOnClickListener(v -> dismiss());
        TextView exitBtn = makeActionBtn("退出游戏", COLOR_DANGER_BG, Color.parseColor("#FFB4AB"));
        exitBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickExitGame();
        });
        actionRow2.addView(resumeBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        exLp.leftMargin = dp(8);
        actionRow2.addView(exitBtn, exLp);
        panel.addView(actionRow2);

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(panel);

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT);
        panelLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        panelLp.setMargins(dp(16), dp(12), dp(16), dp(12));
        overlay.addView(scroll, panelLp);

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refreshState();
        resumeBtn.requestFocus();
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

        float[] summary = host.getQuickHudSummary();
        String fpsText = (summary != null && summary.length > 0 && summary[0] > 0f)
                ? String.format(Locale.US, "%.0f FPS", summary[0]) : "—";
        String pwrText = (summary != null && summary.length > 1 && summary[1] > 0f)
                ? String.format(Locale.US, "%.1f W", summary[1]) : "—";
        String tempText = (summary != null && summary.length > 2 && summary[2] > 0f)
                ? String.format(Locale.US, "%.0f°C", summary[2]) : "—";
        int batt = readBatteryPercent();
        String battText = batt >= 0 ? batt + "%" : "—";
        if (statsLine != null) {
            statsLine.setText("均帧 " + fpsText + "   ·   功耗 " + pwrText + "   ·   温度 " + tempText + "   ·   电量 " + battText);
        }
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
                if (copyResult == PixelCopy.SUCCESS) {
                    saveBitmapToPictures(bmp);
                } else {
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

    private TextView makeSectionLabel(String text) {
        return makeText(text, 11, Color.parseColor("#B0FFFFFF"), true);
    }

    private TextView makeText(String text, int sp, int color, boolean bold) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
        return tv;
    }

    private TextView makeChip(String text, boolean active) {
        TextView tv = makeText(text, 12, Color.WHITE, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(7), dp(10), dp(7));
        tv.setFocusable(true);
        styleChip(tv, active);
        return tv;
    }

    private void styleChip(TextView tv, boolean active) {
        if (tv == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(active ? COLOR_CARD_ACTIVE : COLOR_CARD_BG);
        bg.setCornerRadius(dp(99));
        tv.setBackground(bg);
        tv.setTextColor(active ? Color.parseColor("#0A0D14") : Color.WHITE);
    }

    private TextView makeActionBtn(String text, int bgColor, int fgColor) {
        TextView tv = makeText(text, 12, fgColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(9), dp(10), dp(9));
        tv.setFocusable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(12));
        tv.setBackground(bg);
        return tv;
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
