package com.zhao.pocketdeck.ui.handheld

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.container.Shortcut
import com.zhao.pocketdeck.core.GameSaveManager
import com.zhao.pocketdeck.ui.FpsLimiterControl
import com.zhao.pocketdeck.ui.library.LibraryImageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class GameSheetTab(val label: String) {
    OVERVIEW("概览"),
    PERFORMANCE("性能调校"),
    SAVES("存档历史")
}

/**
 * Unified frosted-glass game detail modal embedded right inside HandheldHomeActivity.
 * Users can launch, favorite, tune FPS/thermal/renderer/gamepad settings, rollback config
 * snapshots, and manage multi-version save backups without ever leaving the handheld shell.
 */
@Composable
fun HandheldGameDetailSheet(
    game: HandheldGameEntry,
    shortcut: Shortcut?,
    accent: Color,
    glassOpacity: Float,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRestoreSnapshot: () -> Unit,
    onOpenClassicLibrary: () -> Unit,
    onOpenFullSettings: () -> Unit = {},
    onGameSettingsChanged: () -> Unit,
    onChangeCover: () -> Unit = {},
    onAutoFetchCover: () -> Unit = {},
    onRenameGame: () -> Unit = {},
    onPinToHome: () -> Unit = {},
    onDeleteGame: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(GameSheetTab.OVERVIEW) }

    // Per-game performance state read live from shortcut
    var fpsLimit by remember(game.shortcutPath) {
        mutableIntStateOf(shortcut?.getExtra("nativeFpsLimit", "0")?.toIntOrNull() ?: 0)
    }
    var thermalEnabled by remember(game.shortcutPath) {
        mutableStateOf("1" == shortcut?.getExtra(FpsLimiterControl.EXTRA_THERMAL_SCALING, "0"))
    }
    var rendererMode by remember(game.shortcutPath) {
        mutableStateOf(
            when {
                shortcut?.useDisplayX == true -> "displayx"
                shortcut?.rendererNative == true -> "egl"
                else -> "vulkan"
            }
        )
    }
    var alwaysOnVirtual by remember(game.shortcutPath) {
        mutableStateOf("1" == shortcut?.getExtra("alwaysOnVirtualGamepad", "0"))
    }
    var autoPauseDisconnect by remember(game.shortcutPath) {
        mutableStateOf("1" == shortcut?.getExtra("autoPauseOnPadDisconnect", "0"))
    }
    var frameGenEnabled by remember(game.shortcutPath) {
        mutableStateOf("1" == shortcut?.getExtra("frameGen", "0"))
    }
    var frameGenEngine by remember(game.shortcutPath) {
        mutableStateOf(if (shortcut?.getExtra("frameGenEngine", "lsfg") == "wfg") "wfg" else "lsfg")
    }
    var frameGenMultiplier by remember(game.shortcutPath) {
        mutableIntStateOf((shortcut?.getExtra("frameGenMultiplier", "2")?.toIntOrNull() ?: 2).coerceIn(2, 4))
    }
    var wineSyncMode by remember(game.shortcutPath) {
        mutableStateOf(shortcut?.getExtra("wineSyncMode", "auto") ?: "auto")
    }

    // Save history & location state
    var backups by remember(game.shortcutPath) { mutableStateOf<List<File>>(emptyList()) }
    var customSaveFolders by remember(game.shortcutPath) { mutableStateOf<List<String>>(emptyList()) }
    var detectedSaveRoots by remember(game.shortcutPath) { mutableStateOf<List<String>>(emptyList()) }
    var newSaveFolderInput by remember(game.shortcutPath) { mutableStateOf("") }
    var backupLocationInput by remember(game.shortcutPath) { mutableStateOf("") }
    var perGameAutoBackup by remember(game.shortcutPath) {
        mutableStateOf(shortcut != null && GameSaveManager.isAutoBackupEnabled(shortcut))
    }
    var saveMessage by remember(game.shortcutPath) { mutableStateOf<String?>(null) }
    var saveBusy by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<File?>(null) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    var showWineBrowser by remember { mutableStateOf(false) }
    var showCoverPicker by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab, game.shortcutPath) {
        if (activeTab == GameSheetTab.SAVES && shortcut != null) {
            val loaded = withContext(Dispatchers.IO) {
                Triple(
                    GameSaveManager.listBackups(shortcut),
                    GameSaveManager.getSaveFolders(shortcut),
                    GameSaveManager.getSaveRoots(shortcut)
                )
            }
            backups = loaded.first
            customSaveFolders = loaded.second
            detectedSaveRoots = loaded.third
            backupLocationInput = GameSaveManager.getBackupLocation(shortcut) ?: ""
            perGameAutoBackup = GameSaveManager.isAutoBackupEnabled(shortcut)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9904060A))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 460.dp, max = 920.dp)
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.88f)
                .glassSurface(
                    shape = HandheldGlass.PanelShape,
                    fillColor = Color(0xFF101521),
                    fillAlpha = (glassOpacity + 0.22f).coerceAtMost(0.90f),
                    topHighlightAlpha = 0.36f,
                    accentTint = accent
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val thumb = remember(game.cardArtPath) {
                    game.cardArtPath?.let { LibraryImageCache.peek(LibraryImageCache.thumbnailKeyFor(it)) }
                        ?: game.fallbackIcon
                }
                if (thumb != null && !thumb.isRecycled) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = game.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(HandheldGlass.InnerCardShape)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = game.name,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            game.containerName.takeIf { it.isNotEmpty() },
                            game.rendererLabel,
                            game.wineVersion.takeIf { it.isNotEmpty() }
                        ).joinToString(" · "),
                        color = Color.White.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .glassSurface(shape = CircleShape, fillAlpha = 0.55f)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.ui_close), tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }

            // Segmented glass tabs
            Row(
                modifier = Modifier
                    .glassSurface(HandheldGlass.PillShape, fillAlpha = 0.45f)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GameSheetTab.values().forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                        else Modifier.clip(HandheldGlass.PillShape))
                            .clickable { activeTab = tab }
                            .padding(horizontal = 18.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.84f),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            // Tab Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    GameSheetTab.OVERVIEW -> {
                        val sheetContext = LocalContext.current
                        val reportHistory = remember(game.shortcutPath) {
                            HandheldSessionReport.loadHistory(sheetContext, game.shortcutPath)
                        }
                        val report = reportHistory.firstOrNull()
                        var bestPreset by remember(game.shortcutPath) {
                            mutableStateOf(HandheldSessionReport.loadBestPreset(sheetContext, game.shortcutPath))
                        }
                        var presetNotice by remember(game.shortcutPath) { mutableStateOf<String?>(null) }
                        val crashDiagnostic by produceState<HandheldCrashDiagnostics.Diagnostic?>(
                            initialValue = null,
                            key1 = game.shortcutPath,
                            key2 = report?.timestampMs
                        ) {
                            value = if (report?.crashed == true) {
                                withContext(Dispatchers.IO) {
                                    HandheldCrashDiagnostics.analyzeLatestLog(sheetContext, game.name)
                                }
                            } else null
                        }

                        if (report != null && report.crashed && game.hasLastGoodSnapshot) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(HandheldGlass.ActionButtonShape, fillColor = Color(0xFF4A1E24), fillAlpha = 0.72f)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "检测到上次异常退出（code ${report.exitStatus}），建议一键回滚上次成功配置。",
                                    color = Color(0xFFFFB4AB),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onRestoreSnapshot) {
                                    Text("立即回滚", color = Color(0xFF7CE38B), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        crashDiagnostic?.let { diag ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(HandheldGlass.ActionButtonShape, fillColor = Color(0xFF3E2718), fillAlpha = 0.72f)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "智能日志诊断：${diag.title}",
                                    color = Color(0xFFFFCC80),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = diag.summary,
                                    color = Color.White.copy(alpha = 0.86f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                diag.suggestions.forEach { hint ->
                                    Text(
                                        text = "• $hint",
                                        color = Color.White.copy(alpha = 0.74f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SheetStatCard("游玩时长", if (game.playtimeMillis > 0L) formatSheetPlaytime(game.playtimeMillis) else "—", glassOpacity, Modifier.weight(1f))
                            SheetStatCard("渲染后端", game.rendererLabel, glassOpacity, Modifier.weight(1f))
                            SheetStatCard("限帧设定", if (fpsLimit > 0) "$fpsLimit FPS" else "不限帧", glassOpacity, Modifier.weight(1f))
                            SheetStatCard("配置快照", if (game.hasLastGoodSnapshot) "可回滚" else "暂无", glassOpacity, Modifier.weight(1f))
                        }

                        if (report != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = (glassOpacity * 0.65f).coerceAtLeast(0.32f))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (report.crashed) "上次游玩报告（异常退出）" else "上次游玩能效报告",
                                        color = if (report.crashed) Color(0xFFFFB4AB) else accent,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (shortcut != null) {
                                        TextButton(
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            onClick = {
                                                HandheldSessionReport.saveBestPreset(sheetContext, shortcut, report)
                                                bestPreset = HandheldSessionReport.loadBestPreset(sheetContext, game.shortcutPath)
                                                presetNotice = "已将当前参数保存为「已验证最佳配置」"
                                            }
                                        ) {
                                            Text("存为最佳配置", color = Color(0xFF7CE38B), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val fpsText = if (report.avgFps > 0f) String.format(Locale.US, "%.0f FPS", report.avgFps) else "—"
                                    val pwrText = if (report.avgPowerW > 0f) String.format(Locale.US, "%.1f W", report.avgPowerW) else "—"
                                    val effText = if (report.fpsPerWatt > 0f) String.format(Locale.US, "%.1f", report.fpsPerWatt) else "—"
                                    val tempText = if (report.peakTempC > 0) "${report.peakTempC}°C" else "—"
                                    val battText = if (report.batteryUsedPct >= 0) "-${report.batteryUsedPct}%" else "—"
                                    SheetStatCard("均帧", fpsText, glassOpacity, Modifier.weight(1f))
                                    SheetStatCard("均功", pwrText, glassOpacity, Modifier.weight(1f))
                                    SheetStatCard("FPS/W", effText, glassOpacity, Modifier.weight(1f))
                                    SheetStatCard("峰值温", tempText, glassOpacity, Modifier.weight(1f))
                                    SheetStatCard("耗电", battText, glassOpacity, Modifier.weight(1f))
                                }

                                if (reportHistory.size > 1) {
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                    Text(
                                        text = "最近 ${reportHistory.size} 次能效对比",
                                        color = Color.White.copy(alpha = 0.68f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    val sdf = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
                                    reportHistory.forEach { item ->
                                        val fps = if (item.avgFps > 0f) String.format(Locale.US, "%.0f FPS", item.avgFps) else "—"
                                        val pwr = if (item.avgPowerW > 0f) String.format(Locale.US, "%.1fW", item.avgPowerW) else "—"
                                        val eff = if (item.fpsPerWatt > 0f) String.format(Locale.US, "%.1f/W", item.fpsPerWatt) else "—"
                                        val temp = if (item.peakTempC > 0) "${item.peakTempC}°C" else "—"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (item.timestampMs > 0L) sdf.format(Date(item.timestampMs)) else "近期",
                                                color = Color.White.copy(alpha = 0.56f),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.width(78.dp)
                                            )
                                            Text(
                                                text = "$fps  ·  $pwr  ·  $eff  ·  $temp",
                                                color = Color.White.copy(alpha = 0.86f),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (item.crashed) "异常" else "正常",
                                                color = if (item.crashed) Color(0xFFFF8A80) else Color(0xFF7CE38B),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        bestPreset?.let { preset ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(HandheldGlass.ActionButtonShape, fillColor = Color(0xFF172822), fillAlpha = 0.72f)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val effHint = if (preset.fpsPerWatt > 0f) String.format(Locale.US, " · %.1f FPS/W", preset.fpsPerWatt) else ""
                                Text(
                                    text = "已验证最佳配置：${preset.label}$effHint",
                                    color = Color(0xFF7CE38B),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (shortcut != null) {
                                    TextButton(
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        onClick = {
                                            HandheldSessionReport.applyBestPreset(shortcut, preset)
                                            fpsLimit = preset.fpsLimit
                                            thermalEnabled = preset.thermalScaling
                                            rendererMode = preset.rendererMode
                                            frameGenEnabled = preset.frameGenEnabled
                                            frameGenEngine = preset.frameGenEngine
                                            frameGenMultiplier = preset.frameGenMultiplier
                                            presetNotice = "已套用「${preset.label}」"
                                            onGameSettingsChanged()
                                        }
                                    ) {
                                        Text("一键套用", color = accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        presetNotice?.let { msg ->
                            Text(msg, color = Color(0xFF7CE38B), style = MaterialTheme.typography.labelSmall)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SheetActionRowButton(
                                icon = Icons.Outlined.PlayArrow,
                                text = stringResource(R.string.handheld_play),
                                accent = accent,
                                highlighted = true,
                                modifier = Modifier.weight(1f),
                                onClick = onLaunch
                            )
                            SheetActionRowButton(
                                icon = if (game.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                text = stringResource(if (game.favorite) R.string.handheld_unfavorite else R.string.handheld_favorite),
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = onToggleFavorite
                            )
                        }

                        if (game.hasLastGoodSnapshot) {
                            SheetActionRowButton(
                                icon = Icons.Outlined.Restore,
                                text = stringResource(R.string.handheld_restore_snapshot),
                                accent = Color(0xFF7CE38B),
                                onClick = onRestoreSnapshot
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SheetActionRowButton(
                                icon = Icons.Outlined.Refresh,
                                text = "搜封面选图",
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = { showCoverPicker = true }
                            )
                            SheetActionRowButton(
                                icon = Icons.Outlined.Image,
                                text = "更换封面",
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = onChangeCover
                            )
                            SheetActionRowButton(
                                icon = Icons.Outlined.Edit,
                                text = "重命名",
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = onRenameGame
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SheetActionRowButton(
                                icon = Icons.Outlined.AddToHomeScreen,
                                text = "发送到桌面",
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = onPinToHome
                            )
                            SheetActionRowButton(
                                icon = Icons.Outlined.DeleteOutline,
                                text = "删除快捷方式",
                                accent = Color(0xFFFF8A80),
                                modifier = Modifier.weight(1f),
                                onClick = onDeleteGame
                            )
                        }
                    }

                    GameSheetTab.PERFORMANCE -> {
                        if (shortcut == null) {
                            Text("未找到快捷方式对象", color = Color.White.copy(alpha = 0.7f))
                        } else {
                            SheetActionRowButton(
                                icon = Icons.Outlined.Tune,
                                text = "打开完整游戏设置（驱动 / DXVK / 转译器 / 滤镜 / 插帧 / 环境变量）",
                                accent = accent,
                                highlighted = true,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = onOpenFullSettings
                            )

                            // One-tap 3-tier power/performance presets
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("一键能耗模式", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val modes = listOf(
                                        Triple("续航 (30FPS)", 30, true),
                                        Triple("均衡 (45FPS)", 45, true),
                                        Triple("性能 (不限帧)", 0, false)
                                    )
                                    modes.forEach { (label, targetFps, targetThermal) ->
                                        val active = fpsLimit == targetFps && thermalEnabled == targetThermal
                                        Box(
                                            modifier = (if (active) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                            else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.48f))
                                                .clickable {
                                                    fpsLimit = targetFps
                                                    thermalEnabled = targetThermal
                                                    shortcut.putExtra("nativeFpsLimit", targetFps.toString())
                                                    shortcut.putExtra(FpsLimiterControl.EXTRA_THERMAL_SCALING, if (targetThermal) "1" else "0")
                                                    shortcut.saveData()
                                                    onGameSettingsChanged()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (active) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.88f),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            // Unified FPS Limit + Frame Generation tuning card
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.42f)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.Speed, null, tint = accent, modifier = Modifier.size(18.dp))
                                    Text("帧率与插帧联动", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    val targetOut = if (frameGenEnabled) {
                                        if (fpsLimit > 0) "${fpsLimit} × ${frameGenMultiplier} = ${fpsLimit * frameGenMultiplier} FPS"
                                        else "不限 × ${frameGenMultiplier}×"
                                    } else {
                                        if (fpsLimit > 0) "输出 ${fpsLimit} FPS" else "输出 不限帧"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .glassSurface(HandheldGlass.PillShape, fillAlpha = 0.55f, accentTint = accent)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(targetOut, color = accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(0, 20, 30, 40, 45, 60, 90, 120).forEach { limit ->
                                        val selected = fpsLimit == limit
                                        Box(
                                            modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                            else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.48f))
                                                .clickable {
                                                    fpsLimit = limit
                                                    shortcut.putExtra("nativeFpsLimit", limit.toString())
                                                    shortcut.putExtra("nativeFpsLimiterEnabled", if (limit > 0) "1" else "0")
                                                    shortcut.saveData()
                                                    onGameSettingsChanged()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = if (limit == 0) "不限" else "$limit",
                                                color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.88f),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }

                                SheetToggleRow(
                                    title = "启用帧生成插帧（${if (frameGenEngine == "wfg") "WFG" else "LSFG"}）",
                                    subtitle = "仅 Vulkan 后端生效；LSFG 需已导入 Lossless.dll",
                                    checked = frameGenEnabled,
                                    accent = accent,
                                    onCheckedChange = { enabled ->
                                        frameGenEnabled = enabled
                                        shortcut.putExtra("frameGen", if (enabled) "1" else "0")
                                        shortcut.saveData()
                                        onGameSettingsChanged()
                                    }
                                )

                                if (frameGenEnabled) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("lsfg" to "LSFG", "wfg" to "WFG").forEach { (id, label) ->
                                            val selected = frameGenEngine == id
                                            Box(
                                                modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                                else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.48f))
                                                    .clickable {
                                                        frameGenEngine = id
                                                        shortcut.putExtra("frameGenEngine", id)
                                                        shortcut.saveData()
                                                        onGameSettingsChanged()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(label, color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.88f), style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                            }
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        listOf(2, 3, 4).forEach { mult ->
                                            val selected = frameGenMultiplier == mult
                                            Box(
                                                modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                                else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.48f))
                                                    .clickable {
                                                        frameGenMultiplier = mult
                                                        shortcut.putExtra("frameGenMultiplier", mult.toString())
                                                        shortcut.saveData()
                                                        onGameSettingsChanged()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text("${mult}×", color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.88f), style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                            }
                                        }
                                    }

                                    if (rendererMode != "vulkan") {
                                        Text(
                                            text = "提示：当前渲染后端不是 Vulkan，插帧不会生效。请切换到 Vulkan。",
                                            color = Color(0xFFFFCC80),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    } else if (fpsLimit in 1..24) {
                                        Text(
                                            text = "提示：原始帧率低于 25 FPS 时开启插帧会导致明显残影与操作延迟，建议关闭插帧或提高至 30 FPS。",
                                            color = Color(0xFFFFCC80),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            // Renderer backend selector
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("渲染后端", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("vulkan" to "Vulkan", "displayx" to "DisplayX", "egl" to "EGL Native").forEach { (id, label) ->
                                        val selected = rendererMode == id
                                        Box(
                                            modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                            else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.48f))
                                                .clickable {
                                                    rendererMode = id
                                                    shortcut.setUseDisplayX(id == "displayx")
                                                    shortcut.setRendererNative(id == "egl")
                                                    shortcut.saveData()
                                                    onGameSettingsChanged()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.88f),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            // Wine sync backend selector with live kernel detection badge
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.42f)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val syncStatus = remember { com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.getSyncStatusLabel() }
                                val ntSyncReady = remember { com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.isNtSyncAvailable() }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Wine 同步后端",
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .glassSurface(
                                                HandheldGlass.PillShape,
                                                fillAlpha = 0.55f,
                                                accentTint = if (ntSyncReady) Color(0xFF7CE38B) else accent
                                            )
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = syncStatus,
                                            color = if (ntSyncReady) Color(0xFF7CE38B) else accent,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "auto" to "自动协商",
                                        "ntsync" to "ntsync",
                                        "fsync" to "fsync",
                                        "esync" to "esync"
                                    ).forEach { (id, label) ->
                                        val selected = wineSyncMode == id
                                        Box(
                                            modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                            else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.48f))
                                                .clickable {
                                                    wineSyncMode = id
                                                    shortcut.putExtra("wineSyncMode", id)
                                                    shortcut.saveData()
                                                    onGameSettingsChanged()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.88f),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (ntSyncReady)
                                        "已检测到 /dev/ntsync 可读写：自动启用 WINENTSYNC=1 与 PROTON_USE_NTSYNC=1，并关闭 WINE_FAST_YIELD 降功耗。"
                                    else
                                        "选择「自动协商」会按 ntsync → fsync → esync 顺序匹配当前内核最优同步机制。",
                                    color = Color.White.copy(alpha = 0.62f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            SheetToggleRow(
                                title = "智能温控限帧",
                                subtitle = "CPU ≥ 85°C / 电池 ≥ 44°C 自动分级降至 45 / 30 FPS，降温后延迟恢复",
                                checked = thermalEnabled,
                                accent = accent,
                                onCheckedChange = {
                                    thermalEnabled = it
                                    shortcut.putExtra(FpsLimiterControl.EXTRA_THERMAL_SCALING, if (it) "1" else "0")
                                    shortcut.saveData()
                                    onGameSettingsChanged()
                                }
                            )
                            SheetToggleRow(
                                title = "常驻虚拟手柄（本游戏）",
                                subtitle = "关闭触屏按键时依然让游戏检测到手柄槽位",
                                checked = alwaysOnVirtual,
                                accent = accent,
                                onCheckedChange = {
                                    alwaysOnVirtual = it
                                    shortcut.putExtra("alwaysOnVirtualGamepad", if (it) "1" else "0")
                                    shortcut.saveData()
                                    onGameSettingsChanged()
                                }
                            )
                            SheetToggleRow(
                                title = "手柄断开自动暂停（本游戏）",
                                subtitle = "实体手柄断线后自动暂停游戏进程",
                                checked = autoPauseDisconnect,
                                accent = accent,
                                onCheckedChange = {
                                    autoPauseDisconnect = it
                                    shortcut.putExtra("autoPauseOnPadDisconnect", if (it) "1" else "0")
                                    shortcut.saveData()
                                    onGameSettingsChanged()
                                }
                            )
                        }
                    }

                    GameSheetTab.SAVES -> {
                        if (shortcut == null) {
                            Text("未找到快捷方式对象", color = Color.White.copy(alpha = 0.7f))
                        } else {
                            // 1. Per-game Auto Backup toggle
                            SheetToggleRow(
                                title = "退出时自动备份存档（本游戏）",
                                subtitle = "正常退出自动保留最近 5 个版本，异常退出另存恢复候选",
                                checked = perGameAutoBackup,
                                accent = accent,
                                onCheckedChange = { enabled ->
                                    perGameAutoBackup = enabled
                                    GameSaveManager.setAutoBackupEnabled(shortcut, enabled)
                                    onGameSettingsChanged()
                                }
                            )

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            // 2. Save Folder Location Settings (Custom + Auto-detect)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.42f)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (customSaveFolders.isEmpty()) "存档目录（自动识别）" else "自定义存档目录（${customSaveFolders.size}）",
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        enabled = !saveBusy,
                                        onClick = {
                                            saveBusy = true
                                            scope.launch {
                                                val roots = withContext(Dispatchers.IO) {
                                                    GameSaveManager.rediscoverSaveRoots(shortcut)
                                                }
                                                detectedSaveRoots = roots
                                                saveMessage = if (roots.isEmpty()) "未自动扫描到存档目录，请手动添加" else "已扫描到 ${roots.size} 个目录"
                                                saveBusy = false
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("重新扫描", color = accent, style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                val shownFolders = if (customSaveFolders.isNotEmpty()) customSaveFolders else detectedSaveRoots
                                if (shownFolders.isEmpty()) {
                                    Text(
                                        text = "暂未识别到存档目录。请在下方输入 Windows 路径（例如 D:\\Games\\Foo\\Save 或 C:\\users\\xuser\\Documents\\MyGame）后点击「添加」。",
                                        color = Color.White.copy(alpha = 0.60f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                } else {
                                    shownFolders.forEach { folder ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = folder,
                                                color = Color.White.copy(alpha = 0.88f),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (customSaveFolders.isNotEmpty()) {
                                                TextButton(
                                                    enabled = !saveBusy,
                                                    onClick = {
                                                        val updated = customSaveFolders.filterNot { it == folder }
                                                        saveBusy = true
                                                        scope.launch {
                                                            val err = withContext(Dispatchers.IO) {
                                                                runCatching {
                                                                    GameSaveManager.setLocations(shortcut, updated, backupLocationInput.trim())
                                                                }.exceptionOrNull()
                                                            }
                                                            if (err == null) {
                                                                customSaveFolders = withContext(Dispatchers.IO) { GameSaveManager.getSaveFolders(shortcut) }
                                                                detectedSaveRoots = withContext(Dispatchers.IO) { GameSaveManager.getSaveRoots(shortcut) }
                                                                saveMessage = if (updated.isEmpty()) "已切回自动识别" else "已移除目录"
                                                            } else {
                                                                saveMessage = "保存失败: ${err.message}"
                                                            }
                                                            saveBusy = false
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Close, "移除", tint = Color(0xFFFF8A80), modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }

                                SheetActionRowButton(
                                    icon = Icons.Outlined.FolderOpen,
                                    text = "浏览 Wine 盘符（C: / D: / E:）选择存档文件夹",
                                    accent = accent,
                                    highlighted = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { showWineBrowser = true }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newSaveFolderInput,
                                        onValueChange = { newSaveFolderInput = it },
                                        singleLine = true,
                                        placeholder = { Text("D:\\Games\\Save", color = Color.White.copy(alpha = 0.40f)) },
                                        label = { Text("添加存档目录") },
                                        shape = HandheldGlass.InputShape,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = accent,
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                                            focusedLabelColor = accent,
                                            unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
                                            cursorColor = accent
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        enabled = !saveBusy && newSaveFolderInput.trim().isNotEmpty(),
                                        onClick = {
                                            val candidate = newSaveFolderInput.trim()
                                            val updated = customSaveFolders + candidate
                                            saveBusy = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        GameSaveManager.setLocations(shortcut, updated, backupLocationInput.trim())
                                                    }.exceptionOrNull()
                                                }
                                                if (err == null) {
                                                    newSaveFolderInput = ""
                                                    customSaveFolders = withContext(Dispatchers.IO) { GameSaveManager.getSaveFolders(shortcut) }
                                                    detectedSaveRoots = withContext(Dispatchers.IO) { GameSaveManager.getSaveRoots(shortcut) }
                                                    saveMessage = "已添加存档目录"
                                                } else {
                                                    saveMessage = "添加失败: ${err.message}"
                                                }
                                                saveBusy = false
                                            }
                                        }
                                    ) {
                                        Text("添加", color = accent, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = backupLocationInput,
                                        onValueChange = { backupLocationInput = it },
                                        singleLine = true,
                                        placeholder = { Text("留空默认 Winlator/Saves", color = Color.White.copy(alpha = 0.40f)) },
                                        label = { Text("备份存放目录（可选）") },
                                        shape = HandheldGlass.InputShape,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = accent,
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                                            focusedLabelColor = accent,
                                            unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
                                            cursorColor = accent
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        enabled = !saveBusy,
                                        onClick = {
                                            saveBusy = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        GameSaveManager.setLocations(shortcut, customSaveFolders, backupLocationInput.trim())
                                                    }.exceptionOrNull()
                                                }
                                                if (err == null) {
                                                    backups = withContext(Dispatchers.IO) { GameSaveManager.listBackups(shortcut) }
                                                    saveMessage = "已保存备份存放位置"
                                                } else {
                                                    saveMessage = "保存失败: ${err.message}"
                                                }
                                                saveBusy = false
                                            }
                                        }
                                    ) {
                                        Text("保存", color = accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "共 ${backups.size} 个备份版本",
                                    color = Color.White.copy(alpha = 0.75f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                SheetActionRowButton(
                                    icon = Icons.Outlined.Save,
                                    text = if (saveBusy) "处理中…" else "立即备份",
                                    accent = accent,
                                    highlighted = true,
                                    onClick = {
                                        if (saveBusy) return@SheetActionRowButton
                                        saveBusy = true
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) { GameSaveManager.backup(shortcut, false) }
                                            backups = withContext(Dispatchers.IO) { GameSaveManager.listBackups(shortcut) }
                                            saveMessage = if (res.ok) "已备份 ${res.fileCount} 个文件" else "备份失败: ${res.error}"
                                            saveBusy = false
                                        }
                                    }
                                )
                            }
                            saveMessage?.let {
                                Text(it, color = accent, style = MaterialTheme.typography.bodySmall)
                            }
                            if (backups.isEmpty()) {
                                Text(
                                    text = "暂无备份记录。点击右上角「立即备份」，或在系统设置中开启全局自动备份。",
                                    color = Color.White.copy(alpha = 0.62f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            } else {
                                backups.forEach { file ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.45f)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = sheetBackupBadge(file),
                                                    color = accent,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = file.name,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(file.lastModified()))
                                                    + " · " + formatSheetSize(file.length()),
                                                color = Color.White.copy(alpha = 0.60f),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        TextButton(
                                            enabled = !saveBusy,
                                            onClick = { pendingRestore = file },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(stringResource(R.string.ui_restore), color = accent, style = MaterialTheme.typography.labelMedium)
                                        }
                                        TextButton(
                                            enabled = !saveBusy,
                                            onClick = { pendingDelete = file },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.ui_delete), tint = Color(0xFFFF8A80), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRestore?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = Color(0xCC171C28),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = {
                ApplyDialogBlurBehind()
                Text(stringResource(R.string.ui_restore))
            },
            text = { Text("确定恢复 ${file.name}？当前存档会被覆盖（系统会自动留存 pre-restore.zip.bak）。") },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = file
                    pendingRestore = null
                    val sc = shortcut ?: return@TextButton
                    saveBusy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) { GameSaveManager.restoreFile(sc, chosen) }
                        backups = withContext(Dispatchers.IO) { GameSaveManager.listBackups(sc) }
                        saveMessage = if (res.ok) "已恢复 ${res.fileCount} 个文件" else "恢复失败: ${res.error}"
                        saveBusy = false
                    }
                }) { Text(stringResource(R.string.ui_restore), color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.cancel), color = Color.White.copy(alpha = 0.72f)) }
            }
        )
    }

    if (showWineBrowser && shortcut != null) {
        PocketDeckWineFolderBrowser(
            shortcut = shortcut,
            accent = accent,
            onDismiss = { showWineBrowser = false },
            onChoose = { chosenWinPath ->
                showWineBrowser = false
                if (customSaveFolders.none { it.equals(chosenWinPath, ignoreCase = true) }) {
                    val updated = customSaveFolders + chosenWinPath
                    saveBusy = true
                    scope.launch {
                        val err = withContext(Dispatchers.IO) {
                            runCatching {
                                GameSaveManager.setLocations(shortcut, updated, backupLocationInput.trim())
                            }.exceptionOrNull()
                        }
                        if (err == null) {
                            customSaveFolders = withContext(Dispatchers.IO) { GameSaveManager.getSaveFolders(shortcut) }
                            detectedSaveRoots = withContext(Dispatchers.IO) { GameSaveManager.getSaveRoots(shortcut) }
                            saveMessage = "已添加存档目录: $chosenWinPath"
                        } else {
                            saveMessage = "添加失败: ${err.message}"
                        }
                        saveBusy = false
                    }
                }
            }
        )
    }

    if (showCoverPicker) {
        HandheldCoverPickerModal(
            initialQuery = HandheldCoverSync.cleanGameTitle(game.name),
            shortcutPath = game.shortcutPath,
            accent = accent,
            onDismiss = { showCoverPicker = false },
            onApplied = {
                showCoverPicker = false
                onGameSettingsChanged()
            }
        )
    }

    pendingDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = Color(0xCC171C28),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = {
                ApplyDialogBlurBehind()
                Text(stringResource(R.string.ui_delete))
            },
            text = { Text("确定删除备份 ${file.name}？此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = file
                    pendingDelete = null
                    val sc = shortcut ?: return@TextButton
                    saveBusy = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { GameSaveManager.deleteBackup(sc, chosen) }
                        backups = withContext(Dispatchers.IO) { GameSaveManager.listBackups(sc) }
                        saveMessage = if (ok) "已删除 ${chosen.name}" else "删除失败"
                        saveBusy = false
                    }
                }) { Text(stringResource(R.string.ui_delete), color = Color(0xFFFF8A80)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel), color = Color.White.copy(alpha = 0.72f)) }
            }
        )
    }
}

@Composable
private fun SheetStatCard(label: String, value: String, glassOpacity: Float, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = (glassOpacity * 0.7f).coerceAtLeast(0.32f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = 0.60f), style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SheetActionRowButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    accent: Color,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val mod = if (highlighted) Modifier.accentGlassSurface(accent, HandheldGlass.ActionButtonShape)
    else Modifier.glassSurface(HandheldGlass.ActionButtonShape, fillColor = Color(0xFF1E2433), fillAlpha = 0.56f)
    Row(
        modifier = modifier
            .then(mod)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = if (highlighted) Color(0xFF0A0D14) else Color.White, modifier = Modifier.size(19.dp))
        Text(text, color = if (highlighted) Color(0xFF0A0D14) else Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SheetToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(alpha = 0.62f), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A0D14),
                checkedTrackColor = accent
            )
        )
    }
}

private fun sheetBackupBadge(file: File): String = when {
    file.name == "auto-latest.zip" -> "自动"
    file.name == "auto-prev.zip" -> "上一版"
    file.name.startsWith("auto-history-") -> "历史"
    file.name == GameSaveManager.PRE_RESTORE_FILE -> "恢复前"
    file.name == GameSaveManager.CRASH_CANDIDATE_FILE -> "异常退出"
    else -> "手动"
}

private fun formatSheetSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

private fun formatSheetPlaytime(millis: Long): String {
    val totalMinutes = millis / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        totalMinutes > 0L -> "${totalMinutes}m"
        else -> "<1m"
    }
}

/**
 * PocketDeck styled Wine drive folder browser.
 * Lets the user switch between container Wine drives (C:, D:, E:, ...) and pick
 * the exact Windows folder path ("D:\\Games\\Foo\\Save") for game save backups.
 */
@Composable
private fun PocketDeckWineFolderBrowser(
    shortcut: Shortcut,
    accent: Color,
    onDismiss: () -> Unit,
    onChoose: (String) -> Unit
) {
    val drives = remember(shortcut.file.path) { GameSaveManager.availableDrives(shortcut) }
    var drive by remember(drives) { mutableStateOf(drives.firstOrNull() ?: 'C') }
    val segments = remember(shortcut.file.path) { mutableStateListOf<String>() }
    val root = remember(drive, shortcut.file.path) { GameSaveManager.driveDirectory(shortcut, drive) }
    val current = root?.let { segments.fold(it) { dir, name -> File(dir, name) } }
    val children = remember(drive, segments.toList(), root) {
        current?.listFiles()
            ?.filter { it.isDirectory }
            ?.map { it.name }
            ?.sortedWith(String.CASE_INSENSITIVE_ORDER)
            .orEmpty()
    }
    val windowsPath = "$drive:\\" + segments.joinToString("\\")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xCC141A26),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.88f),
        title = {
            ApplyDialogBlurBehind()
            Text("浏览 Wine 盘符选择存档目录", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (drives.isEmpty()) {
                    Text("当前容器未找到可用 Wine 盘符。", color = Color(0xFFFF8A80))
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        drives.forEach { letter ->
                            val selected = letter == drive
                            Box(
                                modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.50f))
                                    .clickable {
                                        drive = letter
                                        segments.clear()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$letter:",
                                    color = if (selected) Color(0xFF0A0D14) else Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.42f)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextButton(
                        enabled = segments.isNotEmpty(),
                        onClick = { if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "上一级",
                            tint = if (segments.isNotEmpty()) accent else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = windowsPath,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (children.isEmpty()) {
                        Text(
                            text = "此目录下没有子文件夹，可点击右下角「选择此目录」使用当前路径。",
                            color = Color.White.copy(alpha = 0.58f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        children.forEach { name ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(HandheldGlass.ActionButtonShape)
                                    .clickable { segments.add(name) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = name,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = segments.isNotEmpty(),
                onClick = { onChoose(windowsPath) }
            ) {
                Text(
                    text = "选择此目录",
                    color = if (segments.isNotEmpty()) accent else Color.White.copy(alpha = 0.35f),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = Color.White.copy(alpha = 0.72f))
            }
        }
    )
}

/**
 * Multi-candidate online cover search & picker modal.
 * Lets the user customize the search keyword (e.g. English/full game title),
 * preview live candidates from SteamGridDB + Steam Store, and apply with one tap.
 */
@Composable
private fun HandheldCoverPickerModal(
    initialQuery: String,
    shortcutPath: String,
    accent: Color,
    onDismiss: () -> Unit,
    onApplied: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var searchToken by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var applyingUrl by remember { mutableStateOf<String?>(null) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var candidates by remember { mutableStateOf<List<HandheldCoverSync.CoverCandidate>>(emptyList()) }

    LaunchedEffect(searchToken) {
        val term = query.trim()
        if (term.isEmpty()) return@LaunchedEffect
        loading = true
        statusText = null
        val found = withContext(Dispatchers.IO) {
            HandheldCoverSync.searchCoverCandidates(context, term)
        }
        candidates = found
        loading = false
        if (found.isEmpty()) statusText = "未找到匹配封面，请尝试改成英文名或更短的关键词"
    }

    AlertDialog(
        onDismissRequest = { if (applyingUrl == null) onDismiss() },
        containerColor = Color(0xCC141A26),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.88f),
        title = {
            ApplyDialogBlurBehind()
            Text("搜封面选图", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text("搜索关键词") },
                        placeholder = { Text("例如：Pro Evolution Soccer 2017") },
                        shape = HandheldGlass.InputShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                            focusedLabelColor = accent,
                            unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
                            cursorColor = accent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = !loading && applyingUrl == null && query.trim().isNotEmpty(),
                        onClick = { searchToken++ }
                    ) {
                        Text("搜索", color = accent, fontWeight = FontWeight.Bold)
                    }
                }

                statusText?.let {
                    Text(it, color = Color(0xFFFFB74D), style = MaterialTheme.typography.bodySmall)
                }

                if (loading) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                } else if (candidates.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        candidates.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { candidate ->
                                    CoverCandidateCard(
                                        candidate = candidate,
                                        applying = applyingUrl == candidate.url,
                                        accent = accent,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (applyingUrl != null) return@CoverCandidateCard
                                            applyingUrl = candidate.url
                                            statusText = null
                                            scope.launch {
                                                val ok = withContext(Dispatchers.IO) {
                                                    HandheldCoverSync.applyCoverCandidate(shortcutPath, candidate.url)
                                                }
                                                applyingUrl = null
                                                if (ok) onApplied()
                                                else statusText = "下载封面失败，请换一张重试"
                                            }
                                        }
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(enabled = applyingUrl == null, onClick = onDismiss) {
                Text("关闭", color = Color.White.copy(alpha = 0.72f))
            }
        }
    )
}

@Composable
private fun CoverCandidateCard(
    candidate: HandheldCoverSync.CoverCandidate,
    applying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val preview by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = candidate.url) {
        value = withContext(Dispatchers.IO) { HandheldCoverSync.loadPreviewBitmap(candidate.url) }
    }
    Column(
        modifier = modifier
            .clip(HandheldGlass.InnerCardShape)
            .background(Color(0xFF1D2434))
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(HandheldGlass.InnerCardShape)
                .background(Color(0xFF0E131D)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = preview
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = candidate.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = accent.copy(alpha = 0.75f)
                )
            }
            if (applying) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = accent
                    )
                }
            }
        }
        Text(
            text = candidate.source,
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


