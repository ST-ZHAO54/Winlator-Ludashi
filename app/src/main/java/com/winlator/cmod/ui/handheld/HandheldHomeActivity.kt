package com.winlator.cmod.ui.handheld

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.hardware.input.InputManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.preference.PreferenceManager
import com.winlator.cmod.MainActivity
import com.winlator.cmod.R
import com.winlator.cmod.XServerDisplayActivity
import com.winlator.cmod.XrActivity
import com.winlator.cmod.container.ContainerManager
import com.winlator.cmod.container.Shortcut
import com.winlator.cmod.container.ShortcutPresetManager
import com.winlator.cmod.core.FileUtils
import com.winlator.cmod.inputcontrols.ExternalController
import com.winlator.cmod.stores.StoreInstalls
import com.winlator.cmod.ui.library.GameStatsLoader
import com.winlator.cmod.ui.toast.ForegroundActivityTracker
import com.winlator.cmod.ui.UiStrings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Glassmorphic, controller-first handheld launcher shell.
 * Reuses all existing Winlator-Ludashi containers, shortcuts, artwork, saves, and launch intents.
 */
class HandheldHomeActivity : AppCompatActivity() {

    companion object {
        const val PREF_HANDHELD_MODE_DEFAULT = "handheld_mode_default"
        private const val STICK_DEADZONE = 0.55f
        private const val STICK_REPEAT_MS = 230L
        private const val STATUS_REFRESH_MS = 10_000L
        private val LOADER = Executors.newSingleThreadExecutor()
    }

    private lateinit var prefs: SharedPreferences
    private val mainHandler = Handler(Looper.getMainLooper())

    private val loadingState = mutableStateOf(true)
    private val allGamesState = mutableStateOf<List<HandheldGameEntry>>(emptyList())
    private val filterState = mutableStateOf(HandheldFilter.ALL)
    private val selectedIndexState = mutableIntStateOf(0)
    private val overlayState = mutableStateOf(HandheldOverlay.NONE)
    private val statusState = mutableStateOf(HandheldStatus())
    private val defaultLaunchState = mutableStateOf(true)

    private val shortcutsByPath = HashMap<String, Shortcut>()
    private var lastStickMoveMs = 0L
    private var lastStickDir = 0
    private var inputManager: InputManager? = null
    private var deviceListener: InputManager.InputDeviceListener? = null
    private val statusRunnable = object : Runnable {
        override fun run() {
            refreshStatus()
            mainHandler.postDelayed(this, STATUS_REFRESH_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferenceManager.getDefaultSharedPreferences(this)
        defaultLaunchState.value = prefs.getBoolean(PREF_HANDHELD_MODE_DEFAULT, true)

        UiStrings.install(this)
        ForegroundActivityTracker.install(application)
        applyEdgeToEdgeFullscreen()

        inputManager = getSystemService(Context.INPUT_SERVICE) as? InputManager
        registerDeviceListener()

        val actions = HandheldActions(
            onSelectFilter = { setFilter(it) },
            onSelectIndex = { idx -> selectedIndexState.intValue = idx },
            onLaunch = { entry -> launchGame(entry) },
            onToggleFavorite = { entry -> toggleFavorite(entry) },
            onOpenOverlay = { overlay -> overlayState.value = overlay },
            onDismissOverlay = { overlayState.value = HandheldOverlay.NONE },
            onRestoreSnapshot = { entry -> restoreLastGoodConfig(entry) },
            onOpenClassicLibrary = { openClassic(R.id.main_menu_shortcuts) },
            onOpenContainers = { openClassic(R.id.main_menu_containers) },
            onOpenControls = { openClassic(R.id.main_menu_input_controls) },
            onOpenSteam = { openClassic(R.id.main_menu_steam) },
            onOpenSettings = { openClassic(R.id.main_menu_settings) },
            onDefaultLaunchChanged = { enabled ->
                defaultLaunchState.value = enabled
                prefs.edit().putBoolean(PREF_HANDHELD_MODE_DEFAULT, enabled).apply()
            }
        )

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val all = allGamesState.value
                val filter = filterState.value
                val filtered = filterGames(all, filter)
                HandheldHomeScreen(
                    loading = loadingState.value,
                    allGames = all,
                    filteredGames = filtered,
                    filter = filter,
                    selectedIndex = selectedIndexState.intValue,
                    overlay = overlayState.value,
                    status = statusState.value,
                    defaultLaunchHandheld = defaultLaunchState.value,
                    actions = actions
                )
            }
        }

        refreshStatus()
        loadGames()
    }

    override fun onResume() {
        super.onResume()
        applyEdgeToEdgeFullscreen()
        defaultLaunchState.value = prefs.getBoolean(PREF_HANDHELD_MODE_DEFAULT, true)
        refreshStatus()
        loadGames()
        mainHandler.removeCallbacks(statusRunnable)
        mainHandler.postDelayed(statusRunnable, STATUS_REFRESH_MS)
    }

    override fun onPause() {
        mainHandler.removeCallbacks(statusRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(statusRunnable)
        deviceListener?.let { inputManager?.unregisterInputDeviceListener(it) }
        deviceListener = null
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyEdgeToEdgeFullscreen()
    }

    private fun applyEdgeToEdgeFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun registerDeviceListener() {
        val im = inputManager ?: return
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refreshStatus()
            override fun onInputDeviceRemoved(deviceId: Int) = refreshStatus()
            override fun onInputDeviceChanged(deviceId: Int) = refreshStatus()
        }
        deviceListener = listener
        im.registerInputDeviceListener(listener, mainHandler)
    }

    private fun refreshStatus() {
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        var battPct = -1
        var charging = false
        runCatching {
            val batt = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batt != null) {
                val level = batt.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = batt.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (level >= 0) battPct = (level * 100f / scale).toInt().coerceIn(0, 100)
                val status = batt.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        var padCount = 0
        runCatching {
            val seenDescriptors = HashSet<String>()
            for (id in InputDevice.getDeviceIds()) {
                val dev = InputDevice.getDevice(id) ?: continue
                if (!ExternalController.isGameController(dev)) continue
                val desc = dev.descriptor ?: id.toString()
                if (seenDescriptors.add(desc)) padCount++
            }
        }
        statusState.value = HandheldStatus(
            clockText = clock,
            batteryPercent = battPct,
            batteryCharging = charging,
            connectedPads = padCount
        )
    }

    private fun loadGames() {
        val appContext = applicationContext
        LOADER.execute {
            val rawShortcuts = runCatching { ContainerManager(appContext).loadShortcuts() }
                .getOrDefault(ArrayList())
            rawShortcuts.removeIf { it == null || it.file == null || it.file.name.isEmpty() }
            rawShortcuts.removeIf { !StoreInstalls.isPublishedShortcut(appContext, it) }

            val defaultIcon = BitmapFactory.decodeResource(appContext.resources, R.drawable.icon_wine)
            val root = File(Environment.getExternalStorageDirectory(), "Winlator")
            val iconsDir = File(root, "icons")
            val coversDir = File(root, "covers")
            val bannersDir = File(root, "banners")

            val map = HashMap<String, Shortcut>()
            val entries = rawShortcuts.map { s ->
                map[s.file.path] = s
                val baseName = FileUtils.getBasename(s.file.path)
                val userIcon = File(iconsDir, "$baseName.user.png")
                val autoIcon = File(iconsDir, "$baseName.png")
                val cover = File(coversDir, "$baseName.png")
                val banner = File(bannersDir, "$baseName.png")
                val stats = runCatching { GameStatsLoader.load(appContext, s) }.getOrNull()
                val renderer = when {
                    s.useDisplayX -> "DisplayX"
                    s.rendererNative -> "EGL"
                    else -> "Vulkan"
                }
                HandheldGameEntry(
                    shortcutPath = s.file.path,
                    name = s.name ?: baseName,
                    containerName = s.container?.name ?: "",
                    containerId = s.container?.id ?: 0,
                    coverPath = cover.path.takeIf { cover.isFile },
                    bannerPath = banner.path.takeIf { banner.isFile },
                    iconPath = when {
                        userIcon.isFile -> userIcon.path
                        autoIcon.isFile -> autoIcon.path
                        else -> null
                    },
                    fallbackIcon = s.icon ?: defaultIcon,
                    favorite = "1" == s.getExtra("favorite", "0"),
                    lastRunAt = stats?.lastPlayedMillis ?: 0L,
                    playtimeMillis = stats?.playtimeMillis ?: 0L,
                    rendererLabel = renderer,
                    wineVersion = s.container?.wineVersion ?: "",
                    hasLastGoodSnapshot = ShortcutPresetManager.hasLastGoodSnapshot(s)
                )
            }.sortedWith(compareByDescending<HandheldGameEntry> { it.lastRunAt }.thenBy { it.name.lowercase(Locale.ROOT) })

            mainHandler.post {
                shortcutsByPath.clear()
                shortcutsByPath.putAll(map)
                allGamesState.value = entries
                val filtered = filterGames(entries, filterState.value)
                if (selectedIndexState.intValue >= filtered.size) {
                    selectedIndexState.intValue = (filtered.size - 1).coerceAtLeast(0)
                }
                loadingState.value = false
            }
        }
    }

    private fun filterGames(all: List<HandheldGameEntry>, filter: HandheldFilter): List<HandheldGameEntry> =
        when (filter) {
            HandheldFilter.ALL -> all
            HandheldFilter.RECENT -> all.filter { it.lastRunAt > 0L }.sortedByDescending { it.lastRunAt }
            HandheldFilter.FAVORITES -> all.filter { it.favorite }
        }

    private fun setFilter(next: HandheldFilter) {
        if (filterState.value == next) return
        filterState.value = next
        selectedIndexState.intValue = 0
    }

    private fun moveSelection(delta: Int) {
        val list = filterGames(allGamesState.value, filterState.value)
        if (list.isEmpty()) return
        val next = (selectedIndexState.intValue + delta).coerceIn(0, list.lastIndex)
        selectedIndexState.intValue = next
    }

    private fun cycleFilter(delta: Int) {
        val values = HandheldFilter.values()
        val next = (filterState.value.ordinal + delta + values.size) % values.size
        setFilter(values[next])
    }

    private fun selectedGame(): HandheldGameEntry? {
        val list = filterGames(allGamesState.value, filterState.value)
        if (list.isEmpty()) return null
        return list.getOrNull(selectedIndexState.intValue.coerceIn(0, list.lastIndex))
    }

    private fun launchGame(entry: HandheldGameEntry) {
        val shortcut = shortcutsByPath[entry.shortcutPath] ?: return
        val container = shortcut.container ?: return
        shortcut.putExtra("lastRunAt", System.currentTimeMillis().toString())
        shortcut.saveData()
        if (!XrActivity.isEnabled(this)) {
            val intent = Intent(this, XServerDisplayActivity::class.java).apply {
                putExtra("container_id", container.id)
                putExtra("shortcut_path", shortcut.file.path)
                putExtra("shortcut_name", shortcut.name)
                putExtra("disableXinput", shortcut.getExtra("disableXinput", "0"))
                putExtra("native_rendering", shortcut.rendererNative)
            }
            startActivity(intent)
        } else {
            XrActivity.openIntent(this, container.id, shortcut.file.path)
        }
    }

    private fun toggleFavorite(entry: HandheldGameEntry) {
        val shortcut = shortcutsByPath[entry.shortcutPath] ?: return
        val nextFav = !entry.favorite
        shortcut.putExtra("favorite", if (nextFav) "1" else "0")
        shortcut.saveData()
        allGamesState.value = allGamesState.value.map {
            if (it.shortcutPath == entry.shortcutPath) it.copy(favorite = nextFav) else it
        }
        val filtered = filterGames(allGamesState.value, filterState.value)
        if (selectedIndexState.intValue >= filtered.size) {
            selectedIndexState.intValue = (filtered.size - 1).coerceAtLeast(0)
        }
    }

    private fun restoreLastGoodConfig(entry: HandheldGameEntry) {
        val shortcut = shortcutsByPath[entry.shortcutPath] ?: return
        val snap = ShortcutPresetManager.getLastGoodSnapshot(shortcut)
        if (snap.isNotEmpty()) {
            ShortcutPresetManager.apply(shortcut, snap, ShortcutPresetManager.allGroups())
            Toast.makeText(this, getString(R.string.handheld_snapshot_restored), Toast.LENGTH_SHORT).show()
        }
        overlayState.value = HandheldOverlay.NONE
        loadGames()
    }

    private fun openClassic(menuItemId: Int) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("force_classic_ui", true)
            putExtra("selected_menu_item_id", menuItemId)
        }
        startActivity(intent)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val currentOverlay = overlayState.value
            val isRepeat = event.repeatCount > 0
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (currentOverlay == HandheldOverlay.NONE) {
                        moveSelection(-1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (currentOverlay == HandheldOverlay.NONE) {
                        moveSelection(1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE) {
                        cycleFilter(-1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE) {
                        cycleFilter(1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE) {
                        selectedGame()?.let(::launchGame)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_X -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE) {
                        selectedGame()?.let(::toggleFavorite)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_Y -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE && selectedGame() != null) {
                        overlayState.value = HandheldOverlay.GAME_ACTIONS
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> {
                    if (!isRepeat) {
                        overlayState.value = if (currentOverlay == HandheldOverlay.SYSTEM_MENU) {
                            HandheldOverlay.NONE
                        } else {
                            HandheldOverlay.SYSTEM_MENU
                        }
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                    if (!isRepeat) {
                        if (currentOverlay != HandheldOverlay.NONE) {
                            overlayState.value = HandheldOverlay.NONE
                        }
                        // Stay on the handheld home screen instead of exiting abruptly on B press.
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val src = event.source
        val isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (isJoystick && overlayState.value == HandheldOverlay.NONE) {
            val axisX = event.getAxisValue(MotionEvent.AXIS_X)
            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val combined = if (abs(hatX) > abs(axisX)) hatX else axisX
            val dir = when {
                combined > STICK_DEADZONE -> 1
                combined < -STICK_DEADZONE -> -1
                else -> 0
            }
            if (dir == 0) {
                lastStickDir = 0
                return super.dispatchGenericMotionEvent(event)
            }
            val now = SystemClock.uptimeMillis()
            if (dir != lastStickDir || now - lastStickMoveMs >= STICK_REPEAT_MS) {
                lastStickDir = dir
                lastStickMoveMs = now
                moveSelection(dir)
            }
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}
