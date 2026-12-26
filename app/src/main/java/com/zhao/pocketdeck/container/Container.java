package com.zhao.pocketdeck.container;

import com.zhao.pocketdeck.core.RumbleMotors;

import android.os.Environment;

import com.zhao.pocketdeck.box64.Box64Preset;
import com.zhao.pocketdeck.contentdialog.DXVKConfigDialog;
import com.zhao.pocketdeck.contentdialog.WineD3DConfigDialog;
import com.zhao.pocketdeck.core.CPUStatus;
import com.zhao.pocketdeck.core.DefaultVersion;
import com.zhao.pocketdeck.core.FileUtils;
import com.zhao.pocketdeck.core.KeyValueSet;
import com.zhao.pocketdeck.core.WineInfo;
import com.zhao.pocketdeck.core.VideoDecoderSettings;
import com.zhao.pocketdeck.core.WineThemeManager;
import com.zhao.pocketdeck.fexcore.FEXCorePreset;
import com.zhao.pocketdeck.winhandler.WinHandler;
import com.zhao.pocketdeck.xenvironment.ImageFs;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.Iterator;

public class Container {
    public enum XrControllerMapping {
        BUTTON_A, BUTTON_B, BUTTON_X, BUTTON_Y, BUTTON_GRIP, BUTTON_TRIGGER,
        THUMBSTICK_UP, THUMBSTICK_DOWN, THUMBSTICK_LEFT, THUMBSTICK_RIGHT
    }
    public static final String DEFAULT_DISPLAY_DRIVER = "egl";
    public static final String DEFAULT_ENV_VARS = "WRAPPER_MAX_IMAGE_COUNT=0 ZINK_DESCRIPTORS=lazy ZINK_DEBUG=compact MESA_SHADER_CACHE_DISABLE=false MESA_SHADER_CACHE_MAX_SIZE=2G mesa_glthread=true WINEESYNC=1 FD_MESA_DEBUG=hiprio,sysmem TU_DEBUG=noconform VKD3D_SHADER_MODEL=6_6";
    public static final String DEFAULT_SCREEN_SIZE = "1280x720";
    public static final String DEFAULT_GRAPHICS_DRIVER = "wrapper";
    public static final String DEFAULT_AUDIO_DRIVER = "alsa-oboe";
    public static final String DEFAULT_EMULATOR = "FEXCore";
    public static final String DEFAULT_DXWRAPPER = "dxvk+vkd3d";
    public static final String DEFAULT_DXWRAPPERCONFIG = "version=" + DefaultVersion.DXVK + ",framerate=0,async=0,asyncCache=0" + ",vkd3dVersion=" + DefaultVersion.VKD3D + ",vkd3dLevel=12_1" + ",ddrawrapper=" + Container.DEFAULT_DDRAWRAPPER + ",csmt=3" + ",gpuName=NVIDIA GeForce GTX 480" + ",videoMemorySize=2048" + ",strict_shader_math=1" + ",OffscreenRenderingMode=fbo" + ",renderer=gl";
    public static final String DEFAULT_GRAPHICSDRIVERCONFIG =
            "vulkanVersion=1.3" + ";version=" + ";blacklistedExtensions=" + ";maxDeviceMemory=0" + ";presentMode=mailbox" + ";syncFrame=0" + ";disablePresentWait=0" + ";resourceType=auto" + ";bcnEmulation=auto" + ";bcnEmulationType=compute" + ";bcnEmulationCache=0" + ";gpuName=Device";
    public static final String DEFAULT_DDRAWRAPPER = "none";
    public static final String DEFAULT_WINCOMPONENTS = "direct3d=1,directsound=0,directmusic=0,directshow=0,directplay=0,xaudio=0,vcrun2010=1";
    public static final String FALLBACK_WINCOMPONENTS = "direct3d=1,directsound=1,directmusic=1,directshow=1,directplay=1,xaudio=1,vcrun2010=1";
    public static final String DEFAULT_DRIVES = "F:"+Environment.getExternalStorageDirectory().getAbsolutePath()+"D:"+Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
    public static final byte STARTUP_SELECTION_NORMAL = 0;
    public static final byte STARTUP_SELECTION_ESSENTIAL = 1;
    public static final byte STARTUP_SELECTION_AGGRESSIVE = 2;
    public static final byte MAX_DRIVE_LETTERS = 26;
    public final int id;
    private String name;
    private String screenSize = DEFAULT_SCREEN_SIZE;
    private String envVars = DEFAULT_ENV_VARS;
    private String graphicsDriver = DEFAULT_GRAPHICS_DRIVER;
    private String graphicsDriverConfig = DEFAULT_GRAPHICSDRIVERCONFIG;
    private String dxwrapper = DEFAULT_DXWRAPPER;
    private String dxwrapperConfig = "";
    private String wincomponents = DEFAULT_WINCOMPONENTS;
    private String audioDriver = DEFAULT_AUDIO_DRIVER;
    private String drives = DEFAULT_DRIVES;
    private String wineVersion = WineInfo.MAIN_WINE_VERSION.identifier();
    private boolean showFPS;
    private boolean rendererNative = false;
    private String rendererPresentMode = "fifo";
    private String rendererDriverId = "system";
    private int rendererFilterMode = 0;
    private boolean rendererSwapRB = false;
    private boolean fullscreenStretched;
    private byte startupSelection = STARTUP_SELECTION_ESSENTIAL;
    private String cpuList;
    private String cpuListWoW64;
    private boolean syncCpuTopology = false;
    private String desktopTheme = WineThemeManager.DEFAULT_DESKTOP_THEME;
    private String fexcoreVersion;
    private String fexcorePreset = FEXCorePreset.INTERMEDIATE;
    private String box64Preset = Box64Preset.COMPATIBILITY;
    private File rootDir;
    private JSONObject extraData;
    private String midiSoundFont = "";
    private int inputType = WinHandler.DEFAULT_INPUT_TYPE;
    private String lc_all = "";
    private int primaryController = 1;
    private String controllerMapping = new String(new char[XrControllerMapping.values().length]);
    private String box64Version;
    private String emulator;
    private boolean exclusiveXInput = true;
    private boolean forceSsbs = true;
    private ContainerManager containerManager;



    public Container(int id) {
        this.id = id;
        this.name = "Container-"+id;
    }

    public Container(int id, ContainerManager containerManager) {
        this.id = id;
        this.name = "Container-"+id;
        this.containerManager = containerManager;
    }

    public ContainerManager getManager() {
        return containerManager;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getScreenSize() {
        return screenSize;
    }

    public void setScreenSize(String screenSize) {
        this.screenSize = screenSize;
    }

    public String getEnvVars() {
        return envVars;
    }

    public void setEnvVars(String envVars) {
        this.envVars = envVars != null ? envVars : "";
    }

    public String getGraphicsDriver() {
        return graphicsDriver;
    }

    public void setGraphicsDriver(String graphicsDriver) {
        this.graphicsDriver = graphicsDriver;
    }

    public String getGraphicsDriverConfig() {
        return this.graphicsDriverConfig;
    }

    public void setGraphicsDriverConfig(String graphicsDriverConfig) {
        this.graphicsDriverConfig = graphicsDriverConfig;
    }

    public boolean isRendererNative() { return rendererNative; }
    public boolean getRendererNative() { return rendererNative; }
    public void setRendererNative(boolean v) { this.rendererNative = v; }
    public String getRendererPresentMode() { return rendererPresentMode; }
    public void setRendererPresentMode(String v) { this.rendererPresentMode = v != null ? v : "fifo"; }
    public String getRendererDriverId() { return rendererDriverId; }
    public void setRendererDriverId(String v) { this.rendererDriverId = v != null ? v : ""; }
    public int getRendererFilterMode() { return rendererFilterMode; }
    public void setRendererFilterMode(int v) { this.rendererFilterMode = v; }
    public boolean getRendererSwapRB() { return rendererSwapRB; }
    public void setRendererSwapRB(boolean v) { this.rendererSwapRB = v; }

    public boolean getUseDisplayX() {
        return "1".equals(getExtra("useDisplayX", "0"));
    }
    public void setUseDisplayX(boolean v) {
        putExtra("useDisplayX", v ? "1" : "0");
    }

    public boolean getTrueDisplayX() {
        String value = getExtra("trueDisplayX", null);
        if (value != null) return "1".equals(value);
        String backend = legacyDisplayXValue(getExtra("displayxConfig", null), "backend");
        if (backend != null) return "displayx".equalsIgnoreCase(backend);
        return "1".equals(legacyDisplayXValue(getExtra("displayxConfig", null), "trueDisplayX"));
    }
    public void setTrueDisplayX(boolean v) {
        putExtra("trueDisplayX", v ? "1" : "0");
    }

    public String getSurfaceFormat() {
        String value = getExtra("surfaceFormat", null);
        if (value == null || value.isEmpty()) value = getUseDisplayX() ? "rgba8" : "bgra8";
        return "bgra8".equalsIgnoreCase(value) ? "bgra8" : "rgba8";
    }
    public void setSurfaceFormat(String value) {
        putExtra("surfaceFormat", "bgra8".equalsIgnoreCase(value) ? "bgra8" : "rgba8");
    }

    public boolean getDisplayXPerformanceMode() {
        return "1".equals(getExtra("displayXPerformanceMode", "1"));
    }
    public void setDisplayXPerformanceMode(boolean v) {
        putExtra("displayXPerformanceMode", v ? "1" : "0");
    }

    public boolean getDisplayXPresentAtRefreshRate() {
        String value = getExtra("displayXPresentAtRefreshRate", null);
        if (value == null) value = legacyDisplayXValue(getExtra("displayxConfig", null), "presentRR");
        return "1".equals(value);
    }
    public void setDisplayXPresentAtRefreshRate(boolean v) {
        putExtra("displayXPresentAtRefreshRate", v ? "1" : "0");
    }

    public boolean getDisplayXBackPressure() {
        return "1".equals(getExtra("displayXBackPressure", "0"));
    }

    public String getDisplayXPresentMode() {
        String value = getExtra("displayXPresentMode", null);
        if (value == null || value.isEmpty())
            value = legacyDisplayXValue(getExtra("displayxConfig", null), "presentMode");
        if (value == null || value.isEmpty()) {
            String previous = getExtra("displayXBackPressure", null);
            return previous != null ? ("1".equals(previous) ? "fifo" : "mailbox") : "auto";
        }
        return normalizeDisplayXPresentMode(value);
    }

    public void setDisplayXPresentMode(String value) {
        putExtra("displayXPresentMode", normalizeDisplayXPresentMode(value));
    }

    static String normalizeDisplayXPresentMode(String value) {
        return "fifo".equalsIgnoreCase(value) ? "fifo" : "mailbox".equalsIgnoreCase(value) ? "mailbox" : "auto";
    }
    public String getDisplayXDynamicRange() {
        String value = getExtra("displayXDynamicRange", null);
        if (value == null) value = legacyDisplayXValue(getExtra("displayxConfig", null), "dynamicRange");
        return "hdr".equalsIgnoreCase(value) ? "hdr" : "sdr";
    }
    public void setDisplayXDynamicRange(String value) {
        putExtra("displayXDynamicRange", "hdr".equalsIgnoreCase(value) ? "hdr" : "sdr");
    }

    static String legacyDisplayXValue(String config, String key) {
        if (config == null || config.isEmpty()) return null;
        for (String entry : config.split(",")) {
            int separator = entry.indexOf('=');
            if (separator == key.length() && entry.substring(0, separator).equals(key)) {
                String value = entry.substring(separator + 1);
                return value.isEmpty() ? null : value;
            }
        }
        return null;
    }
    public void setDisplayXBackPressure(boolean v) {
        putExtra("displayXBackPressure", v ? "1" : "0");
    }

    public boolean getDisplayXPrecisePresentation() {
        return "1".equals(getExtra("displayXPrecisePresentation", "0"));
    }
    public void setDisplayXPrecisePresentation(boolean v) {
        putExtra("displayXPrecisePresentation", v ? "1" : "0");
    }

    public String getDXWrapper() {
        return dxwrapper;
    }

    public void setDXWrapper(String dxwrapper) {
        this.dxwrapper = dxwrapper;
    }

    public String getDXWrapperConfig() {
        return dxwrapperConfig;
    }

    public void setDXWrapperConfig(String dxwrapperConfig) {
        this.dxwrapperConfig = dxwrapperConfig != null ? dxwrapperConfig : "";
    }

    public String getAudioDriver() {
        return audioDriver;
    }

    public static String normalizeAudioDriver(String audioDriver) {
        if (audioDriver == null || audioDriver.trim().isEmpty()) return DEFAULT_AUDIO_DRIVER;
        String value = com.zhao.pocketdeck.core.StringUtils.parseIdentifier(audioDriver.trim());
        switch (value) {
            case "pulseaudio":
            case "pulse-audio":
            case "pulse-audio-gn":
                return "pulse-audio-gn";
            default:
                // ALSA and the retired Oboe backend now use the direct ALSA–Oboe plugin.
                return DEFAULT_AUDIO_DRIVER;
        }
    }

    public static String getAudioDriverLabel(String audioDriver) {
        return "pulse-audio-gn".equals(normalizeAudioDriver(audioDriver)) ? "PulseAudio-GN" : "Alsa-Oboe";
    }

    public void setAudioDriver(String audioDriver) {
        this.audioDriver = normalizeAudioDriver(audioDriver);
    }

    public String getBuiltinDecoder() {
        return VideoDecoderSettings.decoder(getExtra("builtinDecoder", null),
                VideoDecoderSettings.value(wincomponents, "builtinDecoder", false),
                VideoDecoderSettings.value(envVars, "WINE_USE_DMO", true), VideoDecoderSettings.DEFAULT_DECODER);
    }

    public void setBuiltinDecoder(String value) { putExtra("builtinDecoder", VideoDecoderSettings.normalizeDecoder(value)); }

    public boolean getSoftwareDecoding() {
        return VideoDecoderSettings.software(getExtra("softwareDecoding", null),
                VideoDecoderSettings.value(wincomponents, "softwareDecoding", false),
                VideoDecoderSettings.value(envVars, "WINE_DO_NOT_CREATE_DXGI_DEVICE_MANAGER", true), false);
    }

    public void setSoftwareDecoding(boolean value) { putExtra("softwareDecoding", value ? "1" : "0"); }

    public String getWinComponents() {
        return wincomponents;
    }

    public void setWinComponents(String wincomponents) {
        this.wincomponents = wincomponents;
    }

    public String getDrives() {
        return drives;
    }

    public void setDrives(String drives) {
        this.drives = drives;
    }

    public String getLC_ALL() {
        return lc_all;
    }

    public void setLC_ALL(String lc_all) {
        this.lc_all = lc_all;
    }

    public int getPrimaryController() {
        return primaryController;
    }

    public void setPrimaryController(int primaryController) {
        this.primaryController = primaryController;
    }

    public byte getControllerMapping(XrControllerMapping input) {
        return (byte) controllerMapping.charAt(input.ordinal());
    }

    public void setControllerMapping(String controllerMapping) {
        this.controllerMapping = controllerMapping;
    }

    public boolean isFullscreenStretched() { return fullscreenStretched; }

    public boolean isShowFPS() {
        return showFPS;
    }

    public void setFullscreenStretched(boolean fullscreenStretched) { this.fullscreenStretched = fullscreenStretched; }

    public void setShowFPS(boolean showFPS) {
        this.showFPS = showFPS;
    }

    public byte getStartupSelection() {
        return startupSelection;
    }

    public void setStartupSelection(byte startupSelection) {
        this.startupSelection = startupSelection;
    }

    public String getCPUList() {
        return getCPUList(false);
    }

    public String getCPUList(boolean allowFallback) {
        return cpuList != null ? cpuList : (allowFallback ? getFallbackCPUList() : null);
    }

    public void setCPUList(String cpuList) {
        this.cpuList = cpuList != null && !cpuList.isEmpty() ? cpuList : null;
    }

    public String getCPUListWoW64() {
        return getCPUListWoW64(false);
    }

    public String getCPUListWoW64(boolean allowFallback) {
        return cpuListWoW64 != null ? cpuListWoW64 : (allowFallback ? getFallbackCPUListWoW64() : null);
    }

    public void setCPUListWoW64(String cpuListWoW64) {
        this.cpuListWoW64 = cpuListWoW64 != null && !cpuListWoW64.isEmpty() ? cpuListWoW64 : null;
    }

    public boolean isSyncCpuTopology() {
        return syncCpuTopology;
    }

    public void setSyncCpuTopology(boolean syncCpuTopology) {
        this.syncCpuTopology = syncCpuTopology;
    }

    public void setFEXCoreVersion(String version) {
        this.fexcoreVersion = version;
    }

    public String getFEXCoreVersion() {
        return this.fexcoreVersion;
    }

    public void setFEXCorePreset(String preset) {
        this.fexcorePreset = preset;
    }

    public String getFEXCorePreset() {
        return fexcorePreset;
    }

    public String getBox64Preset() {
        return box64Preset;
    }

    public void setBox64Preset(String box64Preset) {
        this.box64Preset = box64Preset;
    }

    public String getBox64Version() { return box64Version; }

    public void setBox64Version(String version) { this.box64Version = version; }

    public void setEmulator(String emulator) {
        this.emulator = emulator;
    }

    public String getEmulator() {
        return this.emulator;
    }

    public File getRootDir() {
        return rootDir;
    }

    public void setRootDir(File rootDir) {
        this.rootDir = rootDir;
    }

    public void setExtraData(JSONObject extraData) {
        this.extraData = extraData;
    }

    public String getExtra(String name) {
        return getExtra(name, "");
    }

    public String getExtra(String name, String fallback) {
        try {
            return extraData != null && extraData.has(name) ? extraData.getString(name) : fallback;
        }
        catch (JSONException e) {
            return fallback;
        }
    }

    public void putExtra(String name, Object value) {
        if (extraData == null) extraData = new JSONObject();
        try {
            if (value != null) {
                extraData.put(name, value);
            }
            else extraData.remove(name);
        }
        catch (JSONException e) {}
    }

    // ---- BANNERIN controller transport settings (ported from Bannerlator, GPL-3.0) ----------------
    // Stored in extraData so an untouched container keeps its file unchanged.

    // Controller identity (core.ControllerIdentity): what the virtual pads say they are to a Wine game
    // (FAKE_EVDEV_IDENTITY at launch). Absent = Generic, the identity every container had before.
    public String getControllerIdentity() {
        String v = com.zhao.pocketdeck.core.ControllerIdentity.normalize(
                getExtra(com.zhao.pocketdeck.core.ControllerIdentity.EXTRA, ""));
        return v != null ? v : com.zhao.pocketdeck.core.ControllerIdentity.GENERIC;
    }

    public void setControllerIdentity(String identity) {
        String v = com.zhao.pocketdeck.core.ControllerIdentity.normalize(identity);
        putExtra(com.zhao.pocketdeck.core.ControllerIdentity.EXTRA,
                v == null || v.equals(com.zhao.pocketdeck.core.ControllerIdentity.GENERIC) ? null : v);
    }

    // Direct XInput (core.BannerinXInput): the BANNERIN-XInput DLLs in this prefix. Default on.
    public boolean isBannerinXInput() {
        return "1".equals(getExtra("bannerinXInput", "1"));
    }

    public void setBannerinXInput(boolean on) {
        putExtra("bannerinXInput", on ? "1" : "0");
    }

    // "Allow in-game switching" of the XInput source: our DLLs go into the prefix either way, beside
    // Wine's own xinput1_4 (the forward target), so Direct XInput can be turned on or off mid-game.
    // Default off in Ludashi, so a container that never enables Direct XInput keeps Wine's XInput
    // DLLs untouched.
    public boolean isBannerinXInputSwitching() {
        return "1".equals(getExtra("bannerinXInputSwitching", "0"));
    }

    public void setBannerinXInputSwitching(boolean on) {
        putExtra("bannerinXInputSwitching", on ? "1" : null);
    }

    // Controller vibration (PC-accurate dual-motor rumble), per-container — ported from Bannerlator (GPL-3.0). Mode gates WHERE rumble
    // goes: 0=Off 1=Controller(default, matches the pre-existing hardcoded behavior) 2=Device(phone)
    // 3=Both. Intensity (0..100) scales amplitude on top of the master/per-slot toggles in WinHandler.
    // Both are also live-tunable from the in-game drawer (WinHandler.setVibrationTuning), which is why
    // these getters clamp/validate exactly like isLsfgPerformanceMode/getFrameGenMultiplier above.
    public static final int VIBRATION_MODE_OFF = 0;
    public static final int VIBRATION_MODE_CONTROLLER = 1;
    public static final int VIBRATION_MODE_DEVICE = 2;
    public static final int VIBRATION_MODE_BOTH = 3;
    public static final int VIBRATION_MODE_DEFAULT = VIBRATION_MODE_CONTROLLER;
    public static final int VIBRATION_INTENSITY_DEFAULT = 100;

    public int getVibrationMode() {
        try {
            int m = Integer.parseInt(getExtra("vibrationMode", String.valueOf(VIBRATION_MODE_DEFAULT)));
            return (m < VIBRATION_MODE_OFF || m > VIBRATION_MODE_BOTH) ? VIBRATION_MODE_DEFAULT : m;
        }
        catch (NumberFormatException e) {
            return VIBRATION_MODE_DEFAULT;
        }
    }

    public void setVibrationMode(int mode) {
        putExtra("vibrationMode", String.valueOf(mode));
    }

    public int getVibrationIntensity() {
        try {
            int v = Integer.parseInt(getExtra("vibrationIntensity", String.valueOf(VIBRATION_INTENSITY_DEFAULT)));
            return (v < 0 || v > 100) ? VIBRATION_INTENSITY_DEFAULT : v;
        }
        catch (NumberFormatException e) {
            return VIBRATION_INTENSITY_DEFAULT;
        }
    }

    public void setVibrationIntensity(int intensity) {
        putExtra("vibrationIntensity", String.valueOf(intensity));
    }

    // Rumble motors (core.RumbleMotors): Both (0, PC-accurate) or Single (1, the game's strong and weak
    // requests on one motor). A container with no value of its own follows the device default
    // (Single on an AYANEO Pocket FIT with its built-in pad, Both elsewhere), so the default is never
    // baked into a container that didn't choose. Live-tunable from the in-game drawer like the mode above.
    public int getRumbleMotors() {
        Integer motors = RumbleMotors.parse(getExtra(RumbleMotors.EXTRA, ""));
        return motors != null ? motors : RumbleMotors.deviceDefault();
    }

    /** True when this container chose Both/Single itself (false = it follows the device default). */
    public boolean hasRumbleMotors() {
        return RumbleMotors.parse(getExtra(RumbleMotors.EXTRA, "")) != null;
    }

    public void setRumbleMotors(int motors) {
        putExtra(RumbleMotors.EXTRA, String.valueOf(RumbleMotors.sanitize(motors)));
    }

    // Manual controller slot overrides (in-game "Players" sub-tab), per-container. Stored as a raw
    // JSON object string mapping a stable device descriptor -> desired slot: 0..3 pins the device to
    // that XInput player slot, WinHandler.SLOT_IGNORE (-2) means "never take a slot", and a missing
    // key = auto (FCFS). The on-screen pad uses the WinHandler.OSC_DESCRIPTOR sentinel as its key.
    // Kept as an opaque string here (same discipline as getFPSCounterConfig): XServerDisplayActivity
    // parses it into a Map for WinHandler.setManualSlotOverrides and writes edits back through here.
    public String getControllerSlotOverrides() {
        return getExtra("controllerSlotOverrides", "{}");
    }

    public void setControllerSlotOverrides(String json) {
        putExtra("controllerSlotOverrides", json == null || json.isEmpty() ? "{}" : json);
    }

    // On-screen-controls vs physical-pad priority, per-container. Mirrors the WinHandler.ON_SCREEN_MODE_*
    // constants (duplicated here for the same reason VIBRATION_MODE_* is — the editor VM shouldn't import
    // winhandler). KEEP = the historical behavior: the on-screen pad keeps whatever slot it
    // holds, so a pad hot-plugged mid-game lands on the next free player. YIELD = a pad connecting while
    // the on-screen pad holds Player 1 promotes to Player 1 (on-screen steps up to the next free slot).
    // SHARE (default) = that pad co-occupies the on-screen pad's slot (both drive that player, merged), so
    // a controller connected mid-game drives Player 1 at once. Resolved (shortcut-override-else-container)
    // and pushed to WinHandler at launch (XServerDisplayActivity.setupUI).
    public static final int ON_SCREEN_MODE_KEEP = 0;
    public static final int ON_SCREEN_MODE_YIELD = 1;
    public static final int ON_SCREEN_MODE_SHARE = 2;
    public static final int ON_SCREEN_MODE_DEFAULT = ON_SCREEN_MODE_SHARE;

    public int getOnScreenControllerMode() {
        try {
            int m = Integer.parseInt(getExtra("onScreenControllerMode", String.valueOf(ON_SCREEN_MODE_DEFAULT)));
            return (m < ON_SCREEN_MODE_KEEP || m > ON_SCREEN_MODE_SHARE) ? ON_SCREEN_MODE_DEFAULT : m;
        }
        catch (NumberFormatException e) {
            return ON_SCREEN_MODE_DEFAULT;
        }
    }

    public void setOnScreenControllerMode(int mode) {
        putExtra("onScreenControllerMode", String.valueOf(mode));
    }

    // Auto-hide the on-screen touch controls when a physical controller takes over the on-screen pad's
    // player slot (issue #333). Per-container, resolved shortcut-override-else-container and applied live
    // at launch + on hot-plug. The container-level fallback is FALSE so existing containers are unchanged;
    // the in-game Players dialog turns it on. Stored as "1"/"0" in extraData (matches the shortcut
    // "exclusiveXInput"/"inputType" extra convention that XServerDisplayActivity reads with equals("1")).
    public static final boolean AUTO_HIDE_CONTROLS_ON_PAD_DEFAULT = false;

    public boolean isAutoHideControlsOnPad() {
        return getExtra("autoHideControlsOnPad", AUTO_HIDE_CONTROLS_ON_PAD_DEFAULT ? "1" : "0").equals("1");
    }

    public void setAutoHideControlsOnPad(boolean enabled) {
        putExtra("autoHideControlsOnPad", enabled ? "1" : "0");
    }

    // Gyro (motion aim), per-container — ported from Bannerlator (GPL-3.0). Mirrors the
    // WinHandler.GYRO_* constants so settings code can talk about targets/activators without
    // importing winhandler. Enabled/target/sensitivity/activator/invert
    // are ALSO per-game (the shortcut extra of the same name wins — see XServerDisplayActivity);
    // deadzone/smoothing are container-only, they describe the hand/device, not the game.
    // NOTE: the calibration bias is deliberately NOT here — it's a physical property of this phone's
    // IMU and stays a global pref, so a container copy or an imported config can't carry someone
    // else's sensor zero. The clamps below match the WinHandler setters exactly, so a hand-edited
    // container JSON can't push e.g. smoothing >= 1.0 and make the low-pass diverge.
    public static final int GYRO_TARGET_RIGHT_STICK = 0;
    public static final int GYRO_TARGET_LEFT_STICK = 1;
    public static final int GYRO_TARGET_MOUSE = 2;
    public static final int GYRO_ACTIVATOR_L1 = 0;
    public static final int GYRO_ACTIVATOR_L2 = 1;
    public static final int GYRO_ACTIVATOR_R1 = 2;
    public static final int GYRO_ACTIVATOR_R3 = 3;
    public static final int GYRO_ACTIVATOR_ALWAYS = 4;
    public static final int GYRO_ACTIVATION_HOLD = 0;
    public static final int GYRO_ACTIVATION_TOGGLE = 1;
    // How the tilt is read. RATE = the shipped behaviour (angular velocity -> stick deflection, the
    // stick recentres the moment you stop moving). ORIENTATION = "tilt to aim": the stick follows the
    // ANGLE you're holding the device at, so a held tilt keeps the stick deflected.
    public static final int GYRO_MODE_RATE = 0;
    public static final int GYRO_MODE_ORIENTATION = 1;

    // OFF by default: motion aim is a deliberate choice, turned on from the in-game sidebar
    // (Input -> Gyroscope), not something a container should start doing on its own.
    public static final boolean GYRO_ENABLED_DEFAULT = false;
    public static final int GYRO_TARGET_DEFAULT = GYRO_TARGET_RIGHT_STICK;
    public static final float GYRO_DEADZONE_DEFAULT = 0.05f;
    public static final float GYRO_SENSITIVITY_DEFAULT = 2.0f;
    public static final float GYRO_SMOOTHING_DEFAULT = 0.5f;
    public static final int GYRO_ACTIVATOR_DEFAULT = GYRO_ACTIVATOR_L1;
    // HOLD is the default on purpose: it's what the gyro has always done, so an existing container
    // that has never seen this key behaves exactly as before.
    public static final int GYRO_ACTIVATION_MODE_DEFAULT = GYRO_ACTIVATION_HOLD;
    // RATE for the same reason HOLD is the activation default: it's what the gyro has always done, so
    // a container that has never seen this key behaves exactly as it did before tilt-to-aim existed.
    public static final int GYRO_MODE_DEFAULT = GYRO_MODE_RATE;
    public static final boolean GYRO_INVERT_X_DEFAULT = false;
    public static final boolean GYRO_INVERT_Y_DEFAULT = false;

    public boolean isGyroEnabled() {
        return getExtra("gyroEnabled", GYRO_ENABLED_DEFAULT ? "1" : "0").equals("1");
    }

    public void setGyroEnabled(boolean enabled) {
        putExtra("gyroEnabled", enabled ? "1" : "0");
    }

    public int getGyroMode() {
        try {
            int m = Integer.parseInt(getExtra("gyroMode", String.valueOf(GYRO_MODE_DEFAULT)));
            return (m < GYRO_MODE_RATE || m > GYRO_MODE_ORIENTATION) ? GYRO_MODE_DEFAULT : m;
        }
        catch (NumberFormatException e) {
            return GYRO_MODE_DEFAULT;
        }
    }

    public void setGyroMode(int mode) {
        putExtra("gyroMode", String.valueOf(mode));
    }

    public int getGyroTarget() {
        try {
            int t = Integer.parseInt(getExtra("gyroTarget", String.valueOf(GYRO_TARGET_DEFAULT)));
            return (t < GYRO_TARGET_RIGHT_STICK || t > GYRO_TARGET_MOUSE) ? GYRO_TARGET_DEFAULT : t;
        }
        catch (NumberFormatException e) {
            return GYRO_TARGET_DEFAULT;
        }
    }

    public void setGyroTarget(int target) {
        putExtra("gyroTarget", String.valueOf(target));
    }

    public int getGyroActivator() {
        try {
            int a = Integer.parseInt(getExtra("gyroActivator", String.valueOf(GYRO_ACTIVATOR_DEFAULT)));
            return (a < GYRO_ACTIVATOR_L1 || a > GYRO_ACTIVATOR_ALWAYS) ? GYRO_ACTIVATOR_DEFAULT : a;
        }
        catch (NumberFormatException e) {
            return GYRO_ACTIVATOR_DEFAULT;
        }
    }

    public void setGyroActivator(int activator) {
        putExtra("gyroActivator", String.valueOf(activator));
    }

    public int getGyroActivationMode() {
        try {
            int m = Integer.parseInt(getExtra("gyroActivationMode", String.valueOf(GYRO_ACTIVATION_MODE_DEFAULT)));
            return (m < GYRO_ACTIVATION_HOLD || m > GYRO_ACTIVATION_TOGGLE) ? GYRO_ACTIVATION_MODE_DEFAULT : m;
        }
        catch (NumberFormatException e) {
            return GYRO_ACTIVATION_MODE_DEFAULT;
        }
    }

    public void setGyroActivationMode(int activationMode) {
        putExtra("gyroActivationMode", String.valueOf(activationMode));
    }

    public float getGyroSensitivity() {
        try {
            float v = Float.parseFloat(getExtra("gyroSensitivity", String.valueOf(GYRO_SENSITIVITY_DEFAULT)));
            return Math.min(10.0f, Math.max(0.1f, v));
        }
        catch (NumberFormatException e) {
            return GYRO_SENSITIVITY_DEFAULT;
        }
    }

    public void setGyroSensitivity(float sensitivity) {
        putExtra("gyroSensitivity", String.valueOf(Math.min(10.0f, Math.max(0.1f, sensitivity))));
    }

    public float getGyroDeadzone() {
        try {
            float v = Float.parseFloat(getExtra("gyroDeadzone", String.valueOf(GYRO_DEADZONE_DEFAULT)));
            return Math.min(0.5f, Math.max(0.0f, v));
        }
        catch (NumberFormatException e) {
            return GYRO_DEADZONE_DEFAULT;
        }
    }

    public void setGyroDeadzone(float deadzone) {
        putExtra("gyroDeadzone", String.valueOf(Math.min(0.5f, Math.max(0.0f, deadzone))));
    }

    public float getGyroSmoothing() {
        try {
            float v = Float.parseFloat(getExtra("gyroSmoothing", String.valueOf(GYRO_SMOOTHING_DEFAULT)));
            return Math.min(0.95f, Math.max(0.0f, v));
        }
        catch (NumberFormatException e) {
            return GYRO_SMOOTHING_DEFAULT;
        }
    }

    public void setGyroSmoothing(float smoothing) {
        putExtra("gyroSmoothing", String.valueOf(Math.min(0.95f, Math.max(0.0f, smoothing))));
    }

    public boolean isGyroInvertX() {
        return getExtra("gyroInvertX", GYRO_INVERT_X_DEFAULT ? "1" : "0").equals("1");
    }

    public void setGyroInvertX(boolean invert) {
        putExtra("gyroInvertX", invert ? "1" : "0");
    }

    public boolean isGyroInvertY() {
        return getExtra("gyroInvertY", GYRO_INVERT_Y_DEFAULT ? "1" : "0").equals("1");
    }

    public void setGyroInvertY(boolean invert) {
        putExtra("gyroInvertY", invert ? "1" : "0");
    }

    public String getWineVersion() {
        return wineVersion;
    }

    public void setWineVersion(String wineVersion) {
        this.wineVersion = wineVersion;
    }

    public File getConfigFile() {
        return new File(rootDir, ".container");
    }

    public File getDesktopDir() {
        return new File(rootDir, ".wine/drive_c/users/"+ImageFs.USER+"/Desktop/");
    }

    public File getStartMenuDir() {
        return new File(rootDir, ".wine/drive_c/ProgramData/Microsoft/Windows/Start Menu/");
    }

    public File getIconsDir(int size) {
        return new File(rootDir, ".local/share/icons/hicolor/"+size+"x"+size+"/apps/");
    }

    public String getDesktopTheme() {
        return desktopTheme;
    }

    public void setDesktopTheme(String desktopTheme) {
        this.desktopTheme = desktopTheme;
    }

    public String getMIDISoundFont() {
        return midiSoundFont;
    }

    public void setMidiSoundFont(String fileName) {
        midiSoundFont = fileName;
    }

    public int getInputType() {
        return inputType;
    }

    public void setInputType(int inputType) {
        this.inputType = inputType;
    }


    public boolean isExclusiveXInput() {
        return exclusiveXInput;
    }

    public void setExclusiveXInput(boolean exclusiveXInput) {
        this.exclusiveXInput = exclusiveXInput;
    }

    public boolean isForceSsbs() { return forceSsbs; }

    public void setForceSsbs(boolean forceSsbs) { this.forceSsbs = forceSsbs; }


    public Iterable<String[]> drivesIterator() {
        return drivesIterator(drives);
    }

    public static Iterable<String[]> drivesIterator(final String drives) {
        final int[] index = {drives.indexOf(":")};
        final String[] item = new String[2];
        return () -> new Iterator<String[]>() {
            @Override
            public boolean hasNext() {
                return index[0] != -1;
            }

            @Override
            public String[] next() {
                item[0] = String.valueOf(drives.charAt(index[0]-1));
                int nextIndex = drives.indexOf(":", index[0]+1);
                item[1] = drives.substring(index[0]+1, nextIndex != -1 ? nextIndex-1 : drives.length());
                index[0] = nextIndex;
                return item;
            }
        };
    }

    public void saveData() {
        try {
            JSONObject data = new JSONObject();
            data.put("id", id);
            data.put("name", name);
            data.put("screenSize", screenSize);
            data.put("envVars", envVars);
            data.put("cpuList", cpuList);
            data.put("cpuListWoW64", cpuListWoW64);
            if (syncCpuTopology) data.put("syncCpuTopology", true);
            data.put("graphicsDriver", graphicsDriver);
            data.put("graphicsDriverConfig", getGraphicsDriverConfig());
            data.put("rendererNative", rendererNative);
            data.put("rendererPresentMode", rendererPresentMode);
            if (!rendererDriverId.isEmpty()) data.put("rendererDriverId", rendererDriverId);
            if (rendererFilterMode != 0) data.put("rendererFilterMode", rendererFilterMode);
            if (rendererSwapRB) data.put("rendererSwapRB", true);
            data.put("emulator", emulator);
            data.put("dxwrapper", dxwrapper);
            data.put("dxwrapperConfig", getDXWrapperConfig());
            data.put("audioDriver", audioDriver);
            data.put("wincomponents", wincomponents);
            data.put("drives", drives);
            data.put("showFPS", showFPS);
            data.put("fullscreenStretched", fullscreenStretched);
            data.put("inputType", inputType);
            data.put("startupSelection", startupSelection);
            data.put("box64Version", box64Version);
            data.put("fexcorePreset", fexcorePreset);
            data.put("fexcoreVersion", fexcoreVersion);
            data.put("box64Preset", box64Preset);
            data.put("desktopTheme", desktopTheme);
            data.put("extraData", extraData);
            data.put("midiSoundFont", midiSoundFont);
            data.put("lc_all", lc_all);
            data.put("primaryController", primaryController);
            data.put("controllerMapping", controllerMapping);
            data.put("exclusiveXInput", exclusiveXInput);
            data.put("forceSsbs", forceSsbs);
            if (!WineInfo.isMainWineVersion(wineVersion)) data.put("wineVersion", wineVersion);
            FileUtils.writeString(getConfigFile(), data.toString());
        }
        catch (JSONException e) {}
    }


    public void loadData(JSONObject data) throws JSONException {
        wineVersion = WineInfo.MAIN_WINE_VERSION.identifier();
        dxwrapperConfig = "";
        VideoDecoderSettings.migrateLegacy(data, true);
        checkObsoleteOrMissingProperties(data);

        for (Iterator<String> it = data.keys(); it.hasNext(); ) {
            String key = it.next();
            switch (key) {
                case "name" :
                    setName(data.getString(key));
                    break;
                case "screenSize" :
                    setScreenSize(data.getString(key));
                    break;
                case "envVars" :
                    setEnvVars(data.getString(key));
                    break;
                case "cpuList" :
                    setCPUList(data.getString(key));
                    break;
                case "cpuListWoW64" :
                    setCPUListWoW64(data.getString(key));
                    break;
                case "syncCpuTopology" :
                    setSyncCpuTopology(data.getBoolean(key));
                    break;
                case "graphicsDriver" :
                    setGraphicsDriver(data.getString(key));
                    break;
                case "graphicsDriverConfig" :
                    setGraphicsDriverConfig(data.getString(key));
                    break;
                case "rendererNative" :
                    rendererNative = data.getBoolean(key);
                    break;
                case "rendererPresentMode" :
                    rendererPresentMode = data.getString(key);
                    break;
                case "rendererDriverId":
                    rendererDriverId = data.getString(key);
                    break;
                case "rendererFilterMode" :
                    rendererFilterMode = data.getInt(key);
                    break;
                case "rendererSwapRB":
                    rendererSwapRB = data.getBoolean(key);
                    break;
                case "emulator":
                    setEmulator(data.getString(key));
                    break;
                case "wincomponents" :
                    setWinComponents(data.getString(key));
                    break;
                case "dxwrapper" :
                    setDXWrapper(data.getString(key));
                    break;
                case "dxwrapperConfig" :
                    setDXWrapperConfig(data.getString(key));
                    break;
                case "drives" :
                    setDrives(data.getString(key));
                    break;
                case "showFPS" :
                    setShowFPS(data.getBoolean(key));
                    break;
                case "fullscreenStretched" :
                    setFullscreenStretched(data.getBoolean(key));
                    break;
                case "inputType" :
                    setInputType(data.getInt(key));
                    break;
                case "startupSelection" :
                    setStartupSelection((byte)data.getInt(key));
                    break;
                case "extraData" : {
                    setExtraData(data.getJSONObject(key));
                    break;
                }
                case "wineVersion" :
                    setWineVersion(data.getString(key));
                    break;
                case "box64Version":
                    setBox64Version(data.getString(key));
                    break;
                case "fexcoreVersion":
                    setFEXCoreVersion(data.getString(key));
                    break;
                case "fexcorePreset":
                    setFEXCorePreset(data.getString(key));
                    break;
                case "box64Preset" :
                    setBox64Preset(data.getString(key));
                    break;
                case "audioDriver" :
                    setAudioDriver(data.getString(key));
                    break;
                case "desktopTheme" :
                    setDesktopTheme(data.getString(key));
                    break;
                case "midiSoundFont" :
                    setMidiSoundFont(data.getString(key));
                    break;
                case "lc_all" :
                    setLC_ALL(data.getString(key));
                    break;
                case "primaryController" :
                    setPrimaryController(data.getInt(key));
                    break;
                case "controllerMapping" :
                    controllerMapping = data.getString(key);
                    break;
                case "exclusiveXInput" :
                    setExclusiveXInput(data.getBoolean(key));
                    break;
                case "forceSsbs":
                    setForceSsbs(data.getBoolean(key));
                    break;
            }
        }
    }

    public static void checkObsoleteOrMissingProperties(JSONObject data) {
        try {
            if (data.has("dxcomponents")) {
                data.put("wincomponents", data.getString("dxcomponents"));
                data.remove("dxcomponents");
            }
            if (data.has("dxwrapper")) {
                String dxwrapper = data.getString("dxwrapper");
                if (dxwrapper.equals("original-wined3d")) {
                    data.put("dxwrapper", DEFAULT_DXWRAPPER);
                }
                else if (dxwrapper.startsWith("d8vk-") || dxwrapper.startsWith("dxvk-")) {
                    data.put("dxwrapper", dxwrapper);
                }
            }
            if (data.has("graphicsDriver")) {
                String graphicsDriver = data.getString("graphicsDriver");
                if (graphicsDriver.equals("wrapper") || graphicsDriver.equals("turnip-zink") || graphicsDriver.equals("turnip") || graphicsDriver.equals("llvmpipe")) {
                    data.put("graphicsDriver", DEFAULT_GRAPHICS_DRIVER);
                }
            }
            KeyValueSet wincomponents1 = new KeyValueSet(DEFAULT_WINCOMPONENTS);
            KeyValueSet wincomponents2 = new KeyValueSet(data.getString("wincomponents"));
            String result = "";
            for (String[] wincomponent1 : wincomponents1) {
                String value = wincomponent1[1];
                for (String[] wincomponent2 : wincomponents2) {
                    if (wincomponent1[0].equals(wincomponent2[0])) {
                        value = wincomponent2[1];
                        break;
                    }
                }
                result += (!result.isEmpty() ? "," : "")+wincomponent1[0]+"="+value;
            }
            data.put("wincomponents", result);
        }
        catch (JSONException e) {}
    }

    public static String getFallbackCPUList() {
        String cpuList = "";
        int numProcessors = Runtime.getRuntime().availableProcessors();
        for (int i = 0; i < numProcessors; i++) cpuList += (!cpuList.isEmpty() ? "," : "")+i;
        return cpuList;
    }

    public static String getFallbackCPUListWoW64() {
        String cpuList = "";
        int numProcessors = Runtime.getRuntime().availableProcessors();
        int minFreq = Integer.MAX_VALUE;
        int maxFreq = 0;
        int[] freqs = new int[numProcessors];
        for (int i = 0; i < numProcessors; i++) {
            int freq = CPUStatus.getMaxClockSpeed(i);
            freqs[i] = freq;
            if (freq > 0) {
                if (freq < minFreq) minFreq = freq;
                if (freq > maxFreq) maxFreq = freq;
            }
        }
        if (minFreq < Integer.MAX_VALUE && maxFreq > minFreq) {
            for (int i = 0; i < numProcessors; i++) {
                if (freqs[i] > minFreq) cpuList += (!cpuList.isEmpty() ? "," : "") + i;
            }
        } else {
            for (int i = numProcessors / 2; i < numProcessors; i++) cpuList += (!cpuList.isEmpty() ? "," : "") + i;
        }
        return cpuList;
    }

    // Check if a specific environment variable exists
    public boolean hasEnvVar(String keyValue) {
        if (envVars == null || envVars.isEmpty()) return false;
        String[] vars = envVars.split(",");
        for (String var : vars) {
            if (var.trim().equalsIgnoreCase(keyValue.trim())) {
                return true; // Found the variable
            }
        }
        return false;
    }

}
