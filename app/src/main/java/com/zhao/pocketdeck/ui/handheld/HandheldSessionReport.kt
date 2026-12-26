package com.zhao.pocketdeck.ui.handheld

import android.content.Context
import org.json.JSONObject

/**
 * Lightweight persistence for per-game last-session efficiency & health report.
 * Written by XServerDisplayActivity on exit and displayed inside PocketDeck's Game Detail Sheet.
 */
object HandheldSessionReport {
    private const val PREFS_NAME = "pocketdeck_session_reports"

    data class Report(
        val timestampMs: Long,
        val durationMs: Long,
        val exitStatus: Int,
        val avgFps: Float,
        val avgPowerW: Float,
        val peakTempC: Int,
        val batteryUsedPct: Int
    ) {
        val crashed: Boolean get() = exitStatus != 0
        val fpsPerWatt: Float
            get() = if (avgFps > 0f && avgPowerW > 0.2f) avgFps / avgPowerW else -1f
    }

    @JvmStatic
    fun save(
        context: Context,
        shortcutPath: String,
        durationMs: Long,
        exitStatus: Int,
        avgFps: Float,
        avgPowerW: Float,
        peakTempC: Int,
        batteryUsedPct: Int
    ) {
        if (shortcutPath.isEmpty()) return
        val json = JSONObject().apply {
            put("timestampMs", System.currentTimeMillis())
            put("durationMs", durationMs.coerceAtLeast(0L))
            put("exitStatus", exitStatus)
            put("avgFps", if (avgFps.isFinite()) avgFps.toDouble() else -1.0)
            put("avgPowerW", if (avgPowerW.isFinite()) avgPowerW.toDouble() else -1.0)
            put("peakTempC", peakTempC)
            put("batteryUsedPct", batteryUsedPct)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(shortcutPath, json.toString())
            .apply()
    }

    @JvmStatic
    fun load(context: Context, shortcutPath: String): Report? {
        if (shortcutPath.isEmpty()) return null
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(shortcutPath, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            Report(
                timestampMs = obj.optLong("timestampMs", 0L),
                durationMs = obj.optLong("durationMs", 0L),
                exitStatus = obj.optInt("exitStatus", 0),
                avgFps = obj.optDouble("avgFps", -1.0).toFloat(),
                avgPowerW = obj.optDouble("avgPowerW", -1.0).toFloat(),
                peakTempC = obj.optInt("peakTempC", -1),
                batteryUsedPct = obj.optInt("batteryUsedPct", -1)
            )
        }.getOrNull()
    }
}
