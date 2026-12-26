package com.zhao.pocketdeck.core;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.system.Os;
import android.system.OsConstants;
import android.util.Log;
import android.view.Display;
import android.view.Surface;
import android.view.WindowManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Low-level power efficiency helper for PocketDeck:
 * 1) 3-tier Wine sync negotiation: ntsync -> fsync (futex_waitv / kernel >= 5.16) -> esync
 * 2) Display refresh-rate matching to target FPS (avoiding 120Hz idle spin at 30/45/60 FPS)
 * 3) Eco-mode Prime-core masking & Android Sustained Performance Mode
 */
public final class PocketDeckPowerOptimizer {
    private static final String TAG = "PocketDeckPower";
    private static final String NTSYNC_DEV = "/dev/ntsync";

    private PocketDeckPowerOptimizer() {}

    public static boolean isEcoMode(int fpsLimit, boolean thermalScaling) {
        return fpsLimit > 0 && fpsLimit <= 30 && thermalScaling;
    }

    public static boolean isBalancedMode(int fpsLimit, boolean thermalScaling) {
        return fpsLimit > 30 && fpsLimit <= 45 && thermalScaling;
    }

    /**
     * Negotiates the most efficient Wine synchronization backend available on the current kernel:
     *   1. /dev/ntsync accessible -> WINENTSYNC=1, PROTON_USE_NTSYNC=1
     *   2. Linux kernel >= 5.16 (futex_waitv support) -> WINEFSYNC=1
     *   3. Fallback -> WINEESYNC=1
     * Respects explicit per-game preferredMode ("auto", "ntsync", "fsync", "esync") and env overrides.
     */
    public static String applyWineSyncNegotiation(EnvVars envVars) {
        return applyWineSyncNegotiation(envVars, "auto");
    }

    public static String applyWineSyncNegotiation(EnvVars envVars, String preferredMode) {
        if (envVars == null) return "esync";
        String mode = preferredMode != null ? preferredMode.trim().toLowerCase(Locale.ROOT) : "auto";

        if ("ntsync".equals(mode)) {
            enableNtSync(envVars);
            Log.i(TAG, "Wine sync forced by game setting: ntsync");
            return "ntsync-user";
        }
        if ("fsync".equals(mode)) {
            envVars.put("WINENTSYNC", "0");
            envVars.put("PROTON_USE_NTSYNC", "0");
            envVars.put("WINEFSYNC", "1");
            envVars.put("WINEESYNC", "0");
            Log.i(TAG, "Wine sync forced by game setting: fsync");
            return "fsync-user";
        }
        if ("esync".equals(mode)) {
            envVars.put("WINENTSYNC", "0");
            envVars.put("PROTON_USE_NTSYNC", "0");
            envVars.put("WINEFSYNC", "0");
            envVars.put("WINEESYNC", "1");
            Log.i(TAG, "Wine sync forced by game setting: esync");
            return "esync-user";
        }

        if ("1".equals(envVars.get("WINENTSYNC")) || "1".equals(envVars.get("PROTON_USE_NTSYNC"))) {
            enableNtSync(envVars);
            return "ntsync-user";
        }
        if ("1".equals(envVars.get("WINEFSYNC"))) {
            envVars.put("WINENTSYNC", "0");
            envVars.put("PROTON_USE_NTSYNC", "0");
            envVars.put("WINEESYNC", "0");
            return "fsync-user";
        }

        // In "auto" mode, prefer fsync (futex_waitv) on Linux >= 5.16 kernels for low power
        // and smooth frame pacing; fall back to esync on older kernels. Keep ntsync strictly
        // opt-in per-container or per-game because some Wine builds/kernels disagree on its ABI.
        envVars.put("WINENTSYNC", "0");
        envVars.put("PROTON_USE_NTSYNC", "0");
        if (isFsyncKernelSupported()) {
            envVars.put("WINEFSYNC", "1");
            envVars.put("WINEESYNC", "0");
            Log.i(TAG, "Wine sync auto default: fsync (kernel supports futex_waitv)");
            return "fsync";
        }
        envVars.put("WINEFSYNC", "0");
        if (!envVars.has("WINEESYNC")) {
            envVars.put("WINEESYNC", "1");
        }
        Log.i(TAG, "Wine sync auto default: esync (fallback for older kernel)");
        return "esync";
    }

    private static void enableNtSync(EnvVars envVars) {
        envVars.put("WINENTSYNC", "1");
        envVars.put("PROTON_USE_NTSYNC", "1");
        envVars.put("WINEFSYNC", "0");
        envVars.put("WINEESYNC", "0");
    }

    public static boolean isNtSyncDevicePresent() {
        try {
            return new File(NTSYNC_DEV).exists();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isNtSyncAvailable() {
        try {
            if (Os.access(NTSYNC_DEV, OsConstants.R_OK | OsConstants.W_OK)) return true;
        } catch (Throwable ignored) {}
        try {
            File dev = new File(NTSYNC_DEV);
            return dev.exists() && dev.canRead() && dev.canWrite();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String getSyncStatusLabel() {
        if (isNtSyncAvailable()) return "ntsync 可用";
        if (isNtSyncDevicePresent()) return "ntsync 无权限";
        if (isFsyncKernelSupported()) return "fsync 可用";
        return "esync 回退";
    }

    public static boolean isFsyncKernelSupported() {
        try {
            String release = Os.uname().release;
            if (release == null || release.isEmpty()) return false;
            String[] parts = release.split("[^0-9]+");
            if (parts.length < 2) return false;
            int major = Integer.parseInt(parts[0]);
            int minor = Integer.parseInt(parts[1]);
            // futex_waitv landed in Linux 5.16 (widely present on Android 13+ GKI 6.1/6.6 kernels)
            return major > 5 || (major == 5 && minor >= 16);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Picks the lowest power-saving display refresh rate matching the target FPS (preferably
     * an exact integer multiple such as 30->60Hz, 45->90Hz, 60->60Hz).
     */
    public static float pickOptimalRefreshRate(Activity activity, int targetFps, boolean highRefreshFallback) {
        if (activity == null) return 60f;
        try {
            Display display = activity.getWindowManager().getDefaultDisplay();
            if (display == null) return 60f;
            Display.Mode current = display.getMode();
            Display.Mode[] modes = display.getSupportedModes();
            if (modes == null || modes.length == 0) return current != null ? current.getRefreshRate() : 60f;

            int curW = current != null ? current.getPhysicalWidth() : 0;
            int curH = current != null ? current.getPhysicalHeight() : 0;
            List<Float> sameResRates = new ArrayList<>();
            float maxRate = 60f;
            for (Display.Mode m : modes) {
                float r = m.getRefreshRate();
                if (curW > 0 && (m.getPhysicalWidth() != curW || m.getPhysicalHeight() != curH)) continue;
                sameResRates.add(r);
                if (r > maxRate) maxRate = r;
            }
            if (sameResRates.isEmpty()) return current != null ? current.getRefreshRate() : 60f;

            if (targetFps <= 0) {
                return highRefreshFallback ? maxRate : Math.min(maxRate, 60f);
            }

            // 1) Prefer smallest integer multiple of targetFps (e.g. 30->60, 45->90, 60->60)
            float bestMultiple = Float.MAX_VALUE;
            for (float r : sameResRates) {
                int ri = Math.round(r);
                if (ri >= targetFps && ri % targetFps <= 1 && r < bestMultiple) {
                    bestMultiple = r;
                }
            }
            if (bestMultiple < Float.MAX_VALUE) return bestMultiple;

            // 2) Otherwise pick the smallest rate >= targetFps
            float bestAbove = Float.MAX_VALUE;
            for (float r : sameResRates) {
                if (r >= targetFps - 1f && r < bestAbove) {
                    bestAbove = r;
                }
            }
            return bestAbove < Float.MAX_VALUE ? bestAbove : maxRate;
        } catch (Throwable ignored) {
            return 60f;
        }
    }

    public static void applyWindowRefreshRate(Activity activity, float refreshHz) {
        if (activity == null || refreshHz <= 0f) return;
        try {
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
            if (Math.abs(lp.preferredRefreshRate - refreshHz) > 0.5f) {
                lp.preferredRefreshRate = refreshHz;
                activity.getWindow().setAttributes(lp);
            }
        } catch (Throwable ignored) {}
    }

    public static void applySurfaceFrameRate(Surface surface, float refreshHz) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || surface == null || !surface.isValid()) return;
        if (refreshHz <= 0f) return;
        try {
            surface.setFrameRate(refreshHz, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
        } catch (Throwable ignored) {}
    }

    public static void applySustainedPerformanceMode(Activity activity, boolean enabled) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || activity == null) return;
        try {
            PowerManager pm = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isSustainedPerformanceModeSupported()) {
                activity.getWindow().setSustainedPerformanceMode(enabled);
                Log.i(TAG, "SustainedPerformanceMode set to " + enabled);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * For Eco mode on big.LITTLE / tri-cluster SoCs, masks out the highest-frequency Prime core(s)
     * which consume disproportionate watts per frame. Safe fallback: returns currentMask if fewer
     * than 4 cores are active or frequencies cannot be read.
     */
    public static int computeEcoAffinityMask(int currentMask) {
        if (Integer.bitCount(currentMask) < 4) return currentMask;
        try {
            int maxCores = Math.min(16, Runtime.getRuntime().availableProcessors());
            long[] maxFreqs = new long[maxCores];
            long globalMax = 0L;
            long globalMin = Long.MAX_VALUE;
            int validCount = 0;

            for (int i = 0; i < maxCores; i++) {
                if ((currentMask & (1 << i)) == 0) continue;
                long freq = readMaxFreqKhz(i);
                maxFreqs[i] = freq;
                if (freq > 0L) {
                    validCount++;
                    if (freq > globalMax) globalMax = freq;
                    if (freq < globalMin) globalMin = freq;
                }
            }
            if (validCount < 4 || globalMax <= globalMin) return currentMask;

            int filtered = currentMask;
            for (int i = 0; i < maxCores; i++) {
                if ((filtered & (1 << i)) != 0 && maxFreqs[i] == globalMax) {
                    filtered &= ~(1 << i);
                }
            }
            if (Integer.bitCount(filtered) >= 2 && filtered != currentMask) {
                Log.i(TAG, String.format(Locale.US,
                        "Eco mode masked Prime core(s): 0x%x -> 0x%x (maxFreq=%d kHz)",
                        currentMask, filtered, globalMax));
                return filtered;
            }
        } catch (Throwable ignored) {}
        return currentMask;
    }

    private static long readMaxFreqKhz(int cpuIndex) {
        File f = new File("/sys/devices/system/cpu/cpu" + cpuIndex + "/cpufreq/cpuinfo_max_freq");
        if (!f.canRead()) return 0L;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line = br.readLine();
            return line != null ? Long.parseLong(line.trim()) : 0L;
        } catch (Throwable ignored) {
            return 0L;
        }
    }
}
