package com.zhao.pocketdeck.ui.handheld

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhao.pocketdeck.R

@Immutable
data class HandheldContainerEntry(
    val id: Int,
    val name: String,
    val wineVersion: String,
    val screenSize: String,
    val graphicsDriver: String,
    val dxWrapper: String,
    val cpuList: String,
    val emulator: String = "FEXCore",
    val audioDriver: String = "alsa-oboe",
    val wineSyncMode: String = "auto"
)

@Immutable
data class HandheldPadEntry(
    val deviceId: Int,
    val name: String,
    val descriptor: String,
    val batteryPercent: Int,
    val batteryCharging: Boolean,
    val hasVibrator: Boolean
)

@Immutable
data class HandheldControlsConfig(
    val alwaysOnVirtual: Boolean = false,
    val autoPauseDisconnect: Boolean = false,
    val disconnectDebounceMs: Int = 400
)

@Immutable
data class HandheldProfileEntry(
    val id: Int,
    val name: String,
    val elementCount: Int
)

@Immutable
data class HandheldStorageInfo(
    val usedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L
)

@Immutable
data class HandheldDriverInfo(
    val id: String,
    val name: String,
    val version: String
)

@Composable
fun HandheldContainersPage(
    containers: List<HandheldContainerEntry>,
    accent: Color,
    glassOpacity: Float,
    onLaunchDesktop: (HandheldContainerEntry) -> Unit,
    onEdit: (HandheldContainerEntry) -> Unit,
    onDuplicate: (HandheldContainerEntry) -> Unit,
    onDelete: (HandheldContainerEntry) -> Unit,
    onOpenCreateContainer: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<HandheldContainerEntry?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "容器管理",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "共 ${containers.size} 个运行环境 · 支持一键启动桌面、复制或删除",
                    color = Color.White.copy(alpha = 0.68f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            GlassActionChip(
                text = "新建容器",
                icon = Icons.Outlined.Add,
                accent = accent,
                primary = true,
                glassOpacity = glassOpacity,
                onClick = onOpenCreateContainer
            )
        }

        if (containers.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .glassSurface(
                            shape = HandheldGlass.PanelShape,
                            fillAlpha = glassOpacity,
                            accentTint = accent
                        )
                        .padding(horizontal = 36.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.Dns, null, tint = accent, modifier = Modifier.size(40.dp))
                    Text("还没有任何容器", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    GlassActionChip(
                        text = "创建第一个容器",
                        icon = Icons.Outlined.Add,
                        accent = accent,
                        primary = true,
                        glassOpacity = glassOpacity,
                        onClick = onOpenCreateContainer
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 280.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(containers, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassSurface(
                                shape = HandheldGlass.CardShape,
                                fillAlpha = glassOpacity,
                                topHighlightAlpha = 0.30f,
                                accentTint = accent
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .accentGlassSurface(accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.DesktopWindows, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(22.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.wineVersion.ifEmpty { "Wine" },
                                    color = Color.White.copy(alpha = 0.68f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassMetaBadge(item.screenSize.ifEmpty { "1280x720" }, glassOpacity)
                            GlassMetaBadge(item.graphicsDriver.ifEmpty { "Turnip" }, glassOpacity)
                            GlassMetaBadge(item.dxWrapper.ifEmpty { "DXVK" }, glassOpacity)
                        }
                        if (item.cpuList.isNotEmpty()) {
                            Text(
                                text = "CPU 核心: ${item.cpuList}",
                                color = Color.White.copy(alpha = 0.62f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .accentGlassSurface(accent, HandheldGlass.ActionButtonShape)
                                    .clickable { onLaunchDesktop(item) }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.PlayArrow, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("进入桌面", color = Color(0xFF0A0D14), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            SmallGlassIconBtn(Icons.Outlined.Tune, "编辑", glassOpacity) { onEdit(item) }
                            SmallGlassIconBtn(Icons.Outlined.ContentCopy, "复制", glassOpacity) { onDuplicate(item) }
                            SmallGlassIconBtn(Icons.Outlined.DeleteOutline, "删除", glassOpacity, tint = Color(0xFFFF8A80)) {
                                pendingDelete = item
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = Color(0xFF171C28),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.84f),
            title = { Text("删除容器") },
            text = { Text("确定删除容器「${target.name}」及其内部数据？此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = target
                    pendingDelete = null
                    onDelete(chosen)
                }) {
                    Text(stringResource(R.string.ui_delete), color = Color(0xFFFF8A80))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel), color = Color.White.copy(alpha = 0.72f))
                }
            }
        )
    }
}

@Composable
fun HandheldControlsPage(
    pads: List<HandheldPadEntry>,
    profiles: List<HandheldProfileEntry>,
    config: HandheldControlsConfig,
    accent: Color,
    glassOpacity: Float,
    onTestRumble: (HandheldPadEntry) -> Unit,
    onConfigChanged: (HandheldControlsConfig) -> Unit,
    onOpenNewProfile: () -> Unit,
    onEditProfileTouch: (HandheldProfileEntry) -> Unit,
    onEditProfileBindings: (HandheldProfileEntry) -> Unit,
    onOpenClassicControls: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("手柄与输入", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("已连接 ${pads.size} 个手柄 · ${profiles.size} 套方案", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
            }
            GlassActionChip(
                text = "新建方案",
                icon = Icons.Outlined.Add,
                accent = accent,
                primary = true,
                glassOpacity = glassOpacity,
                onClick = onOpenNewProfile
            )
        }

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left column: Connected controllers + stability & disconnect protection
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassSectionCard("已连接控制器", Icons.Outlined.SportsEsports, accent, glassOpacity) {
                    if (pads.isEmpty()) {
                        Text(
                            text = "未检测到实体手柄。连接蓝牙或 USB 手柄后会自动显示电量与震动测试。",
                            color = Color.White.copy(alpha = 0.68f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        pads.forEachIndexed { idx, pad ->
                            if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(34.dp).accentGlassSurface(accent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.SportsEsports, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(18.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(pad.name, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val sub = when {
                                        pad.batteryPercent < 0 -> "已连接（未上报电量）"
                                        pad.batteryCharging -> "电量 ${pad.batteryPercent}% · 充电中"
                                        else -> "电量 ${pad.batteryPercent}%"
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (pad.batteryPercent >= 0) {
                                            Icon(
                                                if (pad.batteryCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                                                null,
                                                tint = if (pad.batteryCharging) Color(0xFF7CE38B) else Color.White.copy(alpha = 0.72f),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Text(sub, color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (pad.hasVibrator) {
                                    GlassActionChip(
                                        text = "震动",
                                        icon = Icons.Outlined.Vibration,
                                        accent = accent,
                                        primary = false,
                                        glassOpacity = glassOpacity,
                                        onClick = { onTestRumble(pad) }
                                    )
                                }
                            }
                        }
                    }
                }

                GlassSectionCard("稳定性与断线保护", Icons.Outlined.Memory, accent, glassOpacity) {
                    GlassSwitchSettingRow(
                        title = "常驻虚拟手柄",
                        subtitle = "关闭触控按键时依然保留虚拟手柄槽位在线",
                        checked = config.alwaysOnVirtual,
                        accent = accent,
                        onCheckedChange = { onConfigChanged(config.copy(alwaysOnVirtual = it)) }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    GlassSwitchSettingRow(
                        title = "手柄断开时自动暂停",
                        subtitle = "断线超过保护延迟后自动暂停游戏进程",
                        checked = config.autoPauseDisconnect,
                        accent = accent,
                        onCheckedChange = { onConfigChanged(config.copy(autoPauseDisconnect = it)) }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("断线保护延迟", color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(200, 400, 800, 1500).forEach { ms ->
                                val selected = config.disconnectDebounceMs == ms
                                Box(
                                    modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                    else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = glassOpacity * 0.8f))
                                        .clickable { onConfigChanged(config.copy(disconnectDebounceMs = ms)) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "${ms}ms",
                                        color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.86f),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right column: Key layout profiles
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassSectionCard("按键布局方案", Icons.Outlined.Tune, accent, glassOpacity) {
                    if (profiles.isEmpty()) {
                        Text(
                            text = "暂无自定义方案。点击右上角「新建方案」开始创建触控布局或手柄映射。",
                            color = Color.White.copy(alpha = 0.68f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        profiles.forEachIndexed { idx, profile ->
                            if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${profile.elementCount} 个控件",
                                        color = Color.White.copy(alpha = 0.60f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                GlassActionChip(
                                    text = "触控",
                                    icon = Icons.Outlined.Tune,
                                    accent = accent,
                                    primary = false,
                                    glassOpacity = glassOpacity,
                                    onClick = { onEditProfileTouch(profile) }
                                )
                                GlassActionChip(
                                    text = "绑定",
                                    icon = Icons.Outlined.SportsEsports,
                                    accent = accent,
                                    primary = false,
                                    glassOpacity = glassOpacity,
                                    onClick = { onEditProfileBindings(profile) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HandheldSettingsPage(
    visualConfig: HandheldVisualConfig,
    accent: Color,
    defaultLaunchHandheld: Boolean,
    globalAutoBackup: Boolean,
    autoSyncCovers: Boolean,
    storageInfo: HandheldStorageInfo,
    wineVersionLabel: String,
    installedDrivers: List<HandheldDriverInfo>,
    onVisualConfigChanged: (HandheldVisualConfig) -> Unit,
    onDefaultLaunchChanged: (Boolean) -> Unit,
    onGlobalAutoBackupChanged: (Boolean) -> Unit,
    onAutoSyncCoversChanged: (Boolean) -> Unit,
    onOpenSteam: () -> Unit,
    onOpenContainersSettings: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenGpuTests: () -> Unit,
    onOpenFileManager: () -> Unit,
    onOpenClassicSettings: () -> Unit,
    onOpenClassicLibrary: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text("系统设置", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("PocketDeck 视觉、存储、驱动与常用工具", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
        }

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left column: Appearance & glass + Startup / Saves / Auto Cover Sync
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassSectionCard("外观与毛玻璃效果", Icons.Outlined.Tune, accent, visualConfig.glassOpacity) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("主题强调色", color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HandheldVisualConfig.ACCENT_PRESETS.forEach { (id, label) ->
                                val selected = visualConfig.accentPreset == id
                                val chipColor = HandheldVisualConfig.resolveAccent(id, accent)
                                Row(
                                    modifier = (if (selected) Modifier.accentGlassSurface(chipColor, HandheldGlass.PillShape)
                                    else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = visualConfig.glassOpacity * 0.8f))
                                        .clickable { onVisualConfigChanged(visualConfig.copy(accentPreset = id)) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (!selected) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(chipColor))
                                    }
                                    Text(
                                        text = label,
                                        color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.86f),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("模糊", color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "柔和", 1 to "标准", 2 to "强烈").forEach { (lvl, label) ->
                                val selected = visualConfig.blurLevel == lvl
                                Box(
                                    modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                    else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = visualConfig.glassOpacity * 0.8f))
                                        .clickable { onVisualConfigChanged(visualConfig.copy(blurLevel = lvl)) }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.86f),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("毛玻璃不透明度", Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("${(visualConfig.glassOpacity * 100).toInt()}%", color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = visualConfig.glassOpacity,
                            onValueChange = { onVisualConfigChanged(visualConfig.copy(glassOpacity = it)) },
                            valueRange = 0.35f..0.85f,
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                            )
                        )
                    }
                }

                GlassSectionCard("启动与自动化", Icons.Outlined.Save, accent, visualConfig.glassOpacity) {
                    GlassSwitchSettingRow(
                        title = stringResource(R.string.handheld_default_launch),
                        subtitle = stringResource(R.string.handheld_default_launch_desc),
                        checked = defaultLaunchHandheld,
                        accent = accent,
                        onCheckedChange = onDefaultLaunchChanged
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    GlassSwitchSettingRow(
                        title = "全部游戏自动备份存档",
                        subtitle = "保留最近 5 个版本 + 异常退出候选",
                        checked = globalAutoBackup,
                        accent = accent,
                        onCheckedChange = onGlobalAutoBackupChanged
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    GlassSwitchSettingRow(
                        title = "启动时自动补全缺失封面",
                        subtitle = "SteamGridDB 优先，未命中回退 Steam 商店",
                        checked = autoSyncCovers,
                        accent = accent,
                        onCheckedChange = onAutoSyncCoversChanged
                    )
                }
            }

            // Right column: Storage + Runtime/Drivers + Tools
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassSectionCard("存储空间", Icons.Outlined.Storage, accent, visualConfig.glassOpacity) {
                    val ratio = if (storageInfo.totalBytes > 0L) {
                        (storageInfo.usedBytes.toFloat() / storageInfo.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val usedGb = storageInfo.usedBytes / (1024f * 1024f * 1024f)
                    val totalGb = storageInfo.totalBytes / (1024f * 1024f * 1024f)
                    val freeGb = storageInfo.freeBytes / (1024f * 1024f * 1024f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (storageInfo.totalBytes > 0L) {
                                String.format(java.util.Locale.US, "已用 %.1f / %.1f GB", usedGb, totalGb)
                            } else "正在读取…",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        if (storageInfo.totalBytes > 0L) {
                            Text(
                                text = String.format(java.util.Locale.US, "可用 %.1f GB", freeGb),
                                color = accent,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(HandheldGlass.PillShape),
                        color = if (ratio > 0.90f) Color(0xFFFF8A80) else accent,
                        trackColor = Color.White.copy(alpha = 0.16f)
                    )
                }

                GlassSectionCard("运行环境与驱动", Icons.Outlined.Memory, accent, visualConfig.glassOpacity) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("默认 Wine", Modifier.weight(1f), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        GlassMetaBadge(wineVersionLabel.ifEmpty { "内置" }, visualConfig.glassOpacity)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val syncStatus = remember { com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.getSyncStatusLabel() }
                        Text("内核同步后端", Modifier.weight(1f), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        GlassMetaBadge(syncStatus, visualConfig.glassOpacity)
                    }
                    if (installedDrivers.isNotEmpty()) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                        installedDrivers.take(4).forEach { drv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = drv.name.ifEmpty { drv.id },
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (drv.version.isNotEmpty()) {
                                    GlassMetaBadge(drv.version, visualConfig.glassOpacity)
                                }
                            }
                        }
                    }
                }

                GlassSectionCard("工具与扩展", Icons.Outlined.Settings, accent, visualConfig.glassOpacity) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToolTileButton("Steam", Icons.Outlined.SportsEsports, visualConfig.glassOpacity, Modifier.weight(1f), onOpenSteam)
                        ToolTileButton("容器预设", Icons.Outlined.Dns, visualConfig.glassOpacity, Modifier.weight(1f), onOpenContainersSettings)
                        ToolTileButton("实验室", Icons.Outlined.Tune, visualConfig.glassOpacity, Modifier.weight(1f), onOpenLabs)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToolTileButton("GPU 测试", Icons.Outlined.Speed, visualConfig.glassOpacity, Modifier.weight(1f), onOpenGpuTests)
                        ToolTileButton("文件管理", Icons.Outlined.FolderOpen, visualConfig.glassOpacity, Modifier.weight(1f), onOpenFileManager)
                        ToolTileButton("组件驱动", Icons.Outlined.Settings, visualConfig.glassOpacity, Modifier.weight(1f), onOpenClassicSettings)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    glassOpacity: Float,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = HandheldGlass.CardShape,
                fillAlpha = glassOpacity,
                topHighlightAlpha = 0.30f,
                accentTint = accent
            )
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
private fun GlassSwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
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

@Composable
private fun GlassActionChip(
    text: String,
    icon: ImageVector,
    accent: Color,
    primary: Boolean,
    glassOpacity: Float,
    onClick: () -> Unit
) {
    val mod = if (primary) {
        Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
    } else {
        Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = glassOpacity)
    }
    Row(
        modifier = mod
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = if (primary) Color(0xFF0A0D14) else Color.White, modifier = Modifier.size(17.dp))
        Text(text, color = if (primary) Color(0xFF0A0D14) else Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun GlassMetaBadge(text: String, glassOpacity: Float) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.84f),
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .glassSurface(HandheldGlass.PillShape, fillAlpha = (glassOpacity * 0.7f).coerceAtLeast(0.28f), topHighlightAlpha = 0.22f)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

@Composable
private fun SmallGlassIconBtn(
    icon: ImageVector,
    description: String,
    glassOpacity: Float,
    tint: Color = Color.White.copy(alpha = 0.90f),
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .glassSurface(shape = CircleShape, fillAlpha = glassOpacity)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ToolTileButton(
    label: String,
    icon: ImageVector,
    glassOpacity: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = glassOpacity * 0.85f)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
