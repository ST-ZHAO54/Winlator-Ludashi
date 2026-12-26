package com.zhao.pocketdeck.core;

/**
 * Pure Java hysteresis governor for thermal-aware FPS scaling.
 * Never mutates the user's saved FPS limit; callers apply the returned effective cap
 * to the renderer temporarily while temperatures are elevated.
 */
public final class ThermalFpsGovernor {
    public static final int WARN_CPU_TEMP_C = 85;
    public static final int CRIT_CPU_TEMP_C = 92;
    public static final int COOL_CPU_TEMP_C = 76;

    public static final int WARN_BATT_TEMP_C = 44;
    public static final int CRIT_BATT_TEMP_C = 47;
    public static final int COOL_BATT_TEMP_C = 40;

    public static final long RECOVERY_HOLD_MS = 20_000L;

    private boolean throttled = false;
    private int activeCapFps = 0;
    private long coolSinceMs = -1L;

    public void reset() {
        throttled = false;
        activeCapFps = 0;
        coolSinceMs = -1L;
    }

    public boolean isThrottled() {
        return throttled;
    }

    public int getActiveCapFps() {
        return activeCapFps;
    }

    /**
     * Evaluates the effective FPS limit given current CPU/battery temperatures.
     *
     * @param enabled      whether thermal FPS scaling is enabled
     * @param baseLimitFps user's configured limit (0 means uncapped)
     * @param cpuTempC     CPU temperature in Celsius (<= 0 if unavailable)
     * @param battTempC    battery temperature in Celsius (<= 0 if unavailable)
     * @param nowMs        monotonic timestamp in milliseconds
     * @return effective FPS limit to apply (0 means uncapped)
     */
    public int evaluate(boolean enabled, int baseLimitFps, int cpuTempC, int battTempC, long nowMs) {
        if (!enabled) {
            reset();
            return baseLimitFps;
        }

        int effectiveBase = baseLimitFps > 0 ? baseLimitFps : 60;
        boolean critical = (cpuTempC > 0 && cpuTempC >= CRIT_CPU_TEMP_C)
                || (battTempC > 0 && battTempC >= CRIT_BATT_TEMP_C);
        boolean warm = (cpuTempC > 0 && cpuTempC >= WARN_CPU_TEMP_C)
                || (battTempC > 0 && battTempC >= WARN_BATT_TEMP_C);

        if (critical) {
            coolSinceMs = -1L;
            throttled = true;
            activeCapFps = Math.min(effectiveBase, 30);
            return baseLimitFps > 0 ? Math.min(baseLimitFps, activeCapFps) : activeCapFps;
        }

        if (warm) {
            coolSinceMs = -1L;
            int target = (activeCapFps > 0 && activeCapFps <= 45) ? 30 : Math.min(effectiveBase, 45);
            throttled = true;
            activeCapFps = Math.min(effectiveBase, target);
            return baseLimitFps > 0 ? Math.min(baseLimitFps, activeCapFps) : activeCapFps;
        }

        if (throttled) {
            boolean cpuCool = cpuTempC <= 0 || cpuTempC <= COOL_CPU_TEMP_C;
            boolean battCool = battTempC <= 0 || battTempC <= COOL_BATT_TEMP_C;
            if (cpuCool && battCool) {
                if (coolSinceMs < 0L) {
                    coolSinceMs = nowMs;
                } else if (nowMs - coolSinceMs >= RECOVERY_HOLD_MS) {
                    if (activeCapFps < 45 && effectiveBase > 45) {
                        activeCapFps = 45;
                        coolSinceMs = nowMs;
                    } else {
                        reset();
                        return baseLimitFps;
                    }
                }
            } else {
                coolSinceMs = -1L;
            }
            return baseLimitFps > 0 ? Math.min(baseLimitFps, activeCapFps) : activeCapFps;
        }

        return baseLimitFps;
    }
}
