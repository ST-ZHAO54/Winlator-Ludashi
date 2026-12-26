package com.zhao.pocketdeck.ui.handheld

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhao.pocketdeck.container.ContainerManager
import java.io.File

@Immutable
data class HandheldCreateContainerRequest(
    val name: String,
    val screenSize: String,
    val emulator: String,
    val graphicsDriver: String,
    val dxWrapper: String,
    val audioDriver: String,
    val wineSyncMode: String = "auto"
)

/**
 * Native frosted-glass modal for creating a new Wine container right inside PocketDeck.
 * Eliminates the need to jump into classic MainActivity for day-to-day container creation.
 */
@Composable
fun HandheldCreateContainerModal(
    defaultName: String,
    creating: Boolean,
    accent: Color,
    glassOpacity: Float,
    onDismiss: () -> Unit,
    onCreate: (HandheldCreateContainerRequest) -> Unit,
    modalTitle: String = "新建容器",
    confirmLabel: String = "立即创建",
    initialScreenSize: String = "1280x720",
    initialEmulator: String = "FEXCore",
    initialGraphicsDriver: String = "wrapper",
    initialDxWrapper: String = "dxvk+vkd3d",
    initialAudioDriver: String = "alsa-oboe",
    initialWineSyncMode: String = "auto"
) {
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    var screenSize by remember(initialScreenSize) { mutableStateOf(initialScreenSize) }
    var emulator by remember(initialEmulator) { mutableStateOf(initialEmulator) }
    var graphicsDriver by remember(initialGraphicsDriver) { mutableStateOf(initialGraphicsDriver) }
    var dxWrapper by remember(initialDxWrapper) { mutableStateOf(initialDxWrapper) }
    var audioDriver by remember(initialAudioDriver) { mutableStateOf(initialAudioDriver) }
    var wineSyncMode by remember(initialWineSyncMode) { mutableStateOf(initialWineSyncMode) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9904060A))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (!creating) onDismiss() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 660.dp)
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.92f)
                .glassSurface(
                    shape = HandheldGlass.PanelShape,
                    fillColor = Color(0xFF101521),
                    fillAlpha = (glassOpacity + 0.24f).coerceAtMost(0.92f),
                    topHighlightAlpha = 0.36f,
                    accentTint = accent
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(32.dp).accentGlassSurface(accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Dns, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(17.dp))
                }
                Text(
                    text = modalTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (!creating) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .glassSurface(CircleShape, fillAlpha = 0.50f)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, "关闭", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    enabled = !creating,
                    singleLine = true,
                    label = { Text("容器名称") },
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
                    modifier = Modifier.fillMaxWidth()
                )

                OptionChipGroup("分辨率", listOf("960x544", "1280x720", "1600x720", "1920x1080"), screenSize, accent, creating) {
                    screenSize = it
                }
                OptionChipGroup("转译器", listOf("FEXCore", "Box64"), emulator, accent, creating) {
                    emulator = it
                }
                OptionChipGroup("图形驱动", listOf("wrapper", "turnip", "virgl"), graphicsDriver, accent, creating) {
                    graphicsDriver = it
                }
                OptionChipGroup("DirectX 封装", listOf("dxvk+vkd3d", "dxvk", "wined3d"), dxWrapper, accent, creating) {
                    dxWrapper = it
                }
                OptionChipGroup("音频后端", listOf("alsa-oboe", "pulseaudio"), audioDriver, accent, creating) {
                    audioDriver = it
                }
                val syncStatus = remember { com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.getSyncStatusLabel() }
                OptionChipGroup("Wine 同步后端（内核：$syncStatus）", listOf("auto", "ntsync", "fsync", "esync"), wineSyncMode, accent, creating) {
                    wineSyncMode = it
                }
            }

            if (creating) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.16f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.50f)
                        .clickable(enabled = !creating, onClick = onDismiss)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("取消", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier
                        .weight(1.4f)
                        .accentGlassSurface(accent, HandheldGlass.ActionButtonShape)
                        .clickable(enabled = !creating) {
                            onCreate(
                                HandheldCreateContainerRequest(
                                    name = name.trim().ifEmpty { defaultName },
                                    screenSize = screenSize,
                                    emulator = emulator,
                                    graphicsDriver = graphicsDriver,
                                    dxWrapper = dxWrapper,
                                    audioDriver = audioDriver,
                                    wineSyncMode = wineSyncMode
                                )
                            )
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (creating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF0A0D14))
                    } else {
                        Icon(Icons.Outlined.Add, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = if (creating) "保存中…" else confirmLabel,
                        color = Color(0xFF0A0D14),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** Frosted-glass full-screen overlay shown only on first launch while ImageFs runtime extracts. */
@Composable
fun HandheldRuntimeSetupOverlay(
    installing: Boolean,
    progress: Int,
    errorText: String?,
    accent: Color,
    glassOpacity: Float,
    onStartInstall: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC06090F)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 480.dp)
                .glassSurface(
                    shape = HandheldGlass.PanelShape,
                    fillColor = Color(0xFF101521),
                    fillAlpha = (glassOpacity + 0.24f).coerceAtMost(0.92f),
                    topHighlightAlpha = 0.36f,
                    accentTint = accent
                )
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(56.dp).accentGlassSurface(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Download, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(28.dp))
            }
            Text(
                text = "PocketDeck 运行环境准备",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (installing) "正在解压系统文件与内置驱动，请保持屏幕常亮… ($progress%)"
                else "首次运行需要初始化 Wine 运行环境与基础图形驱动。",
                color = Color.White.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodyMedium
            )
            if (errorText != null) {
                Text(errorText, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
            }
            if (installing) {
                LinearProgressIndicator(
                    progress = { (progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.16f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .accentGlassSurface(accent, HandheldGlass.ActionButtonShape)
                        .clickable(onClick = onStartInstall)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("开始初始化", color = Color(0xFF0A0D14), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OptionChipGroup(
    label: String,
    options: List<String>,
    selected: String,
    accent: Color,
    disabled: Boolean,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { opt ->
                val isSelected = opt == selected
                Box(
                    modifier = (if (isSelected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                    else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.44f))
                        .clickable(enabled = !disabled) { onSelect(opt) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = opt,
                        color = if (isSelected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.86f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Immutable
data class HandheldAddGameRequest(
    val containerId: Int,
    val name: String,
    val exePath: String,
    val renderer: String
)

/**
 * Native frosted-glass modal for adding a PC game (.exe) shortcut directly into a container.
 */
@Composable
fun HandheldAddGameModal(
    containers: List<HandheldContainerEntry>,
    initialExePath: String,
    accent: Color,
    glassOpacity: Float,
    onPickExeFile: () -> Unit,
    onDismiss: () -> Unit,
    onAdd: (HandheldAddGameRequest) -> Unit
) {
    var selectedContainerId by remember(containers) { mutableStateOf(containers.firstOrNull()?.id ?: -1) }
    var exePath by remember(initialExePath) { mutableStateOf(initialExePath) }
    var gameName by remember(initialExePath) {
        val guessed = initialExePath
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBeforeLast('.')
        mutableStateOf(guessed)
    }
    var renderer by remember { mutableStateOf("vulkan") }
    var showWineExeBrowser by remember { mutableStateOf(false) }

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
                .widthIn(min = 380.dp, max = 680.dp)
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.92f)
                .glassSurface(
                    shape = HandheldGlass.PanelShape,
                    fillColor = Color(0xFF101521),
                    fillAlpha = (glassOpacity + 0.24f).coerceAtMost(0.92f),
                    topHighlightAlpha = 0.36f,
                    accentTint = accent
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(32.dp).accentGlassSurface(accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Add, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "添加游戏",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .glassSurface(CircleShape, fillAlpha = 0.50f)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, "关闭", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            if (containers.isEmpty()) {
                Text(
                    text = "请先在「容器」页面创建一个运行容器，再添加游戏。",
                    color = Color.White.copy(alpha = 0.80f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f, fill = false)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val selectedContainerName = containers.firstOrNull { it.id == selectedContainerId }?.name
                        ?: containers.first().name
                    OptionChipGroup(
                        label = "目标容器",
                        options = containers.map { it.name },
                        selected = selectedContainerName,
                        accent = accent,
                        disabled = false
                    ) { chosenName ->
                        containers.firstOrNull { it.name == chosenName }?.let { selectedContainerId = it.id }
                    }

                    OutlinedTextField(
                        value = gameName,
                        onValueChange = { gameName = it },
                        singleLine = true,
                        label = { Text("游戏名称") },
                        placeholder = { Text("例如：空洞骑士") },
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
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = exePath,
                            onValueChange = { exePath = it },
                            singleLine = true,
                            label = { Text("EXE 路径 (Wine)") },
                            placeholder = { Text("D:/Games/Game/Game.exe") },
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
                        Box(
                            modifier = Modifier
                                .accentGlassSurface(accent, HandheldGlass.ActionButtonShape)
                                .clickable { showWineExeBrowser = true }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("盘符", color = Color(0xFF0A0D14), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.56f)
                                .clickable(onClick = onPickExeFile)
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("系统", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                        }
                    }

                    OptionChipGroup(
                        label = "默认渲染后端",
                        options = listOf("vulkan", "displayx", "egl"),
                        selected = renderer,
                        accent = accent,
                        disabled = false
                    ) { renderer = it }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.50f)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("取消", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                }
                val canSubmit = containers.isNotEmpty() && exePath.trim().isNotEmpty()
                Row(
                    modifier = Modifier
                        .weight(1.4f)
                        .accentGlassSurface(
                            if (canSubmit) accent else Color.Gray,
                            HandheldGlass.ActionButtonShape
                        )
                        .clickable(enabled = canSubmit) {
                            val cleanPath = exePath.trim()
                            val fallbackName = cleanPath.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').ifEmpty { "Game" }
                            onAdd(
                                HandheldAddGameRequest(
                                    containerId = selectedContainerId,
                                    name = gameName.trim().ifEmpty { fallbackName },
                                    exePath = cleanPath,
                                    renderer = renderer
                                )
                            )
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Add, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("添加到游戏库", color = Color(0xFF0A0D14), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showWineExeBrowser && selectedContainerId > 0) {
        PocketDeckWineExeBrowser(
            containerId = selectedContainerId,
            accent = accent,
            onDismiss = { showWineExeBrowser = false },
            onPickExe = { wineExePath ->
                showWineExeBrowser = false
                exePath = wineExePath
                if (gameName.isBlank()) {
                    gameName = wineExePath
                        .substringAfterLast('/')
                        .substringAfterLast('\\')
                        .substringBeforeLast('.')
                }
            }
        )
    }
}

/** Simple frosted-glass text input modal used for Rename Game and New Controller Profile. */
@Composable
fun HandheldTextInputModal(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    accent: Color,
    glassOpacity: Float,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }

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
                .widthIn(min = 340.dp, max = 460.dp)
                .fillMaxWidth(0.82f)
                .glassSurface(
                    shape = HandheldGlass.PanelShape,
                    fillColor = Color(0xFF101521),
                    fillAlpha = (glassOpacity + 0.24f).coerceAtMost(0.92f),
                    topHighlightAlpha = 0.36f,
                    accentTint = accent
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text(label) },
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
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .glassSurface(HandheldGlass.ActionButtonShape, fillAlpha = 0.50f)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("取消", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                }
                val ok = value.trim().isNotEmpty()
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .accentGlassSurface(if (ok) accent else Color.Gray, HandheldGlass.ActionButtonShape)
                        .clickable(enabled = ok) { onConfirm(value.trim()) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(confirmLabel, color = Color(0xFF0A0D14), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * In-app Wine drive browser for picking a PC game executable (.exe) directly from
 * the selected container's C:, D:, E:, ... drives without relying on Android SAF URI mapping.
 */
@Composable
private fun PocketDeckWineExeBrowser(
    containerId: Int,
    accent: Color,
    onDismiss: () -> Unit,
    onPickExe: (String) -> Unit
) {
    val context = LocalContext.current
    val driveRoots = remember(containerId) {
        runCatching {
            val container = ContainerManager(context).getContainerById(containerId)
            val wineDir = container?.let { File(it.rootDir, ".wine") }
            val list = ArrayList<Pair<Char, File>>()
            if (wineDir != null) {
                val driveC = File(wineDir, "drive_c")
                if (driveC.isDirectory) list.add('C' to driveC)
                for (letter in 'D'..'Z') {
                    val target = File(wineDir, "dosdevices/${letter.lowercaseChar()}:")
                    if (target.isDirectory) list.add(letter to target)
                }
            }
            list
        }.getOrDefault(emptyList())
    }

    var selectedLetter by remember(driveRoots) { mutableStateOf(driveRoots.firstOrNull()?.first ?: 'C') }
    val segments = remember(containerId) { mutableStateListOf<String>() }
    val rootDir = remember(driveRoots, selectedLetter) {
        driveRoots.firstOrNull { it.first == selectedLetter }?.second
    }
    val currentDir = remember(rootDir, segments.toList()) {
        rootDir?.let { segments.fold(it) { dir, name -> File(dir, name) } }
    }
    val entries = remember(currentDir) {
        currentDir?.listFiles()
            ?.filter { it.isDirectory || it.name.endsWith(".exe", ignoreCase = true) }
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            .orEmpty()
    }
    val displayPath = if (segments.isEmpty()) "$selectedLetter:/" else "$selectedLetter:/" + segments.joinToString("/")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xCC141A26),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.88f),
        title = {
            ApplyDialogBlurBehind()
            Text("从 Wine 盘符选择 .exe", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (driveRoots.isEmpty()) {
                    Text("未找到该容器的可用盘符。", color = Color(0xFFFF8A80))
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        driveRoots.forEach { (letter, _) ->
                            val selected = letter == selectedLetter
                            Box(
                                modifier = (if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
                                else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = 0.50f))
                                    .clickable {
                                        selectedLetter = letter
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
                        onClick = { if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex) }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "上一级",
                            tint = if (segments.isNotEmpty()) accent else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = displayPath,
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
                        .height(250.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (entries.isEmpty()) {
                        Text(
                            text = "此目录下没有子文件夹或 .exe 文件。",
                            color = Color.White.copy(alpha = 0.58f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        entries.forEach { file ->
                            val isDir = file.isDirectory
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(HandheldGlass.ActionButtonShape)
                                    .clickable {
                                        if (isDir) {
                                            segments.add(file.name)
                                        } else {
                                            val winePath = if (segments.isEmpty()) {
                                                "$selectedLetter:/${file.name}"
                                            } else {
                                                "$selectedLetter:/" + segments.joinToString("/") + "/${file.name}"
                                            }
                                            onPickExe(winePath)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDir) Icons.Outlined.Folder else Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isDir) accent else Color(0xFF7CE38B),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = file.name,
                                    color = if (isDir) Color.White else Color(0xFF7CE38B),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isDir) FontWeight.Normal else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = Color.White.copy(alpha = 0.72f))
            }
        }
    )
}


