package com.winlator.cmod.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

/**
 * Utility for applying API-level-aware background blur effects to dialogs and drawer views,
 * with automatic fallback to a 90% opaque solid translucent mask on API <= 30 or when disabled.
 */
public final class BlurHelper {
    public static final String PREF_APP_THEME = "app_theme";
    public static final String THEME_FROSTED_DARK = "frosted_dark";
    public static final String THEME_CYBER_NEON = "cyber_neon";
    public static final String THEME_AURORA_LIGHT = "aurora_light";

    public static final String PREF_ENABLE_BLUR = "enable_blur";
    public static final String PREF_BLUR_RADIUS = "blur_radius";
    public static final int DEFAULT_BLUR_RADIUS = 20;
    public static final int MIN_BLUR_RADIUS = 5;
    public static final int MAX_BLUR_RADIUS = 25;

    private BlurHelper() {}

    public static boolean isBlurEnabled(@NonNull Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(PREF_ENABLE_BLUR, true);
    }

    public static int getBlurRadius(@NonNull Context context) {
        int radius = PreferenceManager.getDefaultSharedPreferences(context)
                .getInt(PREF_BLUR_RADIUS, DEFAULT_BLUR_RADIUS);
        return Math.max(MIN_BLUR_RADIUS, Math.min(MAX_BLUR_RADIUS, radius));
    }

    /** Returns the 90% opaque (0xE6 alpha) fallback mask color for the active theme. */
    public static int getFallbackMaskColor(@NonNull Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String theme = prefs.getString(PREF_APP_THEME, THEME_FROSTED_DARK);
        if (THEME_CYBER_NEON.equals(theme)) {
            return Color.argb(230, 0x16, 0x11, 0x24); // #E6161124
        } else if (THEME_AURORA_LIGHT.equals(theme)) {
            return Color.argb(230, 0xF4, 0xF7, 0xFA); // #E6F4F7FA
        }
        return Color.argb(230, 0x12, 0x14, 0x18); // #E6121418
    }

    public static int getGlassBackgroundColor(@NonNull Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String theme = prefs.getString(PREF_APP_THEME, THEME_FROSTED_DARK);
        if (THEME_CYBER_NEON.equals(theme)) {
            return Color.argb(0xB3, 0x16, 0x11, 0x24); // #B3161124
        } else if (THEME_AURORA_LIGHT.equals(theme)) {
            return Color.argb(0xB3, 0xF4, 0xF7, 0xFA); // #B3F4F7FA
        }
        return Color.argb(0xB3, 0x12, 0x14, 0x18); // #B3121418
    }

    private static int dpToPx(@NonNull Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()));
    }

    private static void clearChildSolidBackgrounds(@NonNull View view) {
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.getBackground() instanceof ColorDrawable) {
                    child.setBackground(null);
                }
            }
        }
    }

    public static void applyDialogBlur(@NonNull Context context, @Nullable Window window, @Nullable View contentView) {
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        boolean blurActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isBlurEnabled(context);
        if (blurActive) {
            int radius = getBlurRadius(context);
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            window.setBackgroundBlurRadius(radius);
        }
        if (contentView != null) {
            clearChildSolidBackgrounds(contentView);
            GradientDrawable glass = new GradientDrawable();
            glass.setCornerRadius(dpToPx(context, 16));
            glass.setColor(blurActive ? getGlassBackgroundColor(context) : getFallbackMaskColor(context));
            glass.setStroke(dpToPx(context, 1), Color.parseColor("#33FFFFFF"));
            contentView.setBackground(glass);
        }
    }

    public static void applyViewBlur(@NonNull Context context, @Nullable View view) {
        if (view == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isBlurEnabled(context)) {
            float radius = getBlurRadius(context);
            view.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.setRenderEffect(null);
            }
            view.setBackgroundColor(getFallbackMaskColor(context));
        }
    }
}
