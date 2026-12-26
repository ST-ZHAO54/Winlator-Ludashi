package com.zhao.pocketdeck.ui.handheld

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.container.Shortcut
import com.zhao.pocketdeck.ui.library.LibraryImageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HandheldPage(val label: String) {
    LIBRARY("游戏库"),
    CONTAINERS("容器"),
    CONTROLS("手柄"),
    SETTINGS("设置")
}

enum class HandheldFilter {
    ALL, RECENT, FAVORITES
}

enum class HandheldOverlay {
    NONE,
    GAME_ACTIONS,
    CONFIRM_ROLLBACK,
    CREATE_CONTAINER,
    EDIT_CONTAINER,
    ADD_GAME,
    RENAME_GAME,
    CONFIRM_DELETE_GAME,
    NEW_PROFILE
}

@Immutable
data class HandheldGameEntry(
    val shortcutPath: String,
    val name: String,
    val containerName: String,
    val containerId: Int,
    val coverPath: String?,
    val bannerPath: String?,
    val iconPath: String?,
    val fallbackIcon: Bitmap?,
    val favorite: Boolean,
    val lastRunAt: Long,
    val playtimeMillis: Long,
    val rendererLabel: String,
    val wineVersion: String,
    val hasLastGoodSnapshot: Boolean
) {
    val backdropPath: String? get() = coverPath ?: bannerPath ?: iconPath
    val cardArtPath: String? get() = coverPath ?: bannerPath ?: iconPath
}

data class HandheldStatus(
    val clockText: String = "",
    val batteryPercent: Int = -1,
    val batteryCharging: Boolean = false,
    val connectedPads: Int = 0
)

data class HandheldActions(
    val onSelectPage: (HandheldPage) -> Unit,
    val onSelectFilter: (HandheldFilter) -> Unit,
    val onSelectIndex: (Int) -> Unit,
    val onLaunch: (HandheldGameEntry) -> Unit,
    val onToggleFavorite: (HandheldGameEntry) -> Unit,
    val onOpenOverlay: (HandheldOverlay) -> Unit,
    val onDismissOverlay: () -> Unit,
    val onRestoreSnapshot: (HandheldGameEntry) -> Unit,
    val onOpenFullSettings: (HandheldGameEntry) -> Unit,
    val onGameSettingsChanged: () -> Unit,
    // Game management
    val onAddGame: (HandheldAddGameRequest) -> Unit,
    val onPickExeFile: () -> Unit,
    val onChangeCover: (HandheldGameEntry) -> Unit,
    val onAutoFetchCover: (HandheldGameEntry) -> Unit,
    val onSyncAllCovers: () -> Unit,
    val onRenameGame: (HandheldGameEntry, String) -> Unit,
    val onPinToHome: (HandheldGameEntry) -> Unit,
    val onDeleteGame: (HandheldGameEntry) -> Unit,
    // Containers page
    val onLaunchContainerDesktop: (HandheldContainerEntry) -> Unit,
    val onCreateContainer: (HandheldCreateContainerRequest) -> Unit,
    val onEditContainer: (HandheldContainerEntry) -> Unit,
    val onUpdateContainer: (Int, HandheldCreateContainerRequest) -> Unit,
    val onDuplicateContainer: (HandheldContainerEntry) -> Unit,
    val onDeleteContainer: (HandheldContainerEntry) -> Unit,
    // Runtime setup
    val onStartRuntimeInstall: () -> Unit,
    // Controls page
    val onTestRumble: (HandheldPadEntry) -> Unit,
    val onControlsConfigChanged: (HandheldControlsConfig) -> Unit,
    val onCreateProfile: (String) -> Unit,
    val onEditProfileTouch: (HandheldProfileEntry) -> Unit,
    val onEditProfileBindings: (HandheldProfileEntry) -> Unit,
    // Settings page
    val onVisualConfigChanged: (HandheldVisualConfig) -> Unit,
    val onDefaultLaunchChanged: (Boolean) -> Unit,
    val onGlobalAutoBackupChanged: (Boolean) -> Unit,
    val onAutoSyncCoversChanged: (Boolean) -> Unit,
    val onOpenSteam: () -> Unit,
    val onOpenContainersSettings: () -> Unit,
    val onOpenLabs: () -> Unit,
    val onOpenGpuTests: () -> Unit,
    val onOpenFileManager: () -> Unit,
    // Classic bridges (advanced tools only)
    val onOpenClassicLibrary: () -> Unit,
    val onOpenClassicContainers: () -> Unit,
    val onOpenClassicControls: () -> Unit,
    val onOpenClassicSettings: () -> Unit
)

@Composable
fun HandheldHomeScreen(
    loading: Boolean,
    activePage: HandheldPage,
    allGames: List<HandheldGameEntry>,
    filteredGames: List<HandheldGameEntry>,
    filter: HandheldFilter,
    selectedIndex: Int,
    selectedShortcut: Shortcut?,
    containers: List<HandheldContainerEntry>,
    editingContainer: HandheldContainerEntry?,
    creatingContainer: Boolean,
    pendingExePath: String,
    runtimeNeedsInstall: Boolean,
    runtimeInstalling: Boolean,
    runtimeProgress: Int,
    runtimeError: String?,
    pads: List<HandheldPadEntry>,
    profiles: List<HandheldProfileEntry>,
    controlsConfig: HandheldControlsConfig,
    visualConfig: HandheldVisualConfig,
    globalAutoBackup: Boolean,
    autoSyncCovers: Boolean,
    coverSyncLabel: String?,
    storageInfo: HandheldStorageInfo,
    wineVersionLabel: String,
    installedDrivers: List<HandheldDriverInfo>,
    overlay: HandheldOverlay,
    status: HandheldStatus,
    defaultLaunchHandheld: Boolean,
    actions: HandheldActions
) {
    val safeIndex = selectedIndex.coerceIn(0, (filteredGames.size - 1).coerceAtLeast(0))
    val selectedGame = filteredGames.getOrNull(safeIndex)

    // Unified dynamic blurred backdrop shared across ALL pages (Library, Containers, Controls, Settings)
    val backdropPath = selectedGame?.backdropPath ?: allGames.firstOrNull()?.backdropPath
    val backdropState by produceState<HandheldBlurCache.BackdropArt?>(
        initialValue = HandheldBlurCache.peek(backdropPath, visualConfig.blurLevel),
        key1 = backdropPath,
        key2 = visualConfig.blurLevel
    ) {
        if (backdropPath == null) {
            value = null
            return@produceState
        }
        value = HandheldBlurCache.peek(backdropPath, visualConfig.blurLevel)
            ?: withContext(Dispatchers.IO) {
                HandheldBlurCache.load(backdropPath, visualConfig.blurLevel)
            }
    }

    val coverAccent = remember(backdropState?.accentColor) {
        backdropState?.let { Color(it.accentColor) }
    }
    val targetAccent = remember(visualConfig.accentPreset, coverAccent) {
        HandheldVisualConfig.resolveAccent(visualConfig.accentPreset, coverAccent)
    }
    val smoothAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "accent"
    )
    val glassAlpha = visualConfig.glassOpacity

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF090C12))) {
        // Layer 1: Full-screen blurred cover art backdrop shared by every page
        BlurredBackdropLayer(backdrop = backdropState?.blurred, accent = smoothAccent)

        // Layer 2: Unified frosted-glass OS shell
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            HandheldTopBar(
                activePage = activePage,
                filter = filter,
                coverSyncLabel = coverSyncLabel,
                status = status,
                accent = smoothAccent,
                glassAlpha = glassAlpha,
                onSelectPage = actions.onSelectPage,
                onSelectFilter = actions.onSelectFilter,
                onSyncAllCovers = actions.onSyncAllCovers,
                onAddGame = { actions.onOpenOverlay(HandheldOverlay.ADD_GAME) }
            )

            Spacer(Modifier.height(8.dp))

            // Smooth crossfade between native Compose pages
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = activePage,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                    },
                    label = "pageSwitch"
                ) { page ->
                    when (page) {
                        HandheldPage.LIBRARY -> {
                            LibraryPageBody(
                                loading = loading,
                                allGames = allGames,
                                filteredGames = filteredGames,
                                filter = filter,
                                safeIndex = safeIndex,
                                selectedGame = selectedGame,
                                coverSyncLabel = coverSyncLabel,
                                accent = smoothAccent,
                                glassAlpha = glassAlpha,
                                actions = actions
                            )
                        }
                        HandheldPage.CONTAINERS -> {
                            HandheldContainersPage(
                                containers = containers,
                                accent = smoothAccent,
                                glassOpacity = glassAlpha,
                                onLaunchDesktop = actions.onLaunchContainerDesktop,
                                onEdit = actions.onEditContainer,
                                onDuplicate = actions.onDuplicateContainer,
                                onDelete = actions.onDeleteContainer,
                                onOpenCreateContainer = { actions.onOpenOverlay(HandheldOverlay.CREATE_CONTAINER) }
                            )
                        }
                        HandheldPage.CONTROLS -> {
                            HandheldControlsPage(
                                pads = pads,
                                profiles = profiles,
                                config = controlsConfig,
                                accent = smoothAccent,
                                glassOpacity = glassAlpha,
                                onTestRumble = actions.onTestRumble,
                                onConfigChanged = actions.onControlsConfigChanged,
                                onOpenNewProfile = { actions.onOpenOverlay(HandheldOverlay.NEW_PROFILE) },
                                onEditProfileTouch = actions.onEditProfileTouch,
                                onEditProfileBindings = actions.onEditProfileBindings,
                                onOpenClassicControls = actions.onOpenClassicControls
                            )
                        }
                        HandheldPage.SETTINGS -> {
                            HandheldSettingsPage(
                                visualConfig = visualConfig,
                                accent = smoothAccent,
                                defaultLaunchHandheld = defaultLaunchHandheld,
                                globalAutoBackup = globalAutoBackup,
                                autoSyncCovers = autoSyncCovers,
                                storageInfo = storageInfo,
                                wineVersionLabel = wineVersionLabel,
                                installedDrivers = installedDrivers,
                                onVisualConfigChanged = actions.onVisualConfigChanged,
                                onDefaultLaunchChanged = actions.onDefaultLaunchChanged,
                                onGlobalAutoBackupChanged = actions.onGlobalAutoBackupChanged,
                                onAutoSyncCoversChanged = actions.onAutoSyncCoversChanged,
                                onOpenSteam = actions.onOpenSteam,
                                onOpenContainersSettings = actions.onOpenContainersSettings,
                                onOpenLabs = actions.onOpenLabs,
                                onOpenGpuTests = actions.onOpenGpuTests,
                                onOpenFileManager = actions.onOpenFileManager,
                                onOpenClassicSettings = actions.onOpenClassicSettings,
                                onOpenClassicLibrary = actions.onOpenClassicLibrary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            HandheldHintBar(
                activePage = activePage,
                accent = smoothAccent,
                glassAlpha = glassAlpha,
                hasSelection = selectedGame != null,
                onCyclePage = {
                    val pages = HandheldPage.values()
                    actions.onSelectPage(pages[(activePage.ordinal + 1) % pages.size])
                },
                onLaunch = { selectedGame?.let(actions.onLaunch) },
                onFav = { selectedGame?.let(actions.onToggleFavorite) },
                onMore = { if (selectedGame != null) actions.onOpenOverlay(HandheldOverlay.GAME_ACTIONS) },
                onBackHome = { actions.onSelectPage(HandheldPage.LIBRARY) }
            )
        }

        // Layer 3: Unified frosted-glass Game Detail Sheet (Overview / Performance / Saves)
        AnimatedVisibility(
            visible = overlay == HandheldOverlay.GAME_ACTIONS && selectedGame != null,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            selectedGame?.let { game ->
                HandheldGameDetailSheet(
                    game = game,
                    shortcut = selectedShortcut,
                    accent = smoothAccent,
                    glassOpacity = glassAlpha,
                    onDismiss = actions.onDismissOverlay,
                    onLaunch = {
                        actions.onDismissOverlay()
                        actions.onLaunch(game)
                    },
                    onToggleFavorite = { actions.onToggleFavorite(game) },
                    onRestoreSnapshot = { actions.onOpenOverlay(HandheldOverlay.CONFIRM_ROLLBACK) },
                    onOpenClassicLibrary = {
                        actions.onDismissOverlay()
                        actions.onOpenClassicLibrary()
                    },
                    onOpenFullSettings = { actions.onOpenFullSettings(game) },
                    onGameSettingsChanged = actions.onGameSettingsChanged,
                    onChangeCover = { actions.onChangeCover(game) },
                    onAutoFetchCover = { actions.onAutoFetchCover(game) },
                    onRenameGame = { actions.onOpenOverlay(HandheldOverlay.RENAME_GAME) },
                    onPinToHome = { actions.onPinToHome(game) },
                    onDeleteGame = { actions.onOpenOverlay(HandheldOverlay.CONFIRM_DELETE_GAME) }
                )
            }
        }

        if (overlay == HandheldOverlay.CONFIRM_ROLLBACK && selectedGame != null) {
            AlertDialog(
                onDismissRequest = actions.onDismissOverlay,
                containerColor = Color(0xFF171C28),
                titleContentColor = Color.White,
                textContentColor = Color.White.copy(alpha = 0.85f),
                title = { Text(stringResource(R.string.handheld_restore_snapshot)) },
                text = { Text(stringResource(R.string.handheld_restore_snapshot_confirm, selectedGame.name)) },
                confirmButton = {
                    TextButton(onClick = { actions.onRestoreSnapshot(selectedGame) }) {
                        Text(stringResource(R.string.ui_restore), color = smoothAccent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = actions.onDismissOverlay) {
                        Text(stringResource(R.string.cancel), color = Color.White.copy(alpha = 0.72f))
                    }
                }
            )
        }

        if (overlay == HandheldOverlay.CONFIRM_DELETE_GAME && selectedGame != null) {
            AlertDialog(
                onDismissRequest = { actions.onOpenOverlay(HandheldOverlay.GAME_ACTIONS) },
                containerColor = Color(0xFF171C28),
                titleContentColor = Color.White,
                textContentColor = Color.White.copy(alpha = 0.85f),
                title = { Text("删除快捷方式") },
                text = { Text("确定删除「${selectedGame.name}」的快捷方式？不会删除原始游戏文件。") },
                confirmButton = {
                    TextButton(onClick = { actions.onDeleteGame(selectedGame) }) {
                        Text(stringResource(R.string.ui_delete), color = Color(0xFFFF8A80))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { actions.onOpenOverlay(HandheldOverlay.GAME_ACTIONS) }) {
                        Text(stringResource(R.string.cancel), color = Color.White.copy(alpha = 0.72f))
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = overlay == HandheldOverlay.RENAME_GAME && selectedGame != null,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            selectedGame?.let { game ->
                HandheldTextInputModal(
                    title = "重命名游戏",
                    label = "显示名称",
                    initialValue = game.name,
                    confirmLabel = "保存",
                    accent = smoothAccent,
                    glassOpacity = glassAlpha,
                    onDismiss = { actions.onOpenOverlay(HandheldOverlay.GAME_ACTIONS) },
                    onConfirm = { newName -> actions.onRenameGame(game, newName) }
                )
            }
        }

        AnimatedVisibility(
            visible = overlay == HandheldOverlay.ADD_GAME,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            HandheldAddGameModal(
                containers = containers,
                initialExePath = pendingExePath,
                accent = smoothAccent,
                glassOpacity = glassAlpha,
                onPickExeFile = actions.onPickExeFile,
                onDismiss = actions.onDismissOverlay,
                onAdd = actions.onAddGame
            )
        }

        AnimatedVisibility(
            visible = overlay == HandheldOverlay.NEW_PROFILE,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            HandheldTextInputModal(
                title = "新建按键方案",
                label = "方案名称",
                initialValue = "PocketDeck 方案 ${profiles.size + 1}",
                confirmLabel = "创建",
                accent = smoothAccent,
                glassOpacity = glassAlpha,
                onDismiss = actions.onDismissOverlay,
                onConfirm = actions.onCreateProfile
            )
        }

        AnimatedVisibility(
            visible = overlay == HandheldOverlay.CREATE_CONTAINER,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            HandheldCreateContainerModal(
                defaultName = "PocketDeck-${containers.size + 1}",
                creating = creatingContainer,
                accent = smoothAccent,
                glassOpacity = glassAlpha,
                onDismiss = actions.onDismissOverlay,
                onCreate = actions.onCreateContainer
            )
        }

        AnimatedVisibility(
            visible = overlay == HandheldOverlay.EDIT_CONTAINER && editingContainer != null,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            editingContainer?.let { target ->
                HandheldCreateContainerModal(
                    defaultName = target.name,
                    creating = creatingContainer,
                    accent = smoothAccent,
                    glassOpacity = glassAlpha,
                    onDismiss = actions.onDismissOverlay,
                    onCreate = { req -> actions.onUpdateContainer(target.id, req) },
                    modalTitle = "编辑容器",
                    confirmLabel = "保存修改",
                    initialScreenSize = target.screenSize.ifEmpty { "1280x720" },
                    initialEmulator = target.emulator.ifEmpty { "FEXCore" },
                    initialGraphicsDriver = target.graphicsDriver.ifEmpty { "wrapper" },
                    initialDxWrapper = target.dxWrapper.ifEmpty { "dxvk+vkd3d" },
                    initialAudioDriver = target.audioDriver.ifEmpty { "alsa-oboe" }
                )
            }
        }

        if (runtimeNeedsInstall || runtimeInstalling) {
            HandheldRuntimeSetupOverlay(
                installing = runtimeInstalling,
                progress = runtimeProgress,
                errorText = runtimeError,
                accent = smoothAccent,
                glassOpacity = glassAlpha,
                onStartInstall = actions.onStartRuntimeInstall
            )
        }
    }
}

@Composable
private fun LibraryPageBody(
    loading: Boolean,
    allGames: List<HandheldGameEntry>,
    filteredGames: List<HandheldGameEntry>,
    filter: HandheldFilter,
    safeIndex: Int,
    selectedGame: HandheldGameEntry?,
    coverSyncLabel: String?,
    accent: Color,
    glassAlpha: Float,
    actions: HandheldActions
) {
    when {
        loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent)
            }
        }
        allGames.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyShelfGlassCard(
                    accent = accent,
                    glassAlpha = glassAlpha,
                    onAddGame = { actions.onOpenOverlay(HandheldOverlay.ADD_GAME) },
                    onOpenSteam = actions.onOpenSteam,
                    onOpenContainers = { actions.onSelectPage(HandheldPage.CONTAINERS) }
                )
            }
        }
        filteredGames.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .glassSurface(shape = HandheldGlass.PanelShape, fillAlpha = glassAlpha, accentTint = accent)
                        .padding(horizontal = 32.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(stringResource(R.string.handheld_empty_category), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    GlassPillButton(stringResource(R.string.handheld_tab_all), Icons.Outlined.Apps, accent, true, glassAlpha) {
                        actions.onSelectFilter(HandheldFilter.ALL)
                    }
                }
            }
        }
        else -> {
            val activeGame = selectedGame ?: filteredGames.first()
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterStart
            ) {
                val posterHeight = (maxHeight * 0.88f).coerceIn(200.dp, 340.dp)
                val posterWidth = posterHeight * 0.68f
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    // Left: Large, dramatic 2:3 vertical game poster (no duplicate title overlay)
                    HeroPosterCard(
                        game = activeGame,
                        accent = accent,
                        width = posterWidth,
                        height = posterHeight,
                        onClick = { actions.onLaunch(activeGame) }
                    )

                    // Right: Clean open breathing room with title, single metadata line, action row & thumbnail strip
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnimatedContent(
                            targetState = activeGame,
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                            label = "heroText"
                        ) { current ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = current.name,
                                    color = Color.White,
                                    fontSize = 30.sp,
                                    lineHeight = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val metaParts = buildList {
                                    add(current.rendererLabel)
                                    if (current.containerName.isNotEmpty()) add(current.containerName)
                                    if (current.playtimeMillis > 0L) add(formatPlaytimeCompact(current.playtimeMillis))
                                    if (current.hasLastGoodSnapshot) add("已存快照")
                                    if (coverSyncLabel != null) add(coverSyncLabel)
                                }
                                Text(
                                    text = metaParts.joinToString("  ·  "),
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Compact PS5-style action row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassPillButton(
                                text = "启动",
                                icon = Icons.Outlined.PlayArrow,
                                accent = accent,
                                primary = true,
                                glassAlpha = glassAlpha,
                                onClick = { actions.onLaunch(activeGame) }
                            )
                            GlassIconButton(
                                icon = if (activeGame.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(if (activeGame.favorite) R.string.handheld_unfavorite else R.string.handheld_favorite),
                                glassAlpha = glassAlpha,
                                onClick = { actions.onToggleFavorite(activeGame) }
                            )
                            GlassIconButton(
                                icon = Icons.Outlined.MoreHoriz,
                                contentDescription = stringResource(R.string.handheld_more),
                                glassAlpha = glassAlpha,
                                onClick = { actions.onOpenOverlay(HandheldOverlay.GAME_ACTIONS) }
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Horizontal thumbnail strip for quick switching (always feels full & balanced)
                        val listState = rememberLazyListState()
                        LaunchedEffect(safeIndex, filteredGames.size) {
                            if (safeIndex in filteredGames.indices) {
                                listState.animateScrollToItem(safeIndex)
                            }
                        }
                        LazyRow(
                            state = listState,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(items = filteredGames, key = { _, item -> item.shortcutPath }) { index, game ->
                                val selected = index == safeIndex
                                HeroMiniThumbnail(
                                    game = game,
                                    selected = selected,
                                    accent = accent,
                                    onClick = {
                                        if (selected) actions.onLaunch(game) else actions.onSelectIndex(index)
                                    }
                                )
                            }
                            if (filteredGames.size < 4) {
                                item(key = "__add_game_tile__") {
                                    Box(
                                        modifier = Modifier
                                            .width(68.dp)
                                            .height(96.dp)
                                            .glassSurface(
                                                shape = HandheldGlass.InnerCardShape,
                                                fillAlpha = 0.28f,
                                                topHighlightAlpha = 0.16f
                                            )
                                            .clickable { actions.onOpenOverlay(HandheldOverlay.ADD_GAME) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = "添加游戏",
                                            tint = Color.White.copy(alpha = 0.70f),
                                            modifier = Modifier.size(22.dp)
                                        )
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

@Composable
private fun HeroPosterCard(
    game: HandheldGameEntry,
    accent: Color,
    width: Dp,
    height: Dp,
    onClick: () -> Unit
) {
    val artBitmap by produceState<Bitmap?>(
        initialValue = game.cardArtPath?.let { LibraryImageCache.peek(LibraryImageCache.thumbnailKeyFor(it)) } ?: game.fallbackIcon,
        key1 = game.cardArtPath
    ) {
        val path = game.cardArtPath
        value = if (path == null) game.fallbackIcon
        else withContext(Dispatchers.IO) { LibraryImageCache.loadThumbnail(path) ?: game.fallbackIcon }
    }
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.85f),
            accent.copy(alpha = 0.92f),
            Color.White.copy(alpha = 0.45f)
        )
    )
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                shadowElevation = 36f
                shape = HandheldGlass.CardShape
                clip = false
            }
            .clip(HandheldGlass.CardShape)
            .background(Color(0xFF151924))
            .border(width = 2.dp, brush = borderBrush, shape = HandheldGlass.CardShape)
            .clickable(onClick = onClick)
    ) {
        val bmp = artBitmap
        if (bmp != null && !bmp.isRecycled) {
            val isPoster = game.coverPath != null || game.bannerPath != null
            if (isPoster) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = game.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), Color(0xFF171C28)))),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = game.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width * 0.52f).clip(HandheldGlass.InnerCardShape)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), Color(0xFF131720)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.SportsEsports, game.name, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(52.dp))
            }
        }
        if (game.favorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(26.dp)
                    .glassSurface(shape = CircleShape, fillAlpha = 0.56f, accentTint = accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Star, null, tint = Color(0xFFFFD54F), modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun HeroMiniThumbnail(
    game: HandheldGameEntry,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val thumbPath = game.cardArtPath
    val bmp by produceState<Bitmap?>(
        initialValue = thumbPath?.let { LibraryImageCache.peek(LibraryImageCache.thumbnailKeyFor(it)) } ?: game.fallbackIcon,
        key1 = thumbPath
    ) {
        value = if (thumbPath == null) game.fallbackIcon
        else withContext(Dispatchers.IO) { LibraryImageCache.loadThumbnail(thumbPath) ?: game.fallbackIcon }
    }
    Box(
        modifier = Modifier
            .width(106.dp)
            .height(64.dp)
            .clip(HandheldGlass.InnerCardShape)
            .background(Color(0xFF151924))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.16f),
                shape = HandheldGlass.InnerCardShape
            )
            .graphicsLayer { alpha = if (selected) 1f else 0.72f }
            .clickable(onClick = onClick)
    ) {
        val image = bmp
        if (image != null && !image.isRecycled) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = game.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.SportsEsports, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun BlurredBackdropLayer(backdrop: Bitmap?, accent: Color) {
    Crossfade(
        targetState = backdrop,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "backdropCrossfade"
    ) { bmp ->
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.36f),
                                Color(0xFF0E131D),
                                Color(0xFF07090F)
                            )
                        )
                    )
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0x88080B12),
                        Color(0x660A0E17),
                        Color(0xAA080B12),
                        Color(0xDC06080D)
                    )
                )
            )
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.14f),
                        Color.Transparent,
                        Color(0x3305070B)
                    )
                )
            )
    )
}

@Composable
private fun HandheldTopBar(
    activePage: HandheldPage,
    filter: HandheldFilter,
    coverSyncLabel: String?,
    status: HandheldStatus,
    accent: Color,
    glassAlpha: Float,
    onSelectPage: (HandheldPage) -> Unit,
    onSelectFilter: (HandheldFilter) -> Unit,
    onSyncAllCovers: () -> Unit,
    onAddGame: () -> Unit
) {
    var filterMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left: Minimalist icon-only page tabs with subtle glowing underline indicator
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            HandheldPage.values().forEach { page ->
                val selected = page == activePage
                val icon = when (page) {
                    HandheldPage.LIBRARY -> Icons.Outlined.Apps
                    HandheldPage.CONTAINERS -> Icons.Outlined.Dns
                    HandheldPage.CONTROLS -> Icons.Outlined.SportsEsports
                    HandheldPage.SETTINGS -> Icons.Outlined.Settings
                }
                Column(
                    modifier = Modifier
                        .clip(HandheldGlass.KeycapShape)
                        .clickable { onSelectPage(page) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = page.label,
                        tint = if (selected) Color.White else Color.White.copy(alpha = 0.48f),
                        modifier = Modifier.size(21.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(if (selected) 18.dp else 0.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(if (selected) accent else Color.Transparent)
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Right: Tiny icon-only quick actions (only on Library) + minimal battery/clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activePage == HandheldPage.LIBRARY) {
                Box {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = "筛选",
                        tint = if (filter != HandheldFilter.ALL) accent else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { filterMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = filterMenuOpen,
                        onDismissRequest = { filterMenuOpen = false },
                        modifier = Modifier.background(Color(0xFF141A26))
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.handheld_tab_all), color = if (filter == HandheldFilter.ALL) accent else Color.White) },
                            onClick = { onSelectFilter(HandheldFilter.ALL); filterMenuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.handheld_tab_recent), color = if (filter == HandheldFilter.RECENT) accent else Color.White) },
                            onClick = { onSelectFilter(HandheldFilter.RECENT); filterMenuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.handheld_tab_favorites), color = if (filter == HandheldFilter.FAVORITES) accent else Color.White) },
                            onClick = { onSelectFilter(HandheldFilter.FAVORITES); filterMenuOpen = false }
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "同步封面",
                    tint = if (coverSyncLabel != null) accent else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onSyncAllCovers() }
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable { onAddGame() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "添加游戏",
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (status.connectedPads > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(Icons.Outlined.SportsEsports, null, tint = accent, modifier = Modifier.size(14.dp))
                    Text("${status.connectedPads}", color = Color.White.copy(alpha = 0.80f), fontSize = 11.sp)
                }
            }
            if (status.batteryPercent >= 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${status.batteryPercent}%", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                    Icon(
                        if (status.batteryCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                        null,
                        tint = if (status.batteryCharging) Color(0xFF7CE38B) else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            if (status.clockText.isNotEmpty()) {
                Text(status.clockText, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun SmallFilterPill(label: String, selected: Boolean, accent: Color, glassAlpha: Float, onClick: () -> Unit) {
    val mod = if (selected) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
    else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = glassAlpha * 0.70f, topHighlightAlpha = 0.22f)
    Box(
        modifier = mod
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun GlassIconButton(icon: ImageVector, contentDescription: String, glassAlpha: Float, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .glassSurface(shape = CircleShape, fillAlpha = glassAlpha * 0.86f)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun HeroInfoBand(
    game: HandheldGameEntry,
    accent: Color,
    glassAlpha: Float,
    onLaunch: () -> Unit,
    onToggleFav: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedContent(
            targetState = game,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(150)) },
            modifier = Modifier.weight(1f),
            label = "heroInfo"
        ) { current ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = current.name,
                    color = Color.White,
                    fontSize = 19.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 320.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoGlassChip(current.rendererLabel, glassAlpha, accentTint = accent)
                    if (current.containerName.isNotEmpty()) InfoGlassChip(current.containerName, glassAlpha)
                    if (current.playtimeMillis > 0L) InfoGlassChip(formatPlaytimeCompact(current.playtimeMillis), glassAlpha)
                    if (current.hasLastGoodSnapshot) InfoGlassChip("快照", glassAlpha, accentTint = Color(0xFF7CE38B))
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPillButton(stringResource(R.string.handheld_play), Icons.Outlined.PlayArrow, accent, true, glassAlpha, onLaunch)
            GlassIconButton(
                if (game.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                stringResource(if (game.favorite) R.string.handheld_unfavorite else R.string.handheld_favorite),
                glassAlpha,
                onToggleFav
            )
            GlassPillButton(stringResource(R.string.handheld_more), Icons.Outlined.MoreHoriz, accent, false, glassAlpha, onMore)
        }
    }
}

@Composable
private fun InfoGlassChip(text: String, glassAlpha: Float, accentTint: Color? = null) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.88f),
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .glassSurface(
                shape = HandheldGlass.PillShape,
                fillAlpha = glassAlpha * 0.68f,
                topHighlightAlpha = 0.22f,
                accentTint = accentTint
            )
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

@Composable
private fun GlassPillButton(
    text: String,
    icon: ImageVector,
    accent: Color,
    primary: Boolean,
    glassAlpha: Float,
    onClick: () -> Unit
) {
    val modifier = if (primary) Modifier.accentGlassSurface(accent, HandheldGlass.PillShape)
    else Modifier.glassSurface(HandheldGlass.PillShape, fillAlpha = glassAlpha * 0.88f)
    Row(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = if (primary) 14.dp else 10.dp, vertical = if (primary) 6.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = if (primary) Color(0xFF0A0D14) else Color.White, modifier = Modifier.size(15.dp))
        Text(text, color = if (primary) Color(0xFF0A0D14) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun HandheldCardCarousel(
    games: List<HandheldGameEntry>,
    selectedIndex: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
    onLaunch: (HandheldGameEntry) -> Unit
) {
    val listState = rememberLazyListState()
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Compute large, dramatic 2:3 poster sizes from available vertical height
        val heightDriven = maxHeight * 0.84f
        val widthDriven = maxWidth * 0.34f
        val cardHeight = minOf(heightDriven, widthDriven / 0.70f).coerceIn(190.dp, 320.dp)
        val cardWidth = cardHeight * 0.70f
        val sidePadding = ((maxWidth - cardWidth) / 2f).coerceAtLeast(24.dp)

        LaunchedEffect(selectedIndex, games.size) {
            if (selectedIndex in games.indices) {
                listState.animateScrollToItem(index = selectedIndex, scrollOffset = 0)
            }
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = sidePadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(items = games, key = { _, item -> item.shortcutPath }) { index, game ->
                val isSelected = index == selectedIndex
                HandheldGameCard(game, isSelected, accent, cardWidth, cardHeight) {
                    if (isSelected) onLaunch(game) else onSelect(index)
                }
            }
        }
    }
}

@Composable
private fun HandheldGameCard(
    game: HandheldGameEntry,
    selected: Boolean,
    accent: Color,
    width: Dp,
    height: Dp,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.09f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "cardScale"
    )
    val cardAlpha by animateFloatAsState(if (selected) 1f else 0.78f, tween(220), label = "cardAlpha")
    val borderWidth by animateDpAsState(if (selected) 2.2.dp else 1.dp, tween(200), label = "cardBorder")

    val artBitmap by produceState<Bitmap?>(
        initialValue = game.cardArtPath?.let { LibraryImageCache.peek(LibraryImageCache.thumbnailKeyFor(it)) } ?: game.fallbackIcon,
        key1 = game.cardArtPath
    ) {
        val path = game.cardArtPath
        if (path == null) {
            value = game.fallbackIcon
            return@produceState
        }
        value = withContext(Dispatchers.IO) { LibraryImageCache.loadThumbnail(path) ?: game.fallbackIcon }
    }

    val borderBrush = if (selected) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.92f), accent.copy(alpha = 0.95f), Color.White.copy(alpha = 0.55f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f)))
    }

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = cardAlpha
                shadowElevation = if (selected) 32f else 8f
                shape = HandheldGlass.CardShape
                clip = false
            }
            .clip(HandheldGlass.CardShape)
            .background(Color(0xFF151924))
            .border(width = borderWidth, brush = borderBrush, shape = HandheldGlass.CardShape)
            .clickable(onClick = onClick)
    ) {
        val bmp = artBitmap
        if (bmp != null && !bmp.isRecycled) {
            val isPoster = game.coverPath != null || game.bannerPath != null
            if (isPoster) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = game.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), Color(0xFF171C28)))),
                    contentAlignment = Alignment.Center
                ) {
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = game.name, contentScale = ContentScale.Fit, modifier = Modifier.size(width * 0.50f).clip(HandheldGlass.InnerCardShape))
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), Color(0xFF131720)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.SportsEsports, game.name, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(48.dp))
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC090C14), Color(0xE807090F))))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(game.name, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        if (game.favorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(26.dp)
                    .glassSurface(shape = CircleShape, fillAlpha = 0.56f, accentTint = accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Star, null, tint = Color(0xFFFFD54F), modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun HandheldHintBar(
    activePage: HandheldPage,
    accent: Color,
    glassAlpha: Float,
    hasSelection: Boolean,
    onCyclePage: () -> Unit,
    onLaunch: () -> Unit,
    onFav: () -> Unit,
    onMore: () -> Unit,
    onBackHome: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Row(
            modifier = Modifier
                .glassSurface(shape = HandheldGlass.PillShape, fillAlpha = glassAlpha * 0.72f, topHighlightAlpha = 0.18f)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HintChip("LB / RB", "切换页面", onClick = onCyclePage)
            if (activePage == HandheldPage.LIBRARY) {
                HintChip("← / →", stringResource(R.string.handheld_hint_select))
                if (hasSelection) {
                    HintChip("A", stringResource(R.string.handheld_hint_launch), accent = accent, onClick = onLaunch)
                    HintChip("X", stringResource(R.string.handheld_hint_fav), onClick = onFav)
                    HintChip("Y", "详情 / 调校 / 存档", onClick = onMore)
                }
            } else {
                HintChip("B", "返回游戏库", onClick = onBackHome)
            }
        }
    }
}

@Composable
private fun HintChip(keyLabel: String, text: String, accent: Color? = null, onClick: (() -> Unit)? = null) {
    Row(
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = keyLabel,
            color = if (accent != null) Color(0xFF0A0D14) else Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .then(
                    if (accent != null) Modifier.accentGlassSurface(accent, HandheldGlass.KeycapShape, 1.dp)
                    else Modifier.glassSurface(HandheldGlass.KeycapShape, fillAlpha = 0.42f, topHighlightAlpha = 0.30f)
                )
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Text(text, color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun EmptyShelfGlassCard(
    accent: Color,
    glassAlpha: Float,
    onAddGame: () -> Unit,
    onOpenSteam: () -> Unit,
    onOpenContainers: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 540.dp)
            .glassSurface(shape = HandheldGlass.PanelShape, fillAlpha = glassAlpha, topHighlightAlpha = 0.34f, accentTint = accent)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(56.dp).accentGlassSurface(accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.SportsEsports, null, tint = Color(0xFF0A0D14), modifier = Modifier.size(30.dp))
        }
        Text(stringResource(R.string.handheld_empty_title), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(stringResource(R.string.handheld_empty_desc), color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassPillButton(stringResource(R.string.handheld_add_games), Icons.Outlined.Add, accent, true, glassAlpha, onAddGame)
            GlassPillButton(stringResource(R.string.handheld_open_steam), Icons.Outlined.SportsEsports, accent, false, glassAlpha, onOpenSteam)
            GlassPillButton(stringResource(R.string.handheld_open_containers), Icons.Outlined.Dns, accent, false, glassAlpha, onOpenContainers)
        }
    }
}

private fun formatPlaytimeCompact(millis: Long): String {
    val totalMinutes = millis / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        totalMinutes > 0L -> "${totalMinutes}m"
        else -> "<1m"
    }
}

private fun formatLastPlayed(millis: Long): String {
    val diff = (System.currentTimeMillis() - millis).coerceAtLeast(0L)
    val mins = diff / 60_000L
    val hours = mins / 60L
    val days = hours / 24L
    return when {
        mins < 10L -> "刚刚"
        hours < 1L -> "${mins} 分钟前"
        days < 1L -> "${hours} 小时前"
        days < 7L -> "${days} 天前"
        else -> SimpleDateFormat("MM/dd", Locale.getDefault()).format(Date(millis))
    }
}
