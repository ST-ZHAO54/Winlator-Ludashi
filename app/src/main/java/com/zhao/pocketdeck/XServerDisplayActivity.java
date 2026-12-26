package com.zhao.pocketdeck;

import static com.zhao.pocketdeck.core.AppUtils.showToast;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.graphics.Rect;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.Rational;
import android.util.TypedValue;
import android.content.Context;
import android.hardware.input.InputManager;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.preference.PreferenceManager;

import com.zhao.pocketdeck.container.Container;
import com.zhao.pocketdeck.container.ContainerManager;
import com.zhao.pocketdeck.container.Shortcut;
import com.zhao.pocketdeck.contentdialog.ContentDialog;
import com.zhao.pocketdeck.contentdialog.DXVKConfigDialog;
import com.zhao.pocketdeck.contentdialog.DebugDialog;
import com.zhao.pocketdeck.contentdialog.GraphicsDriverConfigDialog;
import com.zhao.pocketdeck.contentdialog.WineD3DConfigDialog;
import com.zhao.pocketdeck.contents.ContentProfile;
import com.zhao.pocketdeck.contents.ContentsManager;
import com.zhao.pocketdeck.contents.AdrenotoolsManager;
import com.zhao.pocketdeck.core.AppUtils;
import com.zhao.pocketdeck.core.DefaultVersion;
import com.zhao.pocketdeck.core.AudioOutputSettings;
import com.zhao.pocketdeck.core.EnvVars;
import com.zhao.pocketdeck.core.FileUtils;
import com.zhao.pocketdeck.core.GameSaveManager;
import com.zhao.pocketdeck.core.GPUInformation;
import com.zhao.pocketdeck.core.KeyValueSet;
import com.zhao.pocketdeck.core.OnExtractFileListener;
import com.zhao.pocketdeck.core.PreloaderDialog;
import com.zhao.pocketdeck.core.ProcessHelper;
import com.zhao.pocketdeck.core.StringUtils;
import com.zhao.pocketdeck.core.TarCompressorUtils;
import com.zhao.pocketdeck.core.WineInfo;
import com.zhao.pocketdeck.core.WineRegistryEditor;
import com.zhao.pocketdeck.core.WineRequestHandler;
import com.zhao.pocketdeck.core.WineStartMenuCreator;
import com.zhao.pocketdeck.core.WineThemeManager;
import com.zhao.pocketdeck.core.WineUtils;
import com.zhao.pocketdeck.core.WinlatorLogcatLogger;
import com.zhao.pocketdeck.inputcontrols.ControlsProfile;
import com.zhao.pocketdeck.inputcontrols.ExternalController;
import com.zhao.pocketdeck.inputcontrols.InputControlsManager;
import com.zhao.pocketdeck.lsfg.LosslessScaling;
import com.zhao.pocketdeck.math.Mathf;
import com.zhao.pocketdeck.math.XForm;
import com.zhao.pocketdeck.midi.MidiHandler;
import com.zhao.pocketdeck.midi.MidiManager;
import com.zhao.pocketdeck.widget.FrameRating;
import com.zhao.pocketdeck.widget.SeekBar;
import com.zhao.pocketdeck.core.GyroCalibrator;
import android.view.Surface;
import com.zhao.pocketdeck.widget.WinlatorHUD;
import com.zhao.pocketdeck.widget.InputControlsView;
import com.zhao.pocketdeck.widget.LogView;
import com.zhao.pocketdeck.widget.MagnifierView;
import com.zhao.pocketdeck.widget.TouchpadView;
import com.zhao.pocketdeck.widget.XServerRendererView;
import com.zhao.pocketdeck.widget.XServerView;
import com.zhao.pocketdeck.widget.VulkanXServerView;
import com.zhao.pocketdeck.widget.VulkanRendererControls;
import com.zhao.pocketdeck.winhandler.MouseEventFlags;
import com.zhao.pocketdeck.winhandler.TaskManagerSidebar;
import com.zhao.pocketdeck.winhandler.WinHandler;
import com.zhao.pocketdeck.inputcontrols.GamepadState;
import com.zhao.pocketdeck.xconnector.UnixSocketConfig;
import com.zhao.pocketdeck.xenvironment.ImageFs;
import com.zhao.pocketdeck.xenvironment.XEnvironment;
import com.zhao.pocketdeck.xenvironment.components.ALSAComponent;
import com.zhao.pocketdeck.xenvironment.components.GuestProgramLauncherComponent;
import com.zhao.pocketdeck.xenvironment.components.PulseAudioComponent;
import com.zhao.pocketdeck.xenvironment.components.SysVSharedMemoryComponent;
import com.zhao.pocketdeck.xenvironment.components.XServerComponent;
import com.zhao.pocketdeck.xserver.Drawable;
import com.zhao.pocketdeck.xserver.Pointer;
import com.zhao.pocketdeck.xserver.Property;
import com.zhao.pocketdeck.xserver.ScreenInfo;
import com.zhao.pocketdeck.xserver.Window;
import com.zhao.pocketdeck.xserver.WindowManager;
import com.zhao.pocketdeck.xserver.XServer;
import com.zhao.pocketdeck.xserver.extensions.RandrExtension;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cn.sherlock.com.sun.media.sound.SF2Soundbank;

public class XServerDisplayActivity extends AppCompatActivity {

    private static final boolean DISABLE_TOUCHSCREEN_AUTO_HIDE = true;
    private static final HashMap<String, Boolean> WINE_XRANDR_SUPPORT_CACHE = new HashMap<>();
    private final AtomicBoolean exiting = new AtomicBoolean(false);
    private final Object startupLock = new Object();
    private boolean launchCancelled;

    public static String NOTIFICATION_CHANNEL_ID = "Winlator";
    public static int NOTIFICATION_ID = -1;
    private XServerRendererView xServerView;
    private InputControlsView inputControlsView;
    private TouchpadView touchpadView;
    private XEnvironment environment;
    private DrawerLayout drawerLayout;
    private ContainerManager containerManager;
    protected Container container;
    private XServer xServer;
    private InputControlsManager inputControlsManager;
    private ImageFs imageFs;
    private FrameRating classicHud = null;
    private WinlatorHUD modernHud = null;
    private boolean graphicsControlsReady;
    private Runnable editInputControlsCallback;
    private Shortcut shortcut;
    private String graphicsDriver = Container.DEFAULT_GRAPHICS_DRIVER;
    private HashMap<String, String> graphicsDriverConfig;
    private String audioDriver = Container.DEFAULT_AUDIO_DRIVER;
    private String emulator = Container.DEFAULT_EMULATOR;
    private String dxwrapper = Container.DEFAULT_DXWRAPPER;
    private KeyValueSet dxwrapperConfig;
    private String startupSelection;
    private WineInfo wineInfo;
    private final EnvVars envVars = new EnvVars();
    private boolean firstTimeBoot = false;
    private SharedPreferences preferences;
    private OnExtractFileListener onExtractFileListener;
    private WinHandler winHandler;
    private TaskManagerSidebar taskManagerSidebar;
    private com.zhao.pocketdeck.ui.ModernSidebarController modernSidebar;
    private WineRequestHandler wineRequestHandler;
    private float globalCursorSpeed = 1.0f;
    private float refreshRate = 60.0f;
    private MagnifierView magnifierView;
    private boolean softStretchEnabled = false;
    private volatile com.zhao.pocketdeck.core.RuntimeBackendProbe.FexMode runtimeFexMode = com.zhao.pocketdeck.core.RuntimeBackendProbe.FexMode.NA;
    private volatile boolean runtimeStatusProbeRunning;
    private volatile boolean runtimeStatusProbeStopped;
    private Thread runtimeStatusProbeThread;
    private DebugDialog debugDialog;
    private WinlatorLogcatLogger winlatorLogcatLogger;
    private String rendererLogPath;
    private KeyValueSet displayxConfig;
    public boolean performanceMode;
    public boolean presentRR;
    public boolean precisePresentation;
    public int textureFilter;
    private int taskAffinityMask = 0;
    private int taskAffinityMaskWoW64 = 0;
    private String wineCpuTopologyValue = "";
    private volatile int lastGuestExitStatus = 0;
    private long sessionStartTimeMs = 0L;
    private int sessionStartBatteryPct = -1;
    private boolean immediatePresentRequested = false;
    private float capturedMouseRemX = 0f;
    private float capturedMouseRemY = 0f;
    private android.os.HandlerThread gyroSensorThread;
    private Handler gyroSensorHandler;
    private int frameRatingWindowId = -1;

    private int activeRendererWindowId = -1;
    private String lastRendererName = null;
    private boolean cursorLock;
    private final float[] xform = XForm.getInstance();
    private ContentsManager contentsManager;
    private boolean navigationFocused = false;
    private MidiHandler midiHandler;
    private String midiSoundFont = "";
    private String lc_all = "";
    private String vkbasaltConfig = "";
    PreloaderDialog preloaderDialog = null;
    private Runnable configChangedCallback = null;
    private android.os.LocaleList sidebarLocales;
    private boolean isPaused = false;
    private ImageView pauseIconView;
    private boolean isRelativeMouseMovement = false;
    private boolean isMouseDisabled = false;
    private boolean isCursorHidden = false;
    private boolean simulateTouchScreen = false;

    private SensorManager sensorManager;
    // Gyro (motion aim) — ported from Bannerlator. Rate samples go to WinHandler.updateGyroData,
    // orientation ("tilt to aim") samples to updateGyroOrientation. Inert without a gyroscope.
    private Sensor gyroSensor;
    private Sensor gyroRotationSensor;
    private boolean gyroListenerRegistered = false;
    private int registeredGyroSensorType = -1;
    private volatile int cachedDisplayRotation = Surface.ROTATION_90;
    private final float[] gyroRotationMatrix = new float[9];
    private final float[] gyroRemappedMatrix = new float[9];
    private final float[] gyroOrientationAngles = new float[3];
    private final float[] gyroRotationVector = new float[4];
    // A 180-degree flip between the two landscape sides changes the display rotation WITHOUT a
    // configuration change, so onConfigurationChanged alone would leave the cached rotation stale.
    private android.hardware.display.DisplayManager gyroDisplayManager;
    private final android.hardware.display.DisplayManager.DisplayListener gyroDisplayListener =
            new android.hardware.display.DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int displayId) {}
        @Override public void onDisplayRemoved(int displayId) {}
        @Override public void onDisplayChanged(int displayId) { refreshCachedDisplayRotation(); }
    };
    private final SensorEventListener gyroListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            if (winHandler == null) return;
            int type = event.sensor.getType();
            if (type == Sensor.TYPE_GYROSCOPE) {
                dispatchGyroRate(event.values[0], event.values[1]);
            }
            else if (type == Sensor.TYPE_GAME_ROTATION_VECTOR || type == Sensor.TYPE_ROTATION_VECTOR) {
                computeGyroOrientation(event.values);
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    private long startTime;
    private SharedPreferences playtimePrefs;
    private String shortcutName;
    private Handler handler;
    private volatile boolean ownsSteamSessionPause;
    public void markSteamSessionPaused() { ownsSteamSessionPause = true; }
    private Runnable savePlaytimeRunnable;
    private static final long SAVE_INTERVAL_MS = 60000;

    private Handler timeoutHandler = new Handler(Looper.getMainLooper());
    private Runnable hideControlsRunnable;

    private boolean isDarkMode;

    private String screenEffectProfile;

    private GuestProgramLauncherComponent guestProgramLauncherComponent;
    private EnvVars overrideEnvVars;

    private void createNotifcationChannel() {
        String name = "Winlator";
        String description = com.zhao.pocketdeck.ui.UiStrings.get(com.zhao.pocketdeck.R.string.ui_winlator_xserver_messages);
        int importance = NotificationManager.IMPORTANCE_HIGH;
        NotificationChannel channel = new NotificationChannel(NOTIFICATION_CHANNEL_ID, name, importance);
        channel.setDescription(description);
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        notificationManager.createNotificationChannel(channel);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        refreshCachedDisplayRotation();
        if (sidebarLocales != null && !sidebarLocales.equals(newConfig.getLocales())) {
            sidebarLocales = newConfig.getLocales();
            com.zhao.pocketdeck.ui.UiStrings.invalidate();
            com.zhao.pocketdeck.ui.SidebarLocalization.refresh(findViewById(R.id.IngameSidebarRoot));
            if (modernSidebar != null) modernSidebar.onLocaleChanged();
        }
        if (configChangedCallback != null) {
            configChangedCallback.run();
            configChangedCallback = null;
        }
    }

    private void advertisePanelRefreshRates() {
        RandrExtension randr = xServer.getExtension(RandrExtension.MAJOR_OPCODE);
        if (randr == null) return;

        android.view.Display display = getWindowManager().getDefaultDisplay();
        android.view.Display.Mode[] modes = display.getSupportedModes();
        if (modes == null || modes.length == 0) return;

        java.util.TreeSet<Short> distinct =
                new java.util.TreeSet<>(java.util.Collections.reverseOrder());
        for (android.view.Display.Mode mode : modes) {
            short hz = (short)Math.round(mode.getRefreshRate());
            if (hz > 0) distinct.add(hz);
        }
        if (distinct.isEmpty()) return;

        short[] rates = new short[distinct.size()];
        int index = 0;
        for (short hz : distinct) rates[index++] = hz;

        short activeRate = (short)Math.round(display.getRefreshRate());
        randr.setRefreshRates(rates, activeRate);
        Log.d("XServerDisplayActivity", "RandR advertising refresh rates "
                + java.util.Arrays.toString(rates) + ", active=" + activeRate);
    }

    private float pickHighestRefreshRate() {
        android.view.Display display = getWindowManager().getDefaultDisplay();
        android.view.Display.Mode[] modes = display.getSupportedModes();

        float maxRefresh = 0f;

        for (android.view.Display.Mode mode : modes) {
            if (mode.getRefreshRate() > maxRefresh)
                maxRefresh = mode.getRefreshRate();
        }

        Log.d("XServerDisplayActivity", "Picking refresh rate " + maxRefresh);

        return maxRefresh;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppUtils.hideSystemUI(this);
        AppUtils.keepScreenOn(this);

        setContentView(R.layout.xserver_display_activity);
        sidebarLocales = getResources().getConfiguration().getLocales();

        preloaderDialog = new PreloaderDialog(this);
        preferences = PreferenceManager.getDefaultSharedPreferences(this);

        if (preferences.getBoolean("high_refresh_rate_mode", false)) {
            android.view.WindowManager.LayoutParams params = getWindow().getAttributes();
            params.preferredRefreshRate = pickHighestRefreshRate();
            refreshRate = params.preferredRefreshRate;
            getWindow().setAttributes(params);
        } else {
            android.view.Display display = getWindowManager().getDefaultDisplay();
            refreshRate = display.getRefreshRate();
        }

        cursorLock = preferences.getBoolean("cursor_lock", true);

        isDarkMode = preferences.getBoolean("dark_mode", false);

        boolean isOpenWithAndroidBrowser = preferences.getBoolean("open_with_android_browser", false);
        boolean isShareAndroidClipboard = preferences.getBoolean("share_android_clipboard", false);

        boolean xinputDisabledFromShortcut = false;

        startTime = System.currentTimeMillis();

        handler = new Handler(Looper.getMainLooper());
        savePlaytimeRunnable = new Runnable() {
            @Override
            public void run() {
                savePlaytimeData();
                handler.postDelayed(this, SAVE_INTERVAL_MS);
            }
        };
        // onResume owns the single playtime schedule.

        hideControlsRunnable = () -> {
            if (DISABLE_TOUCHSCREEN_AUTO_HIDE) {
                return;
            }

            if (preferences.getBoolean("touchscreen_timeout_enabled", false)
                    && inputControlsView != null
                    && inputControlsView.getProfile() != null) {
                inputControlsView.setVisibility(View.GONE);
                Log.d("XServerDisplayActivity", "Touchscreen controls hidden after timeout.");
            }
        };

        contentsManager = new ContentsManager(this);
        contentsManager.syncContents();

        drawerLayout = findViewById(R.id.DrawerLayout);
        drawerLayout.setOnApplyWindowInsetsListener(
                (view, windowInsets) -> windowInsets.replaceSystemWindowInsets(0, 0, 0, 0));
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            private float lastAppliedBlur = -1f;

            private void setBackdropBlur(float radiusPx) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
                View content = drawerLayout.getChildAt(0);
                if (content == null) return;
                if (radiusPx <= 0.5f) {
                    if (lastAppliedBlur != 0f) {
                        content.setRenderEffect(null);
                        lastAppliedBlur = 0f;
                    }
                } else if (Math.abs(radiusPx - lastAppliedBlur) >= 1.5f) {
                    content.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                            radiusPx, radiusPx, android.graphics.Shader.TileMode.CLAMP));
                    lastAppliedBlur = radiusPx;
                }
            }

            @Override
            public void onDrawerSlide(View drawerView, float slideOffset) {
                setBackdropBlur(slideOffset * 24f);
            }

            @Override
            public void onDrawerOpened(View drawerView) {
                setBackdropBlur(24f);
                // The menu owns the controller while it is open: nothing held stays applied in the game.
                if (winHandler != null) winHandler.neutralizeControllers();
                if (modernSidebar != null) modernSidebar.onOpened(isPaused);
                else openSidebarPanel(activeSidebarItemId, activeSidebarPanelId);
            }

            @Override
            public void onDrawerClosed(View drawerView) {
                setBackdropBlur(0f);
                if (modernSidebar != null) modernSidebar.onClosed();
                hideAllSidebarPanels();
            }
        });

        boolean enableLogs = preferences.getBoolean("enable_wine_debug", false)
                || preferences.getBoolean("enable_box64_logs", false);
        boolean enableWinlatorLogs = preferences.getBoolean("enable_winlator_logs", false);

        wireSidebarListeners(enableLogs);
        modernSidebar = com.zhao.pocketdeck.ui.ModernSidebarHost.attach(this);

        imageFs = ImageFs.find(this);

        File devInputDir = new File(imageFs.getRootDir(), "dev/input");
        if (devInputDir.exists() || devInputDir.mkdirs()) {
            for (int i = 0; i < 4; i++) {
                File eventFile = new File(devInputDir, "event" + i);
                if (eventFile.exists())
                    eventFile.delete();
            }
        }

        winHandler = new WinHandler(this);
        wineRequestHandler = new WineRequestHandler(this);
        winHandler.setFakeInputPath(devInputDir.getAbsolutePath());

        String screenSize = Container.DEFAULT_SCREEN_SIZE;
        containerManager = new ContainerManager(this);
        container = containerManager.getContainerById(getIntent().getIntExtra("container_id", 0));

        String shortcutPath = getIntent().getStringExtra("shortcut_path");
        Log.d("XServerDisplayActivity", "Shortcut Path: " + shortcutPath);

        int containerId = getIntent().getIntExtra("container_id", 0);
        Log.d("XServerDisplayActivity", "Container ID from Intent: " + containerId);
        if (containerId == 0) {
            Log.d("XServerDisplayActivity", "Container ID is 0, attempting to parse from .desktop file");

        }

        if (containerId == 0 && shortcutPath != null && !shortcutPath.isEmpty()) {
            File shortcutFile = new File(shortcutPath);
            containerId = parseContainerIdFromDesktopFile(shortcutFile);
            Log.d("XServerDisplayActivity", "Parsed Container ID from .desktop file: " + containerId);
        }

        playtimePrefs = getSharedPreferences("playtime_stats", MODE_PRIVATE);
        shortcutName = getIntent().getStringExtra("shortcut_name");

        if (shortcutPath != null && !shortcutPath.isEmpty()) {
            if (shortcutName == null || shortcutName.isEmpty()) {
                shortcutName = parseShortcutNameFromDesktopFile(new File(shortcutPath));
                Log.d("XServerDisplayActivity", "Parsed Shortcut Name from .desktop file: " + shortcutName);
            }
        } else {
            Log.d("XServerDisplayActivity", "No shortcut path provided, skipping shortcut parsing.");
        }

        incrementPlayCount();
        sessionStartTimeMs = System.currentTimeMillis();
        sessionStartBatteryPct = readCurrentBatteryPercent();

        Log.d("XServerDisplayActivity", "Final Container ID: " + containerId);

        container = containerManager.getContainerById(containerId);

        if (container == null) {
            Log.e("XServerDisplayActivity", "Failed to retrieve container with ID: " + containerId);
            finish();
            return;
        }

        if (!com.zhao.pocketdeck.core.ContainerSessionGate.start(container.id)) {
            android.widget.Toast.makeText(this, "This container is busy applying components.", android.widget.Toast.LENGTH_LONG).show();
            finish(); return;
        }
        ownsPrefixLease = true;
        com.zhao.pocketdeck.stores.StoreSessions.pauseForGame();
        containerManager.activateContainer(container);

        if (shortcutPath != null && !shortcutPath.isEmpty()) {
            shortcut = new Shortcut(container, new File(shortcutPath));
            if (!com.zhao.pocketdeck.steam.SteamLaunch.canLaunch(this, shortcut)) {
                android.widget.Toast.makeText(this, "Configure the Steam game first, then enable Steam and sign in if required.", android.widget.Toast.LENGTH_LONG).show();
                finish(); return;
            }
        }

        if (shortcut == null) Shortcut.preserveContainerGameSettings(container);

        initGyroSensors();
        applyGyroConfig();
        applyControllerConfig();

        taskAffinityMask = ProcessHelper.getAffinityMask(container.getCPUList(true));
        taskAffinityMaskWoW64 = ProcessHelper.getAffinityMask(container.getCPUListWoW64(true));

        String affinityCpuList = container.getCPUList(true);

        if (shortcut != null) {
            String shortcutCpuList = shortcut.getExtra("cpuList", "");
            if (!shortcutCpuList.isEmpty()) {
                affinityCpuList = shortcutCpuList;
                taskAffinityMask = ProcessHelper.getAffinityMask(affinityCpuList);
                if (!shortcutCpuList.equals(container.getFallbackCPUList())) {
                    taskAffinityMaskWoW64 = taskAffinityMask;
                }
            }
        }

        boolean syncCpuTopology = shortcut != null
                ? shortcut.getExtra("syncCpuTopology", container.isSyncCpuTopology() ? "1" : "").equals("1")
                : container.isSyncCpuTopology();

        wineCpuTopologyValue = "";
        if (syncCpuTopology && affinityCpuList != null && !affinityCpuList.isEmpty()) {
            int coreCount = affinityCpuList.split(",").length;
            wineCpuTopologyValue = coreCount + ":" + affinityCpuList;
        }

        String wmClass = shortcut != null ? shortcut.getExtra("wmClass", "") : "";
        Log.d("XServerDisplayActivity", "Startup wmClass: " + wmClass);

        firstTimeBoot = container.getExtra("imgVersion").isEmpty();

        String wineVersion = container.getWineVersion();
        wineInfo = WineInfo.fromIdentifier(this, contentsManager, wineVersion);

        imageFs.setWinePath(wineInfo.path);

        ProcessHelper.removeAllDebugCallbacks();
        if (enableLogs || enableWinlatorLogs) LogView.setFilename(getExecutable());
        if (enableLogs) {
            ProcessHelper.addDebugCallback(debugDialog = new DebugDialog(this));
        }
        if (enableWinlatorLogs) {
            winlatorLogcatLogger = new WinlatorLogcatLogger(LogView.getWinlatorLogFile(this));
            winlatorLogcatLogger.start();
            ProcessHelper.addDebugCallback(winlatorLogcatLogger);
        }

        graphicsDriver = container.getGraphicsDriver();
        String graphicsDriverConfig = container.getGraphicsDriverConfig();
        audioDriver = Container.normalizeAudioDriver(container.getAudioDriver());
        emulator = container.getEmulator();
        midiSoundFont = container.getMIDISoundFont();
        dxwrapper = container.getDXWrapper();
        String dxwrapperConfig = container.getDXWrapperConfig();
        screenSize = container.getScreenSize();
        winHandler.setInputType((byte) container.getInputType());
        lc_all = container.getLC_ALL();

        Intent intent = getIntent();
        Log.d("XServerDisplayActivity", "Intent Extras: " + intent.getExtras());

        if (shortcut != null) {
            shortcut.putExtra("lastRunAt", String.valueOf(System.currentTimeMillis()));
            shortcut.saveData();

            graphicsDriver = shortcut.getExtra("graphicsDriver", container.getGraphicsDriver());
            graphicsDriverConfig = shortcut.getExtra("graphicsDriverConfig", container.getGraphicsDriverConfig());
            audioDriver = shortcut.getAudioDriver();
            emulator = shortcut.getExtra("emulator", container.getEmulator());
            dxwrapper = shortcut.getExtra("dxwrapper", container.getDXWrapper());
            dxwrapperConfig = shortcut.getExtra("dxwrapperConfig", container.getDXWrapperConfig());
            screenSize = shortcut.getExtra("screenSize", container.getScreenSize());
            lc_all = shortcut.getExtra("lc_all", container.getLC_ALL());
            midiSoundFont = shortcut.getExtra("midiSoundFont", container.getMIDISoundFont());
            String inputType = shortcut.getExtra("inputType");
            if (!inputType.isEmpty())
                winHandler.setInputType(Byte.parseByte(inputType));
            String xinputDisabledString = shortcut.getExtra("disableXinput", "false");
            xinputDisabledFromShortcut = parseBoolean(xinputDisabledString);

            winHandler.setXInputDisabled(xinputDisabledFromShortcut);
            String sharpnessEffect = shortcut.getExtra("sharpnessEffect", "None");
            if (!sharpnessEffect.equals("None")) {
                double sharpnessLevel = Double.parseDouble(shortcut.getExtra("sharpnessLevel", "100"));
                double sharpnessDenoise = Double.parseDouble(shortcut.getExtra("sharpnessDenoise", "100"));
                vkbasaltConfig = "effects=" + sharpnessEffect.toLowerCase() + ";" + "casSharpness="
                        + sharpnessLevel / 100 + ";" + "dlsSharpness=" + sharpnessLevel / 100 + ";" + "dlsDenoise="
                        + sharpnessDenoise / 100 + ";" + "enableOnLaunch=True";
            }
            Log.d("XServerDisplayActivity", "XInput Disabled from Shortcut: " + xinputDisabledFromShortcut);

            simulateTouchScreen = shortcut.getExtra("simTouchScreen").equals("1");
            isCursorHidden = shortcut.getExtra("hideCursor").equals("1");
            isRelativeMouseMovement = shortcut.getExtra("enableRelativeMouse").equals("1");
            isMouseDisabled = shortcut.getExtra("disableMouse").equals("1");
        }

        this.graphicsDriverConfig = GraphicsDriverConfigDialog.parseGraphicsDriverConfig(graphicsDriverConfig);
        this.dxwrapperConfig = DXVKConfigDialog.parseConfig(dxwrapperConfig);

        if (!wineInfo.isWin64()) {
            onExtractFileListener = (file, size) -> {
                String path = file.getPath();
                if (path.contains("system32/"))
                    return null;
                return new File(path.replace("syswow64/", "system32/"));
            };
        }

        boolean removeLoadingBarWhenBootingGames = PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean("remove_loading_bar_when_booting_games", false);
        preloaderDialog.setLaunchCancel(() -> {
            if (exiting.get()) return;
            launchCancelled = true;
            preloaderDialog.close();
            exit();
        });
        if (!removeLoadingBarWhenBootingGames) preloaderDialog.show(R.string.starting_up);

        inputControlsManager = new InputControlsManager(this);
        boolean useDisplayX = isDisplayXEnabled();
        performanceMode = shortcut != null
                ? shortcut.getDisplayXPerformanceMode() : container.getDisplayXPerformanceMode();
        presentRR = shortcut != null
                ? shortcut.getDisplayXPresentAtRefreshRate() : container.getDisplayXPresentAtRefreshRate();
        precisePresentation = false; // Choreographer frame timelines are selected automatically.
        textureFilter = shortcut != null
                ? shortcut.getRendererFilterMode() : container.getRendererFilterMode();
        if (textureFilter != 1) textureFilter = 0;
        displayxConfig = new KeyValueSet();
        displayxConfig.put("backend", (shortcut != null
                ? shortcut.getTrueDisplayX() : container.getTrueDisplayX()) ? "displayx" : "x11");
        displayxConfig.put("dynamicRange", shortcut != null ? shortcut.getDisplayXDynamicRange() : container.getDisplayXDynamicRange());
        displayxConfig.put("performanceMode", performanceMode ? "1" : "0");
        displayxConfig.put("surfaceFormat", getSelectedSurfaceFormat());
        displayxConfig.put("presentRR", presentRR ? "1" : "0");
        displayxConfig.put("presentMode", shortcut != null
                ? shortcut.getDisplayXPresentMode() : container.getDisplayXPresentMode());
        displayxConfig.put("precisePresentation", precisePresentation ? "1" : "0");
        xServer = isNativeX11Enabled()
                ? new com.zhao.pocketdeck.widget.NativeX11InputProxy(new ScreenInfo(screenSize), displayxConfig)
                : new XServer(new ScreenInfo(screenSize), useDisplayX ? "displayx" : "egl", displayxConfig);
        if (isNativeX11Enabled() && useDisplayX) xServer.setDisplayDriver("displayx");
        xServer.setWinHandler(winHandler);
        xServer.setRelativeMouseMovement(isRelativeMouseMovement);
        advertisePanelRefreshRates();

        boolean[] winStarted = { false };

        xServer.windowManager.addOnWindowModificationListener(new WindowManager.OnWindowModificationListener() {
            @Override
            public void onUpdateWindowContent(Window window) {
                if (!winStarted[0] && window.isApplicationWindow()) {
                    applyCursorVisibility();
                    preloaderDialog.closeOnUiThread();
                    winStarted[0] = true;
                }
                feedPadFrame(window);

                if (frameRatingWindowId == window.id) {
                    if (classicHud != null) classicHud.update();
                    if (modernHud != null) modernHud.onFrame();
                } else if (frameRatingWindowId == -1 && lastRendererName != null
                        && window.isApplicationWindow()
                        && ((modernHud != null && modernHud.isUserEnabled())
                         || (classicHud != null && classicHud.getVisibility() == View.VISIBLE))) {

                    frameRatingWindowId = window.id;
                    activeRendererWindowId = window.id;
                    if (xServerView != null) xServerView.setFpsWindowId(window.id);
                    if (classicHud != null) classicHud.update();
                    if (modernHud != null) modernHud.onFrame();
                }
            }

            @Override
            public void onMapWindow(Window window) {
                assignTaskAffinity(window);
            }

            @Override
            public void onModifyWindowProperty(Window window, Property property) {
                changeFrameRatingVisibility(window, property);
            }

            @Override
            public void onDestroyWindow(Window window) {
                changeFrameRatingVisibility(window, null);
            }
        });

        if (!midiSoundFont.equals("")) {
            try {
                final InputStream in;
                if (midiSoundFont.equals(MidiManager.DEFAULT_SF2_FILE)) {
                    in = getAssets().open(MidiManager.SF2_ASSETS_DIR + "/" + midiSoundFont);
                } else {
                    in = null;
                }
                MidiManager.OnMidiLoadedCallback callback = new MidiManager.OnMidiLoadedCallback() {
                    @Override
                    public void onSuccess(SF2Soundbank soundbank) {
                        midiHandler = new MidiHandler();
                        midiHandler.setSoundBank(soundbank);
                        midiHandler.start();
                    }

                    @Override
                    public void onFailed(Exception e) {
                        if (in != null) {
                            try {
                                in.close();
                            } catch (Exception e2) {
                            }
                        }
                    }
                };
                if (midiSoundFont.equals(MidiManager.DEFAULT_SF2_FILE)) {
                    MidiManager.load(in, callback);
                } else {
                    MidiManager.load(new File(MidiManager.getSoundFontDir(this), midiSoundFont), callback);
                }
            } catch (Exception e) {
            }
        }

        String controlsProfile = shortcut != null ? shortcut.getExtra("controlsProfile", "") : "";

        createNotifcationChannel();

        Intent notificationIntent = new Intent(this, XServerDisplayActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent,
                PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_ab_gear_0011)
                .setContentTitle("Winlator")
                .setContentText("Winlator is running, do not kill or swipe this notification")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(false)
                .setOngoing(true)
                .addAction(R.drawable.icon_exit, "Exit", com.zhao.pocketdeck.services.NotificationService.exitPendingIntent(this));

        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, builder.build());

        Runnable runnable = () -> {
            if (exiting.get()) return;
            setupUI();
            setupSidebarInputControls();
            if (controlsProfile.isEmpty()) {

                simulateConfirmInputControlsDialog();
            }
            Executors.newSingleThreadExecutor().execute(() -> {
                synchronized (startupLock) {
                    if (exiting.get()) return;
                    setupWineSystemFiles();
                    try {
                        extractGraphicsDriverFiles();
                    } catch (IllegalStateException error) {
                        Log.e("OpenGLDriver", "Driver startup failed", error);
                        runOnUiThread(() -> {
                            android.widget.Toast.makeText(this, error.getMessage(), android.widget.Toast.LENGTH_LONG).show();
                            exit();
                        });
                        return;
                    }
                    changeWineAudioDriver();
                    applyGameRefreshRateUnlock();
                    try {
                        setupXEnvironment();
                    } catch (PackageManager.NameNotFoundException e) {
                        throw new RuntimeException(e);
                    } catch (IllegalStateException e) {
                        Log.e("LudashiX11", "Display startup failed", e);
                        runOnUiThread(() -> {
                            android.widget.Toast.makeText(this, e.getMessage(), android.widget.Toast.LENGTH_LONG).show();
                            exit();
                        });
                    }
                }
            });
        };

        if (xServer.screenInfo.height > xServer.screenInfo.width) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            configChangedCallback = runnable;
        } else
            runnable.run();
    }

    private int parseContainerIdFromDesktopFile(File desktopFile) {
        int containerId = 0;
        if (desktopFile.exists()) {
            try (BufferedReader reader = new BufferedReader(new FileReader(desktopFile))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("container_id:")) {
                        containerId = Integer.parseInt(line.split(":")[1].trim());
                        break;
                    }
                }
            } catch (IOException | NumberFormatException e) {
                Log.e("XServerDisplayActivity", "Error parsing container_id from .desktop file", e);
            }
        }
        return containerId;
    }

    private boolean parseBoolean(String value) {

        if ("true".equalsIgnoreCase(value) || "1".equals(value) || "yes".equalsIgnoreCase(value)) {
            return true;
        }

        return false;
    }

    private void handleCapturedPointer(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_BUTTON_PRESS: {
                int button = event.getActionButton();
                if (button == MotionEvent.BUTTON_PRIMARY) {
                    if (xServer.isRelativeMouseMovement()) winHandler.mouseEvent(MouseEventFlags.LEFTDOWN, 0, 0, 0);
                    else xServer.injectPointerButtonPress(Pointer.Button.BUTTON_LEFT);
                } else if (button == MotionEvent.BUTTON_SECONDARY) {
                    if (xServer.isRelativeMouseMovement()) winHandler.mouseEvent(MouseEventFlags.RIGHTDOWN, 0, 0, 0);
                    else xServer.injectPointerButtonPress(Pointer.Button.BUTTON_RIGHT);
                } else if (button == MotionEvent.BUTTON_TERTIARY) {
                    if (xServer.isRelativeMouseMovement()) winHandler.mouseEvent(MouseEventFlags.MIDDLEDOWN, 0, 0, 0);
                    else xServer.injectPointerButtonPress(Pointer.Button.BUTTON_MIDDLE);
                }
                break;
            }
            case MotionEvent.ACTION_BUTTON_RELEASE: {
                int button = event.getActionButton();
                if (button == MotionEvent.BUTTON_PRIMARY) {
                    if (xServer.isRelativeMouseMovement()) winHandler.mouseEvent(MouseEventFlags.LEFTUP, 0, 0, 0);
                    else xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_LEFT);
                } else if (button == MotionEvent.BUTTON_SECONDARY) {
                    if (xServer.isRelativeMouseMovement()) winHandler.mouseEvent(MouseEventFlags.RIGHTUP, 0, 0, 0);
                    else xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_RIGHT);
                } else if (button == MotionEvent.BUTTON_TERTIARY) {
                    if (xServer.isRelativeMouseMovement()) winHandler.mouseEvent(MouseEventFlags.MIDDLEUP, 0, 0, 0);
                    else xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_MIDDLE);
                }
                break;
            }
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_HOVER_MOVE: {
                float totalX = 0f;
                float totalY = 0f;
                int historySize = event.getHistorySize();
                for (int i = 0; i < historySize; i++) {
                    totalX += event.getHistoricalX(i);
                    totalY += event.getHistoricalY(i);
                }
                totalX += event.getX();
                totalY += event.getY();
                capturedMouseRemX += totalX;
                capturedMouseRemY += totalY;
                int dx = (int) capturedMouseRemX;
                int dy = (int) capturedMouseRemY;
                capturedMouseRemX -= dx;
                capturedMouseRemY -= dy;
                if (dx != 0 || dy != 0) {
                    if (xServer.isRelativeMouseMovement())
                        winHandler.mouseEvent(MouseEventFlags.MOVE, dx, dy, 0);
                    else
                        xServer.injectPointerMoveDelta(dx, dy);
                }
                break;
            }
            case MotionEvent.ACTION_SCROLL: {
                float scrollY = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                if (scrollY <= -1.0f) {
                    if (xServer.isRelativeMouseMovement()) {
                        winHandler.mouseEvent(MouseEventFlags.WHEEL, 0, 0, (int) scrollY * 270);
                    } else {
                        xServer.injectPointerButtonPress(Pointer.Button.BUTTON_SCROLL_DOWN);
                        xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_SCROLL_DOWN);
                    }
                } else if (scrollY >= 1.0f) {
                    if (xServer.isRelativeMouseMovement()) {
                        winHandler.mouseEvent(MouseEventFlags.WHEEL, 0, 0, (int) scrollY * 270);
                    } else {
                        xServer.injectPointerButtonPress(Pointer.Button.BUTTON_SCROLL_UP);
                        xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_SCROLL_UP);
                    }
                }
                break;
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == MainActivity.EDIT_INPUT_CONTROLS_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            if (editInputControlsCallback != null) {
                editInputControlsCallback.run();
                editInputControlsCallback = null;
            }
        }
    }

    static boolean shouldSuspendGuestOnPause(Shortcut shortcut) {
        return shortcut == null || shortcut.getExtra("steamAppId").isEmpty()
                || !"RealSteam".equals(shortcut.getExtra("steamLaunchMode", "RealSteam"));
    }

    @Override
    public void onResume() {
        super.onResume();

        if (!isInPictureInPictureMode()) {
            if (shouldSuspendGuestOnPause(shortcut)) {
                ProcessHelper.resumeAllWineProcesses();
                if (environment != null) environment.onResume();
            }
            if (xServerView != null) xServerView.onResume();
        }
        startTime = System.currentTimeMillis();
        handler.removeCallbacks(savePlaytimeRunnable);
        handler.postDelayed(savePlaytimeRunnable, SAVE_INTERVAL_MS);
        // onPause dropped the gyro listener so it can't drain the battery in the background.
        refreshCachedDisplayRotation();
        reloadGyroBias();
        registerGyroSensor();
    }

    @Override
    public void onPause() {
        if (taskManagerSidebar != null) taskManagerSidebar.stop();
        super.onPause();

        if (!isInPictureInPictureMode()) {
            boolean suspendGuest = shouldSuspendGuestOnPause(shortcut);
            if (environment != null) {
                if (xServerView != null) xServerView.onPause();
                // The Steam client needs to keep exchanging heartbeats while the app is backgrounded.
                if (suspendGuest) environment.onPause();
            }

            if (suspendGuest) ProcessHelper.pauseAllWineProcesses();
        }

        savePlaytimeData();
        handler.removeCallbacks(savePlaytimeRunnable);
        unregisterGyroSensor();
        // Nothing may stay held while the game is paused: a button still down when the guest stops
        // answering would come back pressed.
        if (winHandler != null && inputControlsView != null) winHandler.releaseAllControllerInputs();
    }

    private void enterPipMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        int w = xServer.screenInfo.width;
        int h = xServer.screenInfo.height;
        PictureInPictureParams.Builder builder = new PictureInPictureParams.Builder()
                .setAspectRatio(new Rational(w, h));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && xServerView != null) {
            int[] loc = new int[2];
            xServerView.getLocationOnScreen(loc);
            Rect hint = new Rect(loc[0], loc[1],
                    loc[0] + xServerView.getWidth(), loc[1] + xServerView.getHeight());
            builder.setSourceRectHint(hint);
        }
        enterPictureInPictureMode(builder.build());
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode,
            Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (xServerView == null) return;
        xServerView.setPipMode(isInPictureInPictureMode);
        if (!isInPictureInPictureMode) {
            xServerView.post(() -> {
                if (xServerView == null) return;
                int w = xServerView.getWidth();
                int h = xServerView.getHeight();
                if (w > 0 && h > 0) xServerView.onSurfaceChanged(w, h);
            });
        }
    }

    private void savePlaytimeData() {
        long endTime = System.currentTimeMillis();
        long playtime = endTime - startTime;

        if (playtime < 0) {
            playtime = 0;
        }

        SharedPreferences.Editor editor = playtimePrefs.edit();
        String playtimeKey = shortcutName + "_playtime";

        long totalPlaytime = playtimePrefs.getLong(playtimeKey, 0) + playtime;
        editor.putLong(playtimeKey, totalPlaytime);
        editor.apply();

        startTime = System.currentTimeMillis();
    }

    private void incrementPlayCount() {
        SharedPreferences.Editor editor = playtimePrefs.edit();
        String playCountKey = shortcutName + "_play_count";
        int playCount = playtimePrefs.getInt(playCountKey, 0) + 1;
        editor.putInt(playCountKey, playCount);
        editor.apply();
    }

    public void exitSteamLaunchFailure() { exit(); }

    private void exit() {
        if (!exiting.compareAndSet(false, true)) return;
        saveSidebarGraphicsState();
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID);
        boolean removeLoadingBar = PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean("remove_loading_bar_when_booting_games", false);
        if (!removeLoadingBar) preloaderDialog.showOnUiThread(R.string.shutdown);

        savePlaytimeData();
        handler.removeCallbacks(savePlaytimeRunnable);

        if (launchCancelled) {
            new Thread(() -> {
                synchronized (startupLock) { }
                runOnUiThread(this::finishExitAfterSteam);
            }, "CancelGameLaunch").start();
        } else if (shortcut != null && "RealSteam".equals(shortcut.getExtra("steamLaunchMode")) && !shortcut.getExtra("steamAppId").isEmpty()) {
            new Thread(() -> {
                com.zhao.pocketdeck.steam.SteamCloud.awaitShutdown(this, shortcut);
                runOnUiThread(this::finishExitAfterSteam);
            }, "SteamCloudShutdown").start();
        } else finishExitAfterSteam();
    }

    private void finishExitAfterSteam() {
        if (xServerView != null) xServerView.forceCleanup();
        if (midiHandler != null)
            midiHandler.stop();

        if (environment != null)
            environment.stopEnvironmentComponents();
        if (winHandler != null)
            winHandler.stop();
        if (wineRequestHandler != null)
            wineRequestHandler.stop();
        if (ownsPrefixLease) {
            com.zhao.pocketdeck.core.ContainerSessionGate.stop(container.id);
            ownsPrefixLease = false;
        }

        Executors.newSingleThreadExecutor().execute(() -> {

            ProcessHelper.terminateAllWineProcesses();

            long start = System.currentTimeMillis();
            while (!ProcessHelper.listRunningWineProcesses().isEmpty()) {
                long elapsed = System.currentTimeMillis() - start;
                if (elapsed >= 1500) {

                    for (String pid : ProcessHelper.listRunningWineProcesses()) {
                        ProcessHelper.killProcess(Integer.parseInt(pid));
                    }
                    break;
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException ignored) {
                    break;
                }
            }
            if (shortcut != null && GameSaveManager.shouldAutoBackup(this, shortcut)) {
                if (lastGuestExitStatus == 0) {
                    GameSaveManager.BackupResult saveResult = GameSaveManager.backup(shortcut, true);
                    if (saveResult.ok) {
                        Log.i("GameSaveManager", "Auto backup completed: " + saveResult.fileCount + " files");
                    } else {
                        Log.w("GameSaveManager", "Auto backup skipped/failed: " + saveResult.error);
                    }
                } else {
                    Log.w("GameSaveManager", "Auto backup skipped after non-zero exit status: " + lastGuestExitStatus);
                    GameSaveManager.BackupResult crashResult = GameSaveManager.backupCrashCandidate(shortcut);
                    if (crashResult.ok) {
                        Log.i("GameSaveManager", "Crash recovery backup saved: " + crashResult.fileCount + " files");
                    } else {
                        Log.w("GameSaveManager", "Crash recovery backup skipped/failed: " + crashResult.error);
                    }
                }
            }
            if (shortcut != null && lastGuestExitStatus == 0) {
                com.zhao.pocketdeck.container.ShortcutPresetManager.saveLastGoodSnapshot(shortcut);
            }
            if (shortcut != null && sessionStartTimeMs > 0L) {
                long durationMs = Math.max(0L, System.currentTimeMillis() - sessionStartTimeMs);
                int endBatt = readCurrentBatteryPercent();
                int battUsed = (sessionStartBatteryPct >= 0 && endBatt >= 0 && sessionStartBatteryPct >= endBatt)
                        ? (sessionStartBatteryPct - endBatt) : -1;
                float[] hudSummary = modernHud != null ? modernHud.getSessionSummary() : new float[] { -1f, -1f, -1f };
                com.zhao.pocketdeck.ui.handheld.HandheldSessionReport.save(
                        this,
                        shortcut.file.getPath(),
                        durationMs,
                        lastGuestExitStatus,
                        hudSummary[0],
                        hudSummary[1],
                        Math.round(hudSummary[2]),
                        battUsed
                );
            }

            preloaderDialog.closeOnUiThread();
            runOnUiThread(this::finishGameActivity);
        });
    }

    private int readCurrentBatteryPercent() {
        try {
            android.content.Intent batt = registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            if (batt != null) {
                int level = batt.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                int scale = Math.max(1, batt.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100));
                if (level >= 0) return Math.min(100, Math.max(0, Math.round(level * 100f / scale)));
            }
        } catch (Exception ignored) {}
        return -1;
    }

    private void finishGameActivity() {
        Uri referrer = getReferrer();
        boolean externalLaunch = referrer != null
                && "android-app".equals(referrer.getScheme())
                && referrer.getHost() != null
                && !getPackageName().equals(referrer.getHost());
        if (isTaskRoot()) {
            finishAndRemoveTask();
        } else if (externalLaunch) {
            // A singleTask launch can reuse a Ludashi task with MainActivity below it.
            moveTaskToBack(true);
            finish();
        } else {
            AppUtils.restartApplication(getApplicationContext());
        }
    }

    @Override
    protected void onDestroy() {
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID);
        unregisterGyroSensor();
        unregisterControllerHotplugWatcher();
        stopThermalFpsGovernor();
        if (gyroDisplayManager != null) {
            gyroDisplayManager.unregisterDisplayListener(gyroDisplayListener);
            gyroDisplayManager = null;
        }
        runtimeStatusProbeStopped = true;
        if (runtimeStatusProbeThread != null) runtimeStatusProbeThread.interrupt();
        if (winlatorLogcatLogger != null) {
            ProcessHelper.removeDebugCallback(winlatorLogcatLogger);
            winlatorLogcatLogger.stop();
            winlatorLogcatLogger = null;
        }
        if (taskManagerSidebar != null) taskManagerSidebar.stop();
        if (ownsPrefixLease && environment == null && container != null) {
            com.zhao.pocketdeck.core.ContainerSessionGate.stop(container.id);
            ownsPrefixLease = false;
        }
        if (ownsSteamSessionPause) {
            ownsSteamSessionPause = false;
            if (shortcut != null && !shortcut.getExtra("steamAppId").isEmpty()) {
                com.zhao.pocketdeck.steam.SteamSocial.closeGuest();
                com.zhao.pocketdeck.steam.SteamAchievements.stop();
            }
            com.zhao.pocketdeck.steam.SteamSession.endGame(getApplicationContext());
        }
        super.onDestroy();
    }

    @Override
    protected void onStop() {
        super.onStop();
        savePlaytimeData();
        handler.removeCallbacks(savePlaytimeRunnable);
    }

    private com.zhao.pocketdeck.ui.handheld.PocketDeckQuickPanel quickPanel;

    private com.zhao.pocketdeck.ui.handheld.PocketDeckQuickPanel getOrCreateQuickPanel() {
        if (quickPanel == null) {
            quickPanel = new com.zhao.pocketdeck.ui.handheld.PocketDeckQuickPanel(
                    this,
                    new com.zhao.pocketdeck.ui.handheld.PocketDeckQuickPanel.Host() {
                        @Override
                        public void onQuickFpsChanged(int limitFps, boolean thermalScaling) {
                            onFpsLimiterSettingsChanged(limitFps, thermalScaling);
                            if (shortcut != null) {
                                shortcut.putExtra("nativeFpsLimit", String.valueOf(limitFps));
                                shortcut.putExtra("nativeFpsLimiterEnabled", limitFps > 0 ? "1" : "0");
                                shortcut.putExtra(com.zhao.pocketdeck.ui.FpsLimiterControl.EXTRA_THERMAL_SCALING, thermalScaling ? "1" : "0");
                                shortcut.saveData();
                            } else if (container != null) {
                                container.putExtra("nativeFpsLimit", String.valueOf(limitFps));
                                container.putExtra("nativeFpsLimiterEnabled", limitFps > 0 ? "1" : "0");
                                container.putExtra(com.zhao.pocketdeck.ui.FpsLimiterControl.EXTRA_THERMAL_SCALING, thermalScaling ? "1" : "0");
                                container.saveData();
                            }
                        }

                        @Override
                        public int getQuickCurrentFpsLimit() {
                            return userBaseFpsLimit;
                        }

                        @Override
                        public boolean isQuickThermalScalingEnabled() {
                            return thermalFpsScalingEnabled;
                        }

                        @Override
                        public boolean isQuickDynamicRefreshEnabled() {
                            return !"0".equals(getGraphicsPreference("dynamicRefreshRate"));
                        }

                        @Override
                        public void onQuickSetDynamicRefreshEnabled(boolean enabled) {
                            persistActiveGameExtra("dynamicRefreshRate", enabled ? "1" : "0");
                            if (!enabled) {
                                boolean highRefresh = preferences != null && preferences.getBoolean("high_refresh_rate_mode", false);
                                float hz = highRefresh ? pickHighestRefreshRate() : 60f;
                                com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.applyWindowRefreshRate(XServerDisplayActivity.this, hz);
                                refreshRate = hz;
                                if (xServerView instanceof VulkanXServerView) {
                                    ((VulkanXServerView) xServerView).applyRefreshRateHint(hz);
                                }
                            } else {
                                lastAppliedEffectiveFpsLimit = Integer.MIN_VALUE;
                                applyEffectiveFpsLimitIfChanged(userBaseFpsLimit);
                            }
                        }

                        @Override
                        public String getQuickWineSyncMode() {
                            String raw = shortcut != null
                                    ? shortcut.getExtra("wineSyncMode", container != null ? container.getExtra("wineSyncMode", "auto") : "auto")
                                    : container != null ? container.getExtra("wineSyncMode", "auto") : "auto";
                            return (raw == null || raw.isEmpty()) ? "auto" : raw;
                        }

                        @Override
                        public void onQuickSetWineSyncMode(String mode) {
                            persistActiveGameExtra("wineSyncMode", mode);
                        }

                        @Override
                        public float[] getQuickHudSummary() {
                            return modernHud != null ? modernHud.getSessionSummary() : null;
                        }

                        @Override
                        public View getQuickBlurTargetView() {
                            return drawerLayout;
                        }

                        private VulkanRendererControls quickVk() {
                            return xServerView instanceof VulkanRendererControls
                                    ? (VulkanRendererControls) xServerView : null;
                        }

                        private void persistActiveGameExtra(String key, String value) {
                            putActiveGameExtra(key, value);
                            if (shortcut != null) shortcut.saveData();
                            else if (container != null) container.saveData();
                        }

                        @Override
                        public boolean isQuickVulkanControlsAvailable() {
                            return quickVk() != null;
                        }

                        @Override
                        public int getQuickFilterMode() {
                            int v = safeParseInt(getGraphicsPreference("graphicsFilterMode"));
                            return (v >= 2 && v <= 5) ? v : 0;
                        }

                        @Override
                        public void onQuickSetFilterMode(int mode) {
                            VulkanRendererControls vk = quickVk();
                            if (vk != null) vk.setFilterMode(mode);
                            persistActiveGameExtra("graphicsFilterMode", String.valueOf(mode));
                        }

                        @Override
                        public int getQuickPostFXMode() {
                            int v = safeParseInt(getGraphicsPreference("graphicsPostFXMode"));
                            return (v >= 0 && v <= 4) ? v : 0;
                        }

                        @Override
                        public void onQuickSetPostFXMode(int mode) {
                            VulkanRendererControls vk = quickVk();
                            if (vk != null) vk.setPostFXMode(mode);
                            persistActiveGameExtra("graphicsPostFXMode", String.valueOf(mode));
                        }

                        @Override
                        public int getQuickSharpness() {
                            String raw = getGraphicsPreference("graphicsSharpness");
                            try {
                                float v = Float.parseFloat(raw);
                                if (Float.isFinite(v)) return Math.round(Math.max(0f, Math.min(100f, v)));
                            } catch (Throwable ignored) {}
                            return 50;
                        }

                        @Override
                        public void onQuickSetSharpness(int percent, boolean isFinal) {
                            int clamped = Math.max(0, Math.min(100, percent));
                            VulkanRendererControls vk = quickVk();
                            if (vk != null) vk.setSharpness(clamped / 100f);
                            if (isFinal) persistActiveGameExtra("graphicsSharpness", String.valueOf(clamped));
                        }

                        @Override
                        public boolean isQuickFrameGenEnabled() {
                            VulkanRendererControls vk = quickVk();
                            if (vk != null) return vk.isFrameGenerationRequested() || vk.isFrameGenerationEnabled();
                            return "1".equals(getGraphicsPreference("frameGen"));
                        }

                        @Override
                        public void onQuickSetFrameGenEnabled(boolean enabled) {
                            VulkanRendererControls vk = quickVk();
                            if (vk == null) return;
                            if (enabled && !"wfg".equals(vk.getFrameGenerationEngine())
                                    && LosslessScaling.getStatus(XServerDisplayActivity.this, true) != LosslessScaling.STATUS_OK) {
                                AppUtils.showToast(XServerDisplayActivity.this, "LSFG 需要先导入有效的 Lossless.dll");
                                return;
                            }
                            if (vk.setFrameGenerationEnabled(enabled)) {
                                persistActiveGameExtra("frameGen", enabled ? "1" : "0");
                            }
                        }

                        @Override
                        public String getQuickFrameGenEngine() {
                            VulkanRendererControls vk = quickVk();
                            if (vk != null && vk.getFrameGenerationEngine() != null) {
                                return vk.getFrameGenerationEngine();
                            }
                            String saved = getGraphicsPreference("frameGenEngine");
                            return "wfg".equals(saved) ? "wfg" : "lsfg";
                        }

                        @Override
                        public void onQuickSetFrameGenEngine(String engine) {
                            VulkanRendererControls vk = quickVk();
                            if (vk == null) return;
                            String next = "wfg".equals(engine) ? "wfg" : "lsfg";
                            if (next.equals(vk.getFrameGenerationEngine())) return;
                            boolean wasEnabled = vk.isFrameGenerationRequested() || vk.isFrameGenerationEnabled();
                            if (wasEnabled && "lsfg".equals(next)
                                    && LosslessScaling.getStatus(XServerDisplayActivity.this, true) != LosslessScaling.STATUS_OK) {
                                AppUtils.showToast(XServerDisplayActivity.this, "LSFG 需要先导入有效的 Lossless.dll");
                                return;
                            }
                            if (wasEnabled) vk.setFrameGenerationEnabled(false);
                            vk.setFrameGenerationEngine(next);
                            if (wasEnabled) vk.setFrameGenerationEnabled(true);
                            persistActiveGameExtra("frameGenEngine", next);
                        }

                        @Override
                        public int getQuickFrameGenMultiplier() {
                            VulkanRendererControls vk = quickVk();
                            if (vk != null) return Math.max(2, Math.min(4, vk.getFrameGenerationMultiplier()));
                            int m = safeParseInt(getGraphicsPreference("frameGenMultiplier"));
                            return (m >= 2 && m <= 4) ? m : 2;
                        }

                        @Override
                        public void onQuickSetFrameGenMultiplier(int multiplier) {
                            int m = Math.max(2, Math.min(4, multiplier));
                            VulkanRendererControls vk = quickVk();
                            if (vk != null) {
                                vk.setFrameGenerationSettings(m, vk.getFrameGenerationTargetRate(), vk.getFrameGenerationFlowScale());
                            }
                            persistActiveGameExtra("frameGenMultiplier", String.valueOf(m));
                        }

                        @Override
                        public String getQuickSyncStatusLabel() {
                            return com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.getSyncStatusLabel();
                        }

                        @Override
                        public boolean isQuickHudEnabled() {
                            return modernHud != null && modernHud.isUserEnabled();
                        }

                        @Override
                        public void onQuickSetHudEnabled(boolean enabled) {
                            if (modernHud == null) return;
                            if (enabled) modernHud.enableByUser();
                            else modernHud.disableByUser();
                        }

                        @Override
                        public boolean isQuickTouchControlsVisible() {
                            return inputControlsView != null && inputControlsView.isShowTouchscreenControls();
                        }

                        @Override
                        public void onQuickSetTouchControlsVisible(boolean visible) {
                            if (inputControlsView == null) return;
                            inputControlsView.setShowTouchscreenControls(visible);
                            inputControlsView.invalidate();
                        }

                        @Override
                        public void onQuickToggleKeyboard() {
                            AppUtils.showKeyboard(XServerDisplayActivity.this);
                        }

                        @Override
                        public void onQuickResetControllers() {
                            if (winHandler != null) winHandler.releaseAllControllerInputs();
                        }

                        @Override
                        public void onQuickOpenInputControls() {
                            showInputControlsDialog();
                        }

                        @Override
                        public void onQuickOpenPlayers() {
                            showPlayersDialog();
                        }

                        @Override
                        public void onQuickOpenGyro() {
                            showGyroDialog();
                        }

                        @Override
                        public void onQuickOpenVibration() {
                            showVibrationDialog();
                        }

                        @Override
                        public void onQuickOpenControllerTest() {
                            showControllerTestDialog();
                        }

                        @Override
                        public void onQuickOpenFullDrawer() {
                            if (drawerLayout != null) drawerLayout.openDrawer(GravityCompat.START);
                        }

                        @Override
                        public void onQuickExitGame() {
                            exit();
                        }
                    }
            );
        }
        return quickPanel;
    }

    @Override
    public void onBackPressed() {
        if (environment != null && drawerLayout != null) {
            if (!drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.openDrawer(GravityCompat.START);
            } else {
                drawerLayout.closeDrawers();
            }
        }
    }

    // ---- Gyro (motion aim) — ported from Bannerlator (GPL-3.0) -------------------------------------

    // Resolves sensors once. The listener is registered by applyGyroConfig, after the container (and
    // so the gyro config) is known; onResume re-registers it, onPause drops it.
    private void initGyroSensors() {
        if (sensorManager == null)
            sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
            // Orientation mode: game rotation vector first (no magnetometer, so a magnetic case can't
            // drag the aim), plain rotation vector as the fallback, null when the device has neither.
            gyroRotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
            if (gyroRotationSensor == null)
                gyroRotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        }
        Log.i("XServerGyro", "Gyroscope sensor " + (gyroSensor != null ? "found: " + gyroSensor.getName() : "not available"));
        Log.i("XServerGyro", "Rotation-vector sensor " + (gyroRotationSensor != null ? "found: " + gyroRotationSensor.getName() : "not available"));
        refreshCachedDisplayRotation();
        if (gyroDisplayManager == null && (gyroSensor != null || gyroRotationSensor != null)) {
            gyroDisplayManager = (android.hardware.display.DisplayManager) getSystemService(DISPLAY_SERVICE);
            if (gyroDisplayManager != null)
                gyroDisplayManager.registerDisplayListener(gyroDisplayListener, handler);
        }
    }

    // Resolves the whole gyro config ONCE and pushes it into WinHandler in a single call.
    // enabled/target/activator/mode/sensitivity/invert are per-game (the shortcut extra wins, else the
    // container value); deadzone/smoothing are container-only (they describe the hand and device).
    private void applyGyroConfig() {
        if (winHandler == null || container == null) return;
        boolean gyroOn = container.isGyroEnabled();
        int gyroTarget = container.getGyroTarget();
        int gyroActivator = container.getGyroActivator();
        int gyroActivationMode = container.getGyroActivationMode();
        int gyroMode = container.getGyroMode();
        float gyroSensitivity = container.getGyroSensitivity();
        boolean gyroInvertX = container.isGyroInvertX();
        boolean gyroInvertY = container.isGyroInvertY();
        if (shortcut != null) {
            gyroOn = shortcut.getExtra("gyroEnabled", gyroOn ? "1" : "0").equals("1");
            gyroInvertX = shortcut.getExtra("gyroInvertX", gyroInvertX ? "1" : "0").equals("1");
            gyroInvertY = shortcut.getExtra("gyroInvertY", gyroInvertY ? "1" : "0").equals("1");
            try {
                gyroTarget = Integer.parseInt(shortcut.getExtra("gyroTarget", String.valueOf(gyroTarget)));
                gyroActivator = Integer.parseInt(shortcut.getExtra("gyroActivator", String.valueOf(gyroActivator)));
                gyroActivationMode = Integer.parseInt(shortcut.getExtra("gyroActivationMode", String.valueOf(gyroActivationMode)));
                gyroMode = Integer.parseInt(shortcut.getExtra("gyroMode", String.valueOf(gyroMode)));
            } catch (NumberFormatException e) {}
            try {
                gyroSensitivity = Float.parseFloat(shortcut.getExtra("gyroSensitivity", String.valueOf(gyroSensitivity)));
            } catch (NumberFormatException e) {}
        }
        // Orientation mode needs a rotation-vector sensor this device may not have: run rate mode, but
        // don't rewrite the stored choice.
        if (gyroMode == WinHandler.GYRO_MODE_ORIENTATION && gyroRotationSensor == null) {
            Log.i("XServerGyro", "Gyro orientation mode requested but no rotation-vector sensor — running rate mode");
            gyroMode = WinHandler.GYRO_MODE_RATE;
        }
        winHandler.applyGyroTuning(gyroOn, gyroTarget, gyroActivator, gyroActivationMode, gyroMode,
                gyroSensitivity, container.getGyroDeadzone(), container.getGyroSmoothing(), gyroInvertX, gyroInvertY);
        reloadGyroBias();
        registerGyroSensor();
    }

    // Re-reads the calibration bias from the global prefs. GyroCalibrator honours a device stamp, so a
    // bias restored from another phone comes back 0.
    private void reloadGyroBias() {
        if (winHandler == null || gyroSensor == null) return;
        float[] bias = new float[2];
        GyroCalibrator.loadBias(this, bias);
        winHandler.setGyroBias(bias[0], bias[1]);
    }

    // Idempotent; a no-op without a sensor or while the gyro is switched off (no battery drain).
    // Rate mode registers the gyroscope, orientation mode the rotation vector. The early-out compares
    // the sensor TYPE so a mid-session mode change actually swaps the sensor.
    private static final int GYRO_SAMPLING_PERIOD_US = 5000;

    private void registerGyroSensor() {
        if (sensorManager == null || winHandler == null) return;
        if (!winHandler.isGyroEnabled()) {
            unregisterGyroSensor();
            return;
        }
        boolean orientationMode = winHandler.getGyroMode() == WinHandler.GYRO_MODE_ORIENTATION
                && gyroRotationSensor != null;
        Sensor sensor = orientationMode ? gyroRotationSensor : gyroSensor;
        if (sensor == null) return;
        if (gyroListenerRegistered && registeredGyroSensorType == sensor.getType()) return;
        if (gyroListenerRegistered) sensorManager.unregisterListener(gyroListener);
        if (gyroSensorThread == null) {
            gyroSensorThread = new android.os.HandlerThread("WinlatorGyro", android.os.Process.THREAD_PRIORITY_DISPLAY);
            gyroSensorThread.start();
            gyroSensorHandler = new Handler(gyroSensorThread.getLooper());
        }
        // 200 Hz (5 ms) instead of SENSOR_DELAY_GAME's ~50 Hz: up to 15 ms less aim latency. WinHandler
        // scales its filtering by the real sample interval, so the feel does not change.
        sensorManager.registerListener(gyroListener, sensor, GYRO_SAMPLING_PERIOD_US, gyroSensorHandler);
        gyroListenerRegistered = true;
        registeredGyroSensorType = sensor.getType();
        winHandler.resetGyroRuntimeState();
    }

    private void unregisterGyroSensor() {
        if (sensorManager != null && gyroListenerRegistered) {
            sensorManager.unregisterListener(gyroListener);
            gyroListenerRegistered = false;
            registeredGyroSensorType = -1;
            // With the listener gone nothing arrives to un-latch a toggled-on gyro, so clear it here or the
            // overlay would stay frozen into the last gamepad state the game saw.
            if (winHandler != null) winHandler.resetGyroRuntimeState();
        }
        if (gyroSensorThread != null) {
            gyroSensorThread.quitSafely();
            gyroSensorThread = null;
            gyroSensorHandler = null;
        }
    }

    // Rate samples are raw device axes. Bannerlator's mapping (x -> stick X, y -> stick Y) is the one
    // for ROTATION_90 (the usual sensorLandscape pose); the other rotations are mapped onto it so
    // flipping the phone to the other landscape side doesn't invert the aim.
    private void dispatchGyroRate(float gx, float gy) {
        switch (cachedDisplayRotation) {
            case Surface.ROTATION_0:
                winHandler.updateGyroData(-gy, gx);
                break;
            case Surface.ROTATION_180:
                winHandler.updateGyroData(gy, -gx);
                break;
            case Surface.ROTATION_270:
                winHandler.updateGyroData(-gx, -gy);
                break;
            default:
                winHandler.updateGyroData(gx, gy);
                break;
        }
    }

    // Rotation-vector sample -> yaw/pitch in radians, remapped so the axes follow the SCREEN.
    private void computeGyroOrientation(float[] rotationVector) {
        if (winHandler == null) return;
        // Some Samsung builds hand out 5+ components and getRotationMatrixFromVector then throws.
        float[] vector = rotationVector;
        if (rotationVector.length > 4) {
            System.arraycopy(rotationVector, 0, gyroRotationVector, 0, 4);
            vector = gyroRotationVector;
        }
        SensorManager.getRotationMatrixFromVector(gyroRotationMatrix, vector);
        int axisX = SensorManager.AXIS_X;
        int axisY = SensorManager.AXIS_Y;
        switch (cachedDisplayRotation) {
            case Surface.ROTATION_90:
                axisX = SensorManager.AXIS_Y;
                axisY = SensorManager.AXIS_MINUS_X;
                break;
            case Surface.ROTATION_180:
                axisX = SensorManager.AXIS_MINUS_X;
                axisY = SensorManager.AXIS_MINUS_Y;
                break;
            case Surface.ROTATION_270:
                axisX = SensorManager.AXIS_MINUS_Y;
                axisY = SensorManager.AXIS_X;
                break;
            default:
                break;
        }
        SensorManager.remapCoordinateSystem(gyroRotationMatrix, axisX, axisY, gyroRemappedMatrix);
        SensorManager.getOrientation(gyroRemappedMatrix, gyroOrientationAngles);
        winHandler.updateGyroOrientation(gyroOrientationAngles[0], gyroOrientationAngles[1]);
    }

    // Refreshed on rotation events only — never from the sample path (it's a binder call).
    private void refreshCachedDisplayRotation() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.view.Display display = getDisplay();
                if (display != null) {
                    cachedDisplayRotation = display.getRotation();
                    return;
                }
            }
            cachedDisplayRotation = getWindowManager().getDefaultDisplay().getRotation();
        }
        catch (Exception e) {
            // Keep the previous value; a stale remap beats a crashed activity.
        }
    }

    // Per-game settings go to the shortcut when the game was launched from one, otherwise the
    // container — the same keys applyGyroConfig reads back.
    private void persistControllerExtra(String key, String value) {
        if (shortcut != null) {
            shortcut.putExtra(key, value);
            shortcut.saveData();
        }
        else if (container != null) {
            container.putExtra(key, value);
            container.saveData();
        }
    }

    // Deadzone/smoothing describe the hand and the device, so they always live on the container.
    private void persistControllerContainerExtra(String key, String value) {
        if (container == null) return;
        container.putExtra(key, value);
        container.saveData();
    }

    private int uiDp(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private TextView uiLabel(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setPadding(0, uiDp(10), 0, uiDp(2));
        return tv;
    }

    private Spinner uiSpinner(Context context, int arrayRes, int selection,
                                java.util.function.IntConsumer onSelected) {
        Spinner spinner = new Spinner(context);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(context, arrayRes,
                android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0, Math.min(selection, adapter.getCount() - 1)), false);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean first = true;
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // Spinner fires once on layout for the initial selection — skip that one.
                if (first) { first = false; if (position == selection) return; }
                onSelected.accept(position);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        return spinner;
    }

    // A float slider: `steps` discrete positions between min and max, label shows the live value.
    private android.widget.SeekBar uiSlider(Context context, LinearLayout parent, String title,
                                              float min, float max, int steps, float value,
                                              java.util.function.Consumer<Float> onChange,
                                              java.util.function.Consumer<Float> onCommit) {
        TextView label = uiLabel(context, title);
        parent.addView(label);
        android.widget.SeekBar seekBar = new android.widget.SeekBar(context);
        seekBar.setMax(steps);
        int progress = Math.round((value - min) / (max - min) * steps);
        seekBar.setProgress(Math.max(0, Math.min(steps, progress)));
        label.setText(String.format(java.util.Locale.US, "%s: %.2f", title, value));
        seekBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            private float current(android.widget.SeekBar sb) {
                return min + (max - min) * sb.getProgress() / (float) steps;
            }
            @Override
            public void onProgressChanged(android.widget.SeekBar sb, int p, boolean fromUser) {
                float v = current(sb);
                label.setText(String.format(java.util.Locale.US, "%s: %.2f", title, v));
                if (fromUser) onChange.accept(v);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {}
            @Override
            public void onStopTrackingTouch(android.widget.SeekBar sb) {
                onCommit.accept(current(sb));
            }
        });
        parent.addView(seekBar);
        return seekBar;
    }

    private void showGyroDialog() {
        if (winHandler == null)
            return;
        final Context context = this;

        if (gyroSensor == null && gyroRotationSensor == null) {
            new androidx.appcompat.app.AlertDialog.Builder(context)
                    .setTitle(R.string.gyroscope)
                    .setMessage(R.string.gyro_not_available)
                    .setPositiveButton(R.string.ok, null)
                    .show();
            return;
        }

        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(uiDp(20), uiDp(8), uiDp(20), uiDp(8));
        scroll.addView(root);

        Switch swEnabled = new Switch(context);
        swEnabled.setText(R.string.gyro_enable);
        swEnabled.setChecked(winHandler.isGyroEnabled());
        swEnabled.setOnCheckedChangeListener((b, checked) -> {
            winHandler.setGyroEnabled(checked);
            persistControllerExtra("gyroEnabled", checked ? "1" : "0");
            registerGyroSensor();
        });
        root.addView(swEnabled);

        root.addView(uiLabel(context, getString(R.string.gyro_target)));
        final Spinner[] modeSpinner = new Spinner[1];
        root.addView(uiSpinner(context, R.array.gyro_target_entries, winHandler.getGyroTarget(), pos -> {
            winHandler.setGyroTarget(pos);
            persistControllerExtra("gyroTarget", String.valueOf(pos));
            // The mouse target forces rate mode (see WinHandler.sanitizeGyroMode); reflect that.
            if (modeSpinner[0] != null) {
                modeSpinner[0].setSelection(winHandler.getGyroMode(), false);
                modeSpinner[0].setEnabled(pos != WinHandler.GYRO_TARGET_MOUSE && gyroRotationSensor != null);
            }
            registerGyroSensor();
        }));

        root.addView(uiLabel(context, getString(R.string.gyro_mode)));
        modeSpinner[0] = uiSpinner(context, R.array.gyro_mode_entries, winHandler.getGyroMode(), pos -> {
            winHandler.setGyroMode(pos);
            persistControllerExtra("gyroMode", String.valueOf(winHandler.getGyroMode()));
            registerGyroSensor();
        });
        modeSpinner[0].setEnabled(winHandler.getGyroTarget() != WinHandler.GYRO_TARGET_MOUSE
                && gyroRotationSensor != null);
        root.addView(modeSpinner[0]);

        root.addView(uiLabel(context, getString(R.string.gyro_activator)));
        root.addView(uiSpinner(context, R.array.gyro_activator_entries, winHandler.getGyroActivator(), pos -> {
            winHandler.setGyroActivator(pos);
            persistControllerExtra("gyroActivator", String.valueOf(pos));
        }));

        root.addView(uiLabel(context, getString(R.string.gyro_activation_mode)));
        root.addView(uiSpinner(context, R.array.gyro_activation_mode_entries, winHandler.getGyroActivationMode(), pos -> {
            winHandler.setGyroActivationMode(pos);
            persistControllerExtra("gyroActivationMode", String.valueOf(pos));
        }));

        uiSlider(context, root, getString(R.string.gyro_sensitivity), 0.1f, 10.0f, 99,
                winHandler.getGyroSensitivity(),
                v -> winHandler.setGyroSensitivity(v),
                v -> persistControllerExtra("gyroSensitivity", String.valueOf(winHandler.getGyroSensitivity())));
        uiSlider(context, root, getString(R.string.gyro_deadzone), 0.0f, 0.5f, 50,
                winHandler.getGyroDeadzone(),
                v -> winHandler.setGyroDeadzone(v),
                v -> persistControllerContainerExtra("gyroDeadzone", String.valueOf(winHandler.getGyroDeadzone())));
        uiSlider(context, root, getString(R.string.gyro_smoothing), 0.0f, 0.95f, 19,
                winHandler.getGyroSmoothing(),
                v -> winHandler.setGyroSmoothing(v),
                v -> persistControllerContainerExtra("gyroSmoothing", String.valueOf(winHandler.getGyroSmoothing())));

        CheckBox cbInvertX = new CheckBox(context);
        cbInvertX.setText(R.string.gyro_invert_x);
        cbInvertX.setChecked(winHandler.isGyroInvertX());
        cbInvertX.setOnCheckedChangeListener((b, checked) -> {
            winHandler.setGyroInvertX(checked);
            persistControllerExtra("gyroInvertX", checked ? "1" : "0");
        });
        root.addView(cbInvertX);

        CheckBox cbInvertY = new CheckBox(context);
        cbInvertY.setText(R.string.gyro_invert_y);
        cbInvertY.setChecked(winHandler.isGyroInvertY());
        cbInvertY.setOnCheckedChangeListener((b, checked) -> {
            winHandler.setGyroInvertY(checked);
            persistControllerExtra("gyroInvertY", checked ? "1" : "0");
        });
        root.addView(cbInvertY);

        android.widget.Button btRecenter = new android.widget.Button(context);
        btRecenter.setText(R.string.gyro_recenter);
        btRecenter.setOnClickListener(v -> {
            winHandler.recenterGyroOrientation();
            Toast.makeText(context, R.string.gyro_recentered, Toast.LENGTH_SHORT).show();
        });
        root.addView(btRecenter);

        TextView calibrationStatus = uiLabel(context, getString(GyroCalibrator.isCalibrated(context)
                ? R.string.gyro_calibrated : R.string.gyro_not_calibrated));
        android.widget.Button btCalibrate = new android.widget.Button(context);
        btCalibrate.setText(R.string.gyro_calibrate);
        btCalibrate.setEnabled(gyroSensor != null);
        btCalibrate.setOnClickListener(v -> {
            btCalibrate.setEnabled(false);
            calibrationStatus.setText(R.string.gyro_calibrating);
            // The game's own listener would keep injecting while the user holds still; drop it for
            // the duration of the pass and put it back afterwards.
            unregisterGyroSensor();
            GyroCalibrator.calibrate(context, result -> {
                btCalibrate.setEnabled(true);
                if (result instanceof GyroCalibrator.Result.Success) {
                    calibrationStatus.setText(R.string.gyro_calibrated);
                    reloadGyroBias();
                }
                else if (result == GyroCalibrator.Result.Moved.INSTANCE) {
                    calibrationStatus.setText(R.string.gyro_calibration_moved);
                }
                else {
                    calibrationStatus.setText(R.string.gyro_calibration_failed);
                }
                registerGyroSensor();
                return kotlin.Unit.INSTANCE;
            });
        });
        root.addView(calibrationStatus);
        root.addView(btCalibrate);

        android.widget.Button btClearCalibration = new android.widget.Button(context);
        btClearCalibration.setText(R.string.gyro_clear_calibration);
        btClearCalibration.setOnClickListener(v -> {
            GyroCalibrator.clearBias(context);
            winHandler.setGyroBias(0.0f, 0.0f);
            calibrationStatus.setText(R.string.gyro_not_calibrated);
        });
        root.addView(btClearCalibration);

        TextView hint = uiLabel(context, getString(R.string.gyro_hint));
        hint.setTextSize(12);
        root.addView(hint);

        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.gyroscope)
                .setView(scroll)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private boolean ownsPrefixLease;
    // ---- Controller settings resolution (ported from Bannerlator) ---------------------------------
    // Per-game value (shortcut extra) when launched from a shortcut, else the container's value.
    private String resolvedControllerExtra(String key, String containerValue) {
        return shortcut != null ? shortcut.getExtra(key, containerValue) : containerValue;
    }

    private int resolvedControllerInt(String key, int containerValue) {
        try {
            return Integer.parseInt(resolvedControllerExtra(key, String.valueOf(containerValue)));
        } catch (NumberFormatException e) {
            return containerValue;
        }
    }

    private int resolvedVibrationMode() {
        return resolvedControllerInt("vibrationMode", container.getVibrationMode());
    }

    private int resolvedVibrationIntensity() {
        return Math.max(0, Math.min(100, resolvedControllerInt("vibrationIntensity", container.getVibrationIntensity())));
    }

    private int resolvedRumbleMotors() {
        Integer fromShortcut = shortcut != null
                ? com.zhao.pocketdeck.core.RumbleMotors.parse(shortcut.getExtra(com.zhao.pocketdeck.core.RumbleMotors.EXTRA, "")) : null;
        return fromShortcut != null ? fromShortcut : container.getRumbleMotors();
    }

    // Pushes the resolved controller configuration into WinHandler once the container is known.
    private void applyControllerConfig() {
        if (winHandler == null || container == null) return;
        winHandler.setVibrationTuning(resolvedVibrationMode(), resolvedVibrationIntensity());
        winHandler.setRumbleMotors(resolvedRumbleMotors());
        // Auto-hide implies YIELD: a connecting pad takes the on-screen pad's slot so the overlay can hide.
        winHandler.setOnScreenControllerMode(resolvedAutoHideControlsOnPad()
                ? Container.ON_SCREEN_MODE_YIELD : resolvedOnScreenControllerMode());
        winHandler.setAlwaysOnVirtualGamepad(resolvedAlwaysOnVirtualGamepad());
        winHandler.setDisconnectDebounceMs(resolvedDisconnectDebounceMs());
        winHandler.setOnPhysicalDisconnectCallback(this::handlePhysicalControllerDisconnect);
        registerControllerHotplugWatcher();
        Log.i("XServerDisplayActivity", "Rumble motors: "
                + com.zhao.pocketdeck.core.RumbleMotors.label(winHandler.getRumbleMotors()) + " ("
                + com.zhao.pocketdeck.core.RumbleMotors.deviceNote() + ")");
    }

    // ---- Controller settings API ----
    // One place that applies AND persists each controller setting. The unified Controller panel in
    // the sidebar (ui/ControllerPanel.kt) and the legacy dialogs both go through these, so a value
    // changed in either is applied to WinHandler live and saved per game (or container) the same way.

    public boolean ctlHasGyroSensor() { return gyroSensor != null || gyroRotationSensor != null; }
    public boolean ctlHasRotationSensor() { return gyroRotationSensor != null; }
    public boolean ctlHasRateSensor() { return gyroSensor != null; }

    public void ctlSetGyroEnabled(boolean enabled) {
        if (winHandler == null) return;
        winHandler.setGyroEnabled(enabled);
        persistControllerExtra("gyroEnabled", enabled ? "1" : "0");
        registerGyroSensor();
    }

    public void ctlSetGyroTarget(int target) {
        if (winHandler == null) return;
        winHandler.setGyroTarget(target);
        persistControllerExtra("gyroTarget", String.valueOf(target));
        persistControllerExtra("gyroMode", String.valueOf(winHandler.getGyroMode()));
        registerGyroSensor();
    }

    public void ctlSetGyroMode(int mode) {
        if (winHandler == null) return;
        winHandler.setGyroMode(mode);
        persistControllerExtra("gyroMode", String.valueOf(winHandler.getGyroMode()));
        registerGyroSensor();
    }

    public void ctlSetGyroActivator(int activator) {
        if (winHandler == null) return;
        winHandler.setGyroActivator(activator);
        persistControllerExtra("gyroActivator", String.valueOf(activator));
    }

    public void ctlSetGyroActivationMode(int mode) {
        if (winHandler == null) return;
        winHandler.setGyroActivationMode(mode);
        persistControllerExtra("gyroActivationMode", String.valueOf(mode));
    }

    /** persist=false while a slider is being dragged; true once on release. */
    public void ctlSetGyroSensitivity(float value, boolean persist) {
        if (winHandler == null) return;
        winHandler.setGyroSensitivity(value);
        if (persist) persistControllerExtra("gyroSensitivity", String.valueOf(winHandler.getGyroSensitivity()));
    }

    public void ctlSetGyroDeadzone(float value, boolean persist) {
        if (winHandler == null) return;
        winHandler.setGyroDeadzone(value);
        if (persist) persistControllerContainerExtra("gyroDeadzone", String.valueOf(winHandler.getGyroDeadzone()));
    }

    public void ctlSetGyroSmoothing(float value, boolean persist) {
        if (winHandler == null) return;
        winHandler.setGyroSmoothing(value);
        if (persist) persistControllerContainerExtra("gyroSmoothing", String.valueOf(winHandler.getGyroSmoothing()));
    }

    public void ctlSetGyroInvertX(boolean invert) {
        if (winHandler == null) return;
        winHandler.setGyroInvertX(invert);
        persistControllerExtra("gyroInvertX", invert ? "1" : "0");
    }

    public void ctlSetGyroInvertY(boolean invert) {
        if (winHandler == null) return;
        winHandler.setGyroInvertY(invert);
        persistControllerExtra("gyroInvertY", invert ? "1" : "0");
    }

    public void ctlRecenterGyro() {
        if (winHandler != null) winHandler.recenterGyroOrientation();
    }

    public boolean ctlIsGyroCalibrated() { return GyroCalibrator.isCalibrated(this); }

    /** Runs a calibration pass; onDone gets 0 = success, 1 = the device moved, 2 = failed. */
    public void ctlCalibrateGyro(java.util.function.IntConsumer onDone) {
        if (gyroSensor == null) { onDone.accept(2); return; }
        // The game's own listener would keep injecting while the user holds still; drop it for the
        // duration of the pass and put it back afterwards.
        unregisterGyroSensor();
        GyroCalibrator.calibrate(this, result -> {
            int code;
            if (result instanceof GyroCalibrator.Result.Success) { reloadGyroBias(); code = 0; }
            else if (result == GyroCalibrator.Result.Moved.INSTANCE) code = 1;
            else code = 2;
            registerGyroSensor();
            onDone.accept(code);
            return kotlin.Unit.INSTANCE;
        });
    }

    public void ctlClearGyroCalibration() {
        GyroCalibrator.clearBias(this);
        if (winHandler != null) winHandler.setGyroBias(0.0f, 0.0f);
    }

    public void ctlSetVibrationMaster(boolean enabled) {
        if (winHandler != null) winHandler.setVibrationMasterEnabled(enabled);
    }

    public void ctlSetVibrationMode(int mode) {
        if (winHandler == null) return;
        winHandler.setVibrationTuning(mode, winHandler.getVibrationIntensity());
        persistControllerExtra("vibrationMode", String.valueOf(winHandler.getVibrationMode()));
    }

    public void ctlSetVibrationIntensity(int percent, boolean persist) {
        if (winHandler == null) return;
        winHandler.setVibrationTuning(winHandler.getVibrationMode(), percent);
        if (persist) persistControllerExtra("vibrationIntensity", String.valueOf(winHandler.getVibrationIntensity()));
    }

    public void ctlSetRumbleMotors(int motors) {
        if (winHandler == null) return;
        winHandler.setRumbleMotors(motors);
        persistControllerExtra(com.zhao.pocketdeck.core.RumbleMotors.EXTRA, String.valueOf(winHandler.getRumbleMotors()));
    }

    public void ctlSetPlayerSlot(String descriptor, int desiredSlot) {
        if (winHandler == null) return;
        winHandler.setDeviceSlotAssignment(descriptor, desiredSlot);
        persistControllerSlotOverrides();
        updateAutoHideForControllers();
    }

    public int ctlOnScreenControllerMode() { return resolvedOnScreenControllerMode(); }
    public boolean ctlAutoHideControlsOnPad() { return resolvedAutoHideControlsOnPad(); }

    public void ctlSetOnScreenControllerMode(int mode) {
        if (winHandler == null) return;
        persistControllerExtra("onScreenControllerMode", String.valueOf(mode));
        winHandler.setOnScreenControllerMode(resolvedAutoHideControlsOnPad() ? Container.ON_SCREEN_MODE_YIELD : mode);
    }

    public void ctlSetAutoHideControlsOnPad(boolean enabled) {
        if (winHandler == null) return;
        persistControllerExtra("autoHideControlsOnPad", enabled ? "1" : "0");
        winHandler.setOnScreenControllerMode(enabled ? Container.ON_SCREEN_MODE_YIELD : resolvedOnScreenControllerMode());
        updateAutoHideForControllers();
    }

    public boolean ctlAlwaysOnVirtualGamepad() { return resolvedAlwaysOnVirtualGamepad(); }

    public void ctlSetAlwaysOnVirtualGamepad(boolean enabled) {
        if (winHandler == null) return;
        persistControllerExtra("alwaysOnVirtualGamepad", enabled ? "1" : "0");
        winHandler.setAlwaysOnVirtualGamepad(enabled);
    }

    public boolean ctlAutoPauseOnPadDisconnect() { return resolvedAutoPauseOnPadDisconnect(); }

    public void ctlSetAutoPauseOnPadDisconnect(boolean enabled) {
        persistControllerExtra("autoPauseOnPadDisconnect", enabled ? "1" : "0");
    }

    public int ctlDisconnectDebounceMs() { return resolvedDisconnectDebounceMs(); }

    public void ctlSetDisconnectDebounceMs(int debounceMs) {
        int clamped = Math.max(100, Math.min(3000, debounceMs));
        persistControllerExtra("controllerDisconnectDebounceMs", String.valueOf(clamped));
        if (winHandler != null) winHandler.setDisconnectDebounceMs(clamped);
    }

    public void ctlResetInput() {
        if (winHandler == null) return;
        winHandler.resetInputPipeline();
        updateAutoHideForControllers();
    }

    public int ctlMenuButtonKeyCode() { return menuButtonKeyCode(); }

    public void ctlSetMenuButtonKeyCode(int keyCode) {
        if (preferences != null) preferences.edit().putInt(PREF_MENU_BUTTON, keyCode).apply();
    }

    // ---- BANNERIN pad settings (ported from Bannerlator) --------------------------------------------
    // Identity and DirectInput vibration are read when a pad is opened, so a change reconnects the
    // pads (the game sees them unplugged and plugged back in). Stick updates apply live. Direct XInput
    // installs DLLs into the prefix, so it applies from the next launch.

    public String ctlControllerIdentity() {
        return com.zhao.pocketdeck.core.ControllerIdentity.effective(container, shortcut);
    }

    public boolean ctlControllerIdentityFromEnv() {
        String src = com.zhao.pocketdeck.core.ControllerIdentity.source(container, shortcut);
        return src != null && src.contains("env");
    }

    public java.util.List<com.zhao.pocketdeck.core.ControllerIdentity.Identity> ctlControllerIdentityChoices() {
        return com.zhao.pocketdeck.core.ControllerIdentity.wineChoices();
    }

    public void ctlSetControllerIdentity(String identity) {
        String v = com.zhao.pocketdeck.core.ControllerIdentity.forWine(identity);
        persistControllerExtra(com.zhao.pocketdeck.core.ControllerIdentity.EXTRA, v);
        com.zhao.pocketdeck.core.BannerinSessionControl.writeSlotIdentities(ctlControllerIdentity());
        ctlResetInput();
    }

    public boolean ctlDInputVibration() {
        return com.zhao.pocketdeck.core.DInputVibration.effective(container, shortcut);
    }

    public boolean ctlDInputVibrationFromEnv() {
        return com.zhao.pocketdeck.core.DInputVibration.envOverride(container, shortcut) != null;
    }

    public void ctlSetDInputVibration(boolean on) {
        persistControllerExtra(com.zhao.pocketdeck.core.DInputVibration.EXTRA, on ? "1" : "0");
        com.zhao.pocketdeck.core.BannerinSessionControl.writeFfMode(
                com.zhao.pocketdeck.core.DInputVibration.forGame(container, shortcut));
        ctlResetInput();
    }

    public com.zhao.pocketdeck.core.StickPacing ctlStickPacing() {
        return com.zhao.pocketdeck.core.StickPacing.forGame(container, shortcut);
    }

    public boolean ctlStickPacingFromEnv() {
        return com.zhao.pocketdeck.core.StickPacing.envOverrides(container, shortcut);
    }

    public void ctlSetStickPacing(com.zhao.pocketdeck.core.StickPacing pacing) {
        persistControllerExtra(com.zhao.pocketdeck.core.StickPacing.EXTRA, pacing.format());
        com.zhao.pocketdeck.core.BannerinXInput.LaunchControl bx =
                com.zhao.pocketdeck.core.BannerinXInput.launchControlMode(bxinputSync, false);
        com.zhao.pocketdeck.core.BannerinSessionControl.writeSessionControl(ctlStickPacing(),
                bx.xinputMode, bx.xinputFlags, ctlStickPacingFromEnv());
    }

    public boolean ctlDirectXInput() {
        return com.zhao.pocketdeck.core.BannerinXInput.effective(container, shortcut);
    }

    /** Whether this build carries the BANNERIN-XInput DLLs at all. */
    public boolean ctlDirectXInputAvailable() {
        return !com.zhao.pocketdeck.core.BannerinXInput.bundledShas(this).isEmpty();
    }

    /** Whether Direct XInput is running in this session (the DLLs were installed at launch). */
    public boolean ctlDirectXInputActive() {
        com.zhao.pocketdeck.core.BannerinXInput.Result sync = bxinputSync;
        return sync != null && sync.installed && sync.directOn;
    }

    public void ctlSetDirectXInput(boolean on) {
        persistControllerExtra(com.zhao.pocketdeck.core.BannerinXInput.EXTRA_KEY, on ? "1" : "0");
    }

    public void ctlOpenControllerTest() {
        if (drawerLayout != null) drawerLayout.closeDrawers();
        showControllerTestDialog();
    }

    // ---- Player slots (ported from Bannerlator) ----

    private String resolvedControllerSlotOverridesJson() {
        String fallback = container != null ? container.getControllerSlotOverrides() : "{}";
        if (shortcut == null) return fallback;
        return shortcut.getExtra("controllerSlotOverrides", fallback);
    }

    private int resolvedOnScreenControllerMode() {
        int fallback = container != null ? container.getOnScreenControllerMode() : Container.ON_SCREEN_MODE_DEFAULT;
        int v = resolvedControllerInt("onScreenControllerMode", fallback);
        return (v < Container.ON_SCREEN_MODE_KEEP || v > Container.ON_SCREEN_MODE_SHARE) ? fallback : v;
    }

    private boolean resolvedAutoHideControlsOnPad() {
        boolean fallback = container != null && container.isAutoHideControlsOnPad();
        return "1".equals(resolvedControllerExtra("autoHideControlsOnPad", fallback ? "1" : "0"));
    }

    private boolean resolvedAlwaysOnVirtualGamepad() {
        return "1".equals(resolvedControllerExtra("alwaysOnVirtualGamepad", "0"));
    }

    private boolean resolvedAutoPauseOnPadDisconnect() {
        return "1".equals(resolvedControllerExtra("autoPauseOnPadDisconnect", "0"));
    }

    private int resolvedDisconnectDebounceMs() {
        int val = resolvedControllerInt("controllerDisconnectDebounceMs", 400);
        return Math.max(100, Math.min(3000, val));
    }

    private void handlePhysicalControllerDisconnect() {
        if (!resolvedAutoPauseOnPadDisconnect() || isPaused || exiting.get() || isFinishing()) return;
        runOnUiThread(() -> {
            if (!isPaused && !exiting.get() && !isFinishing()) {
                setGamePaused(true);
                AppUtils.showToast(this, getString(R.string.players_auto_pause_disconnect));
            }
        });
    }

    private void setGamePaused(boolean pause) {
        if (pause == isPaused) return;
        if (pause) {
            ProcessHelper.pauseAllWineProcesses();
            if (pauseIconView != null) pauseIconView.setImageResource(R.drawable.icon_play);
        } else {
            ProcessHelper.resumeAllWineProcesses();
            if (pauseIconView != null) pauseIconView.setImageResource(R.drawable.icon_pause);
        }
        isPaused = pause;
    }

    // ---- Smart thermal FPS scaling (reuses CPUStatus + battery temp + FpsLimiterControl) ----
    private static final long THERMAL_CHECK_INTERVAL_MS = 10000L;
    private final com.zhao.pocketdeck.core.ThermalFpsGovernor thermalFpsGovernor =
            new com.zhao.pocketdeck.core.ThermalFpsGovernor();
    private boolean thermalFpsScalingEnabled = false;
    private int userBaseFpsLimit = 0;
    private int lastAppliedEffectiveFpsLimit = Integer.MIN_VALUE;
    private final Runnable thermalCheckRunnable = this::tickThermalFpsGovernor;

    public void onFpsLimiterSettingsChanged(int baseLimitFps, boolean thermalScalingEnabled) {
        this.userBaseFpsLimit = Math.max(0, baseLimitFps);
        this.thermalFpsScalingEnabled = thermalScalingEnabled;
        if (!thermalScalingEnabled) {
            stopThermalFpsGovernor();
            thermalFpsGovernor.reset();
            applyEffectiveFpsLimitIfChanged(this.userBaseFpsLimit);
        } else {
            tickThermalFpsGovernor();
        }
    }

    private void tickThermalFpsGovernor() {
        handler.removeCallbacks(thermalCheckRunnable);
        if (exiting.get() || isFinishing() || !thermalFpsScalingEnabled) return;
        if (!isPaused) {
            int cpuTempC = com.zhao.pocketdeck.core.CPUStatus.getCpuTempC();
            int battTempC = readBatteryTempC();
            int effective = thermalFpsGovernor.evaluate(
                    true, userBaseFpsLimit, cpuTempC, battTempC, android.os.SystemClock.elapsedRealtime());
            applyEffectiveFpsLimitIfChanged(effective);
        }
        handler.postDelayed(thermalCheckRunnable, THERMAL_CHECK_INTERVAL_MS);
    }

    private void stopThermalFpsGovernor() {
        handler.removeCallbacks(thermalCheckRunnable);
    }

    private void applyEffectiveFpsLimitIfChanged(int effectiveLimit) {
        if (effectiveLimit == lastAppliedEffectiveFpsLimit) return;
        lastAppliedEffectiveFpsLimit = effectiveLimit;
        if (xServerView != null) {
            xServerView.setFpsLimit(effectiveLimit);
        }
        if ("1".equals(getGraphicsPreference("dynamicRefreshRate"))) {
            boolean highRefresh = preferences != null && preferences.getBoolean("high_refresh_rate_mode", false);
            float targetHz = com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.pickOptimalRefreshRate(this, effectiveLimit, highRefresh);
            com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.applyWindowRefreshRate(this, targetHz);
            refreshRate = targetHz;
            if (xServerView instanceof VulkanXServerView) {
                ((VulkanXServerView) xServerView).applyRefreshRateHint(targetHz);
            }
        }
        boolean ecoStrict = shortcut != null
                ? "1".equals(shortcut.getExtra("ecoStrictClocks", container != null ? container.getExtra("ecoStrictClocks", "0") : "0"))
                : container != null && "1".equals(container.getExtra("ecoStrictClocks", "0"));
        boolean eco = ecoStrict && com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.isEcoMode(userBaseFpsLimit, thermalFpsScalingEnabled);
        com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.applySustainedPerformanceMode(this, eco);
    }

    private int readBatteryTempC() {
        try {
            android.content.Intent batt = registerReceiver(null,
                    new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            if (batt == null) return -1;
            int tenths = batt.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0);
            return tenths > 0 ? Math.round(tenths / 10f) : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /** Launch worker thread: seats the on-screen pad on the main thread and waits for it, at most 2 s. */
    private void seatOnScreenPadBeforeBoot() {
        final java.util.concurrent.CountDownLatch seated = new java.util.concurrent.CountDownLatch(1);
        runOnUiThread(() -> {
            try {
                if (winHandler != null) winHandler.seatOnScreenPadAtBoot();
            } finally {
                seated.countDown();
            }
        });
        try {
            if (!seated.await(2, java.util.concurrent.TimeUnit.SECONDS))
                Log.w("XServerDisplayActivity", "on-screen pad not seated before boot (main thread busy)");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private InputManager.InputDeviceListener controllerHotplugWatcher;

    /** Re-evaluates auto-hide after a pad connects or leaves (after WinHandler's 400 ms debounce). */
    private void registerControllerHotplugWatcher() {
        if (controllerHotplugWatcher != null) return;
        InputManager im = (InputManager) getSystemService(Context.INPUT_SERVICE);
        if (im == null) return;
        final Runnable reevaluate = this::updateAutoHideForControllers;
        controllerHotplugWatcher = new InputManager.InputDeviceListener() {
            private void later() {
                handler.removeCallbacks(reevaluate);
                handler.postDelayed(reevaluate, 600);
            }
            @Override public void onInputDeviceAdded(int deviceId) { later(); }
            @Override public void onInputDeviceRemoved(int deviceId) { later(); }
            @Override public void onInputDeviceChanged(int deviceId) { later(); }
        };
        im.registerInputDeviceListener(controllerHotplugWatcher, handler);
        handler.postDelayed(reevaluate, 600);
    }

    private void unregisterControllerHotplugWatcher() {
        if (controllerHotplugWatcher == null) return;
        InputManager im = (InputManager) getSystemService(Context.INPUT_SERVICE);
        if (im != null) im.unregisterInputDeviceListener(controllerHotplugWatcher);
        controllerHotplugWatcher = null;
    }

    /** Auto-hide: hide the touch controls while a physical controller holds the on-screen pad's slot,
     *  and restore them (only if the user had them on) once no controller does. */
    private void updateAutoHideForControllers() {
        if (winHandler == null || inputControlsView == null || !resolvedAutoHideControlsOnPad()) return;
        java.util.List<WinHandler.PlayerSlotInfo> slots = winHandler.getPlayerSlotAssignments();
        int oscHomeSlot = 0;
        for (WinHandler.PlayerSlotInfo s : slots) {
            if (s.isOnScreen) { if (s.override >= 0) oscHomeSlot = s.override; break; }
        }
        boolean padTakingOver = false;
        for (WinHandler.PlayerSlotInfo s : slots) {
            if (s.isGameController && s.currentSlot >= 0 && s.currentSlot == oscHomeSlot) { padTakingOver = true; break; }
        }
        boolean userWantsControls = preferences.getBoolean("show_touchscreen_controls_enabled", false);
        if (padTakingOver) {
            if (inputControlsView.isShowTouchscreenControls()) {
                if (timeoutHandler != null && hideControlsRunnable != null) timeoutHandler.removeCallbacks(hideControlsRunnable);
                inputControlsView.setShowTouchscreenControls(false);
                inputControlsView.invalidate();
                winHandler.sendGamepadState();
                Log.d("XServerDisplayActivity", "auto-hide: controller took the on-screen slot -> hiding touch controls");
            }
        } else if (userWantsControls && !inputControlsView.isShowTouchscreenControls()) {
            inputControlsView.setShowTouchscreenControls(true);
            inputControlsView.invalidate();
            winHandler.sendGamepadState();
            if (preferences.getBoolean("touchscreen_timeout_enabled", false)) startTouchscreenTimeout();
            Log.d("XServerDisplayActivity", "auto-hide: no controller on the on-screen slot -> restoring touch controls");
        }
    }

    private void persistControllerSlotOverrides() {
        if (winHandler == null) return;
        persistControllerExtra("controllerSlotOverrides",
                WinHandler.buildSlotOverridesJson(winHandler.getManualSlotOverrides()));
    }

    private void showPlayersDialog() {
        if (winHandler == null) return;
        final Context context = this;
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(uiDp(20), uiDp(8), uiDp(20), uiDp(8));
        scroll.addView(root);
        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            java.util.List<WinHandler.PlayerSlotInfo> slots = winHandler.getPlayerSlotAssignments();
            if (slots.isEmpty()) root.addView(uiLabel(context, getString(R.string.players_none)));
            for (final WinHandler.PlayerSlotInfo info : slots) {
                String now = info.currentSlot >= 0
                        ? getString(R.string.players_now_player, info.currentSlot + 1)
                        : getString(R.string.players_now_none);
                String name = info.isOnScreen ? getString(R.string.players_on_screen) : info.displayName;
                TextView title = uiLabel(context, name + "  \u2014  " + now);
                title.setTextColor(0xFFFFFFFF);
                root.addView(title);

                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                // Spinner positions: 0 Auto, 1..4 Player 1..4, 5 Ignore.
                int sel = info.override == WinHandler.SLOT_IGNORE ? 5 : (info.override >= 0 ? info.override + 1 : 0);
                Spinner sp = uiSpinner(context, R.array.players_slot_entries, sel, pos -> {
                    int desired = pos == 0 ? -1 : (pos == 5 ? WinHandler.SLOT_IGNORE : pos - 1);
                    if (desired == info.override) return;
                    winHandler.setDeviceSlotAssignment(info.descriptor, desired);
                    persistControllerSlotOverrides();
                    updateAutoHideForControllers();
                    root.post(rebuild[0]);
                });
                row.addView(sp, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (!info.isOnScreen && info.currentSlot >= 0) {
                    android.widget.Button identify = new android.widget.Button(context);
                    identify.setText(R.string.players_identify);
                    identify.setOnClickListener(v -> winHandler.testRumble(info.currentSlot));
                    row.addView(identify);
                }
                root.addView(row);
            }

            root.addView(uiLabel(context, getString(R.string.players_on_screen_mode)));
            root.addView(uiSpinner(context, R.array.players_on_screen_mode_entries, resolvedOnScreenControllerMode(), pos -> {
                persistControllerExtra("onScreenControllerMode", String.valueOf(pos));
                winHandler.setOnScreenControllerMode(resolvedAutoHideControlsOnPad() ? Container.ON_SCREEN_MODE_YIELD : pos);
            }));

            CheckBox cbAutoHide = new CheckBox(context);
            cbAutoHide.setText(R.string.players_auto_hide);
            cbAutoHide.setChecked(resolvedAutoHideControlsOnPad());
            cbAutoHide.setOnCheckedChangeListener((b, checked) -> {
                persistControllerExtra("autoHideControlsOnPad", checked ? "1" : "0");
                winHandler.setOnScreenControllerMode(checked ? Container.ON_SCREEN_MODE_YIELD : resolvedOnScreenControllerMode());
                updateAutoHideForControllers();
            });
            root.addView(cbAutoHide);

            android.widget.Button reset = new android.widget.Button(context);
            reset.setText(R.string.players_reset_input);
            reset.setOnClickListener(v -> {
                winHandler.resetInputPipeline();
                updateAutoHideForControllers();
                root.post(rebuild[0]);
            });
            root.addView(reset);

            root.addView(uiLabel(context, getString(R.string.controller_menu_button)));
            int menuSel = 0;
            for (int i = 0; i < MENU_BUTTON_KEYCODES.length; i++)
                if (MENU_BUTTON_KEYCODES[i] == menuButtonKeyCode()) menuSel = i;
            root.addView(uiSpinner(context, R.array.controller_menu_button_entries, menuSel,
                    pos -> preferences.edit().putInt(PREF_MENU_BUTTON, MENU_BUTTON_KEYCODES[pos]).apply()));

            android.widget.Button test = new android.widget.Button(context);
            test.setText(R.string.controller_test);
            test.setOnClickListener(v -> showControllerTestDialog());
            root.addView(test);

            TextView hint = uiLabel(context, getString(R.string.players_hint));
            hint.setTextSize(12);
            root.addView(hint);
        };
        rebuild[0].run();

        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.players)
                .setView(scroll)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void showVibrationDialog() {
        if (winHandler == null)
            return;
        final Context context = this;

        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(uiDp(20), uiDp(8), uiDp(20), uiDp(8));
        scroll.addView(root);

        Switch swMaster = new Switch(context);
        swMaster.setText(R.string.vibration_master);
        swMaster.setChecked(winHandler.isVibrationMasterEnabled());
        swMaster.setOnCheckedChangeListener((b, checked) -> winHandler.setVibrationMasterEnabled(checked));
        root.addView(swMaster);

        root.addView(uiLabel(context, getString(R.string.vibration_mode)));
        root.addView(uiSpinner(context, R.array.vibration_mode_entries, winHandler.getVibrationMode(), pos -> {
            winHandler.setVibrationTuning(pos, winHandler.getVibrationIntensity());
            persistControllerExtra("vibrationMode", String.valueOf(pos));
        }));

        root.addView(uiLabel(context, getString(R.string.vibration_motors)));
        root.addView(uiSpinner(context, R.array.vibration_motors_entries, winHandler.getRumbleMotors(), pos -> {
            winHandler.setRumbleMotors(pos);
            persistControllerExtra(com.zhao.pocketdeck.core.RumbleMotors.EXTRA, String.valueOf(winHandler.getRumbleMotors()));
        }));

        TextView intensityLabel = uiLabel(context, "");
        root.addView(intensityLabel);
        android.widget.SeekBar sbIntensity = new android.widget.SeekBar(context);
        sbIntensity.setMax(100);
        sbIntensity.setProgress(winHandler.getVibrationIntensity());
        intensityLabel.setText(getString(R.string.vibration_intensity) + ": " + winHandler.getVibrationIntensity() + "%");
        sbIntensity.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar sb, int p, boolean fromUser) {
                intensityLabel.setText(getString(R.string.vibration_intensity) + ": " + p + "%");
                if (fromUser) winHandler.setVibrationTuning(winHandler.getVibrationMode(), p);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {}
            @Override
            public void onStopTrackingTouch(android.widget.SeekBar sb) {
                persistControllerExtra("vibrationIntensity", String.valueOf(winHandler.getVibrationIntensity()));
            }
        });
        root.addView(sbIntensity);

        root.addView(uiLabel(context, getString(R.string.vibration_slots)));
        int maxControllers = winHandler.getMaxControllers();
        for (int i = 0; i < maxControllers; i++) {
            final int slot = i;
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            CheckBox cb = new CheckBox(context);
            cb.setText(getString(R.string.vibration_slot, i + 1));
            cb.setChecked(winHandler.isVibrationEnabledForSlot(i));
            cb.setOnCheckedChangeListener((b, checked) -> winHandler.setVibrationEnabledForSlot(slot, checked));
            row.addView(cb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            android.widget.Button test = new android.widget.Button(context);
            test.setText(R.string.vibration_test);
            test.setEnabled(winHandler.slotHasVibrator(i));
            test.setOnClickListener(v -> winHandler.testRumble(slot));
            row.addView(test);
            root.addView(row);
        }

        TextView hint = uiLabel(context, getString(R.string.vibration_hint));
        hint.setTextSize(12);
        root.addView(hint);

        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.vibration)
                .setView(scroll)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) requestUnbufferedControllerInput();

        if (hasFocus && cursorLock) {
            touchpadView.requestPointerCapture();
            touchpadView.requestFocus();
        }
        else if (!hasFocus)
            touchpadView.releasePointerCapture();
    }

    private void setupWineSystemFiles() {
        String imgVersion = String.valueOf(imageFs.getVersion());
        boolean containerDataChanged = false;

        if (!container.getExtra("imgVersion").equals(imgVersion)) {
            applyGeneralPatches(container);
            container.putExtra("imgVersion", imgVersion);
            containerDataChanged = true;
        }

        String dxwrapper = this.dxwrapper;

        if (dxwrapper.contains("dxvk")) {
            // These optional DXVK variants are no longer bundled with the APK.
            // Keep user-installed versions working, but migrate legacy selections at launch
            // to their bundled base version instead of attempting extraction of a missing asset.
            String selectedDXVK = dxwrapperConfig.get("version");
            String bundledFallback = null;
            if ("1.10.3-arm64ec-async".equals(selectedDXVK) || "1.11.1-sarek".equals(selectedDXVK)) {
                bundledFallback = "1.10.3";
            } else if ("2.3.1-arm64ec-gplasync".equals(selectedDXVK)) {
                bundledFallback = "2.3.1";
            }
            if (bundledFallback != null
                    && contentsManager.getProfileByEntryName("dxvk-" + selectedDXVK) == null) {
                Log.w(TAG, "DXVK " + selectedDXVK + " is no longer bundled; using " + bundledFallback);
                dxwrapperConfig.put("version", bundledFallback);
                // An old async-specific selection must not leave async-specific switches enabled.
                dxwrapperConfig.put("async", "0");
                dxwrapperConfig.put("asyncCache", "0");
            }
            String dxvkWrapper = "dxvk-" + dxwrapperConfig.get("version");
            String vkd3dWrapper = "vkd3d-" + dxwrapperConfig.get("vkd3dVersion");
            String ddrawrapper = dxwrapperConfig.get("ddrawrapper");
            dxwrapper = dxvkWrapper + ";" + vkd3dWrapper + ";" + ddrawrapper;
        }

        if (!dxwrapper.equals(container.getExtra("dxwrapper"))) {
            extractDXWrapperFiles(dxwrapper);
            container.putExtra("dxwrapper", dxwrapper);
            containerDataChanged = true;
        }

        String wincomponents = shortcut != null ? shortcut.getExtra("wincomponents", container.getWinComponents())
                : container.getWinComponents();
        if (!wincomponents.equals(container.getExtra("wincomponents"))) {
            extractWinComponentFiles();
            container.putExtra("wincomponents", wincomponents);
            containerDataChanged = true;
        }

        // Direct XInput (BANNERIN, ported from Bannerlator): our XInput DLLs into the prefix while the
        // setting is on, the prefix's own xinput DLLs back when it is off (core.BannerinXInput). Every
        // launch, idempotent, finishes or undoes an interrupted one; setupXEnvironment adds the
        // WINEDLLOVERRIDES entry. A game xinput DLL an earlier session moved aside and never put back
        // (it ended uncleanly) goes back first (core.GameXInputDlls).
        for (String line : com.zhao.pocketdeck.core.GameXInputDlls.restoreAll(gameXInputManifest()))
            Log.i("XServerDisplayActivity", "Game xinput DLL: " + line);
        String bxinputWineRoot = null;
        try { bxinputWineRoot = imageFs.getWinePath(); } catch (Throwable ignored) {}
        bxinputSync = com.zhao.pocketdeck.core.BannerinXInput.syncForLaunch(this,
                new File(imageFs.getRootDir(), ImageFs.WINEPREFIX), container, shortcut,
                wineInfo != null && wineInfo.isArm64EC(),
                bxinputWineRoot != null ? new File(bxinputWineRoot) : null);

        String desktopTheme = container.getDesktopTheme();
        if (!(desktopTheme + "," + xServer.screenInfo).equals(container.getExtra("desktopTheme"))) {
            WineThemeManager.apply(this, new WineThemeManager.ThemeInfo(desktopTheme), xServer.screenInfo);
            container.putExtra("desktopTheme", desktopTheme + "," + xServer.screenInfo);
            containerDataChanged = true;
        }

        WineStartMenuCreator.create(this, container);
        WineUtils.createDosdevicesSymlinks(container);

        int inputType = container.getInputType();
        if (shortcut != null) {
            String shortcutInputType = shortcut.getExtra("inputType");
            if (!shortcutInputType.isEmpty()) {
                inputType = Byte.parseByte(shortcutInputType);
            }
        }
        boolean dinputEnabled = (inputType & WinHandler.FLAG_INPUT_TYPE_DINPUT) == WinHandler.FLAG_INPUT_TYPE_DINPUT;

        boolean exclusiveXInput = container.isExclusiveXInput();
        if (shortcut != null) {
            String extra = shortcut.getExtra("exclusiveXInput");
            if (!extra.isEmpty())
                exclusiveXInput = extra.equals("1");
        }

        // Controller identity (BANNERIN): the DirectInput names follow what the pads say they are, and
        // winebus maps them as gamepads unless the identity is the Classic DirectInput pad.
        String padIdentity = com.zhao.pocketdeck.core.ControllerIdentity.effective(container, shortcut);
        WineUtils.setJoystickRegistryKeys(container, dinputEnabled, exclusiveXInput, padIdentity);
        WineUtils.setWinebusOptions(container, com.zhao.pocketdeck.core.ControllerIdentity.mapControllers(padIdentity));

        if (shortcut != null)
            startupSelection = shortcut.getExtra("startupSelection", String.valueOf(container.getStartupSelection()));
        else
            startupSelection = String.valueOf(container.getStartupSelection());

        containerDataChanged |= WineUtils.applyStartupSelection(container, startupSelection);
        if (containerDataChanged)
            container.saveData();
    }

    // ---- Direct XInput (BANNERIN, ported from Bannerlator, GPL-3.0) -------------------------------
    private com.zhao.pocketdeck.core.BannerinXInput.Result bxinputSync;

    /** Direct XInput (core.BannerinXInput; launch thread, after the user's env vars are merged): when
     *  setupWineSystemFiles put the DLLs in the prefix, WINEDLLOVERRIDES gains
     *  xinput1_1,xinput1_2,xinput1_3,xinput1_4,xinput9_1_0,xinputuap=n,b (a user's own entry for any of
     *  them is kept). An XInput DLL the game ships in its own folder would load instead of ours, so that
     *  name gets Wine's builtin (=b), or, with the per-game "use Direct XInput over the game's own DLL"
     *  extra, the game's copy is moved aside for the session. */
    private void applyBannerinXInputEnv(EnvVars envVars) {
        try {
            com.zhao.pocketdeck.core.BannerinXInput.Result sync = bxinputSync;
            if (sync == null) return;
            if (!sync.on) {
                if (sync.detail != null) Log.i("XServerDisplayActivity", "Direct XInput (BANNERIN) off: " + sync.detail);
                return;
            }
            StringBuilder line = new StringBuilder("Direct XInput (BANNERIN) on: ")
                    .append(sync.detail != null ? sync.detail : "dlls not installed");
            if (sync.installed) {
                String before = envVars.has("WINEDLLOVERRIDES") ? envVars.get("WINEDLLOVERRIDES") : "";
                java.util.Map<String, String> userNamed = com.zhao.pocketdeck.core.GameXInputDlls.named(before);
                java.util.Map<String, File> shipped = com.zhao.pocketdeck.core.GameXInputDlls.findShipped(
                        gameExeFolders(), com.zhao.pocketdeck.core.BannerinXInput.bundledShas(this));
                boolean overGame = shortcut != null
                        && "1".equals(shortcut.getExtra(com.zhao.pocketdeck.core.GameXInputDlls.EXTRA_OVER_GAME));
                java.util.Set<String> builtin = new java.util.LinkedHashSet<>();
                java.util.List<String> notes = new ArrayList<>();
                for (java.util.Map.Entry<String, File> e : shipped.entrySet()) {
                    String dll = e.getKey();
                    if (userNamed.containsKey(dll)) {
                        notes.add("the game ships " + e.getValue().getName() + "; yours kept (" + dll + "="
                                + userNamed.get(dll) + ")");
                        continue;
                    }
                    if (overGame && com.zhao.pocketdeck.core.GameXInputDlls.moveAside(gameXInputManifest(), e.getValue(), notes))
                        continue;
                    builtin.add(dll);
                    notes.add("the game ships " + e.getValue().getName() + ": Wine's builtin " + dll + " for it (=b)");
                }
                com.zhao.pocketdeck.core.GameXInputDlls.Overrides o =
                        com.zhao.pocketdeck.core.GameXInputDlls.overrides(before, builtin);
                if (!o.value.equals(before)) envVars.put("WINEDLLOVERRIDES", o.value);
                line.append("; WINEDLLOVERRIDES=").append(o.value);
                if (!o.kept.isEmpty()) line.append(" (yours kept for ").append(String.join(",", o.kept)).append(")");
                for (String n : notes) line.append("; ").append(n);
            } else {
                line.append("; no override, Wine's builtin xinput stays in use");
            }
            Log.i("XServerDisplayActivity", line.toString());
        } catch (Throwable t) {
            Log.w("XServerDisplayActivity", "Direct XInput (BANNERIN) environment failed", t);
        }
    }

    /** Where GameXInputDlls records the game xinput DLLs it moved aside (app files, survives the session). */
    private File gameXInputManifest() {
        return new File(getFilesDir(), com.zhao.pocketdeck.core.GameXInputDlls.MANIFEST_NAME);
    }

    /** The folder of the game's executable, for the shipped-XInput-DLL check (empty for .lnk shortcuts). */
    private java.util.List<File> gameExeFolders() {
        java.util.List<File> dirs = new ArrayList<>();
        try {
            if (shortcut == null || container == null || shortcut.path == null || shortcut.path.endsWith(".lnk"))
                return dirs;
            String path = shortcut.path.trim().replace("\"", "");
            int slash = Math.max(path.lastIndexOf('\\'), path.lastIndexOf('/'));
            if (slash < 0) return dirs;
            String winDir = path.substring(0, slash);
            if (winDir.length() < 2 || winDir.charAt(1) != ':') return dirs;
            String letter = winDir.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
            String rel = winDir.substring(2).replace('\\', '/');
            while (rel.startsWith("/")) rel = rel.substring(1);
            String root = null;
            if (letter.equals("C")) {
                root = new File(container.getRootDir(), ".wine/drive_c").getAbsolutePath();
            } else {
                for (String[] drive : container.drivesIterator()) {
                    if (drive[0].equalsIgnoreCase(letter)) { root = drive[1]; break; }
                }
                if (root == null && letter.equals("Z")) {
                    File imagefsRoot = container.getRootDir().getParentFile() != null
                            ? container.getRootDir().getParentFile().getParentFile() : null;
                    if (imagefsRoot != null) root = imagefsRoot.getAbsolutePath();
                }
            }
            if (root == null) return dirs;
            File dir = rel.isEmpty() ? new File(root) : new File(root, rel);
            if (dir.isDirectory()) dirs.add(dir);
        } catch (Throwable t) {
            Log.w("XServerDisplayActivity", "game folder for the xinput check", t);
        }
        return dirs;
    }

    private void setupXEnvironment() throws PackageManager.NameNotFoundException {

        envVars.put("LC_ALL", lc_all);
        envVars.put("WINEPREFIX", imageFs.wineprefix);

        boolean enableWineDebug = preferences.getBoolean("enable_wine_debug", false);
        String wineDebugChannels = preferences.getString("wine_debug_channels",
                SettingsFragment.DEFAULT_WINE_DEBUG_CHANNELS);
        envVars.put("WINEDEBUG", enableWineDebug && !wineDebugChannels.isEmpty()
                ? "+" + wineDebugChannels.replace(",", ",+")
                : "-all");

        String rootPath = imageFs.getRootDir().getPath();
        FileUtils.clear(imageFs.getTmpDir());

        guestProgramLauncherComponent = new GuestProgramLauncherComponent(
                contentsManager,
                contentsManager.getProfileByEntryName(container.getWineVersion()),
                shortcut);

        if (container != null) {
            if (Byte.parseByte(startupSelection) == Container.STARTUP_SELECTION_AGGRESSIVE) {

            }
            guestProgramLauncherComponent.setContainer(this.container);
            guestProgramLauncherComponent.setWineInfo(this.wineInfo);

            String guestExecutable = "wine explorer /desktop=shell," + xServer.screenInfo + " " + getWineStartCommand();

            guestProgramLauncherComponent.setGuestExecutable(guestExecutable);

            com.zhao.pocketdeck.core.OpenGLDriverDefaults.migrateAutomaticMesaOverride(container);
            if (shortcut != null)
                com.zhao.pocketdeck.core.OpenGLDriverDefaults.migrateAutomaticMesaOverride(shortcut);
            envVars.putAll(shortcut != null ? shortcut.getEffectiveEnvVars() : container.getEnvVars());
            if (immediatePresentRequested && "0".equals(envVars.get("WRAPPER_MAX_IMAGE_COUNT"))) {
                envVars.put("WRAPPER_MAX_IMAGE_COUNT", "1");
            }

            applyOpenGLDriverEnvVars();

            if (!wineCpuTopologyValue.isEmpty()) {
                envVars.put("WINE_CPU_TOPOLOGY", wineCpuTopologyValue);
            }

            String wineSyncMode = shortcut != null
                    ? shortcut.getExtra("wineSyncMode", container.getExtra("wineSyncMode", "auto"))
                    : container.getExtra("wineSyncMode", "auto");
            com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.applyWineSyncNegotiation(envVars, wineSyncMode);

            int activeFpsLimit = 0;
            boolean activeThermal = false;
            boolean ecoStrictClocks = false;
            try {
                String fpsRaw = shortcut != null
                        ? shortcut.getExtra("nativeFpsLimit", container.getExtra("nativeFpsLimit", "0"))
                        : container.getExtra("nativeFpsLimit", "0");
                activeFpsLimit = fpsRaw != null ? Integer.parseInt(fpsRaw) : 0;
            } catch (Throwable ignored) {}
            String thermalRaw = shortcut != null
                    ? shortcut.getExtra(com.zhao.pocketdeck.ui.FpsLimiterControl.EXTRA_THERMAL_SCALING,
                            container.getExtra(com.zhao.pocketdeck.ui.FpsLimiterControl.EXTRA_THERMAL_SCALING, "0"))
                    : container.getExtra(com.zhao.pocketdeck.ui.FpsLimiterControl.EXTRA_THERMAL_SCALING, "0");
            activeThermal = "1".equals(thermalRaw);
            String strictRaw = shortcut != null
                    ? shortcut.getExtra("ecoStrictClocks", container.getExtra("ecoStrictClocks", "0"))
                    : container.getExtra("ecoStrictClocks", "0");
            ecoStrictClocks = "1".equals(strictRaw);

            boolean ecoMode = com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.isEcoMode(activeFpsLimit, activeThermal);
            if (!envVars.has("WINE_FAST_YIELD")) {
                // Keep WINE_FAST_YIELD=1 by default so frame-time-locked games (e.g. PES replays)
                // never drop into slow motion; only relax when strict eco clocks are requested.
                envVars.put("WINE_FAST_YIELD", (ecoMode && ecoStrictClocks) ? "0" : "1");
            }
            // Note: Do NOT auto-inject DXVK_FRAME_RATE alongside PresentExtension's FPS limiter.
            // Double limiting causes frame-pacing drift and slow-motion replays on VSync-locked titles.

            if (ecoMode && ecoStrictClocks) {
                taskAffinityMask = com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.computeEcoAffinityMask(taskAffinityMask);
                taskAffinityMaskWoW64 = com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.computeEcoAffinityMask(taskAffinityMaskWoW64);
            }
            final boolean applyEcoSustained = ecoMode && ecoStrictClocks;
            final int initTargetFps = activeFpsLimit;
            final boolean dynamicRefreshOptIn = "1".equals(getGraphicsPreference("dynamicRefreshRate"));
            runOnUiThread(() -> {
                com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.applySustainedPerformanceMode(this, applyEcoSustained);
                if (dynamicRefreshOptIn && initTargetFps > 0) {
                    boolean highRefresh = preferences != null && preferences.getBoolean("high_refresh_rate_mode", false);
                    float targetHz = com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.pickOptimalRefreshRate(this, initTargetFps, highRefresh);
                    com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.applyWindowRefreshRate(this, targetHz);
                    refreshRate = targetHz;
                    if (xServerView instanceof VulkanXServerView) {
                        ((VulkanXServerView) xServerView).applyRefreshRateHint(targetHz);
                    }
                }
            });

            ArrayList<String> bindingPaths = new ArrayList<>();
            for (String[] drive : container.drivesIterator()) {
                bindingPaths.add(drive[1]);
            }

            guestProgramLauncherComponent.setBindingPaths(bindingPaths.toArray(new String[0]));

            guestProgramLauncherComponent.setBox64Preset(
                    shortcut != null
                            ? shortcut.getExtra("box64Preset", container.getBox64Preset())
                            : container.getBox64Preset());

            guestProgramLauncherComponent.setFEXCorePreset(
                    shortcut != null
                            ? shortcut.getExtra("fexcorePreset", container.getFEXCorePreset())
                            : container.getFEXCorePreset());
            guestProgramLauncherComponent.setInitialAffinityMask(taskAffinityMask);
        }

        if (overrideEnvVars != null) {
            envVars.putAll(overrideEnvVars);
            overrideEnvVars.clear();
        }

        // Enable the tested offscreen check cache for Proton; keep per-game/container overrides.
        if (wineInfo != null && "proton".equals(wineInfo.type)
                && !envVars.has("WINE_OFFSCREEN_CHECK_MS")) {
            envVars.put("WINE_OFFSCREEN_CHECK_MS", "100");
        }

        environment = new XEnvironment(this, imageFs);
        environment.addComponent(
                new SysVSharedMemoryComponent(
                        xServer,
                        UnixSocketConfig.createSocket(rootPath, UnixSocketConfig.SYSVSHM_SERVER_PATH)));
        if (isNativeX11Enabled()) {
            ((com.zhao.pocketdeck.widget.NativeX11View) xServerView).setDiagnosticsEnabled(
                    "1".equals(envVars.get("WINLATOR_X11")),
                    !"0".equals(envVars.get("WINLATOR_X11_CMD_CACHE")));
            environment.addComponent(new com.zhao.pocketdeck.xenvironment.components.NativeX11Component(
                    (com.zhao.pocketdeck.widget.NativeX11View) xServerView));
            envVars.put("WINLATOR_NATIVE_X11", "1");
        } else {
            environment.addComponent(new XServerComponent(xServer,
                    UnixSocketConfig.createSocket(rootPath, UnixSocketConfig.XSERVER_PATH)));
        }

        if (container != null) {
            String api = container.getExtra(AudioOutputSettings.API, AudioOutputSettings.AUTO);
            String buffer = container.getExtra(AudioOutputSettings.BUFFER, AudioOutputSettings.AUTO);
            String latency = container.getExtra(AudioOutputSettings.LATENCY, AudioOutputSettings.AUTO);
            AudioOutputSettings.apply(envVars, audioDriver,
                    shortcut != null ? shortcut.getExtra(AudioOutputSettings.API, api) : api,
                    shortcut != null ? shortcut.getExtra(AudioOutputSettings.BUFFER, buffer) : buffer,
                    shortcut != null ? shortcut.getExtra(AudioOutputSettings.LATENCY, latency) : latency);
        }
        if (audioDriver.equals("alsa-oboe")) {
            environment.addComponent(new ALSAComponent(this, imageFs));
        } else if (audioDriver.equals("pulse-audio-gn")) {
            envVars.put("PULSE_SERVER", rootPath + UnixSocketConfig.PULSE_SERVER_PATH);
            environment.addComponent(
                    new PulseAudioComponent(
                            UnixSocketConfig.createSocket(rootPath, UnixSocketConfig.PULSE_SERVER_PATH), envVars));
        }

        if (exiting.get()) return;
        com.zhao.pocketdeck.steam.SteamLaunch.apply(this, shortcut, envVars);
        applyBannerinXInputEnv(envVars);
        guestProgramLauncherComponent.setEnvVars(envVars);
        // Direct XInput's mode/flags for BANNERIN's control block (the launcher writes it with the
        // slots' identity before the guest starts).
        com.zhao.pocketdeck.core.BannerinXInput.LaunchControl bxControl =
                com.zhao.pocketdeck.core.BannerinXInput.launchControlMode(bxinputSync, false);
        guestProgramLauncherComponent.setBannerinLaunchControl(bxControl.xinputMode, bxControl.xinputFlags);
        guestProgramLauncherComponent.setTerminationCallback((status) -> {
            lastGuestExitStatus = status;
            runOnUiThread(this::exit);
        });

        environment.addComponent(guestProgramLauncherComponent);

        File devInputDir = new File(imageFs.getRootDir(), "dev/input");
        if (devInputDir.exists() || devInputDir.mkdirs()) {

        }

        // Player slots (ported from Bannerlator): push the per-game/container manual pins first, then
        // seat every connected controller and the on-screen pad BEFORE Wine boots, so games that only
        // enumerate controllers at startup see them, each on its remembered player slot.
        winHandler.setManualSlotOverrides(WinHandler.parseSlotOverridesJson(resolvedControllerSlotOverridesJson()));
        winHandler.preAssignConnectedControllers();
        seatOnScreenPadBeforeBoot();
        Log.i("XServerDisplayActivity", "Controller slots held at boot: " + winHandler.getUsedSlotsSnapshot());

        if (exiting.get()) return;
        environment.startEnvironmentComponents();

        winHandler.start();

        if (wineRequestHandler != null)
            wineRequestHandler.start();

        dxwrapperConfig = null;

    }

    private void createWrapperScript(String path, String content) {
        File scriptFile = new File(path);
        FileUtils.writeString(scriptFile, content);
        scriptFile.setExecutable(true);
    }

    private boolean isNativeX11Enabled() {
        String base = container != null ? container.getExtra("displayServer", "native") : "native";
        return "native".equals(shortcut != null ? shortcut.getExtra("displayServer", base) : base);
    }

    private boolean isDisplayXEnabled() {
        if (shortcut != null) return shortcut.getUseDisplayX();
        return container != null && container.getUseDisplayX();
    }

    private String getSelectedSurfaceFormat() {
        if (shortcut != null) return shortcut.getSurfaceFormat();
        return container != null ? container.getSurfaceFormat() : "rgba8";
    }

    private void setupUI() {
        FrameLayout rootView = findViewById(R.id.FLXServerDisplay);

        boolean useDisplayX = isDisplayXEnabled();

        boolean useEGL = !useDisplayX && (shortcut != null ? shortcut.getRendererNative()
                : (container != null && container.getRendererNative()));

        if (isNativeX11Enabled()) {
            EnvVars nativeStartupVars = new EnvVars();
            if (shortcut != null) nativeStartupVars.putAll(shortcut.getEffectiveEnvVars());
            else if (container != null) nativeStartupVars.putAll(container.getEnvVars());
            String nativeValidation = nativeStartupVars.get("WINLATOR_VULKAN_VALIDATION");
            boolean validationEnabled = "1".equals(nativeValidation)
                    || "true".equalsIgnoreCase(nativeValidation)
                    || "yes".equalsIgnoreCase(nativeValidation);
            String driverId = shortcut != null ? shortcut.getRendererDriverId()
                    : (container != null ? container.getRendererDriverId() : "system");
            String driverPath = "", libraryName = "";
            if (!useEGL && !useDisplayX && driverId != null && !driverId.isEmpty() && !"system".equalsIgnoreCase(driverId)) {
                AdrenotoolsManager manager = new AdrenotoolsManager(this);
                driverPath = manager.getDriverPath(driverId);
                libraryName = manager.ensureDriverLibrary(driverId);
                if (libraryName.isEmpty()) {
                    Log.w("LudashiX11", "Selected renderer driver is unavailable: " + driverId);
                    driverPath = "";
                }
            }
            String presentMode = shortcut != null ? shortcut.getRendererPresentMode()
                    : (container != null ? container.getRendererPresentMode() : "fifo");
            if (useDisplayX) presentMode = shortcut != null ? shortcut.getDisplayXPresentMode() : container.getDisplayXPresentMode();
            int displayXFlags = ((shortcut != null ? shortcut.getTrueDisplayX() : container.getTrueDisplayX()) ? 1 : 0)
                    | ((shortcut != null ? shortcut.getDisplayXPerformanceMode() : container.getDisplayXPerformanceMode()) ? 2 : 0)
                    | ((shortcut != null ? shortcut.getDisplayXPresentAtRefreshRate() : container.getDisplayXPresentAtRefreshRate()) ? 4 : 0);
            com.zhao.pocketdeck.widget.NativeX11View nativeView =
                    new com.zhao.pocketdeck.widget.NativeX11View(this, xServer, validationEnabled,
                            driverPath, libraryName, AppUtils.getNativeLibDir(this),
                            useDisplayX && "auto".equals(presentMode) ? 1 : com.zhao.pocketdeck.contentdialog.RendererOptionsDialog.toVkPresentMode(presentMode),
                            shortcut != null ? shortcut.getRendererSwapRB()
                                    : container != null && container.getRendererSwapRB(),
                            useDisplayX ? 2 : useEGL ? 1 : 0, displayXFlags);
            nativeView.setFilterMode(shortcut != null ? shortcut.getRendererFilterMode()
                    : (container != null ? container.getRendererFilterMode() : 0));
            nativeView.setReadyCallback(() -> {
                preloaderDialog.closeOnUiThread();
                applyCursorVisibility();
            });
            xServerView = nativeView;
        } else if (useDisplayX || useEGL) {
            xServerView = new XServerView(this, xServer);
        } else {
            VulkanXServerView.loadNativeLibrary();
            xServerView = new VulkanXServerView(this, xServer);
        }
        final XServerRendererView renderer = xServerView;
        renderer.setCursorVisible(false);

        if (renderer instanceof VulkanXServerView) {
            VulkanXServerView vkRenderer = (VulkanXServerView) renderer;

            EnvVars vulkanStartupVars = new EnvVars();
            if (shortcut != null) vulkanStartupVars.putAll(shortcut.getEffectiveEnvVars());
            else if (container != null) vulkanStartupVars.putAll(container.getEnvVars());
            String validationValue = vulkanStartupVars.get("WINLATOR_VULKAN_VALIDATION");
            boolean validationEnabled = "1".equals(validationValue)
                    || "true".equalsIgnoreCase(validationValue)
                    || "yes".equalsIgnoreCase(validationValue);
            vkRenderer.setValidationEnabled(validationEnabled, AppUtils.getNativeLibDir(this));

            String rendererDriverId = shortcut != null ? shortcut.getRendererDriverId()
                    : (container != null ? container.getRendererDriverId() : "");
            if (rendererDriverId == null || rendererDriverId.isEmpty()) {
                rendererDriverId = graphicsDriverConfig != null ? graphicsDriverConfig.get("version") : null;
            }
            if (rendererDriverId != null && !rendererDriverId.isEmpty() && !rendererDriverId.equalsIgnoreCase("system")) {
                try {
                    AdrenotoolsManager adrenotoolsManager = new AdrenotoolsManager(this);
                    String driverPath = adrenotoolsManager.getDriverPath(rendererDriverId);
                    String libraryName = adrenotoolsManager.ensureDriverLibrary(rendererDriverId);
                    String nativeLibDir = AppUtils.getNativeLibDir(this);
                    if (!libraryName.isEmpty())
                        vkRenderer.setDriverInfo(driverPath, libraryName, nativeLibDir);
                } catch (Exception ignored) {
                }
            }

            String presentMode = shortcut != null ? shortcut.getRendererPresentMode()
                    : (container != null ? container.getRendererPresentMode() : "fifo");
            vkRenderer.setVkPresentMode(com.zhao.pocketdeck.contentdialog.RendererOptionsDialog.toVkPresentMode(presentMode));
        }
        if (supportsVulkanRendererEffects()) {
            VulkanRendererControls vkRenderer = (VulkanRendererControls) renderer;
            vkRenderer.setFilterMode(shortcut != null ? shortcut.getRendererFilterMode()
                    : (container != null ? container.getRendererFilterMode() : 0));

            String containerFrameGen = container != null ? container.getExtra("frameGen", "0") : "0";
            String containerMultiplier = container != null
                    ? container.getExtra("frameGenMultiplier", "2") : "2";
            String containerTargetRate = container != null
                    ? container.getExtra("frameGenTargetRate", "-1") : "-1";
            String containerFlowScale = container != null
                    ? container.getExtra("frameGenFlowScale", "70") : "70";
            boolean frameGenRequested = "1".equals(shortcut != null
                    ? shortcut.getExtra("frameGen", containerFrameGen) : containerFrameGen);
            int frameGenMultiplier = safeParseInt(shortcut != null
                    ? shortcut.getExtra("frameGenMultiplier", containerMultiplier)
                    : containerMultiplier);
            int frameGenTargetRate = safeParseInt(shortcut != null
                    ? shortcut.getExtra("frameGenTargetRate", containerTargetRate)
                    : containerTargetRate);
            int frameGenFlowScale = safeParseInt(shortcut != null
                    ? shortcut.getExtra("frameGenFlowScale", containerFlowScale)
                    : containerFlowScale);
            if (frameGenMultiplier < 2 || frameGenMultiplier > 4) frameGenMultiplier = 2;
            if (frameGenTargetRate < -1) frameGenTargetRate = -1;
            if (frameGenFlowScale < 25 || frameGenFlowScale > 100) frameGenFlowScale = 70;

            String containerEngine = container != null ? container.getExtra("frameGenEngine", "lsfg") : "lsfg";
            String frameGenEngine = shortcut != null
                    ? shortcut.getExtra("frameGenEngine", containerEngine) : containerEngine;
            boolean useWfg = "wfg".equals(frameGenEngine);
            vkRenderer.setFrameGenerationEngine(useWfg ? "wfg" : "lsfg");
            File frameGenCache = frameGenRequested && !useWfg
                    ? LosslessScaling.resolveCacheFile(this, true) : null;
            if (frameGenRequested && !useWfg && frameGenCache == null) {
                Log.w("XServerDisplayActivity",
                        "LSFG requested but Lossless.dll shaders have not been imported");
            }
            float panelRefreshRate = getWindowManager().getDefaultDisplay().getRefreshRate();
            vkRenderer.setFrameGenerationConfig(
                    frameGenRequested && (useWfg || frameGenCache != null),
                    frameGenCache != null ? frameGenCache.getAbsolutePath() : null,
                    frameGenMultiplier, frameGenTargetRate, frameGenFlowScale,
                    panelRefreshRate);
        }

        if (shortcut != null) {
            renderer.setUnviewableWMClasses("explorer.exe");
        }

        rootView.addView(xServerView);

        globalCursorSpeed = preferences.getFloat("cursor_speed", 1.0f);
        touchpadView = new TouchpadView(this, xServer, timeoutHandler, hideControlsRunnable);
        touchpadView.setSensitivity(globalCursorSpeed);
        touchpadView.setMouseEnabled(!isMouseDisabled);
        touchpadView.setFourFingersTapCallback(() -> {
            if (drawerLayout != null && !drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.openDrawer(GravityCompat.START);
            }
        });

        touchpadView.setOnCapturedPointerListener(cursorLock ? new View.OnCapturedPointerListener() {
            @Override
            public boolean onCapturedPointer(View view, MotionEvent event) {
                handleCapturedPointer(event);
                return true;
            }
        } : null);
        touchpadView.setFocusable(true);
        touchpadView.setFocusableInTouchMode(true);
        rootView.addView(touchpadView);
        touchpadView.requestFocus();

        inputControlsView = new InputControlsView(this, timeoutHandler, hideControlsRunnable);
        inputControlsView
                .setOverlayOpacity(preferences.getFloat("overlay_opacity", InputControlsView.DEFAULT_OVERLAY_OPACITY));
        inputControlsView.setTouchpadView(touchpadView);
        inputControlsView.setXServer(xServer);
        inputControlsView.setVisibility(View.GONE);
        rootView.addView(inputControlsView);

        boolean isTimeoutEnabled = preferences.getBoolean("touchscreen_timeout_enabled", false);
        if (isTimeoutEnabled) {
            startTouchscreenTimeout();
        }

        if (container != null) {
            int hudMode = getHudMode();

            if (hudMode == 1) {

                classicHud = new FrameRating(this, graphicsDriverConfig);
                classicHud.setVisibility(View.GONE);
                rootView.addView(classicHud);
                renderer.setFrameRating(classicHud);
                classicHud.enableByUser();
            } else if (hudMode == 2) {

                modernHud = new WinlatorHUD(this);
                modernHud.setVisibility(View.GONE);
                rootView.addView(modernHud);
                modernHud.enableByUser();
                renderer.setFrameRating(modernHud);
            }
        }

        String shortcutFullscreenStretched = shortcut != null ? shortcut.getExtra("fullscreenStretched") : null;

        boolean shouldStretch = false;

        if (shortcut != null && shortcutFullscreenStretched != null) {

            shouldStretch = shortcutFullscreenStretched.equals("1");
        } else if (container != null && container.isFullscreenStretched()) {

            shouldStretch = true;
        }

        if (shouldStretch) {

            renderer.toggleFullscreen();
            touchpadView.toggleFullscreen();
        }

        if (shortcut != null) {
            String controlsProfile = shortcut.getExtra("controlsProfile");
            if (!controlsProfile.isEmpty()) {
                ControlsProfile profile = inputControlsManager.getProfile(Integer.parseInt(controlsProfile));
                if (profile != null)
                    showInputControls(profile);
            }

            String simTouchScreen = shortcut.getExtra("simTouchScreen");
            touchpadView.setSimTouchScreen(simTouchScreen.equals("1"));
            if (simulateTouchScreen) {
                renderer.setCursorVisible(false);
            }
        }

        AppUtils.observeSoftKeyboardVisibility(drawerLayout, renderer::setScreenOffsetYRelativeToCursor);

        setupSidebarHudControls();
        setupSidebarGraphicsControls();
    }

    private ActivityResultLauncher<Intent> controlsEditorActivityResultLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (editInputControlsCallback != null) {
                    editInputControlsCallback.run();
                    editInputControlsCallback = null;
                }
            });

    private String parseShortcutNameFromDesktopFile(File desktopFile) {
        String shortcutName = "";
        if (desktopFile.exists()) {
            try (BufferedReader reader = new BufferedReader(new FileReader(desktopFile))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("Name=")) {
                        shortcutName = line.split("=")[1].trim();
                        break;
                    }
                }
            } catch (IOException e) {
                Log.e("XServerDisplayActivity", "Error reading shortcut name from .desktop file", e);
            }
        }
        return shortcutName;
    }

    private void setTextColorForDialog(ViewGroup viewGroup, int color) {
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);
            if (child instanceof ViewGroup) {

                setTextColorForDialog((ViewGroup) child, color);
            } else if (child instanceof TextView) {

                ((TextView) child).setTextColor(color);
            }
        }
    }

    private void wireSidebarListeners(boolean enableLogs) {

        View btItemLogs = findViewById(R.id.BTItemLogs);
        if (btItemLogs != null)
            btItemLogs.setVisibility(enableLogs ? View.VISIBLE : View.GONE);

        if (XrActivity.isEnabled(this)) {
            View btItemMagnifier = findViewById(R.id.BTItemMagnifier);
            if (btItemMagnifier != null)
                btItemMagnifier.setVisibility(View.GONE);
        }

        toggleOnClick(R.id.BTItemInput, R.id.LLSubInput);
        toggleOnClick(R.id.BTItemMouse, R.id.LLSubMouse);
        toggleOnClick(R.id.BTItemFPS, R.id.LLSubFPS);
        toggleOnClick(R.id.BTItemGraphics, R.id.LLSubGraphics);
        toggleOnClick(R.id.BTItemScreen, R.id.LLSubScreen);
        openSidebarPanel(R.id.BTItemFPS, R.id.LLSubFPS);

        ViewGroup btItemPause = (ViewGroup) findViewById(R.id.BTItemPause);
        if (btItemPause != null) {
            pauseIconView = (ImageView) btItemPause.getChildAt(0);
            btItemPause.setOnClickListener(v -> {
                setGamePaused(!isPaused);
                drawerLayout.closeDrawers();
            });
        }

        View btSubKeyboard = findViewById(R.id.BTSubKeyboard);
        if (btSubKeyboard != null) {
            btSubKeyboard.setOnClickListener(v -> {
                AppUtils.showKeyboard(this);
                drawerLayout.closeDrawers();
            });
        }

        setupSidebarInputControls();

        View btSubVibration = findViewById(R.id.BTSubVibration);
        if (btSubVibration != null) {
            btSubVibration.setOnClickListener(v -> {
                showVibrationDialog();
                drawerLayout.closeDrawers();
            });
        }

        View btSubPlayers = findViewById(R.id.BTSubPlayers);
        if (btSubPlayers != null) {
            btSubPlayers.setOnClickListener(v -> {
                showPlayersDialog();
                drawerLayout.closeDrawers();
            });
        }

        View btSubGyro = findViewById(R.id.BTSubGyro);
        if (btSubGyro != null) {
            btSubGyro.setOnClickListener(v -> {
                showGyroDialog();
                drawerLayout.closeDrawers();
            });
        }

        Switch swRelativeMouse = findViewById(R.id.SWRelativeMouse);
        if (swRelativeMouse != null) {
            swRelativeMouse.setChecked(isRelativeMouseMovement);
            swRelativeMouse.setOnCheckedChangeListener((btn, checked) -> {
                isRelativeMouseMovement = checked;
                if (xServer != null)
                    xServer.setRelativeMouseMovement(isRelativeMouseMovement);
            });
        }

        Switch swHideCursor = findViewById(R.id.SWHideCursor);
        if (swHideCursor != null) {
            swHideCursor.setChecked(isCursorHidden);
            swHideCursor.setOnCheckedChangeListener((btn, checked) -> {
                isCursorHidden = checked;
                applyCursorVisibility();
                if (shortcut != null) {
                    shortcut.putExtra("hideCursor", checked ? "1" : null);
                    shortcut.saveData();
                }
            });
        }

        Switch swDisableMouse = findViewById(R.id.SWDisableMouse);
        if (swDisableMouse != null) {
            swDisableMouse.setChecked(isMouseDisabled);
            swDisableMouse.setOnCheckedChangeListener((btn, checked) -> {
                isMouseDisabled = checked;
                if (touchpadView != null)
                    touchpadView.setMouseEnabled(!isMouseDisabled);
            });
        }

        View btItemPipMode = findViewById(R.id.BTItemPipMode);
        if (btItemPipMode != null) {
            btItemPipMode.setOnClickListener(v -> {
                enterPipMode();
                drawerLayout.closeDrawers();
            });
        }

        View btItemToggleFullscreen = findViewById(R.id.BTItemToggleFullscreen);
        if (btItemToggleFullscreen != null) {
            btItemToggleFullscreen.setOnClickListener(v -> {
                if (xServerView != null) {
                    setSidebarDisplayMode(getSidebarDisplayMode() == 0 ? 1 : 0);
                }
                drawerLayout.closeDrawers();
            });
        }

        View btItemMagnifier = findViewById(R.id.BTItemMagnifier);
        if (btItemMagnifier != null) {
            btItemMagnifier.setOnClickListener(v -> {
                if (xServer != null && xServer.isDisplayX() && !(xServerView instanceof com.zhao.pocketdeck.widget.NativeX11View)) {
                    showToast(this, R.string.magnifier_not_available);
                    drawerLayout.closeDrawers();
                    return;
                }
                if (xServerView != null) {
                    final XServerRendererView renderer = xServerView;
                    if (magnifierView == null) {
                        FrameLayout flContainer = findViewById(R.id.FLXServerDisplay);
                        magnifierView = new MagnifierView(this);
                        magnifierView.setZoomButtonCallback(value -> {
                            renderer.setMagnifierZoom(Mathf.clamp(renderer.getMagnifierZoom() + value, 1.0f, 3.0f));
                            magnifierView.setZoomValue(renderer.getMagnifierZoom());
                        });
                        magnifierView.setZoomValue(renderer.getMagnifierZoom());
                        magnifierView.setHideButtonCallback(() -> {
                            renderer.setMagnifierZoom(1.0f);
                            flContainer.removeView(magnifierView);
                            magnifierView = null;
                        });
                        flContainer.addView(magnifierView);
                    }
                }
                drawerLayout.closeDrawers();
            });
        }

        View btItemSoftStretch = findViewById(R.id.BTItemSoftStretch);
        if (btItemSoftStretch != null) {
            btItemSoftStretch.setOnClickListener(v -> {
                if (isSidebarSoftStretchSupported())
                    setSidebarDisplayMode(softStretchEnabled ? 1 : 2);
                drawerLayout.closeDrawers();
            });
        }

        View btItemTaskManager = findViewById(R.id.BTItemTaskManager);
        if (btItemTaskManager != null) {
            btItemTaskManager.setOnClickListener(v -> {
                openSidebarPanel(R.id.BTItemTaskManager, R.id.LLSubTaskManager);
                View taskPanel = findViewById(R.id.LLSubTaskManager);
                if (taskPanel != null) {
                    if (taskManagerSidebar == null)
                        taskManagerSidebar = new TaskManagerSidebar(this, taskPanel);
                    taskManagerSidebar.start();
                }
            });
        }

        if (btItemLogs != null) {
            btItemLogs.setOnClickListener(v -> {
                if (debugDialog != null)
                    debugDialog.show();
                drawerLayout.closeDrawers();
            });
        }

        View btItemExit = findViewById(R.id.BTItemExit);
        if (btItemExit != null) {
            btItemExit.setOnClickListener(v -> {
                drawerLayout.closeDrawers();
                exit();
            });
        }
    }

    // Read-only diagnostics adapted from squalle0nhart's Ludashi Plus.
    // The bounded probe runs away from the UI thread and stops with the Activity.
    public void cancelSidebarRuntimeStatus() {
        if (runtimeStatusProbeThread != null) runtimeStatusProbeThread.interrupt();
    }

    public void requestSidebarRuntimeStatus() {
        if (runtimeStatusProbeRunning || runtimeStatusProbeStopped || container == null) return;
        runtimeStatusProbeRunning = true;
        final java.io.File root = container.getRootDir();
        runtimeStatusProbeThread = new Thread(() -> {
            try {
                for (int i = 0; i < 15 && !runtimeStatusProbeStopped; i++) {
                    runtimeFexMode = com.zhao.pocketdeck.core.RuntimeBackendProbe.detect(root);
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed() && modernSidebar != null) modernSidebar.onRuntimeStatusChanged();
                    });
                    if (wineInfo == null || !wineInfo.isArm64EC()
                            || !"fexcore".equalsIgnoreCase(emulator)
                            || runtimeFexMode != com.zhao.pocketdeck.core.RuntimeBackendProbe.FexMode.NA) break;
                    Thread.sleep(1000L);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                runtimeStatusProbeRunning = false;
            }
        }, "runtime-status-probe");
        runtimeStatusProbeThread.setDaemon(true);
        runtimeStatusProbeThread.start();
    }

    public String getActiveRendererName() {
        boolean displayX = xServer != null && xServer.isDisplayX();
        String renderer = xServerView instanceof com.zhao.pocketdeck.widget.NativeX11View
                ? ((com.zhao.pocketdeck.widget.NativeX11View) xServerView).getBackendName()
                : xServerView instanceof VulkanXServerView ? "Vulkan" : displayX ? "DisplayX" : "EGL";
        boolean trueDisplayX = shortcut != null ? shortcut.getTrueDisplayX() : container != null && container.getTrueDisplayX();
        return "DisplayX".equals(renderer) && trueDisplayX ? "DisplayX+" : renderer;
    }

    public String[][] getSidebarRuntimeStatusRows() {
        boolean displayX = xServer != null && xServer.isDisplayX();
        String renderer = getActiveRendererName();
        Switch upscaler = findViewById(R.id.SWEnableFSR);
        Spinner mode = findViewById(R.id.SPUpscalerMode);
        boolean upscalerAvailable = supportsVulkanRendererEffects() || xServerView instanceof XServerView && !displayX;
        boolean upscalerActive = upscalerAvailable && upscaler != null && upscaler.isChecked();
        boolean arm64ec = wineInfo != null && wineInfo.isArm64EC();
        boolean fex = arm64ec && "fexcore".equalsIgnoreCase(emulator);
        String version = container == null ? "" : shortcut != null
                ? shortcut.getExtra("fexcoreVersion", container.getFEXCoreVersion()) : container.getFEXCoreVersion();
        boolean detected = runtimeFexMode != com.zhao.pocketdeck.core.RuntimeBackendProbe.FexMode.NA;
        boolean unixlibs = runtimeFexMode == com.zhao.pocketdeck.core.RuntimeBackendProbe.FexMode.UNIXLIB;
        return new String[][] {
                {getString(R.string.ui_renderer), xServerView == null ? getString(R.string.sidebar_starting) : renderer, xServerView == null ? "off" : "active"},
                {getString(R.string.sidebar_upscaler), !upscalerAvailable ? getString(R.string.sidebar_unavailable) : upscalerActive && mode != null ? getString(R.string.sidebar_1_s_active, mode.getSelectedItem()) : getString(R.string.ui_off), upscalerActive ? "active" : "off"},
                {"FEXCore", !arm64ec ? getString(R.string.sidebar_not_applicable) : !fex ? getString(R.string.sidebar_off_1_s, emulator)
                        : (version == null ? "" : version + " ") + (detected ? getString(R.string.sidebar_active) : getString(R.string.sidebar_not_detected)), fex ? detected ? "active" : "warning" : "off"},
                {"Unixlibs", !fex ? getString(R.string.sidebar_not_applicable) : unixlibs ? getString(R.string.sidebar_active) : detected ? getString(R.string.sidebar_off_dll_mode) : getString(R.string.sidebar_not_detected), unixlibs ? "active" : fex && !detected ? "warning" : "off"}
        };
    }

    public boolean isSidebarFullscreenStretched() {
        return xServerView != null && xServerView.isFullscreen();
    }

    public boolean isSidebarSoftStretchSupported() {
        // The 4.2 Native X11 renderer gained the same controls as Java Vulkan.
        return supportsVulkanRendererEffects();
    }

    public int getSidebarDisplayMode() {
        if (xServerView != null && xServerView.isIntegerScaling()) return 3;
        return softStretchEnabled && isSidebarSoftStretchSupported() ? 2 : isSidebarFullscreenStretched() ? 1 : 0;
    }

    public void setSidebarFullscreenStretched(boolean stretch) {
        setSidebarDisplayMode(stretch ? 1 : 0);
    }

    public void setSidebarDisplayMode(int mode) {
        if (xServerView == null || mode < 0 || mode > 3
                || (mode >= 2 && !isSidebarSoftStretchSupported())) return;
        boolean newSoft = mode == 2;
        boolean wasInteger = xServerView.isIntegerScaling();
        boolean newInteger = mode == 3;
        if (xServerView instanceof VulkanRendererControls)
            ((VulkanRendererControls) xServerView).setStretchMode(newInteger ? 2 : newSoft ? 1 : 0);
        softStretchEnabled = newSoft;
        boolean fullscreen = mode == 1 || mode == 2;
        boolean fullscreenChanged = xServerView.isFullscreen() != fullscreen;
        if (fullscreenChanged) xServerView.toggleFullscreen();
        if ((fullscreenChanged || wasInteger != newInteger) && touchpadView != null)
            touchpadView.toggleFullscreen();
        View softButton = findViewById(R.id.BTItemSoftStretch);
        if (softButton != null) softButton.setSelected(newSoft);
    }

    public float[] getSidebarHudSummary() {
        return modernHud != null ? modernHud.getSessionSummary() : null;
    }

    public int getSidebarCurrentFpsLimit() {
        return userBaseFpsLimit;
    }

    public boolean isSidebarThermalEnabled() {
        return thermalFpsScalingEnabled;
    }

    public void applySidebarPowerMode(int limitFps, boolean thermalScaling) {
        onFpsLimiterSettingsChanged(limitFps, thermalScaling);
        if (shortcut != null) {
            shortcut.putExtra("nativeFpsLimit", String.valueOf(limitFps));
            shortcut.putExtra("nativeFpsLimiterEnabled", limitFps > 0 ? "1" : "0");
            shortcut.putExtra(com.zhao.pocketdeck.ui.FpsLimiterControl.EXTRA_THERMAL_SCALING, thermalScaling ? "1" : "0");
            shortcut.saveData();
        } else if (container != null) {
            container.putExtra("nativeFpsLimit", String.valueOf(limitFps));
            container.putExtra("nativeFpsLimiterEnabled", limitFps > 0 ? "1" : "0");
            container.putExtra(com.zhao.pocketdeck.ui.FpsLimiterControl.EXTRA_THERMAL_SCALING, thermalScaling ? "1" : "0");
            container.saveData();
        }
    }

    public String getSidebarWineSyncMode() {
        String raw = shortcut != null
                ? shortcut.getExtra("wineSyncMode", container != null ? container.getExtra("wineSyncMode", "auto") : "auto")
                : container != null ? container.getExtra("wineSyncMode", "auto") : "auto";
        return (raw == null || raw.isEmpty()) ? "auto" : raw;
    }

    public void setSidebarWineSyncMode(String mode) {
        putActiveGameExtra("wineSyncMode", mode);
        if (shortcut != null) shortcut.saveData();
        else if (container != null) container.saveData();
    }

    public boolean isSidebarDynamicRefreshEnabled() {
        return "1".equals(getGraphicsPreference("dynamicRefreshRate"));
    }

    public void setSidebarDynamicRefreshEnabled(boolean enabled) {
        putActiveGameExtra("dynamicRefreshRate", enabled ? "1" : "0");
        if (shortcut != null) shortcut.saveData();
        else if (container != null) container.saveData();
        if (!enabled) {
            boolean highRefresh = preferences != null && preferences.getBoolean("high_refresh_rate_mode", false);
            float hz = highRefresh ? pickHighestRefreshRate() : 60f;
            com.zhao.pocketdeck.core.PocketDeckPowerOptimizer.applyWindowRefreshRate(this, hz);
            refreshRate = hz;
            if (xServerView instanceof VulkanXServerView) {
                ((VulkanXServerView) xServerView).applyRefreshRateHint(hz);
            }
        } else {
            lastAppliedEffectiveFpsLimit = Integer.MIN_VALUE;
            applyEffectiveFpsLimitIfChanged(userBaseFpsLimit);
        }
    }

    public void resetSidebarControllers() {
        if (winHandler != null) winHandler.releaseAllControllerInputs();
    }

    public void showSidebarKeyboard() {
        if (drawerLayout != null) drawerLayout.closeDrawers();
        AppUtils.showKeyboard(this);
    }

    public void takeSidebarScreenshot() {
        if (drawerLayout != null) drawerLayout.closeDrawers();
        handler.postDelayed(() -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                AppUtils.showToast(this, "当前系统版本不支持快捷截屏");
                return;
            }
            View decor = getWindow().getDecorView();
            int w = decor.getWidth(), h = decor.getHeight();
            if (w <= 0 || h <= 0) return;
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
            try {
                android.view.PixelCopy.request(getWindow(), bmp, result -> {
                    if (result != android.view.PixelCopy.SUCCESS) {
                        bmp.recycle();
                        AppUtils.showToast(this, "截屏失败 (" + result + ")");
                        return;
                    }
                    new Thread(() -> {
                        String name = "PocketDeck_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(new java.util.Date()) + ".png";
                        boolean ok = false;
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                android.content.ContentValues values = new android.content.ContentValues();
                                values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
                                values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
                                values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/PocketDeck");
                                android.net.Uri uri = getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                                if (uri != null) {
                                    try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                                        if (out != null) ok = bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out);
                                    }
                                }
                            } else {
                                File dir = new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES), "PocketDeck");
                                if (!dir.exists()) dir.mkdirs();
                                try (java.io.FileOutputStream fos = new java.io.FileOutputStream(new File(dir, name))) {
                                    ok = bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, fos);
                                }
                            }
                        } catch (Throwable ignored) {
                            ok = false;
                        } finally {
                            bmp.recycle();
                        }
                        final boolean saved = ok;
                        runOnUiThread(() -> AppUtils.showToast(this, saved ? "已保存截屏至 Pictures/PocketDeck" : "保存截屏失败"));
                    }).start();
                }, new Handler(Looper.getMainLooper()));
            } catch (Throwable t) {
                bmp.recycle();
                AppUtils.showToast(this, "截屏失败: " + t.getMessage());
            }
        }, 220L);
    }

    private int activeSidebarItemId = R.id.BTItemFPS;
    private int activeSidebarPanelId = R.id.LLSubFPS;

    private final int[] sidebarPanelIds = {
        R.id.LLSubInput,
        R.id.LLSubMouse,
        R.id.LLSubFPS,
        R.id.LLSubGraphics,
        R.id.LLSubScreen,
        R.id.LLSubTaskManager
    };

    private final int[] sidebarItemIds = {
        R.id.BTItemInput,
        R.id.BTItemMouse,
        R.id.BTItemFPS,
        R.id.BTItemGraphics,
        R.id.BTItemScreen,
        R.id.BTItemTaskManager
    };

    private void hideAllSidebarPanels() {
        if (taskManagerSidebar != null) taskManagerSidebar.stop();
        for (int panelId : sidebarPanelIds) {
            View panel = findViewById(panelId);
            if (panel != null) panel.setVisibility(View.GONE);
        }
    }

    private void setSidebarActiveItem(int activeId) {
        float density = getResources().getDisplayMetrics().density;
        for (int itemId : sidebarItemIds) {
            View item = findViewById(itemId);
            if (item == null) continue;
            if (itemId == activeId) {
                GradientDrawable background = new GradientDrawable();
                background.setColor(Color.parseColor("#0F2D42"));
                background.setStroke((int) (1.1f * density), Color.parseColor("#0288D1"));
                background.setCornerRadius(density * 15);
                item.setBackground(background);
                item.animate().scaleX(1.025f).scaleY(1.025f).setDuration(105).start();
            } else {
                TypedValue outValue = new TypedValue();
                getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
                item.setBackgroundResource(outValue.resourceId);
                item.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).start();
            }
        }
    }

    private void openSidebarPanel(int parentId, int subId) {
        hideAllSidebarPanels();
        View sub = findViewById(subId);
        if (sub != null) {
            sub.setVisibility(View.VISIBLE);
            if (modernSidebar != null) {
                // The old sidebar is only a binding tree under Compose. Avoid
                // invisible animations and drawing invalidations on its panels.
                sub.animate().cancel();
                sub.setAlpha(1.0f);
                sub.setTranslationX(0.0f);
            } else {
                float density = getResources().getDisplayMetrics().density;
                sub.setAlpha(0.0f);
                sub.setTranslationX(-8.0f * density);
                sub.animate().alpha(1.0f).translationX(0.0f).setDuration(130).start();
            }
        }
        // This updates hidden old rail buttons; Compose owns its own rail.
        if (modernSidebar == null) setSidebarActiveItem(parentId);
        if (parentId != R.id.BTItemMouse && parentId != R.id.BTItemPause) {
            activeSidebarItemId = parentId;
            activeSidebarPanelId = subId;
        }
    }

    private void toggleOnClick(int parentId, int subId) {
        View parent = findViewById(parentId);
        View sub = findViewById(subId);
        if (parent != null && sub != null) {
            parent.setOnClickListener(v -> openSidebarPanel(parentId, subId));
        }
    }

    private ArrayAdapter<String> createSidebarSpinnerAdapter(String[] items) {
        return createSidebarSpinnerAdapter(items, null);
    }

    private ArrayAdapter<String> createSidebarSpinnerAdapter(String[] items, int[] labels) {
        return new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @Nullable
            @Override
            public String getItem(int position) {
                return labels != null && labels[position] != 0
                        ? getString(labels[position]) : super.getItem(position);
            }

            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                view.setTextColor(Color.parseColor("#EEF7FF"));
                view.setTextSize(14);
                view.setSingleLine(true);
                return view;
            }

            @Override
            public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView view = (TextView) super.getDropDownView(position, convertView, parent);
                view.setTextColor(Color.parseColor("#EEF7FF"));
                view.setBackgroundColor(Color.parseColor("#0E2231"));
                view.setTextSize(14);
                return view;
            }
        };
    }

    public void refreshSidebarControls() {
        if (modernSidebar != null) modernSidebar.onRuntimeStatusChanged();
    }

    private void setupSidebarHudControls() {
        Switch       swHudMaster     = findViewById(R.id.SWHudMaster);
        Spinner      spHudStyle      = findViewById(R.id.SPHudStyle);
        LinearLayout llHudStyleRow   = findViewById(R.id.LLHudStyleRow);
        LinearLayout llModernOptions = findViewById(R.id.LLModernHudOptions);
        CheckBox     cbFps           = findViewById(R.id.CBHudFps);
        CheckBox     cbGpu           = findViewById(R.id.CBHudGpu);
        CheckBox     cbCpuRam        = findViewById(R.id.CBHudCpuRam);
        CheckBox     cbRam           = findViewById(R.id.CBHudRam);
        CheckBox     cbBattTemp      = findViewById(R.id.CBHudBattTemp);
        CheckBox     cbRenderer      = findViewById(R.id.CBHudRenderer);
        SeekBar      sbScale         = findViewById(R.id.SBHudScale);
        SeekBar      sbAlpha         = findViewById(R.id.SBHudAlpha);
        View         btResetHud      = findViewById(R.id.BTResetHud);

        int currentMode = getHudMode();
        boolean hudOn = currentMode != 0;
        // An off HUD has no selected style yet; the first activation uses Modern.
        boolean isModern = currentMode != 1;

        if (spHudStyle != null) {
            ArrayAdapter<String> styleAdapter = createSidebarSpinnerAdapter(new String[]{"Classic", "Modern"}, new int[]{R.string.ui_classic, R.string.ui_modern});
            styleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spHudStyle.setAdapter(styleAdapter);
            spHudStyle.setSelection(isModern ? 1 : 0, false);
        }
        if (llHudStyleRow  != null) llHudStyleRow.setVisibility(hudOn ? View.VISIBLE : View.GONE);
        if (llModernOptions != null) llModernOptions.setVisibility(hudOn && isModern ? View.VISIBLE : View.GONE);

        if (modernHud != null) {
            syncModernHudSidebarUI(cbFps, cbGpu, cbCpuRam, cbRam, cbBattTemp, cbRenderer, sbScale, sbAlpha);
        }
        if (sbScale != null) sbScale.setOnValueChangeListener((sb, v, isFinal) -> {
            if (modernHud != null) modernHud.setHudScale(1f + (v - 50f) / 50f, isFinal);
        });
        if (sbAlpha != null) sbAlpha.setOnValueChangeListener((sb, v, isFinal) -> {
            if (modernHud != null) modernHud.setHudAlpha(v / 100f, isFinal);
        });
        if (btResetHud != null) btResetHud.setOnClickListener(v -> {
            if (swHudMaster != null && swHudMaster.isChecked() && spHudStyle != null && spHudStyle.getSelectedItemPosition() == 1) {
                if (modernHud != null) {
                    modernHud.forceReset();
                    syncModernHudSidebarUI(cbFps, cbGpu, cbCpuRam, cbRam, cbBattTemp, cbRenderer, sbScale, sbAlpha);
                }
            }
        });

        if (swHudMaster != null) {
            swHudMaster.setChecked(hudOn);
            swHudMaster.setOnCheckedChangeListener((btn, checked) -> {
                int style = resolveSelectedStyle(spHudStyle);
                if (checked) {
                    enableHudLazily(style);
                    if (llHudStyleRow  != null) llHudStyleRow.setVisibility(View.VISIBLE);
                    if (llModernOptions != null)
                        llModernOptions.setVisibility(style == 2 ? View.VISIBLE : View.GONE);
                    if (style == 2 && modernHud != null) {
                        syncModernHudSidebarUI(cbFps, cbGpu, cbCpuRam, cbRam, cbBattTemp, cbRenderer, sbScale, sbAlpha);
                    }
                    saveHudModeToContainer(style);
                } else {
                    if (classicHud != null) classicHud.disableByUser();
                    if (modernHud  != null) modernHud.disableByUser();
                    if (llHudStyleRow  != null) llHudStyleRow.setVisibility(View.GONE);
                    if (llModernOptions != null) llModernOptions.setVisibility(View.GONE);
                    saveHudModeToContainer(0);
                }
            });
        }

        if (spHudStyle != null) {
            spHudStyle.post(() -> spHudStyle.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                        if (swHudMaster == null || !swHudMaster.isChecked()) return;
                        int newStyle = (pos == 1) ? 2 : 1;
                        if (classicHud != null) classicHud.disableByUser(false);
                        if (modernHud  != null) modernHud.disableByUser(false);
                        enableHudLazily(newStyle);
                        if (llModernOptions != null)
                            llModernOptions.setVisibility(newStyle == 2 ? View.VISIBLE : View.GONE);
                        if (newStyle == 2 && modernHud != null) {
                            syncModernHudSidebarUI(cbFps, cbGpu, cbCpuRam, cbRam, cbBattTemp, cbRenderer, sbScale, sbAlpha);
                        }
                        saveHudModeToContainer(newStyle);
                    }
                    @Override public void onNothingSelected(AdapterView<?> p) {}
                }
            ));
        }
    }

    private void syncModernHudSidebarUI(CheckBox cbFps, CheckBox cbGpu, CheckBox cbCpuRam,
                                        CheckBox cbRam, CheckBox cbBattTemp,
                                        CheckBox cbRenderer, SeekBar sbScale, SeekBar sbAlpha) {
        if (modernHud == null) return;
        // Detach legacy listeners before reflecting preferences into the controls.
        for (CheckBox box : new CheckBox[]{cbFps, cbGpu, cbCpuRam, cbRam, cbBattTemp, cbRenderer}) {
            if (box != null) box.setOnCheckedChangeListener(null);
        }
        modernHud.syncCheckboxes(cbFps, cbGpu, cbCpuRam, cbBattTemp, cbRenderer, cbRam);
        bindModernHudCheckboxes(cbFps, cbGpu, cbCpuRam, cbRam, cbBattTemp, cbRenderer);
        if (sbScale != null) sbScale.setValue((modernHud.getHudScale() - 1f) * 50f + 50f);
        if (sbAlpha != null) sbAlpha.setValue(modernHud.getHudAlpha() * 100f);
    }

    private void enableHudLazily(int style) {
        FrameLayout rootView = findViewById(R.id.FLXServerDisplay);
        if (rootView == null || xServerView == null) return;
        final XServerRendererView renderer = xServerView;

        boolean rendererAlreadyActive = (activeRendererWindowId != -1);
        if (style == 2) {
            if (modernHud == null) {
                modernHud = new WinlatorHUD(this);
                modernHud.setVisibility(View.GONE);
                rootView.addView(modernHud);
                if (rendererAlreadyActive) {

                    frameRatingWindowId = activeRendererWindowId;
                    renderer.setFpsWindowId(frameRatingWindowId);

                    final String name = lastRendererName;
                    modernHud.onRendererDetected(name);
                }
            }
            renderer.setFrameRating(modernHud);
            modernHud.enableByUser();
        } else {
            if (classicHud == null) {
                classicHud = new FrameRating(this, graphicsDriverConfig);
                classicHud.setVisibility(View.GONE);
                rootView.addView(classicHud);
                if (rendererAlreadyActive) {
                    frameRatingWindowId = activeRendererWindowId;
                    renderer.setFpsWindowId(frameRatingWindowId);
                    runOnUiThread(() -> classicHud.update());
                }
            }
            renderer.setFrameRating(classicHud);
            classicHud.enableByUser();
        }
    }

    private void bindModernHudCheckboxes(CheckBox cbFps, CheckBox cbGpu, CheckBox cbCpuRam,
            CheckBox cbRam, CheckBox cbBattTemp, CheckBox cbRenderer) {
        if (modernHud == null) return;
        if (cbFps      != null) cbFps.setOnCheckedChangeListener((b, v) -> modernHud.toggleElement(0, v));
        if (cbGpu      != null) cbGpu.setOnCheckedChangeListener((b, v) -> modernHud.toggleElement(2, v));
        if (cbCpuRam   != null) cbCpuRam.setOnCheckedChangeListener((b, v) -> modernHud.toggleElement(3, v));
        if (cbRam      != null) cbRam.setOnCheckedChangeListener((b, v) -> modernHud.toggleElement(7, v));
        if (cbBattTemp != null) cbBattTemp.setOnCheckedChangeListener((b, v) -> modernHud.toggleElement(4, v));
        if (cbRenderer != null) cbRenderer.setOnCheckedChangeListener((b, v) -> modernHud.toggleElement(6, v));
    }

    private int resolveSelectedStyle(Spinner spHudStyle) {
        if (spHudStyle == null) return 2;
        return spHudStyle.getSelectedItemPosition() == 1 ? 2 : 1;
    }

    private void saveHudModeToContainer(int mode) {
        if (container == null) return;
        if (shortcut != null) {
            shortcut.putExtra("hudMode", String.valueOf(mode));
            shortcut.saveData();
        } else {
            container.putExtra("hudMode", String.valueOf(mode));
            container.setShowFPS(mode != 0);
            container.saveData();
        }
        if (xServerView instanceof com.zhao.pocketdeck.widget.NativeX11View) {
            ((com.zhao.pocketdeck.widget.NativeX11View) xServerView).setHudMode(mode);
        }
        if (xServerView instanceof XServerView) {
            ((XServerView) xServerView).setShowFPS(mode != 0);
        }
    }

    private String getGraphicsPreference(String key) {
        if ("graphicsFilterMode".equals(key) && shortcut != null)
            return String.valueOf(shortcut.getRendererFilterMode());
        String fallback = container != null ? container.getExtra(key) : "";
        return shortcut != null ? shortcut.getExtra(key, fallback) : fallback;
    }

    private void saveSidebarFrameGeneration(boolean enabled) {
        String value = enabled ? "1" : "0";
        if (shortcut != null) {
            shortcut.putExtra("frameGen", value);
            shortcut.saveData();
        } else if (container != null) {
            container.putExtra("frameGen", value);
            container.saveData();
        }
    }

    private void saveSidebarFrameGenerationEngine(String engine, boolean enabled) {
        String value = enabled ? "1" : "0";
        if (shortcut != null) {
            shortcut.putExtra("frameGenEngine", engine);
            shortcut.putExtra("frameGen", value);
            shortcut.saveData();
        } else if (container != null) {
            container.putExtra("frameGenEngine", engine);
            container.putExtra("frameGen", value);
            container.saveData();
        }
    }

    private void awaitSidebarFrameGeneration(VulkanRendererControls renderer,
            java.util.function.Consumer<Boolean> completion) {
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        final long deadline = android.os.SystemClock.uptimeMillis() + 5000L;
        handler.post(new Runnable() {
            @Override public void run() {
                if (isFinishing() || isDestroyed() || xServerView != renderer) return;
                boolean pending = renderer instanceof com.zhao.pocketdeck.widget.NativeX11View &&
                    ((com.zhao.pocketdeck.widget.NativeX11View) renderer).isFrameGenerationTransitionPending();
                if (!pending) completion.accept(true);
                else if (android.os.SystemClock.uptimeMillis() >= deadline) completion.accept(false);
                else handler.postDelayed(this, 50L);
            }
        });
    }

    private void switchSidebarFrameGeneration(VulkanRendererControls renderer, String next,
            java.util.function.Consumer<Boolean> completion) {
        final String previous = renderer.getFrameGenerationEngine();
        final boolean wasEnabled = renderer.isFrameGenerationRequested() ||
            renderer.isFrameGenerationEnabled();
        if (next.equals(previous)) {
            completion.accept(true);
            return;
        }
        // An inactive LSFG selection is allowed without shaders, just like the editor.
        if (wasEnabled && "lsfg".equals(next) &&
                LosslessScaling.getStatus(this, true) != LosslessScaling.STATUS_OK) {
            completion.accept(false);
            return;
        }

        // The old engine must be fully disabled before changing its ID. The
        // native X11 worker drains GPU submissions before acknowledging this.
        if (!renderer.setFrameGenerationEnabled(false)) {
            completion.accept(false);
            return;
        }
        awaitSidebarFrameGeneration(renderer, stopped -> {
            if (!stopped || renderer.isFrameGenerationEnabled()) {
                renderer.setFrameGenerationEnabled(false);
                completion.accept(false);
                return;
            }
            renderer.setFrameGenerationEngine(next);
            if (!next.equals(renderer.getFrameGenerationEngine())) {
                if (wasEnabled) renderer.setFrameGenerationEnabled(true);
                completion.accept(false);
                return;
            }
            if (!wasEnabled) {
                completion.accept(true);
                return;
            }
            boolean requested = renderer.setFrameGenerationEnabled(true);
            awaitSidebarFrameGeneration(renderer, applied -> {
                if (requested && applied && renderer.isFrameGenerationEnabled()) {
                    completion.accept(true);
                    return;
                }
                // Roll back only after the failed/new engine has drained.
                renderer.setFrameGenerationEnabled(false);
                awaitSidebarFrameGeneration(renderer, drained -> {
                    if (!drained || renderer.isFrameGenerationEnabled()) {
                        completion.accept(false);
                        return;
                    }
                    renderer.setFrameGenerationEngine(previous);
                    if (previous.equals(renderer.getFrameGenerationEngine()))
                        renderer.setFrameGenerationEnabled(true);
                    awaitSidebarFrameGeneration(renderer, restored -> {
                        if (!restored || !renderer.isFrameGenerationEnabled())
                            renderer.setFrameGenerationEnabled(false);
                        completion.accept(false);
                    });
                });
            });
        });
    }

    private void saveSidebarFrameGenerationSettings(int multiplier, int targetRate, int flowScale) {
        String[][] values = {
            {"frameGenMultiplier", String.valueOf(multiplier)},
            {"frameGenTargetRate", String.valueOf(targetRate)},
            {"frameGenFlowScale", String.valueOf(flowScale)}
        };
        if (shortcut != null) {
            for (String[] value : values) shortcut.putExtra(value[0], value[1]);
            shortcut.saveData();
        } else if (container != null) {
            for (String[] value : values) container.putExtra(value[0], value[1]);
            container.saveData();
        }
    }

    private void putActiveGameExtra(String key, String value) {
        if (shortcut != null) shortcut.putExtra(key, value);
        else if (container != null) container.putExtra(key, value);
    }

    private void saveSidebarGraphicsState() {
        if (!graphicsControlsReady || container == null) return;
        Switch enabled = findViewById(R.id.SWEnableFSR);
        Spinner upscaler = findViewById(R.id.SPUpscalerMode);
        Spinner postFx = findViewById(R.id.SPPostFXMode);
        Spinner fps = findViewById(R.id.SPNativeFPS);
        SeekBar sharpness = findViewById(R.id.SBSharpness);
        if (enabled == null || upscaler == null || postFx == null || sharpness == null) return;
        int filterMode = enabled.isChecked()
                ? Math.max(0, upscaler.getSelectedItemPosition()) + 2 : 0;
        String[][] values = {
            {"graphicsFilterMode", String.valueOf(filterMode)},
            {"graphicsPostFXMode", String.valueOf(Math.max(0, postFx.getSelectedItemPosition()))},
            {"graphicsSharpness", String.valueOf(sharpness.getValue())},
            {"graphicsColorMode", "0"}
        };
        // The modern FPS control owns nativeFpsLimit. Its replacement spinner
        // is absent, so do not create an "Off" override of the container preset.
        if (fps != null) {
            String preset = String.valueOf(Math.max(0, fps.getSelectedItemPosition()));
            if (shortcut != null) shortcut.putExtra("graphicsFpsPreset", preset);
            else container.putExtra("graphicsFpsPreset", preset);
        }
        if (shortcut != null) shortcut.setRendererFilterMode(filterMode);
        else container.setRendererFilterMode(filterMode);
        for (String[] value : values) {
            if (shortcut != null) shortcut.putExtra(value[0], value[1]);
            else container.putExtra(value[0], value[1]);
        }
        if (shortcut != null) shortcut.saveData();
        else container.saveData();
    }

    private boolean supportsVulkanRendererEffects() {
        return xServerView instanceof VulkanRendererControls && (!(xServerView instanceof com.zhao.pocketdeck.widget.NativeX11View)
                || ((com.zhao.pocketdeck.widget.NativeX11View) xServerView).isVulkanBackend());
    }

    private void setupSidebarGraphicsControls() {
        final boolean isVulkanRenderer = supportsVulkanRendererEffects();

        View reshadePanel = findViewById(R.id.LLSubReshade);
        View postFxDivider = findViewById(R.id.VPostFXDivider);
        View postFxOptions = findViewById(R.id.LLPostFXOptions);

        if (reshadePanel != null) {
            reshadePanel.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
        }
        if (postFxDivider != null) {
            postFxDivider.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
        }
        if (postFxOptions != null) {
            postFxOptions.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
        }

        final XServerRendererView renderer = xServerView;
        final VulkanRendererControls vkRenderer = renderer instanceof VulkanRendererControls ? (VulkanRendererControls) renderer : null;
        final XServerView nativeRenderer = renderer instanceof XServerView ? (XServerView) renderer : null;

        Spinner spNativeFPS        = findViewById(R.id.SPNativeFPS);
        View    llStandardOptions  = findViewById(R.id.LLStandardOptions);
        Switch  swEnableFSR        = findViewById(R.id.SWEnableFSR);
        Spinner spUpscalerMode     = findViewById(R.id.SPUpscalerMode);
        View    lblSharpnessHeader = findViewById(R.id.LBLSharpnessHeader);
        SeekBar sbSharpness        = findViewById(R.id.SBSharpness);
        Spinner spPostFXMode       = findViewById(R.id.SPPostFXMode);
        Spinner spColorMode        = findViewById(R.id.SPColorMode);
        View    btSaveGraphicsPreset = findViewById(R.id.BTSaveGraphicsPreset);
        View    llFrameGenOptions  = findViewById(R.id.LLFrameGenOptions);
        Switch  swEnableFrameGen   = findViewById(R.id.SWEnableFrameGen);
        Spinner spFrameGenEngine = findViewById(R.id.SPFrameGenEngine);
        final boolean[] switchingFrameGen = {false};
        if (swEnableFrameGen != null && vkRenderer != null) {
            swEnableFrameGen.setTag(null);
            swEnableFrameGen.setText("wfg".equals(vkRenderer.getFrameGenerationEngine())
                ? "WFG Frame Generation" : getString(R.string.sidebar_lsfg_frame_generation));
        }
        View    llFrameGenSettings = findViewById(R.id.LLFrameGenSettings);
        View    llFrameGenMultiplierSettings = findViewById(R.id.LLFrameGenMultiplierSettings);
        Spinner spFrameGenMode = findViewById(R.id.SPFrameGenMode);
        Spinner spFrameGenMultiplier = findViewById(R.id.SPFrameGenMultiplier);
        Spinner spFrameGenQuality = findViewById(R.id.SPFrameGenQuality);

        if (llFrameGenOptions != null)
            llFrameGenOptions.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
        if (spColorMode    != null) spColorMode.setVisibility(View.GONE);
        if (llStandardOptions != null) llStandardOptions.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
        if (btSaveGraphicsPreset != null) btSaveGraphicsPreset.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
        if (nativeRenderer != null) {
            if (swEnableFSR        != null) swEnableFSR.setVisibility(View.GONE);
            if (spUpscalerMode     != null) spUpscalerMode.setVisibility(View.GONE);
            if (lblSharpnessHeader != null) lblSharpnessHeader.setVisibility(View.GONE);
            if (sbSharpness        != null) sbSharpness.setVisibility(View.GONE);
            if (spPostFXMode       != null) spPostFXMode.setVisibility(View.GONE);
        }

        final int[]    fpsValues = {0, 30, 60, 90, 120};
        final String[] fpsLabels = {getString(R.string.ui_off), "30 FPS", "60 FPS", "90 FPS", "120 FPS"};
        final int[] frameGenTargetValues = {-1, 0, 60, 90, 120, 144, 165};
        final String[] frameGenModeLabels = {
            getString(R.string.sidebar_automatic_display), getString(R.string.ui_fixed_multiplier), getString(R.string.sidebar_adaptive_1_d_fps, 60),
            getString(R.string.sidebar_adaptive_1_d_fps, 90), getString(R.string.sidebar_adaptive_1_d_fps, 120), getString(R.string.sidebar_adaptive_1_d_fps, 144),
            getString(R.string.sidebar_adaptive_1_d_fps, 165)
        };
        final int[] frameGenMultiplierValues = {2, 3, 4};
        final String[] frameGenMultiplierLabels = {"2x", "3x", "4x"};
        final int[] frameGenQualityValues = {40, 50, 70, 100};
        final String[] frameGenQualityLabels = {
            getString(R.string.ui_ultra_performance), getString(R.string.performance), getString(R.string.profile_balanced), getString(R.string.ui_quality)
        };

        if (spNativeFPS != null) {
            ArrayAdapter<String> a = createSidebarSpinnerAdapter(fpsLabels, new int[]{R.string.ui_off, 0, 0, 0, 0});
            a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spNativeFPS.setAdapter(a);
            String savedFps = getGraphicsPreference("graphicsFpsPreset");
            int savedFpsPos = safeParseInt(savedFps);
            if (savedFpsPos < 0 || savedFpsPos >= fpsLabels.length) savedFpsPos = 0;
            spNativeFPS.setSelection(savedFpsPos);
            int initialFpsLimit = savedFpsPos < fpsValues.length ? fpsValues[savedFpsPos] : 0;
            if (vkRenderer != null) vkRenderer.setFpsLimit(initialFpsLimit);
            if (nativeRenderer != null) nativeRenderer.setFpsLimit(initialFpsLimit);
            spNativeFPS.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    if (llStandardOptions != null) llStandardOptions.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
                    if (llFrameGenOptions != null)
                        llFrameGenOptions.setVisibility(isVulkanRenderer ? View.VISIBLE : View.GONE);
                    int fpsLimit = pos < fpsValues.length ? fpsValues[pos] : 0;
                    if (vkRenderer != null) vkRenderer.setFpsLimit(fpsLimit);
                    if (nativeRenderer != null) nativeRenderer.setFpsLimit(fpsLimit);
                    saveSidebarGraphicsState();
                    if (!isVulkanRenderer && container != null) {
                        if (shortcut != null) {
                            shortcut.putExtra("graphicsFpsPreset", String.valueOf(pos)); shortcut.saveData();
                        } else {
                            container.putExtra("graphicsFpsPreset", String.valueOf(pos)); container.saveData();
                        }
                    }
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
        }

        if (btSaveGraphicsPreset != null) {
            btSaveGraphicsPreset.setOnClickListener(v -> {
                if (container == null) return;
                putActiveGameExtra("graphicsFpsPreset",
                    String.valueOf(spNativeFPS != null ? spNativeFPS.getSelectedItemPosition() : 0));
                if (vkRenderer != null) {
                    putActiveGameExtra("graphicsFilterMode",
                        String.valueOf(swEnableFSR != null && swEnableFSR.isChecked()
                            ? (spUpscalerMode != null ? spUpscalerMode.getSelectedItemPosition() + 2 : 2) : 0));
                    putActiveGameExtra("graphicsSharpness",
                        String.valueOf(sbSharpness != null ? sbSharpness.getValue() : 50f));
                    putActiveGameExtra("graphicsPostFXMode",
                        String.valueOf(spPostFXMode != null ? spPostFXMode.getSelectedItemPosition() : 0));
                    putActiveGameExtra("graphicsColorMode", "0");
                    int modePos = spFrameGenMode != null
                        ? spFrameGenMode.getSelectedItemPosition() : 1;
                    int multiplierPos = spFrameGenMultiplier != null
                        ? spFrameGenMultiplier.getSelectedItemPosition() : 0;
                    int qualityPos = spFrameGenQuality != null
                        ? spFrameGenQuality.getSelectedItemPosition() : 2;
                    modePos = Math.max(0, Math.min(frameGenTargetValues.length - 1, modePos));
                    multiplierPos = Math.max(0,
                        Math.min(frameGenMultiplierValues.length - 1, multiplierPos));
                    qualityPos = Math.max(0,
                        Math.min(frameGenQualityValues.length - 1, qualityPos));
                    String frameGenEnabledValue =
                        vkRenderer.isFrameGenerationRequested() ? "1" : "0";
                    String frameGenMultiplierValue =
                        String.valueOf(frameGenMultiplierValues[multiplierPos]);
                    String frameGenTargetValue =
                        String.valueOf(frameGenTargetValues[modePos]);
                    String frameGenQualityValue =
                        String.valueOf(frameGenQualityValues[qualityPos]);
                    putActiveGameExtra("frameGen", frameGenEnabledValue);
                    putActiveGameExtra("frameGenEngine", vkRenderer.getFrameGenerationEngine());
                    putActiveGameExtra("frameGenMultiplier", frameGenMultiplierValue);
                    putActiveGameExtra("frameGenTargetRate", frameGenTargetValue);
                    putActiveGameExtra("frameGenFlowScale", frameGenQualityValue);
                }
                if (shortcut != null) shortcut.saveData();
                else container.saveData();
                Toast.makeText(this, getString(R.string.sidebar_preset_saved), Toast.LENGTH_SHORT).show();
            });
        }

        if (vkRenderer == null || !isVulkanRenderer) return;

        if (spFrameGenMode != null) {
            ArrayAdapter<String> adapter = createSidebarSpinnerAdapter(frameGenModeLabels, new int[]{R.string.sidebar_automatic_display, R.string.ui_fixed_multiplier, R.string.sidebar_adaptive_60_fps, R.string.sidebar_adaptive_90_fps, R.string.sidebar_adaptive_120_fps, R.string.sidebar_adaptive_144_fps, R.string.sidebar_adaptive_165_fps});
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spFrameGenMode.setAdapter(adapter);
            int selected = 1;
            int targetRate = vkRenderer.getFrameGenerationTargetRate();
            for (int i = 0; i < frameGenTargetValues.length; i++) {
                if (frameGenTargetValues[i] == targetRate) {
                    selected = i;
                    break;
                }
            }
            spFrameGenMode.setSelection(selected, false);
        }
        if (spFrameGenMultiplier != null) {
            ArrayAdapter<String> adapter = createSidebarSpinnerAdapter(frameGenMultiplierLabels);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spFrameGenMultiplier.setAdapter(adapter);
            int multiplier = Math.max(2, Math.min(4,
                vkRenderer.getFrameGenerationMultiplier()));
            spFrameGenMultiplier.setSelection(multiplier - 2, false);
        }
        if (spFrameGenQuality != null) {
            ArrayAdapter<String> adapter = createSidebarSpinnerAdapter(frameGenQualityLabels, new int[]{R.string.ui_ultra_performance, R.string.performance, R.string.profile_balanced, R.string.ui_quality});
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spFrameGenQuality.setAdapter(adapter);
            int flowScale = vkRenderer.getFrameGenerationFlowScale();
            int selected = 2;
            int smallestDistance = Integer.MAX_VALUE;
            for (int i = 0; i < frameGenQualityValues.length; i++) {
                int distance = Math.abs(frameGenQualityValues[i] - flowScale);
                if (distance < smallestDistance) {
                    selected = i;
                    smallestDistance = distance;
                }
            }
            spFrameGenQuality.setSelection(selected, false);
        }

        Runnable updateFrameGenVisibility = () -> {
            boolean enabled = swEnableFrameGen != null && swEnableFrameGen.isChecked();
            if (llFrameGenSettings != null)
                llFrameGenSettings.setVisibility(enabled ? View.VISIBLE : View.GONE);
            int modePos = spFrameGenMode != null
                ? spFrameGenMode.getSelectedItemPosition() : 1;
            boolean fixedMultiplier = modePos >= 0 &&
                frameGenTargetValues[Math.min(modePos, frameGenTargetValues.length - 1)] == 0;
            if (llFrameGenMultiplierSettings != null)
                llFrameGenMultiplierSettings.setVisibility(
                    enabled && fixedMultiplier ? View.VISIBLE : View.GONE);
        };
        Runnable applyFrameGenSettings = () -> {
            if (switchingFrameGen[0] || swEnableFrameGen == null || !swEnableFrameGen.isChecked()) return;
            int modePos = spFrameGenMode != null
                ? spFrameGenMode.getSelectedItemPosition() : 1;
            int multiplierPos = spFrameGenMultiplier != null
                ? spFrameGenMultiplier.getSelectedItemPosition() : 0;
            int qualityPos = spFrameGenQuality != null
                ? spFrameGenQuality.getSelectedItemPosition() : 2;
            modePos = Math.max(0, Math.min(frameGenTargetValues.length - 1, modePos));
            multiplierPos = Math.max(0,
                Math.min(frameGenMultiplierValues.length - 1, multiplierPos));
            qualityPos = Math.max(0,
                Math.min(frameGenQualityValues.length - 1, qualityPos));
            vkRenderer.setFrameGenerationSettings(
                frameGenMultiplierValues[multiplierPos], frameGenTargetValues[modePos],
                frameGenQualityValues[qualityPos]);
        };

        // Opening the sidebar must not overwrite inherited or saved preferences.
        final int[] previousFrameGenSelections = {
            spFrameGenMode != null ? spFrameGenMode.getSelectedItemPosition() : -1,
            spFrameGenMultiplier != null ? spFrameGenMultiplier.getSelectedItemPosition() : -1,
            spFrameGenQuality != null ? spFrameGenQuality.getSelectedItemPosition() : -1
        };
        Runnable onFrameGenSelectionChanged = () -> {
            int mode = spFrameGenMode != null ? spFrameGenMode.getSelectedItemPosition() : -1;
            int multiplier = spFrameGenMultiplier != null ? spFrameGenMultiplier.getSelectedItemPosition() : -1;
            int quality = spFrameGenQuality != null ? spFrameGenQuality.getSelectedItemPosition() : -1;
            if (mode == previousFrameGenSelections[0] &&
                multiplier == previousFrameGenSelections[1] &&
                quality == previousFrameGenSelections[2]) return;
            previousFrameGenSelections[0] = mode;
            previousFrameGenSelections[1] = multiplier;
            previousFrameGenSelections[2] = quality;
            if (swEnableFrameGen != null && swEnableFrameGen.isChecked()) {
                applyFrameGenSettings.run();
                saveSidebarFrameGenerationSettings(
                    vkRenderer.getFrameGenerationMultiplier(),
                    vkRenderer.getFrameGenerationTargetRate(),
                    vkRenderer.getFrameGenerationFlowScale());
            }
        };

        if (spFrameGenMode != null) {
            spFrameGenMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    updateFrameGenVisibility.run();
                    onFrameGenSelectionChanged.run();
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
        }
        AdapterView.OnItemSelectedListener applyFrameGenSelection =
            new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    onFrameGenSelectionChanged.run();
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            };
        if (spFrameGenMultiplier != null)
            spFrameGenMultiplier.setOnItemSelectedListener(applyFrameGenSelection);
        if (spFrameGenQuality != null)
            spFrameGenQuality.setOnItemSelectedListener(applyFrameGenSelection);

        if (swEnableFrameGen != null) {
            final boolean[] updatingFrameGenSwitch = {false};
            swEnableFrameGen.setOnCheckedChangeListener((button, checked) -> {
                if (updatingFrameGenSwitch[0] || switchingFrameGen[0]) return;
                if (checked && !"wfg".equals(vkRenderer.getFrameGenerationEngine()) && LosslessScaling.getStatus(this, true) !=
                        LosslessScaling.STATUS_OK) {
                    updatingFrameGenSwitch[0] = true;
                    swEnableFrameGen.setChecked(false);
                    updatingFrameGenSwitch[0] = false;
                    updateFrameGenVisibility.run();
                    Toast.makeText(this,
                        "Import a valid Lossless.dll in the container settings first.",
                        Toast.LENGTH_LONG).show();
                    return;
                }
                if (!vkRenderer.setFrameGenerationEnabled(checked)) {
                    updatingFrameGenSwitch[0] = true;
                    swEnableFrameGen.setChecked(false);
                    updatingFrameGenSwitch[0] = false;
                    updateFrameGenVisibility.run();
                    Toast.makeText(this,
                        "Frame generation could not be enabled with the current Vulkan driver or surface.",
                        Toast.LENGTH_LONG).show();
                    return;
                }
                updateFrameGenVisibility.run();
                if (checked) applyFrameGenSettings.run();
                saveSidebarFrameGeneration(checked);
                Log.i("XServerDisplayActivity",
                    vkRenderer.getFrameGenerationEngine() + " runtime toggle: " + (checked ? "enabled" : "disabled"));
            });
            vkRenderer.setOnFrameGenerationStateChangedListener(() -> {
                if (switchingFrameGen[0]) return;
                updatingFrameGenSwitch[0] = true;
                swEnableFrameGen.setChecked(vkRenderer.isFrameGenerationRequested());
                updatingFrameGenSwitch[0] = false;
                updateFrameGenVisibility.run();
                if (modernSidebar != null) modernSidebar.onRuntimeStatusChanged();
            });
            updatingFrameGenSwitch[0] = true;
            swEnableFrameGen.setChecked(vkRenderer.isFrameGenerationRequested());
            updatingFrameGenSwitch[0] = false;

            if (spFrameGenEngine != null) {
                ArrayAdapter<String> adapter = createSidebarSpinnerAdapter(new String[]{"LSFG", "WFG"});
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spFrameGenEngine.setAdapter(adapter);
                spFrameGenEngine.setSelection("wfg".equals(vkRenderer.getFrameGenerationEngine()) ? 1 : 0, false);
                spFrameGenEngine.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                    @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                        if (switchingFrameGen[0]) return;
                        String next = pos == 1 ? "wfg" : "lsfg";
                        if (next.equals(vkRenderer.getFrameGenerationEngine())) return;
                        if (vkRenderer.isFrameGenerationRequested() && "lsfg".equals(next) &&
                                LosslessScaling.getStatus(XServerDisplayActivity.this, true) != LosslessScaling.STATUS_OK) {
                            spFrameGenEngine.setSelection(1, false);
                            Toast.makeText(XServerDisplayActivity.this,
                                "Import a valid Lossless.dll in the container settings first.",
                                Toast.LENGTH_LONG).show();
                            return;
                        }
                        switchingFrameGen[0] = true;
                        View[] controls = {spFrameGenEngine, swEnableFrameGen, spFrameGenMode,
                            spFrameGenMultiplier, spFrameGenQuality, btSaveGraphicsPreset};
                        for (View control : controls) if (control != null) control.setEnabled(false);
                        switchSidebarFrameGeneration(vkRenderer, next, success -> {
                            String selected = vkRenderer.getFrameGenerationEngine();
                            boolean requested = vkRenderer.isFrameGenerationRequested();
                            updatingFrameGenSwitch[0] = true;
                            spFrameGenEngine.setSelection("wfg".equals(selected) ? 1 : 0, false);
                            swEnableFrameGen.setText("wfg".equals(selected)
                                ? "WFG Frame Generation" : getString(R.string.sidebar_lsfg_frame_generation));
                            swEnableFrameGen.setChecked(requested);
                            updatingFrameGenSwitch[0] = false;
                            switchingFrameGen[0] = false;
                            for (View control : controls) if (control != null) control.setEnabled(true);
                            updateFrameGenVisibility.run();
                            saveSidebarFrameGenerationEngine(selected, requested);
                            if (modernSidebar != null) modernSidebar.onRuntimeStatusChanged();
                            if (!success) Toast.makeText(XServerDisplayActivity.this,
                                R.string.sidebar_frame_generation_switch_failed, Toast.LENGTH_LONG).show();
                        });
                    }
                    @Override public void onNothingSelected(AdapterView<?> p) {}
                });
            }
        }
        updateFrameGenVisibility.run();

        final int baseFilterMode = Math.min(1, shortcut != null ? shortcut.getRendererFilterMode()
                : container != null ? container.getRendererFilterMode() : 0);
        String savedFilter = getGraphicsPreference("graphicsFilterMode");
        int initialFilter = savedFilter.isEmpty()
                ? (shortcut != null ? shortcut.getRendererFilterMode()
                    : container != null ? container.getRendererFilterMode() : 0)
                : safeParseInt(savedFilter);
        boolean fsrOn = initialFilter >= 2 && initialFilter <= 5;
        final String[] upscalerLabels = {"SGSR", "FSR", "Lanczos 2", getString(R.string.ui_color_boost)};
        if (spUpscalerMode != null) {
            ArrayAdapter<String> a = createSidebarSpinnerAdapter(upscalerLabels, new int[]{0, 0, 0, R.string.ui_color_boost});
            a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spUpscalerMode.setAdapter(a);
            spUpscalerMode.setSelection(fsrOn ? initialFilter - 2 : 0, false);
            spUpscalerMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    if (swEnableFSR != null && swEnableFSR.isChecked())
                        vkRenderer.setFilterMode(pos + 2);
                    saveSidebarGraphicsState();
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
        }

        String savedSharp = getGraphicsPreference("graphicsSharpness");
        float initSharp = 50f;
        try {
            float value = Float.parseFloat(savedSharp);
            if (Float.isFinite(value)) initSharp = Math.max(0f, Math.min(100f, value));
        } catch (NumberFormatException ignored) {}
        if (sbSharpness != null) {
            sbSharpness.setValue(initSharp);
            vkRenderer.setSharpness(initSharp / 100f);
            sbSharpness.setOnValueChangeListener((sb, v, isFinal) -> {
                vkRenderer.setSharpness(v / 100f);
                if (isFinal) saveSidebarGraphicsState();
            });
        }

        Runnable updateSharpnessVis = () -> {
            boolean upscalerChecked = swEnableFSR != null && swEnableFSR.isChecked();
            boolean dlsOn = spPostFXMode != null && spPostFXMode.getSelectedItemPosition() == 1;
            int vis = (upscalerChecked || dlsOn) ? View.VISIBLE : View.GONE;
            if (lblSharpnessHeader != null) lblSharpnessHeader.setVisibility(vis);
            if (sbSharpness        != null) sbSharpness.setVisibility(vis);
        };

        if (swEnableFSR != null) {
            swEnableFSR.setChecked(fsrOn);
            if (spUpscalerMode != null)
                spUpscalerMode.setVisibility(fsrOn ? View.VISIBLE : View.GONE);
            vkRenderer.setFilterMode(fsrOn
                    ? (spUpscalerMode != null ? spUpscalerMode.getSelectedItemPosition() + 2 : 2)
                    : baseFilterMode);
            swEnableFSR.setOnCheckedChangeListener((btn, checked) -> {
                if (spUpscalerMode != null)
                    spUpscalerMode.setVisibility(checked ? View.VISIBLE : View.GONE);
                vkRenderer.setFilterMode(checked
                    ? (spUpscalerMode != null ? spUpscalerMode.getSelectedItemPosition() + 2 : 2)
                    : baseFilterMode);
                updateSharpnessVis.run();
                saveSidebarGraphicsState();
            });
        }

        final String[] pfxLabels = {getString(R.string.none), "DLS", "CRT", "HDR", "Natural"};
        if (spPostFXMode != null) {
            ArrayAdapter<String> a = createSidebarSpinnerAdapter(pfxLabels, new int[]{R.string.none, 0, 0, 0, 0});
            a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spPostFXMode.setAdapter(a);

            String savedPFX = getGraphicsPreference("graphicsPostFXMode");
            int initPFX = safeParseInt(savedPFX);
            if (initPFX < 0 || initPFX >= pfxLabels.length) initPFX = 0;

            spPostFXMode.setSelection(initPFX, false);
            vkRenderer.setPostFXMode(initPFX);

            spPostFXMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    vkRenderer.setPostFXMode(pos);
                    updateSharpnessVis.run();
                    saveSidebarGraphicsState();
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
        }

        String savedPFXInit = getGraphicsPreference("graphicsPostFXMode");
        boolean dlsRestored = safeParseInt(savedPFXInit) == 1;
        int sharpVis = (fsrOn || dlsRestored) ? View.VISIBLE : View.GONE;
        if (lblSharpnessHeader != null) lblSharpnessHeader.setVisibility(sharpVis);
        if (sbSharpness        != null) sbSharpness.setVisibility(sharpVis);
        graphicsControlsReady = true;

    }

        private void setupSidebarInputControls() {
        if (inputControlsView == null || inputControlsManager == null) return;

        Spinner spInputControlsProfile = findViewById(R.id.SPInputControlsProfile);
        Switch swShowTouchscreenControls = findViewById(R.id.SWShowTouchscreenControls);
        Switch swEnableTimeout = findViewById(R.id.SWEnableTouchscreenTimeout);
        Switch swEnableHaptics = findViewById(R.id.SWEnableTouchscreenHaptics);
        View btInputControlsSettings = findViewById(R.id.BTInputControlsSettings);
        SeekBar sbControlsOpacity = findViewById(R.id.SBControlsOpacity);

        if (spInputControlsProfile == null)
            return;

        Runnable loadProfileSpinner = () -> {
            ArrayList<ControlsProfile> profiles = inputControlsManager.getProfiles(true);
            ArrayList<String> profileItems = new ArrayList<>();
            int selectedPosition = 0;
            profileItems.add("-- " + getString(R.string.disabled) + " --");
            for (int i = 0; i < profiles.size(); i++) {
                ControlsProfile profile = profiles.get(i);
                if (inputControlsView.getProfile() != null && profile.id == inputControlsView.getProfile().id)
                    selectedPosition = i + 1;
                profileItems.add(profile.getName());
            }

            int[] profileLabels = new int[profileItems.size()];
            profileLabels[0] = R.string.sidebar_disabled_profile;
            ArrayAdapter<String> adapter = createSidebarSpinnerAdapter(profileItems.toArray(new String[0]), profileLabels);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spInputControlsProfile.setAdapter(adapter);
            spInputControlsProfile.setSelection(selectedPosition, false);
        };
        loadProfileSpinner.run();

        if (swShowTouchscreenControls != null)
            swShowTouchscreenControls.setChecked(inputControlsView.isShowTouchscreenControls());
        if (swEnableTimeout != null)
            swEnableTimeout.setChecked(preferences.getBoolean("touchscreen_timeout_enabled", false));
        if (swEnableHaptics != null)
            swEnableHaptics.setChecked(preferences.getBoolean("touchscreen_haptics_enabled", false));

        if (sbControlsOpacity != null) {
            sbControlsOpacity.setValue(preferences.getFloat("overlay_opacity", InputControlsView.DEFAULT_OVERLAY_OPACITY) * 100f);
            sbControlsOpacity.setOnValueChangeListener((sb, v, isFinal) -> {
                float opacity = v / 100f;
                if (isFinal) preferences.edit().putFloat("overlay_opacity", opacity).apply();
                inputControlsView.setOverlayOpacity(opacity);
                inputControlsView.invalidate();
            });
        }

        Runnable applySidebarInputControls = () -> {
            if (swShowTouchscreenControls != null) {
                boolean showControls = swShowTouchscreenControls.isChecked();
                inputControlsView.setShowTouchscreenControls(showControls);
                preferences.edit().putBoolean("show_touchscreen_controls_enabled", showControls).apply();
            }

            boolean isTimeoutEnabled = swEnableTimeout != null && swEnableTimeout.isChecked();
            boolean isHapticsEnabled = swEnableHaptics != null && swEnableHaptics.isChecked();
            SharedPreferences.Editor editor = preferences.edit();
            editor.putBoolean("touchscreen_timeout_enabled", isTimeoutEnabled);
            editor.putBoolean("touchscreen_haptics_enabled", isHapticsEnabled);
            editor.putInt("selected_profile_index", spInputControlsProfile.getSelectedItemPosition() - 1);
            editor.apply();

            int position = spInputControlsProfile.getSelectedItemPosition();
            ArrayList<ControlsProfile> profiles = inputControlsManager.getProfiles();
            if (position > 0 && position - 1 < profiles.size()) {
                showInputControls(profiles.get(position - 1));
            } else {
                hideInputControls();
            }

            if (isTimeoutEnabled && inputControlsView.getVisibility() == View.VISIBLE) {
                startTouchscreenTimeout();
            } else if (touchpadView != null) {
                touchpadView.setOnTouchListener(null);
            }
        };

        spInputControlsProfile.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                applySidebarInputControls.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        if (swShowTouchscreenControls != null)
            swShowTouchscreenControls.setOnCheckedChangeListener((buttonView, isChecked) -> applySidebarInputControls.run());
        if (swEnableTimeout != null)
            swEnableTimeout.setOnCheckedChangeListener((buttonView, isChecked) -> applySidebarInputControls.run());
        if (swEnableHaptics != null)
            swEnableHaptics.setOnCheckedChangeListener((buttonView, isChecked) -> applySidebarInputControls.run());

        if (btInputControlsSettings != null) {
            btInputControlsSettings.setOnClickListener(v -> {
                int position = spInputControlsProfile.getSelectedItemPosition();
                Intent intent = new Intent(this, MainActivity.class);
                intent.putExtra("edit_input_controls", true);
                intent.putExtra("selected_profile_id",
                        position > 0 ? inputControlsManager.getProfiles().get(position - 1).id : 0);
                editInputControlsCallback = () -> {
                    hideInputControls();
                    inputControlsManager.loadProfiles(true);
                    loadProfileSpinner.run();
                    applySidebarInputControls.run();
                };
                controlsEditorActivityResultLauncher.launch(intent);
            });
        }
    }

    private void showInputControlsDialog() {
        final ContentDialog dialog = new ContentDialog(this, R.layout.input_controls_dialog);
        dialog.setTitle(R.string.input_controls);
        dialog.setIcon(R.drawable.icon_input_controls);

        final Spinner sProfile = dialog.findViewById(R.id.SProfile);

        dialog.getWindow().setBackgroundDrawableResource(
                isDarkMode ? R.drawable.content_dialog_background_dark : R.drawable.content_dialog_background);
        sProfile.setPopupBackgroundResource(
                isDarkMode ? R.drawable.content_dialog_background_dark : R.drawable.content_dialog_background);

        int textColor = ContextCompat.getColor(this, isDarkMode ? R.color.white : R.color.black);
        ViewGroup dialogViewGroup = (ViewGroup) dialog.getWindow().getDecorView().findViewById(android.R.id.content);
        setTextColorForDialog(dialogViewGroup, textColor);

        Runnable loadProfileSpinner = () -> {
            ArrayList<ControlsProfile> profiles = inputControlsManager.getProfiles(true);
            ArrayList<String> profileItems = new ArrayList<>();
            int selectedPosition = 0;
            profileItems.add("-- " + getString(R.string.disabled) + " --");
            for (int i = 0; i < profiles.size(); i++) {
                ControlsProfile profile = profiles.get(i);
                if (inputControlsView.getProfile() != null && profile.id == inputControlsView.getProfile().id)
                    selectedPosition = i + 1;
                profileItems.add(profile.getName());
            }

            sProfile.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, profileItems));
            sProfile.setSelection(selectedPosition);
        };
        loadProfileSpinner.run();

        final CheckBox cbShowTouchscreenControls = dialog.findViewById(R.id.CBShowTouchscreenControls);
        cbShowTouchscreenControls.setChecked(inputControlsView.isShowTouchscreenControls());

        final CheckBox cbEnableTimeout = dialog.findViewById(R.id.CBEnableTimeout);
        cbEnableTimeout.setChecked(preferences.getBoolean("touchscreen_timeout_enabled", false));

        final CheckBox cbEnableHaptics = dialog.findViewById(R.id.CBEnableHaptics);
        cbEnableHaptics.setChecked(preferences.getBoolean("touchscreen_haptics_enabled", false));

        final Runnable updateProfile = () -> {
            int position = sProfile.getSelectedItemPosition();
            if (position > 0) {
                showInputControls(inputControlsManager.getProfiles().get(position - 1));
            } else
                hideInputControls();
        };

        dialog.findViewById(R.id.BTSettings).setOnClickListener((v) -> {
            int position = sProfile.getSelectedItemPosition();
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("edit_input_controls", true);
            intent.putExtra("selected_profile_id",
                    position > 0 ? inputControlsManager.getProfiles().get(position - 1).id : 0);
            editInputControlsCallback = () -> {
                hideInputControls();
                inputControlsManager.loadProfiles(true);
                loadProfileSpinner.run();
                updateProfile.run();
            };
            controlsEditorActivityResultLauncher.launch(intent);
        });

        dialog.setOnConfirmCallback(() -> {
            inputControlsView.setShowTouchscreenControls(cbShowTouchscreenControls.isChecked());
            boolean isTimeoutEnabled = cbEnableTimeout.isChecked();
            boolean isHapticsEnabled = cbEnableHaptics.isChecked();
            SharedPreferences.Editor editor = preferences.edit();
            editor.putBoolean("touchscreen_timeout_enabled", isTimeoutEnabled);
            editor.putBoolean("touchscreen_haptics_enabled", isHapticsEnabled);
            editor.apply();

            if (isTimeoutEnabled) {
                startTouchscreenTimeout();
            } else {
                touchpadView.setOnTouchListener(null);
            }
            int position = sProfile.getSelectedItemPosition();
            if (position > 0) {
                showInputControls(inputControlsManager.getProfiles().get(position - 1));
            } else
                hideInputControls();
            updateProfile.run();
        });

        dialog.setOnCancelCallback(updateProfile::run);

        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
    }

    private void simulateConfirmInputControlsDialog() {

        boolean isShowTouchscreenControls = preferences.getBoolean("show_touchscreen_controls_enabled", false);

        inputControlsView.setShowTouchscreenControls(isShowTouchscreenControls);

        boolean isTimeoutEnabled = preferences.getBoolean("touchscreen_timeout_enabled", false);
        boolean isHapticsEnabled = preferences.getBoolean("touchscreen_haptics_enabled", false);

        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("touchscreen_timeout_enabled", isTimeoutEnabled);
        editor.putBoolean("touchscreen_haptics_enabled", isHapticsEnabled);
        editor.apply();

        int selectedProfileIndex = preferences.getInt("selected_profile_index", -1);

        if (selectedProfileIndex >= 0 && selectedProfileIndex < inputControlsManager.getProfiles().size()) {

            ControlsProfile profile = inputControlsManager.getProfiles().get(selectedProfileIndex);
            showInputControls(profile);
        } else {

            hideInputControls();
        }

        if (isTimeoutEnabled && inputControlsView.getVisibility() == View.VISIBLE) {
            startTouchscreenTimeout();
        } else {
            touchpadView.setOnTouchListener(null);
        }

        Log.d("XServerDisplayActivity", "Input controls simulated confirmation executed.");
    }

    private void startTouchscreenTimeout() {
        if (timeoutHandler != null && hideControlsRunnable != null) {
            timeoutHandler.removeCallbacks(hideControlsRunnable);
        }

        if (DISABLE_TOUCHSCREEN_AUTO_HIDE) {
            Log.d("XServerDisplayActivity", "Touchscreen auto-hide disabled; controls remain visible.");
            if (touchpadView != null) {
                touchpadView.setOnTouchListener(null);
            }
            if (inputControlsView != null && inputControlsView.getProfile() != null) {
                inputControlsView.setVisibility(View.VISIBLE);
            }
            return;
        }

        boolean isTimeoutEnabled = preferences.getBoolean("touchscreen_timeout_enabled", false);

        if (isTimeoutEnabled) {
            if (inputControlsView != null && inputControlsView.getProfile() != null) {
                inputControlsView.setVisibility(View.VISIBLE);
            }
            Log.d("XServerDisplayActivity", "Timeout is enabled, setting up timeout logic.");

            touchpadView.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    if (inputControlsView != null && inputControlsView.getProfile() != null) {
                        inputControlsView.setVisibility(View.VISIBLE);
                    }

                    timeoutHandler.removeCallbacks(hideControlsRunnable);
                    timeoutHandler.postDelayed(hideControlsRunnable, 5000);
                }

                return false;
            });

            timeoutHandler.postDelayed(hideControlsRunnable, 5000);
        } else {
            Log.d("XServerDisplayActivity", "Timeout is disabled, controls will stay visible.");

            if (inputControlsView != null && inputControlsView.getProfile() != null) {
                inputControlsView.setVisibility(View.VISIBLE);
            }
            timeoutHandler.removeCallbacks(hideControlsRunnable);
            touchpadView.setOnTouchListener(null);
        }
    }

    private void showInputControls(ControlsProfile profile) {
        if (timeoutHandler != null && hideControlsRunnable != null) {
            timeoutHandler.removeCallbacks(hideControlsRunnable);
        }

        inputControlsView.setProfile(profile);
        inputControlsView.setVisibility(View.VISIBLE);
        inputControlsView.requestFocus();

        touchpadView.setSensitivity(profile.getCursorSpeed() * globalCursorSpeed);
        touchpadView.setPointerButtonRightEnabled(false);

        inputControlsView.invalidate();
        winHandler.sendGamepadState();
    }

    private void hideInputControls() {
        if (timeoutHandler != null && hideControlsRunnable != null) {
            timeoutHandler.removeCallbacks(hideControlsRunnable);
        }

        inputControlsView.setShowTouchscreenControls(true);
        inputControlsView.setVisibility(View.GONE);
        inputControlsView.setProfile(null);

        touchpadView.setSensitivity(globalCursorSpeed);
        touchpadView.setPointerButtonLeftEnabled(true);
        touchpadView.setPointerButtonRightEnabled(true);

        inputControlsView.invalidate();
        winHandler.sendGamepadState();
    }

    public String getHudGraphicsFallback() {
        String backend = getActiveRendererName();
        if ("DisplayX".equals(backend) || "DisplayX+".equals(backend)) return backend;
        return "freedreno".equalsIgnoreCase(graphicsDriver) ? "freedreno" : backend;
    }

    private String openGlLibraryPath;

    private String getSelectedOpenGLDriver() {
        return "freedreno".equalsIgnoreCase(graphicsDriver) ? "freedreno" : "zink";
    }

    private void extractOpenGLDriver(File rootDir) {
        String selectedDriver = getSelectedOpenGLDriver();
        String version = shortcut != null ? shortcut.getExtra("freedrenoVersion", container.getExtra("freedrenoVersion", "Bundled"))
                : container.getExtra("freedrenoVersion", "Bundled");
        try {
            File directory = new com.zhao.pocketdeck.contents.OpenGLDriverManager(this).resolve(selectedDriver, version);
            openGlLibraryPath = directory.getAbsolutePath() + ":" + imageFs.getLibDir() + ":/system/lib64";
            envVars.put("LD_LIBRARY_PATH", openGlLibraryPath);
        } catch (Exception error) {
            throw new IllegalStateException("Cannot load selected OpenGL driver: " + error.getMessage(), error);
        }
    }

    private void applyOpenGLDriverEnvVars() {
        boolean freedreno = "freedreno".equals(getSelectedOpenGLDriver());

        envVars.remove("GALLIUM_DRIVER");
        if (openGlLibraryPath != null) envVars.put("LD_LIBRARY_PATH", openGlLibraryPath);
        envVars.put("MESA_LOADER_DRIVER_OVERRIDE", freedreno ? "kgsl" : "zink");

        if (freedreno) {
            envVars.remove("ZINK_DESCRIPTORS");
            envVars.remove("ZINK_DEBUG");
            envVars.remove("ZINK_INLINE_UNIFORMS");
            if (!envVars.has("FD_MESA_DEBUG")) envVars.put("FD_MESA_DEBUG", "hiprio,sysmem");
            if (!envVars.has("vblank_mode")) envVars.put("vblank_mode", "0");
        } else {
            if (!envVars.has("ZINK_DESCRIPTORS")) envVars.put("ZINK_DESCRIPTORS", "lazy");
            if (!envVars.has("ZINK_DEBUG")) envVars.put("ZINK_DEBUG", "compact");
        }
    }

    private void extractGraphicsDriverFiles() {
        String adrenoToolsDriverId = graphicsDriverConfig.get("version");

        Log.d("GraphicsDriverExtraction", "Adrenotools DriverID: " + adrenoToolsDriverId);

        File rootDir = imageFs.getRootDir();

        if (dxwrapper.contains("dxvk")) {
            DXVKConfigDialog.setEnvVars(this, dxwrapperConfig, envVars);
            String version = dxwrapperConfig.get("version");
            if (version.equals("1.11.1-sarek")) {
                Log.d("GraphicsDriverExtraction", "Disabling Wrapper PATCH_OPCONSTCOMP SPIR-V pass");
                envVars.put("WRAPPER_NO_PATCH_OPCONSTCOMP", "1");
            }
        } else {
            WineD3DConfigDialog.setEnvVars(this, dxwrapperConfig, envVars);
        }

        boolean useDRI3 = preferences.getBoolean("use_dri3", true);
        if (!useDRI3) {
            envVars.put("MESA_VK_WSI_DEBUG", "sw");
        }

        envVars.put("VK_ICD_FILENAMES", imageFs.getShareDir() + "/vulkan/icd.d/wrapper_icd.aarch64.json");

        // Refresh existing containers that may have received the CI-repacked
        // Gamescope wrapper instead of the repository's common wrapper asset.
        File graphicsRuntimeMarker = new File(rootDir,
                "usr/lib/.winlator-graphics-runtime-c7474f7e-25b50a11-v6-displayx-09585d59");
        if (firstTimeBoot || !graphicsRuntimeMarker.isFile()) {
            Log.d("XServerDisplayActivity", "Installing paired Pipetto wrapper and common graphics runtime");
            TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "graphics_driver/wrapper" + ".tzst",
                    rootDir);
            TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "layers" + ".tzst", rootDir);
            TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "graphics_driver/extra_libs" + ".tzst",
                    rootDir);
            FileUtils.writeString(graphicsRuntimeMarker,
                    "wrapper=c7474f7e;extra_libs=25b50a11;layers=9d57736d;opengl=split-v1;displayx=09585d59a463d2cea86837a95551fd02ee3c6e3ed3c64d9f7cae1d7bee57c75a");
        }

        extractOpenGLDriver(rootDir);

        AdrenotoolsManager drivers = new AdrenotoolsManager(this);
        String actualVersion = "";
        if (!drivers.ensureDriverLibrary(adrenoToolsDriverId).isEmpty()) {
            actualVersion = GPUInformation.getVulkanVersion(adrenoToolsDriverId, this);
            if (!actualVersion.isEmpty() && !"Unknown".equals(actualVersion)) {
                drivers.setDriverById(envVars, imageFs, adrenoToolsDriverId);
            }
        }
        if (actualVersion.isEmpty() || "Unknown".equals(actualVersion)) {
            if (!"System".equalsIgnoreCase(adrenoToolsDriverId)) {
                Log.w("GraphicsDriverExtraction", "Using system Vulkan because driver is unavailable: " + adrenoToolsDriverId);
            }
            actualVersion = GPUInformation.getVulkanVersion("System", this);
        }
        String vulkanVersion = graphicsDriverConfig.get("vulkanVersion");
        String[] versionParts = actualVersion.split("\\.", -1);
        envVars.put("WRAPPER_VK_VERSION", vulkanVersion + "." + (versionParts.length == 3 ? versionParts[2] : "0"));

        String blacklistedExtensions = graphicsDriverConfig.get("blacklistedExtensions");
        envVars.put("WRAPPER_EXTENSION_BLACKLIST", blacklistedExtensions);

        String gpuName = graphicsDriverConfig.get("gpuName");
        String dxvkVersion = dxwrapperConfig.get("version");
        if (!gpuName.equals("Device") && !dxvkVersion.equals("1.11.1-sarek")) {
            envVars.put("WRAPPER_DEVICE_NAME", gpuName);
            envVars.put("WRAPPER_DEVICE_ID", WineD3DConfigDialog.getDeviceIdFromGPUName(this, gpuName));
            envVars.put("WRAPPER_VENDOR_ID", WineD3DConfigDialog.getVendorIdFromGPUName(this, gpuName));
        }

        String maxDeviceMemory = graphicsDriverConfig.get("maxDeviceMemory");
        if (maxDeviceMemory != null && !maxDeviceMemory.isEmpty()) {
            try {
                if (Integer.parseInt(maxDeviceMemory) > 0)
                    envVars.put("WRAPPER_VMEM_MAX_SIZE", maxDeviceMemory);
            } catch (NumberFormatException ignored) {}
        }

        String presentMode = graphicsDriverConfig.get("presentMode");
        immediatePresentRequested = presentMode != null && presentMode.contains("immediate");
        if (immediatePresentRequested) {
            envVars.put("WRAPPER_MAX_IMAGE_COUNT", "1");
        }
        envVars.put("MESA_VK_WSI_PRESENT_MODE", presentMode);

        String resourceType = graphicsDriverConfig.get("resourceType");
        envVars.put("WRAPPER_RESOURCE_TYPE", resourceType);

        String syncFrame = graphicsDriverConfig.get("syncFrame");
        if ("1".equals(syncFrame)) {
            if (envVars.has("MESA_VK_WSI_DEBUG")) {
                String existing = envVars.get("MESA_VK_WSI_DEBUG");
                if (!existing.contains("forcesync"))
                    envVars.put("MESA_VK_WSI_DEBUG", existing.isEmpty() ? "forcesync" : existing + ",forcesync");
            } else {
                envVars.put("MESA_VK_WSI_DEBUG", "forcesync");
            }
        }

        String disablePresentWait = graphicsDriverConfig.get("disablePresentWait");
        envVars.put("WRAPPER_DISABLE_PRESENT_WAIT", disablePresentWait);

        String bcnEmulation = graphicsDriverConfig.get("bcnEmulation");
        String bcnEmulationType = graphicsDriverConfig.get("bcnEmulationType");

        switch (bcnEmulation) {
            case "auto" -> {
                if (bcnEmulationType.equals("compute") && GPUInformation.getVendorID(null, null) != 0x5143) {
                    envVars.put("ENABLE_BCN_COMPUTE", "1");
                    envVars.put("BCN_COMPUTE_AUTO", "1");
                }
                envVars.put("WRAPPER_EMULATE_BCN", "3");
            }
            case "full" -> {
                if (bcnEmulationType.equals("compute") && GPUInformation.getVendorID(null, null) != 0x5143) {
                    envVars.put("ENABLE_BCN_COMPUTE", "1");
                    envVars.put("BCN_COMPUTE_AUTO", "0");
                }
                envVars.put("WRAPPER_EMULATE_BCN", "2");
            }
            case "none" -> envVars.put("WRAPPER_EMULATE_BCN", "0");
            default -> envVars.put("WRAPPER_EMULATE_BCN", "1");
        }

        String bcnEmulationCache = graphicsDriverConfig.get("bcnEmulationCache");
        envVars.put("WRAPPER_USE_BCN_CACHE", bcnEmulationCache);

        if (xServer.getSurfaceFormat() == Drawable.HAL_PIXEL_FORMAT_RGBA_8888) {
            envVars.put("WRAPPER_SURFACE_FORMAT", "rgba8");
        }

        if (!vkbasaltConfig.isEmpty()) {
            envVars.put("ENABLE_VKBASALT", "1");
            envVars.put("VKBASALT_CONFIG", vkbasaltConfig);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (isPaused && (drawerLayout == null || !drawerLayout.isDrawerOpen(GravityCompat.START))
                && !com.zhao.pocketdeck.ui.ThemedAlertHost.isShowing()
                && (debugDialog == null || !debugDialog.isShowing())) return true;
        return super.dispatchTouchEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (controllerTestActive && controllerTestMotion(event)) return true;
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START))
            return super.dispatchGenericMotionEvent(event);

        if (inputControlsView != null && inputControlsView.getVisibility() == View.VISIBLE
                && inputControlsView.onGenericMotionEvent(event))
            return true;

        if (winHandler != null && winHandler.onGenericMotionEvent(event))
            return true;

        if (touchpadView != null && touchpadView.onExternalMouseEvent(event))
            return true;

        return super.dispatchGenericMotionEvent(event);
    }

    private static final int RECAPTURE_DELAY_MS = 10000;

    static boolean isSidebarKey(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_BUTTON_MODE) return true;
        if (code == KeyEvent.KEYCODE_HOME) return ExternalController.isControllerKeyEvent(event);
        return code == KeyEvent.KEYCODE_BACK && (event.getFlags() & KeyEvent.FLAG_FALLBACK) == 0
                && ExternalController.isControllerKeyEvent(event);
    }

    // Android batches joystick motion and hands it over once per display frame. Games want each stick
    // sample as soon as it arrives, so ask for unbatched delivery (Android 11+): up to a frame less
    // latency on analog input. Buttons are key events and were never batched.
    private void requestUnbufferedControllerInput() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        try {
            View decor = getWindow().getDecorView();
            decor.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_JOYSTICK);
            decor.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_POINTER);
            if (xServerView != null) {
                xServerView.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_JOYSTICK);
                xServerView.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_POINTER);
            }
        } catch (Throwable t) {
            Log.w("XServerDisplayActivity", "Unbuffered controller dispatch unavailable", t);
        }
    }

    // ---- Menu button + controller test (ported from Bannerlator) ----

    static final String PREF_MENU_BUTTON = "controller_menu_button_keycode";
    private static final int[] MENU_BUTTON_KEYCODES = {0, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR};
    private boolean menuButtonHeld = false;

    private int menuButtonKeyCode() {
        return preferences != null ? preferences.getInt(PREF_MENU_BUTTON, 0) : 0;
    }

    /** An extra controller button chosen by the user also toggles the in-game menu (Guide/Home/Back
     *  always do). The button is then not passed to the game. */
    private boolean menuButtonEvent(KeyEvent event) {
        int kc = event.getKeyCode();
        int menu = menuButtonKeyCode();
        if (menu <= 0 || kc != menu || !ExternalController.isControllerKeyEvent(event)) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() > 0) return menuButtonHeld;
            menuButtonHeld = true;
            onBackPressed();
            return true;
        }
        if (event.getAction() == KeyEvent.ACTION_UP && menuButtonHeld) {
            menuButtonHeld = false;
            return true;
        }
        return false;
    }

    private volatile boolean controllerTestActive = false;
    private TextView controllerTestText;
    private final java.util.Map<Integer, ExternalController> controllerTestPads = new java.util.HashMap<>();
    private static final String[] TEST_BUTTON_NAMES = {"A", "B", "X", "Y", "LB", "RB", "Back", "Start", "LS", "RS", "LT", "RT"};

    /** Live view of what each controller sends. While it is open, controller input goes only here,
     *  never to the game. */
    private void showControllerTestDialog() {
        if (winHandler != null) winHandler.releaseAllControllerInputs();
        controllerTestPads.clear();
        controllerTestText = new TextView(this);
        controllerTestText.setTypeface(android.graphics.Typeface.MONOSPACE);
        controllerTestText.setTextColor(0xFFFFFFFF);
        controllerTestText.setPadding(uiDp(20), uiDp(12), uiDp(20), uiDp(12));
        controllerTestText.setText(R.string.controller_test_hint);
        controllerTestActive = true;
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.controller_test)
                .setView(controllerTestText)
                .setPositiveButton(R.string.ok, null)
                .create();
        dialog.setOnDismissListener(d -> {
            controllerTestActive = false;
            controllerTestText = null;
            controllerTestPads.clear();
            if (winHandler != null) winHandler.releaseAllControllerInputs();
        });
        // The dialog window gets the pad's key events first; route them to the test view.
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (!ExternalController.isControllerKeyEvent(event)) return false;
            if (keyCode == KeyEvent.KEYCODE_BACK) return false; // Back closes the test
            controllerTestKey(event);
            return true;
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().getDecorView().setOnGenericMotionListener((v, event) -> controllerTestMotion(event));
        }
    }

    private ExternalController controllerTestPad(int deviceId) {
        ExternalController pad = controllerTestPads.get(deviceId);
        if (pad == null) {
            pad = ExternalController.getController(deviceId);
            if (pad != null) controllerTestPads.put(deviceId, pad);
        }
        return pad;
    }

    private boolean controllerTestKey(KeyEvent event) {
        ExternalController pad = controllerTestPad(event.getDeviceId());
        if (pad == null) return false;
        if (event.getRepeatCount() == 0) pad.updateStateFromKeyEvent(event);
        renderControllerTest(pad);
        return true;
    }

    private boolean controllerTestMotion(MotionEvent event) {
        if (!ExternalController.isJoystickDevice(event)) return false;
        ExternalController pad = controllerTestPad(event.getDeviceId());
        if (pad == null) return false;
        pad.updateStateFromMotionEvent(event);
        renderControllerTest(pad);
        return true;
    }

    private void renderControllerTest(ExternalController pad) {
        TextView tv = controllerTestText;
        if (tv == null) return;
        GamepadState st = pad.state;
        StringBuilder pressed = new StringBuilder();
        for (int i = 0; i < TEST_BUTTON_NAMES.length; i++)
            if (st.isPressed(i)) pressed.append(TEST_BUTTON_NAMES[i]).append(' ');
        String[] dirs = {"Up", "Right", "Down", "Left"};
        for (int i = 0; i < 4; i++) if (st.dpad[i]) pressed.append("D-").append(dirs[i]).append(' ');
        java.util.Locale l = java.util.Locale.US;
        StringBuilder sb = new StringBuilder();
        sb.append(pad.getName()).append('\n');
        int slot = -1;
        if (winHandler != null) {
            for (WinHandler.PlayerSlotInfo info : winHandler.getPlayerSlotAssignments())
                if (pad.getId() != null && pad.getId().equals(info.descriptor)) { slot = info.currentSlot; break; }
        }
        sb.append(slot >= 0 ? getString(R.string.players_now_player, slot + 1) : getString(R.string.players_now_none)).append("\n\n");
        sb.append(String.format(l, "Left stick   X %+.2f  Y %+.2f%n", st.thumbLX, st.thumbLY));
        sb.append(String.format(l, "Right stick  X %+.2f  Y %+.2f%n", st.thumbRX, st.thumbRY));
        sb.append(String.format(l, "Triggers     L %.2f   R %.2f%n%n", st.triggerL, st.triggerR));
        sb.append(pressed.length() > 0 ? pressed.toString().trim() : "\u2014");
        tv.setText(sb.toString());
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (controllerTestActive && ExternalController.isControllerKeyEvent(event) && controllerTestKey(event))
            return true;
        if (menuButtonEvent(event)) return true;
        if (isSidebarKey(event)) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
                onBackPressed();
            return true;
        }

        if (inputControlsView != null && inputControlsView.onKeyEvent(event)) return true;
        if (winHandler != null && winHandler.onKeyEvent(event)) return true;
        if (xServer != null && xServer.keyboard.onKeyEvent(event)) return true;
        return !ExternalController.isControllerKeyEvent(event) && super.dispatchKeyEvent(event);
    }

    public InputControlsView getInputControlsView() {
        return inputControlsView;
    }

    private static final String TAG = "DXWrapperExtraction";

    private void extractDXWrapperFiles(String dxwrapper) {
        final String[] dlls = { "d3d10.dll", "d3d10_1.dll", "d3d10core.dll", "d3d11.dll", "d3d12.dll", "d3d12core.dll",
                "d3d8.dll", "d3d9.dll", "dxgi.dll", "ddraw.dll", "d3dimm.dll" };

        File rootDir = imageFs.getRootDir();
        File windowsDir = new File(rootDir, ImageFs.WINEPREFIX + "/drive_c/windows");

        if (dxwrapper.contains("dxvk")) {
            Log.d(TAG, "Extracting DXVK wrapper files, version: " + dxwrapper);

            String dxvkWrapper = dxwrapper.split(";")[0];
            String vkd3dWrapper = dxwrapper.split(";")[1];
            String ddrawrapper = dxwrapper.split(";")[2];

            ContentProfile dxvkProfile = contentsManager.getProfileByEntryName(dxvkWrapper);
            if (dxvkProfile != null) {
                Log.d(TAG, "Applying user-defined DXVK content profile: " + dxvkWrapper);
                contentsManager.applyContent(dxvkProfile);
            } else {
                Log.d(TAG, "Extracting fallback DXVK .tzst archive: " + dxvkWrapper);
                TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "dxwrapper/" + dxvkWrapper + ".tzst",
                        windowsDir, onExtractFileListener);

                if (compareVersion(dxvkWrapper, "2.4") < 0) {
                    Log.d(TAG, "Extracting d8vk as part of DXVK version " + dxvkWrapper);
                    TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this,
                            "dxwrapper/d8vk-" + DefaultVersion.D8VK + ".tzst", windowsDir, onExtractFileListener);
                }
            }

            if (vkd3dWrapper.contains("None")) {
                Log.d(TAG, "No VKD3D has been selected, restoring original d3d12");
                restoreOriginalDllFiles(new String[] { "d3d12.dll", "d3d12core.dll" });
            } else {
                ContentProfile vkd3dProfile = contentsManager.getProfileByEntryName(vkd3dWrapper);
                if (vkd3dProfile != null) {
                    Log.d(TAG, "Applying user-defined VKD3D content profile: " + vkd3dWrapper);
                    contentsManager.applyContent(vkd3dProfile);
                } else {
                    Log.d(TAG, "Extracting fallback VKD3D .tzst archive: " + vkd3dWrapper);
                    TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this,
                            "dxwrapper/" + vkd3dWrapper + ".tzst", windowsDir, onExtractFileListener);
                }
            }

            Log.d(TAG, "Extracting nglide wrapper");
            TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "ddrawrapper/nglide.tzst", windowsDir,
                    onExtractFileListener);

            if ("none".equalsIgnoreCase(ddrawrapper)) {
                Log.d(TAG, "No DDRaw wrapper has been selected, restoring original ddraw files");
                restoreOriginalDllFiles(new String[] { "ddraw.dll", "d3dimm.dll" });
            } else {
                if (ddrawrapper.equals("cnc-ddraw"))
                    envVars.put("CNC_DDRAW_CONFIG_FILE", "C:\\windows\\syswow64\\ddraw.ini");

                Log.d(TAG, "Extracting ddrawrapper " + ddrawrapper);
                TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "ddrawrapper/" + ddrawrapper + ".tzst",
                        windowsDir, onExtractFileListener);
            }

            Log.d(TAG, "Finished extraction of DXVK wrapper files, version: " + dxwrapper);
        } else if (dxwrapper.contains("wined3d")) {
            Log.d(TAG, "Restoring original DLL files for wined3d.");
            restoreOriginalDllFiles(dlls);
        }
    }

    private static int compareVersion(String varA, String varB) {
        int[] a = parseSemverLoose(varA);
        int[] b = parseSemverLoose(varB);

        if (a[0] != b[0])
            return a[0] - b[0];
        if (a[1] != b[1])
            return a[1] - b[1];
        return a[2] - b[2];
    }

    private static final Pattern SEMVER_LOOSE = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    private static int[] parseSemverLoose(String s) {
        if (s == null)
            return new int[] { 0, 0, 0 };

        Matcher m = SEMVER_LOOSE.matcher(s);

        String g1 = null, g2 = null, g3 = null;
        while (m.find()) {
            g1 = m.group(1);
            g2 = m.group(2);
            g3 = m.group(3);
        }

        if (g1 == null || g2 == null) {
            return new int[] { 0, 0, 0 };
        }

        int major = safeParseInt(g1);
        int minor = safeParseInt(g2);
        int patch = safeParseInt(g3);
        return new int[] { major, minor, patch };
    }

    private static int safeParseInt(String s) {
        if (s == null || s.isEmpty())
            return 0;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void extractWinComponentFiles() {
        Log.d("XServerDisplayActivity", "Extracting WinComponents");
        File rootDir = imageFs.getRootDir();
        File windowsDir = new File(rootDir, ImageFs.WINEPREFIX + "/drive_c/windows");
        File systemRegFile = new File(rootDir, ImageFs.WINEPREFIX + "/system.reg");

        try {
            JSONObject wincomponentsJSONObject = new JSONObject(
                    FileUtils.readString(this, "wincomponents/wincomponents.json"));
            ArrayList<String> dlls = new ArrayList<>();
            String wincomponents = shortcut != null ? shortcut.getExtra("wincomponents", container.getWinComponents())
                    : container.getWinComponents();

            Iterator<String[]> oldWinComponentsIter = new KeyValueSet(
                    container.getExtra("wincomponents", Container.FALLBACK_WINCOMPONENTS)).iterator();

            for (String[] wincomponent : new KeyValueSet(wincomponents)) {
                if (wincomponent[1].equals(oldWinComponentsIter.next()[1]) && !firstTimeBoot)
                    continue;
                String identifier = wincomponent[0];
                boolean useNative = wincomponent[1].equals("1");

                if (firstTimeBoot && com.zhao.pocketdeck.components.ComponentUndo.keepsLegacyComponent(
                        container.getRootDir(), wincomponentsJSONObject.getJSONArray(identifier))) continue;

                if (useNative) {
                    TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this,
                            "wincomponents/" + identifier + ".tzst", windowsDir, onExtractFileListener);
                } else {
                    JSONArray dlnames = wincomponentsJSONObject.getJSONArray(identifier);
                    for (int i = 0; i < dlnames.length(); i++) {
                        String dlname = dlnames.getString(i);
                        dlls.add(!dlname.endsWith(".exe") ? dlname + ".dll" : dlname);
                    }
                }
                Log.d("XServerDisplayActivity",
                        "Setting wincomponent " + identifier + " to " + String.valueOf(useNative));
                WineUtils.overrideWinComponentDlls(this, container, identifier, useNative);
                WineUtils.setWinComponentRegistryKeys(systemRegFile, identifier, useNative, this);
            }

            if (!dlls.isEmpty())
                restoreOriginalDllFiles(dlls.toArray(new String[0]));
        } catch (JSONException e) {
        }
    }

    private void restoreOriginalDllFiles(final String... dlls) {
        File rootDir = imageFs.getRootDir();
        File windowsDir = new File(rootDir, ImageFs.WINEPREFIX + "/drive_c/windows");
        File system32dlls = null;
        File syswow64dlls = null;

        if (wineInfo.isArm64EC())
            system32dlls = new File(imageFs.getWinePath() + "/lib/wine/aarch64-windows");
        else
            system32dlls = new File(imageFs.getWinePath() + "/lib/wine/x86_64-windows");

        syswow64dlls = new File(imageFs.getWinePath() + "/lib/wine/i386-windows");

        for (String dll : dlls) {
            File srcFile = new File(system32dlls, dll);
            File dstFile = new File(windowsDir, "system32/" + dll);
            FileUtils.copy(srcFile, dstFile);
            srcFile = new File(syswow64dlls, dll);
            dstFile = new File(windowsDir, "syswow64/" + dll);
            FileUtils.copy(srcFile, dstFile);
        }
    }

    private String getWineStartCommand() {

        EnvVars envVars = getOverrideEnvVars();

        String args = "";

        if (shortcut != null) {
            String execArgs = com.zhao.pocketdeck.steam.SteamLaunch.launcherArguments(shortcut);
            execArgs = !execArgs.isEmpty() ? " " + execArgs : "";

            if (shortcut.path.endsWith(".lnk")) {
                args += "\"" + shortcut.path + "\"" + execArgs;
            } else {
                String fullPath = shortcut.path.replace("\"", "");
                String exeDir;
                String filename;

                if (fullPath.contains("\\")) {
                    int lastSlash = fullPath.lastIndexOf("\\");
                    if (lastSlash != -1) {
                        exeDir = fullPath.substring(0, lastSlash);
                        filename = fullPath.substring(lastSlash + 1);
                    } else {
                        exeDir = "D:\\";
                        filename = fullPath;
                    }
                } else {
                    exeDir = FileUtils.getDirname(fullPath);
                    filename = FileUtils.getName(fullPath);
                }

                int dotIndex = filename.lastIndexOf(".");
                int spaceIndex = (dotIndex != -1) ? filename.indexOf(" ", dotIndex) : -1;

                if (spaceIndex != -1) {
                    execArgs = filename.substring(spaceIndex + 1) + execArgs;
                    filename = filename.substring(0, spaceIndex);
                }

                args += "/dir " + StringUtils.escapeDOSPath(exeDir) + " \"" + filename + "\"" + execArgs;
            }
        } else {

            if (envVars.has("EXTRA_EXEC_ARGS")) {
                args += " " + envVars.get("EXTRA_EXEC_ARGS");
                envVars.remove("EXTRA_EXEC_ARGS");
            } else {
                args += "\"wfm.exe\"";
            }
        }

        String command = "winhandler.exe " + args;

        return command;
    }

    private String getExecutable() {
        String filename = "wfm.exe";
        if (shortcut != null && shortcut.path != null) {
            String cleanPath = shortcut.path.replace("\"", "");
            int lastSlash = cleanPath.lastIndexOf('/');
            int lastBackslash = cleanPath.lastIndexOf('\\');
            int lastSeparator = Math.max(lastSlash, lastBackslash);
            if (lastSeparator != -1) {
                filename = cleanPath.substring(lastSeparator + 1);
            } else {
                filename = cleanPath;
            }
        }
        return filename;
    }

    public XServer getXServer() {
        return xServer;
    }

    public WinHandler getWinHandler() {
        return winHandler;
    }

    public XServerRendererView getXServerView() {
        return xServerView;
    }

    public Container getContainer() {
        return container;
    }

    public Shortcut getShortcut() {
        return shortcut;
    }

    public void setDXWrapper(String dxwrapper) {
        this.dxwrapper = dxwrapper;
    }

    public EnvVars getOverrideEnvVars() {
        if (overrideEnvVars == null) {
            overrideEnvVars = new EnvVars();
        }
        return overrideEnvVars;
    }

    private void changeWineAudioDriver() {
        if (!audioDriver.equals(container.getExtra("audioDriver"))) {
            File rootDir = imageFs.getRootDir();
            File userRegFile = new File(rootDir, ImageFs.WINEPREFIX + "/user.reg");
            try (WineRegistryEditor registryEditor = new WineRegistryEditor(userRegFile)) {
                if (audioDriver.equals("alsa-oboe")) {
                    registryEditor.setStringValue("Software\\Wine\\Drivers", "Audio", "alsa");
                } else if (audioDriver.equals("pulse-audio-gn")) {
                    registryEditor.setStringValue("Software\\Wine\\Drivers", "Audio", "pulse");
                }
            }
            container.putExtra("audioDriver", audioDriver);
            container.saveData();
        }
    }


    private void applyGameRefreshRateUnlock() {
        final String x11DriverKey = "Software\\Wine\\X11 Driver";
        final boolean xrandrCapable = isSelectedWineXrandrCapable();
        File userRegFile = new File(imageFs.getRootDir(), ImageFs.WINEPREFIX + "/user.reg");

        try (WineRegistryEditor registryEditor = new WineRegistryEditor(userRegFile)) {
            if (xrandrCapable) {
                registryEditor.setStringValue(x11DriverKey, "EmulateModelist", "Y");
                registryEditor.setStringValue(x11DriverKey, "EmulateModeset", "Y");
            } else {
                registryEditor.removeValue(x11DriverKey, "EmulateModelist");
                registryEditor.removeValue(x11DriverKey, "EmulateModeset");
            }
            // Keep Wine GDI on its existing core drawing path.
            if (isNativeX11Enabled())
                registryEditor.setStringValue(x11DriverKey, "ClientSideWithRender", "N");
        }

        Log.d("XServerDisplayActivity", "RandR Wine mode emulation: "
                + (xrandrCapable ? "disabled" : "unchanged (layer has no XRandR)"));
    }

    private boolean isSelectedWineXrandrCapable() {
        if (wineInfo == null || wineInfo.path == null || wineInfo.path.isEmpty()) return false;

        String cacheKey = wineInfo.identifier() + "@" + wineInfo.path;
        synchronized (WINE_XRANDR_SUPPORT_CACHE) {
            Boolean cached = WINE_XRANDR_SUPPORT_CACHE.get(cacheKey);
            if (cached != null) return cached;
        }

        File winex11 = new File(wineInfo.path, "lib/wine/aarch64-unix/winex11.so");
        if (!winex11.isFile()) {
            winex11 = new File(wineInfo.path, "lib/wine/x86_64-unix/winex11.so");
        }

        boolean capable = winex11.isFile()
                && fileContainsAny(winex11, "libXrandr.so", "RRQueryVersion")
                && !fileContainsAny(winex11, "XRandR support not compiled in.");

        synchronized (WINE_XRANDR_SUPPORT_CACHE) {
            WINE_XRANDR_SUPPORT_CACHE.put(cacheKey, capable);
        }
        return capable;
    }

    private static boolean fileContainsAny(File file, String... markers) {
        byte[][] needles = new byte[markers.length][];
        int maxNeedle = 0;
        for (int i = 0; i < markers.length; i++) {
            needles[i] = markers[i].getBytes(StandardCharsets.US_ASCII);
            maxNeedle = Math.max(maxNeedle, needles[i].length);
        }

        final int chunkSize = 64 * 1024;
        byte[] buffer = new byte[chunkSize + maxNeedle];
        try (FileInputStream input = new FileInputStream(file)) {
            int carry = 0;
            int read;
            while ((read = input.read(buffer, carry, chunkSize)) != -1) {
                int length = carry + read;
                for (byte[] needle : needles) {
                    if (indexOfBytes(buffer, length, needle) >= 0) return true;
                }

                carry = Math.min(length, maxNeedle - 1);
                System.arraycopy(buffer, length - carry, buffer, 0, carry);
            }
        } catch (IOException e) {
            return false;
        }
        return false;
    }

    private static int indexOfBytes(byte[] haystack, int haystackLength, byte[] needle) {
        if (needle.length == 0 || needle.length > haystackLength) return -1;

        outer:
        for (int i = 0; i <= haystackLength - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) continue outer;
            }
            return i;
        }
        return -1;
    }

    private void applyGeneralPatches(Container container) {
        File rootDir = imageFs.getRootDir();
        TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "container_pattern_common.tzst", rootDir);
        WineUtils.applySystemTweaks(this, wineInfo);
        container.putExtra("graphicsDriver", null);
        container.putExtra("desktopTheme", null);
    }

    public void setRefreshRate(float refreshRate) {
        this.refreshRate = refreshRate;
    }

    public float getRefreshRate() {
        return refreshRate;
    }

    private int getHudMode() {
        if (container == null) return 0;
        String base = container.getExtra("hudMode");
        String mode = shortcut != null ? shortcut.getExtra("hudMode", base) : base;
        if (mode.isEmpty()) return container.isShowFPS() ? 2 : 0;
        int parsed = safeParseInt(mode);
        return parsed == 1 || parsed == 2 ? parsed : 0;
    }

    public boolean isShowFPS() {
        return getHudMode() != 0;
    }

    // ---- BANNERIN stick pacing (ported from Bannerlator) -----------------------------------------
    // Readers in auto pacing (the default) send one stick-only update per game frame, so a game that
    // takes one input report per rendered frame never falls behind. They need the game's frame rate
    // whether or not a HUD is shown: the frame feed follows the HUD's window when it has one, else the
    // focused application window (checked at most twice a second). Without frames (menus, the native
    // X11 path) the readers use a fixed 60 Hz.
    private volatile int padFeedWindowId = -1;
    private long padFeedBindTryMs;

    private void feedPadFrame(Window window) {
        if (window == null) return;
        int bound = frameRatingWindowId != -1 ? frameRatingWindowId : padFeedWindowId;
        if (bound == -1) {
            long now = android.os.SystemClock.uptimeMillis();
            if (now - padFeedBindTryMs < 500) return;
            padFeedBindTryMs = now;
            try {
                Window focused = xServer.windowManager.getFocusedWindow();
                if (focused == null || focused.id != window.id || !window.isApplicationWindow()) return;
            } catch (Exception e) {
                return;
            }
            padFeedWindowId = bound = window.id;
        }
        if (window.id != bound) return;
        com.zhao.pocketdeck.inputcontrols.BannerinWriter.onGameFrame();
    }

    public void updateFrameRating(Window window) {
        if (window == null || frameRatingWindowId != window.id) return;
        if (classicHud != null) classicHud.update();
        if (modernHud != null) modernHud.onFrame();
    }

    private void applyCursorVisibility() {
        if (xServerView != null) xServerView.setCursorVisible(!isCursorHidden && !simulateTouchScreen);
    }

    private void assignTaskAffinity(Window window) {
        assignNativeTaskAffinity(window.getProcessId(), window.getClassName(), window.isWoW64());
    }

    public void assignNativeTaskAffinity(int processId, String className, boolean wow64) {
        int processAffinity = wow64 ? taskAffinityMaskWoW64 : taskAffinityMask;
        if (processAffinity == 0)
            return;

        if (processId > 0) {
            winHandler.setProcessAffinity(processId, processAffinity);
        } else if (!className.isEmpty()) {
            winHandler.setProcessAffinity(className, processAffinity);
        }
    }

    private void changeFrameRatingVisibility(Window window, Property property) {

        String propName = (property != null) ? property.nameAsString() : null;

        // BANNERIN frame feed: prefer the window the game renders into (it carries _MESA_DRV), and
        // forget a window that goes away.
        if (property != null) {
            if (propName.contains("_MESA_DRV")) padFeedWindowId = window.id;
        } else if (window.id == padFeedWindowId) {
            padFeedWindowId = -1;
        }

        if (property != null) {
            if (activeRendererWindowId == -1 && propName.contains("_MESA_DRV")) {
                activeRendererWindowId = window.id;
            }

            if (propName.contains("_MESA_DRV_ENGINE_NAME")
                    && (activeRendererWindowId == -1 || window.id == activeRendererWindowId)) {
                lastRendererName = property.toString();
            }
        } else if (activeRendererWindowId != -1 && window.id == activeRendererWindowId) {

            activeRendererWindowId = -1;
            lastRendererName = null;
        }

        if (classicHud == null && modernHud == null) return;

        if (property != null) {
            if (frameRatingWindowId == -1 && propName.contains("_MESA_DRV")) {
                frameRatingWindowId = window.id;
                if (xServerView != null) xServerView.setFpsWindowId(window.id);
                Log.d("XServerDisplayActivity", "Showing hud for Window " + window.getName());
                if (classicHud != null) classicHud.update();

                if (modernHud != null) {
                    final String nameToPass = lastRendererName;
                    runOnUiThread(() -> modernHud.onRendererDetected(nameToPass));
                }
            }

            if (propName.contains("_MESA_DRV_ENGINE_NAME") && window.id == frameRatingWindowId) {
                String rendererName = property.toString();
                if (classicHud != null) runOnUiThread(() -> classicHud.setRenderer(rendererName));
                if (modernHud != null) runOnUiThread(() -> modernHud.setRenderer(rendererName));
            }
            if (propName.contains("_MESA_DRV_GPU_NAME") && window.id == frameRatingWindowId) {
                String gpuName = property.toString();
                if (classicHud != null) runOnUiThread(() -> classicHud.setGpuName(gpuName));
                if (modernHud != null) runOnUiThread(() -> modernHud.setGpuName(gpuName));
            }
        } else if (frameRatingWindowId != -1 && window.id == frameRatingWindowId) {

            frameRatingWindowId = -1;
            if (xServerView != null) xServerView.setFpsWindowId(-1);
            Log.d("XServerDisplayActivity", "Hiding hud for Window " + window.getName());
            if (classicHud != null) runOnUiThread(() -> {
                classicHud.setVisibility(View.GONE);
                classicHud.reset();
            });
            if (modernHud != null) runOnUiThread(() -> modernHud.onRendererGone());
        }
    }

    public String getScreenEffectProfile() {
        return screenEffectProfile;
    }

    public void setScreenEffectProfile(String screenEffectProfile) {
        this.screenEffectProfile = screenEffectProfile;
    }

}
