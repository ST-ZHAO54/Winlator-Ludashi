package com.winlator.cmod.ui.handheld

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.cmod.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HandheldFilter {
    ALL, RECENT, FAVORITES
}

enum class HandheldOverlay {
    NONE, GAME_ACTIONS, SYSTEM_MENU, CONFIRM_ROLLBACK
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
    /** Best artwork path for blurred full-screen backdrop. */
    val backdropPath: String? get() = bannerPath ?: coverPath ?: iconPath

    /** Best artwork path for the large rounded carousel card. */
    val cardArtPath: String? get() = coverPath ?: bannerPath ?: iconPath
}

data class HandheldStatus(
    val clockText: String = "",
    val batteryPercent: Int = -1,
    val batteryCharging: Boolean = false,
    val connectedPads: Int = 0
)

data class HandheldActions(
    val onSelectFilter: (HandheldFilter) -> Unit,
    val onSelectIndex: (Int) -> Unit,
    val onLaunch: (HandheldGameEntry) -> Unit,
    val onToggleFavorite: (HandheldGameEntry) -> Unit,
    val onOpenOverlay: (HandheldOverlay) -> Unit,
    val onDismissOverlay: () -> Unit,
    val onRestoreSnapshot: (HandheldGameEntry) -> Unit,
    val onOpenClassicLibrary: () -> Unit,
    val onOpenContainers: () -> Unit,
    val onOpenControls: () -> Unit,
    val onOpenSteam: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onDefaultLaunchChanged: (Boolean) -> Unit
)

@Composable
fun HandheldHomeScreen(
    loading: Boolean,
    allGames: List<HandheldGameEntry>,
    filteredGames: List<HandheldGameEntry>,
    filter: HandheldFilter,
    selectedIndex: Int,
    overlay: HandheldOverlay,
    status: HandheldStatus,
    defaultLaunchHandheld: Boolean,
    actions: HandheldActions
) {
    val safeIndex = selectedIndex.coerceIn(0, (filteredGames.size - 1).coerceAtLeast(0))
    val selectedGame = filteredGames.getOrNull(safeIndex)

    // Precompute blurred backdrop + ambient accent off the main thread.
    val backdropState by produceState<HandheldBlurCache.BackdropArt?>(
        initialValue = HandheldBlurCache.peek(selectedGame?.backdropPath),
        key1 = selectedGame?.backdropPath
    ) {
        val path = selectedGame?.backdropPath
        if (path == null) {
            value = null
            return@produceState
        }
        value = HandheldBlurCache.peek(path) ?: withContext(Dispatchers.IO) {
            HandheldBlurCache.load(path)
        }
    }

    val accentColor = remember(backdropState?.accentColor) {
        backdropState?.let { Color(it.accentColor) } ?: Color(0xFF66B2FF)
    }
    val smoothAccent by androidx.compose.animation.animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "accent"
    )

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF090C12))) {
        // Layer 1: Full-screen blurred cover art backdrop with smooth crossfade.
        BlurredBackdropLayer(
            backdrop = backdropState?.blurred,
            accent = smoothAccent
        )

        // Layer 2: Foreground frosted-glass handheld UI.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            HandheldTopBar(
                filter = filter,
                totalCount = filteredGames.size,
                status = status,
                accent = smoothAccent,
                onSelectFilter = actions.onSelectFilter,
                onOpenClassic = actions.onOpenClassicLibrary,
                onOpenMenu = { actions.onOpenOverlay(HandheldOverlay.SYSTEM_MENU) }
            )

            Spacer(Modifier.height(10.dp))

            when {
                loading -> {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = smoothAccent)
                    }
                }
                allGames.isEmpty() -> {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        EmptyShelfGlassCard(
                            accent = smoothAccent,
                            onOpenClassic = actions.onOpenClassicLibrary,
                            onOpenSteam = actions.onOpenSteam,
                            onOpenContainers = actions.onOpenContainers
                        )
                    }
                }
                filteredGames.isEmpty() -> {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(
                            modifier = Modifier
                                .glassSurface(shape = HandheldGlass.PanelShape, accentTint = smoothAccent)
                                .padding(horizontal = 32.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.handheld_empty_category),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            GlassPillButton(
                                text = stringResource(R.string.handheld_tab_all),
                                icon = Icons.Outlined.Apps,
                                accent = smoothAccent,
                                primary = true,
                                onClick = { actions.onSelectFilter(HandheldFilter.ALL) }
                            )
                        }
                    }
                }
                else -> {
                    // Hero info band for the focused card.
                    if (selectedGame != null) {
                        HeroInfoBand(
                            game = selectedGame,
                            accent = smoothAccent,
                            onLaunch = { actions.onLaunch(selectedGame) },
                            onToggleFav = { actions.onToggleFavorite(selectedGame) },
                            onMore = { actions.onOpenOverlay(HandheldOverlay.GAME_ACTIONS) }
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    // Large rounded card carousel.
                    HandheldCardCarousel(
                        games = filteredGames,
                        selectedIndex = safeIndex,
                        accent = smoothAccent,
                        onSelect = actions.onSelectIndex,
                        onLaunch = actions.onLaunch
                    )

                    Spacer(Modifier.height(10.dp))
                }
            }

            // Bottom frosted-glass controller hint bar.
            HandheldHintBar(
                accent = smoothAccent,
                hasSelection = selectedGame != null,
                onFilterNext = {
                    val values = HandheldFilter.values()
                    actions.onSelectFilter(values[(filter.ordinal + 1) % values.size])
                },
                onLaunch = { selectedGame?.let(actions.onLaunch) },
                onFav = { selectedGame?.let(actions.onToggleFavorite) },
                onMore = { if (selectedGame != null) actions.onOpenOverlay(HandheldOverlay.GAME_ACTIONS) },
                onMenu = { actions.onOpenOverlay(HandheldOverlay.SYSTEM_MENU) }
            )
        }

        // Layer 3: Frosted-glass modal sheets.
        AnimatedVisibility(
            visible = overlay == HandheldOverlay.GAME_ACTIONS && selectedGame != null,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            selectedGame?.let { game ->
                GameActionsGlassModal(
                    game = game,
                    accent = smoothAccent,
                    onDismiss = actions.onDismissOverlay,
                    onLaunch = {
                        actions.onDismissOverlay()
                        actions.onLaunch(game)
                    },
                    onToggleFav = {
                        actions.onToggleFavorite(game)
                    },
                    onRestoreSnapshot = {
                        actions.onOpenOverlay(HandheldOverlay.CONFIRM_ROLLBACK)
                    },
                    onManageInLibrary = {
                        actions.onDismissOverlay()
                        actions.onOpenClassicLibrary()
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = overlay == HandheldOverlay.SYSTEM_MENU,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
        ) {
            SystemMenuGlassModal(
                accent = smoothAccent,
                defaultLaunchHandheld = defaultLaunchHandheld,
                onDismiss = actions.onDismissOverlay,
                onDefaultLaunchChanged = actions.onDefaultLaunchChanged,
                onOpenClassic = {
                    actions.onDismissOverlay()
                    actions.onOpenClassicLibrary()
                },
                onOpenContainers = {
                    actions.onDismissOverlay()
                    actions.onOpenContainers()
                },
                onOpenControls = {
                    actions.onDismissOverlay()
                    actions.onOpenControls()
                },
                onOpenSteam = {
                    actions.onDismissOverlay()
                    actions.onOpenSteam()
                },
                onOpenSettings = {
                    actions.onDismissOverlay()
                    actions.onOpenSettings()
                }
            )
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

    // Layered ambient glow + dark frosted scrim for effortless text legibility.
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
    filter: HandheldFilter,
    totalCount: Int,
    status: HandheldStatus,
    accent: Color,
    onSelectFilter: (HandheldFilter) -> Unit,
    onOpenClassic: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Frosted filter capsule (LB / RB switchable).
        Row(
            modifier = Modifier
                .glassSurface(shape = HandheldGlass.PillShape, fillAlpha = 0.50f)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterTabPill(
                label = stringResource(R.string.handheld_tab_all),
                selected = filter == HandheldFilter.ALL,
                accent = accent,
                onClick = { onSelectFilter(HandheldFilter.ALL) }
            )
            FilterTabPill(
                label = stringResource(R.string.handheld_tab_recent),
                selected = filter == HandheldFilter.RECENT,
                accent = accent,
                onClick = { onSelectFilter(HandheldFilter.RECENT) }
            )
            FilterTabPill(
                label = stringResource(R.string.handheld_tab_favorites),
                selected = filter == HandheldFilter.FAVORITES,
                accent = accent,
                onClick = { onSelectFilter(HandheldFilter.FAVORITES) }
            )
        }

        if (totalCount > 0) {
            Text(
                text = stringResource(R.string.handheld_game_count, totalCount),
                color = Color.White.copy(alpha = 0.70f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .glassSurface(shape = HandheldGlass.PillShape, fillAlpha = 0.36f, topHighlightAlpha = 0.20f)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        Spacer(Modifier.weight(1f))

        // Right frosted status capsule.
        Row(
            modifier = Modifier
                .glassSurface(shape = HandheldGlass.PillShape, fillAlpha = 0.48f)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (status.connectedPads > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.SportsEsports,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.handheld_pads_connected, status.connectedPads),
                        color = Color.White.copy(alpha = 0.90f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            if (status.batteryPercent >= 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(
                        imageVector = if (status.batteryCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                        contentDescription = null,
                        tint = if (status.batteryCharging) Color(0xFF7CE38B) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${status.batteryPercent}%",
                        color = Color.White.copy(alpha = 0.90f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            if (status.clockText.isNotEmpty()) {
                Text(
                    text = status.clockText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Quick switch to Classic Mode.
        GlassIconButton(
            icon = Icons.Outlined.Tune,
            contentDescription = stringResource(R.string.handheld_classic_mode),
            onClick = onOpenClassic
        )

        // System Menu button.
        GlassIconButton(
            icon = Icons.Outlined.Menu,
            contentDescription = stringResource(R.string.handheld_system_menu),
            onClick = onOpenMenu
        )
    }
}

@Composable
private fun FilterTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val modifier = if (selected) {
        Modifier.accentGlassSurface(accent = accent, shape = HandheldGlass.PillShape)
    } else {
        Modifier.clip(HandheldGlass.PillShape)
    }
    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.84f),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .glassSurface(shape = CircleShape, fillAlpha = 0.48f)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun HeroInfoBand(
    game: HandheldGameEntry,
    accent: Color,
    onLaunch: () -> Unit,
    onToggleFav: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        AnimatedContent(
            targetState = game,
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(150))
            },
            modifier = Modifier.weight(1f),
            label = "heroInfo"
        ) { current ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = current.name,
                    color = Color.White,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoGlassChip(current.rendererLabel, accentTint = accent)
                    if (current.containerName.isNotEmpty()) {
                        InfoGlassChip(current.containerName)
                    }
                    if (current.playtimeMillis > 0L) {
                        InfoGlassChip(formatPlaytimeCompact(current.playtimeMillis))
                    }
                    InfoGlassChip(
                        text = if (current.lastRunAt > 0L) formatLastPlayed(current.lastRunAt)
                        else stringResource(R.string.handheld_never_played)
                    )
                    if (current.hasLastGoodSnapshot) {
                        InfoGlassChip("已存快照", accentTint = Color(0xFF7CE38B))
                    }
                }
            }
        }

        // Action cluster on frosted glass.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassPillButton(
                text = stringResource(R.string.handheld_play),
                icon = Icons.Outlined.PlayArrow,
                accent = accent,
                primary = true,
                onClick = onLaunch
            )
            GlassIconButton(
                icon = if (game.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(
                    if (game.favorite) R.string.handheld_unfavorite else R.string.handheld_favorite
                ),
                onClick = onToggleFav
            )
            GlassPillButton(
                text = stringResource(R.string.handheld_more),
                icon = Icons.Outlined.MoreHoriz,
                accent = accent,
                primary = false,
                onClick = onMore
            )
        }
    }
}

@Composable
private fun InfoGlassChip(text: String, accentTint: Color? = null) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.88f),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .glassSurface(
                shape = HandheldGlass.PillShape,
                fillAlpha = 0.40f,
                topHighlightAlpha = 0.24f,
                accentTint = accentTint
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun GlassPillButton(
    text: String,
    icon: ImageVector,
    accent: Color,
    primary: Boolean,
    onClick: () -> Unit
) {
    val modifier = if (primary) {
        Modifier.accentGlassSurface(accent = accent, shape = HandheldGlass.PillShape)
    } else {
        Modifier.glassSurface(shape = HandheldGlass.PillShape, fillAlpha = 0.50f)
    }
    Row(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = if (primary) 22.dp else 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (primary) Color(0xFF0A0D14) else Color.White,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = text,
            color = if (primary) Color(0xFF0A0D14) else Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun HandheldCardCarousel(
    games: List<HandheldGameEntry>,
    selectedIndex: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    onLaunch: (HandheldGameEntry) -> Unit
) {
    val listState = rememberLazyListState()

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val cardHeight = (maxWidth * 0.24f).coerceIn(168.dp, 250.dp)
        val cardWidth = cardHeight * 0.72f
        val sidePadding = ((maxWidth - cardWidth) / 2f).coerceAtLeast(24.dp)
        val density = LocalDensity.current

        LaunchedEffect(selectedIndex, games.size) {
            if (selectedIndex in games.indices) {
                listState.animateScrollToItem(index = selectedIndex, scrollOffset = 0)
            }
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = sidePadding, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = games,
                key = { _, item -> item.shortcutPath }
            ) { index, game ->
                val isSelected = index == selectedIndex
                HandheldGameCard(
                    game = game,
                    selected = isSelected,
                    accent = accent,
                    width = cardWidth,
                    height = cardHeight,
                    onClick = {
                        if (isSelected) onLaunch(game) else onSelect(index)
                    }
                )
            }
        }
    }
}

@Composable
private fun HandheldGameCard(
    game: HandheldGameEntry,
    selected: Boolean,
    accent: Color,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.11f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cardScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.70f,
        animationSpec = tween(220),
        label = "cardAlpha"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.5.dp else 1.dp,
        animationSpec = tween(200),
        label = "cardBorder"
    )

    val artBitmap by produceState<Bitmap?>(
        initialValue = game.cardArtPath?.let {
            com.winlator.cmod.ui.library.LibraryImageCache.peek(
                com.winlator.cmod.ui.library.LibraryImageCache.thumbnailKeyFor(it)
            )
        } ?: game.fallbackIcon,
        key1 = game.cardArtPath
    ) {
        val path = game.cardArtPath
        if (path == null) {
            value = game.fallbackIcon
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            com.winlator.cmod.ui.library.LibraryImageCache.loadThumbnail(path) ?: game.fallbackIcon
        }
    }

    val borderBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.88f),
                accent.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.55f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    }

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = cardAlpha
                shadowElevation = if (selected) 28f else 6f
                shape = HandheldGlass.CardShape
                clip = false
            }
            .clip(HandheldGlass.CardShape)
            .background(Color(0xFF151924))
            .border(width = borderWidth, brush = borderBrush, shape = HandheldGlass.CardShape)
            .clickable(onClick = onClick)
    ) {
        // Cover image or fallback icon over tinted glass.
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
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.30f),
                                    Color(0xFF171C28)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = game.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(width * 0.50f)
                            .clip(HandheldGlass.InnerCardShape)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(accent.copy(alpha = 0.28f), Color(0xFF131720))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SportsEsports,
                    contentDescription = game.name,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        // Bottom frosted title overlay strip for crisp readability.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xCC090C14),
                            Color(0xE807090F)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = game.name,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Favorite star badge on top-right.
        if (game.favorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(26.dp)
                    .glassSurface(shape = CircleShape, fillAlpha = 0.56f, accentTint = accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Star,
                    contentDescription = null,
                    tint = Color(0xFFFFD54F),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun HandheldHintBar(
    accent: Color,
    hasSelection: Boolean,
    onFilterNext: () -> Unit,
    onLaunch: () -> Unit,
    onFav: () -> Unit,
    onMore: () -> Unit,
    onMenu: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier
                .glassSurface(shape = HandheldGlass.PillShape, fillAlpha = 0.46f, topHighlightAlpha = 0.22f)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HintChip("← / →", stringResource(R.string.handheld_hint_select))
            if (hasSelection) {
                HintChip("A", stringResource(R.string.handheld_hint_launch), accent = accent, onClick = onLaunch)
                HintChip("X", stringResource(R.string.handheld_hint_fav), onClick = onFav)
                HintChip("Y", stringResource(R.string.handheld_hint_more), onClick = onMore)
            }
            HintChip("LB / RB", stringResource(R.string.handheld_hint_filter), onClick = onFilterNext)
            HintChip("Start", stringResource(R.string.handheld_hint_menu), onClick = onMenu)
        }
    }
}

@Composable
private fun HintChip(
    keyLabel: String,
    text: String,
    accent: Color? = null,
    onClick: (() -> Unit)? = null
) {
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
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.80f),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun EmptyShelfGlassCard(
    accent: Color,
    onOpenClassic: () -> Unit,
    onOpenSteam: () -> Unit,
    onOpenContainers: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .glassSurface(
                shape = HandheldGlass.PanelShape,
                fillAlpha = 0.58f,
                topHighlightAlpha = 0.34f,
                accentTint = accent
            )
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .accentGlassSurface(accent = accent, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.SportsEsports,
                contentDescription = null,
                tint = Color(0xFF0A0D14),
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = stringResource(R.string.handheld_empty_title),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.handheld_empty_desc),
            color = Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassPillButton(
                text = stringResource(R.string.handheld_add_games),
                icon = Icons.Outlined.Apps,
                accent = accent,
                primary = true,
                onClick = onOpenClassic
            )
            GlassPillButton(
                text = stringResource(R.string.handheld_open_steam),
                icon = Icons.Outlined.SportsEsports,
                accent = accent,
                primary = false,
                onClick = onOpenSteam
            )
            GlassPillButton(
                text = stringResource(R.string.handheld_open_containers),
                icon = Icons.Outlined.Dns,
                accent = accent,
                primary = false,
                onClick = onOpenContainers
            )
        }
    }
}

@Composable
private fun GlassModalBackdrop(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x8804060A))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
        ) {
            content()
        }
    }
}

@Composable
private fun GameActionsGlassModal(
    game: HandheldGameEntry,
    accent: Color,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onToggleFav: () -> Unit,
    onRestoreSnapshot: () -> Unit,
    onManageInLibrary: () -> Unit
) {
    GlassModalBackdrop(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 440.dp)
                .glassSurface(
                    shape = HandheldGlass.PanelShape,
                    fillColor = Color(0xFF111622),
                    fillAlpha = 0.80f,
                    topHighlightAlpha = 0.34f,
                    accentTint = accent
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = game.name,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            game.containerName.takeIf { it.isNotEmpty() },
                            game.rendererLabel
                        ).joinToString(" · "),
                        color = Color.White.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                GlassIconButton(Icons.Outlined.Close, stringResource(R.string.ui_close), onDismiss)
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            GlassMenuRow(
                icon = Icons.Outlined.PlayArrow,
                title = stringResource(R.string.handheld_play),
                accent = accent,
                highlighted = true,
                onClick = onLaunch
            )
            GlassMenuRow(
                icon = if (game.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                title = stringResource(
                    if (game.favorite) R.string.handheld_unfavorite else R.string.handheld_favorite
                ),
                accent = accent,
                onClick = onToggleFav
            )
            if (game.hasLastGoodSnapshot) {
                GlassMenuRow(
                    icon = Icons.Outlined.Restore,
                    title = stringResource(R.string.handheld_restore_snapshot),
                    accent = Color(0xFF7CE38B),
                    onClick = onRestoreSnapshot
                )
            }
            GlassMenuRow(
                icon = Icons.Outlined.History,
                title = stringResource(R.string.handheld_manage_in_library),
                accent = accent,
                onClick = onManageInLibrary
            )
        }
    }
}

@Composable
private fun SystemMenuGlassModal(
    accent: Color,
    defaultLaunchHandheld: Boolean,
    onDismiss: () -> Unit,
    onDefaultLaunchChanged: (Boolean) -> Unit,
    onOpenClassic: () -> Unit,
    onOpenContainers: () -> Unit,
    onOpenControls: () -> Unit,
    onOpenSteam: () -> Unit,
    onOpenSettings: () -> Unit
) {
    GlassModalBackdrop(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(min = 360.dp, max = 460.dp)
                .glassSurface(
                    shape = HandheldGlass.PanelShape,
                    fillColor = Color(0xFF111622),
                    fillAlpha = 0.82f,
                    topHighlightAlpha = 0.34f,
                    accentTint = accent
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.handheld_system_menu),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(Icons.Outlined.Close, stringResource(R.string.ui_close), onDismiss)
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            GlassMenuRow(Icons.Outlined.Tune, stringResource(R.string.handheld_classic_mode), accent, highlighted = true, onClick = onOpenClassic)
            GlassMenuRow(Icons.Outlined.Dns, stringResource(R.string.handheld_open_containers), accent, onClick = onOpenContainers)
            GlassMenuRow(Icons.Outlined.SportsEsports, stringResource(R.string.handheld_open_controls), accent, onClick = onOpenControls)
            GlassMenuRow(Icons.Outlined.Apps, stringResource(R.string.handheld_open_steam), accent, onClick = onOpenSteam)
            GlassMenuRow(Icons.Outlined.Settings, stringResource(R.string.handheld_open_settings), accent, onClick = onOpenSettings)
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.handheld_default_launch),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = stringResource(R.string.handheld_default_launch_desc),
                        color = Color.White.copy(alpha = 0.62f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = defaultLaunchHandheld,
                    onCheckedChange = onDefaultLaunchChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF0A0D14),
                        checkedTrackColor = accent
                    )
                )
            }
        }
    }
}

@Composable
private fun GlassMenuRow(
    icon: ImageVector,
    title: String,
    accent: Color,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val modifier = if (highlighted) {
        Modifier.accentGlassSurface(accent = accent, shape = HandheldGlass.ActionButtonShape)
    } else {
        Modifier.glassSurface(
            shape = HandheldGlass.ActionButtonShape,
            fillColor = Color(0xFF1E2433),
            fillAlpha = 0.56f,
            topHighlightAlpha = 0.20f
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) Color(0xFF0A0D14) else Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            color = if (highlighted) Color(0xFF0A0D14) else Color.White,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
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
