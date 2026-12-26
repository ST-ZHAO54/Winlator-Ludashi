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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Immutable
data class HandheldCreateContainerRequest(
    val name: String,
    val screenSize: String,
    val emulator: String,
    val graphicsDriver: String,
    val dxWrapper: String,
    val audioDriver: String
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
    initialAudioDriver: String = "alsa-oboe"
) {
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    var screenSize by remember(initialScreenSize) { mutableStateOf(initialScreenSize) }
    var emulator by remember(initialEmulator) { mutableStateOf(initialEmulator) }
    var graphicsDriver by remember(initialGraphicsDriver) { mutableStateOf(initialGraphicsDriver) }
    var dxWrapper by remember(initialDxWrapper) { mutableStateOf(initialDxWrapper) }
    var audioDriver by remember(initialAudioDriver) { mutableStateOf(initialAudioDriver) }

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
                .widthIn(min = 380.dp, max = 560.dp)
                .fillMaxWidth(0.86f)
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(36.dp).accentGlassSurface(accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Dns, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(19.dp))
                }
                Text(
                    text = modalTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (!creating) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .glassSurface(CircleShape, fillAlpha = 0.50f)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, "关闭", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    audioDriver = audioDriver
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
