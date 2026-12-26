package com.zhao.pocketdeck.ui.handheld;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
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
 * PocketDeck v2 left-side frosted-glass handheld console overlay.
 * Matches the approved 5-tab Steam Deck OLED / PS5 concept:
 *   概览 (Overview) | 性能 (Performance) | 画面 (Display) | 手柄 (Controls) | 系统 (System)
 */
public final class PocketDeckQuickPanel {
    public interface Host {
        // Basic power & FPS
        void onQuickFpsChanged(int limitFps, boolean thermalScaling);
        int getQuickCurrentFpsLimit();
        boolean isQuickThermalScalingEnabled();
        boolean isQuickDynamicRefreshEnabled();
        void onQuickSetDynamicRefreshEnabled(boolean enabled);
        @Nullable float[] getQuickHudSummary(); // [avgFps, avgPowerW, peakTempC]
        @Nullable View getQuickBlurTargetView();

        // Wine sync mode (per-game/container override, takes effect on next launch)
        @NonNull String getQuickSyncStatusLabel();
        @NonNull String getQuickWineSyncMode();
        void onQuickSetWineSyncMode(@NonNull String mode);

        // Graphics & Frame Generation (live renderer controls)
        boolean isQuickVulkanControlsAvailable();
        int getQuickFilterMode();          // 0=off, 2=SGSR, 3=FSR, 4=Lanczos2, 5=ColorBoost
        void onQuickSetFilterMode(int mode);
        int getQuickPostFXMode();          // 0=off, 1=DLS, 2=CRT, 3=HDR, 4=Natural
        void onQuickSetPostFXMode(int mode);
        int getQuickSharpness();           // 0..100
        void onQuickSetSharpness(int percent, boolean isFinal);
        boolean isQuickFrameGenEnabled();
        void onQuickSetFrameGenEnabled(boolean enabled);
        @NonNull String getQuickFrameGenEngine(); // "lsfg" or "wfg"
        void onQuickSetFrameGenEngine(@NonNull String engine);
        int getQuickFrameGenMultiplier();  // 2..4
        void onQuickSetFrameGenMultiplier(int multiplier);

        // HUD, Controls & Tools
        boolean isQuickHudEnabled();
        void onQuickSetHudEnabled(boolean enabled);
        boolean isQuickTouchControlsVisible();
        void onQuickSetTouchControlsVisible(boolean visible);
        void onQuickToggleKeyboard();
        void onQuickResetControllers();
        void onQuickOpenInputControls();
        void onQuickOpenPlayers();
        void onQuickOpenGyro();
        void onQuickOpenVibration();
        void onQuickOpenControllerTest();
        void onQuickOpenFullDrawer();
        void onQuickExitGame();
    }

    private static final int COLOR_ACCENT = Color.parseColor("#38C8FF");
    private static final int COLOR_ACCENT_DARK = Color.parseColor("#071018");
    private static final int COLOR_PANEL_BG = Color.parseColor("#D40E1420");
    private static final int COLOR_PANEL_STROKE = Color.parseColor("#3AFFFFFF");
    private static final int COLOR_CARD_BG = Color.parseColor("#1EFFFFFF");
    private static final int COLOR_CARD_SUBTLE = Color.parseColor("#14FFFFFF");
    private static final int COLOR_CARD_STROKE = Color.parseColor("#24FFFFFF");
    private static final int COLOR_DANGER_BG = Color.parseColor("#66E53935");
    private static final int COLOR_DANGER_TEXT = Color.parseColor("#FFD2CE");
    private static final int COLOR_OK_BG = Color.parseColor("#2E66E39A");
    private static final int COLOR_OK_TEXT = Color.parseColor("#7CF0A8");
    private static final int COLOR_TEXT_DIM = Color.parseColor("#A8FFFFFF");

    private final Activity activity;
    private final Host host;
    private FrameLayout overlay;
    private View blurredTarget;

    private int activeTab = 0; // 0=概览, 1=性能, 2=画面, 3=手柄, 4=系统
    private final LinearLayout[] tabItems = new LinearLayout[5];
    private final SidebarIconView[] tabIcons = new SidebarIconView[5];
    private final TextView[] tabLabels = new TextView[5];
    private final LinearLayout[] tabBodies = new LinearLayout[5];

    private TextView statFpsValue, statPowerValue, statTempValue, statBatteryValue;
    private TextView brightnessValueLabel, volumeValueLabel, sharpnessValueLabel;

    private final int[] fpsValues = new int[] { 30, 45, 60, 0 };
    private final String[] fpsLabels = new String[] { "30", "45", "60", "不限" };
    private final TextView[] fpsChips = new TextView[4];
    private final TextView[] modeChips = new TextView[3];

    private final String[] syncIds = new String[] { "auto", "ntsync", "fsync", "esync" };
    private final String[] syncLabels = new String[] { "自动", "ntsync", "fsync", "esync" };
    private final TextView[] syncChips = new TextView[4];
    private TextView dynamicRefreshBadge;
    private TextView thermalToggleBadge;
    private TextView hudToggleBadge;

    private final int[] filterValues = new int[] { 0, 2, 3, 4, 5 };
    private final String[] filterLabels = new String[] { "关", "SGSR", "FSR", "Lanczos", "色彩" };
    private final TextView[] filterChips = new TextView[5];

    private final int[] pfxValues = new int[] { 0, 1, 2, 3, 4 };
    private final String[] pfxLabels = new String[] { "关", "DLS", "CRT", "HDR", "自然" };
    private final TextView[] pfxChips = new TextView[5];

    private SeekBar sharpnessBar;
    private TextView fgToggleBadge;
    private TextView fgLsfgChip, fgWfgChip;
    private final TextView[] fgMultChips = new TextView[3];
    private TextView fgFormulaPill;

    private TextView touchToggleBadge;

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
            try { blurredTarget.setRenderEffect(null); } catch (Throwable ignored) {}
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
        overlay.setBackgroundColor(Color.parseColor("#5404070D"));
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setAlpha(0f);
        overlay.setOnClickListener(v -> dismiss());
        overlay.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                    dismiss();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_BUTTON_R1) {
                    switchTab((activeTab + 1) % 5);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_BUTTON_L1) {
                    switchTab((activeTab + 4) % 5);
                    return true;
                }
            }
            return false;
        });

        // Floating frosted-glass sidebar docked on the LEFT
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(10));
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(COLOR_PANEL_BG);
        panelBg.setCornerRadius(dp(20));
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

        TextView title = makeText("PocketDeck", 16, Color.WHITE, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeBtn = makeFocusableChip("×", false, 14);
        closeBtn.setPadding(0, 0, 0, 0);
        closeBtn.setOnClickListener(v -> dismiss());
        header.addView(closeBtn, new LinearLayout.LayoutParams(dp(30), dp(30)));
        panel.addView(header);

        // 4 live stat tiles
        LinearLayout statsRow = new LinearLayout(activity);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statFpsValue = makeStatTile(statsRow, "FPS", "—", false);
        statPowerValue = makeStatTile(statsRow, "功耗", "—", true);
        statTempValue = makeStatTile(statsRow, "温度", "—", true);
        statBatteryValue = makeStatTile(statsRow, "电量", "—", true);
        panel.addView(statsRow, rowParams(0, dp(8), 0, dp(9)));

        // 5 horizontal icon + label tabs
        LinearLayout tabBar = new LinearLayout(activity);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        String[] tabNames = new String[] { "概览", "性能", "画面", "手柄", "系统" };
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2), dp(6), dp(2), dp(6));
            item.setFocusable(true);
            item.setClickable(true);
            item.setOnClickListener(v -> switchTab(idx));

            SidebarIconView icon = new SidebarIconView(activity, idx);
            item.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));
            TextView lbl = makeText(tabNames[i], 10, COLOR_TEXT_DIM, true);
            lbl.setGravity(Gravity.CENTER);
            lbl.setPadding(0, dp(2), 0, 0);
            item.addView(lbl);

            tabItems[i] = item;
            tabIcons[i] = icon;
            tabLabels[i] = lbl;

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            tabBar.addView(item, lp);
        }
        panel.addView(tabBar, rowParams(0, 0, 0, dp(9)));

        // Scrollable tab content
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout bodyHolder = new FrameLayout(activity);
        tabBodies[0] = buildOverviewTab();
        tabBodies[1] = buildPerformanceTab();
        tabBodies[2] = buildDisplayTab();
        tabBodies[3] = buildControlsTab();
        tabBodies[4] = buildSystemTab();
        for (LinearLayout body : tabBodies) bodyHolder.addView(body);
        scroll.addView(bodyHolder);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Pinned footer: Resume + Exit
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        TextView resumeBtn = makeActionBtn("▶ 继续游戏", COLOR_ACCENT, COLOR_ACCENT_DARK);
        resumeBtn.setOnClickListener(v -> dismiss());
        TextView exitBtn = makeActionBtn("退出游戏", COLOR_DANGER_BG, COLOR_DANGER_TEXT);
        exitBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickExitGame();
        });
        footer.addView(resumeBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f));
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        exLp.leftMargin = dp(8);
        footer.addView(exitBtn, exLp);
        panel.addView(footer, rowParams(0, dp(8), 0, dp(4)));

        // Compact gamepad hint line
        TextView hint = makeText("A 确认   ·   B 返回   ·   LB / RB 切换标签", 9, Color.parseColor("#80FFFFFF"), false);
        hint.setGravity(Gravity.CENTER);
        panel.addView(hint);

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(dp(366), ViewGroup.LayoutParams.MATCH_PARENT);
        panelLp.gravity = Gravity.START;
        panelLp.setMargins(dp(10), dp(10), dp(10), dp(10));
        overlay.addView(panel, panelLp);

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        switchTab(activeTab);
        refreshState();
        overlay.animate().alpha(1f).setDuration(180L).start();
        resumeBtn.requestFocus();
    }

    // ---- Tab 0: 概览 (Overview) ----
    private LinearLayout buildOverviewTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        // Brightness
        LinearLayout brightCard = makeGlassCard();
        LinearLayout brightTop = makeHeaderRow("屏幕亮度");
        float currentBright = activity.getWindow().getAttributes().screenBrightness;
        int initBright = currentBright >= 0f ? Math.round(currentBright * 100f) : 70;
        brightnessValueLabel = makeValueBadge(initBright + "%");
        brightTop.addView(brightnessValueLabel);
        brightCard.addView(brightTop);
        brightCard.addView(makeStyledSeekBar(100, initBright, (p, isFinal) -> {
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.05f, p / 100f);
            activity.getWindow().setAttributes(lp);
            if (brightnessValueLabel != null) brightnessValueLabel.setText(p + "%");
        }), rowParams(0, dp(4), 0, 0));
        col.addView(brightCard, rowParams(0, 0, 0, dp(7)));

        // Volume
        LinearLayout volCard = makeGlassCard();
        LinearLayout volTop = makeHeaderRow("媒体音量");
        AudioManager am = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        int maxVol = am != null ? Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) : 15;
        int curVol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : maxVol / 2;
        volumeValueLabel = makeValueBadge(Math.round(curVol * 100f / maxVol) + "%");
        volTop.addView(volumeValueLabel);
        volCard.addView(volTop);
        volCard.addView(makeStyledSeekBar(maxVol, curVol, (p, isFinal) -> {
            if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0);
            if (volumeValueLabel != null) volumeValueLabel.setText(Math.round(p * 100f / maxVol) + "%");
        }), rowParams(0, dp(4), 0, 0));
        col.addView(volCard, rowParams(0, 0, 0, dp(7)));

        // FPS Limit
        LinearLayout fpsCard = makeGlassCard();
        fpsCard.addView(makeSectionLabel("帧率上限"));
        LinearLayout fpsRow = new LinearLayout(activity);
        fpsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < fpsValues.length; i++) {
            final int limit = fpsValues[i];
            TextView chip = makeFocusableChip(fpsLabels[i], false, 11);
            chip.setOnClickListener(v -> {
                host.onQuickFpsChanged(limit, host.isQuickThermalScalingEnabled());
                refreshState();
            });
            fpsChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            fpsRow.addView(chip, lp);
        }
        fpsCard.addView(fpsRow, rowParams(0, dp(6), 0, 0));
        col.addView(fpsCard, rowParams(0, 0, 0, dp(7)));

        // Power Mode
        LinearLayout modeCard = makeGlassCard();
        modeCard.addView(makeSectionLabel("能耗模式"));
        LinearLayout modeRow = new LinearLayout(activity);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] modeLabels = new String[] { "续航 30", "均衡 45", "性能 全开" };
        final int[] modeFps = new int[] { 30, 45, 0 };
        final boolean[] modeThermal = new boolean[] { true, true, false };
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView chip = makeFocusableChip(modeLabels[i], false, 11);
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
        col.addView(modeCard, rowParams(0, 0, 0, dp(7)));

        // Quick screenshot
        TextView shotBtn = makeActionBtn("一键截屏（保存至 Pictures/PocketDeck）", COLOR_CARD_BG, Color.WHITE);
        shotBtn.setOnClickListener(v -> {
            dismiss();
            new Handler(Looper.getMainLooper()).postDelayed(this::takeScreenshot, 140L);
        });
        col.addView(shotBtn);

        return col;
    }

    // ---- Tab 1: 性能 (Performance) ----
    private LinearLayout buildPerformanceTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        // Wine sync selector
        LinearLayout syncCard = makeGlassCard();
        LinearLayout syncTop = makeHeaderRow("Wine 同步后端");
        String statusText = host.getQuickSyncStatusLabel();
        boolean ntOk = statusText.contains("ntsync 可用");
        TextView statusBadge = makeText(statusText, 10, ntOk ? COLOR_OK_TEXT : COLOR_ACCENT, true);
        GradientDrawable sbBg = new GradientDrawable();
        sbBg.setColor(ntOk ? COLOR_OK_BG : COLOR_CARD_BG);
        sbBg.setCornerRadius(dp(99));
        statusBadge.setBackground(sbBg);
        statusBadge.setPadding(dp(8), dp(3), dp(8), dp(3));
        syncTop.addView(statusBadge);
        syncCard.addView(syncTop);

        LinearLayout syncRow = new LinearLayout(activity);
        syncRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 4; i++) {
            final String id = syncIds[i];
            TextView chip = makeFocusableChip(syncLabels[i], false, 11);
            chip.setOnClickListener(v -> {
                host.onQuickSetWineSyncMode(id);
                refreshState();
                Toast.makeText(activity, "已保存，下次重启游戏生效", Toast.LENGTH_SHORT).show();
            });
            syncChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(5);
            syncRow.addView(chip, lp);
        }
        syncCard.addView(syncRow, rowParams(0, dp(6), 0, dp(4)));
        syncCard.addView(makeText("若回放/过场出现慢动作，请先切至 esync 测试（重启生效）。", 10, COLOR_TEXT_DIM, false));
        col.addView(syncCard, rowParams(0, 0, 0, dp(7)));

        dynamicRefreshBadge = addToggleRow(col, "动态刷新率匹配", "锁 30/45/60 FPS 时自动匹配 60/90Hz 降功耗", () -> {
            host.onQuickSetDynamicRefreshEnabled(!host.isQuickDynamicRefreshEnabled());
            refreshState();
        });
        thermalToggleBadge = addToggleRow(col, "智能温控降频", "高温自动保护并延迟恢复帧率", () -> {
            host.onQuickFpsChanged(host.getQuickCurrentFpsLimit(), !host.isQuickThermalScalingEnabled());
            refreshState();
        });
        hudToggleBadge = addToggleRow(col, "性能监控浮窗（HUD）", "关闭可进一步降低合成与采样功耗", () -> {
            host.onQuickSetHudEnabled(!host.isQuickHudEnabled());
            refreshState();
        });

        return col;
    }

    // ---- Tab 2: 画面 (Display) ----
    private LinearLayout buildDisplayTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        if (!host.isQuickVulkanControlsAvailable()) {
            LinearLayout warn = makeGlassCard();
            warn.addView(makeText("当前渲染后端非 Vulkan，超分、滤镜与插帧仅在 Vulkan 模式下生效。", 11, Color.parseColor("#FFCC80"), false));
            col.addView(warn, rowParams(0, 0, 0, dp(7)));
        }

        // Upscaler
        LinearLayout filterCard = makeGlassCard();
        filterCard.addView(makeSectionLabel("超分辨率 / 缩放"));
        LinearLayout filterRow = new LinearLayout(activity);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < filterValues.length; i++) {
            final int mode = filterValues[i];
            TextView chip = makeFocusableChip(filterLabels[i], false, 10);
            chip.setPadding(dp(3), dp(6), dp(3), dp(6));
            chip.setOnClickListener(v -> { host.onQuickSetFilterMode(mode); refreshState(); });
            filterChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            filterRow.addView(chip, lp);
        }
        filterCard.addView(filterRow, rowParams(0, dp(6), 0, 0));
        col.addView(filterCard, rowParams(0, 0, 0, dp(7)));

        // PostFX
        LinearLayout pfxCard = makeGlassCard();
        pfxCard.addView(makeSectionLabel("后处理滤镜（PostFX）"));
        LinearLayout pfxRow = new LinearLayout(activity);
        pfxRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < pfxValues.length; i++) {
            final int mode = pfxValues[i];
            TextView chip = makeFocusableChip(pfxLabels[i], false, 10);
            chip.setPadding(dp(3), dp(6), dp(3), dp(6));
            chip.setOnClickListener(v -> { host.onQuickSetPostFXMode(mode); refreshState(); });
            pfxChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            pfxRow.addView(chip, lp);
        }
        pfxCard.addView(pfxRow, rowParams(0, dp(6), 0, 0));
        col.addView(pfxCard, rowParams(0, 0, 0, dp(7)));

        // Sharpness
        LinearLayout sharpCard = makeGlassCard();
        LinearLayout sharpTop = makeHeaderRow("锐度调节");
        sharpnessValueLabel = makeValueBadge(host.getQuickSharpness() + "%");
        sharpTop.addView(sharpnessValueLabel);
        sharpCard.addView(sharpTop);
        sharpnessBar = makeStyledSeekBar(100, host.getQuickSharpness(), (p, isFinal) -> {
            if (sharpnessValueLabel != null) sharpnessValueLabel.setText(p + "%");
            host.onQuickSetSharpness(p, isFinal);
        });
        sharpCard.addView(sharpnessBar, rowParams(0, dp(4), 0, 0));
        col.addView(sharpCard, rowParams(0, 0, 0, dp(7)));

        // Frame Generation
        LinearLayout fgCard = makeGlassCard();
        LinearLayout fgHeader = new LinearLayout(activity);
        fgHeader.setOrientation(LinearLayout.HORIZONTAL);
        fgHeader.setGravity(Gravity.CENTER_VERTICAL);
        fgHeader.setFocusable(true);
        fgHeader.setClickable(true);
        fgHeader.setOnClickListener(v -> {
            host.onQuickSetFrameGenEnabled(!host.isQuickFrameGenEnabled());
            refreshState();
        });
        fgHeader.addView(makeSectionLabel("帧生成插帧（LSFG / WFG）"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fgToggleBadge = makeText("关", 11, Color.WHITE, true);
        fgToggleBadge.setPadding(dp(10), dp(3), dp(10), dp(3));
        fgHeader.addView(fgToggleBadge);
        fgCard.addView(fgHeader);

        LinearLayout fgEngRow = new LinearLayout(activity);
        fgEngRow.setOrientation(LinearLayout.HORIZONTAL);
        fgLsfgChip = makeFocusableChip("LSFG", false, 11);
        fgLsfgChip.setOnClickListener(v -> { host.onQuickSetFrameGenEngine("lsfg"); refreshState(); });
        fgWfgChip = makeFocusableChip("WFG", false, 11);
        fgWfgChip.setOnClickListener(v -> { host.onQuickSetFrameGenEngine("wfg"); refreshState(); });
        fgEngRow.addView(fgLsfgChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams wfgLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wfgLp.leftMargin = dp(6);
        fgEngRow.addView(fgWfgChip, wfgLp);
        fgCard.addView(fgEngRow, rowParams(0, dp(6), 0, dp(6)));

        LinearLayout fgMultRow = new LinearLayout(activity);
        fgMultRow.setOrientation(LinearLayout.HORIZONTAL);
        fgMultRow.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 3; i++) {
            final int mult = i + 2;
            TextView mChip = makeFocusableChip(mult + "×", false, 11);
            mChip.setOnClickListener(v -> { host.onQuickSetFrameGenMultiplier(mult); refreshState(); });
            fgMultChips[i] = mChip;
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) mLp.leftMargin = dp(5);
            fgMultRow.addView(mChip, mLp);
        }
        fgFormulaPill = makeValueBadge("关闭");
        LinearLayout.LayoutParams fpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fpLp.leftMargin = dp(8);
        fgMultRow.addView(fgFormulaPill, fpLp);
        fgCard.addView(fgMultRow);
        col.addView(fgCard);

        return col;
    }

    // ---- Tab 3: 手柄 (Controls) ----
    private LinearLayout buildControlsTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        touchToggleBadge = addToggleRow(col, "触屏手柄按键", "显示或隐藏屏幕虚拟按键", () -> {
            host.onQuickSetTouchControlsVisible(!host.isQuickTouchControlsVisible());
            refreshState();
        });

        addToolRowPair(col, "触屏按键布局", () -> { dismiss(); host.onQuickOpenInputControls(); },
                "玩家槽位分配", () -> { dismiss(); host.onQuickOpenPlayers(); });
        addToolRowPair(col, "陀螺仪瞄准", () -> { dismiss(); host.onQuickOpenGyro(); },
                "手柄震动调节", () -> { dismiss(); host.onQuickOpenVibration(); });
        addToolRowPair(col, "手柄可视化测试", () -> { dismiss(); host.onQuickOpenControllerTest(); },
                "重置手柄通道", () -> {
                    host.onQuickResetControllers();
                    Toast.makeText(activity, "已重置手柄输入状态", Toast.LENGTH_SHORT).show();
                });

        return col;
    }

    // ---- Tab 4: 系统 (System) ----
    private LinearLayout buildSystemTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView kbBtn = makeActionBtn("呼出虚拟键盘", COLOR_CARD_BG, Color.WHITE);
        kbBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickToggleKeyboard();
        });
        col.addView(kbBtn, rowParams(0, 0, 0, dp(8)));

        TextView drawerBtn = makeActionBtn("打开传统高级抽屉（任务管理器 / Wine 工具）", COLOR_CARD_BG, COLOR_ACCENT);
        drawerBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickOpenFullDrawer();
        });
        col.addView(drawerBtn, rowParams(0, 0, 0, dp(8)));

        LinearLayout tip = makeGlassCard();
        tip.addView(makeText("提示：支持手柄 LB / RB 切换上方 5 个标签，方向键选择，A 确认，B 关闭。", 10, COLOR_TEXT_DIM, false));
        col.addView(tip);

        return col;
    }

    private void switchTab(int tab) {
        activeTab = Math.max(0, Math.min(4, tab));
        for (int i = 0; i < 5; i++) {
            boolean active = (i == activeTab);
            if (tabBodies[i] != null) tabBodies[i].setVisibility(active ? View.VISIBLE : View.GONE);
            if (tabItems[i] != null) {
                GradientDrawable normal = new GradientDrawable();
                normal.setColor(active ? Color.parseColor("#2A38C8FF") : Color.TRANSPARENT);
                normal.setCornerRadius(dp(12));
                normal.setStroke(dp(1), active ? COLOR_ACCENT : Color.TRANSPARENT);

                GradientDrawable focused = new GradientDrawable();
                focused.setColor(active ? Color.parseColor("#3838C8FF") : Color.parseColor("#1EFFFFFF"));
                focused.setCornerRadius(dp(12));
                focused.setStroke(dp(2), COLOR_ACCENT);

                StateListDrawable sld = new StateListDrawable();
                sld.addState(new int[] { android.R.attr.state_focused }, focused);
                sld.addState(new int[] { android.R.attr.state_pressed }, focused);
                sld.addState(new int[] {}, normal);
                tabItems[i].setBackground(sld);
            }
            if (tabIcons[i] != null) tabIcons[i].setTintColor(active ? COLOR_ACCENT : COLOR_TEXT_DIM);
            if (tabLabels[i] != null) tabLabels[i].setTextColor(active ? Color.WHITE : COLOR_TEXT_DIM);
        }
    }

    private void refreshState() {
        int fps = host.getQuickCurrentFpsLimit();
        boolean thermal = host.isQuickThermalScalingEnabled();
        for (int i = 0; i < fpsValues.length; i++) styleChip(fpsChips[i], fps == fpsValues[i]);
        styleChip(modeChips[0], fps == 30 && thermal);
        styleChip(modeChips[1], fps == 45 && thermal);
        styleChip(modeChips[2], fps == 0 && !thermal);

        String syncMode = host.getQuickWineSyncMode();
        for (int i = 0; i < syncIds.length; i++) styleChip(syncChips[i], syncIds[i].equals(syncMode));

        styleToggleBadge(dynamicRefreshBadge, host.isQuickDynamicRefreshEnabled());
        styleToggleBadge(thermalToggleBadge, thermal);
        styleToggleBadge(hudToggleBadge, host.isQuickHudEnabled());
        styleToggleBadge(touchToggleBadge, host.isQuickTouchControlsVisible());

        int filterMode = host.getQuickFilterMode();
        for (int i = 0; i < filterValues.length; i++) styleChip(filterChips[i], filterMode == filterValues[i]);

        int pfxMode = host.getQuickPostFXMode();
        for (int i = 0; i < pfxValues.length; i++) styleChip(pfxChips[i], pfxMode == pfxValues[i]);

        int sharp = host.getQuickSharpness();
        if (sharpnessValueLabel != null) sharpnessValueLabel.setText(sharp + "%");
        if (sharpnessBar != null && sharpnessBar.getProgress() != sharp) sharpnessBar.setProgress(sharp);

        boolean fgOn = host.isQuickFrameGenEnabled();
        styleToggleBadge(fgToggleBadge, fgOn);
        String engine = host.getQuickFrameGenEngine();
        styleChip(fgLsfgChip, !"wfg".equals(engine));
        styleChip(fgWfgChip, "wfg".equals(engine));
        int mult = host.getQuickFrameGenMultiplier();
        for (int i = 0; i < 3; i++) styleChip(fgMultChips[i], mult == (i + 2));
        if (fgFormulaPill != null) {
            if (!fgOn) fgFormulaPill.setText("关闭");
            else if (fps > 0) fgFormulaPill.setText(fps + " × " + mult + " = " + (fps * mult) + " FPS");
            else fgFormulaPill.setText("不限 × " + mult + "×");
        }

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

    private void addToolRowPair(LinearLayout parent, String leftLabel, Runnable leftAction, String rightLabel, Runnable rightAction) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView left = makeActionBtn(leftLabel, COLOR_CARD_BG, Color.WHITE);
        left.setOnClickListener(v -> leftAction.run());
        TextView right = makeActionBtn(rightLabel, COLOR_CARD_BG, Color.WHITE);
        right.setOnClickListener(v -> rightAction.run());
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rLp.leftMargin = dp(8);
        row.addView(right, rLp);
        parent.addView(row, rowParams(0, 0, 0, dp(7)));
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
        textCol.addView(makeText(title, 12, Color.WHITE, true));
        TextView sub = makeText(subtitle, 10, COLOR_TEXT_DIM, false);
        sub.setPadding(0, dp(2), 0, 0);
        textCol.addView(sub);
        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = makeText("关", 11, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        card.addView(badge, marginStart(dp(8)));

        parent.addView(card, rowParams(0, 0, 0, dp(7)));
        return badge;
    }

    private void styleToggleBadge(TextView badge, boolean on) {
        if (badge == null) return;
        badge.setText(on ? "开" : "关");
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(on ? COLOR_OK_BG : COLOR_CARD_BG);
        bg.setCornerRadius(dp(99));
        bg.setStroke(dp(1), on ? Color.parseColor("#8066E39A") : COLOR_CARD_STROKE);
        badge.setBackground(bg);
        badge.setTextColor(on ? COLOR_OK_TEXT : COLOR_TEXT_DIM);
    }

    private void takeScreenshot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(activity, "当前系统版本不支持快捷截屏", Toast.LENGTH_SHORT).show();
            return;
        }
        View decor = activity.getWindow().getDecorView();
        int w = decor.getWidth(), h = decor.getHeight();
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
                    try (FileOutputStream fos = new FileOutputStream(new File(dir, name))) {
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

    private LinearLayout makeHeaderRow(String title) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(makeSectionLabel(title), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private TextView makeValueBadge(String text) {
        TextView tv = makeText(text, 10, Color.WHITE, true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#2AFFFFFF"));
        bg.setCornerRadius(dp(99));
        tv.setBackground(bg);
        tv.setPadding(dp(8), dp(2), dp(8), dp(2));
        return tv;
    }

    private TextView makeStatTile(LinearLayout row, String label, String value, boolean withMargin) {
        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(4), dp(6), dp(4), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_CARD_SUBTLE);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), COLOR_CARD_STROKE);
        tile.setBackground(bg);
        TextView val = makeText(value, 13, Color.WHITE, true);
        tile.addView(val);
        tile.addView(makeText(label, 9, COLOR_TEXT_DIM, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (withMargin) lp.leftMargin = dp(6);
        row.addView(tile, lp);
        return val;
    }

    private LinearLayout makeGlassCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(9), dp(12), dp(9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_CARD_SUBTLE);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), COLOR_CARD_STROKE);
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
        return makeText(text, 11, Color.parseColor("#E0FFFFFF"), true);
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
        tv.setPadding(dp(6), dp(7), dp(6), dp(7));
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
        TextView tv = makeText(text, 11, fgColor, true);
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
        normal.setStroke(dp(1), active ? Color.parseColor("#99FFFFFF") : COLOR_CARD_STROKE);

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

    /** Crisp geometric vector icon drawn without external drawable dependencies. */
    private static final class SidebarIconView extends View {
        private final int kind;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        SidebarIconView(Context context, int kind) {
            super(context);
            this.kind = kind;
            paint.setColor(Color.WHITE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setTintColor(int color) {
            paint.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h);
            float sw = Math.max(2f, s * 0.11f);
            paint.setStrokeWidth(sw);

            switch (kind) {
                case 0: { // Overview: 4 rounded squares
                    paint.setStyle(Paint.Style.FILL);
                    float g = s * 0.10f;
                    float b = (s - g * 3) / 2f;
                    float r = b * 0.28f;
                    rect.set(g, g, g + b, g + b); c.drawRoundRect(rect, r, r, paint);
                    rect.set(g * 2 + b, g, s - g, g + b); c.drawRoundRect(rect, r, r, paint);
                    rect.set(g, g * 2 + b, g + b, s - g); c.drawRoundRect(rect, r, r, paint);
                    rect.set(g * 2 + b, g * 2 + b, s - g, s - g); c.drawRoundRect(rect, r, r, paint);
                    break;
                }
                case 1: { // Performance: speedometer arc + needle
                    paint.setStyle(Paint.Style.STROKE);
                    rect.set(sw, sw * 1.4f, s - sw, s - sw * 0.4f);
                    c.drawArc(rect, 180f, 180f, false, paint);
                    c.drawLine(s * 0.5f, s * 0.68f, s * 0.72f, s * 0.36f, paint);
                    break;
                }
                case 2: { // Display: monitor
                    paint.setStyle(Paint.Style.STROKE);
                    rect.set(sw, s * 0.16f, s - sw, s * 0.68f);
                    c.drawRoundRect(rect, s * 0.10f, s * 0.10f, paint);
                    c.drawLine(s * 0.5f, s * 0.68f, s * 0.5f, s * 0.86f, paint);
                    c.drawLine(s * 0.28f, s * 0.86f, s * 0.72f, s * 0.86f, paint);
                    break;
                }
                case 3: { // Controls: gamepad outline
                    paint.setStyle(Paint.Style.STROKE);
                    rect.set(sw, s * 0.26f, s - sw, s * 0.76f);
                    c.drawRoundRect(rect, s * 0.24f, s * 0.24f, paint);
                    c.drawLine(s * 0.26f, s * 0.51f, s * 0.40f, s * 0.51f, paint);
                    c.drawLine(s * 0.33f, s * 0.44f, s * 0.33f, s * 0.58f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(s * 0.67f, s * 0.46f, s * 0.05f, paint);
                    c.drawCircle(s * 0.75f, s * 0.56f, s * 0.05f, paint);
                    break;
                }
                default: { // System: gear ring
                    paint.setStyle(Paint.Style.STROKE);
                    float cx = s * 0.5f, cy = s * 0.5f;
                    c.drawCircle(cx, cy, s * 0.26f, paint);
                    for (int i = 0; i < 6; i++) {
                        double a = Math.toRadians(i * 60.0);
                        float x1 = (float) (cx + Math.cos(a) * s * 0.30f);
                        float y1 = (float) (cy + Math.sin(a) * s * 0.30f);
                        float x2 = (float) (cx + Math.cos(a) * s * 0.43f);
                        float y2 = (float) (cy + Math.sin(a) * s * 0.43f);
                        c.drawLine(x1, y1, x2, y2, paint);
                    }
                    break;
                }
            }
        }
    }

    private static final class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        interface OnChange { void onChange(int progress, boolean isFinal); }
        private final OnChange onChange;
        SimpleSeekListener(OnChange onChange) { this.onChange = onChange; }
        @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            if (fromUser) onChange.onChange(progress, false);
        }
        @Override public void onStartTrackingTouch(SeekBar seekBar) {}
        @Override public void onStopTrackingTouch(SeekBar seekBar) {
            onChange.onChange(seekBar.getProgress(), true);
        }
    }
}
