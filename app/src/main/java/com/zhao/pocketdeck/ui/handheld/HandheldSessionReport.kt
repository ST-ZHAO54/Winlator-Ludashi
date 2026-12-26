package com.zhao.pocketdeck.ui.handheld

import android.content.Context
import com.zhao.pocketdeck.container.Shortcut
import com.zhao.pocketdeck.ui.FpsLimiterControl
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight persistence for per-game efficiency & health reports.
 * Keeps up to MAX_HISTORY recent sessions per game plus an optional verified "Best Preset".
 */
object HandheldSessionReport {
    private const val PREFS_NAME = "pocketdeck_session_reports"
    private const val HISTORY_PREFIX = "history:"
    private const val BEST_PREFIX = "best:"
    private const val MAX_HISTORY = 3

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

    data class BestPreset(
        val savedAtMs: Long,
        val label: String,
        val fpsLimit: Int,
        val thermalScaling: Boolean,
        val rendererMode: String, // "vulkan", "displayx", "egl"
        val frameGenEnabled: Boolean,
        val frameGenEngine: String, // "lsfg", "wfg"
        val frameGenMultiplier: Int,
        val avgFps: Float,
        val avgPowerW: Float
    ) {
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
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val history = JSONArray()
        history.put(json)
        val existingRaw = prefs.getString(HISTORY_PREFIX + shortcutPath, null)
        if (existingRaw != null) {
            runCatching {
                val arr = JSONArray(existingRaw)
                var i = 0
                while (i < arr.length() && history.length() < MAX_HISTORY) {
                    history.put(arr.getJSONObject(i))
                    i++
                }
            }
        }
        prefs.edit()
            .putString(shortcutPath, json.toString())
            .putString(HISTORY_PREFIX + shortcutPath, history.toString())
            .apply()
    }

    @JvmStatic
    fun load(context: Context, shortcutPath: String): Report? {
        if (shortcutPath.isEmpty()) return null
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(shortcutPath, null) ?: return null
        return runCatching { parseReport(JSONObject(raw)) }.getOrNull()
    }

    @JvmStatic
    fun loadHistory(context: Context, shortcutPath: String): List<Report> {
        if (shortcutPath.isEmpty()) return emptyList()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(HISTORY_PREFIX + shortcutPath, null)
        if (raw != null) {
            val parsed = runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        add(parseReport(arr.getJSONObject(i)))
                    }
                }
            }.getOrNull()
            if (!parsed.isNullOrEmpty()) return parsed
        }
        return load(context, shortcutPath)?.let { listOf(it) } ?: emptyList()
    }

    fun saveBestPreset(context: Context, shortcut: Shortcut, report: Report?) {
        val path = shortcut.file?.path ?: return
        val rendererMode = when {
            shortcut.useDisplayX -> "displayx"
            shortcut.rendererNative -> "egl"
            else -> "vulkan"
        }
        val fpsLimit = shortcut.getExtra("nativeFpsLimit", "0")?.toIntOrNull() ?: 0
        val thermal = "1" == shortcut.getExtra(FpsLimiterControl.EXTRA_THERMAL_SCALING, "0")
        val fgEnabled = "1" == shortcut.getExtra("frameGen", "0")
        val fgEngine = shortcut.getExtra("frameGenEngine", "lsfg") ?: "lsfg"
        val fgMult = (shortcut.getExtra("frameGenMultiplier", "2")?.toIntOrNull() ?: 2).coerceIn(2, 4)
        val label = buildString {
            append(if (fpsLimit > 0) "${fpsLimit}FPS" else "不限帧")
            if (thermal) append("+温控")
            if (fgEnabled) append("+${fgEngine.uppercase()}${fgMult}×")
        }
        val json = JSONObject().apply {
            put("savedAtMs", System.currentTimeMillis())
            put("label", label)
            put("fpsLimit", fpsLimit)
            put("thermalScaling", thermal)
            put("rendererMode", rendererMode)
            put("frameGenEnabled", fgEnabled)
            put("frameGenEngine", fgEngine)
            put("frameGenMultiplier", fgMult)
            put("avgFps", report?.avgFps?.toDouble() ?: -1.0)
            put("avgPowerW", report?.avgPowerW?.toDouble() ?: -1.0)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(BEST_PREFIX + path, json.toString())
            .apply()
    }

    fun loadBestPreset(context: Context, shortcutPath: String): BestPreset? {
        if (shortcutPath.isEmpty()) return null
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(BEST_PREFIX + shortcutPath, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            BestPreset(
                savedAtMs = obj.optLong("savedAtMs", 0L),
                label = obj.optString("label", "已验证配置"),
                fpsLimit = obj.optInt("fpsLimit", 0),
                thermalScaling = obj.optBoolean("thermalScaling", false),
                rendererMode = obj.optString("rendererMode", "vulkan"),
                frameGenEnabled = obj.optBoolean("frameGenEnabled", false),
                frameGenEngine = obj.optString("frameGenEngine", "lsfg"),
                frameGenMultiplier = obj.optInt("frameGenMultiplier", 2).coerceIn(2, 4),
                avgFps = obj.optDouble("avgFps", -1.0).toFloat(),
                avgPowerW = obj.optDouble("avgPowerW", -1.0).toFloat()
            )
        }.getOrNull()
    }

    fun applyBestPreset(shortcut: Shortcut, preset: BestPreset) {
        shortcut.putExtra("nativeFpsLimit", preset.fpsLimit.toString())
        shortcut.putExtra(FpsLimiterControl.EXTRA_THERMAL_SCALING, if (preset.thermalScaling) "1" else "0")
        shortcut.setUseDisplayX(preset.rendererMode == "displayx")
        shortcut.setRendererNative(preset.rendererMode == "egl")
        shortcut.putExtra("frameGen", if (preset.frameGenEnabled) "1" else "0")
        shortcut.putExtra("frameGenEngine", preset.frameGenEngine)
        shortcut.putExtra("frameGenMultiplier", preset.frameGenMultiplier.toString())
        shortcut.saveData()
    }

    private fun parseReport(obj: JSONObject): Report = Report(
        timestampMs = obj.optLong("timestampMs", 0L),
        durationMs = obj.optLong("durationMs", 0L),
        exitStatus = obj.optInt("exitStatus", 0),
        avgFps = obj.optDouble("avgFps", -1.0).toFloat(),
        avgPowerW = obj.optDouble("avgPowerW", -1.0).toFloat(),
        peakTempC = obj.optInt("peakTempC", -1),
        batteryUsedPct = obj.optInt("batteryUsedPct", -1)
    )
}
