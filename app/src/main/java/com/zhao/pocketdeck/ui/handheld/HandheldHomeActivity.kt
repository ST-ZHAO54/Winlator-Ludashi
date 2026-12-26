package com.zhao.pocketdeck.ui.handheld

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.BatteryState
import android.hardware.input.InputManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.preference.PreferenceManager
import com.zhao.pocketdeck.ControlsEditorActivity
import com.zhao.pocketdeck.ExternalControllerBindingsActivity
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.XServerDisplayActivity
import com.zhao.pocketdeck.XrActivity
import com.zhao.pocketdeck.box64.Box64Preset
import com.zhao.pocketdeck.container.Container
import com.zhao.pocketdeck.container.ContainerManager
import com.zhao.pocketdeck.container.Shortcut
import com.zhao.pocketdeck.container.ShortcutPresetManager
import com.zhao.pocketdeck.contents.AdrenotoolsManager
import com.zhao.pocketdeck.contents.ContentsManager
import com.zhao.pocketdeck.core.DefaultVersion
import com.zhao.pocketdeck.core.FileUtils
import com.zhao.pocketdeck.core.GameSaveManager
import com.zhao.pocketdeck.core.OpenGLDriverDefaults
import com.zhao.pocketdeck.core.StringUtils
import com.zhao.pocketdeck.core.WineInfo
import com.zhao.pocketdeck.fexcore.FEXCorePreset
import com.zhao.pocketdeck.inputcontrols.ExternalController
import com.zhao.pocketdeck.inputcontrols.InputControlsManager
import com.zhao.pocketdeck.steam.SteamActivity
import com.zhao.pocketdeck.stores.StoreInstalls
import com.zhao.pocketdeck.ui.UiStrings
import com.zhao.pocketdeck.ui.library.GameStatsLoader
import com.zhao.pocketdeck.ui.library.HomeShortcuts
import com.zhao.pocketdeck.ui.library.LibraryImageCache
import com.zhao.pocketdeck.ui.settings.ContainersSettingsActivity
import com.zhao.pocketdeck.ui.settings.GpuTestsActivity
import com.zhao.pocketdeck.ui.settings.WinlatorLabsActivity
import com.zhao.pocketdeck.ui.shortcut.ShortcutSettingsComposeDialog
import com.zhao.pocketdeck.ui.toast.ForegroundActivityTracker
import com.zhao.pocketdeck.xenvironment.ImageFs
import com.zhao.pocketdeck.xenvironment.ImageFsInstaller
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Unified single-shell glassmorphic handheld OS host.
 * Hosts Library, Containers, Controls, Settings, and the tabbed Game Detail Sheet
 * (Overview / Performance / Saves) under one shared blurred-cover backdrop.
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

    private val activePageState = mutableStateOf(HandheldPage.LIBRARY)
    private val loadingState = mutableStateOf(true)
    private val allGamesState = mutableStateOf<List<HandheldGameEntry>>(emptyList())
    private val containersState = mutableStateOf<List<HandheldContainerEntry>>(emptyList())
    private val editingContainerState = mutableStateOf<HandheldContainerEntry?>(null)
    private val creatingContainerState = mutableStateOf(false)
    private val pendingExePathState = mutableStateOf("")
    private var pendingCoverTarget: HandheldGameEntry? = null
    private val runtimeNeedsInstallState = mutableStateOf(false)
    private val runtimeInstallingState = mutableStateOf(false)
    private val runtimeProgressState = mutableIntStateOf(0)
    private val runtimeErrorState = mutableStateOf<String?>(null)
    private val padsState = mutableStateOf<List<HandheldPadEntry>>(emptyList())
    private val profilesState = mutableStateOf<List<HandheldProfileEntry>>(emptyList())
    private val controlsConfigState = mutableStateOf(HandheldControlsConfig())
    private val visualConfigState = mutableStateOf(HandheldVisualConfig())
    private val globalAutoBackupState = mutableStateOf(false)
    private val autoSyncCoversState = mutableStateOf(true)
    private val coverSyncLabelState = mutableStateOf<String?>(null)
    @Volatile private var coverSyncRunning = false
    private val autoSyncedPaths = HashSet<String>()
    private val coverSyncExecutor = Executors.newSingleThreadExecutor()
    private val storageInfoState = mutableStateOf(HandheldStorageInfo())
    private val wineVersionLabelState = mutableStateOf("")
    private val installedDriversState = mutableStateOf<List<HandheldDriverInfo>>(emptyList())
    private val filterState = mutableStateOf(HandheldFilter.ALL)
    private val selectedIndexState = mutableIntStateOf(0)
    private val overlayState = mutableStateOf(HandheldOverlay.NONE)
    private val statusState = mutableStateOf(HandheldStatus())
    private val defaultLaunchState = mutableStateOf(true)

    private val pickExeLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val winePath = uriToWinePath(uri)
            if (winePath.isNotEmpty()) {
                pendingExePathState.value = winePath
            } else {
                Toast.makeText(this, "无法解析该文件路径，请手动输入 D:/... 格式", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val pickCoverLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val target = pendingCoverTarget
        pendingCoverTarget = null
        if (uri != null && target != null) {
            saveCustomCover(target, uri)
        }
    }

    private val shortcutsByPath = HashMap<String, Shortcut>()
    private val containersById = HashMap<Int, Container>()
    private var lastStickMoveMs = 0L
    private var lastStickDir = 0
    private var inputManager: InputManager? = null
    private var deviceListener: InputManager.InputDeviceListener? = null

    private val statusRunnable = object : Runnable {
        override fun run() {
            refreshStatusAndPads()
            mainHandler.postDelayed(this, STATUS_REFRESH_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferenceManager.getDefaultSharedPreferences(this)
        loadPrefs()

        UiStrings.install(this)
        ForegroundActivityTracker.install(application)
        applyEdgeToEdgeFullscreen()

        inputManager = getSystemService(Context.INPUT_SERVICE) as? InputManager
        registerDeviceListener()

        val actions = HandheldActions(
            onSelectPage = { page ->
                activePageState.value = page
                if (page == HandheldPage.CONTAINERS) loadContainers()
                if (page == HandheldPage.CONTROLS) {
                    refreshStatusAndPads()
                    loadProfiles()
                }
                if (page == HandheldPage.SETTINGS) loadStorageAndDrivers()
            },
            onSelectFilter = { setFilter(it) },
            onSelectIndex = { idx -> selectedIndexState.intValue = idx },
            onLaunch = { entry -> launchGame(entry) },
            onToggleFavorite = { entry -> toggleFavorite(entry) },
            onOpenOverlay = { overlay ->
                if (overlay == HandheldOverlay.ADD_GAME) {
                    pendingExePathState.value = ""
                    loadContainers()
                }
                overlayState.value = overlay
            },
            onDismissOverlay = { overlayState.value = HandheldOverlay.NONE },
            onRestoreSnapshot = { entry -> restoreLastGoodConfig(entry) },
            onOpenFullSettings = { entry ->
                shortcutsByPath[entry.shortcutPath]?.let { shortcut ->
                    ShortcutSettingsComposeDialog.showFromActivity(this, shortcut) {
                        loadGames()
                    }
                }
            },
            onGameSettingsChanged = { loadGames() },
            onAddGame = { req -> addGameShortcut(req) },
            onPickExeFile = { runCatching { pickExeLauncher.launch(arrayOf("*/*")) } },
            onChangeCover = { entry ->
                pendingCoverTarget = entry
                runCatching { pickCoverLauncher.launch("image/*") }
            },
            onAutoFetchCover = { entry -> syncSingleCover(entry, force = true) },
            onSyncAllCovers = { syncAllMissingCovers(manual = true) },
            onRenameGame = { entry, newName -> renameGameShortcut(entry, newName) },
            onPinToHome = { entry ->
                val shortcut = shortcutsByPath[entry.shortcutPath]
                if (shortcut != null) {
                    val result = HomeShortcuts.pin(this, shortcut)
                    val msg = when (result) {
                        HomeShortcuts.PinResult.Requested -> "已请求将「${entry.name}」发送到桌面"
                        HomeShortcuts.PinResult.Restored -> "已恢复「${entry.name}」桌面快捷方式"
                        HomeShortcuts.PinResult.Unsupported -> "当前桌面不支持创建快捷方式"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
            },
            onDeleteGame = { entry -> deleteGameShortcut(entry) },
            onLaunchContainerDesktop = { entry -> launchContainerDesktop(entry) },
            onCreateContainer = { req -> createContainer(req) },
            onEditContainer = { entry ->
                editingContainerState.value = entry
                overlayState.value = HandheldOverlay.EDIT_CONTAINER
            },
            onUpdateContainer = { id, req -> updateContainer(id, req) },
            onDuplicateContainer = { entry -> duplicateContainer(entry) },
            onDeleteContainer = { entry -> deleteContainer(entry) },
            onStartRuntimeInstall = { startRuntimeInstall() },
            onTestRumble = { pad -> testPadRumble(pad) },
            onControlsConfigChanged = { cfg -> saveControlsConfig(cfg) },
            onCreateProfile = { name -> createProfile(name) },
            onEditProfileTouch = { profile -> openProfileTouchEditor(profile) },
            onEditProfileBindings = { profile -> openProfileBindings(profile) },
            onVisualConfigChanged = { cfg -> saveVisualConfig(cfg) },
            onDefaultLaunchChanged = { enabled ->
                defaultLaunchState.value = enabled
                prefs.edit().putBoolean(PREF_HANDHELD_MODE_DEFAULT, enabled).apply()
            },
            onGlobalAutoBackupChanged = { enabled ->
                globalAutoBackupState.value = enabled
                prefs.edit().putBoolean(GameSaveManager.PREF_ALL_SHORTCUTS, enabled).apply()
            },
            onAutoSyncCoversChanged = { enabled ->
                autoSyncCoversState.value = enabled
                HandheldCoverSync.setAutoSyncEnabled(this, enabled)
                if (enabled) syncAllMissingCovers(manual = false)
            },
            onOpenSteam = { startActivity(Intent(this, SteamActivity::class.java)) },
            onOpenContainersSettings = { startActivity(Intent(this, ContainersSettingsActivity::class.java)) },
            onOpenLabs = { startActivity(Intent(this, WinlatorLabsActivity::class.java)) },
            onOpenGpuTests = { startActivity(Intent(this, GpuTestsActivity::class.java)) },
            onOpenFileManager = { startActivity(Intent(this, PocketDeckFileManagerActivity::class.java)) },
            onOpenClassicLibrary = { activePageState.value = HandheldPage.LIBRARY },
            onOpenClassicContainers = { activePageState.value = HandheldPage.CONTAINERS },
            onOpenClassicControls = { activePageState.value = HandheldPage.CONTROLS },
            onOpenClassicSettings = { startActivity(Intent(this, PocketDeckSettingsActivity::class.java)) }
        )

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val all = allGamesState.value
                val filter = filterState.value
                val filtered = filterGames(all, filter)
                val safeIdx = selectedIndexState.intValue.coerceIn(0, (filtered.size - 1).coerceAtLeast(0))
                val selectedShortcut = filtered.getOrNull(safeIdx)?.let { shortcutsByPath[it.shortcutPath] }
                HandheldHomeScreen(
                    loading = loadingState.value,
                    activePage = activePageState.value,
                    allGames = all,
                    filteredGames = filtered,
                    filter = filter,
                    selectedIndex = safeIdx,
                    selectedShortcut = selectedShortcut,
                    containers = containersState.value,
                    editingContainer = editingContainerState.value,
                    creatingContainer = creatingContainerState.value,
                    pendingExePath = pendingExePathState.value,
                    runtimeNeedsInstall = runtimeNeedsInstallState.value,
                    runtimeInstalling = runtimeInstallingState.value,
                    runtimeProgress = runtimeProgressState.intValue,
                    runtimeError = runtimeErrorState.value,
                    pads = padsState.value,
                    profiles = profilesState.value,
                    controlsConfig = controlsConfigState.value,
                    visualConfig = visualConfigState.value,
                    globalAutoBackup = globalAutoBackupState.value,
                    autoSyncCovers = autoSyncCoversState.value,
                    coverSyncLabel = coverSyncLabelState.value,
                    storageInfo = storageInfoState.value,
                    wineVersionLabel = wineVersionLabelState.value,
                    installedDrivers = installedDriversState.value,
                    overlay = overlayState.value,
                    status = statusState.value,
                    defaultLaunchHandheld = defaultLaunchState.value,
                    actions = actions
                )
            }
        }

        checkRuntimeReady()
        refreshStatusAndPads()
        loadGames()
        loadContainers()
        loadProfiles()
        loadStorageAndDrivers()
    }

    private fun loadPrefs() {
        defaultLaunchState.value = prefs.getBoolean(PREF_HANDHELD_MODE_DEFAULT, true)
        globalAutoBackupState.value = prefs.getBoolean(GameSaveManager.PREF_ALL_SHORTCUTS, false)
        autoSyncCoversState.value = HandheldCoverSync.isAutoSyncEnabled(this)
        visualConfigState.value = HandheldVisualConfig(
            accentPreset = prefs.getString(HandheldVisualConfig.PREF_ACCENT, HandheldVisualConfig.ACCENT_AUTO)
                ?: HandheldVisualConfig.ACCENT_AUTO,
            blurLevel = prefs.getInt(HandheldVisualConfig.PREF_BLUR_LEVEL, 1).coerceIn(0, 2),
            glassOpacity = prefs.getFloat(HandheldVisualConfig.PREF_GLASS_OPACITY, 0.56f).coerceIn(0.35f, 0.85f)
        )
    }

    private fun saveVisualConfig(cfg: HandheldVisualConfig) {
        val clamped = cfg.copy(
            blurLevel = cfg.blurLevel.coerceIn(0, 2),
            glassOpacity = cfg.glassOpacity.coerceIn(0.35f, 0.85f)
        )
        visualConfigState.value = clamped
        prefs.edit()
            .putString(HandheldVisualConfig.PREF_ACCENT, clamped.accentPreset)
            .putInt(HandheldVisualConfig.PREF_BLUR_LEVEL, clamped.blurLevel)
            .putFloat(HandheldVisualConfig.PREF_GLASS_OPACITY, clamped.glassOpacity)
            .apply()
    }

    private fun saveControlsConfig(cfg: HandheldControlsConfig) {
        controlsConfigState.value = cfg
        LOADER.execute {
            runCatching {
                val cm = ContainerManager(applicationContext)
                for (container in cm.containers) {
                    container.putExtra("alwaysOnVirtualGamepad", if (cfg.alwaysOnVirtual) "1" else "0")
                    container.putExtra("autoPauseOnPadDisconnect", if (cfg.autoPauseDisconnect) "1" else "0")
                    container.putExtra("controllerDisconnectDebounceMs", cfg.disconnectDebounceMs.toString())
                    container.saveData()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyEdgeToEdgeFullscreen()
        loadPrefs()
        refreshStatusAndPads()
        loadGames()
        loadContainers()
        loadProfiles()
        loadStorageAndDrivers()
        mainHandler.removeCallbacks(statusRunnable)
        mainHandler.postDelayed(statusRunnable, STATUS_REFRESH_MS)
    }

    override fun onPause() {
        mainHandler.removeCallbacks(statusRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(statusRunnable)
        coverSyncExecutor.shutdownNow()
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
            override fun onInputDeviceAdded(deviceId: Int) = refreshStatusAndPads()
            override fun onInputDeviceRemoved(deviceId: Int) = refreshStatusAndPads()
            override fun onInputDeviceChanged(deviceId: Int) = refreshStatusAndPads()
        }
        deviceListener = listener
        im.registerInputDeviceListener(listener, mainHandler)
    }

    private fun refreshStatusAndPads() {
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
        val padList = ArrayList<HandheldPadEntry>()
        val seenDescriptors = HashSet<String>()
        runCatching {
            for (id in InputDevice.getDeviceIds()) {
                val dev = InputDevice.getDevice(id) ?: continue
                if (!ExternalController.isGameController(dev)) continue
                val desc = dev.descriptor ?: id.toString()
                if (!seenDescriptors.add(desc)) continue
                var padBatt = -1
                var padCharging = false
                var hasVib = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        val bs = dev.batteryState
                        if (bs.isPresent) {
                            val cap = bs.capacity
                            if (!cap.isNaN() && cap >= 0f) {
                                padBatt = (cap * 100f).toInt().coerceIn(0, 100)
                            }
                            padCharging = bs.status == BatteryState.STATUS_CHARGING ||
                                bs.status == BatteryState.STATUS_FULL
                        }
                    }
                    runCatching {
                        hasVib = dev.vibrator.hasVibrator()
                    }
                }
                padList.add(
                    HandheldPadEntry(
                        deviceId = id,
                        name = dev.name ?: "Controller",
                        descriptor = desc,
                        batteryPercent = padBatt,
                        batteryCharging = padCharging,
                        hasVibrator = hasVib
                    )
                )
            }
        }
        padsState.value = padList
        statusState.value = HandheldStatus(
            clockText = clock,
            batteryPercent = battPct,
            batteryCharging = charging,
            connectedPads = padList.size
        )
    }

    private fun testPadRumble(pad: HandheldPadEntry) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            val dev = InputDevice.getDevice(pad.deviceId) ?: return
            val vib: Vibrator = dev.vibrator
            if (vib.hasVibrator()) {
                vib.vibrate(VibrationEffect.createOneShot(260L, 200))
            }
        }
    }

    private fun loadContainers() {
        val appContext = applicationContext
        LOADER.execute {
            val cm = ContainerManager(appContext)
            val list = cm.containers
            val map = HashMap<Int, Container>()
            val entries = list.map { c ->
                map[c.id] = c
                HandheldContainerEntry(
                    id = c.id,
                    name = c.name ?: "Container ${c.id}",
                    wineVersion = c.wineVersion ?: "",
                    screenSize = c.screenSize ?: "",
                    graphicsDriver = c.graphicsDriver ?: "",
                    dxWrapper = c.dxWrapper ?: "",
                    cpuList = c.getCPUList(true) ?: "",
                    emulator = c.emulator ?: "FEXCore",
                    audioDriver = c.audioDriver ?: "alsa-oboe",
                    wineSyncMode = c.getExtra("wineSyncMode", "auto") ?: "auto"
                )
            }
            val firstContainer = list.firstOrNull()
            val ctrlCfg = if (firstContainer != null) {
                HandheldControlsConfig(
                    alwaysOnVirtual = "1" == firstContainer.getExtra("alwaysOnVirtualGamepad", "0"),
                    autoPauseDisconnect = "1" == firstContainer.getExtra("autoPauseOnPadDisconnect", "0"),
                    disconnectDebounceMs = firstContainer.getExtra("controllerDisconnectDebounceMs", "400").toIntOrNull() ?: 400
                )
            } else controlsConfigState.value

            mainHandler.post {
                containersById.clear()
                containersById.putAll(map)
                containersState.value = entries
                controlsConfigState.value = ctrlCfg
            }
        }
    }

    private fun checkRuntimeReady() {
        val imageFs = ImageFs.find(this)
        runtimeNeedsInstallState.value = !imageFs.isValid || imageFs.version < ImageFsInstaller.LATEST_VERSION
    }

    private fun startRuntimeInstall() {
        if (runtimeInstallingState.value) return
        runtimeInstallingState.value = true
        runtimeErrorState.value = null
        runtimeProgressState.intValue = 0
        ImageFsInstaller.installFromAssetsSilently(this, object : ImageFsInstaller.InstallationProgressListener {
            override fun onProgress(progress: Int) {
                runtimeProgressState.intValue = progress
            }
            override fun onFinished(success: Boolean) {
                runtimeInstallingState.value = false
                if (success) {
                    runtimeNeedsInstallState.value = false
                    Toast.makeText(this@HandheldHomeActivity, "运行环境已就绪", Toast.LENGTH_SHORT).show()
                    loadContainers()
                    loadGames()
                } else {
                    runtimeErrorState.value = "初始化失败，请检查存储空间后重试"
                }
            }
        })
    }

    private fun createContainer(req: HandheldCreateContainerRequest) {
        if (creatingContainerState.value) return
        creatingContainerState.value = true
        try {
            val data = JSONObject().apply {
                put("name", req.name)
                put("screenSize", req.screenSize)
                put("envVars", Container.DEFAULT_ENV_VARS)
                put("graphicsDriver", req.graphicsDriver)
                put("graphicsDriverConfig", Container.DEFAULT_GRAPHICSDRIVERCONFIG)
                put("dxwrapper", req.dxWrapper)
                put("dxwrapperConfig", Container.DEFAULT_DXWRAPPERCONFIG)
                put("audioDriver", req.audioDriver)
                put("wincomponents", Container.DEFAULT_WINCOMPONENTS)
                put("drives", Container.DEFAULT_DRIVES)
                put("emulator", req.emulator)
                put("box64Version", DefaultVersion.BOX64)
                put("box64Preset", Box64Preset.COMPATIBILITY)
                put("fexcoreVersion", DefaultVersion.FEXCORE)
                put("fexcorePreset", FEXCorePreset.INTERMEDIATE)
                put("wineVersion", WineInfo.MAIN_WINE_VERSION.identifier())
            }
            OpenGLDriverDefaults.initialize(this, data)
            data.put("graphicsDriver", req.graphicsDriver)
            val contentsManager = ContentsManager(this)
            contentsManager.syncContents()
            ContainerManager(applicationContext).createContainerAsync(data, contentsManager) { created ->
                creatingContainerState.value = false
                if (created != null) {
                    created.putExtra("wineSyncMode", req.wineSyncMode)
                    created.saveData()
                    overlayState.value = HandheldOverlay.NONE
                    Toast.makeText(this, "已创建容器 ${req.name}", Toast.LENGTH_SHORT).show()
                    loadContainers()
                } else {
                    Toast.makeText(this, "创建容器失败", Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: Exception) {
            creatingContainerState.value = false
            Toast.makeText(this, "创建容器失败: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun updateContainer(containerId: Int, req: HandheldCreateContainerRequest) {
        val container = containersById[containerId] ?: return
        creatingContainerState.value = true
        LOADER.execute {
            try {
                container.setName(req.name)
                container.setScreenSize(req.screenSize)
                container.setEmulator(req.emulator)
                container.setGraphicsDriver(req.graphicsDriver)
                container.setDXWrapper(req.dxWrapper)
                container.setAudioDriver(req.audioDriver)
                container.putExtra("wineSyncMode", req.wineSyncMode)
                container.saveData()
                mainHandler.post {
                    creatingContainerState.value = false
                    editingContainerState.value = null
                    overlayState.value = HandheldOverlay.NONE
                    Toast.makeText(this, "已保存容器 ${req.name}", Toast.LENGTH_SHORT).show()
                    loadContainers()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    creatingContainerState.value = false
                    Toast.makeText(this, "保存失败: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun launchContainerDesktop(entry: HandheldContainerEntry) {
        if (!XrActivity.isEnabled(this)) {
            startActivity(Intent(this, XServerDisplayActivity::class.java).putExtra("container_id", entry.id))
        } else {
            XrActivity.openIntent(this, entry.id, null)
        }
    }

    private fun duplicateContainer(entry: HandheldContainerEntry) {
        val container = containersById[entry.id] ?: return
        ContainerManager(applicationContext).duplicateContainerAsync(container) {
            mainHandler.post {
                Toast.makeText(this, "已复制容器 ${entry.name}", Toast.LENGTH_SHORT).show()
                loadContainers()
            }
        }
    }

    private fun deleteContainer(entry: HandheldContainerEntry) {
        val container = containersById[entry.id] ?: return
        ContainerManager(applicationContext).removeContainerAsync(container) {
            mainHandler.post {
                loadContainers()
                loadGames()
            }
        }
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
                if (autoSyncCoversState.value && entries.any { it.coverPath == null || it.bannerPath == null }) {
                    syncAllMissingCovers(manual = false)
                }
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
        selectedIndexState.intValue = (selectedIndexState.intValue + delta).coerceIn(0, list.lastIndex)
    }

    private fun cyclePage(delta: Int) {
        val pages = HandheldPage.values()
        val next = pages[(activePageState.value.ordinal + delta + pages.size) % pages.size]
        activePageState.value = next
        if (next == HandheldPage.CONTAINERS) loadContainers()
        if (next == HandheldPage.CONTROLS) {
            refreshStatusAndPads()
            loadProfiles()
        }
        if (next == HandheldPage.SETTINGS) loadStorageAndDrivers()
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

    private fun uriToWinePath(uri: Uri): String {
        val docId = runCatching {
            android.provider.DocumentsContract.getDocumentId(uri)
        }.getOrNull() ?: return ""
        val parts = docId.split(":", limit = 2)
        if (parts.size != 2) return ""
        val vol = parts[0]
        val rel = parts[1].replace('\\', '/')
        if (vol.equals("primary", ignoreCase = true)) {
            val prefix = "Download/"
            return if (rel.startsWith(prefix, ignoreCase = true)) {
                "D:/" + rel.substring(prefix.length)
            } else {
                "Z:/storage/emulated/0/" + rel
            }
        }
        return if (rel.startsWith("/")) "Z:$rel" else ""
    }

    private fun addGameShortcut(req: HandheldAddGameRequest) {
        val container = containersById[req.containerId] ?: return
        LOADER.execute {
            try {
                val desktopDir = container.desktopDir
                if (!desktopDir.exists()) desktopDir.mkdirs()
                val safeBase = req.name
                    .replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), "_")
                    .trim()
                    .ifEmpty { "Game" }
                var file = File(desktopDir, "$safeBase.desktop")
                var idx = 2
                while (file.exists()) {
                    file = File(desktopDir, "${safeBase}_$idx.desktop")
                    idx++
                }
                val exeName = req.exePath.substringAfterLast('/').substringAfterLast('\\')
                val escapedPath = StringUtils.escapeDOSPath(req.exePath)
                val useDisplayX = if (req.renderer == "displayx") "1" else "0"
                val rendererNative = if (req.renderer == "egl") "1" else "0"
                val content = buildString {
                    append("[Desktop Entry]\n")
                    append("Name=").append(req.name).append('\n')
                    append("Exec=env wine ").append(escapedPath).append('\n')
                    append("Type=Application\n")
                    append("StartupWMClass=").append(exeName).append('\n')
                    append("\n[Extra Data]\n")
                    append("rendererNative=").append(rendererNative).append('\n')
                    append("useDisplayX=").append(useDisplayX).append('\n')
                }
                file.writeText(content)
                mainHandler.post {
                    overlayState.value = HandheldOverlay.NONE
                    pendingExePathState.value = ""
                    Toast.makeText(this, "已添加 ${req.name}", Toast.LENGTH_SHORT).show()
                    loadGames()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(this, "添加失败: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun saveCustomCover(entry: HandheldGameEntry, uri: Uri) {
        val appContext = applicationContext
        LOADER.execute {
            try {
                val input = appContext.contentResolver.openInputStream(uri) ?: return@execute
                val bmp = input.use { BitmapFactory.decodeStream(it) } ?: return@execute
                val coversDir = File(Environment.getExternalStorageDirectory(), "Winlator/covers")
                if (!coversDir.exists()) coversDir.mkdirs()
                val baseName = FileUtils.getBasename(entry.shortcutPath)
                val outFile = File(coversDir, "$baseName.png")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 92, fos)
                }
                val staleBanner = File(Environment.getExternalStorageDirectory(), "Winlator/banners/$baseName.png")
                if (staleBanner.isFile) staleBanner.delete()
                LibraryImageCache.notifyArtworkChanged()
                mainHandler.post {
                    Toast.makeText(this, "已更新封面", Toast.LENGTH_SHORT).show()
                    loadGames()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(this, "更换封面失败: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun syncSingleCover(entry: HandheldGameEntry, force: Boolean) {
        if (coverSyncRunning) {
            Toast.makeText(this, "正在同步封面，请稍候", Toast.LENGTH_SHORT).show()
            return
        }
        coverSyncRunning = true
        coverSyncLabelState.value = "抓取中…"
        val appContext = applicationContext
        coverSyncExecutor.execute {
            val result = HandheldCoverSync.syncGame(appContext, entry.shortcutPath, entry.name, force = force)
            mainHandler.post {
                coverSyncRunning = false
                coverSyncLabelState.value = null
                if (result.anyUpdated) {
                    Toast.makeText(this, "已从 ${result.source} 同步「${entry.name}」封面", Toast.LENGTH_SHORT).show()
                    loadGames()
                } else {
                    Toast.makeText(this, "未找到匹配封面，可尝试先重命名为英文名", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun syncAllMissingCovers(manual: Boolean) {
        if (coverSyncRunning) {
            if (manual) Toast.makeText(this, "正在同步封面，请稍候", Toast.LENGTH_SHORT).show()
            return
        }
        val candidates = allGamesState.value.filter { game ->
            val missing = game.coverPath == null || game.bannerPath == null
            if (manual) missing else (missing && game.shortcutPath !in autoSyncedPaths)
        }
        if (candidates.isEmpty()) {
            if (manual) Toast.makeText(this, "所有游戏均已有封面", Toast.LENGTH_SHORT).show()
            return
        }
        coverSyncRunning = true
        val appContext = applicationContext
        coverSyncExecutor.execute {
            var updatedCount = 0
            try {
                candidates.forEachIndexed { idx, game ->
                    autoSyncedPaths.add(game.shortcutPath)
                    mainHandler.post {
                        coverSyncLabelState.value = "同步 ${idx + 1}/${candidates.size}"
                    }
                    val res = HandheldCoverSync.syncGame(appContext, game.shortcutPath, game.name, force = false)
                    if (res.anyUpdated) updatedCount++
                }
            } finally {
                mainHandler.post {
                    coverSyncRunning = false
                    coverSyncLabelState.value = null
                    if (updatedCount > 0) {
                        Toast.makeText(this, "已自动同步 $updatedCount 款游戏封面", Toast.LENGTH_SHORT).show()
                        loadGames()
                    } else if (manual) {
                        Toast.makeText(this, "未找到新的匹配封面", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun renameGameShortcut(entry: HandheldGameEntry, newName: String) {
        LOADER.execute {
            try {
                val file = File(entry.shortcutPath)
                if (!file.isFile) return@execute
                val lines = file.readLines()
                var section = ""
                var updatedName = false
                val out = lines.map { line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                        section = trimmed.substring(1, trimmed.length - 1)
                        line
                    } else if (section == "Desktop Entry" && trimmed.startsWith("Name=")) {
                        updatedName = true
                        "Name=$newName"
                    } else if (section == "Extra Data" && trimmed.startsWith("storeDisplayName=")) {
                        "storeDisplayName=$newName"
                    } else {
                        line
                    }
                }.toMutableList()
                if (!updatedName) {
                    val idx = out.indexOfFirst { it.trim() == "[Desktop Entry]" }
                    if (idx >= 0) out.add(idx + 1, "Name=$newName")
                }
                file.writeText(out.joinToString("\n") + "\n")
                mainHandler.post {
                    overlayState.value = HandheldOverlay.GAME_ACTIONS
                    Toast.makeText(this, "已重命名为 $newName", Toast.LENGTH_SHORT).show()
                    loadGames()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(this, "重命名失败: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun deleteGameShortcut(entry: HandheldGameEntry) {
        LOADER.execute {
            val file = File(entry.shortcutPath)
            val deleted = file.isFile && file.delete()
            mainHandler.post {
                overlayState.value = HandheldOverlay.NONE
                if (deleted) {
                    Toast.makeText(this, "已删除快捷方式", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "删除快捷方式失败", Toast.LENGTH_SHORT).show()
                }
                loadGames()
            }
        }
    }

    private fun loadProfiles() {
        val appContext = applicationContext
        LOADER.execute {
            val list = runCatching {
                InputControlsManager(appContext).getProfiles(true).map { p ->
                    HandheldProfileEntry(
                        id = p.id,
                        name = p.name ?: "Profile ${p.id}",
                        elementCount = runCatching { p.elements.size }.getOrDefault(0)
                    )
                }
            }.getOrDefault(emptyList())
            mainHandler.post { profilesState.value = list }
        }
    }

    private fun createProfile(name: String) {
        val appContext = applicationContext
        LOADER.execute {
            val created = runCatching { InputControlsManager(appContext).createProfile(name) }.getOrNull()
            mainHandler.post {
                overlayState.value = HandheldOverlay.NONE
                if (created != null) {
                    Toast.makeText(this, "已创建方案 $name", Toast.LENGTH_SHORT).show()
                    loadProfiles()
                } else {
                    Toast.makeText(this, "创建方案失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun openProfileTouchEditor(profile: HandheldProfileEntry) {
        startActivity(
            Intent(this, ControlsEditorActivity::class.java)
                .putExtra("profile_id", profile.id)
        )
    }

    private fun openProfileBindings(profile: HandheldProfileEntry) {
        val pad = padsState.value.firstOrNull()
        val intent = Intent(this, ExternalControllerBindingsActivity::class.java)
            .putExtra("profile_id", profile.id)
        if (pad != null) {
            intent.putExtra("controller_id", pad.descriptor)
        }
        startActivity(intent)
    }

    private fun loadStorageAndDrivers() {
        val appContext = applicationContext
        LOADER.execute {
            val storage = runCatching {
                val stat = StatFs(Environment.getExternalStorageDirectory().path)
                val total = stat.totalBytes
                val free = stat.availableBytes
                HandheldStorageInfo(usedBytes = (total - free).coerceAtLeast(0L), totalBytes = total, freeBytes = free)
            }.getOrDefault(HandheldStorageInfo())

            val drivers = runCatching {
                val mgr = AdrenotoolsManager(appContext)
                mgr.enumarateInstalledDrivers().map { id ->
                    HandheldDriverInfo(
                        id = id,
                        name = mgr.getDriverName(id) ?: id,
                        version = mgr.getDriverVersion(id) ?: ""
                    )
                }
            }.getOrDefault(emptyList())

            val wineLabel = runCatching { WineInfo.MAIN_WINE_VERSION.identifier() }.getOrDefault("")
            mainHandler.post {
                storageInfoState.value = storage
                installedDriversState.value = drivers
                wineVersionLabelState.value = wineLabel
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val currentOverlay = overlayState.value
            val currentPage = activePageState.value
            val isRepeat = event.repeatCount > 0
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE) {
                        cyclePage(-1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE) {
                        cyclePage(1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (currentOverlay == HandheldOverlay.NONE && currentPage == HandheldPage.LIBRARY) {
                        moveSelection(-1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (currentOverlay == HandheldOverlay.NONE && currentPage == HandheldPage.LIBRARY) {
                        moveSelection(1)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    if (!isRepeat && currentPage == HandheldPage.LIBRARY) {
                        if (currentOverlay == HandheldOverlay.NONE) {
                            selectedGame()?.let(::launchGame)
                            return true
                        } else if (currentOverlay == HandheldOverlay.GAME_ACTIONS) {
                            overlayState.value = HandheldOverlay.NONE
                            selectedGame()?.let(::launchGame)
                            return true
                        }
                    }
                }
                KeyEvent.KEYCODE_BUTTON_X -> {
                    if (!isRepeat && currentPage == HandheldPage.LIBRARY &&
                        (currentOverlay == HandheldOverlay.NONE || currentOverlay == HandheldOverlay.GAME_ACTIONS)) {
                        selectedGame()?.let(::toggleFavorite)
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_Y -> {
                    if (!isRepeat && currentPage == HandheldPage.LIBRARY) {
                        if (currentOverlay == HandheldOverlay.NONE && selectedGame() != null) {
                            overlayState.value = HandheldOverlay.GAME_ACTIONS
                            return true
                        } else if (currentOverlay == HandheldOverlay.GAME_ACTIONS) {
                            selectedGame()?.let { entry ->
                                shortcutsByPath[entry.shortcutPath]?.let { shortcut ->
                                    ShortcutSettingsComposeDialog.showFromActivity(this, shortcut) {
                                        loadGames()
                                    }
                                }
                            }
                            return true
                        }
                    }
                }
                KeyEvent.KEYCODE_BUTTON_START -> {
                    if (!isRepeat && currentOverlay == HandheldOverlay.NONE && currentPage == HandheldPage.LIBRARY && selectedGame() != null) {
                        overlayState.value = HandheldOverlay.GAME_ACTIONS
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                    if (!isRepeat) {
                        if (currentOverlay != HandheldOverlay.NONE) {
                            overlayState.value = HandheldOverlay.NONE
                        } else if (currentPage != HandheldPage.LIBRARY) {
                            activePageState.value = HandheldPage.LIBRARY
                        }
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
        if (isJoystick && overlayState.value == HandheldOverlay.NONE && activePageState.value == HandheldPage.LIBRARY) {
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
