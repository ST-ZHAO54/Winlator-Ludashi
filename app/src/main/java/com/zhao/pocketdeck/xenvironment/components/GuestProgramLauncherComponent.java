package com.zhao.pocketdeck.xenvironment.components;

import android.app.Service;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Process;
import android.util.Log;

import androidx.preference.PreferenceManager;

import com.zhao.pocketdeck.box64.Box64Preset;
import com.zhao.pocketdeck.box64.Box64PresetManager;
import com.zhao.pocketdeck.container.Container;
import com.zhao.pocketdeck.container.Shortcut;
import com.zhao.pocketdeck.contents.ContentProfile;
import com.zhao.pocketdeck.contents.ContentsManager;
import com.zhao.pocketdeck.core.Callback;
import com.zhao.pocketdeck.core.EnvVars;
import com.zhao.pocketdeck.core.FileUtils;
import com.zhao.pocketdeck.core.GPUInformation;
import com.zhao.pocketdeck.core.KeyValueSet;
import com.zhao.pocketdeck.core.ProcessHelper;
import com.zhao.pocketdeck.core.TarCompressorUtils;
import com.zhao.pocketdeck.core.WineInfo;
import com.zhao.pocketdeck.fexcore.FEXCoreManager;
import com.zhao.pocketdeck.fexcore.FEXCorePreset;
import com.zhao.pocketdeck.fexcore.FEXCorePresetManager;
import com.zhao.pocketdeck.xconnector.UnixSocketConfig;
import com.zhao.pocketdeck.xenvironment.EnvironmentComponent;
import com.zhao.pocketdeck.xenvironment.ImageFs;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;

public class GuestProgramLauncherComponent extends EnvironmentComponent {
    private String guestExecutable;
    private static int pid = -1;
    private String[] bindingPaths;
    private EnvVars envVars;
    private WineInfo wineInfo;
    private String box64Preset = Box64Preset.COMPATIBILITY;
    private String fexcorePreset = FEXCorePreset.INTERMEDIATE;
    private Callback<Integer> terminationCallback;
    private static final Object lock = new Object();
    private final ContentsManager contentsManager;
    private final ContentProfile wineProfile;
    private Container container;
    private final Shortcut shortcut;

    public void setWineInfo(WineInfo wineInfo) {
        this.wineInfo = wineInfo;
    }
    public WineInfo getWineInfo() {
        return this.wineInfo;
    }

    public Container getContainer() { return this.container; }
    public void setContainer(Container container) { this.container = container; }

    // Direct XInput's control-block values for this launch (BannerinXInput.launchControlMode), set by
    // the activity before start; 0/0 = no Direct XInput (the DLLs read "unset").
    private int bannerinXInputMode = 0;
    private int bannerinXInputFlags = 0;
    private int initialAffinityMask = 0;

    public void setBannerinLaunchControl(int xinputMode, int xinputFlags) {
        this.bannerinXInputMode = xinputMode;
        this.bannerinXInputFlags = xinputFlags;
    }

    public void setInitialAffinityMask(int mask) {
        this.initialAffinityMask = mask;
    }

    private ContentProfile resolveInstalledRuntimeProfile(ContentProfile.ContentType type, String version) {
        ContentProfile exact = contentsManager.getProfileByEntryName(type + "-" + version);
        if (exact != null && exact.remoteUrl == null) return exact;

        ContentProfile bestMatch = null;
        for (ContentProfile profile : contentsManager.getInstalledProfiles(type)) {
            String entryName = ContentsManager.getEntryName(profile);
            int separator = entryName.indexOf('-');
            String versionId = separator >= 0 ? entryName.substring(separator + 1) : profile.verName;
            if (version.equals(versionId) || version.equals(profile.verName)) {
                if (bestMatch == null || profile.verCode > bestMatch.verCode) bestMatch = profile;
            }
        }
        return bestMatch;
    }

    private boolean applyRuntimeContent(
            ContentProfile.ContentType type,
            String version,
            Context context,
            String bundledAsset,
            File destination) {
        ContentProfile profile = resolveInstalledRuntimeProfile(type, version);
        if (profile != null) return contentsManager.applyContent(profile);
        if (type == ContentProfile.ContentType.CONTENT_TYPE_FEXCORE && "2611".equals(version))
            destination = environment.getImageFs().getRootDir();
        return TarCompressorUtils.extract(
                TarCompressorUtils.Type.ZSTD,
                context,
                bundledAsset,
                destination);
    }

    private void extractBox64Files() {
        ImageFs imageFs = environment.getImageFs();
        Context context = environment.getContext();

        String box64Version = container != null ? container.getBox64Version() : "";

        if (shortcut != null && shortcut.container != null)
            box64Version = shortcut.getExtra("box64Version", shortcut.container.getBox64Version());
        if (box64Version == null || box64Version.isEmpty())
            box64Version = com.zhao.pocketdeck.core.DefaultVersion.BOX64;

        // The retired bundled Box64 archive is no longer shipped. Migrate the
        // standard Box64 path only; ARM64EC/WOWBox64 has its own installer.
        boolean retiredBundledBox64 = "0.4.2".equals(box64Version);
        if (retiredBundledBox64) box64Version = com.zhao.pocketdeck.core.DefaultVersion.BOX64;

        Log.d("GuestProgramLauncherComponent", "box64Version: " + box64Version);

        File rootDir = imageFs.getRootDir();

        if (!box64Version.equals(container.getExtra("box64Version"))) {
            boolean applied = applyRuntimeContent(
                    ContentProfile.ContentType.CONTENT_TYPE_BOX64,
                    box64Version,
                    context,
                    "box64/box64-" + box64Version + ".tzst",
                    rootDir);
            if (applied) {
                container.putExtra("box64Version", box64Version);
                container.saveData();
            } else {
                Log.e("GuestProgramLauncherComponent", "Unable to apply Box64 version " + box64Version);
            }
        }

        if (retiredBundledBox64 && box64Version.equals(container.getExtra("box64Version"))) {
            if ("0.4.2".equals(container.getBox64Version())) container.setBox64Version(box64Version);
            if (shortcut != null && "0.4.2".equals(shortcut.getExtra("box64Version", null))) {
                shortcut.putExtra("box64Version", box64Version);
                shortcut.saveData();
            }
            container.saveData();
        }

        File box64File = new File(rootDir, "/usr/bin/box64");
        if (box64File.exists()) {
            FileUtils.chmod(box64File, 0755);
        }
    }

    private void extractEmulatorsDlls() {
        Context context = environment.getContext();
        File rootDir = environment.getImageFs().getRootDir();
        File system32dir = new File(rootDir + "/home/xuser/.wine/drive_c/windows/system32");
        boolean containerDataChanged = false;

        String wowbox64Version = container != null ? container.getBox64Version() : "";
        String fexcoreVersion = container != null ? container.getFEXCoreVersion() : "";

        if (shortcut != null && shortcut.container != null) {
            wowbox64Version = shortcut.getExtra("box64Version", shortcut.container.getBox64Version());
            fexcoreVersion = shortcut.getExtra("fexcoreVersion", shortcut.container.getFEXCoreVersion());
        }
        if (wowbox64Version == null) wowbox64Version = "";
        if (fexcoreVersion == null) fexcoreVersion = "";

        Log.d("GuestProgramLauncherComponent", "box64Version in use: " + wowbox64Version);
        Log.d("GuestProgramLauncherComponent", "fexcoreVersion in use: " + fexcoreVersion);

        if (!wowbox64Version.isEmpty() && !wowbox64Version.equals(container.getExtra("box64Version"))) {
            boolean applied = applyRuntimeContent(
                    ContentProfile.ContentType.CONTENT_TYPE_WOWBOX64,
                    wowbox64Version,
                    context,
                    "wowbox64/wowbox64-" + wowbox64Version + ".tzst",
                    system32dir);
            if (applied) {
                container.putExtra("box64Version", wowbox64Version);
                containerDataChanged = true;
            } else {
                Log.e("GuestProgramLauncherComponent", "Unable to apply WOWBox64 version " + wowbox64Version);
            }
        }

        ContentProfile fexcoreProfile = !fexcoreVersion.isEmpty()
                ? resolveInstalledRuntimeProfile(ContentProfile.ContentType.CONTENT_TYPE_FEXCORE, fexcoreVersion)
                : null;
        boolean fexcoreFilesMissing = fexcoreProfile != null
                && !contentsManager.isContentApplied(fexcoreProfile);
        boolean bundledUnixlibs = fexcoreProfile == null && "2611".equals(fexcoreVersion);
        File unixlibDir = new File(rootDir, "usr/lib/wine/aarch64-unix");
        boolean bundledUnixlibsMissing = bundledUnixlibs
                && (!"2611-unixlibs".equals(container.getExtra("fexcoreBundledRevision"))
                || !new File(unixlibDir, "libarm64ecfex.so").isFile()
                || !new File(unixlibDir, "libwow64fex.so").isFile());
        if (!fexcoreVersion.isEmpty()
                && (!fexcoreVersion.equals(container.getExtra("fexcoreVersion")) || fexcoreFilesMissing || bundledUnixlibsMissing)) {
            if (fexcoreFilesMissing) {
                Log.w("GuestProgramLauncherComponent",
                        "FEXCore files are missing or incomplete; reapplying " + fexcoreVersion);
            }
            boolean applied = applyRuntimeContent(
                    ContentProfile.ContentType.CONTENT_TYPE_FEXCORE,
                    fexcoreVersion,
                    context,
                    "fexcore/fexcore-" + fexcoreVersion + ".tzst",
                    system32dir);
            if (applied) {
                container.putExtra("fexcoreVersion", fexcoreVersion);
                if (bundledUnixlibs) container.putExtra("fexcoreBundledRevision", "2611-unixlibs");
                containerDataChanged = true;
            } else {
                Log.e("GuestProgramLauncherComponent", "Unable to apply FEXCore version " + fexcoreVersion);
            }
        }
        if (containerDataChanged) container.saveData();
    }

    public GuestProgramLauncherComponent(ContentsManager contentsManager, ContentProfile wineProfile, Shortcut shortcut) {
        this.contentsManager = contentsManager;
        this.wineProfile = wineProfile;
        this.shortcut = shortcut;
    }

    @Override
    public void start() {
        synchronized (lock) {
            if (wineInfo.isArm64EC())
                extractEmulatorsDlls();
            else
                extractBox64Files();
            pid = execGuestProgram();
        }
    }

    @Override
    public void stop() {
        synchronized (lock) {
            if (pid != -1) {
                Process.killProcess(pid);
                pid = -1;
            }
        }
    }

    private static String mergePreloadValue(String baseValue, String overrideValue) {
        if (overrideValue == null || overrideValue.isEmpty()) {
            return baseValue == null ? "" : baseValue;
        }
        if (baseValue == null || baseValue.isEmpty()) {
            return overrideValue;
        }
        if (overrideValue.equals(baseValue)) {
            return baseValue;
        }
        return baseValue + ":" + overrideValue;
    }
    private static String appendFirstExistingPreload(String ldPreload, File[] candidates) {
        for (File candidate : candidates) {
            if (candidate.exists()) {
                return mergePreloadValue(ldPreload, candidate.getAbsolutePath());
            }
        }
        return ldPreload;
   }

    public Callback<Integer> getTerminationCallback() {
        return terminationCallback;
    }

    public void setTerminationCallback(Callback<Integer> terminationCallback) {
        this.terminationCallback = terminationCallback;
    }

    public String getGuestExecutable() {
        return guestExecutable;
    }

    public void setGuestExecutable(String guestExecutable) {
        this.guestExecutable = guestExecutable;
    }

    public String[] getBindingPaths() {
        return bindingPaths;
    }

    public void setBindingPaths(String[] bindingPaths) {
        this.bindingPaths = bindingPaths;
    }

    public EnvVars getEnvVars() {
        return envVars;
    }

    public void setEnvVars(EnvVars envVars) {
        this.envVars = envVars;
    }

    public String getBox64Preset() {
        return box64Preset;
    }

    public void setBox64Preset(String box64Preset) {
        this.box64Preset = box64Preset;
    }

    public void setFEXCorePreset (String fexcorePreset) { this.fexcorePreset = fexcorePreset; }

    private int execGuestProgram() {
        Context context = environment.getContext();
        ImageFs imageFs = environment.getImageFs();
        File rootDir = imageFs.getRootDir();

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        boolean enableBox64Logs = preferences.getBoolean("enable_box64_logs", false);
        boolean openWithAndroidBrowser = preferences.getBoolean("open_with_android_browser", false);
        boolean shareAndroidClipboard = preferences.getBoolean("share_android_clipboard", false);

        if (this.envVars != null) {
            if (openWithAndroidBrowser)
                this.envVars.put("WINE_OPEN_WITH_ANDROID_BROWSER", "1");
            if (shareAndroidClipboard) {
                this.envVars.put("WINE_FROM_ANDROID_CLIPBOARD", "1");
                this.envVars.put("WINE_TO_ANDROID_CLIPBOARD", "1");
            }
        }

        String emulator = container != null ? container.getEmulator() : Container.DEFAULT_EMULATOR;
        if (shortcut != null && container != null)
            emulator = shortcut.getExtra("emulator", emulator);
        if (emulator == null || emulator.isEmpty())
            emulator = Container.DEFAULT_EMULATOR;
        boolean useFexCore = wineInfo.isArm64EC() && "fexcore".equalsIgnoreCase(emulator);

        EnvVars execEnvVars = new EnvVars();

        if (!useFexCore) {
            addBox64EnvVars(execEnvVars, enableBox64Logs);
            File box64CacheDir = new File(imageFs.cache_path, "box64-cache");
            if (!box64CacheDir.exists()) box64CacheDir.mkdirs();
            execEnvVars.put("BOX64_DYNACACHE", "1");
            execEnvVars.put("BOX64_DYNACACHE_FOLDER", box64CacheDir.getAbsolutePath());
        } else {
            execEnvVars.putAll(FEXCorePresetManager.getEnvVars(context, fexcorePreset));
            File fexCacheDir = new File(imageFs.cache_path, "fex-cache");
            if (!fexCacheDir.exists()) fexCacheDir.mkdirs();
            execEnvVars.put("FEX_DISKCACHEPATH", fexCacheDir.getAbsolutePath());
        }

        String renderer = GPUInformation.getRenderer(null, null);

        if (renderer.contains("Mali"))
            execEnvVars.put("BOX64_MMAP32", "0");

        execEnvVars.put("HOME", imageFs.home_path);
        execEnvVars.put("USER", ImageFs.USER);
        execEnvVars.put("TMPDIR", rootDir.getPath() + "/usr/tmp");
        execEnvVars.put("XDG_DATA_DIRS", rootDir.getPath() + "/usr/share");
        execEnvVars.put("LD_LIBRARY_PATH", rootDir.getPath() + "/usr/lib" + ":" + "/system/lib64");
        execEnvVars.put("XDG_CONFIG_DIRS", rootDir.getPath() + "/usr/etc/xdg");
        execEnvVars.put("GST_PLUGIN_PATH", rootDir.getPath() + "/usr/lib/gstreamer-1.0");
        execEnvVars.put("FONTCONFIG_PATH", rootDir.getPath() + "/usr/etc/fonts");
        execEnvVars.put("VK_LAYER_PATH", rootDir.getPath() + "/usr/share/vulkan/implicit_layer.d" + ":" + rootDir.getPath() + "/usr/share/vulkan/explicit_layer.d");
        execEnvVars.put("WRAPPER_LAYER_PATH", rootDir.getPath() + "/usr/lib");
        execEnvVars.put("WRAPPER_CACHE_PATH", rootDir.getPath() + "/usr/var/cache");
        execEnvVars.put("WINE_NO_DUPLICATE_EXPLORER", "1");
        execEnvVars.put("PREFIX", rootDir.getPath() + "/usr");
        execEnvVars.put("DISPLAY", ":0");
        execEnvVars.put("WINE_DISABLE_FULLSCREEN_HACK", "1");
        execEnvVars.put("GST_PLUGIN_FEATURE_RANK", "ximagesink:3000");
        execEnvVars.put("ALSA_CONFIG_PATH", rootDir.getPath() + "/usr/share/alsa/alsa.conf" + ":" + rootDir.getPath() + "/usr/etc/alsa/conf.d/android_alsa.conf");
        execEnvVars.put("ALSA_PLUGIN_DIR", rootDir.getPath() + "/usr/lib/alsa-lib");
        execEnvVars.put("OPENSSL_CONF", rootDir.getPath() + "/usr/etc/tls/openssl.cnf");
        execEnvVars.put("SSL_CERT_FILE", rootDir.getPath() + "/usr/etc/tls/cert.pem");
        execEnvVars.put("SSL_CERT_DIR", rootDir.getPath() + "/usr/etc/tls/certs");
        execEnvVars.put("WINE_X11FORCEGLX", "1");
        execEnvVars.put("WINE_GST_NO_GL", "1");
        execEnvVars.put("SteamGameId", "0");
        execEnvVars.put("PROTON_AUDIO_CONVERT", "0");
        execEnvVars.put("PROTON_VIDEO_CONVERT", "0");
        execEnvVars.put("PROTON_DEMUX", "0");

        String winePath = imageFs.getWinePath() + "/bin";

        Log.d("GuestProgramLauncherComponent", "WinePath is " + winePath);

        execEnvVars.put("PATH", winePath + ":" +
                rootDir.getPath() + "/usr/bin");

        execEnvVars.put("ANDROID_SYSVSHM_SERVER", rootDir.getPath() + UnixSocketConfig.SYSVSHM_SERVER_PATH);

        String primaryDNS = "8.8.4.4";
        ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Service.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            Network network = connectivityManager.getActiveNetwork();
            if (network != null) {
                LinkProperties properties = connectivityManager.getLinkProperties(network);
                if (properties != null) {
                    List<InetAddress> dnsServers = properties.getDnsServers();
                    if (!dnsServers.isEmpty()) {
                        primaryDNS = dnsServers.get(0).getHostAddress();
                    }
                }
            }
        }
        execEnvVars.put("ANDROID_RESOLV_DNS", primaryDNS);
        execEnvVars.put("WINE_NEW_NDIS", "1");

        String ld_preload = "";

        if ((new File(imageFs.getLibDir(), "libandroid-sysvshm.so")).exists()){
            ld_preload = imageFs.getLibDir() + "/libandroid-sysvshm.so";
        }

        File fakeinputDest = new File(imageFs.getLibDir(), "libfakeinput.so");
        String nativeLibDir = environment.getContext().getApplicationInfo().nativeLibraryDir;
        File fakeinputSrc = new File(nativeLibDir, "libfakeinput.so");

        Log.d("GuestLauncher", "nativeLibDir: " + nativeLibDir);
        Log.d("GuestLauncher", "fakeinputSrc exists: " + fakeinputSrc.exists());
        Log.d("GuestLauncher", "fakeinputDest: " + fakeinputDest.getAbsolutePath());

        try {
            if (fakeinputSrc.exists()) {
                boolean needsCopy = !fakeinputDest.exists()
                        || fakeinputDest.length() != fakeinputSrc.length()
                        || fakeinputDest.lastModified() != fakeinputSrc.lastModified();
                if (needsCopy) {
                    FileUtils.copy(fakeinputSrc, fakeinputDest);
                    fakeinputDest.setLastModified(fakeinputSrc.lastModified());
                    Log.d("GuestLauncher", "Copied libfakeinput.so to imagefs");
                }
            } else {
                Log.e("GuestLauncher", "libfakeinput.so NOT FOUND in APK: " + fakeinputSrc.getAbsolutePath());
            }
        } catch (Exception e) {
            Log.e("GuestLauncher", "Failed to copy libfakeinput.so: " + e.getMessage());
            e.printStackTrace();
        }

        Log.d("GuestLauncher", "fakeinputDest exists after copy: " + fakeinputDest.exists());
        if (fakeinputDest.exists()) {
            if (!ld_preload.isEmpty()) ld_preload += ":";
            ld_preload += fakeinputDest.getAbsolutePath();
        }

        File[] jpegCandidates = new File[] {
            new File("/system/lib64/libjpeg.so"),
            new File("/system_ext/lib64/libjpeg.so"),
        };
        
        ld_preload = appendFirstExistingPreload(ld_preload, jpegCandidates);

        File[] cryptoCandidates = new File[] {
            new File("/system/lib64/libcrypto.so"),
            new File("/system_ext/lib64/libcrypto.so"),
            new File(imageFs.getLibDir(), "libcrypto.so.3"),
        };
        
        ld_preload = appendFirstExistingPreload(ld_preload, cryptoCandidates);

        File devInputDir = new File(imageFs.getRootDir(), "dev/input");
        devInputDir.mkdirs();
        File event0 = new File(devInputDir, "event0");
        if (!event0.exists()) {
                try { event0.createNewFile(); } catch (Exception e) {}
        }

        execEnvVars.put("FAKE_EVDEV_DIR", devInputDir.getAbsolutePath());
        execEnvVars.put("FAKE_EVDEV_VIBRATION", "1");

        // BANNERIN controller transport (ported from Bannerlator, GPL-3.0).
        // Controller identity (core.ControllerIdentity): FAKE_EVDEV_IDENTITY for the evdev layer, plus
        // the SDL hints, hidraw opt-out and SDL mapping that identity needs. Generic adds nothing. Put
        // here, ahead of the container's and the game's own env vars merged below, so an explicit value
        // there still wins; the hidraw and SDL mapping lists are combined with an explicit value.
        String padIdentity = com.zhao.pocketdeck.core.ControllerIdentity.effective(container, shortcut);
        java.util.Map<String, String> identityEnv = com.zhao.pocketdeck.core.ControllerIdentity.launchEnv(padIdentity);
        for (java.util.Map.Entry<String, String> entry : identityEnv.entrySet()) {
            String name = entry.getKey();
            if (this.envVars != null && this.envVars.has(name)
                    && com.zhao.pocketdeck.core.ControllerIdentity.isMergedEnv(name)) {
                this.envVars.put(name, com.zhao.pocketdeck.core.ControllerIdentity.mergeEnv(
                        name, entry.getValue(), this.envVars.get(name)));
            } else {
                execEnvVars.put(name, entry.getValue());
            }
        }

        // Controller input reaches the guest through BANNERIN: one fixed-size state file per slot
        // (see BannerinWriter). Prepare all 4 and hand the native reader their paths, so an open()
        // of /dev/input/eventN attaches to the matching slot. The slot state is process-wide and
        // shared with the WinHandler writers created later in this same process.
        String padPaths = com.zhao.pocketdeck.inputcontrols.BannerinWriter.getRingEnv(devInputDir);
        if (padPaths != null && !padPaths.isEmpty()) {
            execEnvVars.put("FAKE_EVDEV_MEMFD_PATHS", padPaths);
        } else {
            Log.e("GuestLauncher", "BANNERIN: no controller slot could be prepared; controllers will not reach the game");
        }
        // BANNERIN control block, written before the guest starts: every slot's identity, the session
        // settings (stick pacing and Direct XInput) and DirectInput vibration.
        com.zhao.pocketdeck.core.BannerinSessionControl.writeSlotIdentities(padIdentity);
        com.zhao.pocketdeck.core.BannerinSessionControl.writeSessionControl(
                com.zhao.pocketdeck.core.StickPacing.forGame(container, shortcut),
                bannerinXInputMode, bannerinXInputFlags,
                com.zhao.pocketdeck.core.StickPacing.envOverrides(container, shortcut));
        com.zhao.pocketdeck.core.BannerinSessionControl.writeFfMode(
                com.zhao.pocketdeck.core.DInputVibration.forGame(container, shortcut));
        Log.i("GuestLauncher", "Controller identity: " + com.zhao.pocketdeck.core.ControllerIdentity.describe(padIdentity)
                + " (from " + com.zhao.pocketdeck.core.ControllerIdentity.source(container, shortcut) + ")"
                + ", DirectInput vibration " + (com.zhao.pocketdeck.core.DInputVibration.effective(container, shortcut) ? "on" : "off"));

        Log.d("GuestLauncher", "Final LD_PRELOAD: " + ld_preload);
        execEnvVars.put("LD_PRELOAD", ld_preload);

        if (this.envVars != null) {
            if (this.envVars.has("MANGOHUD")) {
                this.envVars.remove("MANGOHUD");
            }

            if (this.envVars.has("MANGOHUD_CONFIG")) {
                this.envVars.remove("MANGOHUD_CONFIG");
            }

            execEnvVars.putAll(this.envVars);
        }

        if ("1".equals(execEnvVars.get("BOX64_MMAP32")) && !wineInfo.isArm64EC()) {
            Log.d("GuestProgramLauncherComponent", "Disabling map memory placed");
            execEnvVars.put("WRAPPER_DISABLE_PLACED", "1");
        }

        // Evaluate on every launch, even when the component DLL cache is unchanged.
        if (container != null) {
            com.zhao.pocketdeck.core.VideoDecoderSettings.apply(execEnvVars,
                    shortcut != null ? shortcut.getBuiltinDecoder() : container.getBuiltinDecoder(),
                    shortcut != null ? shortcut.getSoftwareDecoding() : container.getSoftwareDecoding());
        }

        // Apply after custom environment variables so the saved compatibility option wins.
        // Older Wine builds simply ignore this; the correction lives in ARM64 ntdll.
        if (wineInfo.isArm64EC() && container != null) {
            boolean ssbs = com.zhao.pocketdeck.core.SsbsSettings.resolve(container.isForceSsbs(),
                    shortcut != null ? shortcut.getExtra("forceSsbs") : "");
            execEnvVars.put("WINE_FORCE_SSBS", ssbs ? "1" : "0");
        }

        configureDisplayXEnvironment(execEnvVars, container, shortcut);

        String command = "";
        String overriddenCommand = execEnvVars.get("GUEST_PROGRAM_LAUNCHER_COMMAND");
        if (!overriddenCommand.isEmpty()) {
            String[] parts = overriddenCommand.split(";");
            for (String part : parts)
                command += part + " ";
            command = command.trim();
        }
        else {
            if (wineInfo.isArm64EC()) {
                command = winePath + "/" + guestExecutable;
                if (useFexCore)
                    execEnvVars.put("HODLL", "libwow64fex.dll");
                else
                    execEnvVars.put("HODLL", "wowbox64.dll");
            } else
                command = imageFs.getBinDir() + "/box64 " + guestExecutable;
        }

        File box64File = new File(rootDir, "/usr/bin/box64");
        if (box64File.exists()) {
            FileUtils.chmod(box64File, 0755);
        }

        int launchedPid = ProcessHelper.exec(command, execEnvVars.toStringArray(), rootDir, (status) -> {
            synchronized (lock) {
                pid = -1;
            }

            if (terminationCallback != null)
                terminationCallback.call(status);
        });
        if (launchedPid > 0 && initialAffinityMask != 0) {
            ProcessHelper.setProcessAffinity(launchedPid, initialAffinityMask);
        }
        return launchedPid;
    }

    static void configureDisplayXEnvironment(EnvVars execEnvVars, Container container, Shortcut shortcut) {
        boolean useDisplayX = (shortcut != null
                ? shortcut.getUseDisplayX()
                : container != null && container.getUseDisplayX());
        boolean trueDisplayX = shortcut != null
                ? shortcut.getTrueDisplayX()
                : container != null && container.getTrueDisplayX();
        String surfaceFormat = shortcut != null
                ? shortcut.getSurfaceFormat()
                : container != null ? container.getSurfaceFormat() : "rgba8";

        execEnvVars.put("WRAPPER_SURFACE_FORMAT", surfaceFormat);
        if (useDisplayX) execEnvVars.put("DISPLAYX_SURFACE_FORMAT", surfaceFormat);
        else execEnvVars.remove("DISPLAYX_SURFACE_FORMAT");
        if (useDisplayX) {
            execEnvVars.put("DISPLAYX_PRESENT_MODE", shortcut != null
                    ? shortcut.getDisplayXPresentMode() : container.getDisplayXPresentMode());
        } else {
            execEnvVars.remove("DISPLAYX_PRESENT_MODE");
        }

        final String displayXLayer = "VK_LAYER_DISPLAYX_display_x";
        String enabledLayers = execEnvVars.get("VK_INSTANCE_LAYERS");
        if (useDisplayX && trueDisplayX) {
            execEnvVars.put("VK_INSTANCE_LAYERS", displayXLayer);
            String range = shortcut != null ? shortcut.getDisplayXDynamicRange() : container.getDisplayXDynamicRange();
            if ("hdr".equals(range)) execEnvVars.put("DXVK_HDR", "1");
        } else {
            StringBuilder filteredLayers = new StringBuilder();
            if (enabledLayers != null && !enabledLayers.isEmpty()) {
                for (String layer : enabledLayers.split(":")) {
                    if (layer.isEmpty() || layer.equals(displayXLayer)) continue;
                    if (filteredLayers.length() > 0) filteredLayers.append(':');
                    filteredLayers.append(layer);
                }
            }
            if (filteredLayers.length() > 0) {
                execEnvVars.put("VK_INSTANCE_LAYERS", filteredLayers.toString());
            } else {
                execEnvVars.remove("VK_INSTANCE_LAYERS");
            }
        }

    }

    private void addBox64EnvVars(EnvVars envVars, boolean enableLogs) {
        envVars.put("BOX64_NOBANNER", ProcessHelper.PRINT_DEBUG && enableLogs ? "0" : "1");
        envVars.put("BOX64_DYNAREC", "1");

        if (enableLogs) {
            envVars.put("BOX64_LOG", "1");
            envVars.put("BOX64_DYNAREC_MISSING", "1");
        }

        envVars.putAll(Box64PresetManager.getEnvVars("box64", environment.getContext(), box64Preset));
        envVars.put("BOX64_X11GLX", "1");
        envVars.put("BOX64_NORCFILES", "1");
    }

    public void suspendProcess() {
        synchronized (lock) {
            if (pid != -1) ProcessHelper.suspendProcess(pid);
        }
    }

    public void resumeProcess() {
        synchronized (lock) {
            if (pid != -1) ProcessHelper.resumeProcess(pid);
        }
    }
}
