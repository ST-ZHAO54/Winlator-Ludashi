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
 * PocketDeck all-in-one left-side frosted-glass in-game sidebar menu.
 * Features Android 12+ RenderEffect backdrop blur, live metric tiles, 3 ergonomic tabs
 * (快捷控制 / 画面渲染 / 容器工具), gamepad focus rings, and pinned Continue / Exit actions.
 */
public final class PocketDeckQuickPanel {
    public interface Host {
        // Basic power & FPS
        void onQuickFpsChanged(int limitFps, boolean thermalScaling);
        int getQuickCurrentFpsLimit();
        boolean isQuickThermalScalingEnabled();
        @Nullable float[] getQuickHudSummary(); // [avgFps, avgPowerW, peakTempC]
        @Nullable View getQuickBlurTargetView();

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

        // Container, HUD, Controls & Tools
        @NonNull String getQuickSyncStatusLabel();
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

    private static final int COLOR_ACCENT = Color.parseColor("#62D6FF");
    private static final int COLOR_ACCENT_DARK = Color.parseColor("#0A0D14");
    private static final int COLOR_PANEL_BG = Color.parseColor("#CC101624");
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

    private int activeTab = 0; // 0=快捷控制, 1=画面渲染, 2=容器工具
    private final TextView[] tabBtns = new TextView[3];
    private final LinearLayout[] tabBodies = new LinearLayout[3];

    private TextView statFpsValue;
    private TextView statPowerValue;
    private TextView statTempValue;
    private TextView statBatteryValue;

    private TextView brightnessValueLabel;
    private TextView volumeValueLabel;
    private TextView sharpnessValueLabel;

    private final int[] fpsValues = new int[] { 20, 30, 40, 45, 60, 0 };
    private final String[] fpsLabels = new String[] { "20", "30", "40", "45", "60", "不限" };
    private final TextView[] fpsChips = new TextView[6];
    private final TextView[] modeChips = new TextView[3];

    private final int[] filterValues = new int[] { 0, 2, 3, 4, 5 };
    private final String[] filterLabels = new String[] { "关", "SGSR", "FSR", "Lanczos", "色彩" };
    private final TextView[] filterChips = new TextView[5];

    private final int[] pfxValues = new int[] { 0, 1, 2, 3, 4 };
    private final String[] pfxLabels = new String[] { "关", "DLS", "CRT", "HDR", "自然" };
    private final TextView[] pfxChips = new TextView[5];

    private TextView fgToggleBadge;
    private TextView fgLsfgChip;
    private TextView fgWfgChip;
    private final TextView[] fgMultChips = new TextView[3];
    private SeekBar sharpnessBar;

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

        // Floating frosted-glass sidebar card pinned to the LEFT edge
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(15), dp(13), dp(15), dp(13));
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

        TextView title = makeText("PocketDeck 控制台", 15, Color.WHITE, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeBtn = makeFocusableChip("×", false, 14);
        closeBtn.setOnClickListener(v -> dismiss());
        header.addView(closeBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));
        panel.addView(header);

        // Live metrics 4-tile grid
        LinearLayout statsRow = new LinearLayout(activity);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statFpsValue = makeStatTile(statsRow, "均帧", "—", false);
        statPowerValue = makeStatTile(statsRow, "功耗", "—", true);
        statTempValue = makeStatTile(statsRow, "峰值温", "—", true);
        statBatteryValue = makeStatTile(statsRow, "电量", "—", true);
        panel.addView(statsRow, rowParams(0, dp(9), 0, dp(9)));

        // Segmented 3-tab pill bar
        LinearLayout tabBar = new LinearLayout(activity);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(dp(4), dp(4), dp(4), dp(4));
        GradientDrawable tabBarBg = new GradientDrawable();
        tabBarBg.setColor(COLOR_CARD_SUBTLE);
        tabBarBg.setCornerRadius(dp(99));
        tabBar.setBackground(tabBarBg);
        String[] tabNames = new String[] { "快捷控制", "画面渲染", "容器工具" };
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView btn = makeFocusableChip(tabNames[i], activeTab == i, 11);
            btn.setPadding(dp(6), dp(6), dp(6), dp(6));
            btn.setOnClickListener(v -> switchTab(idx));
            tabBtns[i] = btn;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            tabBar.addView(btn, lp);
        }
        panel.addView(tabBar, rowParams(0, 0, 0, dp(9)));

        // Scrollable tab content
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout bodyHolder = new FrameLayout(activity);
        tabBodies[0] = buildQuickTab();
        tabBodies[1] = buildGraphicsTab();
        tabBodies[2] = buildToolsTab();
        for (LinearLayout body : tabBodies) bodyHolder.addView(body);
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
        panel.addView(footer, rowParams(0, dp(9), 0, 0));

        // Pinned to LEFT edge (Gravity.START)
        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(dp(352), ViewGroup.LayoutParams.MATCH_PARENT);
        panelLp.gravity = Gravity.START;
        panelLp.setMargins(dp(12), dp(12), dp(12), dp(12));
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
        brightCard.addView(makeStyledSeekBar(100, initBright, (p, isFinal) -> {
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.05f, p / 100f);
            activity.getWindow().setAttributes(lp);
            if (brightnessValueLabel != null) brightnessValueLabel.setText(p + "%");
        }), rowParams(0, dp(4), 0, 0));
        col.addView(brightCard, rowParams(0, 0, 0, dp(8)));

        // Volume card
        LinearLayout volCard = makeGlassCard();
        LinearLayout volTop = new LinearLayout(activity);
        volTop.setOrientation(LinearLayout.HORIZONTAL);
        volTop.addView(makeSectionLabel("媒体音量"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        AudioManager am = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        int maxVol = am != null ? Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) : 15;
        int curVol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : maxVol / 2;
        volumeValueLabel = makeText(Math.round(curVol * 100f / maxVol) + "%", 11, COLOR_ACCENT, true);
        volTop.addView(volumeValueLabel);
        volCard.addView(volTop);
        volCard.addView(makeStyledSeekBar(maxVol, curVol, (p, isFinal) -> {
            if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0);
            if (volumeValueLabel != null) volumeValueLabel.setText(Math.round(p * 100f / maxVol) + "%");
        }), rowParams(0, dp(4), 0, 0));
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

        // Quick actions
        LinearLayout quickActions = new LinearLayout(activity);
        quickActions.setOrientation(LinearLayout.HORIZONTAL);
        TextView shotBtn = makeActionBtn("一键截屏", COLOR_CARD_BG, Color.WHITE);
        shotBtn.setOnClickListener(v -> {
            dismiss();
            new Handler(Looper.getMainLooper()).postDelayed(this::takeScreenshot, 140L);
        });
        TextView fullBtn = makeActionBtn("传统抽屉菜单", COLOR_CARD_BG, Color.WHITE);
        fullBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickOpenFullDrawer();
        });
        quickActions.addView(shotBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        fLp.leftMargin = dp(8);
        quickActions.addView(fullBtn, fLp);
        col.addView(quickActions);

        return col;
    }

    private LinearLayout buildGraphicsTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        if (!host.isQuickVulkanControlsAvailable()) {
            LinearLayout warn = makeGlassCard();
            warn.addView(makeText("当前渲染后端非 Vulkan，超分、滤镜与插帧仅在 Vulkan 模式下生效。", 11, Color.parseColor("#FFCC80"), false));
            col.addView(warn, rowParams(0, 0, 0, dp(8)));
        }

        // Upscaler card
        LinearLayout filterCard = makeGlassCard();
        filterCard.addView(makeSectionLabel("超分辨率 / 画面缩放"));
        LinearLayout filterRow = new LinearLayout(activity);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < filterValues.length; i++) {
            final int mode = filterValues[i];
            TextView chip = makeFocusableChip(filterLabels[i], false, 10);
            chip.setPadding(dp(4), dp(7), dp(4), dp(7));
            chip.setOnClickListener(v -> {
                host.onQuickSetFilterMode(mode);
                refreshState();
            });
            filterChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            filterRow.addView(chip, lp);
        }
        filterCard.addView(filterRow, rowParams(0, dp(6), 0, 0));
        col.addView(filterCard, rowParams(0, 0, 0, dp(8)));

        // PostFX card
        LinearLayout pfxCard = makeGlassCard();
        pfxCard.addView(makeSectionLabel("后处理滤镜（PostFX）"));
        LinearLayout pfxRow = new LinearLayout(activity);
        pfxRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < pfxValues.length; i++) {
            final int mode = pfxValues[i];
            TextView chip = makeFocusableChip(pfxLabels[i], false, 10);
            chip.setPadding(dp(4), dp(7), dp(4), dp(7));
            chip.setOnClickListener(v -> {
                host.onQuickSetPostFXMode(mode);
                refreshState();
            });
            pfxChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            pfxRow.addView(chip, lp);
        }
        pfxCard.addView(pfxRow, rowParams(0, dp(6), 0, 0));
        col.addView(pfxCard, rowParams(0, 0, 0, dp(8)));

        // Sharpness slider card
        LinearLayout sharpCard = makeGlassCard();
        LinearLayout sharpTop = new LinearLayout(activity);
        sharpTop.setOrientation(LinearLayout.HORIZONTAL);
        sharpTop.addView(makeSectionLabel("锐度调节"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sharpnessValueLabel = makeText(host.getQuickSharpness() + "%", 11, COLOR_ACCENT, true);
        sharpTop.addView(sharpnessValueLabel);
        sharpCard.addView(sharpTop);
        sharpnessBar = makeStyledSeekBar(100, host.getQuickSharpness(), (p, isFinal) -> {
            if (sharpnessValueLabel != null) sharpnessValueLabel.setText(p + "%");
            host.onQuickSetSharpness(p, isFinal);
        });
        sharpCard.addView(sharpnessBar, rowParams(0, dp(4), 0, 0));
        col.addView(sharpCard, rowParams(0, 0, 0, dp(8)));

        // Frame Generation card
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
        fgToggleBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        fgHeader.addView(fgToggleBadge);
        fgCard.addView(fgHeader);

        LinearLayout fgOpts = new LinearLayout(activity);
        fgOpts.setOrientation(LinearLayout.HORIZONTAL);
        fgLsfgChip = makeFocusableChip("LSFG", false, 11);
        fgLsfgChip.setOnClickListener(v -> { host.onQuickSetFrameGenEngine("lsfg"); refreshState(); });
        fgWfgChip = makeFocusableChip("WFG", false, 11);
        fgWfgChip.setOnClickListener(v -> { host.onQuickSetFrameGenEngine("wfg"); refreshState(); });
        fgOpts.addView(fgLsfgChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams wfgLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wfgLp.leftMargin = dp(6);
        fgOpts.addView(fgWfgChip, wfgLp);
        for (int i = 0; i < 3; i++) {
            final int mult = i + 2;
            TextView mChip = makeFocusableChip(mult + "×", false, 11);
            mChip.setOnClickListener(v -> { host.onQuickSetFrameGenMultiplier(mult); refreshState(); });
            fgMultChips[i] = mChip;
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f);
            mLp.leftMargin = dp(6);
            fgOpts.addView(mChip, mLp);
        }
        fgCard.addView(fgOpts, rowParams(0, dp(8), 0, 0));
        col.addView(fgCard);

        return col;
    }

    private LinearLayout buildToolsTab() {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);

        // Sync status card
        LinearLayout syncCard = makeGlassCard();
        syncCard.setOrientation(LinearLayout.HORIZONTAL);
        syncCard.setGravity(Gravity.CENTER_VERTICAL);
        syncCard.addView(makeText("内核同步后端", 12, Color.WHITE, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String syncLabel = host.getQuickSyncStatusLabel();
        boolean ntOk = syncLabel.contains("ntsync 可用");
        TextView syncBadge = makeText(syncLabel, 11, ntOk ? COLOR_OK_TEXT : COLOR_ACCENT, true);
        GradientDrawable sbBg = new GradientDrawable();
        sbBg.setColor(ntOk ? COLOR_OK_BG : COLOR_CARD_BG);
        sbBg.setCornerRadius(dp(99));
        syncBadge.setBackground(sbBg);
        syncBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        syncCard.addView(syncBadge);
        col.addView(syncCard, rowParams(0, 0, 0, dp(8)));

        hudToggleBadge = addToggleRow(col, "性能监控浮窗（HUD）", "帧率 / 功耗 / 温度浮窗开关", () -> {
            host.onQuickSetHudEnabled(!host.isQuickHudEnabled());
            refreshState();
        });
        touchToggleBadge = addToggleRow(col, "触屏手柄按键", "显示或隐藏屏幕虚拟按键", () -> {
            host.onQuickSetTouchControlsVisible(!host.isQuickTouchControlsVisible());
            refreshState();
        });
        thermalToggleBadge = addToggleRow(col, "智能温控降频", "高温自动降帧保护，降温后延迟恢复", () -> {
            host.onQuickFpsChanged(host.getQuickCurrentFpsLimit(), !host.isQuickThermalScalingEnabled());
            refreshState();
        });

        // 2-column grid of controller/container dialogs
        addToolRowPair(col, "触屏布局", () -> { dismiss(); host.onQuickOpenInputControls(); },
                "玩家槽位", () -> { dismiss(); host.onQuickOpenPlayers(); });
        addToolRowPair(col, "陀螺仪瞄准", () -> { dismiss(); host.onQuickOpenGyro(); },
                "手柄震动", () -> { dismiss(); host.onQuickOpenVibration(); });
        addToolRowPair(col, "手柄测试", () -> { dismiss(); host.onQuickOpenControllerTest(); },
                "虚拟键盘", () -> { dismiss(); host.onQuickToggleKeyboard(); });

        TextView resetPadBtn = makeActionBtn("重置手柄输入通道", COLOR_CARD_BG, Color.WHITE);
        resetPadBtn.setOnClickListener(v -> {
            host.onQuickResetControllers();
            Toast.makeText(activity, "已重置手柄输入状态", Toast.LENGTH_SHORT).show();
        });
        col.addView(resetPadBtn, rowParams(0, dp(2), 0, dp(8)));

        TextView drawerBtn = makeActionBtn("打开传统抽屉菜单（任务管理器 / 桌面）", COLOR_CARD_BG, COLOR_ACCENT);
        drawerBtn.setOnClickListener(v -> {
            dismiss();
            host.onQuickOpenFullDrawer();
        });
        col.addView(drawerBtn);

        return col;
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
        TextView sub = makeText(subtitle, 10, Color.parseColor("#A6FFFFFF"), false);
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

    private void switchTab(int tab) {
        activeTab = tab;
        for (int i = 0; i < 3; i++) {
            if (tabBodies[i] != null) tabBodies[i].setVisibility(i == tab ? View.VISIBLE : View.GONE);
            if (tabBtns[i] != null) styleChip(tabBtns[i], i == tab);
        }
    }

    private void refreshState() {
        int fps = host.getQuickCurrentFpsLimit();
        boolean thermal = host.isQuickThermalScalingEnabled();
        for (int i = 0; i < fpsValues.length; i++) styleChip(fpsChips[i], fps == fpsValues[i]);
        styleChip(modeChips[0], fps == 30 && thermal);
        styleChip(modeChips[1], fps == 45 && thermal);
        styleChip(modeChips[2], fps == 0 && !thermal);

        int filterMode = host.getQuickFilterMode();
        for (int i = 0; i < filterValues.length; i++) styleChip(filterChips[i], filterMode == filterValues[i]);

        int pfxMode = host.getQuickPostFXMode();
        for (int i = 0; i < pfxValues.length; i++) styleChip(pfxChips[i], pfxMode == pfxValues[i]);

        int sharp = host.getQuickSharpness();
        if (sharpnessValueLabel != null) sharpnessValueLabel.setText(sharp + "%");
        if (sharpnessBar != null && sharpnessBar.getProgress() != sharp) sharpnessBar.setProgress(sharp);

        styleToggleBadge(fgToggleBadge, host.isQuickFrameGenEnabled());
        String engine = host.getQuickFrameGenEngine();
        styleChip(fgLsfgChip, !"wfg".equals(engine));
        styleChip(fgWfgChip, "wfg".equals(engine));
        int mult = host.getQuickFrameGenMultiplier();
        for (int i = 0; i < 3; i++) styleChip(fgMultChips[i], mult == (i + 2));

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
        tile.setPadding(dp(4), dp(6), dp(4), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_CARD_SUBTLE);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor("#24FFFFFF"));
        tile.setBackground(bg);

        tile.addView(makeText(value, 13, Color.WHITE, true));
        tile.addView(makeText(label, 9, Color.parseColor("#99FFFFFF"), false));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (withMargin) lp.leftMargin = dp(6);
        row.addView(tile, lp);
        return (TextView) tile.getChildAt(0);
    }

    private LinearLayout makeGlassCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(9), dp(12), dp(9));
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
        TextView tv = makeText(text, 11, fgColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(9), dp(8), dp(9));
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
