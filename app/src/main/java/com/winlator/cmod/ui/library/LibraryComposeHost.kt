package com.winlator.cmod.ui.library

import com.winlator.cmod.steam.*
import com.winlator.cmod.gog.GogLibrary
import com.winlator.cmod.gog.GogDownloadPanel
import com.winlator.cmod.stores.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.AlertDialog
import android.content.Intent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.winlator.cmod.steam.SteamActivity
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.winlator.cmod.MainActivity
import com.winlator.cmod.R
import com.winlator.cmod.ui.LibraryToolbarActions
import com.winlator.cmod.ui.applyAppFullscreen
import com.winlator.cmod.ui.theme.WinZTheme
import com.winlator.cmod.ui.uiStr
import java.util.concurrent.atomic.AtomicInteger

@Immutable
data class LibraryItem @JvmOverloads constructor(
    val id: String,
    val shortcutPath: String,
    val name: String,
    val containerName: String,
    val coverPath: String?,
    val bannerPath: String?,
    val iconPath: String?,
    val fallbackIcon: Bitmap?,
    val favorite: Boolean,
    val lastRunAt: Long,
    val wineVersion: String? = null,
    val renderer: String? = null,
    val steamAppId: Int? = null
)

@Stable
interface LibraryCallbacks {
    fun onOpen(shortcutPath: String)
    fun onRun(shortcutPath: String)
    fun onGridViewChanged(gridView: Boolean)
    fun onAction(shortcutPath: String, action: String)
    fun onArtworkNeeded(shortcutPath: String, kind: String)
}

class LibraryComposeController internal constructor(
    private val context: Context,
    private val items: MutableState<List<LibraryItem>>,
    private val grid: MutableState<Boolean>,
    private val query: MutableState<String>,
    private val selectedShortcutPath: MutableState<String?>,
    private val showAddGames: MutableState<Boolean>,
    private val showHomeStyles: MutableState<Boolean>
) {
    private val statePreferences = context.getSharedPreferences("library_compose_state", Context.MODE_PRIVATE)
    private val metadataGeneration = AtomicInteger(0)
    private val mainHandler = Handler(Looper.getMainLooper())
    companion object { private val metadataWorker = java.util.concurrent.Executors.newSingleThreadExecutor() }

    fun setItems(value: List<LibraryItem>) {
        val snapshot = value.toList()
        items.value = snapshot
        val generation = metadataGeneration.incrementAndGet()
        metadataWorker.execute {
            if (metadataGeneration.get() != generation) return@execute
            val resolved = resolveLibraryEnvironmentLabels(context, snapshot)
            mainHandler.post {
                if (metadataGeneration.get() == generation) items.value = resolved
            }
        }
    }

    fun dispose() { metadataGeneration.incrementAndGet() }

    fun showAddGamesChooser() { showAddGames.value = true }
    fun showHomeStylePicker() { showHomeStyles.value = true }
    fun setGridView(value: Boolean) { grid.value = value }
    fun setSearchQuery(value: String?) { query.value = value?.trim().orEmpty() }

    fun setSelectedShortcutPath(value: String?) {
        selectedShortcutPath.value = value
        statePreferences.edit().apply {
            if (value.isNullOrEmpty()) remove("selected_shortcut_path")
            else putString("selected_shortcut_path", value)
        }.apply()
    }
}

class LibraryComposeBinding internal constructor(
    val view: ComposeView,
    val controller: LibraryComposeController
)

object LibraryComposeHost {
    const val ACTION_SETTINGS = "settings"
    const val ACTION_ICON = "icon"
    const val ACTION_CLONE = "clone"
    const val ACTION_HOME = "home"
    const val ACTION_EXPORT = "export"
    const val ACTION_REMOVE = "remove"
    const val ACTION_FAVORITE = "favorite"

    @JvmStatic
    fun create(
        context: Context,
        initialGridView: Boolean,
        callbacks: LibraryCallbacks
    ): LibraryComposeBinding {
        val activity = context as? MainActivity
        applyAppFullscreen(activity)
        activity?.let(LibraryToolbarActions::install)

        val items = mutableStateOf<List<LibraryItem>>(emptyList())
        val grid = mutableStateOf(initialGridView)
        val query = mutableStateOf("")
        val showAddGames = mutableStateOf(false)
        val showHomeStyles = mutableStateOf(false)
        val homeStyle = mutableStateOf(HomeStyle.load(context))
        val selectedShortcutPath = mutableStateOf(
            context.getSharedPreferences("library_compose_state", Context.MODE_PRIVATE)
                .getString("selected_shortcut_path", null)
        )
        val controller = LibraryComposeController(
            context.applicationContext,
            items,
            grid,
            query,
            selectedShortcutPath,
            showAddGames,
            showHomeStyles
        )
        val view = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                WinZTheme {
                    val libraryPrefs = remember { context.getSharedPreferences("library_compose_state", 0) }
                    val showUninstalled = remember { mutableStateOf(libraryPrefs.getBoolean("show-uninstalled", false)) }
                    CompositionLocalProvider(LocalArtworkMotion provides rememberArtworkMotionEnabled(), LocalShowUninstalled provides showUninstalled) {
                        val steam = observeSteam()
                        val gog by GogLibrary.state.collectAsStateWithLifecycle()
                        val gogEnabled = com.winlator.cmod.gog.GogSettings.enabled(context)
                        val gogItems by produceState<List<LibraryItem>>(emptyList(), gog.games, gog.installed, gog.revision, gogEnabled, showUninstalled.value) {
                            value = withContext(Dispatchers.IO) { GogLibrary.items(context, gog, mainLibraryOnly = !showUninstalled.value) }
                        }
                        val itch by StoreSessions.state(LudashiStore.ITCH).collectAsStateWithLifecycle()
                        val itchEnabled = LudashiStore.ITCH.enabled(context)
                        val pendingStoreRemoval = remember { mutableStateOf<String?>(null) }
                        val removalScope = rememberCoroutineScope()
                        val libraryOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                        LaunchedEffect(libraryOwner, gogEnabled, itchEnabled) {
                            libraryOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                                StoreSessions.resumeForLibrary()
                                if (gogEnabled) GogLibrary.open(context)
                                if (itchEnabled) StoreSessions.open(context, LudashiStore.ITCH)
                                awaitCancellation()
                            }
                        }
                        val itchItems by produceState<List<LibraryItem>>(emptyList(), itch.games, itch.installed, itch.revision, itchEnabled, showUninstalled.value) {
                            value = withContext(Dispatchers.IO) { StoreSessions.items(context, LudashiStore.ITCH, itch, mainLibraryOnly = !showUninstalled.value) }
                        }
                        val androidEntries by com.winlator.cmod.androidgames.AndroidGames.entries.collectAsStateWithLifecycle()
                        LaunchedEffect(Unit) { withContext(Dispatchers.IO) { com.winlator.cmod.androidgames.AndroidGames.load(context.applicationContext) } }
                        val androidItems by produceState<List<LibraryItem>>(emptyList(), androidEntries) {
                            val list = androidEntries ?: return@produceState
                            value = withContext(Dispatchers.IO) { com.winlator.cmod.androidgames.AndroidGames.items(context.applicationContext, list) }
                        }
                        val pendingAndroidRemoval = remember { mutableStateOf<String?>(null) }
                        val enabled = SteamSettings.enabled(context)
                        val steamFilterAvailable = steamLibraryFilterAvailable(enabled, steam.signedIn, steam.savedAccount)
                        LaunchedEffect(enabled) {
                            val saved = withContext(Dispatchers.IO) { enabled && SteamCredentials.load(context) != null }
                            if (saved) context.startForegroundService(Intent(context, SteamService::class.java))
                        }
                        val steamItems = rememberSteamLibrary(context, steam.library, enabled, mainLibraryOnly = !showUninstalled.value, includeDemos = true)
                        val merged = remember(items.value, steamItems, gogItems, gog.installed, gogEnabled, itchItems, itch.installed, itchEnabled, androidItems) {
                            val knownSteam = steamItems.mapNotNull { SteamLibrary.appId(it.shortcutPath) }.toSet()
                            val gogShortcuts = if (gogEnabled) gog.installed.values.map { it.optString("shortcut") }.toSet() else emptySet()
                            val storeShortcuts = if (itchEnabled) itch.installed.values else emptyList()
                            val knownStoreShortcuts = storeShortcuts.map { it.optString("shortcut") }.toSet()
                            val local = items.value.filter { it.shortcutPath !in knownStoreShortcuts && (it.steamAppId == null || it.steamAppId !in knownSteam) && it.shortcutPath !in gogShortcuts }
                                .map { item ->
                                    item.steamAppId?.let { id ->
                                        item.copy(id = "steam-$id", shortcutPath = "steam://$id", containerName = "Steam · Installed")
                                    } ?: item
                                }.distinctBy { it.id }
                            local + steamItems + gogItems + itchItems + androidItems
                        }
                        val androidCallbacks = remember(context) { AndroidLibraryCallbacks(context, pendingAndroidRemoval) }
                        val combined = remember(context, callbacks) { object : LibraryCallbacks {
                            override fun onOpen(path: String) { if (androidCallbacks.handles(path)) androidCallbacks.run(path) else onOpenOther(path) }
                            override fun onRun(path: String) { if (androidCallbacks.handles(path)) androidCallbacks.run(path) else onRunOther(path) }
                            override fun onGridViewChanged(value: Boolean) = callbacks.onGridViewChanged(value)
                            override fun onAction(path: String, action: String) { if (androidCallbacks.handles(path)) androidCallbacks.action(path, action) else onActionOther(path, action) }
                            override fun onArtworkNeeded(path: String, kind: String) { if (!androidCallbacks.handles(path)) onArtworkOther(path, kind) }
                            fun onOpenOther(path: String) { if (SteamLibrary.appId(path) != null) SteamLibrary.open(context, path) else if (GogLibrary.id(path) != null) GogLibrary.openGame(context, path) else if (LudashiStore.fromPath(path) != null) StoreSessions.openGame(context, path) else callbacks.onOpen(path) }
                            fun onRunOther(path: String) { if (SteamLibrary.appId(path) != null) SteamLibrary.open(context, path) else if (GogLibrary.id(path) != null) GogLibrary.openGame(context, path) else if (LudashiStore.fromPath(path) != null) StoreSessions.openGame(context, path) else callbacks.onRun(path) }
                            fun onActionOther(path: String, action: String) {
                                val steamId = SteamLibrary.appId(path)
                                val store = LudashiStore.fromPath(path)
                                if (steamId != null && action == ACTION_EXPORT) {
                                    SteamLibrary.exportShortcut(context, steamId)
                                } else if (steamId != null) SteamLibrary.open(context, path)
                                else if (GogLibrary.id(path) != null) GogLibrary.openGame(context, path)
                                else if (store != null && action == ACTION_REMOVE) {
                                    val id = android.net.Uri.decode(path.substringAfter("://"))
                                    if (StoreSessions.state(store).value.installed.containsKey(storeHash(id).take(32))) {
                                        pendingStoreRemoval.value = path
                                    } else StoreSessions.removeFromLibrary(context, store, path)
                                }
                                else if (store != null) StoreSessions.openGame(context, path)
                                else callbacks.onAction(path, action)
                            }
                            fun onArtworkOther(path: String, kind: String) { if (SteamLibrary.appId(path) != null) SteamLibrary.requestArtwork(context, path, kind) else if (GogLibrary.id(path) != null) GogLibrary.requestArt(context, path) else if (LudashiStore.fromPath(path) != null) StoreSessions.requestArt(context, path) else callbacks.onArtworkNeeded(path, kind) }
                        } }
                        pendingAndroidRemoval.value?.let { path ->
                            AlertDialog(
                                onDismissRequest = { pendingAndroidRemoval.value = null },
                                title = { Text(uiStr(R.string.android_games_remove_title)) },
                                text = { Text(uiStr(R.string.android_games_remove_help)) },
                                dismissButton = { TextButton(onClick = { pendingAndroidRemoval.value = null }) { Text(uiStr(R.string.cancel)) } },
                                confirmButton = {
                                    TextButton(onClick = {
                                        pendingAndroidRemoval.value = null
                                        removalScope.launch(Dispatchers.IO) {
                                            com.winlator.cmod.androidgames.AndroidGames.remove(context.applicationContext,
                                                com.winlator.cmod.androidgames.AndroidGames.packageOf(path))
                                        }
                                    }) { Text(uiStr(R.string.remove)) }
                                }
                            )
                        }
                        pendingStoreRemoval.value?.let { path ->
                            val store = LudashiStore.ITCH
                            val id = android.net.Uri.decode(path.substringAfter("://"))
                            val record = itch.installed[storeHash(id).take(32)]
                            if (record != null) AlertDialog(
                                onDismissRequest = { pendingStoreRemoval.value = null },
                                title = { Text(uiStr(R.string.store_remove_library)) },
                                text = { Text(uiStr(R.string.itch_remove_installed_help)) },
                                dismissButton = { TextButton(onClick = { pendingStoreRemoval.value = null }) { Text(uiStr(R.string.cancel)) } },
                                confirmButton = {
                                    Column {
                                        TextButton(onClick = {
                                            StoreSessions.removeFromLibrary(context, store, path)
                                            pendingStoreRemoval.value = null
                                        }) { Text(uiStr(R.string.itch_remove_shortcut_only)) }
                                        TextButton(onClick = {
                                            pendingStoreRemoval.value = null
                                            removalScope.launch {
                                                val result = withContext(Dispatchers.IO) { runCatching {
                                                    StoreInstalls.uninstall(context, record)
                                                    StoreSessions.removeFromLibrary(context, store, path)
                                                } }
                                                result.onFailure { android.widget.Toast.makeText(context, it.message.orEmpty(), android.widget.Toast.LENGTH_LONG).show() }
                                            }
                                        }) { Text(uiStr(R.string.steam_ui_uninstall)) }
                                    }
                                }
                            )
                        }
                        Column(Modifier.fillMaxSize()) {
                            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
                            if (configuration.screenWidthDp <= configuration.screenHeightDp) {
                                SteamDownloadPanel(steam)
                                if (gogEnabled && gog.busy) GogDownloadPanel(gog, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                if (itchEnabled && itch.busy) StoreTransferPanel(LudashiStore.ITCH, itch, Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                            } else {
                                LandscapeDownloadStrip(steam, gog.takeIf { gogEnabled }, itch.takeIf { itchEnabled })
                            }
                            Box(Modifier.weight(1f)) {
                                CompositionLocalProvider(LocalHomeStylePicker provides { showHomeStyles.value = true }) {
                                    if (homeStyle.value == HomeStyle.STANDARD) {
                                        LibraryRootWithoutEmptyDescription(merged, grid.value, query.value, selectedShortcutPath, combined, showAddGames, steamFilterAvailable)
                                    } else {
                                        ConsoleHome(merged, homeStyle.value, combined, showAddGames) { style ->
                                            homeStyle.value = style
                                            HomeStyle.save(context, style)
                                        }
                                    }
                                }
                            }
                            if (showHomeStyles.value) HomeStylePickerDialog(homeStyle.value, onDismiss = { showHomeStyles.value = false }) { style ->
                                showHomeStyles.value = false
                                homeStyle.value = style
                                HomeStyle.save(context, style)
                            }
                        }
                    }
                }
            }
        }
        return LibraryComposeBinding(view, controller)
    }
}

internal enum class LibraryFilter { All, Favorites, Recent, Steam }

internal fun steamLibraryFilterAvailable(enabled: Boolean, signedIn: Boolean, savedAccount: Boolean): Boolean =
    enabled && (signedIn || savedAccount)

internal fun filterLibraryItems(items: List<LibraryItem>, filter: LibraryFilter): List<LibraryItem> {
    return when (filter) {
        LibraryFilter.All -> items.sortedByDescending(::isInstalledLibraryItem)
        LibraryFilter.Favorites -> items.filter { it.favorite }
        LibraryFilter.Recent -> items.sortedByDescending { it.lastRunAt }
        LibraryFilter.Steam -> items.filter { SteamLibrary.appId(it.shortcutPath) != null }
    }
}

internal fun filterLibraryStores(items: List<LibraryItem>, mask: Int): List<LibraryItem> = items.filter {
    val bit = if (it.shortcutPath.startsWith("steam://")) 2 else if (it.shortcutPath.startsWith("gog://")) 4 else LudashiStore.fromPath(it.shortcutPath)?.bit ?: 1
    mask and bit != 0
}

internal fun isInstalledLibraryItem(item: LibraryItem): Boolean {
    val remote = item.shortcutPath.startsWith("steam://") || item.shortcutPath.startsWith("gog://") || LudashiStore.fromPath(item.shortcutPath) != null
    return !remote || item.containerName.endsWith("· Installed")
}

/** Library actions for Android entries (android://package): they open the app itself, never Wine. */
private class AndroidLibraryCallbacks(context: Context, private val pendingRemoval: MutableState<String?>) {
    private val context = context.applicationContext
    private val games = com.winlator.cmod.androidgames.AndroidGames

    fun handles(path: String) = games.isAndroidPath(path)

    fun run(path: String) {
        val pkg = games.packageOf(path)
        val name = games.entries.value?.firstOrNull { it.packageName == pkg }?.label ?: pkg
        Thread {
            val message = when (games.launch(context, pkg)) {
                com.winlator.cmod.androidgames.AndroidGames.LaunchResult.STARTED -> null
                com.winlator.cmod.androidgames.AndroidGames.LaunchResult.NOT_INSTALLED -> uiStr(R.string.android_games_not_installed, name)
                com.winlator.cmod.androidgames.AndroidGames.LaunchResult.FAILED -> uiStr(R.string.android_games_launch_failed, name)
            }
            if (message != null) Handler(Looper.getMainLooper()).post {
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    fun action(path: String, action: String) {
        val pkg = games.packageOf(path)
        when (action) {
            LibraryComposeHost.ACTION_FAVORITE -> Thread { games.toggleFavorite(context, pkg) }.start()
            LibraryComposeHost.ACTION_REMOVE -> pendingRemoval.value = path
            LibraryComposeHost.ACTION_SETTINGS -> games.openAppInfo(context, pkg)
            else -> android.widget.Toast.makeText(context, uiStr(R.string.android_games_unsupported), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

/** Opens the home-style chooser; the library headers use it for their style button. */
internal val LocalHomeStylePicker = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

@Composable
private fun HomeStylePickerDialog(current: HomeStyle, onDismiss: () -> Unit, onPick: (HomeStyle) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(uiStr(R.string.home_style_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(uiStr(R.string.home_style_help), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                for (style in HomeStyle.entries) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(style) }.padding(vertical = 6.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.RadioButton(selected = style == current, onClick = { onPick(style) })
                        Text(homeStyleLabel(style))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(uiStr(R.string.cancel)) } }
    )
}
