package com.zhao.pocketdeck.ui.handheld

import android.content.Context
import android.net.Uri
import androidx.preference.PreferenceManager
import com.zhao.pocketdeck.SettingsFragment
import com.zhao.pocketdeck.core.FileUtils
import java.io.File
import java.io.RandomAccessFile
import java.util.Locale

/**
 * Lightweight, zero-overhead crash log analyzer for PocketDeck.
 * Scans the tail of the latest Wine/DXVK log file to provide actionable Chinese hints
 * when the last session exited abnormally.
 */
object HandheldCrashDiagnostics {
    private const val MAX_TAIL_BYTES = 128 * 1024L

    data class Diagnostic(
        val title: String,
        val summary: String,
        val suggestions: List<String>,
        val matchedLine: String? = null
    )

    fun analyzeLatestLog(context: Context, gameName: String): Diagnostic? {
        val logFile = findLatestLogFile(context, gameName) ?: return null
        val tail = readTail(logFile) ?: return null
        return analyzeText(tail)
    }

    internal fun analyzeText(text: String): Diagnostic? {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return null
        val lowerLines = lines.map { it.lowercase(Locale.ROOT) }

        fun firstMatch(predicate: (String) -> Boolean): String? {
            val idx = lowerLines.indexOfLast(predicate)
            return if (idx >= 0) lines[idx].take(180) else null
        }

        firstMatch { it.contains("err:module:import_dll") || it.contains("vcruntime140") || it.contains("msvcp140") || it.contains("mfc140") }?.let { match ->
            return Diagnostic(
                title = "疑似缺少运行库 / DLL",
                summary = "日志显示游戏加载 Windows 动态库失败，常见于未安装 VC++ 或 DirectX 运行库。",
                suggestions = listOf(
                    "打开容器桌面，安装 VC++ 2015–2022（x64/x86）运行库",
                    "若缺失 d3dx9/d3dcompiler，请确认 DXVK 已启用或补充 DirectX 运行库"
                ),
                matchedLine = match
            )
        }

        firstMatch { it.contains("vk_error_out_of_device_memory") || it.contains("vk_error_out_of_host_memory") || it.contains("out of memory") || it.contains("enomem") }?.let { match ->
            return Diagnostic(
                title = "疑似显存 / 内存不足",
                summary = "游戏在申请 GPU 显存或系统内存时被拒绝，可能导致闪退。",
                suggestions = listOf(
                    "在游戏设置中降低分辨率（例如 1280×720 → 960×544）",
                    "关闭插帧（LSFG/WFG）或切至 30/45 FPS 省电模式",
                    "清理后台应用后重新启动"
                ),
                matchedLine = match
            )
        }

        firstMatch { it.contains("vkcreatedevice") || it.contains("vk_error_device_lost") || it.contains("vk_error_incompatible_driver") || it.contains("vulkan") && it.contains("fail") }?.let { match ->
            return Diagnostic(
                title = "疑似 Vulkan 驱动 / 设备异常",
                summary = "Vulkan 渲染设备初始化失败或中途丢失（Device Lost）。",
                suggestions = listOf(
                    "在「完整游戏设置」中切换 Turnip / Wrapper 驱动版本",
                    "尝试改用 DisplayX 或 EGL Native 后端测试",
                    "如刚更新过驱动，可点击上方「立即回滚」恢复上次成功配置"
                ),
                matchedLine = match
            )
        }

        firstMatch { it.contains("d3d11") || it.contains("d3d12") || it.contains("vkd3d") || it.contains("dxgi") }?.let { match ->
            if (lines.any { it.contains("err:", ignoreCase = true) || it.contains("fail", ignoreCase = true) || it.contains("exception", ignoreCase = true) }) {
                return Diagnostic(
                    title = "疑似 DirectX / DXVK / VKD3D 兼容异常",
                    summary = "图形 API 转译层出现错误或设备创建失败。",
                    suggestions = listOf(
                        "在「完整游戏设置」中切换 DXVK 版本（如 2.3 / 2.4 / 2.5）",
                        "DX12 游戏请确认转译器选择为 DXVK + VKD3D"
                    ),
                    matchedLine = match
                )
            }
        }

        firstMatch { it.contains("xaudio") || it.contains("openal") || it.contains("dsound") && it.contains("err") }?.let { match ->
            return Diagnostic(
                title = "疑似音频驱动异常",
                summary = "游戏音频子系统初始化失败。",
                suggestions = listOf(
                    "在容器或游戏设置中切换音频驱动（ALSA / PulseAudio）",
                    "尝试将音频延迟设为自动（auto）"
                ),
                matchedLine = match
            )
        }

        firstMatch { it.contains("sigsegv") || it.contains("page fault") || it.contains("unhandled exception") || it.contains("fatal error") }?.let { match ->
            return Diagnostic(
                title = "进程崩溃（异常退出）",
                summary = "检测到未处理的内存访问异常或指令崩溃。",
                suggestions = listOf(
                    "尝试在 Box64 与 FEXCore 转译器之间切换",
                    "将性能预设改为「兼容 / 稳定（Stability）」",
                    "如有快照，可点击上方「立即回滚」"
                ),
                matchedLine = match
            )
        }

        return null
    }

    private fun findLatestLogFile(context: Context, gameName: String): File? {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val winlatorPath = prefs.getString("winlator_path_uri", null)
        val logsDir = if (winlatorPath != null) {
            val resolved = runCatching { FileUtils.getFilePathFromUri(context, Uri.parse(winlatorPath)) }.getOrNull()
            if (resolved != null) File(resolved, "logs") else File(SettingsFragment.DEFAULT_WINLATOR_PATH, "logs")
        } else {
            File(SettingsFragment.DEFAULT_WINLATOR_PATH, "logs")
        }
        if (!logsDir.isDirectory) return null
        val files = logsDir.listFiles { f -> f.isFile && f.name.endsWith(".txt", ignoreCase = true) }
            ?.takeIf { it.isNotEmpty() } ?: return null
        val normalized = gameName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9\\u4e00-\\u9fa5]+"), "_")
        val matching = if (normalized.length >= 2) {
            files.filter { it.name.lowercase(Locale.ROOT).contains(normalized.take(12)) }
        } else emptyList()
        return (matching.ifEmpty { files.toList() }).maxByOrNull { it.lastModified() }
    }

    private fun readTail(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val length = raf.length()
            val start = (length - MAX_TAIL_BYTES).coerceAtLeast(0L)
            raf.seek(start)
            val buffer = ByteArray((length - start).toInt())
            raf.readFully(buffer)
            String(buffer, Charsets.UTF_8)
        }
    }.getOrNull()
}
